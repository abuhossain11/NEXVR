package com.nexvr.app.data.model

data class VideoItem(
    val id: String,
    val uri: String,
    val title: String,
    val durationMs: Long,
    val width: Int = 0,
    val height: Int = 0,
    val sizeBytes: Long = 0L,
    val dateAddedSec: Long = 0L,
    val lastPositionMs: Long = 0L,
    val lastPlayedAtMs: Long = 0L,
    val projectionMode: VrProjectionMode = VrProjectionMode.CINEMA_CURVED,
    val stereoMode: StereoMode = StereoMode.MONO,
    val isImported: Boolean = false
) {
    val progressFraction: Float
        get() = if (durationMs > 0L && lastPositionMs > 0L) {
            (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val isInProgress: Boolean
        get() = durationMs > 4_000L &&
            lastPositionMs > 2_000L &&
            lastPositionMs < (durationMs - 3_000L)

    val resolutionLabel: String
        get() = when {
            width >= 3840 || height >= 2160 -> "4K"
            width >= 2560 || height >= 1440 -> "2.5K"
            width >= 1920 || height >= 1080 -> "1080p"
            width >= 1280 || height >= 720 -> "720p"
            width > 0 && height > 0 -> "${width}x${height}"
            else -> "HD"
        }
}

object VideoFormatDetector {
    private val vr360Regex = Regex("(^|[^a-z0-9])(360|vr360|equirect|spherical)([^a-z0-9]|$)")
    private val vr180Regex = Regex("(^|[^a-z0-9])(180|vr180|180x180|fisheye180)([^a-z0-9]|$)")
    private val sbsRegex = Regex("(^|[^a-z0-9])(sbs|hsbs|fsbs|3dsbs|lr|3d_lr|sidebyside)([^a-z0-9]|$)")
    private val tbRegex = Regex("(^|[^a-z0-9])(tb|ou|htb|3dtb|topbottom|overunder|ab)([^a-z0-9]|$)")

    fun detectProjection(title: String, width: Int = 0, height: Int = 0): VrProjectionMode {
        val lower = title.lowercase()
        return when {
            vr360Regex.containsMatchIn(lower) -> VrProjectionMode.VR_360
            vr180Regex.containsMatchIn(lower) -> VrProjectionMode.VR_180
            width > 0 && height > 0 && (width.toFloat() / height.toFloat()) >= 1.95f &&
                lower.contains("vr") -> VrProjectionMode.VR_360
            else -> VrProjectionMode.CINEMA_CURVED
        }
    }

    fun detectStereo(title: String): StereoMode {
        val lower = title.lowercase()
        return when {
            sbsRegex.containsMatchIn(lower) -> StereoMode.SIDE_BY_SIDE
            tbRegex.containsMatchIn(lower) -> StereoMode.TOP_BOTTOM
            else -> StereoMode.MONO
        }
    }
}
