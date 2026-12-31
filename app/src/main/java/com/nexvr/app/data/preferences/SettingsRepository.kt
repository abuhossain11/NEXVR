package com.nexvr.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.data.model.PerformancePreset
import com.nexvr.app.data.model.RoomEnvironment
import com.nexvr.app.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "nexvr_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val VR_MODE = booleanPreferencesKey("vr_mode_enabled")
        val HEAD_TRACKING = booleanPreferencesKey("head_tracking_enabled")
        val GYRO_SENSITIVITY = floatPreferencesKey("gyro_sensitivity")
        val IPD_MM = floatPreferencesKey("ipd_mm")
        val SCREEN_TO_LENS_MM = floatPreferencesKey("screen_to_lens_mm")
        val FOV_DEGREES = floatPreferencesKey("fov_degrees")
        val BARREL_DISTORTION = booleanPreferencesKey("barrel_distortion_enabled")
        val EDGE_STRAIGHTENING = floatPreferencesKey("edge_straightening")
        val SCREEN_CURVE = floatPreferencesKey("screen_curve_strength")
        val SCREEN_DISTANCE = floatPreferencesKey("screen_distance_meters")
        val BRIGHTNESS_BOOST = floatPreferencesKey("brightness_boost")
        val SCREEN_LIGHT = floatPreferencesKey("screen_light")
        val SHARPENING = booleanPreferencesKey("sharpening_enabled")
        val TEXT_SHARPNESS = floatPreferencesKey("text_sharpness")
        val PIXEL_SOFTENING = floatPreferencesKey("pixel_softening")
        val LIQUID_GLASS = booleanPreferencesKey("liquid_glass_enabled")
        val START_IN_SCENE = booleanPreferencesKey("start_in_scene")
        val LAST_SCENE_ENV = stringPreferencesKey("last_scene_environment")
        val AUDIO_VOLUME = floatPreferencesKey("audio_volume")
        val SPATIAL_AUDIO = booleanPreferencesKey("spatial_audio_hint")
        val PERFORMANCE_PRESET = stringPreferencesKey("performance_preset")
        val SAVE_BATTERY = booleanPreferencesKey("save_battery")
        val CAMERA_SLEEP_DURING_FILM = booleanPreferencesKey("camera_sleep_during_film")
        val AUTO_DETECT_FORMAT = booleanPreferencesKey("auto_detect_format")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")

        val PASSTHROUGH_ENABLED = booleanPreferencesKey("passthrough_enabled")
        val ROOM_ENVIRONMENT = stringPreferencesKey("room_environment")
        val PASSTHROUGH_ZOOM = floatPreferencesKey("passthrough_zoom")
        val PASSTHROUGH_OFFSET_X = floatPreferencesKey("passthrough_offset_x")
        val PASSTHROUGH_OFFSET_Y = floatPreferencesKey("passthrough_offset_y")
        val PASSTHROUGH_BRIGHTNESS = floatPreferencesKey("passthrough_brightness")
        val PASSTHROUGH_DIMMING = floatPreferencesKey("passthrough_dimming")
        val FLASHLIGHT_ENABLED = booleanPreferencesKey("flashlight_enabled")
        val CAMERA_FLIP_180 = booleanPreferencesKey("camera_flip_180")

        val WINDOW_DISTANCE = floatPreferencesKey("window_distance_meters")
        val WINDOW_SCALE = floatPreferencesKey("window_scale")
        val WINDOW_CURVE = floatPreferencesKey("window_curve_strength")
        val INTERFACE_OFFSET_X = floatPreferencesKey("interface_offset_x")
        val INTERFACE_OFFSET_Y = floatPreferencesKey("interface_offset_y")
        val DOCK_OFFSET_X = floatPreferencesKey("dock_offset_x")
        val DOCK_OFFSET_Y = floatPreferencesKey("dock_offset_y")
        val DOCK_VISIBLE = booleanPreferencesKey("dock_visible")
        val UI_CONVERGENCE = floatPreferencesKey("ui_convergence_offset")
        val HEAD_ANCHOR_UI = booleanPreferencesKey("head_anchor_ui_enabled")

        val HAND_TRACKING = booleanPreferencesKey("hand_tracking_enabled")
        val SHOW_HAND_SKELETON = booleanPreferencesKey("show_hand_skeleton")
        val POINTER_VISIBLE = booleanPreferencesKey("pointer_visible")
        val MIRROR_HAND_X = booleanPreferencesKey("mirror_hand_x")
        val POINTER_SMOOTHING = floatPreferencesKey("pointer_smoothing")
        val PINCH_THRESHOLD = floatPreferencesKey("pinch_threshold")
        val OPEN_PALM_HOLD_MS = longPreferencesKey("open_palm_hold_ms")
        val OPEN_PALM_MENU_ENABLED = booleanPreferencesKey("open_palm_menu_enabled")
        val GAZE_FALLBACK_ENABLED = booleanPreferencesKey("gaze_fallback_enabled")
        val GAZE_AUTO_DWELL_CLICK = booleanPreferencesKey("gaze_auto_dwell_click_enabled")
        val GAZE_DWELL_MS = longPreferencesKey("gaze_dwell_ms")
        val VOLUME_BUTTON_CLICK = booleanPreferencesKey("volume_button_click_enabled")
        val TWO_HAND_RESIZE = booleanPreferencesKey("two_hand_resize_enabled")

        val CINEMA_SCREEN_SIZE = floatPreferencesKey("cinema_screen_size")
        val CINEMA_SCREEN_DISTANCE = floatPreferencesKey("cinema_screen_distance")
        val CINEMA_HIDE_POINTER = booleanPreferencesKey("cinema_hide_pointer")
        val CINEMA_THEATER_LIGHTING = floatPreferencesKey("cinema_theater_lighting")
        val SOUND_EFFECTS_ENABLED = booleanPreferencesKey("sound_effects_enabled")
        val DEV_CONTACT_NUMBER = stringPreferencesKey("developer_contact_number")
        val SUPPORT_CONTACT = stringPreferencesKey("support_contact")
        val SUPPORT_INFO = stringPreferencesKey("support_info")
    }

    val settingsFlow: Flow<NexVrSettings> = context.settingsDataStore.data.map { prefs ->
        val startInSceneVal = prefs[Keys.START_IN_SCENE] ?: NexVrSettings.DEFAULT.startInScene
        val storedEnv = RoomEnvironment.fromName(prefs[Keys.ROOM_ENVIRONMENT])
        val effectiveEnv = if (startInSceneVal && storedEnv == RoomEnvironment.MY_ROOM) {
            RoomEnvironment.fromName(prefs[Keys.LAST_SCENE_ENV]).takeIf { it != RoomEnvironment.MY_ROOM }
                ?: RoomEnvironment.STARRY_NIGHT
        } else {
            storedEnv
        }
        NexVrSettings(
            vrModeEnabled = prefs[Keys.VR_MODE] ?: NexVrSettings.DEFAULT.vrModeEnabled,
            headTrackingEnabled = prefs[Keys.HEAD_TRACKING] ?: NexVrSettings.DEFAULT.headTrackingEnabled,
            gyroSensitivity = (prefs[Keys.GYRO_SENSITIVITY] ?: NexVrSettings.DEFAULT.gyroSensitivity)
                .coerceIn(0.3f, 2.5f),
            ipdMm = (prefs[Keys.IPD_MM] ?: NexVrSettings.DEFAULT.ipdMm).coerceIn(55.0f, 75.0f),
            screenToLensMm = (prefs[Keys.SCREEN_TO_LENS_MM] ?: NexVrSettings.DEFAULT.screenToLensMm)
                .coerceIn(35.0f, 80.0f),
            fovDegrees = (prefs[Keys.FOV_DEGREES] ?: NexVrSettings.DEFAULT.fovDegrees)
                .coerceIn(70.0f, 115.0f),
            barrelDistortionEnabled = prefs[Keys.BARREL_DISTORTION]
                ?: NexVrSettings.DEFAULT.barrelDistortionEnabled,
            edgeStraightening = (prefs[Keys.EDGE_STRAIGHTENING] ?: NexVrSettings.DEFAULT.edgeStraightening)
                .coerceIn(0.0f, 0.32f),
            screenCurveStrength = (prefs[Keys.SCREEN_CURVE] ?: NexVrSettings.DEFAULT.screenCurveStrength)
                .coerceIn(0.0f, 1.0f),
            screenDistanceMeters = (prefs[Keys.SCREEN_DISTANCE] ?: NexVrSettings.DEFAULT.screenDistanceMeters)
                .coerceIn(1.6f, 5.0f),
            brightnessBoost = (prefs[Keys.BRIGHTNESS_BOOST] ?: NexVrSettings.DEFAULT.brightnessBoost)
                .coerceIn(0.7f, 1.5f),
            screenLight = (prefs[Keys.SCREEN_LIGHT] ?: NexVrSettings.DEFAULT.screenLight)
                .coerceIn(0.35f, 1.0f),
            sharpeningEnabled = prefs[Keys.SHARPENING] ?: NexVrSettings.DEFAULT.sharpeningEnabled,
            textSharpness = (prefs[Keys.TEXT_SHARPNESS] ?: NexVrSettings.DEFAULT.textSharpness)
                .coerceIn(0.85f, 1.25f),
            pixelSoftening = (prefs[Keys.PIXEL_SOFTENING] ?: NexVrSettings.DEFAULT.pixelSoftening)
                .coerceIn(0.0f, 0.75f),
            liquidGlassEnabled = prefs[Keys.LIQUID_GLASS] ?: NexVrSettings.DEFAULT.liquidGlassEnabled,
            startInScene = startInSceneVal,
            audioVolume = (prefs[Keys.AUDIO_VOLUME] ?: NexVrSettings.DEFAULT.audioVolume)
                .coerceIn(0.0f, 1.0f),
            spatialAudioHint = prefs[Keys.SPATIAL_AUDIO] ?: NexVrSettings.DEFAULT.spatialAudioHint,
            performancePreset = PerformancePreset.fromName(prefs[Keys.PERFORMANCE_PRESET]),
            saveBattery = prefs[Keys.SAVE_BATTERY] ?: NexVrSettings.DEFAULT.saveBattery,
            cameraSleepDuringFilm = prefs[Keys.CAMERA_SLEEP_DURING_FILM]
                ?: NexVrSettings.DEFAULT.cameraSleepDuringFilm,
            autoDetectFormat = prefs[Keys.AUTO_DETECT_FORMAT] ?: NexVrSettings.DEFAULT.autoDetectFormat,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: NexVrSettings.DEFAULT.keepScreenOn,
            appLanguage = AppLanguage.fromName(prefs[Keys.APP_LANGUAGE]),
            lastUpdateCheckMs = prefs[Keys.LAST_UPDATE_CHECK_MS] ?: 0L,
            passthroughEnabled = effectiveEnv == RoomEnvironment.MY_ROOM &&
                (prefs[Keys.PASSTHROUGH_ENABLED] ?: NexVrSettings.DEFAULT.passthroughEnabled),
            roomEnvironment = effectiveEnv,
            passthroughZoom = (prefs[Keys.PASSTHROUGH_ZOOM] ?: NexVrSettings.DEFAULT.passthroughZoom)
                .coerceIn(0.75f, 1.6f),
            passthroughOffsetX = (prefs[Keys.PASSTHROUGH_OFFSET_X] ?: NexVrSettings.DEFAULT.passthroughOffsetX)
                .coerceIn(-0.25f, 0.25f),
            passthroughOffsetY = (prefs[Keys.PASSTHROUGH_OFFSET_Y] ?: NexVrSettings.DEFAULT.passthroughOffsetY)
                .coerceIn(-0.25f, 0.25f),
            passthroughBrightness = (prefs[Keys.PASSTHROUGH_BRIGHTNESS]
                ?: NexVrSettings.DEFAULT.passthroughBrightness).coerceIn(0.5f, 1.5f),
            passthroughDimming = (prefs[Keys.PASSTHROUGH_DIMMING]
                ?: NexVrSettings.DEFAULT.passthroughDimming).coerceIn(0.0f, 0.85f),
            flashlightEnabled = prefs[Keys.FLASHLIGHT_ENABLED] ?: NexVrSettings.DEFAULT.flashlightEnabled,
            cameraFlip180 = prefs[Keys.CAMERA_FLIP_180] ?: NexVrSettings.DEFAULT.cameraFlip180,
            windowDistanceMeters = (prefs[Keys.WINDOW_DISTANCE] ?: NexVrSettings.DEFAULT.windowDistanceMeters)
                .coerceIn(1.2f, 3.2f),
            windowScale = (prefs[Keys.WINDOW_SCALE] ?: NexVrSettings.DEFAULT.windowScale)
                .coerceIn(0.65f, 1.15f),
            windowCurveStrength = (prefs[Keys.WINDOW_CURVE] ?: NexVrSettings.DEFAULT.windowCurveStrength)
                .coerceIn(0.0f, 1.0f),
            interfaceOffsetX = (prefs[Keys.INTERFACE_OFFSET_X] ?: NexVrSettings.DEFAULT.interfaceOffsetX)
                .coerceIn(-0.15f, 0.15f),
            interfaceOffsetY = (prefs[Keys.INTERFACE_OFFSET_Y] ?: NexVrSettings.DEFAULT.interfaceOffsetY)
                .coerceIn(-0.15f, 0.15f),
            dockOffsetX = (prefs[Keys.DOCK_OFFSET_X] ?: NexVrSettings.DEFAULT.dockOffsetX)
                .coerceIn(-0.25f, 0.25f),
            dockOffsetY = (prefs[Keys.DOCK_OFFSET_Y] ?: NexVrSettings.DEFAULT.dockOffsetY)
                .coerceIn(-0.25f, 0.10f),
            dockVisible = prefs[Keys.DOCK_VISIBLE] ?: NexVrSettings.DEFAULT.dockVisible,
            uiConvergenceOffset = (prefs[Keys.UI_CONVERGENCE] ?: NexVrSettings.DEFAULT.uiConvergenceOffset)
                .coerceIn(-0.08f, 0.08f),
            headAnchorUiEnabled = prefs[Keys.HEAD_ANCHOR_UI] ?: NexVrSettings.DEFAULT.headAnchorUiEnabled,
            handTrackingEnabled = prefs[Keys.HAND_TRACKING] ?: NexVrSettings.DEFAULT.handTrackingEnabled,
            showHandSkeleton = prefs[Keys.SHOW_HAND_SKELETON] ?: NexVrSettings.DEFAULT.showHandSkeleton,
            pointerVisible = prefs[Keys.POINTER_VISIBLE] ?: NexVrSettings.DEFAULT.pointerVisible,
            mirrorHandX = prefs[Keys.MIRROR_HAND_X] ?: NexVrSettings.DEFAULT.mirrorHandX,
            pointerSmoothing = (prefs[Keys.POINTER_SMOOTHING] ?: NexVrSettings.DEFAULT.pointerSmoothing)
                .coerceIn(0.15f, 0.85f),
            pinchThreshold = (prefs[Keys.PINCH_THRESHOLD] ?: NexVrSettings.DEFAULT.pinchThreshold)
                .coerceIn(0.22f, 0.52f),
            openPalmHoldMs = (prefs[Keys.OPEN_PALM_HOLD_MS] ?: NexVrSettings.DEFAULT.openPalmHoldMs)
                .coerceIn(250L, 1200L),
            openPalmMenuEnabled = prefs[Keys.OPEN_PALM_MENU_ENABLED]
                ?: NexVrSettings.DEFAULT.openPalmMenuEnabled,
            gazeFallbackEnabled = prefs[Keys.GAZE_FALLBACK_ENABLED]
                ?: NexVrSettings.DEFAULT.gazeFallbackEnabled,
            gazeAutoDwellClickEnabled = prefs[Keys.GAZE_AUTO_DWELL_CLICK]
                ?: NexVrSettings.DEFAULT.gazeAutoDwellClickEnabled,
            gazeDwellMs = (prefs[Keys.GAZE_DWELL_MS] ?: NexVrSettings.DEFAULT.gazeDwellMs)
                .coerceIn(650L, 2500L),
            volumeButtonClickEnabled = prefs[Keys.VOLUME_BUTTON_CLICK]
                ?: NexVrSettings.DEFAULT.volumeButtonClickEnabled,
            twoHandResizeEnabled = prefs[Keys.TWO_HAND_RESIZE] ?: NexVrSettings.DEFAULT.twoHandResizeEnabled,
            cinemaScreenSize = (prefs[Keys.CINEMA_SCREEN_SIZE] ?: NexVrSettings.DEFAULT.cinemaScreenSize)
                .coerceIn(0.60f, 1.50f),
            cinemaScreenDistance = (prefs[Keys.CINEMA_SCREEN_DISTANCE]
                ?: NexVrSettings.DEFAULT.cinemaScreenDistance).coerceIn(2.0f, 5.0f),
            cinemaHidePointer = prefs[Keys.CINEMA_HIDE_POINTER] ?: NexVrSettings.DEFAULT.cinemaHidePointer,
            cinemaTheaterLighting = (prefs[Keys.CINEMA_THEATER_LIGHTING]
                ?: NexVrSettings.DEFAULT.cinemaTheaterLighting).coerceIn(0.0f, 0.8f),
            soundEffectsEnabled = prefs[Keys.SOUND_EFFECTS_ENABLED]
                ?: NexVrSettings.DEFAULT.soundEffectsEnabled,
            developerContactNumber = prefs[Keys.DEV_CONTACT_NUMBER].orEmpty(),
            supportContact = prefs[Keys.SUPPORT_CONTACT].orEmpty(),
            supportInfo = prefs[Keys.SUPPORT_INFO].orEmpty()
        )
    }

    suspend fun setVrModeEnabled(enabled: Boolean) = update { it[Keys.VR_MODE] = enabled }
    suspend fun setHeadTrackingEnabled(enabled: Boolean) = update { it[Keys.HEAD_TRACKING] = enabled }
    suspend fun setGyroSensitivity(value: Float) = update { it[Keys.GYRO_SENSITIVITY] = value.coerceIn(0.3f, 2.5f) }
    suspend fun setIpdMm(value: Float) = update { it[Keys.IPD_MM] = value.coerceIn(55.0f, 75.0f) }
    suspend fun setScreenToLensMm(value: Float) = update { it[Keys.SCREEN_TO_LENS_MM] = value.coerceIn(35.0f, 80.0f) }
    suspend fun setFovDegrees(value: Float) = update { it[Keys.FOV_DEGREES] = value.coerceIn(70.0f, 115.0f) }
    suspend fun setBarrelDistortionEnabled(enabled: Boolean) = update { it[Keys.BARREL_DISTORTION] = enabled }
    suspend fun setEdgeStraightening(value: Float) = update { it[Keys.EDGE_STRAIGHTENING] = value.coerceIn(0.0f, 0.32f) }
    suspend fun setScreenCurveStrength(value: Float) = update { it[Keys.SCREEN_CURVE] = value.coerceIn(0.0f, 1.0f) }
    suspend fun setScreenDistanceMeters(value: Float) = update { it[Keys.SCREEN_DISTANCE] = value.coerceIn(1.6f, 5.0f) }
    suspend fun setBrightnessBoost(value: Float) = update { it[Keys.BRIGHTNESS_BOOST] = value.coerceIn(0.7f, 1.5f) }
    suspend fun setScreenLight(value: Float) = update { it[Keys.SCREEN_LIGHT] = value.coerceIn(0.35f, 1.0f) }
    suspend fun setSharpeningEnabled(enabled: Boolean) = update { it[Keys.SHARPENING] = enabled }
    suspend fun setTextSharpness(value: Float) = update { it[Keys.TEXT_SHARPNESS] = value.coerceIn(0.85f, 1.25f) }
    suspend fun setPixelSoftening(value: Float) = update { it[Keys.PIXEL_SOFTENING] = value.coerceIn(0.0f, 0.75f) }
    suspend fun setLiquidGlassEnabled(enabled: Boolean) = update { it[Keys.LIQUID_GLASS] = enabled }
    suspend fun setStartInScene(enabled: Boolean) = update {
        it[Keys.START_IN_SCENE] = enabled
        if (enabled) {
            val currentEnv = RoomEnvironment.fromName(it[Keys.ROOM_ENVIRONMENT])
            if (currentEnv == RoomEnvironment.MY_ROOM) {
                val fallback = RoomEnvironment.fromName(it[Keys.LAST_SCENE_ENV]).takeIf { e -> e != RoomEnvironment.MY_ROOM }
                    ?: RoomEnvironment.STARRY_NIGHT
                it[Keys.ROOM_ENVIRONMENT] = fallback.name
                it[Keys.PASSTHROUGH_ENABLED] = false
            }
        }
    }
    suspend fun setAudioVolume(value: Float) = update { it[Keys.AUDIO_VOLUME] = value.coerceIn(0.0f, 1.0f) }
    suspend fun setSpatialAudioHint(enabled: Boolean) = update { it[Keys.SPATIAL_AUDIO] = enabled }
    suspend fun setPerformancePreset(preset: PerformancePreset) = update { it[Keys.PERFORMANCE_PRESET] = preset.name }
    suspend fun setSaveBattery(enabled: Boolean) = update {
        it[Keys.SAVE_BATTERY] = enabled
        it[Keys.PERFORMANCE_PRESET] = if (enabled) PerformancePreset.BATTERY_SAVER.name else PerformancePreset.BALANCED.name
    }
    suspend fun setCameraSleepDuringFilm(enabled: Boolean) = update { it[Keys.CAMERA_SLEEP_DURING_FILM] = enabled }
    suspend fun setAutoDetectFormat(enabled: Boolean) = update { it[Keys.AUTO_DETECT_FORMAT] = enabled }
    suspend fun setKeepScreenOn(enabled: Boolean) = update { it[Keys.KEEP_SCREEN_ON] = enabled }
    suspend fun setAppLanguage(language: AppLanguage) = update { it[Keys.APP_LANGUAGE] = language.name }
    suspend fun setLastUpdateCheckMs(ts: Long) = update { it[Keys.LAST_UPDATE_CHECK_MS] = ts }

    suspend fun setPassthroughEnabled(enabled: Boolean) = update { it[Keys.PASSTHROUGH_ENABLED] = enabled }
    suspend fun setRoomEnvironment(env: RoomEnvironment) = update {
        it[Keys.ROOM_ENVIRONMENT] = env.name
        it[Keys.PASSTHROUGH_ENABLED] = (env == RoomEnvironment.MY_ROOM)
        if (env != RoomEnvironment.MY_ROOM) {
            it[Keys.LAST_SCENE_ENV] = env.name
        }
    }
    suspend fun setFlashlightEnabled(enabled: Boolean) = update { it[Keys.FLASHLIGHT_ENABLED] = enabled }
    suspend fun setCameraFlip180(enabled: Boolean) = update { it[Keys.CAMERA_FLIP_180] = enabled }
    suspend fun setPassthroughZoom(value: Float) = update { it[Keys.PASSTHROUGH_ZOOM] = value.coerceIn(0.75f, 1.6f) }
    suspend fun setPassthroughOffsetX(value: Float) = update { it[Keys.PASSTHROUGH_OFFSET_X] = value.coerceIn(-0.25f, 0.25f) }
    suspend fun setPassthroughOffsetY(value: Float) = update { it[Keys.PASSTHROUGH_OFFSET_Y] = value.coerceIn(-0.25f, 0.25f) }
    suspend fun setPassthroughBrightness(value: Float) = update { it[Keys.PASSTHROUGH_BRIGHTNESS] = value.coerceIn(0.5f, 1.5f) }
    suspend fun setPassthroughDimming(value: Float) = update { it[Keys.PASSTHROUGH_DIMMING] = value.coerceIn(0.0f, 0.85f) }

    suspend fun setWindowDistanceMeters(value: Float) = update { it[Keys.WINDOW_DISTANCE] = value.coerceIn(1.2f, 3.2f) }
    suspend fun setWindowScale(value: Float) = update { it[Keys.WINDOW_SCALE] = value.coerceIn(0.65f, 1.15f) }
    suspend fun setWindowCurveStrength(value: Float) = update { it[Keys.WINDOW_CURVE] = value.coerceIn(0.0f, 1.0f) }
    suspend fun setInterfaceOffsetX(value: Float) = update { it[Keys.INTERFACE_OFFSET_X] = value.coerceIn(-0.15f, 0.15f) }
    suspend fun setInterfaceOffsetY(value: Float) = update { it[Keys.INTERFACE_OFFSET_Y] = value.coerceIn(-0.15f, 0.15f) }
    suspend fun setDockPosition(x: Float, y: Float) = update {
        it[Keys.DOCK_OFFSET_X] = x.coerceIn(-0.25f, 0.25f)
        it[Keys.DOCK_OFFSET_Y] = y.coerceIn(-0.25f, 0.10f)
    }
    suspend fun setDockVisible(visible: Boolean) = update { it[Keys.DOCK_VISIBLE] = visible }
    suspend fun setUiConvergenceOffset(value: Float) = update { it[Keys.UI_CONVERGENCE] = value.coerceIn(-0.08f, 0.08f) }
    suspend fun setHeadAnchorUiEnabled(enabled: Boolean) = update { it[Keys.HEAD_ANCHOR_UI] = enabled }

    suspend fun setHandTrackingEnabled(enabled: Boolean) = update { it[Keys.HAND_TRACKING] = enabled }
    suspend fun setShowHandSkeleton(enabled: Boolean) = update { it[Keys.SHOW_HAND_SKELETON] = enabled }
    suspend fun setPointerVisible(enabled: Boolean) = update { it[Keys.POINTER_VISIBLE] = enabled }
    suspend fun setMirrorHandX(enabled: Boolean) = update { it[Keys.MIRROR_HAND_X] = enabled }
    suspend fun setPointerSmoothing(value: Float) = update { it[Keys.POINTER_SMOOTHING] = value.coerceIn(0.15f, 0.85f) }
    suspend fun setPinchThreshold(value: Float) = update { it[Keys.PINCH_THRESHOLD] = value.coerceIn(0.22f, 0.52f) }
    suspend fun setOpenPalmHoldMs(value: Long) = update { it[Keys.OPEN_PALM_HOLD_MS] = value.coerceIn(250L, 1200L) }
    suspend fun setOpenPalmMenuEnabled(enabled: Boolean) = update { it[Keys.OPEN_PALM_MENU_ENABLED] = enabled }
    suspend fun setGazeFallbackEnabled(enabled: Boolean) = update { it[Keys.GAZE_FALLBACK_ENABLED] = enabled }
    suspend fun setGazeAutoDwellClickEnabled(enabled: Boolean) = update { it[Keys.GAZE_AUTO_DWELL_CLICK] = enabled }
    suspend fun setGazeDwellMs(value: Long) = update { it[Keys.GAZE_DWELL_MS] = value.coerceIn(650L, 2500L) }
    suspend fun setVolumeButtonClickEnabled(enabled: Boolean) = update { it[Keys.VOLUME_BUTTON_CLICK] = enabled }
    suspend fun setTwoHandResizeEnabled(enabled: Boolean) = update { it[Keys.TWO_HAND_RESIZE] = enabled }

    suspend fun setCinemaScreenSize(value: Float) = update { it[Keys.CINEMA_SCREEN_SIZE] = value.coerceIn(0.60f, 1.50f) }
    suspend fun setCinemaScreenDistance(value: Float) = update { it[Keys.CINEMA_SCREEN_DISTANCE] = value.coerceIn(2.0f, 5.0f) }
    suspend fun setCinemaHidePointer(enabled: Boolean) = update { it[Keys.CINEMA_HIDE_POINTER] = enabled }
    suspend fun setCinemaTheaterLighting(value: Float) = update { it[Keys.CINEMA_THEATER_LIGHTING] = value.coerceIn(0.0f, 0.8f) }
    suspend fun setSoundEffectsEnabled(enabled: Boolean) = update { it[Keys.SOUND_EFFECTS_ENABLED] = enabled }
    suspend fun setDeveloperPlaceholders(contactNumber: String, supportContact: String, supportInfo: String) = update {
        it[Keys.DEV_CONTACT_NUMBER] = contactNumber.trim()
        it[Keys.SUPPORT_CONTACT] = supportContact.trim()
        it[Keys.SUPPORT_INFO] = supportInfo.trim()
    }

    suspend fun resetToDefaults() {
        context.settingsDataStore.edit { it.clear() }
    }

    private suspend fun update(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.settingsDataStore.edit(block)
    }
}
