package com.nexvr.app

import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.data.model.StereoMode
import com.nexvr.app.data.model.VideoFormatDetector
import com.nexvr.app.data.model.VrProjectionMode
import com.nexvr.app.mr.hand.GestureConfig
import com.nexvr.app.mr.hand.GestureProcessor
import com.nexvr.app.mr.hand.HandGestureType
import com.nexvr.app.mr.hand.HandLandmarkPoint
import com.nexvr.app.mr.hand.HandSide
import com.nexvr.app.mr.hand.HandTrackingSnapshot
import com.nexvr.app.vr.game.VrDifficulty
import com.nexvr.app.vr.game.VrGameId
import com.nexvr.app.vr.game.VrGameManager
import com.nexvr.app.vr.game.VrPlatformSection
import com.nexvr.app.vr.math.VrMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class VrMathAndDetectorTest {

    @Test
    fun stereoUvMapping_mono_returnsFullFrame() {
        val left = VrMath.computeStereoUv(StereoMode.MONO, 0)
        val right = VrMath.computeStereoUv(StereoMode.MONO, 1)
        assertEquals(1f, left.scaleX, 1e-5f)
        assertEquals(1f, left.scaleY, 1e-5f)
        assertEquals(0f, left.offsetX, 1e-5f)
        assertEquals(0f, left.offsetY, 1e-5f)
        assertEquals(left, right)
    }

    @Test
    fun stereoUvMapping_sideBySide_splitsHorizontally() {
        val left = VrMath.computeStereoUv(StereoMode.SIDE_BY_SIDE, 0)
        val right = VrMath.computeStereoUv(StereoMode.SIDE_BY_SIDE, 1)
        assertEquals(0.5f, left.scaleX, 1e-5f)
        assertEquals(1f, left.scaleY, 1e-5f)
        assertEquals(0f, left.offsetX, 1e-5f)
        assertEquals(0.5f, right.offsetX, 1e-5f)
    }

    @Test
    fun stereoUvMapping_topBottom_splitsVertically() {
        val left = VrMath.computeStereoUv(StereoMode.TOP_BOTTOM, 0)
        val right = VrMath.computeStereoUv(StereoMode.TOP_BOTTOM, 1)
        assertEquals(1f, left.scaleX, 1e-5f)
        assertEquals(0.5f, left.scaleY, 1e-5f)
        assertEquals(0.5f, left.offsetY, 1e-5f)
        assertEquals(0f, right.offsetY, 1e-5f)
    }

    @Test
    fun sphereMesh_hasValidRadiusAndUvBounds() {
        val radius = 18f
        val mesh = VrMath.createSphereMesh(radius = radius, rings = 24, sectors = 24)
        assertEquals(25 * 25, mesh.vertexCount)
        assertEquals(24 * 24 * 6, mesh.indexCount)

        for (i in 0 until mesh.vertexCount) {
            val base = i * 5
            val x = mesh.vertices[base]
            val y = mesh.vertices[base + 1]
            val z = mesh.vertices[base + 2]
            val u = mesh.vertices[base + 3]
            val v = mesh.vertices[base + 4]

            val r = sqrt(x * x + y * y + z * z)
            assertEquals(radius, r, 1e-3f)
            assertTrue(u in 0f..1f)
            assertTrue(v in 0f..1f)
        }
    }

    @Test
    fun formatDetector_infersProjectionAndStereoTags() {
        assertEquals(
            VrProjectionMode.VR_360,
            VideoFormatDetector.detectProjection("ocean_dive_360_sbs.mp4")
        )
        assertEquals(
            StereoMode.SIDE_BY_SIDE,
            VideoFormatDetector.detectStereo("ocean_dive_360_sbs.mp4")
        )
        assertEquals(
            VrProjectionMode.VR_180,
            VideoFormatDetector.detectProjection("concert_vr180_ou.mkv")
        )
        assertEquals(
            StereoMode.TOP_BOTTOM,
            VideoFormatDetector.detectStereo("concert_vr180_ou.mkv")
        )
    }

    @Test
    fun gestureProcessor_detectsPinchDragAndTwoHandResize() {
        val processor = GestureProcessor()
        val cfg = GestureConfig(pointerSmoothing = 1.0f, pinchEnterRatio = 0.36f, openPalmHoldMs = 400L)

        val pinchRight1 = fakeHand(HandSide.RIGHT, indexX = 0.40f, indexY = 0.50f, pinching = true)
        val s1 = processor.process(HandTrackingSnapshot(rightHand = pinchRight1), 1000L, cfg)
        assertTrue(s1.pinchJustStarted)
        assertTrue(s1.isPinching)
        assertEquals(HandGestureType.PINCHING, s1.activeGesture)

        val pinchRight2 = fakeHand(HandSide.RIGHT, indexX = 0.48f, indexY = 0.55f, pinching = true)
        val s2 = processor.process(HandTrackingSnapshot(rightHand = pinchRight2), 1050L, cfg)
        assertFalse(s2.pinchJustStarted)
        assertTrue(s2.isPinching)
        assertEquals(0.08f * 0.85f, s2.dragDeltaX, 1e-3f)
        assertEquals(0.05f * 0.85f, s2.dragDeltaY, 1e-3f)

        val left1 = fakeHand(HandSide.LEFT, indexX = 0.40f, indexY = 0.50f, pinching = true)
        val right1 = fakeHand(HandSide.RIGHT, indexX = 0.60f, indexY = 0.50f, pinching = true)
        val t1 = processor.process(HandTrackingSnapshot(leftHand = left1, rightHand = right1), 1100L, cfg)
        assertTrue(t1.twoHandActive)
        assertEquals(1.0f, t1.twoHandScaleDelta, 1e-3f)

        val left2 = fakeHand(HandSide.LEFT, indexX = 0.38f, indexY = 0.50f, pinching = true)
        val right2 = fakeHand(HandSide.RIGHT, indexX = 0.62f, indexY = 0.50f, pinching = true)
        val t2 = processor.process(HandTrackingSnapshot(leftHand = left2, rightHand = right2), 1150L, cfg)
        assertTrue(t2.twoHandActive)
        assertTrue("Expected scale delta > 1.0 when spreading hands apart", t2.twoHandScaleDelta > 1.05f)
    }

    @Test
    fun gestureProcessor_detectsFistAndVelocityForVrGames() {
        val processor = GestureProcessor()
        val cfg = GestureConfig(pointerSmoothing = 1.0f, pinchEnterRatio = 0.36f)
        val fist = fakeHand(HandSide.RIGHT, indexX = 0.35f, indexY = 0.50f, pinching = false, openPalm = false, fist = true)
        val r1 = processor.process(HandTrackingSnapshot(rightHand = fist), 1000L, cfg)
        assertEquals(HandGestureType.FIST, r1.activeGesture)
        assertFalse(r1.isPinching)

        val fistMoved = fakeHand(HandSide.RIGHT, indexX = 0.55f, indexY = 0.50f, pinching = false, openPalm = false, fist = true)
        val r2 = processor.process(HandTrackingSnapshot(rightHand = fistMoved), 1050L, cfg)
        assertTrue(r2.speedPerSec > 1.0f)
    }

    @Test
    fun vrGameManager_launchesLoadsAndReturnsToFourGameLibrary() {
        val mgr = VrGameManager()
        assertEquals(VrPlatformSection.GAME_LIBRARY, mgr.state.value.activeSection)
        assertNull(mgr.state.value.activeGame)
        assertEquals(4, VrGameId.entries.size)

        mgr.startLoadingGame(VrGameId.FRUIT_KATANA)
        assertEquals(VrGameId.FRUIT_KATANA, mgr.state.value.loadingGame)
        mgr.finishLoadingAndEnterGame(VrGameId.FRUIT_KATANA)
        assertEquals(VrGameId.FRUIT_KATANA, mgr.state.value.activeGame)
        assertNull(mgr.state.value.loadingGame)

        mgr.setDifficulty(VrGameId.VR_CRICKET, VrDifficulty.HARD)
        assertEquals(VrDifficulty.HARD, mgr.state.value.difficultyByGame[VrGameId.VR_CRICKET])

        assertTrue(mgr.handleSystemBack())
        assertNull(mgr.state.value.activeGame)
        mgr.selectSection(VrPlatformSection.HAND_CALIBRATION)
        assertEquals(VrPlatformSection.HAND_CALIBRATION, mgr.state.value.activeSection)
        assertTrue(mgr.handleSystemBack())
        assertEquals(VrPlatformSection.GAME_LIBRARY, mgr.state.value.activeSection)
        assertFalse(mgr.handleSystemBack())
    }

    @Test
    fun theaterSeatsMesh_hasValidGeometry() {
        val seats = VrMath.createTheaterSeatsMesh()
        assertTrue(seats.vertexCount > 60)
        assertTrue(seats.indexCount > 90)
    }

    private fun fakeHand(
        side: HandSide,
        indexX: Float,
        indexY: Float,
        pinching: Boolean,
        openPalm: Boolean = false,
        fist: Boolean = false
    ): com.nexvr.app.mr.hand.TrackedHand {
        val pts = MutableList(21) { HandLandmarkPoint(indexX, indexY) }
        pts[0] = HandLandmarkPoint(indexX, indexY + 0.20f)
        pts[5] = HandLandmarkPoint(indexX - 0.02f, indexY + 0.10f)
        pts[9] = HandLandmarkPoint(indexX, indexY + 0.10f)
        pts[17] = HandLandmarkPoint(indexX + 0.04f, indexY + 0.10f)
        pts[8] = if (fist) HandLandmarkPoint(indexX, indexY + 0.08f) else HandLandmarkPoint(indexX, indexY)
        pts[4] = if (pinching) {
            HandLandmarkPoint(indexX + 0.01f, indexY + 0.01f)
        } else {
            HandLandmarkPoint(indexX - 0.09f, indexY + 0.06f)
        }
        pts[6] = HandLandmarkPoint(indexX, indexY + 0.06f)
        pts[10] = HandLandmarkPoint(indexX + 0.02f, indexY + 0.06f)
        pts[12] = HandLandmarkPoint(indexX + 0.02f, if (openPalm) indexY else indexY + 0.08f)
        pts[14] = HandLandmarkPoint(indexX + 0.04f, indexY + 0.06f)
        pts[16] = HandLandmarkPoint(indexX + 0.04f, if (openPalm) indexY else indexY + 0.08f)
        pts[18] = HandLandmarkPoint(indexX + 0.06f, indexY + 0.06f)
        pts[20] = HandLandmarkPoint(indexX + 0.06f, if (openPalm) indexY else indexY + 0.08f)
        return GestureProcessor.buildTrackedHand(side, 0.95f, pts, pinchThreshold = 0.36f)!!
    }
}
