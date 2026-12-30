package com.nexvr.app.data.model

enum class RoomEnvironment(
    val label: String,
    val subtitle: String,
    val shaderId: Int
) {
    MY_ROOM("My Room", "Live rear camera passthrough", 0),
    STARRY_NIGHT("Starry Night", "Deep cosmos & nebula", 1),
    AURORA_LAKE("Aurora Lake", "Northern lights horizon", 2),
    SUNSET_COAST("Sunset Coast", "Warm twilight ocean", 3),
    SNOWY_FOREST("Snowy Peaks", "Crisp alpine twilight", 4),
    CYBER_GRID("Cyber Grid", "Neon spatial horizon", 5);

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
    val fovDegrees: Float = 92.0f,
    val barrelDistortionEnabled: Boolean = true,
    val screenCurveStrength: Float = 0.35f,
    val screenDistanceMeters: Float = 3.2f,
    val brightnessBoost: Float = 1.05f,
    val sharpeningEnabled: Boolean = true,
    val audioVolume: Float = 1.0f,
    val spatialAudioHint: Boolean = true,
    val performancePreset: PerformancePreset = PerformancePreset.BALANCED,
    val autoDetectFormat: Boolean = true,
    val keepScreenOn: Boolean = true,
    // Camera Passthrough & Calibration
    val passthroughEnabled: Boolean = true,
    val roomEnvironment: RoomEnvironment = RoomEnvironment.MY_ROOM,
    val passthroughZoom: Float = 1.0f,
    val passthroughOffsetX: Float = 0.0f,
    val passthroughOffsetY: Float = 0.0f,
    val passthroughBrightness: Float = 1.0f,
    val passthroughDimming: Float = 0.14f,
    // Virtual Window Distance, Scale & Positioning (fixes oversized/too-close UI)
    val windowDistanceMeters: Float = 1.85f, // 1.1m (closer) .. 3.0m (farther)
    val windowScale: Float = 0.88f,          // 0.60x .. 1.15x
    val interfaceOffsetX: Float = 0.0f,      // -0.15 .. +0.15
    val interfaceOffsetY: Float = 0.0f,      // -0.15 .. +0.15
    val uiConvergenceOffset: Float = 0.012f,
    val headAnchorUiEnabled: Boolean = true,
    // Hand Tracking, Pointer & Gestures
    val handTrackingEnabled: Boolean = true,
    val showHandSkeleton: Boolean = true,
    val pointerVisible: Boolean = true,
    val mirrorHandX: Boolean = false,
    val pointerSmoothing: Float = 0.44f,
    val pinchThreshold: Float = 0.36f,
    val openPalmHoldMs: Long = 450L,
    val twoHandResizeEnabled: Boolean = true,
    // Cinema Mode Settings
    val cinemaScreenSize: Float = 1.0f,
    val cinemaScreenDistance: Float = 3.4f,
    val cinemaHidePointer: Boolean = true
) {
    /**
     * Converts comfortable viewing distance + user scale into an effective spatial UI scale
     * so floating panels sit naturally in front of the viewer rather than jammed against the eyes.
     */
    val effectiveUiScale: Float
        get() {
            val distanceFactor = (1.65f / windowDistanceMeters.coerceIn(1.1f, 3.0f)).coerceIn(0.55f, 1.15f)
            return (distanceFactor * windowScale).coerceIn(0.50f, 1.15f)
        }

    companion object {
        val DEFAULT = NexVrSettings()
    }
}
