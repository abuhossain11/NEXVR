package com.nexvr.app.data.model

enum class VrProjectionMode(
    val label: String,
    val shortLabel: String,
    val description: String
) {
    CINEMA_FLAT(
        label = "Cinema Flat",
        shortLabel = "Flat",
        description = "Crisp floating theater screen in dark VR space"
    ),
    CINEMA_CURVED(
        label = "Curved Theater",
        shortLabel = "Curved",
        description = "Wrap-around IMAX-style arc screen"
    ),
    VR_180(
        label = "180° Dome",
        shortLabel = "180°",
        description = "Front hemisphere VR180 projection"
    ),
    VR_360(
        label = "360° Sphere",
        shortLabel = "360°",
        description = "Full spherical equirectangular VR"
    );

    companion object {
        fun fromName(name: String?): VrProjectionMode =
            entries.firstOrNull { it.name == name } ?: CINEMA_CURVED
    }
}

enum class StereoMode(
    val label: String,
    val shortLabel: String,
    val description: String
) {
    MONO(
        label = "2D / Mono",
        shortLabel = "2D",
        description = "Standard full-frame single view"
    ),
    SIDE_BY_SIDE(
        label = "3D Side-by-Side",
        shortLabel = "SBS",
        description = "Left and right eye views horizontally split"
    ),
    TOP_BOTTOM(
        label = "3D Top-Bottom",
        shortLabel = "TB",
        description = "Left eye on top, right eye on bottom"
    );

    companion object {
        fun fromName(name: String?): StereoMode =
            entries.firstOrNull { it.name == name } ?: MONO
    }
}

enum class PerformancePreset(
    val label: String,
    val description: String,
    val targetFps: Int,
    val renderScale: Float,
    val allowSharpening: Boolean,
    val sphereSegments: Int
) {
    BATTERY_SAVER(
        label = "Battery Saver",
        description = "30 FPS cap & lower GPU load to preserve battery",
        targetFps = 30,
        renderScale = 0.78f,
        allowSharpening = false,
        sphereSegments = 40
    ),
    BALANCED(
        label = "Balanced",
        description = "Smooth 60 FPS with native eye resolution",
        targetFps = 60,
        renderScale = 1.0f,
        allowSharpening = true,
        sphereSegments = 64
    ),
    HIGH_CLARITY(
        label = "High Clarity",
        description = "Supersampled 1.25x optics & max display refresh",
        targetFps = 90,
        renderScale = 1.25f,
        allowSharpening = true,
        sphereSegments = 80
    );

    companion object {
        fun fromName(name: String?): PerformancePreset =
            entries.firstOrNull { it.name == name } ?: BALANCED
    }
}
