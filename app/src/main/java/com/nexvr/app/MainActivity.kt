package com.nexvr.app

import android.Manifest
import android.graphics.SurfaceTexture
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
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
import com.nexvr.app.data.model.VideoItem
import com.nexvr.app.mr.camera.CameraPassthroughController
import com.nexvr.app.mr.camera.MrPassthroughGlView
import com.nexvr.app.ui.components.NexVrLogoMark
import com.nexvr.app.ui.components.NexVrWordmark
import com.nexvr.app.ui.mr.MixedRealityUiState
import com.nexvr.app.ui.mr.MixedRealityViewModel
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: MixedRealityViewModel by viewModels()
    private var glSurfaceView: MrPassthroughGlView? = null
    private var cameraController: CameraPassthroughController? = null
    private var pendingSurfaceTexture: SurfaceTexture? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enterImmersiveMode()

        cameraController = CameraPassthroughController(
            context = this,
            handTrackingEngine = viewModel.handTrackingEngine,
            onCameraDimensions = { w, h ->
                glSurfaceView?.renderer?.updateCameraDimensions(w, h)
            }
        )

        setContent {
            NexVrTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val cameraStatus by cameraController!!.status.collectAsStateWithLifecycle()
                val context = LocalContext.current

                var showSplash by remember { mutableStateOf(true) }
                var fps by remember { mutableIntStateOf(60) }
                var headParallaxX by remember { mutableFloatStateOf(0f) }
                var headParallaxY by remember { mutableFloatStateOf(0f) }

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

                val importVideoLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        viewModel.importVideoUri(context, uri)
                    }
                }

                // Keep screen awake during VR / MR sessions
                LaunchedEffect(state.settings.keepScreenOn) {
                    if (state.settings.keepScreenOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                // Sample gyroscope head orientation smoothly for spatial UI parallax
                LaunchedEffect(state.settings.headAnchorUiEnabled, state.settings.headTrackingEnabled) {
                    while (isActive) {
                        if (state.settings.headAnchorUiEnabled && state.settings.headTrackingEnabled) {
                            val (yaw, pitch) = viewModel.headTracker.getCurrentAnglesDegrees()
                            headParallaxX = (-yaw * 2.2f).coerceIn(-120f, 120f)
                            headParallaxY = (pitch * 2.2f).coerceIn(-90f, 90f)
                        } else {
                            headParallaxX = 0f
                            headParallaxY = 0f
                        }
                        delay(16L)
                    }
                }

                // Bind CameraX whenever camera permission is granted & SurfaceTexture is ready
                LaunchedEffect(state.hasCameraPermission, pendingSurfaceTexture) {
                    val st = pendingSurfaceTexture
                    if (state.hasCameraPermission && st != null) {
                        cameraController?.startCamera(this@MainActivity, st)
                    }
                }

                val appActions = remember(context) {
                    object : SpatialAppActions {
                        override fun onPlayVideo(video: VideoItem) = viewModel.launchVideoPlayer(context, video)
                        override fun onImportVideo() = importVideoLauncher.launch(arrayOf("video/*"))
                        override fun onRequestMediaPermissions() =
                            mediaPermLauncher.launch(viewModel.requiredMediaPermissions())
                        override fun onLaunchAndroidApp(packageName: String) =
                            viewModel.launchInstalledApp(packageName)
                        override fun onNavigateDirectory(path: String) =
                            viewModel.loadDirectory(File(path))
                        override fun onNavigateParentDirectory() =
                            viewModel.navigateParentDirectory()
                        override fun onOpenFileEntry(entry: FileEntryItem) =
                            viewModel.openFileEntry(context, entry)
                        override fun onRecenterHead() = viewModel.headTracker.recenter()
                        override fun onUpdateSettings(transform: (SettingsMutator) -> Unit) =
                            viewModel.updateSettings(transform)
                        override fun onResetSettings() = viewModel.resetAllSettings()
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
                        // Layer 1: OpenGL ES 3.0 Rear Camera Passthrough (Dual-Eye or Mono)
                        val passthroughView = remember {
                            MrPassthroughGlView(
                                context = this@MainActivity,
                                onSurfaceTextureReady = { st ->
                                    pendingSurfaceTexture = st
                                    if (viewModel.checkCameraPermission()) {
                                        cameraController?.startCamera(this@MainActivity, st)
                                    }
                                },
                                onFpsSample = { measured -> fps = measured }
                            ).also { glSurfaceView = it }
                        }

                        LaunchedEffect(state.settings) {
                            passthroughView.applySettings(state.settings)
                        }

                        DisposableEffect(passthroughView) {
                            onDispose {
                                passthroughView.releaseRenderer()
                            }
                        }

                        AndroidView(
                            factory = { passthroughView },
                            modifier = Modifier.fillMaxSize()
                        )

                        // Layer 2: Stereoscopic Dual-Eye or Mono Spatial UI + Hand Skeletons
                        if (state.settings.vrModeEnabled) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                // Primary Left Eye wrapped in ComposeView for exact hand-pinch MotionEvent dispatch
                                PrimaryEyeComposeHost(
                                    viewModel = viewModel,
                                    actions = appActions,
                                    cameraResolutionLabel = cameraStatus.resolutionLabel,
                                    fps = fps,
                                    headParallaxX = headParallaxX,
                                    headParallaxY = headParallaxY,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )

                                // Center optical divider
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .background(NexCyan.copy(alpha = 0.25f))
                                )

                                // Synchronized Right Eye Viewport
                                SpatialEyeViewport(
                                    isMirrorEye = true,
                                    workspaceState = state.workspace,
                                    windowManager = viewModel.windowManager,
                                    handSnapshot = state.handSnapshot,
                                    gestureState = state.gestureState,
                                    appData = state.toAppData(),
                                    browserSession = viewModel.browserSession,
                                    youtubeSession = viewModel.youtubeSession,
                                    videoThumbCache = viewModel.videoThumbCache,
                                    galleryScanner = viewModel.galleryScanner,
                                    actions = appActions,
                                    cameraResolutionLabel = cameraStatus.resolutionLabel,
                                    fps = fps,
                                    headParallaxX = headParallaxX,
                                    headParallaxY = headParallaxY,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                        } else {
                            PrimaryEyeComposeHost(
                                viewModel = viewModel,
                                actions = appActions,
                                cameraResolutionLabel = cameraStatus.resolutionLabel,
                                fps = fps,
                                headParallaxX = headParallaxX,
                                headParallaxY = headParallaxY,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        // Camera error notice if rear camera fails on device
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
                        onSplashFinished = { showSplash = false }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        enterImmersiveMode()
        viewModel.headTracker.start()
        viewModel.browserSession.resume()
        viewModel.youtubeSession.resume()
        glSurfaceView?.onResume()
        val st = pendingSurfaceTexture
        if (viewModel.checkCameraPermission() && st != null) {
            cameraController?.startCamera(this, st)
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.headTracker.stop()
        viewModel.browserSession.pause()
        viewModel.youtubeSession.pause()
        cameraController?.stopCamera()
        glSurfaceView?.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraController?.shutdown()
        glSurfaceView?.releaseRenderer()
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
    cameraResolutionLabel: String,
    fps: Int,
    headParallaxX: Float,
    headParallaxY: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val composeHost = remember {
        ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        }
    }

    DisposableEffect(composeHost) {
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
                            youtubeSession = viewModel.youtubeSession,
                            videoThumbCache = viewModel.videoThumbCache,
                            galleryScanner = viewModel.galleryScanner,
                            actions = actions,
                            cameraResolutionLabel = cameraResolutionLabel,
                            fps = fps,
                            headParallaxX = headParallaxX,
                            headParallaxY = headParallaxY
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
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(listOf(Color(0xFF101938), NexBlack))
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = NexSurface.copy(alpha = 0.94f),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, NexCyan.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(0.84f)
        ) {
            Row(
                modifier = Modifier.padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NexVrLogoMark(size = 42.dp)
                        NexVrWordmark(fontSizeSp = 24f)
                    }
                    Text(
                        text = "Camera-Based Hand-Tracking Mixed Reality",
                        style = MaterialTheme.typography.titleLarge,
                        color = NexCyan
                    )
                    Text(
                        text = "Place your phone inside a VR headset with the rear camera unobstructed. NEXVR processes your real-world view and tracks both hands entirely on-device—no footage ever leaves your phone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NexTextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onGrantCamera,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NexCyan,
                                contentColor = NexBlack
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Enable Rear Camera & Enter VR", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onToggleVrMode,
                            border = BorderStroke(1.dp, NexPurple),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = if (vrModeEnabled) "Mode: VR Split" else "Mode: Single Screen",
                                color = NexTextPrimary
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.width(240.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FeatureRow(Icons.Rounded.CameraAlt, "Rear Camera Passthrough", "Monocular live feed in both eyes")
                    FeatureRow(Icons.Rounded.TouchApp, "2-Hand MediaPipe Tracking", "Point, pinch, scroll, drag & resize")
                    FeatureRow(Icons.Rounded.Sensors, "3DoF Head Orientation", "Gyroscope spatial anchoring")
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
    activeSensorLabel = activeSensorLabel
)
