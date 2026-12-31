package com.nexvr.app.ui.mr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexvr.app.BuildConfig
import com.nexvr.app.config.ApiConfig
import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.data.model.PerformancePreset
import com.nexvr.app.i18n.AppLanguage
import com.nexvr.app.mr.spatial.VirtualAppType
import com.nexvr.app.ui.theme.NexBlack
import com.nexvr.app.ui.theme.NexBorder
import com.nexvr.app.ui.theme.NexCyan
import com.nexvr.app.ui.theme.NexError
import com.nexvr.app.ui.theme.NexPurple
import com.nexvr.app.ui.theme.NexSuccess
import com.nexvr.app.ui.theme.NexSurface
import com.nexvr.app.ui.theme.NexSurfaceElevated
import com.nexvr.app.ui.theme.NexTextMuted
import com.nexvr.app.ui.theme.NexTextPrimary
import com.nexvr.app.ui.theme.NexTextSecondary
import com.nexvr.app.ui.theme.NexWarning
import java.util.Locale

data class PermissionSnapshot(
    val cameraGranted: Boolean,
    val mediaGranted: Boolean,
    val installPackagesGranted: Boolean
)

@Composable
fun SpatialBatashSettingsPanel(
    settings: NexVrSettings,
    activeSensorLabel: String,
    permissions: PermissionSnapshot,
    onRecenter: () -> Unit,
    onRequestCameraSettings: () -> Unit,
    onRequestMediaPermissions: () -> Unit,
    onRequestInstallPermission: () -> Unit,
    onResetWindowPositions: () -> Unit,
    onOpenApp: (VirtualAppType) -> Unit,
    onUpdate: ((SettingsMutator) -> Unit) -> Unit,
    onReset: () -> Unit
) {
    var showLensWizard by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Headset vs Non-Headset Quick Mode
        SettingsGroupHeader("Headset & Viewing Mode", NexCyan)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { onUpdate { it.setVrMode(true) } },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (settings.vrModeEnabled) NexCyan else NexSurfaceElevated,
                    contentColor = if (settings.vrModeEnabled) NexBlack else NexTextPrimary
                ),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Start VR with Headset", fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { onUpdate { it.setVrMode(false) } },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (!settings.vrModeEnabled) NexPurple else NexSurfaceElevated,
                    contentColor = NexTextPrimary
                ),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Use Without Headset", fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }

        // BatashVR Display, Optics & Calibration
        SettingsGroupHeader("Optics & Calibration", NexCyan)
        SettingSliderRow(
            label = "Screen Light",
            valueText = "${(settings.screenLight * 100).toInt()}%",
            value = settings.screenLight,
            range = 0.35f..1.0f
        ) { v -> onUpdate { it.setScreenLight(v) } }

        SettingSliderRow(
            label = "Distance Between Lenses",
            valueText = "${settings.ipdMm.toInt()} mm",
            value = settings.ipdMm,
            range = 55f..75f
        ) { v -> onUpdate { it.setIpdMm(v) } }

        SettingSliderRow(
            label = "Screen to Lens Distance",
            valueText = "${settings.screenToLensMm.toInt()} mm",
            value = settings.screenToLensMm,
            range = 35f..80f
        ) { v -> onUpdate { it.setScreenToLensMm(v) } }

        SettingToggleRow("Straightening Edges (Lens Warp)", settings.barrelDistortionEnabled) { v ->
            onUpdate { it.setBarrelDistortion(v) }
        }
        if (settings.barrelDistortionEnabled) {
            SettingSliderRow(
                label = "Straightening Edges Strength",
                valueText = String.format(Locale.US, "%.2f", settings.edgeStraightening),
                value = settings.edgeStraightening,
                range = 0.0f..0.32f
            ) { v -> onUpdate { it.setEdgeStraightening(v) } }
        }

        SettingSliderRow(
            label = "Size of the Room (Window Distance)",
            valueText = String.format(Locale.US, "%.2f m", settings.windowDistanceMeters),
            value = settings.windowDistanceMeters,
            range = 1.2f..3.2f
        ) { v -> onUpdate { it.setWindowDistance(v) } }

        SettingSliderRow(
            label = "Window Scale",
            valueText = "${(settings.windowScale * 100).toInt()}%",
            value = settings.windowScale,
            range = 0.65f..1.15f
        ) { v -> onUpdate { it.setWindowScale(v) } }

        SettingSliderRow(
            label = "Interface Horizontal X",
            valueText = String.format(Locale.US, "%+.2f", settings.interfaceOffsetX),
            value = settings.interfaceOffsetX,
            range = -0.15f..0.15f
        ) { v -> onUpdate { it.setInterfaceOffsetX(v) } }

        SettingSliderRow(
            label = "Interface Vertical Y",
            valueText = String.format(Locale.US, "%+.2f", settings.interfaceOffsetY),
            value = settings.interfaceOffsetY,
            range = -0.15f..0.15f
        ) { v -> onUpdate { it.setInterfaceOffsetY(v) } }

        SettingSliderRow(
            label = "Text Sharpness",
            valueText = String.format(Locale.US, "%.2fx", settings.textSharpness),
            value = settings.textSharpness,
            range = 0.85f..1.25f
        ) { v -> onUpdate { it.setTextSharpness(v) } }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = { showLensWizard = !showLensWizard },
                border = BorderStroke(1.dp, NexCyan),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(if (showLensWizard) "Hide Lens Setup" else "Interactive Lens Setup", fontSize = 10.sp, color = NexCyan)
            }
            OutlinedButton(
                onClick = onResetWindowPositions,
                border = BorderStroke(1.dp, NexBorder),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text("Center Windows", fontSize = 10.sp, color = NexTextSecondary)
            }
        }

        if (showLensWizard) {
            Surface(
                color = NexBlack,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, NexCyan.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Align the cyan and purple markers in your VR headset until they overlap comfortably in the center.",
                        fontSize = 10.sp,
                        color = NexTextSecondary
                    )
                    Canvas(modifier = Modifier.fillMaxWidth().height(42.dp)) {
                        val cy = size.height * 0.5f
                        val cx = size.width * 0.5f
                        val spread = (settings.ipdMm - 63f) * 2.4f
                        drawCircle(NexCyan, radius = 12f, center = Offset(cx - spread, cy))
                        drawCircle(NexPurple, radius = 12f, center = Offset(cx + spread, cy))
                        drawCircle(Color.White, radius = 3f, center = Offset(cx, cy))
                    }
                    SettingSliderRow(
                        label = "Align Lens Spacing",
                        valueText = "${settings.ipdMm.toInt()} mm",
                        value = settings.ipdMm,
                        range = 55f..75f
                    ) { v -> onUpdate { it.setIpdMm(v) } }
                }
            }
        }

        // Power, Battery & Camera Sleep
        SettingsGroupHeader("Power, Cinema & Battery", NexPurple)
        SettingToggleRow("Camera Sleep During Film", settings.cameraSleepDuringFilm) { v ->
            onUpdate { it.setCameraSleepDuringFilm(v) }
        }
        SettingToggleRow("Save Battery", settings.saveBattery) { v ->
            onUpdate { it.setSaveBattery(v) }
        }
        SettingToggleRow("Hide Pointer in Cinema Mode", settings.cinemaHidePointer) { v ->
            onUpdate { it.setCinemaHidePointer(v) }
        }
        SettingSliderRow(
            label = "Cinema Screen Size",
            valueText = "${(settings.cinemaScreenSize * 100).toInt()}%",
            value = settings.cinemaScreenSize,
            range = 0.60f..1.50f
        ) { v -> onUpdate { it.setCinemaScreenSize(v) } }
        SettingSliderRow(
            label = "Cinema Distance",
            valueText = String.format(Locale.US, "%.1f m", settings.cinemaScreenDistance),
            value = settings.cinemaScreenDistance,
            range = 2.0f..5.0f
        ) { v -> onUpdate { it.setCinemaScreenDistance(v) } }

        // Language Selection
        SettingsGroupHeader("Language", NexCyan)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AppLanguage.entries.forEach { lang ->
                val selected = settings.appLanguage == lang
                Surface(
                    color = if (selected) NexCyan.copy(alpha = 0.24f) else NexBlack,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (selected) NexCyan else NexBorder),
                    modifier = Modifier.clickable { onUpdate { it.setLanguage(lang) } }
                ) {
                    Text(
                        text = lang.displayName,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) NexCyan else NexTextSecondary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Two-Hand Tracking, Gaze Fallback & Camera Calibration
        SettingsGroupHeader("Interaction, Gaze & Camera", NexPurple)
        SettingToggleRow("Hand Tracking", settings.handTrackingEnabled) { v -> onUpdate { it.setHandTracking(v) } }
        SettingToggleRow("Gaze Reticle Fallback (No Hands)", settings.gazeFallbackEnabled) { v -> onUpdate { it.setGazeFallbackEnabled(v) } }
        if (settings.gazeFallbackEnabled) {
            SettingSliderRow(
                label = "Gaze Dwell Click Time",
                valueText = "${settings.gazeDwellMs} ms",
                value = settings.gazeDwellMs.toFloat(),
                range = 650f..2200f
            ) { v -> onUpdate { it.setGazeDwellMs(v.toLong()) } }
        }
        SettingToggleRow("Show Hand Landmarks", settings.showHandSkeleton) { v -> onUpdate { it.setShowHandSkeleton(v) } }
        SettingToggleRow("Pointer Dot Visible", settings.pointerVisible) { v -> onUpdate { it.setPointerVisible(v) } }
        SettingToggleRow("Mirror Hand X Axis", settings.mirrorHandX) { v -> onUpdate { it.setMirrorHandX(v) } }
        SettingToggleRow("Two-Hand Pinch Resize", settings.twoHandResizeEnabled) { v -> onUpdate { it.setTwoHandResize(v) } }
        SettingToggleRow("Open-Palm Menu Toggle (Opt-in)", settings.openPalmMenuEnabled) { v -> onUpdate { it.setOpenPalmMenuEnabled(v) } }
        SettingSliderRow(
            label = "Pinch Sensitivity",
            valueText = String.format(Locale.US, "%.2f", settings.pinchThreshold),
            value = settings.pinchThreshold,
            range = 0.22f..0.52f
        ) { v -> onUpdate { it.setPinchThreshold(v) } }
        SettingToggleRow("Rear Camera Passthrough", settings.passthroughEnabled) { v -> onUpdate { it.setPassthroughEnabled(v) } }
        SettingSliderRow(
            label = "Camera Zoom",
            valueText = String.format(Locale.US, "%.2fx", settings.passthroughZoom),
            value = settings.passthroughZoom,
            range = 0.75f..1.6f
        ) { v -> onUpdate { it.setPassthroughZoom(v) } }
        SettingSliderRow(
            label = "Background Dimming",
            valueText = "${(settings.passthroughDimming * 100).toInt()}%",
            value = settings.passthroughDimming,
            range = 0f..0.85f
        ) { v -> onUpdate { it.setPassthroughDimming(v) } }

        // Sensors
        SettingsGroupHeader("Sensors ($activeSensorLabel)", NexCyan)
        SettingToggleRow("Head Movement Tracking", settings.headTrackingEnabled) { v -> onUpdate { it.setHeadTracking(v) } }
        SettingToggleRow("Head-Anchored UI", settings.headAnchorUiEnabled) { v -> onUpdate { it.setHeadAnchorUi(v) } }
        OutlinedButton(onClick = onRecenter, border = BorderStroke(1.dp, NexCyan)) {
            Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, tint = NexCyan, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text("Recenter View", color = NexCyan, fontSize = 11.sp)
        }

        // Permission Status
        SettingsGroupHeader("Permission Status", NexPurple)
        PermissionStatusRow(
            "Rear Camera",
            permissions.cameraGranted,
            if (permissions.cameraGranted) "Granted for passthrough & hand tracking" else "Tap to open App Permissions"
        ) {
            if (!permissions.cameraGranted) onRequestCameraSettings()
        }
        PermissionStatusRow("Media & Photos", permissions.mediaGranted, if (permissions.mediaGranted) "Ready" else "Tap to grant") {
            if (!permissions.mediaGranted) onRequestMediaPermissions()
        }
        PermissionStatusRow(
            "Install App Updates",
            permissions.installPackagesGranted,
            if (permissions.installPackagesGranted) "Allowed" else "Tap to allow APK installs"
        ) {
            if (!permissions.installPackagesGranted) onRequestInstallPermission()
        }

        // Tutorial, Updates, About & Reset
        SettingsGroupHeader("Help, Updates & About", NexCyan)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { onOpenApp(VirtualAppType.TUTORIAL) },
                border = BorderStroke(1.dp, NexCyan),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.School, contentDescription = null, tint = NexCyan, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text("Tutorial", fontSize = 10.sp, color = NexCyan)
            }
            OutlinedButton(
                onClick = { onOpenApp(VirtualAppType.UPDATES) },
                border = BorderStroke(1.dp, NexPurple),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = NexPurple, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text("Updates", fontSize = 10.sp, color = NexPurple)
            }
            OutlinedButton(
                onClick = { onOpenApp(VirtualAppType.ABOUT) },
                border = BorderStroke(1.dp, NexBorder),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = NexTextPrimary, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text("About", fontSize = 10.sp, color = NexTextPrimary)
            }
        }

        Button(
            onClick = onReset,
            colors = ButtonDefaults.buttonColors(containerColor = NexError.copy(alpha = 0.22f), contentColor = NexError),
            border = BorderStroke(1.dp, NexError)
        ) {
            Text("Reset Settings", fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
    }
}

@Composable
fun SpatialTutorialApp(onOpenSettings: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("NEXVR Interactive Tutorial", style = MaterialTheme.typography.titleMedium, color = NexCyan)
        TutorialStepCard(
            "1. Look & Pinch to Click",
            "Point your index finger at any button until the ring cursor highlights it, then touch your thumb and index fingertip together."
        )
        TutorialStepCard(
            "2. Pinch & Hold to Scroll",
            "Pinch inside any list, gallery, or web page and move your hand up or down smoothly."
        )
        TutorialStepCard(
            "3. Move & Resize Windows",
            "Pinch the white bar under a window (or its top title bar) to move it. Pinch with BOTH hands to resize and reposition."
        )
        TutorialStepCard(
            "4. Open-Palm Menu Gesture",
            "Hold all fingers open facing the rear camera for ~0.5s to toggle the Main Menu or bring back Cinema Controls."
        )
        TutorialStepCard(
            "5. Cinema Clean Screen",
            "During movie playback, NEXVR hides the pointer dot and hand skeleton so your theater screen stays spotless. Tap anywhere or hold Open Palm to show controls."
        )
        Button(
            onClick = onOpenSettings,
            colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack)
        ) {
            Text("Open Calibration & Settings", fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
    }
}

@Composable
fun SpatialAboutApp(onOpenUpdates: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("About NEXVR", style = MaterialTheme.typography.titleMedium, color = NexCyan)
        Surface(
            color = NexSurfaceElevated,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, NexBorder)
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("NEXVR v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})", fontWeight = FontWeight.Bold, color = NexTextPrimary, fontSize = 13.sp)
                Text("Independent Mixed Reality & Spatial Cinema Launcher for Android", color = NexTextSecondary, fontSize = 11.sp)
                Text("Developer: Abu Hossain Mahi", fontWeight = FontWeight.SemiBold, color = NexTextPrimary, fontSize = 11.sp)
                Text("AI Development Assistance: Antigravity, ChatGPT", color = NexTextSecondary, fontSize = 10.sp)
                Text("GitHub: ${ApiConfig.GITHUB_REPOSITORY_URL}", color = NexCyan, fontSize = 10.sp)
                Text("Update API: ${ApiConfig.UPDATE_API_URL}", color = NexTextMuted, fontSize = 9.sp)
            }
        }
        Surface(
            color = NexSurfaceElevated,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, NexPurple.copy(alpha = 0.45f))
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Reference & Attribution", fontWeight = FontWeight.Bold, color = NexPurple, fontSize = 12.sp)
                Text(
                    "Interface layout, passthrough concept, and calibration workflow inspired by Batash VR by P-Tanjim (${ApiConfig.REFERENCE_BATASH_URL}).",
                    color = NexTextSecondary,
                    fontSize = 10.sp
                )
                Text(
                    "Built independently in Kotlin with Jetpack Compose, CameraX, MediaPipe Hand Landmarker, OpenGL ES 3.0, and Media3 ExoPlayer.",
                    color = NexTextMuted,
                    fontSize = 10.sp
                )
            }
        }
        Button(
            onClick = onOpenUpdates,
            colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack)
        ) {
            Text("Check for Updates", fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
    }
}

@Composable
private fun TutorialStepCard(title: String, body: String) {
    Surface(
        color = NexSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, NexBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontWeight = FontWeight.Bold, color = NexCyan, fontSize = 11.sp)
            Text(body, color = NexTextSecondary, fontSize = 10.sp)
        }
    }
}

@Composable
private fun PermissionStatusRow(
    name: String,
    granted: Boolean,
    detail: String,
    onClick: () -> Unit
) {
    Surface(
        color = NexSurfaceElevated,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (granted) NexSuccess.copy(alpha = 0.4f) else NexWarning.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (granted) NexSuccess else NexWarning,
                modifier = Modifier.size(15.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = NexTextPrimary)
                Text(detail, fontSize = 9.sp, color = NexTextMuted)
            }
            Text(
                text = if (granted) "OK" else "Enable",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (granted) NexSuccess else NexWarning
            )
        }
    }
}

@Composable
private fun SettingsGroupHeader(title: String, color: Color) {
    Text(title, style = MaterialTheme.typography.titleMedium, color = color, fontSize = 13.sp)
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = NexTextPrimary, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = NexBlack, checkedTrackColor = NexCyan)
        )
    }
}

@Composable
private fun SettingSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = NexTextSecondary)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = NexCyan)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = NexCyan, activeTrackColor = NexCyan)
        )
    }
}
