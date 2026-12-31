package com.nexvr.app.vr.math

import com.nexvr.app.data.model.StereoMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

data class MeshData(
    val vertices: FloatArray, // x, y, z, u, v (5 floats per vertex)
    val indices: ShortArray
) {
    val vertexCount: Int get() = vertices.size / 5
    val indexCount: Int get() = indices.size
}

data class StereoUvTransform(
    val scaleX: Float,
    val scaleY: Float,
    val offsetX: Float,
    val offsetY: Float
)

object VrMath {

    fun computeStereoUv(stereoMode: StereoMode, eyeIndex: Int): StereoUvTransform {
        val isRight = eyeIndex == 1
        return when (stereoMode) {
            StereoMode.MONO -> StereoUvTransform(1f, 1f, 0f, 0f)
            StereoMode.SIDE_BY_SIDE -> StereoUvTransform(
                scaleX = 0.5f,
                scaleY = 1f,
                offsetX = if (isRight) 0.5f else 0f,
                offsetY = 0f
            )
            StereoMode.TOP_BOTTOM -> StereoUvTransform(
                scaleX = 1f,
                scaleY = 0.5f,
                offsetX = 0f,
                // In OpenGL UV space before SurfaceTexture texMatrix, v in [0.5, 1.0] is top half
                offsetY = if (isRight) 0f else 0.5f
            )
        }
    }

    /**
     * Generates an inward-facing equirectangular 360° sphere centered at origin.
     * u = 0.5 maps directly ahead along -Z, v = 1 maps to +Y (top), v = 0 maps to -Y (bottom).
     */
    fun createSphereMesh(
        radius: Float = 18f,
        rings: Int = 64,
        sectors: Int = 64
    ): MeshData {
        val safeRings = rings.coerceIn(16, 128)
        val safeSectors = sectors.coerceIn(16, 128)
        val vertices = FloatArray((safeRings + 1) * (safeSectors + 1) * 5)
        val indices = ShortArray(safeRings * safeSectors * 6)

        var vIdx = 0
        for (r in 0..safeRings) {
            val v = r.toFloat() / safeRings.toFloat()
            val phi = v * PI.toFloat() // 0 (-Y) .. PI (+Y)
            val sinPhi = sin(phi)
            val cosPhi = cos(phi)

            for (s in 0..safeSectors) {
                val u = s.toFloat() / safeSectors.toFloat()
                val theta = u * (2f * PI.toFloat()) // PI = front (-Z)
                val x = -radius * sinPhi * sin(theta)
                val y = -radius * cosPhi
                val z = radius * sinPhi * cos(theta)

                vertices[vIdx++] = x
                vertices[vIdx++] = y
                vertices[vIdx++] = z
                vertices[vIdx++] = u
                vertices[vIdx++] = v
            }
        }

        var iIdx = 0
        val stride = safeSectors + 1
        for (r in 0 until safeRings) {
            for (s in 0 until safeSectors) {
                val a = (r * stride + s).toShort()
                val b = (r * stride + s + 1).toShort()
                val c = ((r + 1) * stride + s).toShort()
                val d = ((r + 1) * stride + s + 1).toShort()

                // Winding ordered for interior visibility
                indices[iIdx++] = a
                indices[iIdx++] = b
                indices[iIdx++] = c

                indices[iIdx++] = b
                indices[iIdx++] = d
                indices[iIdx++] = c
            }
        }
        return MeshData(vertices, indices)
    }

    /**
     * Generates an inward-facing 180° front hemisphere centered at origin.
     * u spans [0, 1] from -X (left) across -Z (front) to +X (right).
     */
    fun createHemisphereMesh(
        radius: Float = 18f,
        rings: Int = 48,
        sectors: Int = 48
    ): MeshData {
        val safeRings = rings.coerceIn(16, 128)
        val safeSectors = sectors.coerceIn(16, 128)
        val vertices = FloatArray((safeRings + 1) * (safeSectors + 1) * 5)
        val indices = ShortArray(safeRings * safeSectors * 6)

        var vIdx = 0
        for (r in 0..safeRings) {
            val v = r.toFloat() / safeRings.toFloat()
            val phi = v * PI.toFloat()
            val sinPhi = sin(phi)
            val cosPhi = cos(phi)

            for (s in 0..safeSectors) {
                val u = s.toFloat() / safeSectors.toFloat()
                val theta = (PI.toFloat() * 0.5f) + u * PI.toFloat()
                val x = -radius * sinPhi * sin(theta)
                val y = -radius * cosPhi
                val z = radius * sinPhi * cos(theta)

                vertices[vIdx++] = x
                vertices[vIdx++] = y
                vertices[vIdx++] = z
                vertices[vIdx++] = u
                vertices[vIdx++] = v
            }
        }

        var iIdx = 0
        val stride = safeSectors + 1
        for (r in 0 until safeRings) {
            for (s in 0 until safeSectors) {
                val a = (r * stride + s).toShort()
                val b = (r * stride + s + 1).toShort()
                val c = ((r + 1) * stride + s).toShort()
                val d = ((r + 1) * stride + s + 1).toShort()

                indices[iIdx++] = a
                indices[iIdx++] = b
                indices[iIdx++] = c

                indices[iIdx++] = b
                indices[iIdx++] = d
                indices[iIdx++] = c
            }
        }
        return MeshData(vertices, indices)
    }

    /**
     * Generates a flat or curved floating cinema screen placed at [distance] along -Z.
     */
    fun createCinemaScreenMesh(
        aspectRatio: Float = 16f / 9f,
        distance: Float = 2.8f,
        curveStrength: Float = 0.35f,
        segments: Int = 36,
        screenScale: Float = 1.0f
    ): MeshData {
        val safeAspect = aspectRatio.coerceIn(0.5f, 3.6f)
        val screenHeight = 1.85f * screenScale.coerceIn(0.5f, 1.8f)
        val screenWidth = screenHeight * safeAspect
        val safeSegs = segments.coerceIn(4, 72)

        val vertices = FloatArray((safeSegs + 1) * 2 * 5)
        val indices = ShortArray(safeSegs * 6)

        // When curveStrength > 0, bend edges gently toward the viewer along a cylindrical arc
        val maxAngle = (curveStrength.coerceIn(0f, 1f)) * (PI.toFloat() * 0.42f)

        var vIdx = 0
        for (row in 0..1) {
            val v = row.toFloat() // 0 = bottom, 1 = top
            val y = (v - 0.5f) * screenHeight

            for (col in 0..safeSegs) {
                val u = col.toFloat() / safeSegs.toFloat()
                val normX = u - 0.5f // -0.5 .. +0.5

                val x: Float
                val z: Float
                if (maxAngle < 0.01f) {
                    x = normX * screenWidth
                    z = -distance
                } else {
                    val arcRadius = screenWidth / maxAngle
                    val angle = normX * maxAngle
                    x = arcRadius * sin(angle)
                    // Center of screen stays at -distance, edges curve closer by arcRadius * (1 - cos(angle))
                    z = -distance + arcRadius * (1f - cos(angle))
                }

                vertices[vIdx++] = x
                vertices[vIdx++] = y
                vertices[vIdx++] = z
                vertices[vIdx++] = u
                vertices[vIdx++] = v
            }
        }

        var iIdx = 0
        val stride = safeSegs + 1
        for (s in 0 until safeSegs) {
            val bl = s.toShort()
            val br = (s + 1).toShort()
            val tl = (stride + s).toShort()
            val tr = (stride + s + 1).toShort()

            indices[iIdx++] = bl
            indices[iIdx++] = br
            indices[iIdx++] = tl

            indices[iIdx++] = br
            indices[iIdx++] = tr
            indices[iIdx++] = tl
        }
        return MeshData(vertices, indices)
    }

    /**
     * Generates a fullscreen NDC quad [-1..1] for post-process / lens barrel distortion pass.
     */
    fun createFullscreenQuadMesh(): MeshData {
        val vertices = floatArrayOf(
            -1f, -1f, 0f, 0f, 0f,
             1f, -1f, 0f, 1f, 0f,
            -1f,  1f, 0f, 0f, 1f,
             1f,  1f, 0f, 1f, 1f
        )
        val indices = shortArrayOf(0, 1, 2, 1, 3, 2)
        return MeshData(vertices, indices)
    }

    /**
     * Generates 3D auditorium seat rows (velvet red seatbacks + seat cushions) positioned
     * in tiered rows around and in front of the viewer for the VR Cinema Theater.
     * Encodes UV.x = surface role (0.2 = red velvet seat, 0.8 = dark structural riser/floor).
     */
    fun createTheaterSeatsMesh(): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()

        fun addQuad(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            uTag: Float, vShade: Float
        ) {
            val base = (verts.size / 5).toShort()
            verts.addAll(listOf(x0, y0, z0, uTag, vShade))
            verts.addAll(listOf(x1, y1, z1, uTag, vShade))
            verts.addAll(listOf(x2, y2, z2, uTag, vShade))
            verts.addAll(listOf(x3, y3, z3, uTag, vShade))
            inds.addAll(listOf(base, (base + 1).toShort(), (base + 2).toShort()))
            inds.addAll(listOf(base, (base + 2).toShort(), (base + 3).toShort()))
        }

        val rows = listOf(-1.6f, -2.55f, 1.1f, 2.0f)
        rows.forEachIndexed { rowIdx, zPos ->
            val yBase = -1.25f - rowIdx * 0.08f
            // Tiered dark floor deck strip under each row
            addQuad(
                -4.8f, yBase - 0.05f, zPos + 0.42f,
                 4.8f, yBase - 0.05f, zPos + 0.42f,
                 4.8f, yBase - 0.05f, zPos - 0.45f,
                -4.8f, yBase - 0.05f, zPos - 0.45f,
                0.85f, 0.35f
            )
            // Left and right cinema seat banks leaving a center aisle
            val colX = listOf(-3.4f, -2.4f, -1.4f, 1.4f, 2.4f, 3.4f)
            for (cx in colX) {
                val hw = 0.38f
                // Red velvet backrest facing viewer (+Z) and slightly front/back
                addQuad(
                    cx - hw, yBase + 0.05f, zPos + 0.14f,
                    cx + hw, yBase + 0.05f, zPos + 0.14f,
                    cx + hw, yBase + 0.72f, zPos + 0.10f,
                    cx - hw, yBase + 0.72f, zPos + 0.10f,
                    0.20f, 0.92f
                )
                // Back face of backrest
                addQuad(
                    cx + hw, yBase + 0.05f, zPos + 0.04f,
                    cx - hw, yBase + 0.05f, zPos + 0.04f,
                    cx - hw, yBase + 0.72f, zPos + 0.02f,
                    cx + hw, yBase + 0.72f, zPos + 0.02f,
                    0.20f, 0.55f
                )
                // Top cushion rim
                addQuad(
                    cx - hw, yBase + 0.72f, zPos + 0.10f,
                    cx + hw, yBase + 0.72f, zPos + 0.10f,
                    cx + hw, yBase + 0.72f, zPos + 0.02f,
                    cx - hw, yBase + 0.72f, zPos + 0.02f,
                    0.20f, 1.0f
                )
                // Seat bottom cushion
                addQuad(
                    cx - hw, yBase + 0.12f, zPos - 0.34f,
                    cx + hw, yBase + 0.12f, zPos - 0.34f,
                    cx + hw, yBase + 0.12f, zPos + 0.12f,
                    cx - hw, yBase + 0.12f, zPos + 0.12f,
                    0.20f, 0.75f
                )
            }
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray())
    }

    fun perspectiveMatrix(
        out: FloatArray,
        fovDegrees: Float,
        aspect: Float,
        near: Float = 0.05f,
        far: Float = 60f
    ) {
        val safeFov = fovDegrees.coerceIn(45f, 125f)
        val f = 1.0f / tan((safeFov * (PI / 180.0) * 0.5)).toFloat()
        val safeAspect = aspect.coerceAtLeast(0.1f)
        out.fill(0f)
        out[0] = f / safeAspect
        out[5] = f
        out[10] = (far + near) / (near - far)
        out[11] = -1f
        out[14] = (2f * far * near) / (near - far)
    }

    fun multiplyMatrices(out: FloatArray, lhs: FloatArray, rhs: FloatArray) {
        val tmp = FloatArray(16)
        for (col in 0 until 4) {
            for (row in 0 until 4) {
                var sum = 0f
                for (k in 0 until 4) {
                    sum += lhs[k * 4 + row] * rhs[col * 4 + k]
                }
                tmp[col * 4 + row] = sum
            }
        }
        tmp.copyInto(out)
    }
}
