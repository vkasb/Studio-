package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "vector_studio_prefs")

data class StudioSettings(
    val offlineTtsSpeechRate: Float = 1.0f,
    val offlineTtsPitch: Float = 1.0f,
    val ttsLanguageTag: String = "hi-IN",
    val autoDuckingDefault: Boolean = true,
    val magnetSnapDefault: Boolean = false
)

class StudioPreferences(private val context: Context) {

    private object Keys {
        val OFFLINE_RATE = floatPreferencesKey("offline_tts_rate")
        val OFFLINE_PITCH = floatPreferencesKey("offline_tts_pitch")
        val TTS_LANGUAGE_TAG = stringPreferencesKey("tts_language_tag")
        val AUTO_DUCKING_DEFAULT = booleanPreferencesKey("auto_ducking_default")
        val MAGNET_SNAP_DEFAULT = booleanPreferencesKey("magnet_snap_default")
    }

    val settingsFlow: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
        StudioSettings(
            offlineTtsSpeechRate = prefs[Keys.OFFLINE_RATE] ?: 1.0f,
            offlineTtsPitch = prefs[Keys.OFFLINE_PITCH] ?: 1.0f,
            ttsLanguageTag = prefs[Keys.TTS_LANGUAGE_TAG] ?: "hi-IN",
            autoDuckingDefault = prefs[Keys.AUTO_DUCKING_DEFAULT] ?: true,
            magnetSnapDefault = prefs[Keys.MAGNET_SNAP_DEFAULT] ?: false
        )
    }

    suspend fun setOfflineTtsParams(rate: Float, pitch: Float, languageTag: String? = null) {
        context.studioDataStore.edit {
            it[Keys.OFFLINE_RATE] = rate.coerceIn(0.5f, 2.0f)
            it[Keys.OFFLINE_PITCH] = pitch.coerceIn(0.5f, 2.0f)
            if (languageTag != null) {
                it[Keys.TTS_LANGUAGE_TAG] = languageTag
            }
        }
    }

    suspend fun setAutoDuckingDefault(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.AUTO_DUCKING_DEFAULT] = enabled }
    }

    suspend fun setMagnetSnapDefault(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.MAGNET_SNAP_DEFAULT] = enabled }
    }
}
