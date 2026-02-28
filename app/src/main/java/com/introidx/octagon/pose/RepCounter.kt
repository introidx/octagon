package com.introidx.octagon.pose

import kotlin.math.max

/**
 * Very simple threshold-based rep counter.
 *
 * Contract:
 * - Feed it a single metric (e.g., elbow angle or knee angle) each frame.
 * - It increments reps when the motion crosses DOWN -> UP hysteresis.
 */
class RepCounter(
    private val downThreshold: Float,
    private val upThreshold: Float,
    private val minStableMs: Long = 120L,
) {

    enum class Phase { UNKNOWN, UP, DOWN }

    var reps: Int = 0
        private set

    var phase: Phase = Phase.UNKNOWN
        private set

    private var lastPhaseChangeMs: Long = 0L

    fun reset() {
        reps = 0
        phase = Phase.UNKNOWN
        lastPhaseChangeMs = 0L
    }

    fun update(metric: Float, nowMs: Long): Boolean {
        val target = when {
            metric <= downThreshold -> Phase.DOWN
            metric >= upThreshold -> Phase.UP
            else -> phase
        }

        if (target != phase) {
            val elapsed = max(0L, nowMs - lastPhaseChangeMs)
            if (phase == Phase.UNKNOWN || elapsed >= minStableMs) {
                val prev = phase
                phase = target
                lastPhaseChangeMs = nowMs

                if (prev == Phase.DOWN && target == Phase.UP) {
                    reps += 1
                    return true
                }
            }
        }

        return false
    }
}

