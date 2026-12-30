package com.nexvr.app.mr.spatial

import com.nexvr.app.data.model.StereoMode
import com.nexvr.app.data.model.VideoItem
import com.nexvr.app.data.model.VrProjectionMode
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
    // Work
    NOTES("Notes", "Persistent spatial notepad", 0.56f, 0.54f),
    CALCULATOR("Calculator", "Quick & scientific math", 0.44f, 0.58f),
    SCRIPT("Script", "Auto-scrolling teleprompter", 0.56f, 0.54f),
    KEYBOARD("Keyboard", "Spatial virtual keyboard", 0.64f, 0.42f),
    CLOCK("Clock", "Time & stopwatch", 0.46f, 0.44f),

    // Explore
    GALLERY("Photo", "Device photo gallery", 0.58f, 0.56f),
    MAGNIFIER("Magnifier", "Rear camera zoom loupe", 0.52f, 0.52f),
    GAMES("Games", "Hand-tracked VR mini-games", 0.60f, 0.60f),
    ROOM_DECOR("Places", "VR spaces & my room", 0.62f, 0.56f),
    RECORD("Record", "Screen capture & tools", 0.50f, 0.44f),
    MARVEL_HERO("Marvel 3D", "Interactive 3D hero showcase", 0.58f, 0.60f),

    // Phone & System
    CONTROLS("Controls", "Quick distance, audio & optics", 0.54f, 0.56f),
    SETTINGS("Settings", "Full NEXVR calibration & settings", 0.62f, 0.64f),
    TUTORIAL("Tutorial", "Hand gestures & VR setup guide", 0.58f, 0.56f),
    ABOUT("About", "NEXVR info, API links & credits", 0.56f, 0.54f),
    UPDATES("Updates", "In-app GitHub Releases updater", 0.58f, 0.58f),

    // Dock & Media
    YOUTUBE("YouTube", "Web video experience", 0.64f, 0.60f),
    BROWSER("Browser", "Embedded web browser", 0.64f, 0.60f),
    MEDIA_PLAYER("Media", "Local 360° / 180° / 3D videos", 0.58f, 0.58f),
    CLIPBOARD("Clipboard", "Clipboard manager", 0.52f, 0.50f),
    TRANSLATE("Translate", "Web & offline quick translate", 0.58f, 0.56f),
    FILE_MANAGER("Files", "Local storage browser", 0.56f, 0.56f),
    APPLICATIONS("Apps", "Installed Android apps", 0.58f, 0.58f)
}

data class SpatialWindow(
    val id: String,
    val appType: VirtualAppType,
    val title: String,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val zOrder: Int
)

data class CinemaSessionState(
    val active: Boolean = false,
    val controlsVisible: Boolean = true,
    val videoItem: VideoItem? = null,
    val projectionMode: VrProjectionMode = VrProjectionMode.CINEMA_CURVED,
    val stereoMode: StereoMode = StereoMode.MONO
)

data class SpatialWorkspaceState(
    val windows: List<SpatialWindow> = emptyList(),
    val activeWindowId: String? = null,
    val isDashboardVisible: Boolean = true,
    val activeDragWindowId: String? = null,
    val activeResizeWindowId: String? = null,
    val cinema: CinemaSessionState = CinemaSessionState()
)

class SpatialWindowManager {

    private val _state = MutableStateFlow(SpatialWorkspaceState())
    val state: StateFlow<SpatialWorkspaceState> = _state.asStateFlow()

    private var nextZOrder = 1
    private var draggingWindowId: String? = null
    private var resizingWindowId: String? = null

    fun toggleDashboard() {
        _state.update { current ->
            if (current.cinema.active) {
                current.copy(
                    cinema = current.cinema.copy(controlsVisible = !current.cinema.controlsVisible)
                )
            } else {
                current.copy(isDashboardVisible = !current.isDashboardVisible)
            }
        }
    }

    fun setDashboardVisible(visible: Boolean) {
        _state.update { it.copy(isDashboardVisible = visible) }
    }

    fun enterCinemaMode(
        videoItem: VideoItem? = null,
        projectionMode: VrProjectionMode = videoItem?.projectionMode ?: VrProjectionMode.CINEMA_CURVED,
        stereoMode: StereoMode = videoItem?.stereoMode ?: StereoMode.MONO
    ) {
        _state.update {
            it.copy(
                isDashboardVisible = false,
                cinema = CinemaSessionState(
                    active = true,
                    controlsVisible = videoItem == null,
                    videoItem = videoItem,
                    projectionMode = projectionMode,
                    stereoMode = stereoMode
                )
            )
        }
    }

    fun setCinemaControlsVisible(visible: Boolean) {
        _state.update {
            if (!it.cinema.active) it else it.copy(cinema = it.cinema.copy(controlsVisible = visible))
        }
    }

    fun setCinemaProjection(projectionMode: VrProjectionMode) {
        _state.update {
            it.copy(cinema = it.cinema.copy(projectionMode = projectionMode))
        }
    }

    fun setCinemaStereo(stereoMode: StereoMode) {
        _state.update {
            it.copy(cinema = it.cinema.copy(stereoMode = stereoMode))
        }
    }

    fun exitCinemaMode() {
        _state.update {
            it.copy(
                cinema = CinemaSessionState(active = false),
                isDashboardVisible = true
            )
        }
    }

    fun openApp(appType: VirtualAppType) {
        _state.update { current ->
            val existing = current.windows.firstOrNull { it.appType == appType }
            if (existing != null) {
                val bumped = existing.copy(zOrder = ++nextZOrder)
                val updated = current.windows.map { if (it.id == existing.id) bumped else it }
                return@update current.copy(
                    windows = updated,
                    activeWindowId = existing.id,
                    isDashboardVisible = false
                )
            }

            val stagger = (current.windows.size % 4) * 0.03f
            val w = appType.defaultWidth
            val h = appType.defaultHeight
            val x = ((1f - w) * 0.5f + stagger - 0.02f).coerceIn(0.05f, 1f - w - 0.04f)
            val y = ((1f - h) * 0.43f + stagger - 0.02f).coerceIn(0.11f, 0.80f - h)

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
                activeWindowId = newWindow.id,
                isDashboardVisible = false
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
                        x = (w.x + dx).coerceIn(0.02f, (0.98f - w.width).coerceAtLeast(0.02f)),
                        y = (w.y + dy).coerceIn(0.08f, (0.82f - w.height).coerceAtLeast(0.08f))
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
                    val newW = (w.width + dw).coerceIn(0.36f, 0.90f)
                    val newH = (w.height + dh).coerceIn(0.34f, 0.78f)
                    w.copy(
                        width = newW,
                        height = newH,
                        x = w.x.coerceIn(0.02f, (0.98f - newW).coerceAtLeast(0.02f)),
                        y = w.y.coerceIn(0.08f, (0.82f - newH).coerceAtLeast(0.08f))
                    )
                } else {
                    w
                }
            }
            current.copy(windows = updated)
        }
    }

    fun resetAllWindowPositions() {
        _state.update { current ->
            val reset = current.windows.mapIndexed { idx, w ->
                val stagger = (idx % 4) * 0.03f
                val x = ((1f - w.width) * 0.5f + stagger - 0.02f).coerceIn(0.05f, 1f - w.width - 0.04f)
                val y = ((1f - w.height) * 0.43f + stagger - 0.02f).coerceIn(0.11f, 0.80f - w.height)
                w.copy(x = x, y = y)
            }
            current.copy(windows = reset)
        }
    }

    /**
     * Maps normalized eye-viewport coordinates into the scaled/offset spatial UI plane so
     * pinch hit-testing matches the exact visual position of floating windows at any distance.
     */
    fun eyeToSpatialPlane(
        eyeX: Float,
        eyeY: Float,
        uiScale: Float,
        shiftNormX: Float = 0f,
        shiftNormY: Float = 0f
    ): Pair<Float, Float> {
        val s = uiScale.coerceAtLeast(0.4f)
        val sx = ((eyeX - shiftNormX - 0.5f) / s) + 0.5f
        val sy = ((eyeY - shiftNormY - 0.5f) / s) + 0.5f
        return sx to sy
    }

    fun handleHandGesture(
        gesture: GestureState,
        uiScale: Float = 1.0f,
        shiftNormX: Float = 0f,
        shiftNormY: Float = 0f
    ): Boolean {
        if (gesture.openPalmMenuTriggered) {
            toggleDashboard()
            return true
        }

        val current = _state.value
        if (current.cinema.active) {
            return !current.cinema.controlsVisible
        }

        val s = uiScale.coerceAtLeast(0.4f)
        val ordered = current.windows.sortedByDescending { it.zOrder }

        if (gesture.twoHandActive) {
            val targetId = current.activeWindowId ?: ordered.firstOrNull()?.id
            if (targetId != null) {
                val target = ordered.firstOrNull { it.id == targetId }
                if (target != null) {
                    val dw = target.width * (gesture.twoHandScaleDelta - 1f)
                    val dh = target.height * (gesture.twoHandScaleDelta - 1f)
                    resizeWindowBy(targetId, dw, dh)
                    moveWindowBy(targetId, gesture.twoHandMidDeltaX / s, gesture.twoHandMidDeltaY / s)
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
            val (px, py) = eyeToSpatialPlane(
                gesture.pointerX,
                gesture.pointerY,
                s,
                shiftNormX,
                shiftNormY
            )
            for (win in ordered) {
                val inBottomMoveBar = px in (win.x + 0.14f)..(win.x + win.width - 0.08f) &&
                    py in (win.y + win.height)..(win.y + win.height + 0.075f)
                val inside = px in win.x..(win.x + win.width) && py in win.y..(win.y + win.height)
                if (!inside && !inBottomMoveBar) continue

                focusWindow(win.id)

                if (inBottomMoveBar) {
                    draggingWindowId = win.id
                    _state.update { it.copy(activeDragWindowId = win.id) }
                    return true
                }

                val inResizeCorner = px >= (win.x + win.width - 0.08f) &&
                    py >= (win.y + win.height - 0.08f)
                if (inResizeCorner) {
                    resizingWindowId = win.id
                    _state.update { it.copy(activeResizeWindowId = win.id) }
                    return true
                }

                val inTitleBar = py <= (win.y + 0.075f) && px < (win.x + win.width - 0.08f)
                if (inTitleBar) {
                    draggingWindowId = win.id
                    _state.update { it.copy(activeDragWindowId = win.id) }
                    return true
                }
                break
            }
            return false
        }

        draggingWindowId?.let { id ->
            moveWindowBy(id, gesture.dragDeltaX / s, gesture.dragDeltaY / s)
            return true
        }
        resizingWindowId?.let { id ->
            resizeWindowBy(id, gesture.dragDeltaX / s, gesture.dragDeltaY / s)
            return true
        }
        return false
    }
}
