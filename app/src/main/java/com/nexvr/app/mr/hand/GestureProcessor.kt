package com.nexvr.app.mr.hand

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

data class GestureConfig(
    val pointerSmoothing: Float = 0.42f,
    val pinchEnterRatio: Float = 0.37f,
    val pinchReleaseRatio: Float = 0.49f,
    val openPalmHoldMs: Long = 450L,
    val clickCooldownMs: Long = 220L,
    val twoHandResizeEnabled: Boolean = true
)

/**
 * Pure-Kotlin gesture recognizer and pointer stabilizer operating on MediaPipe 21-landmark hands.
 * Implements EMA pointer smoothing, pre-pinch cursor damping, hysteresis pinch click/drag,
 * open-palm menu dwell, smart left/right hand priority, and two-hand pinch-to-resize.
 */
class GestureProcessor {

    private var smoothedX = 0.5f
    private var smoothedY = 0.5f
    private var hasPointer = false
    private var activePointerSide: HandSide? = null

    private var pinchingActive = false
    private var lastPinchStartMs = 0L
    private var prevPinchX = 0.5f
    private var prevPinchY = 0.5f

    private var openPalmStartMs = 0L
    private var openPalmCooldownUntilMs = 0L

    private var prevTwoHandDistance = 0f
    private var prevTwoHandMidX = 0.5f
    private var prevTwoHandMidY = 0.5f
    private var twoHandWasActive = false

    fun reset() {
        hasPointer = false
        activePointerSide = null
        pinchingActive = false
        openPalmStartMs = 0L
        twoHandWasActive = false
    }

    fun process(
        snapshot: HandTrackingSnapshot,
        timestampMs: Long,
        config: GestureConfig
    ): GestureState {
        val left = snapshot.leftHand
        val right = snapshot.rightHand

        // Two-hand pinch interaction: resize & reposition active window
        if (config.twoHandResizeEnabled && left != null && right != null &&
            left.isPinching && right.isPinching
        ) {
            val midX = (left.indexTip.x + right.indexTip.x) * 0.5f
            val midY = (left.indexTip.y + right.indexTip.y) * 0.5f
            val dist = hypot(
                left.indexTip.x - right.indexTip.x,
                left.indexTip.y - right.indexTip.y
            ).coerceAtLeast(0.04f)

            val scaleDelta: Float
            val dx: Float
            val dy: Float
            if (twoHandWasActive && prevTwoHandDistance > 0.01f) {
                scaleDelta = (dist / prevTwoHandDistance).coerceIn(0.88f, 1.14f)
                dx = midX - prevTwoHandMidX
                dy = midY - prevTwoHandMidY
            } else {
                scaleDelta = 1.0f
                dx = 0f
                dy = 0f
            }
            prevTwoHandDistance = dist
            prevTwoHandMidX = midX
            prevTwoHandMidY = midY
            twoHandWasActive = true
            pinchingActive = false
            openPalmStartMs = 0L

            return GestureState(
                pointerX = midX,
                pointerY = midY,
                pointerActive = true,
                dominantSide = HandSide.RIGHT,
                activeGesture = HandGestureType.TWO_HAND_RESIZE,
                twoHandActive = true,
                twoHandScaleDelta = scaleDelta,
                twoHandMidX = midX,
                twoHandMidY = midY,
                twoHandMidDeltaX = dx,
                twoHandMidDeltaY = dy
            )
        } else {
            twoHandWasActive = false
        }

        // Smart dominant-hand selection: prefer pinching hand, then actively pointing hand,
        // keeping ownership sticky so an idle secondary hand never steals focus.
        val dominant: TrackedHand? = selectDominantHand(left, right)

        if (dominant == null) {
            val wasPinching = pinchingActive
            pinchingActive = false
            activePointerSide = null
            openPalmStartMs = 0L
            return GestureState(
                pointerX = smoothedX,
                pointerY = smoothedY,
                pointerActive = false,
                activeGesture = HandGestureType.NONE,
                pinchJustReleased = wasPinching
            )
        }

        if (activePointerSide != dominant.side) {
            activePointerSide = dominant.side
            hasPointer = false
        }

        // Smooth pointer from index fingertip with pre-pinch stabilization
        val rawX = dominant.indexTip.x.coerceIn(0f, 1f)
        val rawY = dominant.indexTip.y.coerceIn(0f, 1f)
        if (!hasPointer) {
            smoothedX = rawX
            smoothedY = rawY
            hasPointer = true
        } else {
            val distMove = hypot(rawX - smoothedX, rawY - smoothedY)
            if (distMove > 0.0022f) {
                var alpha = config.pointerSmoothing.coerceIn(0.15f, 0.85f)
                // While thumb and index are closing for a click (before pinch lock engages),
                // damp sudden fingertip downward pull so the cursor stays on target.
                if (!pinchingActive && dominant.pinchRatio < config.pinchEnterRatio * 1.38f) {
                    alpha *= 0.28f
                }
                smoothedX += (rawX - smoothedX) * alpha
                smoothedY += (rawY - smoothedY) * alpha
            }
        }

        // Hysteresis pinch detection with accidental-click cooldown
        val wasPinching = pinchingActive
        val nextPinching = if (!wasPinching) {
            dominant.pinchRatio < config.pinchEnterRatio &&
                (timestampMs - lastPinchStartMs) >= config.clickCooldownMs
        } else {
            dominant.pinchRatio < config.pinchReleaseRatio
        }

        val pinchStarted = !wasPinching && nextPinching
        val pinchReleased = wasPinching && !nextPinching
        if (pinchStarted) {
            lastPinchStartMs = timestampMs
            prevPinchX = smoothedX
            prevPinchY = smoothedY
        }

        val dragDx: Float
        val dragDy: Float
        if (nextPinching && !pinchStarted) {
            dragDx = smoothedX - prevPinchX
            dragDy = smoothedY - prevPinchY
            prevPinchX = smoothedX
            prevPinchY = smoothedY
        } else {
            dragDx = 0f
            dragDy = 0f
        }
        pinchingActive = nextPinching

        // Open-palm menu dwell gesture (only when not pinching)
        var openPalmTriggered = false
        var openPalmProgress = 0f
        if (!nextPinching && dominant.isOpenPalm && timestampMs >= openPalmCooldownUntilMs) {
            if (openPalmStartMs == 0L) {
                openPalmStartMs = timestampMs
            }
            val elapsed = (timestampMs - openPalmStartMs).coerceAtLeast(0L)
            openPalmProgress = (elapsed.toFloat() / config.openPalmHoldMs.toFloat()).coerceIn(0f, 1f)
            if (elapsed >= config.openPalmHoldMs) {
                openPalmTriggered = true
                openPalmStartMs = 0L
                openPalmCooldownUntilMs = timestampMs + 1_100L
            }
        } else {
            openPalmStartMs = 0L
        }

        val gesture = when {
            nextPinching -> HandGestureType.PINCHING
            dominant.isOpenPalm -> HandGestureType.OPEN_PALM
            dominant.isPointing -> HandGestureType.POINTING
            else -> HandGestureType.POINTING
        }

        return GestureState(
            pointerX = smoothedX,
            pointerY = smoothedY,
            pointerActive = true,
            dominantSide = dominant.side,
            activeGesture = gesture,
            isPinching = nextPinching,
            pinchJustStarted = pinchStarted,
            pinchJustReleased = pinchReleased,
            dragDeltaX = dragDx,
            dragDeltaY = dragDy,
            openPalmMenuTriggered = openPalmTriggered,
            openPalmProgress = openPalmProgress
        )
    }

    private fun selectDominantHand(left: TrackedHand?, right: TrackedHand?): TrackedHand? {
        if (left == null) return right
        if (right == null) return left
        if (left.isPinching && !right.isPinching) return left
        if (right.isPinching && !left.isPinching) return right
        if (left.isPointing && !right.isPointing) return left
        if (right.isPointing && !left.isPointing) return right
        return if (activePointerSide == HandSide.LEFT) left else right
    }

    companion object {
        fun buildTrackedHand(
            side: HandSide,
            confidence: Float,
            landmarks: List<HandLandmarkPoint>,
            pinchThreshold: Float = 0.37f
        ): TrackedHand? {
            if (landmarks.size < 21) return null
            val wrist = landmarks[0]
            val thumbTip = landmarks[4]
            val indexPip = landmarks[6]
            val indexTip = landmarks[8]
            val middleMcp = landmarks[9]
            val middlePip = landmarks[10]
            val middleTip = landmarks[12]
            val ringPip = landmarks[14]
            val ringTip = landmarks[16]
            val pinkyPip = landmarks[18]
            val pinkyTip = landmarks[20]

            val handScale = hypot(middleMcp.x - wrist.x, middleMcp.y - wrist.y).coerceAtLeast(0.05f)
            val pinchDist = hypot(thumbTip.x - indexTip.x, thumbTip.y - indexTip.y)
            val pinchRatio = pinchDist / handScale

            val indexExt = dist(wrist, indexTip) > dist(wrist, indexPip) * 1.08f
            val middleExt = dist(wrist, middleTip) > dist(wrist, middlePip) * 1.08f
            val ringExt = dist(wrist, ringTip) > dist(wrist, ringPip) * 1.08f
            val pinkyExt = dist(wrist, pinkyTip) > dist(wrist, pinkyPip) * 1.08f

            val isPinching = pinchRatio < pinchThreshold
            val isOpenPalm = indexExt && middleExt && ringExt && pinkyExt && pinchRatio > pinchThreshold
            val isPointing = indexExt && !middleExt && !ringExt

            val palmCenter = HandLandmarkPoint(
                x = (wrist.x + landmarks[5].x + middleMcp.x + landmarks[17].x) * 0.25f,
                y = (wrist.y + landmarks[5].y + middleMcp.y + landmarks[17].y) * 0.25f,
                z = (wrist.z + landmarks[5].z + middleMcp.z + landmarks[17].z) * 0.25f
            )
            val angleDeg = atan2(middleMcp.y - wrist.y, middleMcp.x - wrist.x) * (180f / PI.toFloat())

            return TrackedHand(
                side = side,
                confidence = confidence,
                landmarks = landmarks,
                wrist = wrist,
                thumbTip = thumbTip,
                indexTip = indexTip,
                middleTip = middleTip,
                palmCenter = palmCenter,
                handScale = handScale,
                pinchRatio = pinchRatio,
                isPinching = isPinching,
                isOpenPalm = isOpenPalm,
                isPointing = isPointing,
                orientationDegrees = angleDeg
            )
        }

        private fun dist(a: HandLandmarkPoint, b: HandLandmarkPoint): Float =
            hypot(a.x - b.x, a.y - b.y)
    }
}
