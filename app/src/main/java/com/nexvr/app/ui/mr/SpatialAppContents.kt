package com.nexvr.app.ui.mr

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import com.nexvr.app.data.media.FileEntryItem
import com.nexvr.app.data.media.GalleryImageItem
import com.nexvr.app.data.media.InstalledAppItem
import com.nexvr.app.data.media.MediaGalleryScanner
import com.nexvr.app.data.media.VideoThumbnailCache
import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.data.model.PerformancePreset
import com.nexvr.app.data.model.RoomEnvironment
import com.nexvr.app.data.model.VideoItem
import com.nexvr.app.i18n.AppLanguage
import com.nexvr.app.mr.hand.GestureState
import com.nexvr.app.mr.hand.HandTrackingSnapshot
import com.nexvr.app.mr.spatial.SpatialWebSession
import com.nexvr.app.mr.spatial.SpatialWebViewport
import com.nexvr.app.mr.spatial.VirtualAppType
import com.nexvr.app.ui.components.VideoCard
import com.nexvr.app.ui.components.formatFileSize
import com.nexvr.app.ui.theme.NexBlack
import com.nexvr.app.ui.theme.NexBorder
import com.nexvr.app.ui.theme.NexCyan
import com.nexvr.app.ui.theme.NexPurple
import com.nexvr.app.ui.theme.NexSurface
import com.nexvr.app.ui.theme.NexSurfaceElevated
import com.nexvr.app.ui.theme.NexTextMuted
import com.nexvr.app.ui.theme.NexTextPrimary
import com.nexvr.app.ui.theme.NexTextSecondary
import com.nexvr.app.ui.theme.NexWarning
import com.nexvr.app.update.UpdateUiState

data class SpatialAppData(
    val settings: NexVrSettings,
    val videos: List<VideoItem>,
    val galleryImages: List<GalleryImageItem>,
    val installedApps: List<InstalledAppItem>,
    val currentDirectoryPath: String,
    val fileEntries: List<FileEntryItem>,
    val hasMediaPermission: Boolean,
    val permissions: PermissionSnapshot,
    val activeSensorLabel: String,
    val noteText: String,
    val scriptText: String,
    val pulseBestScore: Int,
    val targetBestScore: Int,
    val isRecording: Boolean,
    val recordingStatusMessage: String,
    val updateState: UpdateUiState,
    val zombieBestScore: Int = 0,
    val katanaBestScore: Int = 0,
    val spaceBestScore: Int = 0,
    val pinnedAppIds: Set<String> = emptySet(),
    val recentAppIds: List<String> = emptyList()
)

interface SpatialAppActions {
    fun onPlayVideoInCinema(video: VideoItem)
    fun onImportVideo()
    fun onRequestMediaPermissions()
    fun onRequestInstallPermission()
    fun onRequestLocationPermission()
    fun onRequestMicrophonePermission()
    fun onLaunchVoiceInput()
    fun onLaunchAndroidApp(packageName: String)
    fun onTogglePinApp(appId: String)
    fun onOpenWebAppUrl(title: String, url: String)
    fun onNavigateParentDirectory()
    fun onOpenFileEntry(entry: FileEntryItem)
    fun onRecenterHead()
    fun onResetWindowPositions()
    fun onRequestAppPermissionsSettings()
    fun onSaveNoteText(text: String)
    fun onSaveScriptText(text: String)
    fun onSavePulseBest(score: Int)
    fun onSaveTargetBest(score: Int)
    fun onSaveZombieBest(score: Int)
    fun onSaveKatanaBest(score: Int)
    fun onSaveSpaceBest(score: Int)
    fun onSelectEnvironment(env: RoomEnvironment)
    fun onOpenApp(appType: VirtualAppType)
    fun onCloseWindowByType(appType: VirtualAppType)
    fun onToggleRecording()
    fun onCheckForUpdates()
    fun onDownloadUpdate()
    fun onInstallDownloadedUpdate()
    fun onUpdateSettings(transform: (SettingsMutator) -> Unit)
    fun onResetSettings()
}

interface SettingsMutator {
    fun setVrMode(v: Boolean)
    fun setPassthroughEnabled(v: Boolean)
    fun setPassthroughZoom(v: Float)
    fun setPassthroughOffsetX(v: Float)
    fun setPassthroughOffsetY(v: Float)
    fun setPassthroughBrightness(v: Float)
    fun setPassthroughDimming(v: Float)
    fun setFlashlightEnabled(v: Boolean)
    fun setWindowDistance(v: Float)
    fun setWindowScale(v: Float)
    fun setWindowCurveStrength(v: Float)
    fun setInterfaceOffsetX(v: Float)
    fun setInterfaceOffsetY(v: Float)
    fun setDockPosition(x: Float, y: Float)
    fun setDockVisible(v: Boolean)
    fun setIpdMm(v: Float)
    fun setScreenToLensMm(v: Float)
    fun setBarrelDistortion(v: Boolean)
    fun setEdgeStraightening(v: Float)
    fun setScreenLight(v: Float)
    fun setTextSharpness(v: Float)
    fun setPixelSoftening(v: Float)
    fun setLiquidGlassEnabled(v: Boolean)
    fun setStartInScene(v: Boolean)
    fun setSaveBattery(v: Boolean)
    fun setCameraSleepDuringFilm(v: Boolean)
    fun setLanguage(lang: AppLanguage)
    fun setUiConvergence(v: Float)
    fun setHeadTracking(v: Boolean)
    fun setHeadAnchorUi(v: Boolean)
    fun setGyroSensitivity(v: Float)
    fun setHandTracking(v: Boolean)
    fun setShowHandSkeleton(v: Boolean)
    fun setPointerVisible(v: Boolean)
    fun setMirrorHandX(v: Boolean)
    fun setPointerSmoothing(v: Float)
    fun setPinchThreshold(v: Float)
    fun setOpenPalmMenuEnabled(v: Boolean)
    fun setGazeFallbackEnabled(v: Boolean)
    fun setGazeAutoDwellClickEnabled(v: Boolean)
    fun setGazeDwellMs(v: Long)
    fun setCameraFlip180(v: Boolean)
    fun setVolumeButtonClick(v: Boolean)
    fun setTwoHandResize(v: Boolean)
    fun setCinemaScreenSize(v: Float)
    fun setCinemaScreenDistance(v: Float)
    fun setCinemaHidePointer(v: Boolean)
    fun setAudioVolume(v: Float)
    fun setPerformancePreset(p: PerformancePreset)
}

@Composable
fun SpatialWindowContent(
    appType: VirtualAppType,
    isMirrorEye: Boolean,
    data: SpatialAppData,
    handSnapshot: HandTrackingSnapshot,
    gestureState: GestureState,
    browserSession: SpatialWebSession,
    youtubeSession: SpatialWebSession,
    translateSession: SpatialWebSession,
    videoThumbCache: VideoThumbnailCache,
    galleryScanner: MediaGalleryScanner,
    actions: SpatialAppActions
) {
    when (appType) {
        VirtualAppType.NOTES -> SpatialNotesApp(
            noteText = data.noteText,
            onNoteChange = actions::onSaveNoteText
        )
        VirtualAppType.CALCULATOR -> SpatialCalculatorApp()
        VirtualAppType.SCRIPT -> SpatialScriptApp(
            scriptText = data.scriptText,
            onScriptChange = actions::onSaveScriptText
        )
        VirtualAppType.KEYBOARD -> SpatialVirtualKeyboardApp(
            bufferText = data.noteText.takeLast(60),
            onInsertChar = { ch ->
                actions.onSaveNoteText(data.noteText + ch)
                browserSession.injectKeyboardText(ch)
            },
            onBackspace = {
                if (data.noteText.isNotEmpty()) {
                    actions.onSaveNoteText(data.noteText.dropLast(1))
                }
                browserSession.injectBackspace()
            },
            onClear = { actions.onSaveNoteText("") },
            onCopyBuffer = { actions.onOpenApp(VirtualAppType.CLIPBOARD) },
            onVoiceInput = actions::onLaunchVoiceInput,
            onSendToBrowser = { query ->
                actions.onOpenWebAppUrl("Search: $query", query)
            }
        )
        VirtualAppType.CLOCK -> SpatialClockApp()
        VirtualAppType.GALLERY -> SpatialGalleryApp(
            images = data.galleryImages,
            hasPermission = data.hasMediaPermission,
            galleryScanner = galleryScanner,
            onRequestPermission = actions::onRequestMediaPermissions
        )
        VirtualAppType.MAGNIFIER -> SpatialMagnifierApp(
            settings = data.settings,
            onUpdateZoom = { z -> actions.onUpdateSettings { it.setPassthroughZoom(z) } },
            onUpdateBrightness = { b -> actions.onUpdateSettings { it.setPassthroughBrightness(b) } }
        )
        VirtualAppType.GAMES -> SpatialGamesHubApp(
            handSnapshot = handSnapshot,
            gestureState = gestureState,
            zombieBest = data.zombieBestScore,
            katanaBest = data.katanaBestScore,
            spaceBest = data.spaceBestScore,
            onSaveZombieBest = actions::onSaveZombieBest,
            onSaveKatanaBest = actions::onSaveKatanaBest,
            onSaveSpaceBest = actions::onSaveSpaceBest,
            onOpenMarvelHero = { actions.onOpenApp(VirtualAppType.MARVEL_HERO) }
        )
        VirtualAppType.MARVEL_HERO -> {
            var placeInRoom by remember { mutableStateOf(true) }
            MarvelHero3DShowcaseApp(
                gestureState = gestureState,
                placeInRoom = placeInRoom,
                onTogglePlaceInRoom = { placeInRoom = it }
            )
        }
        VirtualAppType.ROOM_DECOR -> SpatialCircularScenePicker(
            activeEnvironment = data.settings.roomEnvironment,
            startInScene = data.settings.startInScene,
            onSelectEnvironment = actions::onSelectEnvironment,
            onToggleStartInScene = { v -> actions.onUpdateSettings { it.setStartInScene(v) } }
        )
        VirtualAppType.COMPASS -> SpatialCompassGpsApp(
            hasLocationPermission = data.permissions.locationGranted,
            onRequestLocationPermission = actions::onRequestLocationPermission
        )
        VirtualAppType.RECORD -> SpatialRecordApp(
            isRecording = data.isRecording,
            recordingStatusMessage = data.recordingStatusMessage,
            onToggleRecording = actions::onToggleRecording
        )
        VirtualAppType.CONTROLS -> SpatialControlsPanel(
            settings = data.settings,
            onRecenter = actions::onRecenterHead,
            onUpdate = actions::onUpdateSettings
        )
        VirtualAppType.SETTINGS -> SpatialSettingsPanel(
            settings = data.settings,
            activeSensorLabel = data.activeSensorLabel,
            permissions = data.permissions,
            onRecenter = actions::onRecenterHead,
            onRequestCameraSettings = actions::onRequestAppPermissionsSettings,
            onRequestMediaPermissions = actions::onRequestMediaPermissions,
            onRequestInstallPermission = actions::onRequestInstallPermission,
            onRequestLocationPermission = actions::onRequestLocationPermission,
            onRequestMicrophonePermission = actions::onRequestMicrophonePermission,
            onResetWindowPositions = actions::onResetWindowPositions,
            onSelectEnvironment = actions::onSelectEnvironment,
            onOpenApp = actions::onOpenApp,
            onUpdate = actions::onUpdateSettings,
            onReset = actions::onResetSettings
        )
        VirtualAppType.TUTORIAL -> SpatialTutorialApp(
            onOpenSettings = { actions.onOpenApp(VirtualAppType.SETTINGS) }
        )
        VirtualAppType.ABOUT -> SpatialAboutApp(
            onOpenUpdates = { actions.onOpenApp(VirtualAppType.UPDATES) }
        )
        VirtualAppType.UPDATES -> SpatialUpdateApp(
            updateState = data.updateState,
            onCheckNow = actions::onCheckForUpdates,
            onDownloadAndInstall = actions::onDownloadUpdate,
            onGrantInstallPermission = actions::onRequestInstallPermission,
            onLaunchInstaller = actions::onInstallDownloadedUpdate
        )
        VirtualAppType.YOUTUBE -> SpatialWebBrowserApp(
            session = youtubeSession,
            isMirrorEye = isMirrorEye,
            isYouTube = true
        )
        VirtualAppType.BROWSER -> SpatialWebBrowserApp(
            session = browserSession,
            isMirrorEye = isMirrorEye,
            isYouTube = false
        )
        VirtualAppType.MEDIA_PLAYER -> SpatialMediaPlayerApp(
            videos = data.videos,
            hasPermission = data.hasMediaPermission,
            videoThumbCache = videoThumbCache,
            onPlayVideo = actions::onPlayVideoInCinema,
            onImportVideo = actions::onImportVideo,
            onRequestPermission = actions::onRequestMediaPermissions
        )
        VirtualAppType.CLIPBOARD -> SpatialClipboardApp()
        VirtualAppType.TRANSLATE -> SpatialTranslateApp(
            translateSession = translateSession,
            isMirrorEye = isMirrorEye
        )
        VirtualAppType.FILE_MANAGER -> SpatialFileManagerApp(
            currentPath = data.currentDirectoryPath,
            entries = data.fileEntries,
            hasPermission = data.hasMediaPermission,
            onNavigateUp = actions::onNavigateParentDirectory,
            onOpenEntry = actions::onOpenFileEntry,
            onImportVideo = actions::onImportVideo,
            onRequestPermission = actions::onRequestMediaPermissions
        )
        VirtualAppType.APPLICATIONS -> SpatialApplicationsApp(
            apps = data.installedApps,
            pinnedIds = data.pinnedAppIds,
            recentIds = data.recentAppIds,
            onLaunchApp = actions::onLaunchAndroidApp,
            onTogglePin = actions::onTogglePinApp,
            onOpenWebApp = actions::onOpenWebAppUrl,
            onCloseDrawer = { actions.onCloseWindowByType(VirtualAppType.APPLICATIONS) }
        )
    }
}

@Composable
private fun SpatialWebBrowserApp(
    session: SpatialWebSession,
    isMirrorEye: Boolean,
    isYouTube: Boolean
) {
    val webState by session.state.collectAsState()
    var urlInput by remember(webState.currentUrl) { mutableStateOf(webState.currentUrl) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(NexSurfaceElevated)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = { session.goBack() },
                enabled = webState.canGoBack,
                modifier = Modifier.size(26.dp)
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = if (webState.canGoBack) NexCyan else NexTextMuted,
                    modifier = Modifier.size(15.dp)
                )
            }
            IconButton(
                onClick = { session.goForward() },
                enabled = webState.canGoForward,
                modifier = Modifier.size(26.dp)
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Forward",
                    tint = if (webState.canGoForward) NexCyan else NexTextMuted,
                    modifier = Modifier.size(15.dp)
                )
            }
            IconButton(onClick = { session.reload() }, modifier = Modifier.size(26.dp)) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Reload", tint = NexTextPrimary, modifier = Modifier.size(15.dp))
            }

            Surface(
                color = NexBlack,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, NexBorder),
                modifier = Modifier.weight(1f)
            ) {
                BasicTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    singleLine = true,
                    textStyle = TextStyle(color = NexTextPrimary, fontSize = 11.sp),
                    cursorBrush = SolidColor(NexCyan),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { session.load(urlInput) }),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }

            Surface(
                color = NexCyan,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.clickable { session.load(urlInput) }
            ) {
                Text(
                    "Go",
                    color = NexBlack,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(NexSurface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            val presets = if (isYouTube) {
                listOf(
                    "Home" to "https://m.youtube.com",
                    "VR 360" to "https://m.youtube.com/results?search_query=360+vr+video",
                    "Music" to "https://m.youtube.com/results?search_query=music",
                    "Gaming" to "https://m.youtube.com/results?search_query=vr+gaming"
                )
            } else {
                listOf(
                    "Google" to "https://www.google.com",
                    "YouTube" to "https://m.youtube.com",
                    "Wikipedia" to "https://en.m.wikipedia.org",
                    "GitHub" to "https://github.com/abuhossain11/NEXVR"
                )
            }
            presets.forEach { (label, url) ->
                Surface(
                    color = NexSurfaceElevated,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, NexBorder),
                    modifier = Modifier.clickable { session.load(url) }
                ) {
                    Text(label, color = NexCyan, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
                }
            }
        }

        if (webState.progress in 1..99) {
            LinearProgressIndicator(
                progress = { webState.progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = NexCyan,
                trackColor = NexBlack
            )
        }

        SpatialWebViewport(
            session = session,
            isMirrorEye = isMirrorEye,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
    }
}

@Composable
private fun SpatialMediaPlayerApp(
    videos: List<VideoItem>,
    hasPermission: Boolean,
    videoThumbCache: VideoThumbnailCache,
    onPlayVideo: (VideoItem) -> Unit,
    onImportVideo: () -> Unit,
    onRequestPermission: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Theater Media Library", style = MaterialTheme.typography.titleMedium, color = NexCyan)
            Button(
                onClick = onImportVideo,
                colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(28.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Import", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (!hasPermission && videos.isEmpty()) {
            Button(onClick = onRequestPermission, colors = ButtonDefaults.buttonColors(containerColor = NexPurple)) {
                Text("Allow Video Access", fontSize = 11.sp)
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
            items(videos, key = { it.uri }) { video ->
                VideoCard(video = video, thumbnailCache = videoThumbCache, onClick = { onPlayVideo(video) })
            }
        }
    }
}

@Composable
private fun SpatialGalleryApp(
    images: List<GalleryImageItem>,
    hasPermission: Boolean,
    galleryScanner: MediaGalleryScanner,
    onRequestPermission: () -> Unit
) {
    var selectedImage by remember { mutableStateOf<GalleryImageItem?>(null) }

    if (selectedImage != null) {
        val item = selectedImage!!
        var previewBmp by remember(item.uri) { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(item.uri) { previewBmp = galleryScanner.loadImageThumbnail(item.uri) }
        Column(modifier = Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { selectedImage = null },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(26.dp)
                ) {
                    Text("Back", fontSize = 10.sp, color = NexCyan)
                }
                Text(item.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(modifier = Modifier.fillMaxSize().background(NexBlack, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                previewBmp?.let {
                    Image(bitmap = it.asImageBitmap(), contentDescription = item.title, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!hasPermission) {
            Button(onClick = onRequestPermission, colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack)) {
                Text("Allow Photo Access", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        } else if (images.isEmpty()) {
            Text("No images found on device.", style = MaterialTheme.typography.bodySmall)
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 82.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(images, key = { it.id }) { img ->
                    var bmp by remember(img.uri) { mutableStateOf<Bitmap?>(null) }
                    LaunchedEffect(img.uri) { bmp = galleryScanner.loadImageThumbnail(img.uri) }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, NexBorder),
                        color = NexBlack,
                        modifier = Modifier.aspectRatio(1f).clip(RoundedCornerShape(8.dp)).clickable { selectedImage = img }
                    ) {
                        bmp?.let {
                            Image(bitmap = it.asImageBitmap(), contentDescription = img.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpatialFileManagerApp(
    currentPath: String,
    entries: List<FileEntryItem>,
    hasPermission: Boolean,
    onNavigateUp: () -> Unit,
    onOpenEntry: (FileEntryItem) -> Unit,
    onImportVideo: () -> Unit,
    onRequestPermission: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                OutlinedButton(onClick = onNavigateUp, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp), modifier = Modifier.height(26.dp)) {
                    Text("Up", fontSize = 10.sp, color = NexCyan)
                }
                Text(currentPath, style = MaterialTheme.typography.bodySmall, color = NexTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(onClick = onImportVideo, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp), modifier = Modifier.height(26.dp)) {
                Text("Picker", fontSize = 10.sp, color = NexPurple)
            }
        }
        if (!hasPermission) {
            Button(onClick = onRequestPermission, colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack)) {
                Text("Grant Storage Permission", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(entries, key = { it.path }) { entry ->
                Surface(
                    color = NexSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenEntry(entry) }
                ) {
                    Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description, contentDescription = null, tint = if (entry.isDirectory) NexCyan else NexTextSecondary, modifier = Modifier.size(16.dp))
                        Text(entry.name, style = MaterialTheme.typography.bodySmall, color = NexTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (!entry.isDirectory) Text(formatFileSize(entry.sizeBytes), style = MaterialTheme.typography.bodySmall, color = NexTextMuted)
                    }
                }
            }
        }
    }
}

private data class WebAppShortcut(val id: String, val label: String, val url: String)

private enum class AppDrawerTab(val label: String) {
    ALL("All"),
    PINNED("Pinned"),
    RECENT("Recent"),
    WEB("Apps from the web")
}

@Composable
private fun SpatialApplicationsApp(
    apps: List<InstalledAppItem>,
    pinnedIds: Set<String>,
    recentIds: List<String>,
    onLaunchApp: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onOpenWebApp: (String, String) -> Unit,
    onCloseDrawer: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(AppDrawerTab.ALL) }

    val webApps = remember {
        listOf(
            WebAppShortcut("web_youtube", "YouTube", "https://m.youtube.com"),
            WebAppShortcut("web_google", "Google", "https://www.google.com"),
            WebAppShortcut("web_wikipedia", "Wikipedia", "https://en.m.wikipedia.org"),
            WebAppShortcut("web_reddit", "Reddit", "https://www.reddit.com"),
            WebAppShortcut("web_github", "GitHub", "https://github.com/abuhossain11/NEXVR"),
            WebAppShortcut("web_maps", "Maps", "https://maps.google.com"),
            WebAppShortcut("web_twitch", "Twitch", "https://m.twitch.tv"),
            WebAppShortcut("web_music", "YouTube Music", "https://music.youtube.com")
        )
    }

    val filteredAndroid = remember(apps, query, activeTab, pinnedIds, recentIds) {
        val base = when (activeTab) {
            AppDrawerTab.ALL -> apps
            AppDrawerTab.PINNED -> apps.filter { it.packageName in pinnedIds }
            AppDrawerTab.RECENT -> recentIds.mapNotNull { id -> apps.firstOrNull { it.packageName == id } }
            AppDrawerTab.WEB -> emptyList()
        }
        if (query.isBlank()) base else base.filter { it.label.contains(query, ignoreCase = true) }
    }

    val filteredWeb = remember(webApps, query, activeTab, pinnedIds, recentIds) {
        val base = when (activeTab) {
            AppDrawerTab.WEB -> webApps
            AppDrawerTab.PINNED -> webApps.filter { it.id in pinnedIds }
            AppDrawerTab.RECENT -> recentIds.mapNotNull { id -> webApps.firstOrNull { it.id == id } }
            AppDrawerTab.ALL -> webApps
        }
        if (query.isBlank()) base else base.filter { it.label.contains(query, ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Search Bar + Close Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                color = NexBlack,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, NexCyan.copy(alpha = 0.45f)),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = NexCyan, modifier = Modifier.size(14.dp))
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = NexTextPrimary, fontSize = 11.sp),
                        cursorBrush = SolidColor(NexCyan),
                        modifier = Modifier.weight(1f)
                    )
                    if (query.isEmpty()) {
                        Text("Search Phone & Web Apps...", fontSize = 10.sp, color = NexTextMuted)
                    }
                }
            }
            Surface(
                color = NexSurfaceElevated,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, NexBorder),
                modifier = Modifier
                    .size(28.dp)
                    .clickable(onClick = onCloseDrawer)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Drawer", tint = NexTextPrimary, modifier = Modifier.size(15.dp))
                }
            }
        }

        // Drawer Category Tabs: Pinned / Recent / Apps from the web / All
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            AppDrawerTab.entries.forEach { tab ->
                val sel = activeTab == tab
                Surface(
                    color = if (sel) NexCyan.copy(alpha = 0.24f) else NexSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (sel) NexCyan else NexBorder),
                    modifier = Modifier.clickable { activeTab = tab }
                ) {
                    Text(
                        tab.label,
                        fontSize = 9.5.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                        color = if (sel) NexCyan else NexTextSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 86.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            items(filteredWeb, key = { it.id }) { web ->
                val pinned = web.id in pinnedIds
                Surface(
                    color = NexSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (pinned) NexCyan else NexBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenWebApp(web.id, web.url) }
                ) {
                    Box(modifier = Modifier.padding(6.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Language, contentDescription = null, tint = NexCyan, modifier = Modifier.size(26.dp))
                            Text(web.label, fontSize = 9.5.sp, color = NexTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Web App", fontSize = 8.sp, color = NexCyan)
                        }
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = "Pin",
                            tint = if (pinned) NexCyan else NexTextMuted.copy(alpha = 0.45f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(13.dp)
                                .clickable { onTogglePin(web.id) }
                        )
                    }
                }
            }

            items(filteredAndroid, key = { it.packageName }) { app ->
                val pinned = app.packageName in pinnedIds
                val iconBmp = remember(app.packageName) {
                    app.icon?.let { drawable ->
                        val bmp = createBitmap(64, 64)
                        val canvas = AndroidCanvas(bmp)
                        drawable.setBounds(0, 0, 64, 64)
                        drawable.draw(canvas)
                        bmp.asImageBitmap()
                    }
                }
                Surface(
                    color = NexSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (pinned) NexPurple else NexBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onLaunchApp(app.packageName) }
                ) {
                    Box(modifier = Modifier.padding(6.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            iconBmp?.let { Image(bitmap = it, contentDescription = app.label, modifier = Modifier.size(26.dp)) }
                            Text(app.label, fontSize = 9.5.sp, color = NexTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = "Pin",
                            tint = if (pinned) NexPurple else NexTextMuted.copy(alpha = 0.45f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(13.dp)
                                .clickable { onTogglePin(app.packageName) }
                        )
                    }
                }
            }
        }
    }
}
