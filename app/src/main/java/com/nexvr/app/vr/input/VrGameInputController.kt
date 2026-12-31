package com.nexvr.app.vr.input

import com.nexvr.app.mr.hand.GestureState
import com.nexvr.app.mr.hand.HandGestureType
import com.nexvr.app.mr.hand.HandSide
import com.nexvr.app.mr.hand.HandTrackingSnapshot
import com.nexvr.app.mr.hand.TrackedHand
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Unified shared game control state produced by [VrGameInputController].
 * Every VR game reads from this single input source — never creating a second camera session.
 */
data class VrGameInputState(
    val aimX: Float = 0.5f,
    val aimY: Float = 0.5f,
    val swingVelocityX: Float = 0f,
    val swingVelocityY: Float = 0f,
    val swingSpeed: Float = 0f,
    val swingAngleDeg: Float = 0f,
    val triggerJustPressed: Boolean = false,
    val triggerHeld: Boolean = false,
    val fistActive: Boolean = false,
    val openPalmActive: Boolean = false,
    val activeGesture: HandGestureType = HandGestureType.NONE,
    val dominantSide: HandSide = HandSide.RIGHT,
    val usingCameraHands: Boolean = false,
    val leftHand: TrackedHand? = null,
    val rightHand: TrackedHand? = null,
    val cameraInferenceMs: Long = 0L,
    val cameraAvailable: Boolean = true,
    val headYawDeg: Float = 0f,
    val headPitchDeg: Float = 0f
)

/**
 * Translates rear-camera MediaPipe hand tracking + gaze/hardware fallback into one consistent
 * gaming control stream shared across VR Fruit Katana, Zombie Defense, Football, and Cricket.
 */
class VrGameInputController {

    fun buildInputState(
        handSnapshot: HandTrackingSnapshot,
        gestureState: GestureState,
        headYawDeg: Float,
        headPitchDeg: Float
    ): VrGameInputState {
        val usingHands = handSnapshot.leftHand != null || handSnapshot.rightHand != null
        val aimX = gestureState.pointerX.coerceIn(0f, 1f)
        val aimY = gestureState.pointerY.coerceIn(0f, 1f)
        val vx = gestureState.velocityX
        val vy = gestureState.velocityY
        val speed = gestureState.speedPerSec.coerceAtLeast(hypot(vx, vy))
        val angleDeg = if (speed > 0.05f) {
            atan2(vy, vx) * (180f / kotlin.math.PI.toFloat())
        } else {
            0f
        }

        return VrGameInputState(
            aimX = aimX,
            aimY = aimY,
            swingVelocityX = vx,
            swingVelocityY = vy,
            swingSpeed = speed,
            swingAngleDeg = angleDeg,
            triggerJustPressed = gestureState.pinchJustStarted,
            triggerHeld = gestureState.isPinching,
            fistActive = gestureState.activeGesture == HandGestureType.FIST,
            openPalmActive = gestureState.activeGesture == HandGestureType.OPEN_PALM,
            activeGesture = gestureState.activeGesture,
            dominantSide = gestureState.dominantSide,
            usingCameraHands = usingHands,
            leftHand = handSnapshot.leftHand,
            rightHand = handSnapshot.rightHand,
            cameraInferenceMs = handSnapshot.inferenceTimeMs,
            cameraAvailable = handSnapshot.isAvailable,
            headYawDeg = headYawDeg,
            headPitchDeg = headPitchDeg
        )
    }
}
