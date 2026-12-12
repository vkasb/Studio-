package com.example.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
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
import com.example.model.TextOverlayItem
import com.example.model.TextTrackType
import com.example.model.VoiceChangerPreset
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

@Composable
internal fun TrackHeaderPill(
    isVisible: Boolean,
    isLocked: Boolean,
    badgeColor: Color,
    icon: ImageVector,
    onToggleVisibility: () -> Unit,
    onToggleLock: () -> Unit,
    onBadgeClick: () -> Unit,
    testTagPrefix: String
) {
    Surface(
        color = Color(0xFF212434),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .width(96.dp)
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
                    .size(28.dp)
                    .testTag("${testTagPrefix}_vis")
            ) {
                Icon(
                    imageVector = if (isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = "Toggle Visibility",
                    tint = if (isVisible) Color.White else TextMuted,
                    modifier = Modifier.size(15.dp)
                )
            }
            IconButton(
                onClick = onToggleLock,
                modifier = Modifier
                    .size(26.dp)
                    .testTag("${testTagPrefix}_lock")
            ) {
                Icon(
                    imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                    contentDescription = if (isLocked) "Unlock Layer" else "Lock Layer",
                    tint = if (isLocked) AmberTertiary else TextMuted,
                    modifier = Modifier.size(14.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(badgeColor.copy(alpha = 0.92f))
                    .clickable(onClick = onBadgeClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color(0xFF0E121B),
                    modifier = Modifier.size(13.dp)
                )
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
    onSelect: () -> Unit,
    onMoveClip: (String, Float) -> Unit,
    onResizeLeft: (String, Float) -> Unit,
    onResizeRight: (String, Float) -> Unit
) {
    val dur = projectDuration.coerceAtLeast(1f)
    val density = LocalDensity.current
    val trackWidthPx = with(density) { maxTrackWidth.toPx().coerceAtLeast(60f) }

    val curStart by rememberUpdatedState(startSec)
    val curEnd by rememberUpdatedState(endSec)
    val curDur by rememberUpdatedState(dur)
    val curLocked by rememberUpdatedState(isLocked)

    val startFrac = (startSec / dur).coerceIn(0f, 0.97f)
    val endFrac = (endSec / dur).coerceIn(startFrac + 0.025f, 1.0f)
    val barLeft = maxTrackWidth * startFrac
    val barWidth = (maxTrackWidth * (endFrac - startFrac)).coerceAtLeast(44.dp)

    Box(
        modifier = Modifier
            .offset(x = barLeft)
            .width(barWidth)
            .fillMaxHeight()
            .clip(RoundedCornerShape(7.dp))
            .background(brush)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) Color.White else borderColor,
                shape = RoundedCornerShape(7.dp)
            )
            .pointerInput(clipId, trackWidthPx) {
                detectTapGestures { onSelect() }
            }
            .pointerInput(clipId, trackWidthPx) {
                var dragStartSec = 0f
                var cumDx = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        onSelect()
                        dragStartSec = curStart
                        cumDx = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        if (!curLocked) {
                            cumDx += dragAmount
                            val deltaSec = (cumDx / trackWidthPx) * curDur
                            onMoveClip(clipId, (dragStartSec + deltaSec).coerceAtLeast(0f))
                        }
                    }
                )
            }
            .testTag("timeline_clip_$clipId")
    ) {
        if (waveformPeaks.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp)) {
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
                .padding(horizontal = 12.dp),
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
                    color = if (isVisible) labelColor.copy(alpha = 0.85f) else TextMuted
                )
            }
        }

        // Keyframe diamonds / dots
        keyframeTimes.forEach { kt ->
            val rel = ((kt - startSec) / (endSec - startSec).coerceAtLeast(0.1f)).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .offset(x = (barWidth - 10.dp) * rel)
                    .align(Alignment.BottomStart)
                    .padding(bottom = 2.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }

        // Left trim handle
        if (!isLocked) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(12.dp)
                    .fillMaxHeight()
                    .background(if (isSelected) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.32f))
                    .pointerInput(clipId, trackWidthPx, "left") {
                        var originStart = 0f
                        var cumDx = 0f
                        detectHorizontalDragGestures(
                            onDragStart = {
                                onSelect()
                                originStart = curStart
                                cumDx = 0f
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                cumDx += dragAmount
                                val deltaSec = (cumDx / trackWidthPx) * curDur
                                onResizeLeft(clipId, (originStart + deltaSec).coerceAtLeast(0f))
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(14.dp)
                        .background(Color(0xFF141622))
                )
            }

            // Right trim handle
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(12.dp)
                    .fillMaxHeight()
                    .background(if (isSelected) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.32f))
                    .pointerInput(clipId, trackWidthPx, "right") {
                        var originEnd = 0f
                        var cumDx = 0f
                        detectHorizontalDragGestures(
                            onDragStart = {
                                onSelect()
                                originEnd = curEnd
                                cumDx = 0f
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                cumDx += dragAmount
                                val deltaSec = (cumDx / trackWidthPx) * curDur
                                onResizeRight(clipId, (originEnd + deltaSec).coerceAtLeast(curStart + 0.4f))
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(14.dp)
                        .background(Color(0xFF141622))
                )
            }
        }
    }
}

@Composable
internal fun BackgroundTrackTimelineRow(
    scenes: List<SceneKeyframe>,
    projectDuration: Float,
    selectedLayerId: String?,
    onSelectClip: (String) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onMoveClip: (String, Float) -> Unit,
    onResizeLeft: (String, Float) -> Unit,
    onResizeRight: (String, Float) -> Unit,
    onOpenScenePicker: () -> Unit
) {
    val activeRef = scenes.firstOrNull { it.id == selectedLayerId } ?: scenes.firstOrNull()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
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
            onBadgeClick = onOpenScenePicker,
            testTagPrefix = "bg_track"
        )
        Spacer(Modifier.width(8.dp))
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxHeight()) {
            val w = maxWidth
            scenes.forEach { sc ->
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
                    maxTrackWidth = w,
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
                    onSelect = { onSelectClip(sc.id) },
                    onMoveClip = onMoveClip,
                    onResizeLeft = onResizeLeft,
                    onResizeRight = onResizeRight
                )
            }
            // Quick '+' Scene Insert pill on right edge
            Surface(
                color = Color(0xFF5A42F5),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(28.dp)
                    .clickable(onClick = onOpenScenePicker)
                    .testTag("timeline_add_bg_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Add, contentDescription = "Add Background Clip", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
internal fun AudioTrackTimelineRow(
    track: AudioTrackItem,
    projectDuration: Float,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onToggleVisibility: () -> Unit,
    onToggleLock: () -> Unit,
    onMoveClip: (String, Float) -> Unit,
    onResizeLeft: (String, Float) -> Unit,
    onResizeRight: (String, Float) -> Unit
) {
    val accent = if (track.isBgm) AmberTertiary else Color(0xFFFF3E7F)
    val endColor = if (track.isBgm) Color(0xFFCC7A18) else Color(0xFFCC2862)
    val label = buildString {
        append(if (track.isBgm) "♪ " else "🎙 ")
        append(track.title)
        if (!track.isBgm && track.voicePreset != VoiceChangerPreset.NORMAL) {
            append(" [${track.voicePreset.label}]")
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackHeaderPill(
            isVisible = track.isVisible,
            isLocked = track.isLocked,
            badgeColor = accent,
            icon = if (track.isBgm) Icons.Default.MusicNote else Icons.Default.Mic,
            onToggleVisibility = onToggleVisibility,
            onToggleLock = onToggleLock,
            onBadgeClick = onSelect,
            testTagPrefix = "audio_${track.id}"
        )
        Spacer(Modifier.width(8.dp))
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxHeight()) {
            DraggableClipSpan(
                clipId = track.id,
                startSec = track.startTimeSec,
                endSec = track.startTimeSec + track.durationSec,
                projectDuration = projectDuration,
                maxTrackWidth = maxWidth,
                isSelected = isSelected,
                isVisible = track.isVisible,
                isLocked = track.isLocked,
                brush = Brush.horizontalGradient(
                    if (track.isVisible) listOf(accent, endColor)
                    else listOf(Color(0xFF33394D), Color(0xFF282D3D))
                ),
                borderColor = accent.copy(alpha = 0.7f),
                label = label,
                labelColor = Color.White,
                waveformPeaks = track.waveformPeaks.ifEmpty {
                    List(28) { idx -> 0.25f + 0.65f * kotlin.math.abs(kotlin.math.sin(idx * 0.7f)) }
                },
                onSelect = onSelect,
                onMoveClip = onMoveClip,
                onResizeLeft = onResizeLeft,
                onResizeRight = onResizeRight
            )
        }
    }
}

@Composable
internal fun TextTrackTimelineRow(
    item: TextOverlayItem,
    projectDuration: Float,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onToggleVisibility: () -> Unit,
    onToggleLock: () -> Unit,
    onMoveClip: (String, Float) -> Unit,
    onResizeLeft: (String, Float) -> Unit,
    onResizeRight: (String, Float) -> Unit
) {
    val baseColor = if (item.isAutoCaption) Color(0xFF257AFD) else Color(0xFFECA118)
    val endColor = if (item.isAutoCaption) Color(0xFF1A58BA) else Color(0xFFB8780A)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackHeaderPill(
            isVisible = item.isVisible,
            isLocked = item.isLocked,
            badgeColor = baseColor,
            icon = Icons.Default.TextFields,
            onToggleVisibility = onToggleVisibility,
            onToggleLock = onToggleLock,
            onBadgeClick = onSelect,
            testTagPrefix = "text_${item.id}"
        )
        Spacer(Modifier.width(8.dp))
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxHeight()) {
            DraggableClipSpan(
                clipId = item.id,
                startSec = item.startTimeSec,
                endSec = item.endTimeSec,
                projectDuration = projectDuration,
                maxTrackWidth = maxWidth,
                isSelected = isSelected,
                isVisible = item.isVisible,
                isLocked = item.isLocked,
                brush = Brush.horizontalGradient(
                    if (item.isVisible) listOf(baseColor, endColor)
                    else listOf(Color(0xFF33394D), Color(0xFF282D3D))
                ),
                borderColor = baseColor.copy(alpha = 0.7f),
                label = (if (item.isAutoCaption) "CC " else "T ") + item.text,
                labelColor = if (item.isAutoCaption) Color.White else Color(0xFF0E121B),
                onSelect = onSelect,
                onMoveClip = onMoveClip,
                onResizeLeft = onResizeLeft,
                onResizeRight = onResizeRight
            )
        }
    }
}

@Composable
internal fun SelectedNonObjectClipInspector(
    selectedScene: SceneKeyframe?,
    selectedText: TextOverlayItem?,
    selectedAudio: AudioTrackItem?,
    isChangingVoice: Boolean,
    onTrimLeft: () -> Unit,
    onSplitAtPlayhead: () -> Unit,
    onTrimRight: () -> Unit,
    onToggleLock: () -> Unit,
    onToggleVisibility: () -> Unit,
    onOpenScenePicker: () -> Unit,
    onResizeSceneDuration: (String, Float) -> Unit,
    onRemoveSceneCut: (String) -> Unit,
    onUpdateTextOverlay: (String, (TextOverlayItem) -> TextOverlayItem) -> Unit,
    onOpenTextEditor: () -> Unit,
    onDeleteTextOverlay: (String) -> Unit,
    onSetTrackVolume: (Boolean, Float) -> Unit,
    onApplyVoicePreset: (String, VoiceChangerPreset) -> Unit,
    onOpenAudioStudio: () -> Unit,
    onRemoveAudioTrack: (String) -> Unit
) {
    val isLocked = selectedScene?.isLocked ?: selectedText?.isLocked ?: selectedAudio?.isLocked ?: false
    val isVisible = selectedScene?.isVisible ?: selectedText?.isVisible ?: selectedAudio?.isVisible ?: true

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Quick action strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            MiniEditTile(Icons.Default.SkipPrevious, "Trim L", Color.White, onTrimLeft, Modifier.weight(1f))
            if (selectedAudio == null) {
                MiniEditTile(Icons.Default.ContentCut, "Split", CyanSecondary, onSplitAtPlayhead, Modifier.weight(1f))
            }
            MiniEditTile(Icons.Default.SkipNext, "Trim R", Color.White, onTrimRight, Modifier.weight(1f))
            MiniEditTile(
                icon = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                label = if (isLocked) "Unlock" else "Lock",
                accent = if (isLocked) AmberTertiary else Color.White,
                onClick = onToggleLock,
                modifier = Modifier.weight(1f)
            )
            MiniEditTile(
                icon = if (isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                label = if (isVisible) "Show" else "Hide",
                accent = if (isVisible) EmeraldSuccess else TextMuted,
                onClick = onToggleVisibility,
                modifier = Modifier.weight(1f)
            )
            MiniEditTile(
                icon = Icons.Default.Delete,
                label = "Delete",
                accent = CrimsonError,
                onClick = {
                    when {
                        selectedScene != null -> onRemoveSceneCut(selectedScene.id)
                        selectedText != null -> onDeleteTextOverlay(selectedText.id)
                        selectedAudio != null -> onRemoveAudioTrack(selectedAudio.id)
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }

        if (selectedScene != null) {
            var sliderDur by remember(selectedScene.id, selectedScene.durationSec) {
                mutableFloatStateOf(selectedScene.durationSec)
            }
            Surface(
                color = Color(0xFF1C2032),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StudioBorder)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Background Duration: ${String.format("%.1fs", sliderDur)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldSuccess
                        )
                        OutlinedButton(
                            onClick = onOpenScenePicker,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("Add / Change BG", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Slider(
                        value = sliderDur.coerceIn(1f, 120f),
                        onValueChange = {
                            sliderDur = it
                            onResizeSceneDuration(selectedScene.id, selectedScene.timestampSec + it)
                        },
                        valueRange = 1f..120f,
                        colors = SliderDefaults.colors(thumbColor = EmeraldSuccess, activeTrackColor = EmeraldSuccess),
                        modifier = Modifier.height(26.dp)
                    )
                }
            }
        } else if (selectedText != null) {
            Surface(
                color = Color(0xFF1C2032),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StudioBorder)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = selectedText.text,
                            onValueChange = { txt -> onUpdateTextOverlay(selectedText.id) { it.copy(text = txt) } },
                            label = { Text("Caption Text") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = onOpenTextEditor, modifier = Modifier.height(48.dp)) {
                            Text("Auto-CC", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TextTrackType.entries.forEach { t ->
                            FilterChip(
                                selected = selectedText.trackType == t,
                                onClick = { onUpdateTextOverlay(selectedText.id) { it.copy(trackType = t) } },
                                label = { Text(t.label.substringBefore(' '), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        } else if (selectedAudio != null) {
            Surface(
                color = Color(0xFF1C2032),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StudioBorder)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (selectedAudio.volume > 0.01f) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                            contentDescription = null,
                            tint = CyanSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Vol ${(selectedAudio.volume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        Slider(
                            value = selectedAudio.volume,
                            onValueChange = { onSetTrackVolume(selectedAudio.isBgm, it) },
                            valueRange = 0f..1.2f,
                            modifier = Modifier.weight(1f).height(24.dp)
                        )
                        OutlinedButton(
                            onClick = onOpenAudioStudio,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text("Studio", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (!selectedAudio.isBgm) {
                        Text(
                            if (isChangingVoice) "Applying Voice Changer FX..." else "Voice Changer FX:",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberTertiary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            VoiceChangerPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = selectedAudio.voicePreset == preset,
                                    enabled = !isChangingVoice,
                                    onClick = { onApplyVoicePreset(selectedAudio.id, preset) },
                                    label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CoralPrimary.copy(alpha = 0.25f),
                                        selectedLabelColor = CoralPrimary
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniEditTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF212436),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
            .height(44.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(16.dp))
            Text(label, fontSize = 9.sp, color = TextSecondary, maxLines = 1)
        }
    }
}
