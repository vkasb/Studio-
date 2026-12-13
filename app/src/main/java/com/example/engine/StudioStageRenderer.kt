package com.example.engine

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import com.example.model.BoneAttachmentTarget
import com.example.model.CameraShakePreset
import com.example.model.CharacterLayer
import com.example.model.CharacterPose
import com.example.model.ChromaHandPose
import com.example.model.ChromaKeyConfig
import com.example.model.ColorGradingConfig
import com.example.model.PropLayer
import com.example.model.SceneKeyframe
import com.example.model.SceneTransitionType
import com.example.model.ShapeLayer
import com.example.model.SpriteCharacterLayer
import com.example.model.StageBgPreset
import com.example.model.StudioProject
import com.example.model.VectorShapeKind
import com.example.model.VideoLayer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

object StudioStageRenderer {

    sealed interface RenderableLayer {
        val zOrder: Int
        data class Char(val layer: CharacterLayer) : RenderableLayer {
            override val zOrder: Int get() = layer.zOrder
        }
        data class SpriteChar(val layer: SpriteCharacterLayer) : RenderableLayer {
            override val zOrder: Int get() = layer.zOrder
        }
        data class Shape(val layer: ShapeLayer) : RenderableLayer {
            override val zOrder: Int get() = layer.zOrder
        }
        data class Prop(val layer: PropLayer) : RenderableLayer {
            override val zOrder: Int get() = layer.zOrder
        }
        data class Video(val layer: VideoLayer) : RenderableLayer {
            override val zOrder: Int get() = layer.zOrder
        }
    }

    private val shapeFillPaint by lazy { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    private val shapeStrokePaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }
    private val bitmapPaint by lazy { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    private val gradingPaint by lazy { Paint(Paint.ANTI_ALIAS_FLAG) }
    private val transitionAlphaPaint by lazy { Paint(Paint.ANTI_ALIAS_FLAG) }
    private val selStroke by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.WHITE
        }
    }
    private val selDot by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }
    }

    data class StageObjectBounds(
        val id: String,
        val centerXNorm: Float,
        val centerYNorm: Float,
        val halfWNorm: Float,
        val halfHNorm: Float,
        val rotationDeg: Float,
        val currentScale: Float,
        val isLocked: Boolean
    )

    data class ObjectTransitionPass(
        val isVisibleNow: Boolean,
        val effectiveTimeSec: Float,
        val activeTransition: SceneTransitionType,
        val progress: Float,
        val isOutgoing: Boolean
    )

    fun computeObjectTransitionPass(
        startTimeSec: Float,
        endTimeSec: Float,
        inTransition: SceneTransitionType,
        outTransition: SceneTransitionType,
        transitionDurationSec: Float,
        timeSec: Float,
        prevEndTimeSec: Float? = null,
        nextStartTimeSec: Float? = null
    ): ObjectTransitionPass {
        val clipDur = (endTimeSec - startTimeSec).coerceAtLeast(0.05f)
        val rawDur = transitionDurationSec.coerceIn(0.12f, 2.5f)
        val dur = minOf(rawDur, clipDur * 0.9f).coerceAtLeast(0.1f)
        val half = dur * 0.5f
        val hasSeamIn = prevEndTimeSec != null && abs(startTimeSec - prevEndTimeSec) <= 0.45f && inTransition != SceneTransitionType.NONE
        val hasSeamOut = nextStartTimeSec != null && abs(endTimeSec - nextStartTimeSec) <= 0.45f && outTransition != SceneTransitionType.NONE

        val visStart = if (hasSeamIn) startTimeSec - half else startTimeSec
        val visEnd = if (hasSeamOut) endTimeSec + half else endTimeSec

        if (timeSec < visStart || timeSec > visEnd) {
            return ObjectTransitionPass(false, timeSec, SceneTransitionType.NONE, 1f, false)
        }

        val effTime = timeSec.coerceIn(startTimeSec, endTimeSec)

        if (hasSeamIn && timeSec <= startTimeSec + half) {
            val p = ((timeSec - (startTimeSec - half)) / dur).coerceIn(0f, 1f)
            return ObjectTransitionPass(true, effTime, inTransition, p, isOutgoing = false)
        }
        if (hasSeamOut && timeSec >= endTimeSec - half) {
            val p = ((timeSec - (endTimeSec - half)) / dur).coerceIn(0f, 1f)
            return ObjectTransitionPass(true, effTime, outTransition, p, isOutgoing = true)
        }

        if (inTransition != SceneTransitionType.NONE && timeSec < startTimeSec + dur) {
            val p = ((timeSec - startTimeSec) / dur).coerceIn(0f, 1f)
            return ObjectTransitionPass(true, effTime, inTransition, p, isOutgoing = false)
        }
        if (outTransition != SceneTransitionType.NONE && timeSec > endTimeSec - dur) {
            val p = ((timeSec - (endTimeSec - dur)) / dur).coerceIn(0f, 1f)
            return ObjectTransitionPass(true, effTime, outTransition, p, isOutgoing = true)
        }

        return ObjectTransitionPass(true, effTime, SceneTransitionType.NONE, 1f, false)
    }

    private inline fun renderWithObjectTransition(
        canvas: Canvas,
        stageWidth: Float,
        stageHeight: Float,
        pivotX: Float,
        pivotY: Float,
        pass: ObjectTransitionPass,
        drawBlock: () -> Unit
    ) {
        val tr = pass.activeTransition
        if (tr == SceneTransitionType.NONE) {
            drawBlock()
            return
        }
        val p = pass.progress.coerceIn(0f, 1f)
        val ease = p * p * (3f - 2f * p)
        val visFactor = if (pass.isOutgoing) (1f - ease) else ease
        val shiftW = stageWidth * 0.45f
        val shiftH = stageHeight * 0.45f

        when (tr) {
            SceneTransitionType.NONE -> drawBlock()
            SceneTransitionType.FADE, SceneTransitionType.CROSS_DISSOLVE -> {
                transitionAlphaPaint.alpha = (visFactor * 255f).toInt().coerceIn(0, 255)
                val save = canvas.saveLayer(0f, 0f, stageWidth, stageHeight, transitionAlphaPaint)
                drawBlock()
                canvas.restoreToCount(save)
            }
            SceneTransitionType.SLIDE -> {
                val dx = if (pass.isOutgoing) -shiftW * ease else shiftW * (1f - ease)
                transitionAlphaPaint.alpha = (visFactor * 255f).toInt().coerceIn(0, 255)
                val save = canvas.saveLayer(0f, 0f, stageWidth, stageHeight, transitionAlphaPaint)
                canvas.translate(dx, 0f)
                drawBlock()
                canvas.restoreToCount(save)
            }
            SceneTransitionType.SLIDE_RIGHT -> {
                val dx = if (pass.isOutgoing) shiftW * ease else -shiftW * (1f - ease)
                transitionAlphaPaint.alpha = (visFactor * 255f).toInt().coerceIn(0, 255)
                val save = canvas.saveLayer(0f, 0f, stageWidth, stageHeight, transitionAlphaPaint)
                canvas.translate(dx, 0f)
                drawBlock()
                canvas.restoreToCount(save)
            }
            SceneTransitionType.SLIDE_UP -> {
                val dy = if (pass.isOutgoing) -shiftH * ease else shiftH * (1f - ease)
                transitionAlphaPaint.alpha = (visFactor * 255f).toInt().coerceIn(0, 255)
                val save = canvas.saveLayer(0f, 0f, stageWidth, stageHeight, transitionAlphaPaint)
                canvas.translate(0f, dy)
                drawBlock()
                canvas.restoreToCount(save)
            }
            SceneTransitionType.SLIDE_DOWN -> {
                val dy = if (pass.isOutgoing) shiftH * ease else -shiftH * (1f - ease)
                transitionAlphaPaint.alpha = (visFactor * 255f).toInt().coerceIn(0, 255)
                val save = canvas.saveLayer(0f, 0f, stageWidth, stageHeight, transitionAlphaPaint)
                canvas.translate(0f, dy)
                drawBlock()
                canvas.restoreToCount(save)
            }
            SceneTransitionType.ZOOM -> {
                val z = if (pass.isOutgoing) (1f + 0.35f * ease) else (0.72f + 0.28f * ease)
                transitionAlphaPaint.alpha = (visFactor * 255f).toInt().coerceIn(0, 255)
                val save = canvas.saveLayer(0f, 0f, stageWidth, stageHeight, transitionAlphaPaint)
                canvas.scale(z, z, pivotX, pivotY)
                drawBlock()
                canvas.restoreToCount(save)
            }
            SceneTransitionType.ZOOM_OUT -> {
                val z = if (pass.isOutgoing) (1f - 0.32f * ease) else (1.32f - 0.32f * ease)
                transitionAlphaPaint.alpha = (visFactor * 255f).toInt().coerceIn(0, 255)
                val save = canvas.saveLayer(0f, 0f, stageWidth, stageHeight, transitionAlphaPaint)
                canvas.scale(z, z, pivotX, pivotY)
                drawBlock()
                canvas.restoreToCount(save)
            }
            SceneTransitionType.WIPE -> {
                val save = canvas.save()
                if (pass.isOutgoing) {
                    canvas.clipRect(stageWidth * ease, 0f, stageWidth, stageHeight)
                } else {
                    canvas.clipRect(0f, 0f, stageWidth * ease, stageHeight)
                }
                drawBlock()
                canvas.restoreToCount(save)
            }
            SceneTransitionType.CIRCLE_IRIS -> {
                val maxR = hypot(stageWidth.toDouble(), stageHeight.toDouble()).toFloat() * 0.55f
                val r = maxR * visFactor
                val path = Path().apply { addCircle(pivotX, pivotY, r.coerceAtLeast(1f), Path.Direction.CW) }
                val save = canvas.save()
                canvas.clipPath(path)
                drawBlock()
                canvas.restoreToCount(save)
            }
            SceneTransitionType.FLASH_WHITE -> {
                transitionAlphaPaint.alpha = (visFactor * 255f).toInt().coerceIn(0, 255)
                val save = canvas.saveLayer(0f, 0f, stageWidth, stageHeight, transitionAlphaPaint)
                drawBlock()
                canvas.restoreToCount(save)
                if (!pass.isOutgoing) {
                    val flashAlpha = ((1f - abs(p * 2f - 1f)) * 185f).toInt().coerceIn(0, 200)
                    if (flashAlpha > 6) {
                        shapeFillPaint.color = Color.argb(flashAlpha, 255, 255, 255)
                        canvas.drawCircle(pivotX, pivotY, minOf(stageWidth, stageHeight) * 0.38f, shapeFillPaint)
                    }
                }
            }
            SceneTransitionType.SPIN_ZOOM -> {
                val deg = if (pass.isOutgoing) -35f * ease else 35f * (1f - ease)
                val z = if (pass.isOutgoing) (1f - 0.25f * ease) else (0.72f + 0.28f * ease)
                transitionAlphaPaint.alpha = (visFactor * 255f).toInt().coerceIn(0, 255)
                val save = canvas.saveLayer(0f, 0f, stageWidth, stageHeight, transitionAlphaPaint)
                canvas.translate(pivotX, pivotY)
                canvas.rotate(deg)
                canvas.scale(z, z)
                canvas.translate(-pivotX, -pivotY)
                drawBlock()
                canvas.restoreToCount(save)
            }
        }
    }

    private fun renderBackgroundTransitionPair(
        canvas: Canvas,
        width: Float,
        height: Float,
        chromaKeyEnabled: Boolean,
        bgPreset: StageBgPreset,
        parallaxShift: Float,
        animTimeSec: Float,
        prevScene: SceneKeyframe,
        nextScene: SceneKeyframe,
        transition: SceneTransitionType,
        pRaw: Float
    ) {
        val p = pRaw.coerceIn(0f, 1f)
        val ease = p * p * (3f - 2f * p)
        when (transition) {
            SceneTransitionType.NONE -> {
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, nextScene, animTimeSec, bgPreset, parallaxShift)
            }
            SceneTransitionType.FADE, SceneTransitionType.CROSS_DISSOLVE -> {
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, prevScene, animTimeSec, bgPreset, parallaxShift)
                transitionAlphaPaint.alpha = (ease * 255f).toInt().coerceIn(0, 255)
                val lSave = canvas.saveLayer(0f, 0f, width, height, transitionAlphaPaint)
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, nextScene, animTimeSec, bgPreset, parallaxShift)
                canvas.restoreToCount(lSave)
            }
            SceneTransitionType.SLIDE -> {
                canvas.save()
                canvas.translate(-width * ease, 0f)
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, prevScene, animTimeSec, bgPreset, parallaxShift)
                canvas.restore()
                canvas.save()
                canvas.translate(width * (1f - ease), 0f)
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, nextScene, animTimeSec, bgPreset, parallaxShift)
                canvas.restore()
            }
            SceneTransitionType.SLIDE_RIGHT -> {
                canvas.save()
                canvas.translate(width * ease, 0f)
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, prevScene, animTimeSec, bgPreset, parallaxShift)
                canvas.restore()
                canvas.save()
                canvas.translate(-width * (1f - ease), 0f)
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, nextScene, animTimeSec, bgPreset, parallaxShift)
                canvas.restore()
            }
            SceneTransitionType.SLIDE_UP -> {
                canvas.save()
                canvas.translate(0f, -height * ease)
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, prevScene, animTimeSec, bgPreset, parallaxShift)
                canvas.restore()
                canvas.save()
                canvas.translate(0f, height * (1f - ease))
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, nextScene, animTimeSec, bgPreset, parallaxShift)
                canvas.restore()
            }
            SceneTransitionType.SLIDE_DOWN -> {
                canvas.save()
                canvas.translate(0f, height * ease)
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, prevScene, animTimeSec, bgPreset, parallaxShift)
                canvas.restore()
                canvas.save()
                canvas.translate(0f, -height * (1f - ease))
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, nextScene, animTimeSec, bgPreset, parallaxShift)
                canvas.restore()
            }
            SceneTransitionType.ZOOM -> {
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, prevScene, animTimeSec, bgPreset, parallaxShift)
                transitionAlphaPaint.alpha = (ease * 255f).toInt().coerceIn(0, 255)
                val lSave = canvas.saveLayer(0f, 0f, width, height, transitionAlphaPaint)
                val z = 0.80f + 0.20f * ease
                canvas.scale(z, z, width / 2f, height / 2f)
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, nextScene, animTimeSec, bgPreset, parallaxShift)
                canvas.restoreToCount(lSave)
            }
            SceneTransitionType.ZOOM_OUT -> {
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, prevScene, animTimeSec, bgPreset, parallaxShift)
                transitionAlphaPaint.alpha = (ease * 255f).toInt().coerceIn(0, 255)
                val lSave = canvas.saveLayer(0f, 0f, width, height, transitionAlphaPaint)
                val z = 1.25f - 0.25f * ease
                canvas.scale(z, z, width / 2f, height / 2f)
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, nextScene, animTimeSec, bgPreset, parallaxShift)
                canvas.restoreToCount(lSave)
            }
            SceneTransitionType.WIPE -> {
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, prevScene, animTimeSec, bgPreset, parallaxShift)
                canvas.save()
                canvas.clipRect(0f, 0f, width * ease, height)
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, nextScene, animTimeSec, bgPreset, parallaxShift)
                canvas.restore()
            }
            SceneTransitionType.CIRCLE_IRIS -> {
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, prevScene, animTimeSec, bgPreset, parallaxShift)
                val maxR = hypot(width.toDouble(), height.toDouble()).toFloat() * 0.55f
                val path = Path().apply { addCircle(width / 2f, height / 2f, (maxR * ease).coerceAtLeast(1f), Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(path)
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, nextScene, animTimeSec, bgPreset, parallaxShift)
                canvas.restore()
            }
            SceneTransitionType.FLASH_WHITE -> {
                val showNext = p >= 0.5f
                VectorSceneRenderer.renderBackground(
                    canvas, width, height, chromaKeyEnabled,
                    if (showNext) nextScene else prevScene, animTimeSec, bgPreset, parallaxShift
                )
                val flashAlpha = ((1f - abs(p * 2f - 1f)) * 255f).toInt().coerceIn(0, 255)
                shapeFillPaint.color = Color.argb(flashAlpha, 255, 255, 255)
                canvas.drawRect(0f, 0f, width, height, shapeFillPaint)
            }
            SceneTransitionType.SPIN_ZOOM -> {
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, prevScene, animTimeSec, bgPreset, parallaxShift)
                transitionAlphaPaint.alpha = (ease * 255f).toInt().coerceIn(0, 255)
                val lSave = canvas.saveLayer(0f, 0f, width, height, transitionAlphaPaint)
                val deg = 24f * (1f - ease)
                val z = 0.78f + 0.22f * ease
                canvas.translate(width / 2f, height / 2f)
                canvas.rotate(deg)
                canvas.scale(z, z)
                canvas.translate(-width / 2f, -height / 2f)
                VectorSceneRenderer.renderBackground(canvas, width, height, chromaKeyEnabled, nextScene, animTimeSec, bgPreset, parallaxShift)
                canvas.restoreToCount(lSave)
            }
        }
    }

    private fun resolveFreePropMap(project: StudioProject, timeSec: Float): Map<String, EvaluatedTransform> {
        val map = HashMap<String, EvaluatedTransform>(project.props.size)
        for (pr in project.props) {
            if (!pr.isVisible || timeSec < pr.startTimeSec || timeSec > pr.endTimeSec) continue
            if (pr.parentLink.parentLayerId.isNullOrBlank()) {
                map[pr.id] = ChromaToonsSpriteRig.evaluateActivity(
                    pr.startTimeSec, pr.endTimeSec, pr.startX, pr.startY, pr.endX, pr.endY,
                    pr.scale, pr.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false,
                    pr.smoothMotion, pr.activityKeyframes, timeSec, pr.rotationDeg,
                    baseFlippedVertical = pr.flippedVertical
                )
            }
        }
        return map
    }

    private fun evaluateSpriteWithParent(
        sp: SpriteCharacterLayer,
        timeSec: Float,
        freeProps: Map<String, EvaluatedTransform>
    ): EvaluatedTransform {
        var eval = ChromaToonsSpriteRig.evaluateActivity(
            startTimeSec = sp.startTimeSec,
            endTimeSec = sp.endTimeSec,
            startX = sp.startX,
            startY = sp.startY,
            endX = sp.endX,
            endY = sp.endY,
            baseScale = sp.scale,
            baseFlipped = sp.flippedHorizontal,
            basePose = sp.pose,
            baseHandPose = sp.handPose,
            baseSpeaking = sp.isSpeaking,
            smoothMotion = sp.smoothMotion,
            keyframes = sp.activityKeyframes,
            timeSec = timeSec,
            baseRotationDeg = sp.rotationDeg,
            baseEmotion = sp.emotion,
            baseEyeBlink = sp.eyeBlink,
            baseEyeGazeX = sp.eyeGazeX,
            baseEyeGazeY = sp.eyeGazeY,
            baseEyebrowRaise = sp.eyebrowRaise,
            baseEyebrowTiltDeg = sp.eyebrowTiltDeg,
            baseHeadTiltDeg = sp.headTiltDeg,
            baseFlippedVertical = sp.flippedVertical,
            baseIkOffsets = sp.ikOffsets
        )
        val link = sp.parentLink
        val parentId = link.parentLayerId
        if (!parentId.isNullOrBlank() && eval.parentAttached) {
            freeProps[parentId]?.let { parentEval ->
                eval = eval.copy(
                    x = parentEval.x + link.offsetXNorm,
                    y = parentEval.y + link.offsetYNorm,
                    rotationDeg = eval.rotationDeg + link.rotationOffsetDeg,
                    scale = eval.scale * link.scaleMul.coerceIn(0.25f, 3f),
                    pose = link.syncPose ?: eval.pose,
                    isMoving = parentEval.isMoving || eval.isMoving
                )
            }
        }
        return eval
    }

    private fun evaluateCharWithParent(
        ch: CharacterLayer,
        timeSec: Float,
        freeProps: Map<String, EvaluatedTransform>
    ): EvaluatedTransform {
        var eval = ChromaToonsSpriteRig.evaluateActivity(
            startTimeSec = ch.startTimeSec,
            endTimeSec = ch.endTimeSec,
            startX = ch.startX,
            startY = ch.startY,
            endX = ch.endX,
            endY = ch.endY,
            baseScale = ch.scale,
            baseFlipped = ch.flippedHorizontal,
            basePose = ch.pose,
            baseHandPose = ChromaHandPose.NEUTRAL,
            baseSpeaking = ch.isSpeaking,
            smoothMotion = ch.smoothMotion,
            keyframes = ch.activityKeyframes,
            timeSec = timeSec,
            baseRotationDeg = ch.rotationDeg,
            baseEmotion = ch.emotion,
            baseEyeBlink = ch.eyeBlink,
            baseEyeGazeX = ch.eyeGazeX,
            baseEyeGazeY = ch.eyeGazeY,
            baseEyebrowRaise = ch.eyebrowRaise,
            baseEyebrowTiltDeg = ch.eyebrowTiltDeg,
            baseHeadTiltDeg = ch.headTiltDeg,
            baseFlippedVertical = ch.flippedVertical,
            baseIkOffsets = ch.ikOffsets
        )
        val link = ch.parentLink
        val parentId = link.parentLayerId
        if (!parentId.isNullOrBlank() && eval.parentAttached) {
            freeProps[parentId]?.let { parentEval ->
                eval = eval.copy(
                    x = parentEval.x + link.offsetXNorm,
                    y = parentEval.y + link.offsetYNorm,
                    rotationDeg = eval.rotationDeg + link.rotationOffsetDeg,
                    scale = eval.scale * link.scaleMul.coerceIn(0.25f, 3f),
                    pose = link.syncPose ?: eval.pose,
                    isMoving = parentEval.isMoving || eval.isMoving
                )
            }
        }
        return eval
    }

    fun getCharacterIkHandles(
        project: StudioProject,
        selectedLayerId: String?,
        timeSec: Float,
        animTimeSec: Float = timeSec
    ): List<IkJointHandle> {
        val id = selectedLayerId ?: return emptyList()
        val w = project.aspectRatio.widthPx.toFloat().coerceAtLeast(1f)
        val h = project.aspectRatio.heightPx.toFloat().coerceAtLeast(1f)
        val freeProps = resolveFreePropMap(project, timeSec)

        project.spriteCharacters.firstOrNull { it.id == id }?.let { sp ->
            if (!sp.isVisible || timeSec < sp.startTimeSec || timeSec > sp.endTimeSec) return emptyList()
            val eval = evaluateSpriteWithParent(sp, timeSec, freeProps)
            return ChromaToonsSpriteRig.computeSpriteBoneAnchors(sp, eval, w, h, animTimeSec).ikHandles
        }
        project.characters.firstOrNull { it.id == id }?.let { ch ->
            if (!ch.isVisible || timeSec < ch.startTimeSec || timeSec > ch.endTimeSec) return emptyList()
            val eval = evaluateCharWithParent(ch, timeSec, freeProps)
            return VectorCharacterRenderer.computeVectorBoneAnchors(ch, eval, w, h, animTimeSec).ikHandles
        }
        return emptyList()
    }

    fun getSelectedObjectBounds(
        project: StudioProject,
        selectedLayerId: String?,
        timeSec: Float,
        animTimeSec: Float = timeSec
    ): StageObjectBounds? {
        val id = selectedLayerId ?: return null
        val aspect = project.aspectRatio.widthPx.toFloat() / project.aspectRatio.heightPx.coerceAtLeast(1).toFloat()
        val unitX = minOf(1f, 1f / aspect)
        val unitY = minOf(aspect, 1f)
        val freeProps = resolveFreePropMap(project, timeSec)

        project.spriteCharacters.firstOrNull { it.id == id }?.let { sp ->
            if (!sp.isVisible || timeSec < sp.startTimeSec || timeSec > sp.endTimeSec) return null
            val eval = evaluateSpriteWithParent(sp, timeSec, freeProps)
            val anim = VideoFrameExtractor.evaluateAnimation(sp.animation, animTimeSec - sp.startTimeSec)
            val sc = eval.scale * anim.scaleMul * sp.rigProportionScale
            val halfWUnits = if (sp.rigMode == com.example.model.PngRigMode.SINGLE_PNG_FACE_RIG) {
                val cachedBmp = ChromaToonsSpriteRig.loadFullPngPreserveQuality(null, sp.spriteSheetPath)
                val bmpAspect = cachedBmp?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: 0.75f
                (133f * bmpAspect).coerceIn(48f, 165f)
            } else {
                76f
            }
            return StageObjectBounds(
                id = sp.id,
                centerXNorm = eval.x + anim.offsetXNorm,
                centerYNorm = eval.y + anim.offsetYNorm - (21.5f / 460f) * sc * unitY,
                halfWNorm = (halfWUnits / 460f) * sc * unitX,
                halfHNorm = (133.5f / 460f) * sc * unitY,
                rotationDeg = eval.rotationDeg,
                currentScale = eval.scale,
                isLocked = sp.isLocked
            )
        }

        project.characters.firstOrNull { it.id == id }?.let { ch ->
            if (!ch.isVisible || timeSec < ch.startTimeSec || timeSec > ch.endTimeSec) return null
            val eval = evaluateCharWithParent(ch, timeSec, freeProps)
            val anim = VideoFrameExtractor.evaluateAnimation(ch.animation, animTimeSec - ch.startTimeSec)
            val sc = eval.scale * anim.scaleMul
            return StageObjectBounds(
                id = ch.id,
                centerXNorm = eval.x + anim.offsetXNorm,
                centerYNorm = eval.y + anim.offsetYNorm - (10f / 480f) * sc * unitY,
                halfWNorm = (62f / 480f) * sc * unitX,
                halfHNorm = (115f / 480f) * sc * unitY,
                rotationDeg = eval.rotationDeg,
                currentScale = eval.scale,
                isLocked = ch.isLocked
            )
        }

        project.videos.firstOrNull { it.id == id }?.let { vid ->
            if (!vid.isVisible || timeSec < vid.startTimeSec || timeSec > vid.endTimeSec) return null
            val eval = ChromaToonsSpriteRig.evaluateActivity(
                vid.startTimeSec, vid.endTimeSec, vid.startX, vid.startY, vid.endX, vid.endY,
                vid.scale, vid.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, vid.smoothMotion,
                vid.activityKeyframes, timeSec, vid.rotationDeg, baseFlippedVertical = vid.flippedVertical
            )
            val anim = VideoFrameExtractor.evaluateAnimation(vid.animation, animTimeSec - vid.startTimeSec)
            val sc = eval.scale * anim.scaleMul
            return StageObjectBounds(
                id = vid.id,
                centerXNorm = eval.x + anim.offsetXNorm,
                centerYNorm = eval.y + anim.offsetYNorm,
                halfWNorm = 0.32f * sc * unitX,
                halfHNorm = 0.28f * sc * unitY,
                rotationDeg = eval.rotationDeg,
                currentScale = eval.scale,
                isLocked = vid.isLocked
            )
        }

        project.props.firstOrNull { it.id == id }?.let { pr ->
            if (!pr.isVisible || timeSec < pr.startTimeSec || timeSec > pr.endTimeSec) return null
            val eval = resolvePropWithParent(pr, project, timeSec, animTimeSec, freeProps)
            val anim = VideoFrameExtractor.evaluateAnimation(pr.animation, animTimeSec - pr.startTimeSec)
            val sc = eval.scale * anim.scaleMul
            return StageObjectBounds(
                id = pr.id,
                centerXNorm = eval.x + anim.offsetXNorm,
                centerYNorm = eval.y + anim.offsetYNorm,
                halfWNorm = 0.135f * sc * unitX,
                halfHNorm = 0.135f * sc * unitY,
                rotationDeg = eval.rotationDeg,
                currentScale = eval.scale,
                isLocked = pr.isLocked
            )
        }

        project.shapes.firstOrNull { it.id == id }?.let { sh ->
            if (!sh.isVisible || timeSec < sh.startTimeSec || timeSec > sh.endTimeSec) return null
            val eval = ChromaToonsSpriteRig.evaluateActivity(
                sh.startTimeSec, sh.endTimeSec, sh.startX, sh.startY, sh.endX, sh.endY,
                sh.scale, sh.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, sh.smoothMotion,
                sh.activityKeyframes, timeSec, sh.rotationDeg, baseFlippedVertical = sh.flippedVertical
            )
            val anim = VideoFrameExtractor.evaluateAnimation(sh.animation, animTimeSec - sh.startTimeSec)
            val sc = eval.scale * anim.scaleMul
            return StageObjectBounds(
                id = sh.id,
                centerXNorm = eval.x + anim.offsetXNorm,
                centerYNorm = eval.y + anim.offsetYNorm,
                halfWNorm = 0.138f * sc * unitX,
                halfHNorm = 0.138f * sc * unitY,
                rotationDeg = eval.rotationDeg,
                currentScale = eval.scale,
                isLocked = sh.isLocked
            )
        }

        project.textOverlays.firstOrNull { it.id == id }?.let { tx ->
            if (!tx.isVisible || timeSec < tx.startTimeSec || timeSec > tx.endTimeSec) return null
            val anim = VideoFrameExtractor.evaluateAnimation(tx.animation, animTimeSec - tx.startTimeSec)
            val defY = when (tx.trackType) {
                com.example.model.TextTrackType.HEADLINE_BANNER -> 0.12f
                com.example.model.TextTrackType.CENTER_CAPTION -> 0.50f
                com.example.model.TextTrackType.DIALOGUE_SUBTITLE -> 0.82f
                com.example.model.TextTrackType.BOTTOM_WATERMARK -> 0.92f
            }
            val w = project.aspectRatio.widthPx.toFloat().coerceAtLeast(1f)
            val h = project.aspectRatio.heightPx.toFloat().coerceAtLeast(1f)
            val anchorHead = tx.attachedCharacterId?.let { charId ->
                findCharHeadAnchorNorm(project, charId, timeSec, animTimeSec, w, h, freeProps)
            }
            return StageObjectBounds(
                id = tx.id,
                centerXNorm = (anchorHead?.let { it.first + tx.attachOffsetX } ?: tx.posX ?: 0.5f) + anim.offsetXNorm,
                centerYNorm = (anchorHead?.let { it.second + tx.attachOffsetY } ?: tx.posY ?: defY) + anim.offsetYNorm,
                halfWNorm = (0.36f * tx.scale * anim.scaleMul).coerceIn(0.14f, 0.48f),
                halfHNorm = (0.068f * tx.scale * anim.scaleMul).coerceIn(0.04f, 0.28f),
                rotationDeg = tx.rotationDeg,
                currentScale = tx.scale,
                isLocked = tx.isLocked
            )
        }

        return null
    }

    private fun findCharHeadAnchorNorm(
        project: StudioProject,
        charId: String,
        timeSec: Float,
        animTimeSec: Float,
        stageWidth: Float,
        stageHeight: Float,
        freeProps: Map<String, EvaluatedTransform>
    ): Pair<Float, Float>? {
        project.spriteCharacters.firstOrNull { it.id == charId }?.let { sp ->
            if (!sp.isVisible || timeSec < sp.startTimeSec || timeSec > sp.endTimeSec) return null
            val eval = evaluateSpriteWithParent(sp, timeSec, freeProps)
            return ChromaToonsSpriteRig.computeSpriteBoneAnchors(sp, eval, stageWidth, stageHeight, animTimeSec).headNorm
        }
        project.characters.firstOrNull { it.id == charId }?.let { ch ->
            if (!ch.isVisible || timeSec < ch.startTimeSec || timeSec > ch.endTimeSec) return null
            val eval = evaluateCharWithParent(ch, timeSec, freeProps)
            return VectorCharacterRenderer.computeVectorBoneAnchors(ch, eval, stageWidth, stageHeight, animTimeSec).headNorm
        }
        return null
    }

    private fun resolvePropWithParent(
        prop: PropLayer,
        project: StudioProject,
        timeSec: Float,
        animTimeSec: Float,
        freeProps: Map<String, EvaluatedTransform>
    ): EvaluatedTransform {
        var eval = ChromaToonsSpriteRig.evaluateActivity(
            prop.startTimeSec, prop.endTimeSec, prop.startX, prop.startY, prop.endX, prop.endY,
            prop.scale, prop.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false,
            prop.smoothMotion, prop.activityKeyframes, timeSec, prop.rotationDeg,
            baseFlippedVertical = prop.flippedVertical
        )
        val link = prop.parentLink
        val parentId = link.parentLayerId
        if (!parentId.isNullOrBlank() && link.targetBone != BoneAttachmentTarget.NONE && eval.parentAttached) {
            val w = project.aspectRatio.widthPx.toFloat().coerceAtLeast(1f)
            val h = project.aspectRatio.heightPx.toFloat().coerceAtLeast(1f)
            val anchors = project.spriteCharacters.firstOrNull { it.id == parentId }?.let { sp ->
                if (sp.isVisible && timeSec >= sp.startTimeSec && timeSec <= sp.endTimeSec) {
                    val ce = evaluateSpriteWithParent(sp, timeSec, freeProps)
                    ChromaToonsSpriteRig.computeSpriteBoneAnchors(sp, ce, w, h, animTimeSec)
                } else null
            } ?: project.characters.firstOrNull { it.id == parentId }?.let { ch ->
                if (ch.isVisible && timeSec >= ch.startTimeSec && timeSec <= ch.endTimeSec) {
                    val ce = evaluateCharWithParent(ch, timeSec, freeProps)
                    VectorCharacterRenderer.computeVectorBoneAnchors(ch, ce, w, h, animTimeSec)
                } else null
            }
            if (anchors != null) {
                val (bonePt, boneAngleDeg) = when (link.targetBone) {
                    BoneAttachmentTarget.LEFT_HAND -> anchors.leftHandNorm to anchors.leftHandAngleDeg
                    BoneAttachmentTarget.RIGHT_HAND -> anchors.rightHandNorm to anchors.rightHandAngleDeg
                    BoneAttachmentTarget.HEAD -> anchors.headNorm to anchors.rotationDeg
                    BoneAttachmentTarget.TORSO, BoneAttachmentTarget.VEHICLE_SEAT -> anchors.torsoNorm to anchors.rotationDeg
                    BoneAttachmentTarget.NONE -> (anchors.centerXNorm to anchors.centerYNorm) to anchors.rotationDeg
                }
                eval = eval.copy(
                    x = bonePt.first + link.offsetXNorm,
                    y = bonePt.second + link.offsetYNorm,
                    rotationDeg = eval.rotationDeg + boneAngleDeg + link.rotationOffsetDeg,
                    flipped = eval.flipped xor anchors.flippedHorizontal,
                    scale = eval.scale * anchors.scale * link.scaleMul.coerceIn(0.25f, 3f)
                )
            }
        }
        return eval
    }

    private fun buildColorGradingMatrix(grading: ColorGradingConfig): ColorMatrix? {
        val hasChange = abs(grading.brightness) > 0.01f ||
            abs(grading.contrast - 1f) > 0.01f ||
            abs(grading.saturation - 1f) > 0.01f
        if (!hasChange) return null

        val cm = ColorMatrix()
        val sat = ColorMatrix().apply { setSaturation(grading.saturation.coerceIn(0f, 2f)) }
        cm.postConcat(sat)

        val c = grading.contrast.coerceIn(0.4f, 2.0f)
        val b = (grading.brightness.coerceIn(-0.5f, 0.5f)) * 255f
        val t = (1f - c) * 128f + b
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, t,
                0f, c, 0f, 0f, t,
                0f, 0f, c, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
        cm.postConcat(contrastMatrix)
        return cm
    }

    fun renderFrame(
        canvas: Canvas,
        project: StudioProject,
        width: Float,
        height: Float,
        timeSec: Float,
        audioAmplitude: Float,
        context: Context? = null,
        selectedLayerId: String? = null,
        selectedCharacterId: String? = null,
        selectedPropId: String? = null,
        showSelectionOverlay: Boolean = false,
        animTimeSec: Float = timeSec,
        exactForExport: Boolean = false,
        applyPreviewCamera: Boolean = true
    ) {
        val activeSelId = selectedLayerId ?: selectedCharacterId ?: selectedPropId

        val gradingMatrix = buildColorGradingMatrix(project.colorGrading)
        val rootSave = if (gradingMatrix != null) {
            gradingPaint.colorFilter = ColorMatrixColorFilter(gradingMatrix)
            canvas.saveLayer(0f, 0f, width, height, gradingPaint)
        } else {
            canvas.save()
        }
        canvas.clipRect(0f, 0f, width, height)

        // Camera Shake FX (applied consistently in preview & export)
        if (project.cameraShakePreset != CameraShakePreset.NONE) {
            val (ampPx, freq) = when (project.cameraShakePreset) {
                CameraShakePreset.SUBTLE_HANDHELD -> minOf(width, height) * 0.006f to 5.5f
                CameraShakePreset.ACTION_IMPACT -> minOf(width, height) * 0.018f to 22f
                CameraShakePreset.EARTHQUAKE -> minOf(width, height) * 0.028f to 31f
                CameraShakePreset.NONE -> 0f to 0f
            }
            val shakeX = sin(animTimeSec * freq) * ampPx
            val shakeY = cos(animTimeSec * freq * 1.37f) * ampPx * 0.8f
            canvas.translate(shakeX, shakeY)
        }

        // Apply Editing View Camera Zoom & Pan ONLY in preview — NEVER on export
        if (applyPreviewCamera && !exactForExport) {
            val zoom = project.cameraZoom.coerceIn(0.4f, 4.0f)
            canvas.translate(width / 2f + project.cameraPanX * width, height / 2f + project.cameraPanY * height)
            canvas.scale(zoom, zoom)
            canvas.translate(-width / 2f, -height / 2f)
        }

        // 1. Active & Outgoing Scene Keyframes + Centered Middle Scene Transitions
        val sortedScenes = project.sceneKeyframes.sortedBy { it.timestampSec }
        val activeScene: SceneKeyframe? = sortedScenes
            .filter { timeSec >= it.timestampSec && timeSec <= it.timestampSec + it.durationSec }
            .maxByOrNull { it.timestampSec }
            ?: sortedScenes.filter { it.timestampSec <= timeSec }.maxByOrNull { it.timestampSec }
            ?: sortedScenes.firstOrNull()

        var junctionMatch: Triple<SceneKeyframe, SceneKeyframe, Float>? = null
        for (i in 1 until sortedScenes.size) {
            val prev = sortedScenes[i - 1]
            val next = sortedScenes[i]
            if (next.transition == SceneTransitionType.NONE) continue
            val prevEnd = prev.timestampSec + prev.durationSec
            val seamDur = next.transitionDurationSec.coerceIn(0.12f, 2.5f)
            val isContiguous = abs(prevEnd - next.timestampSec) <= 0.45f
            val winStart = if (isContiguous) next.timestampSec - seamDur * 0.5f else next.timestampSec
            val winEnd = if (isContiguous) next.timestampSec + seamDur * 0.5f else next.timestampSec + seamDur
            if (timeSec in winStart..winEnd) {
                val p = ((timeSec - winStart) / (winEnd - winStart).coerceAtLeast(0.05f)).coerceIn(0f, 1f)
                junctionMatch = Triple(prev, next, p)
                break
            }
        }

        val parallaxShift = project.cameraPanX
        if (junctionMatch != null) {
            val (prevSc, nextSc, p) = junctionMatch
            renderBackgroundTransitionPair(
                canvas = canvas,
                width = width,
                height = height,
                chromaKeyEnabled = project.chromaKeyEnabled,
                bgPreset = project.bgPreset,
                parallaxShift = parallaxShift,
                animTimeSec = animTimeSec,
                prevScene = prevSc,
                nextScene = nextSc,
                transition = nextSc.transition,
                pRaw = p
            )
        } else {
            VectorSceneRenderer.renderBackground(
                canvas = canvas,
                width = width,
                height = height,
                chromaKeyEnabled = project.chromaKeyEnabled,
                activeScene = activeScene,
                timeSec = animTimeSec,
                fallbackBgPreset = project.bgPreset,
                parallaxShiftNorm = parallaxShift
            )
        }

        // 2. Neighbor Maps for Seamless Middle Transitions + Parent-Child Links
        val sortedVideos = project.videos.sortedBy { it.startTimeSec }
        val sortedSprites = project.spriteCharacters.sortedBy { it.startTimeSec }
        val sortedChars = project.characters.sortedBy { it.startTimeSec }
        val sortedShapes = project.shapes.sortedBy { it.startTimeSec }
        val sortedProps = project.props.sortedBy { it.startTimeSec }
        val sortedTexts = project.textOverlays.sortedBy { it.startTimeSec }

        fun <T> computeNeighborMap(items: List<T>, startOf: (T) -> Float, endOf: (T) -> Float, idOf: (T) -> String): Map<String, Pair<Float?, Float?>> {
            val m = HashMap<String, Pair<Float?, Float?>>(items.size)
            for (i in items.indices) {
                val prevEnd = if (i > 0) endOf(items[i - 1]) else null
                val nextStart = if (i + 1 < items.size) startOf(items[i + 1]) else null
                m[idOf(items[i])] = prevEnd to nextStart
            }
            return m
        }

        val videoNeighbors = computeNeighborMap(sortedVideos, { it.startTimeSec }, { it.endTimeSec }, { it.id })
        val spriteNeighbors = computeNeighborMap(sortedSprites, { it.startTimeSec }, { it.endTimeSec }, { it.id })
        val charNeighbors = computeNeighborMap(sortedChars, { it.startTimeSec }, { it.endTimeSec }, { it.id })
        val shapeNeighbors = computeNeighborMap(sortedShapes, { it.startTimeSec }, { it.endTimeSec }, { it.id })
        val propNeighbors = computeNeighborMap(sortedProps, { it.startTimeSec }, { it.endTimeSec }, { it.id })
        val textNeighbors = computeNeighborMap(sortedTexts, { it.startTimeSec }, { it.endTimeSec }, { it.id })

        val freeProps = resolveFreePropMap(project, timeSec)
        val spriteEvalMap = HashMap<String, EvaluatedTransform>()
        val charEvalMap = HashMap<String, EvaluatedTransform>()
        val charAnchors = HashMap<String, ResolvedCharacterAnchors>()

        for (sp in project.spriteCharacters) {
            if (!sp.isVisible) continue
            val (prevEnd, nextStart) = spriteNeighbors[sp.id] ?: (null to null)
            val pass = computeObjectTransitionPass(sp.startTimeSec, sp.endTimeSec, sp.inTransition, sp.outTransition, sp.transitionDurationSec, timeSec, prevEnd, nextStart)
            if (pass.isVisibleNow) {
                val ev = evaluateSpriteWithParent(sp, pass.effectiveTimeSec, freeProps)
                spriteEvalMap[sp.id] = ev
                charAnchors[sp.id] = ChromaToonsSpriteRig.computeSpriteBoneAnchors(sp, ev, width, height, animTimeSec)
            }
        }
        for (ch in project.characters) {
            if (!ch.isVisible) continue
            val (prevEnd, nextStart) = charNeighbors[ch.id] ?: (null to null)
            val pass = computeObjectTransitionPass(ch.startTimeSec, ch.endTimeSec, ch.inTransition, ch.outTransition, ch.transitionDurationSec, timeSec, prevEnd, nextStart)
            if (pass.isVisibleNow) {
                val ev = evaluateCharWithParent(ch, pass.effectiveTimeSec, freeProps)
                charEvalMap[ch.id] = ev
                charAnchors[ch.id] = VectorCharacterRenderer.computeVectorBoneAnchors(ch, ev, width, height, animTimeSec)
            }
        }

        // 2b. Optional Onion Skinning (ghost prev & next keyframes behind active character)
        if (project.onionSkinEnabled && !exactForExport && activeSelId != null) {
            renderOnionSkinGhosts(
                canvas = canvas,
                project = project,
                selectedId = activeSelId,
                width = width,
                height = height,
                timeSec = timeSec,
                context = context
            )
        }

        // 3. Z-Sorted Scene Layers with Object Middle/In/Out Transitions
        val combined = buildList {
            project.videos.forEach { add(RenderableLayer.Video(it)) }
            project.shapes.forEach { add(RenderableLayer.Shape(it)) }
            project.characters.forEach { add(RenderableLayer.Char(it)) }
            project.spriteCharacters.forEach { add(RenderableLayer.SpriteChar(it)) }
            project.props.forEach { add(RenderableLayer.Prop(it)) }
        }.sortedBy { it.zOrder }

        for (item in combined) {
            when (item) {
                is RenderableLayer.Video -> {
                    val v = item.layer
                    if (!v.isVisible) continue
                    val (prevEnd, nextStart) = videoNeighbors[v.id] ?: (null to null)
                    val pass = computeObjectTransitionPass(v.startTimeSec, v.endTimeSec, v.inTransition, v.outTransition, v.transitionDurationSec, timeSec, prevEnd, nextStart)
                    if (!pass.isVisibleNow) continue
                    val vEval = ChromaToonsSpriteRig.evaluateActivity(
                        v.startTimeSec, v.endTimeSec, v.startX, v.startY, v.endX, v.endY,
                        v.scale, v.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, v.smoothMotion,
                        v.activityKeyframes, pass.effectiveTimeSec, v.rotationDeg, baseFlippedVertical = v.flippedVertical
                    )
                    renderWithObjectTransition(canvas, width, height, vEval.x * width, vEval.y * height, pass) {
                        renderVideoLayer(
                            canvas = canvas,
                            video = v,
                            stageWidth = width,
                            stageHeight = height,
                            timeSec = pass.effectiveTimeSec,
                            animTimeSec = animTimeSec,
                            isSelected = showSelectionOverlay && v.id == activeSelId,
                            exactForExport = exactForExport,
                            chromaKeyConfig = project.chromaKeyConfig
                        )
                    }
                }
                is RenderableLayer.Shape -> {
                    val s = item.layer
                    if (!s.isVisible) continue
                    val (prevEnd, nextStart) = shapeNeighbors[s.id] ?: (null to null)
                    val pass = computeObjectTransitionPass(s.startTimeSec, s.endTimeSec, s.inTransition, s.outTransition, s.transitionDurationSec, timeSec, prevEnd, nextStart)
                    if (!pass.isVisibleNow) continue
                    val sEval = ChromaToonsSpriteRig.evaluateActivity(
                        s.startTimeSec, s.endTimeSec, s.startX, s.startY, s.endX, s.endY,
                        s.scale, s.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, s.smoothMotion,
                        s.activityKeyframes, pass.effectiveTimeSec, s.rotationDeg, baseFlippedVertical = s.flippedVertical
                    )
                    renderWithObjectTransition(canvas, width, height, sEval.x * width, sEval.y * height, pass) {
                        renderShapeLayer(
                            canvas = canvas,
                            shape = s,
                            stageWidth = width,
                            stageHeight = height,
                            timeSec = pass.effectiveTimeSec,
                            animTimeSec = animTimeSec,
                            isSelected = showSelectionOverlay && s.id == activeSelId
                        )
                    }
                }
                is RenderableLayer.Char -> {
                    val ch = item.layer
                    if (!ch.isVisible) continue
                    val (prevEnd, nextStart) = charNeighbors[ch.id] ?: (null to null)
                    val pass = computeObjectTransitionPass(ch.startTimeSec, ch.endTimeSec, ch.inTransition, ch.outTransition, ch.transitionDurationSec, timeSec, prevEnd, nextStart)
                    if (!pass.isVisibleNow) continue
                    val ev = charEvalMap[ch.id] ?: continue
                    renderWithObjectTransition(canvas, width, height, ev.x * width, ev.y * height, pass) {
                        VectorCharacterRenderer.renderCharacter(
                            canvas = canvas,
                            layer = ch,
                            stageWidth = width,
                            stageHeight = height,
                            timeSec = pass.effectiveTimeSec,
                            audioAmplitude = audioAmplitude,
                            isSelected = showSelectionOverlay && ch.id == activeSelId,
                            animTimeSec = animTimeSec,
                            overrideEval = ev
                        )
                    }
                }
                is RenderableLayer.SpriteChar -> {
                    val sp = item.layer
                    if (!sp.isVisible) continue
                    val (prevEnd, nextStart) = spriteNeighbors[sp.id] ?: (null to null)
                    val pass = computeObjectTransitionPass(sp.startTimeSec, sp.endTimeSec, sp.inTransition, sp.outTransition, sp.transitionDurationSec, timeSec, prevEnd, nextStart)
                    if (!pass.isVisibleNow) continue
                    val ev = spriteEvalMap[sp.id] ?: continue
                    renderWithObjectTransition(canvas, width, height, ev.x * width, ev.y * height, pass) {
                        ChromaToonsSpriteRig.renderSpriteCharacter(
                            context = context,
                            canvas = canvas,
                            layer = sp,
                            stageWidth = width,
                            stageHeight = height,
                            timeSec = pass.effectiveTimeSec,
                            animTimeSec = animTimeSec,
                            audioAmplitude = audioAmplitude,
                            isSelected = showSelectionOverlay && sp.id == activeSelId,
                            overrideEval = ev
                        )
                    }
                }
                is RenderableLayer.Prop -> {
                    val pr = item.layer
                    if (!pr.isVisible) continue
                    val (prevEnd, nextStart) = propNeighbors[pr.id] ?: (null to null)
                    val pass = computeObjectTransitionPass(pr.startTimeSec, pr.endTimeSec, pr.inTransition, pr.outTransition, pr.transitionDurationSec, timeSec, prevEnd, nextStart)
                    if (!pass.isVisibleNow) continue
                    val propEval = resolvePropWithParent(pr, project, pass.effectiveTimeSec, animTimeSec, freeProps)
                    renderWithObjectTransition(canvas, width, height, propEval.x * width, propEval.y * height, pass) {
                        VectorSceneRenderer.renderPropLayer(
                            canvas = canvas,
                            prop = pr,
                            stageWidth = width,
                            stageHeight = height,
                            timeSec = pass.effectiveTimeSec,
                            isSelected = showSelectionOverlay && pr.id == activeSelId,
                            animTimeSec = animTimeSec,
                            overrideEval = propEval,
                            chromaKeyConfig = project.chromaKeyConfig
                        )
                    }
                }
            }
        }

        // 4. Text Overlays & Attached Character Speech Bubbles with Object Transitions
        for (overlay in project.textOverlays) {
            if (!overlay.isVisible) continue
            val (prevEnd, nextStart) = textNeighbors[overlay.id] ?: (null to null)
            val pass = computeObjectTransitionPass(overlay.startTimeSec, overlay.endTimeSec, overlay.inTransition, overlay.outTransition, overlay.transitionDurationSec, timeSec, prevEnd, nextStart)
            if (!pass.isVisibleNow) continue
            val attachedHead = overlay.attachedCharacterId?.let { charAnchors[it]?.headNorm }
            val px = ((attachedHead?.first ?: overlay.posX ?: 0.5f)) * width
            val py = ((attachedHead?.second ?: overlay.posY ?: 0.5f)) * height
            renderWithObjectTransition(canvas, width, height, px, py, pass) {
                VectorSceneRenderer.renderTextOverlay(
                    canvas = canvas,
                    overlay = overlay,
                    stageWidth = width,
                    stageHeight = height,
                    timeSec = pass.effectiveTimeSec,
                    isSelected = showSelectionOverlay && overlay.id == activeSelId,
                    animTimeSec = animTimeSec,
                    attachedHeadNorm = attachedHead
                )
            }
        }

        canvas.restoreToCount(rootSave)
    }

    private fun renderOnionSkinGhosts(
        canvas: Canvas,
        project: StudioProject,
        selectedId: String,
        width: Float,
        height: Float,
        timeSec: Float,
        context: Context?
    ) {
        project.spriteCharacters.firstOrNull { it.id == selectedId }?.let { sp ->
            val sorted = sp.activityKeyframes.sortedBy { it.timeSec }
            val prevKf = sorted.lastOrNull { it.timeSec < timeSec - 0.04f }
            val nextKf = sorted.firstOrNull { it.timeSec > timeSec + 0.04f }
            listOfNotNull(prevKf, nextKf).forEach { kf ->
                val ghostLayer = sp.copy(opacity = 0.24f, isSpeaking = false)
                ChromaToonsSpriteRig.renderSpriteCharacter(
                    context = context,
                    canvas = canvas,
                    layer = ghostLayer,
                    stageWidth = width,
                    stageHeight = height,
                    timeSec = kf.timeSec,
                    animTimeSec = kf.timeSec,
                    audioAmplitude = 0f,
                    isSelected = false
                )
            }
            return
        }
        project.characters.firstOrNull { it.id == selectedId }?.let { ch ->
            val sorted = ch.activityKeyframes.sortedBy { it.timeSec }
            val prevKf = sorted.lastOrNull { it.timeSec < timeSec - 0.04f }
            val nextKf = sorted.firstOrNull { it.timeSec > timeSec + 0.04f }
            listOfNotNull(prevKf, nextKf).forEach { kf ->
                val ghostLayer = ch.copy(opacity = 0.24f, isSpeaking = false)
                VectorCharacterRenderer.renderCharacter(
                    canvas = canvas,
                    layer = ghostLayer,
                    stageWidth = width,
                    stageHeight = height,
                    timeSec = kf.timeSec,
                    audioAmplitude = 0f,
                    isSelected = false,
                    animTimeSec = kf.timeSec
                )
            }
        }
    }

    private fun renderVideoLayer(
        canvas: Canvas,
        video: VideoLayer,
        stageWidth: Float,
        stageHeight: Float,
        timeSec: Float,
        animTimeSec: Float,
        isSelected: Boolean,
        exactForExport: Boolean,
        chromaKeyConfig: ChromaKeyConfig
    ) {
        if (!video.isVisible || timeSec < video.startTimeSec || timeSec > video.endTimeSec) return
        val eval = ChromaToonsSpriteRig.evaluateActivity(
            startTimeSec = video.startTimeSec,
            endTimeSec = video.endTimeSec,
            startX = video.startX,
            startY = video.startY,
            endX = video.endX,
            endY = video.endY,
            baseScale = video.scale,
            baseFlipped = video.flippedHorizontal,
            basePose = CharacterPose.STANDING,
            baseHandPose = ChromaHandPose.NEUTRAL,
            baseSpeaking = false,
            smoothMotion = video.smoothMotion,
            keyframes = video.activityKeyframes,
            timeSec = timeSec,
            baseRotationDeg = video.rotationDeg,
            baseFlippedVertical = video.flippedVertical
        )

        val clipElapsed = (timeSec - video.startTimeSec).coerceAtLeast(0f)
        val trimRange = (video.trimEndSec - video.trimStartSec).coerceAtLeast(0.5f)
        val loopPos = (clipElapsed * video.speed) % trimRange
        val rawSourceTime = if (video.isReversed) {
            (video.trimEndSec - loopPos).coerceIn(video.trimStartSec, video.trimEndSec)
        } else {
            video.trimStartSec + loopPos
        }
        val rawBmp = VideoFrameExtractor.getFrameBitmap(
            filePath = video.filePath,
            sourceTimeSec = rawSourceTime,
            exactForExport = exactForExport
        ) ?: return
        val bmp = if (chromaKeyConfig.enabled) {
            VideoFrameExtractor.applyChromaKeyCached(rawBmp, chromaKeyConfig)
        } else rawBmp

        val animState = VideoFrameExtractor.evaluateAnimation(video.animation, animTimeSec - video.startTimeSec)
        val x = (eval.x + animState.offsetXNorm) * stageWidth
        val y = (eval.y + animState.offsetYNorm) * stageHeight
        val sc = eval.scale * animState.scaleMul

        val cl = video.cropLeft.coerceIn(0f, 0.85f)
        val ct = video.cropTop.coerceIn(0f, 0.85f)
        val cr = video.cropRight.coerceIn(cl + 0.1f, 1f)
        val cb = video.cropBottom.coerceIn(ct + 0.1f, 1f)
        val srcRect = Rect(
            (cl * bmp.width).toInt().coerceIn(0, bmp.width - 1),
            (ct * bmp.height).toInt().coerceIn(0, bmp.height - 1),
            (cr * bmp.width).toInt().coerceIn(1, bmp.width),
            (cb * bmp.height).toInt().coerceIn(1, bmp.height)
        )
        val srcAspect = srcRect.width().coerceAtLeast(1).toFloat() / srcRect.height().coerceAtLeast(1).toFloat()
        val baseH = minOf(stageWidth, stageHeight) * 0.56f * sc
        val drawW = baseH * srcAspect.coerceIn(0.4f, 2.4f)
        val drawH = baseH

        bitmapPaint.alpha = (video.opacity * animState.alphaMul * 255f).toInt().coerceIn(0, 255)
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(eval.rotationDeg)
        val sx = if (eval.flipped) -1f else 1f
        val sy = if (eval.flippedVertical) -1f else 1f
        canvas.scale(sx, sy)
        canvas.drawBitmap(
            bmp,
            srcRect,
            RectF(-drawW / 2f, -drawH / 2f, drawW / 2f, drawH / 2f),
            bitmapPaint
        )
        canvas.restore()
        bitmapPaint.alpha = 255

        if (isSelected) {
            val strokeScale = (minOf(stageWidth, stageHeight) / 1080f).coerceAtLeast(1f)
            selStroke.strokeWidth = 2.5f * strokeScale
            val hw = drawW * 0.52f
            val hh = drawH * 0.52f
            canvas.drawRect(x - hw, y - hh, x + hw, y + hh, selStroke)
            val dr = 6.5f * strokeScale
            listOf(
                x - hw to y - hh, x to y - hh, x + hw to y - hh,
                x + hw to y, x + hw to y + hh, x to y + hh,
                x - hw to y + hh, x - hw to y
            ).forEach { (hx, hy) -> canvas.drawCircle(hx, hy, dr, selDot) }
        }
    }

    private fun renderShapeLayer(
        canvas: Canvas,
        shape: ShapeLayer,
        stageWidth: Float,
        stageHeight: Float,
        timeSec: Float,
        animTimeSec: Float,
        isSelected: Boolean
    ) {
        if (!shape.isVisible || timeSec < shape.startTimeSec || timeSec > shape.endTimeSec) return
        val eval = ChromaToonsSpriteRig.evaluateActivity(
            startTimeSec = shape.startTimeSec,
            endTimeSec = shape.endTimeSec,
            startX = shape.startX,
            startY = shape.startY,
            endX = shape.endX,
            endY = shape.endY,
            baseScale = shape.scale,
            baseFlipped = shape.flippedHorizontal,
            basePose = CharacterPose.STANDING,
            baseHandPose = ChromaHandPose.NEUTRAL,
            baseSpeaking = false,
            smoothMotion = shape.smoothMotion,
            keyframes = shape.activityKeyframes,
            timeSec = timeSec,
            baseRotationDeg = shape.rotationDeg,
            baseFlippedVertical = shape.flippedVertical
        )

        val animState = VideoFrameExtractor.evaluateAnimation(shape.animation, animTimeSec - shape.startTimeSec)
        val x = (eval.x + animState.offsetXNorm) * stageWidth
        val y = (eval.y + animState.offsetYNorm) * stageHeight
        val r = minOf(stageWidth, stageHeight) * 0.12f * eval.scale * animState.scaleMul

        shapeFillPaint.color = shape.fillColorHex.toInt()
        shapeFillPaint.alpha = (shape.opacity * animState.alphaMul * 255).toInt().coerceIn(0, 255)

        canvas.save()
        canvas.translate(x, y)
        val sx = if (eval.flipped) -1f else 1f
        val sy = if (eval.flippedVertical) -1f else 1f
        canvas.scale(sx, sy)
        canvas.rotate(eval.rotationDeg)

        when (shape.kind) {
            VectorShapeKind.CIRCLE -> canvas.drawCircle(0f, 0f, r, shapeFillPaint)
            VectorShapeKind.ROUNDED_RECT -> canvas.drawRoundRect(RectF(-r, -r, r, r), r * 0.25f, r * 0.25f, shapeFillPaint)
            VectorShapeKind.ARC -> {
                shapeStrokePaint.color = shape.fillColorHex.toInt()
                shapeStrokePaint.alpha = shapeFillPaint.alpha
                shapeStrokePaint.strokeWidth = r * 0.18f
                canvas.drawArc(RectF(-r, -r, r, r), -60f, 270f, false, shapeStrokePaint)
            }
            VectorShapeKind.STAR -> canvas.drawPath(buildStarPath(5, r * 1.3f, r * 0.52f), shapeFillPaint)
            VectorShapeKind.MULTIFOIL -> canvas.drawPath(buildMultifoilPath(5, r), shapeFillPaint)
            VectorShapeKind.TRIANGLE -> canvas.drawPath(buildPolygonPath(3, r * 1.15f), shapeFillPaint)
            VectorShapeKind.HEXAGON -> canvas.drawPath(buildPolygonPath(6, r * 1.05f), shapeFillPaint)
            VectorShapeKind.ARROW -> {
                val p = Path().apply {
                    moveTo(-r, -r * 0.3f)
                    lineTo(r * 0.2f, -r * 0.3f)
                    lineTo(r * 0.2f, -r * 0.7f)
                    lineTo(r, 0f)
                    lineTo(r * 0.2f, r * 0.7f)
                    lineTo(r * 0.2f, r * 0.3f)
                    lineTo(-r, r * 0.3f)
                    close()
                }
                canvas.drawPath(p, shapeFillPaint)
            }
        }
        canvas.restore()

        if (isSelected) {
            val strokeScale = (minOf(stageWidth, stageHeight) / 1080f).coerceAtLeast(1f)
            selStroke.strokeWidth = 2.5f * strokeScale
            val boxR = r * 1.15f
            canvas.drawRect(x - boxR, y - boxR, x + boxR, y + boxR, selStroke)
            val dr = 6.5f * strokeScale
            listOf(
                x - boxR to y - boxR, x to y - boxR, x + boxR to y - boxR,
                x + boxR to y, x + boxR to y + boxR, x to y + boxR,
                x - boxR to y + boxR, x - boxR to y
            ).forEach { (hx, hy) -> canvas.drawCircle(hx, hy, dr, selDot) }
        }
    }

    private fun buildStarPath(points: Int, outerR: Float, innerR: Float): Path {
        val path = Path()
        val total = points * 2
        for (i in 0 until total) {
            val angle = -PI / 2.0 + i * PI / points
            val rad = if (i % 2 == 0) outerR else innerR
            val px = (cos(angle) * rad).toFloat()
            val py = (sin(angle) * rad).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        return path
    }

    private fun buildPolygonPath(sides: Int, radius: Float): Path {
        val path = Path()
        for (i in 0 until sides) {
            val angle = -PI / 2.0 + i * 2.0 * PI / sides
            val px = (cos(angle) * radius).toFloat()
            val py = (sin(angle) * radius).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        return path
    }

    private fun buildMultifoilPath(lobes: Int, radius: Float): Path {
        val path = Path()
        for (i in 0..36) {
            val a = i * 2.0 * PI / 36.0
            val r = radius * (0.68f + 0.32f * cos(lobes * a).toFloat())
            val px = (cos(a) * r).toFloat()
            val py = (sin(a) * r).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        return path
    }
}
