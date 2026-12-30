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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.nexvr.app.ui.theme.NexMagenta
import com.nexvr.app.ui.theme.NexPurple
import com.nexvr.app.ui.theme.NexSuccess
import com.nexvr.app.ui.theme.NexSurface
import com.nexvr.app.ui.theme.NexSurfaceElevated
import com.nexvr.app.ui.theme.NexTextMuted
import com.nexvr.app.ui.theme.NexTextPrimary
import com.nexvr.app.ui.theme.NexTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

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
    videoThumbCache: VideoThumbnailCache,
    galleryScanner: MediaGalleryScanner,
    actions: SpatialAppActions,
    cameraResolutionLabel: String,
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

    // Apply stereo convergence shift for VR depth separation + subtle head-anchor parallax
    val stereoSign = if (!cfg.vrModeEnabled) 0f else if (isMirrorEye) -1f else 1f
    val convergenceShiftPx = with(LocalDensity.current) {
        (cfg.uiConvergenceOffset * 280f * stereoSign).dp.toPx()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .scale(cfg.uiScale)
    ) {
        val boxWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
        val boxHeightPx = with(LocalDensity.current) { maxHeight.toPx() }

        val uiShiftX = convergenceShiftPx + (if (cfg.headAnchorUiEnabled) headParallaxX else 0f)
        val uiShiftY = if (cfg.headAnchorUiEnabled) headParallaxY else 0f

        // Spatial layer shifted by convergence & head tracking
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(uiShiftX.roundToInt(), uiShiftY.roundToInt()) }
        ) {
            // Top Floating Spatial Status Bar
            Surface(
                color = NexSurface.copy(alpha = 0.84f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NexCyan.copy(alpha = 0.35f)),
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
                    NexVrLogoMark(size = 22.dp)
                    NexVrWordmark(fontSizeSp = 13f)
                    Text(
                        text = clockText,
                        style = MaterialTheme.typography.labelMedium,
                        color = NexTextPrimary
                    )

                    // Hand tracking status pills
                    HandStatusBadge("L", handSnapshot.leftHand != null, NexCyan)
                    HandStatusBadge("R", handSnapshot.rightHand != null, NexPurple)

                    Text(
                        text = "${fps}fps • ${handSnapshot.inferenceTimeMs}ms",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexTextSecondary
                    )

                    QuickTopChip(
                        icon = Icons.Rounded.Menu,
                        label = "Menu",
                        active = workspaceState.isDashboardVisible,
                        onClick = { windowManager.toggleDashboard() }
                    )
                    QuickTopChip(
                        icon = Icons.Rounded.ViewInAr,
                        label = if (cfg.vrModeEnabled) "VR Split" else "Mono",
                        active = cfg.vrModeEnabled,
                        onClick = { actions.onUpdateSettings { it.setVrMode(!cfg.vrModeEnabled) } }
                    )
                    QuickTopChip(
                        icon = Icons.Rounded.Visibility,
                        label = if (cfg.passthroughEnabled) "Cam ON" else "Cam OFF",
                        active = cfg.passthroughEnabled,
                        onClick = { actions.onUpdateSettings { it.setPassthroughEnabled(!cfg.passthroughEnabled) } }
                    )
                    QuickTopChip(
                        icon = Icons.Rounded.CenterFocusStrong,
                        label = "Center",
                        active = false,
                        onClick = { actions.onRecenterHead() }
                    )
                }
            }

            // Floating Spatial Windows sorted by zOrder
            workspaceState.windows
                .sortedBy { it.zOrder }
                .forEach { win ->
                    SpatialWindowFrame(
                        window = win,
                        isActive = win.id == workspaceState.activeWindowId,
                        parentWidthPx = boxWidthPx,
                        parentHeightPx = boxHeightPx,
                        onFocus = { windowManager.focusWindow(win.id) },
                        onClose = { windowManager.closeWindow(win.id) },
                        onTouchDrag = { dx, dy -> windowManager.moveWindowBy(win.id, dx, dy) },
                        onTouchResize = { dw, dh -> windowManager.resizeWindowBy(win.id, dw, dh) }
                    ) {
                        SpatialWindowContent(
                            appType = win.appType,
                            isMirrorEye = isMirrorEye,
                            data = appData,
                            browserSession = browserSession,
                            youtubeSession = youtubeSession,
                            videoThumbCache = videoThumbCache,
                            galleryScanner = galleryScanner,
                            actions = actions
                        )
                    }
                }

            // Floating NEXVR Home Dashboard & Application Launcher
            if (workspaceState.isDashboardVisible) {
                SpatialDashboardPanel(
                    clockText = clockText,
                    cameraResolutionLabel = cameraResolutionLabel,
                    handSnapshot = handSnapshot,
                    openWindows = workspaceState.windows,
                    onOpenApp = { app ->
                        windowManager.openApp(app)
                        windowManager.setDashboardVisible(false)
                    },
                    onFocusWindow = { id ->
                        windowManager.focusWindow(id)
                        windowManager.setDashboardVisible(false)
                    },
                    onHideDashboard = { windowManager.setDashboardVisible(false) },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = 34.dp, bottom = 8.dp)
                )
            }
        }

        // Real-time 2-hand skeleton & virtual cursor rendered cleanly in each eye
        if (cfg.handTrackingEnabled) {
            HandSkeletonOverlay(
                snapshot = handSnapshot,
                gesture = gestureState,
                showSkeleton = cfg.showHandSkeleton,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun SpatialWindowFrame(
    window: SpatialWindow,
    isActive: Boolean,
    parentWidthPx: Float,
    parentHeightPx: Float,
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

    Surface(
        color = NexSurface.copy(alpha = 0.92f),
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
                // Drag Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF0E1B36), Color(0xFF1A1238))
                            )
                        )
                        .pointerInput(window.id, parentWidthPx, parentHeightPx) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                if (parentWidthPx > 0f && parentHeightPx > 0f) {
                                    onTouchDrag(
                                        dragAmount.x / parentWidthPx,
                                        dragAmount.y / parentHeightPx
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
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragIndicator,
                            contentDescription = "Drag Window",
                            tint = NexCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = window.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = NexTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        color = NexError.copy(alpha = 0.22f),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onClose)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close Window",
                                tint = NexError,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                // App Viewport
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(NexBlack.copy(alpha = 0.72f))
                ) {
                    content()
                }
            }

            // Bottom-Right Resize Corner Grip
            Surface(
                color = NexPurple.copy(alpha = 0.35f),
                shape = RoundedCornerShape(topStart = 8.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(22.dp)
                    .pointerInput(window.id, parentWidthPx, parentHeightPx) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            if (parentWidthPx > 0f && parentHeightPx > 0f) {
                                onTouchResize(
                                    dragAmount.x / parentWidthPx,
                                    dragAmount.y / parentHeightPx
                                )
                            }
                        }
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "Resize",
                        tint = NexTextPrimary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SpatialDashboardPanel(
    clockText: String,
    cameraResolutionLabel: String,
    handSnapshot: HandTrackingSnapshot,
    openWindows: List<SpatialWindow>,
    onOpenApp: (VirtualAppType) -> Unit,
    onFocusWindow: (String) -> Unit,
    onHideDashboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = NexSurface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.2.dp, NexCyan.copy(alpha = 0.5f)),
        modifier = modifier
            .fillMaxWidth(0.84f)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "NEXVR SPATIAL HOME • $clockText",
                        style = MaterialTheme.typography.titleMedium,
                        color = NexCyan
                    )
                    Text(
                        text = "${cameraResolutionLabel.ifBlank { "Rear Camera" }} • ${handSnapshot.activeDelegate}",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexTextSecondary
                    )
                }
                if (openWindows.isNotEmpty()) {
                    Surface(
                        color = NexSurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, NexBorder),
                        modifier = Modifier.clickable(onClick = onHideDashboard)
                    ) {
                        Text(
                            "Hide",
                            color = NexTextPrimary,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Virtual App Launcher Grid
            val apps = listOf(
                Triple(VirtualAppType.YOUTUBE, Icons.Rounded.SmartDisplay, NexError),
                Triple(VirtualAppType.BROWSER, Icons.Rounded.Language, NexCyan),
                Triple(VirtualAppType.MEDIA_PLAYER, Icons.Rounded.PlayCircle, NexPurple),
                Triple(VirtualAppType.GALLERY, Icons.Rounded.PhotoLibrary, NexSuccess),
                Triple(VirtualAppType.FILE_MANAGER, Icons.Rounded.Folder, Color(0xFFF59E0B)),
                Triple(VirtualAppType.APPLICATIONS, Icons.Rounded.Apps, NexMagenta),
                Triple(VirtualAppType.SETTINGS, Icons.Rounded.Settings, NexCyan)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                apps.forEach { (appType, icon, accent) ->
                    Surface(
                        color = NexSurfaceElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .width(84.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenApp(appType) }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = appType.title,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = appType.title.substringBefore(" &"),
                                style = MaterialTheme.typography.labelMedium,
                                color = NexTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Open Windows Dock
            if (openWindows.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Open:", style = MaterialTheme.typography.bodySmall, color = NexTextMuted)
                    openWindows.forEach { win ->
                        Surface(
                            color = NexBlack,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, NexPurple.copy(alpha = 0.6f)),
                            modifier = Modifier.clickable { onFocusWindow(win.id) }
                        ) {
                            Text(
                                text = win.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = NexTextPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = "Point index finger to aim • Pinch thumb+index to click, scroll, or drag bar • Open palm to toggle menu • Two-hand pinch to resize",
                style = MaterialTheme.typography.bodySmall,
                color = NexTextMuted
            )
        }
    }
}

@Composable
private fun HandStatusBadge(label: String, detected: Boolean, accent: Color) {
    Surface(
        color = if (detected) accent.copy(alpha = 0.2f) else NexBlack,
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
private fun QuickTopChip(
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
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) NexCyan else NexTextSecondary,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (active) NexCyan else NexTextPrimary
            )
        }
    }
}
