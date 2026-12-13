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
import com.example.model.ChromaKeyConfig
import com.example.model.PropLayer
import com.example.model.PropSourceType
import com.example.model.SceneKeyframe
import com.example.model.TextBubbleStyle
import com.example.model.TextOverlayItem
import com.example.model.TextTrackType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object VectorSceneRenderer {

    private val bitmapCache = object : LinkedHashMap<String, Bitmap>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean {
            return size > 24
        }
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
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
        timeSec: Float,
        fallbackBgPreset: com.example.model.StageBgPreset = com.example.model.StageBgPreset.DARK_VOID,
        parallaxShiftNorm: Float = 0f
    ) {
        if (chromaKeyEnabled || activeScene?.backgroundMode == BackgroundMode.CHROMA_GREEN) {
            canvas.drawColor(Color.parseColor("#00FF00"))
            return
        }

        if (activeScene == null) {
            val emptyColor = when (fallbackBgPreset) {
                com.example.model.StageBgPreset.CHROMA_GREEN -> Color.parseColor("#00FF00")
                com.example.model.StageBgPreset.PURE_WHITE -> Color.WHITE
                com.example.model.StageBgPreset.LIGHT_GREY -> Color.parseColor("#E6E6E6")
                com.example.model.StageBgPreset.DARK_VOID,
                com.example.model.StageBgPreset.VECTOR_SCENE -> Color.parseColor("#181C2B")
            }
            canvas.drawColor(emptyColor)
            return
        }

        if (!activeScene.isVisible) {
            canvas.drawColor(Color.parseColor("#141622"))
            return
        }

        if (activeScene.backgroundMode == BackgroundMode.SOLID_PRESET) {
            canvas.drawColor(activeScene.solidColorHex.toInt())
            return
        }

        if (activeScene.backgroundMode == BackgroundMode.IMAGE_FILE && !activeScene.imagePath.isNullOrBlank()) {
            val bmp = loadCachedBitmap(activeScene.imagePath)
            if (bmp != null) {
                val pShiftPx = parallaxShiftNorm * width * activeScene.parallaxFactor
                canvas.save()
                if (activeScene.parallaxFactor > 0.01f) {
                    canvas.scale(1.06f, 1.06f, width / 2f, height / 2f)
                    canvas.translate(pShiftPx.coerceIn(-width * 0.05f, width * 0.05f), 0f)
                }
                drawCenterCropBitmap(canvas, bmp, width, height)
                canvas.restore()
                return
            }
        }

        val scene = BuiltInCatalog.findScene(activeScene.vectorSceneId)
        val horizonY = height * 0.62f
        val pBasePx = (parallaxShiftNorm + sin(timeSec * 0.35f) * 0.03f) * width * activeScene.parallaxFactor

        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(
            0f, 0f, 0f, horizonY,
            scene.skyTopHex.toInt(), scene.skyBottomHex.toInt(),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width, horizonY + 10f, paint)
        paint.shader = null

        canvas.save()
        canvas.translate(pBasePx * 0.25f, 0f)
        drawAtmosphericElements(canvas, width, height, horizonY, scene.id, scene.accentHex.toInt(), timeSec)
        canvas.restore()

        canvas.save()
        canvas.translate(pBasePx * 0.55f, 0f)
        drawSceneArchitecture(canvas, width, height, horizonY, scene.id, scene.accentHex.toInt())
        canvas.restore()

        paint.shader = LinearGradient(
            0f, horizonY, 0f, height,
            scene.groundTopHex.toInt(), scene.groundBottomHex.toInt(),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, horizonY, width, height, paint)
        paint.shader = null

        canvas.save()
        canvas.translate(pBasePx * 0.85f, 0f)
        drawGroundDetails(canvas, width, height, horizonY, scene.id, scene.accentHex.toInt())
        canvas.restore()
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
            paint.color = Color.argb(190, 255, 255, 255)
            for (i in 0..24) {
                val sx = ((i * 197 + 43) % 100) / 100f * w
                val sy = ((i * 113 + 17) % 100) / 100f * (horizonY * 0.85f)
                val twinkle = 1.5f + sin(timeSec * 3f + i) * 1.2f
                canvas.drawCircle(sx, sy, twinkle.coerceAtLeast(0.8f), paint)
            }
            paint.color = if (sceneId == "cosmic_space") Color.parseColor("#FF6B4A") else Color.parseColor("#EAECEF")
            canvas.drawCircle(w * 0.78f, horizonY * 0.28f, minOf(w, h) * 0.08f, paint)
        } else if (sceneId != "hospital_ot" && sceneId != "cozy_living_room" && sceneId != "kitchen_studio" && sceneId != "courtroom") {
            paint.color = Color.argb(70, Color.red(accent), Color.green(accent), Color.blue(accent))
            canvas.drawCircle(w * 0.75f, horizonY * 0.35f, minOf(w, h) * 0.14f, paint)
            paint.color = accent
            canvas.drawCircle(w * 0.75f, horizonY * 0.35f, minOf(w, h) * 0.075f, paint)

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
        canvas.drawRoundRect(RectF(cx - r * 1.15f, cy, cx + r * 1.15f, cy + r.times(0.65f)), r * 0.3f, r * 0.3f, paint)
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
                paint.color = Color.argb(160, 42, 74, 48)
                val hills = Path().apply {
                    moveTo(-w * 0.1f, horizonY)
                    quadTo(w * 0.25f, horizonY - h * 0.12f, w * 0.52f, horizonY)
                    quadTo(w * 0.78f, horizonY - h * 0.14f, w * 1.1f, horizonY)
                    close()
                }
                canvas.drawPath(hills, paint)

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
                val tx = w * 0.84f
                paint.color = Color.parseColor("#5C4033")
                canvas.drawRect(tx - hutW * 0.08f, horizonY - hutW * 0.7f, tx + hutW * 0.08f, horizonY, paint)
                paint.color = Color.parseColor("#2D6A4F")
                canvas.drawCircle(tx, horizonY - hutW * 0.85f, hutW * 0.35f, paint)
            }
            "royal_darbar", "temple_courtyard", "courtroom" -> {
                paint.color = Color.argb(200, 120, 60, 30)
                val pillarW = w * 0.055f
                for (px in listOf(w * 0.08f, w * 0.28f, w * 0.72f - pillarW, w * 0.92f - pillarW)) {
                    canvas.drawRect(px, h * 0.12f, px + pillarW, horizonY, paint)
                }
                paint.color = accent
                canvas.drawRect(-w * 0.1f, h * 0.10f, w * 1.1f, h * 0.13f, paint)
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
                val rx = w * 0.78f
                paint.color = Color.parseColor("#6C757D")
                canvas.drawRect(rx - w * 0.08f, horizonY - h * 0.34f, rx - w * 0.04f, horizonY, paint)
                paint.color = Color.WHITE
                canvas.drawRoundRect(RectF(rx, horizonY - h * 0.30f, rx + w * 0.05f, horizonY), 14f, 14f, paint)
                paint.color = accent
                canvas.drawCircle(rx + w * 0.025f, horizonY - h * 0.30f, w * 0.025f, paint)
            }
            "newsroom_studio", "hospital_ot", "cozy_living_room", "kitchen_studio" -> {
                paint.color = Color.argb(160, 255, 255, 255)
                canvas.drawRoundRect(
                    RectF(w * 0.15f, h * 0.16f, w * 0.85f, horizonY - h * 0.05f),
                    18f, 18f, paint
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
        canvas.drawRect(-w * 0.1f, horizonY, w * 1.1f, horizonY + 4f, paint)
    }

    fun renderPropLayer(
        canvas: Canvas,
        prop: PropLayer,
        stageWidth: Float,
        stageHeight: Float,
        timeSec: Float,
        isSelected: Boolean = false,
        animTimeSec: Float = timeSec,
        overrideEval: EvaluatedTransform? = null,
        chromaKeyConfig: ChromaKeyConfig = ChromaKeyConfig()
    ) {
        if (timeSec < prop.startTimeSec || timeSec > prop.endTimeSec) return
        val eval = overrideEval ?: ChromaToonsSpriteRig.evaluateActivity(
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
            baseRotationDeg = prop.rotationDeg,
            baseFlippedVertical = prop.flippedVertical
        )

        val animState = VideoFrameExtractor.evaluateAnimation(prop.animation, animTimeSec - prop.startTimeSec)
        val x = (eval.x + animState.offsetXNorm) * stageWidth
        val y = (eval.y + animState.offsetYNorm) * stageHeight
        val baseSize = minOf(stageWidth, stageHeight) * 0.16f * eval.scale * animState.scaleMul
        val alphaVal = (prop.opacity * animState.alphaMul * 255).toInt().coerceIn(0, 255)
        paint.alpha = alphaVal
        textPaint.alpha = alphaVal

        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(eval.rotationDeg)
        val sx = if (eval.flipped) -1f else 1f
        val sy = if (eval.flippedVertical) -1f else 1f
        canvas.scale(sx, sy)

        when (prop.sourceType) {
            PropSourceType.BUILT_IN_VECTOR_EMOJI -> {
                textPaint.textSize = baseSize
                textPaint.textAlign = Paint.Align.CENTER
                val fm = textPaint.fontMetrics
                val baselineOffset = -(fm.ascent + fm.descent) / 2f
                canvas.drawText(prop.glyphOrPath, 0f, baselineOffset, textPaint)
            }
            PropSourceType.LOCAL_IMAGE_FILE -> {
                val rawBmp = loadCachedBitmap(prop.glyphOrPath)
                val bmp = if (rawBmp != null && chromaKeyConfig.enabled) {
                    VideoFrameExtractor.applyChromaKeyCached(rawBmp, chromaKeyConfig)
                } else rawBmp
                if (bmp != null) {
                    val cl = prop.cropLeft.coerceIn(0f, 0.85f)
                    val ct = prop.cropTop.coerceIn(0f, 0.85f)
                    val cr = prop.cropRight.coerceIn(cl + 0.1f, 1f)
                    val cb = prop.cropBottom.coerceIn(ct + 0.1f, 1f)
                    val srcRect = Rect(
                        (cl * bmp.width).toInt().coerceIn(0, bmp.width - 1),
                        (ct * bmp.height).toInt().coerceIn(0, bmp.height - 1),
                        (cr * bmp.width).toInt().coerceIn(1, bmp.width),
                        (cb * bmp.height).toInt().coerceIn(1, bmp.height)
                    )
                    val srcW = srcRect.width().coerceAtLeast(1).toFloat()
                    val srcH = srcRect.height().coerceAtLeast(1).toFloat()
                    val aspect = srcW / srcH
                    val drawW = baseSize * 1.45f * aspect.coerceIn(0.25f, 4.0f)
                    val drawH = baseSize * 1.45f
                    canvas.drawBitmap(
                        bmp,
                        srcRect,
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
        timeSec: Float,
        isSelected: Boolean = false,
        animTimeSec: Float = timeSec,
        attachedHeadNorm: Pair<Float, Float>? = null
    ) {
        if (timeSec < overlay.startTimeSec || timeSec > overlay.endTimeSec || overlay.text.isBlank()) return

        val displayText = if (overlay.typewriterReveal) {
            val clipDur = (overlay.endTimeSec - overlay.startTimeSec).coerceAtLeast(0.4f)
            val progress = ((timeSec - overlay.startTimeSec) / (clipDur * 0.75f)).coerceIn(0f, 1f)
            val charCount = (overlay.text.length * progress).toInt().coerceIn(1, overlay.text.length)
            overlay.text.substring(0, charCount)
        } else {
            overlay.text
        }

        val animState = VideoFrameExtractor.evaluateAnimation(overlay.animation, animTimeSec - overlay.startTimeSec)
        val scaleFactor = minOf(stageWidth, stageHeight) / 420f
        val alphaVal = (overlay.opacity * animState.alphaMul * 255f).toInt().coerceIn(0, 255)
        val baseColor = overlay.textColorHex.toInt()
        textPaint.color = Color.argb(
            (Color.alpha(baseColor) * alphaVal / 255).coerceIn(0, 255),
            Color.red(baseColor),
            Color.green(baseColor),
            Color.blue(baseColor)
        )
        textPaint.textSize = (overlay.fontSizeSp * scaleFactor * overlay.scale * animState.scaleMul).coerceAtLeast(14f)
        textPaint.typeface = when (overlay.fontFamily) {
            com.example.model.TextFontFamily.DEFAULT -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            com.example.model.TextFontFamily.SERIF -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
            com.example.model.TextFontFamily.MONOSPACE -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            com.example.model.TextFontFamily.CASUAL -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
            com.example.model.TextFontFamily.CURSIVE_BOLD -> Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
        }
        textPaint.textAlign = Paint.Align.LEFT

        val maxWLimit = if (overlay.bubbleStyle != TextBubbleStyle.NONE) stageWidth * 0.62f else stageWidth * 0.86f
        val maxTextW = maxWLimit.toInt().coerceAtLeast(90)
        @Suppress("DEPRECATION")
        val layout = StaticLayout.Builder.obtain(
            displayText, 0, displayText.length, textPaint, maxTextW
        )
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(false)
            .build()

        val textActualW = (0 until layout.lineCount).maxOfOrNull { layout.getLineWidth(it) } ?: maxTextW.toFloat()
        val bubbleW = if (overlay.bubbleStyle != TextBubbleStyle.NONE) {
            (textActualW + 28f * scaleFactor).coerceIn(110f * scaleFactor * 0.5f, maxTextW + 28f * scaleFactor)
        } else {
            maxTextW + 24f * scaleFactor * 0.5f
        }
        val padY = 14f * scaleFactor * 0.55f
        val boxH = layout.height + padY * 2f

        val defaultYNorm = when (overlay.trackType) {
            TextTrackType.HEADLINE_BANNER -> 0.12f
            TextTrackType.CENTER_CAPTION -> 0.50f
            TextTrackType.DIALOGUE_SUBTITLE -> 0.82f
            TextTrackType.BOTTOM_WATERMARK -> 0.92f
        }
        val cx = if (attachedHeadNorm != null) {
            (attachedHeadNorm.first + overlay.attachOffsetX + animState.offsetXNorm) * stageWidth
        } else {
            ((overlay.posX ?: 0.5f) + animState.offsetXNorm) * stageWidth
        }
        val cy = if (attachedHeadNorm != null) {
            (attachedHeadNorm.second + overlay.attachOffsetY + animState.offsetYNorm) * stageHeight
        } else {
            ((overlay.posY ?: defaultYNorm) + animState.offsetYNorm) * stageHeight
        }

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(overlay.rotationDeg)

        val bg = overlay.bgColorHex.toInt()
        val bgAlphaColor = Color.argb(
            (Color.alpha(bg) * alphaVal / 255).coerceIn(0, 255),
            Color.red(bg),
            Color.green(bg),
            Color.blue(bg)
        )
        val rect = RectF(-bubbleW / 2f, -boxH / 2f, bubbleW / 2f, boxH / 2f)

        when (overlay.bubbleStyle) {
            TextBubbleStyle.NONE -> {
                if (overlay.hasBackground) {
                    paint.style = Paint.Style.FILL
                    paint.color = bgAlphaColor
                    canvas.drawRoundRect(rect, 14f * scaleFactor * 0.5f, 14f * scaleFactor * 0.5f, paint)
                }
            }
            TextBubbleStyle.SPEECH_BUBBLE -> {
                paint.style = Paint.Style.FILL
                paint.color = bgAlphaColor
                val cornerR = 16f * scaleFactor * 0.6f
                canvas.drawRoundRect(rect, cornerR, cornerR, paint)
                val tail = Path().apply {
                    moveTo(-10f * scaleFactor * 0.5f, rect.bottom - 2f)
                    lineTo(0f, rect.bottom + 18f * scaleFactor * 0.55f)
                    lineTo(12f * scaleFactor * 0.5f, rect.bottom - 2f)
                    close()
                }
                canvas.drawPath(tail, paint)
                strokePaint.color = Color.argb(alphaVal, 30, 36, 54)
                strokePaint.strokeWidth = 2.2f * scaleFactor * 0.5f
                canvas.drawRoundRect(rect, cornerR, cornerR, strokePaint)
            }
            TextBubbleStyle.THOUGHT_BUBBLE -> {
                paint.style = Paint.Style.FILL
                paint.color = bgAlphaColor
                canvas.drawRoundRect(rect, boxH * 0.45f, boxH * 0.45f, paint)
                canvas.drawCircle(0f, rect.bottom + 10f * scaleFactor * 0.5f, 5.5f * scaleFactor * 0.55f, paint)
                canvas.drawCircle(-6f * scaleFactor * 0.5f, rect.bottom + 20f * scaleFactor * 0.5f, 3.2f * scaleFactor * 0.55f, paint)
                strokePaint.color = Color.argb(alphaVal, 60, 75, 110)
                strokePaint.strokeWidth = 1.8f * scaleFactor * 0.5f
                canvas.drawRoundRect(rect, boxH * 0.45f, boxH * 0.45f, strokePaint)
            }
            TextBubbleStyle.SHOUT_BURST -> {
                paint.style = Paint.Style.FILL
                paint.color = bgAlphaColor
                val burst = buildShoutBurstPath(bubbleW * 0.62f, boxH * 0.68f, 14)
                canvas.drawPath(burst, paint)
                strokePaint.color = Color.argb(alphaVal, 255, 214, 10)
                strokePaint.strokeWidth = 2.6f * scaleFactor * 0.5f
                canvas.drawPath(burst, strokePaint)
            }
        }

        canvas.save()
        canvas.translate(-maxTextW / 2f, -layout.height / 2f)
        layout.draw(canvas)
        canvas.restore()

        if (isSelected) {
            val strokeScale = (minOf(stageWidth, stageHeight) / 1080f).coerceAtLeast(1f)
            strokePaint.color = Color.parseColor("#00E5FF")
            strokePaint.strokeWidth = 2.5f * strokeScale
            canvas.drawRoundRect(rect, 8f, 8f, strokePaint)
        }
        canvas.restore()
    }

    private fun buildShoutBurstPath(rx: Float, ry: Float, spikes: Int): Path {
        val path = Path()
        val total = spikes * 2
        for (i in 0 until total) {
            val a = i * PI / spikes
            val mul = if (i % 2 == 0) 1.18f else 0.84f
            val px = (cos(a) * rx * mul).toFloat()
            val py = (sin(a) * ry * mul).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        return path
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
