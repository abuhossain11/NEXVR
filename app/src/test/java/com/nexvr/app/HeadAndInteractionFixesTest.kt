package com.nexvr.app

import android.view.Surface
import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.mr.camera.CameraPassthroughRenderer
import com.nexvr.app.mr.hand.GestureConfig
import com.nexvr.app.mr.hand.GestureProcessor
import com.nexvr.app.mr.hand.HandGestureType
import com.nexvr.app.mr.hand.HandLandmarkPoint
import com.nexvr.app.mr.hand.HandSide
import com.nexvr.app.mr.hand.HandTrackingSnapshot
import com.nexvr.app.vr.game.VrGameId
import com.nexvr.app.vr.input.VrGameInputController
import com.nexvr.app.vr.sensor.HeadTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class HeadAndInteractionFixesTest {

    @Test
    fun headTracker_extractsContinuous360YawAndPitchWithoutGimbalFlip() {
        // Build a pure Y-rotation (yaw = 135 deg) world-to-head matrix
        val rad = (135.0 * PI / 180.0).toFloat()
        val c = cos(rad)
        val s = sin(rad)
        val view = floatArrayOf(
            c, 0f, -s, 0f,
            0f, 1f, 0f, 0f,
            s, 0f, c, 0f,
            0f, 0f, 0f, 1f
        )
        val (yawDeg, pitchDeg) = HeadTracker.extractYawPitchFromViewMatrix(view)
        assertEquals(135f, yawDeg, 1.5f)
        assertEquals(0f, pitchDeg, 1.5f)
    }

    @Test
    fun headTracker_landscapeUprightAndLookUpDownLeftRightAreNotInverted() {
        // Android SensorManager returns ROW-MAJOR R (Device -> Android World).
        // Phone held upright in ROTATION_90 facing North:
        //   Col 0 (+X_dev = Up):    (0, 0, +1)
        //   Col 1 (+Y_dev = West):  (-1, 0, 0)
        //   Col 2 (+Z_dev = South): (0, -1, 0)
        val uprightRot90 = floatArrayOf(
            0f, -1f, 0f, 0f,
            0f, 0f, -1f, 0f,
            1f, 0f, 0f, 0f,
            0f, 0f, 0f, 1f
        )
        val outUpright = FloatArray(16)
        HeadTracker.computeWorldToGlHeadMatrix(uprightRot90, Surface.ROTATION_90, outUpright)
        val (yaw0, pitch0) = HeadTracker.extractYawPitchFromViewMatrix(outUpright)
        assertEquals(0f, yaw0, 0.5f)
        assertEquals(0f, pitch0, 0.5f)
        assertEquals(1f, outUpright[5], 0.01f) // Screen +Y is World Up (+1), NOT upside down (-1)

        // Same upright posture in reverse landscape (ROTATION_270: +X_dev -> Down, +Y_dev -> East)
        val uprightRot270 = floatArrayOf(
            0f, 1f, 0f, 0f,
            0f, 0f, -1f, 0f,
            -1f, 0f, 0f, 0f,
            0f, 0f, 0f, 1f
        )
        val outRot270 = FloatArray(16)
        HeadTracker.computeWorldToGlHeadMatrix(uprightRot270, Surface.ROTATION_270, outRot270)
        val (yaw270, pitch270) = HeadTracker.extractYawPitchFromViewMatrix(outRot270)
        assertEquals(0f, yaw270, 0.5f)
        assertEquals(0f, pitch270, 0.5f)
        assertEquals(1f, outRot270[5], 0.01f)

        // Portrait upright (ROTATION_0: +X_dev -> East, +Y_dev -> Up, +Z_dev -> South)
        val uprightRot0 = floatArrayOf(
            1f, 0f, 0f, 0f,
            0f, 0f, -1f, 0f,
            0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f
        )
        val outRot0 = FloatArray(16)
        HeadTracker.computeWorldToGlHeadMatrix(uprightRot0, Surface.ROTATION_0, outRot0)
        val (yawRot0, pitchRot0) = HeadTracker.extractYawPitchFromViewMatrix(outRot0)
        assertEquals(0f, yawRot0, 0.5f)
        assertEquals(0f, pitchRot0, 0.5f)
        assertEquals(1f, outRot0[5], 0.01f)

        // Look UP 30 deg in ROTATION_90 (row-major R: +X_dev=(0,-s30,c30), +Y_dev=(-1,0,0), +Z_dev=(0,-c30,-s30))
        val rad30 = (30.0 * PI / 180.0).toFloat()
        val c30 = cos(rad30)
        val s30 = sin(rad30)
        val lookUpRot90 = floatArrayOf(
            0f, -1f, 0f, 0f,
            -s30, 0f, -c30, 0f,
            c30, 0f, -s30, 0f,
            0f, 0f, 0f, 1f
        )
        val outUp = FloatArray(16)
        HeadTracker.computeWorldToGlHeadMatrix(lookUpRot90, Surface.ROTATION_90, outUp)
        val (_, pitchUp) = HeadTracker.extractYawPitchFromViewMatrix(outUp)
        assertEquals(30f, pitchUp, 0.5f)

        // Look DOWN 30 deg in ROTATION_90
        val lookDownRot90 = floatArrayOf(
            0f, -1f, 0f, 0f,
            s30, 0f, -c30, 0f,
            c30, 0f, s30, 0f,
            0f, 0f, 0f, 1f
        )
        val outDown = FloatArray(16)
        HeadTracker.computeWorldToGlHeadMatrix(lookDownRot90, Surface.ROTATION_90, outDown)
        val (_, pitchDown) = HeadTracker.extractYawPitchFromViewMatrix(outDown)
        assertEquals(-30f, pitchDown, 0.5f)

        // Look RIGHT 45 deg (yaw = +45 toward East) in ROTATION_90, and verify recenter zeroes yaw
        //   +X_dev = (0, 0, 1), +Y_dev = (-c45, s45, 0), +Z_dev = (-s45, -c45, 0)
        val rad45 = (45.0 * PI / 180.0).toFloat()
        val c45 = cos(rad45)
        val s45 = sin(rad45)
        val lookRightRot90 = floatArrayOf(
            0f, -c45, -s45, 0f,
            0f, s45, -c45, 0f,
            1f, 0f, 0f, 0f,
            0f, 0f, 0f, 1f
        )
        val outRight = FloatArray(16)
        HeadTracker.computeWorldToGlHeadMatrix(lookRightRot90, Surface.ROTATION_90, outRight)
        val (yawRight, pitchRight) = HeadTracker.extractYawPitchFromViewMatrix(outRight)
        assertEquals(45f, yawRight, 0.5f)
        assertEquals(0f, pitchRight, 0.5f)

        val zeroInv = FloatArray(16)
        HeadTracker.computeRecenterInverseMatrix(outRight, zeroInv)
        val relAfterRecenter = FloatArray(16)
        for (col in 0..3) {
            for (row in 0..3) {
                var sum = 0f
                for (k in 0..3) sum += outRight[k * 4 + row] * zeroInv[col * 4 + k]
                relAfterRecenter[col * 4 + row] = sum
            }
        }
        val (yawRecentered, pitchRecentered) = HeadTracker.extractYawPitchFromViewMatrix(relAfterRecenter)
        assertEquals(0f, yawRecentered, 0.5f)
        assertEquals(0f, pitchRecentered, 0.5f)
    }

    @Test
    fun cameraPassthrough_uvRotationMatchesDisplayOrientations() {
        val dummyTex = FloatArray(16)
        val (c0, s0) = CameraPassthroughRenderer.computeCameraUvRotation(dummyTex, Surface.ROTATION_0, true, 0)
        assertEquals(1f, c0, 1e-3f)
        assertEquals(0f, s0, 1e-3f)

        val (c90, s90) = CameraPassthroughRenderer.computeCameraUvRotation(dummyTex, Surface.ROTATION_90, true, 0)
        assertEquals(0f, c90, 1e-3f)
        assertEquals(-1f, s90, 1e-3f)

        val (c180, s180) = CameraPassthroughRenderer.computeCameraUvRotation(dummyTex, Surface.ROTATION_180, true, 0)
        assertEquals(-1f, c180, 1e-3f)
        assertEquals(0f, s180, 1e-3f)

        val (c270, s270) = CameraPassthroughRenderer.computeCameraUvRotation(dummyTex, Surface.ROTATION_270, true, 0)
        assertEquals(0f, c270, 1e-3f)
        assertEquals(1f, s270, 1e-3f)

        val (cFlip, sFlip) = CameraPassthroughRenderer.computeCameraUvRotation(dummyTex, Surface.ROTATION_90, true, 0, cameraFlip180 = true)
        assertEquals(0f, cFlip, 1e-3f)
        assertEquals(1f, sFlip, 1e-3f)
    }

    @Test
    fun stereoOptics_alignsWideScreensInwardAndHasFourPlatformGames() {
        val wideShift = NexVrSettings.DEFAULT.effectiveStereoShiftNorm(eyeWidthMm = 74f)
        val narrowShift = NexVrSettings.DEFAULT.effectiveStereoShiftNorm(eyeWidthMm = 63f)
        assertTrue(wideShift > narrowShift)
        assertTrue(wideShift > 0f)
        assertEquals(4, VrGameId.entries.size)
    }

    @Test
    fun headTracker_gyroAxisRemappingDiffersForReverseLandscape() {
        val raw = floatArrayOf(1.0f, 2.0f, 3.0f)
        val rot90 = HeadTracker.mapGyroAxesForDisplay(raw, Surface.ROTATION_90)
        val rot270 = HeadTracker.mapGyroAxesForDisplay(raw, Surface.ROTATION_270)
        assertEquals(-rot90.first, rot270.first, 1e-4f)
        assertEquals(-rot90.second, rot270.second, 1e-4f)
    }

    @Test
    fun defaultSettings_neverAutoActivateMenusFromOpenPalmOrGazeTimer() {
        assertFalse(NexVrSettings.DEFAULT.openPalmMenuEnabled)
        assertFalse(NexVrSettings.DEFAULT.gazeAutoDwellClickEnabled)
        assertTrue(NexVrSettings.DEFAULT.gazeFallbackEnabled)

        val processor = GestureProcessor()
        val cfg = GestureConfig(
            openPalmHoldMs = 400L,
            openPalmMenuEnabled = NexVrSettings.DEFAULT.openPalmMenuEnabled,
            gazeFallbackEnabled = true,
            gazeAutoDwellClickEnabled = NexVrSettings.DEFAULT.gazeAutoDwellClickEnabled,
            gazeDwellMs = 700L
        )
        val openPalm = fakeHand(HandSide.RIGHT, 0.5f, 0.5f, pinching = false, openPalm = true)
        val s1 = processor.process(HandTrackingSnapshot(rightHand = openPalm), 1000L, cfg)
        val s2 = processor.process(HandTrackingSnapshot(rightHand = openPalm), 2000L, cfg)
        assertFalse(s1.openPalmMenuTriggered)
        assertFalse(s2.openPalmMenuTriggered)
        assertEquals(0f, s2.openPalmProgress, 1e-4f)

        // Gaze reticle remains visible over targets without auto-clicking when dwell timer is off
        val gaze1 = processor.process(HandTrackingSnapshot(), 3000L, cfg, hasGazeTarget = true)
        val gaze2 = processor.process(HandTrackingSnapshot(), 4500L, cfg, hasGazeTarget = true)
        assertTrue(gaze2.gazeActive)
        assertFalse(gaze1.pinchJustStarted)
        assertFalse(gaze2.pinchJustStarted)
        assertEquals(0f, gaze2.gazeDwellProgress, 1e-4f)
    }

    @Test
    fun gestureProcessor_curledHandMustOpenBeforePinchClickWhenGuarded() {
        val processor = GestureProcessor()
        val cfg = GestureConfig(minPinchConfirmFrames = 1, requireOpenBeforePinch = true)
        val curled = fakeHand(HandSide.RIGHT, 0.5f, 0.5f, pinching = true)
        val open = fakeHand(HandSide.RIGHT, 0.5f, 0.5f, pinching = false)

        // Hand enters camera already curled -> no immediate accidental click
        val enteredCurled = processor.process(HandTrackingSnapshot(rightHand = curled), 1000L, cfg)
        assertFalse(enteredCurled.pinchJustStarted)

        // Once hand opens cleanly, subsequent deliberate pinch clicks normally
        val opened = processor.process(HandTrackingSnapshot(rightHand = open), 1040L, cfg)
        assertFalse(opened.pinchJustStarted)
        val clicked = processor.process(HandTrackingSnapshot(rightHand = curled), 1080L, cfg)
        assertTrue(clicked.pinchJustStarted)
    }

    @Test
    fun gestureProcessor_twoFrameDebounceBlocksSingleFrameJitter() {
        val processor = GestureProcessor()
        val cfg = GestureConfig(minPinchConfirmFrames = 2, clickCooldownMs = 320L)
        val pinch = fakeHand(HandSide.RIGHT, 0.5f, 0.5f, pinching = true)
        val open = fakeHand(HandSide.RIGHT, 0.5f, 0.5f, pinching = false)

        // Single noisy pinch frame should not click
        val noisy = processor.process(HandTrackingSnapshot(rightHand = pinch), 1000L, cfg)
        assertFalse(noisy.pinchJustStarted)

        // Back to open resets candidate
        val reset = processor.process(HandTrackingSnapshot(rightHand = open), 1033L, cfg)
        assertFalse(reset.pinchJustStarted)

        // Two consecutive pinch frames confirm intentional click
        val p1 = processor.process(HandTrackingSnapshot(rightHand = pinch), 1100L, cfg)
        assertFalse(p1.pinchJustStarted)
        val p2 = processor.process(HandTrackingSnapshot(rightHand = pinch), 1133L, cfg)
        assertTrue(p2.pinchJustStarted)
    }

    @Test
    fun gestureProcessor_gazeFallbackDwellsAndClicksOnlyOnTarget() {
        val processor = GestureProcessor()
        val cfg = GestureConfig(
            gazeFallbackEnabled = true,
            gazeAutoDwellClickEnabled = true,
            gazeDwellMs = 1000L
        )
        val empty = HandTrackingSnapshot(isAvailable = false)

        val offTarget = processor.process(empty, 1000L, cfg, headYawDeg = 0f, headPitchDeg = 0f, hasGazeTarget = false)
        assertTrue(offTarget.gazeActive)
        assertEquals(HandGestureType.GAZE_RETICLE, offTarget.activeGesture)
        assertFalse(offTarget.pinchJustStarted)

        val hover0 = processor.process(empty, 1100L, cfg, headYawDeg = 5f, headPitchDeg = 2f, hasGazeTarget = true)
        assertFalse(hover0.pinchJustStarted)
        val hoverMid = processor.process(empty, 1600L, cfg, headYawDeg = 5.5f, headPitchDeg = 2.1f, hasGazeTarget = true)
        assertTrue(hoverMid.gazeDwellProgress in 0.4f..0.6f)
        assertFalse(hoverMid.pinchJustStarted)

        val hoverDone = processor.process(empty, 2150L, cfg, headYawDeg = 5.5f, headPitchDeg = 2.1f, hasGazeTarget = true)
        assertTrue(hoverDone.pinchJustStarted)
        assertTrue(hoverDone.pinchJustReleased)
    }

    @Test
    fun gameInputController_bridgesCameraHandsAndGazeFallbackUniformly() {
        val ctrl = VrGameInputController()
        val processor = GestureProcessor()
        val cfg = GestureConfig(pointerSmoothing = 1.0f, gazeFallbackEnabled = true)

        val hand = fakeHand(HandSide.RIGHT, 0.30f, 0.50f, pinching = true)
        val gHand = processor.process(HandTrackingSnapshot(rightHand = hand), 1000L, cfg)
        val stateHand = ctrl.buildInputState(HandTrackingSnapshot(rightHand = hand), gHand, headYawDeg = 12f, headPitchDeg = -4f)
        assertTrue(stateHand.usingCameraHands)
        assertTrue(stateHand.triggerJustPressed)
        assertEquals(12f, stateHand.headYawDeg, 1e-3f)

        val emptySnap = HandTrackingSnapshot(isAvailable = false)
        val gGaze = processor.process(emptySnap, 1100L, cfg, hasGazeTarget = true)
        val stateGaze = ctrl.buildInputState(emptySnap, gGaze, headYawDeg = 0f, headPitchDeg = 0f)
        assertFalse(stateGaze.usingCameraHands)
        assertEquals(HandGestureType.GAZE_RETICLE, stateGaze.activeGesture)
        assertFalse(stateGaze.triggerJustPressed)
    }

    @Test
    fun gestureProcessor_pointerTracksIndexTipAndPinchClicksOnceWithoutSpam() {
        val processor = GestureProcessor()
        val cfg = GestureConfig(
            pointerSmoothing = 1.0f,
            pinchEnterRatio = 0.36f,
            pinchReleaseRatio = 0.50f,
            minPinchConfirmFrames = 2,
            clickCooldownMs = 300L
        )
        val openAtTarget = fakeHand(HandSide.RIGHT, 0.28f, 0.64f, pinching = false)
        val moveState = processor.process(HandTrackingSnapshot(rightHand = openAtTarget), 1000L, cfg)
        assertEquals(0.28f, moveState.pointerX, 0.01f)
        assertEquals(0.64f, moveState.pointerY, 0.01f)
        assertFalse(moveState.isPinching)

        // Thumb & index pinch triggers exactly one click after confirm frames, no spam while held
        val pinchAtTarget = fakeHand(HandSide.RIGHT, 0.28f, 0.64f, pinching = true)
        processor.process(HandTrackingSnapshot(rightHand = pinchAtTarget), 1050L, cfg)
        val click1 = processor.process(HandTrackingSnapshot(rightHand = pinchAtTarget), 1083L, cfg)
        assertTrue(click1.isPinching)
        assertTrue(click1.pinchJustStarted)

        val held = processor.process(HandTrackingSnapshot(rightHand = pinchAtTarget), 1500L, cfg)
        assertTrue(held.isPinching)
        assertFalse(held.pinchJustStarted)

        // Releasing thumb from index resets cleanly
        val released = processor.process(HandTrackingSnapshot(rightHand = openAtTarget), 1533L, cfg)
        assertFalse(released.isPinching)
        assertTrue(released.pinchJustReleased)
    }

    private fun fakeHand(
        side: HandSide,
        indexX: Float,
        indexY: Float,
        pinching: Boolean,
        openPalm: Boolean = false
    ): com.nexvr.app.mr.hand.TrackedHand {
        val pts = MutableList(21) { HandLandmarkPoint(indexX, indexY) }
        pts[0] = HandLandmarkPoint(indexX, indexY + 0.20f)
        pts[5] = HandLandmarkPoint(indexX - 0.02f, indexY + 0.10f)
        pts[9] = HandLandmarkPoint(indexX, indexY + 0.10f)
        pts[17] = HandLandmarkPoint(indexX + 0.04f, indexY + 0.10f)
        pts[8] = HandLandmarkPoint(indexX, indexY)
        pts[4] = if (pinching) {
            HandLandmarkPoint(indexX + 0.01f, indexY + 0.01f)
        } else {
            HandLandmarkPoint(indexX - 0.09f, indexY + 0.06f)
        }
        if (openPalm) {
            pts[6] = HandLandmarkPoint(indexX, indexY + 0.06f)
            pts[10] = HandLandmarkPoint(indexX + 0.02f, indexY + 0.06f)
            pts[12] = HandLandmarkPoint(indexX + 0.02f, indexY)
            pts[14] = HandLandmarkPoint(indexX + 0.04f, indexY + 0.06f)
            pts[16] = HandLandmarkPoint(indexX + 0.04f, indexY)
            pts[18] = HandLandmarkPoint(indexX + 0.06f, indexY + 0.06f)
            pts[20] = HandLandmarkPoint(indexX + 0.06f, indexY)
        }
        return GestureProcessor.buildTrackedHand(side, 0.95f, pts, pinchThreshold = 0.36f)!!
    }
}
