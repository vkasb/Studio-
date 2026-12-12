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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AudioTrackItem
import com.example.model.CharacterEmotion
import com.example.model.CharacterLayer
import com.example.model.CharacterPose
import com.example.model.ChromaHandPose
import com.example.model.PropLayer
import com.example.model.SceneKeyframe
import com.example.model.ShapeLayer
import com.example.model.SpriteCharacterLayer
import com.example.model.StudioProject
import com.example.model.TextOverlayItem
import com.example.model.VoiceChangerPreset
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.KeyframeEditTarget
import com.example.viewmodel.SelectedLayerTool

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
    val keyframeTimes: List<Float>,
    val tag: String
)

private val shapePaletteColors = listOf(
    0xFF3E63B8L,
    0xFFD98762L,
    0xFFC78A47L,
    0xFFB3EA78L,
    0xFFCE778AL,
    0xFFFF6B4AL,
    0xFF00E5FFL,
    0xFF2CE59BL,
    0xFFFFFFFFL,
    0xFF141622L
)

@Composable
fun TimelineEditorPanel(
    project: StudioProject,
    playheadSec: Float,
    isPlaying: Boolean,
    isRecordingActivity: Boolean,
    isChangingVoice: Boolean,
    magnetSnapEnabled: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    selectedLayerId: String?,
    selectedLayerTool: SelectedLayerTool,
    keyframeEditTarget: KeyframeEditTarget,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onJumpStart: () -> Unit,
    onTogglePlay: () -> Unit,
    onJumpEnd: () -> Unit,
    onSplitAtPlayhead: () -> Unit,
    onToggleMagnetSnap: () -> Unit,
    onToggleRecordActivity: () -> Unit,
    onSnapshotKeyframe: () -> Unit,
    onResetCamera: () -> Unit,
    onSeek: (Float) -> Unit,
    onSetDuration: (Float) -> Unit,
    onSelectLayer: (String?) -> Unit,
    onSelectLayerTool: (SelectedLayerTool) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onMoveClip: (String, Float) -> Unit,
    onResizeClipLeft: (String, Float) -> Unit,
    onResizeClipRight: (String, Float) -> Unit,
    onTrimLeft: () -> Unit,
    onTrimRight: () -> Unit,
    onDuplicateSelected: () -> Unit,
    onFlipSelected: () -> Unit,
    onBringFront: () -> Unit,
    onSendBack: () -> Unit,
    onClearRecordedActivity: () -> Unit,
    onOpenScenePicker: () -> Unit,
    onOpenTextEditor: () -> Unit,
    onOpenAudioStudio: () -> Unit,
    onOpenInspector: () -> Unit,
    onUpdateSpriteCharacter: ((SpriteCharacterLayer) -> SpriteCharacterLayer) -> Unit,
    onUpdateCharacter: ((CharacterLayer) -> CharacterLayer) -> Unit,
    onUpdateShape: ((ShapeLayer) -> ShapeLayer) -> Unit,
    onUpdateProp: ((PropLayer) -> PropLayer) -> Unit,
    onUpdateTextOverlay: (String, (TextOverlayItem) -> TextOverlayItem) -> Unit,
    onRemoveSceneCut: (String) -> Unit,
    onRemoveAudioTrack: (String) -> Unit,
    onDeleteTextOverlay: (String) -> Unit,
    onSetTrackVolume: (Boolean, Float) -> Unit,
    onApplyVoicePreset: (String, VoiceChangerPreset) -> Unit,
    onToggleEditTarget: (KeyframeEditTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDurationDialog by remember { mutableStateOf(false) }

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
                        keyframeTimes = sp.activityKeyframes.map { it.timeSec },
                        tag = "Chroma Sheet"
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
                        keyframeTimes = ch.activityKeyframes.map { it.timeSec },
                        tag = "Vector Rig"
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
                        keyframeTimes = sh.activityKeyframes.map { it.timeSec },
                        tag = "Shape"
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
                        keyframeTimes = pr.activityKeyframes.map { it.timeSec },
                        tag = "Prop"
                    )
                )
            }
        }.sortedByDescending { it.zOrder }
    }

    val selectedDisplayLayer = remember(displayLayers, selectedLayerId) {
        displayLayers.firstOrNull { it.id == selectedLayerId }
    }
    val selectedSprite = remember(project.spriteCharacters, selectedLayerId) {
        project.spriteCharacters.firstOrNull { it.id == selectedLayerId }
    }
    val selectedChar = remember(project.characters, selectedLayerId) {
        project.characters.firstOrNull { it.id == selectedLayerId }
    }
    val selectedShape = remember(project.shapes, selectedLayerId) {
        project.shapes.firstOrNull { it.id == selectedLayerId }
    }
    val selectedProp = remember(project.props, selectedLayerId) {
        project.props.firstOrNull { it.id == selectedLayerId }
    }
    val selectedScene = remember(project.sceneKeyframes, selectedLayerId) {
        project.sceneKeyframes.firstOrNull { it.id == selectedLayerId }
    }
    val selectedText = remember(project.textOverlays, selectedLayerId) {
        project.textOverlays.firstOrNull { it.id == selectedLayerId }
    }
    val selectedAudio = remember(project.audioTracks, selectedLayerId) {
        project.audioTracks.firstOrNull { it.id == selectedLayerId }
    }

    val nonObjectLayerInfo: TimelineDisplayLayer? = remember(selectedScene, selectedText, selectedAudio) {
        when {
            selectedScene != null -> TimelineDisplayLayer(
                id = selectedScene.id,
                name = "BG: ${selectedScene.label}",
                startSec = selectedScene.timestampSec,
                endSec = selectedScene.timestampSec + selectedScene.durationSec,
                isVisible = selectedScene.isVisible,
                isLocked = selectedScene.isLocked,
                zOrder = 0,
                badgeColor = EmeraldSuccess,
                barColor = EmeraldSuccess,
                icon = Icons.Default.Image,
                keyframeTimes = emptyList(),
                tag = "Background"
            )
            selectedText != null -> TimelineDisplayLayer(
                id = selectedText.id,
                name = selectedText.text,
                startSec = selectedText.startTimeSec,
                endSec = selectedText.endTimeSec,
                isVisible = selectedText.isVisible,
                isLocked = selectedText.isLocked,
                zOrder = 0,
                badgeColor = Color(0xFFECA118),
                barColor = Color(0xFFECA118),
                icon = Icons.Default.TextFields,
                keyframeTimes = emptyList(),
                tag = "Text"
            )
            selectedAudio != null -> TimelineDisplayLayer(
                id = selectedAudio.id,
                name = selectedAudio.title,
                startSec = selectedAudio.startTimeSec,
                endSec = selectedAudio.startTimeSec + selectedAudio.durationSec,
                isVisible = selectedAudio.isVisible,
                isLocked = selectedAudio.isLocked,
                zOrder = 0,
                badgeColor = Color(0xFFFF3E7F),
                barColor = Color(0xFFFF3E7F),
                icon = if (selectedAudio.isBgm) Icons.Default.MusicNote else Icons.Default.Mic,
                keyframeTimes = emptyList(),
                tag = "Audio"
            )
            else -> null
        }
    }

    val activeHeaderLayer = selectedDisplayLayer ?: nonObjectLayerInfo

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF141622))
    ) {
        // 1. Pro Video Editor Transport Bar (Undo, Redo, |<, Play, >|, Split, Magnet Snap, REC, +Key, Fit)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF171A28))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onUndo,
                enabled = canUndo,
                modifier = Modifier.size(38.dp).testTag("timeline_undo_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = if (canUndo) Color.White else TextMuted, modifier = Modifier.size(20.dp))
            }
            IconButton(
                onClick = onRedo,
                enabled = canRedo,
                modifier = Modifier.size(38.dp).testTag("timeline_redo_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = if (canRedo) Color.White else TextMuted, modifier = Modifier.size(20.dp))
            }
            IconButton(
                onClick = onJumpStart,
                modifier = Modifier.size(38.dp).testTag("timeline_jump_start_btn")
            ) {
                Icon(Icons.Default.SkipPrevious, contentDescription = "Jump to Start", tint = Color.White, modifier = Modifier.size(22.dp))
            }
            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier.size(42.dp).testTag("timeline_play_pause_btn")
            ) {
                Icon(
                    if (isPlaying && !isRecordingActivity) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(27.dp)
                )
            }
            IconButton(
                onClick = onJumpEnd,
                modifier = Modifier.size(38.dp).testTag("timeline_jump_end_btn")
            ) {
                Icon(Icons.Default.SkipNext, contentDescription = "Jump to End", tint = Color.White, modifier = Modifier.size(22.dp))
            }
            IconButton(
                onClick = onSplitAtPlayhead,
                modifier = Modifier.size(38.dp).testTag("timeline_split_btn")
            ) {
                Icon(Icons.Default.ContentCut, contentDescription = "Split Clip at Playhead", tint = CyanSecondary, modifier = Modifier.size(19.dp))
            }
            Surface(
                color = if (magnetSnapEnabled) EmeraldSuccess.copy(alpha = 0.2f) else Color(0xFF23273B),
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, if (magnetSnapEnabled) EmeraldSuccess else StudioBorder),
                modifier = Modifier
                    .clickable(onClick = onToggleMagnetSnap)
                    .testTag("timeline_magnet_snap_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Bolt,
                        contentDescription = "Magnetic Snap",
                        tint = if (magnetSnapEnabled) EmeraldSuccess else TextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = if (magnetSnapEnabled) "SNAP" else "FREE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (magnetSnapEnabled) EmeraldSuccess else TextMuted
                    )
                }
            }
            Spacer(Modifier.width(2.dp))
            Surface(
                color = if (isRecordingActivity) CrimsonError else Color(0xFF25293D),
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, if (isRecordingActivity) Color.White else CrimsonError.copy(alpha = 0.7f)),
                modifier = Modifier
                    .clickable(onClick = onToggleRecordActivity)
                    .testTag("timeline_rec_activity_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isRecordingActivity) Color.White else CrimsonError)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isRecordingActivity) "STOP" else "REC",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
            IconButton(
                onClick = onSnapshotKeyframe,
                modifier = Modifier.size(38.dp).testTag("timeline_keyframe_btn")
            ) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = "Record Keyframe", tint = CyanSecondary, modifier = Modifier.size(19.dp))
            }
            IconButton(
                onClick = onResetCamera,
                modifier = Modifier.size(38.dp).testTag("timeline_fit_stage_btn")
            ) {
                Icon(Icons.Default.CropFree, contentDescription = "Reset Stage View", tint = Color.White, modifier = Modifier.size(19.dp))
            }
        }

        // 2. Interactive Tick-Mark Ruler + Playhead + Unlimited Duration Pill
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .background(Color(0xFF121420))
                .pointerInput(project.durationSec) {
                    detectTapGestures { pos ->
                        val frac = (pos.x / size.width).coerceIn(0f, 1f)
                        onSeek(frac * project.durationSec)
                    }
                }
                .pointerInput(project.durationSec) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        val deltaSec = (dragAmount / size.width) * project.durationSec
                        onSeek((playheadSec + deltaSec).coerceIn(0f, project.durationSec))
                    }
                }
                .testTag("timeline_scrubber")
        ) {
            val dur = project.durationSec.coerceAtLeast(1f)
            val progress = (playheadSec / dur).coerceIn(0f, 1f)

            Canvas(modifier = Modifier.fillMaxSize()) {
                val ticks = 40
                for (i in 0..ticks) {
                    val x = size.width * (i / ticks.toFloat())
                    val isMajor = i % 5 == 0
                    val tickH = if (isMajor) 14.dp.toPx() else 7.dp.toPx()
                    drawLine(
                        color = Color(0xFF474E6B),
                        start = Offset(x, 0f),
                        end = Offset(x, tickH),
                        strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx()
                    )
                }
                val playX = size.width * progress
                drawLine(
                    color = Color.White,
                    start = Offset(playX, 0f),
                    end = Offset(playX, size.height),
                    strokeWidth = 2.dp.toPx()
                )
            }

            Surface(
                color = Color(0xFF25293B),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp)
            ) {
                Text(
                    text = formatTimecodeFrames(playheadSec, project.fps),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                )
            }

            Surface(
                color = Color(0xFF1F2335),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, StudioBorder),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 8.dp)
                    .clickable { showDurationDialog = true }
                    .testTag("duration_picker_btn")
            ) {
                Text(
                    text = "${project.durationSec.toInt()}s ∞",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberTertiary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        // 3. Selected Clip Inspector OR Multi-Track Magnetic Video Timeline
        if (activeHeaderLayer != null) {
            SelectedLayerControlPanel(
                layer = activeHeaderLayer,
                spriteChar = selectedSprite,
                vectorChar = selectedChar,
                shape = selectedShape,
                prop = selectedProp,
                selectedScene = selectedScene,
                selectedText = selectedText,
                selectedAudio = selectedAudio,
                isChangingVoice = isChangingVoice,
                projectDuration = project.durationSec,
                playheadSec = playheadSec,
                selectedTool = selectedLayerTool,
                editTarget = keyframeEditTarget,
                onBackToAllLayers = { onSelectLayer(null) },
                onToggleVisibility = { onToggleVisibility(activeHeaderLayer.id) },
                onToggleLock = { onToggleLock(activeHeaderLayer.id) },
                onSelectTool = onSelectLayerTool,
                onOpenDuration = { showDurationDialog = true },
                onTrimLeft = onTrimLeft,
                onSplitAtPlayhead = onSplitAtPlayhead,
                onRecordKeyframe = onSnapshotKeyframe,
                onTrimRight = onTrimRight,
                onDuplicate = onDuplicateSelected,
                onFlipSelected = onFlipSelected,
                onBringFront = onBringFront,
                onSendBack = onSendBack,
                onClearRec = onClearRecordedActivity,
                onOpenScenePicker = onOpenScenePicker,
                onOpenTextEditor = onOpenTextEditor,
                onOpenAudioStudio = onOpenAudioStudio,
                onOpenInspector = onOpenInspector,
                onToggleEditTarget = onToggleEditTarget,
                onUpdateSprite = onUpdateSpriteCharacter,
                onUpdateVectorChar = onUpdateCharacter,
                onUpdateShape = onUpdateShape,
                onUpdateProp = onUpdateProp,
                onResizeClipRight = onResizeClipRight,
                onRemoveSceneCut = onRemoveSceneCut,
                onUpdateTextOverlay = onUpdateTextOverlay,
                onDeleteTextOverlay = onDeleteTextOverlay,
                onSetTrackVolume = onSetTrackVolume,
                onApplyVoicePreset = onApplyVoicePreset,
                onRemoveAudioTrack = onRemoveAudioTrack,
                modifier = Modifier.weight(1f)
            )
        } else {
            SplitTimelineTrackArea(
                project = project,
                layers = displayLayers,
                selectedLayerId = selectedLayerId,
                playheadSec = playheadSec,
                onSelectLayer = onSelectLayer,
                onToggleVisibility = onToggleVisibility,
                onToggleLock = onToggleLock,
                onMoveClip = onMoveClip,
                onResizeLeft = onResizeClipLeft,
                onResizeRight = onResizeClipRight,
                onOpenScenePicker = onOpenScenePicker,
                onOpenAudioStudio = onOpenAudioStudio,
                onOpenTextEditor = onOpenTextEditor,
                modifier = Modifier.weight(1f)
            )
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
    selectedLayerId: String?,
    playheadSec: Float,
    onSelectLayer: (String?) -> Unit,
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

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF141622))
    ) {
        LazyColumn(
            contentPadding = PaddingValues(top = 6.dp, bottom = 78.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. Dedicated Multi-Clip Background Track
            item(key = "bg_track_row") {
                BackgroundTrackTimelineRow(
                    scenes = project.sceneKeyframes,
                    projectDuration = dur,
                    selectedLayerId = selectedLayerId,
                    onSelectClip = { onSelectLayer(it) },
                    onToggleVisibility = onToggleVisibility,
                    onToggleLock = onToggleLock,
                    onMoveClip = onMoveClip,
                    onResizeLeft = onResizeLeft,
                    onResizeRight = onResizeRight,
                    onOpenScenePicker = onOpenScenePicker
                )
            }

            // 2. Audio / Voice / BGM Tracks with Waveforms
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
                        isSelected = selectedLayerId == aud.id,
                        onSelect = { onSelectLayer(aud.id) },
                        onToggleVisibility = { onToggleVisibility(aud.id) },
                        onToggleLock = { onToggleLock(aud.id) },
                        onMoveClip = onMoveClip,
                        onResizeLeft = onResizeLeft,
                        onResizeRight = onResizeRight
                    )
                }
            }

            // 3. Text & Auto-Caption Tracks (Hindi / English)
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
                        isSelected = selectedLayerId == txt.id,
                        onSelect = { onSelectLayer(txt.id) },
                        onToggleVisibility = { onToggleVisibility(txt.id) },
                        onToggleLock = { onToggleLock(txt.id) },
                        onMoveClip = onMoveClip,
                        onResizeLeft = onResizeLeft,
                        onResizeRight = onResizeRight
                    )
                }
            }

            // 4. Characters, Chroma PNG Sheets, Shapes & Props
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
                    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        DraggableClipSpan(
                            clipId = layer.id,
                            startSec = layer.startSec,
                            endSec = layer.endSec,
                            projectDuration = dur,
                            maxTrackWidth = maxWidth,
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
                            onMoveClip = onMoveClip,
                            onResizeLeft = onResizeLeft,
                            onResizeRight = onResizeRight
                        )
                    }
                }
            }
        }

        // Continuous Vertical White Playhead Line spanning ALL tracks cleanly
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 112.dp, end = 8.dp)
        ) {
            val lineX = maxWidth * playFrac
            Box(
                modifier = Modifier
                    .offset(x = lineX)
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = 0.88f))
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

@Composable
private fun SelectedLayerControlPanel(
    layer: TimelineDisplayLayer,
    spriteChar: SpriteCharacterLayer?,
    vectorChar: CharacterLayer?,
    shape: ShapeLayer?,
    prop: PropLayer?,
    selectedScene: SceneKeyframe?,
    selectedText: TextOverlayItem?,
    selectedAudio: AudioTrackItem?,
    isChangingVoice: Boolean,
    projectDuration: Float,
    playheadSec: Float,
    selectedTool: SelectedLayerTool,
    editTarget: KeyframeEditTarget,
    onBackToAllLayers: () -> Unit,
    onToggleVisibility: () -> Unit,
    onToggleLock: () -> Unit,
    onSelectTool: (SelectedLayerTool) -> Unit,
    onOpenDuration: () -> Unit,
    onTrimLeft: () -> Unit,
    onSplitAtPlayhead: () -> Unit,
    onRecordKeyframe: () -> Unit,
    onTrimRight: () -> Unit,
    onDuplicate: () -> Unit,
    onFlipSelected: () -> Unit,
    onBringFront: () -> Unit,
    onSendBack: () -> Unit,
    onClearRec: () -> Unit,
    onOpenScenePicker: () -> Unit,
    onOpenTextEditor: () -> Unit,
    onOpenAudioStudio: () -> Unit,
    onOpenInspector: () -> Unit,
    onToggleEditTarget: (KeyframeEditTarget) -> Unit,
    onUpdateSprite: ((SpriteCharacterLayer) -> SpriteCharacterLayer) -> Unit,
    onUpdateVectorChar: ((CharacterLayer) -> CharacterLayer) -> Unit,
    onUpdateShape: ((ShapeLayer) -> ShapeLayer) -> Unit,
    onUpdateProp: ((PropLayer) -> PropLayer) -> Unit,
    onResizeClipRight: (String, Float) -> Unit,
    onRemoveSceneCut: (String) -> Unit,
    onUpdateTextOverlay: (String, (TextOverlayItem) -> TextOverlayItem) -> Unit,
    onDeleteTextOverlay: (String) -> Unit,
    onSetTrackVolume: (Boolean, Float) -> Unit,
    onApplyVoicePreset: (String, VoiceChangerPreset) -> Unit,
    onRemoveAudioTrack: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF141622))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Header Row with Visibility, Lock, '< Back to All Layers', and Colored Clip Bar
        Row(
            modifier = Modifier.fillMaxWidth().height(36.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrackHeaderPill(
                isVisible = layer.isVisible,
                isLocked = layer.isLocked,
                badgeColor = layer.badgeColor,
                icon = layer.icon,
                onToggleVisibility = onToggleVisibility,
                onToggleLock = onToggleLock,
                onBadgeClick = onBackToAllLayers,
                testTagPrefix = "sel_header"
            )
            Spacer(Modifier.width(6.dp))
            Surface(
                color = Color(0xFF2C3147),
                shape = CircleShape,
                modifier = Modifier
                    .size(32.dp)
                    .clickable(onClick = onBackToAllLayers)
                    .testTag("back_to_all_layers_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Show All Layers",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Surface(
                color = layer.barColor,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.weight(1f).height(34.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (layer.keyframeTimes.isNotEmpty()) "${layer.name} (${layer.keyframeTimes.size} kf)" else layer.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF0A1118),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${String.format("%.1f", layer.startSec)}s-${String.format("%.1f", layer.endSec)}s",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF142129)
                    )
                }
            }
        }

        if (selectedScene != null || selectedText != null || selectedAudio != null) {
            SelectedNonObjectClipInspector(
                selectedScene = selectedScene,
                selectedText = selectedText,
                selectedAudio = selectedAudio,
                isChangingVoice = isChangingVoice,
                onTrimLeft = onTrimLeft,
                onSplitAtPlayhead = onSplitAtPlayhead,
                onTrimRight = onTrimRight,
                onToggleLock = onToggleLock,
                onToggleVisibility = onToggleVisibility,
                onOpenScenePicker = onOpenScenePicker,
                onResizeSceneDuration = onResizeClipRight,
                onRemoveSceneCut = onRemoveSceneCut,
                onUpdateTextOverlay = onUpdateTextOverlay,
                onOpenTextEditor = onOpenTextEditor,
                onDeleteTextOverlay = onDeleteTextOverlay,
                onSetTrackVolume = onSetTrackVolume,
                onApplyVoicePreset = onApplyVoicePreset,
                onOpenAudioStudio = onOpenAudioStudio,
                onRemoveAudioTrack = onRemoveAudioTrack
            )
            return@Column
        }

        // Expandable Inline Tool Tray for Characters / Chroma PNG / Shapes / Props
        if (selectedTool != SelectedLayerTool.NONE) {
            SelectedToolInlineEditor(
                selectedTool = selectedTool,
                spriteChar = spriteChar,
                vectorChar = vectorChar,
                shape = shape,
                prop = prop,
                editTarget = editTarget,
                playheadSec = playheadSec,
                keyframeCount = layer.keyframeTimes.size,
                onRecordKeyframe = onRecordKeyframe,
                onFlipSelected = onFlipSelected,
                onToggleEditTarget = onToggleEditTarget,
                onUpdateSprite = onUpdateSprite,
                onUpdateVectorChar = onUpdateVectorChar,
                onUpdateShape = onUpdateShape,
                onUpdateProp = onUpdateProp,
                onBringFront = onBringFront,
                onSendBack = onSendBack
            )
        }

        // Top Strip of Dark Mini Tool Buttons (Duration, Trim L, Split, +Key, Flip, Trim R, Speak/Vis)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TopMiniActionTile(
                icon = Icons.Default.Speed,
                label = "${projectDuration.toInt()}s",
                onClick = onOpenDuration,
                modifier = Modifier.weight(1f)
            )
            TopMiniActionTile(
                icon = Icons.Default.SkipPrevious,
                label = "Trim L",
                onClick = onTrimLeft,
                modifier = Modifier.weight(1f)
            )
            TopMiniActionTile(
                icon = Icons.Default.ContentCut,
                label = "Split",
                accent = CyanSecondary,
                onClick = onSplitAtPlayhead,
                modifier = Modifier.weight(1f)
            )
            TopMiniActionTile(
                icon = Icons.Default.BookmarkAdd,
                label = if (layer.keyframeTimes.isEmpty()) "+Key" else "+Key(${layer.keyframeTimes.size})",
                accent = EmeraldSuccess,
                onClick = onRecordKeyframe,
                modifier = Modifier.weight(1f)
            )
            TopMiniActionTile(
                icon = Icons.Default.Flip,
                label = "Flip",
                accent = CoralPrimary,
                onClick = onFlipSelected,
                modifier = Modifier.weight(1f)
            )
            TopMiniActionTile(
                icon = Icons.Default.SkipNext,
                label = "Trim R",
                onClick = onTrimRight,
                modifier = Modifier.weight(1f)
            )
            val isSpeaking = spriteChar?.isSpeaking ?: vectorChar?.isSpeaking ?: false
            val isCharLayer = spriteChar != null || vectorChar != null
            TopMiniActionTile(
                icon = when {
                    !isCharLayer -> if (layer.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff
                    isSpeaking -> Icons.Default.VolumeUp
                    else -> Icons.Default.VolumeOff
                },
                label = when {
                    !isCharLayer -> if (layer.isVisible) "Show" else "Hide"
                    isSpeaking -> "Speak"
                    else -> "Mute"
                },
                accent = when {
                    !isCharLayer -> if (layer.isVisible) EmeraldSuccess else TextMuted
                    isSpeaking -> EmeraldSuccess
                    else -> TextMuted
                },
                onClick = {
                    if (spriteChar != null) onUpdateSprite { it.copy(isSpeaking = !it.isSpeaking) }
                    else if (vectorChar != null) onUpdateVectorChar { it.copy(isSpeaking = !it.isSpeaking) }
                    else onToggleVisibility()
                },
                modifier = Modifier.weight(1f)
            )
        }

        // 2-Row Dark Action Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (spriteChar != null || vectorChar != null) {
                ActionGridTile(
                    icon = Icons.Default.AccessibilityNew,
                    label = "Pose & Action",
                    selected = selectedTool == SelectedLayerTool.POSE_ACTIVITY,
                    accent = EmeraldSuccess,
                    onClick = { onSelectTool(SelectedLayerTool.POSE_ACTIVITY) },
                    testTag = "tool_pose_action",
                    modifier = Modifier.weight(1f)
                )
                ActionGridTile(
                    icon = Icons.Default.RecordVoiceOver,
                    label = if (spriteChar != null) "Hand & Lip" else "Emotion",
                    selected = selectedTool == SelectedLayerTool.LIP_SYNC_HAND,
                    accent = CyanSecondary,
                    onClick = { onSelectTool(SelectedLayerTool.LIP_SYNC_HAND) },
                    testTag = "tool_lip_hand",
                    modifier = Modifier.weight(1f)
                )
                ActionGridTile(
                    icon = Icons.Default.OpenWith,
                    label = "Move & Size",
                    selected = selectedTool == SelectedLayerTool.MOVE_TRANSFORM,
                    accent = CoralPrimary,
                    onClick = { onSelectTool(SelectedLayerTool.MOVE_TRANSFORM) },
                    testTag = "tool_move_size",
                    modifier = Modifier.weight(1f)
                )
                if (spriteChar != null) {
                    ActionGridTile(
                        icon = Icons.Default.Build,
                        label = "Rig Joints",
                        selected = selectedTool == SelectedLayerTool.RIG_ARRANGE,
                        accent = AmberTertiary,
                        onClick = { onSelectTool(SelectedLayerTool.RIG_ARRANGE) },
                        testTag = "tool_rig_arrange",
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    ActionGridTile(
                        icon = Icons.Default.Opacity,
                        label = "Opacity",
                        selected = selectedTool == SelectedLayerTool.COLOR_FILL,
                        accent = AmberTertiary,
                        onClick = { onSelectTool(SelectedLayerTool.COLOR_FILL) },
                        testTag = "tool_color_fill",
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                ActionGridTile(
                    icon = Icons.Default.Flip,
                    label = "Flip L / R",
                    selected = false,
                    accent = CyanSecondary,
                    onClick = onFlipSelected,
                    testTag = "tool_flip_object",
                    modifier = Modifier.weight(1f)
                )
                ActionGridTile(
                    icon = Icons.Default.BookmarkAdd,
                    label = "Motion Key",
                    selected = selectedTool == SelectedLayerTool.TIMING_KEYFRAMES,
                    accent = EmeraldSuccess,
                    onClick = { onSelectTool(SelectedLayerTool.TIMING_KEYFRAMES) },
                    testTag = "tool_motion_key",
                    modifier = Modifier.weight(1f)
                )
                ActionGridTile(
                    icon = Icons.Default.OpenWith,
                    label = "Move & Size",
                    selected = selectedTool == SelectedLayerTool.MOVE_TRANSFORM,
                    accent = CoralPrimary,
                    onClick = { onSelectTool(SelectedLayerTool.MOVE_TRANSFORM) },
                    testTag = "tool_move_size",
                    modifier = Modifier.weight(1f)
                )
                ActionGridTile(
                    icon = Icons.Default.FormatColorFill,
                    label = if (shape != null) "Color & Fill" else "Opacity",
                    selected = selectedTool == SelectedLayerTool.COLOR_FILL,
                    accent = AmberTertiary,
                    onClick = { onSelectTool(SelectedLayerTool.COLOR_FILL) },
                    testTag = "tool_color_fill",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ActionGridTile(
                icon = Icons.Default.ContentCopy,
                label = "Duplicate",
                selected = false,
                onClick = onDuplicate,
                testTag = "tool_duplicate",
                modifier = Modifier.weight(1f)
            )
            ActionGridTile(
                icon = Icons.Default.Layers,
                label = "Z & Opacity",
                selected = selectedTool == SelectedLayerTool.BLENDING_OPACITY,
                onClick = { onSelectTool(SelectedLayerTool.BLENDING_OPACITY) },
                testTag = "tool_zorder",
                modifier = Modifier.weight(1f)
            )
            ActionGridTile(
                icon = Icons.Default.Tune,
                label = "Inspector",
                selected = false,
                onClick = onOpenInspector,
                testTag = "tool_inspector",
                modifier = Modifier.weight(1f)
            )
            ActionGridTile(
                icon = Icons.Default.DeleteSweep,
                label = "Clear Keys",
                selected = false,
                accent = CrimsonError,
                onClick = onClearRec,
                testTag = "tool_clear_rec",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SelectedToolInlineEditor(
    selectedTool: SelectedLayerTool,
    spriteChar: SpriteCharacterLayer?,
    vectorChar: CharacterLayer?,
    shape: ShapeLayer?,
    prop: PropLayer?,
    editTarget: KeyframeEditTarget,
    playheadSec: Float,
    keyframeCount: Int,
    onRecordKeyframe: () -> Unit,
    onFlipSelected: () -> Unit,
    onToggleEditTarget: (KeyframeEditTarget) -> Unit,
    onUpdateSprite: ((SpriteCharacterLayer) -> SpriteCharacterLayer) -> Unit,
    onUpdateVectorChar: ((CharacterLayer) -> CharacterLayer) -> Unit,
    onUpdateShape: ((ShapeLayer) -> ShapeLayer) -> Unit,
    onUpdateProp: ((PropLayer) -> PropLayer) -> Unit,
    onBringFront: () -> Unit,
    onSendBack: () -> Unit
) {
    Surface(
        color = Color(0xFF1C2032),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, StudioBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            when (selectedTool) {
                SelectedLayerTool.POSE_ACTIVITY -> {
                    val currentPose = spriteChar?.pose ?: vectorChar?.pose
                    if (currentPose != null) {
                        Text(
                            "Live Pose Preview (tap to animate immediately, or use during REC)",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSuccess
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CharacterPose.entries.forEach { pose ->
                                FilterChip(
                                    selected = currentPose == pose,
                                    onClick = {
                                        val nextSpeak = when (pose) {
                                            CharacterPose.TALK -> true
                                            CharacterPose.STANDING -> false
                                            else -> null
                                        }
                                        if (spriteChar != null) {
                                            onUpdateSprite { it.copy(pose = pose, isSpeaking = nextSpeak ?: it.isSpeaking) }
                                        } else {
                                            onUpdateVectorChar { it.copy(pose = pose, isSpeaking = nextSpeak ?: it.isSpeaking) }
                                        }
                                    },
                                    label = { Text(pose.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldSuccess.copy(alpha = 0.25f),
                                        selectedLabelColor = EmeraldSuccess
                                    )
                                )
                            }
                        }
                    } else {
                        Text("Poses apply to Character or Chroma PNG Sheet layers", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }

                SelectedLayerTool.RIG_ARRANGE -> {
                    if (spriteChar != null) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Rig Joint Setup (Align Head / Arms / Legs)", style = MaterialTheme.typography.labelSmall, color = AmberTertiary)
                                TextButton(
                                    onClick = {
                                        onUpdateSprite {
                                            it.copy(
                                                headOffsetX = 0f,
                                                headOffsetY = 0f,
                                                armOffsetX = 0f,
                                                armOffsetY = 0f,
                                                legOffsetY = 0f,
                                                rigProportionScale = 1.0f
                                            )
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier.height(26.dp).testTag("reset_rig_btn")
                                ) {
                                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(14.dp), tint = CyanSecondary)
                                    Spacer(Modifier.width(3.dp))
                                    Text("Reset", style = MaterialTheme.typography.labelSmall, color = CyanSecondary)
                                }
                            }
                            RigSliderPairRow(
                                labelA = "Head X ${String.format("%.2f", spriteChar.headOffsetX)}",
                                valueA = spriteChar.headOffsetX,
                                rangeA = -0.35f..0.35f,
                                onChangeA = { v -> onUpdateSprite { it.copy(headOffsetX = v) } },
                                labelB = "Head Y ${String.format("%.2f", spriteChar.headOffsetY)}",
                                valueB = spriteChar.headOffsetY,
                                rangeB = -0.35f..0.35f,
                                onChangeB = { v -> onUpdateSprite { it.copy(headOffsetY = v) } }
                            )
                            RigSliderPairRow(
                                labelA = "Arm X ${String.format("%.2f", spriteChar.armOffsetX)}",
                                valueA = spriteChar.armOffsetX,
                                rangeA = -0.35f..0.35f,
                                onChangeA = { v -> onUpdateSprite { it.copy(armOffsetX = v) } },
                                labelB = "Arm Y ${String.format("%.2f", spriteChar.armOffsetY)}",
                                valueB = spriteChar.armOffsetY,
                                rangeB = -0.35f..0.35f,
                                onChangeB = { v -> onUpdateSprite { it.copy(armOffsetY = v) } }
                            )
                            RigSliderPairRow(
                                labelA = "Leg Y ${String.format("%.2f", spriteChar.legOffsetY)}",
                                valueA = spriteChar.legOffsetY,
                                rangeA = -0.35f..0.35f,
                                onChangeA = { v -> onUpdateSprite { it.copy(legOffsetY = v) } },
                                labelB = "Limbs ${String.format("%.2fx", spriteChar.rigProportionScale)}",
                                valueB = spriteChar.rigProportionScale,
                                rangeB = 0.65f..1.45f,
                                onChangeB = { v -> onUpdateSprite { it.copy(rigProportionScale = v) } }
                            )
                        }
                    } else {
                        Text("Rig joint alignment is for Chroma PNG character sheets", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }

                SelectedLayerTool.LIP_SYNC_HAND -> {
                    if (spriteChar != null) {
                        Text("Chroma Toons Hand / Prop Variant & Lip-Sync", style = MaterialTheme.typography.labelSmall, color = CyanSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = spriteChar.isSpeaking,
                                onClick = { onUpdateSprite { it.copy(isSpeaking = !it.isSpeaking) } },
                                label = { Text(if (spriteChar.isSpeaking) "Lip-Sync: ON" else "Lip-Sync: OFF", style = MaterialTheme.typography.labelSmall) }
                            )
                            ChromaHandPose.entries.forEach { hand ->
                                FilterChip(
                                    selected = spriteChar.handPose == hand,
                                    onClick = { onUpdateSprite { it.copy(handPose = hand) } },
                                    label = { Text(hand.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    } else if (vectorChar != null) {
                        Text("Expression & Lip-Sync", style = MaterialTheme.typography.labelSmall, color = CyanSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = vectorChar.isSpeaking,
                                onClick = { onUpdateVectorChar { it.copy(isSpeaking = !it.isSpeaking) } },
                                label = { Text(if (vectorChar.isSpeaking) "Lip-Sync: ON" else "Lip-Sync: OFF", style = MaterialTheme.typography.labelSmall) }
                            )
                            CharacterEmotion.entries.forEach { em ->
                                FilterChip(
                                    selected = vectorChar.emotion == em,
                                    onClick = { onUpdateVectorChar { it.copy(emotion = em) } },
                                    label = { Text(em.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }

                SelectedLayerTool.MOVE_TRANSFORM -> {
                    val scaleVal = spriteChar?.scale ?: vectorChar?.scale ?: shape?.scale ?: prop?.scale ?: 1f
                    val rotVal = shape?.rotationDeg ?: prop?.rotationDeg
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Scale ${String.format("%.2fx", scaleVal)}", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            Slider(
                                value = scaleVal,
                                onValueChange = { sc ->
                                    when {
                                        spriteChar != null -> onUpdateSprite { it.copy(scale = sc) }
                                        vectorChar != null -> onUpdateVectorChar { it.copy(scale = sc) }
                                        shape != null -> onUpdateShape { it.copy(scale = sc) }
                                        prop != null -> onUpdateProp { it.copy(scale = sc) }
                                    }
                                },
                                valueRange = 0.35f..2.5f,
                                colors = SliderDefaults.colors(thumbColor = CoralPrimary, activeTrackColor = CoralPrimary),
                                modifier = Modifier.weight(1f).height(26.dp)
                            )
                            IconButton(
                                onClick = onFlipSelected,
                                modifier = Modifier.size(32.dp).testTag("inline_flip_btn")
                            ) {
                                Icon(Icons.Default.Flip, contentDescription = "Flip Horizontal", tint = CyanSecondary, modifier = Modifier.size(18.dp))
                            }
                            FilterChip(
                                selected = editTarget == KeyframeEditTarget.END_POS,
                                onClick = {
                                    onToggleEditTarget(
                                        if (editTarget == KeyframeEditTarget.START_POS) KeyframeEditTarget.END_POS
                                        else KeyframeEditTarget.START_POS
                                    )
                                },
                                label = { Text(if (editTarget == KeyframeEditTarget.START_POS) "Drag:Start" else "Drag:End", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        if (rotVal != null) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Rot ${rotVal.toInt()}°", style = MaterialTheme.typography.labelSmall, color = CyanSecondary)
                                Slider(
                                    value = rotVal,
                                    onValueChange = { deg ->
                                        when {
                                            shape != null -> onUpdateShape { it.copy(rotationDeg = deg) }
                                            prop != null -> onUpdateProp { it.copy(rotationDeg = deg) }
                                        }
                                    },
                                    valueRange = -180f..180f,
                                    colors = SliderDefaults.colors(thumbColor = CyanSecondary, activeTrackColor = CyanSecondary),
                                    modifier = Modifier.weight(1f).height(26.dp)
                                )
                                FilterChip(
                                    selected = keyframeCount > 0,
                                    onClick = onRecordKeyframe,
                                    label = { Text("+Key@${String.format("%.1fs", playheadSec)}", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }

                SelectedLayerTool.TIMING_KEYFRAMES -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Keyframes: $keyframeCount • Scrub timeline, drag/scale/rotate or tap +Key",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSuccess,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        Button(
                            onClick = onRecordKeyframe,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("+Key @ ${String.format("%.1fs", playheadSec)}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                SelectedLayerTool.COLOR_FILL -> {
                    if (shape != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            shapePaletteColors.forEach { hex ->
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex.toInt()))
                                        .border(
                                            width = if (shape.fillColorHex == hex) 2.5.dp else 1.dp,
                                            color = if (shape.fillColorHex == hex) EmeraldSuccess else StudioBorder,
                                            shape = CircleShape
                                        )
                                        .clickable { onUpdateShape { it.copy(fillColorHex = hex) } }
                                )
                            }
                        }
                    } else {
                        val op = spriteChar?.opacity ?: vectorChar?.opacity ?: prop?.opacity ?: 1f
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Opacity, contentDescription = null, tint = AmberTertiary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Opacity ${(op * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            Slider(
                                value = op,
                                onValueChange = { v ->
                                    when {
                                        spriteChar != null -> onUpdateSprite { it.copy(opacity = v) }
                                        vectorChar != null -> onUpdateVectorChar { it.copy(opacity = v) }
                                        prop != null -> onUpdateProp { it.copy(opacity = v) }
                                    }
                                },
                                valueRange = 0.1f..1f,
                                modifier = Modifier.weight(1f).height(26.dp)
                            )
                        }
                    }
                }

                SelectedLayerTool.BLENDING_OPACITY -> {
                    val op = spriteChar?.opacity ?: vectorChar?.opacity ?: shape?.opacity ?: prop?.opacity ?: 1f
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(onClick = onBringFront, modifier = Modifier.weight(1f).height(32.dp), contentPadding = PaddingValues(0.dp)) {
                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Front", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(onClick = onSendBack, modifier = Modifier.weight(1f).height(32.dp), contentPadding = PaddingValues(0.dp)) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Back", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Opacity ${(op * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            Slider(
                                value = op,
                                onValueChange = { v ->
                                    when {
                                        spriteChar != null -> onUpdateSprite { it.copy(opacity = v) }
                                        vectorChar != null -> onUpdateVectorChar { it.copy(opacity = v) }
                                        shape != null -> onUpdateShape { it.copy(opacity = v) }
                                        prop != null -> onUpdateProp { it.copy(opacity = v) }
                                    }
                                },
                                valueRange = 0.1f..1f,
                                modifier = Modifier.weight(1f).height(24.dp)
                            )
                        }
                    }
                }

                SelectedLayerTool.NONE -> Unit
            }
        }
    }
}

@Composable
private fun RigSliderPairRow(
    labelA: String,
    valueA: Float,
    rangeA: ClosedFloatingPointRange<Float>,
    onChangeA: (Float) -> Unit,
    labelB: String,
    valueB: Float,
    rangeB: ClosedFloatingPointRange<Float>,
    onChangeB: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(labelA, fontSize = 10.sp, color = TextSecondary, maxLines = 1)
            Slider(
                value = valueA,
                onValueChange = onChangeA,
                valueRange = rangeA,
                colors = SliderDefaults.colors(thumbColor = AmberTertiary, activeTrackColor = AmberTertiary),
                modifier = Modifier.height(22.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(labelB, fontSize = 10.sp, color = TextSecondary, maxLines = 1)
            Slider(
                value = valueB,
                onValueChange = onChangeB,
                valueRange = rangeB,
                colors = SliderDefaults.colors(thumbColor = CyanSecondary, activeTrackColor = CyanSecondary),
                modifier = Modifier.height(22.dp)
            )
        }
    }
}

@Composable
private fun TopMiniActionTile(
    icon: ImageVector,
    label: String,
    accent: Color = Color.White,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF212436),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
            .height(42.dp)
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

@Composable
private fun ActionGridTile(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    accent: Color = Color.White,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) accent.copy(alpha = 0.2f) else Color(0xFF212436),
        shape = RoundedCornerShape(10.dp),
        border = if (selected) BorderStroke(1.dp, accent) else null,
        modifier = modifier
            .height(52.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = if (selected) accent else Color.White, modifier = Modifier.size(19.dp))
            Spacer(Modifier.height(3.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                color = if (selected) accent else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
