package com.example.engine

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.sqrt

class AudioMixerAndTtsEngine(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private val initDeferred = CompletableDeferred<Boolean>()

    private val _ttsStatus = MutableStateFlow("Initializing offline TTS...")
    val ttsStatus: StateFlow<String> = _ttsStatus.asStateFlow()

    private val _hindiAvailable = MutableStateFlow(false)
    val hindiAvailable: StateFlow<Boolean> = _hindiAvailable.asStateFlow()

    private var voicePlayer: MediaPlayer? = null
    private var bgmPlayer: MediaPlayer? = null

    private val ttsOutDir: File by lazy {
        File(context.filesDir, "tts_audio").apply { mkdirs() }
    }

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val hindiLocale = Locale("hi", "IN")
                val res = tts?.setLanguage(hindiLocale) ?: TextToSpeech.LANG_NOT_SUPPORTED
                val isHindiOk = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
                _hindiAvailable.value = isHindiOk
                if (!isHindiOk) {
                    tts?.setLanguage(Locale("en", "IN"))
                    _ttsStatus.value = "Offline TTS Ready (English/System fallback)"
                } else {
                    _ttsStatus.value = "Offline Hindi TTS Ready (hi-IN)"
                }
                ttsReady = true
                initDeferred.complete(true)
            } else {
                _ttsStatus.value = "Device TTS unavailable"
                initDeferred.complete(false)
            }
        }
    }

    /**
     * Splits unlimited Hindi/English script into clean sentence chunks under 300 chars
     * so Android's TextToSpeech never cuts off long narrations.
     */
    fun chunkScript(script: String, maxChunkLen: Int = 280): List<String> {
        val cleaned = script.trim()
        if (cleaned.isEmpty()) return emptyList()
        val rawSentences = cleaned.split(Regex("(?<=[।.!?\\n])\\s+"))
        val chunks = mutableListOf<String>()
        val current = StringBuilder()

        for (sentence in rawSentences) {
            val s = sentence.trim()
            if (s.isEmpty()) continue
            if (s.length > maxChunkLen) {
                if (current.isNotEmpty()) {
                    chunks.add(current.toString().trim())
                    current.clear()
                }
                var start = 0
                while (start < s.length) {
                    val end = (start + maxChunkLen).coerceAtMost(s.length)
                    chunks.add(s.substring(start, end).trim())
                    start = end
                }
            } else if (current.length + s.length + 1 > maxChunkLen) {
                chunks.add(current.toString().trim())
                current.clear()
                current.append(s)
            } else {
                if (current.isNotEmpty()) current.append(' ')
                current.append(s)
            }
        }
        if (current.isNotEmpty()) chunks.add(current.toString().trim())
        return chunks
    }

    /**
     * Generates a single continuous offline WAV file from an unlimited script using chunked
     * Android TextToSpeech synthesis, so it plays in timeline preview, computes lip-sync RMS,
     * and mixes directly into exported MP4/WebM/M4A/WAV!
     */
    suspend fun synthesizeOfflineHindiWav(
        script: String,
        speechRate: Float = 1.0f,
        pitch: Float = 1.0f,
        preferHindi: Boolean = true
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val ready = initDeferred.await()
            if (!ready || !ttsReady) {
                throw IllegalStateException("Offline Android TTS engine is not ready")
            }
            val engine = tts ?: throw IllegalStateException("TTS instance null")
            if (preferHindi && _hindiAvailable.value) {
                engine.language = Locale("hi", "IN")
            } else {
                engine.language = Locale("en", "IN")
            }
            engine.setSpeechRate(speechRate.coerceIn(0.5f, 2.0f))
            engine.setPitch(pitch.coerceIn(0.5f, 2.0f))

            val chunks = chunkScript(script)
            if (chunks.isEmpty()) throw IllegalStateException("Script is empty")

            val tempWavs = mutableListOf<File>()
            for ((index, chunk) in chunks.withIndex()) {
                val utteranceId = "chunk_${UUID.randomUUID()}_$index"
                val chunkFile = File(ttsOutDir, "$utteranceId.wav")
                val done = CompletableDeferred<Boolean>()
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) {
                        if (id == utteranceId) done.complete(true)
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) {
                        if (id == utteranceId) done.complete(false)
                    }
                    override fun onError(id: String?, errorCode: Int) {
                        if (id == utteranceId) done.complete(false)
                    }
                })
                val params = Bundle()
                val res = engine.synthesizeToFile(chunk, params, chunkFile, utteranceId)
                if (res != TextToSpeech.SUCCESS) {
                    throw IllegalStateException("TTS synthesizeToFile failed on chunk $index")
                }
                val ok = done.await()
                if (ok && chunkFile.exists() && chunkFile.length() > 44) {
                    tempWavs.add(chunkFile)
                }
            }

            if (tempWavs.isEmpty()) {
                throw IllegalStateException("No audio frames synthesized by device TTS")
            }

            val finalFile = File(ttsOutDir, "offline_tts_${UUID.randomUUID().toString().take(8)}.wav")
            concatenateWavFiles(tempWavs, finalFile)
            tempWavs.forEach { it.delete() }
            finalFile
        }
    }

    fun speakLivePreview(script: String, speechRate: Float, pitch: Float) {
        val engine = tts ?: return
        if (!ttsReady) return
        engine.setSpeechRate(speechRate.coerceIn(0.5f, 2.0f))
        engine.setPitch(pitch.coerceIn(0.5f, 2.0f))
        val chunks = chunkScript(script)
        chunks.forEachIndexed { i, chunk ->
            val mode = if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(chunk, mode, null, "live_$i")
        }
    }

    fun stopLiveTts() {
        tts?.stop()
    }

    fun startTimelineAudioPlayback(
        voicePath: String?,
        voiceVolume: Float,
        bgmPath: String?,
        bgmVolume: Float,
        seekSec: Float
    ) {
        stopTimelineAudioPlayback()
        val seekMs = (seekSec * 1000f).toInt().coerceAtLeast(0)

        if (!voicePath.isNullOrBlank() && File(voicePath).exists()) {
            runCatching {
                voicePlayer = MediaPlayer().apply {
                    setDataSource(voicePath)
                    prepare()
                    if (seekMs < duration) seekTo(seekMs)
                    setVolume(voiceVolume, voiceVolume)
                    start()
                }
            }
        }
        if (!bgmPath.isNullOrBlank() && File(bgmPath).exists()) {
            runCatching {
                bgmPlayer = MediaPlayer().apply {
                    setDataSource(bgmPath)
                    isLooping = true
                    prepare()
                    if (duration > 0) seekTo(seekMs % duration)
                    setVolume(bgmVolume, bgmVolume)
                    start()
                }
            }
        }
    }

    fun updatePlaybackVolumes(voiceVolume: Float, bgmVolume: Float) {
        runCatching { voicePlayer?.setVolume(voiceVolume, voiceVolume) }
        runCatching { bgmPlayer?.setVolume(bgmVolume, bgmVolume) }
    }

    fun stopTimelineAudioPlayback() {
        runCatching { voicePlayer?.stop() }
        runCatching { voicePlayer?.release() }
        voicePlayer = null
        runCatching { bgmPlayer?.stop() }
        runCatching { bgmPlayer?.release() }
        bgmPlayer = null
    }

    /**
     * Decodes any audio file (WAV/MP3/M4A/OGG) to mono 44.1kHz PCM float/short samples
     * and computes both duration and a 30fps RMS lip-sync envelope.
     */
    suspend fun analyzeAudioFile(filePath: String): Pair<Float, FloatArray> = withContext(Dispatchers.IO) {
        val pcm = decodeAudioToMonoPcm(filePath, targetSampleRate = 44100)
        if (pcm.isEmpty()) return@withContext (0f to FloatArray(0))
        val durationSec = pcm.size / 44100f
        val samplesPerFrame = 44100 / 30
        val frameCount = (pcm.size / samplesPerFrame).coerceAtLeast(1)
        val envelope = FloatArray(frameCount)
        for (f in 0 until frameCount) {
            val start = f * samplesPerFrame
            val end = (start + samplesPerFrame).coerceAtMost(pcm.size)
            var sumSq = 0.0
            for (i in start until end) {
                val norm = pcm[i] / 32768.0
                sumSq += norm * norm
            }
            val rms = sqrt(sumSq / (end - start).coerceAtLeast(1)).toFloat()
            envelope[f] = (rms * 4.5f).coerceIn(0f, 1f)
        }
        durationSec to envelope
    }

    fun release() {
        stopTimelineAudioPlayback()
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    private fun concatenateWavFiles(inputs: List<File>, output: File) {
        var sampleRate = 22050
        var channels = 1
        val pcmOut = ByteArrayOutputStream()
        for ((idx, f) in inputs.withIndex()) {
            val bytes = f.readBytes()
            if (bytes.size <= 44) continue
            if (idx == 0) {
                val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                channels = bb.getShort(22).toInt().coerceAtLeast(1)
                sampleRate = bb.getInt(24).coerceAtLeast(8000)
            }
            // Locate 'data' chunk robustly
            var offset = 12
            var dataStart = 44
            while (offset + 8 < bytes.size) {
                val chunkId = String(bytes, offset, 4)
                val chunkSize = ByteBuffer.wrap(bytes, offset + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
                if (chunkId == "data") {
                    dataStart = offset + 8
                    val len = chunkSize.coerceIn(0, bytes.size - dataStart)
                    pcmOut.write(bytes, dataStart, len)
                    break
                }
                offset += 8 + chunkSize.coerceAtLeast(0)
            }
        }
        val allPcm = pcmOut.toByteArray()
        val byteRate = sampleRate * channels * 2
        val header = ByteArrayOutputStream(44).apply {
            write("RIFF".toByteArray())
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(36 + allPcm.size).array())
            write("WAVE".toByteArray())
            write("fmt ".toByteArray())
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(16).array())
            write(ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(1).array())
            write(ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(channels.toShort()).array())
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(sampleRate).array())
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(byteRate).array())
            write(ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort((channels * 2).toShort()).array())
            write(ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(16).array())
            write("data".toByteArray())
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(allPcm.size).array())
        }.toByteArray()

        FileOutputStream(output).use { out ->
            out.write(header)
            out.write(allPcm)
        }
    }

    companion object {
        /**
         * Decodes WAV/MP3/M4A/OGG via Android MediaExtractor + MediaCodec and resamples to targetSampleRate mono PCM16.
         */
        fun decodeAudioToMonoPcm(filePath: String, targetSampleRate: Int = 44100): ShortArray {
            val file = File(filePath)
            if (!file.exists()) return ShortArray(0)

            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(filePath)
                var audioTrackIndex = -1
                var format: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val f = extractor.getTrackFormat(i)
                    val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("audio/")) {
                        audioTrackIndex = i
                        format = f
                        break
                    }
                }
                if (audioTrackIndex < 0 || format == null) return ShortArray(0)
                extractor.selectTrack(audioTrackIndex)

                val mime = format.getString(MediaFormat.KEY_MIME)!!
                val srcRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                val srcChannels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

                val codec = MediaCodec.createDecoderByType(mime)
                codec.configure(format, null, null, 0)
                codec.start()

                val bufferInfo = MediaCodec.BufferInfo()
                val rawMono = ArrayList<Short>(srcRate * 4)
                var inputDone = false
                var outputDone = false

                while (!outputDone) {
                    if (!inputDone) {
                        val inIdx = codec.dequeueInputBuffer(5000)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)!!
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 5000)
                    if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val frameShorts = ShortArray(shortBuf.remaining())
                            shortBuf.get(frameShorts)
                            var i = 0
                            while (i + srcChannels - 1 < frameShorts.size) {
                                var sum = 0
                                for (c in 0 until srcChannels) {
                                    sum += frameShorts[i + c]
                                }
                                rawMono.add((sum / srcChannels).toShort())
                                i += srcChannels
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
                codec.stop()
                codec.release()

                if (rawMono.isEmpty()) return ShortArray(0)
                if (srcRate == targetSampleRate) {
                    return rawMono.toShortArray()
                }
                // Linear resample to targetSampleRate
                val outLen = ((rawMono.size.toLong() * targetSampleRate) / srcRate).toInt().coerceAtLeast(1)
                val out = ShortArray(outLen)
                val ratio = srcRate.toDouble() / targetSampleRate.toDouble()
                for (i in 0 until outLen) {
                    val srcPos = i * ratio
                    val idx0 = srcPos.toInt().coerceIn(0, rawMono.size - 1)
                    val idx1 = (idx0 + 1).coerceIn(0, rawMono.size - 1)
                    val frac = srcPos - idx0
                    val v = rawMono[idx0] * (1.0 - frac) + rawMono[idx1] * frac
                    out[i] = v.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                return out
            } catch (_: Exception) {
                return ShortArray(0)
            } finally {
                extractor.release()
            }
        }
    }
}
