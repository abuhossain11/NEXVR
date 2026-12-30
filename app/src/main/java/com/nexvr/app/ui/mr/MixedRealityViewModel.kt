package com.nexvr.app.ui.mr

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nexvr.app.NexVrApplication
import com.nexvr.app.VrPlayerActivity
import com.nexvr.app.data.media.FileEntryItem
import com.nexvr.app.data.media.GalleryImageItem
import com.nexvr.app.data.media.InstalledAppItem
import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.data.model.PerformancePreset
import com.nexvr.app.data.model.VideoFormatDetector
import com.nexvr.app.data.model.VideoItem
import com.nexvr.app.mr.hand.GestureConfig
import com.nexvr.app.mr.hand.GestureProcessor
import com.nexvr.app.mr.hand.GestureState
import com.nexvr.app.mr.hand.HandTrackingEngine
import com.nexvr.app.mr.hand.HandTrackingSnapshot
import com.nexvr.app.mr.spatial.SpatialPointerDispatcher
import com.nexvr.app.mr.spatial.SpatialWebSession
import com.nexvr.app.mr.spatial.SpatialWindowManager
import com.nexvr.app.mr.spatial.SpatialWorkspaceState
import com.nexvr.app.vr.sensor.HeadTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class MixedRealityUiState(
    val hasCameraPermission: Boolean = false,
    val hasMediaPermission: Boolean = false,
    val settings: NexVrSettings = NexVrSettings.DEFAULT,
    val workspace: SpatialWorkspaceState = SpatialWorkspaceState(),
    val handSnapshot: HandTrackingSnapshot = HandTrackingSnapshot(),
    val gestureState: GestureState = GestureState(),
    val videos: List<VideoItem> = emptyList(),
    val galleryImages: List<GalleryImageItem> = emptyList(),
    val installedApps: List<InstalledAppItem> = emptyList(),
    val currentDirectoryPath: String = "",
    val fileEntries: List<FileEntryItem> = emptyList(),
    val activeSensorLabel: String = ""
)

class MixedRealityViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as NexVrApplication).container
    val settingsRepo = container.settingsRepository
    val historyRepo = container.historyRepository
    val videoScanner = container.videoScanner
    val videoThumbCache = container.thumbnailCache
    val galleryScanner = container.galleryScanner
    val installedAppsRepo = container.installedAppsRepository
    val fileBrowser = container.localFileBrowser

    val headTracker = HeadTracker(application)
    val handTrackingEngine = HandTrackingEngine(application)
    val gestureProcessor = GestureProcessor()
    val windowManager = SpatialWindowManager()
    val pointerDispatcher = SpatialPointerDispatcher()

    val browserSession = SpatialWebSession(application, "https://duckduckgo.com", desktopMode = false)
    val youtubeSession = SpatialWebSession(application, "https://m.youtube.com", desktopMode = false)

    private val cameraPermissionFlow = MutableStateFlow(checkCameraPermission())
    private val mediaPermissionFlow = MutableStateFlow(videoScanner.hasMediaPermission())
    private val videosFlow = MutableStateFlow<List<VideoItem>>(emptyList())
    private val imagesFlow = MutableStateFlow<List<GalleryImageItem>>(emptyList())
    private val appsFlow = MutableStateFlow<List<InstalledAppItem>>(emptyList())
    private val currentDirFlow = MutableStateFlow(fileBrowser.defaultRootDirectory())
    private val fileEntriesFlow = MutableStateFlow<List<FileEntryItem>>(emptyList())
    private val gestureStateFlow = MutableStateFlow(GestureState())

    private val mediaStateFlow = combine(
        videosFlow,
        imagesFlow,
        appsFlow,
        currentDirFlow,
        fileEntriesFlow
    ) { vids, imgs, apps, dir, files ->
        MediaBundle(vids, imgs, apps, dir.absolutePath, files)
    }

    private val permFlow = combine(cameraPermissionFlow, mediaPermissionFlow) { cam, med ->
        cam to med
    }

    val uiState: StateFlow<MixedRealityUiState> = combine(
        permFlow,
        settingsRepo.settingsFlow,
        windowManager.state,
        handTrackingEngine.snapshot,
        gestureStateFlow,
        mediaStateFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val perms = values[0] as Pair<Boolean, Boolean>
        val settings = values[1] as NexVrSettings
        val workspace = values[2] as SpatialWorkspaceState
        val handSnap = values[3] as HandTrackingSnapshot
        val gesture = values[4] as GestureState
        val media = values[5] as MediaBundle

        MixedRealityUiState(
            hasCameraPermission = perms.first,
            hasMediaPermission = perms.second,
            settings = settings,
            workspace = workspace,
            handSnapshot = handSnap,
            gestureState = gesture,
            videos = media.videos,
            galleryImages = media.images,
            installedApps = media.apps,
            currentDirectoryPath = media.dirPath,
            fileEntries = media.files,
            activeSensorLabel = headTracker.capabilities.activeSensorLabel
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MixedRealityUiState(
            hasCameraPermission = checkCameraPermission(),
            hasMediaPermission = videoScanner.hasMediaPermission(),
            activeSensorLabel = headTracker.capabilities.activeSensorLabel
        )
    )

    init {
        refreshPermissionsAndData()
        observeSettingsAndHands()
    }

    private fun observeSettingsAndHands() {
        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { cfg ->
                handTrackingEngine.enabled = cfg.handTrackingEnabled
                handTrackingEngine.pinchThreshold = cfg.pinchThreshold
                headTracker.headTrackingEnabled = cfg.headTrackingEnabled
                headTracker.sensitivity = cfg.gyroSensitivity
            }
        }

        viewModelScope.launch {
            handTrackingEngine.snapshot.collect { snap ->
                val cfg = uiState.value.settings
                if (!cfg.handTrackingEnabled) {
                    gestureStateFlow.value = GestureState()
                    return@collect
                }
                val gestureCfg = GestureConfig(
                    pointerSmoothing = cfg.pointerSmoothing,
                    pinchEnterRatio = cfg.pinchThreshold,
                    pinchReleaseRatio = (cfg.pinchThreshold + 0.12f).coerceAtMost(0.62f),
                    openPalmHoldMs = cfg.openPalmHoldMs,
                    twoHandResizeEnabled = cfg.twoHandResizeEnabled
                )
                val gesture = gestureProcessor.process(
                    snapshot = snap,
                    timestampMs = SystemClock.uptimeMillis(),
                    config = gestureCfg
                )
                gestureStateFlow.value = gesture
                val consumed = windowManager.handleHandGesture(gesture)
                pointerDispatcher.dispatchGesture(gesture, consumed)
            }
        }
    }

    fun checkCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            getApplication(),
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

    fun onCameraPermissionResult(granted: Boolean) {
        cameraPermissionFlow.value = granted || checkCameraPermission()
    }

    fun onMediaPermissionsResult() {
        val hasMed = videoScanner.hasMediaPermission() || galleryScanner.hasImagePermission()
        mediaPermissionFlow.value = hasMed
        refreshMediaAndFiles()
    }

    fun requiredMediaPermissions(): Array<String> {
        val list = linkedSetOf(
            videoScanner.requiredMediaPermission(),
            galleryScanner.requiredImagePermission()
        )
        return list.toTypedArray()
    }

    fun refreshPermissionsAndData() {
        cameraPermissionFlow.value = checkCameraPermission()
        mediaPermissionFlow.value = videoScanner.hasMediaPermission() || galleryScanner.hasImagePermission()
        refreshMediaAndFiles()
        viewModelScope.launch {
            appsFlow.value = installedAppsRepo.loadLaunchableApps()
        }
    }

    fun refreshMediaAndFiles() {
        viewModelScope.launch {
            val autoDetect = settingsRepo.settingsFlow.first().autoDetectFormat
            val scannedVideos = videoScanner.scanDeviceVideos(autoDetect)
            val history = historyRepo.allRecordsFlow.first()
            val imported = history.filter { it.isImported }
            val byUri = history.associateBy { it.uri }
            val merged = scannedVideos.map { vid ->
                val saved = byUri[vid.uri]
                if (saved != null) {
                    vid.copy(
                        lastPositionMs = saved.lastPositionMs,
                        projectionMode = saved.projectionMode,
                        stereoMode = saved.stereoMode
                    )
                } else {
                    vid
                }
            }
            val deviceUris = merged.map { it.uri }.toHashSet()
            videosFlow.value = imported.filter { it.uri !in deviceUris } + merged
        }
        viewModelScope.launch {
            imagesFlow.value = galleryScanner.scanImages()
        }
        loadDirectory(currentDirFlow.value)
    }

    fun loadDirectory(dir: File) {
        currentDirFlow.value = dir
        viewModelScope.launch {
            fileEntriesFlow.value = fileBrowser.listDirectory(dir)
        }
    }

    fun navigateParentDirectory() {
        val parent = currentDirFlow.value.parentFile ?: return
        if (parent.canRead()) {
            loadDirectory(parent)
        }
    }

    fun openFileEntry(context: Context, entry: FileEntryItem) {
        val file = File(entry.path)
        if (entry.isDirectory) {
            loadDirectory(file)
            return
        }
        val lower = entry.name.lowercase()
        if (lower.endsWith(".mp4") || lower.endsWith(".mkv") || lower.endsWith(".webm") ||
            lower.endsWith(".mov") || lower.endsWith(".avi")
        ) {
            val item = VideoItem(
                id = "file_${entry.path.hashCode()}",
                uri = Uri.fromFile(file).toString(),
                title = entry.name.substringBeforeLast('.'),
                durationMs = 0L,
                sizeBytes = entry.sizeBytes,
                projectionMode = VideoFormatDetector.detectProjection(entry.name),
                stereoMode = VideoFormatDetector.detectStereo(entry.name)
            )
            launchVideoPlayer(context, item)
        }
    }

    fun importVideoUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val autoDetect = settingsRepo.settingsFlow.first().autoDetectFormat
            val item = videoScanner.resolveImportedVideo(uri, autoDetect)
            historyRepo.addImportedVideo(item)
            refreshMediaAndFiles()
            launchVideoPlayer(context, item)
        }
    }

    fun launchVideoPlayer(context: Context, video: VideoItem) {
        val intent = VrPlayerActivity.createIntent(context, video)
        context.startActivity(intent)
    }

    fun launchInstalledApp(packageName: String) {
        installedAppsRepo.launchApp(packageName)
    }

    fun updateSettings(transform: (SettingsMutator) -> Unit) {
        val mutator = object : SettingsMutator {
            override fun setVrMode(v: Boolean) { viewModelScope.launch { settingsRepo.setVrModeEnabled(v) } }
            override fun setPassthroughEnabled(v: Boolean) { viewModelScope.launch { settingsRepo.setPassthroughEnabled(v) } }
            override fun setPassthroughZoom(v: Float) { viewModelScope.launch { settingsRepo.setPassthroughZoom(v) } }
            override fun setPassthroughOffsetX(v: Float) { viewModelScope.launch { settingsRepo.setPassthroughOffsetX(v) } }
            override fun setPassthroughOffsetY(v: Float) { viewModelScope.launch { settingsRepo.setPassthroughOffsetY(v) } }
            override fun setPassthroughBrightness(v: Float) { viewModelScope.launch { settingsRepo.setPassthroughBrightness(v) } }
            override fun setPassthroughDimming(v: Float) { viewModelScope.launch { settingsRepo.setPassthroughDimming(v) } }
            override fun setIpdMm(v: Float) { viewModelScope.launch { settingsRepo.setIpdMm(v) } }
            override fun setBarrelDistortion(v: Boolean) { viewModelScope.launch { settingsRepo.setBarrelDistortionEnabled(v) } }
            override fun setUiScale(v: Float) { viewModelScope.launch { settingsRepo.setUiScale(v) } }
            override fun setUiConvergence(v: Float) { viewModelScope.launch { settingsRepo.setUiConvergenceOffset(v) } }
            override fun setHeadTracking(v: Boolean) { viewModelScope.launch { settingsRepo.setHeadTrackingEnabled(v) } }
            override fun setHeadAnchorUi(v: Boolean) { viewModelScope.launch { settingsRepo.setHeadAnchorUiEnabled(v) } }
            override fun setGyroSensitivity(v: Float) { viewModelScope.launch { settingsRepo.setGyroSensitivity(v) } }
            override fun setHandTracking(v: Boolean) { viewModelScope.launch { settingsRepo.setHandTrackingEnabled(v) } }
            override fun setShowHandSkeleton(v: Boolean) { viewModelScope.launch { settingsRepo.setShowHandSkeleton(v) } }
            override fun setPointerSmoothing(v: Float) { viewModelScope.launch { settingsRepo.setPointerSmoothing(v) } }
            override fun setPinchThreshold(v: Float) { viewModelScope.launch { settingsRepo.setPinchThreshold(v) } }
            override fun setTwoHandResize(v: Boolean) { viewModelScope.launch { settingsRepo.setTwoHandResizeEnabled(v) } }
            override fun setPerformancePreset(p: PerformancePreset) { viewModelScope.launch { settingsRepo.setPerformancePreset(p) } }
        }
        transform(mutator)
    }

    fun resetAllSettings() {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepo.resetToDefaults()
        }
    }

    override fun onCleared() {
        super.onCleared()
        handTrackingEngine.release()
        browserSession.destroy()
        youtubeSession.destroy()
        headTracker.stop()
    }

    private data class MediaBundle(
        val videos: List<VideoItem>,
        val images: List<GalleryImageItem>,
        val apps: List<InstalledAppItem>,
        val dirPath: String,
        val files: List<FileEntryItem>
    )
}
