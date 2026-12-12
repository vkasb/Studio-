package com.example

import com.example.data.local.BuiltInCatalog
import com.example.engine.AudioMixerAndTtsEngine
import com.example.engine.ChromaToonsSpriteRig
import com.example.engine.VideoFrameExtractor
import com.example.model.ActivityKeyframe
import com.example.model.AspectRatioMode
import com.example.model.AudioSourceType
import com.example.model.AudioTrackItem
import com.example.model.CharacterCategory
import com.example.model.CharacterPose
import com.example.model.ChromaHandPose
import com.example.model.LayerAnimationType
import com.example.model.ProjectCategory
import com.example.model.SceneKeyframe
import com.example.model.StudioProject
import com.example.model.TextFontFamily
import com.example.model.TextOverlayItem
import com.example.model.TextTrackType
import com.example.model.VectorShapeKind
import com.example.model.VideoLayer
import com.example.model.VoiceChangerPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class ExampleUnitTest {
    @Test
    fun `catalog satisfies 100 plus characters 18 scenes and 200 plus props`() {
        assertTrue(BuiltInCatalog.characterTemplates.size >= 100)
        assertEquals(18, BuiltInCatalog.vectorScenes.size)
        assertTrue(BuiltInCatalog.builtInProps.size >= 200)
        CharacterCategory.entries.forEach { cat ->
            assertTrue(
                "Missing characters for $cat",
                BuiltInCatalog.characterTemplates.any { it.category == cat }
            )
        }
        val uniqueIds = BuiltInCatalog.characterTemplates.map { it.id }.toSet()
        assertEquals(BuiltInCatalog.characterTemplates.size, uniqueIds.size)
    }

    @Test
    fun `chroma toons activity keyframes interpolate motion and switch poses accurately`() {
        val keyframes = listOf(
            ActivityKeyframe(
                timeSec = 0f,
                x = 0.2f,
                y = 0.6f,
                scale = 1.0f,
                flippedHorizontal = false,
                pose = CharacterPose.WALK,
                handPose = ChromaHandPose.NEUTRAL,
                isSpeaking = false
            ),
            ActivityKeyframe(
                timeSec = 2f,
                x = 0.8f,
                y = 0.6f,
                scale = 1.2f,
                flippedHorizontal = true,
                pose = CharacterPose.TALK,
                handPose = ChromaHandPose.SWORD,
                isSpeaking = true
            )
        )

        val atMid = ChromaToonsSpriteRig.evaluateActivity(
            startTimeSec = 0f,
            endTimeSec = 10f,
            startX = 0.2f,
            startY = 0.6f,
            endX = 0.2f,
            endY = 0.6f,
            baseScale = 1f,
            baseFlipped = false,
            basePose = CharacterPose.STANDING,
            baseHandPose = ChromaHandPose.NEUTRAL,
            baseSpeaking = false,
            smoothMotion = false,
            keyframes = keyframes,
            timeSec = 1f
        )
        assertEquals(0.5f, atMid.x, 0.01f)
        assertEquals(1.1f, atMid.scale, 0.01f)
        assertEquals(CharacterPose.WALK, atMid.pose)
        assertFalse(atMid.flipped)
        assertTrue(atMid.isMoving)

        val atTwo = ChromaToonsSpriteRig.evaluateActivity(
            startTimeSec = 0f,
            endTimeSec = 10f,
            startX = 0.2f,
            startY = 0.6f,
            endX = 0.2f,
            endY = 0.6f,
            baseScale = 1f,
            baseFlipped = false,
            basePose = CharacterPose.STANDING,
            baseHandPose = ChromaHandPose.NEUTRAL,
            baseSpeaking = false,
            smoothMotion = false,
            keyframes = keyframes,
            timeSec = 2.5f
        )
        assertEquals(0.8f, atTwo.x, 0.01f)
        assertEquals(CharacterPose.TALK, atTwo.pose)
        assertEquals(ChromaHandPose.SWORD, atTwo.handPose)
        assertTrue(atTwo.flipped)
        assertTrue(atTwo.isSpeaking)
    }

    @Test
    fun `aspect ratios and vector shapes include all required modes`() {
        assertTrue(AspectRatioMode.entries.contains(AspectRatioMode.VERTICAL_9_16))
        assertTrue(AspectRatioMode.entries.contains(AspectRatioMode.HORIZONTAL_16_9))
        assertEquals(5, AspectRatioMode.entries.size)
        assertEquals(5, ProjectCategory.entries.size)
        assertEquals(8, VectorShapeKind.entries.size)
        assertEquals(11, CharacterPose.entries.size)
        assertEquals(6, ChromaHandPose.entries.size)
    }

    @Test
    fun `shape and prop keyframes interpolate position scale rotation and horizontal flip`() {
        val keyframes = listOf(
            ActivityKeyframe(
                timeSec = 0f,
                x = 0.25f,
                y = 0.30f,
                scale = 1.0f,
                rotationDeg = 0f,
                flippedHorizontal = false
            ),
            ActivityKeyframe(
                timeSec = 4f,
                x = 0.75f,
                y = 0.70f,
                scale = 2.0f,
                rotationDeg = 180f,
                flippedHorizontal = true
            )
        )

        val mid = ChromaToonsSpriteRig.evaluateActivity(
            startTimeSec = 0f,
            endTimeSec = 10f,
            startX = 0.25f,
            startY = 0.30f,
            endX = 0.25f,
            endY = 0.30f,
            baseScale = 1.0f,
            baseFlipped = false,
            basePose = CharacterPose.STANDING,
            baseHandPose = ChromaHandPose.NEUTRAL,
            baseSpeaking = false,
            smoothMotion = false,
            keyframes = keyframes,
            timeSec = 2f,
            baseRotationDeg = 0f
        )
        assertEquals(0.50f, mid.x, 0.01f)
        assertEquals(0.50f, mid.y, 0.01f)
        assertEquals(1.50f, mid.scale, 0.01f)
        assertEquals(90f, mid.rotationDeg, 0.5f)
        assertFalse(mid.flipped)

        val end = ChromaToonsSpriteRig.evaluateActivity(
            startTimeSec = 0f,
            endTimeSec = 10f,
            startX = 0.25f,
            startY = 0.30f,
            endX = 0.25f,
            endY = 0.30f,
            baseScale = 1.0f,
            baseFlipped = false,
            basePose = CharacterPose.STANDING,
            baseHandPose = ChromaHandPose.NEUTRAL,
            baseSpeaking = false,
            smoothMotion = false,
            keyframes = keyframes,
            timeSec = 4f,
            baseRotationDeg = 0f
        )
        assertEquals(180f, end.rotationDeg, 0.5f)
        assertTrue(end.flipped)

        val defaultSprite = com.example.model.SpriteCharacterLayer(
            id = "sp1",
            name = "Queen",
            spriteSheetPath = "bundled:sample_queen"
        )
        assertEquals(0f, defaultSprite.headOffsetX, 0.001f)
        assertEquals(0f, defaultSprite.armOffsetY, 0.001f)
        assertEquals(1.0f, defaultSprite.rigProportionScale, 0.001f)
    }

    @Test
    fun `voice changer DSP preserves duration and produces non-silent audio across all presets`() {
        val sampleRate = 44100
        val sampleCount = 4410
        val sine = ShortArray(sampleCount) { idx ->
            val v = sin(2.0 * PI * 220.0 * idx / sampleRate) * 14000.0
            v.toInt().toShort()
        }

        VoiceChangerPreset.entries.forEach { preset ->
            val out = AudioMixerAndTtsEngine.processVoiceDsp(sine, sampleRate, preset)
            assertEquals("Sample length changed for $preset", sampleCount, out.size)
            val energy = out.sumOf { abs(it.toInt()) }
            assertTrue("Output was silent for $preset", energy > 10000L)
        }
    }

    @Test
    fun `auto caption segmentation splits Hindi and English text and extracts waveform peaks`() {
        val env = FloatArray(120) { idx ->
            if (idx in 15..105) 0.55f else 0.01f
        }
        val hindiSegments = AudioMixerAndTtsEngine.buildAutoCaptionSegments(
            text = "नमस्ते दोस्तों! आज हम जंगल की एक सुंदर कहानी सुनेंगे।",
            totalDurationSec = 6f,
            envelope = env,
            fps = 30
        )
        assertTrue(hindiSegments.size >= 2)
        assertTrue(hindiSegments.first().first >= 0.4f)
        assertTrue(hindiSegments.all { it.second > it.first && it.third.isNotBlank() })

        val peaks = AudioMixerAndTtsEngine.computeWaveformPeaks(env, targetBars = 24)
        assertEquals(24, peaks.size)
        assertTrue(peaks.all { it in 0.08f..1f })

        val longProject = StudioProject(
            id = "long_1",
            title = "Long Story",
            durationSec = 3600f,
            sceneKeyframes = listOf(
                SceneKeyframe(id = "sc1", timestampSec = 0f, durationSec = 1800f, isVisible = true, isLocked = true),
                SceneKeyframe(id = "sc2", timestampSec = 1800f, durationSec = 1800f, isVisible = true, isLocked = false)
            )
        )
        assertEquals(3600f, longProject.durationSec, 0.01f)
        assertTrue(longProject.sceneKeyframes[0].isLocked)
        assertFalse(longProject.sceneKeyframes[1].isLocked)
    }

    @Test
    fun `video layer audio controls text styling and layer animations behave accurately`() {
        val video = VideoLayer(
            id = "v1",
            name = "Clip 1",
            filePath = "/tmp/clip.mp4",
            sourceDurationSec = 12f
        )
        assertEquals(0f, video.cropLeft, 0.001f)
        assertEquals(1f, video.cropRight, 0.001f)
        assertEquals(1f, video.speed, 0.001f)
        assertFalse(video.isMuted)

        val audio = AudioTrackItem(
            id = "a1",
            title = "Dialogue",
            sourceType = AudioSourceType.VOICE_RECORDING,
            filePath = "/tmp/v.wav",
            fadeInSec = 0.5f,
            fadeOutSec = 0.5f,
            syncedCharacterId = "char_1"
        )
        assertEquals(0.5f, audio.fadeInSec, 0.001f)
        assertEquals("char_1", audio.syncedCharacterId)

        val text = TextOverlayItem(
            id = "t1",
            trackType = TextTrackType.CENTER_CAPTION,
            text = "Namaste",
            fontFamily = TextFontFamily.SERIF,
            posX = 0.45f,
            posY = 0.35f,
            animation = LayerAnimationType.POP
        )
        assertEquals(TextFontFamily.SERIF, text.fontFamily)
        assertEquals(0.45f, text.posX!!, 0.001f)

        val fadeStart = VideoFrameExtractor.evaluateAnimation(LayerAnimationType.FADE, 0f)
        val fadeSettled = VideoFrameExtractor.evaluateAnimation(LayerAnimationType.FADE, 1.0f)
        assertEquals(0f, fadeStart.alphaMul, 0.01f)
        assertEquals(1f, fadeSettled.alphaMul, 0.01f)

        val popStart = VideoFrameExtractor.evaluateAnimation(LayerAnimationType.POP, 0f)
        val popSettled = VideoFrameExtractor.evaluateAnimation(LayerAnimationType.POP, 1.0f)
        assertTrue(popStart.scaleMul < 0.5f)
        assertEquals(1f, popSettled.scaleMul, 0.01f)

        val slideLeft = VideoFrameExtractor.evaluateAnimation(LayerAnimationType.SLIDE_LEFT, 0f)
        val slideRight = VideoFrameExtractor.evaluateAnimation(LayerAnimationType.SLIDE_RIGHT, 0f)
        assertTrue(slideLeft.offsetXNorm < 0f)
        assertTrue(slideRight.offsetXNorm > 0f)
    }
}

