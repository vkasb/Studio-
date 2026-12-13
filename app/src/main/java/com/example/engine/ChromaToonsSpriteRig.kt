package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.example.R
import com.example.model.ActivityKeyframe
import com.example.model.BoneIkOffsets
import com.example.model.CharacterEmotion
import com.example.model.CharacterPose
import com.example.model.ChromaHandPose
import com.example.model.EasingCurve
import com.example.model.MouthViseme
import com.example.model.NormalizedFaceRect
import com.example.model.PngRigMode
import com.example.model.SpriteCharacterLayer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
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

enum class IkJointKind(val label: String) {
    HEAD("Head"),
    TORSO("Torso"),
    LEFT_ELBOW("L Elbow"),
    LEFT_HAND("L Hand"),
    RIGHT_ELBOW("R Elbow"),
    RIGHT_HAND("R Hand"),
    LEFT_KNEE("L Knee"),
    LEFT_FOOT("L Foot"),
    RIGHT_KNEE("R Knee"),
    RIGHT_FOOT("R Foot")
}

data class IkJointHandle(
    val kind: IkJointKind,
    val stageXNorm: Float,
    val stageYNorm: Float
)

data class ResolvedCharacterAnchors(
    val layerId: String,
    val centerXNorm: Float,
    val centerYNorm: Float,
    val scale: Float,
    val rotationDeg: Float,
    val headNorm: Pair<Float, Float>,
    val torsoNorm: Pair<Float, Float>,
    val leftHandNorm: Pair<Float, Float>,
    val rightHandNorm: Pair<Float, Float>,
    val leftHandAngleDeg: Float = 0f,
    val rightHandAngleDeg: Float = 0f,
    val flippedHorizontal: Boolean = false,
    val ikHandles: List<IkJointHandle>
)

data class PngComponentStats(
    val significantIslands: Int,
    val totalOpaquePixels: Int,
    val largestIslandFrac: Float,
    val contentLeftFrac: Float,
    val contentTopFrac: Float,
    val contentRightFrac: Float,
    val contentBottomFrac: Float
)

data class PngImportProfile(
    val aspect: Float,
    val mode: PngRigMode,
    val headBoxInImage: NormalizedFaceRect,
    val mouthBox: NormalizedFaceRect,
    val eyesBox: NormalizedFaceRect,
    val eyebrowsBox: NormalizedFaceRect
)

data class EvaluatedTransform(
    val x: Float,
    val y: Float,
    val scale: Float,
    val rotationDeg: Float = 0f,
    val flipped: Boolean,
    val flippedVertical: Boolean = false,
    val pose: CharacterPose,
    val handPose: ChromaHandPose,
    val isSpeaking: Boolean,
    val isMoving: Boolean,
    val emotion: CharacterEmotion = CharacterEmotion.NORMAL,
    val viseme: MouthViseme = MouthViseme.NEUTRAL,
    val speakEnergy: Float = 0f,
    val eyeBlink: Float = 0f,
    val eyeGazeX: Float = 0f,
    val eyeGazeY: Float = 0f,
    val eyebrowRaise: Float = 0f,
    val eyebrowTiltDeg: Float = 0f,
    val headTiltDeg: Float = 0f,
    val ikOffsets: BoneIkOffsets = BoneIkOffsets(),
    val parentAttached: Boolean = true
)

object ChromaToonsSpriteRig {

    const val BUNDLED_SAMPLE_QUEEN = "bundled:sample_queen"

    private val sheetCache = object : LinkedHashMap<String, SlicedChromaSheet>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SlicedChromaSheet>?): Boolean {
            return size > 8
        }
    }

    private val fullBitmapCache = object : LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean {
            return size > 16
        }
    }

    private val bitmapPaint by lazy { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    private val faceFillPaint by lazy { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    private val faceStrokePaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }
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

    fun clampFaceRect(rect: NormalizedFaceRect): NormalizedFaceRect = NormalizedFaceRect(
        x = rect.x.coerceIn(0.10f, 0.90f),
        y = rect.y.coerceIn(0.10f, 0.92f),
        w = rect.w.coerceIn(0.08f, 0.65f),
        h = rect.h.coerceIn(0.05f, 0.40f)
    )

    fun clampHeadBox(rect: NormalizedFaceRect): NormalizedFaceRect = NormalizedFaceRect(
        x = rect.x.coerceIn(0.15f, 0.85f),
        y = rect.y.coerceIn(0.08f, 0.65f),
        w = rect.w.coerceIn(0.18f, 0.85f),
        h = rect.h.coerceIn(0.14f, 0.65f)
    )

    fun loadFullPngPreserveQuality(context: Context?, path: String): Bitmap? {
        if (path.isBlank()) return null
        fullBitmapCache[path]?.let { if (!it.isRecycled) return it }
        val bmp = loadSourceBitmap(context, path) ?: return null
        fullBitmapCache[path] = bmp
        return bmp
    }

    fun inspectPngRigSuggestion(context: Context?, path: String): Pair<Float, PngRigMode> {
        val profile = inspectPngImportProfile(context, path)
        return profile.aspect to profile.mode
    }

    fun inspectPngImportProfile(context: Context?, path: String): PngImportProfile {
        val defaultMouth = NormalizedFaceRect(0.50f, 0.78f, 0.16f, 0.085f)
        val defaultEyes = NormalizedFaceRect(0.50f, 0.50f, 0.34f, 0.13f)
        val defaultBrows = NormalizedFaceRect(0.50f, 0.36f, 0.36f, 0.09f)
        val defaultHead = NormalizedFaceRect(0.50f, 0.24f, 0.38f, 0.28f)

        if (path == BUNDLED_SAMPLE_QUEEN) {
            return PngImportProfile(
                aspect = 1.0f,
                mode = PngRigMode.AUTO_CHROMA_SHEET,
                headBoxInImage = NormalizedFaceRect(0.50f, 0.50f, 1.0f, 1.0f),
                mouthBox = NormalizedFaceRect(0.50f, 0.72f, 0.20f, 0.10f),
                eyesBox = NormalizedFaceRect(0.50f, 0.42f, 0.36f, 0.14f),
                eyebrowsBox = NormalizedFaceRect(0.50f, 0.28f, 0.38f, 0.10f)
            )
        }

        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        val w = opts.outWidth.coerceAtLeast(1)
        val h = opts.outHeight.coerceAtLeast(1)
        val aspect = w.toFloat() / h.toFloat()

        val sample = loadDownsampledForAnalysis(path, maxEdge = 220)
        val isMultiPartSheet = if (sample != null && w >= 220 && h >= 220) {
            isLikelyChromaToonsMultiPartSheet(sample)
        } else {
            false
        }

        val mode = if (isMultiPartSheet) PngRigMode.AUTO_CHROMA_SHEET else PngRigMode.SINGLE_PNG_FACE_RIG
        val detectedHead = if (!isMultiPartSheet && sample != null) {
            detectHeadBoxInSinglePng(sample)
        } else {
            defaultHead
        }
        if (sample != null && !sample.isRecycled) {
            sample.recycle()
        }

        return PngImportProfile(
            aspect = aspect,
            mode = mode,
            headBoxInImage = detectedHead,
            mouthBox = defaultMouth,
            eyesBox = defaultEyes,
            eyebrowsBox = defaultBrows
        )
    }

    private fun loadDownsampledForAnalysis(path: String, maxEdge: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sampleSize = 1
        while (maxDim / sampleSize > maxEdge) sampleSize *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return runCatching { BitmapFactory.decodeFile(path, opts) }.getOrNull()
    }

    /**
     * Pure-Kotlin connected-component analyzer over an opaque pixel grid so unit tests
     * and Android bitmap inspection share the exact same sheet-vs-single classification.
     */
    fun analyzeOpaqueGrid(width: Int, height: Int, opaqueGrid: BooleanArray): PngComponentStats {
        if (width <= 0 || height <= 0 || opaqueGrid.size < width * height) {
            return PngComponentStats(0, 0, 1f, 0f, 0f, 1f, 1f)
        }
        var minX = width
        var maxX = -1
        var minY = height
        var maxY = -1
        var totalOpaque = 0
        for (y in 0 until height) {
            val rowOff = y * width
            for (x in 0 until width) {
                if (opaqueGrid[rowOff + x]) {
                    totalOpaque++
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (totalOpaque == 0) {
            return PngComponentStats(0, 0, 1f, 0f, 0f, 1f, 1f)
        }

        val visited = BooleanArray(width * height)
        val queue = IntArray(width * height)
        val islandSizes = ArrayList<Int>(32)
        val dxs = intArrayOf(-1, 0, 1, -1, 1, -1, 0, 1)
        val dys = intArrayOf(-1, -1, -1, 0, 0, 1, 1, 1)

        for (y in minY..maxY) {
            for (x in minX..maxX) {
                val startIdx = y * width + x
                if (!opaqueGrid[startIdx] || visited[startIdx]) continue
                var head = 0
                var tail = 0
                queue[tail++] = startIdx
                visited[startIdx] = true
                while (head < tail) {
                    val cur = queue[head++]
                    val cx = cur % width
                    val cy = cur / width
                    for (k in 0 until 8) {
                        val nx = cx + dxs[k]
                        val ny = cy + dys[k]
                        if (nx in minX..maxX && ny in minY..maxY) {
                            val nIdx = ny * width + nx
                            if (opaqueGrid[nIdx] && !visited[nIdx]) {
                                visited[nIdx] = true
                                queue[tail++] = nIdx
                            }
                        }
                    }
                }
                islandSizes.add(tail)
            }
        }

        val minSignificantPx = maxOf(4, (totalOpaque * 0.003f).toInt())
        val significant = islandSizes.filter { it >= minSignificantPx }
        val largest = significant.maxOrNull() ?: islandSizes.maxOrNull() ?: totalOpaque
        val largestFrac = (largest.toFloat() / totalOpaque.toFloat()).coerceIn(0f, 1f)

        return PngComponentStats(
            significantIslands = significant.size,
            totalOpaquePixels = totalOpaque,
            largestIslandFrac = largestFrac,
            contentLeftFrac = minX.toFloat() / width.toFloat(),
            contentTopFrac = minY.toFloat() / height.toFloat(),
            contentRightFrac = (maxX + 1).toFloat() / width.toFloat(),
            contentBottomFrac = (maxY + 1).toFloat() / height.toFloat()
        )
    }

    fun isMultiPartLayoutFromStats(stats: PngComponentStats, zonesHit: Int = 0, leftGutterOcc: Float = 1f): Boolean {
        if (stats.totalOpaquePixels <= 0) return false
        if (stats.significantIslands >= 7 && stats.largestIslandFrac < 0.48f) return true
        if (stats.significantIslands >= 4 && stats.largestIslandFrac < 0.58f && zonesHit >= 3 && leftGutterOcc < 0.30f) return true
        return false
    }

    private fun isLikelyChromaToonsMultiPartSheet(bmp: Bitmap): Boolean {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        val opaqueGrid = BooleanArray(w * h) { i -> ((pixels[i] ushr 24) and 0xFF) > 22 }
        val stats = analyzeOpaqueGrid(w, h, opaqueGrid)

        val bLeft = stats.contentLeftFrac
        val bTop = stats.contentTopFrac
        val bSpanW = (stats.contentRightFrac - stats.contentLeftFrac).coerceAtLeast(0.1f)
        val bSpanH = (stats.contentBottomFrac - stats.contentTopFrac).coerceAtLeast(0.1f)

        fun regionDensity(u1: Float, v1: Float, u2: Float, v2: Float): Float {
            val x0 = ((bLeft + u1 * bSpanW) * w).toInt().coerceIn(0, w - 1)
            val y0 = ((bTop + v1 * bSpanH) * h).toInt().coerceIn(0, h - 1)
            val x1 = ((bLeft + u2 * bSpanW) * w).toInt().coerceIn(x0 + 1, w)
            val y1 = ((bTop + v2 * bSpanH) * h).toInt().coerceIn(y0 + 1, h)
            var opaque = 0
            var total = 0
            for (y in y0 until y1 step 2) {
                val rowOff = y * w
                for (x in x0 until x1 step 2) {
                    total++
                    if (opaqueGrid[rowOff + x]) opaque++
                }
            }
            return if (total > 0) opaque.toFloat() / total.toFloat() else 0f
        }

        val torsoOcc = regionDensity(0.32f, 0.02f, 0.62f, 0.48f)
        val mouthsOcc = regionDensity(0.01f, 0.25f, 0.11f, 0.65f)
        val headsOcc = regionDensity(0.02f, 0.58f, 0.24f, 0.99f)
        val legsOcc = regionDensity(0.80f, 0.14f, 0.99f, 0.78f)
        val leftGutterOcc = regionDensity(0.22f, 0.05f, 0.27f, 0.50f)

        val zonesHit = listOf(torsoOcc > 0.05f, mouthsOcc > 0.04f, headsOcc > 0.08f, legsOcc > 0.05f).count { it }
        return isMultiPartLayoutFromStats(stats, zonesHit, leftGutterOcc)
    }

    private fun detectHeadBoxInSinglePng(bmp: Bitmap): NormalizedFaceRect {
        val w = bmp.width.coerceAtLeast(1)
        val h = bmp.height.coerceAtLeast(1)
        var minX = w
        var maxX = -1
        var minY = h
        var maxY = -1
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (((bmp.getPixel(x, y) ushr 24) and 0xFF) > 20) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX <= minX || maxY <= minY) {
            return NormalizedFaceRect(0.50f, 0.24f, 0.38f, 0.28f)
        }
        val charH = (maxY - minY + 1).toFloat()
        val charW = (maxX - minX + 1).toFloat()
        val isWholeBody = charH >= charW * 1.15f
        val headHeightFrac = if (isWholeBody) 0.29f else 0.46f
        val headTopY = minY.toFloat()
        val headBotY = (minY + charH * headHeightFrac).coerceAtMost(maxY.toFloat())
        val headSpanY = (headBotY - headTopY).coerceAtLeast(1f)

        // Focus horizontal centering on the mid-to-lower face band (42%..88% of head height)
        // so side hair, buns, or ears don't shift the mouth off the lips.
        val faceY0 = (headTopY + headSpanY * 0.42f).toInt().coerceIn(0, h - 1)
        val faceY1 = (headTopY + headSpanY * 0.88f).toInt().coerceIn(faceY0, h - 1)

        var hMinX = w
        var hMaxX = -1
        var sumX = 0L
        var count = 0L
        for (y in headTopY.toInt()..headBotY.toInt().coerceIn(0, h - 1)) {
            for (x in minX..maxX) {
                if (((bmp.getPixel(x, y) ushr 24) and 0xFF) > 20) {
                    if (x < hMinX) hMinX = x
                    if (x > hMaxX) hMaxX = x
                }
            }
        }
        var fMinX = w
        var fMaxX = -1
        for (y in faceY0..faceY1) {
            for (x in minX..maxX) {
                if (((bmp.getPixel(x, y) ushr 24) and 0xFF) > 20) {
                    if (x < fMinX) fMinX = x
                    if (x > fMaxX) fMaxX = x
                    sumX += x
                    count++
                }
            }
        }
        val faceMidX = if (fMaxX > fMinX) (fMinX + fMaxX) * 0.5f else (minX + maxX) * 0.5f
        val faceCentroidX = if (count > 0) sumX.toFloat() / count.toFloat() else faceMidX
        val headCxPx = faceMidX * 0.55f + faceCentroidX * 0.45f
        val faceWPx = if (fMaxX > fMinX) (fMaxX - fMinX + 1).toFloat() else charW * 0.52f
        val fullHeadWPx = if (hMaxX > hMinX) (hMaxX - hMinX + 1).toFloat() * 0.90f else faceWPx
        val headWPx = (faceWPx * 0.55f + fullHeadWPx * 0.45f).coerceAtLeast(w * 0.16f)
        val headHPx = (headBotY - headTopY).coerceAtLeast(h * 0.16f)

        return clampHeadBox(
            NormalizedFaceRect(
                x = headCxPx / w.toFloat(),
                y = (headTopY + headHPx * 0.51f) / h.toFloat(),
                w = headWPx / w.toFloat(),
                h = headHPx / h.toFloat()
            )
        )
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

    private fun findSheetOpaqueBounds(src: Bitmap): android.graphics.Rect {
        val w = src.width
        val h = src.height
        val step = maxOf(1, maxOf(w, h) / 256)
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h step step) {
            for (x in 0 until w step step) {
                if (((src.getPixel(x, y) ushr 24) and 0xFF) > 18) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX <= minX || maxY <= minY) return android.graphics.Rect(0, 0, w, h)
        // If margins are tiny (< 2.5%), keep full sheet coords to preserve canonical layout
        val padX = (w * 0.025f).toInt()
        val padY = (h * 0.025f).toInt()
        return if (minX <= padX && minY <= padY && (w - 1 - maxX) <= padX && (h - 1 - maxY) <= padY) {
            android.graphics.Rect(0, 0, w, h)
        } else {
            android.graphics.Rect(
                (minX - step).coerceAtLeast(0),
                (minY - step).coerceAtLeast(0),
                (maxX + step + 1).coerceAtMost(w),
                (maxY + step + 1).coerceAtMost(h)
            )
        }
    }

    private fun sliceChromaToonsSheet(src: Bitmap): SlicedChromaSheet {
        val bounds = findSheetOpaqueBounds(src)
        val bLeft = bounds.left
        val bTop = bounds.top
        val bw = bounds.width().coerceAtLeast(1)
        val bh = bounds.height().coerceAtLeast(1)

        fun cropZone(u1: Float, v1: Float, u2: Float, v2: Float): Bitmap? {
            val left = (bLeft + u1 * bw).toInt().coerceIn(0, src.width - 1)
            val top = (bTop + v1 * bh).toInt().coerceIn(0, src.height - 1)
            val right = (bLeft + u2 * bw).toInt().coerceIn(left + 1, src.width)
            val bottom = (bTop + v2 * bh).toInt().coerceIn(top + 1, src.height)
            val sub = Bitmap.createBitmap(src, left, top, right - left, bottom - top)
            return trimTransparent(sub)
        }

        val torso = cropZone(0.30f, 0.00f, 0.64f, 0.50f)
            ?: cropZone(0.28f, 0.00f, 0.70f, 0.55f)
        val torsoPxH = (torso?.height ?: (bh * 0.43f).toInt()).coerceAtLeast(1)
        val torsoAspect = torso?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: 0.42f

        val headOpen = cropZone(0.02f, 0.60f, 0.24f, 0.80f)
            ?: cropZone(0.00f, 0.55f, 0.28f, 0.82f)
        val headBlink = cropZone(0.02f, 0.80f, 0.24f, 1.00f) ?: headOpen
        val headH = headOpen?.height ?: (torsoPxH * 0.28f).toInt()
        val headAspect = headOpen?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: 0.73f
        val headRatio = (headH.toFloat() / torsoPxH.toFloat()).coerceIn(0.24f, 0.44f)

        val mClosed = cropZone(0.01f, 0.27f, 0.10f, 0.36f)
        val mHalf = cropZone(0.01f, 0.37f, 0.10f, 0.45f)
        val mWide = cropZone(0.01f, 0.46f, 0.10f, 0.54f)
        val mRound = cropZone(0.01f, 0.55f, 0.10f, 0.63f)
        val mouths = listOfNotNull(mClosed, mHalf, mWide, mRound)

        val upperArmL = cropZone(0.25f, 0.54f, 0.40f, 0.73f)?.let { analyzeLimbPart(it, torsoPxH) }
        val upperArmR = (cropZone(0.41f, 0.54f, 0.57f, 0.73f) ?: upperArmL?.bmp)?.let { analyzeLimbPart(it, torsoPxH) }
        val forearmL = cropZone(0.25f, 0.78f, 0.38f, 0.96f)?.let { analyzeLimbPart(it, torsoPxH) }
        val forearmR = (cropZone(0.41f, 0.78f, 0.56f, 0.96f) ?: forearmL?.bmp)?.let { analyzeLimbPart(it, torsoPxH) }

        val legL = cropZone(0.82f, 0.14f, 1.00f, 0.38f)?.let { analyzeLimbPart(it, torsoPxH, clampAngleDeg = 22f) }
        val legR = (cropZone(0.82f, 0.53f, 1.00f, 0.77f) ?: legL?.bmp)?.let { analyzeLimbPart(it, torsoPxH, clampAngleDeg = 22f) }

        val handMap = mutableMapOf<ChromaHandPose, LimbPart>()
        cropZone(0.66f, 0.17f, 0.79f, 0.30f)?.let { handMap[ChromaHandPose.NEUTRAL] = analyzeLimbPart(it, torsoPxH, clampAngleDeg = 20f) }
        cropZone(0.66f, 0.37f, 0.79f, 0.49f)?.let { handMap[ChromaHandPose.POINT] = analyzeLimbPart(it, torsoPxH, clampAngleDeg = 20f) }
        cropZone(0.66f, 0.00f, 0.79f, 0.11f)?.let { handMap[ChromaHandPose.RAISED] = analyzeLimbPart(it, torsoPxH, clampAngleDeg = 20f) }
        cropZone(0.10f, 0.08f, 0.21f, 0.18f)?.let { handMap[ChromaHandPose.OPEN_PALM] = analyzeLimbPart(it, torsoPxH, clampAngleDeg = 25f) }
        cropZone(0.15f, 0.35f, 0.27f, 0.57f)?.let { handMap[ChromaHandPose.SWORD] = analyzeLimbPart(it, torsoPxH, clampAngleDeg = 12f) }
        cropZone(0.62f, 0.55f, 0.76f, 0.69f)?.let { handMap[ChromaHandPose.CUP] = analyzeLimbPart(it, torsoPxH, clampAngleDeg = 15f) }
        if (!handMap.containsKey(ChromaHandPose.NEUTRAL)) {
            cropZone(0.82f, 0.75f, 0.96f, 0.91f)?.let { handMap[ChromaHandPose.NEUTRAL] = analyzeLimbPart(it, torsoPxH, clampAngleDeg = 20f) }
        }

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

    private fun analyzeLimbPart(bmp: Bitmap, torsoPxH: Int, clampAngleDeg: Float = 45f): LimbPart {
        val w = bmp.width.coerceAtLeast(1)
        val h = bmp.height.coerceAtLeast(1)
        val topFracX = detectSliceCentroidX(bmp, 0.05f, 0.22f)
        val botFracX = detectSliceCentroidX(bmp, 0.78f, 0.95f)

        val dx = (botFracX - topFracX) * w
        val dy = h * 0.76f
        val boneLenPx = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(h * 0.65f)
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

    fun applyEasing(rawT: Float, easing: EasingCurve, smoothMotion: Boolean): Float {
        val t = rawT.coerceIn(0f, 1f)
        return when (easing) {
            EasingCurve.LINEAR -> if (smoothMotion) t * t * (3f - 2f * t) else t
            EasingCurve.EASE_IN -> t * t
            EasingCurve.EASE_OUT -> 1f - (1f - t) * (1f - t)
            EasingCurve.EASE_IN_OUT -> t * t * (3f - 2f * t)
        }
    }

    private fun lerpIk(a: BoneIkOffsets, b: BoneIkOffsets, t: Float): BoneIkOffsets = BoneIkOffsets(
        headDx = a.headDx + (b.headDx - a.headDx) * t,
        headDy = a.headDy + (b.headDy - a.headDy) * t,
        torsoDx = a.torsoDx + (b.torsoDx - a.torsoDx) * t,
        torsoDy = a.torsoDy + (b.torsoDy - a.torsoDy) * t,
        leftElbowDx = a.leftElbowDx + (b.leftElbowDx - a.leftElbowDx) * t,
        leftElbowDy = a.leftElbowDy + (b.leftElbowDy - a.leftElbowDy) * t,
        leftHandDx = a.leftHandDx + (b.leftHandDx - a.leftHandDx) * t,
        leftHandDy = a.leftHandDy + (b.leftHandDy - a.leftHandDy) * t,
        rightElbowDx = a.rightElbowDx + (b.rightElbowDx - a.rightElbowDx) * t,
        rightElbowDy = a.rightElbowDy + (b.rightElbowDy - a.rightElbowDy) * t,
        rightHandDx = a.rightHandDx + (b.rightHandDx - a.rightHandDx) * t,
        rightHandDy = a.rightHandDy + (b.rightHandDy - a.rightHandDy) * t,
        leftKneeDx = a.leftKneeDx + (b.leftKneeDx - a.leftKneeDx) * t,
        leftKneeDy = a.leftKneeDy + (b.leftKneeDy - a.leftKneeDy) * t,
        leftFootDx = a.leftFootDx + (b.leftFootDx - a.leftFootDx) * t,
        leftFootDy = a.leftFootDy + (b.leftFootDy - a.leftFootDy) * t,
        rightKneeDx = a.rightKneeDx + (b.rightKneeDx - a.rightKneeDx) * t,
        rightKneeDy = a.rightKneeDy + (b.rightKneeDy - a.rightKneeDy) * t,
        rightFootDx = a.rightFootDx + (b.rightFootDx - a.rightFootDx) * t,
        rightFootDy = a.rightFootDy + (b.rightFootDy - a.rightFootDy) * t
    )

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
        baseRotationDeg: Float = 0f,
        baseEmotion: CharacterEmotion = CharacterEmotion.NORMAL,
        baseEyeBlink: Float = 0f,
        baseEyeGazeX: Float = 0f,
        baseEyeGazeY: Float = 0f,
        baseEyebrowRaise: Float = 0f,
        baseEyebrowTiltDeg: Float = 0f,
        baseHeadTiltDeg: Float = 0f,
        baseFlippedVertical: Boolean = false,
        baseIkOffsets: BoneIkOffsets = BoneIkOffsets()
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
                flippedVertical = baseFlippedVertical,
                pose = basePose,
                handPose = baseHandPose,
                isSpeaking = baseSpeaking,
                isMoving = moving,
                emotion = baseEmotion,
                viseme = MouthViseme.NEUTRAL,
                speakEnergy = 0f,
                eyeBlink = baseEyeBlink,
                eyeGazeX = baseEyeGazeX,
                eyeGazeY = baseEyeGazeY,
                eyebrowRaise = baseEyebrowRaise,
                eyebrowTiltDeg = baseEyebrowTiltDeg,
                headTiltDeg = baseHeadTiltDeg,
                ikOffsets = baseIkOffsets,
                parentAttached = true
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
                flippedVertical = prev.flippedVertical,
                pose = prev.pose,
                handPose = prev.handPose,
                isSpeaking = prev.isSpeaking,
                isMoving = prev.pose == CharacterPose.WALK || prev.pose == CharacterPose.RUN,
                emotion = prev.emotion,
                viseme = prev.viseme,
                speakEnergy = prev.speakEnergy,
                eyeBlink = prev.eyeBlink,
                eyeGazeX = prev.eyeGazeX,
                eyeGazeY = prev.eyeGazeY,
                eyebrowRaise = prev.eyebrowRaise,
                eyebrowTiltDeg = prev.eyebrowTiltDeg,
                headTiltDeg = prev.headTiltDeg,
                ikOffsets = prev.ikOffsets,
                parentAttached = prev.parentAttached
            )
        }

        val span = (next.timeSec - prev.timeSec).coerceAtLeast(0.01f)
        val rawT = ((timeSec - prev.timeSec) / span).coerceIn(0f, 1f)
        val t = applyEasing(rawT, prev.easing, smoothMotion)
        val cx = prev.x + (next.x - prev.x) * t
        val cy = prev.y + (next.y - prev.y) * t
        val sc = prev.scale + (next.scale - prev.scale) * t
        val rot = prev.rotationDeg + (next.rotationDeg - prev.rotationDeg) * t
        val moving = abs(next.x - prev.x) > 0.004f || abs(next.y - prev.y) > 0.004f ||
            prev.pose == CharacterPose.WALK || prev.pose == CharacterPose.RUN

        val midKf = if (rawT >= 0.5f) next else prev

        return EvaluatedTransform(
            x = cx,
            y = cy,
            scale = sc,
            rotationDeg = rot,
            flipped = prev.flippedHorizontal,
            flippedVertical = prev.flippedVertical,
            pose = prev.pose,
            handPose = prev.handPose,
            isSpeaking = prev.isSpeaking || (prev.speakEnergy > 0.03f || next.speakEnergy > 0.03f && rawT > 0.35f),
            isMoving = moving,
            emotion = midKf.emotion,
            viseme = midKf.viseme,
            speakEnergy = prev.speakEnergy + (next.speakEnergy - prev.speakEnergy) * rawT,
            eyeBlink = prev.eyeBlink + (next.eyeBlink - prev.eyeBlink) * rawT,
            eyeGazeX = prev.eyeGazeX + (next.eyeGazeX - prev.eyeGazeX) * t,
            eyeGazeY = prev.eyeGazeY + (next.eyeGazeY - prev.eyeGazeY) * t,
            eyebrowRaise = prev.eyebrowRaise + (next.eyebrowRaise - prev.eyebrowRaise) * t,
            eyebrowTiltDeg = prev.eyebrowTiltDeg + (next.eyebrowTiltDeg - prev.eyebrowTiltDeg) * t,
            headTiltDeg = prev.headTiltDeg + (next.headTiltDeg - prev.headTiltDeg) * t,
            ikOffsets = lerpIk(prev.ikOffsets, next.ikOffsets, t),
            parentAttached = prev.parentAttached
        )
    }

    /**
     * Exact screen/canvas layout helper for SINGLE_PNG_FACE_RIG so PngFaceRigDialog
     * places drag rectangles strictly over the rendered Head Bone rect.
     */
    fun computeSinglePngPreviewRects(
        stageWidth: Float,
        stageHeight: Float,
        layer: SpriteCharacterLayer,
        fullBmp: Bitmap?
    ): Pair<RectF, RectF> {
        val aspect = fullBmp?.let { it.width.toFloat() / it.height.coerceAtLeast(1).toFloat() } ?: 0.72f
        val drawH = 266f
        val drawW = (drawH * aspect).coerceIn(90f, 340f)
        val localDst = RectF(-drawW / 2f, -155f, drawW / 2f, -155f + drawH)

        val hBox = clampHeadBox(layer.headBoxInImage)
        val headCx = localDst.left + hBox.x * drawW + layer.headOffsetX
        val headCy = localDst.top + hBox.y * drawH + layer.headOffsetY
        val headW = (hBox.w * drawW).coerceIn(36f, drawW * 0.90f)
        val headH = (hBox.h * drawH).coerceIn(36f, drawH * 0.70f)
        val localHead = RectF(headCx - headW / 2f, headCy - headH / 2f, headCx + headW / 2f, headCy + headH / 2f)

        val posX = 0.5f * stageWidth
        val posY = 0.52f * stageHeight
        val baseScale = (minOf(stageWidth, stageHeight) / 460f) * layer.rigProportionScale

        fun toScreen(r: RectF): RectF = RectF(
            posX + r.left * baseScale,
            posY + r.top * baseScale,
            posX + r.right * baseScale,
            posY + r.bottom * baseScale
        )
        return toScreen(localDst) to toScreen(localHead)
    }

    private data class SpriteArmAngles(
        val backArmAngle: Float,
        val backElbowBend: Float,
        val frontArmAngle: Float,
        val frontElbowBend: Float
    )

    private fun computeSpriteBodyTransform(
        eval: EvaluatedTransform,
        effTime: Float
    ): Triple<Float, Float, Float> {
        val strideSpeed = when (eval.pose) {
            CharacterPose.RUN -> 13.0f
            CharacterPose.WALK -> 6.5f
            CharacterPose.DANCE -> 7.5f
            else -> if (eval.isMoving) 6.5f else 0f
        }
        val legPhase = if (strideSpeed > 0f) effTime * strideSpeed else 0f
        val bounceY = when (eval.pose) {
            CharacterPose.JUMP -> -32f - abs(sin(effTime * 4.5f)) * 18f
            CharacterPose.DANCE -> abs(sin(effTime * 7.5f)) * -9f
            CharacterPose.FALL -> 34f
            CharacterPose.SLEEP -> 58f
            CharacterPose.SEATED_PADMASANA -> 22f
            CharacterPose.WALK -> abs(sin(legPhase)) * -4.5f
            CharacterPose.RUN -> abs(sin(legPhase)) * -9.0f
            CharacterPose.LAUGH -> sin(effTime * 12f) * 3.5f
            CharacterPose.CRY -> sin(effTime * 9f) * 2.5f
            CharacterPose.DRIVING_PUSHING -> sin(effTime * 16f) * 1.6f
            CharacterPose.STANDING -> sin(effTime * 2.0f) * 1.0f
            else -> if (strideSpeed > 0f) abs(sin(legPhase)) * -5f else sin(effTime * 2.0f) * 1.2f
        } + eval.ikOffsets.torsoDy * 24f

        val torsoTilt = eval.rotationDeg + when (eval.pose) {
            CharacterPose.RUN -> -11f
            CharacterPose.WALK -> -3f
            CharacterPose.DRIVING_PUSHING -> -14f
            CharacterPose.ANGRY_POSE -> 5f
            CharacterPose.PUNCH -> -14f
            CharacterPose.KICK -> 12f
            CharacterPose.FALL -> 66f
            CharacterPose.SLEEP -> 88f
            CharacterPose.LAUGH -> 7f + sin(effTime * 10f) * 5f
            CharacterPose.CRY -> -8f
            CharacterPose.THINKING -> -4f
            CharacterPose.JUMP -> -6f
            CharacterPose.DANCE -> sin(effTime * 3.8f) * 7f
            else -> 0f
        }
        return Triple(legPhase, bounceY, torsoTilt)
    }

    private fun computeSpriteArmAngles(
        pose: CharacterPose,
        handPose: ChromaHandPose,
        animTimeSec: Float,
        legPhase: Float,
        speakEnergy: Float,
        ik: BoneIkOffsets,
        isMoving: Boolean
    ): SpriteArmAngles {
        val backArmAngle = when (pose) {
            CharacterPose.PUNCH -> 18f
            CharacterPose.WAVE -> -12f
            CharacterPose.POINT -> 14f
            CharacterPose.JUMP -> -130f
            CharacterPose.LAUGH -> -22f + sin(animTimeSec * 10f) * 12f
            CharacterPose.CRY -> 46f
            CharacterPose.THINKING -> 8f
            CharacterPose.SCARED -> 44f
            CharacterPose.DRIVING_PUSHING -> 64f
            CharacterPose.ANGRY_POSE -> -28f
            CharacterPose.DANCE -> -36f - sin(animTimeSec * 7.5f) * 26f
            CharacterPose.TALK -> 16f + sin(animTimeSec * 5.2f) * (10f + speakEnergy * 14f)
            CharacterPose.RUN -> -sin(legPhase) * 38f
            CharacterPose.WALK -> -sin(legPhase) * 16f
            CharacterPose.STANDING -> if (speakEnergy > 0.05f) 10f + sin(animTimeSec * 5.2f) * (8f + speakEnergy * 10f) else 4f
            else -> if (isMoving) -sin(legPhase) * 16f else 6f
        } + ik.leftElbowDx * 55f + ik.leftHandDx * 35f

        val backElbowBend = when (pose) {
            CharacterPose.RUN -> 68f
            CharacterPose.CRY -> 108f
            CharacterPose.SCARED -> 86f
            CharacterPose.DRIVING_PUSHING -> 26f
            CharacterPose.TALK -> 32f + sin(animTimeSec * 6.5f) * (12f + speakEnergy * 14f)
            CharacterPose.DANCE -> 45f
            CharacterPose.STANDING -> if (speakEnergy > 0.05f) 24f + sin(animTimeSec * 6.2f) * (10f + speakEnergy * 12f) else 6f
            else -> 18f
        } + ik.leftHandDy * -55f + ik.leftElbowDy * 25f

        val frontArmAngle = when (pose) {
            CharacterPose.PUNCH -> 86f
            CharacterPose.POINT -> 84f
            CharacterPose.WAVE -> 136f + sin(animTimeSec * 9.0f) * 24f
            CharacterPose.JUMP -> 132f
            CharacterPose.LAUGH -> 24f + sin(animTimeSec * 10f) * 14f
            CharacterPose.CRY -> 48f
            CharacterPose.THINKING -> 28f
            CharacterPose.SCARED -> 52f
            CharacterPose.DRIVING_PUSHING -> 68f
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
        } + ik.rightElbowDx * 55f + ik.rightHandDx * 35f

        val frontElbowBend = when (pose) {
            CharacterPose.STANDING -> when {
                handPose == ChromaHandPose.CUP -> 58f
                speakEnergy > 0.05f -> 34f + sin(animTimeSec * 8.2f) * (12f + speakEnergy * 14f)
                else -> 8f
            }
            CharacterPose.PUNCH, CharacterPose.POINT -> 6f
            CharacterPose.WAVE -> 28f + sin(animTimeSec * 9.0f) * 14f
            CharacterPose.THINKING -> 114f
            CharacterPose.CRY -> 110f
            CharacterPose.SCARED -> 82f
            CharacterPose.DRIVING_PUSHING -> 24f
            CharacterPose.RUN -> 72f
            CharacterPose.WALK -> 16f
            CharacterPose.TALK -> 42f + sin(animTimeSec * 8.5f) * (16f + speakEnergy * 14f)
            CharacterPose.DANCE -> 44f + sin(animTimeSec * 7.5f) * 16f
            else -> 18f
        } + ik.rightHandDy * -55f + ik.rightElbowDy * 25f

        return SpriteArmAngles(backArmAngle, backElbowBend, frontArmAngle, frontElbowBend)
    }

    fun computeSpriteBoneAnchors(
        layer: SpriteCharacterLayer,
        eval: EvaluatedTransform,
        stageWidth: Float,
        stageHeight: Float,
        animTimeSec: Float
    ): ResolvedCharacterAnchors {
        val animState = VideoFrameExtractor.evaluateAnimation(layer.animation, animTimeSec - layer.startTimeSec)
        val effTime = animTimeSec * layer.speed.coerceIn(0.25f, 3.0f)
        val baseScale = (minOf(stageWidth, stageHeight) / 460f) * eval.scale * animState.scaleMul * layer.rigProportionScale
        val cx = (eval.x + animState.offsetXNorm) * stageWidth
        val cy = (eval.y + animState.offsetYNorm) * stageHeight
        val sx = if (eval.flipped) -baseScale else baseScale
        val sy = if (eval.flippedVertical) -baseScale else baseScale
        val ik = eval.ikOffsets

        val (legPhase, bounceY, torsoTilt) = computeSpriteBodyTransform(eval, effTime)
        val rootX = cx + ik.torsoDx * 24f * baseScale
        val rootY = cy + bounceY * baseScale

        fun localToNorm(lx: Float, ly: Float): Pair<Float, Float> {
            val rad = torsoTilt * PI / 180.0
            val rx = lx * cos(rad).toFloat() - ly * sin(rad).toFloat()
            val ry = lx * sin(rad).toFloat() + ly * cos(rad).toFloat()
            return ((rootX + rx * sx) / stageWidth.coerceAtLeast(1f)) to ((rootY + ry * sy) / stageHeight.coerceAtLeast(1f))
        }

        if (layer.rigMode == PngRigMode.SINGLE_PNG_FACE_RIG) {
            val bmp = fullBitmapCache[layer.spriteSheetPath]
            val aspect = bmp?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: 0.65f
            val drawH = 266f
            val drawW = (drawH * aspect).coerceIn(90f, 340f)
            val hBox = clampHeadBox(layer.headBoxInImage)
            val headPt = localToNorm(
                -drawW / 2f + hBox.x * drawW + layer.headOffsetX + ik.headDx * 28f,
                -155f + hBox.y * drawH + layer.headOffsetY + ik.headDy * 28f
            )
            val torsoPt = localToNorm(0f, -20f)
            val lElbowPt = localToNorm(-drawW * 0.28f - layer.armOffsetX + ik.leftElbowDx * 30f, -40f + layer.armOffsetY + ik.leftElbowDy * 30f)
            val lHandPt = localToNorm(-drawW * 0.34f - layer.armOffsetX + ik.leftHandDx * 38f, -8f + layer.armOffsetY + ik.leftHandDy * 38f)
            val rElbowPt = localToNorm(drawW * 0.28f + layer.armOffsetX + ik.rightElbowDx * 30f, -40f + layer.armOffsetY + ik.rightElbowDy * 30f)
            val rHandPt = localToNorm(drawW * 0.34f + layer.armOffsetX + ik.rightHandDx * 38f, -8f + layer.armOffsetY + ik.rightHandDy * 38f)
            val lKneePt = localToNorm(-drawW * 0.14f + ik.leftKneeDx * 30f, 50f + layer.legOffsetY + ik.leftKneeDy * 30f)
            val lFootPt = localToNorm(-drawW * 0.16f + ik.leftFootDx * 36f, 98f + layer.legOffsetY + ik.leftFootDy * 36f)
            val rKneePt = localToNorm(drawW * 0.14f + ik.rightKneeDx * 30f, 50f + layer.legOffsetY + ik.rightKneeDy * 30f)
            val rFootPt = localToNorm(drawW * 0.16f + ik.rightFootDx * 36f, 98f + layer.legOffsetY + ik.rightFootDy * 36f)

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
                leftHandAngleDeg = if (eval.flipped) -torsoTilt else torsoTilt,
                rightHandAngleDeg = if (eval.flipped) -torsoTilt else torsoTilt,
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

        val sheet = sheetCache[layer.spriteSheetPath]
        val torsoH = 166f
        val torsoW = torsoH * (sheet?.torsoAspect ?: 0.42f)
        val torsoTop = -92f
        val torsoBottom = torsoTop + torsoH

        val talkActive = eval.isSpeaking || eval.pose == CharacterPose.TALK || eval.pose == CharacterPose.LAUGH || eval.speakEnergy > 0.02f
        val speakEnergy = when {
            eval.speakEnergy > 0.02f -> eval.speakEnergy.coerceIn(0f, 1f)
            talkActive -> 0.45f
            else -> 0f
        }
        val armAngles = computeSpriteArmAngles(eval.pose, eval.handPose, effTime, legPhase, speakEnergy, ik, eval.isMoving)

        fun armForwardKinematics(
            shoulderX: Float,
            shoulderY: Float,
            upperAngleDeg: Float,
            elbowBendDeg: Float,
            upperPart: LimbPart?,
            forePart: LimbPart?
        ): Pair<Pair<Float, Float>, Pair<Float, Float>> {
            val upperLen = if (upperPart != null) (torsoH * upperPart.boneHeightRatioToTorso).coerceIn(22f, 38f) else 28f
            val foreLen = if (forePart != null) (torsoH * forePart.boneHeightRatioToTorso).coerceIn(20f, 34f) else 24f
            val uRad = (upperAngleDeg + 90f) * PI / 180.0
            val elbowX = shoulderX + cos(uRad).toFloat() * (upperLen * 0.90f)
            val elbowY = shoulderY + sin(uRad).toFloat() * (upperLen * 0.90f)
            val fRad = (upperAngleDeg + elbowBendDeg + 90f) * PI / 180.0
            val handX = elbowX + cos(fRad).toFloat() * (foreLen * 0.88f)
            val handY = elbowY + sin(fRad).toFloat() * (foreLen * 0.88f)
            return (elbowX to elbowY) to (handX to handY)
        }

        val (lElbowLocal, lHandLocal) = armForwardKinematics(
            shoulderX = -torsoW * 0.25f - layer.armOffsetX,
            shoulderY = torsoTop + torsoH * 0.24f + layer.armOffsetY,
            upperAngleDeg = armAngles.backArmAngle,
            elbowBendDeg = armAngles.backElbowBend,
            upperPart = sheet?.upperArmLeft,
            forePart = sheet?.forearmLeft
        )
        val (rElbowLocal, rHandLocal) = armForwardKinematics(
            shoulderX = torsoW * 0.20f + layer.armOffsetX,
            shoulderY = torsoTop + torsoH * 0.25f + layer.armOffsetY,
            upperAngleDeg = armAngles.frontArmAngle,
            elbowBendDeg = armAngles.frontElbowBend,
            upperPart = sheet?.upperArmRight,
            forePart = sheet?.forearmRight
        )

        val headPt = localToNorm(layer.headOffsetX + ik.headDx * 26f, torsoTop + torsoH * 0.15f - 28f + layer.headOffsetY + ik.headDy * 26f)
        val torsoPt = localToNorm(0f, -20f)
        val lElbowPt = localToNorm(lElbowLocal.first, lElbowLocal.second)
        val lHandPt = localToNorm(lHandLocal.first, lHandLocal.second)
        val rElbowPt = localToNorm(rElbowLocal.first, rElbowLocal.second)
        val rHandPt = localToNorm(rHandLocal.first, rHandLocal.second)
        val lKneePt = localToNorm(-torsoW * 0.16f + ik.leftKneeDx * 16f, torsoBottom + 12f + layer.legOffsetY + ik.leftKneeDy * 16f)
        val lFootPt = localToNorm(-torsoW * 0.16f + ik.leftFootDx * 36f, torsoBottom + 44f + layer.legOffsetY + ik.leftFootDy * 36f)
        val rKneePt = localToNorm(torsoW * 0.16f + ik.rightKneeDx * 16f, torsoBottom + 12f + layer.legOffsetY + ik.rightKneeDy * 16f)
        val rFootPt = localToNorm(torsoW * 0.16f + ik.rightFootDx * 36f, torsoBottom + 44f + layer.legOffsetY + ik.rightFootDy * 36f)

        val rawLHandRot = torsoTilt + armAngles.backArmAngle + armAngles.backElbowBend
        val rawRHandRot = torsoTilt + armAngles.frontArmAngle + armAngles.frontElbowBend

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
            leftHandAngleDeg = if (eval.flipped) -rawLHandRot else rawLHandRot,
            rightHandAngleDeg = if (eval.flipped) -rawRHandRot else rawRHandRot,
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

    fun renderSpriteCharacter(
        context: Context?,
        canvas: Canvas,
        layer: SpriteCharacterLayer,
        stageWidth: Float,
        stageHeight: Float,
        timeSec: Float,
        animTimeSec: Float = timeSec,
        audioAmplitude: Float,
        isSelected: Boolean,
        overrideEval: EvaluatedTransform? = null
    ) {
        if (!layer.isVisible || timeSec < layer.startTimeSec || timeSec > layer.endTimeSec) return

        val eval = overrideEval ?: evaluateActivity(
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
        val baseScale = (minOf(stageWidth, stageHeight) / 460f) * eval.scale * animState.scaleMul * layer.rigProportionScale

        val combinedAlpha = (layer.opacity * animState.alphaMul * 255).toInt().coerceIn(0, 255)
        bitmapPaint.alpha = combinedAlpha

        val talkActive = eval.isSpeaking || eval.pose == CharacterPose.TALK || eval.pose == CharacterPose.LAUGH || eval.speakEnergy > 0.02f
        val speakEnergy = when {
            eval.speakEnergy > 0.02f -> eval.speakEnergy.coerceIn(0f, 1f)
            eval.pose == CharacterPose.LAUGH -> (0.55f + 0.42f * abs(sin(effTime * 11f))).coerceIn(0f, 1f)
            talkActive && audioAmplitude > 0.02f -> audioAmplitude.coerceIn(0f, 1f)
            eval.pose == CharacterPose.TALK -> (0.28f + 0.65f * abs(sin(effTime * 12f))).coerceIn(0f, 1f)
            eval.isSpeaking -> (0.18f + 0.45f * abs(sin(effTime * 10f))).coerceIn(0f, 1f)
            else -> 0f
        }

        val activeEmotion = when (eval.pose) {
            CharacterPose.LAUGH -> CharacterEmotion.HAPPY
            CharacterPose.CRY -> CharacterEmotion.SAD
            CharacterPose.ANGRY_POSE -> CharacterEmotion.ANGRY
            CharacterPose.SCARED -> CharacterEmotion.SURPRISED
            else -> eval.emotion
        }
        val activeViseme = if (eval.pose == CharacterPose.LAUGH && eval.viseme == MouthViseme.NEUTRAL) {
            if (sin(effTime * 12f) > 0f) MouthViseme.WIDE_OPEN else MouthViseme.E_SMILE
        } else {
            resolveViseme(eval.viseme, speakEnergy, effTime)
        }
        val isBlinking = eval.pose == CharacterPose.SLEEP ||
            eval.eyeBlink > 0.55f ||
            (layer.autoBlinkEnabled && (
                (effTime % 3.2f) > 3.06f ||
                    (speakEnergy > 0.42f && ((effTime * 2.9f) % 4.2f) > 4.04f)
                ))

        val strideSpeed = when (eval.pose) {
            CharacterPose.RUN -> 13.0f
            CharacterPose.WALK -> 6.5f
            CharacterPose.DANCE -> 7.5f
            else -> if (eval.isMoving) 6.5f else 0f
        }
        val legPhase = if (strideSpeed > 0f) effTime * strideSpeed else 0f

        val bounceY = when (eval.pose) {
            CharacterPose.JUMP -> -32f - abs(sin(effTime * 4.5f)) * 18f
            CharacterPose.DANCE -> abs(sin(effTime * 7.5f)) * -9f
            CharacterPose.FALL -> 34f
            CharacterPose.SLEEP -> 58f
            CharacterPose.SEATED_PADMASANA -> 22f
            CharacterPose.WALK -> abs(sin(legPhase)) * -4.5f
            CharacterPose.RUN -> abs(sin(legPhase)) * -9.0f
            CharacterPose.LAUGH -> sin(effTime * 12f) * 3.5f
            CharacterPose.CRY -> sin(effTime * 9f) * 2.5f
            CharacterPose.DRIVING_PUSHING -> sin(effTime * 16f) * 1.6f
            CharacterPose.STANDING -> sin(effTime * 2.0f) * 1.0f
            else -> if (strideSpeed > 0f) abs(sin(legPhase)) * -5f else sin(effTime * 2.0f) * 1.2f
        } + eval.ikOffsets.torsoDy * 24f

        val torsoTilt = eval.rotationDeg + when (eval.pose) {
            CharacterPose.RUN -> -11f
            CharacterPose.WALK -> -3f
            CharacterPose.DRIVING_PUSHING -> -14f
            CharacterPose.ANGRY_POSE -> 5f
            CharacterPose.PUNCH -> -14f
            CharacterPose.KICK -> 12f
            CharacterPose.FALL -> 66f
            CharacterPose.SLEEP -> 88f
            CharacterPose.LAUGH -> 7f + sin(effTime * 10f) * 5f
            CharacterPose.CRY -> -8f
            CharacterPose.THINKING -> -4f
            CharacterPose.JUMP -> -6f
            CharacterPose.DANCE -> sin(effTime * 3.8f) * 7f
            else -> 0f
        }

        val scaleX = if (eval.flipped) -baseScale else baseScale
        val scaleY = if (eval.flippedVertical) -baseScale else baseScale

        canvas.save()
        canvas.translate(posX + eval.ikOffsets.torsoDx * 24f * baseScale, posY + bounceY * baseScale)
        canvas.scale(scaleX, scaleY)
        canvas.rotate(torsoTilt)

        if (layer.rigMode == PngRigMode.SINGLE_PNG_FACE_RIG) {
            val fullBmp = loadFullPngPreserveQuality(context, layer.spriteSheetPath)
            if (fullBmp != null) {
                drawSinglePngCharacter(
                    context = context,
                    canvas = canvas,
                    fullBmp = fullBmp,
                    layer = layer,
                    eval = eval.copy(emotion = activeEmotion),
                    animTimeSec = effTime,
                    speakEnergy = speakEnergy,
                    viseme = activeViseme,
                    isBlinking = isBlinking
                )
            }
        } else {
            val sheet = getOrSliceSheet(context, layer.spriteSheetPath)
            if (sheet != null) {
                drawSlicedRig(
                    context = context,
                    canvas = canvas,
                    sheet = sheet,
                    layer = layer,
                    eval = eval.copy(emotion = activeEmotion),
                    pose = eval.pose,
                    handPose = eval.handPose,
                    animTimeSec = effTime,
                    legPhase = legPhase,
                    speakEnergy = speakEnergy,
                    viseme = activeViseme,
                    isBlinking = isBlinking,
                    isMoving = eval.isMoving
                )
            }
        }

        canvas.restore()
        bitmapPaint.alpha = 255

        if (isSelected) {
            drawSelectionBox(canvas, posX, posY, baseScale, stageWidth, stageHeight)
        }
    }

    private fun resolveViseme(keyframed: MouthViseme, speakEnergy: Float, timeSec: Float): MouthViseme {
        if (keyframed != MouthViseme.NEUTRAL) return keyframed
        if (speakEnergy <= 0.04f) return MouthViseme.CLOSED
        val cycle = abs(sin(timeSec * 14f))
        return when {
            speakEnergy > 0.65f -> if (cycle > 0.45f) MouthViseme.WIDE_OPEN else MouthViseme.O_ROUND
            speakEnergy > 0.38f -> if (cycle > 0.5f) MouthViseme.O_ROUND else MouthViseme.E_SMILE
            speakEnergy > 0.14f -> MouthViseme.SMALL_OPEN
            else -> MouthViseme.CLOSED
        }
    }

    private fun drawSinglePngCharacter(
        context: Context?,
        canvas: Canvas,
        fullBmp: Bitmap,
        layer: SpriteCharacterLayer,
        eval: EvaluatedTransform,
        animTimeSec: Float,
        speakEnergy: Float,
        viseme: MouthViseme,
        isBlinking: Boolean
    ) {
        val aspect = fullBmp.width.toFloat() / fullBmp.height.coerceAtLeast(1).toFloat()
        val drawH = 266f
        val drawW = (drawH * aspect).coerceIn(90f, 340f)
        val dst = RectF(-drawW / 2f, -155f, drawW / 2f, -155f + drawH)

        // Head-bone normalized rect inside the character PNG
        val hBox = clampHeadBox(layer.headBoxInImage)
        val headCx = dst.left + hBox.x * drawW + layer.headOffsetX + eval.ikOffsets.headDx * 28f
        val headCy = dst.top + hBox.y * drawH + layer.headOffsetY + eval.ikOffsets.headDy * 28f
        val headW = (hBox.w * drawW).coerceIn(36f, drawW * 0.90f)
        val headH = (hBox.h * drawH).coerceIn(36f, drawH * 0.70f)
        val headRect = RectF(headCx - headW / 2f, headCy - headH / 2f, headCx + headW / 2f, headCy + headH / 2f)

        val headTilt = eval.headTiltDeg + when {
            eval.pose == CharacterPose.LAUGH -> -6f + sin(animTimeSec * 11f) * 5f
            eval.pose == CharacterPose.CRY -> 8f
            eval.pose == CharacterPose.THINKING -> 7f
            eval.pose == CharacterPose.TALK || speakEnergy > 0.05f -> sin(animTimeSec * 6.0f) * (1.8f + speakEnergy * 2.8f)
            else -> sin(animTimeSec * 1.9f) * 0.8f
        }

        // Rotate whole character & facial rig together around head-neck pivot so mouth NEVER floats above head
        canvas.save()
        canvas.rotate(headTilt, headCx, headRect.bottom)
        canvas.drawBitmap(fullBmp, null, dst, bitmapPaint)

        // Eyes & Eyebrows strictly bound inside headRect!
        val activeGazeOrBrow = layer.useCustomFacialOverlay ||
            abs(eval.eyeGazeX) > 0.06f ||
            abs(eval.eyeGazeY) > 0.06f ||
            abs(eval.eyebrowRaise) > 0.06f ||
            abs(eval.eyebrowTiltDeg) > 1f

        if (activeGazeOrBrow || isBlinking) {
            val browsBox = clampFaceRect(layer.eyebrowsBox)
            val eyesBox = clampFaceRect(layer.eyesBox)
            if (activeGazeOrBrow) {
                drawOverlayEyebrows(
                    canvas = canvas,
                    left = headRect.left + (browsBox.x - browsBox.w / 2f) * headW,
                    top = headRect.top + (browsBox.y - browsBox.h / 2f) * headH,
                    right = headRect.left + (browsBox.x + browsBox.w / 2f) * headW,
                    bottom = headRect.top + (browsBox.y + browsBox.h / 2f) * headH,
                    emotion = eval.emotion,
                    eyebrowRaise = eval.eyebrowRaise,
                    eyebrowTiltDeg = eval.eyebrowTiltDeg
                )
            }
            if (activeGazeOrBrow || isBlinking) {
                drawOverlayEyes(
                    canvas = canvas,
                    left = headRect.left + (eyesBox.x - eyesBox.w / 2f) * headW,
                    top = headRect.top + (eyesBox.y - eyesBox.h / 2f) * headH,
                    right = headRect.left + (eyesBox.x + eyesBox.w / 2f) * headW,
                    bottom = headRect.top + (eyesBox.y + eyesBox.h / 2f) * headH,
                    isBlinking = isBlinking,
                    eyeGazeX = eval.eyeGazeX,
                    eyeGazeY = eval.eyeGazeY,
                    emotion = eval.emotion,
                    drawFullSclera = layer.useCustomFacialOverlay
                )
            }
        }

        // Mouth strictly anchored inside Head Bone rect with natural proportions + calibration offsets
        val mBox = clampFaceRect(layer.mouthBox)
        val rawMCx = headRect.left + (mBox.x + layer.mouthOffsetX.coerceIn(-0.40f, 0.40f)) * headW
        val rawMCy = headRect.top + (mBox.y + layer.mouthOffsetY.coerceIn(-0.40f, 0.40f)) * headH
        val mW = (mBox.w * layer.mouthWidthScale.coerceIn(0.4f, 2.2f) * headW).coerceIn(6f, headW * 0.42f)
        val mH = (mBox.h * layer.mouthHeightScale.coerceIn(0.4f, 2.2f) * headH).coerceIn(4f, headH * 0.26f)
        val mCx = rawMCx.coerceIn(headRect.left + mW * 0.45f, headRect.right - mW * 0.45f)
        val mCy = rawMCy.coerceIn(headRect.top + mH * 0.45f, headRect.bottom - mH * 0.15f)
        val mouthRect = RectF(mCx - mW / 2f, mCy - mH / 2f, mCx + mW / 2f, mCy + mH / 2f)

        val customMouthPath = layer.customVisemePaths[viseme.name]
            ?: if (viseme == MouthViseme.NEUTRAL) layer.customVisemePaths[MouthViseme.CLOSED.name] else null
        val customMouthBmp = customMouthPath?.let { loadFullPngPreserveQuality(context, it) }

        if (customMouthBmp != null) {
            canvas.drawBitmap(customMouthBmp, null, mouthRect, bitmapPaint)
        } else if (eval.pose != CharacterPose.SLEEP &&
            (speakEnergy > 0.04f || viseme != MouthViseme.NEUTRAL && viseme != MouthViseme.CLOSED || layer.useCustomFacialOverlay)
        ) {
            drawProceduralMouthViseme(
                canvas = canvas,
                rect = mouthRect,
                viseme = viseme,
                speakEnergy = speakEnergy,
                emotion = eval.emotion,
                mouthColor = layer.mouthColorHex.toInt()
            )
        }

        canvas.restore()
    }

    private fun drawSlicedRig(
        context: Context?,
        canvas: Canvas,
        sheet: SlicedChromaSheet,
        layer: SpriteCharacterLayer,
        eval: EvaluatedTransform,
        pose: CharacterPose,
        handPose: ChromaHandPose,
        animTimeSec: Float,
        legPhase: Float,
        speakEnergy: Float,
        viseme: MouthViseme,
        isBlinking: Boolean,
        isMoving: Boolean
    ) {
        val torsoH = 166f
        val torsoW = torsoH * sheet.torsoAspect
        val torsoTop = -92f
        val torsoBottom = torsoTop + torsoH
        val ik = eval.ikOffsets

        // 1. Legs (all 19 poses + IK foot/knee angles)
        val leftLegAngle = when (pose) {
            CharacterPose.STANDING -> 0f
            CharacterPose.SEATED_PADMASANA -> 62f
            CharacterPose.JUMP -> 26f
            CharacterPose.KICK -> 64f
            CharacterPose.SCARED -> sin(animTimeSec * 24f) * 7f
            CharacterPose.DRIVING_PUSHING -> 18f
            CharacterPose.RUN -> sin(legPhase) * 42f
            CharacterPose.WALK -> sin(legPhase) * 20f
            CharacterPose.DANCE -> sin(legPhase) * 16f
            else -> if (isMoving) sin(legPhase) * 20f else 0f
        } + ik.leftFootDx * 48f + ik.leftKneeDx * 26f

        val rightLegAngle = when (pose) {
            CharacterPose.STANDING -> 0f
            CharacterPose.SEATED_PADMASANA -> -58f
            CharacterPose.JUMP -> -26f
            CharacterPose.KICK -> -12f
            CharacterPose.SCARED -> -sin(animTimeSec * 24f) * 7f
            CharacterPose.DRIVING_PUSHING -> -16f
            CharacterPose.RUN -> -sin(legPhase) * 42f
            CharacterPose.WALK -> -sin(legPhase) * 20f
            CharacterPose.DANCE -> -sin(legPhase) * 16f
            else -> if (isMoving) -sin(legPhase) * 20f else 0f
        } + ik.rightFootDx * 48f + ik.rightKneeDx * 26f

        val legHipY = torsoBottom - 16f + layer.legOffsetY
        sheet.legLeft?.let { leg ->
            drawAlignedLimb(
                canvas = canvas,
                part = leg,
                torsoH = torsoH,
                pivotX = -torsoW * 0.16f + ik.leftKneeDx * 10f,
                pivotY = legHipY + ik.leftKneeDy * 10f,
                targetAngleDeg = leftLegAngle,
                scaleAdjust = (1.0f + ik.leftFootDy * 0.15f).coerceIn(0.7f, 1.3f)
            )
        }
        sheet.legRight?.let { leg ->
            drawAlignedLimb(
                canvas = canvas,
                part = leg,
                torsoH = torsoH,
                pivotX = torsoW * 0.16f + ik.rightKneeDx * 10f,
                pivotY = legHipY + ik.rightKneeDy * 10f,
                targetAngleDeg = rightLegAngle,
                scaleAdjust = (1.0f + ik.rightFootDy * 0.15f).coerceIn(0.7f, 1.3f)
            )
        }

        // 2. Back Arm (supports all 19 poses + IK elbow/hand dragging)
        val backShoulderX = -torsoW * 0.25f - layer.armOffsetX
        val backShoulderY = torsoTop + torsoH * 0.24f + layer.armOffsetY

        val backArmAngle = when (pose) {
            CharacterPose.PUNCH -> 18f
            CharacterPose.WAVE -> -12f
            CharacterPose.POINT -> 14f
            CharacterPose.JUMP -> -130f
            CharacterPose.LAUGH -> -22f + sin(animTimeSec * 10f) * 12f
            CharacterPose.CRY -> 46f
            CharacterPose.THINKING -> 8f
            CharacterPose.SCARED -> 44f
            CharacterPose.DRIVING_PUSHING -> 64f
            CharacterPose.ANGRY_POSE -> -28f
            CharacterPose.DANCE -> -36f - sin(animTimeSec * 7.5f) * 26f
            CharacterPose.TALK -> 16f + sin(animTimeSec * 5.2f) * (10f + speakEnergy * 14f)
            CharacterPose.RUN -> -sin(legPhase) * 38f
            CharacterPose.WALK -> -sin(legPhase) * 16f
            CharacterPose.STANDING -> if (speakEnergy > 0.05f) 10f + sin(animTimeSec * 5.2f) * (8f + speakEnergy * 10f) else 4f
            else -> if (isMoving) -sin(legPhase) * 16f else 6f
        } + ik.leftElbowDx * 55f + ik.leftHandDx * 35f

        val backElbowBend = when (pose) {
            CharacterPose.RUN -> 68f
            CharacterPose.CRY -> 108f
            CharacterPose.SCARED -> 86f
            CharacterPose.DRIVING_PUSHING -> 26f
            CharacterPose.TALK -> 32f + sin(animTimeSec * 6.5f) * (12f + speakEnergy * 14f)
            CharacterPose.DANCE -> 45f
            CharacterPose.STANDING -> if (speakEnergy > 0.05f) 24f + sin(animTimeSec * 6.2f) * (10f + speakEnergy * 12f) else 6f
            else -> 18f
        } + ik.leftHandDy * -55f + ik.leftElbowDy * 25f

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

        // 3. Torso
        sheet.torso?.let { torso ->
            canvas.drawBitmap(
                torso,
                null,
                RectF(-torsoW / 2f, torsoTop, torsoW / 2f, torsoBottom),
                bitmapPaint
            )
        }

        // 4. Anatomically Locked Head Bone + Facial Rig (mouth bound strictly inside head bone!)
        val headBob = eval.headTiltDeg + when {
            pose == CharacterPose.LAUGH -> 10f + sin(animTimeSec * 12f) * 6f
            pose == CharacterPose.CRY -> -10f
            pose == CharacterPose.THINKING -> -8f
            pose == CharacterPose.TALK || speakEnergy > 0.05f -> sin(animTimeSec * 6.5f) * (2.5f + speakEnergy * 3.5f)
            pose == CharacterPose.STANDING -> sin(animTimeSec * 2.0f) * 0.8f
            else -> sin(animTimeSec * 2.5f) * 1.4f
        }
        val headBmp = if (isBlinking) (sheet.headBlink ?: sheet.headOpen) else sheet.headOpen

        headBmp?.let { head ->
            val headH = (torsoH * sheet.headHeightRatioToTorso).coerceIn(48f, 66f)
            val headW = headH * sheet.headAspect
            val neckAnchorX = (sheet.neckXFrac - 0.5f) * torsoW + layer.headOffsetX + ik.headDx * 26f
            val neckAnchorY = torsoTop + torsoH * sheet.neckYFrac + layer.headOffsetY + ik.headDy * 26f

            canvas.save()
            canvas.translate(neckAnchorX, neckAnchorY)
            canvas.rotate(headBob)
            val dst = RectF(-headW * 0.50f, -headH * 0.84f, headW * 0.50f, headH * 0.16f)
            canvas.drawBitmap(head, null, dst, bitmapPaint)

            if (layer.useCustomFacialOverlay ||
                abs(eval.eyeGazeX) > 0.06f ||
                abs(eval.eyeGazeY) > 0.06f ||
                abs(eval.eyebrowRaise) > 0.06f ||
                abs(eval.eyebrowTiltDeg) > 1f
            ) {
                val eBox = clampFaceRect(layer.eyesBox)
                val bBox = clampFaceRect(layer.eyebrowsBox)
                drawOverlayEyebrows(
                    canvas = canvas,
                    left = dst.left + (bBox.x - bBox.w / 2f) * headW,
                    top = dst.top + (bBox.y - bBox.h / 2f) * headH,
                    right = dst.left + (bBox.x + bBox.w / 2f) * headW,
                    bottom = dst.top + (bBox.y + bBox.h / 2f) * headH,
                    emotion = eval.emotion,
                    eyebrowRaise = eval.eyebrowRaise,
                    eyebrowTiltDeg = eval.eyebrowTiltDeg
                )
                if (layer.useCustomFacialOverlay || abs(eval.eyeGazeX) > 0.06f || abs(eval.eyeGazeY) > 0.06f) {
                    drawOverlayEyes(
                        canvas = canvas,
                        left = dst.left + (eBox.x - eBox.w / 2f) * headW,
                        top = dst.top + (eBox.y - eBox.h / 2f) * headH,
                        right = dst.left + (eBox.x + eBox.w / 2f) * headW,
                        bottom = dst.top + (eBox.y + eBox.h / 2f) * headH,
                        isBlinking = isBlinking,
                        eyeGazeX = eval.eyeGazeX,
                        eyeGazeY = eval.eyeGazeY,
                        emotion = eval.emotion,
                        drawFullSclera = layer.useCustomFacialOverlay
                    )
                }
            }

            if (pose != CharacterPose.SLEEP) {
                val mBox = clampFaceRect(layer.mouthBox)
                val mouthCx = dst.left + (mBox.x + layer.mouthOffsetX.coerceIn(-0.4f, 0.4f)) * headW
                val mouthCy = dst.top + (mBox.y + layer.mouthOffsetY.coerceIn(-0.4f, 0.4f)) * headH
                val mW = (headW * mBox.w * layer.mouthWidthScale.coerceIn(0.4f, 2.2f)).coerceIn(7f, headW * 0.48f)
                val mH = (headH * mBox.h * layer.mouthHeightScale.coerceIn(0.4f, 2.2f)).coerceIn(4f, headH * 0.30f)
                val clampedCx = mouthCx.coerceIn(dst.left + mW * 0.4f, dst.right - mW * 0.4f)
                val clampedCy = mouthCy.coerceIn(dst.top + mH * 0.4f, dst.bottom - mH * 0.2f)
                val mouthRect = RectF(clampedCx - mW / 2f, clampedCy - mH / 2f, clampedCx + mW / 2f, clampedCy + mH / 2f)

                val customBmp = (layer.customVisemePaths[viseme.name]
                    ?: if (viseme == MouthViseme.NEUTRAL) layer.customVisemePaths[MouthViseme.CLOSED.name] else null)
                    ?.let { loadFullPngPreserveQuality(context, it) }

                if (customBmp != null) {
                    canvas.drawBitmap(customBmp, null, mouthRect, bitmapPaint)
                } else if (layer.useCustomFacialOverlay || sheet.mouths.isEmpty()) {
                    drawProceduralMouthViseme(
                        canvas = canvas,
                        rect = mouthRect,
                        viseme = viseme,
                        speakEnergy = speakEnergy,
                        emotion = eval.emotion,
                        mouthColor = layer.mouthColorHex.toInt()
                    )
                } else {
                    val mouthIdx = when (viseme) {
                        MouthViseme.WIDE_OPEN, MouthViseme.E_SMILE -> 2.coerceAtMost(sheet.mouths.lastIndex)
                        MouthViseme.O_ROUND -> 3.coerceAtMost(sheet.mouths.lastIndex)
                        MouthViseme.SMALL_OPEN, MouthViseme.FV_TEETH -> 1.coerceAtMost(sheet.mouths.lastIndex)
                        MouthViseme.CLOSED, MouthViseme.NEUTRAL -> when {
                            speakEnergy > 0.55f -> 2.coerceAtMost(sheet.mouths.lastIndex)
                            speakEnergy > 0.28f -> 3.coerceAtMost(sheet.mouths.lastIndex)
                            speakEnergy > 0.05f -> 1.coerceAtMost(sheet.mouths.lastIndex)
                            else -> 0
                        }
                    }
                    val mouthBmp = sheet.mouths[mouthIdx]
                    val mAspect = mouthBmp.width.toFloat() / mouthBmp.height.coerceAtLeast(1)
                    val fitW = (mW * 0.92f).coerceIn(8f, 24f)
                    val fitH = (fitW / mAspect * layer.mouthHeightScale.coerceIn(0.5f, 1.8f)).coerceIn(4f, 16f)
                    canvas.drawBitmap(
                        mouthBmp,
                        null,
                        RectF(clampedCx - fitW / 2f, clampedCy - fitH / 2f, clampedCx + fitW / 2f, clampedCy + fitH / 2f),
                        bitmapPaint
                    )
                }
            }
            canvas.restore()
        }

        // 5. Front Arm + Pose Actions + Hand Pose
        val frontShoulderX = torsoW * 0.20f + layer.armOffsetX
        val frontShoulderY = torsoTop + torsoH * 0.25f + layer.armOffsetY

        val frontArmAngle = when (pose) {
            CharacterPose.PUNCH -> 86f
            CharacterPose.POINT -> 84f
            CharacterPose.WAVE -> 136f + sin(animTimeSec * 9.0f) * 24f
            CharacterPose.JUMP -> 132f
            CharacterPose.LAUGH -> 24f + sin(animTimeSec * 10f) * 14f
            CharacterPose.CRY -> 48f
            CharacterPose.THINKING -> 28f
            CharacterPose.SCARED -> 52f
            CharacterPose.DRIVING_PUSHING -> 68f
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
        } + ik.rightElbowDx * 55f + ik.rightHandDx * 35f

        val frontElbowBend = when (pose) {
            CharacterPose.STANDING -> when {
                handPose == ChromaHandPose.CUP -> 58f
                speakEnergy > 0.05f -> 34f + sin(animTimeSec * 8.2f) * (12f + speakEnergy * 14f)
                else -> 8f
            }
            CharacterPose.PUNCH, CharacterPose.POINT -> 6f
            CharacterPose.WAVE -> 28f + sin(animTimeSec * 9.0f) * 14f
            CharacterPose.THINKING -> 114f // hand near chin
            CharacterPose.CRY -> 110f // wiping eyes
            CharacterPose.SCARED -> 82f
            CharacterPose.DRIVING_PUSHING -> 24f
            CharacterPose.RUN -> 72f
            CharacterPose.WALK -> 16f
            CharacterPose.TALK -> 42f + sin(animTimeSec * 8.5f) * (16f + speakEnergy * 14f)
            CharacterPose.DANCE -> 44f + sin(animTimeSec * 7.5f) * 16f
            else -> 18f
        } + ik.rightHandDy * -55f + ik.rightElbowDy * 25f

        val resolvedHandPose = when {
            handPose != ChromaHandPose.NEUTRAL -> handPose
            pose == CharacterPose.POINT -> ChromaHandPose.POINT
            pose == CharacterPose.WAVE || pose == CharacterPose.SCARED -> ChromaHandPose.OPEN_PALM
            else -> handPose
        }
        val activeHand = sheet.hands[resolvedHandPose] ?: sheet.hands[ChromaHandPose.NEUTRAL]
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
            isSword = resolvedHandPose == ChromaHandPose.SWORD
        )
    }

    fun drawProceduralMouthViseme(
        canvas: Canvas,
        rect: RectF,
        viseme: MouthViseme,
        speakEnergy: Float,
        emotion: CharacterEmotion,
        mouthColor: Int
    ) {
        val cx = rect.centerX()
        val cy = rect.centerY()
        val halfW = (rect.width() * 0.48f).coerceAtLeast(3.5f)
        val halfH = (rect.height() * 0.48f).coerceAtLeast(2.2f)

        when (viseme) {
            MouthViseme.CLOSED, MouthViseme.NEUTRAL -> {
                faceStrokePaint.color = mouthColor
                faceStrokePaint.strokeWidth = (halfH * 0.55f).coerceIn(1.6f, 3.4f)
                when (emotion) {
                    CharacterEmotion.HAPPY -> canvas.drawArc(
                        RectF(cx - halfW, cy - halfH, cx + halfW, cy + halfH),
                        10f, 160f, false, faceStrokePaint
                    )
                    CharacterEmotion.SAD -> canvas.drawArc(
                        RectF(cx - halfW, cy, cx + halfW, cy + halfH * 1.4f),
                        195f, 150f, false, faceStrokePaint
                    )
                    CharacterEmotion.ANGRY -> canvas.drawLine(cx - halfW, cy + halfH * 0.3f, cx + halfW, cy - halfH * 0.3f, faceStrokePaint)
                    CharacterEmotion.SURPRISED -> {
                        faceFillPaint.color = mouthColor
                        canvas.drawOval(RectF(cx - halfW * 0.45f, cy - halfH * 0.6f, cx + halfW * 0.45f, cy + halfH * 0.8f), faceFillPaint)
                    }
                    else -> canvas.drawArc(
                        RectF(cx - halfW * 0.85f, cy - halfH * 0.4f, cx + halfW * 0.85f, cy + halfH * 0.6f),
                        15f, 150f, false, faceStrokePaint
                    )
                }
            }
            MouthViseme.SMALL_OPEN -> {
                val h = halfH * (0.65f + speakEnergy * 0.35f)
                faceFillPaint.color = mouthColor
                canvas.drawOval(RectF(cx - halfW * 0.78f, cy - h, cx + halfW * 0.78f, cy + h), faceFillPaint)
                faceFillPaint.color = Color.WHITE
                canvas.drawRect(cx - halfW * 0.48f, cy - h * 0.8f, cx + halfW * 0.48f, cy - h * 0.25f, faceFillPaint)
            }
            MouthViseme.WIDE_OPEN -> {
                val h = halfH * (1.05f + speakEnergy * 0.40f)
                faceFillPaint.color = mouthColor
                canvas.drawOval(RectF(cx - halfW, cy - h * 0.75f, cx + halfW, cy + h), faceFillPaint)
                faceFillPaint.color = Color.parseColor("#E85D75")
                canvas.drawOval(RectF(cx - halfW * 0.52f, cy + h * 0.15f, cx + halfW * 0.52f, cy + h * 0.92f), faceFillPaint)
                faceFillPaint.color = Color.WHITE
                canvas.drawRect(cx - halfW * 0.68f, cy - h * 0.68f, cx + halfW * 0.68f, cy - h * 0.20f, faceFillPaint)
            }
            MouthViseme.O_ROUND -> {
                val rW = halfW * 0.58f
                val rH = halfH * (0.95f + speakEnergy * 0.30f)
                faceFillPaint.color = mouthColor
                canvas.drawOval(RectF(cx - rW, cy - rH, cx + rW, cy + rH), faceFillPaint)
                faceStrokePaint.color = Color.parseColor("#F4B6C2")
                faceStrokePaint.strokeWidth = 1.5f
                canvas.drawOval(RectF(cx - rW, cy - rH, cx + rW, cy + rH), faceStrokePaint)
            }
            MouthViseme.E_SMILE -> {
                val w = halfW * 1.06f
                val h = halfH * 0.75f
                faceFillPaint.color = mouthColor
                canvas.drawRoundRect(RectF(cx - w, cy - h * 0.7f, cx + w, cy + h * 0.8f), h, h, faceFillPaint)
                faceFillPaint.color = Color.WHITE
                canvas.drawRect(cx - w * 0.76f, cy - h * 0.55f, cx + w * 0.76f, cy - h * 0.05f, faceFillPaint)
            }
            MouthViseme.FV_TEETH -> {
                val w = halfW * 0.92f
                val h = halfH * 0.62f
                faceFillPaint.color = mouthColor
                canvas.drawRoundRect(RectF(cx - w, cy - h * 0.5f, cx + w, cy + h * 0.7f), h * 0.6f, h * 0.6f, faceFillPaint)
                faceFillPaint.color = Color.WHITE
                canvas.drawRect(cx - w * 0.8f, cy - h * 0.45f, cx + w * 0.8f, cy + h * 0.15f, faceFillPaint)
            }
        }
    }

    private fun drawOverlayEyes(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        isBlinking: Boolean,
        eyeGazeX: Float,
        eyeGazeY: Float,
        emotion: CharacterEmotion,
        drawFullSclera: Boolean
    ) {
        val w = (right - left).coerceAtLeast(12f)
        val h = (bottom - top).coerceAtLeast(5f)
        val cy = (top + bottom) / 2f
        val leftX = left + w * 0.28f
        val rightX = right - w * 0.28f
        val eyeR = (minOf(w * 0.18f, h * 0.48f)).coerceIn(2.2f, 9f)

        if (isBlinking) {
            faceStrokePaint.color = Color.parseColor("#211A18")
            faceStrokePaint.strokeWidth = (eyeR * 0.45f).coerceIn(1.6f, 3.0f)
            canvas.drawLine(leftX - eyeR, cy, leftX + eyeR, cy, faceStrokePaint)
            canvas.drawLine(rightX - eyeR, cy, rightX + eyeR, cy, faceStrokePaint)
            return
        }

        val scleraR = if (emotion == CharacterEmotion.SURPRISED) eyeR * 1.15f else eyeR
        if (drawFullSclera) {
            faceFillPaint.color = Color.WHITE
            canvas.drawCircle(leftX, cy, scleraR, faceFillPaint)
            canvas.drawCircle(rightX, cy, scleraR, faceFillPaint)
            faceStrokePaint.color = Color.parseColor("#2B2320")
            faceStrokePaint.strokeWidth = 1.2f
            canvas.drawCircle(leftX, cy, scleraR, faceStrokePaint)
            canvas.drawCircle(rightX, cy, scleraR, faceStrokePaint)
        }

        val maxShift = scleraR * 0.42f
        val gx = eyeGazeX.coerceIn(-1f, 1f) * maxShift
        val gy = eyeGazeY.coerceIn(-1f, 1f) * maxShift
        val pupilR = (scleraR * 0.56f).coerceIn(1.6f, 5.0f)
        faceFillPaint.color = Color.parseColor("#1B1716")
        canvas.drawCircle(leftX + gx, cy + gy, pupilR, faceFillPaint)
        canvas.drawCircle(rightX + gx, cy + gy, pupilR, faceFillPaint)
        faceFillPaint.color = Color.WHITE
        canvas.drawCircle(leftX + gx - pupilR * 0.3f, cy + gy - pupilR * 0.3f, pupilR * 0.28f, faceFillPaint)
        canvas.drawCircle(rightX + gx - pupilR * 0.3f, cy + gy - pupilR * 0.3f, pupilR * 0.28f, faceFillPaint)
    }

    private fun drawOverlayEyebrows(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        emotion: CharacterEmotion,
        eyebrowRaise: Float,
        eyebrowTiltDeg: Float
    ) {
        val w = (right - left).coerceAtLeast(12f)
        val h = (bottom - top).coerceAtLeast(3.5f)
        val liftOffset = -eyebrowRaise.coerceIn(-0.6f, 1.2f) * (h * 0.9f)
        val cy = (top + bottom) / 2f + liftOffset
        val lX1 = left + w * 0.08f
        val lX2 = left + w * 0.40f
        val rX1 = right - w * 0.40f
        val rX2 = right - w * 0.08f

        val tiltDy = sin(eyebrowTiltDeg.coerceIn(-35f, 35f) * PI / 180.0).toFloat() * (w * 0.14f)
        val emoDelta = when (emotion) {
            CharacterEmotion.ANGRY -> 3.0f
            CharacterEmotion.SAD -> -2.8f
            else -> 0f
        }
        val d = tiltDy + emoDelta

        faceStrokePaint.color = Color.parseColor("#241914")
        faceStrokePaint.strokeWidth = (h * 0.40f).coerceIn(1.6f, 3.6f)
        canvas.drawLine(lX1, cy - d, lX2, cy + d, faceStrokePaint)
        canvas.drawLine(rX1, cy + d, rX2, cy - d, faceStrokePaint)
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
