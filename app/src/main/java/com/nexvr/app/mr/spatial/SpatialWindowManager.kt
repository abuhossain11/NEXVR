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
    NOTES("Notes", "Persistent spatial notepad", 0.62f, 0.56f),
    CALCULATOR("Calculator", "Quick & scientific math", 0.50f, 0.60f),
    SCRIPT("Script", "Auto-scrolling teleprompter", 0.62f, 0.56f),
    KEYBOARD("Keyboard", "Spatial virtual keyboard", 0.70f, 0.44f),
    CLOCK("Clock", "Time & stopwatch", 0.52f, 0.46f),

    // Explore
    GALLERY("Photo", "Device photo gallery", 0.64f, 0.58f),
    MAGNIFIER("Magnifier", "Rear camera zoom loupe", 0.58f, 0.54f),
    GAMES("Games", "3D VR Arcade Games", 0.72f, 0.66f),
    ROOM_DECOR("Places", "360° Scene Picker", 0.66f, 0.64f),
    COMPASS("Compass", "360° Compass & GPS", 0.52f, 0.54f),
    RECORD("Record", "Screen capture & tools", 0.56f, 0.46f),
    MARVEL_HERO("Marvel 3D", "Interactive 3D hero showcase", 0.64f, 0.62f),

    // Phone & System
    CONTROLS("Controls", "Quick distance, audio & optics", 0.60f, 0.58f),
    SETTINGS("Settings", "NexVR Spatial Settings", 0.70f, 0.66f),
    TUTORIAL("Tutorial", "Hand gestures & VR setup guide", 0.64f, 0.58f),
    ABOUT("About", "NexVR info, credits & support", 0.62f, 0.56f),
    UPDATES("Updates", "In-app GitHub Releases updater", 0.64f, 0.60f),

    // Dock & Media
    YOUTUBE("YouTube", "Web video experience", 0.70f, 0.62f),
    BROWSER("Browser", "Embedded web browser", 0.70f, 0.62f),
    MEDIA_PLAYER("Media", "Local 360° / 180° / 3D videos", 0.64f, 0.60f),
    CLIPBOARD("Clipboard", "Clipboard manager", 0.58f, 0.52f),
    TRANSLATE("Translate", "Web & offline quick translate", 0.64f, 0.58f),
    FILE_MANAGER("Files", "Local storage browser", 0.62f, 0.58f),
    APPLICATIONS("Apps", "Installed Android apps", 0.64f, 0.60f)
}

data class SpatialWindow(
    val id: String,
    val appType: VirtualAppType,
    val title: String,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val zOrder: Int,
    val parentAppType: VirtualAppType? = null,
    val contentZoom: Float = 1.0f,
    val isExpanded: Boolean = false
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
    private var lastMenuToggleMs = 0L
    private var lastOpenActionMs = 0L

    fun toggleDashboard() {
        val now = System.currentTimeMillis()
        if (now - lastMenuToggleMs < 240L) return
        lastMenuToggleMs = now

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

    fun openApp(appType: VirtualAppType, fromParent: VirtualAppType? = null) {
        val now = System.currentTimeMillis()
        if (now - lastOpenActionMs < 200L && _state.value.windows.any { it.appType == appType }) {
            return
        }
        lastOpenActionMs = now

        _state.update { current ->
            val resolvedParent = fromParent ?: if (!current.isDashboardVisible) {
                current.windows.firstOrNull { it.id == current.activeWindowId }?.appType
                    ?.takeIf { it != appType }
            } else {
                null
            }

            val existing = current.windows.firstOrNull { it.appType == appType }
            if (existing != null) {
                val bumped = existing.copy(
                    zOrder = ++nextZOrder,
                    parentAppType = resolvedParent ?: existing.parentAppType
                )
                val updated = current.windows.map { if (it.id == existing.id) bumped else it }
                return@update current.copy(
                    windows = updated,
                    activeWindowId = existing.id,
                    isDashboardVisible = false
                )
            }

            // Smart curved side-by-side tiling when opening a 2nd window alongside 1 open window
            if (current.windows.size == 1 && appType != VirtualAppType.KEYBOARD) {
                val first = current.windows.first()
                val tileW = 0.44f
                val tileH = appType.defaultHeight.coerceIn(0.50f, 0.66f)
                val firstTiled = first.copy(
                    x = 0.04f,
                    y = 0.14f,
                    width = tileW,
                    height = tileH,
                    isExpanded = false
                )
                val secondWin = SpatialWindow(
                    id = "win_${appType.name.lowercase()}",
                    appType = appType,
                    title = appType.title,
                    x = 0.52f,
                    y = 0.14f,
                    width = tileW,
                    height = tileH,
                    zOrder = ++nextZOrder,
                    parentAppType = resolvedParent
                )
                return@update current.copy(
                    windows = listOf(firstTiled, secondWin),
                    activeWindowId = secondWin.id,
                    isDashboardVisible = false
                )
            }

            val stagger = (current.windows.size % 4) * 0.025f
            val w = appType.defaultWidth
            val h = appType.defaultHeight
            val x = ((1f - w) * 0.5f + stagger - 0.015f).coerceIn(0.05f, 1f - w - 0.04f)
            val y = ((1f - h) * 0.44f + stagger - 0.015f).coerceIn(0.11f, 0.80f - h)

            val newWindow = SpatialWindow(
                id = "win_${appType.name.lowercase()}",
                appType = appType,
                title = appType.title,
                x = x,
                y = y,
                width = w,
                height = h,
                zOrder = ++nextZOrder,
                parentAppType = resolvedParent
            )
            current.copy(
                windows = current.windows + newWindow,
                activeWindowId = newWindow.id,
                isDashboardVisible = false
            )
        }
    }

    /**
     * Navigates back from [windowId] to its parent window if opened from another window
     * (e.g. Settings -> Tutorial -> Back to Settings), or opens the Main Menu cleanly.
     */
    fun navigateBack(windowId: String) {
        val current = _state.value
        val win = current.windows.firstOrNull { it.id == windowId }
        val parent = win?.parentAppType
        if (parent != null) {
            closeWindow(windowId)
            openApp(parent)
        } else {
            setDashboardVisible(true)
        }
    }

    /**
     * Handles Android system Back action inside the VR workspace.
     * Returns true if consumed by workspace/cinema, false if the Activity may exit.
     */
    fun handleSystemBack(): Boolean {
        val current = _state.value
        if (current.cinema.active) {
            exitCinemaMode()
            return true
        }
        if (current.isDashboardVisible && current.windows.isNotEmpty()) {
            setDashboardVisible(false)
            return true
        }
        val activeId = current.activeWindowId
        if (activeId != null) {
            val win = current.windows.firstOrNull { it.id == activeId }
            if (win?.parentAppType != null) {
                navigateBack(activeId)
            } else {
                closeWindow(activeId)
            }
            return true
        }
        return false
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
                val stagger = (idx % 4) * 0.025f
                val x = ((1f - w.width) * 0.5f + stagger - 0.015f).coerceIn(0.05f, 1f - w.width - 0.04f)
                val y = ((1f - w.height) * 0.44f + stagger - 0.015f).coerceIn(0.11f, 0.80f - w.height)
                w.copy(x = x, y = y, contentZoom = 1.0f)
            }
            current.copy(windows = reset)
        }
    }

    fun zoomWindowBy(windowId: String, delta: Float) {
        _state.update { current ->
            val updated = current.windows.map { w ->
                if (w.id == windowId) {
                    val newZoom = (w.contentZoom + delta).coerceIn(0.70f, 1.45f)
                    val scaleRatio = newZoom / w.contentZoom.coerceAtLeast(0.5f)
                    val newW = (w.width * scaleRatio).coerceIn(0.36f, 0.90f)
                    val newH = (w.height * scaleRatio).coerceIn(0.34f, 0.78f)
                    w.copy(
                        contentZoom = newZoom,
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

    fun recenterWindow(windowId: String) {
        _state.update { current ->
            val updated = current.windows.map { w ->
                if (w.id == windowId) {
                    w.copy(
                        x = ((1f - w.width) * 0.5f).coerceIn(0.02f, 0.98f - w.width),
                        y = ((1f - w.height) * 0.45f).coerceIn(0.10f, 0.80f - w.height)
                    )
                } else {
                    w
                }
            }
            current.copy(windows = updated)
        }
    }

    fun toggleExpandWindow(windowId: String) {
        _state.update { current ->
            val updated = current.windows.map { w ->
                if (w.id == windowId) {
                    if (!w.isExpanded) {
                        w.copy(x = 0.05f, y = 0.11f, width = 0.90f, height = 0.72f, isExpanded = true)
                    } else {
                        val defW = w.appType.defaultWidth
                        val defH = w.appType.defaultHeight
                        w.copy(
                            x = ((1f - defW) * 0.5f).coerceIn(0.04f, 1f - defW - 0.04f),
                            y = ((1f - defH) * 0.44f).coerceIn(0.11f, 0.80f - defH),
                            width = defW,
                            height = defH,
                            isExpanded = false
                        )
                    }
                } else {
                    w
                }
            }
            current.copy(windows = updated)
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

    /**
     * Returns true when the given eye-space pointer (e.g. center Gaze Reticle) rests over
     * any interactive UI region (top bar, main menu, dock, left +/- distance controls, or window).
     */
    fun hasInteractiveTargetAt(
        eyeX: Float,
        eyeY: Float,
        uiScale: Float,
        shiftNormX: Float = 0f,
        shiftNormY: Float = 0f
    ): Boolean {
        val current = _state.value
        if (current.cinema.active) {
            return current.cinema.controlsVisible
        }
        val (px, py) = eyeToSpatialPlane(eyeX, eyeY, uiScale, shiftNormX, shiftNormY)
        // Top status bar
        if (py in 0.01f..0.11f && px in 0.06f..0.94f) return true
        // Bottom application dock
        if (py in 0.82f..0.98f && px in 0.08f..0.92f) return true
        // Left distance +/- controls
        if (px in 0.01f..0.11f && py in 0.36f..0.64f) return true
        // Main menu panel — when visible, do not target windows hidden beneath it
        if (current.isDashboardVisible) {
            return px in 0.12f..0.88f && py in 0.14f..0.82f
        }
        // Open windows + bottom controls
        return current.windows.any { win ->
            px in win.x..(win.x + win.width) && py in win.y..(win.y + win.height + 0.08f)
        }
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
