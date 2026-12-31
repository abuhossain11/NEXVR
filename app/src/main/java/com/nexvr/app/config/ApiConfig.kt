package com.nexvr.app.config

/**
 * Central API, developer, and update distribution configuration for NexVR.
 * Edit these constants in one place without touching other source files.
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

    const val DEVELOPER_NAME = "Mahi"
    const val SUPPORT_NUMBER = "01410160777"
    const val SUPPORT_METHODS = "bKash, Nagad, or Rocket"

    /** Minimum automatic launch-check interval (6 hours) to avoid polling GitHub continuously. */
    const val AUTO_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L
}
