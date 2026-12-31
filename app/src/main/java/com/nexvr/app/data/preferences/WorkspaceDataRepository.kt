package com.nexvr.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.workspaceDataStore: DataStore<Preferences> by preferencesDataStore(name = "nexvr_workspace_data")

data class WorkspacePersistedData(
    val noteText: String = "Welcome to NexVR!\n\nPoint with your index finger and pinch with your thumb to type, move windows, or browse.",
    val scriptText: String = "NexVR Spatial Teleprompter\n\nLook naturally toward the floating lens.\nUse Play/Pause to scroll your presentation script smoothly while wearing your headset.",
    val pulseCatchBestScore: Int = 0,
    val targetStrikeBestScore: Int = 0,
    val zombieBestScore: Int = 0,
    val katanaBestScore: Int = 0,
    val spaceBestScore: Int = 0,
    val footballBestScore: Int = 0,
    val cricketBestScore: Int = 0,
    val pinnedAppIds: Set<String> = emptySet(),
    val recentAppIds: List<String> = emptyList()
)

class WorkspaceDataRepository(private val context: Context) {

    private object Keys {
        val NOTE_TEXT = stringPreferencesKey("note_text")
        val SCRIPT_TEXT = stringPreferencesKey("script_text")
        val PULSE_BEST = intPreferencesKey("pulse_catch_best")
        val TARGET_BEST = intPreferencesKey("target_strike_best")
        val ZOMBIE_BEST = intPreferencesKey("zombie_survival_best")
        val KATANA_BEST = intPreferencesKey("katana_slicer_best")
        val SPACE_BEST = intPreferencesKey("space_shooter_best")
        val FOOTBALL_BEST = intPreferencesKey("football_vr_best")
        val CRICKET_BEST = intPreferencesKey("cricket_vr_best")
        val PINNED_APPS = stringSetPreferencesKey("pinned_apps")
        val RECENT_APPS = stringPreferencesKey("recent_apps_csv")
    }

    val dataFlow: Flow<WorkspacePersistedData> = context.workspaceDataStore.data.map { prefs ->
        val def = WorkspacePersistedData()
        val recentRaw = prefs[Keys.RECENT_APPS].orEmpty()
        WorkspacePersistedData(
            noteText = prefs[Keys.NOTE_TEXT] ?: def.noteText,
            scriptText = prefs[Keys.SCRIPT_TEXT] ?: def.scriptText,
            pulseCatchBestScore = prefs[Keys.PULSE_BEST] ?: 0,
            targetStrikeBestScore = prefs[Keys.TARGET_BEST] ?: 0,
            zombieBestScore = prefs[Keys.ZOMBIE_BEST] ?: 0,
            katanaBestScore = prefs[Keys.KATANA_BEST] ?: 0,
            spaceBestScore = prefs[Keys.SPACE_BEST] ?: 0,
            footballBestScore = prefs[Keys.FOOTBALL_BEST] ?: 0,
            cricketBestScore = prefs[Keys.CRICKET_BEST] ?: 0,
            pinnedAppIds = prefs[Keys.PINNED_APPS] ?: emptySet(),
            recentAppIds = recentRaw.split('|').filter { it.isNotBlank() }
        )
    }

    suspend fun saveNoteText(text: String) {
        context.workspaceDataStore.edit { it[Keys.NOTE_TEXT] = text }
    }

    suspend fun saveScriptText(text: String) {
        context.workspaceDataStore.edit { it[Keys.SCRIPT_TEXT] = text }
    }

    suspend fun savePulseCatchBest(score: Int) = saveMax(Keys.PULSE_BEST, score)
    suspend fun saveTargetStrikeBest(score: Int) = saveMax(Keys.TARGET_BEST, score)
    suspend fun saveZombieBest(score: Int) = saveMax(Keys.ZOMBIE_BEST, score)
    suspend fun saveKatanaBest(score: Int) = saveMax(Keys.KATANA_BEST, score)
    suspend fun saveSpaceBest(score: Int) = saveMax(Keys.SPACE_BEST, score)
    suspend fun saveFootballBest(score: Int) = saveMax(Keys.FOOTBALL_BEST, score)
    suspend fun saveCricketBest(score: Int) = saveMax(Keys.CRICKET_BEST, score)

    suspend fun togglePinnedApp(id: String) {
        context.workspaceDataStore.edit { prefs ->
            val next = (prefs[Keys.PINNED_APPS] ?: emptySet()).toMutableSet()
            if (!next.add(id)) next.remove(id)
            prefs[Keys.PINNED_APPS] = next
        }
    }

    suspend fun recordRecentApp(id: String) {
        context.workspaceDataStore.edit { prefs ->
            val cur = (prefs[Keys.RECENT_APPS].orEmpty()).split('|').filter { it.isNotBlank() }.toMutableList()
            cur.remove(id)
            cur.add(0, id)
            prefs[Keys.RECENT_APPS] = cur.take(12).joinToString("|")
        }
    }

    private suspend fun saveMax(key: Preferences.Key<Int>, score: Int) {
        context.workspaceDataStore.edit { prefs ->
            val current = prefs[key] ?: 0
            if (score > current) prefs[key] = score
        }
    }
}
