package com.nexvr.app.data.history

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nexvr.app.data.model.StereoMode
import com.nexvr.app.data.model.VideoItem
import com.nexvr.app.data.model.VrProjectionMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.historyDataStore: DataStore<Preferences> by preferencesDataStore(name = "nexvr_history")

class PlaybackHistoryRepository(private val context: Context) {

    private object Keys {
        val HISTORY_JSON = stringPreferencesKey("history_entries_json")
    }

    val allRecordsFlow: Flow<List<VideoItem>> = context.historyDataStore.data.map { prefs ->
        decodeEntries(prefs[Keys.HISTORY_JSON])
    }

    val continueWatchingFlow: Flow<List<VideoItem>> = allRecordsFlow.map { items ->
        items.filter { it.isInProgress }
            .sortedByDescending { it.lastPlayedAtMs }
    }

    val recentlyPlayedFlow: Flow<List<VideoItem>> = allRecordsFlow.map { items ->
        items.filter { it.lastPlayedAtMs > 0L }
            .sortedByDescending { it.lastPlayedAtMs }
            .take(20)
    }

    val importedVideosFlow: Flow<List<VideoItem>> = allRecordsFlow.map { items ->
        items.filter { it.isImported }
            .sortedByDescending { it.dateAddedSec }
    }

    suspend fun recordPlayback(
        item: VideoItem,
        positionMs: Long,
        durationMs: Long,
        projectionMode: VrProjectionMode,
        stereoMode: StereoMode
    ) {
        val now = System.currentTimeMillis()
        context.historyDataStore.edit { prefs ->
            val current = decodeEntries(prefs[Keys.HISTORY_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.uri == item.uri }
            val existing = if (idx >= 0) current[idx] else null
            val updated = item.copy(
                durationMs = if (durationMs > 0L) durationMs else existing?.durationMs ?: item.durationMs,
                lastPositionMs = positionMs.coerceAtLeast(0L),
                lastPlayedAtMs = now,
                projectionMode = projectionMode,
                stereoMode = stereoMode,
                isImported = existing?.isImported ?: item.isImported
            )
            if (idx >= 0) {
                current[idx] = updated
            } else {
                current.add(0, updated)
            }
            prefs[Keys.HISTORY_JSON] = encodeEntries(current.take(60))
        }
    }

    suspend fun addImportedVideo(item: VideoItem) {
        context.historyDataStore.edit { prefs ->
            val current = decodeEntries(prefs[Keys.HISTORY_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.uri == item.uri }
            val importedItem = item.copy(isImported = true)
            if (idx >= 0) {
                current[idx] = current[idx].copy(
                    title = importedItem.title,
                    durationMs = importedItem.durationMs.takeIf { it > 0L } ?: current[idx].durationMs,
                    width = importedItem.width.takeIf { it > 0 } ?: current[idx].width,
                    height = importedItem.height.takeIf { it > 0 } ?: current[idx].height,
                    isImported = true
                )
            } else {
                current.add(0, importedItem)
            }
            prefs[Keys.HISTORY_JSON] = encodeEntries(current.take(60))
        }
    }

    suspend fun clearHistory() {
        context.historyDataStore.edit { prefs ->
            val importedOnly = decodeEntries(prefs[Keys.HISTORY_JSON])
                .filter { it.isImported }
                .map { it.copy(lastPositionMs = 0L, lastPlayedAtMs = 0L) }
            prefs[Keys.HISTORY_JSON] = encodeEntries(importedOnly)
        }
    }

    companion object {
        internal fun encodeEntries(items: List<VideoItem>): String {
            val array = JSONArray()
            items.forEach { item ->
                array.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("uri", item.uri)
                        put("title", item.title)
                        put("durationMs", item.durationMs)
                        put("width", item.width)
                        put("height", item.height)
                        put("sizeBytes", item.sizeBytes)
                        put("dateAddedSec", item.dateAddedSec)
                        put("lastPositionMs", item.lastPositionMs)
                        put("lastPlayedAtMs", item.lastPlayedAtMs)
                        put("projectionMode", item.projectionMode.name)
                        put("stereoMode", item.stereoMode.name)
                        put("isImported", item.isImported)
                    }
                )
            }
            return array.toString()
        }

        internal fun decodeEntries(raw: String?): List<VideoItem> {
            if (raw.isNullOrBlank()) return emptyList()
            return try {
                val array = JSONArray(raw)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        add(
                            VideoItem(
                                id = obj.optString("id"),
                                uri = obj.optString("uri"),
                                title = obj.optString("title", "Untitled Video"),
                                durationMs = obj.optLong("durationMs", 0L),
                                width = obj.optInt("width", 0),
                                height = obj.optInt("height", 0),
                                sizeBytes = obj.optLong("sizeBytes", 0L),
                                dateAddedSec = obj.optLong("dateAddedSec", 0L),
                                lastPositionMs = obj.optLong("lastPositionMs", 0L),
                                lastPlayedAtMs = obj.optLong("lastPlayedAtMs", 0L),
                                projectionMode = VrProjectionMode.fromName(obj.optString("projectionMode")),
                                stereoMode = StereoMode.fromName(obj.optString("stereoMode")),
                                isImported = obj.optBoolean("isImported", false)
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
