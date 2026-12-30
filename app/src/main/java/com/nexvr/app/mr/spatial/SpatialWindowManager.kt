package com.nexvr.app.mr.spatial

import com.nexvr.app.mr.hand.GestureState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class VirtualAppType(
    val title: String,
    val subtitle: String,
    val defaultWidth: Float,
    val defaultHeight: Float
) {
    BROWSER("Web Browser", "Embedded spatial browser", 0.72f, 0.70f),
    YOUTUBE("YouTube", "Web video experience", 0.74f, 0.72f),
    MEDIA_PLAYER("Media Player", "360° / 180° / 3D VR cinema", 0.70f, 0.68f),
    GALLERY("Gallery", "Photos on device", 0.70f, 0.68f),
    FILE_MANAGER("File Manager", "Local storage browser", 0.68f, 0.68f),
    APPLICATIONS("Applications", "Installed Android apps", 0.68f, 0.68f),
    SETTINGS("Settings & Calibration", "Passthrough, optics & gestures", 0.72f, 0.74f)
}

data class SpatialWindow(
    val id: String,
    val appType: VirtualAppType,
    val title: String,
    val x: Float,      // Normalized top-left [0..1] in eye viewport
    val y: Float,      // Normalized top-left [0..1] in eye viewport
    val width: Float,  // Normalized width [0.38..0.94]
    val height: Float, // Normalized height [0.38..0.90]
    val zOrder: Int
)

data class SpatialWorkspaceState(
    val windows: List<SpatialWindow> = emptyList(),
    val activeWindowId: String? = null,
    val isDashboardVisible: Boolean = true,
    val activeDragWindowId: String? = null,
    val activeResizeWindowId: String? = null
)

class SpatialWindowManager {

    private val _state = MutableStateFlow(SpatialWorkspaceState())
    val state: StateFlow<SpatialWorkspaceState> = _state.asStateFlow()

    private var nextZOrder = 1
    private var draggingWindowId: String? = null
    private var resizingWindowId: String? = null

    fun toggleDashboard() {
        _state.update { it.copy(isDashboardVisible = !it.isDashboardVisible) }
    }

    fun setDashboardVisible(visible: Boolean) {
        _state.update { it.copy(isDashboardVisible = visible) }
    }

    fun openApp(appType: VirtualAppType) {
        _state.update { current ->
            val existing = current.windows.firstOrNull { it.appType == appType }
            if (existing != null) {
                val bumped = existing.copy(zOrder = ++nextZOrder)
                val updated = current.windows.map { if (it.id == existing.id) bumped else it }
                return@update current.copy(
                    windows = updated,
                    activeWindowId = existing.id
                )
            }

            val stagger = (current.windows.size % 4) * 0.035f
            val w = appType.defaultWidth
            val h = appType.defaultHeight
            val x = ((1f - w) * 0.5f + stagger - 0.03f).coerceIn(0.04f, 1f - w - 0.02f)
            val y = ((1f - h) * 0.42f + stagger - 0.02f).coerceIn(0.06f, 0.84f - h)

            val newWindow = SpatialWindow(
                id = "win_${appType.name.lowercase()}",
                appType = appType,
                title = appType.title,
                x = x,
                y = y,
                width = w,
                height = h,
                zOrder = ++nextZOrder
            )
            current.copy(
                windows = current.windows + newWindow,
                activeWindowId = newWindow.id
            )
        }
    }

    fun focusWindow(windowId: String) {
        _state.update { current ->
            val target = current.windows.firstOrNull { it.id == windowId } ?: return@update current
            val updated = current.windows.map {
                if (it.id == windowId) it.copy(zOrder = ++nextZOrder) else it
            }
            current.copy(windows = updated, activeWindowId = target.id)
        }
    }

    fun closeWindow(windowId: String) {
        _state.update { current ->
            val remaining = current.windows.filterNot { it.id == windowId }
            val nextActive = remaining.maxByOrNull { it.zOrder }?.id
            current.copy(
                windows = remaining,
                activeWindowId = nextActive,
                isDashboardVisible = if (remaining.isEmpty()) true else current.isDashboardVisible
            )
        }
    }

    fun moveWindowBy(windowId: String, dx: Float, dy: Float) {
        _state.update { current ->
            val updated = current.windows.map { w ->
                if (w.id == windowId) {
                    w.copy(
                        x = (w.x + dx).coerceIn(0.02f, (1f - w.width).coerceAtLeast(0.02f)),
                        y = (w.y + dy).coerceIn(0.04f, (0.88f - w.height).coerceAtLeast(0.04f))
                    )
                } else {
                    w
                }
            }
            current.copy(windows = updated)
        }
    }

    fun resizeWindowBy(windowId: String, dw: Float, dh: Float) {
        _state.update { current ->
            val updated = current.windows.map { w ->
                if (w.id == windowId) {
                    val newW = (w.width + dw).coerceIn(0.38f, 0.94f)
                    val newH = (w.height + dh).coerceIn(0.38f, 0.86f)
                    w.copy(
                        width = newW,
                        height = newH,
                        x = w.x.coerceIn(0.02f, (1f - newW).coerceAtLeast(0.02f)),
                        y = w.y.coerceIn(0.04f, (0.88f - newH).coerceAtLeast(0.04f))
                    )
                } else {
                    w
                }
            }
            current.copy(windows = updated)
        }
    }

    /**
     * Evaluates hand gestures against floating window title bars, resize handles, and two-hand
     * resizing. Returns true if the gesture is consumed by window manipulation (so UI clicks aren't
     * triggered simultaneously).
     */
    fun handleHandGesture(gesture: GestureState): Boolean {
        if (gesture.openPalmMenuTriggered) {
            toggleDashboard()
            return true
        }

        val current = _state.value
        val ordered = current.windows.sortedByDescending { it.zOrder }

        // Two-hand pinch resize/reposition on active window
        if (gesture.twoHandActive) {
            val targetId = current.activeWindowId ?: ordered.firstOrNull()?.id
            if (targetId != null) {
                val target = ordered.firstOrNull { it.id == targetId }
                if (target != null) {
                    val dw = target.width * (gesture.twoHandScaleDelta - 1f)
                    val dh = target.height * (gesture.twoHandScaleDelta - 1f)
                    resizeWindowBy(targetId, dw, dh)
                    moveWindowBy(targetId, gesture.twoHandMidDeltaX, gesture.twoHandMidDeltaY)
                    return true
                }
            }
        }

        if (gesture.pinchJustReleased || !gesture.isPinching) {
            draggingWindowId = null
            resizingWindowId = null
            if (current.activeDragWindowId != null || current.activeResizeWindowId != null) {
                _state.update { it.copy(activeDragWindowId = null, activeResizeWindowId = null) }
            }
            return false
        }

        if (gesture.pinchJustStarted) {
            val px = gesture.pointerX
            val py = gesture.pointerY
            for (win in ordered) {
                val inside = px in win.x..(win.x + win.width) && py in win.y..(win.y + win.height)
                if (!inside) continue

                focusWindow(win.id)

                // Check bottom-right resize corner (last 0.08 x 0.08)
                val inResizeCorner = px >= (win.x + win.width - 0.085f) &&
                    py >= (win.y + win.height - 0.085f)
                if (inResizeCorner) {
                    resizingWindowId = win.id
                    _state.update { it.copy(activeResizeWindowId = win.id) }
                    return true
                }

                // Check top drag handle bar (exclude top-right close button area)
                val inTitleBar = py <= (win.y + 0.085f) && px < (win.x + win.width - 0.09f)
                if (inTitleBar) {
                    draggingWindowId = win.id
                    _state.update { it.copy(activeDragWindowId = win.id) }
                    return true
                }
                break
            }
            return false
        }

        // Ongoing pinch drag/resize
        draggingWindowId?.let { id ->
            moveWindowBy(id, gesture.dragDeltaX, gesture.dragDeltaY)
            return true
        }
        resizingWindowId?.let { id ->
            resizeWindowBy(id, gesture.dragDeltaX, gesture.dragDeltaY)
            return true
        }
        return false
    }
}
