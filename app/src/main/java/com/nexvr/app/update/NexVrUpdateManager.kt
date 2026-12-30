package com.nexvr.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import com.nexvr.app.BuildConfig
import com.nexvr.app.config.ApiConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

enum class UpdateStatus {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    DOWNLOADING,
    VERIFYING,
    READY_TO_INSTALL,
    FAILED
}

data class UpdateUiState(
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val status: UpdateStatus = UpdateStatus.IDLE,
    val latestRelease: GitHubReleaseInfo? = null,
    val downloadProgress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val downloadedApkPath: String? = null,
    val expectedSha256: String? = null,
    val verifiedSha256: String? = null,
    val needsInstallPermission: Boolean = false,
    val statusMessage: String = "Check GitHub Releases for the latest NEXVR build.",
    val lastCheckedAtMs: Long = 0L
) {
    val isUpdateAvailable: Boolean
        get() = status == UpdateStatus.UPDATE_AVAILABLE ||
            status == UpdateStatus.DOWNLOADING ||
            status == UpdateStatus.VERIFYING ||
            status == UpdateStatus.READY_TO_INSTALL
}

class NexVrUpdateManager(private val context: Context) {

    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(UpdateUiState())
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    suspend fun checkForUpdates(
        manual: Boolean,
        lastAutoCheckMs: Long,
        onRecordAutoCheck: suspend (Long) -> Unit
    ) {
        val now = System.currentTimeMillis()
        if (!manual && lastAutoCheckMs > 0L && (now - lastAutoCheckMs) < ApiConfig.AUTO_CHECK_INTERVAL_MS) {
            return
        }

        _state.update {
            it.copy(
                status = UpdateStatus.CHECKING,
                statusMessage = "Checking GitHub Releases..."
            )
        }

        withContext(Dispatchers.IO) {
            try {
                val (code, body) = httpGetText(ApiConfig.UPDATE_API_URL)
                onRecordAutoCheck(now)

                if (code == 404) {
                    _state.update {
                        it.copy(
                            status = UpdateStatus.UP_TO_DATE,
                            lastCheckedAtMs = now,
                            statusMessage = "You are on v${BuildConfig.VERSION_NAME}. No newer public release published yet."
                        )
                    }
                    return@withContext
                }

                if (code !in 200..299 || body.isNullOrBlank()) {
                    _state.update {
                        it.copy(
                            status = UpdateStatus.FAILED,
                            lastCheckedAtMs = now,
                            statusMessage = "Update check failed (HTTP $code). Verify internet connection."
                        )
                    }
                    return@withContext
                }

                val release = parseRelease(body)
                if (release == null) {
                    _state.update {
                        it.copy(
                            status = UpdateStatus.FAILED,
                            lastCheckedAtMs = now,
                            statusMessage = "Could not parse release metadata from GitHub."
                        )
                    }
                    return@withContext
                }

                // Fetch companion .sha256 asset if present and not already resolved
                val resolvedSha = release.expectedSha256 ?: release.checksumAsset?.let { csAsset ->
                    val (csCode, csBody) = httpGetText(csAsset.downloadUrl)
                    if (csCode in 200..299 && !csBody.isNullOrBlank()) {
                        VersionComparator.extractSha256FromText(csBody)
                    } else {
                        null
                    }
                }
                val finalRelease = release.copy(expectedSha256 = resolvedSha)
                val newer = VersionComparator.isRemoteNewer(BuildConfig.VERSION_NAME, finalRelease.tagName)

                _state.update {
                    it.copy(
                        latestRelease = finalRelease,
                        expectedSha256 = resolvedSha,
                        lastCheckedAtMs = now,
                        status = if (newer) UpdateStatus.UPDATE_AVAILABLE else UpdateStatus.UP_TO_DATE,
                        statusMessage = if (newer) {
                            "Update ${finalRelease.tagName} is available."
                        } else {
                            "NEXVR v${BuildConfig.VERSION_NAME} is up to date."
                        }
                    )
                }
            } catch (t: Throwable) {
                _state.update {
                    it.copy(
                        status = UpdateStatus.FAILED,
                        statusMessage = "Update check error: ${t.localizedMessage ?: "Network unavailable"}"
                    )
                }
            }
        }
    }

    suspend fun downloadAndVerifyUpdate(): File? {
        val release = _state.value.latestRelease
        val apkAsset = release?.apkAsset
        val downloadUrl = apkAsset?.downloadUrl ?: ApiConfig.APK_DOWNLOAD_URL
        val expectedSha = _state.value.expectedSha256 ?: release?.expectedSha256

        _state.update {
            it.copy(
                status = UpdateStatus.DOWNLOADING,
                downloadProgress = 0f,
                downloadedBytes = 0L,
                totalBytes = apkAsset?.sizeBytes ?: 0L,
                verifiedSha256 = null,
                statusMessage = "Downloading ${apkAsset?.name ?: "NEXVR update"}..."
            )
        }

        return withContext(Dispatchers.IO) {
            var targetFile: File? = null
            try {
                val updatesDir = File(
                    appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: appContext.cacheDir,
                    "updates"
                ).apply { mkdirs() }

                // Clean old APK downloads
                updatesDir.listFiles()?.forEach { old ->
                    if (old.name.endsWith(".apk")) old.delete()
                }

                val safeTag = (release?.tagName ?: "latest").replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val outFile = File(updatesDir, "NEXVR-$safeTag.apk")
                targetFile = outFile

                val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "NEXVR-Android/${BuildConfig.VERSION_NAME}")
                    setRequestProperty("Accept", "application/octet-stream")
                }

                val responseCode = conn.responseCode
                if (responseCode !in 200..299) {
                    conn.disconnect()
                    _state.update {
                        it.copy(
                            status = UpdateStatus.FAILED,
                            statusMessage = "APK download failed (HTTP $responseCode)."
                        )
                    }
                    return@withContext null
                }

                val total = conn.contentLengthLong.takeIf { it > 0 } ?: (apkAsset?.sizeBytes ?: 0L)
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L

                conn.inputStream.use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            val progress = if (total > 0L) {
                                (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            _state.update {
                                it.copy(
                                    downloadProgress = progress,
                                    downloadedBytes = downloaded,
                                    totalBytes = total
                                )
                            }
                        }
                        output.flush()
                    }
                }
                conn.disconnect()

                _state.update {
                    it.copy(
                        status = UpdateStatus.VERIFYING,
                        downloadProgress = 1f,
                        statusMessage = "Verifying SHA-256 integrity..."
                    )
                }

                val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                if (!expectedSha.isNullOrBlank() && !actualSha.equals(expectedSha, ignoreCase = true)) {
                    outFile.delete()
                    _state.update {
                        it.copy(
                            status = UpdateStatus.FAILED,
                            verifiedSha256 = actualSha,
                            downloadedApkPath = null,
                            statusMessage = "SHA-256 checksum mismatch! Expected $expectedSha but got $actualSha. File deleted for safety."
                        )
                    }
                    return@withContext null
                }

                val needsPerm = !canRequestPackageInstalls()
                _state.update {
                    it.copy(
                        status = UpdateStatus.READY_TO_INSTALL,
                        downloadedApkPath = outFile.absolutePath,
                        verifiedSha256 = actualSha,
                        needsInstallPermission = needsPerm,
                        statusMessage = if (expectedSha.isNullOrBlank()) {
                            "Downloaded (${downloaded / 1024} KB). SHA-256: ${actualSha.take(16)}..."
                        } else {
                            "Verified SHA-256 checksum match! Ready to install."
                        }
                    )
                }
                outFile
            } catch (t: Throwable) {
                targetFile?.delete()
                _state.update {
                    it.copy(
                        status = UpdateStatus.FAILED,
                        statusMessage = "Download failed: ${t.localizedMessage ?: "Unknown error"}"
                    )
                }
                null
            }
        }
    }

    fun canRequestPackageInstalls(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun refreshInstallPermissionFlag() {
        _state.update {
            it.copy(needsInstallPermission = !canRequestPackageInstalls())
        }
    }

    fun createUnknownSourcesPermissionIntent(): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun createInstallApkIntent(): Intent? {
        val path = _state.value.downloadedApkPath ?: return null
        val file = File(path)
        if (!file.exists()) return null
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun parseRelease(jsonText: String): GitHubReleaseInfo? {
        return try {
            val root = JSONObject(jsonText)
            val tagName = root.optString("tag_name").ifBlank { return null }
            val title = root.optString("name").ifBlank { tagName }
            val body = root.optString("body")
            val htmlUrl = root.optString("html_url").ifBlank { ApiConfig.LATEST_RELEASE_URL }
            val publishedAt = root.optString("published_at")

            val assetsJson = root.optJSONArray("assets")
            val assets = mutableListOf<ReleaseAssetInfo>()
            if (assetsJson != null) {
                for (i in 0 until assetsJson.length()) {
                    val obj = assetsJson.optJSONObject(i) ?: continue
                    val name = obj.optString("name")
                    val url = obj.optString("browser_download_url")
                    val size = obj.optLong("size", 0L)
                    val digest = VersionComparator.normalizeSha256(obj.optString("digest", ""))
                    if (name.isNotBlank() && url.isNotBlank()) {
                        assets.add(ReleaseAssetInfo(name, url, size, digest))
                    }
                }
            }

            val apkAsset = VersionComparator.selectApkAsset(assets)
            val checksumAsset = VersionComparator.selectChecksumAsset(assets, apkAsset?.name)
            val bodySha = VersionComparator.extractSha256FromText(body)
            val expectedSha = apkAsset?.digestSha256 ?: bodySha

            GitHubReleaseInfo(
                tagName = tagName,
                title = title,
                changelog = body.ifBlank { "Bug fixes and improvements." },
                htmlUrl = htmlUrl,
                publishedAt = publishedAt,
                apkAsset = apkAsset,
                checksumAsset = checksumAsset,
                expectedSha256 = expectedSha
            )
        } catch (_: Throwable) {
            null
        }
    }

    private fun httpGetText(urlString: String): Pair<Int, String?> {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 12_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "NEXVR-Android/${BuildConfig.VERSION_NAME}")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }
            code to text
        } finally {
            conn.disconnect()
        }
    }
}
