package com.introidx.octagon.pose

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import androidx.annotation.VisibleForTesting
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult
import android.util.Log

class PoseLandmarkerHelper(
    val context: Context,
    val runningMode: RunningMode = RunningMode.LIVE_STREAM,
    val minPoseDetectionConfidence: Float = 0.5f,
    val minPosePresenceConfidence: Float = 0.5f,
    val minTrackingConfidence: Float = 0.5f,
    val currentDelegate: Int = DELEGATE_CPU,
    var poseLandmarkerListener: PoseLandmarkerListener? = null,
) {

    private var poseLandmarker: PoseLandmarker? = null
    private val yuvToRgbConverter: YuvToRgbConverter by lazy { YuvToRgbConverter() }

    init {
        setupPoseLandmarker()
    }

    fun setupPoseLandmarker() {
        val baseOptionsBuilder = BaseOptions.builder()
        when (currentDelegate) {
            DELEGATE_CPU -> baseOptionsBuilder.setDelegate(Delegate.CPU)
            DELEGATE_GPU -> {
                // GPU delegate not enabled in this project.
            }
        }

        // Validate the model exists in assets (avoid cryptic crashes).
        val modelAssetPath = "pose_landmarker_lite.task"
        try {
            context.assets.open(modelAssetPath).close()
        } catch (e: Exception) {
            poseLandmarkerListener?.onError(
                "Missing model asset '$modelAssetPath' in app/src/main/assets"
            )
            Log.e(TAG, "Model asset missing", e)
            poseLandmarker = null
            return
        }

        baseOptionsBuilder.setModelAssetPath(modelAssetPath)

        try {
            val optionsBuilder =
                PoseLandmarker.PoseLandmarkerOptions.builder()
                    .setBaseOptions(baseOptionsBuilder.build())
                    .setMinPoseDetectionConfidence(minPoseDetectionConfidence)
                    .setMinTrackingConfidence(minTrackingConfidence)
                    .setMinPosePresenceConfidence(minPosePresenceConfidence)
                    .setRunningMode(runningMode)

            if (runningMode == RunningMode.LIVE_STREAM) {
                optionsBuilder
                    .setResultListener(this::returnLivestreamResult)
                    .setErrorListener(this::returnLivestreamError)
            }

            poseLandmarker = PoseLandmarker.createFromOptions(context, optionsBuilder.build())
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Pose Landmarker failed to initialize", e)
            poseLandmarkerListener?.onError(
                e.message ?: "Pose Landmarker failed to initialize. See logs."
            )
            poseLandmarker = null
        } catch (e: RuntimeException) {
            Log.e(TAG, "Pose Landmarker failed to initialize", e)
            poseLandmarkerListener?.onError(
                e.message ?: "Pose Landmarker failed to initialize. See logs."
            )
            poseLandmarker = null
        }
    }

    fun detectLiveStream(imageProxy: ImageProxy, isFrontCamera: Boolean) {
        if (runningMode != RunningMode.LIVE_STREAM) {
            imageProxy.close()
            return
        }
        val frameTime = SystemClock.uptimeMillis()

        try {
            val landmarker = poseLandmarker
            if (landmarker == null) {
                // If init failed, just drop frames.
                return
            }

            // Convert from YUV_420_888 to an ARGB bitmap.
            val bitmapBuffer = Bitmap.createBitmap(
                imageProxy.width,
                imageProxy.height,
                Bitmap.Config.ARGB_8888
            )
            yuvToRgbConverter.yuvToRgb(imageProxy, bitmapBuffer)

            val matrix = Matrix().apply {
                postRotate(imageProxy.imageInfo.rotationDegrees.toFloat())
                if (isFrontCamera) {
                    postScale(
                        -1f,
                        1f,
                        bitmapBuffer.width / 2f,
                        bitmapBuffer.height / 2f
                    )
                }
            }

            val rotatedBitmap = Bitmap.createBitmap(
                bitmapBuffer,
                0,
                0,
                bitmapBuffer.width,
                bitmapBuffer.height,
                matrix,
                true
            )

            val mpImage = BitmapImageBuilder(rotatedBitmap).build()
            landmarker.detectAsync(mpImage, frameTime)
        } catch (t: Throwable) {
            Log.e(TAG, "Pose detection failed", t)
            poseLandmarkerListener?.onError(t.message ?: "Pose detection failed")
        } finally {
            imageProxy.close()
        }
    }

    @VisibleForTesting
    fun detectAsync(mpImage: MPImage, frameTime: Long) {
        poseLandmarker?.detectAsync(mpImage, frameTime)
    }

    private fun returnLivestreamResult(result: PoseLandmarkerResult, input: MPImage) {
        val finishTimeMs = SystemClock.uptimeMillis()
        val inferenceTime = finishTimeMs - result.timestampMs()

        poseLandmarkerListener?.onResults(
            ResultBundle(
                listOf(result),
                inferenceTime,
                input.height,
                input.width
            )
        )
    }

    private fun returnLivestreamError(error: RuntimeException) {
        poseLandmarkerListener?.onError(error.message ?: "An unknown error has occurred")
    }

    fun clear() {
        poseLandmarker?.close()
        poseLandmarker = null
    }

    interface PoseLandmarkerListener {
        fun onError(error: String)
        fun onResults(resultBundle: ResultBundle)
    }

    data class ResultBundle(
        val results: List<PoseLandmarkerResult>,
        val inferenceTime: Long,
        val inputImageHeight: Int,
        val inputImageWidth: Int,
    )

    companion object {
        const val DELEGATE_CPU = 0
        const val DELEGATE_GPU = 1
        private const val TAG = "PoseLandmarkerHelper"
    }
}
