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
    val keepScreenOn: Boolean = true
) {
    companion object {
        val DEFAULT = NexVrSettings()
    }
}
