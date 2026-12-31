package com.nexvr.app.data.model

import com.nexvr.app.i18n.AppLanguage

enum class RoomEnvironment(
    val label: String,
    val subtitle: String,
    val shaderId: Int
) {
    MY_ROOM("My Room", "Live rear camera", 0),
    STARRY_NIGHT("Starry Night", "Clear cosmos", 1),
    LAKE_SUNRISE("Lake Sunrise", "Morning shore", 2),
    VENICE_SUNSET("Sunset Coast", "Warm twilight", 3),
    CLOUDY_HILLS("Cloudy Hills", "Misty valley", 4),
    PINK_DAWN("Pink Dawn", "Pastel horizon", 5),
    SNOWY_FOREST("Snowy Forest", "Alpine pines", 6),
    OCEAN_SHORE("Ocean Shore", "Coastal waves", 7),
    SKY_MIRROR("Sky Mirror", "Pure sky dome", 8);

    companion object {
        fun fromName(name: String?): RoomEnvironment =
            entries.firstOrNull { it.name == name } ?: MY_ROOM
    }
}

data class NexVrSettings(
    val vrModeEnabled: Boolean = true,
    val headTrackingEnabled: Boolean = true,
    val gyroSensitivity: Float = 1.0f,
    val ipdMm: Float = 63.0f,
    val screenToLensMm: Float = 52.0f,
    val fovDegrees: Float = 92.0f,
    val barrelDistortionEnabled: Boolean = true,
    val edgeStraightening: Float = 0.14f,
    val screenCurveStrength: Float = 0.35f,
    val screenDistanceMeters: Float = 3.4f,
    val brightnessBoost: Float = 1.05f,
    val screenLight: Float = 0.85f,
    val sharpeningEnabled: Boolean = true,
    val textSharpness: Float = 1.0f,
    val audioVolume: Float = 1.0f,
    val spatialAudioHint: Boolean = true,
    val performancePreset: PerformancePreset = PerformancePreset.BALANCED,
    val saveBattery: Boolean = false,
    val cameraSleepDuringFilm: Boolean = true,
    val autoDetectFormat: Boolean = true,
    val keepScreenOn: Boolean = true,
    val appLanguage: AppLanguage = AppLanguage.ENGLISH,
    val lastUpdateCheckMs: Long = 0L,
    // Camera Passthrough & Calibration
    val passthroughEnabled: Boolean = true,
    val roomEnvironment: RoomEnvironment = RoomEnvironment.MY_ROOM,
    val passthroughZoom: Float = 1.0f,
    val passthroughOffsetX: Float = 0.0f,
    val passthroughOffsetY: Float = 0.0f,
    val passthroughBrightness: Float = 1.0f,
    val passthroughDimming: Float = 0.10f,
    // Virtual Window Distance, Scale & Positioning (comfortable recessed default)
    val windowDistanceMeters: Float = 2.05f, // 1.2m (closer) .. 3.2m (farther)
    val windowScale: Float = 0.90f,          // 0.65x .. 1.15x
    val interfaceOffsetX: Float = 0.0f,      // -0.15 .. +0.15
    val interfaceOffsetY: Float = 0.0f,      // -0.15 .. +0.15
    val uiConvergenceOffset: Float = 0.012f,
    val headAnchorUiEnabled: Boolean = true,
    // Hand Tracking, Pointer, Gaze Fallback & Gestures
    val handTrackingEnabled: Boolean = true,
    val showHandSkeleton: Boolean = true,
    val pointerVisible: Boolean = true,
    val mirrorHandX: Boolean = false,
    val pointerSmoothing: Float = 0.42f,
    val pinchThreshold: Float = 0.36f,
    val openPalmHoldMs: Long = 450L,
    val openPalmMenuEnabled: Boolean = false, // Disabled by default so menus never auto-open
    val gazeFallbackEnabled: Boolean = true,  // Center gaze reticle + dwell/button click when no hand in view
    val gazeDwellMs: Long = 1150L,
    val twoHandResizeEnabled: Boolean = true,
    // Cinema Mode Settings
    val cinemaScreenSize: Float = 1.0f,
    val cinemaScreenDistance: Float = 3.6f,
    val cinemaHidePointer: Boolean = true,
    val cinemaTheaterLighting: Float = 0.25f
) {
    /**
     * Maps viewing distance (1.2m..3.2m) + user scale into a comfortable recessed scale so
     * floating menus and windows never crowd the user's eyes.
     */
    val effectiveUiScale: Float
        get() {
            val distanceFactor = (1.52f / windowDistanceMeters.coerceIn(1.2f, 3.2f)).coerceIn(0.48f, 1.10f)
            return (distanceFactor * windowScale).coerceIn(0.48f, 1.10f)
        }

    /**
     * Scales optical zoom factor slightly based on physical Screen-to-Lens distance (35mm..80mm).
     */
    val lensOpticalScale: Float
        get() = (52.0f / screenToLensMm.coerceIn(35.0f, 80.0f)).coerceIn(0.75f, 1.35f)

    companion object {
        val DEFAULT = NexVrSettings()
    }
}
