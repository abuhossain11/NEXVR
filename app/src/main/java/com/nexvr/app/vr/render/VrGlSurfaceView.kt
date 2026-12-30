package com.nexvr.app.vr.render

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.Surface
import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.data.model.StereoMode
import com.nexvr.app.data.model.VrProjectionMode
import com.nexvr.app.vr.sensor.HeadTracker

@SuppressLint("ViewConstructor")
class VrGlSurfaceView(
    context: Context,
    private val headTracker: HeadTracker,
    onSurfaceReady: (Surface) -> Unit,
    onSingleTap: () -> Unit,
    onFpsSample: ((Int) -> Unit)? = null
) : GLSurfaceView(context) {

    val renderer: VrVideoRenderer

    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var isDragging = false

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                onSingleTap()
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                headTracker.recenter()
                return true
            }
        }
    )

    init {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        renderer = VrVideoRenderer(
            headTracker = headTracker,
            onSurfaceReady = onSurfaceReady,
            onFpsSample = onFpsSample
        )
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun applySettings(settings: NexVrSettings) {
        headTracker.headTrackingEnabled = settings.headTrackingEnabled
        headTracker.sensitivity = settings.gyroSensitivity
        renderer.settings = settings
        renderer.markGeometryDirty()
    }

    fun applyModes(projectionMode: VrProjectionMode, stereoMode: StereoMode) {
        renderer.projectionMode = projectionMode
        renderer.stereoMode = stereoMode
        renderer.markGeometryDirty()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = event.x
                lastTouchY = event.y
                isDragging = true
            }
            MotionEvent.ACTION_MOVE -> {
                if (isDragging && event.pointerCount == 1) {
                    val dx = event.x - lastTouchX
                    val dy = event.y - lastTouchY
                    lastTouchX = event.x
                    lastTouchY = event.y
                    val scale = 0.0042f
                    headTracker.applyTouchDelta(dx * scale, dy * scale)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDragging = false
            }
        }
        return true
    }

    fun releaseRenderer() {
        queueEvent { renderer.release() }
    }
}
