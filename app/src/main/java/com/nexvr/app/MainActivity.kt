package com.nexvr.app

import android.Manifest
import android.content.Context
import android.content.res.Configuration
import android.graphics.SurfaceTexture
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.Surface
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Games
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexvr.app.mr.camera.CameraPassthroughController
import com.nexvr.app.mr.camera.MrPassthroughGlView
import com.nexvr.app.mr.spatial.StereoscopicEyeMirrorView
import com.nexvr.app.ui.components.NexVrLogoMark
import com.nexvr.app.ui.components.NexVrWordmark
import com.nexvr.app.ui.gaming.VrPlatformEyeViewport
import com.nexvr.app.ui.mr.MixedRealityViewModel
import com.nexvr.app.ui.screens.NexVrSplashOverlay
import com.nexvr.app.ui.theme.NexBlack
import com.nexvr.app.ui.theme.NexBorder
import com.nexvr.app.ui.theme.NexCyan
import com.nexvr.app.ui.theme.NexPurple
import com.nexvr.app.ui.theme.NexSurface
import com.nexvr.app.ui.theme.NexTextMuted
import com.nexvr.app.ui.theme.NexTextPrimary
import com.nexvr.app.ui.theme.NexTextSecondary
import com.nexvr.app.ui.theme.NexVrTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

class MainActivity : ComponentActivity() {

    private val viewModel: MixedRealityViewModel by viewModels()
    private var passthroughGlView: MrPassthroughGlView? = null
    private var cameraController: CameraPassthroughController? = null
    private var pendingSurfaceTexture: SurfaceTexture? = null
    private var displayManager: DisplayManager? = null

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            val rot = currentDisplayRotation()
            cameraController?.updateDisplayRotation(rot)
            passthroughGlView?.renderer?.displayRotation = rot
            viewModel.headTracker.displayRotation = rot
        }
    }

    private fun currentDisplayRotation(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.rotation ?: Surface.ROTATION_90
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.rotation
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enterImmersiveMode()

        val initRot = currentDisplayRotation()
        viewModel.headTracker.displayRotation = initRot
        cameraController = CameraPassthroughController(
            context = this,
            handTrackingEngine = viewModel.handTrackingEngine,
            onCameraDimensions = { w, h ->
                passthroughGlView?.renderer?.updateCameraDimensions(w, h)
            },
            onTransformationInfo = { hasTransform, rotDeg ->
                passthroughGlView?.renderer?.updateTransformationInfo(hasTransform, rotDeg)
            }
        ).also {
            it.targetRotation = initRot
        }

        displayManager = (getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager)?.also {
            it.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))
        }

        setContent {
            NexVrTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val cameraStatus by cameraController!!.status.collectAsStateWithLifecycle()

                val displayMetrics = resources.displayMetrics
                val eyeWidthMm = if (displayMetrics.xdpi > 80f) {
                    ((displayMetrics.widthPixels.coerceAtLeast(displayMetrics.heightPixels)) * 0.5f / displayMetrics.xdpi) * 25.4f
                } else {
                    0f
                }

                var showSplash by remember { mutableStateOf(true) }
                var fps by remember { mutableIntStateOf(60) }
                var headParallaxX by remember { mutableFloatStateOf(0f) }
                var headParallaxY by remember { mutableFloatStateOf(0f) }
                var activePrimaryConvPx by remember { mutableFloatStateOf(0f) }

                val cameraPermLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    viewModel.onCameraPermissionResult(granted)
                }

                val installPermLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) {
                    viewModel.refreshInstallPermission()
                }

                LaunchedEffect(state.settings.keepScreenOn, state.settings.screenLight) {
                    if (state.settings.keepScreenOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                    val attrs = window.attributes
                    attrs.screenBrightness = state.settings.screenLight.coerceIn(0.35f, 1.0f)
                    window.attributes = attrs
                }

                LaunchedEffect(state.settings.headAnchorUiEnabled, state.settings.headTrackingEnabled) {
                    val headRotMat = FloatArray(16)
                    while (isActive) {
                        viewModel.headTracker.writeRotationOnlyMatrix(headRotMat)
                        passthroughGlView?.renderer?.updateHeadRotationMatrix(headRotMat)
                        val (yaw, pitch) = viewModel.headTracker.getCurrentAnglesDegrees()
                        viewModel.currentHeadYawDeg = yaw
                        viewModel.currentHeadPitchDeg = pitch
                        if (state.settings.headAnchorUiEnabled && state.settings.headTrackingEnabled) {
                            headParallaxX = (-yaw * 4.2f).coerceIn(-180f, 180f)
                            headParallaxY = (pitch * 4.2f).coerceIn(-130f, 130f)
                            val vw = viewModel.pointerDispatcher.viewportWidthPx.coerceAtLeast(1)
                            val vh = viewModel.pointerDispatcher.viewportHeightPx.coerceAtLeast(1)
                            viewModel.currentHeadShiftNormX = headParallaxX / vw.toFloat()
                            viewModel.currentHeadShiftNormY = headParallaxY / vh.toFloat()
                        } else {
                            headParallaxX = 0f
                            headParallaxY = 0f
                            viewModel.currentHeadShiftNormX = 0f
                            viewModel.currentHeadShiftNormY = 0f
                        }
                        delay(16L)
                    }
                }

                LaunchedEffect(state.settings.flashlightEnabled) {
                    cameraController?.setTorchEnabled(state.settings.flashlightEnabled)
                }

                LaunchedEffect(state.hasCameraPermission, pendingSurfaceTexture) {
                    val st = pendingSurfaceTexture
                    if (!state.hasCameraPermission) {
                        cameraController?.stopCamera()
                        viewModel.handTrackingEngine.clearHands()
                    } else if (st != null) {
                        cameraController?.startCamera(this@MainActivity, st)
                    }
                }

                BackHandler {
                    if (!viewModel.gameManager.handleSystemBack()) {
                        finish()
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(NexBlack)
                ) {
                    if (!state.hasCameraPermission) {
                        CameraOnboardingScreen(
                            vrModeEnabled = state.settings.vrModeEnabled,
                            onToggleVrMode = {
                                viewModel.updateSettings { it.setVrMode(!state.settings.vrModeEnabled) }
                            },
                            onGrantCamera = {
                                cameraPermLauncher.launch(Manifest.permission.CAMERA)
                            }
                        )
                    } else {
                        val passthroughView = remember {
                            MrPassthroughGlView(
                                context = this@MainActivity,
                                onSurfaceTextureReady = { st ->
                                    pendingSurfaceTexture = st
                                    if (viewModel.checkCameraPermission()) {
                                        cameraController?.startCamera(this@MainActivity, st)
                                    }
                                },
                                onProjectionUpdated = { info ->
                                    viewModel.updatePassthroughProjection(info)
                                },
                                onFpsSample = { measured -> fps = measured }
                            ).also {
                                it.renderer.displayRotation = currentDisplayRotation()
                                passthroughGlView = it
                            }
                        }

                        LaunchedEffect(state.settings) {
                            passthroughView.applySettings(state.settings, cinemaActive = false)
                        }

                        DisposableEffect(passthroughView) {
                            onDispose {
                                passthroughView.releaseRenderer()
                                if (passthroughGlView === passthroughView) passthroughGlView = null
                            }
                        }

                        AndroidView(factory = { passthroughView }, modifier = Modifier.fillMaxSize())

                        val onInstallApk: () -> Unit = remember {
                            {
                                if (!viewModel.updateManager.canRequestPackageInstalls()) {
                                    installPermLauncher.launch(viewModel.createUnknownSourcesPermissionIntent())
                                } else {
                                    viewModel.createInstallApkIntent()?.let { startActivity(it) }
                                }
                            }
                        }

                        if (state.settings.vrModeEnabled) {
                            var primaryEyeHostView by remember { mutableStateOf<ComposeView?>(null) }
                            Row(modifier = Modifier.fillMaxSize()) {
                                PrimaryEyeComposeHost(
                                    viewModel = viewModel,
                                    cameraStatus = cameraStatus,
                                    fps = fps,
                                    headParallaxX = headParallaxX,
                                    headParallaxY = headParallaxY,
                                    eyeWidthMm = eyeWidthMm,
                                    onConvergenceChanged = { convPx, normShift ->
                                        activePrimaryConvPx = convPx
                                        viewModel.currentConvergenceShiftNormX = normShift
                                    },
                                    onInstallUpdate = onInstallApk,
                                    onExitApp = { finish() },
                                    onHostViewReady = { primaryEyeHostView = it },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )

                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .background(Color.Black)
                                )

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                ) {
                                    primaryEyeHostView?.let { host ->
                                        AndroidView(
                                            factory = { ctx ->
                                                StereoscopicEyeMirrorView(ctx, host, -2f * activePrimaryConvPx)
                                            },
                                            update = { mirror ->
                                                mirror.sourceView = host
                                                mirror.horizontalShiftPx = -2f * activePrimaryConvPx
                                            },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        } else {
                            PrimaryEyeComposeHost(
                                viewModel = viewModel,
                                cameraStatus = cameraStatus,
                                fps = fps,
                                headParallaxX = headParallaxX,
                                headParallaxY = headParallaxY,
                                eyeWidthMm = eyeWidthMm,
                                onConvergenceChanged = { convPx, normShift ->
                                    activePrimaryConvPx = convPx
                                    viewModel.currentConvergenceShiftNormX = normShift
                                },
                                onInstallUpdate = onInstallApk,
                                onExitApp = { finish() },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        cameraStatus.errorMessage?.let { err ->
                            Surface(
                                color = NexSurface.copy(alpha = 0.92f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, NexPurple),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = err,
                                    color = NexTextPrimary,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }

                    NexVrSplashOverlay(
                        visible = showSplash,
                        vrModeEnabled = state.settings.vrModeEnabled,
                        onSplashFinished = { showSplash = false }
                    )
                }
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val rot = currentDisplayRotation()
        viewModel.headTracker.displayRotation = rot
        passthroughGlView?.renderer?.displayRotation = rot
        cameraController?.updateDisplayRotation(rot)
    }

    override fun onResume() {
        super.onResume()
        enterImmersiveMode()
        val rot = currentDisplayRotation()
        viewModel.headTracker.displayRotation = rot
        passthroughGlView?.renderer?.displayRotation = rot
        cameraController?.updateDisplayRotation(rot)
        viewModel.headTracker.start()
        viewModel.refreshPermissionsAndData()
        passthroughGlView?.onResume()
        val st = pendingSurfaceTexture
        if (viewModel.checkCameraPermission() && st != null) {
            cameraController?.startCamera(this, st)
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.headTracker.stop()
        cameraController?.stopCamera()
        passthroughGlView?.onPause()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val state = viewModel.uiState.value
        val volumeClickAllowed = state.settings.volumeButtonClickEnabled
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
            keyCode == KeyEvent.KEYCODE_BUTTON_A ||
            (keyCode == KeyEvent.KEYCODE_VOLUME_UP && volumeClickAllowed)
        ) {
            viewModel.gestureProcessor.requestExternalClick()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onDestroy() {
        super.onDestroy()
        displayManager?.unregisterDisplayListener(displayListener)
        cameraController?.shutdown()
        passthroughGlView?.releaseRenderer()
        viewModel.pointerDispatcher.attachView(null)
    }

    private fun enterImmersiveMode() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
private fun PrimaryEyeComposeHost(
    viewModel: MixedRealityViewModel,
    cameraStatus: com.nexvr.app.mr.camera.CameraStatus,
    fps: Int,
    headParallaxX: Float,
    headParallaxY: Float,
    eyeWidthMm: Float,
    onConvergenceChanged: (convPx: Float, normShiftX: Float) -> Unit,
    onInstallUpdate: () -> Unit,
    onExitApp: () -> Unit,
    onHostViewReady: (ComposeView) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val composeHost = remember {
        ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        }
    }

    DisposableEffect(composeHost) {
        onHostViewReady(composeHost)
        viewModel.pointerDispatcher.attachView(composeHost)
        onDispose { viewModel.pointerDispatcher.attachView(null) }
    }

    AndroidView(
        factory = {
            composeHost.apply {
                setContent {
                    NexVrTheme {
                        val state by viewModel.uiState.collectAsState()
                        VrPlatformEyeViewport(
                            platformState = state.platformState,
                            gameManager = viewModel.gameManager,
                            settings = state.settings,
                            persistedData = state.persistedData,
                            handSnapshot = state.handSnapshot,
                            gestureState = state.gestureState,
                            gameInput = state.gameInput,
                            cameraStatus = cameraStatus,
                            updateState = state.updateState,
                            activeSensorLabel = state.activeSensorLabel,
                            soundEffects = viewModel.soundEffects,
                            fps = fps,
                            headParallaxX = headParallaxX,
                            headParallaxY = headParallaxY,
                            eyeWidthMm = eyeWidthMm,
                            onConvergenceChanged = onConvergenceChanged,
                            onUpdateSettings = viewModel::updateSettings,
                            onSaveDevPlaceholders = viewModel::saveDeveloperPlaceholders,
                            onSaveKatanaBest = viewModel::saveKatanaBest,
                            onSaveZombieBest = viewModel::saveZombieBest,
                            onSaveFootballBest = viewModel::saveFootballBest,
                            onSaveCricketBest = viewModel::saveCricketBest,
                            onRecenterHead = { viewModel.headTracker.recenter() },
                            onCheckUpdates = viewModel::checkForUpdatesManually,
                            onDownloadUpdate = viewModel::downloadUpdate,
                            onInstallUpdate = onInstallUpdate,
                            onExitApp = onExitApp
                        )
                    }
                }
            }
        },
        modifier = modifier
    )
}

@Composable
private fun CameraOnboardingScreen(
    vrModeEnabled: Boolean,
    onToggleVrMode: () -> Unit,
    onGrantCamera: () -> Unit
) {
    if (vrModeEnabled) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(NexBlack)
        ) {
            CameraOnboardingCard(
                vrModeEnabled = vrModeEnabled,
                onToggleVrMode = onToggleVrMode,
                onGrantCamera = onGrantCamera,
                compactStereo = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(Color.Black)
            )
            CameraOnboardingCard(
                vrModeEnabled = vrModeEnabled,
                onToggleVrMode = onToggleVrMode,
                onGrantCamera = onGrantCamera,
                compactStereo = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
    } else {
        CameraOnboardingCard(
            vrModeEnabled = vrModeEnabled,
            onToggleVrMode = onToggleVrMode,
            onGrantCamera = onGrantCamera,
            compactStereo = false,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun CameraOnboardingCard(
    vrModeEnabled: Boolean,
    onToggleVrMode: () -> Unit,
    onGrantCamera: () -> Unit,
    compactStereo: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(Brush.radialGradient(listOf(Color(0xFF101938), NexBlack)))
            .padding(if (compactStereo) 12.dp else 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = NexSurface.copy(alpha = 0.94f),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, NexCyan.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(if (compactStereo) 0.94f else 0.84f)
        ) {
            Row(
                modifier = Modifier.padding(if (compactStereo) 14.dp else 24.dp),
                horizontalArrangement = Arrangement.spacedBy(if (compactStereo) 12.dp else 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(if (compactStereo) 6.dp else 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NexVrLogoMark(size = if (compactStereo) 28.dp else 42.dp)
                        NexVrWordmark(fontSizeSp = if (compactStereo) 18f else 24f)
                    }
                    Text(
                        text = "Rear-Camera Hand-Tracked VR Gaming",
                        style = if (compactStereo) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge,
                        color = NexCyan
                    )
                    Text(
                        text = "Keep your headset's front camera window open so the rear camera sees your hands cleanly. Play Fruit Katana, Zombie Defense, Football & Cricket without a Bluetooth controller.",
                        style = if (compactStereo) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                        color = NexTextSecondary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onGrantCamera,
                            colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (compactStereo) "Enable Camera" else "Enable Camera & Play VR", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onToggleVrMode,
                            border = BorderStroke(1.dp, NexPurple),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = if (vrModeEnabled) "VR Split" else "Mono Mode",
                                color = NexTextPrimary
                            )
                        }
                    }
                }

                if (!compactStereo) {
                    Column(
                        modifier = Modifier.width(240.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FeatureRow(Icons.Rounded.CameraAlt, "Rear Camera Hand Tracking", "Point, Pinch, Open Palm & Fist")
                        FeatureRow(Icons.Rounded.TouchApp, "No External Controller", "Camera hands + Gaze/Button fallback")
                        FeatureRow(Icons.Rounded.Games, "4 Built-in VR Games", "Fruit Katana, Zombies, Football & Cricket")
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        color = NexBlack.copy(alpha = 0.65f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, NexBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = NexCyan, modifier = Modifier.size(20.dp))
            Column {
                Text(title, style = MaterialTheme.typography.labelMedium, color = NexTextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = NexTextMuted)
            }
        }
    }
}
