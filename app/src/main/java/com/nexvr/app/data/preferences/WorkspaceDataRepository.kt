package com.nexvr.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.workspaceDataStore: DataStore<Preferences> by preferencesDataStore(name = "nexvr_workspace_data")

data class WorkspacePersistedData(
    val noteText: String = "Welcome to NEXVR!\n\nPoint with your index finger and pinch with your thumb to type, move windows, or browse.",
    val scriptText: String = "NEXVR Spatial Teleprompter\n\nLook naturally toward the floating lens.\nUse Play/Pause to scroll your presentation script smoothly while wearing your headset.\n\nHold an open palm to bring up the main menu at any time.",
    val pulseCatchBestScore: Int = 0,
    val targetStrikeBestScore: Int = 0
)

class WorkspaceDataRepository(private val context: Context) {

    private object Keys {
        val NOTE_TEXT = stringPreferencesKey("note_text")
        val SCRIPT_TEXT = stringPreferencesKey("script_text")
        val PULSE_BEST = intPreferencesKey("pulse_catch_best")
        val TARGET_BEST = intPreferencesKey("target_strike_best")
    }

    val dataFlow: Flow<WorkspacePersistedData> = context.workspaceDataStore.data.map { prefs ->
        val def = WorkspacePersistedData()
        WorkspacePersistedData(
            noteText = prefs[Keys.NOTE_TEXT] ?: def.noteText,
            scriptText = prefs[Keys.SCRIPT_TEXT] ?: def.scriptText,
            pulseCatchBestScore = prefs[Keys.PULSE_BEST] ?: 0,
            targetStrikeBestScore = prefs[Keys.TARGET_BEST] ?: 0
        )
    }

    suspend fun saveNoteText(text: String) {
        context.workspaceDataStore.edit { it[Keys.NOTE_TEXT] = text }
    }

    suspend fun saveScriptText(text: String) {
        context.workspaceDataStore.edit { it[Keys.SCRIPT_TEXT] = text }
    }

    suspend fun savePulseCatchBest(score: Int) {
        context.workspaceDataStore.edit { prefs ->
            val current = prefs[Keys.PULSE_BEST] ?: 0
            if (score > current) prefs[Keys.PULSE_BEST] = score
        }
    }

    suspend fun saveTargetStrikeBest(score: Int) {
        context.workspaceDataStore.edit { prefs ->
            val current = prefs[Keys.TARGET_BEST] ?: 0
            if (score > current) prefs[Keys.TARGET_BEST] = score
        }
    }
}
