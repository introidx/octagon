package com.introidx.octagon.pose

import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import kotlin.math.acos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object PoseMath {

    /**
     * Returns the angle ABC in degrees where A,B,C are points.
     */
    fun angleDegrees(a: NormalizedLandmark, b: NormalizedLandmark, c: NormalizedLandmark): Float {
        val bax = a.x() - b.x()
        val bay = a.y() - b.y()
        val bcx = c.x() - b.x()
        val bcy = c.y() - b.y()

        val dot = (bax * bcx + bay * bcy)
        val magBA = sqrt(bax * bax + bay * bay)
        val magBC = sqrt(bcx * bcx + bcy * bcy)

        val denom = max(1e-6f, (magBA * magBC))
        val cos = (dot / denom).coerceIn(-1f, 1f)
        return (acos(cos) * (180f / Math.PI.toFloat()))
    }

    fun avg(a: Float, b: Float) = (a + b) / 2f

    fun clamp01(v: Float) = min(1f, max(0f, v))
}

