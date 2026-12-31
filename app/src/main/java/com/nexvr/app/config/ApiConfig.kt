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

    const val DEVELOPER_NAME = "Abu Hossain Mahi"
    const val AI_ASSISTANCE = "Antigravity, ChatGPT"

    // Editable placeholder defaults (no hardcoded phone/email details)
    const val PLACEHOLDER_DEVELOPER_CONTACT = ""
    const val PLACEHOLDER_SUPPORT_CONTACT = ""
    const val PLACEHOLDER_SUPPORT_INFO = ""

    /** Minimum automatic launch-check interval (6 hours) to avoid polling GitHub continuously. */
    const val AUTO_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L
}
