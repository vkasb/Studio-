package com.example.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.Paint
import androidx.compose.ui.graphics.nativeCanvas
import com.example.engine.TimelineAndCameraMath
import com.example.model.SceneTransitionType
import com.example.model.StudioProject
import com.example.model.TimelineLayerType
import com.example.model.TimelineSnapMode
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.roundToInt

data class TimelinePackableSpan(
    val id: String,
    val groupKey: String,
    val startSec: Float,
    val endSec: Float
)

/**
 * CapCut-style greedy interval lane packer:
 * Sequential non-overlapping clips in the same group (e.g. split clips [0..5] and [5..10])
 * share a single horizontal lane, while simultaneous overlapping clips stack onto separate lanes.
 */
fun packTimelineLanes(spans: List<TimelinePackableSpan>): List<List<TimelinePackableSpan>> {
    if (spans.isEmpty()) return emptyList()
    val result = mutableListOf<List<TimelinePackableSpan>>()
    val grouped = LinkedHashMap<String, MutableList<TimelinePackableSpan>>()
    for (s in spans) {
        grouped.getOrPut(s.groupKey) { mutableListOf() }.add(s)
    }
    for (groupSpans in grouped.values) {
        val sorted = groupSpans.sortedBy { it.startSec }
        val lanes = mutableListOf<MutableList<TimelinePackableSpan>>()
        for (item in sorted) {
            val targetLane = lanes.firstOrNull { lane ->
                lane.last().endSec <= item.startSec + 0.02f
            }
            if (targetLane != null) {
                targetLane.add(item)
            } else {
                lanes.add(mutableListOf(item))
            }
        }
        result.addAll(lanes)
    }
    return result
}

private data class TimelineDisplayLayer(
    val id: String,
    val name: String,
    val layerType: TimelineLayerType,
    val startSec: Float,
    val endSec: Float,
    val isVisible: Boolean,
    val isLocked: Boolean,
    val zOrder: Int,
    val badgeColor: Color,
    val barColor: Color,
    val icon: ImageVector,
    val keyframeTimes: List<Float>,
    val hasInTransition: Boolean = false,
    val hasOutTransition: Boolean = false
)

@Composable
fun TimelineEditorPanel(
    project: StudioProject,
    playheadSec: Float,
    isPlaying: Boolean,
    isRecordingActivity: Boolean,
    snapMode: TimelineSnapMode,
    snapGuideTimeSec: Float?,
    gridSnapEnabled: Boolean,
    timelineZoom: Float,
    liveDragHud: String?,
    canUndo: Boolean,
    canRedo: Boolean,
    selectedLayerId: String?,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onJumpStart: () -> Unit,
    onTogglePlay: () -> Unit,
    onJumpEnd: () -> Unit,
    onSplitAtPlayhead: () -> Unit,
    onSnapModeChange: (TimelineSnapMode) -> Unit,
    onAutoArrangeSelectedLayer: () -> Unit,
    onToggleGridSnap: () -> Unit,
    onTimelineZoomChange: (Float) -> Unit,
    onToggleRecordActivity: () -> Unit,
    onSnapshotKeyframe: () -> Unit,
    onResetCamera: () -> Unit,
    onPlayheadScrubStart: () -> Unit,
    onSeek: (Float) -> Unit,
    onSetDuration: (Float) -> Unit,
    onSelectLayer: (String?) -> Unit,
    onDoubleTapClip: (String) -> Unit,
    onDragClipStart: (String) -> Unit,
    onDragClipEnd: () -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onMoveClip: (String, Float, Float) -> Unit,
    onResizeClipLeft: (String, Float, Float) -> Unit,
    onResizeClipRight: (String, Float, Float) -> Unit,
    onAddToLayer: (TimelineLayerType) -> Unit,
    onInsertFramesAtPlayhead: (Float) -> Unit = {},
    onDeleteFramesAtPlayhead: (Float) -> Unit = {},
    onSelectTransitionJunction: (String, String, Boolean) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    var showDurationDialog by remember { mutableStateOf(false) }
    val timelineScrollState = rememberScrollState()
    var pendingPinchScrollPx by remember { mutableStateOf<Float?>(null) }
    val haptic = LocalHapticFeedback.current
    var lastSnapEdgeHaptic by remember { mutableStateOf<Float?>(null) }

    LaunchedEffect(snapGuideTimeSec) {
        if (snapGuideTimeSec != null && snapGuideTimeSec != lastSnapEdgeHaptic) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            lastSnapEdgeHaptic = snapGuideTimeSec
        } else if (snapGuideTimeSec == null) {
            lastSnapEdgeHaptic = null
        }
    }

    val curZoom by rememberUpdatedState(timelineZoom)
    val curOnZoomChange by rememberUpdatedState(onTimelineZoomChange)

    LaunchedEffect(timelineScrollState.maxValue, pendingPinchScrollPx) {
        val target = pendingPinchScrollPx ?: return@LaunchedEffect
        timelineScrollState.scrollTo(target.roundToInt().coerceIn(0, timelineScrollState.maxValue))
        pendingPinchScrollPx = null
    }

    val displayLayers = remember(project) {
        buildList {
            project.spriteCharacters.forEach { sp ->
                add(
                    TimelineDisplayLayer(
                        id = sp.id,
                        name = sp.name,
                        layerType = TimelineLayerType.CHROMA_CHARACTER,
                        startSec = sp.startTimeSec,
                        endSec = sp.endTimeSec,
                        isVisible = sp.isVisible,
                        isLocked = sp.isLocked,
                        zOrder = sp.zOrder,
                        badgeColor = Color(0xFF00D67D),
                        barColor = Color(0xFF47C1BF),
                        icon = Icons.Default.AccessibilityNew,
                        keyframeTimes = sp.activityKeyframes.map { it.timeSec },
                        hasInTransition = sp.inTransition != SceneTransitionType.NONE,
                        hasOutTransition = sp.outTransition != SceneTransitionType.NONE
                    )
                )
            }
            project.characters.forEach { ch ->
                add(
                    TimelineDisplayLayer(
                        id = ch.id,
                        name = ch.name,
                        layerType = TimelineLayerType.CHARACTER,
                        startSec = ch.startTimeSec,
                        endSec = ch.endTimeSec,
                        isVisible = ch.isVisible,
                        isLocked = ch.isLocked,
                        zOrder = ch.zOrder,
                        badgeColor = CoralPrimary,
                        barColor = Color(0xFF56B4D3),
                        icon = Icons.Default.Person,
                        keyframeTimes = ch.activityKeyframes.map { it.timeSec },
                        hasInTransition = ch.inTransition != SceneTransitionType.NONE,
                        hasOutTransition = ch.outTransition != SceneTransitionType.NONE
                    )
                )
            }
            project.shapes.forEach { sh ->
                add(
                    TimelineDisplayLayer(
                        id = sh.id,
                        name = sh.name,
                        layerType = TimelineLayerType.SHAPE,
                        startSec = sh.startTimeSec,
                        endSec = sh.endTimeSec,
                        isVisible = sh.isVisible,
                        isLocked = sh.isLocked,
                        zOrder = sh.zOrder,
                        badgeColor = Color(sh.fillColorHex.toInt()),
                        barColor = Color(0xFF53C0C8),
                        icon = Icons.Default.Category,
                        keyframeTimes = sh.activityKeyframes.map { it.timeSec },
                        hasInTransition = sh.inTransition != SceneTransitionType.NONE,
                        hasOutTransition = sh.outTransition != SceneTransitionType.NONE
                    )
                )
            }
            project.props.forEach { pr ->
                add(
                    TimelineDisplayLayer(
                        id = pr.id,
                        name = pr.name,
                        layerType = TimelineLayerType.IMAGE_PROP,
                        startSec = pr.startTimeSec,
                        endSec = pr.endTimeSec,
                        isVisible = pr.isVisible,
                        isLocked = pr.isLocked,
                        zOrder = pr.zOrder,
                        badgeColor = AmberTertiary,
                        barColor = Color(0xFF58A6C9),
                        icon = Icons.Default.Layers,
                        keyframeTimes = pr.activityKeyframes.map { it.timeSec },
                        hasInTransition = pr.inTransition != SceneTransitionType.NONE,
                        hasOutTransition = pr.outTransition != SceneTransitionType.NONE
                    )
                )
            }
        }.sortedByDescending { it.zOrder }
    }

    val selectedName = remember(project, selectedLayerId) {
        val id = selectedLayerId ?: return@remember null
        project.spriteCharacters.firstOrNull { it.id == id }?.name
            ?: project.characters.firstOrNull { it.id == id }?.name
            ?: project.videos.firstOrNull { it.id == id }?.name
            ?: project.shapes.firstOrNull { it.id == id }?.name
            ?: project.props.firstOrNull { it.id == id }?.name
            ?: project.sceneKeyframes.firstOrNull { it.id == id }?.let { "BG: ${it.label}" }
            ?: project.textOverlays.firstOrNull { it.id == id }?.text
            ?: project.audioTracks.firstOrNull { it.id == id }?.title
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF141622))
    ) {
        // 1. Pro Video Editor Transport Bar (Undo, Redo, |<, Play, >|, Split, 3-mode Snap, Grid, Zoom, REC, +Key, Fit)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF171A28))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onUndo,
                enabled = canUndo,
                modifier = Modifier.size(34.dp).testTag("timeline_undo_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = if (canUndo) Color.White else TextMuted, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = onRedo,
                enabled = canRedo,
                modifier = Modifier.size(34.dp).testTag("timeline_redo_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = if (canRedo) Color.White else TextMuted, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = onJumpStart,
                modifier = Modifier.size(34.dp).testTag("timeline_jump_start_btn")
            ) {
                Icon(Icons.Default.SkipPrevious, contentDescription = "Jump to Start", tint = Color.White, modifier = Modifier.size(19.dp))
            }
            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier.size(38.dp).testTag("timeline_play_pause_btn")
            ) {
                Icon(
                    if (isPlaying && !isRecordingActivity) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            IconButton(
                onClick = onJumpEnd,
                modifier = Modifier.size(34.dp).testTag("timeline_jump_end_btn")
            ) {
                Icon(Icons.Default.SkipNext, contentDescription = "Jump to End", tint = Color.White, modifier = Modifier.size(19.dp))
            }
            IconButton(
                onClick = onSplitAtPlayhead,
                modifier = Modifier.size(34.dp).testTag("timeline_split_btn")
            ) {
                Icon(Icons.Default.ContentCut, contentDescription = "Split Clip at Playhead", tint = CyanSecondary, modifier = Modifier.size(17.dp))
            }
            Surface(
                color = Color(0xFF23273B),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, StudioBorder),
                modifier = Modifier
                    .clickable { onInsertFramesAtPlayhead(1.0f) }
                    .testTag("timeline_insert_frames_btn")
            ) {
                Text(
                    text = "+1s",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldSuccess,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
            Surface(
                color = Color(0xFF23273B),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, StudioBorder),
                modifier = Modifier
                    .clickable { onDeleteFramesAtPlayhead(1.0f) }
                    .testTag("timeline_delete_frames_btn")
            ) {
                Text(
                    text = "-1s",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoralPrimary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }

            // 3-Mode Snap Segmented Pill: FREE | SNAP | AUTO ARRANGE
            Surface(
                color = Color(0xFF1F2436),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, StudioBorder)
            ) {
                Row(
                    modifier = Modifier.padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TimelineSnapMode.entries.forEach { mode ->
                        val active = snapMode == mode
                        val accent = when (mode) {
                            TimelineSnapMode.FREE -> AmberTertiary
                            TimelineSnapMode.SNAP -> EmeraldSuccess
                            TimelineSnapMode.AUTO_ARRANGE -> CyanSecondary
                        }
                        Surface(
                            color = if (active) accent.copy(alpha = 0.24f) else Color.Transparent,
                            shape = RoundedCornerShape(6.dp),
                            border = if (active) BorderStroke(1.dp, accent) else null,
                            modifier = Modifier
                                .clickable {
                                    if (mode == TimelineSnapMode.AUTO_ARRANGE && snapMode == TimelineSnapMode.AUTO_ARRANGE) {
                                        onAutoArrangeSelectedLayer()
                                    } else {
                                        onSnapModeChange(mode)
                                    }
                                }
                                .testTag("timeline_snap_mode_${mode.name}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (mode == TimelineSnapMode.AUTO_ARRANGE) {
                                    Icon(
                                        Icons.Default.AutoFixHigh,
                                        contentDescription = null,
                                        tint = if (active) accent else TextMuted,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(Modifier.width(2.dp))
                                }
                                Text(
                                    text = mode.label,
                                    fontSize = 9.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) accent else TextMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                color = if (gridSnapEnabled) CyanSecondary.copy(alpha = 0.2f) else Color(0xFF23273B),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (gridSnapEnabled) CyanSecondary else StudioBorder),
                modifier = Modifier
                    .clickable(onClick = onToggleGridSnap)
                    .testTag("timeline_grid_snap_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.GridOn,
                        contentDescription = "Grid Snap",
                        tint = if (gridSnapEnabled) CyanSecondary else TextMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = "GRID",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (gridSnapEnabled) CyanSecondary else TextMuted
                    )
                }
            }

            // Timeline Zoom Pill (- / 1.0x / + up to 12.0x)
            Surface(
                color = Color(0xFF23273B),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, StudioBorder)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                ) {
                    Icon(
                        Icons.Default.Remove,
                        contentDescription = "Zoom Out Timeline",
                        tint = Color.White,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { onTimelineZoomChange((timelineZoom / 1.35f).coerceIn(0.5f, 12.0f)) }
                            .padding(2.dp)
                            .testTag("timeline_zoom_out_btn")
                    )
                    Text(
                        text = "${String.format("%.1fx", timelineZoom)}",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CyanSecondary,
                        modifier = Modifier
                            .clickable { onTimelineZoomChange(1.0f) }
                            .padding(horizontal = 3.dp)
                    )
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "Zoom In Timeline",
                        tint = Color.White,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { onTimelineZoomChange((timelineZoom * 1.35f).coerceIn(0.5f, 12.0f)) }
                            .padding(2.dp)
                            .testTag("timeline_zoom_in_btn")
                    )
                }
            }

            Surface(
                color = if (isRecordingActivity) CrimsonError else Color(0xFF25293D),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (isRecordingActivity) Color.White else CrimsonError.copy(alpha = 0.7f)),
                modifier = Modifier
                    .clickable(onClick = onToggleRecordActivity)
                    .testTag("timeline_rec_activity_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isRecordingActivity) Color.White else CrimsonError)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isRecordingActivity) "STOP" else "REC",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
            IconButton(
                onClick = onSnapshotKeyframe,
                modifier = Modifier.size(34.dp).testTag("timeline_keyframe_btn")
            ) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = "Record Keyframe", tint = CyanSecondary, modifier = Modifier.size(17.dp))
            }
            IconButton(
                onClick = onResetCamera,
                modifier = Modifier.size(34.dp).testTag("timeline_fit_stage_btn")
            ) {
                Icon(Icons.Default.CropFree, contentDescription = "Reset Stage View", tint = Color.White, modifier = Modifier.size(17.dp))
            }
        }

        // Compact Selected Clip Banner
        if (selectedName != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1A2136))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Selected: $selectedName",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = EmeraldSuccess,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = Color(0xFF27304A),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .clickable { onSelectLayer(null) }
                        .testTag("timeline_deselect_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Deselect Clip", tint = Color.White, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Deselect", fontSize = 10.sp, color = Color.White)
                    }
                }
            }
        }

        // 2. Synchronized Time Ruler + Multi-Track Timeline + Centroid 2-Finger Pinch Zoom + Smooth Playhead
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val dur = project.durationSec.coerceAtLeast(1f)
            val playFrac = (playheadSec / dur).coerceIn(0f, 1f)
            // Header layout: 8dp start pad + 104dp TrackHeaderPill + 8dp spacer = 120dp; plus 8dp end pad = 128dp
            val viewportWidth = (maxWidth - 128.dp).coerceAtLeast(140.dp)
            val clampedZoom = timelineZoom.coerceIn(0.5f, 12.0f)
            val zoomedTrackWidth = (viewportWidth * clampedZoom).coerceAtLeast(120.dp)
            val density = LocalDensity.current
            val viewportWidthPx = with(density) { viewportWidth.toPx().coerceAtLeast(60f) }
            val zoomedWidthPx = with(density) { zoomedTrackWidth.toPx().coerceAtLeast(60f) }
            val headerOffsetPx = with(density) { 120.dp.toPx() }

            val curDur by rememberUpdatedState(dur)
            val curZoomedWidthPx by rememberUpdatedState(zoomedWidthPx)
            val curViewportWidthPx by rememberUpdatedState(viewportWidthPx)
            val curOnSeek by rememberUpdatedState(onSeek)
            val curOnScrubStart by rememberUpdatedState(onPlayheadScrubStart)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount >= 2) {
                                    val zoomChange = event.calculateZoom()
                                    val centroid = event.calculateCentroid(useCurrent = true)
                                    if (abs(zoomChange - 1f) > 0.005f) {
                                        val oldZoom = curZoom
                                        val newZoom = (oldZoom * zoomChange).coerceIn(0.5f, 12.0f)
                                        val oldW = curViewportWidthPx * oldZoom
                                        val newW = curViewportWidthPx * newZoom
                                        val localCx = centroid.x - headerOffsetPx
                                        val targetScroll = TimelineAndCameraMath.computeCentroidScrollPx(
                                            oldScrollPx = timelineScrollState.value.toFloat(),
                                            oldTrackWidthPx = oldW,
                                            newTrackWidthPx = newW,
                                            viewportWidthPx = curViewportWidthPx,
                                            localCentroidX = localCx
                                        )
                                        curOnZoomChange(newZoom)
                                        pendingPinchScrollPx = targetScroll
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                                if (event.changes.none { it.pressed }) break
                            }
                        }
                    }
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Time Ruler Row aligned pixel-for-pixel with TrackHeaderPill (120dp offset)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .background(Color(0xFF121420))
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.width(104.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatTimecodeFrames(playheadSec, project.fps).take(5),
                                color = Color.White,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                color = Color(0xFF21263B),
                                shape = RoundedCornerShape(5.dp),
                                border = BorderStroke(1.dp, StudioBorder),
                                modifier = Modifier
                                    .clickable { showDurationDialog = true }
                                    .testTag("duration_picker_btn")
                            ) {
                                Text(
                                    text = "${project.durationSec.toInt()}s∞",
                                    fontSize = 9.sp,
                                    color = AmberTertiary,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .horizontalScroll(timelineScrollState, enabled = true)
                                .testTag("timeline_scrubber")
                        ) {
                            // Dedicated Direct-Pointer Playhead Scrubber (smooth, zero jitter)
                            Box(
                                modifier = Modifier
                                    .width(zoomedTrackWidth)
                                    .fillMaxHeight()
                                    .pointerInput(Unit) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            if (currentEvent.changes.count { it.pressed } >= 2) return@awaitEachGesture
                                            down.consume()
                                            curOnScrubStart()
                                            curOnSeek(
                                                TimelineAndCameraMath.pointerXToPlayheadSec(
                                                    down.position.x,
                                                    curZoomedWidthPx,
                                                    curDur
                                                )
                                            )
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val pressed = event.changes.filter { it.pressed }
                                                if (pressed.size >= 2) break
                                                val active = event.changes.firstOrNull { it.id == down.id }
                                                    ?: pressed.firstOrNull()
                                                if (active == null || !active.pressed) break
                                                active.consume()
                                                curOnSeek(
                                                    TimelineAndCameraMath.pointerXToPlayheadSec(
                                                        active.position.x,
                                                        curZoomedWidthPx,
                                                        curDur
                                                    )
                                                )
                                            }
                                        }
                                    }
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val pxPerSec = size.width / dur
                                    val minLabelGap = 44.dp.toPx()
                                    val majorStepSec = listOf(0.5f, 1f, 2f, 5f, 10f, 15f, 30f, 60f, 120f)
                                        .firstOrNull { it * pxPerSec >= minLabelGap } ?: 120f
                                    val minorStepSec = majorStepSec / 4f
                                    val labelPaint = Paint().apply {
                                        color = android.graphics.Color.argb(205, 195, 204, 232)
                                        textSize = 9.sp.toPx()
                                        isAntiAlias = true
                                    }

                                    var tMinor = 0f
                                    while (tMinor <= dur + 0.001f) {
                                        val x = (tMinor / dur) * size.width
                                        drawLine(
                                            color = Color(0xFF3E4561),
                                            start = Offset(x, size.height - 6.dp.toPx()),
                                            end = Offset(x, size.height),
                                            strokeWidth = 1.dp.toPx()
                                        )
                                        tMinor += minorStepSec
                                    }

                                    var tMajor = 0f
                                    var lastLabelRight = -100f
                                    while (tMajor <= dur + 0.001f) {
                                        val x = (tMajor / dur) * size.width
                                        drawLine(
                                            color = Color(0xFF6B7399),
                                            start = Offset(x, size.height - 13.dp.toPx()),
                                            end = Offset(x, size.height),
                                            strokeWidth = 1.5.dp.toPx()
                                        )
                                        val totalSec = tMajor.roundToInt()
                                        val label = when {
                                            majorStepSec < 1f && abs(tMajor - totalSec) > 0.1f -> String.format("%.1fs", tMajor)
                                            totalSec >= 60 -> String.format("%d:%02d", totalSec / 60, totalSec % 60)
                                            else -> "${totalSec}s"
                                        }
                                        val tw = labelPaint.measureText(label)
                                        val drawX = (x + 2.dp.toPx()).coerceAtMost(size.width - tw - 2f)
                                        if (drawX > lastLabelRight + 6f) {
                                            drawContext.canvas.nativeCanvas.drawText(
                                                label,
                                                drawX,
                                                12.dp.toPx(),
                                                labelPaint
                                            )
                                            lastLabelRight = drawX + tw
                                        }
                                        tMajor += majorStepSec
                                    }

                                    val playX = (size.width * playFrac).coerceIn(0f, size.width)
                                    val capHalfW = 7.dp.toPx()
                                    val capTop = 3.dp.toPx()
                                    val capMidY = 14.dp.toPx()
                                    val tipY = 21.dp.toPx()
                                    val handlePath = Path().apply {
                                        moveTo(playX - capHalfW, capTop)
                                        lineTo(playX + capHalfW, capTop)
                                        lineTo(playX + capHalfW, capMidY)
                                        lineTo(playX, tipY)
                                        lineTo(playX - capHalfW, capMidY)
                                        close()
                                    }
                                    drawPath(path = handlePath, color = Color.White)
                                    drawLine(
                                        color = Color.White,
                                        start = Offset(playX, tipY),
                                        end = Offset(playX, size.height),
                                        strokeWidth = 2.dp.toPx()
                                    )
                                }
                            }
                        }
                    }

                    // Multi-Track Area (ZERO dummy/default lanes; tap empty space deselects cleanly)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(Color(0xFF141622))
                            .pointerInput(Unit) {
                                detectTapGestures { onSelectLayer(null) }
                            }
                    ) {
                        SplitTimelineTrackArea(
                            project = project,
                            layers = displayLayers,
                            zoomedTrackWidth = zoomedTrackWidth,
                            scrollState = timelineScrollState,
                            snapGuideTimeSec = snapGuideTimeSec,
                            gridSnapEnabled = gridSnapEnabled,
                            selectedLayerId = selectedLayerId,
                            playheadSec = playheadSec,
                            onSelectLayer = onSelectLayer,
                            onSeek = onSeek,
                            onDoubleTapClip = onDoubleTapClip,
                            onDragStart = onDragClipStart,
                            onDragEnd = onDragClipEnd,
                            onToggleVisibility = onToggleVisibility,
                            onToggleLock = onToggleLock,
                            onMoveClip = onMoveClip,
                            onResizeLeft = onResizeClipLeft,
                            onResizeRight = onResizeClipRight,
                            onAddToLayer = onAddToLayer,
                            onSelectTransitionJunction = onSelectTransitionJunction,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Live Floating Time & Duration HUD while moving or resizing a clip
                if (liveDragHud != null) {
                    Surface(
                        color = Color(0xEE0F1322),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CyanSecondary),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 6.dp)
                            .testTag("timeline_live_drag_hud")
                    ) {
                        Text(
                            text = liveDragHud,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }

    if (showDurationDialog) {
        var inputText by remember(project.durationSec) { mutableStateOf(project.durationSec.toInt().toString()) }
        AlertDialog(
            onDismissRequest = { showDurationDialog = false },
            title = { Text("Video Duration (Unlimited)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Set any length (5s, 10m, 60m+). Timeline also auto-expands when adding or resizing clips.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it.filter { c -> c.isDigit() } },
                        label = { Text("Total Seconds (Unlimited)") },
                        singleLine = true
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            15 to "15s",
                            60 to "1m",
                            300 to "5m",
                            900 to "15m",
                            1800 to "30m",
                            3600 to "60m"
                        ).forEach { (sec, label) ->
                            FilterChip(
                                selected = inputText == sec.toString(),
                                onClick = { inputText = sec.toString() },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val v = (inputText.toFloatOrNull() ?: 15f).coerceAtLeast(5f)
                    onSetDuration(v)
                    showDurationDialog = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showDurationDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SplitTimelineTrackArea(
    project: StudioProject,
    layers: List<TimelineDisplayLayer>,
    zoomedTrackWidth: Dp,
    scrollState: ScrollState,
    snapGuideTimeSec: Float?,
    gridSnapEnabled: Boolean,
    selectedLayerId: String?,
    playheadSec: Float,
    onSelectLayer: (String?) -> Unit,
    onSeek: (Float) -> Unit,
    onDoubleTapClip: (String) -> Unit,
    onDragStart: (String) -> Unit,
    onDragEnd: () -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onMoveClip: (String, Float, Float) -> Unit,
    onResizeLeft: (String, Float, Float) -> Unit,
    onResizeRight: (String, Float, Float) -> Unit,
    onAddToLayer: (TimelineLayerType) -> Unit,
    onSelectTransitionJunction: (String, String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val dur = project.durationSec.coerceAtLeast(1f)
    val playFrac = (playheadSec / dur).coerceIn(0f, 1f)
    val density = LocalDensity.current

    val packedVideoLanes = remember(project.videos) {
        val byId = project.videos.associateBy { it.id }
        packTimelineLanes(
            project.videos.map { TimelinePackableSpan(it.id, "video", it.startTimeSec, it.endTimeSec) }
        ).map { lane -> lane.mapNotNull { byId[it.id] } }.filter { it.isNotEmpty() }
    }
    val packedTextLanes = remember(project.textOverlays) {
        val byId = project.textOverlays.associateBy { it.id }
        packTimelineLanes(
            project.textOverlays.map { TimelinePackableSpan(it.id, "text_${it.trackType.name}", it.startTimeSec, it.endTimeSec) }
        ).map { lane -> lane.mapNotNull { byId[it.id] } }.filter { it.isNotEmpty() }
    }
    val packedObjectLanes = remember(layers) {
        val byId = layers.associateBy { it.id }
        packTimelineLanes(
            layers.map { TimelinePackableSpan(it.id, it.layerType.name, it.startSec, it.endSec) }
        ).map { lane -> lane.mapNotNull { byId[it.id] } }.filter { it.isNotEmpty() }
    }

    val isTimelineEmpty = project.sceneKeyframes.isEmpty() &&
        project.videos.isEmpty() &&
        project.audioTracks.isEmpty() &&
        project.textOverlays.isEmpty() &&
        layers.isEmpty()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF141622))
    ) {
        // Optional subtle 0.5s vertical snap grid behind clips
        if (gridSnapEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 120.dp, end = 8.dp)
                    .clipToBounds()
            ) {
                Canvas(
                    modifier = Modifier
                        .width(zoomedTrackWidth)
                        .fillMaxHeight()
                        .offset { IntOffset(-scrollState.value, 0) }
                ) {
                    val stepSec = if (dur > 60f) 2f else 0.5f
                    var t = stepSec
                    while (t < dur) {
                        val x = size.width * (t / dur)
                        drawLine(
                            color = CyanSecondary.copy(alpha = 0.14f),
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = 1.dp.toPx()
                        )
                        t += stepSec
                    }
                }
            }
        }

        if (isTimelineEmpty) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp)
                    .testTag("timeline_empty_state"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Empty Timeline",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // 1. Background Track Clips (with CapCut middle transition junction badges)
                if (project.sceneKeyframes.isNotEmpty()) {
                    item(key = "bg_track_row") {
                        BackgroundTrackTimelineRow(
                            scenes = project.sceneKeyframes,
                            projectDuration = dur,
                            zoomedTrackWidth = zoomedTrackWidth,
                            scrollState = scrollState,
                            selectedLayerId = selectedLayerId,
                            onSelectClip = { onSelectLayer(it) },
                            onDeselect = { onSelectLayer(null) },
                            onDoubleTapClip = onDoubleTapClip,
                            onToggleVisibility = onToggleVisibility,
                            onToggleLock = onToggleLock,
                            onDragStart = onDragStart,
                            onDragEnd = onDragEnd,
                            onMoveClip = onMoveClip,
                            onResizeLeft = onResizeLeft,
                            onResizeRight = onResizeRight,
                            onAddBackground = { onAddToLayer(TimelineLayerType.BACKGROUND) },
                            onSelectTransitionJunction = { l, r -> onSelectTransitionJunction(l, r, true) }
                        )
                    }
                }

                // 2. Imported Video Clips (packed sequentially onto same lane when split/sequential)
                if (packedVideoLanes.isNotEmpty()) {
                    items(packedVideoLanes, key = { "vid_lane_${it.first().id}" }) { lane ->
                        PackedVideoTrackTimelineRow(
                            videos = lane,
                            projectDuration = dur,
                            zoomedTrackWidth = zoomedTrackWidth,
                            scrollState = scrollState,
                            selectedLayerId = selectedLayerId,
                            onSelectClip = { onSelectLayer(it) },
                            onDeselect = { onSelectLayer(null) },
                            onDoubleTapClip = onDoubleTapClip,
                            onToggleVisibility = onToggleVisibility,
                            onToggleLock = onToggleLock,
                            onDragStart = onDragStart,
                            onDragEnd = onDragEnd,
                            onMoveClip = onMoveClip,
                            onResizeLeft = onResizeLeft,
                            onResizeRight = onResizeRight,
                            onAddVideo = { onAddToLayer(TimelineLayerType.VIDEO) },
                            onKeyframeTap = onSeek,
                            onSelectTransitionJunction = { l, r -> onSelectTransitionJunction(l, r, false) }
                        )
                    }
                }

                // 3. Audio / Voice / BGM Tracks
                if (project.audioTracks.isNotEmpty()) {
                    items(project.audioTracks, key = { "aud_${it.id}" }) { aud ->
                        AudioTrackTimelineRow(
                            track = aud,
                            projectDuration = dur,
                            zoomedTrackWidth = zoomedTrackWidth,
                            scrollState = scrollState,
                            isSelected = selectedLayerId == aud.id,
                            onSelect = { onSelectLayer(aud.id) },
                            onDeselect = { onSelectLayer(null) },
                            onDoubleTap = { onDoubleTapClip(aud.id) },
                            onToggleVisibility = { onToggleVisibility(aud.id) },
                            onToggleLock = { onToggleLock(aud.id) },
                            onDragStart = onDragStart,
                            onDragEnd = onDragEnd,
                            onMoveClip = onMoveClip,
                            onResizeLeft = onResizeLeft,
                            onResizeRight = onResizeRight,
                            onAddAudio = { onAddToLayer(TimelineLayerType.AUDIO) }
                        )
                    }
                }

                // 4. Text & Auto-Caption Tracks (sequential clips packed cleanly)
                if (packedTextLanes.isNotEmpty()) {
                    items(packedTextLanes, key = { "txt_lane_${it.first().id}" }) { lane ->
                        PackedTextTrackTimelineRow(
                            items = lane,
                            projectDuration = dur,
                            zoomedTrackWidth = zoomedTrackWidth,
                            scrollState = scrollState,
                            selectedLayerId = selectedLayerId,
                            onSelectClip = { onSelectLayer(it) },
                            onDeselect = { onSelectLayer(null) },
                            onDoubleTapClip = onDoubleTapClip,
                            onToggleVisibility = onToggleVisibility,
                            onToggleLock = onToggleLock,
                            onDragStart = onDragStart,
                            onDragEnd = onDragEnd,
                            onMoveClip = onMoveClip,
                            onResizeLeft = onResizeLeft,
                            onResizeRight = onResizeRight,
                            onAddText = { onAddToLayer(TimelineLayerType.TEXT) },
                            onSelectTransitionJunction = { l, r -> onSelectTransitionJunction(l, r, false) }
                        )
                    }
                }

                // 5. Characters, Chroma PNG Sheets, Shapes & Image Props (sequential packed lanes + transition badges)
                items(packedObjectLanes, key = { "obj_lane_${it.first().id}" }) { lane ->
                    val activeRef = lane.firstOrNull { it.id == selectedLayerId } ?: lane.first()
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
                            badgeColor = activeRef.badgeColor,
                            icon = activeRef.icon,
                            onToggleVisibility = { onToggleVisibility(activeRef.id) },
                            onToggleLock = { onToggleLock(activeRef.id) },
                            onBadgeClick = { onSelectLayer(activeRef.id) },
                            onAddClick = { onAddToLayer(activeRef.layerType) },
                            testTagPrefix = "layer_${activeRef.id}"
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
                                    .pointerInput(Unit) { detectTapGestures { onSelectLayer(null) } }
                            ) {
                                lane.forEach { layer ->
                                    DraggableClipSpan(
                                        clipId = layer.id,
                                        startSec = layer.startSec,
                                        endSec = layer.endSec,
                                        projectDuration = dur,
                                        maxTrackWidth = zoomedTrackWidth,
                                        isSelected = selectedLayerId == layer.id,
                                        isVisible = layer.isVisible,
                                        isLocked = layer.isLocked,
                                        brush = Brush.horizontalGradient(
                                            listOf(
                                                if (layer.isVisible) layer.barColor else Color(0xFF33394D),
                                                if (layer.isVisible) layer.barColor.copy(alpha = 0.72f) else Color(0xFF282D3D)
                                            )
                                        ),
                                        borderColor = layer.barColor.copy(alpha = 0.8f),
                                        label = layer.name,
                                        labelColor = Color(0xFF0A1118),
                                        keyframeTimes = layer.keyframeTimes,
                                        hasInTransition = layer.hasInTransition,
                                        hasOutTransition = layer.hasOutTransition,
                                        onKeyframeTap = onSeek,
                                        onSelect = { onSelectLayer(layer.id) },
                                        onDoubleTap = { onDoubleTapClip(layer.id) },
                                        onLongPress = { onToggleLock(layer.id) },
                                        onDragStart = onDragStart,
                                        onDragEnd = onDragEnd,
                                        onMoveClip = onMoveClip,
                                        onResizeLeft = onResizeLeft,
                                        onResizeRight = onResizeRight
                                    )
                                }
                                for (i in 0 until lane.lastIndex) {
                                    val left = lane[i]
                                    val right = lane[i + 1]
                                    if (abs(right.startSec - left.endSec) <= 0.45f) {
                                        val seamX = zoomedTrackWidth * (right.startSec / dur).coerceIn(0f, 1f)
                                        TimelineTransitionBadge(
                                            hasTransition = left.hasOutTransition || right.hasInTransition,
                                            xOffsetDp = seamX,
                                            onClick = { onSelectTransitionJunction(left.id, right.id, false) },
                                            testTag = "obj_junction_${left.id}_${right.id}"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Magnetic Snap Vertical Alignment Guide Line
        if (snapGuideTimeSec != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 120.dp, end = 8.dp)
                    .clipToBounds()
            ) {
                val zoomedPx = with(density) { zoomedTrackWidth.toPx() }
                val guideFrac = (snapGuideTimeSec / dur).coerceIn(0f, 1f)
                val guideX = (zoomedPx * guideFrac - scrollState.value).roundToInt()
                Box(
                    modifier = Modifier
                        .offset { IntOffset(guideX, 0) }
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(CyanSecondary)
                        .testTag("timeline_snap_guide_line")
                )
            }
        }

        // Continuous Vertical White Playhead Line synchronized with zoom & horizontalScrollState
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 120.dp, end = 8.dp)
                .clipToBounds()
        ) {
            val zoomedPx = with(density) { zoomedTrackWidth.toPx() }
            val playheadX = (zoomedPx * playFrac - scrollState.value).roundToInt()
            Box(
                modifier = Modifier
                    .offset { IntOffset(playheadX, 0) }
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = 0.92f))
            )
        }
    }
}
