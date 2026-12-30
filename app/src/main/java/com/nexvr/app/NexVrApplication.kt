package com.nexvr.app

import android.app.Application
import com.nexvr.app.data.history.PlaybackHistoryRepository
import com.nexvr.app.data.media.InstalledAppsRepository
import com.nexvr.app.data.media.LocalFileBrowser
import com.nexvr.app.data.media.LocalVideoScanner
import com.nexvr.app.data.media.MediaGalleryScanner
import com.nexvr.app.data.media.VideoThumbnailCache
import com.nexvr.app.data.preferences.SettingsRepository
import com.nexvr.app.data.preferences.WorkspaceDataRepository

class AppContainer(application: Application) {
    val settingsRepository = SettingsRepository(application)
    val workspaceDataRepository = WorkspaceDataRepository(application)
    val historyRepository = PlaybackHistoryRepository(application)
    val videoScanner = LocalVideoScanner(application)
    val thumbnailCache = VideoThumbnailCache(application)
    val galleryScanner = MediaGalleryScanner(application)
    val installedAppsRepository = InstalledAppsRepository(application)
    val localFileBrowser = LocalFileBrowser()
}

class NexVrApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
