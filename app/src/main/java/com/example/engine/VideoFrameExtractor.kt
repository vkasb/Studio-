package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaMetadataRetriever
import com.example.model.ChromaKeyConfig
import com.example.model.LayerAnimationType
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

data class LayerAnimationState(
    val offsetXNorm: Float = 0f,
    val offsetYNorm: Float = 0f,
    val scaleMul: Float = 1f,
    val alphaMul: Float = 1f
)

object VideoFrameExtractor {

    private val frameCache = object : LinkedHashMap<String, Bitmap>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean {
            return size > 32
        }
    }

    private val chromaCache = object : LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean {
            return size > 16
        }
    }

    fun probeDurationSec(filePath: String): Float {
        if (!File(filePath).exists()) return 5f
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(filePath)
            val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 5000L
            (ms / 1000f).coerceAtLeast(1f)
        } catch (_: Exception) {
            5f
        } finally {
            runCatching { retriever.release() }
        }
    }

    @Synchronized
    fun getFrameBitmap(
        filePath: String,
        sourceTimeSec: Float,
        exactForExport: Boolean = false
    ): Bitmap? {
        if (!File(filePath).exists()) return null
        val bucketMs = if (exactForExport) {
            (sourceTimeSec * 1000f).toLong().coerceAtLeast(0L)
        } else {
            ((sourceTimeSec * 1000f).toLong().coerceAtLeast(0L) / 80L) * 80L
        }
        val key = "$filePath@$bucketMs"
        frameCache[key]?.let { if (!it.isRecycled) return it }

        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(filePath)
            val option = if (exactForExport) {
                MediaMetadataRetriever.OPTION_CLOSEST
            } else {
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            }
            val raw = retriever.getFrameAtTime(bucketMs * 1000L, option)
                ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (raw != null) {
                val maxEdge = 960
                val scaled = if (raw.width > maxEdge || raw.height > maxEdge) {
                    val ratio = maxEdge.toFloat() / maxOf(raw.width, raw.height).toFloat()
                    val dstW = (raw.width * ratio).toInt().coerceAtLeast(64)
                    val dstH = (raw.height * ratio).toInt().coerceAtLeast(64)
                    Bitmap.createScaledBitmap(raw, dstW, dstH, true).also {
                        if (it != raw) raw.recycle()
                    }
                } else raw
                frameCache[key] = scaled
                scaled
            } else null
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    @Synchronized
    fun applyChromaKeyCached(src: Bitmap, config: ChromaKeyConfig): Bitmap {
        if (!config.enabled || src.isRecycled) return src
        val cacheKey = "${System.identityHashCode(src)}_${config.keyGreen}_${(config.threshold * 100).roundToInt()}_${(config.smoothness * 100).roundToInt()}"
        chromaCache[cacheKey]?.let { if (!it.isRecycled) return it }

        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        val thresh = config.threshold.coerceIn(0.05f, 0.85f)
        val smooth = config.smoothness.coerceIn(0.02f, 0.50f)

        for (i in pixels.indices) {
            val c = pixels[i]
            val a = (c ushr 24) and 0xFF
            if (a == 0) continue
            val r = ((c ushr 16) and 0xFF) / 255f
            val g = ((c ushr 8) and 0xFF) / 255f
            val b = (c and 0xFF) / 255f

            val dominance = if (config.keyGreen) {
                g - max(r, b)
            } else {
                b - max(r, g)
            }
            if (dominance > thresh) {
                val factor = ((dominance - thresh) / smooth).coerceIn(0f, 1f)
                val newAlpha = ((1f - factor) * a).toInt().coerceIn(0, 255)
                // Also reduce green/blue spill slightly on semi-transparent edges
                val nr = (r * 255f).toInt().coerceIn(0, 255)
                val ng = if (config.keyGreen && factor > 0.1f) ((g - factor * dominance * 0.6f).coerceIn(0f, 1f) * 255f).toInt() else (g * 255f).toInt()
                val nb = if (!config.keyGreen && factor > 0.1f) ((b - factor * dominance * 0.6f).coerceIn(0f, 1f) * 255f).toInt() else (b * 255f).toInt()
                pixels[i] = Color.argb(newAlpha, nr, ng, nb)
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        chromaCache[cacheKey] = out
        return out
    }

    fun evaluateAnimation(
        type: LayerAnimationType,
        elapsedInClipSec: Float
    ): LayerAnimationState {
        val t = elapsedInClipSec.coerceAtLeast(0f)
        val entryDur = 0.55f
        val p = (t / entryDur).coerceIn(0f, 1f)
        val ease = 1f - (1f - p) * (1f - p) * (1f - p)
        return when (type) {
            LayerAnimationType.NONE -> LayerAnimationState()
            LayerAnimationType.FADE -> LayerAnimationState(alphaMul = ease)
            LayerAnimationType.POP -> LayerAnimationState(
                scaleMul = (0.35f + 0.65f * ease),
                alphaMul = p.coerceAtLeast(0.15f)
            )
            LayerAnimationType.SLIDE_LEFT -> LayerAnimationState(
                offsetXNorm = -(1f - ease) * 0.45f,
                alphaMul = (p * 1.4f).coerceIn(0.2f, 1f)
            )
            LayerAnimationType.SLIDE_RIGHT -> LayerAnimationState(
                offsetXNorm = (1f - ease) * 0.45f,
                alphaMul = (p * 1.4f).coerceIn(0.2f, 1f)
            )
            LayerAnimationType.BOUNCE -> LayerAnimationState(
                offsetYNorm = -abs(sin(t * 5.5f)) * 0.055f
            )
            LayerAnimationType.FLOAT -> LayerAnimationState(
                offsetYNorm = sin(t * 2.8f) * 0.032f
            )
        }
    }
}
