package com.example

import com.example.data.local.BuiltInCatalog
import com.example.engine.AudioMixerAndTtsEngine
import com.example.engine.ChromaToonsSpriteRig
import com.example.engine.StudioStageRenderer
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
import com.example.model.SceneTransitionType
import com.example.model.SpriteCharacterLayer
import com.example.model.StudioProject
import com.example.model.TextFontFamily
import com.example.model.TextOverlayItem
import com.example.model.TextTrackType
import com.example.model.VectorShapeKind
import com.example.model.VideoLayer
import com.example.model.VoiceChangerPreset
import com.example.ui.studio.TimelinePackableSpan
import com.example.ui.studio.packTimelineLanes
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
        assertEquals(19, CharacterPose.entries.size)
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

    @Test
    fun `new studio project starts completely empty with zero dummy layers`() {
        val fresh = StudioProject(id = "fresh_01", title = "Empty Studio")
        assertTrue(fresh.spriteCharacters.isEmpty())
        assertTrue(fresh.characters.isEmpty())
        assertTrue(fresh.shapes.isEmpty())
        assertTrue(fresh.props.isEmpty())
        assertTrue(fresh.videos.isEmpty())
        assertTrue(fresh.sceneKeyframes.isEmpty())
        assertTrue(fresh.textOverlays.isEmpty())
        assertTrue(fresh.audioTracks.isEmpty())
    }

    @Test
    fun `timeline snap modes FREE and SNAP behave accurately with guide line detection`() {
        val edges = listOf(0f, 3.0f, 6.5f, 10.0f)

        // FREE mode never snaps or outputs alignment guide even near an edge
        val freeRes = com.example.engine.TimelineAndCameraMath.snapMoveClipStart(
            rawStartSec = 3.05f,
            clipDurationSec = 2.0f,
            snapMode = com.example.model.TimelineSnapMode.FREE,
            snapEdges = edges,
            toleranceSec = 0.25f,
            gridSnapEnabled = true
        )
        assertEquals(3.05f, freeRes.valueSec, 0.0001f)
        assertEquals(null, freeRes.guideTimeSec)

        // SNAP mode snaps start edge within tolerance and sets exact guide
        val snapStart = com.example.engine.TimelineAndCameraMath.snapMoveClipStart(
            rawStartSec = 3.08f,
            clipDurationSec = 2.0f,
            snapMode = com.example.model.TimelineSnapMode.SNAP,
            snapEdges = edges,
            toleranceSec = 0.25f,
            gridSnapEnabled = false
        )
        assertEquals(3.0f, snapStart.valueSec, 0.0001f)
        assertEquals(3.0f, snapStart.guideTimeSec!!, 0.0001f)

        // SNAP mode snaps end edge (start + 2.0 = 6.45 -> 6.5) -> start = 4.5, guide = 6.5
        val snapEnd = com.example.engine.TimelineAndCameraMath.snapMoveClipStart(
            rawStartSec = 4.45f,
            clipDurationSec = 2.0f,
            snapMode = com.example.model.TimelineSnapMode.SNAP,
            snapEdges = edges,
            toleranceSec = 0.25f,
            gridSnapEnabled = false
        )
        assertEquals(4.5f, snapEnd.valueSec, 0.0001f)
        assertEquals(6.5f, snapEnd.guideTimeSec!!, 0.0001f)

        // Distant timestamp ignores snap and produces null guide
        val farRes = com.example.engine.TimelineAndCameraMath.snapEdgeTimestamp(
            rawSec = 4.8f,
            snapMode = com.example.model.TimelineSnapMode.SNAP,
            snapEdges = edges,
            toleranceSec = 0.2f,
            gridSnapEnabled = false
        )
        assertEquals(4.8f, farRes.valueSec, 0.0001f)
        assertEquals(null, farRes.guideTimeSec)
    }

    @Test
    fun `auto arrange packs unlocked clips end-to-end starting at 0s while preserving locked intervals`() {
        assertTrue(com.example.engine.TimelineAndCameraMath.packClipSpansAutoArrange(emptyList()).isEmpty())

        val spans = listOf(
            com.example.engine.TimelineSpanItem("c1", startSec = 1.5f, endSec = 3.5f, isLocked = false), // dur 2.0
            com.example.engine.TimelineSpanItem("locked_mid", startSec = 3.0f, endSec = 5.0f, isLocked = true), // fixed [3, 5]
            com.example.engine.TimelineSpanItem("c2", startSec = 6.2f, endSec = 8.2f, isLocked = false), // dur 2.0
            com.example.engine.TimelineSpanItem("c3", startSec = 10.0f, endSec = 11.5f, isLocked = false) // dur 1.5
        )
        val packed = com.example.engine.TimelineAndCameraMath.packClipSpansAutoArrange(spans)

        // c1 fits cleanly at [0.0, 2.0] before locked [3.0, 5.0]
        assertEquals(0.0f, packed["c1"]!!.first, 0.001f)
        assertEquals(2.0f, packed["c1"]!!.second, 0.001f)

        // locked_mid stays untouched at [3.0, 5.0]
        assertEquals(3.0f, packed["locked_mid"]!!.first, 0.001f)
        assertEquals(5.0f, packed["locked_mid"]!!.second, 0.001f)

        // c2 (dur 2.0) would overlap [3.0, 5.0] at 2.0..4.0, so jumps cleanly to [5.0, 7.0]
        assertEquals(5.0f, packed["c2"]!!.first, 0.001f)
        assertEquals(7.0f, packed["c2"]!!.second, 0.001f)

        // c3 packs right after c2 at [7.0, 8.5]
        assertEquals(7.0f, packed["c3"]!!.first, 0.001f)
        assertEquals(8.5f, packed["c3"]!!.second, 0.001f)
    }

    @Test
    fun `timeline playhead mapping and centroid pinch scroll math preserve anchored timestamp`() {
        assertEquals(0f, com.example.engine.TimelineAndCameraMath.pointerXToPlayheadSec(-40f, 1000f, 20f), 0.001f)
        assertEquals(20f, com.example.engine.TimelineAndCameraMath.pointerXToPlayheadSec(1500f, 1000f, 20f), 0.001f)
        assertEquals(10f, com.example.engine.TimelineAndCameraMath.pointerXToPlayheadSec(500f, 1000f, 20f), 0.001f)

        val viewportW = 800f
        val oldW = 800f
        val newW = 2400f // zoomed 3x
        val centroidX = 400f // midpoint -> fraction 0.5
        val newScroll = com.example.engine.TimelineAndCameraMath.computeCentroidScrollPx(
            oldScrollPx = 0f,
            oldTrackWidthPx = oldW,
            newTrackWidthPx = newW,
            viewportWidthPx = viewportW,
            localCentroidX = centroidX
        )
        // Content position under centroid at old zoom: (0 + 400)/800 = 0.5 -> at new zoom: 0.5*2400 - 400 = 800
        assertEquals(800f, newScroll, 0.5f)
    }

    @Test
    fun `preview camera pinch pan and stage coordinate transforms round-trip accurately`() {
        val stageW = 1080f
        val stageH = 1920f
        val (sx, sy) = com.example.engine.TimelineAndCameraMath.stageNormToScreen(
            nx = 0.35f, ny = 0.72f,
            stageWidthPx = stageW, stageHeightPx = stageH,
            cameraZoom = 2.5f, cameraPanX = -0.18f, cameraPanY = 0.24f
        )
        val (nxOut, nyOut) = com.example.engine.TimelineAndCameraMath.screenToStageNorm(
            sx = sx, sy = sy,
            stageWidthPx = stageW, stageHeightPx = stageH,
            cameraZoom = 2.5f, cameraPanX = -0.18f, cameraPanY = 0.24f
        )
        assertEquals(0.35f, nxOut, 0.0005f)
        assertEquals(0.72f, nyOut, 0.0005f)

        val cam = com.example.engine.TimelineAndCameraMath.computeCameraPinchPan(
            currentZoom = 1.0f,
            currentPanX = 0f,
            currentPanY = 0f,
            zoomChange = 2.0f,
            panDeltaXPx = 0f,
            panDeltaYPx = 0f,
            centroidXPx = stageW * 0.75f,
            centroidYPx = stageH * 0.25f,
            stageWidthPx = stageW,
            stageHeightPx = stageH
        )
        assertEquals(2.0f, cam.zoom, 0.001f)
        // Stage point (0.75, 0.25) under fingers before pinch stays at screen (0.75*W, 0.25*H) after zoom
        val (afterSx, afterSy) = com.example.engine.TimelineAndCameraMath.stageNormToScreen(
            0.75f, 0.25f, stageW, stageH, cam.zoom, cam.panX, cam.panY
        )
        assertEquals(stageW * 0.75f, afterSx, 0.5f)
        assertEquals(stageH * 0.25f, afterSy, 0.5f)
    }

    @Test
    fun `voice to character DSP produces visemes eye blinks eyebrows head motion and distinct regenerate seeds`() {
        val sampleRate = 16000
        // 4 seconds: 1s voiced loud sine + 0.8s silence + 2.2s varied speech frequencies
        val totalSamples = sampleRate * 4
        val pcm = ShortArray(totalSamples) { idx ->
            val t = idx.toFloat() / sampleRate.toFloat()
            when {
                t < 1.0f -> (sin(2.0 * PI * 320.0 * t) * 22000.0).toInt().toShort()
                t < 1.8f -> 0
                else -> (sin(2.0 * PI * 1400.0 * t) * 16000.0 + sin(2.0 * PI * 280.0 * t) * 8000.0).toInt().toShort()
            }
        }

        val keysSeed0 = com.example.engine.VoiceToAnimationEngine.analyzePcmSamplesForAnimation(
            samples = pcm,
            sampleRate = sampleRate,
            trackStartTimeSec = 1.0f,
            baseX = 0.5f,
            baseY = 0.62f,
            baseScale = 1.0f,
            baseRotationDeg = 0f,
            baseFlipped = false,
            variationSeed = 0
        )
        assertTrue(keysSeed0.size >= 30)
        assertTrue("Expected blinks in 4s speech", keysSeed0.any { it.eyeBlink >= 0.9f })
        assertTrue("Expected non-closed speech visemes", keysSeed0.any { it.viseme != com.example.model.MouthViseme.CLOSED && it.isSpeaking })
        assertTrue("Expected closed viseme during silence gap", keysSeed0.any { !it.isSpeaking && it.viseme == com.example.model.MouthViseme.CLOSED })
        assertTrue("Expected eyebrow raise on emphasis", keysSeed0.any { it.eyebrowRaise > 0.2f })
        assertTrue("Expected head tilt motion", keysSeed0.any { abs(it.headTiltDeg) > 1.0f })

        val keysSeed1 = com.example.engine.VoiceToAnimationEngine.analyzePcmSamplesForAnimation(
            samples = pcm,
            sampleRate = sampleRate,
            trackStartTimeSec = 1.0f,
            baseX = 0.5f,
            baseY = 0.62f,
            baseScale = 1.0f,
            baseRotationDeg = 0f,
            baseFlipped = false,
            variationSeed = 1
        )
        assertTrue(
            "Regenerate variationSeed should alter eye gaze choreography",
            keysSeed0.zip(keysSeed1).any { (a, b) -> abs(a.eyeGazeX - b.eyeGazeX) > 0.05f }
        )
    }

    @Test
    fun `PNG face rig clamps head and mouth bounds cleanly and interpolates facial keyframes`() {
        val clamped = ChromaToonsSpriteRig.clampFaceRect(
            com.example.model.NormalizedFaceRect(x = -0.2f, y = 1.3f, w = 0.99f, h = 0.01f)
        )
        assertEquals(0.10f, clamped.x, 0.001f)
        assertEquals(0.92f, clamped.y, 0.001f)
        assertEquals(0.65f, clamped.w, 0.001f)
        assertEquals(0.05f, clamped.h, 0.001f)

        val clampedHead = ChromaToonsSpriteRig.clampHeadBox(
            com.example.model.NormalizedFaceRect(x = -0.1f, y = 0.9f, w = 0.05f, h = 0.95f)
        )
        assertEquals(0.15f, clampedHead.x, 0.001f)
        assertEquals(0.65f, clampedHead.y, 0.001f)
        assertEquals(0.18f, clampedHead.w, 0.001f)
        assertEquals(0.65f, clampedHead.h, 0.001f)

        val kfs = listOf(
            ActivityKeyframe(
                timeSec = 0f, x = 0.5f, y = 0.6f,
                viseme = com.example.model.MouthViseme.CLOSED,
                eyeBlink = 0f, eyeGazeX = -0.5f, eyebrowRaise = 0f, headTiltDeg = -4f
            ),
            ActivityKeyframe(
                timeSec = 2f, x = 0.5f, y = 0.6f,
                viseme = com.example.model.MouthViseme.WIDE_OPEN,
                eyeBlink = 1f, eyeGazeX = 0.5f, eyebrowRaise = 0.8f, headTiltDeg = 6f
            )
        )
        val mid = ChromaToonsSpriteRig.evaluateActivity(
            0f, 5f, 0.5f, 0.6f, 0.5f, 0.6f, 1f, false,
            CharacterPose.TALK, ChromaHandPose.NEUTRAL, true, false, kfs, 1.0f
        )
        assertEquals(0.5f, mid.eyeBlink, 0.01f)
        assertEquals(0.0f, mid.eyeGazeX, 0.01f)
        assertEquals(0.4f, mid.eyebrowRaise, 0.01f)
        assertEquals(1.0f, mid.headTiltDeg, 0.05f)
    }

    @Test
    fun `timeline ripple insert and delete frames shift and trim spans accurately`() {
        val insertedAfter = com.example.engine.TimelineAndCameraMath.computeRippleInsertFrames(
            startSec = 3.0f, endSec = 6.0f, playheadSec = 2.0f, deltaSec = 1.5f
        )
        assertEquals(4.5f, insertedAfter.first, 0.001f)
        assertEquals(7.5f, insertedAfter.second, 0.001f)

        val insertedSpanning = com.example.engine.TimelineAndCameraMath.computeRippleInsertFrames(
            startSec = 1.0f, endSec = 5.0f, playheadSec = 2.0f, deltaSec = 1.0f
        )
        assertEquals(1.0f, insertedSpanning.first, 0.001f)
        assertEquals(6.0f, insertedSpanning.second, 0.001f)

        val deletedAfter = com.example.engine.TimelineAndCameraMath.computeRippleDeleteFrames(
            startSec = 4.0f, endSec = 7.0f, playheadSec = 1.5f, deltaSec = 1.0f
        )
        assertEquals(3.0f, deletedAfter!!.first, 0.001f)
        assertEquals(6.0f, deletedAfter.second, 0.001f)

        val deletedSwallowed = com.example.engine.TimelineAndCameraMath.computeRippleDeleteFrames(
            startSec = 2.0f, endSec = 2.5f, playheadSec = 1.8f, deltaSec = 1.0f
        )
        assertEquals(null, deletedSwallowed)
    }

    @Test
    fun `BGM auto ducking smoothly ducks during active voice windows and restores outside`() {
        val voiceRanges = listOf(2.0f to 5.0f)
        val outside = AudioMixerAndTtsEngine.computeAutoDuckingMultiplier(0.5f, voiceRanges)
        val midVoice = AudioMixerAndTtsEngine.computeAutoDuckingMultiplier(3.5f, voiceRanges)
        val rampIn = AudioMixerAndTtsEngine.computeAutoDuckingMultiplier(1.92f, voiceRanges)
        assertEquals(1.0f, outside, 0.001f)
        assertEquals(0.30f, midVoice, 0.001f)
        assertTrue(rampIn in 0.31f..0.99f)
    }

    @Test
    fun `PNG grid analyzer separates single character cutout from multi-part ChromaToons sheet`() {
        val w = 100
        val h = 100

        // 1) Single-character cutout: 1 large connected island in center
        val singleGrid = BooleanArray(w * h)
        for (y in 12..88) {
            for (x in 32..68) {
                singleGrid[y * w + x] = true
            }
        }
        val singleStats = ChromaToonsSpriteRig.analyzeOpaqueGrid(w, h, singleGrid)
        assertEquals(1, singleStats.significantIslands)
        assertTrue(singleStats.largestIslandFrac > 0.99f)
        assertFalse(ChromaToonsSpriteRig.isMultiPartLayoutFromStats(singleStats))

        // 2) Multi-part ChromaToons sprite sheet: 12 disconnected body/head/limb/mouth islands
        val sheetGrid = BooleanArray(w * h)
        val rects = listOf(
            intArrayOf(8, 8, 22, 22),
            intArrayOf(30, 8, 44, 22),
            intArrayOf(52, 8, 70, 32),
            intArrayOf(78, 8, 92, 24),
            intArrayOf(8, 36, 22, 54),
            intArrayOf(30, 36, 44, 54),
            intArrayOf(52, 36, 66, 54),
            intArrayOf(78, 36, 92, 54),
            intArrayOf(8, 66, 24, 86),
            intArrayOf(32, 66, 48, 86),
            intArrayOf(56, 66, 72, 86),
            intArrayOf(78, 66, 92, 86)
        )
        rects.forEach { r ->
            for (y in r[1]..r[3]) {
                for (x in r[0]..r[2]) {
                    sheetGrid[y * w + x] = true
                }
            }
        }
        val sheetStats = ChromaToonsSpriteRig.analyzeOpaqueGrid(w, h, sheetGrid)
        assertEquals(12, sheetStats.significantIslands)
        assertTrue(sheetStats.largestIslandFrac < 0.25f)
        assertTrue(ChromaToonsSpriteRig.isMultiPartLayoutFromStats(sheetStats))

        // 3) Saree / cape / robe ChromaToons sheet where flowing torso dominates (~62% of opaque pixels)
        val sareeStats = com.example.engine.PngComponentStats(
            significantIslands = 10,
            totalOpaquePixels = 5000,
            largestIslandFrac = 0.62f,
            contentLeftFrac = 0.05f,
            contentTopFrac = 0.01f,
            contentRightFrac = 0.94f,
            contentBottomFrac = 0.95f
        )
        assertTrue(ChromaToonsSpriteRig.isMultiPartLayoutFromStats(sareeStats, zonesHit = 4, leftGutterOcc = 0.04f))
        assertTrue(ChromaToonsSpriteRig.isMultiPartLayoutFromStats(sareeStats))
    }

    @Test
    fun `keyframe evaluation preserves parentAttached pickup drop and ikOffsets transitions`() {
        val kfs = listOf(
            ActivityKeyframe(
                timeSec = 0f,
                x = 0.2f,
                y = 0.5f,
                rotationDeg = -20f,
                pose = CharacterPose.STANDING,
                easing = com.example.model.EasingCurve.EASE_IN_OUT,
                ikOffsets = com.example.model.BoneIkOffsets(rightHandDx = 0.0f),
                parentAttached = true
            ),
            ActivityKeyframe(
                timeSec = 2f,
                x = 0.6f,
                y = 0.7f,
                rotationDeg = 40f,
                pose = CharacterPose.WAVE,
                easing = com.example.model.EasingCurve.LINEAR,
                ikOffsets = com.example.model.BoneIkOffsets(rightHandDx = 0.8f),
                parentAttached = false
            )
        )
        val atHalf = ChromaToonsSpriteRig.evaluateActivity(
            startTimeSec = 0f, endTimeSec = 5f,
            startX = 0.2f, startY = 0.5f, endX = 0.2f, endY = 0.5f,
            baseScale = 1f, baseFlipped = false,
            basePose = CharacterPose.STANDING, baseHandPose = ChromaHandPose.NEUTRAL,
            baseSpeaking = false, smoothMotion = false,
            keyframes = kfs, timeSec = 1f
        )
        assertTrue(atHalf.parentAttached)
        assertEquals(10f, atHalf.rotationDeg, 0.5f)
        assertEquals(0.4f, atHalf.ikOffsets.rightHandDx, 0.01f)

        val atDrop = ChromaToonsSpriteRig.evaluateActivity(
            startTimeSec = 0f, endTimeSec = 5f,
            startX = 0.2f, startY = 0.5f, endX = 0.2f, endY = 0.5f,
            baseScale = 1f, baseFlipped = false,
            basePose = CharacterPose.STANDING, baseHandPose = ChromaHandPose.NEUTRAL,
            baseSpeaking = false, smoothMotion = false,
            keyframes = kfs, timeSec = 2.5f
        )
        assertFalse(atDrop.parentAttached)
        assertEquals(CharacterPose.WAVE, atDrop.pose)
        assertEquals(0.8f, atDrop.ikOffsets.rightHandDx, 0.01f)
    }

    @Test
    fun `scene transition types and foreground layer transition fields serialize with defaults`() {
        assertEquals(13, SceneTransitionType.entries.size)
        assertTrue(SceneTransitionType.entries.contains(SceneTransitionType.CROSS_DISSOLVE))
        assertTrue(SceneTransitionType.entries.contains(SceneTransitionType.CIRCLE_IRIS))
        assertTrue(SceneTransitionType.entries.contains(SceneTransitionType.FLASH_WHITE))
        assertTrue(SceneTransitionType.entries.contains(SceneTransitionType.SPIN_ZOOM))

        val sp = SpriteCharacterLayer(id = "sp_tr", name = "Hero", spriteSheetPath = "bundled:sample_queen")
        assertEquals(SceneTransitionType.NONE, sp.inTransition)
        assertEquals(SceneTransitionType.NONE, sp.outTransition)
        assertEquals(0.5f, sp.transitionDurationSec, 0.001f)
    }

    @Test
    fun `object middle transition pass cross-blends across seam without dropping frames`() {
        val leftAtSeam = StudioStageRenderer.computeObjectTransitionPass(
            startTimeSec = 0f,
            endTimeSec = 5f,
            inTransition = SceneTransitionType.NONE,
            outTransition = SceneTransitionType.FADE,
            transitionDurationSec = 1.0f,
            timeSec = 5.2f,
            prevEndTimeSec = null,
            nextStartTimeSec = 5f
        )
        assertTrue(leftAtSeam.isVisibleNow)
        assertTrue(leftAtSeam.isOutgoing)
        assertEquals(SceneTransitionType.FADE, leftAtSeam.activeTransition)
        assertEquals(5.0f, leftAtSeam.effectiveTimeSec, 0.001f)
        assertEquals(0.7f, leftAtSeam.progress, 0.01f)

        val rightAtSeam = StudioStageRenderer.computeObjectTransitionPass(
            startTimeSec = 5f,
            endTimeSec = 10f,
            inTransition = SceneTransitionType.FADE,
            outTransition = SceneTransitionType.NONE,
            transitionDurationSec = 1.0f,
            timeSec = 4.8f,
            prevEndTimeSec = 5f,
            nextStartTimeSec = null
        )
        assertTrue(rightAtSeam.isVisibleNow)
        assertFalse(rightAtSeam.isOutgoing)
        assertEquals(SceneTransitionType.FADE, rightAtSeam.activeTransition)
        assertEquals(5.0f, rightAtSeam.effectiveTimeSec, 0.001f)
        assertEquals(0.3f, rightAtSeam.progress, 0.01f)

        val standaloneIn = StudioStageRenderer.computeObjectTransitionPass(
            startTimeSec = 2f,
            endTimeSec = 8f,
            inTransition = SceneTransitionType.ZOOM,
            outTransition = SceneTransitionType.NONE,
            transitionDurationSec = 0.8f,
            timeSec = 2.4f,
            prevEndTimeSec = null,
            nextStartTimeSec = null
        )
        assertTrue(standaloneIn.isVisibleNow)
        assertFalse(standaloneIn.isOutgoing)
        assertEquals(0.5f, standaloneIn.progress, 0.01f)
    }

    @Test
    fun `chroma toons valley splitter and thin divider line filter clean grid crops`() {
        val rowCounts = IntArray(100) { r ->
            when {
                r in 47..49 -> 0
                r in 40..55 -> 12
                else -> 40
            }
        }
        val bestSplit = ChromaToonsSpriteRig.findBestSplitRowByValley(rowCounts, 36, 66)
        assertTrue("Expected split inside valley 47..49, got $bestSplit", bestSplit in 47..49)

        val gw = 60
        val gh = 60
        val grid = BooleanArray(gw * gh)
        for (y in 14..46) {
            for (x in 18..40) {
                grid[y * gw + x] = true
            }
        }
        for (y in 2..57) {
            for (x in 58..59) {
                grid[y * gw + x] = true
            }
        }
        val keep = ChromaToonsSpriteRig.identifyKeepComponentsInGrid(gw, gh, grid)!!
        assertTrue(keep.keepMinX >= 18)
        assertTrue("Thin divider line should be stripped; keepMaxX=${keep.keepMaxX}", keep.keepMaxX <= 40)
    }

    @Test
    fun `capcut lane packer keeps split sequential clips on one lane and stacks overlaps`() {
        val packedSplit = packTimelineLanes(
            listOf(
                TimelinePackableSpan("part1", "CHROMA_CHARACTER", 0f, 5f),
                TimelinePackableSpan("part2", "CHROMA_CHARACTER", 5f, 10f),
                TimelinePackableSpan("part3", "CHROMA_CHARACTER", 10f, 15f)
            )
        )
        assertEquals(1, packedSplit.size)
        assertEquals(listOf("part1", "part2", "part3"), packedSplit.first().map { it.id })

        val packedOverlap = packTimelineLanes(
            listOf(
                TimelinePackableSpan("a", "CHROMA_CHARACTER", 0f, 8f),
                TimelinePackableSpan("b", "CHROMA_CHARACTER", 2f, 10f)
            )
        )
        assertEquals(2, packedOverlap.size)
    }
}



