package com.example.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.local.BuiltInCatalog
import com.example.model.BackgroundMode
import com.example.model.PropLayer
import com.example.model.PropSourceType
import com.example.model.SceneKeyframe
import com.example.model.ShapeLayer
import com.example.model.TextOverlayItem
import com.example.model.TextTrackType
import com.example.model.VectorShapeKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object VectorSceneRenderer {

    private val bitmapCache = object : LinkedHashMap<String, Bitmap>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean {
            return size > 24
        }
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

    fun loadCachedBitmap(path: String): Bitmap? {
        bitmapCache[path]?.let { if (!it.isRecycled) return it }
        val bmp = runCatching {
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            BitmapFactory.decodeFile(path, opts)
        }.getOrNull()
        if (bmp != null) {
            bitmapCache[path] = bmp
        }
        return bmp
    }

    fun renderBackground(
        canvas: Canvas,
        width: Float,
        height: Float,
        chromaKeyEnabled: Boolean,
        activeScene: SceneKeyframe?,
        timeSec: Float
    ) {
        if (chromaKeyEnabled || activeScene?.backgroundMode == BackgroundMode.CHROMA_GREEN) {
            canvas.drawColor(Color.parseColor("#00FF00"))
            return
        }

        if (activeScene != null && !activeScene.isVisible) {
            canvas.drawColor(Color.parseColor("#141622"))
            return
        }

        if (activeScene?.backgroundMode == BackgroundMode.SOLID_PRESET) {
            canvas.drawColor(activeScene.solidColorHex.toInt())
            return
        }

        if (activeScene?.backgroundMode == BackgroundMode.IMAGE_FILE && !activeScene.imagePath.isNullOrBlank()) {
            val bmp = loadCachedBitmap(activeScene.imagePath)
            if (bmp != null) {
                drawCenterCropBitmap(canvas, bmp, width, height)
                return
            }
        }

        val scene = BuiltInCatalog.findScene(activeScene?.vectorSceneId ?: "village_dawn")
        val horizonY = height * 0.62f

        // Sky gradient
        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(
            0f, 0f, 0f, horizonY,
            scene.skyTopHex.toInt(), scene.skyBottomHex.toInt(),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width, horizonY + 10f, paint)
        paint.shader = null

        // Celestial / Atmospheric layer
        drawAtmosphericElements(canvas, width, height, horizonY, scene.id, scene.accentHex.toInt(), timeSec)

        // Midground vector silhouettes specific to scene category
        drawSceneArchitecture(canvas, width, height, horizonY, scene.id, scene.accentHex.toInt())

        // Ground gradient
        paint.shader = LinearGradient(
            0f, horizonY, 0f, height,
            scene.groundTopHex.toInt(), scene.groundBottomHex.toInt(),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, horizonY, width, height, paint)
        paint.shader = null

        // Ground perspective lines / path
        drawGroundDetails(canvas, width, height, horizonY, scene.id, scene.accentHex.toInt())
    }

    private fun drawAtmosphericElements(
        canvas: Canvas,
        w: Float,
        h: Float,
        horizonY: Float,
        sceneId: String,
        accent: Int,
        timeSec: Float
    ) {
        val isNight = sceneId == "haunted_haveli" || sceneId == "cosmic_space" || sceneId == "newsroom_studio"
        if (isNight) {
            // Stars
            paint.color = Color.argb(190, 255, 255, 255)
            for (i in 0..24) {
                val sx = ((i * 197 + 43) % 100) / 100f * w
                val sy = ((i * 113 + 17) % 100) / 100f * (horizonY * 0.85f)
                val twinkle = 1.5f + sin(timeSec * 3f + i) * 1.2f
                canvas.drawCircle(sx, sy, twinkle.coerceAtLeast(0.8f), paint)
            }
            // Moon / Planet
            paint.color = if (sceneId == "cosmic_space") Color.parseColor("#FF6B4A") else Color.parseColor("#EAECEF")
            canvas.drawCircle(w * 0.78f, horizonY * 0.28f, minOf(w, h) * 0.08f, paint)
        } else if (sceneId != "hospital_ot" && sceneId != "cozy_living_room" && sceneId != "kitchen_studio" && sceneId != "courtroom") {
            // Sun glow
            paint.color = Color.argb(70, Color.red(accent), Color.green(accent), Color.blue(accent))
            canvas.drawCircle(w * 0.75f, horizonY * 0.35f, minOf(w, h) * 0.14f, paint)
            paint.color = accent
            canvas.drawCircle(w * 0.75f, horizonY * 0.35f, minOf(w, h) * 0.075f, paint)

            // Drifting vector clouds
            val drift = (timeSec * 14f) % (w + 260f) - 130f
            paint.color = Color.argb(140, 255, 255, 255)
            drawCloud(canvas, drift, horizonY * 0.22f, minOf(w, h) * 0.09f)
            drawCloud(canvas, (drift + w * 0.45f) % (w + 200f) - 100f, horizonY * 0.36f, minOf(w, h) * 0.07f)
        }
    }

    private fun drawCloud(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        canvas.drawCircle(cx, cy, r * 0.7f, paint)
        canvas.drawCircle(cx - r * 0.65f, cy + r * 0.15f, r * 0.52f, paint)
        canvas.drawCircle(cx + r * 0.65f, cy + r * 0.15f, r * 0.55f, paint)
        canvas.drawRoundRect(RectF(cx - r * 1.15f, cy, cx + r * 1.15f, cy + r * 0.65f), r * 0.3f, r * 0.3f, paint)
    }

    private fun drawSceneArchitecture(
        canvas: Canvas,
        w: Float,
        h: Float,
        horizonY: Float,
        sceneId: String,
        accent: Int
    ) {
        when (sceneId) {
            "village_dawn", "mustard_farm", "ancient_gurukul" -> {
                // Distant hills
                paint.color = Color.argb(160, 42, 74, 48)
                val hills = Path().apply {
                    moveTo(0f, horizonY)
                    quadTo(w * 0.25f, horizonY - h * 0.12f, w * 0.52f, horizonY)
                    quadTo(w * 0.78f, horizonY - h * 0.14f, w, horizonY)
                    close()
                }
                canvas.drawPath(hills, paint)

                // Village hut silhouette
                val hutX = w * 0.16f
                val hutW = minOf(w, h) * 0.22f
                paint.color = Color.parseColor("#E6CCB2")
                canvas.drawRect(hutX, horizonY - hutW * 0.65f, hutX + hutW, horizonY, paint)
                paint.color = Color.parseColor("#9C6644")
                val roof = Path().apply {
                    moveTo(hutX - hutW * 0.15f, horizonY - hutW * 0.62f)
                    lineTo(hutX + hutW * 0.5f, horizonY - hutW * 1.1f)
                    lineTo(hutX + hutW * 1.15f, horizonY - hutW * 0.62f)
                    close()
                }
                canvas.drawPath(roof, paint)
                // Tree
                val tx = w * 0.84f
                paint.color = Color.parseColor("#5C4033")
                canvas.drawRect(tx - hutW * 0.08f, horizonY - hutW * 0.7f, tx + hutW * 0.08f, horizonY, paint)
                paint.color = Color.parseColor("#2D6A4F")
                canvas.drawCircle(tx, horizonY - hutW * 0.85f, hutW * 0.35f, paint)
            }
            "royal_darbar", "temple_courtyard", "courtroom" -> {
                // Ornate pillars & arches
                paint.color = Color.argb(200, 120, 60, 30)
                val pillarW = w * 0.055f
                for (px in listOf(w * 0.08f, w * 0.28f, w * 0.72f - pillarW, w * 0.92f - pillarW)) {
                    canvas.drawRect(px, h * 0.12f, px + pillarW, horizonY, paint)
                }
                paint.color = accent
                canvas.drawRect(0f, h * 0.10f, w, h * 0.13f, paint)
            }
            "himalaya_ashram", "misty_forest", "battleground" -> {
                paint.color = Color.argb(200, 220, 230, 240)
                if (sceneId == "himalaya_ashram") {
                    for (i in 0..3) {
                        val px = w * (i * 0.28f)
                        val peak = Path().apply {
                            moveTo(px - w * 0.1f, horizonY)
                            lineTo(px + w * 0.18f, horizonY - h * (0.24f + (i % 2) * 0.08f))
                            lineTo(px + w * 0.45f, horizonY)
                            close()
                        }
                        paint.color = if (i % 2 == 0) Color.parseColor("#457B9D") else Color.parseColor("#A8DADC")
                        canvas.drawPath(peak, paint)
                    }
                } else {
                    paint.color = Color.argb(180, 20, 45, 32)
                    for (i in 0..7) {
                        val tx = w * (i / 7f)
                        canvas.drawCircle(tx, horizonY - h * 0.06f, minOf(w, h) * 0.09f, paint)
                    }
                }
            }
            "isro_launchpad" -> {
                // Launch tower & rocket silhouette
                val rx = w * 0.78f
                paint.color = Color.parseColor("#6C757D")
                canvas.drawRect(rx - w * 0.08f, horizonY - h * 0.34f, rx - w * 0.04f, horizonY, paint)
                paint.color = Color.WHITE
                canvas.drawRoundRect(RectF(rx, horizonY - h * 0.30f, rx + w * 0.05f, horizonY), 14f, 14f, paint)
                paint.color = accent
                canvas.drawCircle(rx + w * 0.025f, horizonY - h * 0.30f, w * 0.025f, paint)
            }
            "newsroom_studio", "hospital_ot", "cozy_living_room", "kitchen_studio" -> {
                // Studio wall panel & screen
                paint.color = Color.argb(160, 255, 255, 255)
                canvas.drawRoundRect(
                    RectF(w * 0.15f, h * 0.16f, w * 0.85f, horizonY - h * 0.05f),
                    18f,
                    18f,
                    paint
                )
                paint.color = accent
                canvas.drawRect(w * 0.15f, h * 0.16f, w * 0.85f, h * 0.18f, paint)
            }
            "city_skyline", "haunted_haveli", "cricket_stadium" -> {
                paint.color = Color.argb(210, 24, 28, 42)
                for (i in 0..8) {
                    val bx = w * (i * 0.115f)
                    val bh = h * (0.14f + ((i * 37) % 18) / 100f)
                    canvas.drawRect(bx, horizonY - bh, bx + w * 0.105f, horizonY, paint)
                }
            }
        }
    }

    private fun drawGroundDetails(
        canvas: Canvas,
        w: Float,
        h: Float,
        horizonY: Float,
        sceneId: String,
        accent: Int
    ) {
        if (sceneId == "village_dawn" || sceneId == "mustard_farm") {
            paint.color = Color.argb(110, 221, 161, 94)
            val road = Path().apply {
                moveTo(w * 0.44f, horizonY)
                lineTo(w * 0.56f, horizonY)
                lineTo(w * 0.78f, h)
                lineTo(w * 0.22f, h)
                close()
            }
            canvas.drawPath(road, paint)
        } else if (sceneId == "cricket_stadium") {
            paint.color = Color.parseColor("#E9C46A")
            canvas.drawOval(RectF(w * 0.2f, horizonY + h * 0.06f, w * 0.8f, h * 0.92f), paint)
        }
        paint.color = Color.argb(40, Color.red(accent), Color.green(accent), Color.blue(accent))
        canvas.drawRect(0f, horizonY, w, horizonY + 4f, paint)
    }

    fun renderPropLayer(
        canvas: Canvas,
        prop: PropLayer,
        stageWidth: Float,
        stageHeight: Float,
        timeSec: Float,
        isSelected: Boolean = false
    ) {
        if (timeSec < prop.startTimeSec || timeSec > prop.endTimeSec) return
        val eval = ChromaToonsSpriteRig.evaluateActivity(
            startTimeSec = prop.startTimeSec,
            endTimeSec = prop.endTimeSec,
            startX = prop.startX,
            startY = prop.startY,
            endX = prop.endX,
            endY = prop.endY,
            baseScale = prop.scale,
            baseFlipped = prop.flippedHorizontal,
            basePose = com.example.model.CharacterPose.STANDING,
            baseHandPose = com.example.model.ChromaHandPose.NEUTRAL,
            baseSpeaking = false,
            smoothMotion = prop.smoothMotion,
            keyframes = prop.activityKeyframes,
            timeSec = timeSec,
            baseRotationDeg = prop.rotationDeg
        )

        val x = eval.x * stageWidth
        val y = eval.y * stageHeight
        val baseSize = minOf(stageWidth, stageHeight) * 0.16f * eval.scale
        val alphaVal = (prop.opacity * 255).toInt().coerceIn(0, 255)
        paint.alpha = alphaVal
        textPaint.alpha = alphaVal

        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(eval.rotationDeg)
        if (eval.flipped) canvas.scale(-1f, 1f)

        when (prop.sourceType) {
            PropSourceType.BUILT_IN_VECTOR_EMOJI -> {
                textPaint.textSize = baseSize
                textPaint.textAlign = Paint.Align.CENTER
                val fm = textPaint.fontMetrics
                val baselineOffset = -(fm.ascent + fm.descent) / 2f
                canvas.drawText(prop.glyphOrPath, 0f, baselineOffset, textPaint)
            }
            PropSourceType.LOCAL_IMAGE_FILE, PropSourceType.ONLINE_CACHED_IMAGE -> {
                val bmp = loadCachedBitmap(prop.glyphOrPath)
                if (bmp != null) {
                    val aspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                    val drawW = baseSize * 1.4f * aspect.coerceIn(0.4f, 2.2f)
                    val drawH = baseSize * 1.4f
                    canvas.drawBitmap(
                        bmp,
                        null,
                        RectF(-drawW / 2f, -drawH / 2f, drawW / 2f, drawH / 2f),
                        paint
                    )
                }
            }
        }
        canvas.restore()
        paint.alpha = 255
        textPaint.alpha = 255

        if (isSelected) {
            val strokeScale = (minOf(stageWidth, stageHeight) / 1080f).coerceAtLeast(1f)
            strokePaint.color = Color.WHITE
            strokePaint.strokeWidth = 2.5f * strokeScale
            val r = baseSize * 0.78f
            canvas.drawRect(x - r, y - r, x + r, y + r, strokePaint)
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            val dr = 6.5f * strokeScale
            listOf(
                x - r to y - r, x to y - r, x + r to y - r,
                x + r to y, x + r to y + r, x to y + r,
                x - r to y + r, x - r to y
            ).forEach { (hx, hy) -> canvas.drawCircle(hx, hy, dr, paint) }
        }
    }

    fun renderTextOverlay(
        canvas: Canvas,
        overlay: TextOverlayItem,
        stageWidth: Float,
        stageHeight: Float,
        timeSec: Float
    ) {
        if (timeSec < overlay.startTimeSec || timeSec > overlay.endTimeSec || overlay.text.isBlank()) return

        val scaleFactor = minOf(stageWidth, stageHeight) / 420f
        textPaint.color = overlay.textColorHex.toInt()
        textPaint.textSize = (overlay.fontSizeSp * scaleFactor).coerceAtLeast(18f)
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textAlign = Paint.Align.LEFT

        val maxTextW = (stageWidth * 0.86f).toInt().coerceAtLeast(100)
        @Suppress("DEPRECATION")
        val layout = StaticLayout.Builder.obtain(
            overlay.text, 0, overlay.text.length, textPaint, maxTextW
        )
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(false)
            .build()

        val padX = 24f * scaleFactor * 0.5f
        val padY = 14f * scaleFactor * 0.5f
        val boxW = maxTextW + padX * 2f
        val boxH = layout.height + padY * 2f
        val left = (stageWidth - boxW) / 2f

        val top = when (overlay.trackType) {
            TextTrackType.HEADLINE_BANNER -> stageHeight * 0.06f
            TextTrackType.CENTER_CAPTION -> stageHeight * 0.50f - boxH * 0.5f
            TextTrackType.DIALOGUE_SUBTITLE -> stageHeight * 0.82f - boxH * 0.5f
            TextTrackType.BOTTOM_WATERMARK -> stageHeight * 0.92f - boxH * 0.5f
        }

        paint.style = Paint.Style.FILL
        paint.color = overlay.bgColorHex.toInt()
        canvas.drawRoundRect(RectF(left, top, left + boxW, top + boxH), 14f * scaleFactor * 0.5f, 14f * scaleFactor * 0.5f, paint)

        canvas.save()
        canvas.translate(left + padX, top + padY)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawCenterCropBitmap(canvas: Canvas, bmp: Bitmap, dstW: Float, dstH: Float) {
        val srcRatio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
        val dstRatio = dstW / dstH.coerceAtLeast(1f)
        val srcRect = if (srcRatio > dstRatio) {
            val cropW = (bmp.height * dstRatio).toInt()
            val left = (bmp.width - cropW) / 2
            Rect(left, 0, left + cropW, bmp.height)
        } else {
            val cropH = (bmp.width / dstRatio).toInt()
            val top = (bmp.height - cropH) / 2
            Rect(0, top, bmp.width, top + cropH)
        }
        canvas.drawBitmap(bmp, srcRect, RectF(0f, 0f, dstW, dstH), paint)
    }
}
