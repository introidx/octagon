package com.introidx.octagon.pose

import android.os.SystemClock
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Pushup-specific rep counter.
 *
 * Rules implemented:
 * - Start (UP) when elbow angle is ~180° (configurable with a threshold).
 * - Bottom (DOWN) when elbow angle is <= ~100-90°.
 * - Require head to go down (depth) to qualify a DOWN.
 *
 * MediaPipe Pose indexes used:
 * - L shoulder/elbow/wrist: 11/13/15
 * - R shoulder/elbow/wrist: 12/14/16
 * - Nose: 0
 */
class PushupRepCounter(
    private val startElbowAngleDeg: Float = 170f, // 180 ± ~10
    private val endElbowAngleDeg: Float = 100f,
    private val elbowSyncToleranceDeg: Float = 28f,
    private val minHeadDropNorm: Float = 0.03f,
    private val minStableMs: Long = 140L,
    private val minRepIntervalMs: Long = 450L,
) {
    enum class Phase { UNKNOWN, UP, DOWN }

    var reps: Int = 0
        private set

    var phase: Phase = Phase.UNKNOWN
        private set

    /** Debug metric for UI: usually avg elbow angle (or min in side/occlusion cases). */
    var debugElbowAngleDeg: Float? = null
        private set

    private var upHeadYBaseline: Float? = null
    private var lastPhaseChangeMs: Long = 0L
    private var lastRepMs: Long = 0L

    fun reset() {
        reps = 0
        phase = Phase.UNKNOWN
        debugElbowAngleDeg = null
        upHeadYBaseline = null
        lastPhaseChangeMs = 0L
        lastRepMs = 0L
    }

    fun update(landmarks: List<NormalizedLandmark>, nowMs: Long = SystemClock.elapsedRealtime()): Boolean {
        val lShoulder = landmarks.getOrNull(11) ?: return false
        val lElbow = landmarks.getOrNull(13) ?: return false
        val lWrist = landmarks.getOrNull(15) ?: return false
        val rShoulder = landmarks.getOrNull(12) ?: return false
        val rElbow = landmarks.getOrNull(14) ?: return false
        val rWrist = landmarks.getOrNull(16) ?: return false
        val nose = landmarks.getOrNull(0) ?: return false

        val lElbowAngle = PoseMath.angleDegrees(lShoulder, lElbow, lWrist)
        val rElbowAngle = PoseMath.angleDegrees(rShoulder, rElbow, rWrist)

        // If one arm is occluded or user turns sideways, one elbow angle may be noisy.
        // Use avg when similar, otherwise bias toward the more-flexed arm (smaller angle).
        val elbowsAreInSync = abs(lElbowAngle - rElbowAngle) <= elbowSyncToleranceDeg
        val elbowMetric = if (elbowsAreInSync) PoseMath.avg(lElbowAngle, rElbowAngle) else min(lElbowAngle, rElbowAngle)
        debugElbowAngleDeg = elbowMetric

        val isUpNow = elbowMetric >= startElbowAngleDeg

        // Maintain an UP baseline for head Y so we can measure head drop.
        val headY = nose.y()
        if (isUpNow) {
            upHeadYBaseline = upHeadYBaseline?.let { prev -> prev + 0.10f * (headY - prev) } ?: headY
        }

        val baseline = upHeadYBaseline
        val headDrop = if (baseline != null) (headY - baseline) else 0f
        val headDropOk = headDrop >= minHeadDropNorm

        val target = when {
            elbowMetric <= endElbowAngleDeg && headDropOk -> Phase.DOWN
            elbowMetric >= startElbowAngleDeg -> Phase.UP
            else -> phase
        }

        if (target != phase) {
            val elapsed = max(0L, nowMs - lastPhaseChangeMs)
            if (phase == Phase.UNKNOWN || elapsed >= minStableMs) {
                val prev = phase
                phase = target
                lastPhaseChangeMs = nowMs

                // Count rep on DOWN -> UP.
                if (prev == Phase.DOWN && target == Phase.UP) {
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
}

