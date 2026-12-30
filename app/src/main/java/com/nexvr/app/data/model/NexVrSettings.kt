package com.nexvr.app.data.model

data class NexVrSettings(
    val vrModeEnabled: Boolean = true,
    val headTrackingEnabled: Boolean = true,
    val gyroSensitivity: Float = 1.0f,
    val ipdMm: Float = 63.0f,
    val fovDegrees: Float = 92.0f,
    val barrelDistortionEnabled: Boolean = true,
    val screenCurveStrength: Float = 0.35f,
    val screenDistanceMeters: Float = 2.8f,
    val brightnessBoost: Float = 1.05f,
    val sharpeningEnabled: Boolean = true,
    val audioVolume: Float = 1.0f,
    val spatialAudioHint: Boolean = true,
    val performancePreset: PerformancePreset = PerformancePreset.BALANCED,
    val autoDetectFormat: Boolean = true,
    val keepScreenOn: Boolean = true,
    // Mixed Reality Camera Passthrough & Calibration
    val passthroughEnabled: Boolean = true,
    val passthroughZoom: Float = 1.0f,
    val passthroughOffsetX: Float = 0.0f,
    val passthroughOffsetY: Float = 0.0f,
    val passthroughBrightness: Float = 1.0f,
    val passthroughDimming: Float = 0.18f,
    // Spatial UI Positioning & Viewing Distance
    val uiScale: Float = 1.0f,
    val uiConvergenceOffset: Float = 0.014f,
    val headAnchorUiEnabled: Boolean = true,
    // Hand Tracking & Gesture Controls
    val handTrackingEnabled: Boolean = true,
    val showHandSkeleton: Boolean = true,
    val pointerSmoothing: Float = 0.42f,
    val pinchThreshold: Float = 0.36f,
    val openPalmHoldMs: Long = 450L,
    val twoHandResizeEnabled: Boolean = true
) {
    companion object {
        val DEFAULT = NexVrSettings()
    }
}
