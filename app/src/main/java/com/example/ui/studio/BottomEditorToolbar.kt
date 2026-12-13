package com.example.ui.studio

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AudioTrackItem
import com.example.model.BoneAttachmentTarget
import com.example.model.CharacterEmotion
import com.example.model.CharacterLayer
import com.example.model.CharacterPose
import com.example.model.ChromaHandPose
import com.example.model.EasingCurve
import com.example.model.LayerAnimationType
import com.example.model.ParentLinkConfig
import com.example.model.PngRigMode
import com.example.model.PropLayer
import com.example.model.PropSourceType
import com.example.model.SceneKeyframe
import com.example.model.SceneTransitionType
import com.example.model.ShapeLayer
import com.example.model.SpriteCharacterLayer
import com.example.model.StudioProject
import com.example.model.TextBubbleStyle
import com.example.model.TextFontFamily
import com.example.model.TextOverlayItem
import com.example.model.TextTrackType
import com.example.model.VectorShapeKind
import com.example.model.VideoLayer
import com.example.model.VoiceChangerPreset
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.KeyframeEditTarget
import com.example.viewmodel.StudioSheetTab
import com.example.viewmodel.TransitionJunctionSelection
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class BottomEditorTool(
    val label: String,
    val icon: ImageVector,
    val accent: Color
) {
    // Add Mode (replaces the old '+' Floating Action Button & Drawer)
    ADD_CHROMA_PNG("Chroma PNG", Icons.Default.AccessibilityNew, Color(0xFF00D67D)),
    ADD_CHARACTER("109 Chars", Icons.Default.People, CoralPrimary),
    ADD_IMAGE("Image", Icons.Default.PhotoLibrary, AmberTertiary),
    ADD_VIDEO("Video", Icons.Default.Movie, CyanSecondary),
    ADD_AUDIO("Audio", Icons.Default.MusicNote, Color(0xFFFF3E7F)),
    ADD_TEXT("Text", Icons.Default.TextFields, Color(0xFFECA118)),
    ADD_BACKGROUND("Background", Icons.Default.Image, EmeraldSuccess),
    ADD_SHAPE("Shape", Icons.Default.Category, Color(0xFF56B4D3)),
    ADD_PROPS("Props 216+", Icons.Default.AutoAwesome, CoralPrimary),
    STAGE_FX("Stage FX", Icons.Default.Tune, CyanSecondary),

    // Contextual Edit Tools
    EDIT_PRIMARY("Edit", Icons.Default.Edit, CyanSecondary),
    POSE("Pose", Icons.Default.AccessibilityNew, EmeraldSuccess),
    VOICE_ANIM("Voice Anim", Icons.Default.Mic, Color(0xFF00D67D)),
    FACE_RIG("Face & Eyes", Icons.Default.Face, CyanSecondary),
    EXPRESSION_HAND("Hand & Lip", Icons.Default.RecordVoiceOver, CyanSecondary),
    KEYFRAMES("Keyframes", Icons.Default.BookmarkAdd, AmberTertiary),
    RIG_JOINTS("Rig Joints", Icons.Default.Build, AmberTertiary),
    PARENT_LINK("Parent Link", Icons.Default.Link, CyanSecondary),
    EASING("Easing", Icons.Default.AutoAwesome, AmberTertiary),
    VOICE_SYNC("Voice Sync", Icons.Default.RecordVoiceOver, EmeraldSuccess),
    PLAY_PAUSE_AUDIO("Play Audio", Icons.Default.PlayArrow, EmeraldSuccess),
    VOLUME("Volume", Icons.Default.VolumeUp, CyanSecondary),
    VOICE_FX("Voice FX", Icons.Default.GraphicEq, CoralPrimary),
    TRIM("Trim", Icons.Default.ContentCut, AmberTertiary),
    REVERSE("Reverse", Icons.Default.Replay, CyanSecondary),
    FADE("Fade", Icons.Default.GraphicEq, CyanSecondary),
    CROP("Crop", Icons.Default.Crop, AmberTertiary),
    REPLACE_IMAGE("Replace", Icons.Default.Image, CyanSecondary),
    REPLACE_BG("Change BG", Icons.Default.Image, EmeraldSuccess),
    TRANSITION("Transition", Icons.Default.AutoAwesome, CyanSecondary),
    POSITION_MOVE("Position", Icons.Default.OpenWith, CoralPrimary),
    SCALE("Scale", Icons.Default.CenterFocusStrong, CyanSecondary),
    ROTATION("Rotate", Icons.Default.RotateRight, CyanSecondary),
    SPEED("Speed", Icons.Default.Speed, AmberTertiary),
    ANIMATION("Animate", Icons.Default.AutoAwesome, CoralPrimary),
    OPACITY("Opacity", Icons.Default.Opacity, AmberTertiary),
    COLOR_FILL("Color", Icons.Default.FormatColorFill, AmberTertiary),
    FONT("Font", Icons.Default.TextFields, CyanSecondary),
    FONT_SIZE("Size", Icons.Default.FormatSize, AmberTertiary),
    TEXT_COLOR("Text Color", Icons.Default.FormatColorFill, CoralPrimary),
    TEXT_BG("Label BG", Icons.Default.Layers, EmeraldSuccess),
    TEXT_BUBBLE("Bubble FX", Icons.Default.ChatBubbleOutline, CyanSecondary),
    DURATION("Duration", Icons.Default.Speed, EmeraldSuccess),
    START_TIME("Start Time", Icons.Default.BookmarkAdd, CyanSecondary),
    FLIP("Flip H", Icons.Default.Flip, CyanSecondary),
    FLIP_V("Flip V", Icons.Default.SwapVert, CyanSecondary),
    MUTE("Mute", Icons.Default.VolumeOff, AmberTertiary),
    Z_ORDER("Layer Z", Icons.Default.Layers, CyanSecondary),
    SPLIT("Split", Icons.Default.ContentCut, CyanSecondary),
    LOCK("Lock", Icons.Default.Lock, AmberTertiary),
    SHOW_HIDE("Hide/Show", Icons.Default.Visibility, EmeraldSuccess),
    DUPLICATE("Duplicate", Icons.Default.ContentCopy, Color.White),
    INSPECTOR("Inspector", Icons.Default.Tune, CyanSecondary),
    DELETE("Delete", Icons.Default.Delete, CrimsonError)
}

private val toolbarPaletteColors = listOf(
    0xFFFFFFFFL,
    0xFFFFEB3BL,
    0xFFFF6B4AL,
    0xFF00E5FFL,
    0xFF00D67DL,
    0xFF3E63B8L,
    0xFFD98762L,
    0xFFB3EA78L,
    0xFFCE778AL,
    0xFF141622L
)

@Composable
fun BottomEditorToolbar(
    project: StudioProject,
    selectedLayerId: String?,
    playheadSec: Float,
    isPlaying: Boolean,
    isChangingVoice: Boolean,
    keyframeEditTarget: KeyframeEditTarget,
    requestedTool: BottomEditorTool?,
    onClearRequestedTool: () -> Unit,
    onOpenSheet: (StudioSheetTab) -> Unit,
    onImportChromaPng: (Uri) -> Unit,
    onAddSampleChromaQueen: () -> Unit,
    onAddShape: (VectorShapeKind, Long) -> Unit,
    onImportGalleryImage: (Uri, Boolean) -> Unit,
    onImportVideo: (Uri) -> Unit,
    onReplacePropImage: (String, Uri) -> Unit,
    onReplaceSceneWithImage: (String, Uri) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onMoveClip: (String, Float) -> Unit,
    onResizeClipRight: (String, Float) -> Unit,
    onSplitAtPlayhead: () -> Unit,
    onDuplicateSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onFlipSelected: () -> Unit,
    onFlipSelectedVertical: () -> Unit = {},
    onOpenStageFx: () -> Unit = {},
    onBringFront: () -> Unit,
    onSendBack: () -> Unit,
    onRecordKeyframe: () -> Unit,
    onClearKeyframes: () -> Unit,
    onToggleEditTarget: (KeyframeEditTarget) -> Unit,
    onOpenInspector: () -> Unit,
    onUpdateSprite: ((SpriteCharacterLayer) -> SpriteCharacterLayer) -> Unit,
    onUpdateCharacter: ((CharacterLayer) -> CharacterLayer) -> Unit,
    onUpdateVideo: ((VideoLayer) -> VideoLayer) -> Unit,
    onUpdateShape: ((ShapeLayer) -> ShapeLayer) -> Unit,
    onUpdateProp: ((PropLayer) -> PropLayer) -> Unit,
    onUpdateSceneKeyframe: (String, (SceneKeyframe) -> SceneKeyframe) -> Unit = { _, _ -> },
    onUpdateTextOverlay: (String, (TextOverlayItem) -> TextOverlayItem) -> Unit,
    onUpdateAudioTrack: (String, (AudioTrackItem) -> AudioTrackItem) -> Unit,
    onToggleAudioMute: (String) -> Unit,
    onApplyVoicePreset: (String, VoiceChangerPreset) -> Unit,
    onSyncAudioWithCharacter: (String, String) -> Unit,
    onOpenVoiceAnimDialog: () -> Unit,
    onOpenFaceRigDialog: () -> Unit,
    onSeekTo: (Float) -> Unit = {},
    onJumpPrevKeyframe: () -> Unit = {},
    onJumpNextKeyframe: () -> Unit = {},
    onDeleteKeyframeAtPlayhead: () -> Unit = {},
    onToggleKeyframeParentAttach: () -> Unit = {},
    onAttachPropToCharacter: (String, String?, BoneAttachmentTarget) -> Unit = { _, _, _ -> },
    onSetSpriteRigMode: (String, PngRigMode) -> Unit = { _, _ -> },
    activeTransitionJunction: TransitionJunctionSelection? = null,
    onApplyMiddleTransition: (String, String, Boolean, SceneTransitionType, Float) -> Unit = { _, _, _, _, _ -> },
    onTrimLeftToPlayhead: () -> Unit = {},
    onTrimRightToPlayhead: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val selectedSprite = remember(project.spriteCharacters, selectedLayerId) {
        project.spriteCharacters.firstOrNull { it.id == selectedLayerId }
    }
    val selectedChar = remember(project.characters, selectedLayerId) {
        project.characters.firstOrNull { it.id == selectedLayerId }
    }
    val selectedVideo = remember(project.videos, selectedLayerId) {
        project.videos.firstOrNull { it.id == selectedLayerId }
    }
    val selectedProp = remember(project.props, selectedLayerId) {
        project.props.firstOrNull { it.id == selectedLayerId }
    }
    val selectedShape = remember(project.shapes, selectedLayerId) {
        project.shapes.firstOrNull { it.id == selectedLayerId }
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

    var activeTool by remember { mutableStateOf<BottomEditorTool?>(null) }
    var imagePickAsBg by remember { mutableStateOf(false) }
    var selectedShapeColor by remember { mutableLongStateOf(0xFF00E5FFL) }

    LaunchedEffect(selectedLayerId) {
        if (requestedTool == null) {
            activeTool = null
        }
    }

    LaunchedEffect(requestedTool) {
        if (requestedTool != null) {
            activeTool = requestedTool
            onClearRequestedTool()
        }
    }

    val chromaPngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportChromaPng(uri)
            activeTool = null
        }
    }

    val galleryImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportGalleryImage(uri, imagePickAsBg)
            activeTool = null
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportVideo(uri)
            activeTool = null
        }
    }

    val replacePropImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val pid = selectedProp?.id
        if (uri != null && pid != null) {
            onReplacePropImage(pid, uri)
            activeTool = null
        }
    }

    val replaceBgImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val sid = selectedScene?.id
        if (uri != null && sid != null) {
            onReplaceSceneWithImage(sid, uri)
            activeTool = null
        }
    }

    val visibleTools = remember(
        selectedSprite?.id,
        selectedChar?.id,
        selectedVideo?.id,
        selectedProp?.id,
        selectedShape?.id,
        selectedScene?.id,
        selectedText?.id,
        selectedAudio?.id,
        selectedAudio?.isBgm
    ) {
        when {
            selectedSprite != null -> listOf(
                BottomEditorTool.VOICE_ANIM,
                BottomEditorTool.FACE_RIG,
                BottomEditorTool.POSE,
                BottomEditorTool.KEYFRAMES,
                BottomEditorTool.TRANSITION,
                BottomEditorTool.EXPRESSION_HAND,
                BottomEditorTool.RIG_JOINTS,
                BottomEditorTool.PARENT_LINK,
                BottomEditorTool.POSITION_MOVE,
                BottomEditorTool.EASING,
                BottomEditorTool.SCALE,
                BottomEditorTool.ROTATION,
                BottomEditorTool.SPEED,
                BottomEditorTool.ANIMATION,
                BottomEditorTool.OPACITY,
                BottomEditorTool.FLIP,
                BottomEditorTool.FLIP_V,
                BottomEditorTool.DURATION,
                BottomEditorTool.START_TIME,
                BottomEditorTool.Z_ORDER,
                BottomEditorTool.SPLIT,
                BottomEditorTool.LOCK,
                BottomEditorTool.SHOW_HIDE,
                BottomEditorTool.DUPLICATE,
                BottomEditorTool.INSPECTOR,
                BottomEditorTool.DELETE
            )
            selectedChar != null -> listOf(
                BottomEditorTool.VOICE_ANIM,
                BottomEditorTool.FACE_RIG,
                BottomEditorTool.POSE,
                BottomEditorTool.KEYFRAMES,
                BottomEditorTool.TRANSITION,
                BottomEditorTool.EXPRESSION_HAND,
                BottomEditorTool.PARENT_LINK,
                BottomEditorTool.POSITION_MOVE,
                BottomEditorTool.EASING,
                BottomEditorTool.SCALE,
                BottomEditorTool.ROTATION,
                BottomEditorTool.SPEED,
                BottomEditorTool.ANIMATION,
                BottomEditorTool.OPACITY,
                BottomEditorTool.FLIP,
                BottomEditorTool.FLIP_V,
                BottomEditorTool.DURATION,
                BottomEditorTool.START_TIME,
                BottomEditorTool.Z_ORDER,
                BottomEditorTool.SPLIT,
                BottomEditorTool.LOCK,
                BottomEditorTool.SHOW_HIDE,
                BottomEditorTool.DUPLICATE,
                BottomEditorTool.INSPECTOR,
                BottomEditorTool.DELETE
            )
            selectedVideo != null -> listOf(
                BottomEditorTool.KEYFRAMES,
                BottomEditorTool.TRANSITION,
                BottomEditorTool.TRIM,
                BottomEditorTool.REVERSE,
                BottomEditorTool.SPEED,
                BottomEditorTool.VOLUME,
                BottomEditorTool.MUTE,
                BottomEditorTool.CROP,
                BottomEditorTool.POSITION_MOVE,
                BottomEditorTool.EASING,
                BottomEditorTool.SCALE,
                BottomEditorTool.ROTATION,
                BottomEditorTool.ANIMATION,
                BottomEditorTool.OPACITY,
                BottomEditorTool.FLIP,
                BottomEditorTool.FLIP_V,
                BottomEditorTool.DURATION,
                BottomEditorTool.START_TIME,
                BottomEditorTool.Z_ORDER,
                BottomEditorTool.SPLIT,
                BottomEditorTool.LOCK,
                BottomEditorTool.SHOW_HIDE,
                BottomEditorTool.DUPLICATE,
                BottomEditorTool.INSPECTOR,
                BottomEditorTool.DELETE
            )
            selectedProp != null -> buildList {
                add(BottomEditorTool.PARENT_LINK)
                add(BottomEditorTool.KEYFRAMES)
                add(BottomEditorTool.TRANSITION)
                add(BottomEditorTool.POSITION_MOVE)
                add(BottomEditorTool.EASING)
                add(BottomEditorTool.SCALE)
                add(BottomEditorTool.ROTATION)
                if (selectedProp.sourceType != PropSourceType.BUILT_IN_VECTOR_EMOJI) {
                    add(BottomEditorTool.CROP)
                    add(BottomEditorTool.REPLACE_IMAGE)
                }
                add(BottomEditorTool.ANIMATION)
                add(BottomEditorTool.OPACITY)
                add(BottomEditorTool.FLIP)
                add(BottomEditorTool.FLIP_V)
                add(BottomEditorTool.DURATION)
                add(BottomEditorTool.START_TIME)
                add(BottomEditorTool.Z_ORDER)
                add(BottomEditorTool.SPLIT)
                add(BottomEditorTool.LOCK)
                add(BottomEditorTool.SHOW_HIDE)
                add(BottomEditorTool.DUPLICATE)
                add(BottomEditorTool.INSPECTOR)
                add(BottomEditorTool.DELETE)
            }
            selectedShape != null -> listOf(
                BottomEditorTool.KEYFRAMES,
                BottomEditorTool.TRANSITION,
                BottomEditorTool.COLOR_FILL,
                BottomEditorTool.POSITION_MOVE,
                BottomEditorTool.EASING,
                BottomEditorTool.SCALE,
                BottomEditorTool.ROTATION,
                BottomEditorTool.ANIMATION,
                BottomEditorTool.OPACITY,
                BottomEditorTool.FLIP,
                BottomEditorTool.FLIP_V,
                BottomEditorTool.DURATION,
                BottomEditorTool.START_TIME,
                BottomEditorTool.Z_ORDER,
                BottomEditorTool.SPLIT,
                BottomEditorTool.LOCK,
                BottomEditorTool.SHOW_HIDE,
                BottomEditorTool.DUPLICATE,
                BottomEditorTool.INSPECTOR,
                BottomEditorTool.DELETE
            )
            selectedScene != null -> listOf(
                BottomEditorTool.REPLACE_BG,
                BottomEditorTool.TRANSITION,
                BottomEditorTool.DURATION,
                BottomEditorTool.START_TIME,
                BottomEditorTool.SPLIT,
                BottomEditorTool.LOCK,
                BottomEditorTool.SHOW_HIDE,
                BottomEditorTool.DELETE
            )
            selectedText != null -> listOf(
                BottomEditorTool.EDIT_PRIMARY,
                BottomEditorTool.TRANSITION,
                BottomEditorTool.TEXT_BUBBLE,
                BottomEditorTool.FONT,
                BottomEditorTool.FONT_SIZE,
                BottomEditorTool.TEXT_COLOR,
                BottomEditorTool.TEXT_BG,
                BottomEditorTool.POSITION_MOVE,
                BottomEditorTool.SCALE,
                BottomEditorTool.ROTATION,
                BottomEditorTool.ANIMATION,
                BottomEditorTool.OPACITY,
                BottomEditorTool.DURATION,
                BottomEditorTool.START_TIME,
                BottomEditorTool.SPLIT,
                BottomEditorTool.LOCK,
                BottomEditorTool.SHOW_HIDE,
                BottomEditorTool.DUPLICATE,
                BottomEditorTool.DELETE
            )
            selectedAudio != null -> buildList {
                add(BottomEditorTool.PLAY_PAUSE_AUDIO)
                add(BottomEditorTool.VOLUME)
                add(BottomEditorTool.MUTE)
                if (!selectedAudio.isBgm) {
                    add(BottomEditorTool.VOICE_FX)
                    add(BottomEditorTool.VOICE_SYNC)
                }
                add(BottomEditorTool.TRIM)
                add(BottomEditorTool.FADE)
                add(BottomEditorTool.SPEED)
                add(BottomEditorTool.DURATION)
                add(BottomEditorTool.START_TIME)
                add(BottomEditorTool.LOCK)
                add(BottomEditorTool.SHOW_HIDE)
                add(BottomEditorTool.DUPLICATE)
                add(BottomEditorTool.DELETE)
            }
            else -> listOf(
                BottomEditorTool.ADD_CHROMA_PNG,
                BottomEditorTool.ADD_CHARACTER,
                BottomEditorTool.ADD_IMAGE,
                BottomEditorTool.ADD_VIDEO,
                BottomEditorTool.ADD_AUDIO,
                BottomEditorTool.ADD_TEXT,
                BottomEditorTool.ADD_BACKGROUND,
                BottomEditorTool.ADD_SHAPE,
                BottomEditorTool.ADD_PROPS,
                BottomEditorTool.STAGE_FX
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF10131E))
            .navigationBarsPadding()
    ) {
        // Docked Inline Parameter Tray (opens directly above the Bottom Horizontal Toolbar)
        if (activeTool != null) {
            HorizontalDivider(color = StudioBorder.copy(alpha = 0.7f), thickness = 1.dp)
            InlineBottomParameterTray(
                tool = activeTool!!,
                project = project,
                playheadSec = playheadSec,
                isChangingVoice = isChangingVoice,
                keyframeEditTarget = keyframeEditTarget,
                selectedShapeColor = selectedShapeColor,
                onSelectShapeColor = { selectedShapeColor = it },
                selectedSprite = selectedSprite,
                selectedChar = selectedChar,
                selectedVideo = selectedVideo,
                selectedProp = selectedProp,
                selectedShape = selectedShape,
                selectedScene = selectedScene,
                selectedText = selectedText,
                selectedAudio = selectedAudio,
                onCloseTray = { activeTool = null },
                onPickChromaPng = {
                    chromaPngLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onAddSampleChromaQueen = {
                    onAddSampleChromaQueen()
                    activeTool = null
                },
                onAddShape = { kind ->
                    onAddShape(kind, selectedShapeColor)
                    activeTool = null
                },
                onPickGalleryImage = { asBg ->
                    imagePickAsBg = asBg
                    galleryImageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onPickBgReplaceImage = {
                    replaceBgImageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onOpenSheet = { tab ->
                    activeTool = null
                    onOpenSheet(tab)
                },
                onTogglePlay = onTogglePlay,
                onMoveClip = onMoveClip,
                onResizeClipRight = onResizeClipRight,
                onFlipSelected = onFlipSelected,
                onBringFront = onBringFront,
                onSendBack = onSendBack,
                onRecordKeyframe = onRecordKeyframe,
                onClearKeyframes = onClearKeyframes,
                onToggleEditTarget = onToggleEditTarget,
                onUpdateSprite = onUpdateSprite,
                onUpdateCharacter = onUpdateCharacter,
                onUpdateVideo = onUpdateVideo,
                onUpdateShape = onUpdateShape,
                onUpdateProp = onUpdateProp,
                onUpdateSceneKeyframe = onUpdateSceneKeyframe,
                onUpdateTextOverlay = onUpdateTextOverlay,
                onUpdateAudioTrack = onUpdateAudioTrack,
                onApplyVoicePreset = onApplyVoicePreset,
                onSyncAudioWithCharacter = onSyncAudioWithCharacter,
                onSeekTo = onSeekTo,
                onJumpPrevKeyframe = onJumpPrevKeyframe,
                onJumpNextKeyframe = onJumpNextKeyframe,
                onDeleteKeyframeAtPlayhead = onDeleteKeyframeAtPlayhead,
                onToggleKeyframeParentAttach = onToggleKeyframeParentAttach,
                onAttachPropToCharacter = onAttachPropToCharacter,
                onSetSpriteRigMode = onSetSpriteRigMode,
                activeTransitionJunction = activeTransitionJunction,
                onApplyMiddleTransition = onApplyMiddleTransition,
                onTrimLeftToPlayhead = onTrimLeftToPlayhead,
                onTrimRightToPlayhead = onTrimRightToPlayhead
            )
        }

        HorizontalDivider(color = StudioBorder.copy(alpha = 0.8f), thickness = 1.dp)

        // Single-Row Smooth Horizontal Scrollable Bottom Editing Toolbar
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .background(Color(0xFF141827))
                .testTag("bottom_editor_toolbar"),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(visibleTools, key = { it.name }) { tool ->
                val isSelectedTool = activeTool == tool
                val (dynamicLabel, dynamicIcon, dynamicTint) = resolveDynamicToolAppearance(
                    tool = tool,
                    isPlaying = isPlaying,
                    selectedSprite = selectedSprite,
                    selectedChar = selectedChar,
                    selectedVideo = selectedVideo,
                    selectedProp = selectedProp,
                    selectedShape = selectedShape,
                    selectedScene = selectedScene,
                    selectedText = selectedText,
                    selectedAudio = selectedAudio
                )

                Surface(
                    color = if (isSelectedTool) dynamicTint.copy(alpha = 0.22f) else Color.Transparent,
                    shape = RoundedCornerShape(10.dp),
                    border = if (isSelectedTool) BorderStroke(1.dp, dynamicTint) else null,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 60.dp, minHeight = 52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            when (tool) {
                                // Direct sheet / media picker triggers
                                BottomEditorTool.ADD_CHARACTER -> onOpenSheet(StudioSheetTab.CHARACTERS)
                                BottomEditorTool.ADD_VIDEO -> videoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                                BottomEditorTool.ADD_AUDIO -> onOpenSheet(StudioSheetTab.AUDIO_TTS)
                                BottomEditorTool.ADD_TEXT -> onOpenSheet(StudioSheetTab.TEXT_OVERLAYS)
                                BottomEditorTool.ADD_BACKGROUND, BottomEditorTool.ADD_PROPS -> onOpenSheet(StudioSheetTab.SCENES_PROPS)
                                BottomEditorTool.STAGE_FX -> {
                                    activeTool = null
                                    onOpenStageFx()
                                }

                                // Direct instant edit actions (no tray needed)
                                BottomEditorTool.PLAY_PAUSE_AUDIO -> onTogglePlay()
                                BottomEditorTool.REPLACE_IMAGE -> replacePropImageLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                                BottomEditorTool.FLIP -> onFlipSelected()
                                BottomEditorTool.FLIP_V -> onFlipSelectedVertical()
                                BottomEditorTool.REVERSE -> {
                                    if (selectedVideo != null) {
                                        onUpdateVideo { it.copy(isReversed = !it.isReversed) }
                                    }
                                }
                                BottomEditorTool.MUTE -> {
                                    when {
                                        selectedAudio != null -> onToggleAudioMute(selectedAudio.id)
                                        selectedVideo != null -> onUpdateVideo { it.copy(isMuted = !it.isMuted) }
                                    }
                                }
                                BottomEditorTool.VOICE_ANIM -> {
                                    activeTool = null
                                    onOpenVoiceAnimDialog()
                                }
                                BottomEditorTool.FACE_RIG -> {
                                    activeTool = null
                                    onOpenFaceRigDialog()
                                }
                                BottomEditorTool.SPLIT -> onSplitAtPlayhead()
                                BottomEditorTool.LOCK -> selectedLayerId?.let(onToggleLock)
                                BottomEditorTool.SHOW_HIDE -> selectedLayerId?.let(onToggleVisibility)
                                BottomEditorTool.DUPLICATE -> onDuplicateSelected()
                                BottomEditorTool.INSPECTOR -> onOpenInspector()
                                BottomEditorTool.DELETE -> onDeleteSelected()

                                // Inline parameter tray tools (toggle cleanly)
                                else -> {
                                    activeTool = if (activeTool == tool) null else tool
                                }
                            }
                        }
                        .testTag("bottom_tool_${tool.name.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = dynamicIcon,
                            contentDescription = dynamicLabel,
                            tint = if (isSelectedTool) dynamicTint else dynamicTint.copy(alpha = 0.92f),
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = dynamicLabel,
                            fontSize = 10.sp,
                            fontWeight = if (isSelectedTool) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelectedTool) dynamicTint else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private data class DynamicToolAppearance(
    val label: String,
    val icon: ImageVector,
    val tint: Color
)

private fun resolveDynamicToolAppearance(
    tool: BottomEditorTool,
    isPlaying: Boolean,
    selectedSprite: SpriteCharacterLayer?,
    selectedChar: CharacterLayer?,
    selectedVideo: VideoLayer?,
    selectedProp: PropLayer?,
    selectedShape: ShapeLayer?,
    selectedScene: SceneKeyframe?,
    selectedText: TextOverlayItem?,
    selectedAudio: AudioTrackItem?
): DynamicToolAppearance {
    val isLocked = selectedSprite?.isLocked
        ?: selectedChar?.isLocked
        ?: selectedVideo?.isLocked
        ?: selectedProp?.isLocked
        ?: selectedShape?.isLocked
        ?: selectedScene?.isLocked
        ?: selectedText?.isLocked
        ?: selectedAudio?.isLocked
        ?: false
    val isVisible = selectedSprite?.isVisible
        ?: selectedChar?.isVisible
        ?: selectedVideo?.isVisible
        ?: selectedProp?.isVisible
        ?: selectedShape?.isVisible
        ?: selectedScene?.isVisible
        ?: selectedText?.isVisible
        ?: selectedAudio?.isVisible
        ?: true
    val isMuted = selectedAudio?.isMuted ?: selectedVideo?.isMuted ?: false

    return when (tool) {
        BottomEditorTool.EXPRESSION_HAND -> DynamicToolAppearance(
            label = if (selectedSprite != null) "Hand & Lip" else "Mood & Lip",
            icon = Icons.Default.RecordVoiceOver,
            tint = tool.accent
        )
        BottomEditorTool.PARENT_LINK -> DynamicToolAppearance(
            label = if (selectedProp != null) "Hold Hand" else "Hold / Link",
            icon = if (selectedProp != null) Icons.Default.AccessibilityNew else tool.icon,
            tint = if (selectedProp != null) EmeraldSuccess else tool.accent
        )
        BottomEditorTool.PLAY_PAUSE_AUDIO -> DynamicToolAppearance(
            label = if (isPlaying) "Pause" else "Play",
            icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            tint = tool.accent
        )
        BottomEditorTool.LOCK -> DynamicToolAppearance(
            label = if (isLocked) "Unlock" else "Lock",
            icon = if (isLocked) Icons.Default.LockOpen else Icons.Default.Lock,
            tint = if (isLocked) EmeraldSuccess else AmberTertiary
        )
        BottomEditorTool.SHOW_HIDE -> DynamicToolAppearance(
            label = if (isVisible) "Hide" else "Show",
            icon = if (isVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
            tint = if (isVisible) TextSecondary else EmeraldSuccess
        )
        BottomEditorTool.MUTE -> DynamicToolAppearance(
            label = if (isMuted) "Unmute" else "Mute",
            icon = if (isMuted) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
            tint = if (isMuted) EmeraldSuccess else AmberTertiary
        )
        BottomEditorTool.REVERSE -> DynamicToolAppearance(
            label = if (selectedVideo?.isReversed == true) "Rev ON" else "Reverse",
            icon = Icons.Default.Replay,
            tint = if (selectedVideo?.isReversed == true) EmeraldSuccess else CyanSecondary
        )
        else -> DynamicToolAppearance(tool.label, tool.icon, tool.accent)
    }
}

@Composable
private fun InlineBottomParameterTray(
    tool: BottomEditorTool,
    project: StudioProject,
    playheadSec: Float,
    isChangingVoice: Boolean,
    keyframeEditTarget: KeyframeEditTarget,
    selectedShapeColor: Long,
    onSelectShapeColor: (Long) -> Unit,
    selectedSprite: SpriteCharacterLayer?,
    selectedChar: CharacterLayer?,
    selectedVideo: VideoLayer?,
    selectedProp: PropLayer?,
    selectedShape: ShapeLayer?,
    selectedScene: SceneKeyframe?,
    selectedText: TextOverlayItem?,
    selectedAudio: AudioTrackItem?,
    onCloseTray: () -> Unit,
    onPickChromaPng: () -> Unit,
    onAddSampleChromaQueen: () -> Unit,
    onAddShape: (VectorShapeKind) -> Unit,
    onPickGalleryImage: (Boolean) -> Unit,
    onPickBgReplaceImage: () -> Unit,
    onOpenSheet: (StudioSheetTab) -> Unit,
    onTogglePlay: () -> Unit,
    onMoveClip: (String, Float) -> Unit,
    onResizeClipRight: (String, Float) -> Unit,
    onFlipSelected: () -> Unit,
    onBringFront: () -> Unit,
    onSendBack: () -> Unit,
    onRecordKeyframe: () -> Unit,
    onClearKeyframes: () -> Unit,
    onToggleEditTarget: (KeyframeEditTarget) -> Unit,
    onUpdateSprite: ((SpriteCharacterLayer) -> SpriteCharacterLayer) -> Unit,
    onUpdateCharacter: ((CharacterLayer) -> CharacterLayer) -> Unit,
    onUpdateVideo: ((VideoLayer) -> VideoLayer) -> Unit,
    onUpdateShape: ((ShapeLayer) -> ShapeLayer) -> Unit,
    onUpdateProp: ((PropLayer) -> PropLayer) -> Unit,
    onUpdateSceneKeyframe: (String, (SceneKeyframe) -> SceneKeyframe) -> Unit,
    onUpdateTextOverlay: (String, (TextOverlayItem) -> TextOverlayItem) -> Unit,
    onUpdateAudioTrack: (String, (AudioTrackItem) -> AudioTrackItem) -> Unit,
    onApplyVoicePreset: (String, VoiceChangerPreset) -> Unit,
    onSyncAudioWithCharacter: (String, String) -> Unit,
    onSeekTo: (Float) -> Unit,
    onJumpPrevKeyframe: () -> Unit,
    onJumpNextKeyframe: () -> Unit,
    onDeleteKeyframeAtPlayhead: () -> Unit,
    onToggleKeyframeParentAttach: () -> Unit,
    onAttachPropToCharacter: (String, String?, BoneAttachmentTarget) -> Unit,
    onSetSpriteRigMode: (String, PngRigMode) -> Unit,
    activeTransitionJunction: TransitionJunctionSelection?,
    onApplyMiddleTransition: (String, String, Boolean, SceneTransitionType, Float) -> Unit,
    onTrimLeftToPlayhead: () -> Unit,
    onTrimRightToPlayhead: () -> Unit
) {
    Surface(
        color = Color(0xFF191E2F),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bottom_inline_tray")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tool.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = tool.accent,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = onCloseTray,
                    modifier = Modifier.size(32.dp).testTag("close_inline_tray_btn")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close Panel", tint = TextSecondary, modifier = Modifier.size(18.dp))
                }
            }

            when (tool) {
                BottomEditorTool.ADD_CHROMA_PNG -> {
                    Button(
                        onClick = onPickChromaPng,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00D67D), contentColor = Color.Black),
                        modifier = Modifier.fillMaxWidth().height(46.dp).testTag("upload_chroma_png_btn")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Upload Chroma PNG Sheet", fontWeight = FontWeight.Bold)
                    }
                    Surface(
                        color = StudioSurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StudioBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onAddSampleChromaQueen)
                            .testTag("load_sample_queen_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.sample_chromatoons_queen),
                                contentDescription = "Rani Chroma Toons Sprite Sheet",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF0F121D))
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Rani (Chroma Sheet) • Built-in", style = MaterialTheme.typography.titleSmall, color = Color.White)
                                Text("19 Poses • Lip Sync • Tap to add", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                            }
                        }
                    }
                }

                BottomEditorTool.ADD_IMAGE -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onPickGalleryImage(false) },
                            colors = ButtonDefaults.buttonColors(containerColor = AmberTertiary, contentColor = Color.Black),
                            modifier = Modifier.weight(1f).height(46.dp).testTag("pick_overlay_image_btn")
                        ) {
                            Text("Stage Image", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onPickGalleryImage(true) },
                            modifier = Modifier.weight(1f).height(46.dp).testTag("pick_bg_image_btn")
                        ) {
                            Text("BG Photo Clip", maxLines = 1)
                        }
                    }
                }

                BottomEditorTool.ADD_SHAPE -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        toolbarPaletteColors.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex.toInt()))
                                    .border(
                                        width = if (selectedShapeColor == hex) 2.5.dp else 1.dp,
                                        color = if (selectedShapeColor == hex) EmeraldSuccess else StudioBorder,
                                        shape = CircleShape
                                    )
                                    .clickable { onSelectShapeColor(hex) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VectorShapeKind.entries.forEach { kind ->
                            Surface(
                                color = Color(0xFF212638),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, StudioBorder),
                                modifier = Modifier
                                    .size(width = 64.dp, height = 58.dp)
                                    .clickable { onAddShape(kind) }
                                    .testTag("add_shape_${kind.name}")
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    ToolbarShapeGlyph(
                                        kind = kind,
                                        color = Color(selectedShapeColor.toInt()),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(kind.label.substringBefore(' '), fontSize = 9.sp, color = TextSecondary, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                BottomEditorTool.POSE -> {
                    val curPose = selectedSprite?.pose ?: selectedChar?.pose
                    if (curPose != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CharacterPose.entries.forEach { pose ->
                                FilterChip(
                                    selected = curPose == pose,
                                    onClick = {
                                        val speak = when (pose) {
                                            CharacterPose.TALK -> true
                                            CharacterPose.STANDING -> false
                                            else -> null
                                        }
                                        if (selectedSprite != null) {
                                            onUpdateSprite { it.copy(pose = pose, isSpeaking = speak ?: it.isSpeaking) }
                                        } else {
                                            onUpdateCharacter { it.copy(pose = pose, isSpeaking = speak ?: it.isSpeaking) }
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
                    }
                }

                BottomEditorTool.EXPRESSION_HAND -> {
                    if (selectedSprite != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedSprite.isSpeaking,
                                onClick = { onUpdateSprite { it.copy(isSpeaking = !it.isSpeaking) } },
                                label = { Text(if (selectedSprite.isSpeaking) "Lip-Sync ON" else "Lip-Sync OFF") }
                            )
                            ChromaHandPose.entries.forEach { hp ->
                                FilterChip(
                                    selected = selectedSprite.handPose == hp,
                                    onClick = { onUpdateSprite { it.copy(handPose = hp) } },
                                    label = { Text(hp.label) }
                                )
                            }
                        }
                    } else if (selectedChar != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedChar.isSpeaking,
                                onClick = { onUpdateCharacter { it.copy(isSpeaking = !it.isSpeaking) } },
                                label = { Text(if (selectedChar.isSpeaking) "Lip-Sync ON" else "Lip-Sync OFF") }
                            )
                            CharacterEmotion.entries.forEach { em ->
                                FilterChip(
                                    selected = selectedChar.emotion == em,
                                    onClick = { onUpdateCharacter { it.copy(emotion = em) } },
                                    label = { Text(em.label) }
                                )
                            }
                        }
                    }
                }

                BottomEditorTool.KEYFRAMES -> {
                    val keyframes = (selectedSprite?.activityKeyframes
                        ?: selectedChar?.activityKeyframes
                        ?: selectedVideo?.activityKeyframes
                        ?: selectedProp?.activityKeyframes
                        ?: selectedShape?.activityKeyframes
                        ?: emptyList()).sortedBy { it.timeSec }
                    val atKey = keyframes.firstOrNull { kotlin.math.abs(it.timeSec - playheadSec) < 0.10f }
                    val activeKf = atKey ?: keyframes.minByOrNull { kotlin.math.abs(it.timeSec - playheadSec) }
                    val curCurve = activeKf?.easing ?: EasingCurve.LINEAR

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onJumpPrevKeyframe,
                            enabled = keyframes.any { it.timeSec < playheadSec - 0.04f },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(36.dp).testTag("kf_prev_btn")
                        ) {
                            Text("< Prev", fontSize = 11.sp)
                        }
                        Button(
                            onClick = onRecordKeyframe,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (atKey != null) CyanSecondary else AmberTertiary,
                                contentColor = Color.Black
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.weight(1f).height(36.dp).testTag("kf_add_update_btn")
                        ) {
                            Text(
                                text = if (atKey != null) "Update @ ${String.format("%.1fs", playheadSec)}" else "+ Key @ ${String.format("%.1fs", playheadSec)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onJumpNextKeyframe,
                            enabled = keyframes.any { it.timeSec > playheadSec + 0.04f },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(36.dp).testTag("kf_next_btn")
                        ) {
                            Text("Next >", fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = onDeleteKeyframeAtPlayhead,
                            enabled = keyframes.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(36.dp).testTag("kf_delete_btn")
                        ) {
                            Text("Del", fontSize = 11.sp, color = CrimsonError)
                        }
                    }

                    if (keyframes.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            keyframes.forEach { kf ->
                                val isCurrent = kotlin.math.abs(kf.timeSec - playheadSec) < 0.10f
                                FilterChip(
                                    selected = isCurrent,
                                    onClick = { onSeekTo(kf.timeSec) },
                                    label = { Text("${String.format("%.1fs", kf.timeSec)} (${kf.pose.label.take(4)})", fontSize = 10.sp) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EasingCurve.entries.forEach { curve ->
                            FilterChip(
                                selected = curCurve == curve,
                                onClick = {
                                    fun updateKfs(list: List<com.example.model.ActivityKeyframe>): List<com.example.model.ActivityKeyframe> {
                                        if (list.isEmpty()) return list
                                        val nearest = list.minByOrNull { kotlin.math.abs(it.timeSec - playheadSec) }?.timeSec ?: return list
                                        return list.map { if (it.timeSec == nearest) it.copy(easing = curve) else it }
                                    }
                                    when {
                                        selectedSprite != null -> onUpdateSprite { it.copy(smoothMotion = curve != EasingCurve.LINEAR, activityKeyframes = updateKfs(it.activityKeyframes)) }
                                        selectedChar != null -> onUpdateCharacter { it.copy(smoothMotion = curve != EasingCurve.LINEAR, activityKeyframes = updateKfs(it.activityKeyframes)) }
                                        selectedVideo != null -> onUpdateVideo { it.copy(smoothMotion = curve != EasingCurve.LINEAR, activityKeyframes = updateKfs(it.activityKeyframes)) }
                                        selectedProp != null -> onUpdateProp { it.copy(smoothMotion = curve != EasingCurve.LINEAR, activityKeyframes = updateKfs(it.activityKeyframes)) }
                                        selectedShape != null -> onUpdateShape { it.copy(smoothMotion = curve != EasingCurve.LINEAR, activityKeyframes = updateKfs(it.activityKeyframes)) }
                                    }
                                },
                                label = { Text(curve.label, fontSize = 10.sp) }
                            )
                        }
                        if (selectedProp != null && selectedProp.parentLink.parentLayerId != null) {
                            val attachedNow = activeKf?.parentAttached ?: true
                            FilterChip(
                                selected = attachedNow,
                                onClick = onToggleKeyframeParentAttach,
                                label = { Text(if (attachedNow) "Held" else "Dropped", fontSize = 10.sp) }
                            )
                        }
                        if (keyframes.isNotEmpty()) {
                            TextButton(
                                onClick = onClearKeyframes,
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Clear All", fontSize = 10.sp, color = CrimsonError)
                            }
                        }
                    }
                }

                BottomEditorTool.RIG_JOINTS -> {
                    if (selectedSprite != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(
                                        selected = selectedSprite.rigMode == PngRigMode.AUTO_CHROMA_SHEET,
                                        onClick = { onSetSpriteRigMode(selectedSprite.id, PngRigMode.AUTO_CHROMA_SHEET) },
                                        label = { Text("Chroma Sheet", fontSize = 10.sp) }
                                    )
                                    FilterChip(
                                        selected = selectedSprite.rigMode == PngRigMode.SINGLE_PNG_FACE_RIG,
                                        onClick = { onSetSpriteRigMode(selectedSprite.id, PngRigMode.SINGLE_PNG_FACE_RIG) },
                                        label = { Text("Single PNG", fontSize = 10.sp) }
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        onUpdateSprite {
                                            it.copy(
                                                headOffsetX = 0f, headOffsetY = 0f,
                                                armOffsetX = 0f, armOffsetY = 0f,
                                                legOffsetY = 0f, rigProportionScale = 1f
                                            )
                                        }
                                    },
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reset", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            CompactSlider("Head X", selectedSprite.headOffsetX, -0.35f..0.35f) { v ->
                                onUpdateSprite { it.copy(headOffsetX = v) }
                            }
                            CompactSlider("Head Y", selectedSprite.headOffsetY, -0.35f..0.35f) { v ->
                                onUpdateSprite { it.copy(headOffsetY = v) }
                            }
                            CompactSlider("Arm X", selectedSprite.armOffsetX, -0.35f..0.35f) { v ->
                                onUpdateSprite { it.copy(armOffsetX = v) }
                            }
                            CompactSlider("Arm Y", selectedSprite.armOffsetY, -0.35f..0.35f) { v ->
                                onUpdateSprite { it.copy(armOffsetY = v) }
                            }
                            CompactSlider("Leg Y", selectedSprite.legOffsetY, -0.35f..0.35f) { v ->
                                onUpdateSprite { it.copy(legOffsetY = v) }
                            }
                        }
                    }
                }

                BottomEditorTool.POSITION_MOVE -> {
                    val curX: Float
                    val curY: Float
                    when {
                        selectedSprite != null -> {
                            curX = if (keyframeEditTarget == KeyframeEditTarget.START_POS) selectedSprite.startX else selectedSprite.endX
                            curY = if (keyframeEditTarget == KeyframeEditTarget.START_POS) selectedSprite.startY else selectedSprite.endY
                        }
                        selectedChar != null -> {
                            curX = if (keyframeEditTarget == KeyframeEditTarget.START_POS) selectedChar.startX else selectedChar.endX
                            curY = if (keyframeEditTarget == KeyframeEditTarget.START_POS) selectedChar.startY else selectedChar.endY
                        }
                        selectedVideo != null -> {
                            curX = if (keyframeEditTarget == KeyframeEditTarget.START_POS) selectedVideo.startX else selectedVideo.endX
                            curY = if (keyframeEditTarget == KeyframeEditTarget.START_POS) selectedVideo.startY else selectedVideo.endY
                        }
                        selectedProp != null -> {
                            curX = if (keyframeEditTarget == KeyframeEditTarget.START_POS) selectedProp.startX else selectedProp.endX
                            curY = if (keyframeEditTarget == KeyframeEditTarget.START_POS) selectedProp.startY else selectedProp.endY
                        }
                        selectedShape != null -> {
                            curX = if (keyframeEditTarget == KeyframeEditTarget.START_POS) selectedShape.startX else selectedShape.endX
                            curY = if (keyframeEditTarget == KeyframeEditTarget.START_POS) selectedShape.startY else selectedShape.endY
                        }
                        selectedText != null -> {
                            curX = selectedText.posX ?: 0.5f
                            curY = selectedText.posY ?: 0.82f
                        }
                        else -> {
                            curX = 0.5f; curY = 0.5f
                        }
                    }

                    fun applyPos(nx: Float, ny: Float) {
                        val isStart = keyframeEditTarget == KeyframeEditTarget.START_POS
                        when {
                            selectedSprite != null -> onUpdateSprite {
                                val linked = kotlin.math.abs(it.startX - it.endX) < 0.005f && kotlin.math.abs(it.startY - it.endY) < 0.005f
                                if (linked) it.copy(startX = nx, startY = ny, endX = nx, endY = ny)
                                else if (isStart) it.copy(startX = nx, startY = ny)
                                else it.copy(endX = nx, endY = ny)
                            }
                            selectedChar != null -> onUpdateCharacter {
                                val linked = kotlin.math.abs(it.startX - it.endX) < 0.005f && kotlin.math.abs(it.startY - it.endY) < 0.005f
                                if (linked) it.copy(startX = nx, startY = ny, endX = nx, endY = ny)
                                else if (isStart) it.copy(startX = nx, startY = ny)
                                else it.copy(endX = nx, endY = ny)
                            }
                            selectedVideo != null -> onUpdateVideo {
                                val linked = kotlin.math.abs(it.startX - it.endX) < 0.005f && kotlin.math.abs(it.startY - it.endY) < 0.005f
                                if (linked) it.copy(startX = nx, startY = ny, endX = nx, endY = ny)
                                else if (isStart) it.copy(startX = nx, startY = ny)
                                else it.copy(endX = nx, endY = ny)
                            }
                            selectedProp != null -> onUpdateProp {
                                val linked = kotlin.math.abs(it.startX - it.endX) < 0.005f && kotlin.math.abs(it.startY - it.endY) < 0.005f
                                if (linked) it.copy(startX = nx, startY = ny, endX = nx, endY = ny)
                                else if (isStart) it.copy(startX = nx, startY = ny)
                                else it.copy(endX = nx, endY = ny)
                            }
                            selectedShape != null -> onUpdateShape {
                                val linked = kotlin.math.abs(it.startX - it.endX) < 0.005f && kotlin.math.abs(it.startY - it.endY) < 0.005f
                                if (linked) it.copy(startX = nx, startY = ny, endX = nx, endY = ny)
                                else if (isStart) it.copy(startX = nx, startY = ny)
                                else it.copy(endX = nx, endY = ny)
                            }
                            selectedText != null -> onUpdateTextOverlay(selectedText.id) {
                                it.copy(posX = nx, posY = ny)
                            }
                        }
                    }

                    if (selectedText == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = keyframeEditTarget == KeyframeEditTarget.START_POS,
                                onClick = { onToggleEditTarget(KeyframeEditTarget.START_POS) },
                                label = { Text("Start Pos") }
                            )
                            FilterChip(
                                selected = keyframeEditTarget == KeyframeEditTarget.END_POS,
                                onClick = { onToggleEditTarget(KeyframeEditTarget.END_POS) },
                                label = { Text("End Pos") }
                            )
                            FilterChip(
                                selected = false,
                                onClick = onRecordKeyframe,
                                label = { Text("+Keyframe @ ${String.format("%.1fs", playheadSec)}") }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { applyPos(0.5f, 0.55f) },
                                label = { Text("Center") }
                            )
                        }
                    }
                    CompactSlider("X ${(curX * 100).toInt()}%", curX, 0.05f..0.95f) { applyPos(it, curY) }
                    CompactSlider("Y ${(curY * 100).toInt()}%", curY, 0.05f..0.95f) { applyPos(curX, it) }
                }

                BottomEditorTool.SCALE -> {
                    val scaleVal = selectedSprite?.scale
                        ?: selectedChar?.scale
                        ?: selectedVideo?.scale
                        ?: selectedProp?.scale
                        ?: selectedShape?.scale
                        ?: selectedText?.scale
                        ?: 1f
                    CompactSlider("Scale ${String.format("%.2fx", scaleVal)}", scaleVal, 0.25f..3.0f) { sc ->
                        when {
                            selectedSprite != null -> onUpdateSprite { it.copy(scale = sc) }
                            selectedChar != null -> onUpdateCharacter { it.copy(scale = sc) }
                            selectedVideo != null -> onUpdateVideo { it.copy(scale = sc) }
                            selectedProp != null -> onUpdateProp { it.copy(scale = sc) }
                            selectedShape != null -> onUpdateShape { it.copy(scale = sc) }
                            selectedText != null -> onUpdateTextOverlay(selectedText.id) { it.copy(scale = sc) }
                        }
                    }
                }

                BottomEditorTool.ROTATION -> {
                    val rot = selectedSprite?.rotationDeg
                        ?: selectedChar?.rotationDeg
                        ?: selectedVideo?.rotationDeg
                        ?: selectedProp?.rotationDeg
                        ?: selectedShape?.rotationDeg
                        ?: selectedText?.rotationDeg
                        ?: 0f
                    CompactSlider("Rotate ${rot.toInt()}°", rot, -180f..180f) { deg ->
                        when {
                            selectedSprite != null -> onUpdateSprite { it.copy(rotationDeg = deg) }
                            selectedChar != null -> onUpdateCharacter { it.copy(rotationDeg = deg) }
                            selectedVideo != null -> onUpdateVideo { it.copy(rotationDeg = deg) }
                            selectedProp != null -> onUpdateProp { it.copy(rotationDeg = deg) }
                            selectedShape != null -> onUpdateShape { it.copy(rotationDeg = deg) }
                            selectedText != null -> onUpdateTextOverlay(selectedText.id) { it.copy(rotationDeg = deg) }
                        }
                    }
                }

                BottomEditorTool.SPEED -> {
                    val spd = selectedSprite?.speed
                        ?: selectedChar?.speed
                        ?: selectedVideo?.speed
                        ?: selectedAudio?.speed
                        ?: 1f
                    CompactSlider("Speed ${String.format("%.2fx", spd)}", spd, 0.25f..3.0f) { v ->
                        when {
                            selectedSprite != null -> onUpdateSprite { it.copy(speed = v) }
                            selectedChar != null -> onUpdateCharacter { it.copy(speed = v) }
                            selectedVideo != null -> onUpdateVideo { it.copy(speed = v) }
                            selectedAudio != null -> onUpdateAudioTrack(selectedAudio.id) { it.copy(speed = v) }
                        }
                    }
                }

                BottomEditorTool.ANIMATION -> {
                    val curAnim = selectedSprite?.animation
                        ?: selectedChar?.animation
                        ?: selectedVideo?.animation
                        ?: selectedProp?.animation
                        ?: selectedShape?.animation
                        ?: selectedText?.animation
                        ?: LayerAnimationType.NONE
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LayerAnimationType.entries.forEach { anim ->
                            FilterChip(
                                selected = curAnim == anim,
                                onClick = {
                                    when {
                                        selectedSprite != null -> onUpdateSprite { it.copy(animation = anim) }
                                        selectedChar != null -> onUpdateCharacter { it.copy(animation = anim) }
                                        selectedVideo != null -> onUpdateVideo { it.copy(animation = anim) }
                                        selectedProp != null -> onUpdateProp { it.copy(animation = anim) }
                                        selectedShape != null -> onUpdateShape { it.copy(animation = anim) }
                                        selectedText != null -> onUpdateTextOverlay(selectedText.id) { it.copy(animation = anim) }
                                    }
                                },
                                label = { Text(anim.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                BottomEditorTool.OPACITY -> {
                    val op = selectedSprite?.opacity
                        ?: selectedChar?.opacity
                        ?: selectedVideo?.opacity
                        ?: selectedProp?.opacity
                        ?: selectedShape?.opacity
                        ?: selectedText?.opacity
                        ?: 1f
                    CompactSlider("Opacity ${(op * 100).toInt()}%", op, 0.05f..1f) { v ->
                        when {
                            selectedSprite != null -> onUpdateSprite { it.copy(opacity = v) }
                            selectedChar != null -> onUpdateCharacter { it.copy(opacity = v) }
                            selectedVideo != null -> onUpdateVideo { it.copy(opacity = v) }
                            selectedProp != null -> onUpdateProp { it.copy(opacity = v) }
                            selectedShape != null -> onUpdateShape { it.copy(opacity = v) }
                            selectedText != null -> onUpdateTextOverlay(selectedText.id) { it.copy(opacity = v) }
                        }
                    }
                }

                BottomEditorTool.COLOR_FILL -> {
                    if (selectedShape != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            toolbarPaletteColors.forEach { hex ->
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex.toInt()))
                                        .border(
                                            width = if (selectedShape.fillColorHex == hex) 2.5.dp else 1.dp,
                                            color = if (selectedShape.fillColorHex == hex) EmeraldSuccess else StudioBorder,
                                            shape = CircleShape
                                        )
                                        .clickable { onUpdateShape { it.copy(fillColorHex = hex) } }
                                )
                            }
                        }
                    }
                }

                BottomEditorTool.CROP -> {
                    val cL = selectedVideo?.cropLeft ?: selectedProp?.cropLeft ?: 0f
                    val cT = selectedVideo?.cropTop ?: selectedProp?.cropTop ?: 0f
                    val cR = selectedVideo?.cropRight ?: selectedProp?.cropRight ?: 1f
                    val cB = selectedVideo?.cropBottom ?: selectedProp?.cropBottom ?: 1f
                    fun applyCrop(l: Float, t: Float, r: Float, b: Float) {
                        val cl = l.coerceIn(0f, r - 0.1f)
                        val ct = t.coerceIn(0f, b - 0.1f)
                        val cr = r.coerceIn(cl + 0.1f, 1f)
                        val cb = b.coerceIn(ct + 0.1f, 1f)
                        if (selectedVideo != null) {
                            onUpdateVideo { it.copy(cropLeft = cl, cropTop = ct, cropRight = cr, cropBottom = cb) }
                        } else if (selectedProp != null) {
                            onUpdateProp { it.copy(cropLeft = cl, cropTop = ct, cropRight = cr, cropBottom = cb) }
                        }
                    }
                    CompactSlider("Left ${(cL * 100).toInt()}%", cL, 0f..0.8f) { applyCrop(it, cT, cR, cB) }
                    CompactSlider("Right ${(cR * 100).toInt()}%", cR, 0.2f..1f) { applyCrop(cL, cT, it, cB) }
                    CompactSlider("Top ${(cT * 100).toInt()}%", cT, 0f..0.8f) { applyCrop(cL, it, cR, cB) }
                    CompactSlider("Bottom ${(cB * 100).toInt()}%", cB, 0.2f..1f) { applyCrop(cL, cT, cR, it) }
                }

                BottomEditorTool.TRIM -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onTrimLeftToPlayhead,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.weight(1f).height(34.dp).testTag("trim_left_playhead_btn")
                        ) {
                            Text("|← Trim Left", fontSize = 11.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onTrimRightToPlayhead,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.weight(1f).height(34.dp).testTag("trim_right_playhead_btn")
                        ) {
                            Text("Trim Right →|", fontSize = 11.sp, maxLines = 1)
                        }
                    }
                    if (selectedVideo != null) {
                        val maxSrc = selectedVideo.sourceDurationSec.coerceAtLeast(1f)
                        CompactSlider("Source Trim Start ${String.format("%.1fs", selectedVideo.trimStartSec)}", selectedVideo.trimStartSec, 0f..(maxSrc - 0.4f).coerceAtLeast(0.1f)) { ts ->
                            onUpdateVideo { it.copy(trimStartSec = ts.coerceAtMost(it.trimEndSec - 0.3f)) }
                        }
                        CompactSlider("Source Trim End ${String.format("%.1fs", selectedVideo.trimEndSec)}", selectedVideo.trimEndSec.coerceIn(0.4f, maxSrc), 0.4f..maxSrc) { te ->
                            onUpdateVideo { it.copy(trimEndSec = te.coerceAtLeast(it.trimStartSec + 0.3f)) }
                        }
                    } else if (selectedAudio != null) {
                        CompactSlider("Trim Start ${String.format("%.1fs", selectedAudio.trimStartSec)}", selectedAudio.trimStartSec, 0f..30f) { ts ->
                            onUpdateAudioTrack(selectedAudio.id) { it.copy(trimStartSec = ts) }
                        }
                    }
                }

                BottomEditorTool.FADE -> {
                    if (selectedAudio != null) {
                        val maxFade = (selectedAudio.durationSec * 0.45f).coerceIn(0.5f, 5f)
                        CompactSlider("Fade In ${String.format("%.1fs", selectedAudio.fadeInSec)}", selectedAudio.fadeInSec, 0f..maxFade) { fi ->
                            onUpdateAudioTrack(selectedAudio.id) { it.copy(fadeInSec = fi) }
                        }
                        CompactSlider("Fade Out ${String.format("%.1fs", selectedAudio.fadeOutSec)}", selectedAudio.fadeOutSec, 0f..maxFade) { fo ->
                            onUpdateAudioTrack(selectedAudio.id) { it.copy(fadeOutSec = fo) }
                        }
                    }
                }

                BottomEditorTool.VOLUME -> {
                    val vol = selectedAudio?.volume ?: selectedVideo?.volume ?: 1f
                    CompactSlider("Volume ${(vol * 100).toInt()}%", vol, 0f..1.2f) { v ->
                        when {
                            selectedAudio != null -> onUpdateAudioTrack(selectedAudio.id) { it.copy(volume = v, isMuted = v < 0.01f) }
                            selectedVideo != null -> onUpdateVideo { it.copy(volume = v, isMuted = v < 0.01f) }
                        }
                    }
                }

                BottomEditorTool.VOICE_FX -> {
                    if (selectedAudio != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            VoiceChangerPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = selectedAudio.voicePreset == preset,
                                    enabled = !isChangingVoice,
                                    onClick = { onApplyVoicePreset(selectedAudio.id, preset) },
                                    label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }

                BottomEditorTool.VOICE_SYNC -> {
                    if (selectedAudio != null) {
                        val chars = project.spriteCharacters.map { it.id to it.name } +
                            project.characters.map { it.id to it.name }
                        if (chars.isEmpty()) {
                            Text("Add a character first to sync lip-sync!", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                chars.forEach { (cid, cname) ->
                                    FilterChip(
                                        selected = selectedAudio.syncedCharacterId == cid,
                                        onClick = { onSyncAudioWithCharacter(selectedAudio.id, cid) },
                                        label = { Text(cname, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }
                }

                BottomEditorTool.EDIT_PRIMARY -> {
                    if (selectedText != null) {
                        OutlinedTextField(
                            value = selectedText.text,
                            onValueChange = { txt -> onUpdateTextOverlay(selectedText.id) { it.copy(text = txt) } },
                            label = { Text("Caption / Text") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TextTrackType.entries.forEach { tt ->
                                FilterChip(
                                    selected = selectedText.trackType == tt,
                                    onClick = { onUpdateTextOverlay(selectedText.id) { it.copy(trackType = tt) } },
                                    label = { Text(tt.label.substringBefore(' '), style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }

                BottomEditorTool.FONT -> {
                    if (selectedText != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TextFontFamily.entries.forEach { ff ->
                                FilterChip(
                                    selected = selectedText.fontFamily == ff,
                                    onClick = { onUpdateTextOverlay(selectedText.id) { it.copy(fontFamily = ff) } },
                                    label = { Text(ff.label) }
                                )
                            }
                        }
                    }
                }

                BottomEditorTool.FONT_SIZE -> {
                    if (selectedText != null) {
                        CompactSlider("Font ${selectedText.fontSizeSp.toInt()}sp", selectedText.fontSizeSp, 10f..48f) { sz ->
                            onUpdateTextOverlay(selectedText.id) { it.copy(fontSizeSp = sz) }
                        }
                    }
                }

                BottomEditorTool.TEXT_COLOR -> {
                    if (selectedText != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            toolbarPaletteColors.forEach { hex ->
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex.toInt()))
                                        .border(
                                            width = if (selectedText.textColorHex == hex) 2.5.dp else 1.dp,
                                            color = if (selectedText.textColorHex == hex) EmeraldSuccess else StudioBorder,
                                            shape = CircleShape
                                        )
                                        .clickable { onUpdateTextOverlay(selectedText.id) { it.copy(textColorHex = hex) } }
                                )
                            }
                        }
                    }
                }

                BottomEditorTool.TEXT_BG -> {
                    if (selectedText != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Show Label Background Pill", style = MaterialTheme.typography.labelMedium, color = Color.White)
                            Switch(
                                checked = selectedText.hasBackground,
                                onCheckedChange = { hb -> onUpdateTextOverlay(selectedText.id) { it.copy(hasBackground = hb) } }
                            )
                        }
                    }
                }

                BottomEditorTool.REPLACE_BG -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onOpenSheet(StudioSheetTab.SCENES_PROPS) },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = Color.Black),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("18 Vector Scenes", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onPickBgReplaceImage,
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("Pick Photo BG", maxLines = 1)
                        }
                    }
                }

                BottomEditorTool.DURATION -> {
                    val clipId = selectedSprite?.id
                        ?: selectedChar?.id
                        ?: selectedVideo?.id
                        ?: selectedProp?.id
                        ?: selectedShape?.id
                        ?: selectedScene?.id
                        ?: selectedText?.id
                        ?: selectedAudio?.id
                    val start = selectedSprite?.startTimeSec
                        ?: selectedChar?.startTimeSec
                        ?: selectedVideo?.startTimeSec
                        ?: selectedProp?.startTimeSec
                        ?: selectedShape?.startTimeSec
                        ?: selectedScene?.timestampSec
                        ?: selectedText?.startTimeSec
                        ?: selectedAudio?.startTimeSec
                        ?: 0f
                    val end = selectedSprite?.endTimeSec
                        ?: selectedChar?.endTimeSec
                        ?: selectedVideo?.endTimeSec
                        ?: selectedProp?.endTimeSec
                        ?: selectedShape?.endTimeSec
                        ?: selectedScene?.let { it.timestampSec + it.durationSec }
                        ?: selectedText?.endTimeSec
                        ?: selectedAudio?.let { it.startTimeSec + it.durationSec }
                        ?: 5f
                    val curDur = (end - start).coerceAtLeast(0.5f)
                    if (clipId != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onTrimLeftToPlayhead,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.weight(1f).height(34.dp).testTag("dur_trim_left_btn")
                            ) {
                                Text("|← Trim Left", fontSize = 11.sp, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onTrimRightToPlayhead,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.weight(1f).height(34.dp).testTag("dur_trim_right_btn")
                            ) {
                                Text("Trim Right →|", fontSize = 11.sp, maxLines = 1)
                            }
                        }
                        CompactSlider("Clip Duration: ${String.format("%.1fs", curDur)}", curDur, 0.5f..180f) { newDur ->
                            onResizeClipRight(clipId, start + newDur)
                        }
                    }
                }

                BottomEditorTool.START_TIME -> {
                    val clipId = selectedSprite?.id
                        ?: selectedChar?.id
                        ?: selectedVideo?.id
                        ?: selectedProp?.id
                        ?: selectedShape?.id
                        ?: selectedScene?.id
                        ?: selectedText?.id
                        ?: selectedAudio?.id
                    val start = selectedSprite?.startTimeSec
                        ?: selectedChar?.startTimeSec
                        ?: selectedVideo?.startTimeSec
                        ?: selectedProp?.startTimeSec
                        ?: selectedShape?.startTimeSec
                        ?: selectedScene?.timestampSec
                        ?: selectedText?.startTimeSec
                        ?: selectedAudio?.startTimeSec
                        ?: 0f
                    if (clipId != null) {
                        val maxRange = maxOf(project.durationSec, start + 10f).coerceAtLeast(10f)
                        CompactSlider("Start Time: ${String.format("%.1fs", start)}", start, 0f..maxRange) { ns ->
                            onMoveClip(clipId, ns)
                        }
                    }
                }

                BottomEditorTool.Z_ORDER -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onBringFront, modifier = Modifier.weight(1f).height(40.dp)) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Front")
                        }
                        OutlinedButton(onClick = onSendBack, modifier = Modifier.weight(1f).height(40.dp)) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Back")
                        }
                        OutlinedButton(onClick = onClearKeyframes, modifier = Modifier.weight(1f).height(40.dp)) {
                            Text("Clear Keys", color = CrimsonError)
                        }
                    }
                }

                BottomEditorTool.PARENT_LINK -> {
                    val selfId = selectedSprite?.id ?: selectedChar?.id ?: selectedProp?.id
                    val curLink = selectedSprite?.parentLink ?: selectedChar?.parentLink ?: selectedProp?.parentLink
                    val isCharTarget = selectedSprite != null || selectedChar != null
                    if (selfId != null && curLink != null) {
                        val candidates = if (isCharTarget) {
                            project.props.map { it.id to it.name }
                        } else {
                            project.spriteCharacters.map { it.id to it.name } + project.characters.map { it.id to it.name }
                        }
                        val allowedTargets = if (isCharTarget) {
                            listOf(BoneAttachmentTarget.VEHICLE_SEAT)
                        } else {
                            BoneAttachmentTarget.entries.filter { it != BoneAttachmentTarget.NONE && it != BoneAttachmentTarget.VEHICLE_SEAT }
                        }
                        fun applyLink(link: ParentLinkConfig) {
                            when {
                                selectedSprite != null -> onUpdateSprite { it.copy(parentLink = link) }
                                selectedChar != null -> onUpdateCharacter { it.copy(parentLink = link) }
                                selectedProp != null -> onUpdateProp { it.copy(parentLink = link) }
                            }
                        }
                        if (candidates.isEmpty()) {
                            Text(
                                if (isCharTarget) "Add a prop first" else "Add a character first",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        } else if (!isCharTarget && selectedProp != null) {
                            // Prop -> Hold in Character's Hand / Head / Body
                            val targetCharId = curLink.parentLayerId ?: candidates.first().first
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = curLink.parentLayerId == null,
                                    onClick = { onAttachPropToCharacter(selectedProp.id, null, BoneAttachmentTarget.NONE) },
                                    label = { Text("Free") }
                                )
                                candidates.forEach { (cid, cname) ->
                                    FilterChip(
                                        selected = curLink.parentLayerId == cid,
                                        onClick = {
                                            val tgt = if (curLink.targetBone == BoneAttachmentTarget.NONE) BoneAttachmentTarget.RIGHT_HAND else curLink.targetBone
                                            onAttachPropToCharacter(selectedProp.id, cid, tgt)
                                        },
                                        label = { Text(cname.take(14)) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                allowedTargets.forEach { tgt ->
                                    FilterChip(
                                        selected = curLink.parentLayerId != null && curLink.targetBone == tgt,
                                        onClick = { onAttachPropToCharacter(selectedProp.id, targetCharId, tgt) },
                                        label = { Text(tgt.label) }
                                    )
                                }
                                if (curLink.parentLayerId != null) {
                                    TextButton(
                                        onClick = {
                                            applyLink(curLink.copy(offsetXNorm = 0f, offsetYNorm = 0f, rotationOffsetDeg = 0f, scaleMul = 1f))
                                        },
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Text("Reset Grip", fontSize = 10.sp)
                                    }
                                }
                            }
                            if (curLink.parentLayerId != null) {
                                CompactSlider("Angle ${curLink.rotationOffsetDeg.toInt()}°", curLink.rotationOffsetDeg, -180f..180f) {
                                    applyLink(curLink.copy(rotationOffsetDeg = it))
                                }
                                CompactSlider("Grip Size ${String.format("%.2fx", curLink.scaleMul)}", curLink.scaleMul, 0.35f..2.0f) {
                                    applyLink(curLink.copy(scaleMul = it))
                                }
                                CompactSlider("Offset X ${(curLink.offsetXNorm * 100).toInt()}%", curLink.offsetXNorm, -0.35f..0.35f) {
                                    applyLink(curLink.copy(offsetXNorm = it))
                                }
                                CompactSlider("Offset Y ${(curLink.offsetYNorm * 100).toInt()}%", curLink.offsetYNorm, -0.35f..0.35f) {
                                    applyLink(curLink.copy(offsetYNorm = it))
                                }
                            }
                        } else {
                            // Character -> 1-tap assign any stage Prop to this Character's Left/Right Hand, plus Vehicle Seat
                            val heldProps = project.props
                            if (heldProps.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    heldProps.forEach { pr ->
                                        val isHeldByMe = pr.parentLink.parentLayerId == selfId
                                        val isLeft = isHeldByMe && pr.parentLink.targetBone == BoneAttachmentTarget.LEFT_HAND
                                        val isRight = isHeldByMe && pr.parentLink.targetBone == BoneAttachmentTarget.RIGHT_HAND
                                        FilterChip(
                                            selected = isRight,
                                            onClick = {
                                                onAttachPropToCharacter(
                                                    pr.id,
                                                    if (isRight) null else selfId,
                                                    if (isRight) BoneAttachmentTarget.NONE else BoneAttachmentTarget.RIGHT_HAND
                                                )
                                            },
                                            label = { Text("${pr.name.take(10)} • R Hand", fontSize = 10.sp) }
                                        )
                                        FilterChip(
                                            selected = isLeft,
                                            onClick = {
                                                onAttachPropToCharacter(
                                                    pr.id,
                                                    if (isLeft) null else selfId,
                                                    if (isLeft) BoneAttachmentTarget.NONE else BoneAttachmentTarget.LEFT_HAND
                                                )
                                            },
                                            label = { Text("${pr.name.take(10)} • L Hand", fontSize = 10.sp) }
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = curLink.parentLayerId == null,
                                    onClick = { applyLink(ParentLinkConfig()) },
                                    label = { Text("No Seat") }
                                )
                                candidates.forEach { (cid, cname) ->
                                    FilterChip(
                                        selected = curLink.parentLayerId == cid,
                                        onClick = {
                                            applyLink(curLink.copy(parentLayerId = cid, targetBone = BoneAttachmentTarget.VEHICLE_SEAT))
                                        },
                                        label = { Text("Seat: ${cname.take(12)}") }
                                    )
                                }
                            }
                            if (curLink.parentLayerId != null) {
                                CompactSlider("Seat X ${(curLink.offsetXNorm * 100).toInt()}%", curLink.offsetXNorm, -0.25f..0.25f) {
                                    applyLink(curLink.copy(offsetXNorm = it))
                                }
                                CompactSlider("Seat Y ${(curLink.offsetYNorm * 100).toInt()}%", curLink.offsetYNorm, -0.25f..0.25f) {
                                    applyLink(curLink.copy(offsetYNorm = it))
                                }
                            }
                        }
                    }
                }

                BottomEditorTool.EASING -> {
                    val keyframes = selectedSprite?.activityKeyframes
                        ?: selectedChar?.activityKeyframes
                        ?: selectedVideo?.activityKeyframes
                        ?: selectedProp?.activityKeyframes
                        ?: selectedShape?.activityKeyframes
                        ?: emptyList()
                    val activeKf = keyframes.minByOrNull { kotlin.math.abs(it.timeSec - playheadSec) }
                    val curCurve = activeKf?.easing ?: EasingCurve.LINEAR
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EasingCurve.entries.forEach { curve ->
                            FilterChip(
                                selected = curCurve == curve,
                                onClick = {
                                    fun updateKfs(list: List<com.example.model.ActivityKeyframe>): List<com.example.model.ActivityKeyframe> {
                                        if (list.isEmpty()) return list
                                        val nearest = list.minByOrNull { kotlin.math.abs(it.timeSec - playheadSec) }?.timeSec ?: return list
                                        return list.map { if (it.timeSec == nearest) it.copy(easing = curve) else it }
                                    }
                                    when {
                                        selectedSprite != null -> onUpdateSprite { it.copy(smoothMotion = curve != EasingCurve.LINEAR, activityKeyframes = updateKfs(it.activityKeyframes)) }
                                        selectedChar != null -> onUpdateCharacter { it.copy(smoothMotion = curve != EasingCurve.LINEAR, activityKeyframes = updateKfs(it.activityKeyframes)) }
                                        selectedVideo != null -> onUpdateVideo { it.copy(smoothMotion = curve != EasingCurve.LINEAR, activityKeyframes = updateKfs(it.activityKeyframes)) }
                                        selectedProp != null -> onUpdateProp { it.copy(smoothMotion = curve != EasingCurve.LINEAR, activityKeyframes = updateKfs(it.activityKeyframes)) }
                                        selectedShape != null -> onUpdateShape { it.copy(smoothMotion = curve != EasingCurve.LINEAR, activityKeyframes = updateKfs(it.activityKeyframes)) }
                                    }
                                },
                                label = { Text(curve.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                BottomEditorTool.TRANSITION -> {
                    if (selectedScene != null) {
                        val junction = activeTransitionJunction?.takeIf {
                            it.isBackground && it.rightClipId == selectedScene.id
                        } ?: remember(project.sceneKeyframes, selectedScene.id) {
                            val sorted = project.sceneKeyframes.sortedBy { it.timestampSec }
                            val idx = sorted.indexOfFirst { it.id == selectedScene.id }
                            if (idx > 0 && abs((sorted[idx - 1].timestampSec + sorted[idx - 1].durationSec) - selectedScene.timestampSec) <= 0.45f) {
                                TransitionJunctionSelection(sorted[idx - 1].id, selectedScene.id, isBackground = true)
                            } else null
                        }
                        if (junction != null) {
                            Text(
                                text = "Middle Junction (BG Cut)",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SceneTransitionType.entries.forEach { tr ->
                                FilterChip(
                                    selected = selectedScene.transition == tr,
                                    onClick = {
                                        if (junction != null) {
                                            onApplyMiddleTransition(junction.leftClipId, junction.rightClipId, true, tr, selectedScene.transitionDurationSec)
                                        } else {
                                            onUpdateSceneKeyframe(selectedScene.id) { it.copy(transition = tr) }
                                        }
                                    },
                                    label = { Text(tr.label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("tr_chip_${tr.name.lowercase()}")
                                )
                            }
                        }
                        CompactSlider("Duration ${String.format("%.2fs", selectedScene.transitionDurationSec)}", selectedScene.transitionDurationSec, 0.15f..2.0f) { d ->
                            if (junction != null) {
                                onApplyMiddleTransition(junction.leftClipId, junction.rightClipId, true, selectedScene.transition, d)
                            } else {
                                onUpdateSceneKeyframe(selectedScene.id) { sc -> sc.copy(transitionDurationSec = d) }
                            }
                        }
                        CompactSlider("Parallax ${String.format("%.1fx", selectedScene.parallaxFactor)}", selectedScene.parallaxFactor, 0f..1.5f) {
                            onUpdateSceneKeyframe(selectedScene.id) { sc -> sc.copy(parallaxFactor = it) }
                        }
                    } else {
                        val fgId = selectedSprite?.id ?: selectedChar?.id ?: selectedVideo?.id ?: selectedProp?.id ?: selectedShape?.id ?: selectedText?.id
                        val curIn = selectedSprite?.inTransition ?: selectedChar?.inTransition ?: selectedVideo?.inTransition ?: selectedProp?.inTransition ?: selectedShape?.inTransition ?: selectedText?.inTransition ?: SceneTransitionType.NONE
                        val curOut = selectedSprite?.outTransition ?: selectedChar?.outTransition ?: selectedVideo?.outTransition ?: selectedProp?.outTransition ?: selectedShape?.outTransition ?: selectedText?.outTransition ?: SceneTransitionType.NONE
                        val curDur = selectedSprite?.transitionDurationSec ?: selectedChar?.transitionDurationSec ?: selectedVideo?.transitionDurationSec ?: selectedProp?.transitionDurationSec ?: selectedShape?.transitionDurationSec ?: selectedText?.transitionDurationSec ?: 0.5f

                        val fgJunction = activeTransitionJunction?.takeIf { !it.isBackground && (it.rightClipId == fgId || it.leftClipId == fgId) }
                            ?: remember(project, fgId) {
                                fun findAdjacent(spans: List<Triple<String, Float, Float>>): TransitionJunctionSelection? {
                                    val sorted = spans.sortedBy { it.second }
                                    val idx = sorted.indexOfFirst { it.first == fgId }
                                    if (idx > 0 && abs(sorted[idx].second - sorted[idx - 1].third) <= 0.45f) {
                                        return TransitionJunctionSelection(sorted[idx - 1].first, sorted[idx].first, isBackground = false)
                                    }
                                    if (idx in 0 until sorted.lastIndex && abs(sorted[idx + 1].second - sorted[idx].third) <= 0.45f) {
                                        return TransitionJunctionSelection(sorted[idx].first, sorted[idx + 1].first, isBackground = false)
                                    }
                                    return null
                                }
                                when {
                                    selectedSprite != null -> findAdjacent(project.spriteCharacters.map { Triple(it.id, it.startTimeSec, it.endTimeSec) })
                                    selectedChar != null -> findAdjacent(project.characters.map { Triple(it.id, it.startTimeSec, it.endTimeSec) })
                                    selectedVideo != null -> findAdjacent(project.videos.map { Triple(it.id, it.startTimeSec, it.endTimeSec) })
                                    selectedProp != null -> findAdjacent(project.props.map { Triple(it.id, it.startTimeSec, it.endTimeSec) })
                                    selectedShape != null -> findAdjacent(project.shapes.map { Triple(it.id, it.startTimeSec, it.endTimeSec) })
                                    selectedText != null -> findAdjacent(project.textOverlays.map { Triple(it.id, it.startTimeSec, it.endTimeSec) })
                                    else -> null
                                }
                            }

                        var trMode by remember(fgId, fgJunction) {
                            mutableStateOf(if (fgJunction != null) "MIDDLE" else "IN")
                        }
                        if (fgJunction == null && trMode == "MIDDLE") trMode = "IN"

                        fun applyInOut(transition: SceneTransitionType?, newDur: Float?) {
                            when {
                                selectedSprite != null -> onUpdateSprite { sp ->
                                    sp.copy(
                                        inTransition = if (trMode == "IN" && transition != null) transition else sp.inTransition,
                                        outTransition = if (trMode == "OUT" && transition != null) transition else sp.outTransition,
                                        transitionDurationSec = newDur ?: sp.transitionDurationSec
                                    )
                                }
                                selectedChar != null -> onUpdateCharacter { ch ->
                                    ch.copy(
                                        inTransition = if (trMode == "IN" && transition != null) transition else ch.inTransition,
                                        outTransition = if (trMode == "OUT" && transition != null) transition else ch.outTransition,
                                        transitionDurationSec = newDur ?: ch.transitionDurationSec
                                    )
                                }
                                selectedVideo != null -> onUpdateVideo { vid ->
                                    vid.copy(
                                        inTransition = if (trMode == "IN" && transition != null) transition else vid.inTransition,
                                        outTransition = if (trMode == "OUT" && transition != null) transition else vid.outTransition,
                                        transitionDurationSec = newDur ?: vid.transitionDurationSec
                                    )
                                }
                                selectedProp != null -> onUpdateProp { pr ->
                                    pr.copy(
                                        inTransition = if (trMode == "IN" && transition != null) transition else pr.inTransition,
                                        outTransition = if (trMode == "OUT" && transition != null) transition else pr.outTransition,
                                        transitionDurationSec = newDur ?: pr.transitionDurationSec
                                    )
                                }
                                selectedShape != null -> onUpdateShape { sh ->
                                    sh.copy(
                                        inTransition = if (trMode == "IN" && transition != null) transition else sh.inTransition,
                                        outTransition = if (trMode == "OUT" && transition != null) transition else sh.outTransition,
                                        transitionDurationSec = newDur ?: sh.transitionDurationSec
                                    )
                                }
                                selectedText != null -> onUpdateTextOverlay(selectedText.id) { tx ->
                                    tx.copy(
                                        inTransition = if (trMode == "IN" && transition != null) transition else tx.inTransition,
                                        outTransition = if (trMode == "OUT" && transition != null) transition else tx.outTransition,
                                        transitionDurationSec = newDur ?: tx.transitionDurationSec
                                    )
                                }
                            }
                        }

                        if (fgId != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (fgJunction != null) {
                                    FilterChip(
                                        selected = trMode == "MIDDLE",
                                        onClick = { trMode = "MIDDLE" },
                                        label = { Text("Middle", fontSize = 10.sp) },
                                        modifier = Modifier.testTag("tr_mode_middle")
                                    )
                                }
                                FilterChip(
                                    selected = trMode == "IN",
                                    onClick = { trMode = "IN" },
                                    label = { Text("In", fontSize = 10.sp) },
                                    modifier = Modifier.testTag("tr_mode_in")
                                )
                                FilterChip(
                                    selected = trMode == "OUT",
                                    onClick = { trMode = "OUT" },
                                    label = { Text("Out", fontSize = 10.sp) },
                                    modifier = Modifier.testTag("tr_mode_out")
                                )
                            }
                            val activeTr = when (trMode) {
                                "MIDDLE" -> if (fgJunction?.leftClipId == fgId) curOut else curIn
                                "OUT" -> curOut
                                else -> curIn
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SceneTransitionType.entries.forEach { tr ->
                                    FilterChip(
                                        selected = activeTr == tr,
                                        onClick = {
                                            if (trMode == "MIDDLE" && fgJunction != null) {
                                                onApplyMiddleTransition(fgJunction.leftClipId, fgJunction.rightClipId, false, tr, curDur)
                                            } else {
                                                applyInOut(tr, null)
                                            }
                                        },
                                        label = { Text(tr.label, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.testTag("tr_chip_${tr.name.lowercase()}")
                                    )
                                }
                            }
                            CompactSlider("Duration ${String.format("%.2fs", curDur)}", curDur, 0.15f..2.0f) { d ->
                                if (trMode == "MIDDLE" && fgJunction != null) {
                                    onApplyMiddleTransition(fgJunction.leftClipId, fgJunction.rightClipId, false, activeTr, d)
                                } else {
                                    applyInOut(null, d)
                                }
                            }
                        }
                    }
                }

                BottomEditorTool.TEXT_BUBBLE -> {
                    if (selectedText != null) {
                        val chars = project.spriteCharacters.map { it.id to it.name } + project.characters.map { it.id to it.name }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TextBubbleStyle.entries.forEach { st ->
                                FilterChip(
                                    selected = selectedText.bubbleStyle == st,
                                    onClick = { onUpdateTextOverlay(selectedText.id) { it.copy(bubbleStyle = st) } },
                                    label = { Text(st.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Typewriter Reveal", style = MaterialTheme.typography.labelMedium, color = Color.White)
                            Switch(
                                checked = selectedText.typewriterReveal,
                                onCheckedChange = { tw -> onUpdateTextOverlay(selectedText.id) { it.copy(typewriterReveal = tw) } }
                            )
                        }
                        if (chars.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = selectedText.attachedCharacterId == null,
                                    onClick = { onUpdateTextOverlay(selectedText.id) { it.copy(attachedCharacterId = null) } },
                                    label = { Text("Free Position") }
                                )
                                chars.forEach { (cid, cname) ->
                                    FilterChip(
                                        selected = selectedText.attachedCharacterId == cid,
                                        onClick = { onUpdateTextOverlay(selectedText.id) { it.copy(attachedCharacterId = cid) } },
                                        label = { Text("Above $cname") }
                                    )
                                }
                            }
                        }
                    }
                }

                else -> Unit
            }
        }
    }
}

@Composable
private fun CompactSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.width(116.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = CyanSecondary, activeTrackColor = CyanSecondary),
            modifier = Modifier.weight(1f).height(26.dp)
        )
    }
}

@Composable
private fun ToolbarShapeGlyph(
    kind: VectorShapeKind,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val r = minOf(size.width, size.height) * 0.44f
        val cx = size.width / 2f
        val cy = size.height / 2f
        when (kind) {
            VectorShapeKind.CIRCLE -> drawCircle(color = color, radius = r)
            VectorShapeKind.ROUNDED_RECT -> drawRoundRect(
                color = color,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2f, r * 2f),
                cornerRadius = CornerRadius(r * 0.3f, r * 0.3f)
            )
            VectorShapeKind.ARC -> drawArc(
                color = color,
                startAngle = -60f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = r * 0.24f, cap = StrokeCap.Round)
            )
            VectorShapeKind.STAR -> {
                val path = Path()
                for (i in 0 until 10) {
                    val a = -PI / 2.0 + i * PI / 5.0
                    val rad = if (i % 2 == 0) r * 1.05f else r * 0.44f
                    val px = cx + (cos(a) * rad).toFloat()
                    val py = cy + (sin(a) * rad).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(path, color)
            }
            VectorShapeKind.MULTIFOIL -> {
                val path = Path()
                for (i in 0..36) {
                    val a = i * 2.0 * PI / 36.0
                    val rad = r * (0.68f + 0.32f * cos(5.0 * a).toFloat())
                    val px = cx + (cos(a) * rad).toFloat()
                    val py = cy + (sin(a) * rad).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(path, color)
            }
            VectorShapeKind.TRIANGLE -> {
                val path = Path()
                for (i in 0 until 3) {
                    val a = -PI / 2.0 + i * 2.0 * PI / 3.0
                    val px = cx + (cos(a) * r).toFloat()
                    val py = cy + (sin(a) * r).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(path, color)
            }
            VectorShapeKind.HEXAGON -> {
                val path = Path()
                for (i in 0 until 6) {
                    val a = -PI / 2.0 + i * 2.0 * PI / 6.0
                    val px = cx + (cos(a) * r).toFloat()
                    val py = cy + (sin(a) * r).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(path, color)
            }
            VectorShapeKind.ARROW -> {
                val path = Path().apply {
                    moveTo(cx - r, cy - r * 0.25f)
                    lineTo(cx + r * 0.2f, cy - r * 0.25f)
                    lineTo(cx + r * 0.2f, cy - r * 0.65f)
                    lineTo(cx + r, cy)
                    lineTo(cx + r * 0.2f, cy + r * 0.65f)
                    lineTo(cx + r * 0.2f, cy + r * 0.25f)
                    lineTo(cx - r, cy + r * 0.25f)
                    close()
                }
                drawPath(path, color)
            }
        }
    }
}
