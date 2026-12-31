package com.nexvr.app.mr.spatial

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.Choreographer
import android.view.View

/**
 * Synchronized Right-Eye mirror view that draws the exact live ComposeView canvas of the
 * Left Eye (PrimaryEyeComposeHost / CinemaPrimaryEyeHost), shifted horizontally by [horizontalShiftPx]
 * for symmetric stereo depth convergence.
 *
 * Because both eyes display the exact same single Compose tree frame-for-frame, scroll positions,
 * settings tabs, game states, keyboard layouts, and selection indicators can never diverge into
 * two separate screens inside the VR headset.
 */
@SuppressLint("ViewConstructor")
class StereoscopicEyeMirrorView(
    context: Context,
    sourceView: View,
    horizontalShiftPx: Float = 0f
) : View(context) {

    @Volatile
    var sourceView: View = sourceView
        set(value) {
            if (field !== value) {
                field = value
                postInvalidateOnAnimation()
            }
        }

    @Volatile
    var horizontalShiftPx: Float = horizontalShiftPx
        set(value) {
            if (field != value) {
                field = value
                postInvalidateOnAnimation()
            }
        }

    private var active = false

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!active) return
            invalidate()
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        active = true
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    override fun onDetachedFromWindow() {
        active = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val srcW = sourceView.width
        val srcH = sourceView.height
        if (srcW <= 0 || srcH <= 0 || width <= 0 || height <= 0) return

        canvas.save()
        val sx = width.toFloat() / srcW.toFloat()
        val sy = height.toFloat() / srcH.toFloat()
        canvas.translate(horizontalShiftPx, 0f)
        canvas.scale(sx, sy)
        sourceView.draw(canvas)
        canvas.restore()
    }
}
