package com.example.engine

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.model.VoiceChangerPreset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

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

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var audioRecord: AudioRecord? = null
    private var recordingJob: Job? = null
    private var currentRecordFile: File? = null

    private val _isRecordingMic = MutableStateFlow(false)
    val isRecordingMic: StateFlow<Boolean> = _isRecordingMic.asStateFlow()

    private val _micRecordSec = MutableStateFlow(0f)
    val micRecordSec: StateFlow<Float> = _micRecordSec.asStateFlow()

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
                    _ttsStatus.value = "Offline TTS Ready (English)"
                } else {
                    _ttsStatus.value = "Offline Speech Ready (hi-IN / en-IN)"
                }
                ttsReady = true
                initDeferred.complete(true)
            } else {
                _ttsStatus.value = "Device TTS unavailable"
                initDeferred.complete(false)
            }
        }
    }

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

    fun speakLivePreview(script: String, speechRate: Float, pitch: Float, preferHindi: Boolean = true) {
        val engine = tts ?: return
        if (!ttsReady) return
        if (preferHindi && _hindiAvailable.value) {
            engine.language = Locale("hi", "IN")
        } else {
            engine.language = Locale("en", "IN")
        }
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
        seekSec: Float,
        voiceTrimStartSec: Float = 0f,
        voiceSpeed: Float = 1.0f,
        bgmTrimStartSec: Float = 0f,
        bgmSpeed: Float = 1.0f
    ) {
        stopTimelineAudioPlayback()
        val voiceSeekMs = ((seekSec + voiceTrimStartSec) * 1000f).toInt().coerceAtLeast(0)
        val bgmSeekMs = ((seekSec + bgmTrimStartSec) * 1000f).toInt().coerceAtLeast(0)

        if (!voicePath.isNullOrBlank() && File(voicePath).exists()) {
            runCatching {
                voicePlayer = MediaPlayer().apply {
                    setDataSource(voicePath)
                    prepare()
                    if (voiceSeekMs < duration) seekTo(voiceSeekMs)
                    val spd = voiceSpeed.coerceIn(0.5f, 2.0f)
                    if (abs(spd - 1.0f) > 0.01f) {
                        runCatching { playbackParams = playbackParams.setSpeed(spd) }
                    }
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
                    if (duration > 0) seekTo(bgmSeekMs % duration)
                    val spd = bgmSpeed.coerceIn(0.5f, 2.0f)
                    if (abs(spd - 1.0f) > 0.01f) {
                        runCatching { playbackParams = playbackParams.setSpeed(spd) }
                    }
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

    @SuppressLint("MissingPermission")
    fun startMicRecording(onLiveAmplitude: (Float) -> Unit): Result<Unit> = runCatching {
        if (_isRecordingMic.value) return@runCatching
        val sampleRate = 44100
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            throw IllegalStateException("Microphone hardware failed to initialize")
        }

        val outFile = File(ttsOutDir, "mic_rec_${UUID.randomUUID().toString().take(8)}.wav")
        currentRecordFile = outFile
        audioRecord = recorder
        _isRecordingMic.value = true
        _micRecordSec.value = 0f

        recorder.startRecording()
        recordingJob = engineScope.launch {
            val pcmStream = ByteArrayOutputStream()
            val buf = ShortArray(1470)
            var totalSamples = 0L
            try {
                while (isActive && _isRecordingMic.value) {
                    val read = recorder.read(buf, 0, buf.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        val bb = ByteBuffer.allocate(read * 2).order(ByteOrder.LITTLE_ENDIAN)
                        for (i in 0 until read) {
                            val s = buf[i]
                            bb.putShort(s)
                            val n = s / 32768.0
                            sumSq += n * n
                        }
                        pcmStream.write(bb.array())
                        totalSamples += read
                        _micRecordSec.value = totalSamples / sampleRate.toFloat()
                        val rms = sqrt(sumSq / read).toFloat()
                        onLiveAmplitude((rms * 5.0f).coerceIn(0f, 1f))
                    }
                }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                audioRecord = null
                onLiveAmplitude(0f)
                val allPcm = pcmStream.toByteArray()
                if (allPcm.isNotEmpty()) {
                    writeWavFromPcmBytes(outFile, allPcm, sampleRate, 1)
                }
            }
        }
    }

    suspend fun stopMicRecording(): File? {
        if (!_isRecordingMic.value) return null
        _isRecordingMic.value = false
        recordingJob?.join()
        recordingJob = null
        val file = currentRecordFile
        return if (file != null && file.exists() && file.length() > 44) file else null
    }

    suspend fun applyVoiceChangerToFile(
        rawPath: String,
        preset: VoiceChangerPreset
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(rawPath)
            if (!src.exists()) throw IllegalStateException("Source voice file missing")
            if (preset == VoiceChangerPreset.NORMAL) {
                return@runCatching src
            }
            val sampleRate = 44100
            val pcm = decodeAudioToMonoPcm(rawPath, targetSampleRate = sampleRate)
            if (pcm.isEmpty()) throw IllegalStateException("Audio could not be decoded")

            val processed = processVoiceDsp(pcm, sampleRate, preset)
            val outFile = File(ttsOutDir, "vc_${preset.name.lowercase()}_${UUID.randomUUID().toString().take(8)}.wav")
            val bb = ByteBuffer.allocate(processed.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (s in processed) bb.putShort(s)
            writeWavFromPcmBytes(outFile, bb.array(), sampleRate, 1)
            outFile
        }
    }

    fun release() {
        _isRecordingMic.value = false
        recordingJob?.cancel()
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        stopTimelineAudioPlayback()
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    private fun writeWavFromPcmBytes(output: File, pcmBytes: ByteArray, sampleRate: Int, channels: Int) {
        val byteRate = sampleRate * channels * 2
        val header = ByteArrayOutputStream(44).apply {
            write("RIFF".toByteArray())
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(36 + pcmBytes.size).array())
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
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(pcmBytes.size).array())
        }.toByteArray()

        FileOutputStream(output).use { out ->
            out.write(header)
            out.write(pcmBytes)
        }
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
        fun computeAutoDuckingMultiplier(
            timeSec: Float,
            voiceRanges: List<Pair<Float, Float>>,
            duckLevel: Float = 0.30f,
            rampSec: Float = 0.16f
        ): Float {
            if (voiceRanges.isEmpty()) return 1.0f
            var minGain = 1.0f
            for ((s, e) in voiceRanges) {
                if (e <= s) continue
                if (timeSec >= s - rampSec && timeSec <= e + rampSec) {
                    val gain = when {
                        timeSec < s -> {
                            val t = ((timeSec - (s - rampSec)) / rampSec).coerceIn(0f, 1f)
                            1f - (1f - duckLevel) * t
                        }
                        timeSec > e -> {
                            val t = ((timeSec - e) / rampSec).coerceIn(0f, 1f)
                            duckLevel + (1f - duckLevel) * t
                        }
                        else -> duckLevel
                    }
                    if (gain < minGain) minGain = gain
                }
            }
            return minGain
        }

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

        fun processVoiceDsp(
            input: ShortArray,
            sampleRate: Int,
            preset: VoiceChangerPreset
        ): ShortArray {
            if (input.isEmpty() || preset == VoiceChangerPreset.NORMAL) return input
            val len = input.size
            val pitchRatio = preset.pitchFactor

            val shifted = if (abs(pitchRatio - 1.0f) > 0.01f) {
                pitchShiftPreserveDuration(input, pitchRatio)
            } else {
                FloatArray(len) { input[it] / 32768f }
            }

            when (preset) {
                VoiceChangerPreset.MALE -> {
                    // Warm chest resonance + balanced low-mid punch
                    var lp = 0f
                    for (i in shifted.indices) {
                        val s = shifted[i]
                        lp = lp * 0.25f + s * 0.75f
                        shifted[i] = ((s * 0.65f + lp * 0.45f) * 1.12f)
                    }
                }
                VoiceChangerPreset.ELDERLY -> {
                    var lp = 0f
                    for (i in shifted.indices) {
                        val t = i / sampleRate.toFloat()
                        val tremor = 0.82f + 0.18f * sin(2.0 * PI * 5.8 * t).toFloat()
                        lp = lp * 0.35f + shifted[i] * 0.65f
                        shifted[i] = lp * tremor * 1.15f
                    }
                }
                VoiceChangerPreset.DEMON -> {
                    val sub = pitchShiftPreserveDuration(input, 0.50f)
                    for (i in shifted.indices) {
                        val mixed = shifted[i] * 0.72f + sub[i] * 0.48f
                        shifted[i] = tanh((mixed * 1.65).toDouble()).toFloat()
                    }
                }
                VoiceChangerPreset.ROBOT -> {
                    val delaySamples = (sampleRate * 0.014f).toInt().coerceAtLeast(16)
                    for (i in shifted.indices) {
                        val t = i / sampleRate.toFloat()
                        val ring = sin(2.0 * PI * 52.0 * t).toFloat()
                        val dry = shifted[i]
                        val comb = if (i >= delaySamples) shifted[i - delaySamples] * 0.42f else 0f
                        val quantized = ((dry * 14f).toInt() / 14f)
                        shifted[i] = ((quantized * (0.58f + 0.42f * ring)) + comb) * 0.95f
                    }
                }
                VoiceChangerPreset.FEMALE, VoiceChangerPreset.CHILD, VoiceChangerPreset.CARTOON -> {
                    var prev = 0f
                    for (i in shifted.indices) {
                        val cur = shifted[i]
                        val hp = cur - prev
                        prev = cur
                        shifted[i] = (cur + hp * 0.14f) * 1.08f
                    }
                }
                VoiceChangerPreset.NORMAL -> Unit
            }

            return ShortArray(len) { i ->
                (shifted[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
            }
        }

        private fun pitchShiftPreserveDuration(input: ShortArray, pitchFactor: Float): FloatArray {
            val len = input.size
            val out = FloatArray(len)
            val norm = FloatArray(len)
            val grainSize = 1024
            val hop = 256
            var pos = 0
            while (pos < len) {
                for (i in 0 until grainSize) {
                    val outIdx = pos + i
                    if (outIdx >= len) break
                    val win = 0.5f * (1f - cos(2.0 * PI * i / (grainSize - 1)).toFloat())
                    val srcPos = pos + (i - grainSize / 2f) * pitchFactor + grainSize / 2f
                    val idx0 = srcPos.toInt().coerceIn(0, len - 1)
                    val idx1 = (idx0 + 1).coerceIn(0, len - 1)
                    val frac = (srcPos - idx0).coerceIn(0f, 1f)
                    val sample = (input[idx0] * (1f - frac) + input[idx1] * frac) / 32768f
                    out[outIdx] += sample * win
                    norm[outIdx] += win
                }
                pos += hop
            }
            for (i in 0 until len) {
                if (norm[i] > 0.001f) out[i] /= norm[i]
            }
            return out
        }

        fun computeWaveformPeaks(envelope: FloatArray, targetBars: Int = 64): List<Float> {
            if (envelope.isEmpty()) return emptyList()
            val bars = targetBars.coerceIn(8, 120)
            val result = ArrayList<Float>(bars)
            val step = envelope.size.toFloat() / bars
            for (b in 0 until bars) {
                val start = (b * step).toInt().coerceIn(0, envelope.lastIndex)
                val end = (((b + 1) * step).toInt()).coerceIn(start + 1, envelope.size)
                var peak = 0f
                for (i in start until end) {
                    if (envelope[i] > peak) peak = envelope[i]
                }
                result.add(peak.coerceIn(0.08f, 1f))
            }
            return result
        }

        fun buildAutoCaptionSegments(
            text: String,
            totalDurationSec: Float,
            envelope: FloatArray,
            fps: Int = 30
        ): List<Triple<Float, Float, String>> {
            val clean = text.trim()
            if (clean.isEmpty()) return emptyList()
            val words = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (words.isEmpty()) return emptyList()

            val phrases = mutableListOf<String>()
            val buf = StringBuilder()
            for (w in words) {
                val candidate = if (buf.isEmpty()) w else "$buf $w"
                if (candidate.length > 34 || buf.split(" ").size >= 5) {
                    phrases.add(buf.toString())
                    buf.clear()
                    buf.append(w)
                } else {
                    if (buf.isNotEmpty()) buf.append(' ')
                    buf.append(w)
                }
                if (w.endsWith("।") || w.endsWith(".") || w.endsWith("!") || w.endsWith("?")) {
                    if (buf.isNotEmpty()) {
                        phrases.add(buf.toString())
                        buf.clear()
                    }
                }
            }
            if (buf.isNotEmpty()) phrases.add(buf.toString())

            var speechStart = 0f
            var speechEnd = totalDurationSec.coerceAtLeast(1f)
            if (envelope.isNotEmpty()) {
                val firstActive = envelope.indexOfFirst { it > 0.08f }
                val lastActive = envelope.indexOfLast { it > 0.08f }
                if (firstActive >= 0 && lastActive > firstActive) {
                    speechStart = (firstActive / fps.toFloat()).coerceAtLeast(0f)
                    speechEnd = ((lastActive + 6) / fps.toFloat()).coerceAtLeast(speechStart + 1f)
                }
            }

            val totalChars = phrases.sumOf { it.length }.coerceAtLeast(1)
            val span = (speechEnd - speechStart).coerceAtLeast(phrases.size * 0.8f)
            var cursor = speechStart
            return phrases.mapIndexed { idx, phrase ->
                val weight = phrase.length.toFloat() / totalChars
                val segDur = (span * weight).coerceAtLeast(0.9f)
                val start = cursor
                val end = if (idx == phrases.lastIndex) (cursor + segDur).coerceAtLeast(speechEnd) else cursor + segDur
                cursor = end
                Triple(start, end, phrase)
            }
        }
    }
}
