package com.nexvr.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.data.model.StereoMode
import com.nexvr.app.data.model.VrProjectionMode
import com.nexvr.app.player.PlayerUiState
import com.nexvr.app.ui.components.formatDuration
import com.nexvr.app.ui.theme.NexBlack
import com.nexvr.app.ui.theme.NexBorder
import com.nexvr.app.ui.theme.NexCyan
import com.nexvr.app.ui.theme.NexError
import com.nexvr.app.ui.theme.NexPurple
import com.nexvr.app.ui.theme.NexSurface
import com.nexvr.app.ui.theme.NexSurfaceElevated
import com.nexvr.app.ui.theme.NexTextMuted
import com.nexvr.app.ui.theme.NexTextPrimary
import com.nexvr.app.ui.theme.NexTextSecondary
import com.nexvr.app.vr.render.VrGlSurfaceView
import com.nexvr.app.vr.sensor.SensorCapabilities
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun VrPlayerScreen(
    videoTitle: String,
    glSurfaceView: VrGlSurfaceView,
    playerState: PlayerUiState,
    settings: NexVrSettings,
    projectionMode: VrProjectionMode,
    stereoMode: StereoMode,
    hudVisible: Boolean,
    measuredFps: Int,
    sensorCapabilities: SensorCapabilities,
    onToggleHud: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onProjectionChange: (VrProjectionMode) -> Unit,
    onStereoChange: (StereoMode) -> Unit,
    onToggleVrMode: () -> Unit,
    onIpdChange: (Float) -> Unit,
    onGyroSensitivityChange: (Float) -> Unit,
    onRecenter: () -> Unit,
    onExitPlayer: () -> Unit
) {
    var showQuickSettings by remember { mutableStateOf(false) }

    // Auto-hide HUD while playing unless quick settings panel is open
    LaunchedEffect(hudVisible, playerState.isPlaying, showQuickSettings) {
        if (hudVisible && playerState.isPlaying && !showQuickSettings) {
            delay(4_500L)
            onToggleHud()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NexBlack)
    ) {
        // OpenGL ES 3.0 VR Surface
        AndroidView(
            factory = { glSurfaceView },
            modifier = Modifier.fillMaxSize()
        )

        // Subtle center divider line in VR split-screen mode
        if (settings.vrModeEnabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(NexCyan.copy(alpha = 0.25f))
            )
        }

        // Buffering spinner
        if (playerState.isBuffering && playerState.errorMessage == null) {
            CircularProgressIndicator(
                color = NexCyan,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Unsupported format / playback error overlay
        if (playerState.errorMessage != null) {
            Surface(
                color = NexSurface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, NexError.copy(alpha = 0.7f)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = NexError,
                        modifier = Modifier.size(36.dp)
                    )
                    Text("Playback Notice", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = playerState.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = NexTextSecondary
                    )
                    Button(
                        onClick = onExitPlayer,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NexCyan,
                            contentColor = NexBlack
                        )
                    ) {
                        Text("Return to Library", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Interactive Player HUD
        AnimatedVisibility(
            visible = hudVisible && playerState.errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(NexBlack.copy(alpha = 0.84f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(onClick = onExitPlayer) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = NexTextPrimary
                            )
                        }
                        Column {
                            Text(
                                text = videoTitle,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${projectionMode.shortLabel} • ${stereoMode.shortLabel} • ${if (settings.vrModeEnabled) "VR Split" else "Mono"} • $measuredFps FPS",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexCyan
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HudPillButton(
                            label = "Recenter",
                            icon = Icons.Rounded.CenterFocusStrong,
                            accent = NexCyan,
                            onClick = onRecenter
                        )
                        HudPillButton(
                            label = if (settings.vrModeEnabled) "Exit VR" else "VR Split",
                            icon = Icons.Rounded.ViewInAr,
                            accent = if (settings.vrModeEnabled) NexPurple else NexCyan,
                            onClick = onToggleVrMode
                        )
                        IconButton(onClick = { showQuickSettings = !showQuickSettings }) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Quick VR Tuning",
                                tint = if (showQuickSettings) NexCyan else NexTextPrimary
                            )
                        }
                    }
                }

                // Quick VR & Projection Drawer
                if (showQuickSettings) {
                    Surface(
                        color = NexSurface.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, NexBorder),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 16.dp)
                            .width(310.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Projection Mode", style = MaterialTheme.typography.labelMedium, color = NexCyan)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                VrProjectionMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = projectionMode == mode,
                                        onClick = { onProjectionChange(mode) },
                                        label = { Text(mode.shortLabel) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = NexCyan.copy(alpha = 0.22f),
                                            selectedLabelColor = NexCyan
                                        )
                                    )
                                }
                            }

                            Text("3D Stereo Layout", style = MaterialTheme.typography.labelMedium, color = NexPurple)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StereoMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = stereoMode == mode,
                                        onClick = { onStereoChange(mode) },
                                        label = { Text(mode.shortLabel) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = NexPurple.copy(alpha = 0.22f),
                                            selectedLabelColor = NexPurple
                                        )
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("IPD", style = MaterialTheme.typography.bodySmall, color = NexTextSecondary)
                                Text("${settings.ipdMm.toInt()} mm", style = MaterialTheme.typography.bodySmall, color = NexCyan)
                            }
                            Slider(
                                value = settings.ipdMm,
                                onValueChange = onIpdChange,
                                valueRange = 55f..75f,
                                colors = SliderDefaults.colors(thumbColor = NexCyan, activeTrackColor = NexCyan)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Gyro Sensitivity", style = MaterialTheme.typography.bodySmall, color = NexTextSecondary)
                                Text(
                                    String.format(Locale.US, "%.1fx", settings.gyroSensitivity),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NexPurple
                                )
                            }
                            Slider(
                                value = settings.gyroSensitivity,
                                onValueChange = onGyroSensitivityChange,
                                valueRange = 0.3f..2.5f,
                                colors = SliderDefaults.colors(thumbColor = NexPurple, activeTrackColor = NexPurple)
                            )

                            Text(
                                text = sensorCapabilities.activeSensorLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = NexTextMuted
                            )
                        }
                    }
                }

                // Bottom Playback Control Bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, NexBlack.copy(alpha = 0.88f))
                            )
                        )
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val duration = playerState.durationMs.coerceAtLeast(1L)
                    val position = playerState.positionMs.coerceIn(0L, duration)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = formatDuration(position),
                            style = MaterialTheme.typography.labelMedium,
                            color = NexTextPrimary
                        )
                        Slider(
                            value = position.toFloat(),
                            onValueChange = { onSeekTo(it.toLong()) },
                            valueRange = 0f..duration.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = NexCyan,
                                activeTrackColor = NexCyan,
                                inactiveTrackColor = NexSurfaceElevated
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatDuration(playerState.durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = NexTextSecondary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Quick projection & stereo cycle chips
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState())
                        ) {
                            VrProjectionMode.entries.forEach { mode ->
                                val active = projectionMode == mode
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onProjectionChange(mode) },
                                    color = if (active) NexCyan.copy(alpha = 0.22f) else NexSurface.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, if (active) NexCyan else NexBorder),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = mode.shortLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (active) NexCyan else NexTextSecondary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            val nextStereo = when (stereoMode) {
                                StereoMode.MONO -> StereoMode.SIDE_BY_SIDE
                                StereoMode.SIDE_BY_SIDE -> StereoMode.TOP_BOTTOM
                                StereoMode.TOP_BOTTOM -> StereoMode.MONO
                            }
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onStereoChange(nextStereo) },
                                color = if (stereoMode != StereoMode.MONO) NexPurple.copy(alpha = 0.24f) else NexSurface.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, if (stereoMode != StereoMode.MONO) NexPurple else NexBorder),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = stereoMode.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (stereoMode != StereoMode.MONO) NexPurple else NexTextSecondary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Transport controls
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(onClick = { onSeekBy(-10_000L) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay10,
                                    contentDescription = "Rewind 10s",
                                    tint = NexTextPrimary
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = NexCyan,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onTogglePlayPause)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                                        tint = NexBlack,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            IconButton(onClick = { onSeekBy(10_000L) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Forward10,
                                    contentDescription = "Forward 10s",
                                    tint = NexTextPrimary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Volume slider
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.width(120.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Volume",
                                tint = NexCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Slider(
                                value = playerState.volume,
                                onValueChange = onVolumeChange,
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = NexCyan,
                                    activeTrackColor = NexCyan,
                                    inactiveTrackColor = NexSurfaceElevated
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudPillButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        color = NexSurface.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = NexTextPrimary
            )
        }
    }
}
