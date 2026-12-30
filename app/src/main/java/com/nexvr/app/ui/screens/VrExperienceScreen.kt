package com.nexvr.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexvr.app.data.model.StereoMode
import com.nexvr.app.data.model.VideoItem
import com.nexvr.app.data.model.VrProjectionMode
import com.nexvr.app.ui.MainUiState
import com.nexvr.app.ui.theme.NexBlack
import com.nexvr.app.ui.theme.NexBorder
import com.nexvr.app.ui.theme.NexCyan
import com.nexvr.app.ui.theme.NexPurple
import com.nexvr.app.ui.theme.NexSuccess
import com.nexvr.app.ui.theme.NexSurface
import com.nexvr.app.ui.theme.NexSurfaceElevated
import com.nexvr.app.ui.theme.NexTextMuted
import com.nexvr.app.ui.theme.NexTextPrimary
import com.nexvr.app.ui.theme.NexTextSecondary
import com.nexvr.app.ui.theme.NexWarning
import com.nexvr.app.vr.sensor.HeadTracker
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale

@Composable
fun VrExperienceScreen(
    state: MainUiState,
    onSetVrMode: (Boolean) -> Unit,
    onSetIpd: (Float) -> Unit,
    onSetFov: (Float) -> Unit,
    onSetDistortion: (Boolean) -> Unit,
    onLaunchVideo: (VideoItem, VrProjectionMode, StereoMode) -> Unit,
    onImportAndPlay: () -> Unit
) {
    val context = LocalContext.current
    val previewTracker = remember(context) { HeadTracker(context) }
    var yawDeg by remember { mutableFloatStateOf(0f) }
    var pitchDeg by remember { mutableFloatStateOf(0f) }

    DisposableEffect(previewTracker) {
        previewTracker.start()
        onDispose { previewTracker.stop() }
    }

    LaunchedEffect(previewTracker, state.settings.gyroSensitivity, state.settings.headTrackingEnabled) {
        previewTracker.sensitivity = state.settings.gyroSensitivity
        previewTracker.headTrackingEnabled = state.settings.headTrackingEnabled
        while (isActive) {
            val (y, p) = previewTracker.getCurrentAnglesDegrees()
            yawDeg = y
            pitchDeg = p
            delay(50L)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NexBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text("VR Experience Hub", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Live sensor diagnostics, optical IPD calibration & instant VR launch",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexTextMuted
                )
            }
        }

        // Live Head-Tracking Sensor Monitor
        item {
            Surface(
                color = NexSurface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, NexCyan.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sensors,
                                contentDescription = null,
                                tint = if (state.sensorCapabilities.hasGyroscope) NexSuccess else NexWarning
                            )
                            Column {
                                Text("Head Tracking Telemetry", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    state.sensorCapabilities.activeSensorLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NexTextSecondary
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { previewTracker.recenter() },
                            border = BorderStroke(1.dp, NexCyan),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CenterFocusStrong,
                                contentDescription = null,
                                tint = NexCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Zero", color = NexCyan)
                        }
                    }

                    // Live Horizon Reticle Canvas
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .background(NexBlack, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width * 0.5f
                            val cy = size.height * 0.5f
                            val maxRadius = size.minDimension * 0.38f

                            drawCircle(
                                color = NexBorder,
                                radius = maxRadius,
                                center = Offset(cx, cy),
                                style = Stroke(width = 2f)
                            )
                            drawCircle(
                                color = NexBorder.copy(alpha = 0.5f),
                                radius = maxRadius * 0.5f,
                                center = Offset(cx, cy),
                                style = Stroke(width = 1.5f)
                            )
                            drawLine(
                                color = NexBorder,
                                start = Offset(cx - maxRadius, cy),
                                end = Offset(cx + maxRadius, cy),
                                strokeWidth = 1.5f
                            )
                            drawLine(
                                color = NexBorder,
                                start = Offset(cx, cy - maxRadius),
                                end = Offset(cx, cy + maxRadius),
                                strokeWidth = 1.5f
                            )

                            val dx = (yawDeg / 90f).coerceIn(-1f, 1f) * maxRadius
                            val dy = (pitchDeg / 60f).coerceIn(-1f, 1f) * maxRadius
                            val dot = Offset(cx + dx, cy + dy)

                            drawCircle(
                                color = NexCyan.copy(alpha = 0.28f),
                                radius = 20f,
                                center = dot
                            )
                            drawCircle(
                                color = NexCyan,
                                radius = 8f,
                                center = dot
                            )
                        }

                        Text(
                            text = String.format(
                                Locale.US,
                                "YAW %+.1f°   •   PITCH %+.1f°",
                                yawDeg,
                                pitchDeg
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = NexTextSecondary,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                        )
                    }
                }
            }
        }

        // Stereoscopic Lens & IPD Calibration Preview
        item {
            Surface(
                color = NexSurface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, NexBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Stereoscopic VR Split-Screen", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Dual-eye rendering for mobile VR headsets",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = state.settings.vrModeEnabled,
                            onCheckedChange = onSetVrMode,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = NexBlack,
                                checkedTrackColor = NexCyan
                            )
                        )
                    }

                    // Visual Dual-Lens Separation Diagram
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(74.dp)
                            .background(NexBlack, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        val ipd = state.settings.ipdMm
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cy = size.height * 0.5f
                            val halfW = size.width * 0.5f
                            val shift = ((ipd - 63f) / 12f) * (size.width * 0.045f)
                            val radius = size.height * 0.34f

                            // Center divider
                            drawLine(
                                color = NexBorder,
                                start = Offset(halfW, 8f),
                                end = Offset(halfW, size.height - 8f),
                                strokeWidth = 2f
                            )
                            // Left eye reticle
                            val leftX = halfW * 0.5f - shift
                            drawCircle(
                                color = NexCyan,
                                radius = radius,
                                center = Offset(leftX, cy),
                                style = Stroke(width = 3f)
                            )
                            drawCircle(color = NexCyan, radius = 4f, center = Offset(leftX, cy))

                            // Right eye reticle
                            val rightX = halfW * 1.5f + shift
                            drawCircle(
                                color = NexPurple,
                                radius = radius,
                                center = Offset(rightX, cy),
                                style = Stroke(width = 3f)
                            )
                            drawCircle(color = NexPurple, radius = 4f, center = Offset(rightX, cy))
                        }
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("IPD Eye Spacing", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${state.settings.ipdMm.toInt()} mm",
                                color = NexCyan,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Slider(
                            value = state.settings.ipdMm,
                            onValueChange = onSetIpd,
                            valueRange = 55f..75f,
                            colors = SliderDefaults.colors(thumbColor = NexCyan, activeTrackColor = NexCyan)
                        )
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Field of View (FOV)", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${state.settings.fovDegrees.toInt()}°",
                                color = NexPurple,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Slider(
                            value = state.settings.fovDegrees,
                            onValueChange = onSetFov,
                            valueRange = 70f..115f,
                            colors = SliderDefaults.colors(thumbColor = NexPurple, activeTrackColor = NexPurple)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Optical Barrel Distortion", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Pre-warps picture for convex VR headset lenses",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = state.settings.barrelDistortionEnabled,
                            onCheckedChange = onSetDistortion,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = NexBlack,
                                checkedTrackColor = NexPurple
                            )
                        )
                    }
                }
            }
        }

        // Quick VR Session Launcher
        item {
            val sampleVideo = state.recentlyPlayed.firstOrNull() ?: state.allVideos.firstOrNull()
            Surface(
                color = NexSurfaceElevated,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, NexBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Quick VR Theater Launch", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (sampleVideo != null) {
                            "Ready: ${sampleVideo.title}"
                        } else {
                            "Import a video to launch directly into VR"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = NexTextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (sampleVideo != null) {
                                    onLaunchVideo(sampleVideo, VrProjectionMode.VR_360, StereoMode.MONO)
                                } else {
                                    onImportAndPlay()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NexCyan,
                                contentColor = NexBlack
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Launch 360°", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                if (sampleVideo != null) {
                                    onLaunchVideo(
                                        sampleVideo,
                                        VrProjectionMode.CINEMA_CURVED,
                                        StereoMode.SIDE_BY_SIDE
                                    )
                                } else {
                                    onImportAndPlay()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NexPurple,
                                contentColor = NexTextPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Launch 3D SBS", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
