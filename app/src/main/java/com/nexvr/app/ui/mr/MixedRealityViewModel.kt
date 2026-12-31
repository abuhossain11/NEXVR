package com.nexvr.app.ui.mr

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nexvr.app.NexVrApplication
import com.nexvr.app.data.media.FileEntryItem
import com.nexvr.app.data.media.GalleryImageItem
import com.nexvr.app.data.media.InstalledAppItem
import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.data.model.PerformancePreset
import com.nexvr.app.data.model.RoomEnvironment
import com.nexvr.app.data.model.VideoFormatDetector
import com.nexvr.app.data.model.VideoItem
import com.nexvr.app.data.preferences.WorkspacePersistedData
import com.nexvr.app.i18n.AppLanguage
import com.nexvr.app.mr.camera.PassthroughProjectionInfo
import com.nexvr.app.mr.hand.GestureConfig
import com.nexvr.app.mr.hand.GestureProcessor
import com.nexvr.app.mr.hand.GestureState
import com.nexvr.app.mr.hand.HandTrackingEngine
import com.nexvr.app.mr.hand.HandTrackingSnapshot
import com.nexvr.app.mr.spatial.SpatialPointerDispatcher
import com.nexvr.app.mr.spatial.SpatialWebSession
import com.nexvr.app.mr.spatial.SpatialWindowManager
import com.nexvr.app.mr.spatial.SpatialWorkspaceState
import com.nexvr.app.player.NexVrPlayerController
import com.nexvr.app.player.PlayerUiState
import com.nexvr.app.update.NexVrUpdateManager
import com.nexvr.app.update.UpdateUiState
import com.nexvr.app.vr.sensor.HeadTracker
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class MixedRealityUiState(
    val hasCameraPermission: Boolean = false,
    val hasMediaPermission: Boolean = false,
    val hasInstallPermission: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val hasMicPermission: Boolean = false,
    val settings: NexVrSettings = NexVrSettings.DEFAULT,
    val workspace: SpatialWorkspaceState = SpatialWorkspaceState(),
    val handSnapshot: HandTrackingSnapshot = HandTrackingSnapshot(),
    val gestureState: GestureState = GestureState(),
    val cinemaPlayerState: PlayerUiState = PlayerUiState(),
    val videos: List<VideoItem> = emptyList(),
    val galleryImages: List<GalleryImageItem> = emptyList(),
    val installedApps: List<InstalledAppItem> = emptyList(),
    val currentDirectoryPath: String = "",
    val fileEntries: List<FileEntryItem> = emptyList(),
    val activeSensorLabel: String = "",
    val persistedData: WorkspacePersistedData = WorkspacePersistedData(),
    val isRecording: Boolean = false,
    val recordingStatusMessage: String = "Ready to capture your NEXVR session via Android MediaProjection.",
    val updateState: UpdateUiState = UpdateUiState()
)

class MixedRealityViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as NexVrApplication).container
    val settingsRepo = container.settingsRepository
    val workspaceDataRepo = container.workspaceDataRepository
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
    val updateManager = NexVrUpdateManager(application)

    val browserSession = SpatialWebSession(application, "https://www.google.com", desktopMode = false)
    val youtubeSession = SpatialWebSession(application, "https://m.youtube.com", desktopMode = false)
    val translateSession = SpatialWebSession(application, "https://translate.google.com", desktopMode = false)

    var onCinemaVideoSizeChanged: ((Int, Int) -> Unit)? = null
    @Volatile var currentHeadShiftNormX: Float = 0f
    @Volatile var currentHeadShiftNormY: Float = 0f
    @Volatile var currentConvergenceShiftNormX: Float = 0f
    @Volatile var currentHeadYawDeg: Float = 0f
    @Volatile var currentHeadPitchDeg: Float = 0f

    val cinemaPlayerController = NexVrPlayerController(
        context = application,
        scope = viewModelScope,
        onVideoSizeChanged = { w, h -> onCinemaVideoSizeChanged?.invoke(w, h) },
        onProgressPersist = { posMs, durMs ->
            val currentItem = windowManager.state.value.cinema.videoItem ?: return@NexVrPlayerController
            val cState = windowManager.state.value.cinema
            viewModelScope.launch {
                historyRepo.recordPlayback(
                    item = currentItem,
                    positionMs = posMs,
                    durationMs = durMs,
                    projectionMode = cState.projectionMode,
                    stereoMode = cState.stereoMode
                )
            }
        }
    )

    private val cameraPermissionFlow = MutableStateFlow(checkCameraPermission())
    private val mediaPermissionFlow = MutableStateFlow(videoScanner.hasMediaPermission())
    private val installPermissionFlow = MutableStateFlow(updateManager.canRequestPackageInstalls())
    private val locationPermissionFlow = MutableStateFlow(checkLocationPermission())
    private val micPermissionFlow = MutableStateFlow(checkMicPermission())
    private val videosFlow = MutableStateFlow<List<VideoItem>>(emptyList())
    private val imagesFlow = MutableStateFlow<List<GalleryImageItem>>(emptyList())
    private val appsFlow = MutableStateFlow<List<InstalledAppItem>>(emptyList())
    private val currentDirFlow = MutableStateFlow(fileBrowser.defaultRootDirectory())
    private val fileEntriesFlow = MutableStateFlow<List<FileEntryItem>>(emptyList())
    private val gestureStateFlow = MutableStateFlow(GestureState())
    private val recordingStateFlow = MutableStateFlow(
        false to "Ready to capture your NEXVR session via Android MediaProjection."
    )

    private val mediaStateFlow = combine(
        videosFlow,
        imagesFlow,
        appsFlow,
        currentDirFlow,
        fileEntriesFlow
    ) { vids, imgs, apps, dir, files ->
        MediaBundle(vids, imgs, apps, dir.absolutePath, files)
    }

    private val auxFlow = combine(
        cameraPermissionFlow,
        mediaPermissionFlow,
        installPermissionFlow,
        workspaceDataRepo.dataFlow,
        cinemaPlayerController.uiState,
        recordingStateFlow
    ) { values ->
        val cam = values[0] as Boolean
        val med = values[1] as Boolean
        val inst = values[2] as Boolean
        val wData = values[3] as WorkspacePersistedData
        val playerUi = values[4] as PlayerUiState
        @Suppress("UNCHECKED_CAST")
        val rec = values[5] as Pair<Boolean, String>
        AuxBundle(cam, med, inst, wData, playerUi, rec.first, rec.second)
    }

    val uiState: StateFlow<MixedRealityUiState> = combine(
        auxFlow,
        settingsRepo.settingsFlow,
        windowManager.state,
        handTrackingEngine.snapshot,
        gestureStateFlow,
        mediaStateFlow,
        updateManager.state
    ) { values ->
        val aux = values[0] as AuxBundle
        val settings = values[1] as NexVrSettings
        val workspace = values[2] as SpatialWorkspaceState
        val handSnap = values[3] as HandTrackingSnapshot
        val gesture = values[4] as GestureState
        val media = values[5] as MediaBundle
        val upd = values[6] as UpdateUiState

        MixedRealityUiState(
            hasCameraPermission = aux.hasCam,
            hasMediaPermission = aux.hasMedia,
            hasInstallPermission = aux.hasInstall,
            hasLocationPermission = locationPermissionFlow.value,
            hasMicPermission = micPermissionFlow.value,
            settings = settings,
            workspace = workspace,
            handSnapshot = handSnap,
            gestureState = gesture,
            cinemaPlayerState = aux.playerUi,
            videos = media.videos,
            galleryImages = media.images,
            installedApps = media.apps,
            currentDirectoryPath = media.dirPath,
            fileEntries = media.files,
            activeSensorLabel = headTracker.capabilities.activeSensorLabel,
            persistedData = aux.workspaceData,
            isRecording = aux.isRecording,
            recordingStatusMessage = aux.recordingMsg,
            updateState = upd
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MixedRealityUiState(
            hasCameraPermission = checkCameraPermission(),
            hasMediaPermission = videoScanner.hasMediaPermission(),
            hasInstallPermission = updateManager.canRequestPackageInstalls(),
            activeSensorLabel = headTracker.capabilities.activeSensorLabel
        )
    )

    init {
        refreshPermissionsAndData()
        observeSettingsAndHands()
        checkUpdatesOnLaunch()
    }

    private fun checkUpdatesOnLaunch() {
        viewModelScope.launch {
            val lastCheck = settingsRepo.settingsFlow.first().lastUpdateCheckMs
            updateManager.checkForUpdates(
                manual = false,
                lastAutoCheckMs = lastCheck,
                onRecordAutoCheck = { ts -> settingsRepo.setLastUpdateCheckMs(ts) }
            )
        }
    }

    fun checkForUpdatesManually() {
        viewModelScope.launch {
            val lastCheck = settingsRepo.settingsFlow.first().lastUpdateCheckMs
            updateManager.checkForUpdates(
                manual = true,
                lastAutoCheckMs = lastCheck,
                onRecordAutoCheck = { ts -> settingsRepo.setLastUpdateCheckMs(ts) }
            )
        }
    }

    fun downloadUpdate() {
        viewModelScope.launch {
            updateManager.downloadAndVerifyUpdate()
        }
    }

    fun refreshInstallPermission() {
        installPermissionFlow.value = updateManager.canRequestPackageInstalls()
        updateManager.refreshInstallPermissionFlag()
    }

    fun createUnknownSourcesPermissionIntent(): Intent =
        updateManager.createUnknownSourcesPermissionIntent()

    fun createInstallApkIntent(): Intent? =
        updateManager.createInstallApkIntent()

    private fun observeSettingsAndHands() {
        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { cfg ->
                handTrackingEngine.enabled = cfg.handTrackingEnabled
                handTrackingEngine.saveBatteryMode = cfg.saveBattery ||
                    cfg.performancePreset == PerformancePreset.BATTERY_SAVER
                handTrackingEngine.pinchThreshold = cfg.pinchThreshold
                handTrackingEngine.passthroughZoom = cfg.passthroughZoom
                handTrackingEngine.lensOpticalScale = cfg.lensOpticalScale
                handTrackingEngine.passthroughOffsetX = cfg.passthroughOffsetX
                handTrackingEngine.passthroughOffsetY = cfg.passthroughOffsetY
                handTrackingEngine.mirrorHandX = cfg.mirrorHandX
                headTracker.headTrackingEnabled = cfg.headTrackingEnabled
                headTracker.sensitivity = cfg.gyroSensitivity
                cinemaPlayerController.setVolume(cfg.audioVolume)
            }
        }

        viewModelScope.launch {
            handTrackingEngine.snapshot.collect { snap ->
                processInteractionSnapshot(snap)
            }
        }

        // Periodic tick so Gaze Reticle + Dwell/External Click works even when no hands or MediaPipe frames arrive
        viewModelScope.launch {
            while (isActive) {
                delay(33L)
                val snap = handTrackingEngine.snapshot.value
                if (!uiState.value.settings.handTrackingEnabled || (snap.leftHand == null && snap.rightHand == null)) {
                    processInteractionSnapshot(snap)
                }
            }
        }
    }

    private fun processInteractionSnapshot(snap: HandTrackingSnapshot) {
        val cfg = uiState.value.settings
        val effectiveSnap = if (cfg.handTrackingEnabled) snap else snap.copy(leftHand = null, rightHand = null)
        val hasHands = effectiveSnap.leftHand != null || effectiveSnap.rightHand != null

        if (!hasHands && !cfg.gazeFallbackEnabled) {
            gestureStateFlow.value = GestureState()
            return
        }

        val shiftX = cfg.interfaceOffsetX + currentHeadShiftNormX + currentConvergenceShiftNormX
        val shiftY = cfg.interfaceOffsetY + currentHeadShiftNormY
        val hasGazeTarget = if (!hasHands && cfg.gazeFallbackEnabled) {
            windowManager.hasInteractiveTargetAt(
                eyeX = 0.5f,
                eyeY = 0.5f,
                uiScale = cfg.effectiveUiScale,
                shiftNormX = shiftX,
                shiftNormY = shiftY
            )
        } else {
            false
        }

        val gestureCfg = GestureConfig(
            pointerSmoothing = cfg.pointerSmoothing,
            pinchEnterRatio = cfg.pinchThreshold,
            pinchReleaseRatio = (cfg.pinchThreshold + 0.12f).coerceAtMost(0.62f),
            openPalmHoldMs = cfg.openPalmHoldMs,
            openPalmMenuEnabled = cfg.openPalmMenuEnabled,
            minPinchConfirmFrames = 2,
            gazeFallbackEnabled = cfg.gazeFallbackEnabled,
            gazeAutoDwellClickEnabled = cfg.gazeAutoDwellClickEnabled,
            requireOpenBeforePinch = true,
            gazeDwellMs = cfg.gazeDwellMs,
            twoHandResizeEnabled = cfg.twoHandResizeEnabled
        )
        val gesture = gestureProcessor.process(
            snapshot = effectiveSnap,
            timestampMs = SystemClock.uptimeMillis(),
            config = gestureCfg,
            headYawDeg = currentHeadYawDeg,
            headPitchDeg = currentHeadPitchDeg,
            hasGazeTarget = hasGazeTarget
        )
        gestureStateFlow.value = gesture
        val consumed = windowManager.handleHandGesture(
            gesture = gesture,
            uiScale = cfg.effectiveUiScale,
            shiftNormX = shiftX,
            shiftNormY = shiftY
        )
        pointerDispatcher.dispatchGesture(gesture, consumed)
    }

    fun updatePassthroughProjection(info: PassthroughProjectionInfo) {
        handTrackingEngine.aspectScaleX = info.aspectScaleX
        handTrackingEngine.aspectScaleY = info.aspectScaleY
    }

    fun checkCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            getApplication(),
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

    fun checkLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            getApplication(),
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                getApplication(),
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

    fun checkMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            getApplication(),
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    fun onLocationPermissionResult() {
        locationPermissionFlow.value = checkLocationPermission()
    }

    fun onMicPermissionResult() {
        micPermissionFlow.value = checkMicPermission()
    }

    fun onCameraPermissionResult(granted: Boolean) {
        cameraPermissionFlow.value = granted || checkCameraPermission()
    }

    fun onMediaPermissionsResult() {
        val hasMed = videoScanner.hasMediaPermission() || galleryScanner.hasImagePermission()
        mediaPermissionFlow.value = hasMed
        refreshMediaAndFiles()
    }

    fun requiredMediaPermissions(): Array<String> = linkedSetOf(
        videoScanner.requiredMediaPermission(),
        galleryScanner.requiredImagePermission()
    ).toTypedArray()

    fun refreshPermissionsAndData() {
        cameraPermissionFlow.value = checkCameraPermission()
        mediaPermissionFlow.value = videoScanner.hasMediaPermission() || galleryScanner.hasImagePermission()
        locationPermissionFlow.value = checkLocationPermission()
        micPermissionFlow.value = checkMicPermission()
        refreshInstallPermission()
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

    fun openFileEntry(entry: FileEntryItem) {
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
            playVideoInCinema(item)
        }
    }

    fun importVideoUri(uri: Uri) {
        viewModelScope.launch {
            val autoDetect = settingsRepo.settingsFlow.first().autoDetectFormat
            val item = videoScanner.resolveImportedVideo(uri, autoDetect)
            historyRepo.addImportedVideo(item)
            refreshMediaAndFiles()
            playVideoInCinema(item)
        }
    }

    fun playVideoInCinema(video: VideoItem) {
        windowManager.enterCinemaMode(video)
        cinemaPlayerController.loadMedia(
            uriString = video.uri,
            startPositionMs = video.lastPositionMs,
            initialVolume = uiState.value.settings.audioVolume
        )
    }

    fun playOnlineUrlInCinema(rawUrl: String) {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return
        val item = VideoItem(
            id = "stream_${trimmed.hashCode()}",
            uri = trimmed,
            title = trimmed.substringAfterLast('/').ifBlank { "Online Stream" },
            durationMs = 0L,
            projectionMode = VideoFormatDetector.detectProjection(trimmed),
            stereoMode = VideoFormatDetector.detectStereo(trimmed)
        )
        playVideoInCinema(item)
    }

    fun exitCinemaMode() {
        cinemaPlayerController.pause()
        windowManager.exitCinemaMode()
    }

    fun launchInstalledApp(packageName: String) {
        viewModelScope.launch { workspaceDataRepo.recordRecentApp(packageName) }
        installedAppsRepo.launchApp(packageName)
    }

    fun togglePinApp(appId: String) = viewModelScope.launch {
        workspaceDataRepo.togglePinnedApp(appId)
    }

    fun openWebAppUrl(appIdOrTitle: String, rawUrlOrQuery: String) {
        viewModelScope.launch {
            if (appIdOrTitle.startsWith("web_")) {
                workspaceDataRepo.recordRecentApp(appIdOrTitle)
            }
        }
        browserSession.load(rawUrlOrQuery)
        windowManager.openApp(com.nexvr.app.mr.spatial.VirtualAppType.BROWSER)
    }

    fun closeWindowByType(appType: com.nexvr.app.mr.spatial.VirtualAppType) {
        windowManager.state.value.windows
            .firstOrNull { it.appType == appType }
            ?.let { windowManager.closeWindow(it.id) }
    }

    fun saveNoteText(text: String) = viewModelScope.launch { workspaceDataRepo.saveNoteText(text) }
    fun saveScriptText(text: String) = viewModelScope.launch { workspaceDataRepo.saveScriptText(text) }
    fun savePulseBest(score: Int) = viewModelScope.launch { workspaceDataRepo.savePulseCatchBest(score) }
    fun saveTargetBest(score: Int) = viewModelScope.launch { workspaceDataRepo.saveTargetStrikeBest(score) }
    fun saveZombieBest(score: Int) = viewModelScope.launch { workspaceDataRepo.saveZombieBest(score) }
    fun saveKatanaBest(score: Int) = viewModelScope.launch { workspaceDataRepo.saveKatanaBest(score) }
    fun saveSpaceBest(score: Int) = viewModelScope.launch { workspaceDataRepo.saveSpaceBest(score) }
    fun selectEnvironment(env: RoomEnvironment) = viewModelScope.launch { settingsRepo.setRoomEnvironment(env) }

    fun setRecordingStatus(active: Boolean, message: String) {
        recordingStateFlow.value = active to message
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
            override fun setFlashlightEnabled(v: Boolean) { viewModelScope.launch { settingsRepo.setFlashlightEnabled(v) } }
            override fun setWindowDistance(v: Float) { viewModelScope.launch { settingsRepo.setWindowDistanceMeters(v) } }
            override fun setWindowScale(v: Float) { viewModelScope.launch { settingsRepo.setWindowScale(v) } }
            override fun setWindowCurveStrength(v: Float) { viewModelScope.launch { settingsRepo.setWindowCurveStrength(v) } }
            override fun setInterfaceOffsetX(v: Float) { viewModelScope.launch { settingsRepo.setInterfaceOffsetX(v) } }
            override fun setInterfaceOffsetY(v: Float) { viewModelScope.launch { settingsRepo.setInterfaceOffsetY(v) } }
            override fun setDockPosition(x: Float, y: Float) { viewModelScope.launch { settingsRepo.setDockPosition(x, y) } }
            override fun setDockVisible(v: Boolean) { viewModelScope.launch { settingsRepo.setDockVisible(v) } }
            override fun setIpdMm(v: Float) { viewModelScope.launch { settingsRepo.setIpdMm(v) } }
            override fun setScreenToLensMm(v: Float) { viewModelScope.launch { settingsRepo.setScreenToLensMm(v) } }
            override fun setBarrelDistortion(v: Boolean) { viewModelScope.launch { settingsRepo.setBarrelDistortionEnabled(v) } }
            override fun setEdgeStraightening(v: Float) { viewModelScope.launch { settingsRepo.setEdgeStraightening(v) } }
            override fun setScreenLight(v: Float) { viewModelScope.launch { settingsRepo.setScreenLight(v) } }
            override fun setTextSharpness(v: Float) { viewModelScope.launch { settingsRepo.setTextSharpness(v) } }
            override fun setPixelSoftening(v: Float) { viewModelScope.launch { settingsRepo.setPixelSoftening(v) } }
            override fun setLiquidGlassEnabled(v: Boolean) { viewModelScope.launch { settingsRepo.setLiquidGlassEnabled(v) } }
            override fun setStartInScene(v: Boolean) { viewModelScope.launch { settingsRepo.setStartInScene(v) } }
            override fun setSaveBattery(v: Boolean) { viewModelScope.launch { settingsRepo.setSaveBattery(v) } }
            override fun setCameraSleepDuringFilm(v: Boolean) { viewModelScope.launch { settingsRepo.setCameraSleepDuringFilm(v) } }
            override fun setLanguage(lang: AppLanguage) { viewModelScope.launch { settingsRepo.setAppLanguage(lang) } }
            override fun setUiConvergence(v: Float) { viewModelScope.launch { settingsRepo.setUiConvergenceOffset(v) } }
            override fun setHeadTracking(v: Boolean) { viewModelScope.launch { settingsRepo.setHeadTrackingEnabled(v) } }
            override fun setHeadAnchorUi(v: Boolean) { viewModelScope.launch { settingsRepo.setHeadAnchorUiEnabled(v) } }
            override fun setGyroSensitivity(v: Float) { viewModelScope.launch { settingsRepo.setGyroSensitivity(v) } }
            override fun setHandTracking(v: Boolean) { viewModelScope.launch { settingsRepo.setHandTrackingEnabled(v) } }
            override fun setShowHandSkeleton(v: Boolean) { viewModelScope.launch { settingsRepo.setShowHandSkeleton(v) } }
            override fun setPointerVisible(v: Boolean) { viewModelScope.launch { settingsRepo.setPointerVisible(v) } }
            override fun setMirrorHandX(v: Boolean) { viewModelScope.launch { settingsRepo.setMirrorHandX(v) } }
            override fun setPointerSmoothing(v: Float) { viewModelScope.launch { settingsRepo.setPointerSmoothing(v) } }
            override fun setPinchThreshold(v: Float) { viewModelScope.launch { settingsRepo.setPinchThreshold(v) } }
            override fun setOpenPalmMenuEnabled(v: Boolean) { viewModelScope.launch { settingsRepo.setOpenPalmMenuEnabled(v) } }
            override fun setGazeFallbackEnabled(v: Boolean) { viewModelScope.launch { settingsRepo.setGazeFallbackEnabled(v) } }
            override fun setGazeAutoDwellClickEnabled(v: Boolean) { viewModelScope.launch { settingsRepo.setGazeAutoDwellClickEnabled(v) } }
            override fun setGazeDwellMs(v: Long) { viewModelScope.launch { settingsRepo.setGazeDwellMs(v) } }
            override fun setCameraFlip180(v: Boolean) { viewModelScope.launch { settingsRepo.setCameraFlip180(v) } }
            override fun setVolumeButtonClick(v: Boolean) { viewModelScope.launch { settingsRepo.setVolumeButtonClickEnabled(v) } }
            override fun setTwoHandResize(v: Boolean) { viewModelScope.launch { settingsRepo.setTwoHandResizeEnabled(v) } }
            override fun setCinemaScreenSize(v: Float) { viewModelScope.launch { settingsRepo.setCinemaScreenSize(v) } }
            override fun setCinemaScreenDistance(v: Float) { viewModelScope.launch { settingsRepo.setCinemaScreenDistance(v) } }
            override fun setCinemaHidePointer(v: Boolean) { viewModelScope.launch { settingsRepo.setCinemaHidePointer(v) } }
            override fun setAudioVolume(v: Float) { viewModelScope.launch { settingsRepo.setAudioVolume(v) } }
            override fun setPerformancePreset(p: PerformancePreset) { viewModelScope.launch { settingsRepo.setPerformancePreset(p) } }
        }
        transform(mutator)
    }

    fun resetAllSettings() {
        viewModelScope.launch {
            settingsRepo.resetToDefaults()
        }
    }

    override fun onCleared() {
        super.onCleared()
        handTrackingEngine.release()
        cinemaPlayerController.release()
        browserSession.destroy()
        youtubeSession.destroy()
        translateSession.destroy()
        headTracker.stop()
    }

    private data class MediaBundle(
        val videos: List<VideoItem>,
        val images: List<GalleryImageItem>,
        val apps: List<InstalledAppItem>,
        val dirPath: String,
        val files: List<FileEntryItem>
    )

    private data class AuxBundle(
        val hasCam: Boolean,
        val hasMedia: Boolean,
        val hasInstall: Boolean,
        val workspaceData: WorkspacePersistedData,
        val playerUi: PlayerUiState,
        val isRecording: Boolean,
        val recordingMsg: String
    )
}
