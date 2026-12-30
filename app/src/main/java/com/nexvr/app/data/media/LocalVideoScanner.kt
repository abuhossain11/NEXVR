package com.nexvr.app.data.media

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.LruCache
import android.util.Size
import androidx.core.content.ContextCompat
import com.nexvr.app.data.model.StereoMode
import com.nexvr.app.data.model.VideoFormatDetector
import com.nexvr.app.data.model.VideoItem
import com.nexvr.app.data.model.VrProjectionMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LocalVideoScanner(private val context: Context) {

    fun requiredMediaPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun hasMediaPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, requiredMediaPermission()) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun scanDeviceVideos(autoDetectFormat: Boolean): List<VideoItem> =
        withContext(Dispatchers.IO) {
            if (!hasMediaPermission()) return@withContext emptyList()

            val results = mutableListOf<VideoItem>()
            val projection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.TITLE,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.WIDTH,
                MediaStore.Video.Media.HEIGHT,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.DATE_ADDED
            )
            val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

            try {
                context.contentResolver.query(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    null,
                    null,
                    sortOrder
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                    val displayCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                    val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                    val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                    val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                    val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val displayName = cursor.getString(displayCol)
                        val rawTitle = cursor.getString(titleCol)
                        val title = (displayName ?: rawTitle ?: "Video $id").substringBeforeLast('.')
                        val duration = cursor.getLong(durationCol).coerceAtLeast(0L)
                        val width = cursor.getInt(widthCol).coerceAtLeast(0)
                        val height = cursor.getInt(heightCol).coerceAtLeast(0)
                        val size = cursor.getLong(sizeCol).coerceAtLeast(0L)
                        val dateAdded = cursor.getLong(dateCol).coerceAtLeast(0L)

                        val contentUri = ContentUris.withAppendedId(
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                            id
                        )
                        val detectSource = displayName ?: title
                        val projMode = if (autoDetectFormat) {
                            VideoFormatDetector.detectProjection(detectSource, width, height)
                        } else {
                            VrProjectionMode.CINEMA_CURVED
                        }
                        val stereoMode = if (autoDetectFormat) {
                            VideoFormatDetector.detectStereo(detectSource)
                        } else {
                            StereoMode.MONO
                        }

                        results.add(
                            VideoItem(
                                id = "ms_$id",
                                uri = contentUri.toString(),
                                title = title,
                                durationMs = duration,
                                width = width,
                                height = height,
                                sizeBytes = size,
                                dateAddedSec = dateAdded,
                                projectionMode = projMode,
                                stereoMode = stereoMode,
                                isImported = false
                            )
                        )
                    }
                }
            } catch (_: SecurityException) {
                return@withContext emptyList()
            } catch (_: Exception) {
                return@withContext emptyList()
            }
            results
        }

    suspend fun resolveImportedVideo(uri: Uri, autoDetectFormat: Boolean): VideoItem =
        withContext(Dispatchers.IO) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Not all providers support persistable permissions; transient URI still works for session
            } catch (_: IllegalArgumentException) {
                // Ignored
            }

            var displayName = uri.lastPathSegment ?: "Imported Video"
            var sizeBytes = 0L

            try {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0) {
                            cursor.getString(nameIdx)?.let { displayName = it }
                        }
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0) {
                            sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                        }
                    }
                }
            } catch (_: Exception) {
                // Fallback to defaults
            }

            var durationMs = 0L
            var width = 0
            var height = 0
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 0
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 0
            } catch (_: Exception) {
                // Unsupported metadata container still allowed to try ExoPlayer playback
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }

            val cleanTitle = displayName.substringBeforeLast('.')
            val projMode = if (autoDetectFormat) {
                VideoFormatDetector.detectProjection(displayName, width, height)
            } else {
                VrProjectionMode.CINEMA_CURVED
            }
            val stereoMode = if (autoDetectFormat) {
                VideoFormatDetector.detectStereo(displayName)
            } else {
                StereoMode.MONO
            }

            VideoItem(
                id = "imp_${uri.toString().hashCode()}",
                uri = uri.toString(),
                title = cleanTitle.ifBlank { "Imported Video" },
                durationMs = durationMs,
                width = width,
                height = height,
                sizeBytes = sizeBytes,
                dateAddedSec = System.currentTimeMillis() / 1000L,
                projectionMode = projMode,
                stereoMode = stereoMode,
                isImported = true
            )
        }
}

class VideoThumbnailCache(private val context: Context) {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    suspend fun loadThumbnail(uriString: String): Bitmap? {
        cache.get(uriString)?.let { return it }
        return withContext(Dispatchers.IO) {
            val uri = Uri.parse(uriString)
            val bitmap = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    context.contentResolver.loadThumbnail(uri, Size(480, 270), null)
                } else {
                    extractFrameFallback(uri)
                }
            } catch (_: Exception) {
                extractFrameFallback(uri)
            }
            if (bitmap != null) {
                cache.put(uriString, bitmap)
            }
            bitmap
        }
    }

    private fun extractFrameFallback(uri: Uri): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
        } catch (_: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }
}
