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
import android.view.Surface
import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.data.model.RoomEnvironment
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import java.util.concurrent.atomic.AtomicBoolean
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class PassthroughProjectionInfo(
    val aspectScaleX: Float = 1f,
    val aspectScaleY: Float = 1f
)

private object PassthroughShaders {
    const val VERTEX = """#version 300 es
precision highp float;

layout(location = 0) in vec2 aPosition;
layout(location = 1) in vec2 aTexCoord;

out vec2 vRawUv;

void main() {
    gl_Position = vec4(aPosition, 0.0, 1.0);
    vRawUv = aTexCoord;
}
"""

    const val FRAGMENT = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;

in vec2 vRawUv;

uniform samplerExternalOES uCameraTexture;
uniform mat4 uTexMatrix;
uniform vec2 uUvRot;
uniform mat4 uHeadWorldRot;
uniform float uPassthroughEnabled;
uniform float uEnvId;
uniform float uTimeSec;
uniform float uZoom;
uniform vec2 uOffset;
uniform float uBrightness;
uniform float uDimming;
uniform vec2 uAspectScale;
uniform float uBarrelEnabled;
uniform float uDistortionK;
uniform float uLensScale;
uniform float uSharpen;
uniform float uSoften;
uniform vec2 uTexelSize;
uniform float uLensShiftX;

out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

// True 360-degree 3D ray-casted virtual environments supporting yaw, pitch, and roll
vec3 renderEnvironment3D(vec3 dir, float envId) {
    float elev = asin(clamp(dir.y, -1.0, 1.0)); // -PI/2 .. +PI/2
    float azim = atan(dir.x, -dir.z);          // -PI .. +PI
    float u = azim / 6.2831853 + 0.5;
    float v = elev / 3.14159265 + 0.5;

    if (envId < 1.5) {
        // 1: Mountain Sunset — warm horizon, alpine silhouettes, golden sun glow
        vec3 sky = mix(vec3(0.95, 0.44, 0.24), vec3(0.14, 0.12, 0.36), smoothstep(-0.02, 0.62, dir.y));
        float sun = smoothstep(0.11, 0.06, length(dir - normalize(vec3(0.12, 0.13, -0.98))));
        float sunHalo = exp(-length(dir - normalize(vec3(0.12, 0.13, -0.98))) * 5.0) * 0.45;
        float ridge1 = 0.085 * abs(sin(azim * 3.0 + 0.4)) + 0.03 * cos(azim * 7.0);
        float ridge2 = 0.045 * abs(cos(azim * 4.5 - 0.6)) - 0.015;
        vec3 col = sky + vec3(1.0, 0.78, 0.40) * (sun + sunHalo);
        float m1 = 1.0 - smoothstep(ridge1 - 0.012, ridge1 + 0.012, dir.y);
        float m2 = 1.0 - smoothstep(ridge2 - 0.012, ridge2 + 0.012, dir.y);
        col = mix(col, vec3(0.24, 0.14, 0.26), m1 * 0.85);
        col = mix(col, vec3(0.08, 0.06, 0.12), m2);
        return col;
    } else if (envId < 2.5) {
        // 2: Snow Forest — crisp twilight alpine sky, pine silhouettes, gentle snow drift
        vec3 sky = mix(vec3(0.68, 0.80, 0.92), vec3(0.20, 0.33, 0.56), smoothstep(0.0, 0.68, dir.y));
        float pines = 0.055 * abs(sin(azim * 14.0)) + 0.03 * sin(azim * 31.0);
        float snowLine = -0.02 + 0.025 * sin(azim * 4.0);
        vec3 col = mix(sky, vec3(0.08, 0.16, 0.22), 1.0 - smoothstep(pines - 0.01, pines + 0.01, dir.y));
        col = mix(col, vec3(0.86, 0.92, 0.98), 1.0 - smoothstep(snowLine - 0.01, snowLine + 0.01, dir.y));
        vec2 flakeGrid = vec2(u * 120.0, fract(v * 65.0 + uTimeSec * 0.18));
        float flake = smoothstep(0.24, 0.05, length(fract(flakeGrid) - 0.5)) * step(0.88, hash21(floor(flakeGrid)));
        return col + vec3(0.95, 0.98, 1.0) * flake * 0.65;
    } else if (envId < 3.5) {
        // 3: Starry Night — deep cosmos, Milky Way band, twinkling starfield
        vec3 sky = mix(vec3(0.025, 0.035, 0.095), vec3(0.004, 0.007, 0.022), smoothstep(0.0, 0.65, dir.y));
        float milky = exp(-pow((dir.x * 0.65 + dir.y * 0.75) * 3.6, 2.0)) * 0.16;
        vec2 starGrid = vec2(u * 260.0, v * 130.0);
        vec2 cell = floor(starGrid);
        vec2 f = fract(starGrid) - 0.5;
        float n = hash21(cell);
        float star = smoothstep(0.22, 0.0, length(f)) * step(0.945, n) * (0.65 + 0.35 * sin(uTimeSec * 2.4 + n * 40.0));
        float ground = 1.0 - smoothstep(-0.08, 0.02, dir.y);
        vec3 terrain = vec3(0.028, 0.025, 0.042) * (0.85 + 0.15 * sin(azim * 6.0));
        return mix(sky + vec3(0.18, 0.28, 0.55) * milky + vec3(0.92, 0.96, 1.0) * star, terrain, ground);
    } else if (envId < 4.5) {
        // 4: Floating in Venice — twilight canals, arched palace silhouettes, warm lanterns & water ripples
        vec3 sky = mix(vec3(0.84, 0.42, 0.34), vec3(0.08, 0.10, 0.28), smoothstep(-0.04, 0.58, dir.y));
        float bldgHeight = 0.09 * step(0.28, abs(sin(azim * 6.0))) + 0.04 * abs(cos(azim * 13.0));
        float bldgMask = (1.0 - smoothstep(bldgHeight - 0.008, bldgHeight + 0.008, dir.y)) * smoothstep(-0.02, 0.01, dir.y);
        float lanterns = smoothstep(0.014, 0.004, abs(dir.y - 0.02)) * step(0.75, sin(azim * 18.0));
        float canalMask = 1.0 - smoothstep(-0.02, 0.005, dir.y);
        float wave = 0.04 * sin(dir.z * 85.0 + uTimeSec * 2.2) + 0.03 * cos(dir.x * 55.0 - uTimeSec * 1.5);
        vec3 canal = mix(vec3(0.04, 0.11, 0.22), vec3(0.92, 0.55, 0.26), exp(-abs(azim) * 3.0) * 0.45 + abs(wave));
        vec3 cityCol = mix(sky, vec3(0.09, 0.07, 0.14), bldgMask) + vec3(1.0, 0.72, 0.32) * lanterns * 0.8;
        return mix(cityCol, canal, canalMask);
    } else if (envId < 5.5) {
        // 5: Cloudy Hills — rolling green hills with drifting golden cloud wisps
        vec3 sky = mix(vec3(0.68, 0.78, 0.86), vec3(0.24, 0.39, 0.60), smoothstep(0.0, 0.65, dir.y));
        float cloudBand = smoothstep(0.18, 0.48, dir.y) * (0.5 + 0.5 * sin(azim * 4.0 + uTimeSec * 0.15) * cos(elev * 9.0));
        sky = mix(sky, vec3(0.95, 0.96, 0.98), cloudBand * 0.38);
        float hill = 0.055 * sin(azim * 3.5 + 0.8) + 0.025 * cos(azim * 8.0);
        float grass = 1.0 - smoothstep(hill - 0.015, hill + 0.015, dir.y);
        return mix(sky, vec3(0.13, 0.28, 0.17), grass);
    } else {
        // 6: Mirror of the Sky — bright horizon mirror floor reflecting glowing zenith
        vec3 zenith = mix(vec3(0.45, 0.78, 0.98), vec3(0.08, 0.20, 0.48), abs(dir.y));
        float horizonGlow = exp(-abs(dir.y) * 9.0);
        float sunGlow = exp(-length(vec3(dir.x, abs(dir.y), dir.z) - normalize(vec3(0.1, 0.22, -0.97))) * 5.0) * 0.35;
        float mirrorFloor = 1.0 - smoothstep(-0.04, 0.0, dir.y);
        float ripple = 0.03 * sin(length(dir.xz) * 40.0 - uTimeSec * 2.0) * mirrorFloor;
        return zenith + vec3(0.55, 0.85, 1.0) * (horizonGlow * 0.45 + ripple) + vec3(1.0, 0.92, 0.80) * sunGlow;
    }
}

vec2 applyBarrel(vec2 uv, float shiftX, float k1) {
    vec2 center = vec2(0.5 + shiftX, 0.5);
    vec2 delta = (uv - center) * 2.0;
    float r2 = dot(delta, delta);
    float k2 = k1 * 0.25;
    float edgeScale = 1.0 + k1 * 0.95 + k2 * 0.90;
    float scale = (1.0 + k1 * r2 + k2 * r2 * r2) / edgeScale;
    return center + (delta * scale) * 0.5;
}

void main() {
    vec2 baseUv = vRawUv;
    float vignette = 1.0;
    if (uBarrelEnabled > 0.5 && uDistortionK > 0.005) {
        baseUv = applyBarrel(vRawUv, uLensShiftX, uDistortionK);
        vec2 edge = abs(baseUv - 0.5) * 2.0;
        vignette = 1.0 - smoothstep(0.95, 1.08, max(edge.x, edge.y));
        baseUv = clamp(baseUv, 0.0, 1.0);
    }

    if (uPassthroughEnabled < 0.5 || uEnvId > 0.5) {
        float envToDraw = uEnvId > 0.5 ? uEnvId : 5.0;
        vec2 ndc = (baseUv - 0.5) * 2.0;
        vec3 localRay = normalize(vec3(ndc.x * 1.1, ndc.y * 0.9, -1.0));
        vec3 worldRay = normalize((uHeadWorldRot * vec4(localRay, 0.0)).xyz);
        vec3 envColor = renderEnvironment3D(worldRay, envToDraw) * (1.0 - uDimming * 0.65) * vignette;
        fragColor = vec4(envColor, 1.0);
        return;
    }

    float effectiveZoom = max(uZoom * uLensScale, 0.85);
    vec2 centered = clamp((baseUv - 0.5) * uAspectScale / effectiveZoom + 0.5 + uOffset, 0.0, 1.0);

    // Align upright screen UVs into SurfaceTexture's expected buffer orientation
    vec2 d = centered - 0.5;
    vec2 rotUv = vec2(
        uUvRot.x * d.x - uUvRot.y * d.y + 0.5,
        uUvRot.y * d.x + uUvRot.x * d.y + 0.5
    );
    vec2 finalUv = clamp((uTexMatrix * vec4(rotUv, 0.0, 1.0)).xy, 0.0, 1.0);
    vec3 rgb = texture(uCameraTexture, finalUv).rgb;

    if (uSharpen > 0.02 || uSoften > 0.02) {
        vec2 stepUv = uTexelSize * (1.0 + uSoften * 1.4);
        vec3 up = texture(uCameraTexture, clamp(finalUv + vec2(0.0, stepUv.y), 0.0, 1.0)).rgb;
        vec3 down = texture(uCameraTexture, clamp(finalUv - vec2(0.0, stepUv.y), 0.0, 1.0)).rgb;
        vec3 left = texture(uCameraTexture, clamp(finalUv - vec2(stepUv.x, 0.0), 0.0, 1.0)).rgb;
        vec3 right = texture(uCameraTexture, clamp(finalUv + vec2(stepUv.x, 0.0), 0.0, 1.0)).rgb;
        vec3 avg = (up + down + left + right) * 0.25;
        if (uSoften > 0.02) {
            rgb = mix(rgb, avg, clamp(uSoften, 0.0, 0.75));
        } else {
            rgb = clamp(rgb + (rgb - avg) * uSharpen, 0.0, 1.0);
        }
    }

    rgb = clamp(rgb * uBrightness, 0.0, 1.0) * (1.0 - uDimming) * vignette;
    fragColor = vec4(rgb, 1.0);
}
"""
}

class CameraPassthroughRenderer(
    private val onSurfaceTextureReady: (SurfaceTexture) -> Unit,
    private val onProjectionUpdated: ((PassthroughProjectionInfo) -> Unit)? = null,
    private val onFpsSample: ((Int) -> Unit)? = null
) : GLSurfaceView.Renderer {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val frameAvailable = AtomicBoolean(false)

    @Volatile
    var settings: NexVrSettings = NexVrSettings.DEFAULT

    @Volatile
    var cinemaDarkTheaterActive: Boolean = false

    @Volatile
    var displayRotation: Int = Surface.ROTATION_90

    @Volatile
    var hasCameraTransform: Boolean = true

    @Volatile
    var cameraRotationDegrees: Int = 0

    @Volatile
    var eyeWidthMm: Float = 0f

    private val headViewMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val headWorldRotMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }

    fun updateHeadRotationMatrix(worldToHeadMatrix: FloatArray) {
        synchronized(headViewMatrix) {
            worldToHeadMatrix.copyInto(headViewMatrix)
            Matrix.transposeM(headWorldRotMatrix, 0, headViewMatrix, 0)
        }
    }

    fun updateTransformationInfo(hasCamTransform: Boolean, rotDegrees: Int) {
        hasCameraTransform = hasCamTransform
        cameraRotationDegrees = rotDegrees
        notifyProjectionIfChanged()
    }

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
    private val startNs = System.nanoTime()

    private var fpsCount = 0
    private var fpsStartNs = 0L
    private var lastReportedScaleX = -1f
    private var lastReportedScaleY = -1f

    fun updateCameraDimensions(width: Int, height: Int) {
        if (width > 0 && height > 0) {
            cameraWidth = width
            cameraHeight = height
            notifyProjectionIfChanged()
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.015f, 0.018f, 0.032f, 1f)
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
        notifyProjectionIfChanged()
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
        if (cinemaDarkTheaterActive) {
            GLES30.glClearColor(0.01f, 0.012f, 0.022f, 1f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
            updateFps()
            return
        }

        val timeSec = ((System.nanoTime() - startNs) * 1e-9).toFloat()
        val envId = if (cfg.roomEnvironment != RoomEnvironment.MY_ROOM) {
            cfg.roomEnvironment.shaderId.toFloat()
        } else {
            0f
        }
        val sharpenAmount = if (cfg.saveBattery || !cfg.sharpeningEnabled) {
            0f
        } else {
            ((cfg.textSharpness - 0.85f) * 1.4f).coerceIn(0f, 0.6f)
        }

        val rotCopy = FloatArray(16)
        synchronized(headViewMatrix) {
            headWorldRotMatrix.copyInto(rotCopy)
        }

        // Compute display-to-buffer UV rotation angle
        val (uvCos, uvSin) = computeCameraUvRotation(
            texMatrix = texMatrix,
            displayRotation = displayRotation,
            hasCameraTransform = hasCameraTransform,
            cameraRotationDegrees = cameraRotationDegrees,
            cameraFlip180 = cfg.cameraFlip180
        )

        GLES30.glUseProgram(program)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)

        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uCameraTexture"), 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(program, "uTexMatrix"), 1, false, texMatrix, 0)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(program, "uUvRot"), uvCos, uvSin)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(program, "uHeadWorldRot"), 1, false, rotCopy, 0)
        GLES30.glUniform1f(
            GLES30.glGetUniformLocation(program, "uPassthroughEnabled"),
            if (cfg.passthroughEnabled) 1f else 0f
        )
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uEnvId"), envId)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uTimeSec"), timeSec)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uZoom"), cfg.passthroughZoom)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uBrightness"), cfg.passthroughBrightness)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uDimming"), cfg.passthroughDimming)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uDistortionK"), cfg.edgeStraightening)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uLensScale"), cfg.lensOpticalScale)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uSharpen"), sharpenAmount)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uSoften"), cfg.pixelSoftening)
        GLES30.glUniform2f(
            GLES30.glGetUniformLocation(program, "uTexelSize"),
            1f / cameraWidth.toFloat().coerceAtLeast(1f),
            1f / cameraHeight.toFloat().coerceAtLeast(1f)
        )

        if (cfg.vrModeEnabled) {
            val eyeW = (viewportWidth / 2).coerceAtLeast(1)
            val eyeH = viewportHeight
            val (sx, sy) = computeAspectScale(eyeW, eyeH)
            // Share exact optical stereo shift with Compose UI so rear-camera background & windows fuse cleanly
            val stereoNorm = cfg.effectiveStereoShiftNorm(eyeWidthMm)
            val effectiveZoom = maxOf(cfg.passthroughZoom * cfg.lensOpticalScale, 0.85f)
            val uvShift = stereoNorm * sx / effectiveZoom

            for (eye in 0..1) {
                val xOrigin = if (eye == 0) 0 else eyeW
                GLES30.glViewport(xOrigin, 0, eyeW, eyeH)
                val shift = if (eye == 0) -stereoNorm * 0.5f else stereoNorm * 0.5f
                val eyeOffsetX = cfg.passthroughOffsetX + (if (eye == 0) -uvShift else uvShift)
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

    private fun notifyProjectionIfChanged() {
        val eyeW = if (settings.vrModeEnabled) (viewportWidth / 2).coerceAtLeast(1) else viewportWidth
        val (sx, sy) = computeAspectScale(eyeW, viewportHeight)
        if (abs(sx - lastReportedScaleX) > 0.005f || abs(sy - lastReportedScaleY) > 0.005f) {
            lastReportedScaleX = sx
            lastReportedScaleY = sy
            onProjectionUpdated?.let { cb ->
                mainHandler.post { cb(PassthroughProjectionInfo(sx, sy)) }
            }
        }
    }

    private fun computeAspectScale(viewW: Int, viewH: Int): Pair<Float, Float> {
        val viewAspect = viewW.toFloat() / viewH.toFloat().coerceAtLeast(1f)
        val swapped = (cameraRotationDegrees == 90 || cameraRotationDegrees == 270)
        val uprightW = if (swapped) cameraHeight else cameraWidth
        val uprightH = if (swapped) cameraWidth else cameraHeight
        val camAspect = uprightW.toFloat() / uprightH.toFloat().coerceAtLeast(1f)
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

    companion object {
        /**
         * Computes the 2D UV rotation (cos, sin) needed before multiplying by SurfaceTexture's
         * texMatrix so the rear-camera passthrough always appears upright across ROTATION_0/90/180/270.
         *
         * When Camera2 sets BufferQueue transform (hasCameraTransform == true), texMatrix maps
         * ROTATION_0 (portrait) UVs to the camera buffer; so screen UVs must be rotated from the
         * current displayRotation back to ROTATION_0.
         */
        internal fun computeCameraUvRotation(
            texMatrix: FloatArray,
            displayRotation: Int,
            hasCameraTransform: Boolean,
            cameraRotationDegrees: Int,
            cameraFlip180: Boolean = false
        ): Pair<Float, Float> {
            val angleDeg = if (hasCameraTransform) {
                // SurfaceTexture.getTransformMatrix converts from ROTATION_0 UVs to camera buffer;
                // rotate current viewport UVs back to ROTATION_0 for all display orientations.
                when (displayRotation) {
                    Surface.ROTATION_90 -> -90f
                    Surface.ROTATION_180 -> 180f
                    Surface.ROTATION_270 -> 90f
                    else -> 0f
                }
            } else {
                // Software / un-transformed buffer: rotate upright by CameraX TransformationInfo degrees
                cameraRotationDegrees.toFloat()
            } + if (cameraFlip180) 180f else 0f

            val rad = angleDeg * (PI.toFloat() / 180f)
            val c = cos(rad)
            val s = sin(rad)
            return (if (abs(c) < 1e-4f) 0f else c) to (if (abs(s) < 1e-4f) 0f else s)
        }
    }
}

@SuppressLint("ViewConstructor")
class MrPassthroughGlView(
    context: Context,
    onSurfaceTextureReady: (SurfaceTexture) -> Unit,
    onProjectionUpdated: ((PassthroughProjectionInfo) -> Unit)? = null,
    onFpsSample: ((Int) -> Unit)? = null
) : GLSurfaceView(context) {

    val renderer: CameraPassthroughRenderer

    init {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        renderer = CameraPassthroughRenderer(
            onSurfaceTextureReady = onSurfaceTextureReady,
            onProjectionUpdated = onProjectionUpdated,
            onFpsSample = onFpsSample
        )
        val dm = context.resources.displayMetrics
        if (dm.xdpi > 80f) {
            renderer.eyeWidthMm = ((dm.widthPixels.coerceAtLeast(dm.heightPixels)) * 0.5f / dm.xdpi) * 25.4f
        }
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun applySettings(settings: NexVrSettings, cinemaActive: Boolean = false) {
        renderer.settings = settings
        renderer.cinemaDarkTheaterActive = cinemaActive
    }

    fun releaseRenderer() {
        queueEvent { renderer.release() }
    }
}
