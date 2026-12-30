package com.nexvr.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.data.model.PerformancePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "nexvr_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val VR_MODE = booleanPreferencesKey("vr_mode_enabled")
        val HEAD_TRACKING = booleanPreferencesKey("head_tracking_enabled")
        val GYRO_SENSITIVITY = floatPreferencesKey("gyro_sensitivity")
        val IPD_MM = floatPreferencesKey("ipd_mm")
        val FOV_DEGREES = floatPreferencesKey("fov_degrees")
        val BARREL_DISTORTION = booleanPreferencesKey("barrel_distortion_enabled")
        val SCREEN_CURVE = floatPreferencesKey("screen_curve_strength")
        val SCREEN_DISTANCE = floatPreferencesKey("screen_distance_meters")
        val BRIGHTNESS_BOOST = floatPreferencesKey("brightness_boost")
        val SHARPENING = booleanPreferencesKey("sharpening_enabled")
        val AUDIO_VOLUME = floatPreferencesKey("audio_volume")
        val SPATIAL_AUDIO = booleanPreferencesKey("spatial_audio_hint")
        val PERFORMANCE_PRESET = stringPreferencesKey("performance_preset")
        val AUTO_DETECT_FORMAT = booleanPreferencesKey("auto_detect_format")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
    }

    val settingsFlow: Flow<NexVrSettings> = context.settingsDataStore.data.map { prefs ->
        NexVrSettings(
            vrModeEnabled = prefs[Keys.VR_MODE] ?: NexVrSettings.DEFAULT.vrModeEnabled,
            headTrackingEnabled = prefs[Keys.HEAD_TRACKING] ?: NexVrSettings.DEFAULT.headTrackingEnabled,
            gyroSensitivity = (prefs[Keys.GYRO_SENSITIVITY] ?: NexVrSettings.DEFAULT.gyroSensitivity)
                .coerceIn(0.3f, 2.5f),
            ipdMm = (prefs[Keys.IPD_MM] ?: NexVrSettings.DEFAULT.ipdMm)
                .coerceIn(55.0f, 75.0f),
            fovDegrees = (prefs[Keys.FOV_DEGREES] ?: NexVrSettings.DEFAULT.fovDegrees)
                .coerceIn(70.0f, 115.0f),
            barrelDistortionEnabled = prefs[Keys.BARREL_DISTORTION]
                ?: NexVrSettings.DEFAULT.barrelDistortionEnabled,
            screenCurveStrength = (prefs[Keys.SCREEN_CURVE] ?: NexVrSettings.DEFAULT.screenCurveStrength)
                .coerceIn(0.0f, 1.0f),
            screenDistanceMeters = (prefs[Keys.SCREEN_DISTANCE] ?: NexVrSettings.DEFAULT.screenDistanceMeters)
                .coerceIn(1.6f, 5.0f),
            brightnessBoost = (prefs[Keys.BRIGHTNESS_BOOST] ?: NexVrSettings.DEFAULT.brightnessBoost)
                .coerceIn(0.7f, 1.5f),
            sharpeningEnabled = prefs[Keys.SHARPENING] ?: NexVrSettings.DEFAULT.sharpeningEnabled,
            audioVolume = (prefs[Keys.AUDIO_VOLUME] ?: NexVrSettings.DEFAULT.audioVolume)
                .coerceIn(0.0f, 1.0f),
            spatialAudioHint = prefs[Keys.SPATIAL_AUDIO] ?: NexVrSettings.DEFAULT.spatialAudioHint,
            performancePreset = PerformancePreset.fromName(prefs[Keys.PERFORMANCE_PRESET]),
            autoDetectFormat = prefs[Keys.AUTO_DETECT_FORMAT] ?: NexVrSettings.DEFAULT.autoDetectFormat,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: NexVrSettings.DEFAULT.keepScreenOn
        )
    }

    suspend fun setVrModeEnabled(enabled: Boolean) = update { it[Keys.VR_MODE] = enabled }
    suspend fun setHeadTrackingEnabled(enabled: Boolean) = update { it[Keys.HEAD_TRACKING] = enabled }
    suspend fun setGyroSensitivity(value: Float) = update {
        it[Keys.GYRO_SENSITIVITY] = value.coerceIn(0.3f, 2.5f)
    }
    suspend fun setIpdMm(value: Float) = update {
        it[Keys.IPD_MM] = value.coerceIn(55.0f, 75.0f)
    }
    suspend fun setFovDegrees(value: Float) = update {
        it[Keys.FOV_DEGREES] = value.coerceIn(70.0f, 115.0f)
    }
    suspend fun setBarrelDistortionEnabled(enabled: Boolean) = update {
        it[Keys.BARREL_DISTORTION] = enabled
    }
    suspend fun setScreenCurveStrength(value: Float) = update {
        it[Keys.SCREEN_CURVE] = value.coerceIn(0.0f, 1.0f)
    }
    suspend fun setScreenDistanceMeters(value: Float) = update {
        it[Keys.SCREEN_DISTANCE] = value.coerceIn(1.6f, 5.0f)
    }
    suspend fun setBrightnessBoost(value: Float) = update {
        it[Keys.BRIGHTNESS_BOOST] = value.coerceIn(0.7f, 1.5f)
    }
    suspend fun setSharpeningEnabled(enabled: Boolean) = update { it[Keys.SHARPENING] = enabled }
    suspend fun setAudioVolume(value: Float) = update {
        it[Keys.AUDIO_VOLUME] = value.coerceIn(0.0f, 1.0f)
    }
    suspend fun setSpatialAudioHint(enabled: Boolean) = update { it[Keys.SPATIAL_AUDIO] = enabled }
    suspend fun setPerformancePreset(preset: PerformancePreset) = update {
        it[Keys.PERFORMANCE_PRESET] = preset.name
    }
    suspend fun setAutoDetectFormat(enabled: Boolean) = update { it[Keys.AUTO_DETECT_FORMAT] = enabled }
    suspend fun setKeepScreenOn(enabled: Boolean) = update { it[Keys.KEEP_SCREEN_ON] = enabled }

    suspend fun resetToDefaults() {
        context.settingsDataStore.edit { it.clear() }
    }

    private suspend fun update(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.settingsDataStore.edit(block)
    }
}
