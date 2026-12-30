package com.nexvr.app.mr.spatial

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import com.nexvr.app.mr.hand.GestureState

/**
 * Translates stabilized hand-pinch gestures into real Android MotionEvents dispatched onto the
 * primary eye spatial view hierarchy, enabling native Compose clicks, sliders, list scrolling,
 * and WebView navigation/scrolling without touching the phone screen.
 */
class SpatialPointerDispatcher {

    private var targetView: View? = null
    private var activeDownTimeMs: Long = 0L
    private var isTouchDown: Boolean = false

    fun attachView(view: View?) {
        targetView = view
    }

    fun dispatchGesture(gesture: GestureState, consumedByWindowDrag: Boolean) {
        val view = targetView ?: return
        val w = view.width
        val h = view.height
        if (w <= 0 || h <= 0) return

        val px = (gesture.pointerX.coerceIn(0f, 1f)) * w.toFloat()
        val py = (gesture.pointerY.coerceIn(0f, 1f)) * h.toFloat()
        val now = SystemClock.uptimeMillis()

        if (consumedByWindowDrag || gesture.twoHandActive) {
            if (isTouchDown) {
                val cancel = MotionEvent.obtain(
                    activeDownTimeMs,
                    now,
                    MotionEvent.ACTION_CANCEL,
                    px,
                    py,
                    0
                )
                view.dispatchTouchEvent(cancel)
                cancel.recycle()
                isTouchDown = false
            }
            return
        }

        if (gesture.pinchJustStarted && !isTouchDown) {
            activeDownTimeMs = now
            isTouchDown = true
            val down = MotionEvent.obtain(
                activeDownTimeMs,
                now,
                MotionEvent.ACTION_DOWN,
                px,
                py,
                0
            )
            view.dispatchTouchEvent(down)
            down.recycle()
            return
        }

        if (isTouchDown && gesture.isPinching) {
            val move = MotionEvent.obtain(
                activeDownTimeMs,
                now,
                MotionEvent.ACTION_MOVE,
                px,
                py,
                0
            )
            view.dispatchTouchEvent(move)
            move.recycle()
            return
        }

        if (isTouchDown && (gesture.pinchJustReleased || !gesture.isPinching)) {
            val up = MotionEvent.obtain(
                activeDownTimeMs,
                now,
                MotionEvent.ACTION_UP,
                px,
                py,
                0
            )
            view.dispatchTouchEvent(up)
            up.recycle()
            isTouchDown = false
        }
    }
}
