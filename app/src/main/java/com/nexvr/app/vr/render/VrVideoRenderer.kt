package com.nexvr.app.vr.render

import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.os.Handler
import android.os.Looper
import android.view.Surface
import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.data.model.StereoMode
import com.nexvr.app.data.model.VrProjectionMode
import com.nexvr.app.vr.math.MeshData
import com.nexvr.app.vr.math.VrMath
import com.nexvr.app.vr.sensor.HeadTracker
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import java.util.concurrent.atomic.AtomicBoolean
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

private class GpuMesh(meshData: MeshData) {
    private val vboId: Int
    private val iboId: Int
    val indexCount: Int = meshData.indexCount

    init {
        val buffers = IntArray(2)
        GLES30.glGenBuffers(2, buffers, 0)
        vboId = buffers[0]
        iboId = buffers[1]

        val vertexBuffer: FloatBuffer = ByteBuffer
            .allocateDirect(meshData.vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(meshData.vertices)
                position(0)
            }

        val indexBuffer: ShortBuffer = ByteBuffer
            .allocateDirect(meshData.indices.size * 2)
            .order(ByteOrder.nativeOrder())
            .asShortBuffer()
            .apply {
                put(meshData.indices)
                position(0)
            }

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glBufferData(
            GLES30.GL_ARRAY_BUFFER,
            meshData.vertices.size * 4,
            vertexBuffer,
            GLES30.GL_STATIC_DRAW
        )

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, iboId)
        GLES30.glBufferData(
            GLES30.GL_ELEMENT_ARRAY_BUFFER,
            meshData.indices.size * 2,
            indexBuffer,
            GLES30.GL_STATIC_DRAW
        )

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    fun draw() {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, iboId)

        val stride = 5 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)

        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, stride, 3 * 4)

        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_SHORT, 0)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    fun release() {
        GLES30.glDeleteBuffers(2, intArrayOf(vboId, iboId), 0)
    }
}

class VrVideoRenderer(
    private val headTracker: HeadTracker,
    private val onSurfaceReady: (Surface) -> Unit,
    private val onFpsSample: ((Int) -> Unit)? = null
) : GLSurfaceView.Renderer {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val frameAvailable = AtomicBoolean(false)

    @Volatile
    var settings: NexVrSettings = NexVrSettings.DEFAULT

    @Volatile
    var projectionMode: VrProjectionMode = VrProjectionMode.CINEMA_CURVED

    @Volatile
    var stereoMode: StereoMode = StereoMode.MONO

    @Volatile
    private var videoAspectRatio: Float = 16f / 9f

    @Volatile
    private var videoTexWidth: Int = 1920

    @Volatile
    private var videoTexHeight: Int = 1080

    @Volatile
    private var cinemaMeshDirty: Boolean = true

    @Volatile
    private var sphereMeshDirty: Boolean = false

    private var lastCurveStrength = -1f
    private var lastDistance = -1f
    private var lastAspect = -1f
    private var lastScreenScale = -1f
    private var lastSphereSegments = 64

    private var oesTextureId = 0
    private var surfaceTexture: SurfaceTexture? = null
    private var decoderSurface: Surface? = null

    private var videoProgram = 0
    private var theaterProgram = 0
    private var quadProgram = 0

    // Offscreen FBO for per-eye barrel distortion pass
    private var eyeFboId = 0
    private var eyeFboTexId = 0
    private var eyeFboDepthId = 0
    private var eyeFboWidth = 0
    private var eyeFboHeight = 0

    private var sphereMesh: GpuMesh? = null
    private var hemisphereMesh: GpuMesh? = null
    private var cinemaMesh: GpuMesh? = null
    private var theaterDomeMesh: GpuMesh? = null
    private var theaterSeatsMesh: GpuMesh? = null
    private var quadMesh: GpuMesh? = null

    private var viewportWidth = 1
    private var viewportHeight = 1

    private val texMatrix = FloatArray(16).apply { android.opengl.Matrix.setIdentityM(this, 0) }
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var fpsCounter = 0
    private var fpsWindowStartNs = 0L

    fun updateVideoDimensions(width: Int, height: Int) {
        if (width > 0 && height > 0) {
            videoTexWidth = width
            videoTexHeight = height
            val rawAspect = width.toFloat() / height.toFloat()
            val effectiveAspect = when (stereoMode) {
                StereoMode.SIDE_BY_SIDE -> (rawAspect * 0.5f).coerceAtLeast(0.8f)
                StereoMode.TOP_BOTTOM -> (rawAspect * 2.0f).coerceAtMost(3.2f)
                StereoMode.MONO -> rawAspect
            }
            if (kotlin.math.abs(effectiveAspect - videoAspectRatio) > 0.02f) {
                videoAspectRatio = effectiveAspect
                cinemaMeshDirty = true
            }
        }
    }

    fun markGeometryDirty() {
        cinemaMeshDirty = true
        sphereMeshDirty = true
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.02f, 0.024f, 0.045f, 1f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)

        videoProgram = createProgram(VrShaders.VIDEO_VERTEX_SHADER, VrShaders.VIDEO_FRAGMENT_SHADER)
        theaterProgram = createProgram(VrShaders.THEATER_VERTEX_SHADER, VrShaders.THEATER_FRAGMENT_SHADER)
        quadProgram = createProgram(VrShaders.EYE_QUAD_VERTEX_SHADER, VrShaders.EYE_QUAD_FRAGMENT_SHADER)

        val texIds = IntArray(1)
        GLES30.glGenTextures(1, texIds, 0)
        oesTextureId = texIds[0]

        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
        GLES30.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES30.GL_TEXTURE_MIN_FILTER,
            GLES30.GL_LINEAR
        )
        GLES30.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES30.GL_TEXTURE_MAG_FILTER,
            GLES30.GL_LINEAR
        )
        GLES30.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES30.GL_TEXTURE_WRAP_S,
            GLES30.GL_CLAMP_TO_EDGE
        )
        GLES30.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES30.GL_TEXTURE_WRAP_T,
            GLES30.GL_CLAMP_TO_EDGE
        )

        val st = SurfaceTexture(oesTextureId)
        st.setOnFrameAvailableListener {
            frameAvailable.set(true)
        }
        surfaceTexture = st
        val surface = Surface(st)
        decoderSurface = surface

        val segs = settings.performancePreset.sphereSegments
        lastSphereSegments = segs
        sphereMesh = GpuMesh(VrMath.createSphereMesh(18f, segs, segs))
        hemisphereMesh = GpuMesh(VrMath.createHemisphereMesh(18f, segs, segs))
        theaterDomeMesh = GpuMesh(VrMath.createSphereMesh(22f, 36, 36))
        theaterSeatsMesh = GpuMesh(VrMath.createTheaterSeatsMesh())
        quadMesh = GpuMesh(VrMath.createFullscreenQuadMesh())
        rebuildCinemaMeshIfNeeded()

        mainHandler.post { onSurfaceReady(surface) }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportWidth = width.coerceAtLeast(1)
        viewportHeight = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, viewportWidth, viewportHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        if (frameAvailable.compareAndSet(true, false)) {
            try {
                surfaceTexture?.updateTexImage()
                surfaceTexture?.getTransformMatrix(texMatrix)
            } catch (_: Exception) {
            }
        }

        val currentSettings = settings
        rebuildCinemaMeshIfNeeded(currentSettings)
        rebuildSphereMeshIfNeeded(currentSettings)

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        if (currentSettings.vrModeEnabled) {
            renderStereoscopic(currentSettings)
        } else {
            renderMonoscopic(currentSettings)
        }

        updateFpsCounter()
    }

    private fun renderMonoscopic(cfg: NexVrSettings) {
        GLES30.glViewport(0, 0, viewportWidth, viewportHeight)
        val aspect = viewportWidth.toFloat() / viewportHeight.toFloat()
        renderEyeScene(
            eyeIndex = 0,
            aspect = aspect,
            eyeOffsetMeters = 0f,
            cfg = cfg
        )
    }

    private fun renderStereoscopic(cfg: NexVrSettings) {
        val eyeWidth = (viewportWidth / 2).coerceAtLeast(1)
        val eyeHeight = viewportHeight.coerceAtLeast(1)
        val aspect = eyeWidth.toFloat() / eyeHeight.toFloat()
        val ipdMeters = (cfg.ipdMm * 0.001f).coerceIn(0.055f, 0.075f)
        val halfIpd = ipdMeters * 0.5f
        val scale = cfg.performancePreset.renderScale
        val targetFboW = (eyeWidth * scale).toInt().coerceIn(256, 2048)
        val targetFboH = (eyeHeight * scale).toInt().coerceIn(256, 2048)

        ensureEyeFbo(targetFboW, targetFboH)

        val ipdShiftNormalized = ((cfg.ipdMm - 63f) / 63f) * 0.06f

        for (eye in 0..1) {
            val eyeOffset = if (eye == 0) -halfIpd else halfIpd
            if (eyeFboId != 0) {
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, eyeFboId)
                GLES30.glViewport(0, 0, eyeFboWidth, eyeFboHeight)
                GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

                renderEyeScene(eye, aspect, eyeOffset, cfg)

                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
                val xOrigin = if (eye == 0) 0 else eyeWidth
                GLES30.glViewport(xOrigin, 0, eyeWidth, eyeHeight)
                GLES30.glDisable(GLES30.GL_DEPTH_TEST)

                GLES30.glUseProgram(quadProgram)
                GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, eyeFboTexId)
                GLES30.glUniform1i(GLES30.glGetUniformLocation(quadProgram, "uEyeTexture"), 0)
                GLES30.glUniform1f(
                    GLES30.glGetUniformLocation(quadProgram, "uDistortionEnabled"),
                    if (cfg.barrelDistortionEnabled) 1f else 0f
                )
                val shift = if (eye == 0) -ipdShiftNormalized else ipdShiftNormalized
                GLES30.glUniform1f(
                    GLES30.glGetUniformLocation(quadProgram, "uLensCenterShiftX"),
                    shift
                )
                quadMesh?.draw()
                GLES30.glEnable(GLES30.GL_DEPTH_TEST)
            } else {
                val xOrigin = if (eye == 0) 0 else eyeWidth
                GLES30.glViewport(xOrigin, 0, eyeWidth, eyeHeight)
                renderEyeScene(eye, aspect, eyeOffset, cfg)
            }
        }
    }

    private fun renderEyeScene(
        eyeIndex: Int,
        aspect: Float,
        eyeOffsetMeters: Float,
        cfg: NexVrSettings
    ) {
        VrMath.perspectiveMatrix(projMatrix, cfg.fovDegrees, aspect, 0.05f, 60f)
        headTracker.writeViewMatrix(viewMatrix, eyeOffsetMeters)
        VrMath.multiplyMatrices(mvpMatrix, projMatrix, viewMatrix)

        val currentProj = projectionMode
        if (currentProj == VrProjectionMode.CINEMA_FLAT || currentProj == VrProjectionMode.CINEMA_CURVED) {
            GLES30.glUseProgram(theaterProgram)
            GLES30.glUniformMatrix4fv(
                GLES30.glGetUniformLocation(theaterProgram, "uMvpMatrix"),
                1,
                false,
                mvpMatrix,
                0
            )
            GLES30.glUniform1f(GLES30.glGetUniformLocation(theaterProgram, "uTheaterLight"), cfg.cinemaTheaterLighting)

            GLES30.glDepthMask(false)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(theaterProgram, "uSeatPass"), 0f)
            theaterDomeMesh?.draw()
            GLES30.glDepthMask(true)

            // Draw rows of 3D red cinema seats & tiered risers
            GLES30.glUniform1f(GLES30.glGetUniformLocation(theaterProgram, "uSeatPass"), 1f)
            theaterSeatsMesh?.draw()
        }

        val mesh = when (currentProj) {
            VrProjectionMode.VR_360 -> sphereMesh
            VrProjectionMode.VR_180 -> hemisphereMesh
            VrProjectionMode.CINEMA_FLAT, VrProjectionMode.CINEMA_CURVED -> cinemaMesh
        } ?: return

        val uv = VrMath.computeStereoUv(stereoMode, eyeIndex)
        val sharpStrength = if (cfg.sharpeningEnabled && cfg.performancePreset.allowSharpening) 1.0f else 0.0f

        GLES30.glUseProgram(videoProgram)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)

        GLES30.glUniform1i(GLES30.glGetUniformLocation(videoProgram, "uVideoTexture"), 0)
        GLES30.glUniformMatrix4fv(
            GLES30.glGetUniformLocation(videoProgram, "uMvpMatrix"),
            1,
            false,
            mvpMatrix,
            0
        )
        GLES30.glUniformMatrix4fv(
            GLES30.glGetUniformLocation(videoProgram, "uTexMatrix"),
            1,
            false,
            texMatrix,
            0
        )
        GLES30.glUniform2f(
            GLES30.glGetUniformLocation(videoProgram, "uUvScale"),
            uv.scaleX,
            uv.scaleY
        )
        GLES30.glUniform2f(
            GLES30.glGetUniformLocation(videoProgram, "uUvOffset"),
            uv.offsetX,
            uv.offsetY
        )
        GLES30.glUniform1f(
            GLES30.glGetUniformLocation(videoProgram, "uBrightness"),
            cfg.brightnessBoost
        )
        GLES30.glUniform1f(
            GLES30.glGetUniformLocation(videoProgram, "uSharpening"),
            sharpStrength
        )
        GLES30.glUniform2f(
            GLES30.glGetUniformLocation(videoProgram, "uTexelSize"),
            1f / videoTexWidth.coerceAtLeast(320).toFloat(),
            1f / videoTexHeight.coerceAtLeast(240).toFloat()
        )

        mesh.draw()
    }

    private fun rebuildCinemaMeshIfNeeded(cfg: NexVrSettings = settings) {
        val curve = if (projectionMode == VrProjectionMode.CINEMA_FLAT) 0f else cfg.screenCurveStrength
        val dist = cfg.cinemaScreenDistance
        val scale = cfg.cinemaScreenSize
        val aspect = videoAspectRatio

        if (!cinemaMeshDirty &&
            kotlin.math.abs(curve - lastCurveStrength) < 0.01f &&
            kotlin.math.abs(dist - lastDistance) < 0.02f &&
            kotlin.math.abs(scale - lastScreenScale) < 0.02f &&
            kotlin.math.abs(aspect - lastAspect) < 0.02f
        ) {
            return
        }

        cinemaMesh?.release()
        cinemaMesh = GpuMesh(
            VrMath.createCinemaScreenMesh(
                aspectRatio = aspect,
                distance = dist,
                curveStrength = curve,
                screenScale = scale
            )
        )
        lastCurveStrength = curve
        lastDistance = dist
        lastScreenScale = scale
        lastAspect = aspect
        cinemaMeshDirty = false
    }

    private fun rebuildSphereMeshIfNeeded(cfg: NexVrSettings) {
        val segs = cfg.performancePreset.sphereSegments
        if (!sphereMeshDirty && segs == lastSphereSegments) return
        sphereMesh?.release()
        hemisphereMesh?.release()
        sphereMesh = GpuMesh(VrMath.createSphereMesh(18f, segs, segs))
        hemisphereMesh = GpuMesh(VrMath.createHemisphereMesh(18f, segs, segs))
        lastSphereSegments = segs
        sphereMeshDirty = false
    }

    private fun ensureEyeFbo(width: Int, height: Int) {
        if (eyeFboId != 0 && eyeFboWidth == width && eyeFboHeight == height) return
        releaseEyeFbo()

        val fbos = IntArray(1)
        val texs = IntArray(1)
        val rbos = IntArray(1)

        GLES30.glGenFramebuffers(1, fbos, 0)
        GLES30.glGenTextures(1, texs, 0)
        GLES30.glGenRenderbuffers(1, rbos, 0)

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texs[0])
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D,
            0,
            GLES30.GL_RGBA8,
            width,
            height,
            0,
            GLES30.GL_RGBA,
            GLES30.GL_UNSIGNED_BYTE,
            null
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, rbos[0])
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT16, width, height)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbos[0])
        GLES30.glFramebufferTexture2D(
            GLES30.GL_FRAMEBUFFER,
            GLES30.GL_COLOR_ATTACHMENT0,
            GLES30.GL_TEXTURE_2D,
            texs[0],
            0
        )
        GLES30.glFramebufferRenderbuffer(
            GLES30.GL_FRAMEBUFFER,
            GLES30.GL_DEPTH_ATTACHMENT,
            GLES30.GL_RENDERBUFFER,
            rbos[0]
        )

        val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)

        if (status == GLES30.GL_FRAMEBUFFER_COMPLETE) {
            eyeFboId = fbos[0]
            eyeFboTexId = texs[0]
            eyeFboDepthId = rbos[0]
            eyeFboWidth = width
            eyeFboHeight = height
        } else {
            GLES30.glDeleteFramebuffers(1, fbos, 0)
            GLES30.glDeleteTextures(1, texs, 0)
            GLES30.glDeleteRenderbuffers(1, rbos, 0)
            eyeFboId = 0
        }
    }

    private fun releaseEyeFbo() {
        if (eyeFboId != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(eyeFboId), 0)
        if (eyeFboTexId != 0) GLES30.glDeleteTextures(1, intArrayOf(eyeFboTexId), 0)
        if (eyeFboDepthId != 0) GLES30.glDeleteRenderbuffers(1, intArrayOf(eyeFboDepthId), 0)
        eyeFboId = 0
        eyeFboTexId = 0
        eyeFboDepthId = 0
        eyeFboWidth = 0
        eyeFboHeight = 0
    }

    private fun updateFpsCounter() {
        val now = System.nanoTime()
        if (fpsWindowStartNs == 0L) {
            fpsWindowStartNs = now
            return
        }
        fpsCounter++
        val elapsedNs = now - fpsWindowStartNs
        if (elapsedNs >= 1_000_000_000L) {
            val fps = ((fpsCounter * 1_000_000_000.0) / elapsedNs).toInt()
            fpsCounter = 0
            fpsWindowStartNs = now
            onFpsSample?.let { cb -> mainHandler.post { cb(fps) } }
        }
    }

    fun release() {
        sphereMesh?.release()
        hemisphereMesh?.release()
        cinemaMesh?.release()
        theaterDomeMesh?.release()
        theaterSeatsMesh?.release()
        quadMesh?.release()
        releaseEyeFbo()

        if (oesTextureId != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(oesTextureId), 0)
            oesTextureId = 0
        }
        if (videoProgram != 0) GLES30.glDeleteProgram(videoProgram)
        if (theaterProgram != 0) GLES30.glDeleteProgram(theaterProgram)
        if (quadProgram != 0) GLES30.glDeleteProgram(quadProgram)
        videoProgram = 0
        theaterProgram = 0
        quadProgram = 0

        decoderSurface?.release()
        decoderSurface = null
        surfaceTexture?.release()
        surfaceTexture = null
    }

    private fun createProgram(vertexSource: String, fragmentSource: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertexSource)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSource)
        if (vs == 0 || fs == 0) return 0

        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, vs)
        GLES30.glAttachShader(program, fs)
        GLES30.glLinkProgram(program)

        val linkStatus = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, linkStatus, 0)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)

        if (linkStatus[0] == 0) {
            GLES30.glDeleteProgram(program)
            return 0
        }
        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            GLES30.glDeleteShader(shader)
            return 0
        }
        return shader
    }
}
