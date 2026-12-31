package com.nexvr.app

import android.view.Surface
import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.mr.hand.GestureConfig
import com.nexvr.app.mr.hand.GestureProcessor
import com.nexvr.app.mr.hand.HandGestureType
import com.nexvr.app.mr.hand.HandLandmarkPoint
import com.nexvr.app.mr.hand.HandSide
import com.nexvr.app.mr.hand.HandTrackingSnapshot
import com.nexvr.app.mr.spatial.SpatialWindowManager
import com.nexvr.app.mr.spatial.VirtualAppType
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
    fun headTracker_gyroAxisRemappingDiffersForReverseLandscape() {
        val raw = floatArrayOf(1.0f, 2.0f, 3.0f)
        val rot90 = HeadTracker.mapGyroAxesForDisplay(raw, Surface.ROTATION_90)
        val rot270 = HeadTracker.mapGyroAxesForDisplay(raw, Surface.ROTATION_270)
        assertEquals(-rot90.first, rot270.first, 1e-4f)
        assertEquals(-rot90.second, rot270.second, 1e-4f)
    }

    @Test
    fun defaultSettings_neverAutoActivateMenusFromOpenPalm() {
        assertFalse(NexVrSettings.DEFAULT.openPalmMenuEnabled)
        assertTrue(NexVrSettings.DEFAULT.gazeFallbackEnabled)

        val processor = GestureProcessor()
        val cfg = GestureConfig(
            openPalmHoldMs = 400L,
            openPalmMenuEnabled = NexVrSettings.DEFAULT.openPalmMenuEnabled
        )
        val openPalm = fakeHand(HandSide.RIGHT, 0.5f, 0.5f, pinching = false, openPalm = true)
        val s1 = processor.process(HandTrackingSnapshot(rightHand = openPalm), 1000L, cfg)
        val s2 = processor.process(HandTrackingSnapshot(rightHand = openPalm), 2000L, cfg)
        assertFalse(s1.openPalmMenuTriggered)
        assertFalse(s2.openPalmMenuTriggered)
        assertEquals(0f, s2.openPalmProgress, 1e-4f)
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
        val cfg = GestureConfig(gazeFallbackEnabled = true, gazeDwellMs = 1000L)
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
    fun spatialWindowManager_navigatesBackToParentWindowAndHandlesSystemBack() {
        val mgr = SpatialWindowManager()
        mgr.openApp(VirtualAppType.SETTINGS)
        mgr.openApp(VirtualAppType.TUTORIAL, fromParent = VirtualAppType.SETTINGS)

        val tutorialWin = mgr.state.value.windows.first { it.appType == VirtualAppType.TUTORIAL }
        assertEquals(VirtualAppType.SETTINGS, tutorialWin.parentAppType)

        mgr.navigateBack(tutorialWin.id)
        assertEquals(1, mgr.state.value.windows.size)
        assertEquals(VirtualAppType.SETTINGS, mgr.state.value.windows.first().appType)

        // System back closes active window, returning true; when empty, returns false
        assertTrue(mgr.handleSystemBack())
        assertTrue(mgr.state.value.windows.isEmpty())
        assertFalse(mgr.handleSystemBack())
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
