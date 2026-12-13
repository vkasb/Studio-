package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.engine.ChromaToonsSpriteRig
import com.example.model.CharacterPose
import com.example.model.ChromaHandPose
import com.example.model.ProjectCategory
import com.example.model.TimelineLayerType
import com.example.ui.studio.ApiKeysHubSheetContent
import com.example.ui.studio.AudioAndTtsSheetContent
import com.example.ui.studio.BottomEditorTool
import com.example.ui.studio.BottomEditorToolbar
import com.example.ui.studio.CharacterLibrarySheetContent
import com.example.ui.studio.LayerMotionInspectorDialog
import com.example.ui.studio.MultiFormatExportSheetContent
import com.example.ui.studio.NewProjectModalContent
import com.example.ui.studio.OnlineMediaSearchSheetContent
import com.example.ui.studio.PngFaceRigDialog
import com.example.ui.studio.ProjectsManagerSheetContent
import com.example.ui.studio.ScenesAndPropsSheetContent
import com.example.ui.studio.StudioHomeScreen
import com.example.ui.studio.StudioStageCanvas
import com.example.ui.studio.TextOverlaySheetContent
import com.example.ui.studio.TimelineEditorPanel
import com.example.ui.studio.VoiceToCharacterDialog
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.VectorStudioTheme
import com.example.viewmodel.StudioSheetTab
import com.example.viewmodel.StudioViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.example.engine.configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            VectorStudioTheme {
                VectorStudioApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VectorStudioApp(vm: StudioViewModel = viewModel()) {
    val showHomeScreen by vm.showHomeScreen.collectAsStateWithLifecycle()
    val pendingProjectCategory by vm.pendingProjectCategory.collectAsStateWithLifecycle()
    val project by vm.project.collectAsStateWithLifecycle()
    val canUndo by vm.canUndo.collectAsStateWithLifecycle()
    val canRedo by vm.canRedo.collectAsStateWithLifecycle()
    val playheadSec by vm.playheadSec.collectAsStateWithLifecycle()
    val isPlaying by vm.isPlaying.collectAsStateWithLifecycle()
    val isRecordingActivity by vm.isRecordingActivity.collectAsStateWithLifecycle()
    val isRecordingMic by vm.isRecordingMic.collectAsStateWithLifecycle()
    val micRecordSec by vm.micRecordSec.collectAsStateWithLifecycle()
    val isChangingVoice by vm.isChangingVoice.collectAsStateWithLifecycle()
    val snapMode by vm.snapMode.collectAsStateWithLifecycle()
    val snapGuideTimeSec by vm.snapGuideTimeSec.collectAsStateWithLifecycle()
    val gridSnapEnabled by vm.gridSnapEnabled.collectAsStateWithLifecycle()
    val timelineZoom by vm.timelineZoom.collectAsStateWithLifecycle()
    val liveDragHud by vm.liveDragHud.collectAsStateWithLifecycle()
    val selectedLayerId by vm.selectedLayerId.collectAsStateWithLifecycle()
    val keyframeTarget by vm.keyframeEditTarget.collectAsStateWithLifecycle()
    val activeSheet by vm.activeSheet.collectAsStateWithLifecycle()
    val audioAmplitude by vm.audioAmplitude.collectAsStateWithLifecycle()
    val apiSettings by vm.apiSettings.collectAsStateWithLifecycle()
    val ttsStatus by vm.audioEngine.ttsStatus.collectAsStateWithLifecycle()
    val isSynthesizingTts by vm.isSynthesizingTts.collectAsStateWithLifecycle()
    val apiTestStatus by vm.apiTestStatus.collectAsStateWithLifecycle()
    val onlineImages by vm.onlineImages.collectAsStateWithLifecycle()
    val onlineAudio by vm.onlineAudio.collectAsStateWithLifecycle()
    val onlineSearchCategory by vm.onlineSearchCategory.collectAsStateWithLifecycle()
    val isSearchingOnline by vm.isSearchingOnline.collectAsStateWithLifecycle()
    val downloadingId by vm.downloadingAssetId.collectAsStateWithLifecycle()
    val onlineDownloadProgress by vm.onlineDownloadProgress.collectAsStateWithLifecycle()
    val onlineDownloadError by vm.onlineDownloadError.collectAsStateWithLifecycle()
    val previewingAudioUrl by vm.previewingAudioUrl.collectAsStateWithLifecycle()
    val cachedAssets by vm.cachedAssets.collectAsStateWithLifecycle()
    val savedProjects by vm.savedProjects.collectAsStateWithLifecycle()
    val isExporting by vm.isExporting.collectAsStateWithLifecycle()
    val exportProgress by vm.exportProgress.collectAsStateWithLifecycle()
    val exportStatus by vm.exportStatus.collectAsStateWithLifecycle()
    val lastExportResult by vm.lastExportResult.collectAsStateWithLifecycle()
    val isGeneratingVoiceAnim by vm.isGeneratingVoiceAnim.collectAsStateWithLifecycle()
    val voiceAnimStatus by vm.voiceAnimStatus.collectAsStateWithLifecycle()
    val toastMsg by vm.toastMessage.collectAsStateWithLifecycle()

    var showMotionInspectorDialog by remember { mutableStateOf(false) }
    var showVoiceAnimDialog by remember { mutableStateOf(false) }
    var showFaceRigDialog by remember { mutableStateOf(false) }
    var requestedBottomTool by remember { mutableStateOf<BottomEditorTool?>(null) }
    var previewAnimSec by remember { mutableFloatStateOf(0f) }
    val snackbarHostState = remember { SnackbarHostState() }

    val layerVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) vm.importVideoFile(uri)
    }

    val layerImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) vm.importGalleryImage(uri, asBackground = false)
    }

    LaunchedEffect(toastMsg) {
        if (!toastMsg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(toastMsg!!)
            vm.clearToast()
        }
    }

    if (showHomeScreen) {
        if (activeSheet != StudioSheetTab.NONE) {
            BackHandler { vm.closeSheet() }
        }
        Box(modifier = Modifier.fillMaxSize()) {
            StudioHomeScreen(
                currentProject = project,
                savedProjects = savedProjects,
                onCreateNewWithCategory = { cat -> vm.openNewProjectDialog(cat) },
                onOpenProject = vm::enterEditorWithProject,
                onDuplicateProject = vm::duplicateProject,
                onDeleteProject = vm::deleteProject,
                onOpenApiHub = { vm.openSheet(StudioSheetTab.API_HUB) }
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(12.dp)
            )
            if (activeSheet != StudioSheetTab.NONE) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ModalBottomSheet(
                    onDismissRequest = vm::closeSheet,
                    sheetState = sheetState,
                    containerColor = Color(0xFF191D2C),
                    dragHandle = null
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.84f)
                    ) {
                        StudioSheetHostContent(
                            activeSheet = activeSheet,
                            pendingProjectCategory = pendingProjectCategory,
                            vm = vm,
                            project = project,
                            apiSettings = apiSettings,
                            ttsStatus = ttsStatus,
                            isSynthesizingTts = isSynthesizingTts,
                            isRecordingMic = isRecordingMic,
                            micRecordSec = micRecordSec,
                            isChangingVoice = isChangingVoice,
                            apiTestStatus = apiTestStatus,
                            onlineImages = onlineImages,
                            onlineAudio = onlineAudio,
                            onlineSearchCategory = onlineSearchCategory,
                            isSearchingOnline = isSearchingOnline,
                            downloadingId = downloadingId,
                            onlineDownloadProgress = onlineDownloadProgress,
                            onlineDownloadError = onlineDownloadError,
                            previewingAudioUrl = previewingAudioUrl,
                            cachedAssets = cachedAssets,
                            savedProjects = savedProjects,
                            isExporting = isExporting,
                            exportProgress = exportProgress,
                            exportStatus = exportStatus,
                            lastExportResult = lastExportResult
                        )
                    }
                }
            }
        }
        return
    }

    val hasLivePosePreview = remember(project.spriteCharacters, project.characters, playheadSec) {
        val staticPoses = setOf(
            CharacterPose.STANDING,
            CharacterPose.SEATED_PADMASANA,
            CharacterPose.FALL,
            CharacterPose.SLEEP
        )
        project.spriteCharacters.any { sp ->
            if (!sp.isVisible) false
            else {
                val ev = ChromaToonsSpriteRig.evaluateActivity(
                    sp.startTimeSec, sp.endTimeSec, sp.startX, sp.startY, sp.endX, sp.endY,
                    sp.scale, sp.flippedHorizontal, sp.pose, sp.handPose, sp.isSpeaking,
                    sp.smoothMotion, sp.activityKeyframes, playheadSec
                )
                ev.isSpeaking || ev.speakEnergy > 0.02f || ev.pose !in staticPoses
            }
        } || project.characters.any { ch ->
            if (!ch.isVisible) false
            else {
                val ev = ChromaToonsSpriteRig.evaluateActivity(
                    ch.startTimeSec, ch.endTimeSec, ch.startX, ch.startY, ch.endX, ch.endY,
                    ch.scale, ch.flippedHorizontal, ch.pose, ChromaHandPose.NEUTRAL, ch.isSpeaking,
                    ch.smoothMotion, ch.activityKeyframes, playheadSec
                )
                ev.isSpeaking || ev.speakEnergy > 0.02f || ev.pose !in staticPoses
            }
        }
    }

    LaunchedEffect(isPlaying, hasLivePosePreview, isRecordingMic, playheadSec) {
        if (isPlaying) {
            previewAnimSec = playheadSec
        } else if (hasLivePosePreview || isRecordingMic) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.06f)
                        previewAnimSec += dt
                    }
                    lastNanos = frameNanos
                }
            }
        }
    }
    val effectiveAnimTimeSec = if (isPlaying) playheadSec else previewAnimSec

    if (activeSheet != StudioSheetTab.NONE) {
        BackHandler { vm.closeSheet() }
    } else if (selectedLayerId != null) {
        BackHandler { vm.selectLayer(null) }
    } else {
        BackHandler { vm.openHomeScreen() }
    }

    val selectedSprite = remember(project.spriteCharacters, selectedLayerId) {
        project.spriteCharacters.firstOrNull { it.id == selectedLayerId }
    }
    val selectedChar = remember(project.characters, selectedLayerId) {
        project.characters.firstOrNull { it.id == selectedLayerId }
    }
    val selectedVideo = remember(project.videos, selectedLayerId) {
        project.videos.firstOrNull { it.id == selectedLayerId }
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
    val isStageObjectSelected = selectedSprite != null || selectedChar != null || selectedVideo != null || selectedShape != null || selectedProp != null
    val selectedClipName = selectedSprite?.name
        ?: selectedChar?.name
        ?: selectedVideo?.name
        ?: selectedShape?.name
        ?: selectedProp?.name
        ?: selectedScene?.let { "BG: ${it.label}" }
        ?: selectedText?.let { "Text: ${it.text}" }
        ?: selectedAudio?.title

    fun handleDoubleTapClip(id: String) {
        vm.selectLayer(id)
        requestedBottomTool = when {
            project.spriteCharacters.any { it.id == id } || project.characters.any { it.id == id } -> BottomEditorTool.POSE
            project.videos.any { it.id == id } -> BottomEditorTool.TRIM
            project.props.any { it.id == id } -> BottomEditorTool.SCALE
            project.shapes.any { it.id == id } -> BottomEditorTool.COLOR_FILL
            project.sceneKeyframes.any { it.id == id } -> BottomEditorTool.REPLACE_BG
            project.textOverlays.any { it.id == id } -> BottomEditorTool.EDIT_PRIMARY
            project.audioTracks.any { it.id == id } -> {
                val aud = project.audioTracks.first { it.id == id }
                if (aud.isBgm) BottomEditorTool.VOLUME else BottomEditorTool.VOICE_FX
            }
            else -> null
        }
    }

    fun handleAddToLayer(layerType: TimelineLayerType) {
        when (layerType) {
            TimelineLayerType.BACKGROUND -> vm.openSheet(StudioSheetTab.SCENES_PROPS)
            TimelineLayerType.VIDEO -> layerVideoPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
            )
            TimelineLayerType.AUDIO -> vm.openSheet(StudioSheetTab.AUDIO_TTS)
            TimelineLayerType.TEXT -> vm.openSheet(StudioSheetTab.TEXT_OVERLAYS)
            TimelineLayerType.CHROMA_CHARACTER -> {
                vm.selectLayer(null)
                requestedBottomTool = BottomEditorTool.ADD_CHROMA_PNG
            }
            TimelineLayerType.CHARACTER -> vm.openSheet(StudioSheetTab.CHARACTERS)
            TimelineLayerType.IMAGE_PROP -> layerImagePicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
            TimelineLayerType.SHAPE -> {
                vm.selectLayer(null)
                requestedBottomTool = BottomEditorTool.ADD_SHAPE
            }
        }
    }

    Scaffold(
        containerColor = Color(0xFF141622),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF141622),
                    titleContentColor = Color.White
                ),
                navigationIcon = {
                    if (selectedClipName != null) {
                        IconButton(
                            onClick = { vm.selectLayer(null) },
                            modifier = Modifier.testTag("top_deselect_layer_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Layers",
                                tint = Color.White
                            )
                        }
                    } else {
                        IconButton(
                            onClick = vm::openHomeScreen,
                            modifier = Modifier.testTag("top_home_btn")
                        ) {
                            Icon(
                                Icons.Default.Home,
                                contentDescription = "Home Screen",
                                tint = Color.White
                            )
                        }
                    }
                },
                title = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (isStageObjectSelected) showMotionInspectorDialog = true
                                else vm.openSheet(StudioSheetTab.PROJECTS)
                            }
                    ) {
                        Text(
                            text = selectedClipName ?: project.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        HorizontalDivider(
                            color = StudioBorder.copy(alpha = 0.7f),
                            thickness = 1.dp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                },
                actions = {
                    if (selectedClipName != null) {
                        if (isStageObjectSelected || selectedText != null) {
                            IconButton(
                                onClick = vm::duplicateSelectedLayer,
                                modifier = Modifier.testTag("top_duplicate_layer_btn")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate Layer", tint = Color.White)
                            }
                        }
                        IconButton(
                            onClick = vm::deleteSelectedLayer,
                            modifier = Modifier.testTag("top_delete_layer_btn")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Layer", tint = Color.White)
                        }
                        if (isStageObjectSelected) {
                            IconButton(
                                onClick = { showMotionInspectorDialog = true },
                                modifier = Modifier.testTag("top_inspector_btn")
                            ) {
                                Icon(Icons.Default.MoreHoriz, contentDescription = "More Layer Options", tint = Color.White)
                            }
                        }
                    } else {
                        IconButton(
                            onClick = { vm.openSheet(StudioSheetTab.PROJECTS) },
                            modifier = Modifier.testTag("top_projects_btn")
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = "Projects", tint = Color.White)
                        }
                        IconButton(
                            onClick = { vm.openSheet(StudioSheetTab.API_HUB) },
                            modifier = Modifier.testTag("top_api_hub_btn")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "API & Studio Settings", tint = Color.White)
                        }
                        IconButton(
                            onClick = { vm.openSheet(StudioSheetTab.EXPORT) },
                            modifier = Modifier.testTag("top_export_btn")
                        ) {
                            Icon(Icons.Default.IosShare, contentDescription = "Export Video", tint = Color.White)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(StudioVoid)
        ) {
            val isWideTablet = maxWidth >= 840.dp
            if (isWideTablet) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .weight(1.35f)
                            .fillMaxHeight()
                    ) {
                        StudioStageCanvas(
                            project = project,
                            playheadSec = playheadSec,
                            animTimeSec = effectiveAnimTimeSec,
                            audioAmplitude = audioAmplitude,
                            selectedLayerId = selectedLayerId,
                            isRecordingActivity = isRecordingActivity,
                            hitTestAtPoint = vm::hitTestAtPoint,
                            onTapStage = vm::hitTestAndSelect,
                            onBeginStageTransform = vm::beginStageTransform,
                            onDragLayer = vm::dragSelectedLayer,
                            onScaleLayer = vm::scaleSelectedLayerTo,
                            onRotateLayer = vm::rotateSelectedLayerTo,
                            onCameraZoomChange = vm::setCameraZoom,
                            onCameraPan = vm::panCamera,
                            onCameraPinchPan = vm::setCameraView,
                            onCameraZoomIn = vm::zoomCameraIn,
                            onCameraZoomOut = vm::zoomCameraOut,
                            onCameraZoom100 = vm::setCameraZoom100,
                            onCameraFit = vm::fitCameraToScreen,
                            onResetCamera = vm::resetCamera,
                            onToggleAspectRatio = vm::toggleAspectRatio,
                            onToggleChromaKey = vm::toggleChromaKey,
                            modifier = Modifier.weight(1.05f)
                        )
                        TimelineEditorPanel(
                            project = project,
                            playheadSec = playheadSec,
                            isPlaying = isPlaying,
                            isRecordingActivity = isRecordingActivity,
                            snapMode = snapMode,
                            snapGuideTimeSec = snapGuideTimeSec,
                            gridSnapEnabled = gridSnapEnabled,
                            timelineZoom = timelineZoom,
                            liveDragHud = liveDragHud,
                            canUndo = canUndo,
                            canRedo = canRedo,
                            selectedLayerId = selectedLayerId,
                            onUndo = vm::undo,
                            onRedo = vm::redo,
                            onJumpStart = vm::jumpToStart,
                            onTogglePlay = vm::togglePlayPause,
                            onJumpEnd = vm::jumpToEnd,
                            onSplitAtPlayhead = vm::splitSelectedAtPlayhead,
                            onSnapModeChange = vm::setSnapMode,
                            onAutoArrangeSelectedLayer = { vm.autoArrangeSelectedLayer(recordUndo = true) },
                            onToggleGridSnap = vm::toggleGridSnap,
                            onTimelineZoomChange = vm::setTimelineZoom,
                            onToggleRecordActivity = vm::toggleRecordActivity,
                            onSnapshotKeyframe = vm::snapshotActivityKeyframeAtCurrentTime,
                            onResetCamera = vm::resetCamera,
                            onPlayheadScrubStart = vm::beginPlayheadScrub,
                            onSeek = vm::seekTo,
                            onSetDuration = vm::setProjectDuration,
                            onSelectLayer = vm::selectLayer,
                            onDoubleTapClip = ::handleDoubleTapClip,
                            onDragClipStart = { clipId -> vm.beginTimelineDrag(clipId) },
                            onDragClipEnd = vm::endTimelineDrag,
                            onToggleVisibility = vm::toggleLayerVisibility,
                            onToggleLock = vm::toggleLayerLock,
                            onMoveClip = vm::moveClipTiming,
                            onResizeClipLeft = vm::resizeClipLeft,
                            onResizeClipRight = vm::resizeClipRight,
                            onAddToLayer = ::handleAddToLayer,
                            modifier = Modifier.weight(0.95f)
                        )
                        BottomEditorToolbar(
                            project = project,
                            selectedLayerId = selectedLayerId,
                            playheadSec = playheadSec,
                            isPlaying = isPlaying,
                            isChangingVoice = isChangingVoice,
                            keyframeEditTarget = keyframeTarget,
                            requestedTool = requestedBottomTool,
                            onClearRequestedTool = { requestedBottomTool = null },
                            onOpenSheet = vm::openSheet,
                            onImportChromaPng = vm::importChromaToonsPngSheet,
                            onAddSampleChromaQueen = vm::addSampleChromaQueen,
                            onAddShape = vm::addShapeLayer,
                            onImportGalleryImage = vm::importGalleryImage,
                            onImportVideo = vm::importVideoFile,
                            onReplacePropImage = vm::replacePropImage,
                            onReplaceSceneWithImage = vm::replaceSceneWithImage,
                            onTogglePlay = vm::togglePlayPause,
                            onToggleVisibility = vm::toggleLayerVisibility,
                            onToggleLock = vm::toggleLayerLock,
                            onMoveClip = { id, sec -> vm.moveClipTiming(id, sec) },
                            onResizeClipRight = { id, sec -> vm.resizeClipRight(id, sec) },
                            onSplitAtPlayhead = vm::splitSelectedAtPlayhead,
                            onDuplicateSelected = vm::duplicateSelectedLayer,
                            onDeleteSelected = vm::deleteSelectedLayer,
                            onFlipSelected = vm::flipSelectedLayer,
                            onBringFront = vm::bringSelectedToFront,
                            onSendBack = vm::sendSelectedToBack,
                            onRecordKeyframe = vm::snapshotActivityKeyframeAtCurrentTime,
                            onClearKeyframes = vm::clearRecordedActivity,
                            onToggleEditTarget = vm::setKeyframeEditTarget,
                            onOpenInspector = { showMotionInspectorDialog = true },
                            onUpdateSprite = vm::updateSelectedSpriteCharacter,
                            onUpdateCharacter = vm::updateSelectedCharacter,
                            onUpdateVideo = vm::updateSelectedVideo,
                            onUpdateShape = vm::updateSelectedShape,
                            onUpdateProp = vm::updateSelectedProp,
                            onUpdateTextOverlay = vm::updateTextOverlay,
                            onUpdateAudioTrack = vm::updateAudioTrack,
                            onToggleAudioMute = vm::toggleAudioMute,
                            onApplyVoicePreset = vm::applyVoiceChangerPreset,
                            onSyncAudioWithCharacter = vm::syncAudioWithCharacter,
                            onOpenVoiceAnimDialog = { showVoiceAnimDialog = true },
                            onOpenFaceRigDialog = { showFaceRigDialog = true }
                        )
                    }

                    Surface(
                        color = StudioSurface,
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight()
                    ) {
                        StudioSheetHostContent(
                            activeSheet = if (activeSheet == StudioSheetTab.NONE) StudioSheetTab.CHARACTERS else activeSheet,
                            pendingProjectCategory = pendingProjectCategory,
                            vm = vm,
                            project = project,
                            apiSettings = apiSettings,
                            ttsStatus = ttsStatus,
                            isSynthesizingTts = isSynthesizingTts,
                            isRecordingMic = isRecordingMic,
                            micRecordSec = micRecordSec,
                            isChangingVoice = isChangingVoice,
                            apiTestStatus = apiTestStatus,
                            onlineImages = onlineImages,
                            onlineAudio = onlineAudio,
                            onlineSearchCategory = onlineSearchCategory,
                            isSearchingOnline = isSearchingOnline,
                            downloadingId = downloadingId,
                            onlineDownloadProgress = onlineDownloadProgress,
                            onlineDownloadError = onlineDownloadError,
                            previewingAudioUrl = previewingAudioUrl,
                            cachedAssets = cachedAssets,
                            savedProjects = savedProjects,
                            isExporting = isExporting,
                            exportProgress = exportProgress,
                            exportStatus = exportStatus,
                            lastExportResult = lastExportResult
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    StudioStageCanvas(
                        project = project,
                        playheadSec = playheadSec,
                        animTimeSec = effectiveAnimTimeSec,
                        audioAmplitude = audioAmplitude,
                        selectedLayerId = selectedLayerId,
                        isRecordingActivity = isRecordingActivity,
                        hitTestAtPoint = vm::hitTestAtPoint,
                        onTapStage = vm::hitTestAndSelect,
                        onBeginStageTransform = vm::beginStageTransform,
                        onDragLayer = vm::dragSelectedLayer,
                        onScaleLayer = vm::scaleSelectedLayerTo,
                        onRotateLayer = vm::rotateSelectedLayerTo,
                        onCameraZoomChange = vm::setCameraZoom,
                        onCameraPan = vm::panCamera,
                        onCameraPinchPan = vm::setCameraView,
                        onCameraZoomIn = vm::zoomCameraIn,
                        onCameraZoomOut = vm::zoomCameraOut,
                        onCameraZoom100 = vm::setCameraZoom100,
                        onCameraFit = vm::fitCameraToScreen,
                        onResetCamera = vm::resetCamera,
                        onToggleAspectRatio = vm::toggleAspectRatio,
                        onToggleChromaKey = vm::toggleChromaKey,
                        modifier = Modifier.weight(1.05f)
                    )
                    TimelineEditorPanel(
                        project = project,
                        playheadSec = playheadSec,
                        isPlaying = isPlaying,
                        isRecordingActivity = isRecordingActivity,
                        snapMode = snapMode,
                        snapGuideTimeSec = snapGuideTimeSec,
                        gridSnapEnabled = gridSnapEnabled,
                        timelineZoom = timelineZoom,
                        liveDragHud = liveDragHud,
                        canUndo = canUndo,
                        canRedo = canRedo,
                        selectedLayerId = selectedLayerId,
                        onUndo = vm::undo,
                        onRedo = vm::redo,
                        onJumpStart = vm::jumpToStart,
                        onTogglePlay = vm::togglePlayPause,
                        onJumpEnd = vm::jumpToEnd,
                        onSplitAtPlayhead = vm::splitSelectedAtPlayhead,
                        onSnapModeChange = vm::setSnapMode,
                        onAutoArrangeSelectedLayer = { vm.autoArrangeSelectedLayer(recordUndo = true) },
                        onToggleGridSnap = vm::toggleGridSnap,
                        onTimelineZoomChange = vm::setTimelineZoom,
                        onToggleRecordActivity = vm::toggleRecordActivity,
                        onSnapshotKeyframe = vm::snapshotActivityKeyframeAtCurrentTime,
                        onResetCamera = vm::resetCamera,
                        onPlayheadScrubStart = vm::beginPlayheadScrub,
                        onSeek = vm::seekTo,
                        onSetDuration = vm::setProjectDuration,
                        onSelectLayer = vm::selectLayer,
                        onDoubleTapClip = ::handleDoubleTapClip,
                        onDragClipStart = { clipId -> vm.beginTimelineDrag(clipId) },
                        onDragClipEnd = vm::endTimelineDrag,
                        onToggleVisibility = vm::toggleLayerVisibility,
                        onToggleLock = vm::toggleLayerLock,
                        onMoveClip = vm::moveClipTiming,
                        onResizeClipLeft = vm::resizeClipLeft,
                        onResizeClipRight = vm::resizeClipRight,
                        onAddToLayer = ::handleAddToLayer,
                        modifier = Modifier.weight(0.95f)
                    )
                    BottomEditorToolbar(
                        project = project,
                        selectedLayerId = selectedLayerId,
                        playheadSec = playheadSec,
                        isPlaying = isPlaying,
                        isChangingVoice = isChangingVoice,
                        keyframeEditTarget = keyframeTarget,
                        requestedTool = requestedBottomTool,
                        onClearRequestedTool = { requestedBottomTool = null },
                        onOpenSheet = vm::openSheet,
                        onImportChromaPng = vm::importChromaToonsPngSheet,
                        onAddSampleChromaQueen = vm::addSampleChromaQueen,
                        onAddShape = vm::addShapeLayer,
                        onImportGalleryImage = vm::importGalleryImage,
                        onImportVideo = vm::importVideoFile,
                        onReplacePropImage = vm::replacePropImage,
                        onReplaceSceneWithImage = vm::replaceSceneWithImage,
                        onTogglePlay = vm::togglePlayPause,
                        onToggleVisibility = vm::toggleLayerVisibility,
                        onToggleLock = vm::toggleLayerLock,
                        onMoveClip = { id, sec -> vm.moveClipTiming(id, sec) },
                        onResizeClipRight = { id, sec -> vm.resizeClipRight(id, sec) },
                        onSplitAtPlayhead = vm::splitSelectedAtPlayhead,
                        onDuplicateSelected = vm::duplicateSelectedLayer,
                        onDeleteSelected = vm::deleteSelectedLayer,
                        onFlipSelected = vm::flipSelectedLayer,
                        onBringFront = vm::bringSelectedToFront,
                        onSendBack = vm::sendSelectedToBack,
                        onRecordKeyframe = vm::snapshotActivityKeyframeAtCurrentTime,
                        onClearKeyframes = vm::clearRecordedActivity,
                        onToggleEditTarget = vm::setKeyframeEditTarget,
                        onOpenInspector = { showMotionInspectorDialog = true },
                        onUpdateSprite = vm::updateSelectedSpriteCharacter,
                        onUpdateCharacter = vm::updateSelectedCharacter,
                        onUpdateVideo = vm::updateSelectedVideo,
                        onUpdateShape = vm::updateSelectedShape,
                        onUpdateProp = vm::updateSelectedProp,
                        onUpdateTextOverlay = vm::updateTextOverlay,
                        onUpdateAudioTrack = vm::updateAudioTrack,
                        onToggleAudioMute = vm::toggleAudioMute,
                        onApplyVoicePreset = vm::applyVoiceChangerPreset,
                        onSyncAudioWithCharacter = vm::syncAudioWithCharacter,
                        onOpenVoiceAnimDialog = { showVoiceAnimDialog = true },
                        onOpenFaceRigDialog = { showFaceRigDialog = true }
                    )
                }

                if (activeSheet != StudioSheetTab.NONE) {
                    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ModalBottomSheet(
                        onDismissRequest = vm::closeSheet,
                        sheetState = sheetState,
                        containerColor = Color(0xFF191D2C),
                        dragHandle = null
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(0.84f)
                        ) {
                            StudioSheetHostContent(
                                activeSheet = activeSheet,
                                pendingProjectCategory = pendingProjectCategory,
                                vm = vm,
                                project = project,
                                apiSettings = apiSettings,
                                ttsStatus = ttsStatus,
                                isSynthesizingTts = isSynthesizingTts,
                                isRecordingMic = isRecordingMic,
                                micRecordSec = micRecordSec,
                                isChangingVoice = isChangingVoice,
                                apiTestStatus = apiTestStatus,
                                onlineImages = onlineImages,
                                onlineAudio = onlineAudio,
                                onlineSearchCategory = onlineSearchCategory,
                                isSearchingOnline = isSearchingOnline,
                                downloadingId = downloadingId,
                                onlineDownloadProgress = onlineDownloadProgress,
                                onlineDownloadError = onlineDownloadError,
                                previewingAudioUrl = previewingAudioUrl,
                                cachedAssets = cachedAssets,
                                savedProjects = savedProjects,
                                isExporting = isExporting,
                                exportProgress = exportProgress,
                                exportStatus = exportStatus,
                                lastExportResult = lastExportResult
                            )
                        }
                    }
                }
            }
        }
    }

    if (showMotionInspectorDialog && isStageObjectSelected) {
        LayerMotionInspectorDialog(
            projectDurationSec = project.durationSec,
            spriteCharacter = selectedSprite,
            character = selectedChar,
            video = selectedVideo,
            shape = selectedShape,
            prop = selectedProp,
            onUpdateSpriteCharacter = vm::updateSelectedSpriteCharacter,
            onUpdateCharacter = vm::updateSelectedCharacter,
            onUpdateVideo = vm::updateSelectedVideo,
            onUpdateShape = vm::updateSelectedShape,
            onUpdateProp = vm::updateSelectedProp,
            onDismiss = { showMotionInspectorDialog = false }
        )
    }

    if (showVoiceAnimDialog && (selectedSprite != null || selectedChar != null)) {
        VoiceToCharacterDialog(
            project = project,
            selectedSprite = selectedSprite,
            selectedChar = selectedChar,
            isRecordingMic = isRecordingMic,
            micRecordSec = micRecordSec,
            audioAmplitude = audioAmplitude,
            isGeneratingVoiceAnim = isGeneratingVoiceAnim,
            voiceAnimStatus = voiceAnimStatus,
            onStartVoiceRecording = vm::startVoiceToCharacterRecording,
            onStopVoiceRecordingAndAnimate = vm::stopVoiceToCharacterRecordingAndAnimate,
            onGenerateFromAudioTrack = vm::generateVoiceAnimationFromTrack,
            onRegenerateVoiceAnim = vm::regenerateVoiceAnimation,
            onClearVoiceAnimStatus = vm::clearVoiceAnimStatus,
            onDismiss = { showVoiceAnimDialog = false }
        )
    }

    if (showFaceRigDialog && (selectedSprite != null || selectedChar != null)) {
        PngFaceRigDialog(
            selectedSprite = selectedSprite,
            selectedChar = selectedChar,
            onUpdateSprite = vm::updateSelectedSpriteCharacter,
            onUpdateCharacter = vm::updateSelectedCharacter,
            onImportCustomViseme = vm::importCustomVisemePng,
            onClearCustomViseme = vm::clearCustomVisemePng,
            onSnapshotKeyframe = vm::snapshotActivityKeyframeAtCurrentTime,
            onDismiss = { showFaceRigDialog = false }
        )
    }
}

@Composable
private fun StudioSheetHostContent(
    activeSheet: StudioSheetTab,
    pendingProjectCategory: ProjectCategory,
    vm: StudioViewModel,
    project: com.example.model.StudioProject,
    apiSettings: com.example.data.local.StudioApiSettings,
    ttsStatus: String,
    isSynthesizingTts: Boolean,
    isRecordingMic: Boolean,
    micRecordSec: Float,
    isChangingVoice: Boolean,
    apiTestStatus: String?,
    onlineImages: List<com.example.model.OnlineMediaResult>,
    onlineAudio: List<com.example.model.OnlineMediaResult>,
    onlineSearchCategory: com.example.model.OnlineAssetCategory,
    isSearchingOnline: Boolean,
    downloadingId: String?,
    onlineDownloadProgress: Float,
    onlineDownloadError: String?,
    previewingAudioUrl: String?,
    cachedAssets: List<com.example.data.local.CachedAssetEntity>,
    savedProjects: List<com.example.model.StudioProject>,
    isExporting: Boolean,
    exportProgress: Float,
    exportStatus: String,
    lastExportResult: com.example.engine.ExportResult?
) {
    when (activeSheet) {
        StudioSheetTab.CHARACTERS -> CharacterLibrarySheetContent(onAddCharacter = vm::addCharacter)
        StudioSheetTab.SCENES_PROPS -> ScenesAndPropsSheetContent(
            onSelectScene = vm::insertOrUpdateSceneCut,
            onAddProp = vm::addBuiltInProp,
            onImportGalleryImage = vm::importGalleryImage
        )
        StudioSheetTab.ONLINE_MEDIA -> OnlineMediaSearchSheetContent(
            onlineImages = onlineImages,
            onlineAudio = onlineAudio,
            cachedAssets = cachedAssets,
            selectedCategory = onlineSearchCategory,
            isSearching = isSearchingOnline,
            downloadingId = downloadingId,
            downloadProgress = onlineDownloadProgress,
            downloadError = onlineDownloadError,
            previewingAudioUrl = previewingAudioUrl,
            onSearchImages = vm::searchOnlineImages,
            onSearchAudio = vm::searchOnlineAudio,
            onToggleAudioPreview = vm::toggleOnlineAudioPreview,
            onDownloadAndImport = vm::downloadAndImportOnlineAsset,
            onClearDownloadError = vm::clearOnlineDownloadError,
            onApplyCachedAsset = vm::applyCachedAsset
        )
        StudioSheetTab.AUDIO_TTS -> AudioAndTtsSheetContent(
            project = project,
            apiSettings = apiSettings,
            ttsStatus = ttsStatus,
            isSynthesizing = isSynthesizingTts,
            isRecordingMic = isRecordingMic,
            micRecordSec = micRecordSec,
            isChangingVoice = isChangingVoice,
            onStartMicRecording = vm::startMicRecording,
            onStopMicRecording = vm::stopMicRecordingAndAttach,
            onApplyVoicePreset = vm::applyVoiceChangerPreset,
            onGenerateAutoCaptions = vm::generateAutoCaptions,
            onToggleVisibility = vm::toggleLayerVisibility,
            onToggleLock = vm::toggleLayerLock,
            onScriptChange = vm::updateScriptText,
            onSelectEngine = vm::setActiveTtsEngine,
            onSetOfflineParams = vm::setOfflineTtsParams,
            onSpeakOfflinePreview = vm::speakOfflineLivePreview,
            onGenerateScriptWithGemini = vm::generateHindiScriptWithGemini,
            onSynthesizeToTimeline = vm::synthesizeScriptToTimeline,
            onImportLocalAudio = vm::importLocalAudio,
            onVolumeChange = vm::setTrackVolume,
            onRemoveAudioTrack = vm::removeAudioTrack,
            onOpenApiHub = { vm.openSheet(StudioSheetTab.API_HUB) },
            onOpenOnlineAudio = { vm.openSheet(StudioSheetTab.ONLINE_MEDIA) }
        )
        StudioSheetTab.API_HUB -> ApiKeysHubSheetContent(
            apiSettings = apiSettings,
            apiTestStatus = apiTestStatus,
            onSaveGeminiKey = vm::saveGeminiKey,
            onTestGeminiKey = vm::testGeminiConnection,
            onSetGeminiVoice = vm::setGeminiVoice,
            onSaveGoogleCloudKey = vm::saveGoogleCloudTtsKey,
            onSetGoogleCloudVoice = vm::setGoogleCloudVoice,
            onAddCustomConnection = vm::addOrUpdateCustomConnection,
            onSelectCustomConnection = vm::selectCustomConnection,
            onDeleteCustomConnection = vm::deleteCustomConnection
        )
        StudioSheetTab.TEXT_OVERLAYS -> TextOverlaySheetContent(
            project = project,
            onAddTextOverlay = { type, text -> vm.addTextOverlay(type, text) },
            onDeleteTextOverlay = vm::deleteTextOverlay,
            onRemoveSceneCut = vm::removeSceneKeyframe,
            onToggleVisibility = vm::toggleLayerVisibility,
            onToggleLock = vm::toggleLayerLock,
            onGenerateAutoCaptions = vm::generateAutoCaptions,
            onAddRecognizedSpeechCaptions = vm::addRecognizedSpeechCaptions
        )
        StudioSheetTab.EXPORT -> MultiFormatExportSheetContent(
            project = project,
            isExporting = isExporting,
            exportProgress = exportProgress,
            exportStatus = exportStatus,
            lastResult = lastExportResult,
            onStartExport = vm::exportProject
        )
        StudioSheetTab.PROJECTS -> ProjectsManagerSheetContent(
            currentProject = project,
            savedProjects = savedProjects,
            onRenameCurrent = vm::renameProject,
            onCreateNew = vm::createNewProject,
            onLoadProject = vm::loadProject,
            onDeleteProject = vm::deleteProject
        )
        StudioSheetTab.NEW_PROJECT_MODAL -> NewProjectModalContent(
            defaultTitle = "New Project ${savedProjects.size + 1}",
            initialCategory = pendingProjectCategory,
            onCreateProject = vm::createConfiguredProject,
            onDismiss = vm::closeSheet
        )
        StudioSheetTab.NONE -> Unit
    }
}
