package com.example.engine

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import com.example.model.ActivityKeyframe
import com.example.model.CharacterEmotion
import com.example.model.CharacterPose
import com.example.model.ChromaHandPose
import com.example.model.MouthViseme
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
    val statusMessage: String
)

object VoiceToAnimationEngine {

    suspend fun generateAnimationForAudio(
        audioFilePath: String,
        trackStartTimeSec: Float,
        baseX: Float,
        baseY: Float,
        baseScale: Float,
        baseRotationDeg: Float,
        baseFlipped: Boolean,
        languageTag: String,
        expressiveMotion: Boolean = true,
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
            expressiveMotion = expressiveMotion,
            languageTag = languageTag,
            variationSeed = variationSeed
        )

        val dominantEmotion = dspKeyframes
            .filter { it.emotion != CharacterEmotion.NORMAL }
            .groupingBy { it.emotion }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key ?: CharacterEmotion.NORMAL

        VoiceAnimationResult(
            keyframes = dspKeyframes,
            detectedEmotion = dominantEmotion,
            statusMessage = "Offline Lip-Sync ready: ${dspKeyframes.size} mouth, eye & gesture keyframes"
        )
    }

    /**
     * 100% Offline deterministic acoustic DSP analyzer (runs on JVM & Android without network or AI).
     * Extracts frame RMS loudness, Zero-Crossing Rate (ZCR), low-vs-high band energy ratio,
     * and syllable emphasis bursts to drive 7-state MouthViseme lip sync, natural blinks,
     * directional eye gaze, eyebrows, head nods, and hand poses.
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
        expressiveMotion: Boolean = true,
        languageTag: String = "hi-IN",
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

        val frameMs = 80L
        val windowSamples = ((sampleRate * frameMs) / 1000L).toInt().coerceAtLeast(256)
        val totalFrames = max(1, samples.size / windowSamples)

        val rmsList = FloatArray(totalFrames)
        val zcrList = FloatArray(totalFrames)
        val bassRatioList = FloatArray(totalFrames)
        var maxRms = 0.001f

        // Simple 1st-order low-pass filter (~550Hz cutoff) to separate vowel formant warmth vs fricative crispness
        val alphaLp = (2.0 * PI * 550.0 / sampleRate.toDouble()).coerceIn(0.02, 0.45)

        for (f in 0 until totalFrames) {
            val start = f * windowSamples
            val end = min(samples.size, start + windowSamples)
            var sumSq = 0.0
            var lowSq = 0.0
            var lp = 0.0
            var crossings = 0
            var prevSign = samples[start] >= 0
            for (i in start until end) {
                val norm = samples[i] / 32768.0
                sumSq += norm * norm
                lp += alphaLp * (norm - lp)
                lowSq += lp * lp
                val sign = samples[i] >= 0
                if (sign != prevSign) {
                    crossings++
                    prevSign = sign
                }
            }
            val len = (end - start).coerceAtLeast(1)
            val rms = sqrt(sumSq / len).toFloat()
            val zcr = crossings.toFloat() / len.toFloat()
            val bassRatio = if (sumSq > 1e-8) (lowSq / sumSq).toFloat().coerceIn(0f, 1f) else 0.5f
            rmsList[f] = rms
            zcrList[f] = zcr
            bassRatioList[f] = bassRatio
            if (rms > maxRms) maxRms = rms
        }

        val normScale = if (maxRms > 0.02f) 1f / maxRms else 1f
        val silenceFloor = 0.075f
        val keyframes = ArrayList<ActivityKeyframe>(totalFrames + 1)

        var lastBlinkTime = -10f
        var blinkCooldownUntil = -1f
        var prevEnergy = 0f
        var silenceAccumSec = 0f
        var speechBurstAccum = 0f
        val frameDt = windowSamples.toFloat() / sampleRate.toFloat()
        val seedPhase = variationSeed * 1.37f
        val langTempoMul = if (languageTag.startsWith("hi", true)) 1.08f else 0.96f

        for (f in 0 until totalFrames) {
            val localSec = f * frameDt
            val absSec = trackStartTimeSec + localSec
            val energy = (rmsList[f] * normScale).coerceIn(0f, 1f)
            val zcr = zcrList[f]
            val bassRatio = bassRatioList[f]
            val deltaEnergy = energy - prevEnergy
            prevEnergy = energy

            if (energy < silenceFloor) {
                silenceAccumSec += frameDt
                speechBurstAccum = (speechBurstAccum - frameDt * 2f).coerceAtLeast(0f)
            } else {
                silenceAccumSec = 0f
                speechBurstAccum += frameDt
            }
            val isSpeaking = energy >= silenceFloor

            // 7-state offline phoneme/viseme classification from RMS + ZCR + low-band energy ratio
            val viseme = when {
                !isSpeaking -> MouthViseme.CLOSED
                zcr > 0.23f && energy < 0.58f -> MouthViseme.FV_TEETH
                zcr > 0.155f && bassRatio < 0.52f && energy >= 0.34f -> MouthViseme.E_SMILE
                energy > 0.64f && bassRatio < 0.72f -> MouthViseme.WIDE_OPEN
                bassRatio >= 0.64f && zcr < 0.10f && energy > 0.26f -> MouthViseme.O_ROUND
                energy > 0.20f -> MouthViseme.SMALL_OPEN
                else -> MouthViseme.CLOSED
            }

            // Natural blink schedule (~2.7s periodic + phrase-ending pause blinks)
            val interval = 2.65f + 0.55f * abs(sin(localSec * 0.42f + seedPhase))
            val emphasisEndBlink = deltaEnergy < -0.21f && localSec > blinkCooldownUntil
            val eyeBlink = if ((localSec - lastBlinkTime >= interval) || emphasisEndBlink) {
                lastBlinkTime = localSec
                blinkCooldownUntil = localSec + 1.05f
                1.0f
            } else {
                0f
            }

            // Smooth conversational eye gaze, eyebrow arcs, head tilt, and gestures (100% offline)
            val motionFactor = if (expressiveMotion) 1.0f else 0.35f
            val eyeGazeX = ((sin(localSec * 1.15f * langTempoMul + seedPhase) * 0.36f +
                cos(localSec * 0.48f + seedPhase * 0.5f) * 0.18f) * motionFactor).coerceIn(-0.78f, 0.78f)
            val eyeGazeY = ((cos(localSec * 0.88f + seedPhase * 0.6f) * 0.20f) * motionFactor).coerceIn(-0.48f, 0.48f)

            val emphasisBurst = max(0f, deltaEnergy) > 0.15f || energy > 0.66f
            val eyebrowRaise = when {
                !expressiveMotion -> if (isSpeaking) 0.08f else 0f
                emphasisBurst -> (0.28f + energy * 0.48f).coerceIn(0f, 0.88f)
                isSpeaking -> (0.10f + energy * 0.22f).coerceIn(0f, 0.48f)
                else -> 0f
            }
            val eyebrowTilt = when {
                !expressiveMotion -> 0f
                energy > 0.80f && zcr < 0.12f -> -5.5f
                emphasisBurst -> 5.5f
                else -> sin(localSec * 1.9f + seedPhase) * 3.0f
            }
            val headTilt = when {
                !expressiveMotion -> 0f
                isSpeaking -> (sin(localSec * 3.6f * langTempoMul + seedPhase) * (2.4f + energy * 5.4f)).coerceIn(-10f, 10f)
                else -> sin(localSec * 1.35f + seedPhase) * 1.2f
            }

            val pose = when {
                silenceAccumSec > 0.46f -> CharacterPose.STANDING
                expressiveMotion && energy > 0.86f && bassRatio > 0.75f && speechBurstAccum > 0.5f -> CharacterPose.ANGRY_POSE
                isSpeaking -> CharacterPose.TALK
                else -> CharacterPose.TALK
            }

            val handCycle = ((localSec * 1.05f + variationSeed * 0.8f).toInt()) % 4
            val handPose = when {
                silenceAccumSec > 0.46f || !expressiveMotion -> ChromaHandPose.NEUTRAL
                energy > 0.68f -> when (handCycle) {
                    0 -> ChromaHandPose.RAISED
                    1 -> ChromaHandPose.POINT
                    else -> ChromaHandPose.OPEN_PALM
                }
                energy > 0.32f -> if (handCycle == 2) ChromaHandPose.POINT else ChromaHandPose.OPEN_PALM
                else -> ChromaHandPose.NEUTRAL
            }

            val emotion = when {
                energy > 0.82f && zcr > 0.19f -> CharacterEmotion.SURPRISED
                energy > 0.84f && bassRatio > 0.76f -> CharacterEmotion.ANGRY
                energy > 0.52f -> CharacterEmotion.HAPPY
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
        val maxSamples = sampleRate * 120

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
