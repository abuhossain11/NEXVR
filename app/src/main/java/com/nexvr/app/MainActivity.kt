package com.nexvr.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.SurfaceTexture
import android.hardware.display.DisplayManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.RecognizerIntent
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
import androidx.compose.material.icons.rounded.Sensors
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexvr.app.data.media.FileEntryItem
import com.nexvr.app.data.model.RoomEnvironment
import com.nexvr.app.data.model.VideoItem
import com.nexvr.app.mr.camera.CameraPassthroughController
import com.nexvr.app.mr.camera.MrPassthroughGlView
import com.nexvr.app.mr.spatial.StereoscopicEyeMirrorView
import com.nexvr.app.mr.spatial.VirtualAppType
import com.nexvr.app.ui.components.NexVrLogoMark
import com.nexvr.app.ui.components.NexVrWordmark
import com.nexvr.app.ui.mr.CinemaEyeOverlay
import com.nexvr.app.ui.mr.MixedRealityUiState
import com.nexvr.app.ui.mr.MixedRealityViewModel
import com.nexvr.app.ui.mr.PermissionSnapshot
import com.nexvr.app.ui.mr.SettingsMutator
import com.nexvr.app.ui.mr.SpatialAppActions
import com.nexvr.app.ui.mr.SpatialAppData
import com.nexvr.app.ui.mr.SpatialEyeViewport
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
import com.nexvr.app.vr.render.VrGlSurfaceView
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

class MainActivity : ComponentActivity() {

    private val viewModel: MixedRealityViewModel by viewModels()
    private var passthroughGlView: MrPassthroughGlView? = null
    private var cinemaGlView: VrGlSurfaceView? = null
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

        viewModel.onCinemaVideoSizeChanged = { w, h ->
            cinemaGlView?.renderer?.updateVideoDimensions(w, h)
        }

        setContent {
            NexVrTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val cameraStatus by cameraController!!.status.collectAsStateWithLifecycle()
                val context = LocalContext.current
                val density = LocalDensity.current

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

                val mediaPermLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    viewModel.onMediaPermissionsResult()
                }

                val installPermLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) {
                    viewModel.refreshInstallPermission()
                }

                val locationPermLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    viewModel.onLocationPermissionResult()
                }

                val micPermLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) {
                    viewModel.onMicPermissionResult()
                }

                val voiceInputLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { res ->
                    if (res.resultCode == Activity.RESULT_OK) {
                        val spoken = res.data
                            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                            ?.firstOrNull()
                        if (!spoken.isNullOrBlank()) {
                            val currentNotes = viewModel.uiState.value.persistedData.noteText
                            viewModel.saveNoteText("$currentNotes $spoken")
                            viewModel.browserSession.injectKeyboardText("$spoken ")
                        }
                    }
                }

                val importVideoLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        viewModel.importVideoUri(uri)
                    }
                }

                val screenCaptureLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                        viewModel.setRecordingStatus(
                            true,
                            "Android MediaProjection permission granted. Screen capture session active."
                        )
                    } else {
                        viewModel.setRecordingStatus(
                            false,
                            "Screen capture permission cancelled by user."
                        )
                    }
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
                            headParallaxX = (-yaw * 4.5f).coerceIn(-210f, 210f)
                            headParallaxY = (pitch * 4.5f).coerceIn(-150f, 150f)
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

                // Manage camera flashlight & sleep during Cinema playback
                LaunchedEffect(state.settings.flashlightEnabled) {
                    cameraController?.setTorchEnabled(state.settings.flashlightEnabled)
                }

                LaunchedEffect(
                    state.hasCameraPermission,
                    pendingSurfaceTexture,
                    state.workspace.cinema.active,
                    state.workspace.cinema.controlsVisible,
                    state.settings.cameraSleepDuringFilm
                ) {
                    val st = pendingSurfaceTexture
                    val shouldSleepCamera = state.workspace.cinema.active &&
                        state.settings.cameraSleepDuringFilm &&
                        !state.workspace.cinema.controlsVisible

                    if (!state.hasCameraPermission || shouldSleepCamera) {
                        cameraController?.stopCamera()
                        viewModel.handTrackingEngine.clearHands()
                    } else if (st != null && !state.workspace.cinema.active) {
                        cameraController?.startCamera(this@MainActivity, st)
                    }
                }

                val appActions = remember(context) {
                    object : SpatialAppActions {
                        override fun onPlayVideoInCinema(video: VideoItem) = viewModel.playVideoInCinema(video)
                        override fun onImportVideo() = importVideoLauncher.launch(arrayOf("video/*"))
                        override fun onRequestMediaPermissions() =
                            mediaPermLauncher.launch(viewModel.requiredMediaPermissions())
                        override fun onRequestInstallPermission() =
                            installPermLauncher.launch(viewModel.createUnknownSourcesPermissionIntent())
                        override fun onRequestLocationPermission() =
                            locationPermLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        override fun onRequestMicrophonePermission() =
                            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        override fun onLaunchVoiceInput() {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                )
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to NexVR Keyboard")
                            }
                            runCatching { voiceInputLauncher.launch(intent) }
                        }
                        override fun onLaunchAndroidApp(packageName: String) =
                            viewModel.launchInstalledApp(packageName)
                        override fun onTogglePinApp(appId: String) {
                            viewModel.togglePinApp(appId)
                        }
                        override fun onOpenWebAppUrl(title: String, url: String) =
                            viewModel.openWebAppUrl(title, url)
                        override fun onNavigateParentDirectory() = viewModel.navigateParentDirectory()
                        override fun onOpenFileEntry(entry: FileEntryItem) = viewModel.openFileEntry(entry)
                        override fun onRecenterHead() = viewModel.headTracker.recenter()
                        override fun onResetWindowPositions() = viewModel.windowManager.resetAllWindowPositions()
                        override fun onRequestAppPermissionsSettings() {
                            startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:$packageName")
                                )
                            )
                        }
                        override fun onSaveNoteText(text: String) { viewModel.saveNoteText(text) }
                        override fun onSaveScriptText(text: String) { viewModel.saveScriptText(text) }
                        override fun onSavePulseBest(score: Int) { viewModel.savePulseBest(score) }
                        override fun onSaveTargetBest(score: Int) { viewModel.saveTargetBest(score) }
                        override fun onSaveZombieBest(score: Int) { viewModel.saveZombieBest(score) }
                        override fun onSaveKatanaBest(score: Int) { viewModel.saveKatanaBest(score) }
                        override fun onSaveSpaceBest(score: Int) { viewModel.saveSpaceBest(score) }
                        override fun onSelectEnvironment(env: RoomEnvironment) { viewModel.selectEnvironment(env) }
                        override fun onOpenApp(appType: VirtualAppType) = viewModel.windowManager.openApp(appType)
                        override fun onCloseWindowByType(appType: VirtualAppType) =
                            viewModel.closeWindowByType(appType)
                        override fun onToggleRecording() {
                            if (viewModel.uiState.value.isRecording) {
                                viewModel.setRecordingStatus(false, "Recording stopped.")
                            } else {
                                val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                screenCaptureLauncher.launch(mgr.createScreenCaptureIntent())
                            }
                        }
                        override fun onCheckForUpdates() = viewModel.checkForUpdatesManually()
                        override fun onDownloadUpdate() = viewModel.downloadUpdate()
                        override fun onInstallDownloadedUpdate() {
                            if (!viewModel.updateManager.canRequestPackageInstalls()) {
                                installPermLauncher.launch(viewModel.createUnknownSourcesPermissionIntent())
                            } else {
                                viewModel.createInstallApkIntent()?.let { startActivity(it) }
                            }
                        }
                        override fun onUpdateSettings(transform: (SettingsMutator) -> Unit) =
                            viewModel.updateSettings(transform)
                        override fun onResetSettings() = viewModel.resetAllSettings()
                    }
                }

                BackHandler {
                    if (!viewModel.windowManager.handleSystemBack()) {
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
                    } else if (state.workspace.cinema.active) {
                        // Dedicated Dark Theater Cinema Mode (with clean pointer hiding!)
                        val cinemaView = remember {
                            VrGlSurfaceView(
                                context = this@MainActivity,
                                headTracker = viewModel.headTracker,
                                onSurfaceReady = { surface ->
                                    viewModel.cinemaPlayerController.attachSurface(surface)
                                },
                                onSingleTap = {
                                    viewModel.windowManager.setCinemaControlsVisible(
                                        !viewModel.uiState.value.workspace.cinema.controlsVisible
                                    )
                                },
                                onFpsSample = { fps = it }
                            ).also { cinemaGlView = it }
                        }

                        LaunchedEffect(state.settings, state.workspace.cinema) {
                            cinemaView.applySettings(state.settings)
                            cinemaView.applyModes(
                                state.workspace.cinema.projectionMode,
                                state.workspace.cinema.stereoMode
                            )
                        }

                        DisposableEffect(cinemaView) {
                            onDispose {
                                cinemaView.releaseRenderer()
                                if (cinemaGlView === cinemaView) cinemaGlView = null
                            }
                        }

                        AndroidView(factory = { cinemaView }, modifier = Modifier.fillMaxSize())

                        if (state.settings.vrModeEnabled) {
                            var cinemaEyeHostView by remember { mutableStateOf<ComposeView?>(null) }
                            val halfWidthPx = (displayMetrics.widthPixels.coerceAtLeast(displayMetrics.heightPixels) * 0.5f).coerceAtLeast(1f)
                            val cinemaConvPx = halfWidthPx * state.settings.effectiveStereoShiftNorm(eyeWidthMm)
                            Row(modifier = Modifier.fillMaxSize()) {
                                CinemaPrimaryEyeHost(
                                    viewModel = viewModel,
                                    onImportLocal = { importVideoLauncher.launch(arrayOf("video/*")) },
                                    horizontalShiftPx = cinemaConvPx,
                                    onHostViewReady = { cinemaEyeHostView = it },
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
                                    cinemaEyeHostView?.let { host ->
                                        AndroidView(
                                            factory = { ctx ->
                                                StereoscopicEyeMirrorView(ctx, host, -2f * cinemaConvPx)
                                            },
                                            update = { mirror ->
                                                mirror.sourceView = host
                                                mirror.horizontalShiftPx = -2f * cinemaConvPx
                                            },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        } else {
                            CinemaPrimaryEyeHost(
                                viewModel = viewModel,
                                onImportLocal = { importVideoLauncher.launch(arrayOf("video/*")) },
                                horizontalShiftPx = 0f,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        // Mixed Reality Rear-Camera Passthrough + Stereoscopic Spatial Launcher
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

                        if (state.settings.vrModeEnabled) {
                            var primaryEyeHostView by remember { mutableStateOf<ComposeView?>(null) }
                            Row(modifier = Modifier.fillMaxSize()) {
                                PrimaryEyeComposeHost(
                                    viewModel = viewModel,
                                    actions = appActions,
                                    onExitApp = { finish() },
                                    fps = fps,
                                    headParallaxX = headParallaxX,
                                    headParallaxY = headParallaxY,
                                    eyeWidthMm = eyeWidthMm,
                                    onConvergenceChanged = { convPx, normShift ->
                                        activePrimaryConvPx = convPx
                                        viewModel.currentConvergenceShiftNormX = normShift
                                    },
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
                                actions = appActions,
                                onExitApp = { finish() },
                                fps = fps,
                                headParallaxX = headParallaxX,
                                headParallaxY = headParallaxY,
                                eyeWidthMm = eyeWidthMm,
                                onConvergenceChanged = { convPx, normShift ->
                                    activePrimaryConvPx = convPx
                                    viewModel.currentConvergenceShiftNormX = normShift
                                },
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
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = err,
                                    color = NexTextPrimary,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp)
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
        viewModel.refreshInstallPermission()
        viewModel.browserSession.resume()
        viewModel.translateSession.resume()
        passthroughGlView?.onResume()
        cinemaGlView?.onResume()
        val st = pendingSurfaceTexture
        val cinemaSleeping = viewModel.uiState.value.workspace.cinema.active &&
            viewModel.uiState.value.settings.cameraSleepDuringFilm &&
            !viewModel.uiState.value.workspace.cinema.controlsVisible
        if (viewModel.checkCameraPermission() && st != null && !cinemaSleeping) {
            cameraController?.startCamera(this, st)
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.headTracker.stop()
        viewModel.cinemaPlayerController.pause()
        viewModel.browserSession.pause()
        viewModel.translateSession.pause()
        cameraController?.stopCamera()
        passthroughGlView?.onPause()
        cinemaGlView?.onPause()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val state = viewModel.uiState.value
        val volumeClickAllowed = state.settings.volumeButtonClickEnabled && !state.workspace.cinema.active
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
        cinemaGlView?.releaseRenderer()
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
    actions: SpatialAppActions,
    onExitApp: () -> Unit,
    fps: Int,
    headParallaxX: Float,
    headParallaxY: Float,
    eyeWidthMm: Float = 0f,
    onConvergenceChanged: (convPx: Float, normShiftX: Float) -> Unit = { _, _ -> },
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
                        SpatialEyeViewport(
                            isMirrorEye = false,
                            workspaceState = state.workspace,
                            windowManager = viewModel.windowManager,
                            handSnapshot = state.handSnapshot,
                            gestureState = state.gestureState,
                            appData = state.toAppData(),
                            browserSession = viewModel.browserSession,
                            translateSession = viewModel.translateSession,
                            videoThumbCache = viewModel.videoThumbCache,
                            galleryScanner = viewModel.galleryScanner,
                            actions = actions,
                            onExitApp = onExitApp,
                            fps = fps,
                            headParallaxX = headParallaxX,
                            headParallaxY = headParallaxY,
                            eyeWidthMm = eyeWidthMm,
                            onConvergenceChanged = onConvergenceChanged
                        )
                    }
                }
            }
        },
        modifier = modifier
    )
}

@Composable
private fun CinemaPrimaryEyeHost(
    viewModel: MixedRealityViewModel,
    onImportLocal: () -> Unit,
    horizontalShiftPx: Float = 0f,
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
                        CinemaEyeOverlay(
                            cinema = state.workspace.cinema,
                            playerState = state.cinemaPlayerState,
                            settings = state.settings,
                            videos = state.videos,
                            handSnapshot = state.handSnapshot,
                            gestureState = state.gestureState,
                            onTogglePlayPause = { viewModel.cinemaPlayerController.togglePlayPause() },
                            onSeekTo = { viewModel.cinemaPlayerController.seekTo(it) },
                            onSeekBy = { viewModel.cinemaPlayerController.seekBy(it) },
                            onVolumeChange = { vol ->
                                viewModel.cinemaPlayerController.setVolume(vol)
                                viewModel.updateSettings { it.setAudioVolume(vol) }
                            },
                            onSelectVideo = { viewModel.playVideoInCinema(it) },
                            onImportLocalVideo = onImportLocal,
                            onPlayOnlineUrl = { viewModel.playOnlineUrlInCinema(it) },
                            onSetProjection = { viewModel.windowManager.setCinemaProjection(it) },
                            onSetStereo = { viewModel.windowManager.setCinemaStereo(it) },
                            onSetScreenSize = { s -> viewModel.updateSettings { it.setCinemaScreenSize(s) } },
                            onSetScreenDistance = { d -> viewModel.updateSettings { it.setCinemaScreenDistance(d) } },
                            onRecenterHead = { viewModel.headTracker.recenter() },
                            onHideControls = { viewModel.windowManager.setCinemaControlsVisible(false) },
                            onShowControls = { viewModel.windowManager.setCinemaControlsVisible(true) },
                            onExitCinema = { viewModel.exitCinemaMode() },
                            horizontalShiftPx = horizontalShiftPx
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
            .background(
                Brush.radialGradient(listOf(Color(0xFF101938), NexBlack))
            )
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
                        text = "Camera-Based Hand-Tracking Mixed Reality",
                        style = if (compactStereo) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge,
                        color = NexCyan
                    )
                    Text(
                        text = "Place your phone inside a VR headset with the rear camera open. NEXVR renders live passthrough, tracks both hands on-device, and floats spatial windows at a comfortable viewing distance.",
                        style = if (compactStereo) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                        color = NexTextSecondary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onGrantCamera,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NexCyan,
                                contentColor = NexBlack
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (compactStereo) "Enable Camera" else "Enable Rear Camera & Enter VR", fontWeight = FontWeight.Bold)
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
                        FeatureRow(Icons.Rounded.CameraAlt, "Rear Camera Passthrough", "Live world + 8 VR spaces")
                        FeatureRow(Icons.Rounded.TouchApp, "2-Hand MediaPipe Tracking", "Point, pinch, scroll & resize")
                        FeatureRow(Icons.Rounded.Sensors, "Cinema Hall & Games", "Clean theater + GitHub auto-updates")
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

private fun MixedRealityUiState.toAppData(): SpatialAppData = SpatialAppData(
    settings = settings,
    videos = videos,
    galleryImages = galleryImages,
    installedApps = installedApps,
    currentDirectoryPath = currentDirectoryPath,
    fileEntries = fileEntries,
    hasMediaPermission = hasMediaPermission,
    permissions = PermissionSnapshot(
        cameraGranted = hasCameraPermission,
        mediaGranted = hasMediaPermission,
        installPackagesGranted = hasInstallPermission,
        locationGranted = hasLocationPermission,
        microphoneGranted = hasMicPermission
    ),
    activeSensorLabel = activeSensorLabel,
    noteText = persistedData.noteText,
    scriptText = persistedData.scriptText,
    pulseBestScore = persistedData.pulseCatchBestScore,
    targetBestScore = persistedData.targetStrikeBestScore,
    zombieBestScore = persistedData.zombieBestScore,
    katanaBestScore = persistedData.katanaBestScore,
    spaceBestScore = persistedData.spaceBestScore,
    pinnedAppIds = persistedData.pinnedAppIds,
    recentAppIds = persistedData.recentAppIds,
    isRecording = isRecording,
    recordingStatusMessage = recordingStatusMessage,
    updateState = updateState
)
