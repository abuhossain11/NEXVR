package com.nexvr.app.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nexvr.app.NexVrApplication
import com.nexvr.app.VrPlayerActivity
import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.data.model.PerformancePreset
import com.nexvr.app.data.model.StereoMode
import com.nexvr.app.data.model.VideoItem
import com.nexvr.app.data.model.VrProjectionMode
import com.nexvr.app.vr.sensor.HeadTracker
import com.nexvr.app.vr.sensor.SensorCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryFilter(val label: String) {
    ALL("All"),
    VR_360("360°"),
    VR_180("180°"),
    STEREO_3D("3D SBS/TB"),
    IMPORTED("Imported")
}

data class MainUiState(
    val settings: NexVrSettings = NexVrSettings.DEFAULT,
    val allVideos: List<VideoItem> = emptyList(),
    val filteredVideos: List<VideoItem> = emptyList(),
    val continueWatching: List<VideoItem> = emptyList(),
    val recentlyPlayed: List<VideoItem> = emptyList(),
    val hasMediaPermission: Boolean = false,
    val isScanning: Boolean = false,
    val searchQuery: String = "",
    val selectedFilter: LibraryFilter = LibraryFilter.ALL,
    val sensorCapabilities: SensorCapabilities = SensorCapabilities(
        hasGyroscope = false,
        hasRotationVector = false,
        activeSensorLabel = "Detecting..."
    )
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as NexVrApplication).container
    val settingsRepo = container.settingsRepository
    val historyRepo = container.historyRepository
    val videoScanner = container.videoScanner
    val thumbnailCache = container.thumbnailCache

    private val headTracker = HeadTracker(application)
    private val deviceVideosFlow = MutableStateFlow<List<VideoItem>>(emptyList())
    private val permissionGrantedFlow = MutableStateFlow(videoScanner.hasMediaPermission())
    private val scanningFlow = MutableStateFlow(false)
    private val searchQueryFlow = MutableStateFlow("")
    private val filterFlow = MutableStateFlow(LibraryFilter.ALL)

    private val filterStateFlow = combine(
        searchQueryFlow,
        filterFlow,
        permissionGrantedFlow,
        scanningFlow
    ) { query, filter, perm, scanning ->
        Quad(query, filter, perm, scanning)
    }

    val uiState: StateFlow<MainUiState> = combine(
        settingsRepo.settingsFlow,
        deviceVideosFlow,
        historyRepo.allRecordsFlow,
        filterStateFlow
    ) { settings, scannedVideos, historyRecords, fState ->
        val historyByUri = historyRecords.associateBy { it.uri }

        // Merge scanned local videos with saved playback position/mode from history
        val mergedDevice = scannedVideos.map { video ->
            val saved = historyByUri[video.uri]
            if (saved != null) {
                video.copy(
                    lastPositionMs = saved.lastPositionMs,
                    lastPlayedAtMs = saved.lastPlayedAtMs,
                    projectionMode = saved.projectionMode,
                    stereoMode = saved.stereoMode
                )
            } else {
                video
            }
        }

        val deviceUris = mergedDevice.map { it.uri }.toHashSet()
        val imported = historyRecords.filter { it.isImported && it.uri !in deviceUris }
        val combinedAll = (imported + mergedDevice).sortedByDescending { it.dateAddedSec }

        val continueList = historyRecords
            .filter { it.isInProgress }
            .sortedByDescending { it.lastPlayedAtMs }

        val recentList = historyRecords
            .filter { it.lastPlayedAtMs > 0L }
            .sortedByDescending { it.lastPlayedAtMs }
            .take(15)

        val query = fState.query.trim().lowercase()
        val filtered = combinedAll.filter { item ->
            val matchesQuery = query.isEmpty() || item.title.lowercase().contains(query)
            val matchesFilter = when (fState.filter) {
                LibraryFilter.ALL -> true
                LibraryFilter.VR_360 -> item.projectionMode == VrProjectionMode.VR_360
                LibraryFilter.VR_180 -> item.projectionMode == VrProjectionMode.VR_180
                LibraryFilter.STEREO_3D -> item.stereoMode != StereoMode.MONO
                LibraryFilter.IMPORTED -> item.isImported
            }
            matchesQuery && matchesFilter
        }

        MainUiState(
            settings = settings,
            allVideos = combinedAll,
            filteredVideos = filtered,
            continueWatching = continueList,
            recentlyPlayed = recentList,
            hasMediaPermission = fState.perm,
            isScanning = fState.scanning,
            searchQuery = fState.query,
            selectedFilter = fState.filter,
            sensorCapabilities = headTracker.capabilities
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MainUiState(
            hasMediaPermission = videoScanner.hasMediaPermission(),
            sensorCapabilities = headTracker.capabilities
        )
    )

    init {
        refreshLibrary()
    }

    fun requiredMediaPermission(): String = videoScanner.requiredMediaPermission()

    fun onPermissionResult(granted: Boolean) {
        permissionGrantedFlow.value = granted || videoScanner.hasMediaPermission()
        if (permissionGrantedFlow.value) {
            refreshLibrary()
        }
    }

    fun refreshLibrary() {
        val granted = videoScanner.hasMediaPermission()
        permissionGrantedFlow.value = granted
        if (!granted) return

        viewModelScope.launch {
            scanningFlow.value = true
            try {
                val autoDetect = settingsRepo.settingsFlow.first().autoDetectFormat
                deviceVideosFlow.value = videoScanner.scanDeviceVideos(autoDetect)
            } finally {
                scanningFlow.value = false
            }
        }
    }

    fun importVideoUri(uri: Uri, launchAfterImport: Boolean = false, context: Context? = null) {
        viewModelScope.launch {
            val autoDetect = settingsRepo.settingsFlow.first().autoDetectFormat
            val item = videoScanner.resolveImportedVideo(uri, autoDetect)
            historyRepo.addImportedVideo(item)
            if (launchAfterImport && context != null) {
                launchPlayer(context, item)
            }
        }
    }

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun selectFilter(filter: LibraryFilter) {
        filterFlow.value = filter
    }

    fun launchPlayer(
        context: Context,
        video: VideoItem,
        overrideProjection: VrProjectionMode? = null,
        overrideStereo: StereoMode? = null,
        forceVrMode: Boolean? = null
    ) {
        if (forceVrMode != null) {
            viewModelScope.launch {
                settingsRepo.setVrModeEnabled(forceVrMode)
            }
        }
        val intent = VrPlayerActivity.createIntent(
            context = context,
            video = video,
            projectionMode = overrideProjection ?: video.projectionMode,
            stereoMode = overrideStereo ?: video.stereoMode
        )
        context.startActivity(intent)
    }

    // Settings mutations
    fun setVrModeEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepo.setVrModeEnabled(enabled) }
    fun setHeadTrackingEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepo.setHeadTrackingEnabled(enabled) }
    fun setGyroSensitivity(value: Float) = viewModelScope.launch { settingsRepo.setGyroSensitivity(value) }
    fun setIpdMm(value: Float) = viewModelScope.launch { settingsRepo.setIpdMm(value) }
    fun setFovDegrees(value: Float) = viewModelScope.launch { settingsRepo.setFovDegrees(value) }
    fun setBarrelDistortionEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepo.setBarrelDistortionEnabled(enabled) }
    fun setScreenCurveStrength(value: Float) = viewModelScope.launch { settingsRepo.setScreenCurveStrength(value) }
    fun setScreenDistanceMeters(value: Float) = viewModelScope.launch { settingsRepo.setScreenDistanceMeters(value) }
    fun setBrightnessBoost(value: Float) = viewModelScope.launch { settingsRepo.setBrightnessBoost(value) }
    fun setSharpeningEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepo.setSharpeningEnabled(enabled) }
    fun setAudioVolume(value: Float) = viewModelScope.launch { settingsRepo.setAudioVolume(value) }
    fun setSpatialAudioHint(enabled: Boolean) = viewModelScope.launch { settingsRepo.setSpatialAudioHint(enabled) }
    fun setPerformancePreset(preset: PerformancePreset) = viewModelScope.launch { settingsRepo.setPerformancePreset(preset) }
    fun setAutoDetectFormat(enabled: Boolean) = viewModelScope.launch { settingsRepo.setAutoDetectFormat(enabled) }
    fun setKeepScreenOn(enabled: Boolean) = viewModelScope.launch { settingsRepo.setKeepScreenOn(enabled) }
    fun resetSettings() = viewModelScope.launch { settingsRepo.resetToDefaults() }
    fun clearPlaybackHistory() = viewModelScope.launch { historyRepo.clearHistory() }

    private data class Quad<A, B, C, D>(val query: A, val filter: B, val perm: C, val scanning: D)
}
