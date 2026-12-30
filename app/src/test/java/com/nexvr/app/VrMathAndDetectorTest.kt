package com.nexvr.app

import com.nexvr.app.data.model.StereoMode
import com.nexvr.app.data.model.VideoFormatDetector
import com.nexvr.app.data.model.VrProjectionMode
import com.nexvr.app.vr.math.VrMath
import org.junit.Assert.assertEquals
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
    fun hemisphereMesh_staysInFrontHalfSpace() {
        val mesh = VrMath.createHemisphereMesh(radius = 12f, rings = 20, sectors = 20)
        for (i in 0 until mesh.vertexCount) {
            val z = mesh.vertices[i * 5 + 2]
            assertTrue("Expected z <= 0.01 for front hemisphere, got $z", z <= 0.01f)
        }
    }

    @Test
    fun cinemaScreenMesh_curvesForwardWhenCurvePositive() {
        val curved = VrMath.createCinemaScreenMesh(
            aspectRatio = 16f / 9f,
            distance = 3.0f,
            curveStrength = 0.8f,
            segments = 16
        )
        val leftEdgeZ = curved.vertices[2]
        val centerZ = curved.vertices[8 * 5 + 2]
        assertTrue("Curved edge z ($leftEdgeZ) should be closer than center ($centerZ)", leftEdgeZ > centerZ)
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
        assertEquals(
            VrProjectionMode.CINEMA_CURVED,
            VideoFormatDetector.detectProjection("regular_movie_1080p.mp4")
        )
        assertEquals(
            StereoMode.MONO,
            VideoFormatDetector.detectStereo("regular_movie_1080p.mp4")
        )
    }
}
