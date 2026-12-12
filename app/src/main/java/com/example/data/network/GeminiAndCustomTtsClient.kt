package com.example.data.network

import android.content.Context
import android.util.Base64
import com.example.model.CustomApiConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

class GeminiAndCustomTtsClient(private val context: Context) {

    private val ttsDir: File by lazy {
        File(context.filesDir, "tts_audio").apply { mkdirs() }
    }

    /**
     * Synthesizes speech using the user's pasted Gemini API Key via Gemini 2.5 Flash TTS endpoint.
     * Supports Hindi, Hinglish, and English naturally with selectable prebuilt voices.
     */
    suspend fun synthesizeWithGeminiKey(
        apiKey: String,
        text: String,
        voiceName: String = "Kore"
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(apiKey.isNotBlank()) { "Please paste your Gemini API key first." }
            require(text.isNotBlank()) { "Script text is empty." }

            val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-preview-tts:generateContent?key=${apiKey.trim()}"

            val payload = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply {
                                put("text", "Read this script expressively and clearly:\n$text")
                            })
                        })
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("responseModalities", JSONArray().apply { put("AUDIO") })
                    put("speechConfig", JSONObject().apply {
                        put("voiceConfig", JSONObject().apply {
                            put("prebuiltVoiceConfig", JSONObject().apply {
                                put("voiceName", voiceName)
                            })
                        })
                    })
                })
            }

            val req = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            NetworkClientFactory.sharedOkHttp.newCall(req).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errMsg = runCatching {
                        JSONObject(rawBody).optJSONObject("error")?.optString("message")
                    }.getOrNull()
                    throw IllegalStateException(errMsg ?: "Gemini TTS HTTP ${resp.code}")
                }
                val root = JSONObject(rawBody)
                val candidates = root.optJSONArray("candidates")
                val parts = candidates?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?: throw IllegalStateException("No audio candidates returned by Gemini API")

                var inlineData: JSONObject? = null
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i)
                    val data = part?.optJSONObject("inlineData")
                    if (data != null) {
                        inlineData = data
                        break
                    }
                }
                val audioObj = inlineData ?: throw IllegalStateException("Gemini response contained no audio inlineData")
                val mimeType = audioObj.optString("mimeType", "audio/L16;rate=24000")
                val base64Str = audioObj.optString("data")
                val rawBytes = Base64.decode(base64Str, Base64.DEFAULT)

                val outFile = File(ttsDir, "gemini_tts_${UUID.randomUUID().toString().take(8)}.wav")
                if (mimeType.contains("wav", ignoreCase = true)) {
                    FileOutputStream(outFile).use { it.write(rawBytes) }
                } else {
                    // Gemini TTS returns signed 16-bit LE PCM at 24000 Hz mono by default
                    val sampleRate = Regex("rate=(\\d+)").find(mimeType)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24000
                    writeWavFromPcm16(rawBytes, sampleRate, 1, outFile)
                }
                outFile
            }
        }
    }

    /**
     * Synthesizes speech using Google Cloud Text-to-Speech REST API with the user's pasted API key.
     */
    suspend fun synthesizeWithGoogleCloudTts(
        apiKey: String,
        text: String,
        voiceName: String = "hi-IN-Wavenet-D",
        languageCode: String = "hi-IN"
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(apiKey.isNotBlank()) { "Please paste your Google Cloud TTS API key first." }
            require(text.isNotBlank()) { "Script text is empty." }

            val url = "https://texttospeech.googleapis.com/v1/text:synthesize?key=${apiKey.trim()}"
            val payload = JSONObject().apply {
                put("input", JSONObject().put("text", text))
                put("voice", JSONObject().apply {
                    put("languageCode", languageCode)
                    put("name", voiceName)
                })
                put("audioConfig", JSONObject().apply {
                    put("audioEncoding", "LINEAR16")
                    put("sampleRateHertz", 24000)
                })
            }

            val req = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            NetworkClientFactory.sharedOkHttp.newCall(req).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errMsg = runCatching {
                        JSONObject(rawBody).optJSONObject("error")?.optString("message")
                    }.getOrNull()
                    throw IllegalStateException(errMsg ?: "Google TTS HTTP ${resp.code}")
                }
                val base64Audio = JSONObject(rawBody).optString("audioContent")
                if (base64Audio.isBlank()) throw IllegalStateException("No audioContent returned")
                val bytes = Base64.decode(base64Audio, Base64.DEFAULT)
                val outFile = File(ttsDir, "gcloud_tts_${UUID.randomUUID().toString().take(8)}.wav")
                FileOutputStream(outFile).use { it.write(bytes) }
                outFile
            }
        }
    }

    /**
     * Uses the user's pasted Gemini API Key to generate/refine Hindi animation dialogue scripts.
     */
    suspend fun generateHindiScriptWithGemini(
        apiKey: String,
        topicPrompt: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(apiKey.isNotBlank()) { "Please paste your Gemini API key first." }
            val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${apiKey.trim()}"
            val payload = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().put("text", "Write a short, engaging 2D animation story script in Hindi (Devanagari) ready for Text-to-Speech narration on the topic: $topicPrompt. Return only the spoken narration lines."))
                        })
                    })
                })
            }
            val req = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            NetworkClientFactory.sharedOkHttp.newCall(req).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Gemini Script HTTP ${resp.code}")
                }
                val text = JSONObject(rawBody)
                    .optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    ?.trim()
                text?.takeIf { it.isNotBlank() } ?: throw IllegalStateException("Empty script response")
            }
        }
    }

    /**
     * Tests connectivity of any pasted Gemini key or Custom REST API endpoint.
     */
    suspend fun testGeminiKey(apiKey: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(apiKey.isNotBlank()) { "API key is empty" }
            val url = "https://generativelanguage.googleapis.com/v1beta/models?key=${apiKey.trim()}"
            val req = Request.Builder().url(url).get().build()
            NetworkClientFactory.sharedOkHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("HTTP ${resp.code}: Invalid or restricted key")
                }
                val count = JSONObject(resp.body?.string().orEmpty())
                    .optJSONArray("models")?.length() ?: 0
                "Connected ($count Gemini models available)"
            }
        }
    }

    suspend fun testCustomConnection(conn: CustomApiConnection): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(conn.endpointUrl.startsWith("https://")) { "Endpoint must start with https://" }
            val reqBuilder = Request.Builder().url(conn.endpointUrl)
            if (conn.apiKey.isNotBlank()) {
                reqBuilder.header(conn.headerName.ifBlank { "Authorization" }, "${conn.headerPrefix}${conn.apiKey.trim()}")
            }
            val req = reqBuilder.get().build()
            NetworkClientFactory.sharedOkHttp.newCall(req).execute().use { resp ->
                // Some POST-only APIs return 405 Method Not Allowed on GET, which still confirms live TLS/host/auth reachability
                if (resp.isSuccessful || resp.code == 405 || resp.code == 400) {
                    "Reachable (HTTP ${resp.code})"
                } else if (resp.code == 401 || resp.code == 403) {
                    throw IllegalStateException("Auth rejected (HTTP ${resp.code})")
                } else {
                    throw IllegalStateException("HTTP ${resp.code}")
                }
            }
        }
    }

    /**
     * Calls any user-connected custom REST TTS/Audio API (e.g., ElevenLabs, OpenAI Audio Speech, or custom server).
     */
    suspend fun synthesizeWithCustomApi(
        conn: CustomApiConnection,
        text: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(conn.endpointUrl.startsWith("https://")) { "Valid HTTPS endpoint URL required" }
            require(conn.apiKey.isNotBlank()) { "API key required for ${conn.name}" }
            require(text.isNotBlank()) { "Script text is empty" }

            val jsonBody = JSONObject().apply {
                put("text", text)
                put("input", text)
                if (conn.modelOrVoiceId.isNotBlank()) {
                    put("model", conn.modelOrVoiceId)
                    put("voice", conn.modelOrVoiceId)
                }
            }.toString()

            val req = Request.Builder()
                .url(conn.endpointUrl)
                .header(conn.headerName.ifBlank { "Authorization" }, "${conn.headerPrefix}${conn.apiKey.trim()}")
                .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            NetworkClientFactory.sharedOkHttp.newCall(req).execute().use { resp ->
                val contentType = resp.header("Content-Type").orEmpty()
                val bodyBytes = resp.body?.bytes() ?: ByteArray(0)
                if (!resp.isSuccessful) {
                    throw IllegalStateException("${conn.name} HTTP ${resp.code}")
                }
                if (contentType.contains("audio") || contentType.contains("octet-stream")) {
                    val ext = if (contentType.contains("wav")) "wav" else "mp3"
                    val outFile = File(ttsDir, "custom_tts_${UUID.randomUUID().toString().take(8)}.$ext")
                    FileOutputStream(outFile).use { it.write(bodyBytes) }
                    outFile
                } else {
                    // Try parsing JSON { audioContent / audio / data }
                    val json = JSONObject(String(bodyBytes))
                    val b64 = json.optString("audioContent")
                        .ifBlank { json.optString("audio") }
                        .ifBlank { json.optString("data") }
                    if (b64.isBlank()) {
                        throw IllegalStateException("Response was neither binary audio nor JSON audioContent")
                    }
                    val decoded = Base64.decode(b64, Base64.DEFAULT)
                    val outFile = File(ttsDir, "custom_tts_${UUID.randomUUID().toString().take(8)}.mp3")
                    FileOutputStream(outFile).use { it.write(decoded) }
                    outFile
                }
            }
        }
    }

    private fun writeWavFromPcm16(pcmBytes: ByteArray, sampleRate: Int, channels: Int, outFile: File) {
        val byteRate = sampleRate * channels * 2
        val dataSize = pcmBytes.size
        val header = ByteArrayOutputStream(44).apply {
            write("RIFF".toByteArray())
            write(intToLe(36 + dataSize))
            write("WAVE".toByteArray())
            write("fmt ".toByteArray())
            write(intToLe(16))
            write(shortToLe(1)) // PCM
            write(shortToLe(channels.toShort()))
            write(intToLe(sampleRate))
            write(intToLe(byteRate))
            write(shortToLe((channels * 2).toShort()))
            write(shortToLe(16))
            write("data".toByteArray())
            write(intToLe(dataSize))
        }.toByteArray()

        FileOutputStream(outFile).use { out ->
            out.write(header)
            out.write(pcmBytes)
        }
    }

    private fun intToLe(value: Int): ByteArray =
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array()

    private fun shortToLe(value: Short): ByteArray =
        ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(value).array()
}
