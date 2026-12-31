package com.nexvr.app.mr.hand

enum class HandSide {
    LEFT,
    RIGHT
}

enum class HandGestureType {
    NONE,
    POINTING,
    PINCHING,
    OPEN_PALM,
    FIST,
    TWO_HAND_RESIZE,
    GAZE_RETICLE
}

data class HandLandmarkPoint(
    val x: Float,
    val y: Float,
    val z: Float = 0f
)

data class TrackedHand(
    val side: HandSide,
    val confidence: Float,
    val landmarks: List<HandLandmarkPoint>,
    val wrist: HandLandmarkPoint,
    val thumbTip: HandLandmarkPoint,
    val indexTip: HandLandmarkPoint,
    val middleTip: HandLandmarkPoint,
    val palmCenter: HandLandmarkPoint,
    val handScale: Float,
    val pinchRatio: Float,
    val isPinching: Boolean,
    val isOpenPalm: Boolean,
    val isPointing: Boolean,
    val isFist: Boolean = false,
    val orientationDegrees: Float
)

data class HandTrackingSnapshot(
    val leftHand: TrackedHand? = null,
    val rightHand: TrackedHand? = null,
    val activeDelegate: String = "Initializing...",
    val inferenceTimeMs: Long = 0L,
    val errorMessage: String? = null,
    val isAvailable: Boolean = true
) {
    val hands: List<TrackedHand>
        get() = listOfNotNull(leftHand, rightHand)
}

data class GestureState(
    val pointerX: Float = 0.5f,
    val pointerY: Float = 0.5f,
    val pointerActive: Boolean = false,
    val dominantSide: HandSide = HandSide.RIGHT,
    val activeGesture: HandGestureType = HandGestureType.NONE,
    val isPinching: Boolean = false,
    val pinchJustStarted: Boolean = false,
    val pinchJustReleased: Boolean = false,
    val dragDeltaX: Float = 0f,
    val dragDeltaY: Float = 0f,
    val velocityX: Float = 0f,
    val velocityY: Float = 0f,
    val speedPerSec: Float = 0f,
    val openPalmMenuTriggered: Boolean = false,
    val openPalmProgress: Float = 0f,
    val gazeActive: Boolean = false,
    val gazeDwellProgress: Float = 0f,
    val twoHandActive: Boolean = false,
    val twoHandScaleDelta: Float = 1.0f,
    val twoHandMidX: Float = 0.5f,
    val twoHandMidY: Float = 0.5f,
    val twoHandMidDeltaX: Float = 0f,
    val twoHandMidDeltaY: Float = 0f
)

object HandConnections {
    // Standard 21-landmark hand bone topology
    val BONES: List<Pair<Int, Int>> = listOf(
        0 to 1, 1 to 2, 2 to 3, 3 to 4,         // Thumb
        0 to 5, 5 to 6, 6 to 7, 7 to 8,         // Index
        0 to 9, 9 to 10, 10 to 11, 11 to 12,    // Middle
        0 to 13, 13 to 14, 14 to 15, 15 to 16,  // Ring
        0 to 17, 17 to 18, 18 to 19, 19 to 20,  // Pinky
        5 to 9, 9 to 13, 13 to 17               // Palm arch
    )
}
