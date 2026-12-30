package com.nexvr.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PanoramaHorizontal
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexvr.app.data.media.VideoThumbnailCache
import com.nexvr.app.data.model.StereoMode
import com.nexvr.app.data.model.VideoItem
import com.nexvr.app.data.model.VrProjectionMode
import com.nexvr.app.ui.MainUiState
import com.nexvr.app.ui.components.NexVrLogoMark
import com.nexvr.app.ui.components.NexVrWordmark
import com.nexvr.app.ui.components.SectionHeader
import com.nexvr.app.ui.components.VideoCard
import com.nexvr.app.ui.theme.NexBlack
import com.nexvr.app.ui.theme.NexBorder
import com.nexvr.app.ui.theme.NexCyan
import com.nexvr.app.ui.theme.NexMagenta
import com.nexvr.app.ui.theme.NexPurple
import com.nexvr.app.ui.theme.NexSuccess
import com.nexvr.app.ui.theme.NexSurface
import com.nexvr.app.ui.theme.NexSurfaceElevated
import com.nexvr.app.ui.theme.NexTextMuted
import com.nexvr.app.ui.theme.NexTextPrimary
import com.nexvr.app.ui.theme.NexTextSecondary
import com.nexvr.app.ui.theme.NexWarning

@Composable
fun HomeScreen(
    state: MainUiState,
    thumbnailCache: VideoThumbnailCache,
    onPlayVideo: (VideoItem, VrProjectionMode?, StereoMode?) -> Unit,
    onImportAndPlay: () -> Unit,
    onRequestMediaPermission: () -> Unit,
    onNavigateLibrary: () -> Unit,
    onNavigateVrHub: () -> Unit,
    onNavigateSettings: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NexBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Top Header Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NexVrLogoMark(size = 40.dp)
                    Column {
                        NexVrWordmark(fontSizeSp = 22f)
                        Text(
                            text = "IMMERSIVE VR PLATFORM",
                            style = MaterialTheme.typography.labelMedium,
                            color = NexTextMuted
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = NexSurfaceElevated,
                    border = BorderStroke(1.dp, NexBorder)
                ) {
                    IconButton(onClick = onNavigateSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = NexCyan
                        )
                    }
                }
            }
        }

        // Welcome to NEXVR Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, NexCyan.copy(alpha = 0.35f)),
                color = NexSurface
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF0A192F),
                                    Color(0xFF14112E),
                                    Color(0xFF1E0D36)
                                )
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(
                            color = NexBlack.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                1.dp,
                                if (state.sensorCapabilities.hasGyroscope) NexSuccess.copy(alpha = 0.5f)
                                else NexWarning.copy(alpha = 0.5f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sensors,
                                    contentDescription = null,
                                    tint = if (state.sensorCapabilities.hasGyroscope) NexSuccess else NexWarning,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (state.sensorCapabilities.hasGyroscope) {
                                        "Head Tracking Ready • ${state.settings.ipdMm.toInt()}mm IPD"
                                    } else {
                                        "Touch-Pan VR Ready (No Gyro)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NexTextPrimary
                                )
                            }
                        }

                        Text(
                            text = "Welcome to NEXVR",
                            style = MaterialTheme.typography.headlineMedium,
                            color = NexTextPrimary
                        )
                        Text(
                            text = "Experience 360° spheres, 180° domes, 3D SBS/Top-Bottom cinema, and real-time stereoscopic head tracking.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NexTextSecondary
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = onImportAndPlay,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NexCyan,
                                    contentColor = NexBlack
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Import & Play", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onNavigateVrHub,
                                border = BorderStroke(1.dp, NexPurple),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = NexTextPrimary),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ViewInAr,
                                    contentDescription = null,
                                    tint = NexPurple,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("VR Hub", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // Continue Watching Section
        if (state.continueWatching.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = "Continue Watching",
                        subtitle = "Pick up right where you paused"
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(state.continueWatching, key = { "cw_${it.uri}" }) { video ->
                            VideoCard(
                                video = video,
                                thumbnailCache = thumbnailCache,
                                onClick = { onPlayVideo(video, null, null) },
                                modifier = Modifier.width(248.dp)
                            )
                        }
                    }
                }
            }
        }

        // VR Experience Section
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = "VR Experience",
                    subtitle = "Choose your spatial projection environment",
                    actionLabel = "Calibrate",
                    onActionClick = onNavigateVrHub
                )
                val quickTarget = state.recentlyPlayed.firstOrNull() ?: state.allVideos.firstOrNull()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ExperienceTile(
                        title = "360° Sphere",
                        subtitle = "Full panoramic",
                        icon = Icons.Rounded.Public,
                        accent = NexCyan,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (quickTarget != null) {
                                onPlayVideo(quickTarget, VrProjectionMode.VR_360, null)
                            } else {
                                onImportAndPlay()
                            }
                        }
                    )
                    ExperienceTile(
                        title = "180° Dome",
                        subtitle = "Front VR180",
                        icon = Icons.Rounded.PanoramaHorizontal,
                        accent = NexPurple,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (quickTarget != null) {
                                onPlayVideo(quickTarget, VrProjectionMode.VR_180, null)
                            } else {
                                onImportAndPlay()
                            }
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ExperienceTile(
                        title = "Curved Theater",
                        subtitle = "IMAX dark hall",
                        icon = Icons.Rounded.Theaters,
                        accent = NexMagenta,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (quickTarget != null) {
                                onPlayVideo(quickTarget, VrProjectionMode.CINEMA_CURVED, null)
                            } else {
                                onImportAndPlay()
                            }
                        }
                    )
                    ExperienceTile(
                        title = "3D SBS Cinema",
                        subtitle = "Stereoscopic 3D",
                        icon = Icons.Rounded.ViewInAr,
                        accent = NexSuccess,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (quickTarget != null) {
                                onPlayVideo(
                                    quickTarget,
                                    VrProjectionMode.CINEMA_CURVED,
                                    StereoMode.SIDE_BY_SIDE
                                )
                            } else {
                                onImportAndPlay()
                            }
                        }
                    )
                }
            }
        }

        // Local Videos Section
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = "Local Videos",
                    subtitle = "${state.allVideos.size} video${if (state.allVideos.size == 1) "" else "s"} ready on device",
                    actionLabel = "Browse All",
                    onActionClick = onNavigateLibrary
                )

                if (!state.hasMediaPermission && state.allVideos.isEmpty()) {
                    Surface(
                        color = NexSurface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, NexBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Access Your Local VR & 3D Videos",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Grant media access to automatically list your device videos, or import individual files safely using the Android file picker.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onRequestMediaPermission,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NexCyan,
                                        contentColor = NexBlack
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Allow Storage", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onImportAndPlay,
                                    border = BorderStroke(1.dp, NexBorder),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FolderOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Import Video")
                                }
                            }
                        }
                    }
                } else if (state.allVideos.isEmpty()) {
                    Surface(
                        color = NexSurface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, NexBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("No local videos found yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Import a 360°, 180°, or 3D video from your storage.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Button(
                                onClick = onImportAndPlay,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NexCyan,
                                    contentColor = NexBlack
                                )
                            ) {
                                Text("Import")
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        state.allVideos.take(4).forEach { video ->
                            VideoCard(
                                video = video,
                                thumbnailCache = thumbnailCache,
                                onClick = { onPlayVideo(video, null, null) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        // Recently Played Section
        if (state.recentlyPlayed.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = "Recently Played",
                        subtitle = "Quick relaunch with saved projection"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(state.recentlyPlayed, key = { "rec_${it.uri}" }) { video ->
                            VideoCard(
                                video = video,
                                thumbnailCache = thumbnailCache,
                                onClick = { onPlayVideo(video, null, null) },
                                modifier = Modifier.width(220.dp)
                            )
                        }
                    }
                }
            }
        }

        // Settings Quick Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onNavigateSettings),
                color = NexSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, NexBorder)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NexPurple.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                tint = NexPurple
                            )
                        }
                        Column {
                            Text("Settings & Optics", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "VR Mode: ${if (state.settings.vrModeEnabled) "ON" else "OFF"} • ${state.settings.performancePreset.label} • IPD ${state.settings.ipdMm.toInt()}mm",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = "Configure",
                        style = MaterialTheme.typography.labelMedium,
                        color = NexCyan
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun ExperienceTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        color = NexSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = NexTextMuted,
                maxLines = 1
            )
        }
    }
}
