package com.nexvr.app

import com.nexvr.app.config.ApiConfig
import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.i18n.AppLanguage
import com.nexvr.app.i18n.NexLocalization
import com.nexvr.app.update.ReleaseAssetInfo
import com.nexvr.app.update.VersionComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateAndSettingsTest {

    @Test
    fun versionComparator_detectsNewerSemVerTags() {
        assertTrue(VersionComparator.isRemoteNewer("3.2.0", "v3.2.1"))
        assertTrue(VersionComparator.isRemoteNewer("3.2.0", "v3.3.0"))
        assertTrue(VersionComparator.isRemoteNewer("3.2.0", "4.0.0"))
        assertFalse(VersionComparator.isRemoteNewer("3.2.0", "v3.2.0"))
        assertFalse(VersionComparator.isRemoteNewer("3.2.0", "v3.1.9"))
    }

    @Test
    fun sha256Extractor_parsesLabeledAndDigestChecksums() {
        val sampleHash = "a1b2c3d4e5f60718293a4b5c6d7e8f90112233445566778899aabbccddeeff00"
        val fromBody = VersionComparator.extractSha256FromText("Changelog\nSHA-256: $sampleHash\nDone")
        assertEquals(sampleHash, fromBody)

        val fromDigest = VersionComparator.normalizeSha256("sha256:$sampleHash")
        assertEquals(sampleHash, fromDigest)
    }

    @Test
    fun assetSelector_prefersReleaseApkAndMatchingChecksum() {
        val assets = listOf(
            ReleaseAssetInfo("NEXVR-v3.3.0-debug.apk", "https://example.com/debug.apk", 100L),
            ReleaseAssetInfo("NEXVR-v3.3.0-release.apk", "https://example.com/release.apk", 90L),
            ReleaseAssetInfo("NEXVR-v3.3.0-release.apk.sha256", "https://example.com/release.sha256", 1L)
        )
        val apk = VersionComparator.selectApkAsset(assets)
        assertNotNull(apk)
        assertEquals("NEXVR-v3.3.0-release.apk", apk!!.name)

        val cs = VersionComparator.selectChecksumAsset(assets, apk.name)
        assertNotNull(cs)
        assertEquals("NEXVR-v3.3.0-release.apk.sha256", cs!!.name)
    }

    @Test
    fun centralApiConfig_andSettingsDefaultsAreConsistent() {
        assertTrue(ApiConfig.API_BASE_URL.startsWith("https://api.github.com/repos/"))
        assertTrue(ApiConfig.UPDATE_API_URL.endsWith("/releases/latest"))
        assertTrue(ApiConfig.GITHUB_REPOSITORY_URL.contains("NEXVR"))

        val defaults = NexVrSettings.DEFAULT
        assertTrue(defaults.cameraSleepDuringFilm)
        assertTrue(defaults.cinemaHidePointer)
        assertEquals(AppLanguage.ENGLISH, defaults.appLanguage)
        assertTrue(defaults.screenLight in 0.35f..1.0f)
        assertTrue(defaults.liquidGlassEnabled)
        assertEquals(0.0f, defaults.stereoHorizontalNorm, 1e-5f)
        assertFalse(defaults.startInScene)
        assertFalse(defaults.flashlightEnabled)
        assertFalse(defaults.cameraFlip180)
        assertFalse(defaults.gazeAutoDwellClickEnabled)
        assertTrue(defaults.volumeButtonClickEnabled)
        assertEquals(6, com.nexvr.app.data.model.RoomEnvironment.VIRTUAL_SCENES.size)
        assertEquals("Abu Hossain Mahi", ApiConfig.DEVELOPER_NAME)
        assertEquals("Antigravity, ChatGPT", ApiConfig.AI_ASSISTANCE)
        assertEquals("", ApiConfig.PLACEHOLDER_DEVELOPER_CONTACT)
        assertEquals("", ApiConfig.PLACEHOLDER_SUPPORT_CONTACT)
        assertEquals("", ApiConfig.PLACEHOLDER_SUPPORT_INFO)
        assertTrue(defaults.soundEffectsEnabled)
        assertEquals("", defaults.developerContactNumber)
        assertEquals(4, com.nexvr.app.vr.game.VrGameId.entries.size)

        AppLanguage.entries.forEach { lang ->
            val s = NexLocalization.forLanguage(lang)
            assertTrue(s.welcomeTitle.isNotBlank())
            assertTrue(s.cinema.isNotBlank())
            assertTrue(s.updates.isNotBlank())
            assertTrue(s.compass.isNotBlank())
        }
    }
}
