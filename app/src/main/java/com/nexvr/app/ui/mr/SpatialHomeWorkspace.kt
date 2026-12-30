package com.nexvr.app.ui.mr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Games
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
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
import com.nexvr.app.ui.theme.NexBorder
import com.nexvr.app.ui.theme.NexCyan
import com.nexvr.app.ui.theme.NexError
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

private val PanelBg = Color(0xDF151821)
private val PanelHeaderBg = Color(0xFF1D2230)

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
    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (isActive) {
            clockText = fmt.format(Date())
            delay(5_000L)
        }
    }

    val stereoSign = if (!cfg.vrModeEnabled) 0f else if (isMirrorEye) -1f else 1f
    val density = LocalDensity.current
    val convergenceShiftPx = with(density) { (cfg.uiConvergenceOffset * 260f * stereoSign).dp.toPx() }
    val effectiveScale = cfg.effectiveUiScale

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val boxWidthPx = with(density) { maxWidth.toPx() }
        val boxHeightPx = with(density) { maxHeight.toPx() }

        val userOffsetX = cfg.interfaceOffsetX * boxWidthPx
        val userOffsetY = cfg.interfaceOffsetY * boxHeightPx
        val uiShiftX = convergenceShiftPx + userOffsetX + (if (cfg.headAnchorUiEnabled) headParallaxX else 0f)
        val uiShiftY = userOffsetY + (if (cfg.headAnchorUiEnabled) headParallaxY else 0f)

        // Spatial Interface Layer scaled comfortably to sit naturally in front of user
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(uiShiftX.roundToInt(), uiShiftY.roundToInt()) }
                .scale(effectiveScale)
        ) {
            // 1. Compact Top Status Bar (NEXVR logo, clock, L/R hand badges, FPS, latency, Menu, VR Split)
            Surface(
                color = PanelBg,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, NexCyan.copy(alpha = 0.45f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp, start = 10.dp, end = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NexVrLogoMark(size = 20.dp)
                    NexVrWordmark(fontSizeSp = 12f)
                    Text(clockText, style = MaterialTheme.typography.labelMedium, color = NexTextPrimary)
                    HandStatusBadge("L", handSnapshot.leftHand != null, NexCyan)
                    HandStatusBadge("R", handSnapshot.rightHand != null, NexPurple)
                    Text(
                        text = "${fps}fps • ${handSnapshot.inferenceTimeMs}ms",
                        fontSize = 10.sp,
                        color = NexTextSecondary
                    )
                    TopControlChip(
                        icon = Icons.Rounded.Menu,
                        label = "Menu",
                        active = workspaceState.isDashboardVisible,
                        onClick = { windowManager.toggleDashboard() }
                    )
                    TopControlChip(
                        icon = Icons.Rounded.ViewInAr,
                        label = if (cfg.vrModeEnabled) "VR Split" else "Mono",
                        active = cfg.vrModeEnabled,
                        onClick = { actions.onUpdateSettings { it.setVrMode(!cfg.vrModeEnabled) } }
                    )
                }
            }

            // 2. Open Floating Virtual Windows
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

            // 3. Main Floating Menu (Welcome strip + Work / Explore / Phone categories)
            if (workspaceState.isDashboardVisible) {
                MainFloatingMenuCard(
                    onOpenApp = { app -> windowManager.openApp(app) },
                    onOpenCinema = { windowManager.enterCinemaMode() },
                    onExitApp = onExitApp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(bottom = 26.dp)
                )
            }

            // 4. Floating Bottom Application Dock
            BottomApplicationDock(
                menuOpen = workspaceState.isDashboardVisible,
                onOpenApp = { app -> windowManager.openApp(app) },
                onOpenCinema = { windowManager.enterCinemaMode() },
                onToggleMore = { windowManager.toggleDashboard() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
            )
        }

        // 5. Real-time Two-Hand Skeleton & Ring Pointer Overlay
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

private data class MenuAppTile(
    val title: String,
    val icon: ImageVector,
    val bgColor: Color,
    val onClick: () -> Unit
)

@Composable
private fun MainFloatingMenuCard(
    onOpenApp: (VirtualAppType) -> Unit,
    onOpenCinema: () -> Unit,
    onExitApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(0.70f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Compact Welcome Header strip
        Surface(
            color = PanelBg,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, NexCyan.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Visibility, contentDescription = null, tint = NexCyan, modifier = Modifier.size(18.dp))
                Column {
                    Text("Welcome to NEXVR", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NexTextPrimary)
                    Text("Point index finger, pinch thumb+index to click", fontSize = 10.sp, color = NexTextSecondary)
                }
            }
        }

        // Categorized Main Menu Panel: Work / Explore / Phone
        Surface(
            color = PanelBg,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, NexCyan.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MenuCategoryRow(
                    categoryTitle = "Work",
                    tiles = listOf(
                        MenuAppTile("Notes", Icons.Rounded.Description, Color(0xFFF59E0B)) { onOpenApp(VirtualAppType.NOTES) },
                        MenuAppTile("Calculator", Icons.Rounded.Calculate, Color(0xFFF97316)) { onOpenApp(VirtualAppType.CALCULATOR) },
                        MenuAppTile("Script", Icons.Rounded.FormatListBulleted, Color(0xFF10B981)) { onOpenApp(VirtualAppType.SCRIPT) },
                        MenuAppTile("Keyboard", Icons.Rounded.Keyboard, Color(0xFF64748B)) { onOpenApp(VirtualAppType.KEYBOARD) },
                        MenuAppTile("Clock", Icons.Rounded.Schedule, Color(0xFF334155)) { onOpenApp(VirtualAppType.CLOCK) }
                    )
                )

                MenuCategoryRow(
                    categoryTitle = "Explore",
                    tiles = listOf(
                        MenuAppTile("Photo", Icons.Rounded.PhotoLibrary, Color(0xFFEC4899)) { onOpenApp(VirtualAppType.GALLERY) },
                        MenuAppTile("Magnifier", Icons.Rounded.Search, Color(0xFF0EA5E9)) { onOpenApp(VirtualAppType.MAGNIFIER) },
                        MenuAppTile("Games", Icons.Rounded.Games, Color(0xFF22C55E)) { onOpenApp(VirtualAppType.GAMES) },
                        MenuAppTile("Room Decor", Icons.Rounded.Landscape, Color(0xFF06B6D4)) { onOpenApp(VirtualAppType.ROOM_DECOR) },
                        MenuAppTile("Marvel 3D", Icons.Rounded.AccessibilityNew, Color(0xFFE11D48)) { onOpenApp(VirtualAppType.MARVEL_HERO) },
                        MenuAppTile("Record", Icons.Rounded.Videocam, Color(0xFFEF4444)) { onOpenApp(VirtualAppType.RECORD) }
                    )
                )

                MenuCategoryRow(
                    categoryTitle = "Phone",
                    tiles = listOf(
                        MenuAppTile("Controls", Icons.Rounded.Tune, Color(0xFF3B82F6)) { onOpenApp(VirtualAppType.CONTROLS) },
                        MenuAppTile("Settings", Icons.Rounded.Settings, Color(0xFF6B7280)) { onOpenApp(VirtualAppType.SETTINGS) },
                        MenuAppTile("Files", Icons.Rounded.Description, Color(0xFF8B5CF6)) { onOpenApp(VirtualAppType.FILE_MANAGER) },
                        MenuAppTile("Media", Icons.Rounded.Movie, Color(0xFF6366F1)) { onOpenApp(VirtualAppType.MEDIA_PLAYER) },
                        MenuAppTile("Exit", Icons.AutoMirrored.Rounded.ExitToApp, Color(0xFF475569), onExitApp)
                    )
                )
            }
        }
    }
}

@Composable
private fun MenuCategoryRow(
    categoryTitle: String,
    tiles: List<MenuAppTile>
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = categoryTitle,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = NexTextSecondary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            tiles.forEach { tile ->
                ColorfulAppIconTile(
                    title = tile.title,
                    icon = tile.icon,
                    bgColor = tile.bgColor,
                    onClick = tile.onClick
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
        color = PanelBg,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, NexCyan.copy(alpha = 0.42f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 7.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ColorfulAppIconTile("YouTube", Icons.Rounded.PlayArrow, Color(0xFFEF4444)) {
                onOpenApp(VirtualAppType.YOUTUBE)
            }
            ColorfulAppIconTile("Browser", Icons.Rounded.Language, Color(0xFF3B82F6)) {
                onOpenApp(VirtualAppType.BROWSER)
            }
            ColorfulAppIconTile("Cinema", Icons.Rounded.Movie, Color(0xFF8B5CF6), onOpenCinema)
            ColorfulAppIconTile("Copy", Icons.Rounded.ContentCopy, Color(0xFFF97316)) {
                onOpenApp(VirtualAppType.CLIPBOARD)
            }
            ColorfulAppIconTile("Translate", Icons.Rounded.Translate, Color(0xFFEC4899)) {
                onOpenApp(VirtualAppType.TRANSLATE)
            }
            ColorfulAppIconTile("Apps", Icons.Rounded.Apps, Color(0xFF22C55E)) {
                onOpenApp(VirtualAppType.APPLICATIONS)
            }
            ColorfulAppIconTile(
                title = "More",
                icon = Icons.Rounded.MoreHoriz,
                bgColor = if (menuOpen) NexCyan else Color(0xFF475569),
                onClick = onToggleMore
            )
        }
    }
}

@Composable
private fun ColorfulAppIconTile(
    title: String,
    icon: ImageVector,
    bgColor: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .width(50.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
    ) {
        Surface(
            color = bgColor,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Text(
            text = title,
            fontSize = 10.sp,
            color = NexTextPrimary,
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
    onTouchDrag: (Float, Float) -> Unit,
    onTouchResize: (Float, Float) -> Unit,
    content: @Composable () -> Unit
) {
    val xPx = (window.x * parentWidthPx).roundToInt()
    val yPx = (window.y * parentHeightPx).roundToInt()
    val wDp = with(LocalDensity.current) { (window.width * parentWidthPx).toDp() }
    val hDp = with(LocalDensity.current) { (window.height * parentHeightPx).toDp() }
    val safeScale = uiScale.coerceAtLeast(0.4f)

    Surface(
        color = PanelBg,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) NexCyan else NexBorder
        ),
        modifier = Modifier
            .offset { IntOffset(xPx, yPx) }
            .width(wDp)
            .height(hDp)
            .clickable(onClick = onFocus)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .background(PanelHeaderBg)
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
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.DragIndicator, contentDescription = null, tint = NexCyan, modifier = Modifier.size(15.dp))
                        Text(window.title, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = NexTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Surface(
                        color = NexError.copy(alpha = 0.25f),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onClose)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = NexError, modifier = Modifier.size(13.dp))
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(NexBlack.copy(alpha = 0.72f))
                ) {
                    content()
                }
            }

            Surface(
                color = NexPurple.copy(alpha = 0.35f),
                shape = RoundedCornerShape(topStart = 8.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(20.dp)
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
                    Icon(Icons.Rounded.OpenInFull, contentDescription = "Resize", tint = NexTextPrimary, modifier = Modifier.size(11.dp))
                }
            }
        }
    }
}

@Composable
private fun HandStatusBadge(label: String, detected: Boolean, accent: Color) {
    Surface(
        color = if (detected) accent.copy(alpha = 0.22f) else NexBlack,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, if (detected) accent else NexBorder)
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (detected) accent else NexTextMuted,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun TopControlChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (active) NexCyan.copy(alpha = 0.22f) else NexBlack.copy(alpha = 0.7f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (active) NexCyan else NexBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = if (active) NexCyan else NexTextSecondary, modifier = Modifier.size(13.dp))
            Text(label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = if (active) NexCyan else NexTextPrimary)
        }
    }
}
