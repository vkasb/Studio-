package com.example.engine

import com.example.model.TimelineSnapMode
import kotlin.math.abs

data class TimelineSpanItem(
    val id: String,
    val startSec: Float,
    val endSec: Float,
    val isLocked: Boolean
)

data class SnapResult(
    val valueSec: Float,
    val guideTimeSec: Float?
)

data class CameraViewState(
    val zoom: Float,
    val panX: Float,
    val panY: Float
)

object TimelineAndCameraMath {

    fun computeSnapToleranceSec(
        durationSec: Float,
        zoomedTrackWidthPx: Float,
        thresholdPx: Float = 36f
    ): Float {
        val dur = durationSec.coerceAtLeast(1f)
        val widthPx = zoomedTrackWidthPx.coerceAtLeast(120f)
        val pxTol = (thresholdPx / widthPx) * dur
        return pxTol.coerceIn(0.06f, (dur * 0.035f).coerceIn(0.18f, 1.0f))
    }

    fun snapEdgeTimestamp(
        rawSec: Float,
        snapMode: TimelineSnapMode,
        snapEdges: List<Float>,
        toleranceSec: Float,
        gridSnapEnabled: Boolean
    ): SnapResult {
        var candidate = rawSec.coerceAtLeast(0f)
        if (snapMode == TimelineSnapMode.FREE) {
            return SnapResult(candidate, null)
        }
        if (gridSnapEnabled) {
            candidate = (kotlin.math.round(candidate * 2f) / 2f).coerceAtLeast(0f)
        }
        if (snapMode != TimelineSnapMode.SNAP) {
            return SnapResult(candidate, null)
        }
        var best = candidate
        var bestDist = toleranceSec
        var guide: Float? = null
        for (edge in snapEdges) {
            val d = abs(candidate - edge)
            if (d < bestDist) {
                bestDist = d
                best = edge
                guide = edge
            }
        }
        return SnapResult(best.coerceAtLeast(0f), guide)
    }

    fun snapMoveClipStart(
        rawStartSec: Float,
        clipDurationSec: Float,
        snapMode: TimelineSnapMode,
        snapEdges: List<Float>,
        toleranceSec: Float,
        gridSnapEnabled: Boolean
    ): SnapResult {
        var sClean = rawStartSec.coerceAtLeast(0f)
        if (snapMode == TimelineSnapMode.FREE) {
            return SnapResult(sClean, null)
        }
        if (gridSnapEnabled) {
            sClean = (kotlin.math.round(sClean * 2f) / 2f).coerceAtLeast(0f)
        }
        if (snapMode != TimelineSnapMode.SNAP) {
            return SnapResult(sClean, null)
        }
        var bestStart = sClean
        var bestDist = toleranceSec
        var guide: Float? = null
        for (edge in snapEdges) {
            val dStart = abs(sClean - edge)
            if (dStart < bestDist) {
                bestDist = dStart
                bestStart = edge
                guide = edge
            }
            val dEnd = abs((sClean + clipDurationSec) - edge)
            if (dEnd < bestDist && edge - clipDurationSec >= 0f) {
                bestDist = dEnd
                bestStart = edge - clipDurationSec
                guide = edge
            }
        }
        return SnapResult(bestStart.coerceAtLeast(0f), guide)
    }

    /**
     * Packs unlocked clips tightly end-to-end starting at 0s while preserving order, durations,
     * and keeping all locked clip positions completely untouched.
     */
    fun packClipSpansAutoArrange(items: List<TimelineSpanItem>): Map<String, Pair<Float, Float>> {
        if (items.isEmpty()) return emptyMap()
        val locked = items.filter { it.isLocked }.sortedBy { it.startSec }
        val unlocked = items.filterNot { it.isLocked }.sortedBy { it.startSec }

        val result = LinkedHashMap<String, Pair<Float, Float>>(items.size)
        locked.forEach { l ->
            result[l.id] = l.startSec.coerceAtLeast(0f) to l.endSec.coerceAtLeast(l.startSec + 0.1f)
        }

        var cursor = 0f
        for (clip in unlocked) {
            val dur = (clip.endSec - clip.startSec).coerceAtLeast(0.1f)
            while (true) {
                val overlap = locked.firstOrNull { l ->
                    val lStart = l.startSec.coerceAtLeast(0f)
                    val lEnd = l.endSec.coerceAtLeast(lStart + 0.1f)
                    cursor < lEnd - 0.001f && (cursor + dur) > lStart + 0.001f
                }
                if (overlap != null) {
                    cursor = overlap.endSec.coerceAtLeast(overlap.startSec + 0.1f)
                } else {
                    break
                }
            }
            result[clip.id] = cursor to (cursor + dur)
            cursor += dur
        }
        return result
    }

    /**
     * Ripple-shifts or extends a clip span when inserting [deltaSec] frames at [playheadSec].
     */
    fun computeRippleInsertFrames(
        startSec: Float,
        endSec: Float,
        playheadSec: Float,
        deltaSec: Float
    ): Pair<Float, Float> {
        val d = deltaSec.coerceAtLeast(0f)
        if (d <= 0f) return startSec to endSec
        return when {
            startSec >= playheadSec - 0.001f -> (startSec + d) to (endSec + d)
            endSec > playheadSec + 0.001f -> startSec to (endSec + d)
            else -> startSec to endSec
        }
    }

    /**
     * Ripple-deletes the time window [playheadSec, playheadSec + deltaSec).
     * Returns null if the clip falls completely inside the deleted window and should be removed.
     */
    fun computeRippleDeleteFrames(
        startSec: Float,
        endSec: Float,
        playheadSec: Float,
        deltaSec: Float,
        minClipDurSec: Float = 0.2f
    ): Pair<Float, Float>? {
        val d = deltaSec.coerceAtLeast(0f)
        if (d <= 0f) return startSec to endSec
        val cutEnd = playheadSec + d
        if (endSec <= playheadSec + 0.001f) {
            return startSec to endSec
        }
        if (startSec >= cutEnd - 0.001f) {
            return (startSec - d).coerceAtLeast(0f) to (endSec - d).coerceAtLeast(minClipDurSec)
        }
        // Clip overlaps [playheadSec, cutEnd)
        val beforeDur = (playheadSec - startSec).coerceAtLeast(0f)
        val afterDur = (endSec - cutEnd).coerceAtLeast(0f)
        val remainingDur = beforeDur + afterDur
        if (remainingDur < minClipDurSec) {
            return null
        }
        val newStart = minOf(startSec, playheadSec).coerceAtLeast(0f)
        val newEnd = (newStart + remainingDur).coerceAtLeast(newStart + minClipDurSec)
        return newStart to newEnd
    }

    /**
     * Shifts or ripples a list of [com.example.model.ActivityKeyframe] for insert/delete frames.
     */
    fun rippleKeyframesInsert(
        keyframes: List<com.example.model.ActivityKeyframe>,
        playheadSec: Float,
        deltaSec: Float
    ): List<com.example.model.ActivityKeyframe> {
        val d = deltaSec.coerceAtLeast(0f)
        if (d <= 0f || keyframes.isEmpty()) return keyframes
        return keyframes.map { kf ->
            if (kf.timeSec >= playheadSec - 0.001f) kf.copy(timeSec = kf.timeSec + d) else kf
        }
    }

    fun rippleKeyframesDelete(
        keyframes: List<com.example.model.ActivityKeyframe>,
        playheadSec: Float,
        deltaSec: Float
    ): List<com.example.model.ActivityKeyframe> {
        val d = deltaSec.coerceAtLeast(0f)
        if (d <= 0f || keyframes.isEmpty()) return keyframes
        val cutEnd = playheadSec + d
        return keyframes.mapNotNull { kf ->
            when {
                kf.timeSec < playheadSec -> kf
                kf.timeSec >= cutEnd -> kf.copy(timeSec = (kf.timeSec - d).coerceAtLeast(0f))
                else -> null
            }
        }
    }

    /**
     * Computes new horizontal scroll offset in pixels when pinching timeline around viewport localCentroidX
     * so that the timestamp under the two fingers stays anchored in place.
     */
    fun computeCentroidScrollPx(
        oldScrollPx: Float,
        oldTrackWidthPx: Float,
        newTrackWidthPx: Float,
        viewportWidthPx: Float,
        localCentroidX: Float
    ): Float {
        val oldW = oldTrackWidthPx.coerceAtLeast(1f)
        val clampedCentroid = localCentroidX.coerceIn(0f, viewportWidthPx.coerceAtLeast(1f))
        val contentX = (oldScrollPx + clampedCentroid).coerceIn(0f, oldW)
        val frac = (contentX / oldW).coerceIn(0f, 1f)
        val maxScroll = (newTrackWidthPx - viewportWidthPx).coerceAtLeast(0f)
        return (frac * newTrackWidthPx - clampedCentroid).coerceIn(0f, maxScroll)
    }

    /**
     * Maps pointer position inside Ruler track content [0..zoomedWidthPx] to clamped time [0..durationSec].
     */
    fun pointerXToPlayheadSec(
        pointerXInContent: Float,
        zoomedWidthPx: Float,
        durationSec: Float
    ): Float {
        val dur = durationSec.coerceAtLeast(1f)
        val w = zoomedWidthPx.coerceAtLeast(1f)
        return ((pointerXInContent / w).coerceIn(0f, 1f) * dur)
    }

    /**
     * Screen pixel (sx, sy) -> Normalized Stage coordinate (nx, ny) inverting preview camera zoom & pan.
     */
    fun screenToStageNorm(
        sx: Float,
        sy: Float,
        stageWidthPx: Float,
        stageHeightPx: Float,
        cameraZoom: Float,
        cameraPanX: Float,
        cameraPanY: Float
    ): Pair<Float, Float> {
        val w = stageWidthPx.coerceAtLeast(1f)
        val h = stageHeightPx.coerceAtLeast(1f)
        val z = cameraZoom.coerceIn(0.4f, 4.0f)
        val nx = 0.5f + ((sx / w) - 0.5f - cameraPanX) / z
        val ny = 0.5f + ((sy / h) - 0.5f - cameraPanY) / z
        return nx to ny
    }

    /**
     * Normalized Stage coordinate (nx, ny) -> Screen pixel (sx, sy) applying preview camera zoom & pan.
     */
    fun stageNormToScreen(
        nx: Float,
        ny: Float,
        stageWidthPx: Float,
        stageHeightPx: Float,
        cameraZoom: Float,
        cameraPanX: Float,
        cameraPanY: Float
    ): Pair<Float, Float> {
        val z = cameraZoom.coerceIn(0.4f, 4.0f)
        val sx = (0.5f + cameraPanX) * stageWidthPx + (nx - 0.5f) * stageWidthPx * z
        val sy = (0.5f + cameraPanY) * stageHeightPx + (ny - 0.5f) * stageHeightPx * z
        return sx to sy
    }

    /**
     * Computes new CameraViewState during a 2-finger pinch + pan gesture anchored at screen centroid (cx, cy).
     */
    fun computeCameraPinchPan(
        currentZoom: Float,
        currentPanX: Float,
        currentPanY: Float,
        zoomChange: Float,
        panDeltaXPx: Float,
        panDeltaYPx: Float,
        centroidXPx: Float,
        centroidYPx: Float,
        stageWidthPx: Float,
        stageHeightPx: Float
    ): CameraViewState {
        val w = stageWidthPx.coerceAtLeast(1f)
        val h = stageHeightPx.coerceAtLeast(1f)
        val oldZ = currentZoom.coerceIn(0.4f, 4.0f)
        val newZ = (oldZ * zoomChange).coerceIn(0.4f, 4.0f)
        val (nxC, nyC) = screenToStageNorm(centroidXPx, centroidYPx, w, h, oldZ, currentPanX, currentPanY)
        val maxPan = (0.65f + (newZ - 1f).coerceAtLeast(0f) * 0.45f).coerceIn(0.65f, 1.8f)
        val newPanX = (((centroidXPx + panDeltaXPx) / w - 0.5f) - (nxC - 0.5f) * newZ).coerceIn(-maxPan, maxPan)
        val newPanY = (((centroidYPx + panDeltaYPx) / h - 0.5f) - (nyC - 0.5f) * newZ).coerceIn(-maxPan, maxPan)
        return CameraViewState(newZ, newPanX, newPanY)
    }
}
