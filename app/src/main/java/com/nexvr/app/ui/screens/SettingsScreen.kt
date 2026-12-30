package com.nexvr.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexvr.app.BuildConfig
import com.nexvr.app.data.model.PerformancePreset
import com.nexvr.app.ui.MainUiState
import com.nexvr.app.ui.MainViewModel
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
import java.util.Locale

@Composable
fun SettingsScreen(
    state: MainUiState,
    viewModel: MainViewModel
) {
    val cfg = state.settings
    var showResetDialog by remember { mutableStateOf(false) }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = NexSurfaceElevated,
            title = { Text("Reset NEXVR Settings?", color = NexTextPrimary) },
            text = {
                Text(
                    "All VR display, gyroscope sensitivity, IPD, screen, audio, and performance settings will return to factory defaults.",
                    color = NexTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resetSettings()
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NexError)
                ) {
                    Text("Reset", color = NexTextPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = NexCyan)
                }
            }
        )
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
                Text("Settings", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Configure NEXVR optics, motion tracking, cinema screen, audio & performance",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexTextMuted
                )
            }
        }

        // VR Mode & Optics
        item {
            SettingsCard(title = "VR Mode & Viewing Adjustments") {
                ToggleRow(
                    title = "VR Mode (Stereoscopic Split-Screen)",
                    subtitle = "Render dual side-by-side eye viewports for VR headsets",
                    checked = cfg.vrModeEnabled,
                    onCheckedChange = viewModel::setVrModeEnabled
                )
                ToggleRow(
                    title = "Lens Barrel Distortion",
                    subtitle = "Correct pincushion warping for headset convex lenses",
                    checked = cfg.barrelDistortionEnabled,
                    onCheckedChange = viewModel::setBarrelDistortionEnabled
                )
                SliderRow(
                    title = "IPD Adjustment (Eye Spacing)",
                    valueLabel = "${cfg.ipdMm.toInt()} mm",
                    value = cfg.ipdMm,
                    range = 55f..75f,
                    onValueChange = viewModel::setIpdMm
                )
                SliderRow(
                    title = "Field of View (FOV)",
                    valueLabel = "${cfg.fovDegrees.toInt()}°",
                    value = cfg.fovDegrees,
                    range = 70f..115f,
                    onValueChange = viewModel::setFovDegrees
                )
            }
        }

        // Head Tracking & Gyroscope
        item {
            SettingsCard(title = "Gyroscope & Head Tracking") {
                ToggleRow(
                    title = "Head Movement Tracking",
                    subtitle = state.sensorCapabilities.activeSensorLabel,
                    checked = cfg.headTrackingEnabled,
                    onCheckedChange = viewModel::setHeadTrackingEnabled
                )
                SliderRow(
                    title = "Gyroscope Sensitivity",
                    valueLabel = String.format(Locale.US, "%.2fx", cfg.gyroSensitivity),
                    value = cfg.gyroSensitivity,
                    range = 0.3f..2.5f,
                    onValueChange = viewModel::setGyroSensitivity
                )
            }
        }

        // Screen Settings
        item {
            SettingsCard(title = "Screen & Cinema Settings") {
                SliderRow(
                    title = "Curved Screen Arc",
                    valueLabel = "${(cfg.screenCurveStrength * 100).toInt()}%",
                    value = cfg.screenCurveStrength,
                    range = 0f..1f,
                    onValueChange = viewModel::setScreenCurveStrength
                )
                SliderRow(
                    title = "Virtual Screen Distance",
                    valueLabel = String.format(Locale.US, "%.1f m", cfg.screenDistanceMeters),
                    value = cfg.screenDistanceMeters,
                    range = 1.6f..5.0f,
                    onValueChange = viewModel::setScreenDistanceMeters
                )
                SliderRow(
                    title = "Video Brightness Boost",
                    valueLabel = "${(cfg.brightnessBoost * 100).toInt()}%",
                    value = cfg.brightnessBoost,
                    range = 0.7f..1.5f,
                    onValueChange = viewModel::setBrightnessBoost
                )
                ToggleRow(
                    title = "VR Edge Sharpening",
                    subtitle = "Enhance detail clarity inside headset optics",
                    checked = cfg.sharpeningEnabled,
                    onCheckedChange = viewModel::setSharpeningEnabled
                )
                ToggleRow(
                    title = "Auto-Detect 360° / 180° / 3D Tags",
                    subtitle = "Infer projection & SBS/TB from filenames",
                    checked = cfg.autoDetectFormat,
                    onCheckedChange = viewModel::setAutoDetectFormat
                )
                ToggleRow(
                    title = "Keep Screen On",
                    subtitle = "Prevent display sleep during VR playback",
                    checked = cfg.keepScreenOn,
                    onCheckedChange = viewModel::setKeepScreenOn
                )
            }
        }

        // Audio Settings
        item {
            SettingsCard(title = "Audio Settings") {
                SliderRow(
                    title = "Default Player Volume",
                    valueLabel = "${(cfg.audioVolume * 100).toInt()}%",
                    value = cfg.audioVolume,
                    range = 0f..1f,
                    onValueChange = viewModel::setAudioVolume
                )
                ToggleRow(
                    title = "Cinema Audio Focus",
                    subtitle = "Prioritize media focus and automatic headphone unplug pause",
                    checked = cfg.spatialAudioHint,
                    onCheckedChange = viewModel::setSpatialAudioHint
                )
            }
        }

        // Performance Settings
        item {
            SettingsCard(title = "Performance & Battery") {
                PerformancePreset.entries.forEach { preset ->
                    val selected = cfg.performancePreset == preset
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.setPerformancePreset(preset) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { viewModel.setPerformancePreset(preset) },
                            colors = RadioButtonDefaults.colors(selectedColor = NexCyan)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) NexCyan else NexTextPrimary
                            )
                            Text(
                                text = preset.description,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        // Reset & Info
        item {
            SettingsCard(title = "Maintenance & About NEXVR") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.clearPlaybackHistory() },
                        border = BorderStroke(1.dp, NexBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Clear History", color = NexTextSecondary)
                    }
                    Button(
                        onClick = { showResetDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NexError.copy(alpha = 0.2f),
                            contentColor = NexError
                        ),
                        border = BorderStroke(1.dp, NexError.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Reset Settings", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "NEXVR v${BuildConfig.VERSION_NAME} • OpenGL ES 3.0 + Media3 ExoPlayer",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexTextMuted
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = NexSurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, NexBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = NexCyan
            )
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = NexTextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = NexTextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = NexBlack,
                checkedTrackColor = NexCyan,
                uncheckedThumbColor = NexTextSecondary,
                uncheckedTrackColor = NexSurfaceElevated
            )
        )
    }
}

@Composable
private fun SliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = NexTextPrimary)
            Text(valueLabel, style = MaterialTheme.typography.labelMedium, color = NexPurple)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = NexCyan,
                activeTrackColor = NexCyan,
                inactiveTrackColor = NexSurfaceElevated
            )
        )
    }
}
