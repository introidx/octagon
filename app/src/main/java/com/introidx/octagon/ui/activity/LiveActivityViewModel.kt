package com.introidx.octagon.ui.activity

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult
import com.introidx.octagon.pose.PoseMath
import com.introidx.octagon.pose.RepCounter
import com.introidx.octagon.pose.SquatRepCounter
import com.introidx.octagon.pose.PushupRepCounter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class LiveActivityViewModel(app: Application) : AndroidViewModel(app) {

    data class UiState(
        val exerciseName: String,
        val isPaused: Boolean,
        val reps: Int,
        val timerText: String,
        val formScore: Int,
        val heartRate: Int,
        val calories: Int,
        val debugMetric: Float? = null,
        val poseLandmarks: List<NormalizedLandmark>? = null,
        val poseInputWidth: Int? = null,
        val poseInputHeight: Int? = null,
    )

    private val _uiState = MutableStateFlow(
        UiState(
            exerciseName = "",
            isPaused = false,
            reps = 0,
            timerText = "0:00",
            formScore = 0,
            heartRate = 0,
            calories = 0
        )
    )
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var startedAtMs: Long = 0L
    private var pausedAtMs: Long = 0L
    private var accumulatedPausedMs: Long = 0L

    private var repCounter: RepCounter = RepCounter(downThreshold = 95f, upThreshold = 155f)
    private var squatRepCounter: SquatRepCounter? = null
    private var pushupRepCounter: PushupRepCounter? = null

    private var startedAtRealtimeMs: Long = 0L

    fun start(exerciseName: String) {
        startedAtRealtimeMs = SystemClock.elapsedRealtime()
        startedAtMs = SystemClock.elapsedRealtime()
        pausedAtMs = 0L
        accumulatedPausedMs = 0L

        squatRepCounter = null
        pushupRepCounter = null
        repCounter = when (exerciseName.lowercase()) {
            "pushup", "push-up", "push ups", "pushups" -> {
                pushupRepCounter = PushupRepCounter(
                    startElbowAngleDeg = 170f,
                    endElbowAngleDeg = 100f,
                )
                RepCounter(downThreshold = 95f, upThreshold = 155f)
            }
            "squat", "squats" -> {
                // Use a more robust squat-specific counter.
                squatRepCounter = SquatRepCounter(
                    startKneeAngleDeg = 170f,
                    endKneeAngleDeg = 100f,
                )
                RepCounter(downThreshold = 85f, upThreshold = 160f)
            }
            else -> RepCounter(downThreshold = 95f, upThreshold = 155f)
        }

        _uiState.value = _uiState.value.copy(
            exerciseName = exerciseName,
            isPaused = false,
            reps = 0,
            timerText = "0:00",
            formScore = 0,
            heartRate = 0,
            calories = 0,
            debugMetric = null,
            poseLandmarks = null,
            poseInputWidth = null,
            poseInputHeight = null,
        )

        viewModelScope.launch { tickTimer() }
    }

    fun togglePause() {
        val now = SystemClock.elapsedRealtime()
        val paused = _uiState.value.isPaused
        if (!paused) {
            pausedAtMs = now
            _uiState.value = _uiState.value.copy(isPaused = true)
        } else {
            accumulatedPausedMs += (now - pausedAtMs)
            pausedAtMs = 0L
            _uiState.value = _uiState.value.copy(isPaused = false)
            viewModelScope.launch { tickTimer() }
        }
    }

    private suspend fun tickTimer() {
        // Lightweight loop; stops if paused.
        while (!_uiState.value.isPaused) {
            val now = SystemClock.elapsedRealtime()
            val elapsedMs = now - startedAtMs - accumulatedPausedMs
            val totalSeconds = (elapsedMs / 1000L).toInt().coerceAtLeast(0)
            val mins = totalSeconds / 60
            val secs = totalSeconds % 60
            val timer = "$mins:${secs.toString().padStart(2, '0')}"

            _uiState.value = _uiState.value.copy(
                timerText = timer,
                calories = estimateCalories(totalSeconds, _uiState.value.reps)
            )

            kotlinx.coroutines.delay(250L)
        }
    }

    fun onPoseResultOnly(result: PoseLandmarkerResult) {
        if (_uiState.value.isPaused) return

        val landmarks = result.landmarks().firstOrNull() ?: return

        // Update overlay landmarks every frame.
        _uiState.value = _uiState.value.copy(
            poseLandmarks = landmarks
        )

        handleMetricAndReps(landmarks)
    }

    fun onPoseResult(
        result: PoseLandmarkerResult,
        inputWidth: Int,
        inputHeight: Int,
    ) {
        if (_uiState.value.isPaused) return

        val landmarks = result.landmarks().firstOrNull() ?: return

        _uiState.value = _uiState.value.copy(
            poseLandmarks = landmarks,
            poseInputWidth = inputWidth,
            poseInputHeight = inputHeight,
        )

        handleMetricAndReps(landmarks)
    }

    private fun handleMetricAndReps(landmarks: List<NormalizedLandmark>) {
        val exercise = _uiState.value.exerciseName.lowercase()
        val now = SystemClock.elapsedRealtime()

        val (metricDegrees, repHit) = when (exercise) {
            "squat", "squats" -> {
                val squat = (squatRepCounter ?: SquatRepCounter().also { squatRepCounter = it })
                val hit = squat.update(landmarks, now)
                val metric = squat.debugKneeAngleDeg
                    ?: PoseMath.avg(
                        PoseMath.angleDegrees(landmarks[23], landmarks[25], landmarks[27]),
                        PoseMath.angleDegrees(landmarks[24], landmarks[26], landmarks[28])
                    )
                metric to hit
            }
            "pushup", "push-up", "push ups", "pushups" -> {
                val push = (pushupRepCounter ?: PushupRepCounter().also { pushupRepCounter = it })
                val hit = push.update(landmarks, now)
                val metric = push.debugElbowAngleDeg
                    ?: PoseMath.avg(
                        PoseMath.angleDegrees(landmarks[11], landmarks[13], landmarks[15]),
                        PoseMath.angleDegrees(landmarks[12], landmarks[14], landmarks[16])
                    )
                metric to hit
            }
            else -> {
                val lElbow = PoseMath.angleDegrees(landmarks[11], landmarks[13], landmarks[15])
                val rElbow = PoseMath.angleDegrees(landmarks[12], landmarks[14], landmarks[16])
                val metric = PoseMath.avg(lElbow, rElbow)
                metric to repCounter.update(metric, now)
            }
        }

        if (repHit) {
            val reps = when (exercise) {
                "squat", "squats" -> squatRepCounter?.reps ?: 0
                "pushup", "push-up", "push ups", "pushups" -> pushupRepCounter?.reps ?: 0
                else -> repCounter.reps
            }
            _uiState.value = _uiState.value.copy(reps = reps)
        }

        val formScore = computeFormScore(metricDegrees)
        _uiState.value = _uiState.value.copy(formScore = formScore, debugMetric = metricDegrees)
    }

    private fun computeFormScore(metricDegrees: Float): Int {
        // Penalize being in-between thresholds.
        val d = kotlin.math.abs(metricDegrees - 140f)
        return (100f - (d * 0.8f)).toInt().coerceIn(0, 100)
    }

    private fun estimateCalories(totalSeconds: Int, reps: Int): Int {
        // MET-based estimate: calories = MET * weightKg * (minutes / 60)
        // We don't yet have a user profile in state, so use a sensible default (matches examples).
        val bodyWeightKg = 65f

        val minutes = totalSeconds / 60f
        val hours = minutes / 60f

        val ex = _uiState.value.exerciseName.lowercase()

        // Time-based MET values
        val met = when (ex) {
            "squat", "squats", "bodyweight_squats", "bodyweight squat", "bodyweight squats" -> 8f
            "pushup", "push-up", "push ups", "pushups" -> 8f // moderate by default
            else -> 6f
        }

        val timeBased = met * bodyWeightKg * hours

        // Rep-based fallback (helps when timer is short but reps are high); use mid-point of ranges.
        val repBased = when (ex) {
            "squat", "squats", "bodyweight_squats", "bodyweight squat", "bodyweight squats" -> {
                val caloriesPerRep = (0.32f + 0.45f) / 2f
                reps * caloriesPerRep
            }
            "pushup", "push-up", "push ups", "pushups" -> {
                val caloriesPerRep = (0.25f + 0.40f) / 2f
                reps * caloriesPerRep
            }
            else -> 0f
        }

        // Blend: primarily MET/time-based, but keep rep-based from being wildly off.
        // Take the max, so doing many reps quickly still shows meaningful calories.
        val calories = maxOf(timeBased, repBased)

        return calories.toInt().coerceAtLeast(0)
    }

    fun completeExercise() {
        // Stop the timer loop by pausing and clear transient pose state.
        _uiState.value = _uiState.value.copy(
            isPaused = true,
            poseLandmarks = null,
            poseInputWidth = null,
            poseInputHeight = null,
        )
    }

    fun buildWorkoutSession(
        username: String = "demo_user",
        muscleGroup: String = guessMuscleGroup(_uiState.value.exerciseName),
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): com.introidx.octagon.data.WorkoutSession {
        val elapsedMs = (SystemClock.elapsedRealtime() - startedAtRealtimeMs).coerceAtLeast(0L)
        val minutes = ((elapsedMs + 59_999L) / 60_000L).toInt().coerceAtLeast(1)

        return com.introidx.octagon.data.WorkoutSession(
            username = username,
            exerciseType = _uiState.value.exerciseName.ifBlank { "Exercise" },
            muscleGroup = muscleGroup,
            timeMinutes = minutes,
            reps = _uiState.value.reps,
            caloriesBurn = _uiState.value.calories,
            dateEpochMillis = nowEpochMillis,
        )
    }

    private fun guessMuscleGroup(exerciseName: String): String {
        return when (exerciseName.lowercase()) {
            "pushup", "push-up", "push ups", "pushups", "push ups" -> "Chest"
            "squat", "squats" -> "Legs"
            "plank" -> "Core"
            else -> "Full Body"
        }
    }
}
