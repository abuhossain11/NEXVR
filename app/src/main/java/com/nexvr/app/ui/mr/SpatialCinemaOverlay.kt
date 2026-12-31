package com.nexvr.app.ui.mr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.data.model.StereoMode
import com.nexvr.app.data.model.VideoItem
import com.nexvr.app.data.model.VrProjectionMode
import com.nexvr.app.mr.hand.GestureState
import com.nexvr.app.mr.hand.HandTrackingSnapshot
import com.nexvr.app.mr.spatial.CinemaSessionState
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
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun CinemaEyeOverlay(
    cinema: CinemaSessionState,
    playerState: PlayerUiState,
    settings: NexVrSettings,
    videos: List<VideoItem>,
    handSnapshot: HandTrackingSnapshot,
    gestureState: GestureState,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onSelectVideo: (VideoItem) -> Unit,
    onImportLocalVideo: () -> Unit,
    onPlayOnlineUrl: (String) -> Unit,
    onSetProjection: (VrProjectionMode) -> Unit,
    onSetStereo: (StereoMode) -> Unit,
    onSetScreenSize: (Float) -> Unit,
    onSetScreenDistance: (Float) -> Unit,
    onRecenterHead: () -> Unit,
    onHideControls: () -> Unit,
    onShowControls: () -> Unit,
    onExitCinema: () -> Unit,
    horizontalShiftPx: Float = 0f,
    modifier: Modifier = Modifier
) {
    var urlInput by remember { mutableStateOf("https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4") }

    // Auto-hide controls & pointer after 6s while actively playing so screen stays spotless
    LaunchedEffect(cinema.controlsVisible, playerState.isPlaying, cinema.videoItem) {
        if (cinema.controlsVisible && playerState.isPlaying && cinema.videoItem != null) {
            delay(6_000L)
            onHideControls()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .offset { IntOffset(horizontalShiftPx.roundToInt(), 0) }
    ) {
        // Buffering indicator only when actively loading
        if (playerState.isBuffering && cinema.videoItem != null && playerState.errorMessage == null) {
            CircularProgressIndicator(
                color = NexCyan,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Viewing Mode: clean dark cinema with ZERO cursor dots or hand skeleton clutter!
        // Note: do not intercept drag events on the root Box so VrGlSurfaceView receives 360°/180° touch pans & single-tap wakes.
        if (!cinema.controlsVisible) {
            if (cinema.videoItem == null) {
                Surface(
                    color = NexSurface.copy(alpha = 0.84f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NexCyan.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clickable { onShowControls() }
                ) {
                    Text(
                        text = "Tap screen to open Cinema Controls",
                        color = NexTextPrimary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
            return@Box
        }

        // Interaction Mode (Controls visible at comfortable scale)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .scale(settings.effectiveUiScale.coerceIn(0.60f, 0.92f))
                .padding(12.dp)
        ) {
            // Top Cinema Bar
            Surface(
                color = NexSurface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, NexCyan.copy(alpha = 0.45f)),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("NEXVR CINEMA", fontWeight = FontWeight.Bold, color = NexCyan, fontSize = 12.sp)
                    Text(
                        text = cinema.videoItem?.title ?: "Theater Ready",
                        color = NexTextPrimary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(120.dp)
                    )
                    OutlinedButton(
                        onClick = onRecenterHead,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(26.dp)
                    ) {
                        Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, tint = NexCyan, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Center", fontSize = 10.sp, color = NexCyan)
                    }
                    OutlinedButton(
                        onClick = onHideControls,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(26.dp)
                    ) {
                        Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = NexPurple, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Hide UI", fontSize = 10.sp, color = NexPurple)
                    }
                    Surface(
                        color = NexError.copy(alpha = 0.25f),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onExitCinema)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, contentDescription = "Exit Cinema", tint = NexError, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }

            // Center Media Picker if no video loaded yet (or error occurred)
            if (cinema.videoItem == null || playerState.errorMessage != null) {
                Surface(
                    color = NexSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, NexBorder),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth(0.76f)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        playerState.errorMessage?.let { err ->
                            Text(err, color = NexError, fontSize = 11.sp)
                        }
                        Text("Select Local Movie or Online Video Stream", fontWeight = FontWeight.Bold, color = NexCyan, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = NexBlack,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, NexBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                BasicTextField(
                                    value = urlInput,
                                    onValueChange = { urlInput = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = NexTextPrimary, fontSize = 11.sp),
                                    cursorBrush = SolidColor(NexCyan),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                            Button(
                                onClick = { onPlayOnlineUrl(urlInput) },
                                colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text("Stream", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = onImportLocalVideo,
                                colors = ButtonDefaults.buttonColors(containerColor = NexPurple, contentColor = NexTextPrimary),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text("Local", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (videos.isNotEmpty()) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                videos.take(8).forEach { vid ->
                                    Surface(
                                        color = NexSurfaceElevated,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, NexBorder),
                                        modifier = Modifier
                                            .width(128.dp)
                                            .clickable { onSelectVideo(vid) }
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp)) {
                                            Text(vid.title, color = NexTextPrimary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${vid.projectionMode.shortLabel} • ${vid.stereoMode.shortLabel}", color = NexCyan, fontSize = 9.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Cinema Playback & Screen Tuning Bar
            Surface(
                color = NexSurface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NexBorder),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(0.92f)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    val dur = playerState.durationMs.coerceAtLeast(1L)
                    val pos = playerState.positionMs.coerceIn(0L, dur)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(formatDuration(pos), color = NexTextPrimary, fontSize = 10.sp)
                        Slider(
                            value = pos.toFloat(),
                            onValueChange = { onSeekTo(it.toLong()) },
                            valueRange = 0f..dur.toFloat(),
                            colors = SliderDefaults.colors(thumbColor = NexCyan, activeTrackColor = NexCyan),
                            modifier = Modifier.weight(1f)
                        )
                        Text(formatDuration(playerState.durationMs), color = NexTextSecondary, fontSize = 10.sp)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = { onSeekBy(-10_000L) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Replay10, contentDescription = "-10s", tint = NexTextPrimary, modifier = Modifier.size(18.dp))
                        }
                        Surface(
                            color = NexCyan,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onTogglePlayPause)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = NexBlack,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        IconButton(onClick = { onSeekBy(10_000L) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Forward10, contentDescription = "+10s", tint = NexTextPrimary, modifier = Modifier.size(18.dp))
                        }

                        VrProjectionMode.entries.forEach { m ->
                            val active = cinema.projectionMode == m
                            Surface(
                                color = if (active) NexCyan.copy(alpha = 0.24f) else NexBlack,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (active) NexCyan else NexBorder),
                                modifier = Modifier.clickable { onSetProjection(m) }
                            ) {
                                Text(m.shortLabel, color = if (active) NexCyan else NexTextSecondary, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp))
                            }
                        }

                        StereoMode.entries.forEach { s ->
                            val active = cinema.stereoMode == s
                            Surface(
                                color = if (active) NexPurple.copy(alpha = 0.24f) else NexBlack,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (active) NexPurple else NexBorder),
                                modifier = Modifier.clickable { onSetStereo(s) }
                            ) {
                                Text(s.shortLabel, color = if (active) NexPurple else NexTextSecondary, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp))
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.width(120.dp)) {
                            val isMuted = playerState.volume <= 0.02f
                            IconButton(
                                onClick = { onVolumeChange(if (isMuted) 0.85f else 0f) },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Mute/Volume",
                                    tint = if (isMuted) NexError else NexCyan,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Slider(
                                value = playerState.volume,
                                onValueChange = onVolumeChange,
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(thumbColor = NexCyan, activeTrackColor = NexCyan)
                            )
                        }

                        val isExpandedImax = settings.cinemaScreenSize >= 1.32f
                        IconButton(
                            onClick = { onSetScreenSize(if (isExpandedImax) 1.0f else 1.48f) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                if (isExpandedImax) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                contentDescription = "Fullscreen IMAX",
                                tint = NexCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = onExitCinema,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Close Cinema",
                                tint = NexError,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Size ${(settings.cinemaScreenSize * 100).toInt()}%", color = NexTextMuted, fontSize = 10.sp)
                        Slider(
                            value = settings.cinemaScreenSize,
                            onValueChange = onSetScreenSize,
                            valueRange = 0.60f..1.50f,
                            colors = SliderDefaults.colors(thumbColor = NexCyan, activeTrackColor = NexCyan),
                            modifier = Modifier.weight(1f)
                        )
                        Text("Dist ${String.format(Locale.US, "%.1fm", settings.cinemaScreenDistance)}", color = NexTextMuted, fontSize = 10.sp)
                        Slider(
                            value = settings.cinemaScreenDistance,
                            onValueChange = onSetScreenDistance,
                            valueRange = 2.0f..5.0f,
                            colors = SliderDefaults.colors(thumbColor = NexPurple, activeTrackColor = NexPurple),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Only draw hand skeleton & pointer when controls are open (NEVER over movie viewing!)
        val allowPointerInControls = !(settings.cinemaHidePointer && !cinema.controlsVisible)
        if (settings.handTrackingEnabled && cinema.controlsVisible && allowPointerInControls) {
            HandSkeletonOverlay(
                snapshot = handSnapshot,
                gesture = gestureState,
                showSkeleton = settings.showHandSkeleton,
                showPointer = settings.pointerVisible,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
