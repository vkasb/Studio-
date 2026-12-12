package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CustomApiConnection
import com.example.model.TtsEngineMode
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "vector_studio_prefs")

data class StudioApiSettings(
    val geminiApiKey: String = "",
    val googleCloudTtsKey: String = "",
    val activeTtsEngine: TtsEngineMode = TtsEngineMode.DEVICE_OFFLINE,
    val geminiVoiceName: String = "Kore",
    val googleCloudVoiceName: String = "hi-IN-Wavenet-D",
    val offlineTtsSpeechRate: Float = 1.0f,
    val offlineTtsPitch: Float = 1.0f,
    val customConnections: List<CustomApiConnection> = emptyList(),
    val activeCustomConnectionId: String? = null
)

class ApiKeyPreferences(private val context: Context) {

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val listType = Types.newParameterizedType(List::class.java, CustomApiConnection::class.java)
    private val connectionsAdapter = moshi.adapter<List<CustomApiConnection>>(listType)

    private object Keys {
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val GOOGLE_CLOUD_TTS_KEY = stringPreferencesKey("google_cloud_tts_key")
        val ACTIVE_TTS_ENGINE = stringPreferencesKey("active_tts_engine")
        val GEMINI_VOICE = stringPreferencesKey("gemini_voice")
        val GOOGLE_CLOUD_VOICE = stringPreferencesKey("google_cloud_voice")
        val OFFLINE_RATE = floatPreferencesKey("offline_tts_rate")
        val OFFLINE_PITCH = floatPreferencesKey("offline_tts_pitch")
        val CUSTOM_CONNECTIONS_JSON = stringPreferencesKey("custom_connections_json")
        val ACTIVE_CUSTOM_CONNECTION_ID = stringPreferencesKey("active_custom_connection_id")
    }

    val settingsFlow: Flow<StudioApiSettings> = context.studioDataStore.data.map { prefs ->
        val engineName = prefs[Keys.ACTIVE_TTS_ENGINE] ?: TtsEngineMode.DEVICE_OFFLINE.name
        val engine = runCatching { TtsEngineMode.valueOf(engineName) }.getOrDefault(TtsEngineMode.DEVICE_OFFLINE)
        val connectionsJson = prefs[Keys.CUSTOM_CONNECTIONS_JSON]
        val connections = if (!connectionsJson.isNullOrBlank()) {
            runCatching { connectionsAdapter.fromJson(connectionsJson) }.getOrNull().orEmpty()
        } else {
            emptyList()
        }
        StudioApiSettings(
            geminiApiKey = prefs[Keys.GEMINI_API_KEY].orEmpty(),
            googleCloudTtsKey = prefs[Keys.GOOGLE_CLOUD_TTS_KEY].orEmpty(),
            activeTtsEngine = engine,
            geminiVoiceName = prefs[Keys.GEMINI_VOICE] ?: "Kore",
            googleCloudVoiceName = prefs[Keys.GOOGLE_CLOUD_VOICE] ?: "hi-IN-Wavenet-D",
            offlineTtsSpeechRate = prefs[Keys.OFFLINE_RATE] ?: 1.0f,
            offlineTtsPitch = prefs[Keys.OFFLINE_PITCH] ?: 1.0f,
            customConnections = connections,
            activeCustomConnectionId = prefs[Keys.ACTIVE_CUSTOM_CONNECTION_ID]
        )
    }

    suspend fun saveGeminiKey(key: String) {
        context.studioDataStore.edit { it[Keys.GEMINI_API_KEY] = key.trim() }
    }

    suspend fun saveGoogleCloudTtsKey(key: String) {
        context.studioDataStore.edit { it[Keys.GOOGLE_CLOUD_TTS_KEY] = key.trim() }
    }

    suspend fun setActiveTtsEngine(engine: TtsEngineMode) {
        context.studioDataStore.edit { it[Keys.ACTIVE_TTS_ENGINE] = engine.name }
    }

    suspend fun setGeminiVoice(voice: String) {
        context.studioDataStore.edit { it[Keys.GEMINI_VOICE] = voice }
    }

    suspend fun setGoogleCloudVoice(voice: String) {
        context.studioDataStore.edit { it[Keys.GOOGLE_CLOUD_VOICE] = voice }
    }

    suspend fun setOfflineTtsParams(rate: Float, pitch: Float) {
        context.studioDataStore.edit {
            it[Keys.OFFLINE_RATE] = rate.coerceIn(0.5f, 2.0f)
            it[Keys.OFFLINE_PITCH] = pitch.coerceIn(0.5f, 2.0f)
        }
    }

    suspend fun saveCustomConnections(
        connections: List<CustomApiConnection>,
        activeId: String? = null
    ) {
        val json = connectionsAdapter.toJson(connections)
        context.studioDataStore.edit {
            it[Keys.CUSTOM_CONNECTIONS_JSON] = json
            if (activeId != null) {
                it[Keys.ACTIVE_CUSTOM_CONNECTION_ID] = activeId
            }
        }
    }

    suspend fun setActiveCustomConnectionId(id: String?) {
        context.studioDataStore.edit {
            if (id == null) it.remove(Keys.ACTIVE_CUSTOM_CONNECTION_ID)
            else it[Keys.ACTIVE_CUSTOM_CONNECTION_ID] = id
        }
    }
}
