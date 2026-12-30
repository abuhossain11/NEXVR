package com.nexvr.app.mr.hand

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.ImageProcessingOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicBoolean

class HandTrackingEngine(context: Context) {

    private val appContext = context.applicationContext
    private val _snapshot = MutableStateFlow(HandTrackingSnapshot())
    val snapshot: StateFlow<HandTrackingSnapshot> = _snapshot.asStateFlow()

    @Volatile
    var pinchThreshold: Float = 0.36f

    @Volatile
    var enabled: Boolean = true

    private var handLandmarker: HandLandmarker? = null
    private var activeDelegateName = "CPU"
    private val isReleased = AtomicBoolean(false)
    private var lastFrameTimestampMs = 0L

    private var reusableBitmap: Bitmap? = null

    init {
        initializeLandmarker()
    }

    private fun initializeLandmarker() {
        val created = tryCreateLandmarker(Delegate.GPU)?.also {
            activeDelegateName = "MediaPipe GPU"
        } ?: tryCreateLandmarker(Delegate.CPU)?.also {
            activeDelegateName = "MediaPipe CPU"
        }

        handLandmarker = created
        if (created == null) {
            _snapshot.update {
                it.copy(
                    activeDelegate = "Unavailable",
                    errorMessage = "Unable to initialize MediaPipe Hand Landmarker model."
                )
            }
        } else {
            _snapshot.update {
                it.copy(activeDelegate = activeDelegateName, errorMessage = null)
            }
        }
    }

    private fun tryCreateLandmarker(delegate: Delegate): HandLandmarker? {
        return try {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath(MODEL_ASSET)
                .setDelegate(delegate)
                .build()

            val options = HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setNumHands(2)
                .setMinHandDetectionConfidence(0.55f)
                .setMinHandPresenceConfidence(0.55f)
                .setMinTrackingConfidence(0.55f)
                .setResultListener { result, inputImage ->
                    onLandmarkerResult(result, inputImage)
                }
                .setErrorListener { error ->
                    _snapshot.update {
                        it.copy(errorMessage = error.message ?: "Hand tracking inference error")
                    }
                }
                .build()

            HandLandmarker.createFromOptions(appContext, options)
        } catch (_: Throwable) {
            null
        }
    }

    fun analyzeFrame(imageProxy: ImageProxy) {
        try {
            if (isReleased.get() || !enabled) {
                if (!enabled) {
                    _snapshot.update {
                        it.copy(leftHand = null, rightHand = null, inferenceTimeMs = 0L)
                    }
                }
                return
            }
            val landmarker = handLandmarker ?: return

            val nowMs = SystemClock.uptimeMillis()
            if (nowMs <= lastFrameTimestampMs) return
            lastFrameTimestampMs = nowMs

            val bitmap = extractRgbaBitmap(imageProxy) ?: return
            val mpImage = BitmapImageBuilder(bitmap).build()
            val imageOptions = ImageProcessingOptions.builder()
                .setRotationDegrees(imageProxy.imageInfo.rotationDegrees)
                .build()

            landmarker.detectAsync(mpImage, imageOptions, nowMs)
        } catch (_: Throwable) {
            // Avoid crashing camera executor on transient frame errors
        } finally {
            imageProxy.close()
        }
    }

    private fun extractRgbaBitmap(imageProxy: ImageProxy): Bitmap? {
        val plane = imageProxy.planes.firstOrNull() ?: return null
        val width = imageProxy.width
        val height = imageProxy.height
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride

        return if (pixelStride == 4 && rowStride == width * 4) {
            val bmp = reusableBitmap?.takeIf { it.width == width && it.height == height }
                ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                    reusableBitmap = it
                }
            val buffer = plane.buffer
            buffer.rewind()
            bmp.copyPixelsFromBuffer(buffer)
            bmp
        } else {
            imageProxy.toBitmap()
        }
    }

    private fun onLandmarkerResult(result: HandLandmarkerResult, inputImage: MPImage) {
        if (isReleased.get()) return
        val inferenceMs = (SystemClock.uptimeMillis() - result.timestampMs()).coerceAtLeast(0L)

        var leftHand: TrackedHand? = null
        var rightHand: TrackedHand? = null

        val allLandmarks = result.landmarks()
        val allHandedness = result.handednesses()

        for (i in allLandmarks.indices) {
            val rawLandmarks = allLandmarks[i]
            val points = rawLandmarks.map { lm ->
                HandLandmarkPoint(x = lm.x(), y = lm.y(), z = lm.z())
            }
            val category = allHandedness.getOrNull(i)?.firstOrNull()
            val rawLabel = category?.categoryName().orEmpty()
            val confidence = category?.score() ?: 0.8f

            val side = when {
                rawLabel.equals("Left", ignoreCase = true) -> HandSide.LEFT
                rawLabel.equals("Right", ignoreCase = true) -> HandSide.RIGHT
                leftHand == null -> HandSide.LEFT
                else -> HandSide.RIGHT
            }

            val tracked = GestureProcessor.buildTrackedHand(
                side = side,
                confidence = confidence,
                landmarks = points,
                pinchThreshold = pinchThreshold
            ) ?: continue

            if (side == HandSide.LEFT && leftHand == null) {
                leftHand = tracked
            } else if (side == HandSide.RIGHT && rightHand == null) {
                rightHand = tracked
            } else if (leftHand == null) {
                leftHand = tracked.copy(side = HandSide.LEFT)
            } else if (rightHand == null) {
                rightHand = tracked.copy(side = HandSide.RIGHT)
            }
        }

        _snapshot.value = HandTrackingSnapshot(
            leftHand = leftHand,
            rightHand = rightHand,
            activeDelegate = activeDelegateName,
            inferenceTimeMs = inferenceMs,
            errorMessage = null
        )
    }

    fun release() {
        if (isReleased.compareAndSet(false, true)) {
            try {
                handLandmarker?.close()
            } catch (_: Throwable) {
            }
            handLandmarker = null
            reusableBitmap = null
        }
    }

    companion object {
        private const val MODEL_ASSET = "hand_landmarker.task"
    }
}
