package com.introidx.octagon.pose

import android.os.SystemClock
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Squat-specific rep counter.
 *
 * Goals (vs a single-metric angle threshold):
 * - Avoid false positives when a user does a high-knee / marching motion.
 * - Require hip to move down.
 * - Require both knees to flex together when facing the camera.
 * - Allow single-knee flex when the user is in a side pose (occluded leg).
 *
 * Landmarks use MediaPipe Pose indexes:
 * - L hip/knee/ankle: 23/25/27
 * - R hip/knee/ankle: 24/26/28
 */
class SquatRepCounter(
    private val startKneeAngleDeg: Float = 170f, // 180 ± ~10
    private val endKneeAngleDeg: Float = 100f,
    private val kneeSyncToleranceDeg: Float = 25f,
    private val minHipDropNorm: Float = 0.04f,
    private val minStableMs: Long = 140L,
    private val minRepIntervalMs: Long = 450L,
) {
    enum class Phase { UNKNOWN, STANDING, DOWN }

    var reps: Int = 0
        private set

    var phase: Phase = Phase.UNKNOWN
        private set

    /** For UI/debug: the metric we use for progress (avg knee angle of active legs). */
    var debugKneeAngleDeg: Float? = null
        private set

    private var standHipYBaseline: Float? = null
    private var lastPhaseChangeMs: Long = 0L
    private var lastRepMs: Long = 0L

    fun reset() {
        reps = 0
        phase = Phase.UNKNOWN
        debugKneeAngleDeg = null
        standHipYBaseline = null
        lastPhaseChangeMs = 0L
        lastRepMs = 0L
    }

    fun update(landmarks: List<NormalizedLandmark>, nowMs: Long = SystemClock.elapsedRealtime()): Boolean {
        val lHip = landmarks.getOrNull(23) ?: return false
        val lKnee = landmarks.getOrNull(25) ?: return false
        val lAnkle = landmarks.getOrNull(27) ?: return false
        val rHip = landmarks.getOrNull(24) ?: return false
        val rKnee = landmarks.getOrNull(26) ?: return false
        val rAnkle = landmarks.getOrNull(28) ?: return false

        val lKneeAngle = PoseMath.angleDegrees(lHip, lKnee, lAnkle)
        val rKneeAngle = PoseMath.angleDegrees(rHip, rKnee, rAnkle)

        val sidePose = isLikelySidePose(lHip, rHip, lKnee, rKnee, lAnkle, rAnkle)
        val kneeAngleMetric = if (sidePose) {
            // Use the more-flexed knee (smaller angle) as the active leg in side view.
            min(lKneeAngle, rKneeAngle)
        } else {
            PoseMath.avg(lKneeAngle, rKneeAngle)
        }
        debugKneeAngleDeg = kneeAngleMetric

        // Standing baseline hip Y: average hips when we believe user is standing.
        val hipY = (lHip.y() + rHip.y()) / 2f
        val isStandingNow = kneeAngleMetric >= startKneeAngleDeg

        if (isStandingNow) {
            // Slowly adapt baseline to camera/user drift. (Small EMA.)
            standHipYBaseline = standHipYBaseline?.let { prev -> prev + 0.08f * (hipY - prev) } ?: hipY
        }

        // Hip drop = hips moved down (in normalized image coordinates Y increases downward).
        val baseline = standHipYBaseline
        val hipDrop = if (baseline != null) (hipY - baseline) else 0f

        // Bilateral knee folding requirement (front view only).
        val kneesFoldTogetherOk = if (sidePose) {
            true
        } else {
            (lKneeAngle <= startKneeAngleDeg && rKneeAngle <= startKneeAngleDeg) &&
                abs(lKneeAngle - rKneeAngle) <= kneeSyncToleranceDeg
        }

        // Don’t allow DOWN unless hips actually go down a bit.
        val hipDropOk = hipDrop >= minHipDropNorm

        // Phase transitions with hysteresis + stability.
        val target = when {
            kneeAngleMetric <= endKneeAngleDeg && hipDropOk && kneesFoldTogetherOk -> Phase.DOWN
            kneeAngleMetric >= startKneeAngleDeg -> Phase.STANDING
            else -> phase
        }

        if (target != phase) {
            val elapsed = max(0L, nowMs - lastPhaseChangeMs)
            if (phase == Phase.UNKNOWN || elapsed >= minStableMs) {
                val prev = phase
                phase = target
                lastPhaseChangeMs = nowMs

                // Count a rep when we return to STANDING from DOWN.
                if (prev == Phase.DOWN && target == Phase.STANDING) {
                    val sinceLastRep = nowMs - lastRepMs
                    if (sinceLastRep >= minRepIntervalMs) {
                        reps += 1
                        lastRepMs = nowMs
                        return true
                    }
                }
            }
        }

        return false
    }

    private fun isLikelySidePose(
        lHip: NormalizedLandmark,
        rHip: NormalizedLandmark,
        lKnee: NormalizedLandmark,
        rKnee: NormalizedLandmark,
        lAnkle: NormalizedLandmark,
        rAnkle: NormalizedLandmark,
    ): Boolean {
        // Heuristic: in side view, left/right joints project close together in X.
        val hipDx = abs(lHip.x() - rHip.x())
        val kneeDx = abs(lKnee.x() - rKnee.x())
        val ankleDx = abs(lAnkle.x() - rAnkle.x())

        // If most segments overlap significantly, we’re likely in a side pose.
        val overlapCount = listOf(hipDx, kneeDx, ankleDx).count { it < 0.08f }
        return overlapCount >= 2
    }
}

