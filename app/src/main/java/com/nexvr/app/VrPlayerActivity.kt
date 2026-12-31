package com.nexvr.app

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.data.model.StereoMode
import com.nexvr.app.data.model.VideoFormatDetector
import com.nexvr.app.data.model.VideoItem
import com.nexvr.app.data.model.VrProjectionMode
import com.nexvr.app.player.NexVrPlayerController
import com.nexvr.app.ui.screens.VrPlayerScreen
import com.nexvr.app.ui.theme.NexVrTheme
import com.nexvr.app.vr.render.VrGlSurfaceView
import com.nexvr.app.vr.sensor.HeadTracker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class VrPlayerActivity : ComponentActivity() {

    private lateinit var headTracker: HeadTracker
    private lateinit var playerController: NexVrPlayerController
    private var glSurfaceView: VrGlSurfaceView? = null
    private var displayManager: DisplayManager? = null

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (::headTracker.isInitialized) {
                headTracker.displayRotation = currentDisplayRotation()
            }
        }
    }

    private var currentVideoItem: VideoItem? = null
    private var activeProjection: VrProjectionMode = VrProjectionMode.CINEMA_CURVED
    private var activeStereo: StereoMode = StereoMode.MONO

    private val appContainer by lazy { (application as NexVrApplication).container }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enterImmersiveMode()

        val resolvedItem = parseVideoFromIntent(intent)
        if (resolvedItem == null) {
            finish()
            return
        }
        currentVideoItem = resolvedItem
        activeProjection = resolvedItem.projectionMode
        activeStereo = resolvedItem.stereoMode

        headTracker = HeadTracker(this).also {
            it.displayRotation = currentDisplayRotation()
        }
        displayManager = (getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager)?.also { dm ->
            dm.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))
        }
        playerController = NexVrPlayerController(
            context = this,
            scope = lifecycleScope,
            onVideoSizeChanged = { w, h ->
                glSurfaceView?.renderer?.updateVideoDimensions(w, h)
            },
            onProgressPersist = { posMs, durMs ->
                val item = currentVideoItem ?: return@NexVrPlayerController
                lifecycleScope.launch {
                    appContainer.historyRepository.recordPlayback(
                        item = item,
                        positionMs = posMs,
                        durationMs = durMs,
                        projectionMode = activeProjection,
                        stereoMode = activeStereo
                    )
                }
            }
        )

        lifecycleScope.launch {
            val initialSettings = appContainer.settingsRepository.settingsFlow.first()
            playerController.loadMedia(
                uriString = resolvedItem.uri,
                startPositionMs = resolvedItem.lastPositionMs,
                initialVolume = initialSettings.audioVolume
            )
        }

        setContent {
            NexVrTheme {
                val settings by appContainer.settingsRepository.settingsFlow
                    .collectAsStateWithLifecycle(initialValue = NexVrSettings.DEFAULT)
                val playerState by playerController.uiState.collectAsStateWithLifecycle()

                var projectionMode by remember { mutableStateOf(activeProjection) }
                var stereoMode by remember { mutableStateOf(activeStereo) }
                var hudVisible by remember { mutableStateOf(true) }
                var measuredFps by remember { mutableIntStateOf(60) }

                val surfaceView = remember {
                    VrGlSurfaceView(
                        context = this,
                        headTracker = headTracker,
                        onSurfaceReady = { surface ->
                            playerController.attachSurface(surface)
                        },
                        onSingleTap = {
                            hudVisible = !hudVisible
                        },
                        onFpsSample = { fps ->
                            measuredFps = fps
                        }
                    ).also { glSurfaceView = it }
                }

                LaunchedEffect(settings) {
                    surfaceView.applySettings(settings)
                    if (settings.keepScreenOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                    requestedOrientation = if (settings.vrModeEnabled) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE
                    }
                }

                LaunchedEffect(projectionMode, stereoMode) {
                    activeProjection = projectionMode
                    activeStereo = stereoMode
                    surfaceView.applyModes(projectionMode, stereoMode)
                    if (playerState.videoWidth > 0 && playerState.videoHeight > 0) {
                        surfaceView.renderer.updateVideoDimensions(
                            playerState.videoWidth,
                            playerState.videoHeight
                        )
                    }
                }

                VrPlayerScreen(
                    videoTitle = resolvedItem.title,
                    glSurfaceView = surfaceView,
                    playerState = playerState,
                    settings = settings,
                    projectionMode = projectionMode,
                    stereoMode = stereoMode,
                    hudVisible = hudVisible,
                    measuredFps = measuredFps,
                    sensorCapabilities = headTracker.capabilities,
                    onToggleHud = { hudVisible = !hudVisible },
                    onTogglePlayPause = { playerController.togglePlayPause() },
                    onSeekTo = { playerController.seekTo(it) },
                    onSeekBy = { playerController.seekBy(it) },
                    onVolumeChange = { vol ->
                        playerController.setVolume(vol)
                        lifecycleScope.launch { appContainer.settingsRepository.setAudioVolume(vol) }
                    },
                    onProjectionChange = { mode -> projectionMode = mode },
                    onStereoChange = { mode -> stereoMode = mode },
                    onToggleVrMode = {
                        lifecycleScope.launch {
                            appContainer.settingsRepository.setVrModeEnabled(!settings.vrModeEnabled)
                        }
                    },
                    onIpdChange = { ipd ->
                        lifecycleScope.launch { appContainer.settingsRepository.setIpdMm(ipd) }
                    },
                    onGyroSensitivityChange = { sens ->
                        lifecycleScope.launch { appContainer.settingsRepository.setGyroSensitivity(sens) }
                    },
                    onRecenter = { headTracker.recenter() },
                    onExitPlayer = { finish() }
                )
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::headTracker.isInitialized) {
            headTracker.displayRotation = currentDisplayRotation()
        }
    }

    override fun onResume() {
        super.onResume()
        enterImmersiveMode()
        headTracker.displayRotation = currentDisplayRotation()
        headTracker.start()
        glSurfaceView?.onResume()
    }

    private fun currentDisplayRotation(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.rotation ?: Surface.ROTATION_90
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.rotation
        }
    }

    override fun onPause() {
        super.onPause()
        playerController.pause()
        headTracker.stop()
        glSurfaceView?.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        displayManager?.unregisterDisplayListener(displayListener)
        glSurfaceView?.releaseRenderer()
        playerController.release()
    }

    private fun enterImmersiveMode() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun parseVideoFromIntent(intent: Intent?): VideoItem? {
        if (intent == null) return null
        val uriString = intent.getStringExtra(EXTRA_VIDEO_URI) ?: intent.dataString ?: return null
        val title = intent.getStringExtra(EXTRA_VIDEO_TITLE)
            ?: intent.data?.lastPathSegment?.substringBeforeLast('/')
            ?: "NEXVR Video"
        val startPos = intent.getLongExtra(EXTRA_START_POS_MS, 0L)
        val projName = intent.getStringExtra(EXTRA_PROJECTION_MODE)
        val stereoName = intent.getStringExtra(EXTRA_STEREO_MODE)

        val projection = if (projName != null) {
            VrProjectionMode.fromName(projName)
        } else {
            VideoFormatDetector.detectProjection(title)
        }
        val stereo = if (stereoName != null) {
            StereoMode.fromName(stereoName)
        } else {
            VideoFormatDetector.detectStereo(title)
        }

        return VideoItem(
            id = intent.getStringExtra(EXTRA_VIDEO_ID) ?: "ext_${uriString.hashCode()}",
            uri = uriString,
            title = title,
            durationMs = intent.getLongExtra(EXTRA_DURATION_MS, 0L),
            lastPositionMs = startPos,
            projectionMode = projection,
            stereoMode = stereo,
            isImported = intent.getBooleanExtra(EXTRA_IS_IMPORTED, false)
        )
    }

    companion object {
        private const val EXTRA_VIDEO_ID = "extra_video_id"
        private const val EXTRA_VIDEO_URI = "extra_video_uri"
        private const val EXTRA_VIDEO_TITLE = "extra_video_title"
        private const val EXTRA_DURATION_MS = "extra_duration_ms"
        private const val EXTRA_START_POS_MS = "extra_start_pos_ms"
        private const val EXTRA_PROJECTION_MODE = "extra_projection_mode"
        private const val EXTRA_STEREO_MODE = "extra_stereo_mode"
        private const val EXTRA_IS_IMPORTED = "extra_is_imported"

        fun createIntent(
            context: Context,
            video: VideoItem,
            projectionMode: VrProjectionMode = video.projectionMode,
            stereoMode: StereoMode = video.stereoMode
        ): Intent = Intent(context, VrPlayerActivity::class.java).apply {
            putExtra(EXTRA_VIDEO_ID, video.id)
            putExtra(EXTRA_VIDEO_URI, video.uri)
            putExtra(EXTRA_VIDEO_TITLE, video.title)
            putExtra(EXTRA_DURATION_MS, video.durationMs)
            putExtra(EXTRA_START_POS_MS, video.lastPositionMs)
            putExtra(EXTRA_PROJECTION_MODE, projectionMode.name)
            putExtra(EXTRA_STEREO_MODE, stereoMode.name)
            putExtra(EXTRA_IS_IMPORTED, video.isImported)
        }
    }
}
