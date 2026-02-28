package com.introidx.octagon.ui.activity

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark

@Composable
fun PoseOverlay(
    landmarks: List<NormalizedLandmark>?,
    modifier: Modifier = Modifier,
    lineColor: Color = Color(0xFF00C853),
    pointColor: Color = Color(0xFFFF5252),
    inputImageWidth: Int? = null,
    inputImageHeight: Int? = null,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val lms = landmarks ?: return@Canvas

        val iw = inputImageWidth ?: 0
        val ih = inputImageHeight ?: 0

        // Map from normalized landmark coords (0..1 in input image space) into this canvas.
        // We use "centerInside" fit math so points stay in-bounds even if PreviewView letterboxes.
        val viewW = size.width
        val viewH = size.height

        val (scale, dx, dy) = if (iw > 0 && ih > 0) {
            val imageAspect = iw.toFloat() / ih.toFloat()
            val viewAspect = viewW / viewH
            if (imageAspect > viewAspect) {
                // Image is wider -> fit width, letterbox top/bottom
                val s = viewW
                val fittedH = viewW / imageAspect
                Triple(s, 0f, (viewH - fittedH) / 2f)
            } else {
                // Image is taller -> fit height, letterbox left/right
                val s = viewH
                val fittedW = viewH * imageAspect
                Triple(s, (viewW - fittedW) / 2f, 0f)
            }
        } else {
            // Fallback: assume normalized directly maps to view.
            Triple(0f, 0f, 0f)
        }

        fun map(lm: NormalizedLandmark): Offset {
            val nx = lm.x().coerceIn(0f, 1f)
            val ny = lm.y().coerceIn(0f, 1f)

            if (iw > 0 && ih > 0) {
                val imageAspect = iw.toFloat() / ih.toFloat()
                val viewAspect = viewW / viewH
                return if (imageAspect > viewAspect) {
                    // fit width
                    val fittedH = viewW / imageAspect
                    Offset(nx * viewW, dy + ny * fittedH)
                } else {
                    // fit height
                    val fittedW = viewH * imageAspect
                    Offset(dx + nx * fittedW, ny * viewH)
                }
            }

            return Offset(nx * viewW, ny * viewH)
        }

        fun p(i: Int): Offset? = lms.getOrNull(i)?.let { map(it) }

        fun line(a: Int, b: Int) {
            val pa = p(a) ?: return
            val pb = p(b) ?: return
            drawLine(
                color = lineColor,
                start = pa,
                end = pb,
                strokeWidth = 6f,
                cap = StrokeCap.Round
            )
        }

        clipRect {
            // A lightweight pose skeleton set.
            line(11, 12)
            line(23, 24)

            line(11, 13)
            line(13, 15)

            line(12, 14)
            line(14, 16)

            line(11, 23)
            line(12, 24)
            line(11, 24)
            line(12, 23)

            line(23, 25)
            line(25, 27)

            line(24, 26)
            line(26, 28)

            val stroke = Stroke(width = 5f)
            val pointRadius = 6f
            val keypoints = intArrayOf(
                0,
                11, 12, 13, 14, 15, 16,
                23, 24, 25, 26, 27, 28
            )
            keypoints.forEach { idx ->
                val pt = p(idx) ?: return@forEach
                drawCircle(color = pointColor, radius = pointRadius, center = pt)
                drawCircle(color = Color.White, radius = pointRadius, center = pt, style = stroke)
            }
        }
    }
}
