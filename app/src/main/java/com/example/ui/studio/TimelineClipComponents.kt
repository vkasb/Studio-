package com.example.ui.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BuiltInCatalog
import com.example.model.AudioTrackItem
import com.example.model.BackgroundMode
import com.example.model.SceneKeyframe
import com.example.model.SceneTransitionType
import com.example.model.TextOverlayItem
import com.example.model.VideoLayer
import com.example.model.VoiceChangerPreset
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.TextMuted
import kotlin.math.abs

@Composable
internal fun TrackHeaderPill(
    isVisible: Boolean,
    isLocked: Boolean,
    badgeColor: Color,
    icon: ImageVector,
    onToggleVisibility: () -> Unit,
    onToggleLock: () -> Unit,
    onBadgeClick: () -> Unit,
    onAddClick: (() -> Unit)? = null,
    testTagPrefix: String
) {
    Surface(
        color = Color(0xFF212434),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .width(104.dp)
            .fillMaxHeight()
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IconButton(
                onClick = onToggleVisibility,
                modifier = Modifier
                    .size(21.dp)
                    .testTag("${testTagPrefix}_vis")
            ) {
                Icon(
                    imageVector = if (isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = "Toggle Visibility",
                    tint = if (isVisible) Color.White else TextMuted,
                    modifier = Modifier.size(13.dp)
                )
            }
            IconButton(
                onClick = onToggleLock,
                modifier = Modifier
                    .size(21.dp)
                    .testTag("${testTagPrefix}_lock")
            ) {
                Icon(
                    imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                    contentDescription = if (isLocked) "Unlock Layer" else "Lock Layer",
                    tint = if (isLocked) AmberTertiary else TextMuted,
                    modifier = Modifier.size(12.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(19.dp)
                    .clip(CircleShape)
                    .background(badgeColor.copy(alpha = 0.92f))
                    .clickable(onClick = onBadgeClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color(0xFF0E121B),
                    modifier = Modifier.size(11.dp)
                )
            }
            if (onAddClick != null) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2E3552))
                        .clickable(onClick = onAddClick)
                        .testTag("${testTagPrefix}_add_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add to Layer",
                        tint = badgeColor,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun DraggableClipSpan(
    clipId: String,
    startSec: Float,
    endSec: Float,
    projectDuration: Float,
    maxTrackWidth: Dp,
    isSelected: Boolean,
    isVisible: Boolean,
    isLocked: Boolean,
    brush: Brush,
    borderColor: Color,
    label: String,
    labelColor: Color,
    keyframeTimes: List<Float> = emptyList(),
    waveformPeaks: List<Float> = emptyList(),
    hasInTransition: Boolean = false,
    hasOutTransition: Boolean = false,
    onKeyframeTap: (Float) -> Unit = {},
    onSelect: () -> Unit,
    onDoubleTap: () -> Unit = {},
    onLongPress: () -> Unit = {},
    onDragStart: (String) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onMoveClip: (String, Float, Float) -> Unit,
    onResizeLeft: (String, Float, Float) -> Unit,
    onResizeRight: (String, Float, Float) -> Unit
) {
    val dur = projectDuration.coerceAtLeast(1f)
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val trackWidthPx = with(density) { maxTrackWidth.toPx().coerceAtLeast(60f) }

    val curStart by rememberUpdatedState(startSec)
    val curEnd by rememberUpdatedState(endSec)
    val curDur by rememberUpdatedState(dur)
    val curTrackWidthPx by rememberUpdatedState(trackWidthPx)
    val curLocked by rememberUpdatedState(isLocked)
    val curOnSelect by rememberUpdatedState(onSelect)
    val curOnDoubleTap by rememberUpdatedState(onDoubleTap)
    val curOnLongPress by rememberUpdatedState(onLongPress)
    val curOnDragStart by rememberUpdatedState(onDragStart)
    val curOnDragEnd by rememberUpdatedState(onDragEnd)
    val curOnMoveClip by rememberUpdatedState(onMoveClip)
    val curOnResizeLeft by rememberUpdatedState(onResizeLeft)
    val curOnResizeRight by rememberUpdatedState(onResizeRight)

    val startFrac = (startSec / dur).coerceIn(0f, 0.99f)
    val endFrac = (endSec / dur).coerceIn(startFrac + 0.008f, 1.0f)
    val barLeft = maxTrackWidth * startFrac
    val barWidth = (maxTrackWidth * (endFrac - startFrac)).coerceAtLeast(36.dp)

    Box(
        modifier = Modifier
            .offset(x = barLeft)
            .width(barWidth)
            .fillMaxHeight()
            .clip(RoundedCornerShape(6.dp))
            .background(brush)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) Color.White else borderColor,
                shape = RoundedCornerShape(6.dp)
            )
            .pointerInput(clipId) {
                detectTapGestures(
                    onTap = { curOnSelect() },
                    onDoubleTap = {
                        curOnSelect()
                        curOnDoubleTap()
                    }
                )
            }
            .pointerInput(clipId, isSelected, isLocked) {
                if (isSelected && !isLocked) {
                    var dragStartSec = 0f
                    var cumDx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = {
                            curOnSelect()
                            curOnDragStart(clipId)
                            dragStartSec = curStart
                            cumDx = 0f
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            cumDx += dragAmount
                            val deltaSec = (cumDx / curTrackWidthPx) * curDur
                            curOnMoveClip(clipId, (dragStartSec + deltaSec).coerceAtLeast(0f), curTrackWidthPx)
                        },
                        onDragEnd = { curOnDragEnd() },
                        onDragCancel = { curOnDragEnd() }
                    )
                } else {
                    var dragStartSec = 0f
                    var cumDx = 0f
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            curOnSelect()
                            if (curLocked) {
                                curOnLongPress()
                            } else {
                                curOnDragStart(clipId)
                                dragStartSec = curStart
                                cumDx = 0f
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (!curLocked) {
                                cumDx += dragAmount.x
                                val deltaSec = (cumDx / curTrackWidthPx) * curDur
                                curOnMoveClip(clipId, (dragStartSec + deltaSec).coerceAtLeast(0f), curTrackWidthPx)
                            }
                        },
                        onDragEnd = { curOnDragEnd() },
                        onDragCancel = { curOnDragEnd() }
                    )
                }
            }
            .testTag("timeline_clip_$clipId")
    ) {
        if (waveformPeaks.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 4.dp)) {
                val count = waveformPeaks.size
                val stepW = size.width / count.coerceAtLeast(1)
                val midY = size.height / 2f
                for (i in 0 until count) {
                    val amp = waveformPeaks[i].coerceIn(0.1f, 1f)
                    val h = (size.height * 0.8f * amp).coerceAtLeast(3f)
                    val x = i * stepW + stepW * 0.5f
                    drawLine(
                        color = Color.White.copy(alpha = if (isVisible) 0.52f else 0.2f),
                        start = Offset(x, midY - h / 2f),
                        end = Offset(x, midY + h / 2f),
                        strokeWidth = (stepW * 0.55f).coerceIn(1.5f, 4f)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isVisible) labelColor else TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (isLocked) {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = "Locked",
                    tint = AmberTertiary,
                    modifier = Modifier.size(12.dp)
                )
            } else {
                Text(
                    text = "${String.format("%.1f", (endSec - startSec).coerceAtLeast(0.1f))}s",
                    fontSize = 9.sp,
                    color = if (isVisible) labelColor.copy(alpha = 0.88f) else TextMuted
                )
            }
        }

        if (hasInTransition) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(CyanSecondary)
            )
        }
        if (hasOutTransition) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(CyanSecondary)
            )
        }

        // Tappable keyframe diamonds
        keyframeTimes.forEach { kt ->
            val rel = ((kt - startSec) / (endSec - startSec).coerceAtLeast(0.1f)).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .offset(x = ((barWidth - 14.dp) * rel).coerceAtLeast(2.dp))
                    .align(Alignment.BottomStart)
                    .size(12.dp)
                    .clickable { onKeyframeTap(kt) },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .rotate(45f)
                        .background(CyanSecondary, shape = RoundedCornerShape(1.5.dp))
                        .border(0.75.dp, Color(0xFF0A1118), RoundedCornerShape(1.5.dp))
                )
            }
        }

        // Left & right trim handles active only when selected & unlocked so scrolling is never blocked
        if (isSelected && !isLocked) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(12.dp)
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = 0.95f))
                    .pointerInput(clipId, "left") {
                        var originStart = 0f
                        var cumDx = 0f
                        detectHorizontalDragGestures(
                            onDragStart = {
                                curOnSelect()
                                curOnDragStart(clipId)
                                originStart = curStart
                                cumDx = 0f
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                cumDx += dragAmount
                                val deltaSec = (cumDx / curTrackWidthPx) * curDur
                                curOnResizeLeft(clipId, (originStart + deltaSec).coerceAtLeast(0f), curTrackWidthPx)
                            },
                            onDragEnd = { curOnDragEnd() },
                            onDragCancel = { curOnDragEnd() }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(12.dp)
                        .background(Color(0xFF141622))
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(12.dp)
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = 0.95f))
                    .pointerInput(clipId, "right") {
                        var originEnd = 0f
                        var cumDx = 0f
                        detectHorizontalDragGestures(
                            onDragStart = {
                                curOnSelect()
                                curOnDragStart(clipId)
                                originEnd = curEnd
                                cumDx = 0f
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                cumDx += dragAmount
                                val deltaSec = (cumDx / curTrackWidthPx) * curDur
                                curOnResizeRight(
                                    clipId,
                                    (originEnd + deltaSec).coerceAtLeast(curStart + 0.4f),
                                    curTrackWidthPx
                                )
                            },
                            onDragEnd = { curOnDragEnd() },
                            onDragCancel = { curOnDragEnd() }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(12.dp)
                        .background(Color(0xFF141622))
                )
            }
        }
    }
}

@Composable
internal fun TimelineTransitionBadge(
    hasTransition: Boolean,
    xOffsetDp: Dp,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .offset(x = (xOffsetDp - 12.dp).coerceAtLeast(0.dp))
            .fillMaxHeight()
            .width(24.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = if (hasTransition) CyanSecondary else Color(0xFF1A1F31),
            shape = RoundedCornerShape(5.dp),
            border = androidx.compose.foundation.BorderStroke(
                width = 1.dp,
                color = if (hasTransition) Color.White else CyanSecondary.copy(alpha = 0.75f)
            ),
            shadowElevation = 3.dp,
            modifier = Modifier.size(18.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    imageVector = Icons.Default.Bolt,
                    contentDescription = "Middle Transition",
                    tint = if (hasTransition) Color(0xFF0E121B) else Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
internal fun BackgroundTrackTimelineRow(
    scenes: List<SceneKeyframe>,
    projectDuration: Float,
    zoomedTrackWidth: Dp,
    scrollState: ScrollState,
    selectedLayerId: String?,
    onSelectClip: (String) -> Unit,
    onDeselect: () -> Unit,
    onDoubleTapClip: (String) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onDragStart: (String) -> Unit,
    onDragEnd: () -> Unit,
    onMoveClip: (String, Float, Float) -> Unit,
    onResizeLeft: (String, Float, Float) -> Unit,
    onResizeRight: (String, Float, Float) -> Unit,
    onAddBackground: () -> Unit,
    onSelectTransitionJunction: (String, String) -> Unit = { _, _ -> }
) {
    val sortedScenes = remember(scenes) { scenes.sortedBy { it.timestampSec } }
    val activeRef = sortedScenes.firstOrNull { it.id == selectedLayerId } ?: sortedScenes.firstOrNull()
    val dur = projectDuration.coerceAtLeast(1f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackHeaderPill(
            isVisible = activeRef?.isVisible ?: true,
            isLocked = activeRef?.isLocked ?: false,
            badgeColor = EmeraldSuccess,
            icon = Icons.Default.Image,
            onToggleVisibility = { activeRef?.let { onToggleVisibility(it.id) } },
            onToggleLock = { activeRef?.let { onToggleLock(it.id) } },
            onBadgeClick = { activeRef?.let { onSelectClip(it.id) } ?: onAddBackground() },
            onAddClick = onAddBackground,
            testTagPrefix = "bg_track"
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(scrollState)
        ) {
            Box(
                modifier = Modifier
                    .width(zoomedTrackWidth)
                    .fillMaxHeight()
                    .pointerInput(Unit) { detectTapGestures { onDeselect() } }
            ) {
                sortedScenes.forEach { sc ->
                    val vec = remember(sc.vectorSceneId) {
                        BuiltInCatalog.vectorScenes.firstOrNull { it.id == sc.vectorSceneId }
                    }
                    val topColor = when (sc.backgroundMode) {
                        BackgroundMode.CHROMA_GREEN -> Color(0xFF00C853)
                        BackgroundMode.SOLID_PRESET -> Color(sc.solidColorHex.toInt())
                        BackgroundMode.IMAGE_FILE -> Color(0xFF3E63B8)
                        BackgroundMode.VECTOR_SCENE -> Color(vec?.skyTopHex?.toInt() ?: 0xFF28559A.toInt())
                    }
                    val botColor = when (sc.backgroundMode) {
                        BackgroundMode.CHROMA_GREEN -> Color(0xFF009624)
                        BackgroundMode.SOLID_PRESET -> Color(sc.solidColorHex.toInt()).copy(alpha = 0.78f)
                        BackgroundMode.IMAGE_FILE -> Color(0xFF5D46A6)
                        BackgroundMode.VECTOR_SCENE -> Color(vec?.groundTopHex?.toInt() ?: 0xFF2C7744.toInt())
                    }
                    DraggableClipSpan(
                        clipId = sc.id,
                        startSec = sc.timestampSec,
                        endSec = sc.timestampSec + sc.durationSec,
                        projectDuration = projectDuration,
                        maxTrackWidth = zoomedTrackWidth,
                        isSelected = selectedLayerId == sc.id,
                        isVisible = sc.isVisible,
                        isLocked = sc.isLocked,
                        brush = Brush.horizontalGradient(
                            if (sc.isVisible) listOf(topColor, botColor)
                            else listOf(Color(0xFF2E3345), Color(0xFF262A3A))
                        ),
                        borderColor = EmeraldSuccess.copy(alpha = 0.7f),
                        label = sc.label,
                        labelColor = Color.White,
                        hasInTransition = sc.transition != SceneTransitionType.NONE,
                        onSelect = { onSelectClip(sc.id) },
                        onDoubleTap = { onDoubleTapClip(sc.id) },
                        onLongPress = { onToggleLock(sc.id) },
                        onDragStart = onDragStart,
                        onDragEnd = onDragEnd,
                        onMoveClip = onMoveClip,
                        onResizeLeft = onResizeLeft,
                        onResizeRight = onResizeRight
                    )
                }
                for (i in 0 until sortedScenes.lastIndex) {
                    val left = sortedScenes[i]
                    val right = sortedScenes[i + 1]
                    val leftEnd = left.timestampSec + left.durationSec
                    if (abs(right.timestampSec - leftEnd) <= 0.45f) {
                        val seamX = zoomedTrackWidth * (right.timestampSec / dur).coerceIn(0f, 1f)
                        TimelineTransitionBadge(
                            hasTransition = right.transition != SceneTransitionType.NONE,
                            xOffsetDp = seamX,
                            onClick = { onSelectTransitionJunction(left.id, right.id) },
                            testTag = "bg_junction_${left.id}_${right.id}"
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PackedVideoTrackTimelineRow(
    videos: List<VideoLayer>,
    projectDuration: Float,
    zoomedTrackWidth: Dp,
    scrollState: ScrollState,
    selectedLayerId: String?,
    onSelectClip: (String) -> Unit,
    onDeselect: () -> Unit,
    onDoubleTapClip: (String) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onDragStart: (String) -> Unit,
    onDragEnd: () -> Unit,
    onMoveClip: (String, Float, Float) -> Unit,
    onResizeLeft: (String, Float, Float) -> Unit,
    onResizeRight: (String, Float, Float) -> Unit,
    onAddVideo: () -> Unit,
    onKeyframeTap: (Float) -> Unit = {},
    onSelectTransitionJunction: (String, String) -> Unit = { _, _ -> }
) {
    val sorted = remember(videos) { videos.sortedBy { it.startTimeSec } }
    val activeRef = sorted.firstOrNull { it.id == selectedLayerId } ?: sorted.firstOrNull() ?: return
    val dur = projectDuration.coerceAtLeast(1f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackHeaderPill(
            isVisible = activeRef.isVisible,
            isLocked = activeRef.isLocked,
            badgeColor = CyanSecondary,
            icon = Icons.Default.Movie,
            onToggleVisibility = { onToggleVisibility(activeRef.id) },
            onToggleLock = { onToggleLock(activeRef.id) },
            onBadgeClick = { onSelectClip(activeRef.id) },
            onAddClick = onAddVideo,
            testTagPrefix = "video_${activeRef.id}"
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(scrollState)
        ) {
            Box(
                modifier = Modifier
                    .width(zoomedTrackWidth)
                    .fillMaxHeight()
                    .pointerInput(Unit) { detectTapGestures { onDeselect() } }
            ) {
                sorted.forEach { video ->
                    val speedSuffix = if (abs(video.speed - 1f) > 0.05f) " ${String.format("%.1fx", video.speed)}" else ""
                    DraggableClipSpan(
                        clipId = video.id,
                        startSec = video.startTimeSec,
                        endSec = video.endTimeSec,
                        projectDuration = projectDuration,
                        maxTrackWidth = zoomedTrackWidth,
                        isSelected = selectedLayerId == video.id,
                        isVisible = video.isVisible,
                        isLocked = video.isLocked,
                        brush = Brush.horizontalGradient(
                            if (video.isVisible) listOf(Color(0xFF4F46E5), Color(0xFF06B6D4))
                            else listOf(Color(0xFF33394D), Color(0xFF282D3D))
                        ),
                        borderColor = CyanSecondary.copy(alpha = 0.8f),
                        label = (if (video.isMuted) "🔇 " else "🎬 ") + video.name + speedSuffix,
                        labelColor = Color.White,
                        keyframeTimes = video.activityKeyframes.map { it.timeSec },
                        hasInTransition = video.inTransition != SceneTransitionType.NONE,
                        hasOutTransition = video.outTransition != SceneTransitionType.NONE,
                        onKeyframeTap = onKeyframeTap,
                        onSelect = { onSelectClip(video.id) },
                        onDoubleTap = { onDoubleTapClip(video.id) },
                        onLongPress = { onToggleLock(video.id) },
                        onDragStart = onDragStart,
                        onDragEnd = onDragEnd,
                        onMoveClip = onMoveClip,
                        onResizeLeft = onResizeLeft,
                        onResizeRight = onResizeRight
                    )
                }
                for (i in 0 until sorted.lastIndex) {
                    val left = sorted[i]
                    val right = sorted[i + 1]
                    if (abs(right.startTimeSec - left.endTimeSec) <= 0.45f) {
                        val seamX = zoomedTrackWidth * (right.startTimeSec / dur).coerceIn(0f, 1f)
                        TimelineTransitionBadge(
                            hasTransition = left.outTransition != SceneTransitionType.NONE || right.inTransition != SceneTransitionType.NONE,
                            xOffsetDp = seamX,
                            onClick = { onSelectTransitionJunction(left.id, right.id) },
                            testTag = "vid_junction_${left.id}_${right.id}"
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun VideoTrackTimelineRow(
    video: VideoLayer,
    projectDuration: Float,
    zoomedTrackWidth: Dp,
    scrollState: ScrollState,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onDeselect: () -> Unit,
    onDoubleTap: () -> Unit,
    onToggleVisibility: () -> Unit,
    onToggleLock: () -> Unit,
    onDragStart: (String) -> Unit,
    onDragEnd: () -> Unit,
    onMoveClip: (String, Float, Float) -> Unit,
    onResizeLeft: (String, Float, Float) -> Unit,
    onResizeRight: (String, Float, Float) -> Unit,
    onAddVideo: () -> Unit
) {
    PackedVideoTrackTimelineRow(
        videos = listOf(video),
        projectDuration = projectDuration,
        zoomedTrackWidth = zoomedTrackWidth,
        scrollState = scrollState,
        selectedLayerId = if (isSelected) video.id else null,
        onSelectClip = { onSelect() },
        onDeselect = onDeselect,
        onDoubleTapClip = { onDoubleTap() },
        onToggleVisibility = { onToggleVisibility() },
        onToggleLock = { onToggleLock() },
        onDragStart = onDragStart,
        onDragEnd = onDragEnd,
        onMoveClip = onMoveClip,
        onResizeLeft = onResizeLeft,
        onResizeRight = onResizeRight,
        onAddVideo = onAddVideo
    )
}

@Composable
internal fun AudioTrackTimelineRow(
    track: AudioTrackItem,
    projectDuration: Float,
    zoomedTrackWidth: Dp,
    scrollState: ScrollState,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onDeselect: () -> Unit,
    onDoubleTap: () -> Unit,
    onToggleVisibility: () -> Unit,
    onToggleLock: () -> Unit,
    onDragStart: (String) -> Unit,
    onDragEnd: () -> Unit,
    onMoveClip: (String, Float, Float) -> Unit,
    onResizeLeft: (String, Float, Float) -> Unit,
    onResizeRight: (String, Float, Float) -> Unit,
    onAddAudio: () -> Unit
) {
    val accent = if (track.isBgm) AmberTertiary else Color(0xFFFF3E7F)
    val endColor = if (track.isBgm) Color(0xFFCC7A18) else Color(0xFFCC2862)
    val label = buildString {
        if (track.isMuted) append("🔇 ")
        else append(if (track.isBgm) "♪ " else "🎙 ")
        append(track.title)
        if (!track.isBgm && track.voicePreset != VoiceChangerPreset.NORMAL) {
            append(" [${track.voicePreset.label}]")
        }
        if (track.syncedCharacterId != null) {
            append(" • LipSync")
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackHeaderPill(
            isVisible = track.isVisible && !track.isMuted,
            isLocked = track.isLocked,
            badgeColor = accent,
            icon = when {
                track.isMuted -> Icons.Default.VolumeOff
                track.isBgm -> Icons.Default.MusicNote
                else -> Icons.Default.Mic
            },
            onToggleVisibility = onToggleVisibility,
            onToggleLock = onToggleLock,
            onBadgeClick = onSelect,
            onAddClick = onAddAudio,
            testTagPrefix = "audio_${track.id}"
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(scrollState)
        ) {
            Box(
                modifier = Modifier
                    .width(zoomedTrackWidth)
                    .fillMaxHeight()
                    .pointerInput(Unit) { detectTapGestures { onDeselect() } }
            ) {
                DraggableClipSpan(
                    clipId = track.id,
                    startSec = track.startTimeSec,
                    endSec = track.startTimeSec + track.durationSec,
                    projectDuration = projectDuration,
                    maxTrackWidth = zoomedTrackWidth,
                    isSelected = isSelected,
                    isVisible = track.isVisible && !track.isMuted,
                    isLocked = track.isLocked,
                    brush = Brush.horizontalGradient(
                        if (track.isVisible && !track.isMuted) listOf(accent, endColor)
                        else listOf(Color(0xFF33394D), Color(0xFF282D3D))
                    ),
                    borderColor = accent.copy(alpha = 0.7f),
                    label = label,
                    labelColor = Color.White,
                    waveformPeaks = track.waveformPeaks.ifEmpty {
                        List(28) { idx -> 0.25f + 0.65f * kotlin.math.abs(kotlin.math.sin(idx * 0.7f)) }
                    },
                    onSelect = onSelect,
                    onDoubleTap = onDoubleTap,
                    onLongPress = onToggleLock,
                    onDragStart = onDragStart,
                    onDragEnd = onDragEnd,
                    onMoveClip = onMoveClip,
                    onResizeLeft = onResizeLeft,
                    onResizeRight = onResizeRight
                )
            }
        }
    }
}

@Composable
internal fun PackedTextTrackTimelineRow(
    items: List<TextOverlayItem>,
    projectDuration: Float,
    zoomedTrackWidth: Dp,
    scrollState: ScrollState,
    selectedLayerId: String?,
    onSelectClip: (String) -> Unit,
    onDeselect: () -> Unit,
    onDoubleTapClip: (String) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onDragStart: (String) -> Unit,
    onDragEnd: () -> Unit,
    onMoveClip: (String, Float, Float) -> Unit,
    onResizeLeft: (String, Float, Float) -> Unit,
    onResizeRight: (String, Float, Float) -> Unit,
    onAddText: () -> Unit,
    onSelectTransitionJunction: (String, String) -> Unit = { _, _ -> }
) {
    val sorted = remember(items) { items.sortedBy { it.startTimeSec } }
    val activeRef = sorted.firstOrNull { it.id == selectedLayerId } ?: sorted.firstOrNull() ?: return
    val dur = projectDuration.coerceAtLeast(1f)
    val headBase = if (activeRef.isAutoCaption) Color(0xFF257AFD) else Color(0xFFECA118)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackHeaderPill(
            isVisible = activeRef.isVisible,
            isLocked = activeRef.isLocked,
            badgeColor = headBase,
            icon = Icons.Default.TextFields,
            onToggleVisibility = { onToggleVisibility(activeRef.id) },
            onToggleLock = { onToggleLock(activeRef.id) },
            onBadgeClick = { onSelectClip(activeRef.id) },
            onAddClick = onAddText,
            testTagPrefix = "text_${activeRef.id}"
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(scrollState)
        ) {
            Box(
                modifier = Modifier
                    .width(zoomedTrackWidth)
                    .fillMaxHeight()
                    .pointerInput(Unit) { detectTapGestures { onDeselect() } }
            ) {
                sorted.forEach { item ->
                    val baseColor = if (item.isAutoCaption) Color(0xFF257AFD) else Color(0xFFECA118)
                    val endColor = if (item.isAutoCaption) Color(0xFF1A58BA) else Color(0xFFB8780A)
                    DraggableClipSpan(
                        clipId = item.id,
                        startSec = item.startTimeSec,
                        endSec = item.endTimeSec,
                        projectDuration = projectDuration,
                        maxTrackWidth = zoomedTrackWidth,
                        isSelected = selectedLayerId == item.id,
                        isVisible = item.isVisible,
                        isLocked = item.isLocked,
                        brush = Brush.horizontalGradient(
                            if (item.isVisible) listOf(baseColor, endColor)
                            else listOf(Color(0xFF33394D), Color(0xFF282D3D))
                        ),
                        borderColor = baseColor.copy(alpha = 0.7f),
                        label = (if (item.isAutoCaption) "CC " else "T ") + item.text,
                        labelColor = if (item.isAutoCaption) Color.White else Color(0xFF0E121B),
                        hasInTransition = item.inTransition != SceneTransitionType.NONE,
                        hasOutTransition = item.outTransition != SceneTransitionType.NONE,
                        onSelect = { onSelectClip(item.id) },
                        onDoubleTap = { onDoubleTapClip(item.id) },
                        onLongPress = { onToggleLock(item.id) },
                        onDragStart = onDragStart,
                        onDragEnd = onDragEnd,
                        onMoveClip = onMoveClip,
                        onResizeLeft = onResizeLeft,
                        onResizeRight = onResizeRight
                    )
                }
                for (i in 0 until sorted.lastIndex) {
                    val left = sorted[i]
                    val right = sorted[i + 1]
                    if (abs(right.startTimeSec - left.endTimeSec) <= 0.45f) {
                        val seamX = zoomedTrackWidth * (right.startTimeSec / dur).coerceIn(0f, 1f)
                        TimelineTransitionBadge(
                            hasTransition = left.outTransition != SceneTransitionType.NONE || right.inTransition != SceneTransitionType.NONE,
                            xOffsetDp = seamX,
                            onClick = { onSelectTransitionJunction(left.id, right.id) },
                            testTag = "txt_junction_${left.id}_${right.id}"
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TextTrackTimelineRow(
    item: TextOverlayItem,
    projectDuration: Float,
    zoomedTrackWidth: Dp,
    scrollState: ScrollState,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onDeselect: () -> Unit,
    onDoubleTap: () -> Unit,
    onToggleVisibility: () -> Unit,
    onToggleLock: () -> Unit,
    onDragStart: (String) -> Unit,
    onDragEnd: () -> Unit,
    onMoveClip: (String, Float, Float) -> Unit,
    onResizeLeft: (String, Float, Float) -> Unit,
    onResizeRight: (String, Float, Float) -> Unit,
    onAddText: () -> Unit
) {
    PackedTextTrackTimelineRow(
        items = listOf(item),
        projectDuration = projectDuration,
        zoomedTrackWidth = zoomedTrackWidth,
        scrollState = scrollState,
        selectedLayerId = if (isSelected) item.id else null,
        onSelectClip = { onSelect() },
        onDeselect = onDeselect,
        onDoubleTapClip = { onDoubleTap() },
        onToggleVisibility = { onToggleVisibility() },
        onToggleLock = { onToggleLock() },
        onDragStart = onDragStart,
        onDragEnd = onDragEnd,
        onMoveClip = onMoveClip,
        onResizeLeft = onResizeLeft,
        onResizeRight = onResizeRight,
        onAddText = onAddText
    )
}
