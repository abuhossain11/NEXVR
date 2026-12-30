package com.nexvr.app.mr.camera

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Handler
import android.os.Looper
import com.nexvr.app.data.model.NexVrSettings
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import java.util.concurrent.atomic.AtomicBoolean
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs

private object PassthroughShaders {
    const val VERTEX = """#version 300 es
precision highp float;

layout(location = 0) in vec2 aPosition;
layout(location = 1) in vec2 aTexCoord;

uniform mat4 uTexMatrix;
out vec2 vUv;
out vec2 vRawUv;

void main() {
    gl_Position = vec4(aPosition, 0.0, 1.0);
    vRawUv = aTexCoord;
    vUv = (uTexMatrix * vec4(aTexCoord, 0.0, 1.0)).xy;
}
"""

    const val FRAGMENT = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;

in vec2 vUv;
in vec2 vRawUv;

uniform samplerExternalOES uCameraTexture;
uniform mat4 uTexMatrix;
uniform float uPassthroughEnabled;
uniform float uZoom;
uniform vec2 uOffset;
uniform float uBrightness;
uniform float uDimming;
uniform vec2 uAspectScale;
uniform float uBarrelEnabled;
uniform float uLensShiftX;

out vec4 fragColor;

vec2 applyBarrel(vec2 uv, float shiftX) {
    vec2 center = vec2(0.5 + shiftX, 0.5);
    vec2 delta = (uv - center) * 2.0;
    float r2 = dot(delta, delta);
    float scale = 1.0 + 0.16 * r2 + 0.05 * r2 * r2;
    return center + (delta * scale) * 0.47;
}

void main() {
    if (uPassthroughEnabled < 0.5) {
        // Dark futuristic space backdrop when camera passthrough is toggled off
        float gridDist = length(vRawUv - 0.5);
        vec3 space = mix(vec3(0.03, 0.045, 0.095), vec3(0.015, 0.018, 0.035), gridDist * 1.4);
        fragColor = vec4(space, 1.0);
        return;
    }

    vec2 baseUv = vRawUv;
    float vignette = 1.0;
    if (uBarrelEnabled > 0.5) {
        baseUv = applyBarrel(vRawUv, uLensShiftX);
        if (baseUv.x < 0.0 || baseUv.x > 1.0 || baseUv.y < 0.0 || baseUv.y > 1.0) {
            fragColor = vec4(0.015, 0.018, 0.028, 1.0);
            return;
        }
        vec2 edge = abs(baseUv - 0.5) * 2.0;
        vignette = 1.0 - smoothstep(0.88, 1.02, max(edge.x, edge.y));
    }

    // Center-crop aspect compensation + user zoom + alignment offset
    vec2 centered = (baseUv - 0.5) * uAspectScale / max(uZoom, 0.5) + 0.5 + uOffset;
    if (centered.x < 0.0 || centered.x > 1.0 || centered.y < 0.0 || centered.y > 1.0) {
        fragColor = vec4(0.015, 0.018, 0.03, 1.0);
        return;
    }

    vec2 finalUv = clamp((uTexMatrix * vec4(centered, 0.0, 1.0)).xy, 0.0, 1.0);
    vec3 rgb = texture(uCameraTexture, finalUv).rgb;
    rgb = clamp(rgb * uBrightness, 0.0, 1.0) * (1.0 - uDimming) * vignette;
    fragColor = vec4(rgb, 1.0);
}
"""
}

class CameraPassthroughRenderer(
    private val onSurfaceTextureReady: (SurfaceTexture) -> Unit,
    private val onFpsSample: ((Int) -> Unit)? = null
) : GLSurfaceView.Renderer {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val frameAvailable = AtomicBoolean(false)

    @Volatile
    var settings: NexVrSettings = NexVrSettings.DEFAULT

    @Volatile
    private var cameraWidth = 1280

    @Volatile
    private var cameraHeight = 720

    private var viewportWidth = 1
    private var viewportHeight = 1

    private var oesTexId = 0
    private var surfaceTexture: SurfaceTexture? = null
    private var program = 0
    private var vboId = 0
    private var iboId = 0

    private val texMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }

    private var fpsCount = 0
    private var fpsStartNs = 0L

    fun updateCameraDimensions(width: Int, height: Int) {
        if (width > 0 && height > 0) {
            cameraWidth = width
            cameraHeight = height
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.02f, 0.024f, 0.045f, 1f)
        program = createProgram(PassthroughShaders.VERTEX, PassthroughShaders.FRAGMENT)

        val texs = IntArray(1)
        GLES30.glGenTextures(1, texs, 0)
        oesTexId = texs[0]
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        val verts = floatArrayOf(
            -1f, -1f, 0f, 0f,
             1f, -1f, 1f, 0f,
            -1f,  1f, 0f, 1f,
             1f,  1f, 1f, 1f
        )
        val indices = shortArrayOf(0, 1, 2, 1, 3, 2)

        val bufs = IntArray(2)
        GLES30.glGenBuffers(2, bufs, 0)
        vboId = bufs[0]
        iboId = bufs[1]

        val vb: FloatBuffer = ByteBuffer.allocateDirect(verts.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(verts); position(0) }
        val ib: ShortBuffer = ByteBuffer.allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder()).asShortBuffer().apply { put(indices); position(0) }

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, verts.size * 4, vb, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, iboId)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices.size * 2, ib, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)

        val st = SurfaceTexture(oesTexId)
        st.setOnFrameAvailableListener { frameAvailable.set(true) }
        surfaceTexture = st
        mainHandler.post { onSurfaceTextureReady(st) }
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

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        if (program == 0) return

        val cfg = settings
        GLES30.glUseProgram(program)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)

        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uCameraTexture"), 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(program, "uTexMatrix"), 1, false, texMatrix, 0)
        GLES30.glUniform1f(
            GLES30.glGetUniformLocation(program, "uPassthroughEnabled"),
            if (cfg.passthroughEnabled) 1f else 0f
        )
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uZoom"), cfg.passthroughZoom)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uBrightness"), cfg.passthroughBrightness)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uDimming"), cfg.passthroughDimming)

        if (cfg.vrModeEnabled) {
            val eyeW = (viewportWidth / 2).coerceAtLeast(1)
            val eyeH = viewportHeight
            val (sx, sy) = computeAspectScale(eyeW, eyeH)
            val ipdShift = ((cfg.ipdMm - 63f) / 63f) * 0.05f

            for (eye in 0..1) {
                val xOrigin = if (eye == 0) 0 else eyeW
                GLES30.glViewport(xOrigin, 0, eyeW, eyeH)
                val shift = if (eye == 0) ipdShift else -ipdShift
                val eyeOffsetX = cfg.passthroughOffsetX + (if (eye == 0) -0.008f else 0.008f)
                GLES30.glUniform2f(GLES30.glGetUniformLocation(program, "uOffset"), eyeOffsetX, cfg.passthroughOffsetY)
                GLES30.glUniform2f(GLES30.glGetUniformLocation(program, "uAspectScale"), sx, sy)
                GLES30.glUniform1f(
                    GLES30.glGetUniformLocation(program, "uBarrelEnabled"),
                    if (cfg.barrelDistortionEnabled) 1f else 0f
                )
                GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uLensShiftX"), shift)
                drawQuad()
            }
        } else {
            GLES30.glViewport(0, 0, viewportWidth, viewportHeight)
            val (sx, sy) = computeAspectScale(viewportWidth, viewportHeight)
            GLES30.glUniform2f(
                GLES30.glGetUniformLocation(program, "uOffset"),
                cfg.passthroughOffsetX,
                cfg.passthroughOffsetY
            )
            GLES30.glUniform2f(GLES30.glGetUniformLocation(program, "uAspectScale"), sx, sy)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uBarrelEnabled"), 0f)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uLensShiftX"), 0f)
            drawQuad()
        }

        updateFps()
    }

    private fun computeAspectScale(viewW: Int, viewH: Int): Pair<Float, Float> {
        val viewAspect = viewW.toFloat() / viewH.toFloat().coerceAtLeast(1f)
        val camAspect = cameraWidth.toFloat() / cameraHeight.toFloat().coerceAtLeast(1f)
        if (abs(viewAspect - camAspect) < 0.01f) return 1f to 1f
        return if (viewAspect > camAspect) {
            1f to (camAspect / viewAspect)
        } else {
            (viewAspect / camAspect) to 1f
        }
    }

    private fun drawQuad() {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, iboId)

        val stride = 4 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, stride, 2 * 4)

        GLES30.glDrawElements(GLES30.GL_TRIANGLES, 6, GLES30.GL_UNSIGNED_SHORT, 0)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    private fun updateFps() {
        val now = System.nanoTime()
        if (fpsStartNs == 0L) {
            fpsStartNs = now
            return
        }
        fpsCount++
        val elapsed = now - fpsStartNs
        if (elapsed >= 1_000_000_000L) {
            val fps = ((fpsCount * 1_000_000_000.0) / elapsed).toInt()
            fpsCount = 0
            fpsStartNs = now
            onFpsSample?.let { cb -> mainHandler.post { cb(fps) } }
        }
    }

    fun release() {
        if (vboId != 0 || iboId != 0) {
            GLES30.glDeleteBuffers(2, intArrayOf(vboId, iboId), 0)
            vboId = 0
            iboId = 0
        }
        if (oesTexId != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(oesTexId), 0)
            oesTexId = 0
        }
        if (program != 0) {
            GLES30.glDeleteProgram(program)
            program = 0
        }
        surfaceTexture?.release()
        surfaceTexture = null
    }

    private fun createProgram(vsSrc: String, fsSrc: String): Int {
        val vs = compile(GLES30.GL_VERTEX_SHADER, vsSrc)
        val fs = compile(GLES30.GL_FRAGMENT_SHADER, fsSrc)
        if (vs == 0 || fs == 0) return 0
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        val status = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, status, 0)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        if (status[0] == 0) {
            GLES30.glDeleteProgram(prog)
            return 0
        }
        return prog
    }

    private fun compile(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        val ok = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) {
            GLES30.glDeleteShader(shader)
            return 0
        }
        return shader
    }
}

@SuppressLint("ViewConstructor")
class MrPassthroughGlView(
    context: Context,
    onSurfaceTextureReady: (SurfaceTexture) -> Unit,
    onFpsSample: ((Int) -> Unit)? = null
) : GLSurfaceView(context) {

    val renderer: CameraPassthroughRenderer

    init {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        renderer = CameraPassthroughRenderer(
            onSurfaceTextureReady = onSurfaceTextureReady,
            onFpsSample = onFpsSample
        )
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun applySettings(settings: NexVrSettings) {
        renderer.settings = settings
    }

    fun releaseRenderer() {
        queueEvent { renderer.release() }
    }
}
