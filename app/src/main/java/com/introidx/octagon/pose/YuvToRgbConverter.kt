package com.introidx.octagon.pose

import android.graphics.Bitmap
import androidx.camera.core.ImageProxy

/**
 * YUV_420_888 -> ARGB_8888 converter for CameraX [ImageProxy] without extra dependencies.
 */
class YuvToRgbConverter {

    fun yuvToRgb(image: ImageProxy, output: Bitmap) {
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val width = image.width
        val height = image.height

        val yBuffer = yPlane.buffer
        val uBuffer = uPlane.buffer
        val vBuffer = vPlane.buffer

        val yRowStride = yPlane.rowStride
        val uRowStride = uPlane.rowStride
        val vRowStride = vPlane.rowStride

        val uPixelStride = uPlane.pixelStride
        val vPixelStride = vPlane.pixelStride

        val out = IntArray(width * height)

        var outIndex = 0
        for (row in 0 until height) {
            val yRowOffset = row * yRowStride
            val uRowOffset = (row / 2) * uRowStride
            val vRowOffset = (row / 2) * vRowStride
            for (col in 0 until width) {
                val yIndex = yRowOffset + col
                val uvIndex = uRowOffset + (col / 2) * uPixelStride

                val y = (yBuffer.get(yIndex).toInt() and 0xFF)
                val u = (uBuffer.get(uvIndex).toInt() and 0xFF)
                val v = (vBuffer.get(vRowOffset + (col / 2) * vPixelStride).toInt() and 0xFF)

                out[outIndex++] = yuvToArgb(y, u, v)
            }
        }

        output.copyPixelsFromBuffer(java.nio.IntBuffer.wrap(out))
    }

    private fun yuvToArgb(y: Int, u: Int, v: Int): Int {
        val c = y - 16
        val d = u - 128
        val e = v - 128

        var r = (298 * c + 409 * e + 128) shr 8
        var g = (298 * c - 100 * d - 208 * e + 128) shr 8
        var b = (298 * c + 516 * d + 128) shr 8

        r = r.coerceIn(0, 255)
        g = g.coerceIn(0, 255)
        b = b.coerceIn(0, 255)

        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}

