package com.nexvr.app.mr.spatial

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import com.nexvr.app.mr.hand.GestureState
import kotlin.math.hypot

/**
 * Translates stabilized hand-pinch and gaze-dwell/click events into real Android MotionEvents
 * dispatched onto the primary eye ComposeView.
 * Supports instantaneous gaze/button clicks (pinchJustStarted && pinchJustReleased in one frame)
 * as well as sustained hand-pinch click, hold, scroll, and drag.
 */
class SpatialPointerDispatcher {

    private var targetView: View? = null
    private var activeDownTimeMs: Long = 0L
    private var isTouchDown: Boolean = false
    private var downPx: Float = 0f
    private var downPy: Float = 0f
    private var exceededSlop: Boolean = false

    val viewportWidthPx: Int
        get() = targetView?.width ?: 0

    val viewportHeightPx: Int
        get() = targetView?.height ?: 0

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
                val cancel = obtainTouchEvent(
                    downTime = activeDownTimeMs,
                    eventTime = now,
                    action = MotionEvent.ACTION_CANCEL,
                    x = downPx,
                    y = downPy
                )
                view.dispatchTouchEvent(cancel)
                cancel.recycle()
                isTouchDown = false
                exceededSlop = false
            }
            return
        }

        // Single-frame tap (e.g., gaze dwell or hardware button confirmation)
        if (gesture.pinchJustStarted && gesture.pinchJustReleased) {
            val down = obtainTouchEvent(now, now, MotionEvent.ACTION_DOWN, px, py)
            view.dispatchTouchEvent(down)
            down.recycle()
            val up = obtainTouchEvent(now, now + 18L, MotionEvent.ACTION_UP, px, py)
            view.dispatchTouchEvent(up)
            up.recycle()
            isTouchDown = false
            exceededSlop = false
            return
        }

        if (gesture.pinchJustStarted && !isTouchDown) {
            activeDownTimeMs = now
            isTouchDown = true
            downPx = px
            downPy = py
            exceededSlop = false
            val down = obtainTouchEvent(
                downTime = activeDownTimeMs,
                eventTime = now,
                action = MotionEvent.ACTION_DOWN,
                x = downPx,
                y = downPy
            )
            view.dispatchTouchEvent(down)
            down.recycle()
            return
        }

        if (isTouchDown && gesture.isPinching) {
            if (!exceededSlop && hypot(px - downPx, py - downPy) > TOUCH_SLOP_PX) {
                exceededSlop = true
            }
            val moveX = if (exceededSlop) px else downPx
            val moveY = if (exceededSlop) py else downPy
            val move = obtainTouchEvent(
                downTime = activeDownTimeMs,
                eventTime = now,
                action = MotionEvent.ACTION_MOVE,
                x = moveX,
                y = moveY
            )
            view.dispatchTouchEvent(move)
            move.recycle()
            return
        }

        if (isTouchDown && (gesture.pinchJustReleased || !gesture.isPinching)) {
            val upX = if (exceededSlop) px else downPx
            val upY = if (exceededSlop) py else downPy
            val up = obtainTouchEvent(
                downTime = activeDownTimeMs,
                eventTime = now,
                action = MotionEvent.ACTION_UP,
                x = upX,
                y = upY
            )
            view.dispatchTouchEvent(up)
            up.recycle()
            isTouchDown = false
            exceededSlop = false
        }
    }

    private fun obtainTouchEvent(
        downTime: Long,
        eventTime: Long,
        action: Int,
        x: Float,
        y: Float
    ): MotionEvent {
        val props = arrayOf(
            MotionEvent.PointerProperties().apply {
                id = 0
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        )
        val coords = arrayOf(
            MotionEvent.PointerCoords().apply {
                this.x = x
                this.y = y
                pressure = if (action == MotionEvent.ACTION_UP) 0f else 1f
                size = 1f
            }
        )
        return MotionEvent.obtain(
            downTime,
            eventTime,
            action,
            1,
            props,
            coords,
            0,
            0,
            1f,
            1f,
            0,
            0,
            InputDevice.SOURCE_TOUCHSCREEN,
            0
        )
    }

    companion object {
        private const val TOUCH_SLOP_PX = 20f
    }
}
