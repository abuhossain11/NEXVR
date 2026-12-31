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
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.RemoveRedEye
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexvr.app.BuildConfig
import com.nexvr.app.config.ApiConfig
import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.data.model.PerformancePreset
import com.nexvr.app.data.model.RoomEnvironment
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
    val installPackagesGranted: Boolean,
    val locationGranted: Boolean = false,
    val microphoneGranted: Boolean = false
)

private enum class SettingsTab(val label: String, val icon: ImageVector) {
    SCREEN_AND_LOOK("Screen and look", Icons.Rounded.Visibility),
    HAND_AND_CLICK("Hand and click", Icons.Rounded.PanTool),
    MOUSE_AND_CONTROLLER("Mouse and controller", Icons.Rounded.Gamepad),
    LENS("Lens", Icons.Rounded.RemoveRedEye),
    BATTERY_AND_VOICE("Battery and voice", Icons.Rounded.BatteryChargingFull),
    LANGUAGE("Language", Icons.Rounded.Language)
}

@Composable
fun SpatialSettingsPanel(
    settings: NexVrSettings,
    activeSensorLabel: String,
    permissions: PermissionSnapshot,
    onRecenter: () -> Unit,
    onRequestCameraSettings: () -> Unit,
    onRequestMediaPermissions: () -> Unit,
    onRequestInstallPermission: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onRequestMicrophonePermission: () -> Unit,
    onResetWindowPositions: () -> Unit,
    onSelectEnvironment: (RoomEnvironment) -> Unit,
    onOpenApp: (VirtualAppType) -> Unit,
    onUpdate: ((SettingsMutator) -> Unit) -> Unit,
    onReset: () -> Unit
) {
    var activeTab by remember { mutableStateOf(SettingsTab.SCREEN_AND_LOOK) }
    var showLensWizard by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Horizontal Tab Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(NexSurfaceElevated.copy(alpha = 0.72f))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SettingsTab.entries.forEach { tab ->
                val selected = activeTab == tab
                Surface(
                    color = if (selected) NexCyan.copy(alpha = 0.24f) else NexBlack.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (selected) NexCyan else NexBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { activeTab = tab }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            tab.icon,
                            contentDescription = null,
                            tint = if (selected) NexCyan else NexTextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            tab.label,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) NexCyan else NexTextPrimary
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeTab) {
                SettingsTab.SCREEN_AND_LOOK -> {
                    SettingsGroupHeader("Screen and look", NexCyan)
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

                    SettingSliderRow(
                        label = "Screen light",
                        valueText = "${(settings.screenLight * 100).toInt()}%",
                        value = settings.screenLight,
                        range = 0.35f..1.0f
                    ) { v -> onUpdate { it.setScreenLight(v) } }

                    SettingSliderRow(
                        label = "Text sharpness",
                        valueText = String.format(Locale.US, "%.2fx", settings.textSharpness),
                        value = settings.textSharpness,
                        range = 0.85f..1.25f
                    ) { v -> onUpdate { it.setTextSharpness(v) } }

                    SettingSliderRow(
                        label = "Soften the screen's pixels",
                        valueText = "${(settings.pixelSoftening * 100).toInt()}%",
                        value = settings.pixelSoftening,
                        range = 0.0f..0.75f
                    ) { v -> onUpdate { it.setPixelSoftening(v) } }

                    SettingToggleRow("Liquid glass", settings.liquidGlassEnabled) { v ->
                        onUpdate { it.setLiquidGlassEnabled(v) }
                    }
                    SettingToggleRow("Start in a scene", settings.startInScene) { v ->
                        onUpdate { it.setStartInScene(v) }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        RoomEnvironment.entries.forEach { env ->
                            val sel = settings.roomEnvironment == env
                            Surface(
                                color = if (sel) NexCyan.copy(alpha = 0.24f) else NexBlack,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (sel) NexCyan else NexBorder),
                                modifier = Modifier.clickable { onSelectEnvironment(env) }
                            ) {
                                Text(
                                    env.label,
                                    fontSize = 9.5.sp,
                                    color = if (sel) NexCyan else NexTextSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    SettingSliderRow(
                        label = "Window distance",
                        valueText = String.format(Locale.US, "%.2f m", settings.windowDistanceMeters),
                        value = settings.windowDistanceMeters,
                        range = 1.2f..3.2f
                    ) { v -> onUpdate { it.setWindowDistance(v) } }

                    SettingSliderRow(
                        label = "3D window curve",
                        valueText = "${(settings.windowCurveStrength * 100).toInt()}%",
                        value = settings.windowCurveStrength,
                        range = 0.0f..1.0f
                    ) { v -> onUpdate { it.setWindowCurveStrength(v) } }
                }

                SettingsTab.HAND_AND_CLICK -> {
                    SettingsGroupHeader("Hand and click", NexCyan)
                    SettingToggleRow("Point with hand", settings.handTrackingEnabled) { v ->
                        onUpdate { it.setHandTracking(v) }
                    }
                    SettingToggleRow("Flashlight on (better hand visibility)", settings.flashlightEnabled) { v ->
                        onUpdate { it.setFlashlightEnabled(v) }
                    }
                    SettingToggleRow("Gaze reticle visible (hands-free guide)", settings.gazeFallbackEnabled) { v ->
                        onUpdate { it.setGazeFallbackEnabled(v) }
                    }
                    if (settings.gazeFallbackEnabled) {
                        SettingToggleRow("Auto dwell click when looking (Timer)", settings.gazeAutoDwellClickEnabled) { v ->
                            onUpdate { it.setGazeAutoDwellClickEnabled(v) }
                        }
                        if (settings.gazeAutoDwellClickEnabled) {
                            SettingSliderRow(
                                label = "Gaze dwell time",
                                valueText = "${settings.gazeDwellMs} ms",
                                value = settings.gazeDwellMs.toFloat(),
                                range = 650f..2200f
                            ) { v -> onUpdate { it.setGazeDwellMs(v.toLong()) } }
                        }
                    }
                    SettingToggleRow("Click with volume button", settings.volumeButtonClickEnabled) { v ->
                        onUpdate { it.setVolumeButtonClick(v) }
                    }
                    SettingToggleRow("Open palm shows menu", settings.openPalmMenuEnabled) { v ->
                        onUpdate { it.setOpenPalmMenuEnabled(v) }
                    }
                    SettingToggleRow("Show real hand", settings.showHandSkeleton) { v ->
                        onUpdate { it.setShowHandSkeleton(v) }
                    }
                    SettingToggleRow("Pointer reticle visible", settings.pointerVisible) { v ->
                        onUpdate { it.setPointerVisible(v) }
                    }
                    SettingToggleRow("Mirror hand X", settings.mirrorHandX) { v ->
                        onUpdate { it.setMirrorHandX(v) }
                    }
                    SettingToggleRow("Two-hand pinch resize", settings.twoHandResizeEnabled) { v ->
                        onUpdate { it.setTwoHandResize(v) }
                    }
                    SettingSliderRow(
                        label = "Pinch sensitivity",
                        valueText = String.format(Locale.US, "%.2f", settings.pinchThreshold),
                        value = settings.pinchThreshold,
                        range = 0.22f..0.52f
                    ) { v -> onUpdate { it.setPinchThreshold(v) } }
                }

                SettingsTab.MOUSE_AND_CONTROLLER -> {
                    SettingsGroupHeader("Mouse and controller", NexPurple)
                    Text(
                        "Bluetooth/USB mice, DPAD remotes, and game controllers (A / DPAD Center) work automatically inside the VR cursor.",
                        fontSize = 10.sp,
                        color = NexTextSecondary
                    )
                    Text("Active IMU: $activeSensorLabel", fontSize = 10.sp, color = NexCyan)
                    SettingToggleRow("Head movement tracking", settings.headTrackingEnabled) { v ->
                        onUpdate { it.setHeadTracking(v) }
                    }
                    SettingToggleRow("Head-anchored spatial UI", settings.headAnchorUiEnabled) { v ->
                        onUpdate { it.setHeadAnchorUi(v) }
                    }
                    SettingSliderRow(
                        label = "Gyroscope sensitivity",
                        valueText = String.format(Locale.US, "%.2fx", settings.gyroSensitivity),
                        value = settings.gyroSensitivity,
                        range = 0.3f..2.5f
                    ) { v -> onUpdate { it.setGyroSensitivity(v) } }
                    SettingSliderRow(
                        label = "Pointer smoothing",
                        valueText = "${(settings.pointerSmoothing * 100).toInt()}%",
                        value = settings.pointerSmoothing,
                        range = 0.15f..0.85f
                    ) { v -> onUpdate { it.setPointerSmoothing(v) } }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onRecenter, border = BorderStroke(1.dp, NexCyan)) {
                            Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, tint = NexCyan, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Recenter View", fontSize = 10.sp, color = NexCyan)
                        }
                        OutlinedButton(onClick = onResetWindowPositions, border = BorderStroke(1.dp, NexBorder)) {
                            Text("Reset Window Layout", fontSize = 10.sp, color = NexTextSecondary)
                        }
                    }
                }

                SettingsTab.LENS -> {
                    SettingsGroupHeader("Lens & Stereo Alignment (Double-Vision Fix)", NexCyan)
                    SettingSliderRow(
                        label = "Distance between lenses (IPD)",
                        valueText = "${settings.ipdMm.toInt()} mm",
                        value = settings.ipdMm,
                        range = 55f..75f
                    ) { v -> onUpdate { it.setIpdMm(v) } }

                    SettingSliderRow(
                        label = "Horizontal Offset / Convergence",
                        valueText = String.format(Locale.US, "%+.3f", settings.uiConvergenceOffset),
                        value = settings.uiConvergenceOffset,
                        range = -0.08f..0.08f
                    ) { v -> onUpdate { it.setUiConvergence(v) } }

                    SettingSliderRow(
                        label = "Screen to lens distance",
                        valueText = "${settings.screenToLensMm.toInt()} mm",
                        value = settings.screenToLensMm,
                        range = 35f..80f
                    ) { v -> onUpdate { it.setScreenToLensMm(v) } }

                    OutlinedButton(
                        onClick = {
                            onUpdate {
                                it.setIpdMm(63f)
                                it.setUiConvergence(0.0f)
                            }
                        },
                        border = BorderStroke(1.dp, NexPurple),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Center Stereo Alignment (63mm / 0.00)", fontSize = 10.sp, color = NexPurple)
                    }

                    SettingToggleRow("Straightening edges (barrel warp)", settings.barrelDistortionEnabled) { v ->
                        onUpdate { it.setBarrelDistortion(v) }
                    }
                    if (settings.barrelDistortionEnabled) {
                        SettingSliderRow(
                            label = "Edge straightening strength",
                            valueText = String.format(Locale.US, "%.2f", settings.edgeStraightening),
                            value = settings.edgeStraightening,
                            range = 0.0f..0.32f
                        ) { v -> onUpdate { it.setEdgeStraightening(v) } }
                    }

                    OutlinedButton(
                        onClick = { showLensWizard = !showLensWizard },
                        border = BorderStroke(1.dp, NexCyan),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(if (showLensWizard) "Hide Lens Setup" else "Interactive 2-Mark Lens Setup", fontSize = 10.sp, color = NexCyan)
                    }

                    if (showLensWizard) {
                        Surface(
                            color = NexBlack,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, NexCyan.copy(alpha = 0.55f))
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "Overlap the cyan and purple targets comfortably while looking through your headset.",
                                    fontSize = 10.sp,
                                    color = NexTextSecondary
                                )
                                Canvas(modifier = Modifier.fillMaxWidth().height(40.dp)) {
                                    val cy = size.height * 0.5f
                                    val cx = size.width * 0.5f
                                    val spread = (settings.ipdMm - 63f) * 2.4f
                                    drawCircle(NexCyan, radius = 12f, center = Offset(cx - spread, cy))
                                    drawCircle(NexPurple, radius = 12f, center = Offset(cx + spread, cy))
                                    drawCircle(Color.White, radius = 3f, center = Offset(cx, cy))
                                }
                            }
                        }
                    }

                    SettingToggleRow("Rotate camera 180° (Upside-down mount)", settings.cameraFlip180) { v ->
                        onUpdate { it.setCameraFlip180(v) }
                    }

                    SettingSliderRow(
                        label = "Passthrough zoom",
                        valueText = String.format(Locale.US, "%.2fx", settings.passthroughZoom),
                        value = settings.passthroughZoom,
                        range = 0.75f..1.6f
                    ) { v -> onUpdate { it.setPassthroughZoom(v) } }

                    SettingSliderRow(
                        label = "Background dimming",
                        valueText = "${(settings.passthroughDimming * 100).toInt()}%",
                        value = settings.passthroughDimming,
                        range = 0f..0.85f
                    ) { v -> onUpdate { it.setPassthroughDimming(v) } }
                }

                SettingsTab.BATTERY_AND_VOICE -> {
                    SettingsGroupHeader("Battery and voice", NexPurple)
                    SettingToggleRow("Save battery (low-power shader pass)", settings.saveBattery) { v ->
                        onUpdate { it.setSaveBattery(v) }
                    }
                    SettingToggleRow("Camera sleep during film", settings.cameraSleepDuringFilm) { v ->
                        onUpdate { it.setCameraSleepDuringFilm(v) }
                    }
                    SettingToggleRow("Hide pointer during cinema playback", settings.cinemaHidePointer) { v ->
                        onUpdate { it.setCinemaHidePointer(v) }
                    }

                    SettingSliderRow(
                        label = "Cinema screen size",
                        valueText = "${(settings.cinemaScreenSize * 100).toInt()}%",
                        value = settings.cinemaScreenSize,
                        range = 0.60f..1.50f
                    ) { v -> onUpdate { it.setCinemaScreenSize(v) } }

                    SettingSliderRow(
                        label = "Cinema screen distance",
                        valueText = String.format(Locale.US, "%.1f m", settings.cinemaScreenDistance),
                        value = settings.cinemaScreenDistance,
                        range = 2.0f..5.0f
                    ) { v -> onUpdate { it.setCinemaScreenDistance(v) } }

                    SettingsGroupHeader("Voice & Permissions", NexCyan)
                    PermissionStatusRow("Microphone (Voice Keyboard)", permissions.microphoneGranted, if (permissions.microphoneGranted) "Ready for voice typing" else "Tap to grant") {
                        if (!permissions.microphoneGranted) onRequestMicrophonePermission()
                    }
                    PermissionStatusRow("GPS Location (Compass)", permissions.locationGranted, if (permissions.locationGranted) "Ready for GPS" else "Tap to grant") {
                        if (!permissions.locationGranted) onRequestLocationPermission()
                    }
                    PermissionStatusRow("Rear Camera", permissions.cameraGranted, if (permissions.cameraGranted) "Granted" else "Tap to enable") {
                        if (!permissions.cameraGranted) onRequestCameraSettings()
                    }
                    PermissionStatusRow("Media & Photos", permissions.mediaGranted, if (permissions.mediaGranted) "Ready" else "Tap to grant") {
                        if (!permissions.mediaGranted) onRequestMediaPermissions()
                    }
                    PermissionStatusRow("Install App Updates", permissions.installPackagesGranted, if (permissions.installPackagesGranted) "Allowed" else "Tap to allow") {
                        if (!permissions.installPackagesGranted) onRequestInstallPermission()
                    }
                }

                SettingsTab.LANGUAGE -> {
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

                    SettingsGroupHeader("Help, Updates & About", NexPurple)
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
        Text("NexVR Interactive Tutorial", style = MaterialTheme.typography.titleMedium, color = NexCyan)
        TutorialStepCard(
            "1. Look & Pinch to Click",
            "Point your index finger at any button until the reticle highlights it, then touch your thumb and index fingertip together."
        )
        TutorialStepCard(
            "2. Gaze & Volume Click Fallback",
            "No hands in view? Look directly at any control for dwell click or press the phone Volume Up button."
        )
        TutorialStepCard(
            "3. Side-by-Side Curved Windows",
            "Open two apps (like YouTube + Browser) to tile side-by-side. Use window side buttons to Zoom, Scroll, Recenter, Expand, or Close."
        )
        TutorialStepCard(
            "4. 360° Scene Picker & Cinema",
            "Open Places to pick any 360° world with 'Start in a scene', or launch Cinema to watch in a 3D theater."
        )
        Button(
            onClick = onOpenSettings,
            colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack)
        ) {
            Text("Open Settings", fontWeight = FontWeight.Bold, fontSize = 11.sp)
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
        Text("About NexVR", style = MaterialTheme.typography.titleMedium, color = NexCyan)
        Surface(
            color = NexSurfaceElevated,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, NexBorder)
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("NexVR v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})", fontWeight = FontWeight.Bold, color = NexTextPrimary, fontSize = 13.sp)
                Text("Developer: ${ApiConfig.DEVELOPER_NAME}", fontWeight = FontWeight.SemiBold, color = NexCyan, fontSize = 12.sp)
                Text("AI Development Assistance: ${ApiConfig.AI_ASSISTANCE}", fontWeight = FontWeight.Medium, color = NexTextPrimary, fontSize = 11.sp)
                Text("GitHub: ${ApiConfig.GITHUB_REPOSITORY_URL}", color = NexTextSecondary, fontSize = 10.sp)
                Text("Update API: ${ApiConfig.UPDATE_API_URL}", color = NexTextMuted, fontSize = 9.sp)
            }
        }
        Surface(
            color = NexSurfaceElevated,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, NexCyan.copy(alpha = 0.45f))
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Interaction Modes", fontWeight = FontWeight.Bold, color = NexCyan, fontSize = 11.sp)
                Text(
                    "Supports real-time 2-hand MediaPipe tracking on rear camera plus synchronized Gaze Reticle, Volume Up, DPAD & Game Controller fallback.",
                    color = NexTextSecondary,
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
