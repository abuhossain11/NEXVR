package com.nexvr.app.update

data class ReleaseAssetInfo(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val digestSha256: String? = null
)

data class GitHubReleaseInfo(
    val tagName: String,
    val title: String,
    val changelog: String,
    val htmlUrl: String,
    val publishedAt: String,
    val apkAsset: ReleaseAssetInfo?,
    val checksumAsset: ReleaseAssetInfo?,
    val expectedSha256: String?
)

object VersionComparator {

    fun parseSemVer(versionOrTag: String): Triple<Int, Int, Int> {
        val cleaned = versionOrTag.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        val parts = cleaned.split('.')
        val major = parts.getOrNull(0)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
        val minor = parts.getOrNull(1)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
        val patch = parts.getOrNull(2)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
        return Triple(major, minor, patch)
    }

    fun isRemoteNewer(currentVersion: String, remoteTag: String): Boolean {
        val (cMaj, cMin, cPat) = parseSemVer(currentVersion)
        val (rMaj, rMin, rPat) = parseSemVer(remoteTag)
        if (rMaj != cMaj) return rMaj > cMaj
        if (rMin != cMin) return rMin > cMin
        return rPat > cPat
    }

    fun normalizeSha256(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val stripped = raw.trim().removePrefix("sha256:").removePrefix("SHA256:").trim()
        val match = Regex("[a-fA-F0-9]{64}").find(stripped) ?: return null
        return match.value.lowercase()
    }

    fun extractSha256FromText(text: String): String? {
        if (text.isBlank()) return null
        val labeled = Regex("(?i)sha-?256[^a-f0-9]*([a-f0-9]{64})").find(text)
        if (labeled != null) return labeled.groupValues[1].lowercase()
        val anyHex = Regex("\\b([a-fA-F0-9]{64})\\b").find(text)
        return anyHex?.groupValues?.get(1)?.lowercase()
    }

    fun selectApkAsset(assets: List<ReleaseAssetInfo>): ReleaseAssetInfo? {
        val apks = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
        return apks.firstOrNull { it.name.contains("release", ignoreCase = true) }
            ?: apks.firstOrNull { it.name.contains("nexvr", ignoreCase = true) }
            ?: apks.firstOrNull()
    }

    fun selectChecksumAsset(assets: List<ReleaseAssetInfo>, apkName: String?): ReleaseAssetInfo? {
        if (!apkName.isNullOrBlank()) {
            assets.firstOrNull { it.name.equals("$apkName.sha256", ignoreCase = true) }?.let { return it }
        }
        return assets.firstOrNull {
            it.name.endsWith(".sha256", ignoreCase = true) ||
                it.name.equals("checksums.txt", ignoreCase = true) ||
                it.name.equals("sha256sums.txt", ignoreCase = true)
        }
    }
}
