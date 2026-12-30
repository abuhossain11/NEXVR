package com.nexvr.app.ui.mr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Games
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexvr.app.data.media.MediaGalleryScanner
import com.nexvr.app.data.media.VideoThumbnailCache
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

// Translucent charcoal glass matching reference screenshots (menu.jpg & places.jpg)
private val RefPanelBg = Color(0xE0232221)
private val RefPanelBorder = Color(0x669CA3AF)
private val RefDockBg = Color(0xE2242322)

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
    val convergenceShiftPx = with(density) { (cfg.uiConvergenceOffset * 240f * stereoSign).dp.toPx() }
    val effectiveScale = cfg.effectiveUiScale

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val boxWidthPx = with(density) { maxWidth.toPx() }
        val boxHeightPx = with(density) { maxHeight.toPx() }

        val userOffsetX = cfg.interfaceOffsetX * boxWidthPx
        val userOffsetY = cfg.interfaceOffsetY * boxHeightPx
        val uiShiftX = convergenceShiftPx + userOffsetX + (if (cfg.headAnchorUiEnabled) headParallaxX else 0f)
        val uiShiftY = userOffsetY + (if (cfg.headAnchorUiEnabled) headParallaxY else 0f)

        // Spatial UI plane scaled to comfortable VR viewing distance (not crowded near eyes)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(uiShiftX.roundToInt(), uiShiftY.roundToInt()) }
                .scale(effectiveScale)
        ) {
            // 1. Compact Floating Top Status Bar (NEXVR logo, clock, L, R, FPS, latency, Menu, VR Split)
            Surface(
                color = RefPanelBg,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, RefPanelBorder),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NexVrLogoMark(size = 18.dp)
                    NexVrWordmark(fontSizeSp = 11f)
                    Text(clockText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = NexTextPrimary)
                    HandDotBadge("L", handSnapshot.leftHand != null, NexCyan)
                    HandDotBadge("R", handSnapshot.rightHand != null, NexPurple)
                    Text(
                        text = "${fps}fps • ${handSnapshot.inferenceTimeMs}ms",
                        fontSize = 10.sp,
                        color = NexTextSecondary
                    )
                    TopStatusChip(
                        icon = Icons.Rounded.Menu,
                        label = "Menu",
                        active = workspaceState.isDashboardVisible,
                        onClick = { windowManager.toggleDashboard() }
                    )
                    TopStatusChip(
                        icon = Icons.Rounded.ViewInAr,
                        label = if (cfg.vrModeEnabled) "VR Split" else "Mono",
                        active = cfg.vrModeEnabled,
                        onClick = { actions.onUpdateSettings { it.setVrMode(!cfg.vrModeEnabled) } }
                    )
                }
            }

            // 2. Floating Left + / - Distance Controls (matching menu.jpg left edge)
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 10.dp),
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

            // 3. Ambient Floating Clock Widget when Main Menu is collapsed (matching places.jpg)
            if (!workspaceState.isDashboardVisible) {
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

            // 4. Open Floating Windows (with places.jpg bottom X / < / move bar controls!)
            workspaceState.windows
                .sortedBy { it.zOrder }
                .forEach { win ->
                    SpatialWindowFrame(
                        window = win,
                        isActive = win.id == workspaceState.activeWindowId,
                        parentWidthPx = boxWidthPx,
                        parentHeightPx = boxHeightPx,
                        uiScale = effectiveScale,
                        onFocus = { windowManager.focusWindow(win.id) },
                        onClose = { windowManager.closeWindow(win.id) },
                        onBackToMenu = { windowManager.setDashboardVisible(true) },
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

            // 5. Main Floating Menu (exact Work / Explore / Phone structure from menu.jpg)
            if (workspaceState.isDashboardVisible) {
                MainFloatingMenuPanel(
                    onOpenApp = { app -> windowManager.openApp(app) },
                    onExitApp = onExitApp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = 12.dp, bottom = 36.dp)
                )
            }

            // 6. Floating Bottom Application Dock (7 icons matching menu.jpg bottom dock)
            BottomApplicationDock(
                menuOpen = workspaceState.isDashboardVisible,
                onOpenApp = { app -> windowManager.openApp(app) },
                onOpenCinema = { windowManager.enterCinemaMode() },
                onToggleMore = { windowManager.toggleDashboard() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            )
        }

        // 7. Two-Hand Virtual Skeleton & Crisp Ring Cursor
        if (cfg.handTrackingEnabled) {
            HandSkeletonOverlay(
                snapshot = handSnapshot,
                gesture = gestureState,
                showSkeleton = cfg.showHandSkeleton,
                showPointer = cfg.pointerVisible,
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
    onOpenApp: (VirtualAppType) -> Unit,
    onExitApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(0.66f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Welcome Header Card (matches menu.jpg top card)
        Surface(
            color = RefPanelBg,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, RefPanelBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Welcome to NEXVR",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Look, then pinch",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Text(
                            text = "Point at an icon, touch thumb and index finger together to click.",
                            fontSize = 9.sp,
                            color = NexTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Categorized Main Menu Card: Work / Explore / Phone (5-column aligned grid, zero horizontal scroll!)
        Surface(
            color = RefPanelBg,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, RefPanelBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                MenuSectionRow(
                    title = "Work",
                    items = listOf(
                        MenuIconDef("Notes", Icons.Rounded.Description, Color(0xFFF5B82E)) { onOpenApp(VirtualAppType.NOTES) },
                        MenuIconDef("Calculator", Icons.Rounded.Calculate, Color(0xFFF97316)) { onOpenApp(VirtualAppType.CALCULATOR) },
                        MenuIconDef("Script", Icons.Rounded.FormatListBulleted, Color(0xFF10B981)) { onOpenApp(VirtualAppType.SCRIPT) },
                        MenuIconDef("Keyboard", Icons.Rounded.Tune, Color(0xFF6B7280)) { onOpenApp(VirtualAppType.KEYBOARD) },
                        MenuIconDef("Clock", Icons.Rounded.Schedule, Color(0xFF374151)) { onOpenApp(VirtualAppType.CLOCK) }
                    )
                )

                MenuSectionRow(
                    title = "Explore",
                    items = listOf(
                        MenuIconDef("Photo", Icons.Rounded.PhotoLibrary, Color(0xFFEC4899)) { onOpenApp(VirtualAppType.GALLERY) },
                        MenuIconDef("Magnifier", Icons.Rounded.Search, Color(0xFF0EA5E9)) { onOpenApp(VirtualAppType.MAGNIFIER) },
                        MenuIconDef("Games", Icons.Rounded.Games, Color(0xFF22C55E)) { onOpenApp(VirtualAppType.GAMES) },
                        MenuIconDef("Room Decor", Icons.Rounded.Landscape, Color(0xFF06B6D4)) { onOpenApp(VirtualAppType.ROOM_DECOR) },
                        MenuIconDef("Record", Icons.Rounded.Videocam, Color(0xFFEF4444)) { onOpenApp(VirtualAppType.RECORD) }
                    )
                )

                MenuSectionRow(
                    title = "Phone & Showcase",
                    items = listOf(
                        MenuIconDef("Controls", Icons.Rounded.Tune, Color(0xFF3B82F6)) { onOpenApp(VirtualAppType.CONTROLS) },
                        MenuIconDef("Settings", Icons.Rounded.Settings, Color(0xFF6B7280)) { onOpenApp(VirtualAppType.SETTINGS) },
                        MenuIconDef("Marvel 3D", Icons.Rounded.AccessibilityNew, Color(0xFFE11D48)) { onOpenApp(VirtualAppType.MARVEL_HERO) },
                        MenuIconDef("Files", Icons.Rounded.Folder, Color(0xFF8B5CF6)) { onOpenApp(VirtualAppType.FILE_MANAGER) },
                        MenuIconDef("Exit", Icons.AutoMirrored.Rounded.ExitToApp, Color(0xFF4B5563), onExitApp)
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
        }
    }
}

@Composable
private fun BottomApplicationDock(
    menuOpen: Boolean,
    onOpenApp: (VirtualAppType) -> Unit,
    onOpenCinema: () -> Unit,
    onToggleMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = RefDockBg,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, RefPanelBorder),
        modifier = modifier.fillMaxWidth(0.76f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MenuIconButton("YouTube", Icons.Rounded.PlayArrow, Color(0xFFEF4444), Modifier.weight(1f)) {
                onOpenApp(VirtualAppType.YOUTUBE)
            }
            MenuIconButton("Browser", Icons.Rounded.NearMe, Color(0xFF3B82F6), Modifier.weight(1f)) {
                onOpenApp(VirtualAppType.BROWSER)
            }
            MenuIconButton("Cinema", Icons.Rounded.Movie, Color(0xFF7C3AED), Modifier.weight(1f), onOpenCinema)
            MenuIconButton("Copy", Icons.Rounded.ContentCopy, Color(0xFFF97316), Modifier.weight(1f)) {
                onOpenApp(VirtualAppType.CLIPBOARD)
            }
            MenuIconButton("Translate", Icons.Rounded.Translate, Color(0xFFEC4899), Modifier.weight(1f)) {
                onOpenApp(VirtualAppType.TRANSLATE)
            }
            MenuIconButton("Apps", Icons.Rounded.Apps, Color(0xFF22C55E), Modifier.weight(1f)) {
                onOpenApp(VirtualAppType.APPLICATIONS)
            }
            MenuIconButton(
                title = "More",
                icon = Icons.Rounded.MoreHoriz,
                bgColor = if (menuOpen) Color(0xFF0EA5E9) else Color(0xFF52525B),
                modifier = Modifier.weight(1f),
                onClick = onToggleMore
            )
        }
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
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Text(
            text = title,
            fontSize = 9.sp,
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
    parentWidthPx: Float,
    parentHeightPx: Float,
    uiScale: Float,
    onFocus: () -> Unit,
    onClose: () -> Unit,
    onBackToMenu: () -> Unit,
    onTouchDrag: (Float, Float) -> Unit,
    onTouchResize: (Float, Float) -> Unit,
    content: @Composable () -> Unit
) {
    val xPx = (window.x * parentWidthPx).roundToInt()
    val yPx = (window.y * parentHeightPx).roundToInt()
    val wDp = with(LocalDensity.current) { (window.width * parentWidthPx).toDp() }
    val hDp = with(LocalDensity.current) { (window.height * parentHeightPx).toDp() }
    val safeScale = uiScale.coerceAtLeast(0.4f)

    Column(
        modifier = Modifier
            .offset { IntOffset(xPx, yPx) }
            .width(wDp)
    ) {
        Surface(
            color = RefPanelBg,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) Color(0xFF38BDF8) else RefPanelBorder
            ),
            modifier = Modifier
                .width(wDp)
                .height(hDp)
                .clickable(onClick = onFocus)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Clean slim header matching places.jpg top title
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
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = window.title,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(Color(0xB8101218))
                    ) {
                        content()
                    }
                }

                // Subtle bottom-right resize handle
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

        // Signature floating bottom window controls: [X] [<] [=====]
        Spacer(modifier = Modifier.height(5.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 6.dp)
        ) {
            Surface(
                color = RefPanelBg,
                shape = CircleShape,
                border = BorderStroke(1.dp, RefPanelBorder),
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }

            Surface(
                color = RefPanelBg,
                shape = CircleShape,
                border = BorderStroke(1.dp, RefPanelBorder),
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBackToMenu)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Menu", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }

            // White pill move/drag bar under the window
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
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (detected) accent else NexTextMuted,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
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
            Text(label, fontSize = 10.sp, fontWeight = FontWeight.Medium, color = Color.White)
        }
    }
}
