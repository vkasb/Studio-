package com.example.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.TextFields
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.StudioProject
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

private data class TimelineDisplayLayer(
    val id: String,
    val name: String,
    val startSec: Float,
    val endSec: Float,
    val isVisible: Boolean,
    val isLocked: Boolean,
    val zOrder: Int,
    val badgeColor: Color,
    val barColor: Color,
    val icon: ImageVector,
    val keyframeTimes: List<Float>
)

@Composable
fun TimelineEditorPanel(
    project: StudioProject,
    playheadSec: Float,
    isPlaying: Boolean,
    isRecordingActivity: Boolean,
    magnetSnapEnabled: Boolean,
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
    onToggleMagnetSnap: () -> Unit,
    onToggleGridSnap: () -> Unit,
    onTimelineZoomChange: (Float) -> Unit,
    onToggleRecordActivity: () -> Unit,
    onSnapshotKeyframe: () -> Unit,
    onResetCamera: () -> Unit,
    onSeek: (Float) -> Unit,
    onSetDuration: (Float) -> Unit,
    onSelectLayer: (String?) -> Unit,
    onDoubleTapClip: (String) -> Unit,
    onDragClipStart: () -> Unit,
    onDragClipEnd: () -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onMoveClip: (String, Float) -> Unit,
    onResizeClipLeft: (String, Float) -> Unit,
    onResizeClipRight: (String, Float) -> Unit,
    onOpenScenePicker: () -> Unit,
    onOpenTextEditor: () -> Unit,
    onOpenAudioStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDurationDialog by remember { mutableStateOf(false) }
    val timelineScrollState = rememberScrollState()
    val curZoom by rememberUpdatedState(timelineZoom)
    val curOnZoomChange by rememberUpdatedState(onTimelineZoomChange)

    val displayLayers = remember(project) {
        buildList {
            project.spriteCharacters.forEach { sp ->
                add(
                    TimelineDisplayLayer(
                        id = sp.id,
                        name = sp.name,
                        startSec = sp.startTimeSec,
                        endSec = sp.endTimeSec,
                        isVisible = sp.isVisible,
                        isLocked = sp.isLocked,
                        zOrder = sp.zOrder,
                        badgeColor = Color(0xFF00D67D),
                        barColor = Color(0xFF47C1BF),
                        icon = Icons.Default.AccessibilityNew,
                        keyframeTimes = sp.activityKeyframes.map { it.timeSec }
                    )
                )
            }
            project.characters.forEach { ch ->
                add(
                    TimelineDisplayLayer(
                        id = ch.id,
                        name = ch.name,
                        startSec = ch.startTimeSec,
                        endSec = ch.endTimeSec,
                        isVisible = ch.isVisible,
                        isLocked = ch.isLocked,
                        zOrder = ch.zOrder,
                        badgeColor = CoralPrimary,
                        barColor = Color(0xFF56B4D3),
                        icon = Icons.Default.Person,
                        keyframeTimes = ch.activityKeyframes.map { it.timeSec }
                    )
                )
            }
            project.shapes.forEach { sh ->
                add(
                    TimelineDisplayLayer(
                        id = sh.id,
                        name = sh.name,
                        startSec = sh.startTimeSec,
                        endSec = sh.endTimeSec,
                        isVisible = sh.isVisible,
                        isLocked = sh.isLocked,
                        zOrder = sh.zOrder,
                        badgeColor = Color(sh.fillColorHex.toInt()),
                        barColor = Color(0xFF53C0C8),
                        icon = Icons.Default.Category,
                        keyframeTimes = sh.activityKeyframes.map { it.timeSec }
                    )
                )
            }
            project.props.forEach { pr ->
                add(
                    TimelineDisplayLayer(
                        id = pr.id,
                        name = pr.name,
                        startSec = pr.startTimeSec,
                        endSec = pr.endTimeSec,
                        isVisible = pr.isVisible,
                        isLocked = pr.isLocked,
                        zOrder = pr.zOrder,
                        badgeColor = AmberTertiary,
                        barColor = Color(0xFF58A6C9),
                        icon = Icons.Default.Layers,
                        keyframeTimes = pr.activityKeyframes.map { it.timeSec }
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
            .pointerInput(Unit) {
                awaitEachGesture {
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2) {
                            val zoomChange = event.calculateZoom()
                            if (abs(zoomChange - 1f) > 0.01f) {
                                curOnZoomChange((curZoom * zoomChange).coerceIn(0.5f, 6.0f))
                                event.changes.forEach { it.consume() }
                            }
                        }
                        if (event.changes.none { it.pressed }) break
                    }
                }
            }
    ) {
        // 1. Pro Video Editor Transport Bar (Undo, Redo, |<, Play, >|, Split, SNAP, GRID, Zoom, REC, +Key, Fit)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF171A28))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onUndo,
                enabled = canUndo,
                modifier = Modifier.size(36.dp).testTag("timeline_undo_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = if (canUndo) Color.White else TextMuted, modifier = Modifier.size(19.dp))
            }
            IconButton(
                onClick = onRedo,
                enabled = canRedo,
                modifier = Modifier.size(36.dp).testTag("timeline_redo_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = if (canRedo) Color.White else TextMuted, modifier = Modifier.size(19.dp))
            }
            IconButton(
                onClick = onJumpStart,
                modifier = Modifier.size(36.dp).testTag("timeline_jump_start_btn")
            ) {
                Icon(Icons.Default.SkipPrevious, contentDescription = "Jump to Start", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier.size(40.dp).testTag("timeline_play_pause_btn")
            ) {
                Icon(
                    if (isPlaying && !isRecordingActivity) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            IconButton(
                onClick = onJumpEnd,
                modifier = Modifier.size(36.dp).testTag("timeline_jump_end_btn")
            ) {
                Icon(Icons.Default.SkipNext, contentDescription = "Jump to End", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            IconButton(
                onClick = onSplitAtPlayhead,
                modifier = Modifier.size(36.dp).testTag("timeline_split_btn")
            ) {
                Icon(Icons.Default.ContentCut, contentDescription = "Split Clip at Playhead", tint = CyanSecondary, modifier = Modifier.size(18.dp))
            }
            Surface(
                color = if (magnetSnapEnabled) EmeraldSuccess.copy(alpha = 0.2f) else Color(0xFF23273B),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (magnetSnapEnabled) EmeraldSuccess else StudioBorder),
                modifier = Modifier
                    .clickable(onClick = onToggleMagnetSnap)
                    .testTag("timeline_magnet_snap_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Bolt,
                        contentDescription = "Magnetic Snap",
                        tint = if (magnetSnapEnabled) EmeraldSuccess else TextMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = if (magnetSnapEnabled) "SNAP" else "FREE",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (magnetSnapEnabled) EmeraldSuccess else TextMuted
                    )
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

            // Timeline Zoom Pill (- / 1.0x / +)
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
                            .clickable { onTimelineZoomChange((timelineZoom - 0.5f).coerceIn(0.5f, 6.0f)) }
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
                            .clickable { onTimelineZoomChange((timelineZoom + 0.5f).coerceIn(0.5f, 6.0f)) }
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
                modifier = Modifier.size(36.dp).testTag("timeline_keyframe_btn")
            ) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = "Record Keyframe", tint = CyanSecondary, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = onResetCamera,
                modifier = Modifier.size(36.dp).testTag("timeline_fit_stage_btn")
            ) {
                Icon(Icons.Default.CropFree, contentDescription = "Reset Stage View", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }

        // Compact Selected Clip Banner (keeps full Multi-Track Timeline ALWAYS visible below)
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

        // 2. Synchronized Time Ruler + Continuous Multi-Track Timeline + Synchronized Playhead + Drag HUD
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val dur = project.durationSec.coerceAtLeast(1f)
            val playFrac = (playheadSec / dur).coerceIn(0f, 1f)
            val viewportWidth = (maxWidth - 120.dp).coerceAtLeast(150.dp)
            val zoomedTrackWidth = (viewportWidth * timelineZoom.coerceIn(0.5f, 6.0f)).coerceAtLeast(120.dp)
            val density = LocalDensity.current
            val zoomedWidthPx = with(density) { zoomedTrackWidth.toPx().coerceAtLeast(60f) }

            Column(modifier = Modifier.fillMaxSize()) {
                // Ruler Row aligned pixel-for-pixel with TrackHeaderPill column (112dp) + Right Track Viewport
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .background(Color(0xFF121420))
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.width(96.dp),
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
                            .horizontalScroll(timelineScrollState)
                            .testTag("timeline_scrubber")
                    ) {
                        Box(
                            modifier = Modifier
                                .width(zoomedTrackWidth)
                                .fillMaxHeight()
                                .pointerInput(dur, zoomedWidthPx) {
                                    detectTapGestures { pos ->
                                        val frac = (pos.x / zoomedWidthPx).coerceIn(0f, 1f)
                                        onSeek(frac * dur)
                                    }
                                }
                                .pointerInput(dur, zoomedWidthPx) {
                                    detectHorizontalDragGestures { change, dragAmount ->
                                        change.consume()
                                        val deltaSec = (dragAmount / zoomedWidthPx) * dur
                                        onSeek((playheadSec + deltaSec).coerceIn(0f, dur))
                                    }
                                }
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val ticks = (24 * timelineZoom).roundToInt().coerceIn(16, 120)
                                for (i in 0..ticks) {
                                    val x = size.width * (i / ticks.toFloat())
                                    val isMajor = i % 4 == 0
                                    val tickH = if (isMajor) 14.dp.toPx() else 7.dp.toPx()
                                    drawLine(
                                        color = if (isMajor) Color(0xFF6B7399) else Color(0xFF3E4561),
                                        start = Offset(x, 0f),
                                        end = Offset(x, tickH),
                                        strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx()
                                    )
                                }
                                val playX = size.width * playFrac
                                drawLine(
                                    color = Color.White,
                                    start = Offset(playX, 0f),
                                    end = Offset(playX, size.height),
                                    strokeWidth = 2.dp.toPx()
                                )
                            }
                        }
                    }
                }

                // Multi-Track Area (tap empty background deselects cleanly!)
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
                        gridSnapEnabled = gridSnapEnabled,
                        selectedLayerId = selectedLayerId,
                        playheadSec = playheadSec,
                        onSelectLayer = onSelectLayer,
                        onDoubleTapClip = onDoubleTapClip,
                        onDragStart = onDragClipStart,
                        onDragEnd = onDragClipEnd,
                        onToggleVisibility = onToggleVisibility,
                        onToggleLock = onToggleLock,
                        onMoveClip = onMoveClip,
                        onResizeLeft = onResizeClipLeft,
                        onResizeRight = onResizeClipRight,
                        onOpenScenePicker = onOpenScenePicker,
                        onOpenAudioStudio = onOpenAudioStudio,
                        onOpenTextEditor = onOpenTextEditor,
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
    gridSnapEnabled: Boolean,
    selectedLayerId: String?,
    playheadSec: Float,
    onSelectLayer: (String?) -> Unit,
    onDoubleTapClip: (String) -> Unit,
    onDragStart: () -> Unit,
    onDragEnd: () -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onMoveClip: (String, Float) -> Unit,
    onResizeLeft: (String, Float) -> Unit,
    onResizeRight: (String, Float) -> Unit,
    onOpenScenePicker: () -> Unit,
    onOpenAudioStudio: () -> Unit,
    onOpenTextEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dur = project.durationSec.coerceAtLeast(1f)
    val playFrac = (playheadSec / dur).coerceIn(0f, 1f)
    val density = LocalDensity.current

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
                    .padding(start = 112.dp, end = 8.dp)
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

        LazyColumn(
            contentPadding = PaddingValues(top = 6.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. Dedicated Multi-Clip Background Track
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
                    onOpenScenePicker = onOpenScenePicker
                )
            }

            // 2. Imported Video Clip Tracks
            if (project.videos.isNotEmpty()) {
                items(project.videos, key = { "vid_${it.id}" }) { vid ->
                    VideoTrackTimelineRow(
                        video = vid,
                        projectDuration = dur,
                        zoomedTrackWidth = zoomedTrackWidth,
                        scrollState = scrollState,
                        isSelected = selectedLayerId == vid.id,
                        onSelect = { onSelectLayer(vid.id) },
                        onDeselect = { onSelectLayer(null) },
                        onDoubleTap = { onDoubleTapClip(vid.id) },
                        onToggleVisibility = { onToggleVisibility(vid.id) },
                        onToggleLock = { onToggleLock(vid.id) },
                        onDragStart = onDragStart,
                        onDragEnd = onDragEnd,
                        onMoveClip = onMoveClip,
                        onResizeLeft = onResizeLeft,
                        onResizeRight = onResizeRight
                    )
                }
            }

            // 3. Audio / Voice / BGM Tracks with Waveforms
            if (project.audioTracks.isEmpty()) {
                item(key = "audio_empty_lane") {
                    QuickAddLaneRow(
                        icon = Icons.Default.MusicNote,
                        badgeColor = Color(0xFFFF3E7F),
                        label = "+ Record Voice / Voice Changer / BGM",
                        onClick = onOpenAudioStudio,
                        testTag = "timeline_quick_audio_btn"
                    )
                }
            } else {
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
                        onResizeRight = onResizeRight
                    )
                }
            }

            // 4. Text & Auto-Caption Tracks (Hindi / English)
            if (project.textOverlays.isEmpty()) {
                item(key = "text_empty_lane") {
                    QuickAddLaneRow(
                        icon = Icons.Default.TextFields,
                        badgeColor = Color(0xFFECA118),
                        label = "+ Add Text / Hindi-English Auto-Caption",
                        onClick = onOpenTextEditor,
                        testTag = "timeline_quick_text_btn"
                    )
                }
            } else {
                items(project.textOverlays, key = { "txt_${it.id}" }) { txt ->
                    TextTrackTimelineRow(
                        item = txt,
                        projectDuration = dur,
                        zoomedTrackWidth = zoomedTrackWidth,
                        scrollState = scrollState,
                        isSelected = selectedLayerId == txt.id,
                        onSelect = { onSelectLayer(txt.id) },
                        onDeselect = { onSelectLayer(null) },
                        onDoubleTap = { onDoubleTapClip(txt.id) },
                        onToggleVisibility = { onToggleVisibility(txt.id) },
                        onToggleLock = { onToggleLock(txt.id) },
                        onDragStart = onDragStart,
                        onDragEnd = onDragEnd,
                        onMoveClip = onMoveClip,
                        onResizeLeft = onResizeLeft,
                        onResizeRight = onResizeRight
                    )
                }
            }

            // 5. Characters, Chroma PNG Sheets, Shapes & Props
            items(layers, key = { it.id }) { layer ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackHeaderPill(
                        isVisible = layer.isVisible,
                        isLocked = layer.isLocked,
                        badgeColor = layer.badgeColor,
                        icon = layer.icon,
                        onToggleVisibility = { onToggleVisibility(layer.id) },
                        onToggleLock = { onToggleLock(layer.id) },
                        onBadgeClick = { onSelectLayer(layer.id) },
                        testTagPrefix = "layer_${layer.id}"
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
                    }
                }
            }
        }

        // Continuous Vertical White Playhead Line synchronized with zoom & horizontalScrollState
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 112.dp, end = 8.dp)
                .clipToBounds()
        ) {
            val zoomedPx = with(density) { zoomedTrackWidth.toPx() }
            val playheadX = (zoomedPx * playFrac - scrollState.value).roundToInt()
            Box(
                modifier = Modifier
                    .offset { IntOffset(playheadX, 0) }
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = 0.9f))
            )
        }
    }
}

@Composable
private fun QuickAddLaneRow(
    icon: ImageVector,
    badgeColor: Color,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = Color(0xFF212434),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.width(96.dp).fillMaxHeight().clickable(onClick = onClick)
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(icon, contentDescription = null, tint = badgeColor, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            color = badgeColor.copy(alpha = 0.10f),
            shape = RoundedCornerShape(7.dp),
            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.42f)),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(onClick = onClick)
                .testTag(testTag)
        ) {
            Box(
                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(label, fontSize = 11.sp, color = badgeColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

