package com.nexvr.app.ui.mr

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nexvr.app.NexVrApplication
import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.data.model.PerformancePreset
import com.nexvr.app.data.model.RoomEnvironment
import com.nexvr.app.data.preferences.WorkspacePersistedData
import com.nexvr.app.i18n.AppLanguage
import com.nexvr.app.mr.camera.PassthroughProjectionInfo
import com.nexvr.app.mr.hand.GestureConfig
import com.nexvr.app.mr.hand.GestureProcessor
import com.nexvr.app.mr.hand.GestureState
import com.nexvr.app.mr.hand.HandTrackingEngine
import com.nexvr.app.mr.hand.HandTrackingSnapshot
import com.nexvr.app.mr.spatial.SpatialPointerDispatcher
import com.nexvr.app.update.NexVrUpdateManager
import com.nexvr.app.update.UpdateUiState
import com.nexvr.app.vr.audio.VrSoundEffects
import com.nexvr.app.vr.game.VrGameManager
import com.nexvr.app.vr.game.VrPlatformState
import com.nexvr.app.vr.input.VrGameInputController
import com.nexvr.app.vr.input.VrGameInputState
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

data class MixedRealityUiState(
    val hasCameraPermission: Boolean = false,
    val hasInstallPermission: Boolean = false,
    val settings: NexVrSettings = NexVrSettings.DEFAULT,
    val platformState: VrPlatformState = VrPlatformState(),
    val handSnapshot: HandTrackingSnapshot = HandTrackingSnapshot(),
    val gestureState: GestureState = GestureState(),
    val gameInput: VrGameInputState = VrGameInputState(),
    val activeSensorLabel: String = "",
    val persistedData: WorkspacePersistedData = WorkspacePersistedData(),
    val updateState: UpdateUiState = UpdateUiState()
)

class MixedRealityViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as NexVrApplication).container
    val settingsRepo = container.settingsRepository
    val workspaceDataRepo = container.workspaceDataRepository

    val headTracker = HeadTracker(application)
    val handTrackingEngine = HandTrackingEngine(application)
    val gestureProcessor = GestureProcessor()
    val pointerDispatcher = SpatialPointerDispatcher()
    val gameManager = VrGameManager()
    val gameInputController = VrGameInputController()
    val soundEffects = VrSoundEffects()
    val updateManager = NexVrUpdateManager(application)

    @Volatile var currentHeadShiftNormX: Float = 0f
    @Volatile var currentHeadShiftNormY: Float = 0f
    @Volatile var currentConvergenceShiftNormX: Float = 0f
    @Volatile var currentHeadYawDeg: Float = 0f
    @Volatile var currentHeadPitchDeg: Float = 0f

    private val cameraPermissionFlow = MutableStateFlow(checkCameraPermission())
    private val installPermissionFlow = MutableStateFlow(updateManager.canRequestPackageInstalls())
    private val gestureStateFlow = MutableStateFlow(GestureState())
    private val gameInputFlow = MutableStateFlow(VrGameInputState())

    val uiState: StateFlow<MixedRealityUiState> = combine(
        cameraPermissionFlow,
        installPermissionFlow,
        settingsRepo.settingsFlow,
        gameManager.state,
        workspaceDataRepo.dataFlow,
        handTrackingEngine.snapshot,
        gestureStateFlow,
        gameInputFlow,
        updateManager.state
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        MixedRealityUiState(
            hasCameraPermission = values[0] as Boolean,
            hasInstallPermission = values[1] as Boolean,
            settings = values[2] as NexVrSettings,
            platformState = values[3] as VrPlatformState,
            persistedData = values[4] as WorkspacePersistedData,
            handSnapshot = values[5] as HandTrackingSnapshot,
            gestureState = values[6] as GestureState,
            gameInput = values[7] as VrGameInputState,
            activeSensorLabel = headTracker.capabilities.activeSensorLabel,
            updateState = values[8] as UpdateUiState
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MixedRealityUiState(
            hasCameraPermission = checkCameraPermission(),
            hasInstallPermission = updateManager.canRequestPackageInstalls(),
            activeSensorLabel = headTracker.capabilities.activeSensorLabel
        )
    )

    init {
        observeSettingsAndHands()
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
            updateManager.checkForUpdates(
                manual = true,
                lastAutoCheckMs = 0L,
                onRecordAutoCheck = { ts -> settingsRepo.setLastUpdateCheckMs(ts) }
            )
        }
    }

    fun downloadUpdate() {
        viewModelScope.launch { updateManager.downloadAndVerifyUpdate() }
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
                handTrackingEngine.cameraFlip180 = cfg.cameraFlip180
                headTracker.headTrackingEnabled = cfg.headTrackingEnabled
                headTracker.sensitivity = cfg.gyroSensitivity
                soundEffects.enabled = cfg.soundEffectsEnabled
                soundEffects.volume = cfg.audioVolume
            }
        }

        viewModelScope.launch {
            handTrackingEngine.snapshot.collect { snap ->
                processInteractionSnapshot(snap)
            }
        }

        // Periodic tick so Gaze Reticle + Volume/Controller Fallback updates smoothly when hands are absent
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
            val emptyGesture = GestureState()
            gestureStateFlow.value = emptyGesture
            gameInputFlow.value = gameInputController.buildInputState(
                handSnapshot = effectiveSnap,
                gestureState = emptyGesture,
                headYawDeg = currentHeadYawDeg,
                headPitchDeg = currentHeadPitchDeg
            )
            return
        }

        val gestureCfg = GestureConfig(
            pointerSmoothing = cfg.pointerSmoothing,
            pinchEnterRatio = cfg.pinchThreshold,
            pinchReleaseRatio = (cfg.pinchThreshold + 0.12f).coerceAtMost(0.62f),
            openPalmHoldMs = cfg.openPalmHoldMs,
            openPalmMenuEnabled = false,
            minPinchConfirmFrames = 2,
            gazeFallbackEnabled = cfg.gazeFallbackEnabled,
            gazeAutoDwellClickEnabled = cfg.gazeAutoDwellClickEnabled,
            requireOpenBeforePinch = true,
            gazeDwellMs = cfg.gazeDwellMs,
            twoHandResizeEnabled = false
        )
        val gesture = gestureProcessor.process(
            snapshot = effectiveSnap,
            timestampMs = SystemClock.uptimeMillis(),
            config = gestureCfg,
            headYawDeg = currentHeadYawDeg,
            headPitchDeg = currentHeadPitchDeg,
            hasGazeTarget = cfg.gazeFallbackEnabled
        )
        gestureStateFlow.value = gesture
        gameInputFlow.value = gameInputController.buildInputState(
            handSnapshot = effectiveSnap,
            gestureState = gesture,
            headYawDeg = currentHeadYawDeg,
            headPitchDeg = currentHeadPitchDeg
        )
        pointerDispatcher.dispatchGesture(gesture, consumedByWindowDrag = false)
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

    fun onCameraPermissionResult(granted: Boolean) {
        cameraPermissionFlow.value = granted || checkCameraPermission()
    }

    fun refreshPermissionsAndData() {
        cameraPermissionFlow.value = checkCameraPermission()
        refreshInstallPermission()
    }

    fun saveKatanaBest(score: Int) = viewModelScope.launch { workspaceDataRepo.saveKatanaBest(score) }
    fun saveZombieBest(score: Int) = viewModelScope.launch { workspaceDataRepo.saveZombieBest(score) }
    fun saveFootballBest(score: Int) = viewModelScope.launch { workspaceDataRepo.saveFootballBest(score) }
    fun saveCricketBest(score: Int) = viewModelScope.launch { workspaceDataRepo.saveCricketBest(score) }
    fun saveDeveloperPlaceholders(contact: String, supportContact: String, supportInfo: String) = viewModelScope.launch {
        settingsRepo.setDeveloperPlaceholders(contact, supportContact, supportInfo)
    }

    fun selectEnvironment(env: RoomEnvironment) = viewModelScope.launch { settingsRepo.setRoomEnvironment(env) }

    fun updateSettings(transform: (SettingsMutator) -> Unit) {
        val mutator = object : SettingsMutator {
            override fun setVrMode(v: Boolean) { viewModelScope.launch { settingsRepo.setVrModeEnabled(v) } }
            override fun setPassthroughEnabled(v: Boolean) { viewModelScope.launch { settingsRepo.setPassthroughEnabled(v) } }
            override fun setRoomEnvironment(env: RoomEnvironment) { viewModelScope.launch { settingsRepo.setRoomEnvironment(env) } }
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
            override fun setSoundEffectsEnabled(v: Boolean) { viewModelScope.launch { settingsRepo.setSoundEffectsEnabled(v) } }
            override fun setAudioVolume(v: Float) { viewModelScope.launch { settingsRepo.setAudioVolume(v) } }
            override fun setPerformancePreset(p: PerformancePreset) { viewModelScope.launch { settingsRepo.setPerformancePreset(p) } }
        }
        transform(mutator)
    }

    override fun onCleared() {
        super.onCleared()
        handTrackingEngine.release()
        soundEffects.release()
        headTracker.stop()
    }
}
