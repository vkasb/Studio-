package com.example.engine

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.example.model.CharacterLayer
import com.example.model.PropLayer
import com.example.model.SceneKeyframe
import com.example.model.ShapeLayer
import com.example.model.SpriteCharacterLayer
import com.example.model.StudioProject
import com.example.model.VectorShapeKind
import kotlin.math.PI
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
    }

    private val shapeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val shapeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val selStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.WHITE
    }
    private val selDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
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
        animTimeSec: Float = timeSec
    ) {
        val activeSelId = selectedLayerId ?: selectedCharacterId ?: selectedPropId

        canvas.save()
        canvas.clipRect(0f, 0f, width, height)

        // Apply Camera Zoom & Pan around stage center
        val zoom = project.cameraZoom.coerceIn(0.6f, 2.5f)
        canvas.translate(width / 2f + project.cameraPanX * width, height / 2f + project.cameraPanY * height)
        canvas.scale(zoom, zoom)
        canvas.translate(-width / 2f, -height / 2f)

        // 1. Active Scene Keyframe at timeSec (respecting clip durationSec range)
        val activeScene: SceneKeyframe? = project.sceneKeyframes
            .filter { timeSec >= it.timestampSec && timeSec <= it.timestampSec + it.durationSec }
            .maxByOrNull { it.timestampSec }
            ?: project.sceneKeyframes
                .filter { it.timestampSec <= timeSec }
                .maxByOrNull { it.timestampSec }
            ?: project.sceneKeyframes.minByOrNull { it.timestampSec }

        VectorSceneRenderer.renderBackground(
            canvas = canvas,
            width = width,
            height = height,
            chromaKeyEnabled = project.chromaKeyEnabled,
            activeScene = activeScene,
            timeSec = animTimeSec
        )

        // 2. Z-Sorted Shapes, Vector Characters, Chroma Toons Sprite Characters & Props
        val combined = buildList {
            project.shapes.forEach { add(RenderableLayer.Shape(it)) }
            project.characters.forEach { add(RenderableLayer.Char(it)) }
            project.spriteCharacters.forEach { add(RenderableLayer.SpriteChar(it)) }
            project.props.forEach { add(RenderableLayer.Prop(it)) }
        }.sortedBy { it.zOrder }

        for (item in combined) {
            when (item) {
                is RenderableLayer.Shape -> {
                    renderShapeLayer(
                        canvas = canvas,
                        shape = item.layer,
                        stageWidth = width,
                        stageHeight = height,
                        timeSec = timeSec,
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
                        animTimeSec = animTimeSec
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
                        isSelected = showSelectionOverlay && item.layer.id == activeSelId
                    )
                }
                is RenderableLayer.Prop -> {
                    if (item.layer.isVisible) {
                        VectorSceneRenderer.renderPropLayer(
                            canvas = canvas,
                            prop = item.layer,
                            stageWidth = width,
                            stageHeight = height,
                            timeSec = timeSec,
                            isSelected = showSelectionOverlay && item.layer.id == activeSelId
                        )
                    }
                }
            }
        }

        canvas.restore()

        // 3. Text Overlays in screen space
        for (overlay in project.textOverlays) {
            if (overlay.isVisible) {
                VectorSceneRenderer.renderTextOverlay(
                    canvas = canvas,
                    overlay = overlay,
                    stageWidth = width,
                    stageHeight = height,
                    timeSec = timeSec
                )
            }
        }
    }

    private fun renderShapeLayer(
        canvas: Canvas,
        shape: ShapeLayer,
        stageWidth: Float,
        stageHeight: Float,
        timeSec: Float,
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
            basePose = com.example.model.CharacterPose.STANDING,
            baseHandPose = com.example.model.ChromaHandPose.NEUTRAL,
            baseSpeaking = false,
            smoothMotion = shape.smoothMotion,
            keyframes = shape.activityKeyframes,
            timeSec = timeSec,
            baseRotationDeg = shape.rotationDeg
        )

        val x = eval.x * stageWidth
        val y = eval.y * stageHeight
        val r = minOf(stageWidth, stageHeight) * 0.12f * eval.scale

        shapeFillPaint.color = shape.fillColorHex.toInt()
        shapeFillPaint.alpha = (shape.opacity * 255).toInt().coerceIn(0, 255)

        canvas.save()
        canvas.translate(x, y)
        if (eval.flipped) canvas.scale(-1f, 1f)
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
