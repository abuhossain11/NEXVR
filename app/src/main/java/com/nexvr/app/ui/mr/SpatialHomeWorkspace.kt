package com.nexvr.app.ui.mr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Games
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.nexvr.app.data.media.MediaGalleryScanner
import com.nexvr.app.data.media.VideoThumbnailCache
import com.nexvr.app.i18n.NexLocalization
import com.nexvr.app.i18n.NexStrings
import com.nexvr.app.mr.hand.GestureState
import com.nexvr.app.mr.hand.HandTrackingSnapshot
import com.nexvr.app.mr.spatial.SpatialWebSession
import com.nexvr.app.mr.spatial.SpatialWindow
import com.nexvr.app.mr.spatial.SpatialWindowManager
import com.nexvr.app.mr.spatial.SpatialWorkspaceState
import com.nexvr.app.mr.spatial.VirtualAppType
import com.nexvr.app.ui.components.NexVrLogoMark
import com.nexvr.app.ui.components.NexVrWordmark
import com.nexvr.app.ui.theme.NexBlack
import com.nexvr.app.ui.theme.NexCyan
import com.nexvr.app.ui.theme.NexPurple
import com.nexvr.app.ui.theme.NexTextMuted
import com.nexvr.app.ui.theme.NexTextPrimary
import com.nexvr.app.ui.theme.NexTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val RefPanelBg = Color(0xDE161A24)
private val RefLiquidGlassBg = Color(0xA8121B2E)
private val RefPanelBorder = Color(0x6638BDF8)
private val RefLiquidBorder = Color(0x997DD3FC)
private val RefDockBg = Color(0xE2151923)

@Composable
fun SpatialEyeViewport(
    isMirrorEye: Boolean,
    workspaceState: SpatialWorkspaceState,
    windowManager: SpatialWindowManager,
    handSnapshot: HandTrackingSnapshot,
    gestureState: GestureState,
    appData: SpatialAppData,
    browserSession: SpatialWebSession,
    youtubeSession: SpatialWebSession,
    translateSession: SpatialWebSession,
    videoThumbCache: VideoThumbnailCache,
    galleryScanner: MediaGalleryScanner,
    actions: SpatialAppActions,
    onExitApp: () -> Unit,
    fps: Int,
    headParallaxX: Float,
    headParallaxY: Float,
    modifier: Modifier = Modifier
) {
    val cfg = appData.settings
    val strings = remember(cfg.appLanguage) { NexLocalization.forLanguage(cfg.appLanguage) }
    var clockText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val tFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dFmt = SimpleDateFormat("EEEE, dd MMMM", Locale.getDefault())
        while (isActive) {
            val now = Date()
            clockText = tFmt.format(now)
            dateText = dFmt.format(now)
            delay(5_000L)
        }
    }

    val stereoSign = if (!cfg.vrModeEnabled) 0f else if (isMirrorEye) -1f else 1f
    val density = LocalDensity.current
    val primaryConvPx = with(density) { (cfg.stereoHorizontalNorm * 260f).dp.toPx() }
    val convergenceShiftPx = primaryConvPx * stereoSign
    val effectiveScale = cfg.effectiveUiScale

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val boxWidthPx = with(density) { maxWidth.toPx() }
        val boxHeightPx = with(density) { maxHeight.toPx() }

        val userOffsetX = cfg.interfaceOffsetX * boxWidthPx
        val userOffsetY = cfg.interfaceOffsetY * boxHeightPx
        val uiShiftX = convergenceShiftPx + userOffsetX + (if (cfg.headAnchorUiEnabled) headParallaxX else 0f)
        val uiShiftY = userOffsetY + (if (cfg.headAnchorUiEnabled) headParallaxY else 0f)

        val (planePointerX, planePointerY) = remember(
            gestureState.pointerX,
            gestureState.pointerY,
            effectiveScale,
            uiShiftX,
            uiShiftY,
            boxWidthPx,
            boxHeightPx
        ) {
            if (boxWidthPx > 0f && boxHeightPx > 0f) {
                windowManager.eyeToSpatialPlane(
                    gestureState.pointerX,
                    gestureState.pointerY,
                    effectiveScale,
                    uiShiftX / boxWidthPx,
                    uiShiftY / boxHeightPx
                )
            } else {
                0.5f to 0.5f
            }
        }

        // Spatial UI plane scaled to comfortable VR viewing distance
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(uiShiftX.roundToInt(), uiShiftY.roundToInt()) }
                .scale(effectiveScale)
        ) {
            // 1. Compact Floating Top Status Bar (scrollable if eye width is narrow)
            Surface(
                color = RefPanelBg,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, RefPanelBorder),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(10f)
                    .padding(top = 6.dp, start = 6.dp, end = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NexVrLogoMark(size = 16.dp)
                    NexVrWordmark(fontSizeSp = 10.5f)
                    Text(clockText, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = NexTextPrimary)
                    EyeIndicatorBadge(vrEnabled = cfg.vrModeEnabled, isMirrorEye = isMirrorEye)
                    HandDotBadge("LH", handSnapshot.leftHand != null, NexCyan)
                    HandDotBadge("RH", handSnapshot.rightHand != null, NexPurple)
                    if (gestureState.gazeActive) {
                        HandDotBadge("GAZE", true, Color(0xFF38BDF8))
                    }
                    Text(
                        text = "${fps}fps • ${handSnapshot.inferenceTimeMs}ms",
                        fontSize = 9.5.sp,
                        color = NexTextSecondary
                    )
                    if (appData.updateState.isUpdateAvailable) {
                        TopStatusChip(
                            icon = Icons.Rounded.SystemUpdate,
                            label = strings.updateAvailableBanner,
                            active = true,
                            onClick = { windowManager.openApp(VirtualAppType.UPDATES) }
                        )
                    }
                    if (!cfg.dockVisible) {
                        TopStatusChip(
                            icon = Icons.Rounded.Apps,
                            label = "Dock",
                            active = false,
                            onClick = { actions.onUpdateSettings { it.setDockVisible(true) } }
                        )
                    }
                    TopStatusChip(
                        icon = Icons.Rounded.Landscape,
                        label = cfg.roomEnvironment.label,
                        active = cfg.roomEnvironment != com.nexvr.app.data.model.RoomEnvironment.MY_ROOM,
                        onClick = { windowManager.openApp(VirtualAppType.ROOM_DECOR) }
                    )
                    TopStatusChip(
                        icon = Icons.Rounded.Menu,
                        label = strings.menu,
                        active = workspaceState.isDashboardVisible,
                        onClick = { windowManager.toggleDashboard() }
                    )
                    TopStatusChip(
                        icon = Icons.Rounded.ViewInAr,
                        label = if (cfg.vrModeEnabled) strings.vrSplit else strings.monoMode,
                        active = cfg.vrModeEnabled,
                        onClick = { actions.onUpdateSettings { it.setVrMode(!cfg.vrModeEnabled) } }
                    )
                }
            }

            // 2. Floating Left + / - Distance Controls
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .zIndex(10f)
                    .padding(start = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = RefPanelBg,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, RefPanelBorder),
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable {
                            actions.onUpdateSettings {
                                it.setWindowDistance((cfg.windowDistanceMeters - 0.18f).coerceAtLeast(1.2f))
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, contentDescription = "Closer", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
                Surface(
                    color = RefPanelBg,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, RefPanelBorder),
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable {
                            actions.onUpdateSettings {
                                it.setWindowDistance((cfg.windowDistanceMeters + 0.18f).coerceAtMost(3.2f))
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Farther", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // 3. Ambient Floating Clock Widget when Main Menu is collapsed & no windows cover it
            if (!workspaceState.isDashboardVisible && workspaceState.windows.isEmpty()) {
                Surface(
                    color = RefPanelBg,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, RefPanelBorder),
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 48.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text(clockText, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(dateText, fontSize = 10.sp, color = NexTextSecondary)
                    }
                }
            }

            // 4. Open Floating Curved Windows (side-by-side capable, per-window side controls, Liquid Glass)
            val panelBg = if (cfg.liquidGlassEnabled) RefLiquidGlassBg else RefPanelBg
            val panelBorder = if (cfg.liquidGlassEnabled) RefLiquidBorder else RefPanelBorder
            workspaceState.windows
                .sortedBy { it.zOrder }
                .forEach { win ->
                    val hovered = gestureState.pointerActive &&
                        planePointerX in win.x..(win.x + win.width) &&
                        planePointerY in win.y..(win.y + win.height + 0.08f)

                    val winCenterNorm = (win.x + win.width * 0.5f) - 0.5f
                    val curveAngleY = -winCenterNorm * (cfg.windowCurveStrength * 14f)

                    SpatialWindowFrame(
                        window = win,
                        isActive = win.id == workspaceState.activeWindowId,
                        isHovered = hovered,
                        panelBg = panelBg,
                        panelBorder = panelBorder,
                        curveAngleY = curveAngleY,
                        parentWidthPx = boxWidthPx,
                        parentHeightPx = boxHeightPx,
                        uiScale = effectiveScale,
                        onFocus = { windowManager.focusWindow(win.id) },
                        onClose = { windowManager.closeWindow(win.id) },
                        onBack = {
                            when (win.appType) {
                                VirtualAppType.BROWSER -> if (browserSession.state.value.canGoBack) browserSession.goBack() else windowManager.navigateBack(win.id)
                                VirtualAppType.YOUTUBE -> if (youtubeSession.state.value.canGoBack) youtubeSession.goBack() else windowManager.navigateBack(win.id)
                                else -> windowManager.navigateBack(win.id)
                            }
                        },
                        onZoomIn = { windowManager.zoomWindowBy(win.id, 0.10f) },
                        onZoomOut = { windowManager.zoomWindowBy(win.id, -0.10f) },
                        onScrollUp = {
                            when (win.appType) {
                                VirtualAppType.BROWSER -> browserSession.scrollBy(-220)
                                VirtualAppType.YOUTUBE -> youtubeSession.scrollBy(-220)
                                VirtualAppType.TRANSLATE -> translateSession.scrollBy(-220)
                                else -> Unit
                            }
                        },
                        onScrollDown = {
                            when (win.appType) {
                                VirtualAppType.BROWSER -> browserSession.scrollBy(220)
                                VirtualAppType.YOUTUBE -> youtubeSession.scrollBy(220)
                                VirtualAppType.TRANSLATE -> translateSession.scrollBy(220)
                                else -> Unit
                            }
                        },
                        onRecenter = { windowManager.recenterWindow(win.id) },
                        onToggleExpand = { windowManager.toggleExpandWindow(win.id) },
                        onTouchDrag = { dx, dy -> windowManager.moveWindowBy(win.id, dx, dy) },
                        onTouchResize = { dw, dh -> windowManager.resizeWindowBy(win.id, dw, dh) }
                    ) {
                        SpatialWindowContent(
                            appType = win.appType,
                            isMirrorEye = isMirrorEye,
                            data = appData,
                            handSnapshot = handSnapshot,
                            gestureState = gestureState,
                            browserSession = browserSession,
                            youtubeSession = youtubeSession,
                            translateSession = translateSession,
                            videoThumbCache = videoThumbCache,
                            galleryScanner = galleryScanner,
                            actions = actions
                        )
                    }
                }

            // 5. Main Floating Menu (3D Grid Launcher) with click-absorbing scrim
            if (workspaceState.isDashboardVisible) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {}
                )
                MainFloatingMenuPanel(
                    strings = strings,
                    panelBg = if (cfg.liquidGlassEnabled) RefLiquidGlassBg else RefPanelBg,
                    panelBorder = if (cfg.liquidGlassEnabled) RefLiquidBorder else RefPanelBorder,
                    textSharpness = cfg.textSharpness,
                    gazeMode = gestureState.gazeActive,
                    onOpenApp = { app -> windowManager.openApp(app) },
                    onExitApp = onExitApp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = 18.dp, bottom = 50.dp)
                )
            }

            // 6. Floating Glassmorphic Bottom Dock (Time, REC, YouTube, Browser, Cinema, Games, Apps, More, Close, Drag Handle)
            if (cfg.dockVisible) {
                val dockOffXPx = (cfg.dockOffsetX * boxWidthPx).roundToInt()
                val dockOffYPx = (cfg.dockOffsetY * boxHeightPx).roundToInt()
                BottomApplicationDock(
                    strings = strings,
                    clockText = clockText,
                    isRecording = appData.isRecording,
                    liquidGlass = cfg.liquidGlassEnabled,
                    menuOpen = workspaceState.isDashboardVisible,
                    parentWidthPx = boxWidthPx,
                    parentHeightPx = boxHeightPx,
                    onOpenApp = { app -> windowManager.openApp(app) },
                    onOpenCinema = { windowManager.enterCinemaMode() },
                    onToggleRecording = actions::onToggleRecording,
                    onToggleMore = { windowManager.toggleDashboard() },
                    onCloseDock = { actions.onUpdateSettings { it.setDockVisible(false) } },
                    onDragDock = { dxNorm, dyNorm ->
                        actions.onUpdateSettings {
                            it.setDockPosition(cfg.dockOffsetX + dxNorm, cfg.dockOffsetY + dyNorm)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset { IntOffset(dockOffXPx, dockOffYPx) }
                        .padding(bottom = 8.dp)
                )
            }
        }

        // 7. Virtual Hands + Ring Cursor OR Center Gaze Fallback Reticle
        // Keep primary eye overlay at 0px shift so cursor aligns 1:1 with touch dispatch coordinates;
        // offset mirror eye by -2*primaryConvPx so both eyes' reticles fuse on the converged UI plane.
        if (cfg.handTrackingEnabled || cfg.gazeFallbackEnabled) {
            val pointerShiftPx = if (isMirrorEye && cfg.vrModeEnabled) -2f * primaryConvPx else 0f
            HandSkeletonOverlay(
                snapshot = handSnapshot,
                gesture = gestureState,
                showSkeleton = cfg.handTrackingEnabled && cfg.showHandSkeleton,
                showPointer = cfg.pointerVisible,
                stereoConvergencePx = pointerShiftPx,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private data class MenuIconDef(
    val title: String,
    val icon: ImageVector,
    val bg: Color,
    val onClick: () -> Unit
)

@Composable
private fun MainFloatingMenuPanel(
    strings: NexStrings,
    panelBg: Color,
    panelBorder: Color,
    textSharpness: Float,
    gazeMode: Boolean,
    onOpenApp: (VirtualAppType) -> Unit,
    onExitApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val labelColor = if (textSharpness >= 1.05f) Color.White else Color(0xFFF1F5F9)
    Column(
        modifier = modifier
            .fillMaxWidth(0.78f)
            .graphicsLayer {
                cameraDistance = 14f * density
                rotationX = 3f
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Welcome Header Card
        Surface(
            color = panelBg,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, panelBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = strings.welcomeTitle,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = labelColor
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = NexCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = if (gazeMode) "Gaze Mode Active" else strings.lookThenPinch,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = labelColor
                        )
                        Text(
                            text = if (gazeMode) {
                                "Look at a button to dwell-select, or press Volume Up / show hands."
                            } else {
                                strings.lookThenPinchDesc
                            },
                            fontSize = 9.sp,
                            color = NexTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Categorized Main Menu Card
        Surface(
            color = panelBg,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, panelBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                MenuSectionRow(
                    title = strings.sectionWork,
                    items = listOf(
                        MenuIconDef(strings.notes, Icons.Rounded.Description, Color(0xFFF5B82E)) { onOpenApp(VirtualAppType.NOTES) },
                        MenuIconDef(strings.calculator, Icons.Rounded.Calculate, Color(0xFFF97316)) { onOpenApp(VirtualAppType.CALCULATOR) },
                        MenuIconDef(strings.script, Icons.Rounded.FormatListBulleted, Color(0xFF10B981)) { onOpenApp(VirtualAppType.SCRIPT) },
                        MenuIconDef(strings.keyboard, Icons.Rounded.Tune, Color(0xFF6B7280)) { onOpenApp(VirtualAppType.KEYBOARD) },
                        MenuIconDef(strings.clock, Icons.Rounded.Schedule, Color(0xFF374151)) { onOpenApp(VirtualAppType.CLOCK) }
                    )
                )

                MenuSectionRow(
                    title = strings.sectionExplore,
                    items = listOf(
                        MenuIconDef(strings.photo, Icons.Rounded.PhotoLibrary, Color(0xFFEC4899)) { onOpenApp(VirtualAppType.GALLERY) },
                        MenuIconDef(strings.compass, Icons.Rounded.Explore, Color(0xFF0EA5E9)) { onOpenApp(VirtualAppType.COMPASS) },
                        MenuIconDef(strings.places, Icons.Rounded.Landscape, Color(0xFF22C55E)) { onOpenApp(VirtualAppType.ROOM_DECOR) },
                        MenuIconDef(strings.games, Icons.Rounded.Games, Color(0xFF06B6D4)) { onOpenApp(VirtualAppType.GAMES) },
                        MenuIconDef(strings.marvel3d, Icons.Rounded.AccessibilityNew, Color(0xFFE11D48)) { onOpenApp(VirtualAppType.MARVEL_HERO) }
                    )
                )

                MenuSectionRow(
                    title = strings.sectionPhone,
                    items = listOf(
                        MenuIconDef(strings.controls, Icons.Rounded.Tune, Color(0xFF3B82F6)) { onOpenApp(VirtualAppType.CONTROLS) },
                        MenuIconDef(strings.settings, Icons.Rounded.Settings, Color(0xFF6B7280)) { onOpenApp(VirtualAppType.SETTINGS) },
                        MenuIconDef(strings.record, Icons.Rounded.Videocam, Color(0xFFEF4444)) { onOpenApp(VirtualAppType.RECORD) },
                        MenuIconDef(strings.updates, Icons.Rounded.SystemUpdate, Color(0xFF0EA5E9)) { onOpenApp(VirtualAppType.UPDATES) },
                        MenuIconDef(strings.tutorial, Icons.Rounded.School, Color(0xFF8B5CF6)) { onOpenApp(VirtualAppType.TUTORIAL) }
                    )
                )

                MenuSectionRow(
                    title = "Files & App",
                    items = listOf(
                        MenuIconDef(strings.files, Icons.Rounded.Folder, Color(0xFF6366F1)) { onOpenApp(VirtualAppType.FILE_MANAGER) },
                        MenuIconDef("Media", Icons.Rounded.Movie, Color(0xFF7C3AED)) { onOpenApp(VirtualAppType.MEDIA_PLAYER) },
                        MenuIconDef(strings.magnifier, Icons.Rounded.Search, Color(0xFF0284C7)) { onOpenApp(VirtualAppType.MAGNIFIER) },
                        MenuIconDef(strings.about, Icons.Rounded.Info, Color(0xFF0EA5E9)) { onOpenApp(VirtualAppType.ABOUT) },
                        MenuIconDef(strings.exit, Icons.AutoMirrored.Rounded.ExitToApp, Color(0xFF4B5563), onExitApp)
                    )
                )
            }
        }
    }
}

@Composable
private fun MenuSectionRow(
    title: String,
    items: List<MenuIconDef>
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = title,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = NexTextSecondary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items.forEach { item ->
                MenuIconButton(
                    title = item.title,
                    icon = item.icon,
                    bgColor = item.bg,
                    onClick = item.onClick,
                    modifier = Modifier.weight(1f)
                )
            }
            repeat((5 - items.size).coerceAtLeast(0)) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun BottomApplicationDock(
    strings: NexStrings,
    clockText: String,
    isRecording: Boolean,
    liquidGlass: Boolean,
    menuOpen: Boolean,
    parentWidthPx: Float,
    parentHeightPx: Float,
    onOpenApp: (VirtualAppType) -> Unit,
    onOpenCinema: () -> Unit,
    onToggleRecording: () -> Unit,
    onToggleMore: () -> Unit,
    onCloseDock: () -> Unit,
    onDragDock: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(0.90f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            color = if (liquidGlass) RefLiquidGlassBg else RefDockBg,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, if (liquidGlass) RefLiquidBorder else RefPanelBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Time & REC Status pill
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onToggleRecording)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(clockText, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isRecording) Color(0xFFEF4444) else Color(0xFF6B7280))
                        )
                        Text(
                            text = if (isRecording) "REC" else "IDLE",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isRecording) Color(0xFFF87171) else NexTextMuted
                        )
                    }
                }

                MenuIconButton(strings.youtube, Icons.Rounded.PlayArrow, Color(0xFFEF4444), Modifier.weight(1f)) {
                    onOpenApp(VirtualAppType.YOUTUBE)
                }
                MenuIconButton(strings.browser, Icons.Rounded.NearMe, Color(0xFF3B82F6), Modifier.weight(1f)) {
                    onOpenApp(VirtualAppType.BROWSER)
                }
                MenuIconButton(strings.cinema, Icons.Rounded.Movie, Color(0xFF7C3AED), Modifier.weight(1f), onOpenCinema)
                MenuIconButton(strings.games, Icons.Rounded.Games, Color(0xFF06B6D4), Modifier.weight(1f)) {
                    onOpenApp(VirtualAppType.GAMES)
                }
                MenuIconButton(strings.apps, Icons.Rounded.Apps, Color(0xFF22C55E), Modifier.weight(1f)) {
                    onOpenApp(VirtualAppType.APPLICATIONS)
                }
                MenuIconButton(
                    title = strings.more,
                    icon = Icons.Rounded.MoreHoriz,
                    bgColor = if (menuOpen) Color(0xFF0EA5E9) else Color(0xFF52525B),
                    modifier = Modifier.weight(1f),
                    onClick = onToggleMore
                )

                // Dock Close (X) button
                Surface(
                    color = Color(0x44EF4444),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, Color(0x88EF4444)),
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onCloseDock)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Dock", tint = Color.White, modifier = Modifier.size(13.dp))
                    }
                }
            }
        }

        // Bottom Drag Handle to reposition the floating dock
        Surface(
            color = Color(0xCCD1D5DB),
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .width(76.dp)
                .height(8.dp)
                .pointerInput(parentWidthPx, parentHeightPx) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        if (parentWidthPx > 0f && parentHeightPx > 0f) {
                            onDragDock(drag.x / parentWidthPx, drag.y / parentHeightPx)
                        }
                    }
                }
        ) {}
    }
}

@Composable
private fun MenuIconButton(
    title: String,
    icon: ImageVector,
    bgColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
    ) {
        Surface(
            color = bgColor,
            shape = RoundedCornerShape(11.dp),
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        Text(
            text = title,
            fontSize = 8.5.sp,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SpatialWindowFrame(
    window: SpatialWindow,
    isActive: Boolean,
    isHovered: Boolean,
    panelBg: Color,
    panelBorder: Color,
    curveAngleY: Float,
    parentWidthPx: Float,
    parentHeightPx: Float,
    uiScale: Float,
    onFocus: () -> Unit,
    onClose: () -> Unit,
    onBack: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onScrollUp: () -> Unit,
    onScrollDown: () -> Unit,
    onRecenter: () -> Unit,
    onToggleExpand: () -> Unit,
    onTouchDrag: (Float, Float) -> Unit,
    onTouchResize: (Float, Float) -> Unit,
    content: @Composable () -> Unit
) {
    val xPx = (window.x * parentWidthPx).roundToInt()
    val yPx = (window.y * parentHeightPx).roundToInt()
    val wDp = with(LocalDensity.current) { (window.width * parentWidthPx).toDp() }
    val hDp = with(LocalDensity.current) { (window.height * parentHeightPx).toDp() }
    val safeScale = uiScale.coerceAtLeast(0.4f)

    Row(
        modifier = Modifier
            .offset { IntOffset(xPx, yPx) }
            .graphicsLayer {
                cameraDistance = 16f * density
                rotationY = curveAngleY
            },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.width(wDp)) {
            Surface(
                color = panelBg,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    width = if (isActive || isHovered) 1.5.dp else 1.dp,
                    color = when {
                        isActive -> Color(0xFF00D4FF)
                        isHovered -> Color(0xFF7DD3FC)
                        else -> panelBorder
                    }
                ),
                modifier = Modifier
                    .width(wDp)
                    .height(hDp)
                    .clickable(onClick = onFocus)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(28.dp)
                                .pointerInput(window.id, parentWidthPx, parentHeightPx, safeScale) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        if (parentWidthPx > 0f && parentHeightPx > 0f) {
                                            onTouchDrag(
                                                dragAmount.x / (parentWidthPx * safeScale),
                                                dragAmount.y / (parentHeightPx * safeScale)
                                            )
                                        }
                                    }
                                }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = window.title,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${(window.contentZoom * 100).toInt()}%",
                                fontSize = 9.sp,
                                color = NexCyan
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .background(Color(0x9E0D111A))
                        ) {
                            content()
                        }
                    }

                    Surface(
                        color = Color(0x44FFFFFF),
                        shape = RoundedCornerShape(topStart = 8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(18.dp)
                            .pointerInput(window.id, parentWidthPx, parentHeightPx, safeScale) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    if (parentWidthPx > 0f && parentHeightPx > 0f) {
                                        onTouchResize(
                                            dragAmount.x / (parentWidthPx * safeScale),
                                            dragAmount.y / (parentHeightPx * safeScale)
                                        )
                                    }
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.OpenInFull, contentDescription = "Resize", tint = Color.White, modifier = Modifier.size(10.dp))
                        }
                    }
                }
            }

            // Bottom window bar: [X] [<] [=====]
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(start = 6.dp)
            ) {
                WindowRailButton(Icons.Rounded.Close, "Close", panelBg, panelBorder, onClick = onClose)
                WindowRailButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Back", panelBg, panelBorder, onClick = onBack)
                Surface(
                    color = Color(0xFFE5E7EB),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .width(72.dp)
                        .height(10.dp)
                        .pointerInput(window.id, parentWidthPx, parentHeightPx, safeScale) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                if (parentWidthPx > 0f && parentHeightPx > 0f) {
                                    onTouchDrag(
                                        dragAmount.x / (parentWidthPx * safeScale),
                                        dragAmount.y / (parentHeightPx * safeScale)
                                    )
                                }
                            }
                        }
                ) {}
            }
        }

        // Compact Floating Per-Window Side Control Rail (+ / - / Scroll Up / Scroll Down / Drag / Recenter / Expand / Close)
        Surface(
            color = panelBg,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, panelBorder)
        ) {
            Column(
                modifier = Modifier.padding(3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                WindowRailButton(Icons.Rounded.ZoomIn, "Zoom In", Color.Transparent, Color.Transparent, onClick = onZoomIn)
                WindowRailButton(Icons.Rounded.ZoomOut, "Zoom Out", Color.Transparent, Color.Transparent, onClick = onZoomOut)
                WindowRailButton(Icons.Rounded.KeyboardArrowUp, "Scroll Up", Color.Transparent, Color.Transparent, onClick = onScrollUp)
                WindowRailButton(Icons.Rounded.KeyboardArrowDown, "Scroll Down", Color.Transparent, Color.Transparent, onClick = onScrollDown)
                Surface(
                    color = Color(0x3300D4FF),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(22.dp)
                        .pointerInput(window.id, parentWidthPx, parentHeightPx, safeScale) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                if (parentWidthPx > 0f && parentHeightPx > 0f) {
                                    onTouchDrag(
                                        dragAmount.x / (parentWidthPx * safeScale),
                                        dragAmount.y / (parentHeightPx * safeScale)
                                    )
                                }
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PanTool, contentDescription = "Move Window", tint = NexCyan, modifier = Modifier.size(12.dp))
                    }
                }
                WindowRailButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Back", Color.Transparent, Color.Transparent, onClick = onBack)
                WindowRailButton(Icons.Rounded.CenterFocusStrong, "Recenter", Color.Transparent, Color.Transparent, onClick = onRecenter)
                WindowRailButton(Icons.Rounded.OpenInFull, "Expand", Color.Transparent, Color.Transparent, onClick = onToggleExpand)
                WindowRailButton(Icons.Rounded.Close, "Close", Color(0x33EF4444), Color.Transparent, onClick = onClose)
            }
        }
    }
}

@Composable
private fun WindowRailButton(
    icon: ImageVector,
    label: String,
    bg: Color,
    border: Color,
    onClick: () -> Unit
) {
    Surface(
        color = bg,
        shape = CircleShape,
        border = if (border != Color.Transparent) BorderStroke(1.dp, border) else null,
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(13.dp))
        }
    }
}

@Composable
private fun EyeIndicatorBadge(vrEnabled: Boolean, isMirrorEye: Boolean) {
    val label = if (vrEnabled) "VR STEREO" else "MONO"
    val accent = if (vrEnabled) NexCyan else NexTextSecondary
    Surface(
        color = accent.copy(alpha = 0.20f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
    ) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun HandDotBadge(label: String, detected: Boolean, accent: Color) {
    Surface(
        color = if (detected) accent.copy(alpha = 0.25f) else NexBlack,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, if (detected) accent else Color(0xFF4B5563))
    ) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = if (detected) accent else NexTextMuted,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun TopStatusChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (active) Color(0xFF0EA5E9).copy(alpha = 0.28f) else Color(0xFF1F2937),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (active) Color(0xFF38BDF8) else Color(0xFF4B5563)),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(12.dp))
            Text(label, fontSize = 9.5.sp, fontWeight = FontWeight.Medium, color = Color.White)
        }
    }
}
