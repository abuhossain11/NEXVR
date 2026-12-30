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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
import com.nexvr.app.data.model.VideoItem
import com.nexvr.app.mr.spatial.SpatialWebSession
import com.nexvr.app.mr.spatial.SpatialWebViewport
import com.nexvr.app.mr.spatial.VirtualAppType
import com.nexvr.app.ui.components.VideoCard
import com.nexvr.app.ui.components.formatFileSize
import com.nexvr.app.ui.theme.NexBlack
import com.nexvr.app.ui.theme.NexBorder
import com.nexvr.app.ui.theme.NexCyan
import com.nexvr.app.ui.theme.NexError
import com.nexvr.app.ui.theme.NexPurple
import com.nexvr.app.ui.theme.NexSurface
import com.nexvr.app.ui.theme.NexSurfaceElevated
import com.nexvr.app.ui.theme.NexTextMuted
import com.nexvr.app.ui.theme.NexTextPrimary
import com.nexvr.app.ui.theme.NexTextSecondary
import com.nexvr.app.ui.theme.NexWarning
import java.util.Locale

data class SpatialAppData(
    val settings: NexVrSettings,
    val videos: List<VideoItem>,
    val galleryImages: List<GalleryImageItem>,
    val installedApps: List<InstalledAppItem>,
    val currentDirectoryPath: String,
    val fileEntries: List<FileEntryItem>,
    val hasMediaPermission: Boolean,
    val activeSensorLabel: String
)

interface SpatialAppActions {
    fun onPlayVideo(video: VideoItem)
    fun onImportVideo()
    fun onRequestMediaPermissions()
    fun onLaunchAndroidApp(packageName: String)
    fun onNavigateDirectory(path: String)
    fun onNavigateParentDirectory()
    fun onOpenFileEntry(entry: FileEntryItem)
    fun onRecenterHead()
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
    fun setIpdMm(v: Float)
    fun setBarrelDistortion(v: Boolean)
    fun setUiScale(v: Float)
    fun setUiConvergence(v: Float)
    fun setHeadTracking(v: Boolean)
    fun setHeadAnchorUi(v: Boolean)
    fun setGyroSensitivity(v: Float)
    fun setHandTracking(v: Boolean)
    fun setShowHandSkeleton(v: Boolean)
    fun setPointerSmoothing(v: Float)
    fun setPinchThreshold(v: Float)
    fun setTwoHandResize(v: Boolean)
    fun setPerformancePreset(p: PerformancePreset)
}

@Composable
fun SpatialWindowContent(
    appType: VirtualAppType,
    isMirrorEye: Boolean,
    data: SpatialAppData,
    browserSession: SpatialWebSession,
    youtubeSession: SpatialWebSession,
    videoThumbCache: VideoThumbnailCache,
    galleryScanner: MediaGalleryScanner,
    actions: SpatialAppActions
) {
    when (appType) {
        VirtualAppType.BROWSER -> SpatialWebBrowserApp(
            session = browserSession,
            isMirrorEye = isMirrorEye,
            isYouTube = false
        )
        VirtualAppType.YOUTUBE -> SpatialWebBrowserApp(
            session = youtubeSession,
            isMirrorEye = isMirrorEye,
            isYouTube = true
        )
        VirtualAppType.MEDIA_PLAYER -> SpatialMediaPlayerApp(
            videos = data.videos,
            hasPermission = data.hasMediaPermission,
            videoThumbCache = videoThumbCache,
            onPlayVideo = actions::onPlayVideo,
            onImportVideo = actions::onImportVideo,
            onRequestPermission = actions::onRequestMediaPermissions
        )
        VirtualAppType.GALLERY -> SpatialGalleryApp(
            images = data.galleryImages,
            hasPermission = data.hasMediaPermission,
            galleryScanner = galleryScanner,
            onRequestPermission = actions::onRequestMediaPermissions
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
            onLaunchApp = actions::onLaunchAndroidApp
        )
        VirtualAppType.SETTINGS -> SpatialSettingsCalibrationApp(
            settings = data.settings,
            activeSensorLabel = data.activeSensorLabel,
            onRecenter = actions::onRecenterHead,
            onUpdate = actions::onUpdateSettings,
            onReset = actions::onResetSettings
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
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = if (webState.canGoBack) NexCyan else NexTextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(
                onClick = { session.goForward() },
                enabled = webState.canGoForward,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Forward",
                    tint = if (webState.canGoForward) NexCyan else NexTextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(onClick = { session.reload() }, modifier = Modifier.size(28.dp)) {
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = "Reload",
                    tint = NexTextPrimary,
                    modifier = Modifier.size(16.dp)
                )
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
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // Quick preset bookmarks
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(NexSurface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val presets = if (isYouTube) {
                listOf(
                    "Home" to "https://m.youtube.com",
                    "VR 360" to "https://m.youtube.com/results?search_query=360+vr+video",
                    "Music" to "https://m.youtube.com/results?search_query=music",
                    "Tech" to "https://m.youtube.com/results?search_query=mixed+reality"
                )
            } else {
                listOf(
                    "DuckDuckGo" to "https://duckduckgo.com",
                    "Wikipedia" to "https://en.m.wikipedia.org",
                    "GitHub" to "https://github.com",
                    "Google" to "https://www.google.com"
                )
            }
            presets.forEach { (label, url) ->
                Surface(
                    color = NexSurfaceElevated,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, NexBorder),
                    modifier = Modifier.clickable { session.load(url) }
                ) {
                    Text(
                        label,
                        color = NexCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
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
            Text(
                "360° / 180° / 3D VR Cinema",
                style = MaterialTheme.typography.titleMedium,
                color = NexCyan
            )
            Button(
                onClick = onImportVideo,
                colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(30.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Import", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (!hasPermission && videos.isEmpty()) {
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(containerColor = NexPurple)
            ) {
                Text("Allow Media Access", fontSize = 12.sp)
            }
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(videos, key = { it.uri }) { video ->
                VideoCard(
                    video = video,
                    thumbnailCache = videoThumbCache,
                    onClick = { onPlayVideo(video) }
                )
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
        LaunchedEffect(item.uri) {
            previewBmp = galleryScanner.loadImageThumbnail(item.uri)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { selectedImage = null },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(30.dp)
                ) {
                    Text("Back", fontSize = 11.sp, color = NexCyan)
                }
                Text(
                    item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(NexBlack, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                previewBmp?.let {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = item.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!hasPermission) {
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack)
            ) {
                Text("Allow Photo Access", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        } else if (images.isEmpty()) {
            Text("No images found on device.", style = MaterialTheme.typography.bodyMedium)
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 86.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(images, key = { it.id }) { img ->
                    var bmp by remember(img.uri) { mutableStateOf<Bitmap?>(null) }
                    LaunchedEffect(img.uri) {
                        bmp = galleryScanner.loadImageThumbnail(img.uri)
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, NexBorder),
                        color = NexBlack,
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selectedImage = img }
                    ) {
                        bmp?.let {
                            Image(
                                bitmap = it.asImageBitmap(),
                                contentDescription = img.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                OutlinedButton(
                    onClick = onNavigateUp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text("Up", fontSize = 11.sp, color = NexCyan)
                }
                Text(
                    text = currentPath,
                    style = MaterialTheme.typography.bodySmall,
                    color = NexTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onImportVideo,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.height(28.dp)
            ) {
                Text("System Picker", fontSize = 10.sp, color = NexPurple)
            }
        }

        if (!hasPermission) {
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack)
            ) {
                Text("Grant Storage Permission", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (entries.isEmpty()) {
            Text(
                "No readable files in this folder under Android scoped storage. Use System Picker for SAF access.",
                style = MaterialTheme.typography.bodySmall,
                color = NexTextMuted,
                modifier = Modifier.padding(8.dp)
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(entries, key = { it.path }) { entry ->
                    Surface(
                        color = NexSurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenEntry(entry) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                                contentDescription = null,
                                tint = if (entry.isDirectory) NexCyan else NexTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = entry.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = NexTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (!entry.isDirectory) {
                                Text(
                                    text = formatFileSize(entry.sizeBytes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NexTextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpatialApplicationsApp(
    apps: List<InstalledAppItem>,
    onLaunchApp: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = NexSurfaceElevated,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, NexWarning.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = NexWarning,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Android Platform Note: Standard Android security isolates third-party apps from rendering inside NEXVR's stereoscopic viewport. Selecting an app launches it normally on Android.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexTextSecondary
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 86.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(apps, key = { it.packageName }) { app ->
                val iconBmp = remember(app.packageName) {
                    app.icon?.let { drawable ->
                        val bmp = createBitmap(72, 72)
                        val canvas = AndroidCanvas(bmp)
                        drawable.setBounds(0, 0, 72, 72)
                        drawable.draw(canvas)
                        bmp.asImageBitmap()
                    }
                }
                Surface(
                    color = NexSurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NexBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onLaunchApp(app.packageName) }
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (iconBmp != null) {
                            Image(
                                bitmap = iconBmp,
                                contentDescription = app.label,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = NexTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpatialSettingsCalibrationApp(
    settings: NexVrSettings,
    activeSensorLabel: String,
    onRecenter: () -> Unit,
    onUpdate: ((SettingsMutator) -> Unit) -> Unit,
    onReset: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Camera Passthrough Calibration", style = MaterialTheme.typography.titleMedium, color = NexCyan)
        Text(
            "Note: A single rear camera provides monocular passthrough (both eyes share one optical viewpoint without stereo depth disparity).",
            style = MaterialTheme.typography.bodySmall,
            color = NexTextMuted
        )

        CalToggle("Rear Camera Passthrough", settings.passthroughEnabled) { v ->
            onUpdate { it.setPassthroughEnabled(v) }
        }
        CalSlider("Camera Zoom", String.format(Locale.US, "%.2fx", settings.passthroughZoom), settings.passthroughZoom, 0.75f..1.6f) { v ->
            onUpdate { it.setPassthroughZoom(v) }
        }
        CalSlider("Horizontal Align", String.format(Locale.US, "%+.2f", settings.passthroughOffsetX), settings.passthroughOffsetX, -0.25f..0.25f) { v ->
            onUpdate { it.setPassthroughOffsetX(v) }
        }
        CalSlider("Vertical Align", String.format(Locale.US, "%+.2f", settings.passthroughOffsetY), settings.passthroughOffsetY, -0.25f..0.25f) { v ->
            onUpdate { it.setPassthroughOffsetY(v) }
        }
        CalSlider("Passthrough Brightness", "${(settings.passthroughBrightness * 100).toInt()}%", settings.passthroughBrightness, 0.5f..1.5f) { v ->
            onUpdate { it.setPassthroughBrightness(v) }
        }
        CalSlider("Background Dimming", "${(settings.passthroughDimming * 100).toInt()}%", settings.passthroughDimming, 0f..0.85f) { v ->
            onUpdate { it.setPassthroughDimming(v) }
        }

        Text("VR Optics & Spatial Interface", style = MaterialTheme.typography.titleMedium, color = NexPurple)
        CalToggle("Stereoscopic VR Split-Screen", settings.vrModeEnabled) { v ->
            onUpdate { it.setVrMode(v) }
        }
        CalToggle("Lens Barrel Distortion", settings.barrelDistortionEnabled) { v ->
            onUpdate { it.setBarrelDistortion(v) }
        }
        CalSlider("IPD Separation", "${settings.ipdMm.toInt()} mm", settings.ipdMm, 55f..75f) { v ->
            onUpdate { it.setIpdMm(v) }
        }
        CalSlider("Viewing Size / Distance", "${(settings.uiScale * 100).toInt()}%", settings.uiScale, 0.72f..1.25f) { v ->
            onUpdate { it.setUiScale(v) }
        }
        CalSlider("3D UI Depth Convergence", String.format(Locale.US, "%.3f", settings.uiConvergenceOffset), settings.uiConvergenceOffset, -0.02f..0.05f) { v ->
            onUpdate { it.setUiConvergence(v) }
        }

        Text("Head Orientation ($activeSensorLabel)", style = MaterialTheme.typography.titleMedium, color = NexCyan)
        CalToggle("Head-Anchored Spatial Parallax", settings.headAnchorUiEnabled) { v ->
            onUpdate { it.setHeadAnchorUi(v) }
        }
        CalSlider("Gyro Sensitivity", String.format(Locale.US, "%.2fx", settings.gyroSensitivity), settings.gyroSensitivity, 0.3f..2.5f) { v ->
            onUpdate { it.setGyroSensitivity(v) }
        }
        OutlinedButton(onClick = onRecenter, border = BorderStroke(1.dp, NexCyan)) {
            Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, tint = NexCyan, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Recenter Head View", color = NexCyan)
        }

        Text("Two-Hand Tracking & Gestures", style = MaterialTheme.typography.titleMedium, color = NexPurple)
        CalToggle("On-Device Hand Tracking", settings.handTrackingEnabled) { v ->
            onUpdate { it.setHandTracking(v) }
        }
        CalToggle("Show 21-Joint Hand Skeleton", settings.showHandSkeleton) { v ->
            onUpdate { it.setShowHandSkeleton(v) }
        }
        CalToggle("Two-Hand Pinch Resize", settings.twoHandResizeEnabled) { v ->
            onUpdate { it.setTwoHandResize(v) }
        }
        CalSlider("Pointer Smoothing", "${(settings.pointerSmoothing * 100).toInt()}%", settings.pointerSmoothing, 0.15f..0.85f) { v ->
            onUpdate { it.setPointerSmoothing(v) }
        }
        CalSlider("Pinch Sensitivity", String.format(Locale.US, "%.2f", settings.pinchThreshold), settings.pinchThreshold, 0.22f..0.52f) { v ->
            onUpdate { it.setPinchThreshold(v) }
        }

        Button(
            onClick = onReset,
            colors = ButtonDefaults.buttonColors(containerColor = NexError.copy(alpha = 0.22f), contentColor = NexError),
            border = BorderStroke(1.dp, NexError)
        ) {
            Text("Reset All Calibration", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CalToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = NexTextPrimary, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = NexBlack, checkedTrackColor = NexCyan)
        )
    }
}

@Composable
private fun CalSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = NexTextSecondary)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = NexCyan)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = NexCyan, activeTrackColor = NexCyan)
        )
    }
}
