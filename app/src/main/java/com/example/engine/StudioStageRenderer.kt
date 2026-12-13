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
import com.example.model.StudioProject
import com.example.model.VectorShapeKind
import com.example.model.VideoLayer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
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

    private val shapeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val shapeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val gradingPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val transitionAlphaPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val selStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.WHITE
    }
    private val selDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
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

        // 1. Active & Outgoing Scene Keyframes + Scene Transitions
        val sortedScenes = project.sceneKeyframes.sortedBy { it.timestampSec }
        val activeScene: SceneKeyframe? = sortedScenes
            .filter { timeSec >= it.timestampSec && timeSec <= it.timestampSec + it.durationSec }
            .maxByOrNull { it.timestampSec }
            ?: sortedScenes.filter { it.timestampSec <= timeSec }.maxByOrNull { it.timestampSec }
            ?: sortedScenes.firstOrNull()

        val activeIdx = if (activeScene != null) sortedScenes.indexOf(activeScene) else -1
        val prevScene = if (activeIdx > 0) sortedScenes[activeIdx - 1] else null
        val transDur = activeScene?.transitionDurationSec?.coerceIn(0.1f, 3.0f) ?: 0.6f
        val elapsedInScene = if (activeScene != null) timeSec - activeScene.timestampSec else 99f
        val inTransition = activeScene != null &&
            prevScene != null &&
            activeScene.transition != SceneTransitionType.NONE &&
            elapsedInScene >= 0f &&
            elapsedInScene < transDur

        val parallaxShift = project.cameraPanX
        if (inTransition && activeScene != null && prevScene != null) {
            val p = (elapsedInScene / transDur).coerceIn(0f, 1f)
            when (activeScene.transition) {
                SceneTransitionType.FADE, SceneTransitionType.CROSS_DISSOLVE -> {
                    VectorSceneRenderer.renderBackground(
                        canvas, width, height, project.chromaKeyEnabled, prevScene, animTimeSec, project.bgPreset, parallaxShift
                    )
                    transitionAlphaPaint.alpha = (p * 255f).toInt().coerceIn(0, 255)
                    val lSave = canvas.saveLayer(0f, 0f, width, height, transitionAlphaPaint)
                    VectorSceneRenderer.renderBackground(
                        canvas, width, height, project.chromaKeyEnabled, activeScene, animTimeSec, project.bgPreset, parallaxShift
                    )
                    canvas.restoreToCount(lSave)
                }
                SceneTransitionType.SLIDE -> {
                    canvas.save()
                    canvas.translate(-width * p, 0f)
                    VectorSceneRenderer.renderBackground(
                        canvas, width, height, project.chromaKeyEnabled, prevScene, animTimeSec, project.bgPreset, parallaxShift
                    )
                    canvas.restore()
                    canvas.save()
                    canvas.translate(width * (1f - p), 0f)
                    VectorSceneRenderer.renderBackground(
                        canvas, width, height, project.chromaKeyEnabled, activeScene, animTimeSec, project.bgPreset, parallaxShift
                    )
                    canvas.restore()
                }
                SceneTransitionType.ZOOM -> {
                    VectorSceneRenderer.renderBackground(
                        canvas, width, height, project.chromaKeyEnabled, prevScene, animTimeSec, project.bgPreset, parallaxShift
                    )
                    transitionAlphaPaint.alpha = (p * 255f).toInt().coerceIn(0, 255)
                    val lSave = canvas.saveLayer(0f, 0f, width, height, transitionAlphaPaint)
                    val z = 0.85f + 0.15f * p
                    canvas.scale(z, z, width / 2f, height / 2f)
                    VectorSceneRenderer.renderBackground(
                        canvas, width, height, project.chromaKeyEnabled, activeScene, animTimeSec, project.bgPreset, parallaxShift
                    )
                    canvas.restoreToCount(lSave)
                }
                SceneTransitionType.WIPE -> {
                    VectorSceneRenderer.renderBackground(
                        canvas, width, height, project.chromaKeyEnabled, prevScene, animTimeSec, project.bgPreset, parallaxShift
                    )
                    canvas.save()
                    canvas.clipRect(0f, 0f, width * p, height)
                    VectorSceneRenderer.renderBackground(
                        canvas, width, height, project.chromaKeyEnabled, activeScene, animTimeSec, project.bgPreset, parallaxShift
                    )
                    canvas.restore()
                }
                SceneTransitionType.NONE -> {
                    VectorSceneRenderer.renderBackground(
                        canvas, width, height, project.chromaKeyEnabled, activeScene, animTimeSec, project.bgPreset, parallaxShift
                    )
                }
            }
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

        // 2. Resolve Parent-Child Links + Character Anchors
        val freeProps = resolveFreePropMap(project, timeSec)
        val spriteEvalMap = HashMap<String, EvaluatedTransform>()
        val charEvalMap = HashMap<String, EvaluatedTransform>()
        val charAnchors = HashMap<String, ResolvedCharacterAnchors>()

        for (sp in project.spriteCharacters) {
            if (sp.isVisible && timeSec >= sp.startTimeSec && timeSec <= sp.endTimeSec) {
                val ev = evaluateSpriteWithParent(sp, timeSec, freeProps)
                spriteEvalMap[sp.id] = ev
                charAnchors[sp.id] = ChromaToonsSpriteRig.computeSpriteBoneAnchors(sp, ev, width, height, animTimeSec)
            }
        }
        for (ch in project.characters) {
            if (ch.isVisible && timeSec >= ch.startTimeSec && timeSec <= ch.endTimeSec) {
                val ev = evaluateCharWithParent(ch, timeSec, freeProps)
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

        // 3. Z-Sorted Scene Layers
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
                    renderVideoLayer(
                        canvas = canvas,
                        video = item.layer,
                        stageWidth = width,
                        stageHeight = height,
                        timeSec = timeSec,
                        animTimeSec = animTimeSec,
                        isSelected = showSelectionOverlay && item.layer.id == activeSelId,
                        exactForExport = exactForExport,
                        chromaKeyConfig = project.chromaKeyConfig
                    )
                }
                is RenderableLayer.Shape -> {
                    renderShapeLayer(
                        canvas = canvas,
                        shape = item.layer,
                        stageWidth = width,
                        stageHeight = height,
                        timeSec = timeSec,
                        animTimeSec = animTimeSec,
                        isSelected = showSelectionOverlay && item.layer.id == activeSelId
                    )
                }
                is RenderableLayer.Char -> {
                    VectorCharacterRenderer.renderCharacter(
                        canvas = canvas,
                        layer = item.layer,
                        stageWidth = width,
                        stageHeight = height,
                        timeSec = timeSec,
                        audioAmplitude = audioAmplitude,
                        isSelected = showSelectionOverlay && item.layer.id == activeSelId,
                        animTimeSec = animTimeSec,
                        overrideEval = charEvalMap[item.layer.id]
                    )
                }
                is RenderableLayer.SpriteChar -> {
                    ChromaToonsSpriteRig.renderSpriteCharacter(
                        context = context,
                        canvas = canvas,
                        layer = item.layer,
                        stageWidth = width,
                        stageHeight = height,
                        timeSec = timeSec,
                        animTimeSec = animTimeSec,
                        audioAmplitude = audioAmplitude,
                        isSelected = showSelectionOverlay && item.layer.id == activeSelId,
                        overrideEval = spriteEvalMap[item.layer.id]
                    )
                }
                is RenderableLayer.Prop -> {
                    if (item.layer.isVisible) {
                        val propEval = resolvePropWithParent(item.layer, project, timeSec, animTimeSec, freeProps)
                        VectorSceneRenderer.renderPropLayer(
                            canvas = canvas,
                            prop = item.layer,
                            stageWidth = width,
                            stageHeight = height,
                            timeSec = timeSec,
                            isSelected = showSelectionOverlay && item.layer.id == activeSelId,
                            animTimeSec = animTimeSec,
                            overrideEval = propEval,
                            chromaKeyConfig = project.chromaKeyConfig
                        )
                    }
                }
            }
        }

        // 4. Text Overlays & Attached Character Speech Bubbles
        for (overlay in project.textOverlays) {
            if (overlay.isVisible) {
                val attachedHead = overlay.attachedCharacterId?.let { charAnchors[it]?.headNorm }
                VectorSceneRenderer.renderTextOverlay(
                    canvas = canvas,
                    overlay = overlay,
                    stageWidth = width,
                    stageHeight = height,
                    timeSec = timeSec,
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
