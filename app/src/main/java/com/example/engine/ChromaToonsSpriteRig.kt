package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.example.R
import com.example.model.ActivityKeyframe
import com.example.model.CharacterPose
import com.example.model.ChromaHandPose
import com.example.model.SpriteCharacterLayer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sin

data class LimbPart(
    val bmp: Bitmap,
    val topCenterFracX: Float,
    val bottomCenterFracX: Float,
    val naturalAngleDeg: Float,
    val boneHeightRatioToTorso: Float,
    val widthHeightAspect: Float
)

data class SlicedChromaSheet(
    val torso: Bitmap?,
    val torsoAspect: Float,
    val neckXFrac: Float,
    val neckYFrac: Float,
    val headOpen: Bitmap?,
    val headBlink: Bitmap?,
    val headHeightRatioToTorso: Float,
    val headAspect: Float,
    val mouths: List<Bitmap>,
    val upperArmLeft: LimbPart?,
    val upperArmRight: LimbPart?,
    val forearmLeft: LimbPart?,
    val forearmRight: LimbPart?,
    val legLeft: LimbPart?,
    val legRight: LimbPart?,
    val hands: Map<ChromaHandPose, LimbPart>
)

data class EvaluatedTransform(
    val x: Float,
    val y: Float,
    val scale: Float,
    val rotationDeg: Float = 0f,
    val flipped: Boolean,
    val pose: CharacterPose,
    val handPose: ChromaHandPose,
    val isSpeaking: Boolean,
    val isMoving: Boolean
)

object ChromaToonsSpriteRig {

    const val BUNDLED_SAMPLE_QUEEN = "bundled:sample_queen"

    private val sheetCache = object : LinkedHashMap<String, SlicedChromaSheet>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SlicedChromaSheet>?): Boolean {
            return size > 8
        }
    }

    private val bitmapPaint by lazy { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    private val selectionStroke by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.WHITE
        }
    }
    private val selectionHandleFill by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }
    }

    fun getOrSliceSheet(context: Context?, path: String): SlicedChromaSheet? {
        sheetCache[path]?.let { return it }
        val rawBitmap = loadSourceBitmap(context, path) ?: return null
        val sliced = sliceChromaToonsSheet(rawBitmap)
        if (rawBitmap != sliced.torso) {
            rawBitmap.recycle()
        }
        sheetCache[path] = sliced
        return sliced
    }

    private fun loadSourceBitmap(context: Context?, path: String): Bitmap? {
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
        }
        return if (path == BUNDLED_SAMPLE_QUEEN) {
            if (context == null) null
            else runCatching {
                BitmapFactory.decodeResource(context.resources, R.drawable.sample_chromatoons_queen, opts)
            }.getOrNull()
        } else {
            runCatching { BitmapFactory.decodeFile(path, opts) }.getOrNull()
        }
    }

    /**
     * Slices a standard 2048x2048 (or proportional) Chroma Toons PNG sprite sheet
     * using verified UV zones + tight alpha-bounds trimming + pixel-axis joint calibration.
     */
    private fun sliceChromaToonsSheet(src: Bitmap): SlicedChromaSheet {
        val w = src.width
        val h = src.height

        fun cropZone(u1: Float, v1: Float, u2: Float, v2: Float): Bitmap? {
            val left = (u1 * w).toInt().coerceIn(0, w - 1)
            val top = (v1 * h).toInt().coerceIn(0, h - 1)
            val right = (u2 * w).toInt().coerceIn(left + 1, w)
            val bottom = (v2 * h).toInt().coerceIn(top + 1, h)
            val sub = Bitmap.createBitmap(src, left, top, right - left, bottom - top)
            return trimTransparent(sub)
        }

        val torso = cropZone(0.32f, 0.01f, 0.62f, 0.49f)
        val torsoPxH = (torso?.height ?: (h * 0.43f).toInt()).coerceAtLeast(1)
        val torsoAspect = torso?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: 0.42f

        val headOpen = cropZone(0.04f, 0.62f, 0.22f, 0.79f)
        val headBlink = cropZone(0.04f, 0.80f, 0.22f, 0.98f) ?: headOpen
        val headH = headOpen?.height ?: (torsoPxH * 0.28f).toInt()
        val headAspect = headOpen?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: 0.73f
        val headRatio = (headH.toFloat() / torsoPxH.toFloat()).coerceIn(0.24f, 0.44f)

        val mClosed = cropZone(0.02f, 0.28f, 0.09f, 0.36f)
        val mHalf = cropZone(0.02f, 0.38f, 0.09f, 0.45f)
        val mWide = cropZone(0.02f, 0.47f, 0.09f, 0.54f)
        val mRound = cropZone(0.02f, 0.56f, 0.09f, 0.63f)
        val mouths = listOfNotNull(mClosed, mHalf, mWide, mRound)

        val upperArmL = cropZone(0.26f, 0.56f, 0.39f, 0.72f)?.let { analyzeLimbPart(it, torsoPxH) }
        val upperArmR = (cropZone(0.42f, 0.56f, 0.56f, 0.72f) ?: upperArmL?.bmp)?.let { analyzeLimbPart(it, torsoPxH) }
        val forearmL = cropZone(0.26f, 0.80f, 0.37f, 0.94f)?.let { analyzeLimbPart(it, torsoPxH) }
        val forearmR = (cropZone(0.42f, 0.80f, 0.54f, 0.94f) ?: forearmL?.bmp)?.let { analyzeLimbPart(it, torsoPxH) }

        val legL = cropZone(0.84f, 0.16f, 0.98f, 0.36f)?.let { analyzeLimbPart(it, torsoPxH, clampAngleDeg = 22f) }
        val legR = (cropZone(0.84f, 0.55f, 0.98f, 0.75f) ?: legL?.bmp)?.let { analyzeLimbPart(it, torsoPxH, clampAngleDeg = 22f) }

        val handMap = mutableMapOf<ChromaHandPose, LimbPart>()
        cropZone(0.68f, 0.18f, 0.78f, 0.29f)?.let { handMap[ChromaHandPose.NEUTRAL] = analyzeLimbPart(it, torsoPxH, clampAngleDeg = 20f) }
        cropZone(0.67f, 0.38f, 0.78f, 0.48f)?.let { handMap[ChromaHandPose.POINT] = analyzeLimbPart(it, torsoPxH, clampAngleDeg = 20f) }
        cropZone(0.68f, 0.00f, 0.78f, 0.09f)?.let { handMap[ChromaHandPose.RAISED] = analyzeLimbPart(it, torsoPxH, clampAngleDeg = 20f) }
        cropZone(0.11f, 0.09f, 0.20f, 0.17f)?.let { handMap[ChromaHandPose.OPEN_PALM] = analyzeLimbPart(it, torsoPxH, clampAngleDeg = 25f) }
        cropZone(0.16f, 0.36f, 0.26f, 0.56f)?.let { handMap[ChromaHandPose.SWORD] = analyzeLimbPart(it, torsoPxH, clampAngleDeg = 12f) }
        cropZone(0.63f, 0.56f, 0.75f, 0.68f)?.let { handMap[ChromaHandPose.CUP] = analyzeLimbPart(it, torsoPxH, clampAngleDeg = 15f) }
        if (!handMap.containsKey(ChromaHandPose.NEUTRAL)) {
            cropZone(0.83f, 0.76f, 0.94f, 0.89f)?.let { handMap[ChromaHandPose.NEUTRAL] = analyzeLimbPart(it, torsoPxH, clampAngleDeg = 20f) }
        }

        // Detect neck/top center of torso
        val neckX = torso?.let { detectSliceCentroidX(it, 0.08f, 0.22f) } ?: 0.46f

        return SlicedChromaSheet(
            torso = torso,
            torsoAspect = torsoAspect,
            neckXFrac = neckX,
            neckYFrac = 0.15f,
            headOpen = headOpen,
            headBlink = headBlink,
            headHeightRatioToTorso = headRatio,
            headAspect = headAspect,
            mouths = mouths,
            upperArmLeft = upperArmL,
            upperArmRight = upperArmR,
            forearmLeft = forearmL,
            forearmRight = forearmR,
            legLeft = legL,
            legRight = legR,
            hands = handMap
        )
    }

    /**
     * Scans the top and bottom joint slices of a cropped sprite limb to compute
     * its exact bone slant angle and joint centers, eliminating crooked/detached seams.
     */
    private fun analyzeLimbPart(bmp: Bitmap, torsoPxH: Int, clampAngleDeg: Float = 45f): LimbPart {
        val w = bmp.width.coerceAtLeast(1)
        val h = bmp.height.coerceAtLeast(1)
        val topFracX = detectSliceCentroidX(bmp, 0.05f, 0.22f)
        val botFracX = detectSliceCentroidX(bmp, 0.78f, 0.95f)

        val dx = (botFracX - topFracX) * w
        val dy = h * 0.76f
        val boneLenPx = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(h * 0.65f)
        // In Android Canvas: rotating (0, +L) clockwise by theta moves X to -L*sin(theta)
        val rawAngleDeg = (atan2(-dx.toDouble(), dy.toDouble()) * 180.0 / PI).toFloat()
        val naturalAngle = rawAngleDeg.coerceIn(-clampAngleDeg, clampAngleDeg)

        return LimbPart(
            bmp = bmp,
            topCenterFracX = topFracX,
            bottomCenterFracX = botFracX,
            naturalAngleDeg = naturalAngle,
            boneHeightRatioToTorso = (boneLenPx / torsoPxH.toFloat()).coerceIn(0.08f, 0.42f),
            widthHeightAspect = w.toFloat() / h.toFloat()
        )
    }

    private fun detectSliceCentroidX(bmp: Bitmap, vStart: Float, vEnd: Float): Float {
        val w = bmp.width
        val h = bmp.height
        val y0 = (vStart * h).toInt().coerceIn(0, h - 1)
        val y1 = (vEnd * h).toInt().coerceIn(y0 + 1, h)
        val pixels = IntArray(w * (y1 - y0))
        bmp.getPixels(pixels, 0, w, 0, y0, w, y1 - y0)

        var sumX = 0L
        var count = 0L
        for (row in 0 until (y1 - y0)) {
            val offset = row * w
            for (x in 0 until w) {
                val alpha = (pixels[offset + x] ushr 24) and 0xFF
                if (alpha > 20) {
                    sumX += x
                    count++
                }
            }
        }
        return if (count > 0L) (sumX.toFloat() / count.toFloat() / w.toFloat()).coerceIn(0.15f, 0.85f) else 0.5f
    }

    private fun trimTransparent(bmp: Bitmap): Bitmap? {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                val alpha = (pixels[rowOffset + x] ushr 24) and 0xFF
                if (alpha > 14) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) {
            bmp.recycle()
            return null
        }
        val trimmed = Bitmap.createBitmap(bmp, minX, minY, maxX - minX + 1, maxY - minY + 1)
        if (trimmed != bmp) bmp.recycle()
        return trimmed
    }

    fun evaluateActivity(
        startTimeSec: Float,
        endTimeSec: Float,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        baseScale: Float,
        baseFlipped: Boolean,
        basePose: CharacterPose,
        baseHandPose: ChromaHandPose,
        baseSpeaking: Boolean,
        smoothMotion: Boolean,
        keyframes: List<ActivityKeyframe>,
        timeSec: Float,
        baseRotationDeg: Float = 0f
    ): EvaluatedTransform {
        if (keyframes.isEmpty()) {
            val dur = (endTimeSec - startTimeSec).coerceAtLeast(0.01f)
            val rawT = ((timeSec - startTimeSec) / dur).coerceIn(0f, 1f)
            val t = if (smoothMotion) rawT * rawT * (3f - 2f * rawT) else rawT
            val cx = startX + (endX - startX) * t
            val cy = startY + (endY - startY) * t
            val moving = abs(endX - startX) > 0.01f || abs(endY - startY) > 0.01f
            return EvaluatedTransform(
                x = cx,
                y = cy,
                scale = baseScale,
                rotationDeg = baseRotationDeg,
                flipped = baseFlipped,
                pose = basePose,
                handPose = baseHandPose,
                isSpeaking = baseSpeaking,
                isMoving = moving
            )
        }

        val sorted = keyframes.sortedBy { it.timeSec }
        val prev = sorted.lastOrNull { it.timeSec <= timeSec } ?: sorted.first()
        val next = sorted.firstOrNull { it.timeSec > timeSec } ?: sorted.last()

        if (prev == next || next.timeSec <= prev.timeSec) {
            return EvaluatedTransform(
                x = prev.x,
                y = prev.y,
                scale = prev.scale,
                rotationDeg = prev.rotationDeg,
                flipped = prev.flippedHorizontal,
                pose = prev.pose,
                handPose = prev.handPose,
                isSpeaking = prev.isSpeaking,
                isMoving = prev.pose == CharacterPose.WALK || prev.pose == CharacterPose.RUN
            )
        }

        val span = (next.timeSec - prev.timeSec).coerceAtLeast(0.01f)
        val rawT = ((timeSec - prev.timeSec) / span).coerceIn(0f, 1f)
        val t = if (smoothMotion) rawT * rawT * (3f - 2f * rawT) else rawT
        val cx = prev.x + (next.x - prev.x) * t
        val cy = prev.y + (next.y - prev.y) * t
        val sc = prev.scale + (next.scale - prev.scale) * t
        val rot = prev.rotationDeg + (next.rotationDeg - prev.rotationDeg) * t
        val moving = abs(next.x - prev.x) > 0.004f || abs(next.y - prev.y) > 0.004f ||
            prev.pose == CharacterPose.WALK || prev.pose == CharacterPose.RUN

        return EvaluatedTransform(
            x = cx,
            y = cy,
            scale = sc,
            rotationDeg = rot,
            flipped = prev.flippedHorizontal,
            pose = prev.pose,
            handPose = prev.handPose,
            isSpeaking = prev.isSpeaking,
            isMoving = moving
        )
    }

    fun renderSpriteCharacter(
        context: Context?,
        canvas: Canvas,
        layer: SpriteCharacterLayer,
        stageWidth: Float,
        stageHeight: Float,
        timeSec: Float,
        animTimeSec: Float = timeSec,
        audioAmplitude: Float,
        isSelected: Boolean
    ) {
        if (!layer.isVisible || timeSec < layer.startTimeSec || timeSec > layer.endTimeSec) return
        val sheet = getOrSliceSheet(context, layer.spriteSheetPath) ?: return

        val eval = evaluateActivity(
            startTimeSec = layer.startTimeSec,
            endTimeSec = layer.endTimeSec,
            startX = layer.startX,
            startY = layer.startY,
            endX = layer.endX,
            endY = layer.endY,
            baseScale = layer.scale,
            baseFlipped = layer.flippedHorizontal,
            basePose = layer.pose,
            baseHandPose = layer.handPose,
            baseSpeaking = layer.isSpeaking,
            smoothMotion = layer.smoothMotion,
            keyframes = layer.activityKeyframes,
            timeSec = timeSec,
            baseRotationDeg = layer.rotationDeg
        )

        val animState = VideoFrameExtractor.evaluateAnimation(layer.animation, animTimeSec - layer.startTimeSec)
        val effTime = animTimeSec * layer.speed.coerceIn(0.25f, 3.0f)

        val posX = (eval.x + animState.offsetXNorm) * stageWidth
        val posY = (eval.y + animState.offsetYNorm) * stageHeight
        val baseScale = (minOf(stageWidth, stageHeight) / 460f) * eval.scale * animState.scaleMul * layer.rigProportionScale

        val combinedAlpha = (layer.opacity * animState.alphaMul * 255).toInt().coerceIn(0, 255)
        bitmapPaint.alpha = combinedAlpha

        val talkActive = eval.isSpeaking || eval.pose == CharacterPose.TALK
        val speakEnergy = if (talkActive) {
            if (audioAmplitude > 0.02f) audioAmplitude.coerceIn(0f, 1f)
            else if (eval.pose == CharacterPose.TALK) {
                (0.28f + 0.65f * abs(sin(effTime * 12f))).coerceIn(0f, 1f)
            } else if (eval.isSpeaking) {
                (0.18f + 0.45f * abs(sin(effTime * 10f))).coerceIn(0f, 1f)
            } else 0f
        } else 0f

        val strideSpeed = when (eval.pose) {
            CharacterPose.RUN -> 13.0f
            CharacterPose.WALK -> 6.5f
            CharacterPose.DANCE -> 7.5f
            else -> if (eval.isMoving) 6.5f else 0f
        }
        val legPhase = if (strideSpeed > 0f) effTime * strideSpeed else 0f

        val bounceY = when (eval.pose) {
            CharacterPose.DANCE -> abs(sin(effTime * 7.5f)) * -9f
            CharacterPose.FALL -> 34f
            CharacterPose.SLEEP -> 58f
            CharacterPose.SEATED_PADMASANA -> 22f
            CharacterPose.WALK -> abs(sin(legPhase)) * -4.5f
            CharacterPose.RUN -> abs(sin(legPhase)) * -9.0f
            CharacterPose.STANDING -> sin(effTime * 2.0f) * 1.0f
            else -> if (strideSpeed > 0f) abs(sin(legPhase)) * -5f else sin(effTime * 2.0f) * 1.2f
        }

        // Character PNG faces LEFT (-X) by default; leaning forward = negative (counter-clockwise) angle!
        val torsoTilt = eval.rotationDeg + when (eval.pose) {
            CharacterPose.RUN -> -11f
            CharacterPose.WALK -> -3f
            CharacterPose.ANGRY_POSE -> 5f
            CharacterPose.PUNCH -> -14f
            CharacterPose.KICK -> 12f
            CharacterPose.FALL -> 66f
            CharacterPose.SLEEP -> 88f
            CharacterPose.DANCE -> sin(effTime * 3.8f) * 7f
            else -> 0f
        }

        canvas.save()
        canvas.translate(posX, posY + bounceY * baseScale)
        if (eval.flipped) canvas.scale(-baseScale, baseScale) else canvas.scale(baseScale, baseScale)
        canvas.rotate(torsoTilt)

        drawSlicedRig(
            canvas = canvas,
            sheet = sheet,
            layer = layer,
            pose = eval.pose,
            handPose = eval.handPose,
            animTimeSec = effTime,
            legPhase = legPhase,
            speakEnergy = speakEnergy,
            isMoving = eval.isMoving
        )

        canvas.restore()
        bitmapPaint.alpha = 255

        if (isSelected) {
            drawSelectionBox(canvas, posX, posY, baseScale, stageWidth, stageHeight)
        }
    }

    private fun drawSlicedRig(
        canvas: Canvas,
        sheet: SlicedChromaSheet,
        layer: SpriteCharacterLayer,
        pose: CharacterPose,
        handPose: ChromaHandPose,
        animTimeSec: Float,
        legPhase: Float,
        speakEnergy: Float,
        isMoving: Boolean
    ) {
        val torsoH = 166f
        val torsoW = torsoH * sheet.torsoAspect
        val torsoTop = -92f
        val torsoBottom = torsoTop + torsoH // +74f

        // 1. Legs tucked smoothly behind the saree/skirt hem so ankles & shoes peek cleanly
        val leftLegAngle = when (pose) {
            CharacterPose.STANDING -> 0f
            CharacterPose.SEATED_PADMASANA -> 62f
            CharacterPose.KICK -> 64f // kick forward (toward left -X)
            CharacterPose.RUN -> sin(legPhase) * 42f
            CharacterPose.WALK -> sin(legPhase) * 20f
            CharacterPose.DANCE -> sin(legPhase) * 16f
            else -> if (isMoving) sin(legPhase) * 20f else 0f
        }
        val rightLegAngle = when (pose) {
            CharacterPose.STANDING -> 0f
            CharacterPose.SEATED_PADMASANA -> -58f
            CharacterPose.KICK -> -12f
            CharacterPose.RUN -> -sin(legPhase) * 42f
            CharacterPose.WALK -> -sin(legPhase) * 20f
            CharacterPose.DANCE -> -sin(legPhase) * 16f
            else -> if (isMoving) -sin(legPhase) * 20f else 0f
        }

        val legHipY = torsoBottom - 16f + layer.legOffsetY // +58f
        sheet.legLeft?.let { leg ->
            drawAlignedLimb(
                canvas = canvas,
                part = leg,
                torsoH = torsoH,
                pivotX = -torsoW * 0.16f,
                pivotY = legHipY,
                targetAngleDeg = leftLegAngle,
                scaleAdjust = 1.0f
            )
        }
        sheet.legRight?.let { leg ->
            drawAlignedLimb(
                canvas = canvas,
                part = leg,
                torsoH = torsoH,
                pivotX = torsoW * 0.16f,
                pivotY = legHipY,
                targetAngleDeg = rightLegAngle,
                scaleAdjust = 1.0f
            )
        }

        // 2. Back Arm (left/far side in 3/4 view — drawn behind torso)
        val backShoulderX = -torsoW * 0.25f - layer.armOffsetX
        val backShoulderY = torsoTop + torsoH * 0.24f + layer.armOffsetY

        val backArmAngle = when (pose) {
            CharacterPose.PUNCH -> 18f
            CharacterPose.ANGRY_POSE -> -28f
            CharacterPose.DANCE -> -36f - sin(animTimeSec * 7.5f) * 26f
            CharacterPose.TALK -> 16f + sin(animTimeSec * 5.2f) * (10f + speakEnergy * 14f)
            CharacterPose.RUN -> -sin(legPhase) * 38f
            CharacterPose.WALK -> -sin(legPhase) * 16f
            CharacterPose.STANDING -> if (speakEnergy > 0.05f) 10f + sin(animTimeSec * 5.2f) * (8f + speakEnergy * 10f) else 4f
            else -> if (isMoving) -sin(legPhase) * 16f else 6f
        }
        val backElbowBend = when (pose) {
            CharacterPose.RUN -> 68f // bent elbow pumping forward
            CharacterPose.TALK -> 32f + sin(animTimeSec * 6.5f) * (12f + speakEnergy * 14f)
            CharacterPose.DANCE -> 45f
            CharacterPose.STANDING -> if (speakEnergy > 0.05f) 24f + sin(animTimeSec * 6.2f) * (10f + speakEnergy * 12f) else 6f
            else -> 18f
        }
        drawArticulatedArm(
            canvas = canvas,
            torsoH = torsoH,
            upper = sheet.upperArmLeft,
            forearm = sheet.forearmLeft,
            hand = sheet.hands[ChromaHandPose.NEUTRAL],
            shoulderX = backShoulderX,
            shoulderY = backShoulderY,
            upperAngle = backArmAngle,
            elbowBend = backElbowBend,
            isSword = false
        )

        // 3. Torso / Dress centered cleanly
        sheet.torso?.let { torso ->
            canvas.drawBitmap(
                torso,
                null,
                RectF(-torsoW / 2f, torsoTop, torsoW / 2f, torsoBottom),
                bitmapPaint
            )
        }

        // 4. Anatomically Locked Head + Blink + 4-Frame Lip Sync (seated directly on neck oval!)
        val headBob = when {
            pose == CharacterPose.TALK || speakEnergy > 0.05f -> sin(animTimeSec * 6.5f) * (2.5f + speakEnergy * 3.5f)
            pose == CharacterPose.STANDING -> sin(animTimeSec * 2.0f) * 0.8f
            else -> sin(animTimeSec * 2.5f) * 1.4f
        }
        val isBlinking = pose == CharacterPose.SLEEP ||
            (animTimeSec % 3.2f) > 3.06f ||
            (speakEnergy > 0.42f && ((animTimeSec * 2.9f) % 4.2f) > 4.04f)
        val headBmp = if (isBlinking) (sheet.headBlink ?: sheet.headOpen) else sheet.headOpen

        headBmp?.let { head ->
            val headH = (torsoH * sheet.headHeightRatioToTorso).coerceIn(48f, 66f)
            val headW = headH * sheet.headAspect
            val neckAnchorX = (sheet.neckXFrac - 0.5f) * torsoW + layer.headOffsetX
            val neckAnchorY = torsoTop + torsoH * sheet.neckYFrac + layer.headOffsetY

            canvas.save()
            canvas.translate(neckAnchorX, neckAnchorY)
            canvas.rotate(headBob)
            val dst = RectF(-headW * 0.50f, -headH * 0.84f, headW * 0.50f, headH * 0.16f)
            canvas.drawBitmap(head, null, dst, bitmapPaint)

            if (sheet.mouths.isNotEmpty() && pose != CharacterPose.SLEEP) {
                val mouthIdx = when {
                    speakEnergy > 0.55f -> 2.coerceAtMost(sheet.mouths.lastIndex)
                    speakEnergy > 0.28f -> 3.coerceAtMost(sheet.mouths.lastIndex)
                    speakEnergy > 0.05f -> 1.coerceAtMost(sheet.mouths.lastIndex)
                    else -> 0
                }
                val mouthBmp = sheet.mouths[mouthIdx]
                val mAspect = mouthBmp.width.toFloat() / mouthBmp.height.coerceAtLeast(1)
                val mW = (headW * 0.22f).coerceIn(9f, 15f)
                val mH = (mW / mAspect).coerceIn(4f, 11f)
                val mouthCx = dst.left + headW * 0.28f
                val mouthCy = dst.bottom - headH * 0.23f
                canvas.drawBitmap(
                    mouthBmp,
                    null,
                    RectF(mouthCx - mW / 2f, mouthCy - mH / 2f, mouthCx + mW / 2f, mouthCy + mH / 2f),
                    bitmapPaint
                )
            }
            canvas.restore()
        }

        // 5. Front Arm (near shoulder socket in 3/4 view + articulated elbow + selected Hand/Prop)
        val frontShoulderX = torsoW * 0.20f + layer.armOffsetX
        val frontShoulderY = torsoTop + torsoH * 0.25f + layer.armOffsetY

        val frontArmAngle = when (pose) {
            CharacterPose.PUNCH -> 86f // punch forward toward left (-X)
            CharacterPose.ANGRY_POSE -> 56f + sin(animTimeSec * 10f) * 8f
            CharacterPose.DANCE -> 42f + sin(animTimeSec * 7.5f) * 28f
            CharacterPose.TALK -> 28f + sin(animTimeSec * 7.5f) * (14f + speakEnergy * 18f)
            CharacterPose.RUN -> sin(legPhase) * 38f
            CharacterPose.WALK -> sin(legPhase) * 16f
            CharacterPose.STANDING -> when {
                handPose == ChromaHandPose.RAISED || handPose == ChromaHandPose.SWORD -> 38f
                speakEnergy > 0.05f -> 20f + sin(animTimeSec * 7.2f) * (10f + speakEnergy * 16f)
                else -> -4f
            }
            else -> if (isMoving) sin(legPhase) * 16f else -4f
        }
        val frontElbowBend = when (pose) {
            CharacterPose.STANDING -> when {
                handPose == ChromaHandPose.CUP -> 58f
                speakEnergy > 0.05f -> 34f + sin(animTimeSec * 8.2f) * (12f + speakEnergy * 14f)
                else -> 8f
            }
            CharacterPose.PUNCH -> 6f
            CharacterPose.RUN -> 72f // bent arm pumping cleanly!
            CharacterPose.WALK -> 16f
            CharacterPose.TALK -> 42f + sin(animTimeSec * 8.5f) * (16f + speakEnergy * 14f)
            CharacterPose.DANCE -> 44f + sin(animTimeSec * 7.5f) * 16f
            else -> 18f
        }
        val activeHand = sheet.hands[handPose] ?: sheet.hands[ChromaHandPose.NEUTRAL]
        drawArticulatedArm(
            canvas = canvas,
            torsoH = torsoH,
            upper = sheet.upperArmRight,
            forearm = sheet.forearmRight,
            hand = activeHand,
            shoulderX = frontShoulderX,
            shoulderY = frontShoulderY,
            upperAngle = frontArmAngle,
            elbowBend = frontElbowBend,
            isSword = handPose == ChromaHandPose.SWORD
        )
    }

    private fun drawArticulatedArm(
        canvas: Canvas,
        torsoH: Float,
        upper: LimbPart?,
        forearm: LimbPart?,
        hand: LimbPart?,
        shoulderX: Float,
        shoulderY: Float,
        upperAngle: Float,
        elbowBend: Float,
        isSword: Boolean
    ) {
        canvas.save()
        canvas.translate(shoulderX, shoulderY)
        canvas.rotate(upperAngle)

        val upperLen = if (upper != null) {
            val boneLen = (torsoH * upper.boneHeightRatioToTorso).coerceIn(22f, 38f)
            drawStraightenedLimb(canvas, upper, boneLen)
            boneLen
        } else 28f

        // Translate cleanly to the end of the upper arm bone (elbow socket)
        canvas.translate(0f, upperLen * 0.90f)
        canvas.rotate(elbowBend)

        val foreLen = if (forearm != null) {
            val boneLen = (torsoH * forearm.boneHeightRatioToTorso).coerceIn(20f, 34f)
            drawStraightenedLimb(canvas, forearm, boneLen)
            boneLen
        } else 24f

        hand?.let { hPart ->
            val hH = if (isSword) 58f else (torsoH * hPart.boneHeightRatioToTorso).coerceIn(14f, 24f)
            val hW = hH * hPart.widthHeightAspect
            canvas.save()
            canvas.translate(0f, foreLen * 0.88f)
            canvas.rotate(-hPart.naturalAngleDeg)
            val topY = if (isSword) -hH * 0.78f else -hH * 0.14f
            val leftX = -hW * hPart.topCenterFracX
            canvas.drawBitmap(hPart.bmp, null, RectF(leftX, topY, leftX + hW, topY + hH), bitmapPaint)
            canvas.restore()
        }

        canvas.restore()
    }

    private fun drawAlignedLimb(
        canvas: Canvas,
        part: LimbPart,
        torsoH: Float,
        pivotX: Float,
        pivotY: Float,
        targetAngleDeg: Float,
        scaleAdjust: Float
    ) {
        val boneLen = (torsoH * part.boneHeightRatioToTorso * scaleAdjust).coerceIn(28f, 64f)
        canvas.save()
        canvas.translate(pivotX, pivotY)
        canvas.rotate(targetAngleDeg)
        drawStraightenedLimb(canvas, part, boneLen)
        canvas.restore()
    }

    /**
     * Draws a LimbPart pre-rotated by -naturalAngleDeg around its detected top joint centroid,
     * so at rotation = 0 the limb points straight downward (0, +boneLen) and attaches seamlessly!
     */
    private fun drawStraightenedLimb(
        canvas: Canvas,
        part: LimbPart,
        targetBoneLen: Float
    ) {
        val drawH = targetBoneLen / 0.80f
        val drawW = drawH * part.widthHeightAspect
        val topPivotOffsetX = drawW * part.topCenterFracX
        val topPivotOffsetY = drawH * 0.10f

        canvas.save()
        canvas.rotate(-part.naturalAngleDeg)
        canvas.drawBitmap(
            part.bmp,
            null,
            RectF(-topPivotOffsetX, -topPivotOffsetY, drawW - topPivotOffsetX, drawH - topPivotOffsetY),
            bitmapPaint
        )
        canvas.restore()
    }

    fun drawSelectionBox(
        canvas: Canvas,
        posX: Float,
        posY: Float,
        baseScale: Float,
        stageWidth: Float,
        stageHeight: Float
    ) {
        val strokeScale = (minOf(stageWidth, stageHeight) / 1080f).coerceAtLeast(1f)
        selectionStroke.strokeWidth = 2.5f * strokeScale
        val boxW = 76f * baseScale
        val boxTop = posY - 155f * baseScale
        val boxBottom = posY + 112f * baseScale
        canvas.drawRect(posX - boxW, boxTop, posX + boxW, boxBottom, selectionStroke)

        val r = 6.5f * strokeScale
        val pts = listOf(
            posX - boxW to boxTop,
            posX to boxTop,
            posX + boxW to boxTop,
            posX + boxW to (boxTop + boxBottom) / 2f,
            posX + boxW to boxBottom,
            posX to boxBottom,
            posX - boxW to boxBottom,
            posX - boxW to (boxTop + boxBottom) / 2f
        )
        for ((hx, hy) in pts) {
            canvas.drawCircle(hx, hy, r, selectionHandleFill)
        }
    }
}
