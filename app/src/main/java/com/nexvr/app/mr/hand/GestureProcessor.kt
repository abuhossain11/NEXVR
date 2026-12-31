package com.nexvr.app.mr.hand

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

data class GestureConfig(
    val pointerSmoothing: Float = 0.42f,
    val pinchEnterRatio: Float = 0.36f,
    val pinchReleaseRatio: Float = 0.48f,
    val openPalmHoldMs: Long = 450L,
    val openPalmMenuEnabled: Boolean = true,
    val clickCooldownMs: Long = 320L,
    val minPinchConfirmFrames: Int = 1,
    val gazeFallbackEnabled: Boolean = false,
    val gazeAutoDwellClickEnabled: Boolean = false,
    val requireOpenBeforePinch: Boolean = false,
    val gazeDwellMs: Long = 1150L,
    val twoHandResizeEnabled: Boolean = true
)

/**
 * Pure-Kotlin gesture recognizer and pointer stabilizer operating on MediaPipe 21-landmark hands
 * with automatic Gaze Reticle + Dwell/External-Click fallback when hands are absent or unavailable.
 */
class GestureProcessor {

    private var smoothedX = 0.5f
    private var smoothedY = 0.5f
    private var hasPointer = false
    private var activePointerSide: HandSide? = null

    private var pinchingActive = false
    private var pinchCandidateFrames = 0
    private var sawOpenSinceAppear = true
    private var lastPinchStartMs = 0L
    private var prevPinchX = 0.5f
    private var prevPinchY = 0.5f

    private var openPalmStartMs = 0L
    private var openPalmCooldownUntilMs = 0L
    private var prevFrameX = 0.5f
    private var prevFrameY = 0.5f
    private var prevFrameTimestampMs = 0L

    private var prevTwoHandDistance = 0f
    private var prevTwoHandMidX = 0.5f
    private var prevTwoHandMidY = 0.5f
    private var twoHandWasActive = false

    // Gaze fallback dwell state (tracks head gaze stability when no hand is tracked)
    private var gazeAnchorHeadYaw = 0f
    private var gazeAnchorHeadPitch = 0f
    private var gazeDwellStartMs = 0L
    private var gazeCooldownUntilMs = 0L
    private var externalClickPending = false

    fun reset() {
        hasPointer = false
        activePointerSide = null
        pinchingActive = false
        pinchCandidateFrames = 0
        sawOpenSinceAppear = true
        openPalmStartMs = 0L
        twoHandWasActive = false
        gazeDwellStartMs = 0L
        externalClickPending = false
        prevFrameTimestampMs = 0L
    }

    /** Queues an intentional click from hardware button (Volume / Controller / Enter) in Gaze mode. */
    fun requestExternalClick() {
        externalClickPending = true
    }

    fun process(
        snapshot: HandTrackingSnapshot,
        timestampMs: Long,
        config: GestureConfig,
        headYawDeg: Float = 0f,
        headPitchDeg: Float = 0f,
        hasGazeTarget: Boolean = false
    ): GestureState {
        val left = snapshot.leftHand
        val right = snapshot.rightHand

        // Two-hand pinch interaction: resize & reposition active window
        if (config.twoHandResizeEnabled && left != null && right != null &&
            left.isPinching && right.isPinching
        ) {
            gazeDwellStartMs = 0L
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
            pinchCandidateFrames = 0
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

        val dominant: TrackedHand? = selectDominantHand(left, right)

        // Gaze + Head-Tracking Fallback when no hand is detected or hand tracking is unavailable
        if (dominant == null) {
            val wasPinching = pinchingActive
            pinchingActive = false
            pinchCandidateFrames = 0
            activePointerSide = null
            openPalmStartMs = 0L

            if (config.gazeFallbackEnabled) {
                val extClick = externalClickPending
                externalClickPending = false

                var dwellProgress = 0f
                var dwellClicked = false
                if (config.gazeAutoDwellClickEnabled && hasGazeTarget && timestampMs >= gazeCooldownUntilMs) {
                    val headMoved = hypot(
                        headYawDeg - gazeAnchorHeadYaw,
                        headPitchDeg - gazeAnchorHeadPitch
                    )
                    if (gazeDwellStartMs == 0L || headMoved > 3.2f) {
                        gazeDwellStartMs = timestampMs
                        gazeAnchorHeadYaw = headYawDeg
                        gazeAnchorHeadPitch = headPitchDeg
                    } else {
                        val elapsed = (timestampMs - gazeDwellStartMs).coerceAtLeast(0L)
                        dwellProgress = (elapsed.toFloat() / config.gazeDwellMs.toFloat()).coerceIn(0f, 1f)
                        if (elapsed >= config.gazeDwellMs) {
                            dwellClicked = true
                            gazeDwellStartMs = 0L
                            gazeCooldownUntilMs = timestampMs + 1_300L
                        }
                    }
                } else {
                    gazeDwellStartMs = 0L
                }

                val clickNow = (extClick && (timestampMs - lastPinchStartMs) >= config.clickCooldownMs) || dwellClicked
                if (clickNow) {
                    lastPinchStartMs = timestampMs
                }

                return GestureState(
                    pointerX = 0.5f,
                    pointerY = 0.5f,
                    pointerActive = true,
                    activeGesture = HandGestureType.GAZE_RETICLE,
                    isPinching = clickNow,
                    pinchJustStarted = clickNow,
                    pinchJustReleased = wasPinching || clickNow,
                    gazeActive = true,
                    gazeDwellProgress = dwellProgress
                )
            }

            return GestureState(
                pointerX = smoothedX,
                pointerY = smoothedY,
                pointerActive = false,
                activeGesture = HandGestureType.NONE,
                pinchJustReleased = wasPinching
            )
        }

        // Hand is present — reset gaze dwell state
        gazeDwellStartMs = 0L
        externalClickPending = false

        if (activePointerSide != dominant.side) {
            activePointerSide = dominant.side
            hasPointer = false
            pinchCandidateFrames = 0
            // When requireOpenBeforePinch is enabled, hand must be seen open before clicking so
            // an already-curled hand entering camera view never triggers a spurious click.
            sawOpenSinceAppear = !config.requireOpenBeforePinch || dominant.pinchRatio >= config.pinchReleaseRatio
        }

        // Smooth pointer strictly from index fingertip (landmark #8) with pre-pinch stabilization
        val rawX = dominant.indexTip.x.coerceIn(0f, 1f)
        val rawY = dominant.indexTip.y.coerceIn(0f, 1f)
        if (!hasPointer) {
            smoothedX = rawX
            smoothedY = rawY
            hasPointer = true
        } else {
            val distMove = hypot(rawX - smoothedX, rawY - smoothedY)
            if (distMove > 0.0015f) {
                var alpha = config.pointerSmoothing.coerceIn(0.15f, 0.85f)
                // Dampen cursor drift as thumb approaches index tip so the reticle locks onto the target
                if (!pinchingActive && dominant.pinchRatio < config.pinchEnterRatio * 1.45f) {
                    alpha *= 0.24f
                }
                smoothedX += (rawX - smoothedX) * alpha
                smoothedY += (rawY - smoothedY) * alpha
            }
        }

        // Hysteresis + multi-frame pinch confirmation + scale sanity check to prevent accidental clicks
        val wasPinching = pinchingActive
        if (!wasPinching && dominant.pinchRatio >= config.pinchReleaseRatio) {
            sawOpenSinceAppear = true
        }
        val scaleValid = dominant.handScale >= 0.055f
        val nextPinching: Boolean
        if (!wasPinching) {
            if (sawOpenSinceAppear && scaleValid && dominant.pinchRatio < config.pinchEnterRatio &&
                (timestampMs - lastPinchStartMs) >= config.clickCooldownMs
            ) {
                pinchCandidateFrames++
                nextPinching = pinchCandidateFrames >= config.minPinchConfirmFrames.coerceAtLeast(1)
            } else {
                pinchCandidateFrames = 0
                nextPinching = false
            }
        } else {
            nextPinching = dominant.pinchRatio < config.pinchReleaseRatio
        }

        val pinchStarted = !wasPinching && nextPinching
        val pinchReleased = wasPinching && !nextPinching
        if (pinchStarted) {
            lastPinchStartMs = timestampMs
            prevPinchX = smoothedX
            prevPinchY = smoothedY
            pinchCandidateFrames = 0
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

        // Open-palm menu toggle ONLY when explicitly enabled in settings (disabled by default!)
        var openPalmTriggered = false
        var openPalmProgress = 0f
        if (config.openPalmMenuEnabled && !nextPinching && dominant.isOpenPalm &&
            timestampMs >= openPalmCooldownUntilMs
        ) {
            if (openPalmStartMs == 0L) {
                openPalmStartMs = timestampMs
            }
            val elapsed = (timestampMs - openPalmStartMs).coerceAtLeast(0L)
            openPalmProgress = (elapsed.toFloat() / config.openPalmHoldMs.toFloat()).coerceIn(0f, 1f)
            if (elapsed >= config.openPalmHoldMs) {
                openPalmTriggered = true
                openPalmStartMs = 0L
                openPalmCooldownUntilMs = timestampMs + 1_400L
            }
        } else {
            openPalmStartMs = 0L
        }

        val gesture = when {
            nextPinching -> HandGestureType.PINCHING
            dominant.isFist -> HandGestureType.FIST
            dominant.isOpenPalm -> HandGestureType.OPEN_PALM
            dominant.isPointing -> HandGestureType.POINTING
            else -> HandGestureType.POINTING
        }

        val dtSec = if (prevFrameTimestampMs in 1 until timestampMs) {
            ((timestampMs - prevFrameTimestampMs) * 0.001f).coerceIn(0.008f, 0.12f)
        } else {
            0.033f
        }
        val velX = if (prevFrameTimestampMs > 0L) (smoothedX - prevFrameX) / dtSec else 0f
        val velY = if (prevFrameTimestampMs > 0L) (smoothedY - prevFrameY) / dtSec else 0f
        val speed = hypot(velX, velY)
        prevFrameX = smoothedX
        prevFrameY = smoothedY
        prevFrameTimestampMs = timestampMs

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
            velocityX = velX,
            velocityY = velY,
            speedPerSec = speed,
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
            pinchThreshold: Float = 0.36f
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

            val allFourCurled = !indexExt && !middleExt && !ringExt && !pinkyExt
            val isPinching = pinchRatio < pinchThreshold
            val isFist = allFourCurled && !isPinching && dist(wrist, middleTip) <= dist(wrist, middlePip) * 1.05f
            val isOpenPalm = indexExt && middleExt && ringExt && pinkyExt && pinchRatio > pinchThreshold
            val isPointing = indexExt && !middleExt && !ringExt && !isPinching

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
                isFist = isFist,
                orientationDegrees = angleDeg
            )
        }

        private fun dist(a: HandLandmarkPoint, b: HandLandmarkPoint): Float =
            hypot(a.x - b.x, a.y - b.y)
    }
}
