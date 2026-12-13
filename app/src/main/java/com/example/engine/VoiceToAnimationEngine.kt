package com.example.engine

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import com.example.model.ActivityKeyframe
import com.example.model.CharacterEmotion
import com.example.model.CharacterPose
import com.example.model.ChromaHandPose
import com.example.model.MouthViseme
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class VoiceAnimationResult(
    val keyframes: List<ActivityKeyframe>,
    val detectedEmotion: CharacterEmotion,
    val usedAiChoreography: Boolean,
    val aiStatusMessage: String
)

data class AiChoreographyBeat(
    val startSec: Float,
    val endSec: Float,
    val emotion: CharacterEmotion,
    val eyebrowRaise: Float,
    val eyebrowTiltDeg: Float,
    val headTiltDeg: Float,
    val eyeGazeX: Float,
    val eyeGazeY: Float,
    val pose: CharacterPose,
    val handPose: ChromaHandPose
)

@JsonClass(generateAdapter = true)
data class AiBeatJsonDto(
    val startSec: Float = 0f,
    val endSec: Float = 1f,
    val emotion: String = "NORMAL",
    val eyebrowRaise: Float = 0.1f,
    val eyebrowTiltDeg: Float = 0f,
    val headTiltDeg: Float = 0f,
    val eyeGazeX: Float = 0f,
    val eyeGazeY: Float = 0f,
    val pose: String = "TALK",
    val handPose: String = "OPEN_PALM"
)

@JsonClass(generateAdapter = true)
data class AiChoreographyJsonDto(
    val overallEmotion: String = "NORMAL",
    val detectedLanguage: String = "",
    val summaryLine: String = "",
    val beats: List<AiBeatJsonDto> = emptyList()
)

object VoiceToAnimationEngine {
    private val moshi by lazy { Moshi.Builder().build() }
    private val choreographyAdapter by lazy { moshi.adapter(AiChoreographyJsonDto::class.java) }

    private val choreographySchema by lazy {
        Schema.obj(
            mapOf(
                "overallEmotion" to Schema.string("One of NORMAL, HAPPY, ANGRY, SAD, SURPRISED"),
                "detectedLanguage" to Schema.string("hi-IN, en-IN, or bilingual"),
                "summaryLine" to Schema.string("Short 1-sentence summary of the spoken tone"),
                "beats" to Schema.array(
                    Schema.obj(
                        mapOf(
                            "startSec" to Schema.float("Beat start time in seconds"),
                            "endSec" to Schema.float("Beat end time in seconds"),
                            "emotion" to Schema.string("NORMAL, HAPPY, ANGRY, SAD, or SURPRISED"),
                            "eyebrowRaise" to Schema.float("-0.3 to 0.9"),
                            "eyebrowTiltDeg" to Schema.float("-20.0 to 20.0"),
                            "headTiltDeg" to Schema.float("-12.0 to 12.0"),
                            "eyeGazeX" to Schema.float("-0.8 to 0.8"),
                            "eyeGazeY" to Schema.float("-0.5 to 0.5"),
                            "pose" to Schema.string("STANDING, TALK, ANGRY_POSE, or DANCE"),
                            "handPose" to Schema.string("NEUTRAL, POINT, OPEN_PALM, or RAISED")
                        )
                    )
                )
            )
        )
    }

    suspend fun generateAnimationForAudio(
        audioFilePath: String,
        trackStartTimeSec: Float,
        baseX: Float,
        baseY: Float,
        baseScale: Float,
        baseRotationDeg: Float,
        baseFlipped: Boolean,
        languageTag: String,
        useAiEnhancement: Boolean,
        transcriptHint: String = "",
        variationSeed: Int = 0
    ): VoiceAnimationResult = withContext(Dispatchers.Default) {
        val pcmData = readAudioAsMonoPcm(audioFilePath)
        val dspKeyframes = analyzePcmSamplesForAnimation(
            samples = pcmData.first,
            sampleRate = pcmData.second,
            trackStartTimeSec = trackStartTimeSec,
            baseX = baseX,
            baseY = baseY,
            baseScale = baseScale,
            baseRotationDeg = baseRotationDeg,
            baseFlipped = baseFlipped,
            variationSeed = variationSeed
        )

        if (!useAiEnhancement || dspKeyframes.isEmpty()) {
            return@withContext VoiceAnimationResult(
                keyframes = dspKeyframes,
                detectedEmotion = dspKeyframes.firstOrNull { it.emotion != CharacterEmotion.NORMAL }?.emotion
                    ?: CharacterEmotion.NORMAL,
                usedAiChoreography = false,
                aiStatusMessage = "Generated ${dspKeyframes.size} lip-sync, eye & gesture keyframes"
            )
        }

        val durationSec = ((dspKeyframes.lastOrNull()?.timeSec ?: trackStartTimeSec) - trackStartTimeSec).coerceAtLeast(0.5f)
        val aiOutcome = runCatching {
            requestFirebaseAiChoreography(
                audioFilePath = audioFilePath,
                durationSec = durationSec,
                languageTag = languageTag,
                transcriptHint = transcriptHint,
                variationSeed = variationSeed
            )
        }

        return@withContext aiOutcome.fold(
            onSuccess = { (overallEmotion, beats) ->
                val merged = mergeAiBeatsWithDsp(
                    dspKeyframes = dspKeyframes,
                    trackStartTimeSec = trackStartTimeSec,
                    overallEmotion = overallEmotion,
                    beats = beats
                )
                VoiceAnimationResult(
                    keyframes = merged,
                    detectedEmotion = overallEmotion,
                    usedAiChoreography = true,
                    aiStatusMessage = "AI + Voice Sync generated ${merged.size} expressive keyframes"
                )
            },
            onFailure = { err ->
                VoiceAnimationResult(
                    keyframes = dspKeyframes,
                    detectedEmotion = CharacterEmotion.NORMAL,
                    usedAiChoreography = false,
                    aiStatusMessage = "Voice Sync ready (${dspKeyframes.size} frames). AI fallback skipped: ${err.localizedMessage?.take(48) ?: "offline"}"
                )
            }
        )
    }

    /**
     * Pure deterministic multi-band acoustic DSP analyzer (safe on JVM unit tests without Android runtime!).
     * Extracts frame RMS loudness, Zero-Crossing Rate (ZCR), and speech onsets to drive
     * 7-state MouthViseme lip sync, natural blinks, directional eye gaze, eyebrows, head nods, and hand poses.
     */
    fun analyzePcmSamplesForAnimation(
        samples: ShortArray,
        sampleRate: Int,
        trackStartTimeSec: Float,
        baseX: Float,
        baseY: Float,
        baseScale: Float,
        baseRotationDeg: Float,
        baseFlipped: Boolean,
        variationSeed: Int = 0
    ): List<ActivityKeyframe> {
        if (samples.isEmpty() || sampleRate <= 0) {
            return listOf(
                ActivityKeyframe(
                    timeSec = trackStartTimeSec,
                    x = baseX,
                    y = baseY,
                    scale = baseScale,
                    rotationDeg = baseRotationDeg,
                    flippedHorizontal = baseFlipped,
                    pose = CharacterPose.TALK,
                    emotion = CharacterEmotion.NORMAL,
                    handPose = ChromaHandPose.OPEN_PALM,
                    isSpeaking = true,
                    viseme = MouthViseme.SMALL_OPEN,
                    speakEnergy = 0.45f
                )
            )
        }

        val frameMs = 85L
        val windowSamples = ((sampleRate * frameMs) / 1000L).toInt().coerceAtLeast(256)
        val totalFrames = max(1, samples.size / windowSamples)

        val rmsList = FloatArray(totalFrames)
        val zcrList = FloatArray(totalFrames)
        var maxRms = 0.001f

        for (f in 0 until totalFrames) {
            val start = f * windowSamples
            val end = min(samples.size, start + windowSamples)
            var sumSq = 0.0
            var crossings = 0
            var prevSign = samples[start] >= 0
            for (i in start until end) {
                val norm = samples[i] / 32768.0
                sumSq += norm * norm
                val sign = samples[i] >= 0
                if (sign != prevSign) {
                    crossings++
                    prevSign = sign
                }
            }
            val len = (end - start).coerceAtLeast(1)
            val rms = sqrt(sumSq / len).toFloat()
            val zcr = crossings.toFloat() / len.toFloat()
            rmsList[f] = rms
            zcrList[f] = zcr
            if (rms > maxRms) maxRms = rms
        }

        val normScale = if (maxRms > 0.02f) 1f / maxRms else 1f
        val silenceFloor = 0.075f
        val keyframes = ArrayList<ActivityKeyframe>(totalFrames + 1)

        var lastBlinkTime = -10f
        var blinkCooldownUntil = -1f
        var prevEnergy = 0f
        var silenceAccumSec = 0f
        val frameDt = windowSamples.toFloat() / sampleRate.toFloat()
        val seedPhase = variationSeed * 1.17f

        for (f in 0 until totalFrames) {
            val localSec = f * frameDt
            val absSec = trackStartTimeSec + localSec
            val energy = (rmsList[f] * normScale).coerceIn(0f, 1f)
            val zcr = zcrList[f]
            val deltaEnergy = energy - prevEnergy
            prevEnergy = energy

            if (energy < silenceFloor) silenceAccumSec += frameDt else silenceAccumSec = 0f
            val isSpeaking = energy >= silenceFloor

            val viseme = when {
                !isSpeaking -> MouthViseme.CLOSED
                zcr > 0.24f && energy < 0.55f -> MouthViseme.FV_TEETH
                zcr > 0.16f && energy >= 0.36f -> MouthViseme.E_SMILE
                energy > 0.66f -> MouthViseme.WIDE_OPEN
                zcr < 0.085f && energy > 0.30f -> MouthViseme.O_ROUND
                energy > 0.22f -> MouthViseme.SMALL_OPEN
                else -> MouthViseme.CLOSED
            }

            // Natural blink schedule (~2.9s + emphasis pause blinks)
            val interval = 2.75f + 0.55f * abs(sin(localSec * 0.4f + seedPhase))
            val emphasisEndBlink = deltaEnergy < -0.22f && localSec > blinkCooldownUntil
            val eyeBlink = if ((localSec - lastBlinkTime >= interval) || emphasisEndBlink) {
                lastBlinkTime = localSec
                blinkCooldownUntil = localSec + 1.1f
                1.0f
            } else {
                0f
            }

            // Smooth conversational eye gaze & eyebrow/head animation
            val eyeGazeX = (sin(localSec * 1.15f + seedPhase) * 0.34f + cos(localSec * 0.45f) * 0.16f).coerceIn(-0.75f, 0.75f)
            val eyeGazeY = (cos(localSec * 0.90f + seedPhase * 0.5f) * 0.18f).coerceIn(-0.45f, 0.45f)
            val emphasisBurst = max(0f, deltaEnergy) > 0.16f || energy > 0.68f
            val eyebrowRaise = when {
                emphasisBurst -> (0.28f + energy * 0.48f).coerceIn(0f, 0.85f)
                isSpeaking -> (0.08f + energy * 0.20f).coerceIn(0f, 0.45f)
                else -> 0f
            }
            val eyebrowTilt = when {
                energy > 0.78f -> -4.5f
                emphasisBurst -> 5.0f
                else -> sin(localSec * 1.8f + seedPhase) * 2.5f
            }
            val headTilt = if (isSpeaking) {
                (sin(localSec * 3.8f + seedPhase) * (2.5f + energy * 5.0f)).coerceIn(-9f, 9f)
            } else {
                sin(localSec * 1.4f + seedPhase) * 1.2f
            }

            val pose = when {
                silenceAccumSec > 0.48f -> CharacterPose.STANDING
                isSpeaking -> CharacterPose.TALK
                else -> CharacterPose.TALK
            }

            val handCycle = ((localSec * 0.9f + variationSeed * 0.7f).toInt()) % 4
            val handPose = when {
                silenceAccumSec > 0.48f -> ChromaHandPose.NEUTRAL
                energy > 0.70f -> if (handCycle % 2 == 0) ChromaHandPose.RAISED else ChromaHandPose.POINT
                energy > 0.35f -> ChromaHandPose.OPEN_PALM
                else -> ChromaHandPose.NEUTRAL
            }

            val emotion = when {
                energy > 0.82f && zcr > 0.20f -> CharacterEmotion.SURPRISED
                energy > 0.55f -> CharacterEmotion.HAPPY
                else -> CharacterEmotion.NORMAL
            }

            keyframes.add(
                ActivityKeyframe(
                    timeSec = absSec,
                    x = baseX,
                    y = baseY,
                    scale = baseScale,
                    rotationDeg = baseRotationDeg,
                    flippedHorizontal = baseFlipped,
                    pose = pose,
                    emotion = emotion,
                    handPose = handPose,
                    isSpeaking = isSpeaking,
                    viseme = viseme,
                    speakEnergy = if (isSpeaking) energy else 0f,
                    eyeBlink = eyeBlink,
                    eyeGazeX = eyeGazeX,
                    eyeGazeY = eyeGazeY,
                    eyebrowRaise = eyebrowRaise,
                    eyebrowTiltDeg = eyebrowTilt,
                    headTiltDeg = headTilt
                )
            )
        }

        // End neutral frame cleanly stops talking at clip end
        val endSec = trackStartTimeSec + (samples.size.toFloat() / sampleRate.toFloat())
        keyframes.add(
            ActivityKeyframe(
                timeSec = endSec,
                x = baseX,
                y = baseY,
                scale = baseScale,
                rotationDeg = baseRotationDeg,
                flippedHorizontal = baseFlipped,
                pose = CharacterPose.STANDING,
                emotion = CharacterEmotion.NORMAL,
                handPose = ChromaHandPose.NEUTRAL,
                isSpeaking = false,
                viseme = MouthViseme.CLOSED,
                speakEnergy = 0f,
                eyeBlink = 0f,
                eyeGazeX = 0f,
                eyeGazeY = 0f,
                eyebrowRaise = 0f,
                eyebrowTiltDeg = 0f,
                headTiltDeg = 0f
            )
        )
        return keyframes
    }

    private fun mergeAiBeatsWithDsp(
        dspKeyframes: List<ActivityKeyframe>,
        trackStartTimeSec: Float,
        overallEmotion: CharacterEmotion,
        beats: List<AiChoreographyBeat>
    ): List<ActivityKeyframe> {
        if (beats.isEmpty()) {
            return dspKeyframes.mapIndexed { idx, kf ->
                if (idx == dspKeyframes.lastIndex) kf
                else kf.copy(emotion = overallEmotion)
            }
        }
        return dspKeyframes.mapIndexed { idx, kf ->
            if (idx == dspKeyframes.lastIndex) return@mapIndexed kf
            val relSec = (kf.timeSec - trackStartTimeSec).coerceAtLeast(0f)
            val beat = beats.firstOrNull { relSec in it.startSec..it.endSec }
            if (beat == null) {
                kf.copy(emotion = overallEmotion)
            } else {
                kf.copy(
                    emotion = beat.emotion,
                    eyebrowRaise = ((kf.eyebrowRaise + beat.eyebrowRaise) * 0.6f).coerceIn(-0.4f, 1.0f),
                    eyebrowTiltDeg = ((kf.eyebrowTiltDeg + beat.eyebrowTiltDeg) * 0.65f).coerceIn(-25f, 25f),
                    headTiltDeg = (kf.headTiltDeg * 0.45f + beat.headTiltDeg * 0.55f).coerceIn(-14f, 14f),
                    eyeGazeX = beat.eyeGazeX.coerceIn(-0.85f, 0.85f),
                    eyeGazeY = beat.eyeGazeY.coerceIn(-0.55f, 0.55f),
                    pose = if (kf.isSpeaking) beat.pose else CharacterPose.STANDING,
                    handPose = if (kf.isSpeaking) beat.handPose else ChromaHandPose.NEUTRAL
                )
            }
        }
    }

    private suspend fun requestFirebaseAiChoreography(
        audioFilePath: String,
        durationSec: Float,
        languageTag: String,
        transcriptHint: String,
        variationSeed: Int
    ): Pair<CharacterEmotion, List<AiChoreographyBeat>> {
        val file = File(audioFilePath)
        val audioBytes = if (file.exists() && file.length() in 1L..(12L * 1024L * 1024L)) {
            file.readBytes()
        } else null
        val mimeType = when {
            audioFilePath.endsWith(".mp3", ignoreCase = true) -> "audio/mpeg"
            audioFilePath.endsWith(".m4a", ignoreCase = true) -> "audio/mp4"
            audioFilePath.endsWith(".ogg", ignoreCase = true) -> "audio/ogg"
            else -> "audio/wav"
        }

        val promptText = buildString {
            appendLine("You are an animation director for a 2D cartoon studio supporting Hindi (Devanagari/Hinglish) and English speech.")
            appendLine("Analyze this speech clip of duration ${String.format("%.1f", durationSec)} seconds (language: $languageTag, variation seed: $variationSeed).")
            if (transcriptHint.isNotBlank()) {
                appendLine("Transcript/context hint: \"$transcriptHint\"")
            }
            appendLine("Produce expressive facial & body animation beats covering 0s to ${String.format("%.1f", durationSec)}s.")
            appendLine("Vary eye gaze subtly, lift eyebrows on questions/emphasis, nod head naturally, and pick fitting hand gestures (NEUTRAL, POINT, OPEN_PALM, RAISED).")
            appendLine("If variation seed > 0, produce a fresh distinct interpretation of gestures & gaze.")
        }

        val primaryModel = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = choreographySchema
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
        val fallbackModel = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = choreographySchema
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )

        val requestContent = content {
            if (audioBytes != null) {
                inlineData(audioBytes, mimeType)
            }
            text(promptText)
        }

        val response = runCatching { primaryModel.generateContent(requestContent) }
            .recoverCatching { fallbackModel.generateContent(requestContent) }
            .getOrThrow()

        val rawJson = response.text?.trim()?.ifBlank { null }
            ?: throw IllegalStateException("Empty AI response")

        return parseAiChoreographyJson(rawJson)
    }

    fun parseAiChoreographyJson(rawJson: String): Pair<CharacterEmotion, List<AiChoreographyBeat>> {
        val dto = choreographyAdapter.fromJson(rawJson) ?: return CharacterEmotion.NORMAL to emptyList()
        val overallEmotion = parseEmotion(dto.overallEmotion)
        val beats = dto.beats.map { obj ->
            val s = obj.startSec
            val e = obj.endSec.coerceAtLeast(s + 0.1f)
            AiChoreographyBeat(
                startSec = s,
                endSec = e,
                emotion = parseEmotion(obj.emotion.ifBlank { overallEmotion.name }),
                eyebrowRaise = obj.eyebrowRaise.coerceIn(-0.4f, 1.0f),
                eyebrowTiltDeg = obj.eyebrowTiltDeg.coerceIn(-25f, 25f),
                headTiltDeg = obj.headTiltDeg.coerceIn(-15f, 15f),
                eyeGazeX = obj.eyeGazeX.coerceIn(-0.9f, 0.9f),
                eyeGazeY = obj.eyeGazeY.coerceIn(-0.6f, 0.6f),
                pose = parsePose(obj.pose),
                handPose = parseHandPose(obj.handPose)
            )
        }
        return overallEmotion to beats
    }

    private fun parseEmotion(raw: String): CharacterEmotion =
        CharacterEmotion.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
            ?: CharacterEmotion.NORMAL

    private fun parsePose(raw: String): CharacterPose = when (raw.trim().uppercase()) {
        "STANDING", "IDLE" -> CharacterPose.STANDING
        "ANGRY", "ANGRY_POSE" -> CharacterPose.ANGRY_POSE
        "DANCE" -> CharacterPose.DANCE
        else -> CharacterPose.TALK
    }

    private fun parseHandPose(raw: String): ChromaHandPose =
        ChromaHandPose.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
            ?: ChromaHandPose.OPEN_PALM

    fun readAudioAsMonoPcm(filePath: String): Pair<ShortArray, Int> {
        val f = File(filePath)
        if (!f.exists() || f.length() < 44L) return ShortArray(0) to 16000

        if (filePath.endsWith(".wav", ignoreCase = true)) {
            return runCatching { readWavMonoPcm(f) }.getOrElse { ShortArray(0) to 16000 }
        }
        return runCatching { decodeCompressedAudioToMonoPcm(filePath) }.getOrElse { ShortArray(0) to 16000 }
    }

    private fun readWavMonoPcm(file: File): Pair<ShortArray, Int> {
        RandomAccessFile(file, "r").use { raf ->
            if (raf.length() < 44L) return ShortArray(0) to 16000
            val hdr = ByteArray(44)
            raf.readFully(hdr)
            val bb = ByteBuffer.wrap(hdr).order(ByteOrder.LITTLE_ENDIAN)
            val channels = bb.getShort(22).toInt().coerceAtLeast(1)
            val sampleRate = bb.getInt(24).coerceIn(8000, 96000)
            val dataSize = (file.length() - 44L).toInt().coerceAtLeast(0)
            val raw = ByteArray(dataSize)
            raf.readFully(raw)
            val totalShorts = dataSize / 2
            val outLen = totalShorts / channels
            val out = ShortArray(outLen)
            val pcmBuf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            for (i in 0 until outLen) {
                var sum = 0
                for (c in 0 until channels) {
                    sum += pcmBuf.get(i * channels + c).toInt()
                }
                out[i] = (sum / channels).toShort()
            }
            return out to sampleRate
        }
    }

    private fun decodeCompressedAudioToMonoPcm(filePath: String): Pair<ShortArray, Int> {
        val extractor = MediaExtractor()
        extractor.setDataSource(filePath)
        var trackIndex = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("audio/")) {
                trackIndex = i
                format = f
                break
            }
        }
        if (trackIndex < 0 || format == null) {
            extractor.release()
            return ShortArray(0) to 16000
        }
        extractor.selectTrack(trackIndex)
        val mime = format.getString(MediaFormat.KEY_MIME)!!
        val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 1
        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(format, null, null, 0)
        codec.start()

        val collected = ArrayList<Short>(sampleRate * 4)
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        val maxSamples = sampleRate * 120 // cap analysis at 120s for safety

        while (!outputDone && collected.size < maxSamples) {
            if (!inputDone) {
                val inIdx = codec.dequeueInputBuffer(5000)
                if (inIdx >= 0) {
                    val buf = codec.getInputBuffer(inIdx)!!
                    val size = extractor.readSampleData(buf, 0)
                    if (size < 0) {
                        codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }

            val outIdx = codec.dequeueOutputBuffer(info, 5000)
            if (outIdx >= 0) {
                val outBuf = codec.getOutputBuffer(outIdx)
                if (outBuf != null && info.size > 0) {
                    outBuf.position(info.offset)
                    outBuf.limit(info.offset + info.size)
                    val sb = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                    val count = sb.remaining() / channels.coerceAtLeast(1)
                    for (i in 0 until count) {
                        var sum = 0
                        for (c in 0 until channels) {
                            sum += sb.get(i * channels + c).toInt()
                        }
                        collected.add((sum / channels.coerceAtLeast(1)).toShort())
                    }
                }
                codec.releaseOutputBuffer(outIdx, false)
                if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    outputDone = true
                }
            }
        }

        codec.stop()
        codec.release()
        extractor.release()
        return collected.toShortArray() to sampleRate
    }
}
