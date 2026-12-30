package com.nexvr.app.config

/**
 * Central API and update distribution configuration for NEXVR.
 * Edit these constants in one place to point NEXVR to a custom backend or release mirror.
 */
object ApiConfig {
    const val GITHUB_OWNER = "abuhossain11"
    const val GITHUB_REPO = "NEXVR"

    const val GITHUB_REPOSITORY_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO"
    const val API_BASE_URL = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO"
    const val RELEASES_API_URL = "$API_BASE_URL/releases"
    const val UPDATE_API_URL = "$RELEASES_API_URL/latest"
    const val LATEST_RELEASE_URL = "$GITHUB_REPOSITORY_URL/releases/latest"
    const val APK_DOWNLOAD_URL = "$GITHUB_REPOSITORY_URL/releases/latest/download/NEXVR-release.apk"
    const val DOCUMENTATION_URL = "$GITHUB_REPOSITORY_URL#readme"
    const val REFERENCE_BATASH_URL = "https://github.com/P-Tanjim/batash-vr"

    /** Minimum automatic launch-check interval (6 hours) to avoid polling GitHub continuously. */
    const val AUTO_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L
}
