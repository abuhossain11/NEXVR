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
import kotlin.math.abs

class HandTrackingEngine(context: Context) {

    private val appContext = context.applicationContext
    private val _snapshot = MutableStateFlow(HandTrackingSnapshot())
    val snapshot: StateFlow<HandTrackingSnapshot> = _snapshot.asStateFlow()

    @Volatile
    var pinchThreshold: Float = 0.36f

    @Volatile
    var enabled: Boolean = true

    @Volatile
    var saveBatteryMode: Boolean = false

    @Volatile
    var aspectScaleX: Float = 1.0f

    @Volatile
    var aspectScaleY: Float = 1.0f

    @Volatile
    var previewAspectRatio: Float = 16f / 9f

    @Volatile
    var analysisAspectRatio: Float = 16f / 9f

    @Volatile
    var passthroughZoom: Float = 1.0f

    @Volatile
    var lensOpticalScale: Float = 1.0f

    @Volatile
    var passthroughOffsetX: Float = 0.0f

    @Volatile
    var passthroughOffsetY: Float = 0.0f

    @Volatile
    var mirrorHandX: Boolean = false

    @Volatile
    var cameraFlip180: Boolean = false

    private var handLandmarker: HandLandmarker? = null
    private var activeDelegateName = "CPU"
    private val isReleased = AtomicBoolean(false)
    private var lastFrameTimestampMs = 0L

    // Triple-buffered bitmap ring so MediaPipe async graph never reads a bitmap mid-overwrite
    private val bitmapRing = arrayOfNulls<Bitmap>(3)
    private var ringSlot = 0

    // Per-hand velocity-adaptive EMA landmark filter & transient drop coast state
    private val smoothedLeftLandmarks = ArrayList<HandLandmarkPoint>(21)
    private val smoothedRightLandmarks = ArrayList<HandLandmarkPoint>(21)
    private var lastLeftSeenMs = 0L
    private var lastRightSeenMs = 0L
    private var lastHeldLeft: TrackedHand? = null
    private var lastHeldRight: TrackedHand? = null

    init {
        initializeLandmarker()
    }

    private fun initializeLandmarker() {
        // Prefer CPU (XNNPACK) first for rock-solid compatibility alongside CameraX + GLES3;
        // fall back to GPU if needed. Previously GPU could fail async in ErrorListener without fallback.
        val created = tryCreateLandmarker(Delegate.CPU)?.also {
            activeDelegateName = "MediaPipe CPU"
        } ?: tryCreateLandmarker(Delegate.GPU)?.also {
            activeDelegateName = "MediaPipe GPU"
        }

        handLandmarker = created
        if (created == null) {
            _snapshot.update {
                it.copy(
                    activeDelegate = "Unavailable",
                    isAvailable = false,
                    errorMessage = "Hand tracking unavailable on this device; Gaze & Button fallback active."
                )
            }
        } else {
            _snapshot.update {
                it.copy(
                    activeDelegate = activeDelegateName,
                    isAvailable = true,
                    errorMessage = null
                )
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
                .setMinHandDetectionConfidence(0.28f)
                .setMinHandPresenceConfidence(0.28f)
                .setMinTrackingConfidence(0.28f)
                .setResultListener { result, inputImage ->
                    onLandmarkerResult(result, inputImage)
                }
                .setErrorListener { error ->
                    if (delegate == Delegate.GPU && !isReleased.get()) {
                        try {
                            handLandmarker?.close()
                        } catch (_: Throwable) {
                        }
                        val cpuFallback = tryCreateLandmarker(Delegate.CPU)
                        if (cpuFallback != null) {
                            handLandmarker = cpuFallback
                            activeDelegateName = "MediaPipe CPU"
                            _snapshot.update {
                                it.copy(activeDelegate = "MediaPipe CPU", isAvailable = true, errorMessage = null)
                            }
                            return@setErrorListener
                        }
                    }
                    _snapshot.update {
                        it.copy(
                            isAvailable = handLandmarker != null,
                            errorMessage = error.message ?: "Hand tracking inference error"
                        )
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
            val minGapMs = if (saveBatteryMode) 45L else 0L
            if (minGapMs > 0L && nowMs - lastFrameTimestampMs < minGapMs) return
            // MediaPipe LIVE_STREAM requires strictly monotonic timestamps
            val frameTs = maxOf(nowMs, lastFrameTimestampMs + 1L)
            lastFrameTimestampMs = frameTs

            val rawRot = imageProxy.imageInfo.rotationDegrees
            val rot = if (cameraFlip180) (rawRot + 180) % 360 else rawRot
            val uprightW = if (rot == 90 || rot == 270) imageProxy.height else imageProxy.width
            val uprightH = if (rot == 90 || rot == 270) imageProxy.width else imageProxy.height
            if (uprightW > 0 && uprightH > 0) {
                analysisAspectRatio = uprightW.toFloat() / uprightH.toFloat()
            }

            val bitmap = extractRgbaBitmap(imageProxy) ?: return
            val mpImage = BitmapImageBuilder(bitmap).build()
            val imageOptions = ImageProcessingOptions.builder()
                .setRotationDegrees(rot)
                .build()

            landmarker.detectAsync(mpImage, imageOptions, frameTs)
        } catch (_: Throwable) {
            // Keep camera stream running cleanly if a transient frame fails
        } finally {
            imageProxy.close()
        }
    }

    private var rowCopyScratch: ByteArray? = null

    private fun extractRgbaBitmap(imageProxy: ImageProxy): Bitmap? {
        val plane = imageProxy.planes.firstOrNull() ?: return null
        val width = imageProxy.width
        val height = imageProxy.height
        if (width <= 0 || height <= 0) return null
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride

        if (pixelStride != 4) {
            return imageProxy.toBitmap()
        }

        val slot = ringSlot
        ringSlot = (ringSlot + 1) % bitmapRing.size
        val bmp = bitmapRing[slot]?.takeIf { it.width == width && it.height == height }
            ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                bitmapRing[slot] = it
            }
        val buffer = plane.buffer
        buffer.rewind()

        val packedRowBytes = width * 4
        if (rowStride == packedRowBytes) {
            bmp.copyPixelsFromBuffer(buffer)
            return bmp
        }

        // Copy padded RGBA rows into tightly packed scratch array without per-frame Bitmap allocations
        val totalPacked = packedRowBytes * height
        val scratch = rowCopyScratch?.takeIf { it.size == totalPacked }
            ?: ByteArray(totalPacked).also { rowCopyScratch = it }
        val dup = buffer.duplicate()
        for (row in 0 until height) {
            val srcOffset = row * rowStride
            if (srcOffset + packedRowBytes > dup.limit()) break
            dup.position(srcOffset)
            dup.get(scratch, row * packedRowBytes, packedRowBytes)
        }
        bmp.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(scratch))
        return bmp
    }

    /**
     * Maps raw MediaPipe normalized coordinates into eye-viewport normalized coordinates matching
     * the OpenGL passthrough aspect crop, zoom, lens distance scaling, and alignment offsets.
     */
    private fun mapCameraToViewport(rawX: Float, rawY: Float): Pair<Float, Float> {
        val cx = if (mirrorHandX) 1f - rawX else rawX

        var normX = cx
        var normY = rawY
        val pAspect = previewAspectRatio.coerceAtLeast(0.5f)
        val aAspect = analysisAspectRatio.coerceAtLeast(0.5f)
        if (abs(pAspect - aAspect) > 0.04f) {
            if (pAspect > aAspect) {
                val cropScaleY = aAspect / pAspect
                normY = ((rawY - 0.5f) / cropScaleY) + 0.5f
            } else {
                val cropScaleX = pAspect / aAspect
                normX = ((cx - 0.5f) / cropScaleX) + 0.5f
            }
        }

        val sx = aspectScaleX.coerceAtLeast(0.25f)
        val sy = aspectScaleY.coerceAtLeast(0.25f)
        val zoom = (passthroughZoom * lensOpticalScale).coerceAtLeast(0.85f)
        val vx = ((normX - 0.5f - passthroughOffsetX) * zoom / sx) + 0.5f
        val vy = ((normY - 0.5f + passthroughOffsetY) * zoom / sy) + 0.5f
        return vx.coerceIn(-0.12f, 1.12f) to vy.coerceIn(-0.12f, 1.12f)
    }

    private fun smoothLandmarks(
        side: HandSide,
        raw: List<HandLandmarkPoint>
    ): List<HandLandmarkPoint> {
        val state = if (side == HandSide.LEFT) smoothedLeftLandmarks else smoothedRightLandmarks
        if (state.size != raw.size) {
            state.clear()
            state.addAll(raw)
            return raw
        }
        val smoothed = ArrayList<HandLandmarkPoint>(raw.size)
        for (i in raw.indices) {
            val prev = state[i]
            val cur = raw[i]
            val dx = cur.x - prev.x
            val dy = cur.y - prev.y
            val dist = kotlin.math.hypot(dx, dy)
            // Adaptive One-Euro-style alpha: rock-solid when still (~0.24), fast response on swipes (~0.78)
            val alpha = if (dist < 0.002f) {
                0.22f
            } else {
                (0.26f + dist * 6.5f).coerceIn(0.26f, 0.80f)
            }
            val pt = HandLandmarkPoint(
                x = prev.x + dx * alpha,
                y = prev.y + dy * alpha,
                z = prev.z + (cur.z - prev.z) * alpha
            )
            state[i] = pt
            smoothed.add(pt)
        }
        return smoothed
    }

    private fun onLandmarkerResult(result: HandLandmarkerResult, inputImage: MPImage) {
        if (isReleased.get()) return
        val nowMs = SystemClock.uptimeMillis()
        val inferenceMs = (nowMs - result.timestampMs()).coerceAtLeast(0L)

        var leftHand: TrackedHand? = null
        var rightHand: TrackedHand? = null

        val allLandmarks = result.landmarks()
        val allHandedness = result.handednesses()

        val candidates = mutableListOf<Pair<HandSide, TrackedHand>>()

        for (i in allLandmarks.indices) {
            val rawLandmarks = allLandmarks[i]
            val category = allHandedness.getOrNull(i)?.firstOrNull()
            val rawLabel = category?.categoryName().orEmpty()
            val confidence = category?.score() ?: 0.75f
            if (confidence < 0.28f) continue

            val mappedPoints = rawLandmarks.map { lm ->
                val (vx, vy) = mapCameraToViewport(lm.x(), lm.y())
                HandLandmarkPoint(x = vx, y = vy, z = lm.z())
            }

            // On a non-mirrored rear camera facing away from the viewer, resolve consistent Left/Right
            val side = when {
                rawLabel.equals("Left", ignoreCase = true) -> HandSide.LEFT
                rawLabel.equals("Right", ignoreCase = true) -> HandSide.RIGHT
                else -> if ((mappedPoints.firstOrNull()?.x ?: 0.5f) < 0.5f) HandSide.LEFT else HandSide.RIGHT
            }

            val smoothedPoints = smoothLandmarks(side, mappedPoints)

            val tracked = GestureProcessor.buildTrackedHand(
                side = side,
                confidence = confidence,
                landmarks = smoothedPoints,
                pinchThreshold = pinchThreshold
            ) ?: continue

            if (tracked.palmCenter.x !in -0.10f..1.10f || tracked.palmCenter.y !in -0.10f..1.10f) {
                continue
            }

            candidates.add(side to tracked)
        }

        // When two hands are visible, assign consistently by screen side (left = LEFT, right = RIGHT)
        if (candidates.size == 2) {
            val sorted = candidates.sortedBy { it.second.palmCenter.x }
            leftHand = sorted[0].second.copy(side = HandSide.LEFT)
            rightHand = sorted[1].second.copy(side = HandSide.RIGHT)
        } else if (candidates.size == 1) {
            val (side, hand) = candidates[0]
            if (side == HandSide.LEFT) leftHand = hand else rightHand = hand
        }

        // Transient drop-coast protection (160ms) so flickering frames never blink LH/RH or abort pinches
        if (leftHand != null) {
            lastLeftSeenMs = nowMs
            lastHeldLeft = leftHand
        } else if (nowMs - lastLeftSeenMs <= 160L) {
            leftHand = lastHeldLeft
        } else {
            smoothedLeftLandmarks.clear()
            lastHeldLeft = null
        }

        if (rightHand != null) {
            lastRightSeenMs = nowMs
            lastHeldRight = rightHand
        } else if (nowMs - lastRightSeenMs <= 160L) {
            rightHand = lastHeldRight
        } else {
            smoothedRightLandmarks.clear()
            lastHeldRight = null
        }

        _snapshot.value = HandTrackingSnapshot(
            leftHand = leftHand,
            rightHand = rightHand,
            activeDelegate = activeDelegateName,
            inferenceTimeMs = inferenceMs,
            isAvailable = true,
            errorMessage = null
        )
    }

    fun clearHands() {
        smoothedLeftLandmarks.clear()
        smoothedRightLandmarks.clear()
        lastHeldLeft = null
        lastHeldRight = null
        _snapshot.update { it.copy(leftHand = null, rightHand = null, inferenceTimeMs = 0L) }
    }

    fun release() {
        if (isReleased.compareAndSet(false, true)) {
            try {
                handLandmarker?.close()
            } catch (_: Throwable) {
            }
            handLandmarker = null
            for (i in bitmapRing.indices) bitmapRing[i] = null
        }
    }

    companion object {
        private const val MODEL_ASSET = "hand_landmarker.task"
    }
}
