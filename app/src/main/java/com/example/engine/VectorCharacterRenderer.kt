package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.example.data.local.BuiltInCatalog
import com.example.model.CharacterEmotion
import com.example.model.CharacterLayer
import com.example.model.CharacterPose
import com.example.model.CharacterPropType
import com.example.model.CharacterTemplate
import com.example.model.FacialHairStyle
import com.example.model.GenderSilhouette
import com.example.model.HeadwearStyle
import com.example.model.MouthViseme
import com.example.model.OutfitStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object VectorCharacterRenderer {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private data class VectorPoseKinematics(
        val effTime: Float,
        val isMoving: Boolean,
        val walkPhase: Float,
        val walkBob: Float,
        val spectralFloat: Float,
        val breathBob: Float,
        val bodyTilt: Float,
        val shoulderHalfW: Float,
        val waistHalfW: Float,
        val leftLegSwing: Float,
        val rightLegSwing: Float,
        val leftArmAngle: Float,
        val rightArmAngle: Float,
        val speakEnergy: Float,
        val talkActive: Boolean
    )

    private fun computeVectorKinematics(
        template: CharacterTemplate,
        eval: EvaluatedTransform,
        speed: Float,
        animTimeSec: Float,
        audioAmplitude: Float
    ): VectorPoseKinematics {
        val effTime = animTimeSec * speed.coerceIn(0.25f, 3.0f)
        val isMoving = (eval.isMoving || eval.pose == CharacterPose.WALK || eval.pose == CharacterPose.RUN) &&
            eval.pose != CharacterPose.SEATED_PADMASANA &&
            eval.pose != CharacterPose.SLEEP &&
            template.silhouette != GenderSilhouette.SPECTRAL

        val talkActive = eval.isSpeaking || eval.pose == CharacterPose.TALK || eval.pose == CharacterPose.LAUGH || eval.speakEnergy > 0.02f
        val speakEnergy = when {
            eval.speakEnergy > 0.02f -> eval.speakEnergy.coerceIn(0f, 1f)
            eval.pose == CharacterPose.LAUGH -> (0.55f + 0.42f * abs(sin(effTime * 11f))).coerceIn(0f, 1f)
            talkActive && audioAmplitude > 0.02f -> audioAmplitude.coerceIn(0f, 1f)
            talkActive -> (0.28f + 0.62f * abs(sin(effTime * 12f))).coerceIn(0f, 1f)
            else -> 0f
        }

        val walkSpeed = when (eval.pose) {
            CharacterPose.RUN -> 13.0f
            CharacterPose.WALK -> 6.5f
            CharacterPose.DANCE -> 7.5f
            else -> 6.5f
        }
        val walkPhase = if (isMoving || eval.pose == CharacterPose.DANCE) effTime * walkSpeed else 0f
        val walkBob = when (eval.pose) {
            CharacterPose.JUMP -> -34f - abs(sin(effTime * 4.5f)) * 18f
            CharacterPose.DANCE -> abs(sin(effTime * 7.5f)) * -9f
            CharacterPose.FALL -> 38f
            CharacterPose.SLEEP -> 62f
            CharacterPose.LAUGH -> sin(effTime * 12f) * 3.5f
            CharacterPose.CRY -> sin(effTime * 9f) * 2.5f
            CharacterPose.DRIVING_PUSHING -> sin(effTime * 16f) * 1.6f
            CharacterPose.RUN -> abs(sin(walkPhase)) * -9f
            CharacterPose.WALK -> abs(sin(walkPhase)) * -4.5f
            else -> if (isMoving) abs(sin(walkPhase)) * -5f else 0f
        } + eval.ikOffsets.torsoDy * 24f
        val spectralFloat = if (template.silhouette == GenderSilhouette.SPECTRAL) sin(effTime * 3.2f) * 12f else 0f
        val breathBob = sin(effTime * 2.0f) * 1.2f

        val bodyTilt = eval.rotationDeg + when (eval.pose) {
            CharacterPose.RUN -> 11f
            CharacterPose.WALK -> 3f
            CharacterPose.DRIVING_PUSHING -> 14f
            CharacterPose.FALL -> -62f
            CharacterPose.SLEEP -> -88f
            CharacterPose.PUNCH -> 12f
            CharacterPose.KICK -> -12f
            CharacterPose.LAUGH -> -7f + sin(effTime * 10f) * 5f
            CharacterPose.CRY -> 8f
            CharacterPose.THINKING -> 4f
            CharacterPose.JUMP -> 6f
            CharacterPose.DANCE -> sin(effTime * 3.8f) * 8f
            else -> 0f
        }

        val shoulderHalfW = when (template.silhouette) {
            GenderSilhouette.MUSCULAR_GIANT -> 36f
            GenderSilhouette.FEMININE -> 23f
            GenderSilhouette.SLENDER_MYSTIC -> 25f
            GenderSilhouette.ROBOTIC -> 32f
            else -> 29f
        }
        val waistHalfW = when (template.silhouette) {
            GenderSilhouette.MUSCULAR_GIANT -> 26f
            GenderSilhouette.FEMININE -> 17f
            else -> 22f
        }

        val ik = eval.ikOffsets
        val legAmplitude = if (eval.pose == CharacterPose.RUN) 38f else 22f
        val leftLegSwing = when {
            eval.pose == CharacterPose.KICK -> -58f
            eval.pose == CharacterPose.JUMP -> 26f
            eval.pose == CharacterPose.SCARED -> sin(effTime * 24f) * 7f
            eval.pose == CharacterPose.DRIVING_PUSHING -> -16f
            isMoving -> sin(walkPhase) * legAmplitude
            else -> 0f
        } + ik.leftFootDx * 44f + ik.leftKneeDx * 22f

        val rightLegSwing = when {
            eval.pose == CharacterPose.KICK -> 12f
            eval.pose == CharacterPose.JUMP -> -26f
            eval.pose == CharacterPose.SCARED -> -sin(effTime * 24f) * 7f
            eval.pose == CharacterPose.DRIVING_PUSHING -> 16f
            isMoving -> -sin(walkPhase) * legAmplitude
            else -> 0f
        } + ik.rightFootDx * 44f + ik.rightKneeDx * 22f

        val gestureWave = if (speakEnergy > 0.04f || eval.pose == CharacterPose.TALK) {
            sin(effTime * 8.5f) * (10f + speakEnergy * 26f)
        } else if (eval.pose == CharacterPose.STANDING) {
            0f
        } else {
            sin(effTime * 2.1f) * 3f
        }
        val armAmplitude = if (eval.pose == CharacterPose.RUN) 36f else 18f
        val leftArmAngle = when {
            isMoving -> -sin(walkPhase) * armAmplitude + 10f
            eval.pose == CharacterPose.JUMP -> 132f
            eval.pose == CharacterPose.WAVE -> 18f
            eval.pose == CharacterPose.POINT -> 10f
            eval.pose == CharacterPose.LAUGH -> 30f + sin(effTime * 10f) * 14f
            eval.pose == CharacterPose.CRY -> 126f
            eval.pose == CharacterPose.THINKING -> 12f
            eval.pose == CharacterPose.SCARED -> 118f
            eval.pose == CharacterPose.DRIVING_PUSHING -> -64f
            eval.pose == CharacterPose.DANCE -> 28f + sin(effTime * 7.5f) * 26f
            speakEnergy > 0.04f || eval.pose == CharacterPose.TALK -> 10f + gestureWave * 0.50f
            eval.pose == CharacterPose.STANDING -> 6f
            else -> 12f + gestureWave * 0.45f
        } + ik.leftHandDx * 55f + ik.leftElbowDx * 30f

        val rightArmAngle = when {
            eval.pose == CharacterPose.SEATED_PADMASANA -> -18f - gestureWave * 0.2f
            isMoving -> sin(walkPhase) * armAmplitude - 10f
            eval.pose == CharacterPose.JUMP -> -132f
            eval.pose == CharacterPose.WAVE -> -138f + sin(effTime * 9f) * 24f
            eval.pose == CharacterPose.POINT -> -86f
            eval.pose == CharacterPose.LAUGH -> -30f - sin(effTime * 10f) * 14f
            eval.pose == CharacterPose.CRY -> -126f
            eval.pose == CharacterPose.THINKING -> -118f
            eval.pose == CharacterPose.SCARED -> -118f
            eval.pose == CharacterPose.DRIVING_PUSHING -> -68f
            eval.pose == CharacterPose.DANCE -> -28f - sin(effTime * 7.5f) * 26f
            eval.pose == CharacterPose.PUNCH -> -78f
            speakEnergy > 0.04f || eval.pose == CharacterPose.TALK -> -14f - gestureWave
            eval.pose == CharacterPose.STANDING -> -6f
            else -> -16f - gestureWave
        } + ik.rightHandDx * 55f + ik.rightElbowDx * 30f

        return VectorPoseKinematics(
            effTime = effTime,
            isMoving = isMoving,
            walkPhase = walkPhase,
            walkBob = walkBob,
            spectralFloat = spectralFloat,
            breathBob = breathBob,
            bodyTilt = bodyTilt,
            shoulderHalfW = shoulderHalfW,
            waistHalfW = waistHalfW,
            leftLegSwing = leftLegSwing,
            rightLegSwing = rightLegSwing,
            leftArmAngle = leftArmAngle,
            rightArmAngle = rightArmAngle,
            speakEnergy = speakEnergy,
            talkActive = talkActive
        )
    }

    fun computeVectorBoneAnchors(
        layer: CharacterLayer,
        eval: EvaluatedTransform,
        stageWidth: Float,
        stageHeight: Float,
        animTimeSec: Float
    ): ResolvedCharacterAnchors {
        val template = BuiltInCatalog.findCharacter(layer.templateId)
        val animState = VideoFrameExtractor.evaluateAnimation(layer.animation, animTimeSec - layer.startTimeSec)
        val kin = computeVectorKinematics(template, eval, layer.speed, animTimeSec, 0f)
        val baseScale = (minOf(stageWidth, stageHeight) / 480f) * eval.scale * animState.scaleMul
        val ik = eval.ikOffsets
        val rootX = (eval.x + animState.offsetXNorm) * stageWidth + ik.torsoDx * 24f * baseScale
        val rootY = (eval.y + animState.offsetYNorm) * stageHeight + (kin.walkBob + kin.spectralFloat + kin.breathBob) * baseScale
        val sx = if (eval.flipped) -baseScale else baseScale
        val sy = if (eval.flippedVertical) -baseScale else baseScale

        fun localToNorm(lx: Float, ly: Float): Pair<Float, Float> {
            val rad = kin.bodyTilt * PI / 180.0
            val rx = lx * cos(rad).toFloat() - ly * sin(rad).toFloat()
            val ry = lx * sin(rad).toFloat() + ly * cos(rad).toFloat()
            return ((rootX + rx * sx) / stageWidth.coerceAtLeast(1f)) to ((rootY + ry * sy) / stageHeight.coerceAtLeast(1f))
        }

        fun armForwardPt(shoulderX: Float, shoulderY: Float, armAngleDeg: Float, dist: Float): Pair<Float, Float> {
            // In drawArm, bone points straight down (0, +dist) before rotate(armAngleDeg)
            val rad = armAngleDeg * PI / 180.0
            val lx = shoulderX - sin(rad).toFloat() * dist
            val ly = shoulderY + cos(rad).toFloat() * dist
            return localToNorm(lx, ly)
        }

        val headPt = localToNorm(ik.headDx * 22f, -130f + ik.headDy * 22f)
        val torsoPt = localToNorm(0f, -45f)
        val lShoulderX = -kin.shoulderHalfW + ik.leftElbowDx * 6f
        val lShoulderY = -80f + ik.leftElbowDy * 6f
        val lElbowPt = armForwardPt(lShoulderX, lShoulderY, kin.leftArmAngle, 32f)
        val lHandPt = armForwardPt(lShoulderX, lShoulderY, kin.leftArmAngle, 60f)

        val rShoulderX = kin.shoulderHalfW + ik.rightElbowDx * 6f
        val rShoulderY = -80f + ik.rightElbowDy * 6f
        val rElbowPt = armForwardPt(rShoulderX, rShoulderY, kin.rightArmAngle, 32f)
        val rHandPt = armForwardPt(rShoulderX, rShoulderY, kin.rightArmAngle, 60f)

        val lKneePt = localToNorm(-14f + ik.leftKneeDx * 26f, 44f + ik.leftKneeDy * 26f)
        val lFootPt = localToNorm(-14f + ik.leftFootDx * 36f, 84f + ik.leftFootDy * 36f)
        val rKneePt = localToNorm(14f + ik.rightKneeDx * 26f, 44f + ik.rightKneeDy * 26f)
        val rFootPt = localToNorm(14f + ik.rightFootDx * 36f, 84f + ik.rightFootDy * 36f)

        val rawLRot = kin.bodyTilt + kin.leftArmAngle
        val rawRRot = kin.bodyTilt + kin.rightArmAngle

        return ResolvedCharacterAnchors(
            layerId = layer.id,
            centerXNorm = eval.x + animState.offsetXNorm,
            centerYNorm = eval.y + animState.offsetYNorm,
            scale = eval.scale * animState.scaleMul,
            rotationDeg = eval.rotationDeg,
            headNorm = headPt,
            torsoNorm = torsoPt,
            leftHandNorm = lHandPt,
            rightHandNorm = rHandPt,
            leftHandAngleDeg = if (eval.flipped) -rawLRot else rawLRot,
            rightHandAngleDeg = if (eval.flipped) -rawRRot else rawRRot,
            flippedHorizontal = eval.flipped,
            ikHandles = listOf(
                IkJointHandle(IkJointKind.HEAD, headPt.first, headPt.second),
                IkJointHandle(IkJointKind.TORSO, torsoPt.first, torsoPt.second),
                IkJointHandle(IkJointKind.LEFT_ELBOW, lElbowPt.first, lElbowPt.second),
                IkJointHandle(IkJointKind.LEFT_HAND, lHandPt.first, lHandPt.second),
                IkJointHandle(IkJointKind.RIGHT_ELBOW, rElbowPt.first, rElbowPt.second),
                IkJointHandle(IkJointKind.RIGHT_HAND, rHandPt.first, rHandPt.second),
                IkJointHandle(IkJointKind.LEFT_KNEE, lKneePt.first, lKneePt.second),
                IkJointHandle(IkJointKind.LEFT_FOOT, lFootPt.first, lFootPt.second),
                IkJointHandle(IkJointKind.RIGHT_KNEE, rKneePt.first, rKneePt.second),
                IkJointHandle(IkJointKind.RIGHT_FOOT, rFootPt.first, rFootPt.second)
            )
        )
    }

    fun renderCharacter(
        canvas: Canvas,
        layer: CharacterLayer,
        stageWidth: Float,
        stageHeight: Float,
        timeSec: Float,
        audioAmplitude: Float,
        isSelected: Boolean = false,
        animTimeSec: Float = timeSec,
        overrideEval: EvaluatedTransform? = null
    ) {
        if (!layer.isVisible || timeSec < layer.startTimeSec || timeSec > layer.endTimeSec) return

        val template = BuiltInCatalog.findCharacter(layer.templateId)
        val eval = overrideEval ?: ChromaToonsSpriteRig.evaluateActivity(
            startTimeSec = layer.startTimeSec,
            endTimeSec = layer.endTimeSec,
            startX = layer.startX,
            startY = layer.startY,
            endX = layer.endX,
            endY = layer.endY,
            baseScale = layer.scale,
            baseFlipped = layer.flippedHorizontal,
            basePose = layer.pose,
            baseHandPose = com.example.model.ChromaHandPose.NEUTRAL,
            baseSpeaking = layer.isSpeaking,
            smoothMotion = layer.smoothMotion,
            keyframes = layer.activityKeyframes,
            timeSec = timeSec,
            baseRotationDeg = layer.rotationDeg,
            baseEmotion = layer.emotion,
            baseEyeBlink = layer.eyeBlink,
            baseEyeGazeX = layer.eyeGazeX,
            baseEyeGazeY = layer.eyeGazeY,
            baseEyebrowRaise = layer.eyebrowRaise,
            baseEyebrowTiltDeg = layer.eyebrowTiltDeg,
            baseHeadTiltDeg = layer.headTiltDeg,
            baseFlippedVertical = layer.flippedVertical,
            baseIkOffsets = layer.ikOffsets
        )

        val animState = VideoFrameExtractor.evaluateAnimation(layer.animation, animTimeSec - layer.startTimeSec)
        val effTime = animTimeSec * layer.speed.coerceIn(0.25f, 3.0f)
        val scaredJitterX = if (eval.pose == CharacterPose.SCARED) sin(effTime * 28f) * 3.5f else 0f
        val posX = (eval.x + animState.offsetXNorm) * stageWidth + scaredJitterX
        val posY = (eval.y + animState.offsetYNorm) * stageHeight
        val isMoving = (eval.isMoving || eval.pose == CharacterPose.WALK || eval.pose == CharacterPose.RUN) &&
            eval.pose != CharacterPose.SEATED_PADMASANA &&
            eval.pose != CharacterPose.SLEEP &&
            template.silhouette != GenderSilhouette.SPECTRAL

        val baseScale = (minOf(stageWidth, stageHeight) / 480f) * eval.scale * animState.scaleMul
        val talkActive = eval.isSpeaking || eval.pose == CharacterPose.TALK || eval.pose == CharacterPose.LAUGH || eval.speakEnergy > 0.02f
        val speakEnergy = when {
            eval.speakEnergy > 0.02f -> eval.speakEnergy.coerceIn(0f, 1f)
            eval.pose == CharacterPose.LAUGH -> (0.55f + 0.42f * abs(sin(effTime * 11f))).coerceIn(0f, 1f)
            talkActive && audioAmplitude > 0.02f -> audioAmplitude.coerceIn(0f, 1f)
            talkActive -> (0.28f + 0.62f * abs(sin(effTime * 12f))).coerceIn(0f, 1f)
            else -> 0f
        }

        val walkSpeed = when (eval.pose) {
            CharacterPose.RUN -> 13.0f
            CharacterPose.WALK -> 6.5f
            CharacterPose.DANCE -> 7.5f
            else -> 6.5f
        }
        val walkPhase = if (isMoving || eval.pose == CharacterPose.DANCE) effTime * walkSpeed else 0f
        val walkBob = when (eval.pose) {
            CharacterPose.JUMP -> -34f - abs(sin(effTime * 4.5f)) * 18f
            CharacterPose.DANCE -> abs(sin(effTime * 7.5f)) * -9f
            CharacterPose.FALL -> 38f
            CharacterPose.SLEEP -> 62f
            CharacterPose.LAUGH -> sin(effTime * 12f) * 3.5f
            CharacterPose.CRY -> sin(effTime * 9f) * 2.5f
            CharacterPose.DRIVING_PUSHING -> sin(effTime * 16f) * 1.6f
            CharacterPose.RUN -> abs(sin(walkPhase)) * -9f
            CharacterPose.WALK -> abs(sin(walkPhase)) * -4.5f
            else -> if (isMoving) abs(sin(walkPhase)) * -5f else 0f
        } + eval.ikOffsets.torsoDy * 24f
        val spectralFloat = if (template.silhouette == GenderSilhouette.SPECTRAL) {
            sin(effTime * 3.2f) * 12f
        } else 0f
        val breathBob = sin(effTime * 2.0f) * 1.2f

        val bodyTilt = eval.rotationDeg + when (eval.pose) {
            CharacterPose.RUN -> 11f
            CharacterPose.WALK -> 3f
            CharacterPose.DRIVING_PUSHING -> 14f
            CharacterPose.FALL -> -62f
            CharacterPose.SLEEP -> -88f
            CharacterPose.PUNCH -> 12f
            CharacterPose.KICK -> -12f
            CharacterPose.LAUGH -> -7f + sin(effTime * 10f) * 5f
            CharacterPose.CRY -> 8f
            CharacterPose.THINKING -> 4f
            CharacterPose.JUMP -> 6f
            CharacterPose.DANCE -> sin(effTime * 3.8f) * 8f
            else -> 0f
        }

        val activeEmotion = when (eval.pose) {
            CharacterPose.ANGRY_POSE -> CharacterEmotion.ANGRY
            CharacterPose.LAUGH -> CharacterEmotion.HAPPY
            CharacterPose.CRY -> CharacterEmotion.SAD
            CharacterPose.SCARED -> CharacterEmotion.SURPRISED
            else -> eval.emotion
        }
        val alphaInt = (layer.opacity * animState.alphaMul * 255f).toInt().coerceIn(0, 255)
        val scaleX = if (eval.flipped) -baseScale else baseScale
        val scaleY = if (eval.flippedVertical) -baseScale else baseScale

        val savedLayer = if (alphaInt < 252) {
            canvas.saveLayerAlpha(0f, 0f, stageWidth, stageHeight, alphaInt)
        } else {
            canvas.save()
        }
        canvas.translate(posX + eval.ikOffsets.torsoDx * 24f * baseScale, posY + (walkBob + spectralFloat + breathBob) * baseScale)
        canvas.scale(scaleX, scaleY)
        canvas.rotate(bodyTilt)

        if (template.silhouette != GenderSilhouette.SPECTRAL) {
            val shadowY = if (eval.pose == CharacterPose.SEATED_PADMASANA) 22f else 98f
            fillPaint.color = Color.argb(65, 0, 0, 0)
            canvas.drawOval(RectF(-38f, shadowY - 7f, 38f, shadowY + 7f), fillPaint)
        }

        drawCharacterRig(
            canvas = canvas,
            template = template,
            layer = layer,
            pose = eval.pose,
            emotion = activeEmotion,
            timeSec = effTime,
            walkPhase = walkPhase,
            isMoving = isMoving,
            speakEnergy = speakEnergy,
            isTalking = talkActive,
            eval = eval,
            autoBlinkEnabled = layer.autoBlinkEnabled
        )

        canvas.restoreToCount(savedLayer)

        if (isSelected) {
            ChromaToonsSpriteRig.drawSelectionBox(canvas, posX, posY, baseScale, stageWidth, stageHeight)
        }
    }

    private fun drawCharacterRig(
        canvas: Canvas,
        template: CharacterTemplate,
        layer: CharacterLayer,
        pose: CharacterPose,
        emotion: CharacterEmotion,
        timeSec: Float,
        walkPhase: Float,
        isMoving: Boolean,
        speakEnergy: Float,
        isTalking: Boolean,
        eval: EvaluatedTransform,
        autoBlinkEnabled: Boolean
    ) {
        val skin = template.skinColorHex.toInt()
        val outfit1 = template.outfitPrimaryHex.toInt()
        val outfit2 = template.outfitSecondaryHex.toInt()
        val accent = template.accentColorHex.toInt()
        val hair = template.hairColorHex.toInt()
        val ik = eval.ikOffsets

        val shoulderHalfW = when (template.silhouette) {
            GenderSilhouette.MUSCULAR_GIANT -> 36f
            GenderSilhouette.FEMININE -> 23f
            GenderSilhouette.SLENDER_MYSTIC -> 25f
            GenderSilhouette.ROBOTIC -> 32f
            else -> 29f
        }
        val waistHalfW = when (template.silhouette) {
            GenderSilhouette.MUSCULAR_GIANT -> 26f
            GenderSilhouette.FEMININE -> 17f
            else -> 22f
        }

        val legAmplitude = if (pose == CharacterPose.RUN) 38f else 22f
        val leftLegSwing = when {
            pose == CharacterPose.KICK -> -58f
            pose == CharacterPose.JUMP -> 26f
            pose == CharacterPose.SCARED -> sin(timeSec * 24f) * 7f
            pose == CharacterPose.DRIVING_PUSHING -> -16f
            isMoving -> sin(walkPhase) * legAmplitude
            else -> 0f
        } + ik.leftFootDx * 44f + ik.leftKneeDx * 22f

        val rightLegSwing = when {
            pose == CharacterPose.KICK -> 12f
            pose == CharacterPose.JUMP -> -26f
            pose == CharacterPose.SCARED -> -sin(timeSec * 24f) * 7f
            pose == CharacterPose.DRIVING_PUSHING -> 16f
            isMoving -> -sin(walkPhase) * legAmplitude
            else -> 0f
        } + ik.rightFootDx * 44f + ik.rightKneeDx * 22f

        val gestureWave = if (speakEnergy > 0.04f || pose == CharacterPose.TALK) {
            sin(timeSec * 8.5f) * (10f + speakEnergy * 26f)
        } else if (pose == CharacterPose.STANDING) {
            0f
        } else {
            sin(timeSec * 2.1f) * 3f
        }
        val armAmplitude = if (pose == CharacterPose.RUN) 36f else 18f
        val leftArmAngle = when {
            isMoving -> -sin(walkPhase) * armAmplitude + 10f
            pose == CharacterPose.JUMP -> 132f
            pose == CharacterPose.WAVE -> 18f
            pose == CharacterPose.POINT -> 10f
            pose == CharacterPose.LAUGH -> 30f + sin(timeSec * 10f) * 14f
            pose == CharacterPose.CRY -> 126f
            pose == CharacterPose.THINKING -> 12f
            pose == CharacterPose.SCARED -> 118f
            pose == CharacterPose.DRIVING_PUSHING -> -64f
            pose == CharacterPose.DANCE -> 28f + sin(timeSec * 7.5f) * 26f
            speakEnergy > 0.04f || pose == CharacterPose.TALK -> 10f + gestureWave * 0.50f
            pose == CharacterPose.STANDING -> 6f
            else -> 12f + gestureWave * 0.45f
        } + ik.leftHandDx * 55f + ik.leftElbowDx * 30f

        val rightArmAngle = when {
            pose == CharacterPose.SEATED_PADMASANA -> -18f - gestureWave * 0.2f
            isMoving -> sin(walkPhase) * armAmplitude - 10f
            pose == CharacterPose.JUMP -> -132f
            pose == CharacterPose.WAVE -> -138f + sin(timeSec * 9f) * 24f
            pose == CharacterPose.POINT -> -86f
            pose == CharacterPose.LAUGH -> -30f - sin(timeSec * 10f) * 14f
            pose == CharacterPose.CRY -> -126f
            pose == CharacterPose.THINKING -> -118f
            pose == CharacterPose.SCARED -> -118f
            pose == CharacterPose.DRIVING_PUSHING -> -68f
            pose == CharacterPose.DANCE -> -28f - sin(timeSec * 7.5f) * 26f
            pose == CharacterPose.PUNCH -> -78f
            speakEnergy > 0.04f || pose == CharacterPose.TALK -> -14f - gestureWave
            pose == CharacterPose.STANDING -> -6f
            else -> -16f - gestureWave
        } + ik.rightHandDx * 55f + ik.rightElbowDx * 30f

        // 1. CAPE / BACK DRAPE
        if (template.outfit == OutfitStyle.ROYAL_ARMOR_CAPE) {
            fillPaint.color = outfit2
            val capePath = Path().apply {
                moveTo(-shoulderHalfW, -84f)
                lineTo(shoulderHalfW, -84f)
                lineTo(shoulderHalfW + 18f, 68f)
                quadTo(0f, 82f, -shoulderHalfW - 18f, 68f)
                close()
            }
            canvas.drawPath(capePath, fillPaint)
        }

        // 2. LEGS / LOWER BODY
        if (template.silhouette == GenderSilhouette.SPECTRAL) {
            drawSpectralShroud(canvas, outfit1, outfit2, timeSec)
        } else if (pose == CharacterPose.SEATED_PADMASANA) {
            drawPadmasanaLegs(canvas, skin, outfit1, outfit2, template.outfit)
        } else {
            drawStandingLegs(canvas, skin, outfit1, outfit2, template.outfit, leftLegSwing, rightLegSwing)
        }

        // 3. BACK ARM
        canvas.save()
        canvas.translate(-shoulderHalfW + ik.leftElbowDx * 6f, -80f + ik.leftElbowDy * 6f)
        canvas.rotate(leftArmAngle)
        drawArm(canvas, skin, outfit1, outfit2, template.outfit, isRobot = template.silhouette == GenderSilhouette.ROBOTIC, isSkeleton = template.outfit == OutfitStyle.SKELETON_BONES)
        canvas.restore()

        // 4. TORSO
        if (template.silhouette != GenderSilhouette.SPECTRAL) {
            drawTorso(canvas, template, shoulderHalfW, waistHalfW, skin, outfit1, outfit2, accent)
        }

        // 5. NECK & HEAD PIVOT
        if (template.silhouette != GenderSilhouette.SPECTRAL) {
            fillPaint.color = darkenColor(skin, 0.90f)
            canvas.drawRoundRect(RectF(-9f, -112f, 9f, -86f), 5f, 5f, fillPaint)
        }

        val headTilt = eval.headTiltDeg + when {
            pose == CharacterPose.LAUGH -> -7f + sin(timeSec * 12f) * 5f
            pose == CharacterPose.CRY -> 10f
            pose == CharacterPose.THINKING -> 8f
            speakEnergy > 0.04f || isTalking -> sin(timeSec * 7f) * (2.5f + speakEnergy * 4.5f)
            else -> sin(timeSec * 1.8f) * 1.5f
        }
        canvas.save()
        canvas.translate(ik.headDx * 22f, -104f + ik.headDy * 22f)
        canvas.rotate(headTilt)
        drawHeadAssembly(
            canvas = canvas,
            template = template,
            layer = layer,
            pose = pose,
            emotion = emotion,
            timeSec = timeSec,
            speakEnergy = speakEnergy,
            skin = skin,
            hair = hair,
            outfit1 = outfit1,
            outfit2 = outfit2,
            accent = accent,
            eval = eval,
            autoBlinkEnabled = autoBlinkEnabled
        )
        canvas.restore()

        // 6. FRONT ARM + PROP
        canvas.save()
        canvas.translate(shoulderHalfW + ik.rightElbowDx * 6f, -80f + ik.rightElbowDy * 6f)
        canvas.rotate(rightArmAngle)
        drawArm(canvas, skin, outfit1, outfit2, template.outfit, isRobot = template.silhouette == GenderSilhouette.ROBOTIC, isSkeleton = template.outfit == OutfitStyle.SKELETON_BONES)
        if (template.prop != CharacterPropType.NONE) {
            canvas.save()
            canvas.translate(0f, 62f)
            drawProp(canvas, template.prop, accent, outfit2)
            canvas.restore()
        }
        canvas.restore()
    }

    private fun drawStandingLegs(
        canvas: Canvas,
        skin: Int,
        outfit1: Int,
        outfit2: Int,
        outfitStyle: OutfitStyle,
        leftAngle: Float,
        rightAngle: Float
    ) {
        val isSkirtOrSaree = outfitStyle == OutfitStyle.SAREE_DRAPE ||
            outfitStyle == OutfitStyle.LEHENGA_DULHAN ||
            outfitStyle == OutfitStyle.QUEEN_LEHENGA ||
            outfitStyle == OutfitStyle.SAFFRON_ROBE ||
            outfitStyle == OutfitStyle.MONK_ROBE ||
            outfitStyle == OutfitStyle.JUDGE_GOWN

        if (isSkirtOrSaree) {
            drawSingleLeg(canvas, -11f, 0f, leftAngle * 0.4f, skin, outfit1, true)
            drawSingleLeg(canvas, 11f, 0f, rightAngle * 0.4f, skin, outfit1, true)
            fillPaint.color = outfit1
            val skirt = Path().apply {
                moveTo(-20f, -4f)
                lineTo(20f, -4f)
                lineTo(31f, 78f)
                quadTo(0f, 84f, -31f, 78f)
                close()
            }
            canvas.drawPath(skirt, fillPaint)
            fillPaint.color = outfit2
            canvas.drawRect(-30f, 68f, 30f, 78f, fillPaint)
        } else {
            val legColor = when (outfitStyle) {
                OutfitStyle.DHOTI_GAMCHA -> outfit1
                OutfitStyle.SKELETON_BONES -> Color.parseColor("#ECE6D8")
                OutfitStyle.ROBOT_CHASSIS -> Color.parseColor("#4A5A70")
                OutfitStyle.POLICE_KHAKI -> outfit2
                OutfitStyle.ARMY_CAMO -> outfit1
                else -> darkenColor(outfit1, 0.78f)
            }
            drawSingleLeg(canvas, -12f, 0f, leftAngle, skin, legColor, outfitStyle == OutfitStyle.SKELETON_BONES)
            drawSingleLeg(canvas, 12f, 0f, rightAngle, skin, legColor, outfitStyle == OutfitStyle.SKELETON_BONES)
        }
    }

    private fun drawSingleLeg(
        canvas: Canvas,
        hipX: Float,
        hipY: Float,
        angleDeg: Float,
        skin: Int,
        pantColor: Int,
        isThinBone: Boolean
    ) {
        canvas.save()
        canvas.translate(hipX, hipY)
        canvas.rotate(angleDeg)
        val w = if (isThinBone) 5f else 9f
        fillPaint.color = pantColor
        canvas.drawRoundRect(RectF(-w, -4f, w, 78f), w, w, fillPaint)
        fillPaint.color = if (isThinBone) pantColor else Color.parseColor("#3B2820")
        canvas.drawRoundRect(RectF(-w - 1f, 74f, w + 9f, 88f), 6f, 6f, fillPaint)
        canvas.restore()
    }

    private fun drawPadmasanaLegs(
        canvas: Canvas,
        skin: Int,
        outfit1: Int,
        outfit2: Int,
        outfitStyle: OutfitStyle
    ) {
        val legColor = if (outfitStyle == OutfitStyle.SAFFRON_ROBE || outfitStyle == OutfitStyle.MONK_ROBE) outfit1 else outfit2
        fillPaint.color = legColor
        canvas.drawRoundRect(RectF(-46f, -6f, 46f, 18f), 12f, 12f, fillPaint)
        fillPaint.color = darkenColor(legColor, 0.85f)
        canvas.drawRoundRect(RectF(-38f, 4f, 38f, 22f), 10f, 10f, fillPaint)
        fillPaint.color = skin
        canvas.drawOval(RectF(-34f, 6f, -16f, 19f), fillPaint)
        canvas.drawOval(RectF(16f, 6f, 34f, 19f), fillPaint)
    }

    private fun drawSpectralShroud(canvas: Canvas, primary: Int, secondary: Int, timeSec: Float) {
        val wave = sin(timeSec * 5f) * 6f
        fillPaint.color = Color.argb(215, Color.red(primary), Color.green(primary), Color.blue(primary))
        val path = Path().apply {
            moveTo(-28f, -84f)
            lineTo(28f, -84f)
            lineTo(38f, 75f)
            quadTo(20f, 92f + wave, 0f, 74f)
            quadTo(-20f, 58f - wave, -38f, 78f)
            close()
        }
        canvas.drawPath(path, fillPaint)
        strokePaint.color = secondary
        strokePaint.strokeWidth = 2.5f
        canvas.drawPath(path, strokePaint)
    }

    private fun drawArm(
        canvas: Canvas,
        skin: Int,
        outfit1: Int,
        outfit2: Int,
        outfitStyle: OutfitStyle,
        isRobot: Boolean,
        isSkeleton: Boolean
    ) {
        val sleeveColor = when {
            isSkeleton -> Color.parseColor("#ECE6D8")
            isRobot -> Color.parseColor("#6C7E94")
            outfitStyle == OutfitStyle.DHOTI_GAMCHA || outfitStyle == OutfitStyle.SAFFRON_ROBE -> skin
            else -> outfit1
        }
        val armW = if (isSkeleton) 4.5f else 7.5f
        fillPaint.color = sleeveColor
        canvas.drawRoundRect(RectF(-armW, -4f, armW, 56f), armW, armW, fillPaint)

        if (outfitStyle == OutfitStyle.DHOTI_GAMCHA || outfitStyle == OutfitStyle.SAFFRON_ROBE) {
            fillPaint.color = outfit1
            canvas.drawRoundRect(RectF(-armW - 1f, -4f, armW + 1f, 18f), 6f, 6f, fillPaint)
        }

        fillPaint.color = if (isRobot) outfit2 else if (isSkeleton) sleeveColor else skin
        canvas.drawCircle(0f, 60f, if (isSkeleton) 6f else 8f, fillPaint)
    }

    private fun drawTorso(
        canvas: Canvas,
        template: CharacterTemplate,
        shoulderW: Float,
        waistW: Float,
        skin: Int,
        outfit1: Int,
        outfit2: Int,
        accent: Int
    ) {
        val torsoPath = Path().apply {
            moveTo(-shoulderW, -88f)
            lineTo(shoulderW, -88f)
            lineTo(waistW, 4f)
            lineTo(-waistW, 4f)
            close()
        }

        when (template.outfit) {
            OutfitStyle.SKELETON_BONES -> {
                fillPaint.color = Color.parseColor("#181A22")
                canvas.drawPath(torsoPath, fillPaint)
                fillPaint.color = Color.parseColor("#ECE6D8")
                canvas.drawRect(-3f, -86f, 3f, 2f, fillPaint)
                for (ry in listOf(-74f, -60f, -46f, -32f)) {
                    canvas.drawRoundRect(RectF(-20f, ry - 4f, 20f, ry + 4f), 4f, 4f, fillPaint)
                }
            }
            OutfitStyle.ROBOT_CHASSIS -> {
                fillPaint.color = outfit1
                canvas.drawRoundRect(RectF(-shoulderW, -88f, shoulderW, 4f), 10f, 10f, fillPaint)
                strokePaint.color = outfit2
                strokePaint.strokeWidth = 3f
                canvas.drawRoundRect(RectF(-shoulderW + 4f, -84f, shoulderW - 4f, 0f), 8f, 8f, strokePaint)
                fillPaint.color = accent
                canvas.drawCircle(0f, -54f, 10f, fillPaint)
                fillPaint.color = Color.WHITE
                canvas.drawCircle(0f, -54f, 4f, fillPaint)
            }
            else -> {
                fillPaint.color = outfit1
                canvas.drawPath(torsoPath, fillPaint)
            }
        }

        when (template.outfit) {
            OutfitStyle.DHOTI_GAMCHA -> {
                fillPaint.color = outfit2
                val gamcha = Path().apply {
                    moveTo(-shoulderW + 4f, -88f)
                    lineTo(-shoulderW + 17f, -88f)
                    lineTo(8f, 6f)
                    lineTo(-6f, 6f)
                    close()
                }
                canvas.drawPath(gamcha, fillPaint)
            }
            OutfitStyle.SAREE_DRAPE, OutfitStyle.QUEEN_LEHENGA, OutfitStyle.LEHENGA_DULHAN -> {
                fillPaint.color = outfit2
                val pallu = Path().apply {
                    moveTo(-shoulderW + 2f, -88f)
                    lineTo(-shoulderW + 15f, -88f)
                    lineTo(waistW, 2f)
                    lineTo(waistW - 14f, 2f)
                    close()
                }
                canvas.drawPath(pallu, fillPaint)
                strokePaint.color = accent
                strokePaint.strokeWidth = 3f
                canvas.drawArc(RectF(-12f, -92f, 12f, -74f), 10f, 160f, false, strokePaint)
            }
            OutfitStyle.ROYAL_ARMOR_CAPE, OutfitStyle.RAKSHAS_ARMOR -> {
                strokePaint.color = accent
                strokePaint.strokeWidth = 4f
                canvas.drawArc(RectF(-18f, -90f, 18f, -60f), 15f, 150f, false, strokePaint)
                fillPaint.color = outfit2
                canvas.drawRect(-waistW, -12f, waistW, 2f, fillPaint)
                fillPaint.color = accent
                canvas.drawCircle(0f, -5f, 6f, fillPaint)
            }
            OutfitStyle.DOCTOR_COAT -> {
                fillPaint.color = outfit2
                canvas.drawRect(-7f, -88f, 7f, -20f, fillPaint)
                strokePaint.color = Color.parseColor("#2A3042")
                strokePaint.strokeWidth = 3f
                canvas.drawArc(RectF(-15f, -92f, 15f, -52f), 0f, 180f, false, strokePaint)
                fillPaint.color = accent
                canvas.drawCircle(0f, -52f, 5f, fillPaint)
            }
            OutfitStyle.CORPORATE_SUIT, OutfitStyle.JUDGE_GOWN -> {
                fillPaint.color = Color.WHITE
                val vNeck = Path().apply {
                    moveTo(-10f, -88f)
                    lineTo(10f, -88f)
                    lineTo(0f, -56f)
                    close()
                }
                canvas.drawPath(vNeck, fillPaint)
                fillPaint.color = accent
                canvas.drawRect(-3f, -82f, 3f, -45f, fillPaint)
            }
            OutfitStyle.POLICE_KHAKI, OutfitStyle.ARMY_CAMO -> {
                fillPaint.color = Color.parseColor("#2B1F18")
                canvas.drawRect(-waistW, -10f, waistW, 0f, fillPaint)
                fillPaint.color = accent
                canvas.drawRect(-6f, -10f, 6f, 0f, fillPaint)
                canvas.drawRect(-shoulderW + 2f, -88f, -shoulderW + 12f, -82f, fillPaint)
                canvas.drawRect(shoulderW - 12f, -88f, shoulderW - 2f, -82f, fillPaint)
            }
            OutfitStyle.ENGINEER_VEST -> {
                fillPaint.color = outfit2
                canvas.drawRect(-shoulderW + 3f, -86f, -4f, -4f, fillPaint)
                canvas.drawRect(4f, -86f, shoulderW - 3f, -4f, fillPaint)
                fillPaint.color = Color.WHITE
                canvas.drawRect(-shoulderW + 3f, -34f, shoulderW - 3f, -26f, fillPaint)
            }
            OutfitStyle.SAFFRON_ROBE, OutfitStyle.MONK_ROBE -> {
                fillPaint.color = skin
                canvas.drawArc(RectF(-4f, -92f, shoulderW, -64f), 180f, 180f, true, fillPaint)
                strokePaint.color = Color.parseColor("#5C3A21")
                strokePaint.strokeWidth = 3f
                canvas.drawArc(RectF(-15f, -92f, 15f, -66f), 10f, 160f, false, strokePaint)
            }
            else -> {
                fillPaint.color = outfit2
                canvas.drawRect(-waistW, -8f, waistW, 0f, fillPaint)
            }
        }
    }

    private fun drawHeadAssembly(
        canvas: Canvas,
        template: CharacterTemplate,
        layer: CharacterLayer,
        pose: CharacterPose,
        emotion: CharacterEmotion,
        timeSec: Float,
        speakEnergy: Float,
        skin: Int,
        hair: Int,
        outfit1: Int,
        outfit2: Int,
        accent: Int,
        eval: EvaluatedTransform,
        autoBlinkEnabled: Boolean
    ) {
        val headCy = -32f
        val headRx = if (template.silhouette == GenderSilhouette.ROBOTIC) 28f else 27f
        val headRy = 30f

        if (template.silhouette == GenderSilhouette.FEMININE || template.headwear == HeadwearStyle.WITCH_DISHEVELED) {
            fillPaint.color = hair
            canvas.drawRoundRect(
                RectF(-headRx - 6f, headCy - 18f, headRx + 6f, headCy + 42f),
                16f, 16f, fillPaint
            )
        }

        if (template.silhouette != GenderSilhouette.SPECTRAL && template.silhouette != GenderSilhouette.ROBOTIC) {
            fillPaint.color = darkenColor(skin, 0.92f)
            canvas.drawOval(RectF(-headRx - 5f, headCy - 4f, -headRx + 3f, headCy + 10f), fillPaint)
            canvas.drawOval(RectF(headRx - 3f, headCy - 4f, headRx + 5f, headCy + 10f), fillPaint)
        }

        fillPaint.color = skin
        if (template.silhouette == GenderSilhouette.ROBOTIC) {
            canvas.drawRoundRect(RectF(-headRx, headCy - headRy, headRx, headCy + headRy), 14f, 14f, fillPaint)
        } else {
            canvas.drawOval(RectF(-headRx, headCy - headRy, headRx, headCy + headRy), fillPaint)
        }

        if (template.headwear != HeadwearStyle.MONK_SHAVED &&
            template.headwear != HeadwearStyle.GHOST_DRAPE &&
            template.silhouette != GenderSilhouette.ROBOTIC &&
            template.outfit != OutfitStyle.SKELETON_BONES
        ) {
            fillPaint.color = hair
            canvas.drawArc(
                RectF(-headRx, headCy - headRy - 2f, headRx, headCy + 4f),
                180f, 180f, true, fillPaint
            )
        }

        if (template.hasTilak) {
            fillPaint.color = Color.parseColor("#FF5722")
            canvas.drawRoundRect(RectF(-2.5f, headCy - 20f, 2.5f, headCy - 8f), 2f, 2f, fillPaint)
        }
        if (template.hasBindi) {
            fillPaint.color = Color.parseColor("#D90429")
            canvas.drawCircle(0f, headCy - 12f, 3.2f, fillPaint)
        }

        val blinkPhase = timeSec % 3.4f
        val voiceMicroBlink = speakEnergy > 0.42f && ((timeSec * 3.1f) % 4.0f) > 3.84f
        val autoBlink = autoBlinkEnabled && (blinkPhase > 3.26f || voiceMicroBlink)
        val isBlinking = pose == CharacterPose.SLEEP || eval.eyeBlink > 0.55f || autoBlink
        val eyeY = headCy - 4f
        val eyeOffsetX = 10.5f
        val gazeX = eval.eyeGazeX.coerceIn(-1f, 1f) * 2.2f
        val gazeY = eval.eyeGazeY.coerceIn(-1f, 1f) * 2.0f

        if (template.silhouette == GenderSilhouette.ROBOTIC) {
            fillPaint.color = Color.parseColor("#11131A")
            canvas.drawRoundRect(RectF(-20f, eyeY - 7f, 20f, eyeY + 7f), 6f, 6f, fillPaint)
            fillPaint.color = accent
            if (!isBlinking) {
                canvas.drawCircle(-eyeOffsetX + gazeX, eyeY + gazeY, 4f, fillPaint)
                canvas.drawCircle(eyeOffsetX + gazeX, eyeY + gazeY, 4f, fillPaint)
            } else {
                canvas.drawRect(-14f, eyeY - 1f, -6f, eyeY + 1f, fillPaint)
                canvas.drawRect(6f, eyeY - 1f, 14f, eyeY + 1f, fillPaint)
            }
        } else if (template.outfit == OutfitStyle.SKELETON_BONES) {
            fillPaint.color = Color.parseColor("#181A22")
            canvas.drawCircle(-eyeOffsetX, eyeY, 6.5f, fillPaint)
            canvas.drawCircle(eyeOffsetX, eyeY, 6.5f, fillPaint)
            fillPaint.color = accent
            canvas.drawCircle(-eyeOffsetX + gazeX * 0.6f, eyeY + gazeY * 0.6f, 2f, fillPaint)
            canvas.drawCircle(eyeOffsetX + gazeX * 0.6f, eyeY + gazeY * 0.6f, 2f, fillPaint)
        } else {
            if (isBlinking) {
                strokePaint.color = Color.parseColor("#1E1916")
                strokePaint.strokeWidth = 2.4f
                canvas.drawLine(-eyeOffsetX - 5f, eyeY, -eyeOffsetX + 5f, eyeY, strokePaint)
                canvas.drawLine(eyeOffsetX - 5f, eyeY, eyeOffsetX + 5f, eyeY, strokePaint)
            } else {
                fillPaint.color = Color.WHITE
                val eyeRadius = if (emotion == CharacterEmotion.SURPRISED) 6.2f else 5.0f
                canvas.drawCircle(-eyeOffsetX, eyeY, eyeRadius, fillPaint)
                canvas.drawCircle(eyeOffsetX, eyeY, eyeRadius, fillPaint)
                fillPaint.color = if (template.silhouette == GenderSilhouette.SPECTRAL) accent else Color.parseColor("#1D1714")
                val pupilRadius = if (emotion == CharacterEmotion.SURPRISED) 2.2f else 2.8f
                canvas.drawCircle(-eyeOffsetX + gazeX, eyeY + gazeY, pupilRadius, fillPaint)
                canvas.drawCircle(eyeOffsetX + gazeX, eyeY + gazeY, pupilRadius, fillPaint)
            }
        }

        // Tears for CRY pose
        if (pose == CharacterPose.CRY) {
            fillPaint.color = Color.parseColor("#64B5F6")
            val tearOffset = (timeSec * 14f) % 10f
            canvas.drawCircle(-eyeOffsetX, eyeY + 6f + tearOffset, 2.2f, fillPaint)
            canvas.drawCircle(eyeOffsetX, eyeY + 6f + tearOffset, 2.2f, fillPaint)
        }

        strokePaint.color = hair
        strokePaint.strokeWidth = 2.6f
        val browY = eyeY - 8f - eval.eyebrowRaise.coerceIn(-0.6f, 1.2f) * 5.5f
        val browTiltDy = sin(eval.eyebrowTiltDeg.coerceIn(-35f, 35f) * PI / 180.0).toFloat() * 4.5f
        when (emotion) {
            CharacterEmotion.ANGRY -> {
                canvas.drawLine(-16f, browY - 3f - browTiltDy, -5f, browY + 2f + browTiltDy, strokePaint)
                canvas.drawLine(5f, browY + 2f + browTiltDy, 16f, browY - 3f - browTiltDy, strokePaint)
            }
            CharacterEmotion.SAD -> {
                canvas.drawLine(-16f, browY + 2f - browTiltDy, -5f, browY - 3f + browTiltDy, strokePaint)
                canvas.drawLine(5f, browY - 3f + browTiltDy, 16f, browY + 2f - browTiltDy, strokePaint)
            }
            CharacterEmotion.SURPRISED -> {
                canvas.drawArc(RectF(-16f, browY - 8f, -5f, browY), 190f, 160f, false, strokePaint)
                canvas.drawArc(RectF(5f, browY - 8f, 16f, browY), 190f, 160f, false, strokePaint)
            }
            else -> {
                canvas.drawLine(-16f, browY - browTiltDy, -5f, browY - 1f + browTiltDy, strokePaint)
                canvas.drawLine(5f, browY - 1f + browTiltDy, 16f, browY - browTiltDy, strokePaint)
            }
        }

        if (template.silhouette != GenderSilhouette.ROBOTIC) {
            strokePaint.color = darkenColor(skin, 0.72f)
            strokePaint.strokeWidth = 2f
            canvas.drawLine(0f, headCy - 1f, 2f, headCy + 6f, strokePaint)
        }

        if (template.hasGlasses) {
            strokePaint.color = Color.parseColor("#222633")
            strokePaint.strokeWidth = 2.2f
            canvas.drawCircle(-eyeOffsetX, eyeY, 8f, strokePaint)
            canvas.drawCircle(eyeOffsetX, eyeY, 8f, strokePaint)
            canvas.drawLine(-2.5f, eyeY, 2.5f, eyeY, strokePaint)
        }

        drawFacialHair(canvas, template.facialHair, hair, headCy)

        // Lip-sync Mouth with user's calibration (mouthOffsetX/Y, mouthWidthScale/HeightScale)
        val mCx = layer.mouthOffsetX.coerceIn(-0.4f, 0.4f) * (headRx * 2f)
        val mCy = headCy + 15f + layer.mouthOffsetY.coerceIn(-0.4f, 0.4f) * (headRy * 2f)
        val mHalfW = 10f * layer.mouthWidthScale.coerceIn(0.4f, 2.2f)
        val mHalfH = 7f * layer.mouthHeightScale.coerceIn(0.4f, 2.2f)
        val mouthRect = RectF(mCx - mHalfW, mCy - mHalfH, mCx + mHalfW, mCy + mHalfH)

        val activeViseme = if (pose == CharacterPose.LAUGH && eval.viseme == MouthViseme.NEUTRAL) {
            if (sin(timeSec * 12f) > 0f) MouthViseme.WIDE_OPEN else MouthViseme.E_SMILE
        } else eval.viseme

        if (activeViseme != MouthViseme.NEUTRAL || speakEnergy > 0.04f) {
            val resolved = if (activeViseme != MouthViseme.NEUTRAL) {
                activeViseme
            } else {
                when {
                    speakEnergy > 0.62f -> MouthViseme.WIDE_OPEN
                    speakEnergy > 0.34f -> MouthViseme.O_ROUND
                    speakEnergy > 0.12f -> MouthViseme.SMALL_OPEN
                    else -> MouthViseme.CLOSED
                }
            }
            ChromaToonsSpriteRig.drawProceduralMouthViseme(
                canvas = canvas,
                rect = mouthRect,
                viseme = resolved,
                speakEnergy = speakEnergy,
                emotion = emotion,
                mouthColor = Color.parseColor("#6B1422")
            )
        } else {
            strokePaint.color = Color.parseColor("#5C1E26")
            strokePaint.strokeWidth = 2.5f
            when (emotion) {
                CharacterEmotion.HAPPY -> {
                    canvas.drawArc(RectF(mCx - mHalfW * 0.9f, mCy - 5f, mCx + mHalfW * 0.9f, mCy + 6f), 10f, 160f, false, strokePaint)
                }
                CharacterEmotion.SAD -> {
                    canvas.drawArc(RectF(mCx - mHalfW * 0.8f, mCy, mCx + mHalfW * 0.8f, mCy + 9f), 195f, 150f, false, strokePaint)
                }
                CharacterEmotion.ANGRY -> {
                    canvas.drawLine(mCx - mHalfW * 0.8f, mCy + 2f, mCx + mHalfW * 0.8f, mCy - 1f, strokePaint)
                }
                CharacterEmotion.SURPRISED -> {
                    fillPaint.color = Color.parseColor("#6B1422")
                    canvas.drawCircle(mCx, mCy + 2f, 4.5f * layer.mouthWidthScale.coerceIn(0.6f, 1.5f), fillPaint)
                }
                else -> {
                    canvas.drawArc(RectF(mCx - mHalfW * 0.7f, mCy - 2f, mCx + mHalfW * 0.7f, mCy + 4f), 15f, 150f, false, strokePaint)
                }
            }
        }

        drawHeadwear(canvas, template.headwear, headCy, headRx, headRy, outfit1, outfit2, accent, hair)
    }

    private fun drawFacialHair(canvas: Canvas, style: FacialHairStyle, hairColor: Int, headCy: Float) {
        val my = headCy + 10f
        when (style) {
            FacialHairStyle.NONE -> Unit
            FacialHairStyle.VILLAGE_MUSTACHE -> {
                fillPaint.color = hairColor
                canvas.drawOval(RectF(-13f, my - 3f, 0f, my + 2.5f), fillPaint)
                canvas.drawOval(RectF(0f, my - 3f, 13f, my + 2.5f), fillPaint)
            }
            FacialHairStyle.HANDLEBAR_MUSTACHE, FacialHairStyle.ROYAL_MUSTACHE -> {
                strokePaint.color = hairColor
                strokePaint.strokeWidth = 3.5f
                val path = Path().apply {
                    moveTo(0f, my)
                    quadTo(-10f, my - 5f, -18f, my - 7f)
                    moveTo(0f, my)
                    quadTo(10f, my - 5f, 18f, my - 7f)
                }
                canvas.drawPath(path, strokePaint)
            }
            FacialHairStyle.GOATEE -> {
                fillPaint.color = hairColor
                canvas.drawOval(RectF(-9f, my - 2f, 9f, my + 2f), fillPaint)
                canvas.drawOval(RectF(-6f, headCy + 18f, 6f, headCy + 30f), fillPaint)
            }
            FacialHairStyle.FULL_BEARD -> {
                fillPaint.color = hairColor
                canvas.drawArc(RectF(-25f, headCy + 2f, 25f, headCy + 36f), 0f, 180f, true, fillPaint)
            }
            FacialHairStyle.RISHI_LONG_BEARD -> {
                fillPaint.color = hairColor
                val beard = Path().apply {
                    moveTo(-22f, headCy + 6f)
                    lineTo(22f, headCy + 6f)
                    quadTo(14f, headCy + 54f, 0f, headCy + 60f)
                    quadTo(-14f, headCy + 54f, -22f, headCy + 6f)
                    close()
                }
                canvas.drawPath(beard, fillPaint)
            }
            FacialHairStyle.FANGS_TUSKS -> {
                fillPaint.color = Color.WHITE
                val leftFang = Path().apply {
                    moveTo(-11f, headCy + 13f)
                    lineTo(-7f, headCy + 13f)
                    lineTo(-10f, headCy + 4f)
                    close()
                }
                val rightFang = Path().apply {
                    moveTo(11f, headCy + 13f)
                    lineTo(7f, headCy + 13f)
                    lineTo(10f, headCy + 4f)
                    close()
                }
                canvas.drawPath(leftFang, fillPaint)
                canvas.drawPath(rightFang, fillPaint)
            }
        }
    }

    private fun drawHeadwear(
        canvas: Canvas,
        style: HeadwearStyle,
        headCy: Float,
        headRx: Float,
        headRy: Float,
        outfit1: Int,
        outfit2: Int,
        accent: Int,
        hair: Int
    ) {
        val topY = headCy - headRy
        when (style) {
            HeadwearStyle.NONE, HeadwearStyle.MONK_SHAVED, HeadwearStyle.WITCH_DISHEVELED -> Unit
            HeadwearStyle.FARMER_PAGDI, HeadwearStyle.SARPANCH_TURBAN, HeadwearStyle.RAJASTHANI_SAFA -> {
                fillPaint.color = if (style == HeadwearStyle.FARMER_PAGDI) Color.parseColor("#F4F1EA") else outfit2
                canvas.drawRoundRect(RectF(-headRx - 6f, topY - 12f, headRx + 6f, topY + 12f), 14f, 14f, fillPaint)
                fillPaint.color = accent
                canvas.drawRoundRect(RectF(-headRx - 4f, topY - 2f, headRx + 4f, topY + 6f), 6f, 6f, fillPaint)
                if (style == HeadwearStyle.RAJASTHANI_SAFA) {
                    fillPaint.color = outfit2
                    canvas.drawRect(headRx - 2f, topY, headRx + 8f, headCy + 20f, fillPaint)
                }
            }
            HeadwearStyle.MARATHA_PHETA -> {
                fillPaint.color = outfit2
                canvas.drawRoundRect(RectF(-headRx - 7f, topY - 10f, headRx + 7f, topY + 12f), 14f, 14f, fillPaint)
                fillPaint.color = accent
                val fan = Path().apply {
                    moveTo(0f, topY - 8f)
                    lineTo(18f, topY - 26f)
                    lineTo(24f, topY - 8f)
                    close()
                }
                canvas.drawPath(fan, fillPaint)
            }
            HeadwearStyle.SIKH_TURBAN -> {
                fillPaint.color = outfit2
                val turban = Path().apply {
                    moveTo(-headRx - 4f, topY + 10f)
                    quadTo(-headRx - 2f, topY - 22f, 0f, topY - 24f)
                    quadTo(headRx + 2f, topY - 22f, headRx + 4f, topY + 10f)
                    close()
                }
                canvas.drawPath(turban, fillPaint)
                strokePaint.color = accent
                strokePaint.strokeWidth = 2f
                canvas.drawLine(-headRx, topY + 4f, 0f, topY - 14f, strokePaint)
                canvas.drawLine(headRx, topY + 4f, 0f, topY - 14f, strokePaint)
            }
            HeadwearStyle.ROYAL_CROWN_MUKUT -> {
                fillPaint.color = Color.parseColor("#FFB703")
                val crown = Path().apply {
                    moveTo(-22f, topY + 6f)
                    lineTo(-26f, topY - 18f)
                    lineTo(-12f, topY - 8f)
                    lineTo(0f, topY - 28f)
                    lineTo(12f, topY - 8f)
                    lineTo(26f, topY - 18f)
                    lineTo(22f, topY + 6f)
                    close()
                }
                canvas.drawPath(crown, fillPaint)
                fillPaint.color = Color.parseColor("#E63946")
                canvas.drawCircle(0f, topY - 10f, 4f, fillPaint)
                fillPaint.color = Color.parseColor("#00E5FF")
                canvas.drawCircle(-14f, topY - 4f, 3f, fillPaint)
                canvas.drawCircle(14f, topY - 4f, 3f, fillPaint)
            }
            HeadwearStyle.QUEEN_TIARA -> {
                fillPaint.color = Color.parseColor("#FFD166")
                val tiara = Path().apply {
                    moveTo(-18f, topY + 4f)
                    lineTo(-10f, topY - 12f)
                    lineTo(0f, topY - 18f)
                    lineTo(10f, topY - 12f)
                    lineTo(18f, topY + 4f)
                    close()
                }
                canvas.drawPath(tiara, fillPaint)
                fillPaint.color = Color.parseColor("#FF006E")
                canvas.drawCircle(0f, topY - 7f, 3.5f, fillPaint)
            }
            HeadwearStyle.WARRIOR_HELMET -> {
                fillPaint.color = Color.parseColor("#7D8597")
                canvas.drawArc(RectF(-headRx - 3f, topY - 10f, headRx + 3f, headCy + 6f), 180f, 180f, true, fillPaint)
                fillPaint.color = outfit2
                canvas.drawRect(-3f, topY - 22f, 3f, topY - 4f, fillPaint)
            }
            HeadwearStyle.RAKSHAS_HORNS -> {
                fillPaint.color = Color.parseColor("#F4EFE6")
                val lHorn = Path().apply {
                    moveTo(-18f, topY + 4f)
                    quadTo(-34f, topY - 14f, -26f, topY - 30f)
                    quadTo(-20f, topY - 10f, -10f, topY + 2f)
                    close()
                }
                val rHorn = Path().apply {
                    moveTo(18f, topY + 4f)
                    quadTo(34f, topY - 14f, 26f, topY - 30f)
                    quadTo(20f, topY - 10f, 10f, topY + 2f)
                    close()
                }
                canvas.drawPath(lHorn, fillPaint)
                canvas.drawPath(rHorn, fillPaint)
            }
            HeadwearStyle.BRAID_BUN_FLOWERS -> {
                fillPaint.color = hair
                canvas.drawCircle(0f, topY - 6f, 11f, fillPaint)
                fillPaint.color = Color.parseColor("#FFF8E7")
                for (i in -2..2) {
                    canvas.drawCircle(i * 5f, topY + 2f, 3f, fillPaint)
                }
            }
            HeadwearStyle.PALLU_HEAD_COVER -> {
                fillPaint.color = outfit1
                canvas.drawArc(RectF(-headRx - 4f, topY - 6f, headRx + 4f, headCy + 14f), 180f, 180f, false, fillPaint)
                strokePaint.color = outfit2
                strokePaint.strokeWidth = 3f
                canvas.drawArc(RectF(-headRx - 4f, topY - 6f, headRx + 4f, headCy + 14f), 185f, 170f, false, strokePaint)
            }
            HeadwearStyle.SUFI_CAP -> {
                fillPaint.color = outfit2
                canvas.drawRoundRect(RectF(-headRx + 2f, topY - 10f, headRx - 2f, topY + 6f), 8f, 8f, fillPaint)
            }
            HeadwearStyle.POLICE_PEAK_CAP -> {
                fillPaint.color = outfit2
                canvas.drawRoundRect(RectF(-headRx - 2f, topY - 12f, headRx + 2f, topY + 4f), 8f, 8f, fillPaint)
                fillPaint.color = Color.parseColor("#1A1C22")
                canvas.drawRect(-headRx - 4f, topY + 2f, headRx + 4f, topY + 7f, fillPaint)
                fillPaint.color = accent
                canvas.drawCircle(0f, topY - 4f, 4f, fillPaint)
            }
            HeadwearStyle.ARMY_BERET -> {
                fillPaint.color = outfit1
                canvas.drawOval(RectF(-headRx - 5f, topY - 12f, headRx + 2f, topY + 6f), fillPaint)
            }
            HeadwearStyle.CHEF_TOQUE -> {
                fillPaint.color = Color.WHITE
                canvas.drawRoundRect(RectF(-20f, topY - 26f, 20f, topY + 6f), 10f, 10f, fillPaint)
                canvas.drawCircle(-10f, topY - 24f, 10f, fillPaint)
                canvas.drawCircle(10f, topY - 24f, 10f, fillPaint)
                canvas.drawCircle(0f, topY - 28f, 11f, fillPaint)
            }
            HeadwearStyle.ASTRONAUT_HELMET -> {
                strokePaint.color = Color.WHITE
                strokePaint.strokeWidth = 5f
                canvas.drawCircle(0f, headCy, headRx + 9f, strokePaint)
                fillPaint.color = Color.argb(60, 0, 229, 255)
                canvas.drawCircle(0f, headCy, headRx + 7f, fillPaint)
            }
            HeadwearStyle.SCIENTIST_VISOR -> {
                fillPaint.color = Color.argb(140, 0, 229, 255)
                canvas.drawRoundRect(RectF(-22f, headCy - 12f, 22f, headCy + 2f), 5f, 5f, fillPaint)
            }
            HeadwearStyle.GHOST_DRAPE -> {
                fillPaint.color = outfit1
                canvas.drawArc(RectF(-headRx - 2f, topY - 4f, headRx + 2f, headCy + 10f), 180f, 180f, true, fillPaint)
            }
            HeadwearStyle.ROBOT_ANTENNA -> {
                strokePaint.color = outfit2
                strokePaint.strokeWidth = 3f
                canvas.drawLine(0f, topY, 0f, topY - 18f, strokePaint)
                fillPaint.color = accent
                canvas.drawCircle(0f, topY - 20f, 5f, fillPaint)
            }
            HeadwearStyle.CRICKET_HELMET -> {
                fillPaint.color = outfit1
                canvas.drawArc(RectF(-headRx - 3f, topY - 6f, headRx + 3f, headCy + 4f), 180f, 180f, true, fillPaint)
                strokePaint.color = Color.parseColor("#CFD4DC")
                strokePaint.strokeWidth = 2f
                canvas.drawLine(-headRx, headCy + 2f, headRx, headCy + 2f, strokePaint)
            }
            HeadwearStyle.HARD_HAT -> {
                fillPaint.color = Color.parseColor("#FFB703")
                canvas.drawArc(RectF(-headRx - 3f, topY - 10f, headRx + 3f, topY + 12f), 180f, 180f, true, fillPaint)
                canvas.drawRect(-headRx - 7f, topY + 6f, headRx + 7f, topY + 11f, fillPaint)
            }
        }
    }

    private fun drawProp(canvas: Canvas, prop: CharacterPropType, accent: Int, secondary: Int) {
        when (prop) {
            CharacterPropType.NONE -> Unit
            CharacterPropType.SICKLE_PLOUGH -> {
                strokePaint.color = Color.parseColor("#8D5B34")
                strokePaint.strokeWidth = 4f
                canvas.drawLine(0f, 4f, 0f, -24f, strokePaint)
                strokePaint.color = Color.parseColor("#CFD4DC")
                strokePaint.strokeWidth = 4f
                canvas.drawArc(RectF(-18f, -42f, 8f, -14f), 210f, 160f, false, strokePaint)
            }
            CharacterPropType.EARTHEN_POT -> {
                fillPaint.color = Color.parseColor("#B5653B")
                canvas.drawCircle(0f, -10f, 15f, fillPaint)
                fillPaint.color = Color.parseColor("#8D4A27")
                canvas.drawRect(-8f, -27f, 8f, -22f, fillPaint)
            }
            CharacterPropType.FLUTE_BANSURI -> {
                strokePaint.color = Color.parseColor("#DDA15E")
                strokePaint.strokeWidth = 5f
                canvas.drawLine(-16f, 0f, 22f, -12f, strokePaint)
            }
            CharacterPropType.ROYAL_SWORD -> {
                fillPaint.color = Color.parseColor("#E0E5EC")
                canvas.drawRect(-3f, -54f, 3f, -6f, fillPaint)
                fillPaint.color = accent
                canvas.drawRect(-10f, -8f, 10f, -3f, fillPaint)
            }
            CharacterPropType.SPEAR_TRISHUL -> {
                strokePaint.color = Color.parseColor("#9C6644")
                strokePaint.strokeWidth = 4f
                canvas.drawLine(0f, 26f, 0f, -52f, strokePaint)
                strokePaint.color = accent
                strokePaint.strokeWidth = 3.5f
                canvas.drawArc(RectF(-12f, -66f, 12f, -42f), 0f, 180f, false, strokePaint)
                canvas.drawLine(0f, -46f, 0f, -72f, strokePaint)
            }
            CharacterPropType.BOW_ARROW -> {
                strokePaint.color = Color.parseColor("#FFB703")
                strokePaint.strokeWidth = 4f
                canvas.drawArc(RectF(-12f, -36f, 18f, 24f), 270f, 180f, false, strokePaint)
                strokePaint.color = Color.WHITE
                strokePaint.strokeWidth = 1.5f
                canvas.drawLine(3f, -36f, 3f, 24f, strokePaint)
            }
            CharacterPropType.MACE_GADA -> {
                fillPaint.color = Color.parseColor("#FFB703")
                canvas.drawRect(-3f, -30f, 3f, 4f, fillPaint)
                canvas.drawCircle(0f, -38f, 13f, fillPaint)
            }
            CharacterPropType.PALM_LEAF_SCROLL, CharacterPropType.CHALK_BOOK -> {
                fillPaint.color = Color.parseColor("#F4E8C1")
                canvas.drawRoundRect(RectF(-12f, -20f, 12f, 4f), 4f, 4f, fillPaint)
                strokePaint.color = Color.parseColor("#7F4F24")
                strokePaint.strokeWidth = 2f
                canvas.drawLine(-7f, -13f, 7f, -13f, strokePaint)
                canvas.drawLine(-7f, -7f, 7f, -7f, strokePaint)
            }
            CharacterPropType.KAMANDAL_BEADS -> {
                fillPaint.color = Color.parseColor("#D4A373")
                canvas.drawOval(RectF(-10f, -6f, 10f, 14f), fillPaint)
                strokePaint.color = Color.parseColor("#7F4F24")
                strokePaint.strokeWidth = 2.5f
                canvas.drawArc(RectF(-9f, -16f, 9f, -2f), 180f, 180f, false, strokePaint)
            }
            CharacterPropType.AYURVEDA_MORTAR -> {
                fillPaint.color = Color.parseColor("#6C757D")
                canvas.drawArc(RectF(-12f, -14f, 12f, 8f), 0f, 180f, true, fillPaint)
                fillPaint.color = Color.parseColor("#2CE59B")
                canvas.drawCircle(0f, -16f, 5f, fillPaint)
            }
            CharacterPropType.STETHOSCOPE, CharacterPropType.LAPTOP_TABLET -> {
                fillPaint.color = Color.parseColor("#2B3040")
                canvas.drawRoundRect(RectF(-14f, -18f, 14f, 2f), 3f, 3f, fillPaint)
                fillPaint.color = Color.parseColor("#00E5FF")
                canvas.drawRect(-11f, -15f, 11f, -1f, fillPaint)
            }
            CharacterPropType.ROCKET_MODEL -> {
                fillPaint.color = Color.WHITE
                canvas.drawOval(RectF(-7f, -32f, 7f, 0f), fillPaint)
                fillPaint.color = Color.parseColor("#FF6B00")
                val nose = Path().apply {
                    moveTo(-6f, -28f)
                    lineTo(0f, -42f)
                    lineTo(6f, -28f)
                    close()
                }
                canvas.drawPath(nose, fillPaint)
            }
            CharacterPropType.BATON_WALKIE -> {
                fillPaint.color = Color.parseColor("#2B2D42")
                canvas.drawRoundRect(RectF(-4f, -26f, 4f, 4f), 2f, 2f, fillPaint)
                fillPaint.color = accent
                canvas.drawCircle(0f, -22f, 2.5f, fillPaint)
            }
            CharacterPropType.GAVEL_LAWBOOK -> {
                fillPaint.color = Color.parseColor("#6F4E37")
                canvas.drawRect(-2f, -24f, 2f, 4f, fillPaint)
                canvas.drawRoundRect(RectF(-11f, -32f, 11f, -20f), 3f, 3f, fillPaint)
            }
            CharacterPropType.MICROPHONE_MIC -> {
                fillPaint.color = Color.parseColor("#2B2D42")
                canvas.drawRect(-2.5f, -20f, 2.5f, 2f, fillPaint)
                fillPaint.color = accent
                canvas.drawCircle(0f, -25f, 7f, fillPaint)
            }
            CharacterPropType.FRYING_PAN -> {
                fillPaint.color = Color.parseColor("#2B2D42")
                canvas.drawRect(-2f, -12f, 2f, 4f, fillPaint)
                canvas.drawCircle(0f, -22f, 13f, fillPaint)
            }
            CharacterPropType.CRICKET_BAT -> {
                fillPaint.color = Color.parseColor("#E6CCB2")
                canvas.drawRoundRect(RectF(-6f, -40f, 6f, -4f), 3f, 3f, fillPaint)
                fillPaint.color = secondary
                canvas.drawRect(-2f, -4f, 2f, 8f, fillPaint)
            }
            CharacterPropType.WRENCH_BLUEPRINT -> {
                strokePaint.color = Color.parseColor("#ADB5BD")
                strokePaint.strokeWidth = 5f
                canvas.drawLine(0f, 2f, 0f, -26f, strokePaint)
                canvas.drawArc(RectF(-8f, -34f, 8f, -18f), 130f, 280f, false, strokePaint)
            }
            CharacterPropType.LANTERN_SKULL -> {
                fillPaint.color = accent
                canvas.drawCircle(0f, 6f, 11f, fillPaint)
                fillPaint.color = Color.WHITE
                canvas.drawCircle(0f, 6f, 5f, fillPaint)
            }
        }
    }

    private fun darkenColor(color: Int, factor: Float): Int {
        val a = Color.alpha(color)
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.argb(a, r, g, b)
    }
}
