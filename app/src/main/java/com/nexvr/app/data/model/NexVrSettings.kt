package com.nexvr.app.data.model

import com.nexvr.app.i18n.AppLanguage

enum class RoomEnvironment(
    val label: String,
    val subtitle: String,
    val shaderId: Int
) {
    MY_ROOM("My Room", "Live rear camera", 0),
    MOUNTAIN_SUNSET("Mountain Sunset", "Golden alpine ridges", 1),
    SNOW_FOREST("Snow Forest", "Winter alpine pines", 2),
    STARRY_NIGHT("Starry Night", "Clear cosmos", 3),
    VENICE("Floating in Venice", "Grand canal twilight", 4),
    CLOUDY_HILLS("Cloudy Hills", "Drifting valley mist", 5),
    SKY_MIRROR("Mirror of the Sky", "Reflective sky dome", 6);

    companion object {
        val VIRTUAL_SCENES: List<RoomEnvironment>
            get() = entries.filter { it != MY_ROOM }

        fun fromName(name: String?): RoomEnvironment = when (name) {
            "LAKE_SUNRISE", "VENICE_SUNSET", "PINK_DAWN" -> MOUNTAIN_SUNSET
            "SNOWY_FOREST" -> SNOW_FOREST
            "OCEAN_SHORE" -> SKY_MIRROR
            else -> entries.firstOrNull { it.name == name } ?: MY_ROOM
        }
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
    val pixelSoftening: Float = 0.0f,
    val liquidGlassEnabled: Boolean = true,
    val startInScene: Boolean = false,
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
    val flashlightEnabled: Boolean = false,
    val cameraFlip180: Boolean = false,
    // Virtual Window Distance, Curve, Scale & Dock Positioning
    val windowDistanceMeters: Float = 2.05f, // 1.2m (closer) .. 3.2m (farther)
    val windowScale: Float = 0.90f,          // 0.65x .. 1.15x
    val windowCurveStrength: Float = 0.50f,  // 0.0 .. 1.0 (curved 3D window tilt)
    val interfaceOffsetX: Float = 0.0f,      // -0.15 .. +0.15
    val interfaceOffsetY: Float = 0.0f,      // -0.15 .. +0.15
    val dockOffsetX: Float = 0.0f,           // -0.25 .. +0.25
    val dockOffsetY: Float = 0.0f,           // -0.25 .. +0.10
    val dockVisible: Boolean = true,
    val uiConvergenceOffset: Float = 0.0f,   // -0.08 .. +0.08 (0.0 = symmetric screen centers)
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
    val gazeFallbackEnabled: Boolean = true,  // Show center gaze reticle when no hand is in view
    val gazeAutoDwellClickEnabled: Boolean = false, // Disabled by default to prevent accidental timer clicks
    val gazeDwellMs: Long = 1150L,
    val volumeButtonClickEnabled: Boolean = true,
    val twoHandResizeEnabled: Boolean = true,
    // Cinema Mode & Developer Editable Placeholders
    val cinemaScreenSize: Float = 1.0f,
    val cinemaScreenDistance: Float = 3.6f,
    val cinemaHidePointer: Boolean = true,
    val cinemaTheaterLighting: Float = 0.25f,
    val soundEffectsEnabled: Boolean = true,
    val developerContactNumber: String = "",
    val supportContact: String = "",
    val supportInfo: String = ""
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

    /**
     * Normalized symmetric stereo horizontal convergence shift shared identically by
     * OpenGL passthrough, Cinema overlay, and floating Compose UI so left/right images fuse cleanly.
     */
    val stereoHorizontalNorm: Float
        get() = (uiConvergenceOffset + ((ipdMm - 63.0f) * 0.0022f)).coerceIn(-0.12f, 0.12f)

    /**
     * Uses actual device display physical eye width ([eyeWidthMm] from DisplayMetrics.xdpi) to compute
     * inward optical alignment when half-screen width exceeds physical [ipdMm] (~70-76mm vs 63mm),
     * preventing wall-eyed double vision inside smartphone VR headsets.
     */
    fun effectiveStereoShiftNorm(eyeWidthMm: Float): Float {
        val autoOpticalNorm = if (eyeWidthMm > 40f) {
            val halfErrorMm = ((eyeWidthMm - ipdMm) * 0.5f) + 1.5f
            (0.55f * (halfErrorMm / eyeWidthMm)).coerceIn(-0.045f, 0.065f)
        } else {
            0f
        }
        return (autoOpticalNorm + uiConvergenceOffset).coerceIn(-0.12f, 0.14f)
    }

    companion object {
        val DEFAULT = NexVrSettings()
    }
}
