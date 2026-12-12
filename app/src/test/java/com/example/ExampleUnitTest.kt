package com.example

import com.example.data.local.BuiltInCatalog
import com.example.engine.ChromaToonsSpriteRig
import com.example.model.ActivityKeyframe
import com.example.model.AspectRatioMode
import com.example.model.CharacterCategory
import com.example.model.CharacterPose
import com.example.model.ChromaHandPose
import com.example.model.VectorShapeKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
