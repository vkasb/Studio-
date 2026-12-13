package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BuiltInCatalog
import com.example.data.local.CharacterCalibrationEntity
import com.example.data.local.ProjectRepository
import com.example.data.local.StudioDatabase
import com.example.data.local.StudioPreferences
import com.example.data.local.StudioSettings
import com.example.engine.AudioMixerAndTtsEngine
import com.example.engine.ChromaToonsSpriteRig
import com.example.engine.ExportResult
import com.example.engine.IkJointKind
import com.example.engine.StudioStageRenderer
import com.example.engine.TimelineAndCameraMath
import com.example.engine.TimelineSpanItem
import com.example.engine.VideoExporter
import com.example.engine.VideoFrameExtractor
import com.example.engine.VoiceToAnimationEngine
import com.example.model.ActivityKeyframe
import com.example.model.AspectRatioMode
import com.example.model.AudioSourceType
import com.example.model.AudioTrackItem
import com.example.model.BackgroundMode
import com.example.model.BoneAttachmentTarget
import com.example.model.BoneIkOffsets
import com.example.model.BuiltInPropItem
import com.example.model.BuiltInVectorScene
import com.example.model.CameraShakePreset
import com.example.model.CharacterEmotion
import com.example.model.CharacterLayer
import com.example.model.CharacterPose
import com.example.model.CharacterTemplate
import com.example.model.ChromaHandPose
import com.example.model.ChromaKeyConfig
import com.example.model.ColorGradingConfig
import com.example.model.EasingCurve
import com.example.model.ExportFormat
import com.example.model.ExportResolutionPreset
import com.example.model.MouthViseme
import com.example.model.NormalizedFaceRect
import com.example.model.ParentLinkConfig
import com.example.model.PngRigMode
import com.example.model.ProjectCategory
import com.example.model.PropLayer
import com.example.model.PropSourceType
import com.example.model.SceneKeyframe
import com.example.model.SceneTransitionType
import com.example.model.ShapeLayer
import com.example.model.SpriteCharacterLayer
import com.example.model.StageBgPreset
import com.example.model.StudioProject
import com.example.model.TextOverlayItem
import com.example.model.TextTrackType
import com.example.model.TimelineSnapMode
import com.example.model.VectorShapeKind
import com.example.model.VideoLayer
import com.example.model.VoiceChangerPreset
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs

enum class StudioSheetTab {
    NONE,
    CHARACTERS,
    SCENES_PROPS,
    AUDIO_TTS,
    TEXT_OVERLAYS,
    EXPORT,
    PROJECTS,
    NEW_PROJECT_MODAL
}

enum class KeyframeEditTarget {
    START_POS,
    END_POS
}

enum class SelectedLayerTool {
    NONE,
    POSE_ACTIVITY,
    RIG_ARRANGE,
    LIP_SYNC_HAND,
    MOVE_TRANSFORM,
    COLOR_FILL,
    BLENDING_OPACITY,
    TIMING_KEYFRAMES
}

data class TransitionJunctionSelection(
    val leftClipId: String,
    val rightClipId: String,
    val isBackground: Boolean
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val db = StudioDatabase.getInstance(application)
    private val projectRepo = ProjectRepository(db.projectDao(), db.characterCalibrationDao())
    private val studioPrefs = StudioPreferences(application)
    val audioEngine = AudioMixerAndTtsEngine(application)
    private val videoExporter = VideoExporter(application)

    val studioSettings: StateFlow<StudioSettings> = studioPrefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, StudioSettings())

    val savedProjects: StateFlow<List<StudioProject>> = projectRepo.projectsFlow
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _showHomeScreen = MutableStateFlow(true)
    val showHomeScreen: StateFlow<Boolean> = _showHomeScreen.asStateFlow()

    private val _pendingProjectCategory = MutableStateFlow(ProjectCategory.CARTOON_STORY)
    val pendingProjectCategory: StateFlow<ProjectCategory> = _pendingProjectCategory.asStateFlow()

    private val _project = MutableStateFlow(createStarterProject())
    val project: StateFlow<StudioProject> = _project.asStateFlow()

    private val undoStack = ArrayDeque<StudioProject>()
    private val redoStack = ArrayDeque<StudioProject>()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _playheadSec = MutableStateFlow(0f)
    val playheadSec: StateFlow<Float> = _playheadSec.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isRecordingActivity = MutableStateFlow(false)
    val isRecordingActivity: StateFlow<Boolean> = _isRecordingActivity.asStateFlow()

    val isRecordingMic: StateFlow<Boolean> = audioEngine.isRecordingMic
    val micRecordSec: StateFlow<Float> = audioEngine.micRecordSec

    private var snapModeOverridden = false
    private val _snapMode = MutableStateFlow(TimelineSnapMode.FREE)
    val snapMode: StateFlow<TimelineSnapMode> = _snapMode.asStateFlow()

    private val _snapGuideTimeSec = MutableStateFlow<Float?>(null)
    val snapGuideTimeSec: StateFlow<Float?> = _snapGuideTimeSec.asStateFlow()

    private val _gridSnapEnabled = MutableStateFlow(false)
    val gridSnapEnabled: StateFlow<Boolean> = _gridSnapEnabled.asStateFlow()

    private val _timelineZoom = MutableStateFlow(1.0f)
    val timelineZoom: StateFlow<Float> = _timelineZoom.asStateFlow()

    private val _liveDragHud = MutableStateFlow<String?>(null)
    val liveDragHud: StateFlow<String?> = _liveDragHud.asStateFlow()

    private var _lastEditedClipId: String? = null

    // Unified Selected Layer ID across SpriteChar, Character, Video, Shape, Prop, Scene, Text, Audio
    private val _selectedLayerId = MutableStateFlow<String?>(null)
    val selectedLayerId: StateFlow<String?> = _selectedLayerId.asStateFlow()

    private val _ikModeEnabled = MutableStateFlow(false)
    val ikModeEnabled: StateFlow<Boolean> = _ikModeEnabled.asStateFlow()

    private val _selectedLayerTool = MutableStateFlow(SelectedLayerTool.NONE)
    val selectedLayerTool: StateFlow<SelectedLayerTool> = _selectedLayerTool.asStateFlow()

    private val _keyframeEditTarget = MutableStateFlow(KeyframeEditTarget.START_POS)
    val keyframeEditTarget: StateFlow<KeyframeEditTarget> = _keyframeEditTarget.asStateFlow()

    private val _activeTransitionJunction = MutableStateFlow<TransitionJunctionSelection?>(null)
    val activeTransitionJunction: StateFlow<TransitionJunctionSelection?> = _activeTransitionJunction.asStateFlow()

    private val _activeSheet = MutableStateFlow(StudioSheetTab.NONE)
    val activeSheet: StateFlow<StudioSheetTab> = _activeSheet.asStateFlow()

    private val _audioAmplitude = MutableStateFlow(0f)
    val audioAmplitude: StateFlow<Float> = _audioAmplitude.asStateFlow()

    private val _audioEnvelope = MutableStateFlow(FloatArray(0))
    private val trackEnvelopeCache = HashMap<String, FloatArray>()

    private val _isSynthesizingTts = MutableStateFlow(false)
    val isSynthesizingTts: StateFlow<Boolean> = _isSynthesizingTts.asStateFlow()

    private val _isChangingVoice = MutableStateFlow(false)
    val isChangingVoice: StateFlow<Boolean> = _isChangingVoice.asStateFlow()

    private val _isGeneratingVoiceAnim = MutableStateFlow(false)
    val isGeneratingVoiceAnim: StateFlow<Boolean> = _isGeneratingVoiceAnim.asStateFlow()

    private val _voiceAnimStatus = MutableStateFlow<String?>(null)
    val voiceAnimStatus: StateFlow<String?> = _voiceAnimStatus.asStateFlow()

    private val _voiceAnimTargetCharId = MutableStateFlow<String?>(null)
    val voiceAnimTargetCharId: StateFlow<String?> = _voiceAnimTargetCharId.asStateFlow()

    private var voiceAnimSeedCounter = 0

    init {
        viewModelScope.launch {
            studioPrefs.settingsFlow.collect { s ->
                if (!snapModeOverridden) {
                    _snapMode.value = if (s.magnetSnapDefault) TimelineSnapMode.SNAP else TimelineSnapMode.FREE
                }
            }
        }
    }

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _exportProgress = MutableStateFlow(0f)
    val exportProgress: StateFlow<Float> = _exportProgress.asStateFlow()

    private val _exportStatus = MutableStateFlow("")
    val exportStatus: StateFlow<String> = _exportStatus.asStateFlow()

    private val _lastExportResult = MutableStateFlow<ExportResult?>(null)
    val lastExportResult: StateFlow<ExportResult?> = _lastExportResult.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var playbackJob: Job? = null

    // Preserve existing saved projects cleanly; do not overwrite DB with dummy starter on launch.

    fun clearToast() {
        _toastMessage.value = null
    }

    private fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun openHomeScreen() {
        pausePlayback()
        closeSheet()
        _showHomeScreen.value = true
    }

    fun enterEditorWithProject(proj: StudioProject) {
        loadProject(proj)
        _showHomeScreen.value = false
    }

    fun openNewProjectDialog(category: ProjectCategory = ProjectCategory.CARTOON_STORY) {
        _pendingProjectCategory.value = category
        _activeSheet.value = StudioSheetTab.NEW_PROJECT_MODAL
    }

    fun openSheet(tab: StudioSheetTab) {
        _activeSheet.value = tab
    }

    fun closeSheet() {
        _activeSheet.value = StudioSheetTab.NONE
    }

    fun selectLayer(id: String?) {
        _selectedLayerId.value = id
        val j = _activeTransitionJunction.value
        if (j != null && id != j.rightClipId && id != j.leftClipId) {
            _activeTransitionJunction.value = null
        }
        if (id == null) _selectedLayerTool.value = SelectedLayerTool.NONE
    }

    fun selectTransitionJunction(leftClipId: String, rightClipId: String, isBackground: Boolean) {
        _activeTransitionJunction.value = TransitionJunctionSelection(leftClipId, rightClipId, isBackground)
        selectLayer(rightClipId)
    }

    fun applyMiddleTransition(
        leftClipId: String,
        rightClipId: String,
        isBackground: Boolean,
        transition: SceneTransitionType,
        durationSec: Float
    ) {
        val dur = durationSec.coerceIn(0.15f, 2.5f)
        updateProject(recordUndo = true) { p ->
            if (isBackground) {
                val left = p.sceneKeyframes.firstOrNull { it.id == leftClipId }
                val leftEnd = left?.let { it.timestampSec + it.durationSec }
                p.copy(
                    sceneKeyframes = p.sceneKeyframes.map { sc ->
                        if (sc.id != rightClipId) sc
                        else {
                            val oldEnd = sc.timestampSec + sc.durationSec
                            val snappedStart = if (leftEnd != null && abs(sc.timestampSec - leftEnd) <= 0.45f) leftEnd else sc.timestampSec
                            sc.copy(
                                timestampSec = snappedStart,
                                durationSec = (oldEnd - snappedStart).coerceAtLeast(0.5f),
                                transition = transition,
                                transitionDurationSec = dur
                            )
                        }
                    }.sortedBy { it.timestampSec }
                )
            } else {
                p.copy(
                    videos = p.videos.map { v ->
                        when (v.id) {
                            leftClipId -> v.copy(outTransition = transition, transitionDurationSec = dur)
                            rightClipId -> v.copy(inTransition = transition, transitionDurationSec = dur)
                            else -> v
                        }
                    },
                    spriteCharacters = p.spriteCharacters.map { sp ->
                        when (sp.id) {
                            leftClipId -> sp.copy(outTransition = transition, transitionDurationSec = dur)
                            rightClipId -> sp.copy(inTransition = transition, transitionDurationSec = dur)
                            else -> sp
                        }
                    },
                    characters = p.characters.map { ch ->
                        when (ch.id) {
                            leftClipId -> ch.copy(outTransition = transition, transitionDurationSec = dur)
                            rightClipId -> ch.copy(inTransition = transition, transitionDurationSec = dur)
                            else -> ch
                        }
                    },
                    props = p.props.map { pr ->
                        when (pr.id) {
                            leftClipId -> pr.copy(outTransition = transition, transitionDurationSec = dur)
                            rightClipId -> pr.copy(inTransition = transition, transitionDurationSec = dur)
                            else -> pr
                        }
                    },
                    shapes = p.shapes.map { sh ->
                        when (sh.id) {
                            leftClipId -> sh.copy(outTransition = transition, transitionDurationSec = dur)
                            rightClipId -> sh.copy(inTransition = transition, transitionDurationSec = dur)
                            else -> sh
                        }
                    },
                    textOverlays = p.textOverlays.map { tx ->
                        when (tx.id) {
                            leftClipId -> tx.copy(outTransition = transition, transitionDurationSec = dur)
                            rightClipId -> tx.copy(inTransition = transition, transitionDurationSec = dur)
                            else -> tx
                        }
                    }
                )
            }
        }
        showToast("Middle Transition: ${transition.label}")
    }

    fun setSelectedLayerTool(tool: SelectedLayerTool) {
        _selectedLayerTool.value = if (_selectedLayerTool.value == tool) SelectedLayerTool.NONE else tool
    }

    fun setKeyframeEditTarget(target: KeyframeEditTarget) {
        _keyframeEditTarget.value = target
    }

    fun setSnapMode(mode: TimelineSnapMode) {
        snapModeOverridden = true
        _snapMode.value = mode
        _snapGuideTimeSec.value = null
        if (mode == TimelineSnapMode.AUTO_ARRANGE) {
            autoArrangeSelectedLayer(recordUndo = true)
        } else {
            showToast(
                when (mode) {
                    TimelineSnapMode.FREE -> "Snap Mode: FREE (unrestricted)"
                    TimelineSnapMode.SNAP -> "Snap Mode: SNAP (alignment guides ON)"
                    TimelineSnapMode.AUTO_ARRANGE -> "Auto Arrange"
                }
            )
        }
    }

    fun toggleGridSnap() {
        val next = !_gridSnapEnabled.value
        _gridSnapEnabled.value = next
        showToast(if (next) "Grid Snap (0.5s): ON" else "Grid Snap: OFF")
    }

    fun setTimelineZoom(zoom: Float) {
        _timelineZoom.value = zoom.coerceIn(0.5f, 12.0f)
    }

    fun beginTimelineDrag(clipId: String? = null) {
        _lastEditedClipId = clipId ?: _selectedLayerId.value
        if (undoStack.size >= 40) undoStack.removeFirst()
        undoStack.addLast(_project.value)
        redoStack.clear()
        _canUndo.value = true
        _canRedo.value = false
    }

    fun endTimelineDrag() {
        _liveDragHud.value = null
        _snapGuideTimeSec.value = null
        val targetId = _lastEditedClipId ?: _selectedLayerId.value
        _lastEditedClipId = null
        if (_snapMode.value == TimelineSnapMode.AUTO_ARRANGE && targetId != null) {
            autoArrangeLayerForClip(targetId, recordUndo = false, showFeedback = false)
        }
    }

    fun autoArrangeSelectedLayer(recordUndo: Boolean = true) {
        val proj = _project.value
        val targetId = _selectedLayerId.value ?: run {
            // If no clip is selected, check if exactly one layer category has clips; otherwise prompt clearly.
            val singleClipId = listOfNotNull(
                proj.sceneKeyframes.firstOrNull()?.id,
                proj.videos.firstOrNull()?.id,
                proj.audioTracks.firstOrNull()?.id,
                proj.textOverlays.firstOrNull()?.id,
                proj.spriteCharacters.firstOrNull()?.id,
                proj.characters.firstOrNull()?.id,
                proj.props.firstOrNull()?.id,
                proj.shapes.firstOrNull()?.id
            ).singleOrNull()
            if (singleClipId == null) {
                showToast("AUTO ARRANGE active — select a layer clip to pack gaps")
                return
            }
            singleClipId
        }
        autoArrangeLayerForClip(targetId, recordUndo = recordUndo, showFeedback = true)
    }

    private fun autoArrangeLayerForClip(
        clipId: String,
        recordUndo: Boolean,
        showFeedback: Boolean = true
    ) {
        val cur = _project.value
        val spans = when {
            cur.sceneKeyframes.any { it.id == clipId } ->
                cur.sceneKeyframes.map { TimelineSpanItem(it.id, it.timestampSec, it.timestampSec + it.durationSec, it.isLocked) }
            cur.videos.any { it.id == clipId } ->
                cur.videos.map { TimelineSpanItem(it.id, it.startTimeSec, it.endTimeSec, it.isLocked) }
            cur.audioTracks.any { it.id == clipId } ->
                cur.audioTracks.map { TimelineSpanItem(it.id, it.startTimeSec, it.startTimeSec + it.durationSec, it.isLocked) }
            cur.textOverlays.any { it.id == clipId } ->
                cur.textOverlays.map { TimelineSpanItem(it.id, it.startTimeSec, it.endTimeSec, it.isLocked) }
            cur.spriteCharacters.any { it.id == clipId } ->
                cur.spriteCharacters.map { TimelineSpanItem(it.id, it.startTimeSec, it.endTimeSec, it.isLocked) }
            cur.characters.any { it.id == clipId } ->
                cur.characters.map { TimelineSpanItem(it.id, it.startTimeSec, it.endTimeSec, it.isLocked) }
            cur.props.any { it.id == clipId } ->
                cur.props.map { TimelineSpanItem(it.id, it.startTimeSec, it.endTimeSec, it.isLocked) }
            cur.shapes.any { it.id == clipId } ->
                cur.shapes.map { TimelineSpanItem(it.id, it.startTimeSec, it.endTimeSec, it.isLocked) }
            else -> emptyList()
        }
        if (spans.isEmpty()) return
        val packed = TimelineAndCameraMath.packClipSpansAutoArrange(spans)

        updateProject(recordUndo = recordUndo) { p ->
            var maxEnd = p.durationSec
            val next = when {
                p.sceneKeyframes.any { it.id == clipId } -> {
                    val arranged = p.sceneKeyframes.map { sc ->
                        val (ns, ne) = packed[sc.id] ?: (sc.timestampSec to (sc.timestampSec + sc.durationSec))
                        maxEnd = maxOf(maxEnd, ne)
                        sc.copy(timestampSec = ns, durationSec = (ne - ns).coerceAtLeast(0.5f))
                    }.sortedBy { it.timestampSec }
                    p.copy(sceneKeyframes = arranged, durationSec = maxEnd)
                }
                p.videos.any { it.id == clipId } -> {
                    val arranged = p.videos.map { v ->
                        val (ns, ne) = packed[v.id] ?: (v.startTimeSec to v.endTimeSec)
                        val delta = ns - v.startTimeSec
                        maxEnd = maxOf(maxEnd, ne)
                        v.copy(
                            startTimeSec = ns,
                            endTimeSec = ne,
                            activityKeyframes = v.activityKeyframes.map { it.copy(timeSec = (it.timeSec + delta).coerceAtLeast(0f)) }
                        )
                    }.sortedBy { it.startTimeSec }
                    p.copy(videos = arranged, durationSec = maxEnd)
                }
                p.audioTracks.any { it.id == clipId } -> {
                    val arranged = p.audioTracks.map { a ->
                        val (ns, ne) = packed[a.id] ?: (a.startTimeSec to (a.startTimeSec + a.durationSec))
                        maxEnd = maxOf(maxEnd, ne)
                        a.copy(startTimeSec = ns, durationSec = (ne - ns).coerceAtLeast(0.4f))
                    }.sortedBy { it.startTimeSec }
                    p.copy(audioTracks = arranged, durationSec = maxEnd)
                }
                p.textOverlays.any { it.id == clipId } -> {
                    val arranged = p.textOverlays.map { tx ->
                        val (ns, ne) = packed[tx.id] ?: (tx.startTimeSec to tx.endTimeSec)
                        maxEnd = maxOf(maxEnd, ne)
                        tx.copy(startTimeSec = ns, endTimeSec = ne)
                    }.sortedBy { it.startTimeSec }
                    p.copy(textOverlays = arranged, durationSec = maxEnd)
                }
                p.spriteCharacters.any { it.id == clipId } -> {
                    val arranged = p.spriteCharacters.map { sp ->
                        val (ns, ne) = packed[sp.id] ?: (sp.startTimeSec to sp.endTimeSec)
                        val delta = ns - sp.startTimeSec
                        maxEnd = maxOf(maxEnd, ne)
                        sp.copy(
                            startTimeSec = ns,
                            endTimeSec = ne,
                            activityKeyframes = sp.activityKeyframes.map { it.copy(timeSec = (it.timeSec + delta).coerceAtLeast(0f)) }
                        )
                    }.sortedBy { it.startTimeSec }
                    p.copy(spriteCharacters = arranged, durationSec = maxEnd)
                }
                p.characters.any { it.id == clipId } -> {
                    val arranged = p.characters.map { ch ->
                        val (ns, ne) = packed[ch.id] ?: (ch.startTimeSec to ch.endTimeSec)
                        val delta = ns - ch.startTimeSec
                        maxEnd = maxOf(maxEnd, ne)
                        ch.copy(
                            startTimeSec = ns,
                            endTimeSec = ne,
                            activityKeyframes = ch.activityKeyframes.map { it.copy(timeSec = (it.timeSec + delta).coerceAtLeast(0f)) }
                        )
                    }.sortedBy { it.startTimeSec }
                    p.copy(characters = arranged, durationSec = maxEnd)
                }
                p.props.any { it.id == clipId } -> {
                    val arranged = p.props.map { pr ->
                        val (ns, ne) = packed[pr.id] ?: (pr.startTimeSec to pr.endTimeSec)
                        val delta = ns - pr.startTimeSec
                        maxEnd = maxOf(maxEnd, ne)
                        pr.copy(
                            startTimeSec = ns,
                            endTimeSec = ne,
                            activityKeyframes = pr.activityKeyframes.map { it.copy(timeSec = (it.timeSec + delta).coerceAtLeast(0f)) }
                        )
                    }.sortedBy { it.startTimeSec }
                    p.copy(props = arranged, durationSec = maxEnd)
                }
                p.shapes.any { it.id == clipId } -> {
                    val arranged = p.shapes.map { sh ->
                        val (ns, ne) = packed[sh.id] ?: (sh.startTimeSec to sh.endTimeSec)
                        val delta = ns - sh.startTimeSec
                        maxEnd = maxOf(maxEnd, ne)
                        sh.copy(
                            startTimeSec = ns,
                            endTimeSec = ne,
                            activityKeyframes = sh.activityKeyframes.map { it.copy(timeSec = (it.timeSec + delta).coerceAtLeast(0f)) }
                        )
                    }.sortedBy { it.startTimeSec }
                    p.copy(shapes = arranged, durationSec = maxEnd)
                }
                else -> p
            }
            viewModelScope.launch { rebuildAudioEnvelope(next) }
            next
        }
        if (showFeedback) {
            showToast("Auto-arranged selected layer (locked clips preserved)")
        }
    }

    private fun updateDragHudForClip(id: String, proj: StudioProject) {
        val span: Pair<Float, Float>? = when {
            proj.sceneKeyframes.any { it.id == id } -> proj.sceneKeyframes.first { it.id == id }.let { it.timestampSec to (it.timestampSec + it.durationSec) }
            proj.videos.any { it.id == id } -> proj.videos.first { it.id == id }.let { it.startTimeSec to it.endTimeSec }
            proj.spriteCharacters.any { it.id == id } -> proj.spriteCharacters.first { it.id == id }.let { it.startTimeSec to it.endTimeSec }
            proj.characters.any { it.id == id } -> proj.characters.first { it.id == id }.let { it.startTimeSec to it.endTimeSec }
            proj.shapes.any { it.id == id } -> proj.shapes.first { it.id == id }.let { it.startTimeSec to it.endTimeSec }
            proj.props.any { it.id == id } -> proj.props.first { it.id == id }.let { it.startTimeSec to it.endTimeSec }
            proj.textOverlays.any { it.id == id } -> proj.textOverlays.first { it.id == id }.let { it.startTimeSec to it.endTimeSec }
            proj.audioTracks.any { it.id == id } -> proj.audioTracks.first { it.id == id }.let { it.startTimeSec to (it.startTimeSec + it.durationSec) }
            else -> null
        }
        _liveDragHud.value = span?.let { (s, e) ->
            "${String.format("%.1fs", s)} → ${String.format("%.1fs", e)}  •  Dur ${String.format("%.1fs", (e - s).coerceAtLeast(0.1f))}"
        }
    }

    // ==================== UNDO / REDO ====================

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack.addLast(_project.value)
        val prev = undoStack.removeLast()
        _project.value = prev
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
        viewModelScope.launch {
            projectRepo.saveProject(prev)
            rebuildAudioEnvelope(prev)
        }
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack.addLast(_project.value)
        val next = redoStack.removeLast()
        _project.value = next
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
        viewModelScope.launch {
            projectRepo.saveProject(next)
            rebuildAudioEnvelope(next)
        }
    }

    private fun updateProject(recordUndo: Boolean = true, transform: (StudioProject) -> StudioProject) {
        val current = _project.value
        val next = transform(current).copy(updatedAtMs = System.currentTimeMillis())
        if (next == current) return
        if (recordUndo) {
            if (undoStack.size >= 40) undoStack.removeFirst()
            undoStack.addLast(current)
            redoStack.clear()
            _canUndo.value = true
            _canRedo.value = false
        }
        _project.value = next
        viewModelScope.launch { projectRepo.saveProject(next) }
    }

    // ==================== LOCK & VISIBILITY HELPERS ====================

    private fun isLayerLocked(id: String, proj: StudioProject = _project.value): Boolean {
        proj.videos.firstOrNull { it.id == id }?.let { return it.isLocked }
        proj.spriteCharacters.firstOrNull { it.id == id }?.let { return it.isLocked }
        proj.characters.firstOrNull { it.id == id }?.let { return it.isLocked }
        proj.shapes.firstOrNull { it.id == id }?.let { return it.isLocked }
        proj.props.firstOrNull { it.id == id }?.let { return it.isLocked }
        proj.sceneKeyframes.firstOrNull { it.id == id }?.let { return it.isLocked }
        proj.textOverlays.firstOrNull { it.id == id }?.let { return it.isLocked }
        proj.audioTracks.firstOrNull { it.id == id }?.let { return it.isLocked }
        return false
    }

    fun toggleLayerLock(id: String) {
        updateProject { proj ->
            proj.copy(
                videos = proj.videos.map { if (it.id == id) it.copy(isLocked = !it.isLocked) else it },
                spriteCharacters = proj.spriteCharacters.map { if (it.id == id) it.copy(isLocked = !it.isLocked) else it },
                characters = proj.characters.map { if (it.id == id) it.copy(isLocked = !it.isLocked) else it },
                shapes = proj.shapes.map { if (it.id == id) it.copy(isLocked = !it.isLocked) else it },
                props = proj.props.map { if (it.id == id) it.copy(isLocked = !it.isLocked) else it },
                sceneKeyframes = proj.sceneKeyframes.map { if (it.id == id) it.copy(isLocked = !it.isLocked) else it },
                textOverlays = proj.textOverlays.map { if (it.id == id) it.copy(isLocked = !it.isLocked) else it },
                audioTracks = proj.audioTracks.map { if (it.id == id) it.copy(isLocked = !it.isLocked) else it }
            )
        }
        val lockedNow = isLayerLocked(id)
        showToast(if (lockedNow) "Layer Locked" else "Layer Unlocked")
    }

    fun toggleLayerVisibility(id: String) {
        updateProject { proj ->
            val updated = proj.copy(
                videos = proj.videos.map { if (it.id == id) it.copy(isVisible = !it.isVisible) else it },
                spriteCharacters = proj.spriteCharacters.map { if (it.id == id) it.copy(isVisible = !it.isVisible) else it },
                characters = proj.characters.map { if (it.id == id) it.copy(isVisible = !it.isVisible) else it },
                shapes = proj.shapes.map { if (it.id == id) it.copy(isVisible = !it.isVisible) else it },
                props = proj.props.map { if (it.id == id) it.copy(isVisible = !it.isVisible) else it },
                sceneKeyframes = proj.sceneKeyframes.map { if (it.id == id) it.copy(isVisible = !it.isVisible) else it },
                textOverlays = proj.textOverlays.map { if (it.id == id) it.copy(isVisible = !it.isVisible) else it },
                audioTracks = proj.audioTracks.map { if (it.id == id) it.copy(isVisible = !it.isVisible) else it }
            )
            viewModelScope.launch { rebuildAudioEnvelope(updated) }
            updated
        }
    }

    // ==================== TIMELINE, PLAYBACK & LIVE RECORDING ====================

    fun togglePlayPause() {
        if (_isPlaying.value) {
            pausePlayback()
        } else {
            startPlayback(recording = false)
        }
    }

    fun toggleRecordActivity() {
        if (_isRecordingActivity.value) {
            pausePlayback()
            showToast("Activity recorded! Press Play to watch.")
        } else {
            if (_playheadSec.value >= _project.value.durationSec - 0.3f) {
                _playheadSec.value = 0f
            }
            snapshotActivityKeyframeAtCurrentTime()
            startPlayback(recording = true)
            showToast("REC ON — Move character or switch poses to record activity!")
        }
    }

    private fun startPlayback(recording: Boolean) {
        if (_isPlaying.value) return
        _isPlaying.value = true
        _isRecordingActivity.value = recording
        val proj = _project.value
        val cur = _playheadSec.value
        val voiceTrack = proj.audioTracks.firstOrNull { !it.isBgm && it.isVisible && !it.isMuted && cur >= it.startTimeSec && cur <= it.startTimeSec + it.durationSec }
            ?: proj.audioTracks.firstOrNull { !it.isBgm && it.isVisible && !it.isMuted }
        val bgmTrack = proj.audioTracks.firstOrNull { it.isBgm && it.isVisible && !it.isMuted && cur >= it.startTimeSec && cur <= it.startTimeSec + it.durationSec }
            ?: proj.audioTracks.firstOrNull { it.isBgm && it.isVisible && !it.isMuted }
        val voiceSeek = if (voiceTrack != null) (cur - voiceTrack.startTimeSec).coerceAtLeast(0f) else 0f
        audioEngine.startTimelineAudioPlayback(
            voicePath = if (voiceTrack != null && cur >= voiceTrack.startTimeSec - 0.1f && cur <= voiceTrack.startTimeSec + voiceTrack.durationSec) voiceTrack.filePath else null,
            voiceVolume = voiceTrack?.volume ?: 1f,
            bgmPath = bgmTrack?.filePath,
            bgmVolume = bgmTrack?.volume ?: 0.35f,
            seekSec = voiceSeek,
            voiceTrimStartSec = voiceTrack?.trimStartSec ?: 0f,
            voiceSpeed = voiceTrack?.speed ?: 1.0f,
            bgmTrimStartSec = bgmTrack?.trimStartSec ?: 0f,
            bgmSpeed = bgmTrack?.speed ?: 1.0f
        )

        val voiceRanges = proj.audioTracks
            .filter { !it.isBgm && it.isVisible && !it.isMuted }
            .map { it.startTimeSec to (it.startTimeSec + it.durationSec) }

        fun trackFadeGain(track: AudioTrackItem?, tSec: Float): Float {
            if (track == null || !track.isVisible || track.isMuted) return 0f
            val local = tSec - track.startTimeSec
            if (local < 0f || local > track.durationSec) return 0f
            var g = 1f
            if (track.fadeInSec > 0.01f && local < track.fadeInSec) {
                g *= (local / track.fadeInSec).coerceIn(0f, 1f)
            }
            if (track.fadeOutSec > 0.01f && local > track.durationSec - track.fadeOutSec) {
                g *= ((track.durationSec - local) / track.fadeOutSec).coerceIn(0f, 1f)
            }
            return g.coerceIn(0f, 1f)
        }

        playbackJob = viewModelScope.launch {
            val startTime = _playheadSec.value
            val startWallMs = System.currentTimeMillis()
            while (isActive && _isPlaying.value) {
                val elapsed = (System.currentTimeMillis() - startWallMs) / 1000f
                val current = startTime + elapsed
                val dur = _project.value.durationSec
                if (current >= dur) {
                    _playheadSec.value = if (recording) dur else 0f
                    pausePlayback()
                    break
                } else {
                    _playheadSec.value = current
                    updateLiveAmplitude(current)
                    val vGain = (voiceTrack?.volume ?: 0f) * trackFadeGain(voiceTrack, current)
                    val bDuck = if (bgmTrack?.autoDuckingEnabled == true) {
                        AudioMixerAndTtsEngine.computeAutoDuckingMultiplier(current, voiceRanges)
                    } else 1f
                    val bGain = (bgmTrack?.volume ?: 0f) * trackFadeGain(bgmTrack, current) * bDuck
                    audioEngine.updatePlaybackVolumes(vGain, bGain)
                }
                delay(33L)
            }
        }
    }

    fun pausePlayback() {
        _isPlaying.value = false
        _isRecordingActivity.value = false
        playbackJob?.cancel()
        playbackJob = null
        audioEngine.stopTimelineAudioPlayback()
        if (!isRecordingMic.value) {
            _audioAmplitude.value = 0f
        }
    }

    fun stopPlayback() {
        pausePlayback()
        _playheadSec.value = 0f
    }

    fun jumpToStart() = seekTo(0f)
    fun jumpToEnd() = seekTo(_project.value.durationSec)

    fun beginPlayheadScrub() {
        if (_isPlaying.value) {
            pausePlayback()
        }
    }

    fun seekTo(sec: Float) {
        val clamped = sec.coerceIn(0f, _project.value.durationSec.coerceAtLeast(1f))
        _playheadSec.value = clamped
        updateLiveAmplitude(clamped)
    }

    private fun updateLiveAmplitude(timeSec: Float) {
        if (isRecordingMic.value) return
        val env = _audioEnvelope.value
        if (env.isEmpty()) {
            _audioAmplitude.value = 0f
            return
        }
        val frameIdx = (timeSec * 30f).toInt()
        _audioAmplitude.value = if (frameIdx in env.indices) env[frameIdx] else 0f
    }

    private suspend fun rebuildAudioEnvelope(proj: StudioProject) {
        val totalFrames = (proj.durationSec * 30f).toInt().coerceAtLeast(30)
        val combined = FloatArray(totalFrames)
        for (track in proj.audioTracks) {
            if (track.isBgm || !track.isVisible || track.isMuted || track.filePath.isBlank()) continue
            val env = trackEnvelopeCache[track.filePath] ?: run {
                val (_, e) = audioEngine.analyzeAudioFile(track.filePath)
                trackEnvelopeCache[track.filePath] = e
                e
            }
            if (env.isEmpty()) continue
            val startFrame = (track.startTimeSec * 30f).toInt().coerceAtLeast(0)
            val maxFrames = (track.durationSec * 30f).toInt().coerceAtLeast(1)
            val trimFrames = (track.trimStartSec * 30f).toInt().coerceIn(0, (env.size - 1).coerceAtLeast(0))
            val spd = track.speed.coerceIn(0.5f, 2.0f)
            val avail = (env.size - trimFrames).coerceAtLeast(1)
            val count = minOf((avail / spd).toInt().coerceAtLeast(1), maxFrames)
            for (i in 0 until count) {
                val dst = startFrame + i
                if (dst >= totalFrames) break
                val srcIdx = (trimFrames + (i * spd).toInt()).coerceIn(0, env.lastIndex)
                val v = (env[srcIdx] * track.volume).coerceIn(0f, 1f)
                if (v > combined[dst]) combined[dst] = v
            }
        }
        _audioEnvelope.value = combined
    }

    /**
     * Records a timestamped ActivityKeyframe at playheadSec for ANY selected layer
     * (Chroma Sprite Character, Vector Character, Shape, or Prop).
     */
    fun snapshotActivityKeyframeAtCurrentTime() {
        val id = _selectedLayerId.value ?: return
        if (isLayerLocked(id)) {
            showToast("Layer is locked — unlock to add keyframe")
            return
        }
        val t = _playheadSec.value
        val proj = _project.value

        fun existingEasing(list: List<ActivityKeyframe>): EasingCurve {
            return list.firstOrNull { abs(it.timeSec - t) < 0.08f }?.easing
                ?: list.lastOrNull { it.timeSec <= t }?.easing
                ?: EasingCurve.LINEAR
        }

        proj.spriteCharacters.firstOrNull { it.id == id }?.let { sp ->
            val eval = ChromaToonsSpriteRig.evaluateActivity(
                sp.startTimeSec, sp.endTimeSec, sp.startX, sp.startY, sp.endX, sp.endY,
                sp.scale, sp.flippedHorizontal, sp.pose, sp.handPose, sp.isSpeaking, sp.smoothMotion,
                sp.activityKeyframes, t,
                baseRotationDeg = sp.rotationDeg,
                baseEmotion = sp.emotion,
                baseEyeBlink = sp.eyeBlink,
                baseEyeGazeX = sp.eyeGazeX,
                baseEyeGazeY = sp.eyeGazeY,
                baseEyebrowRaise = sp.eyebrowRaise,
                baseEyebrowTiltDeg = sp.eyebrowTiltDeg,
                baseHeadTiltDeg = sp.headTiltDeg,
                baseFlippedVertical = sp.flippedVertical,
                baseIkOffsets = sp.ikOffsets
            )
            val kf = ActivityKeyframe(
                timeSec = t,
                x = eval.x,
                y = eval.y,
                scale = eval.scale,
                rotationDeg = eval.rotationDeg,
                flippedHorizontal = eval.flipped,
                flippedVertical = eval.flippedVertical,
                pose = eval.pose,
                emotion = eval.emotion,
                handPose = eval.handPose,
                isSpeaking = eval.isSpeaking,
                viseme = eval.viseme,
                speakEnergy = eval.speakEnergy,
                eyeBlink = eval.eyeBlink,
                eyeGazeX = eval.eyeGazeX,
                eyeGazeY = eval.eyeGazeY,
                eyebrowRaise = eval.eyebrowRaise,
                eyebrowTiltDeg = eval.eyebrowTiltDeg,
                headTiltDeg = eval.headTiltDeg,
                easing = existingEasing(sp.activityKeyframes),
                ikOffsets = eval.ikOffsets,
                parentAttached = eval.parentAttached
            )
            upsertSpriteKeyframe(id, kf)
            if (!_isRecordingActivity.value) showToast("Keyframe @ ${String.format("%.1fs", t)}")
            return
        }

        proj.characters.firstOrNull { it.id == id }?.let { ch ->
            val eval = ChromaToonsSpriteRig.evaluateActivity(
                ch.startTimeSec, ch.endTimeSec, ch.startX, ch.startY, ch.endX, ch.endY,
                ch.scale, ch.flippedHorizontal, ch.pose, ChromaHandPose.NEUTRAL, ch.isSpeaking, ch.smoothMotion,
                ch.activityKeyframes, t,
                baseRotationDeg = ch.rotationDeg,
                baseEmotion = ch.emotion,
                baseEyeBlink = ch.eyeBlink,
                baseEyeGazeX = ch.eyeGazeX,
                baseEyeGazeY = ch.eyeGazeY,
                baseEyebrowRaise = ch.eyebrowRaise,
                baseEyebrowTiltDeg = ch.eyebrowTiltDeg,
                baseHeadTiltDeg = ch.headTiltDeg,
                baseFlippedVertical = ch.flippedVertical,
                baseIkOffsets = ch.ikOffsets
            )
            val kf = ActivityKeyframe(
                timeSec = t,
                x = eval.x,
                y = eval.y,
                scale = eval.scale,
                rotationDeg = eval.rotationDeg,
                flippedHorizontal = eval.flipped,
                flippedVertical = eval.flippedVertical,
                pose = eval.pose,
                emotion = eval.emotion,
                isSpeaking = eval.isSpeaking,
                viseme = eval.viseme,
                speakEnergy = eval.speakEnergy,
                eyeBlink = eval.eyeBlink,
                eyeGazeX = eval.eyeGazeX,
                eyeGazeY = eval.eyeGazeY,
                eyebrowRaise = eval.eyebrowRaise,
                eyebrowTiltDeg = eval.eyebrowTiltDeg,
                headTiltDeg = eval.headTiltDeg,
                easing = existingEasing(ch.activityKeyframes),
                ikOffsets = eval.ikOffsets,
                parentAttached = eval.parentAttached
            )
            upsertCharacterKeyframe(id, kf)
            if (!_isRecordingActivity.value) showToast("Keyframe @ ${String.format("%.1fs", t)}")
            return
        }

        proj.shapes.firstOrNull { it.id == id }?.let { sh ->
            val eval = ChromaToonsSpriteRig.evaluateActivity(
                sh.startTimeSec, sh.endTimeSec, sh.startX, sh.startY, sh.endX, sh.endY,
                sh.scale, sh.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, sh.smoothMotion,
                sh.activityKeyframes, t, sh.rotationDeg, baseFlippedVertical = sh.flippedVertical
            )
            val kf = ActivityKeyframe(
                timeSec = t,
                x = eval.x,
                y = eval.y,
                scale = eval.scale,
                rotationDeg = eval.rotationDeg,
                flippedHorizontal = eval.flipped,
                flippedVertical = eval.flippedVertical,
                easing = existingEasing(sh.activityKeyframes),
                parentAttached = eval.parentAttached
            )
            upsertShapeKeyframe(id, kf)
            if (!_isRecordingActivity.value) showToast("Shape keyframe @ ${String.format("%.1fs", t)}")
            return
        }

        proj.props.firstOrNull { it.id == id }?.let { pr ->
            val eval = ChromaToonsSpriteRig.evaluateActivity(
                pr.startTimeSec, pr.endTimeSec, pr.startX, pr.startY, pr.endX, pr.endY,
                pr.scale, pr.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, pr.smoothMotion,
                pr.activityKeyframes, t, pr.rotationDeg, baseFlippedVertical = pr.flippedVertical
            )
            val kf = ActivityKeyframe(
                timeSec = t,
                x = eval.x,
                y = eval.y,
                scale = eval.scale,
                rotationDeg = eval.rotationDeg,
                flippedHorizontal = eval.flipped,
                flippedVertical = eval.flippedVertical,
                easing = existingEasing(pr.activityKeyframes),
                parentAttached = eval.parentAttached
            )
            upsertPropKeyframe(id, kf)
            if (!_isRecordingActivity.value) showToast("Prop keyframe @ ${String.format("%.1fs", t)}")
            return
        }

        proj.videos.firstOrNull { it.id == id }?.let { vid ->
            val eval = ChromaToonsSpriteRig.evaluateActivity(
                vid.startTimeSec, vid.endTimeSec, vid.startX, vid.startY, vid.endX, vid.endY,
                vid.scale, vid.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, vid.smoothMotion,
                vid.activityKeyframes, t, vid.rotationDeg, baseFlippedVertical = vid.flippedVertical
            )
            val kf = ActivityKeyframe(
                timeSec = t,
                x = eval.x,
                y = eval.y,
                scale = eval.scale,
                rotationDeg = eval.rotationDeg,
                flippedHorizontal = eval.flipped,
                flippedVertical = eval.flippedVertical,
                easing = existingEasing(vid.activityKeyframes),
                parentAttached = eval.parentAttached
            )
            upsertVideoKeyframe(id, kf)
            if (!_isRecordingActivity.value) showToast("Video keyframe @ ${String.format("%.1fs", t)}")
        }
    }

    fun seekToKeyframe(timeSec: Float) {
        beginPlayheadScrub()
        seekTo(timeSec)
    }

    private fun selectedLayerKeyframes(proj: StudioProject, id: String): List<ActivityKeyframe> {
        return proj.spriteCharacters.firstOrNull { it.id == id }?.activityKeyframes
            ?: proj.characters.firstOrNull { it.id == id }?.activityKeyframes
            ?: proj.props.firstOrNull { it.id == id }?.activityKeyframes
            ?: proj.shapes.firstOrNull { it.id == id }?.activityKeyframes
            ?: proj.videos.firstOrNull { it.id == id }?.activityKeyframes
            ?: emptyList()
    }

    fun jumpToPrevKeyframe() {
        val id = _selectedLayerId.value ?: return
        val t = _playheadSec.value
        val kfs = selectedLayerKeyframes(_project.value, id).sortedBy { it.timeSec }
        val target = kfs.lastOrNull { it.timeSec < t - 0.04f }
        if (target != null) {
            seekToKeyframe(target.timeSec)
        } else {
            showToast("No earlier keyframe")
        }
    }

    fun jumpToNextKeyframe() {
        val id = _selectedLayerId.value ?: return
        val t = _playheadSec.value
        val kfs = selectedLayerKeyframes(_project.value, id).sortedBy { it.timeSec }
        val target = kfs.firstOrNull { it.timeSec > t + 0.04f }
        if (target != null) {
            seekToKeyframe(target.timeSec)
        } else {
            showToast("No later keyframe")
        }
    }

    fun deleteKeyframeAtPlayhead() {
        val id = _selectedLayerId.value ?: return
        if (isLayerLocked(id)) {
            showToast("Layer is locked")
            return
        }
        val t = _playheadSec.value
        val kfs = selectedLayerKeyframes(_project.value, id)
        val target = kfs.minByOrNull { abs(it.timeSec - t) }
        if (target == null || abs(target.timeSec - t) > 0.35f) {
            showToast("Move playhead onto a keyframe to delete")
            return
        }
        val targetTime = target.timeSec
        updateProject { proj ->
            proj.copy(
                spriteCharacters = proj.spriteCharacters.map { if (it.id == id) it.copy(activityKeyframes = it.activityKeyframes.filterNot { k -> k.timeSec == targetTime }) else it },
                characters = proj.characters.map { if (it.id == id) it.copy(activityKeyframes = it.activityKeyframes.filterNot { k -> k.timeSec == targetTime }) else it },
                props = proj.props.map { if (it.id == id) it.copy(activityKeyframes = it.activityKeyframes.filterNot { k -> k.timeSec == targetTime }) else it },
                shapes = proj.shapes.map { if (it.id == id) it.copy(activityKeyframes = it.activityKeyframes.filterNot { k -> k.timeSec == targetTime }) else it },
                videos = proj.videos.map { if (it.id == id) it.copy(activityKeyframes = it.activityKeyframes.filterNot { k -> k.timeSec == targetTime }) else it }
            )
        }
        showToast("Deleted keyframe @ ${String.format("%.1fs", targetTime)}")
    }

    fun toggleKeyframeParentAttachedAtPlayhead() {
        val id = _selectedLayerId.value ?: return
        if (isLayerLocked(id)) return
        val t = _playheadSec.value
        val proj = _project.value
        proj.props.firstOrNull { it.id == id }?.let { pr ->
            val eval = ChromaToonsSpriteRig.evaluateActivity(
                pr.startTimeSec, pr.endTimeSec, pr.startX, pr.startY, pr.endX, pr.endY,
                pr.scale, pr.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, pr.smoothMotion,
                pr.activityKeyframes, t, pr.rotationDeg, baseFlippedVertical = pr.flippedVertical
            )
            val nextAttach = !eval.parentAttached
            val kf = ActivityKeyframe(
                timeSec = t,
                x = eval.x,
                y = eval.y,
                scale = eval.scale,
                rotationDeg = eval.rotationDeg,
                flippedHorizontal = eval.flipped,
                flippedVertical = eval.flippedVertical,
                easing = pr.activityKeyframes.firstOrNull { abs(it.timeSec - t) < 0.08f }?.easing ?: EasingCurve.LINEAR,
                parentAttached = nextAttach
            )
            upsertPropKeyframe(id, kf)
            showToast(if (nextAttach) "Attached @ ${String.format("%.1fs", t)}" else "Detached @ ${String.format("%.1fs", t)}")
        }
    }

    private fun upsertSpriteKeyframe(id: String, kf: ActivityKeyframe) {
        updateProject(recordUndo = !_isRecordingActivity.value) { proj ->
            proj.copy(spriteCharacters = proj.spriteCharacters.map { sp ->
                if (sp.id != id) sp
                else {
                    val filtered = sp.activityKeyframes.filterNot { abs(it.timeSec - kf.timeSec) < 0.08f }
                    sp.copy(activityKeyframes = (filtered + kf).sortedBy { it.timeSec })
                }
            })
        }
    }

    private fun upsertCharacterKeyframe(id: String, kf: ActivityKeyframe) {
        updateProject(recordUndo = !_isRecordingActivity.value) { proj ->
            proj.copy(characters = proj.characters.map { ch ->
                if (ch.id != id) ch
                else {
                    val filtered = ch.activityKeyframes.filterNot { abs(it.timeSec - kf.timeSec) < 0.08f }
                    ch.copy(activityKeyframes = (filtered + kf).sortedBy { it.timeSec })
                }
            })
        }
    }

    private fun upsertShapeKeyframe(id: String, kf: ActivityKeyframe) {
        updateProject(recordUndo = !_isRecordingActivity.value) { proj ->
            proj.copy(shapes = proj.shapes.map { sh ->
                if (sh.id != id) sh
                else {
                    val filtered = sh.activityKeyframes.filterNot { abs(it.timeSec - kf.timeSec) < 0.08f }
                    sh.copy(activityKeyframes = (filtered + kf).sortedBy { it.timeSec })
                }
            })
        }
    }

    private fun upsertPropKeyframe(id: String, kf: ActivityKeyframe) {
        updateProject(recordUndo = !_isRecordingActivity.value) { proj ->
            proj.copy(props = proj.props.map { pr ->
                if (pr.id != id) pr
                else {
                    val filtered = pr.activityKeyframes.filterNot { abs(it.timeSec - kf.timeSec) < 0.08f }
                    pr.copy(activityKeyframes = (filtered + kf).sortedBy { it.timeSec })
                }
            })
        }
    }

    private fun upsertVideoKeyframe(id: String, kf: ActivityKeyframe) {
        updateProject(recordUndo = !_isRecordingActivity.value) { proj ->
            proj.copy(videos = proj.videos.map { vid ->
                if (vid.id != id) vid
                else {
                    val filtered = vid.activityKeyframes.filterNot { abs(it.timeSec - kf.timeSec) < 0.08f }
                    vid.copy(activityKeyframes = (filtered + kf).sortedBy { it.timeSec })
                }
            })
        }
    }

    fun clearRecordedActivity() {
        val id = _selectedLayerId.value ?: return
        if (isLayerLocked(id)) {
            showToast("Layer is locked — unlock first")
            return
        }
        updateProject { proj ->
            proj.copy(
                videos = proj.videos.map { if (it.id == id) it.copy(activityKeyframes = emptyList()) else it },
                spriteCharacters = proj.spriteCharacters.map { if (it.id == id) it.copy(activityKeyframes = emptyList()) else it },
                characters = proj.characters.map { if (it.id == id) it.copy(activityKeyframes = emptyList()) else it },
                shapes = proj.shapes.map { if (it.id == id) it.copy(activityKeyframes = emptyList()) else it },
                props = proj.props.map { if (it.id == id) it.copy(activityKeyframes = emptyList()) else it }
            )
        }
        showToast("Cleared keyframes for selected layer")
    }

    // ==================== MAGNETIC TIMELINE CLIP EDITING (VN/CAPCUT STYLE) ====================

    private fun collectSnapEdges(proj: StudioProject, excludeId: String?): List<Float> {
        val edges = ArrayList<Float>(36)
        edges.add(0f)
        edges.add(_playheadSec.value)
        edges.add(proj.durationSec)
        proj.videos.forEach {
            if (it.id != excludeId) {
                edges.add(it.startTimeSec)
                edges.add(it.endTimeSec)
                it.activityKeyframes.forEach { kf -> edges.add(kf.timeSec) }
            }
        }
        proj.sceneKeyframes.forEach {
            if (it.id != excludeId) {
                edges.add(it.timestampSec)
                edges.add(it.timestampSec + it.durationSec)
            }
        }
        proj.spriteCharacters.forEach {
            if (it.id != excludeId) {
                edges.add(it.startTimeSec)
                edges.add(it.endTimeSec)
                it.activityKeyframes.forEach { kf -> edges.add(kf.timeSec) }
            }
        }
        proj.characters.forEach {
            if (it.id != excludeId) {
                edges.add(it.startTimeSec)
                edges.add(it.endTimeSec)
                it.activityKeyframes.forEach { kf -> edges.add(kf.timeSec) }
            }
        }
        proj.shapes.forEach {
            if (it.id != excludeId) {
                edges.add(it.startTimeSec)
                edges.add(it.endTimeSec)
                it.activityKeyframes.forEach { kf -> edges.add(kf.timeSec) }
            }
        }
        proj.props.forEach {
            if (it.id != excludeId) {
                edges.add(it.startTimeSec)
                edges.add(it.endTimeSec)
                it.activityKeyframes.forEach { kf -> edges.add(kf.timeSec) }
            }
        }
        proj.textOverlays.forEach {
            if (it.id != excludeId) {
                edges.add(it.startTimeSec)
                edges.add(it.endTimeSec)
            }
        }
        proj.audioTracks.forEach {
            if (it.id != excludeId) {
                edges.add(it.startTimeSec)
                edges.add(it.startTimeSec + it.durationSec)
            }
        }
        return edges
    }

    private fun snapTime(
        rawSec: Float,
        excludeId: String?,
        proj: StudioProject,
        trackWidthPx: Float = 800f
    ): Float {
        val tol = TimelineAndCameraMath.computeSnapToleranceSec(proj.durationSec, trackWidthPx)
        val res = TimelineAndCameraMath.snapEdgeTimestamp(
            rawSec = rawSec,
            snapMode = _snapMode.value,
            snapEdges = collectSnapEdges(proj, excludeId),
            toleranceSec = tol,
            gridSnapEnabled = _gridSnapEnabled.value
        )
        _snapGuideTimeSec.value = res.guideTimeSec
        return res.valueSec
    }

    /**
     * Slides ANY clip (Video, Scene, Character, Sprite, Shape, Prop, Text, Audio) horizontally on the timeline
     * preserving duration, with 3-mode snap (FREE / SNAP with alignment guide / AUTO ARRANGE).
     */
    fun moveClipTiming(id: String, rawNewStartSec: Float, trackWidthPx: Float = 800f) {
        if (isLayerLocked(id)) return
        _lastEditedClipId = id
        val proj = _project.value
        val edges = collectSnapEdges(proj, id)
        val tol = TimelineAndCameraMath.computeSnapToleranceSec(proj.durationSec, trackWidthPx)

        fun snapSpanStart(startProposal: Float, clipDur: Float): Float {
            val res = TimelineAndCameraMath.snapMoveClipStart(
                rawStartSec = startProposal,
                clipDurationSec = clipDur,
                snapMode = _snapMode.value,
                snapEdges = edges,
                toleranceSec = tol,
                gridSnapEnabled = _gridSnapEnabled.value
            )
            _snapGuideTimeSec.value = res.guideTimeSec
            return res.valueSec
        }

        updateProject(recordUndo = false) { p ->
            var expandedDur = p.durationSec
            val updated = p.copy(
                videos = p.videos.map { vid ->
                    if (vid.id != id) vid
                    else {
                        val d = (vid.endTimeSec - vid.startTimeSec).coerceAtLeast(0.4f)
                        val ns = snapSpanStart(rawNewStartSec, d)
                        val delta = ns - vid.startTimeSec
                        expandedDur = maxOf(expandedDur, ns + d)
                        vid.copy(
                            startTimeSec = ns,
                            endTimeSec = ns + d,
                            activityKeyframes = vid.activityKeyframes.map { it.copy(timeSec = (it.timeSec + delta).coerceAtLeast(0f)) }
                        )
                    }
                },
                sceneKeyframes = p.sceneKeyframes.map { sc ->
                    if (sc.id != id) sc
                    else {
                        val ns = snapSpanStart(rawNewStartSec, sc.durationSec)
                        expandedDur = maxOf(expandedDur, ns + sc.durationSec)
                        sc.copy(timestampSec = ns)
                    }
                }.sortedBy { it.timestampSec },
                spriteCharacters = p.spriteCharacters.map { sp ->
                    if (sp.id != id) sp
                    else {
                        val d = (sp.endTimeSec - sp.startTimeSec).coerceAtLeast(0.5f)
                        val ns = snapSpanStart(rawNewStartSec, d)
                        val delta = ns - sp.startTimeSec
                        expandedDur = maxOf(expandedDur, ns + d)
                        sp.copy(
                            startTimeSec = ns,
                            endTimeSec = ns + d,
                            activityKeyframes = sp.activityKeyframes.map { it.copy(timeSec = (it.timeSec + delta).coerceAtLeast(0f)) }
                        )
                    }
                },
                characters = p.characters.map { ch ->
                    if (ch.id != id) ch
                    else {
                        val d = (ch.endTimeSec - ch.startTimeSec).coerceAtLeast(0.5f)
                        val ns = snapSpanStart(rawNewStartSec, d)
                        val delta = ns - ch.startTimeSec
                        expandedDur = maxOf(expandedDur, ns + d)
                        ch.copy(
                            startTimeSec = ns,
                            endTimeSec = ns + d,
                            activityKeyframes = ch.activityKeyframes.map { it.copy(timeSec = (it.timeSec + delta).coerceAtLeast(0f)) }
                        )
                    }
                },
                shapes = p.shapes.map { sh ->
                    if (sh.id != id) sh
                    else {
                        val d = (sh.endTimeSec - sh.startTimeSec).coerceAtLeast(0.5f)
                        val ns = snapSpanStart(rawNewStartSec, d)
                        val delta = ns - sh.startTimeSec
                        expandedDur = maxOf(expandedDur, ns + d)
                        sh.copy(
                            startTimeSec = ns,
                            endTimeSec = ns + d,
                            activityKeyframes = sh.activityKeyframes.map { it.copy(timeSec = (it.timeSec + delta).coerceAtLeast(0f)) }
                        )
                    }
                },
                props = p.props.map { pr ->
                    if (pr.id != id) pr
                    else {
                        val d = (pr.endTimeSec - pr.startTimeSec).coerceAtLeast(0.5f)
                        val ns = snapSpanStart(rawNewStartSec, d)
                        val delta = ns - pr.startTimeSec
                        expandedDur = maxOf(expandedDur, ns + d)
                        pr.copy(
                            startTimeSec = ns,
                            endTimeSec = ns + d,
                            activityKeyframes = pr.activityKeyframes.map { it.copy(timeSec = (it.timeSec + delta).coerceAtLeast(0f)) }
                        )
                    }
                },
                textOverlays = p.textOverlays.map { tx ->
                    if (tx.id != id) tx
                    else {
                        val d = (tx.endTimeSec - tx.startTimeSec).coerceAtLeast(0.5f)
                        val ns = snapSpanStart(rawNewStartSec, d)
                        expandedDur = maxOf(expandedDur, ns + d)
                        tx.copy(startTimeSec = ns, endTimeSec = ns + d)
                    }
                },
                audioTracks = p.audioTracks.map { au ->
                    if (au.id != id) au
                    else {
                        val ns = snapSpanStart(rawNewStartSec, au.durationSec)
                        expandedDur = maxOf(expandedDur, ns + au.durationSec)
                        au.copy(startTimeSec = ns)
                    }
                }
            )
            val finalProj = updated.copy(durationSec = expandedDur)
            updateDragHudForClip(id, finalProj)
            viewModelScope.launch { rebuildAudioEnvelope(finalProj) }
            finalProj
        }
    }

    fun resizeClipLeft(id: String, rawNewStartSec: Float, trackWidthPx: Float = 800f) {
        if (isLayerLocked(id)) return
        _lastEditedClipId = id
        val proj = _project.value
        val snapped = snapTime(rawNewStartSec, id, proj, trackWidthPx)
        updateProject(recordUndo = false) { p ->
            val updated = p.copy(
                videos = p.videos.map {
                    if (it.id == id) it.copy(startTimeSec = snapped.coerceIn(0f, (it.endTimeSec - 0.4f).coerceAtLeast(0f))) else it
                },
                sceneKeyframes = p.sceneKeyframes.map { sc ->
                    if (sc.id != id) sc
                    else {
                        val end = sc.timestampSec + sc.durationSec
                        val ns = snapped.coerceIn(0f, (end - 0.5f).coerceAtLeast(0f))
                        sc.copy(timestampSec = ns, durationSec = (end - ns).coerceAtLeast(0.5f))
                    }
                }.sortedBy { it.timestampSec },
                spriteCharacters = p.spriteCharacters.map {
                    if (it.id == id) it.copy(startTimeSec = snapped.coerceIn(0f, (it.endTimeSec - 0.4f).coerceAtLeast(0f))) else it
                },
                characters = p.characters.map {
                    if (it.id == id) it.copy(startTimeSec = snapped.coerceIn(0f, (it.endTimeSec - 0.4f).coerceAtLeast(0f))) else it
                },
                shapes = p.shapes.map {
                    if (it.id == id) it.copy(startTimeSec = snapped.coerceIn(0f, (it.endTimeSec - 0.4f).coerceAtLeast(0f))) else it
                },
                props = p.props.map {
                    if (it.id == id) it.copy(startTimeSec = snapped.coerceIn(0f, (it.endTimeSec - 0.4f).coerceAtLeast(0f))) else it
                },
                textOverlays = p.textOverlays.map {
                    if (it.id == id) it.copy(startTimeSec = snapped.coerceIn(0f, (it.endTimeSec - 0.4f).coerceAtLeast(0f))) else it
                },
                audioTracks = p.audioTracks.map {
                    if (it.id != id) it
                    else {
                        val end = it.startTimeSec + it.durationSec
                        val ns = snapped.coerceIn(0f, (end - 0.5f).coerceAtLeast(0f))
                        it.copy(startTimeSec = ns, durationSec = (end - ns).coerceAtLeast(0.5f))
                    }
                }
            )
            updateDragHudForClip(id, updated)
            viewModelScope.launch { rebuildAudioEnvelope(updated) }
            updated
        }
    }

    /**
     * Resizes the right handle of ANY clip — automatically expands project duration without ANY cap!
     */
    fun resizeClipRight(id: String, rawNewEndSec: Float, trackWidthPx: Float = 800f) {
        if (isLayerLocked(id)) return
        _lastEditedClipId = id
        val proj = _project.value
        val snapped = snapTime(rawNewEndSec, id, proj, trackWidthPx)
        updateProject(recordUndo = false) { p ->
            var expandedDur = p.durationSec
            val updated = p.copy(
                videos = p.videos.map {
                    if (it.id != id) it
                    else {
                        val ne = snapped.coerceAtLeast(it.startTimeSec + 0.4f)
                        expandedDur = maxOf(expandedDur, ne)
                        it.copy(endTimeSec = ne)
                    }
                },
                sceneKeyframes = p.sceneKeyframes.map { sc ->
                    if (sc.id != id) sc
                    else {
                        val ne = snapped.coerceAtLeast(sc.timestampSec + 0.5f)
                        expandedDur = maxOf(expandedDur, ne)
                        sc.copy(durationSec = ne - sc.timestampSec)
                    }
                },
                spriteCharacters = p.spriteCharacters.map {
                    if (it.id != id) it
                    else {
                        val ne = snapped.coerceAtLeast(it.startTimeSec + 0.4f)
                        expandedDur = maxOf(expandedDur, ne)
                        it.copy(endTimeSec = ne)
                    }
                },
                characters = p.characters.map {
                    if (it.id != id) it
                    else {
                        val ne = snapped.coerceAtLeast(it.startTimeSec + 0.4f)
                        expandedDur = maxOf(expandedDur, ne)
                        it.copy(endTimeSec = ne)
                    }
                },
                shapes = p.shapes.map {
                    if (it.id != id) it
                    else {
                        val ne = snapped.coerceAtLeast(it.startTimeSec + 0.4f)
                        expandedDur = maxOf(expandedDur, ne)
                        it.copy(endTimeSec = ne)
                    }
                },
                props = p.props.map {
                    if (it.id != id) it
                    else {
                        val ne = snapped.coerceAtLeast(it.startTimeSec + 0.4f)
                        expandedDur = maxOf(expandedDur, ne)
                        it.copy(endTimeSec = ne)
                    }
                },
                textOverlays = p.textOverlays.map {
                    if (it.id != id) it
                    else {
                        val ne = snapped.coerceAtLeast(it.startTimeSec + 0.4f)
                        expandedDur = maxOf(expandedDur, ne)
                        it.copy(endTimeSec = ne)
                    }
                },
                audioTracks = p.audioTracks.map {
                    if (it.id != id) it
                    else {
                        val ne = snapped.coerceAtLeast(it.startTimeSec + 0.5f)
                        expandedDur = maxOf(expandedDur, ne)
                        it.copy(durationSec = ne - it.startTimeSec)
                    }
                }
            )
            val finalProj = updated.copy(durationSec = expandedDur)
            updateDragHudForClip(id, finalProj)
            viewModelScope.launch { rebuildAudioEnvelope(finalProj) }
            finalProj
        }
    }

    fun splitSelectedAtPlayhead() {
        val t = _playheadSec.value
        val proj = _project.value
        val id = _selectedLayerId.value ?: proj.sceneKeyframes.firstOrNull { sc ->
            t > sc.timestampSec + 0.35f && t < sc.timestampSec + sc.durationSec - 0.35f
        }?.id
        if (id == null) {
            showToast("Select a clip or move playhead inside a background to split")
            return
        }
        if (isLayerLocked(id)) {
            showToast("Layer is locked — unlock to split")
            return
        }
        _activeTransitionJunction.value = null

        proj.videos.firstOrNull { it.id == id }?.let { vid ->
            if (t <= vid.startTimeSec + 0.35f || t >= vid.endTimeSec - 0.35f) {
                showToast("Move playhead inside video clip to split")
                return
            }
            val rightId = "vid_${UUID.randomUUID().toString().take(8)}"
            val offsetInClip = ((t - vid.startTimeSec) * vid.speed).coerceAtLeast(0f)
            val leftPart = vid.copy(
                endTimeSec = t,
                outTransition = SceneTransitionType.NONE,
                activityKeyframes = vid.activityKeyframes.filter { it.timeSec <= t }
            )
            val rightPart = vid.copy(
                id = rightId,
                name = "${vid.name} (2)",
                startTimeSec = t,
                trimStartSec = (vid.trimStartSec + offsetInClip).coerceAtMost(vid.trimEndSec - 0.2f),
                inTransition = SceneTransitionType.NONE,
                activityKeyframes = vid.activityKeyframes.filter { it.timeSec >= t }
            )
            updateProject { p ->
                p.copy(videos = p.videos.map { if (it.id == id) leftPart else it } + rightPart)
            }
            selectLayer(rightId)
            showToast("Split video @ ${String.format("%.1fs", t)}")
            return
        }

        proj.sceneKeyframes.firstOrNull { it.id == id }?.let { sc ->
            if (t <= sc.timestampSec + 0.35f || t >= sc.timestampSec + sc.durationSec - 0.35f) {
                showToast("Move playhead inside the background clip to split")
                return
            }
            val firstDur = t - sc.timestampSec
            val secondDur = (sc.timestampSec + sc.durationSec) - t
            val second = sc.copy(
                id = "scene_${UUID.randomUUID().toString().take(8)}",
                timestampSec = t,
                durationSec = secondDur,
                label = "${sc.label} (2)",
                transition = SceneTransitionType.NONE
            )
            updateProject { p ->
                p.copy(
                    sceneKeyframes = (p.sceneKeyframes.map { if (it.id == id) it.copy(durationSec = firstDur) else it } + second)
                        .sortedBy { it.timestampSec }
                )
            }
            selectLayer(second.id)
            showToast("Split background @ ${String.format("%.1fs", t)}")
            return
        }

        proj.spriteCharacters.firstOrNull { it.id == id }?.let { sp ->
            if (t <= sp.startTimeSec + 0.35f || t >= sp.endTimeSec - 0.35f) {
                showToast("Move playhead inside clip to split")
                return
            }
            val rightId = "sprite_${UUID.randomUUID().toString().take(8)}"
            val leftPart = sp.copy(
                endTimeSec = t,
                outTransition = SceneTransitionType.NONE,
                activityKeyframes = sp.activityKeyframes.filter { it.timeSec <= t }
            )
            val rightPart = sp.copy(
                id = rightId,
                name = "${sp.name} (2)",
                startTimeSec = t,
                inTransition = SceneTransitionType.NONE,
                activityKeyframes = sp.activityKeyframes.filter { it.timeSec >= t }
            )
            updateProject { p ->
                p.copy(spriteCharacters = p.spriteCharacters.map { if (it.id == id) leftPart else it } + rightPart)
            }
            selectLayer(rightId)
            showToast("Split clip @ ${String.format("%.1fs", t)}")
            return
        }

        proj.characters.firstOrNull { it.id == id }?.let { ch ->
            if (t <= ch.startTimeSec + 0.35f || t >= ch.endTimeSec - 0.35f) {
                showToast("Move playhead inside clip to split")
                return
            }
            val rightId = "char_${UUID.randomUUID().toString().take(8)}"
            val leftPart = ch.copy(
                endTimeSec = t,
                outTransition = SceneTransitionType.NONE,
                activityKeyframes = ch.activityKeyframes.filter { it.timeSec <= t }
            )
            val rightPart = ch.copy(
                id = rightId,
                name = "${ch.name} (2)",
                startTimeSec = t,
                inTransition = SceneTransitionType.NONE,
                activityKeyframes = ch.activityKeyframes.filter { it.timeSec >= t }
            )
            updateProject { p ->
                p.copy(characters = p.characters.map { if (it.id == id) leftPart else it } + rightPart)
            }
            selectLayer(rightId)
            showToast("Split clip @ ${String.format("%.1fs", t)}")
            return
        }

        proj.shapes.firstOrNull { it.id == id }?.let { sh ->
            if (t <= sh.startTimeSec + 0.35f || t >= sh.endTimeSec - 0.35f) {
                showToast("Move playhead inside clip to split")
                return
            }
            val rightId = "shape_${UUID.randomUUID().toString().take(8)}"
            val leftPart = sh.copy(
                endTimeSec = t,
                outTransition = SceneTransitionType.NONE,
                activityKeyframes = sh.activityKeyframes.filter { it.timeSec <= t }
            )
            val rightPart = sh.copy(
                id = rightId,
                name = "${sh.name} (2)",
                startTimeSec = t,
                inTransition = SceneTransitionType.NONE,
                activityKeyframes = sh.activityKeyframes.filter { it.timeSec >= t }
            )
            updateProject { p ->
                p.copy(shapes = p.shapes.map { if (it.id == id) leftPart else it } + rightPart)
            }
            selectLayer(rightId)
            showToast("Split shape @ ${String.format("%.1fs", t)}")
            return
        }

        proj.props.firstOrNull { it.id == id }?.let { pr ->
            if (t <= pr.startTimeSec + 0.35f || t >= pr.endTimeSec - 0.35f) {
                showToast("Move playhead inside clip to split")
                return
            }
            val rightId = "prop_${UUID.randomUUID().toString().take(8)}"
            val leftPart = pr.copy(
                endTimeSec = t,
                outTransition = SceneTransitionType.NONE,
                activityKeyframes = pr.activityKeyframes.filter { it.timeSec <= t }
            )
            val rightPart = pr.copy(
                id = rightId,
                name = "${pr.name} (2)",
                startTimeSec = t,
                inTransition = SceneTransitionType.NONE,
                activityKeyframes = pr.activityKeyframes.filter { it.timeSec >= t }
            )
            updateProject { p ->
                p.copy(props = p.props.map { if (it.id == id) leftPart else it } + rightPart)
            }
            selectLayer(rightId)
            showToast("Split object @ ${String.format("%.1fs", t)}")
            return
        }

        proj.textOverlays.firstOrNull { it.id == id }?.let { tx ->
            if (t <= tx.startTimeSec + 0.35f || t >= tx.endTimeSec - 0.35f) {
                showToast("Move playhead inside caption to split")
                return
            }
            val rightId = "txt_${UUID.randomUUID().toString().take(8)}"
            val leftPart = tx.copy(endTimeSec = t, outTransition = SceneTransitionType.NONE)
            val rightPart = tx.copy(id = rightId, startTimeSec = t, inTransition = SceneTransitionType.NONE)
            updateProject { p ->
                p.copy(textOverlays = p.textOverlays.map { if (it.id == id) leftPart else it } + rightPart)
            }
            selectLayer(rightId)
            showToast("Split text clip @ ${String.format("%.1fs", t)}")
        }
    }

    // ==================== STAGE & CAMERA CONTROLS ====================

    fun toggleAspectRatio() {
        val values = AspectRatioMode.entries
        val next = values[(_project.value.aspectRatio.ordinal + 1) % values.size]
        updateProject { it.copy(aspectRatio = next) }
        showToast("Canvas: ${next.label}")
    }

    fun toggleChromaKey() {
        updateProject { it.copy(chromaKeyEnabled = !it.chromaKeyEnabled) }
    }

    fun setCameraZoom(zoom: Float) {
        updateProject(recordUndo = false) { it.copy(cameraZoom = zoom.coerceIn(0.4f, 4.0f)) }
    }

    fun setCameraView(zoom: Float, panX: Float, panY: Float) {
        val z = zoom.coerceIn(0.4f, 4.0f)
        val maxPan = (0.65f + (z - 1f).coerceAtLeast(0f) * 0.45f).coerceIn(0.65f, 1.8f)
        updateProject(recordUndo = false) {
            it.copy(
                cameraZoom = z,
                cameraPanX = panX.coerceIn(-maxPan, maxPan),
                cameraPanY = panY.coerceIn(-maxPan, maxPan)
            )
        }
    }

    fun zoomCameraIn() {
        val cur = _project.value
        setCameraZoom((cur.cameraZoom * 1.2f).coerceIn(0.4f, 4.0f))
    }

    fun zoomCameraOut() {
        val cur = _project.value
        setCameraZoom((cur.cameraZoom / 1.2f).coerceIn(0.4f, 4.0f))
    }

    fun setCameraZoom100() {
        updateProject(recordUndo = false) { it.copy(cameraZoom = 1.0f, cameraPanX = 0f, cameraPanY = 0f) }
    }

    fun fitCameraToScreen() {
        updateProject(recordUndo = false) { it.copy(cameraZoom = 1.0f, cameraPanX = 0f, cameraPanY = 0f) }
    }

    fun panCamera(dxNorm: Float, dyNorm: Float) {
        updateProject(recordUndo = false) {
            val maxPan = (0.65f + (it.cameraZoom - 1f).coerceAtLeast(0f) * 0.45f).coerceIn(0.65f, 1.8f)
            it.copy(
                cameraPanX = (it.cameraPanX + dxNorm).coerceIn(-maxPan, maxPan),
                cameraPanY = (it.cameraPanY + dyNorm).coerceIn(-maxPan, maxPan)
            )
        }
    }

    fun resetCamera() {
        updateProject { it.copy(cameraZoom = 1f, cameraPanX = 0f, cameraPanY = 0f) }
    }

    /**
     * Unlimited timeline duration — no 600s or 1800s cap!
     */
    fun setProjectDuration(seconds: Float) {
        val newDur = seconds.coerceAtLeast(5f)
        updateProject { proj ->
            val oldDur = proj.durationSec
            val extendFullSpan = newDur > oldDur
            proj.copy(
                durationSec = newDur,
                videos = proj.videos.map {
                    if (extendFullSpan && abs(it.endTimeSec - oldDur) < 0.25f) it.copy(endTimeSec = newDur)
                    else it.copy(endTimeSec = it.endTimeSec.coerceAtMost(newDur))
                },
                spriteCharacters = proj.spriteCharacters.map {
                    if (extendFullSpan && abs(it.endTimeSec - oldDur) < 0.25f) it.copy(endTimeSec = newDur)
                    else it.copy(endTimeSec = it.endTimeSec.coerceAtMost(newDur))
                },
                characters = proj.characters.map {
                    if (extendFullSpan && abs(it.endTimeSec - oldDur) < 0.25f) it.copy(endTimeSec = newDur)
                    else it.copy(endTimeSec = it.endTimeSec.coerceAtMost(newDur))
                },
                shapes = proj.shapes.map {
                    if (extendFullSpan && abs(it.endTimeSec - oldDur) < 0.25f) it.copy(endTimeSec = newDur)
                    else it.copy(endTimeSec = it.endTimeSec.coerceAtMost(newDur))
                },
                props = proj.props.map {
                    if (extendFullSpan && abs(it.endTimeSec - oldDur) < 0.25f) it.copy(endTimeSec = newDur)
                    else it.copy(endTimeSec = it.endTimeSec.coerceAtMost(newDur))
                },
                sceneKeyframes = proj.sceneKeyframes.mapIndexed { idx, sc ->
                    if (extendFullSpan && idx == proj.sceneKeyframes.lastIndex && sc.timestampSec + sc.durationSec >= oldDur - 0.3f) {
                        sc.copy(durationSec = (newDur - sc.timestampSec).coerceAtLeast(1f))
                    } else sc
                }
            )
        }
        if (_playheadSec.value > newDur) _playheadSec.value = newDur
        viewModelScope.launch { rebuildAudioEnvelope(_project.value) }
    }

    fun renameProject(newTitle: String) {
        val clean = newTitle.trim().ifBlank { "New Project" }
        updateProject { it.copy(title = clean) }
    }

    // ==================== CHROMA TOONS PNG SPRITE SHEET CHARACTERS ====================

    fun addSampleChromaQueen() {
        val profile = ChromaToonsSpriteRig.inspectPngImportProfile(
            getApplication(),
            ChromaToonsSpriteRig.BUNDLED_SAMPLE_QUEEN
        )
        addSpriteCharacterInternal(
            name = "Rani (Chroma Sheet)",
            sheetPath = ChromaToonsSpriteRig.BUNDLED_SAMPLE_QUEEN,
            rigMode = profile.mode,
            headBoxInImage = profile.headBoxInImage,
            mouthBox = profile.mouthBox,
            eyesBox = profile.eyesBox,
            eyebrowsBox = profile.eyebrowsBox
        )
    }

    fun importChromaToonsPngSheet(uri: Uri) {
        viewModelScope.launch {
            projectRepo.copyLocalUriToFiles(getApplication(), uri, "chroma_sheet", "png")
                .onSuccess { localPath ->
                    val profile = ChromaToonsSpriteRig.inspectPngImportProfile(getApplication(), localPath)
                    val savedCal = projectRepo.getCalibration(localPath)
                    val label = if (profile.mode == PngRigMode.AUTO_CHROMA_SHEET) {
                        "Custom Chroma Sheet"
                    } else {
                        "Custom PNG Character"
                    }
                    addSpriteCharacterInternal(
                        name = label,
                        sheetPath = localPath,
                        rigMode = profile.mode,
                        headBoxInImage = profile.headBoxInImage,
                        mouthBox = savedCal?.let { NormalizedFaceRect(it.mouthBoxX, it.mouthBoxY, it.mouthBoxW, it.mouthBoxH) } ?: profile.mouthBox,
                        eyesBox = savedCal?.let { NormalizedFaceRect(it.eyesBoxX, it.eyesBoxY, it.eyesBoxW, it.eyesBoxH) } ?: profile.eyesBox,
                        eyebrowsBox = savedCal?.let { NormalizedFaceRect(it.eyebrowsBoxX, it.eyebrowsBoxY, it.eyebrowsBoxW, it.eyebrowsBoxH) } ?: profile.eyebrowsBox,
                        mouthOffsetX = savedCal?.mouthOffsetX ?: 0f,
                        mouthOffsetY = savedCal?.mouthOffsetY ?: 0f,
                        mouthWidthScale = savedCal?.mouthWidthScale ?: 1f,
                        mouthHeightScale = savedCal?.mouthHeightScale ?: 1f
                    )
                    showToast(
                        if (profile.mode == PngRigMode.AUTO_CHROMA_SHEET) {
                            "Chroma PNG sheet added"
                        } else {
                            "PNG character rigged"
                        }
                    )
                }
                .onFailure {
                    showToast("Failed to import PNG sheet: ${it.message}")
                }
        }
    }

    fun importCustomVisemePng(spriteId: String, viseme: MouthViseme, uri: Uri) {
        viewModelScope.launch {
            projectRepo.copyLocalUriToFiles(getApplication(), uri, "viseme_${viseme.name.lowercase()}", "png")
                .onSuccess { localPath ->
                    updateProject { proj ->
                        proj.copy(spriteCharacters = proj.spriteCharacters.map { sp ->
                            if (sp.id != spriteId) sp
                            else sp.copy(
                                customVisemePaths = sp.customVisemePaths + (viseme.name to localPath),
                                useCustomFacialOverlay = true
                            )
                        })
                    }
                    showToast("Saved ${viseme.label} mouth PNG")
                }
                .onFailure {
                    showToast("Failed to import mouth PNG: ${it.message}")
                }
        }
    }

    fun clearCustomVisemePng(spriteId: String, viseme: MouthViseme) {
        updateProject { proj ->
            proj.copy(spriteCharacters = proj.spriteCharacters.map { sp ->
                if (sp.id != spriteId) sp
                else sp.copy(customVisemePaths = sp.customVisemePaths - viseme.name)
            })
        }
        showToast("Reset ${viseme.label} mouth PNG")
    }

    fun saveCalibrationToDb(characterId: String) {
        val sp = _project.value.spriteCharacters.firstOrNull { it.id == characterId } ?: return
        val cal = CharacterCalibrationEntity(
            characterKey = sp.spriteSheetPath,
            rigMode = sp.rigMode.name,
            mouthBoxX = sp.mouthBox.x,
            mouthBoxY = sp.mouthBox.y,
            mouthBoxW = sp.mouthBox.w,
            mouthBoxH = sp.mouthBox.h,
            eyesBoxX = sp.eyesBox.x,
            eyesBoxY = sp.eyesBox.y,
            eyesBoxW = sp.eyesBox.w,
            eyesBoxH = sp.eyesBox.h,
            eyebrowsBoxX = sp.eyebrowsBox.x,
            eyebrowsBoxY = sp.eyebrowsBox.y,
            eyebrowsBoxW = sp.eyebrowsBox.w,
            eyebrowsBoxH = sp.eyebrowsBox.h,
            mouthOffsetX = sp.mouthOffsetX,
            mouthOffsetY = sp.mouthOffsetY,
            mouthWidthScale = sp.mouthWidthScale,
            mouthHeightScale = sp.mouthHeightScale,
            updatedAtMs = System.currentTimeMillis()
        )
        viewModelScope.launch {
            projectRepo.saveCalibration(cal)
            showToast("Face calibration saved locally")
        }
    }

    fun resetMouthCalibration(characterId: String) {
        val sp = _project.value.spriteCharacters.firstOrNull { it.id == characterId } ?: return
        val profile = ChromaToonsSpriteRig.inspectPngImportProfile(getApplication(), sp.spriteSheetPath)
        updateProject { proj ->
            proj.copy(spriteCharacters = proj.spriteCharacters.map { item ->
                if (item.id != characterId) item
                else item.copy(
                    headBoxInImage = profile.headBoxInImage,
                    mouthBox = profile.mouthBox,
                    eyesBox = profile.eyesBox,
                    eyebrowsBox = profile.eyebrowsBox,
                    mouthOffsetX = 0f,
                    mouthOffsetY = 0f,
                    mouthWidthScale = 1f,
                    mouthHeightScale = 1f
                )
            })
        }
        viewModelScope.launch {
            projectRepo.deleteCalibration(sp.spriteSheetPath)
            showToast("Reset face calibration")
        }
    }

    private fun addSpriteCharacterInternal(
        name: String,
        sheetPath: String,
        rigMode: PngRigMode = PngRigMode.AUTO_CHROMA_SHEET,
        headBoxInImage: NormalizedFaceRect = NormalizedFaceRect(0.50f, 0.24f, 0.38f, 0.28f),
        mouthBox: NormalizedFaceRect = NormalizedFaceRect(0.50f, 0.72f, 0.20f, 0.10f),
        eyesBox: NormalizedFaceRect = NormalizedFaceRect(0.50f, 0.42f, 0.36f, 0.14f),
        eyebrowsBox: NormalizedFaceRect = NormalizedFaceRect(0.50f, 0.28f, 0.38f, 0.10f),
        mouthOffsetX: Float = 0f,
        mouthOffsetY: Float = 0f,
        mouthWidthScale: Float = 1f,
        mouthHeightScale: Float = 1f
    ) {
        val proj = _project.value
        val maxZ = currentMaxZ(proj) + 1
        val newId = "sprite_${UUID.randomUUID().toString().take(8)}"
        val offset = ((proj.spriteCharacters.size % 4) - 1) * 0.14f
        val layer = SpriteCharacterLayer(
            id = newId,
            name = name,
            spriteSheetPath = sheetPath,
            rigMode = rigMode,
            useCustomFacialOverlay = false,
            isSpeaking = false,
            headBoxInImage = headBoxInImage,
            mouthBox = mouthBox,
            eyesBox = eyesBox,
            eyebrowsBox = eyebrowsBox,
            mouthOffsetX = mouthOffsetX,
            mouthOffsetY = mouthOffsetY,
            mouthWidthScale = mouthWidthScale,
            mouthHeightScale = mouthHeightScale,
            startTimeSec = 0f,
            endTimeSec = proj.durationSec,
            startX = (0.5f + offset).coerceIn(0.2f, 0.8f),
            startY = 0.62f,
            endX = (0.5f + offset).coerceIn(0.2f, 0.8f),
            endY = 0.62f,
            zOrder = maxZ
        )
        updateProject { it.copy(spriteCharacters = it.spriteCharacters + layer) }
        selectLayer(newId)
        closeSheet()
    }

    fun setSpriteRigMode(spriteId: String, mode: PngRigMode) {
        if (isLayerLocked(spriteId)) return
        updateProject { proj ->
            proj.copy(spriteCharacters = proj.spriteCharacters.map { sp ->
                if (sp.id != spriteId) sp
                else sp.copy(rigMode = mode, useCustomFacialOverlay = false)
            })
        }
        showToast(if (mode == PngRigMode.AUTO_CHROMA_SHEET) "Chroma Sheet Rig enabled" else "Single PNG Rig enabled")
    }

    fun updateSelectedSpriteCharacter(transform: (SpriteCharacterLayer) -> SpriteCharacterLayer) {
        val id = _selectedLayerId.value ?: return
        if (isLayerLocked(id)) {
            showToast("Layer is locked — unlock to edit")
            return
        }
        val rec = _isRecordingActivity.value
        val t = _playheadSec.value
        updateProject(recordUndo = !rec) { proj ->
            proj.copy(spriteCharacters = proj.spriteCharacters.map { sp ->
                if (sp.id != id) sp
                else {
                    val updated = transform(sp)
                    if (rec || updated.activityKeyframes.isNotEmpty()) {
                        val eval = ChromaToonsSpriteRig.evaluateActivity(
                            updated.startTimeSec, updated.endTimeSec, updated.startX, updated.startY,
                            updated.endX, updated.endY, updated.scale, updated.flippedHorizontal,
                            updated.pose, updated.handPose, updated.isSpeaking, updated.smoothMotion,
                            updated.activityKeyframes, t,
                            baseRotationDeg = updated.rotationDeg,
                            baseEmotion = updated.emotion,
                            baseEyeBlink = updated.eyeBlink,
                            baseEyeGazeX = updated.eyeGazeX,
                            baseEyeGazeY = updated.eyeGazeY,
                            baseEyebrowRaise = updated.eyebrowRaise,
                            baseEyebrowTiltDeg = updated.eyebrowTiltDeg,
                            baseHeadTiltDeg = updated.headTiltDeg
                        )
                        val kf = ActivityKeyframe(
                            timeSec = t,
                            x = eval.x,
                            y = eval.y,
                            scale = if (updated.scale != sp.scale) updated.scale else eval.scale,
                            rotationDeg = if (updated.rotationDeg != sp.rotationDeg) updated.rotationDeg else eval.rotationDeg,
                            flippedHorizontal = if (updated.flippedHorizontal != sp.flippedHorizontal) updated.flippedHorizontal else eval.flipped,
                            pose = if (updated.pose != sp.pose) updated.pose else eval.pose,
                            emotion = if (updated.emotion != sp.emotion) updated.emotion else eval.emotion,
                            handPose = if (updated.handPose != sp.handPose) updated.handPose else eval.handPose,
                            isSpeaking = if (updated.isSpeaking != sp.isSpeaking) updated.isSpeaking else eval.isSpeaking,
                            viseme = eval.viseme,
                            speakEnergy = eval.speakEnergy,
                            eyeBlink = if (updated.eyeBlink != sp.eyeBlink) updated.eyeBlink else eval.eyeBlink,
                            eyeGazeX = if (updated.eyeGazeX != sp.eyeGazeX) updated.eyeGazeX else eval.eyeGazeX,
                            eyeGazeY = if (updated.eyeGazeY != sp.eyeGazeY) updated.eyeGazeY else eval.eyeGazeY,
                            eyebrowRaise = if (updated.eyebrowRaise != sp.eyebrowRaise) updated.eyebrowRaise else eval.eyebrowRaise,
                            eyebrowTiltDeg = if (updated.eyebrowTiltDeg != sp.eyebrowTiltDeg) updated.eyebrowTiltDeg else eval.eyebrowTiltDeg,
                            headTiltDeg = if (updated.headTiltDeg != sp.headTiltDeg) updated.headTiltDeg else eval.headTiltDeg
                        )
                        val filtered = updated.activityKeyframes.filterNot { abs(it.timeSec - t) < 0.08f }
                        updated.copy(activityKeyframes = (filtered + kf).sortedBy { it.timeSec })
                    } else updated
                }
            })
        }
    }

    // ==================== PROCEDURAL VECTOR CHARACTERS ====================

    fun addCharacter(template: CharacterTemplate) {
        val proj = _project.value
        val maxZ = currentMaxZ(proj) + 1
        val offset = ((proj.characters.size % 5) - 2) * 0.12f
        val newId = "char_${UUID.randomUUID().toString().take(8)}"
        val layer = CharacterLayer(
            id = newId,
            templateId = template.id,
            name = template.name,
            startTimeSec = 0f,
            endTimeSec = proj.durationSec,
            startX = (0.5f + offset).coerceIn(0.15f, 0.85f),
            startY = 0.64f,
            endX = (0.5f + offset).coerceIn(0.15f, 0.85f),
            endY = 0.64f,
            isSpeaking = false,
            zOrder = maxZ
        )
        updateProject { it.copy(characters = it.characters + layer) }
        selectLayer(newId)
        closeSheet()
        showToast("Added ${template.name}")
    }

    fun updateSelectedCharacter(transform: (CharacterLayer) -> CharacterLayer) {
        val id = _selectedLayerId.value ?: return
        if (isLayerLocked(id)) {
            showToast("Layer is locked — unlock to edit")
            return
        }
        val rec = _isRecordingActivity.value
        val t = _playheadSec.value
        updateProject(recordUndo = !rec) { proj ->
            proj.copy(characters = proj.characters.map { ch ->
                if (ch.id != id) ch
                else {
                    val updated = transform(ch)
                    if (rec || updated.activityKeyframes.isNotEmpty()) {
                        val eval = ChromaToonsSpriteRig.evaluateActivity(
                            updated.startTimeSec, updated.endTimeSec, updated.startX, updated.startY,
                            updated.endX, updated.endY, updated.scale, updated.flippedHorizontal,
                            updated.pose, ChromaHandPose.NEUTRAL, updated.isSpeaking, updated.smoothMotion,
                            updated.activityKeyframes, t,
                            baseRotationDeg = updated.rotationDeg,
                            baseEmotion = updated.emotion,
                            baseEyeBlink = updated.eyeBlink,
                            baseEyeGazeX = updated.eyeGazeX,
                            baseEyeGazeY = updated.eyeGazeY,
                            baseEyebrowRaise = updated.eyebrowRaise,
                            baseEyebrowTiltDeg = updated.eyebrowTiltDeg,
                            baseHeadTiltDeg = updated.headTiltDeg
                        )
                        val kf = ActivityKeyframe(
                            timeSec = t,
                            x = eval.x,
                            y = eval.y,
                            scale = if (updated.scale != ch.scale) updated.scale else eval.scale,
                            rotationDeg = if (updated.rotationDeg != ch.rotationDeg) updated.rotationDeg else eval.rotationDeg,
                            flippedHorizontal = if (updated.flippedHorizontal != ch.flippedHorizontal) updated.flippedHorizontal else eval.flipped,
                            pose = if (updated.pose != ch.pose) updated.pose else eval.pose,
                            emotion = if (updated.emotion != ch.emotion) updated.emotion else eval.emotion,
                            isSpeaking = if (updated.isSpeaking != ch.isSpeaking) updated.isSpeaking else eval.isSpeaking,
                            viseme = eval.viseme,
                            speakEnergy = eval.speakEnergy,
                            eyeBlink = if (updated.eyeBlink != ch.eyeBlink) updated.eyeBlink else eval.eyeBlink,
                            eyeGazeX = if (updated.eyeGazeX != ch.eyeGazeX) updated.eyeGazeX else eval.eyeGazeX,
                            eyeGazeY = if (updated.eyeGazeY != ch.eyeGazeY) updated.eyeGazeY else eval.eyeGazeY,
                            eyebrowRaise = if (updated.eyebrowRaise != ch.eyebrowRaise) updated.eyebrowRaise else eval.eyebrowRaise,
                            eyebrowTiltDeg = if (updated.eyebrowTiltDeg != ch.eyebrowTiltDeg) updated.eyebrowTiltDeg else eval.eyebrowTiltDeg,
                            headTiltDeg = if (updated.headTiltDeg != ch.headTiltDeg) updated.headTiltDeg else eval.headTiltDeg
                        )
                        val filtered = updated.activityKeyframes.filterNot { abs(it.timeSec - t) < 0.08f }
                        updated.copy(activityKeyframes = (filtered + kf).sortedBy { it.timeSec })
                    } else updated
                }
            })
        }
    }

    // ==================== VECTOR SHAPES ====================

    fun addShapeLayer(kind: VectorShapeKind, colorHex: Long) {
        val proj = _project.value
        val maxZ = currentMaxZ(proj) + 1
        val newId = "shape_${UUID.randomUUID().toString().take(8)}"
        val count = proj.shapes.count { it.kind == kind } + 1
        val shape = ShapeLayer(
            id = newId,
            name = "${kind.label} $count",
            kind = kind,
            startTimeSec = 0f,
            endTimeSec = proj.durationSec,
            startX = 0.5f,
            startY = 0.45f,
            endX = 0.5f,
            endY = 0.45f,
            fillColorHex = colorHex,
            zOrder = maxZ
        )
        updateProject { it.copy(shapes = it.shapes + shape) }
        selectLayer(newId)
        closeSheet()
        showToast("Added ${shape.name}")
    }

    fun updateSelectedShape(transform: (ShapeLayer) -> ShapeLayer) {
        val id = _selectedLayerId.value ?: return
        if (isLayerLocked(id)) {
            showToast("Layer is locked — unlock to edit")
            return
        }
        val rec = _isRecordingActivity.value
        val t = _playheadSec.value
        updateProject(recordUndo = !rec) { proj ->
            proj.copy(shapes = proj.shapes.map { sh ->
                if (sh.id != id) sh
                else {
                    val updated = transform(sh)
                    if (rec || updated.activityKeyframes.isNotEmpty()) {
                        val eval = ChromaToonsSpriteRig.evaluateActivity(
                            updated.startTimeSec, updated.endTimeSec, updated.startX, updated.startY,
                            updated.endX, updated.endY, updated.scale, updated.flippedHorizontal,
                            CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, updated.smoothMotion,
                            updated.activityKeyframes, t, updated.rotationDeg
                        )
                        val kf = ActivityKeyframe(
                            timeSec = t,
                            x = eval.x,
                            y = eval.y,
                            scale = if (updated.scale != sh.scale) updated.scale else eval.scale,
                            rotationDeg = if (updated.rotationDeg != sh.rotationDeg) updated.rotationDeg else eval.rotationDeg,
                            flippedHorizontal = if (updated.flippedHorizontal != sh.flippedHorizontal) updated.flippedHorizontal else eval.flipped
                        )
                        val filtered = updated.activityKeyframes.filterNot { abs(it.timeSec - t) < 0.08f }
                        updated.copy(activityKeyframes = (filtered + kf).sortedBy { it.timeSec })
                    } else updated
                }
            })
        }
    }

    fun flipSelectedLayer() {
        val id = _selectedLayerId.value ?: return
        if (isLayerLocked(id)) {
            showToast("Layer is locked — unlock to flip")
            return
        }
        val proj = _project.value
        val t = _playheadSec.value
        when {
            proj.spriteCharacters.any { it.id == id } -> {
                val sp = proj.spriteCharacters.first { it.id == id }
                val eval = ChromaToonsSpriteRig.evaluateActivity(
                    sp.startTimeSec, sp.endTimeSec, sp.startX, sp.startY, sp.endX, sp.endY,
                    sp.scale, sp.flippedHorizontal, sp.pose, sp.handPose, sp.isSpeaking, sp.smoothMotion,
                    sp.activityKeyframes, t
                )
                updateSelectedSpriteCharacter { it.copy(flippedHorizontal = !eval.flipped) }
            }
            proj.characters.any { it.id == id } -> {
                val ch = proj.characters.first { it.id == id }
                val eval = ChromaToonsSpriteRig.evaluateActivity(
                    ch.startTimeSec, ch.endTimeSec, ch.startX, ch.startY, ch.endX, ch.endY,
                    ch.scale, ch.flippedHorizontal, ch.pose, ChromaHandPose.NEUTRAL, ch.isSpeaking, ch.smoothMotion,
                    ch.activityKeyframes, t
                )
                updateSelectedCharacter { it.copy(flippedHorizontal = !eval.flipped) }
            }
            proj.shapes.any { it.id == id } -> {
                val sh = proj.shapes.first { it.id == id }
                val eval = ChromaToonsSpriteRig.evaluateActivity(
                    sh.startTimeSec, sh.endTimeSec, sh.startX, sh.startY, sh.endX, sh.endY,
                    sh.scale, sh.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, sh.smoothMotion,
                    sh.activityKeyframes, t, sh.rotationDeg
                )
                updateSelectedShape { it.copy(flippedHorizontal = !eval.flipped) }
            }
            proj.props.any { it.id == id } -> {
                val pr = proj.props.first { it.id == id }
                val eval = ChromaToonsSpriteRig.evaluateActivity(
                    pr.startTimeSec, pr.endTimeSec, pr.startX, pr.startY, pr.endX, pr.endY,
                    pr.scale, pr.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, pr.smoothMotion,
                    pr.activityKeyframes, t, pr.rotationDeg
                )
                updateSelectedProp { it.copy(flippedHorizontal = !eval.flipped) }
            }
            proj.videos.any { it.id == id } -> {
                val vid = proj.videos.first { it.id == id }
                val eval = ChromaToonsSpriteRig.evaluateActivity(
                    vid.startTimeSec, vid.endTimeSec, vid.startX, vid.startY, vid.endX, vid.endY,
                    vid.scale, vid.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, vid.smoothMotion,
                    vid.activityKeyframes, t, vid.rotationDeg
                )
                updateSelectedVideo { it.copy(flippedHorizontal = !eval.flipped) }
            }
        }
    }

    fun flipSelectedLayerVertical() {
        val id = _selectedLayerId.value ?: return
        if (isLayerLocked(id)) {
            showToast("Layer is locked — unlock to flip")
            return
        }
        val proj = _project.value
        when {
            proj.spriteCharacters.any { it.id == id } -> updateSelectedSpriteCharacter { it.copy(flippedVertical = !it.flippedVertical) }
            proj.characters.any { it.id == id } -> updateSelectedCharacter { it.copy(flippedVertical = !it.flippedVertical) }
            proj.shapes.any { it.id == id } -> updateSelectedShape { it.copy(flippedVertical = !it.flippedVertical) }
            proj.props.any { it.id == id } -> updateSelectedProp { it.copy(flippedVertical = !it.flippedVertical) }
            proj.videos.any { it.id == id } -> updateSelectedVideo { it.copy(flippedVertical = !it.flippedVertical) }
        }
    }

    fun toggleIkMode() {
        _ikModeEnabled.value = !_ikModeEnabled.value
    }

    fun toggleOnionSkin() {
        updateProject { it.copy(onionSkinEnabled = !it.onionSkinEnabled) }
    }

    fun dragSelectedCharacterIkJoint(kind: IkJointKind, dxNorm: Float, dyNorm: Float) {
        val id = _selectedLayerId.value ?: return
        if (isLayerLocked(id)) return
        val proj = _project.value
        val t = _playheadSec.value
        val rec = _isRecordingActivity.value

        fun applyDelta(ik: BoneIkOffsets, scale: Float, flippedH: Boolean, flippedV: Boolean): BoneIkOffsets {
            val factor = 8.5f / scale.coerceAtLeast(0.4f)
            val ldx = dxNorm * factor * (if (flippedH) -1f else 1f)
            val ldy = dyNorm * factor * (if (flippedV) -1f else 1f)
            fun cl(v: Float) = v.coerceIn(-1.5f, 1.5f)
            return when (kind) {
                IkJointKind.HEAD -> ik.copy(headDx = cl(ik.headDx + ldx), headDy = cl(ik.headDy + ldy))
                IkJointKind.TORSO -> ik.copy(torsoDx = cl(ik.torsoDx + ldx), torsoDy = cl(ik.torsoDy + ldy))
                IkJointKind.LEFT_ELBOW -> ik.copy(leftElbowDx = cl(ik.leftElbowDx + ldx), leftElbowDy = cl(ik.leftElbowDy + ldy))
                IkJointKind.LEFT_HAND -> ik.copy(leftHandDx = cl(ik.leftHandDx + ldx), leftHandDy = cl(ik.leftHandDy + ldy))
                IkJointKind.RIGHT_ELBOW -> ik.copy(rightElbowDx = cl(ik.rightElbowDx + ldx), rightElbowDy = cl(ik.rightElbowDy + ldy))
                IkJointKind.RIGHT_HAND -> ik.copy(rightHandDx = cl(ik.rightHandDx + ldx), rightHandDy = cl(ik.rightHandDy + ldy))
                IkJointKind.LEFT_KNEE -> ik.copy(leftKneeDx = cl(ik.leftKneeDx + ldx), leftKneeDy = cl(ik.leftKneeDy + ldy))
                IkJointKind.LEFT_FOOT -> ik.copy(leftFootDx = cl(ik.leftFootDx + ldx), leftFootDy = cl(ik.leftFootDy + ldy))
                IkJointKind.RIGHT_KNEE -> ik.copy(rightKneeDx = cl(ik.rightKneeDx + ldx), rightKneeDy = cl(ik.rightKneeDy + ldy))
                IkJointKind.RIGHT_FOOT -> ik.copy(rightFootDx = cl(ik.rightFootDx + ldx), rightFootDy = cl(ik.rightFootDy + ldy))
            }
        }

        proj.spriteCharacters.firstOrNull { it.id == id }?.let { sp ->
            val eval = ChromaToonsSpriteRig.evaluateActivity(
                sp.startTimeSec, sp.endTimeSec, sp.startX, sp.startY, sp.endX, sp.endY,
                sp.scale, sp.flippedHorizontal, sp.pose, sp.handPose, sp.isSpeaking, sp.smoothMotion,
                sp.activityKeyframes, t, sp.rotationDeg, baseFlippedVertical = sp.flippedVertical, baseIkOffsets = sp.ikOffsets
            )
            val nextIk = applyDelta(eval.ikOffsets, eval.scale, eval.flipped, eval.flippedVertical)
            if (rec || sp.activityKeyframes.isNotEmpty()) {
                val kf = ActivityKeyframe(
                    timeSec = t, x = eval.x, y = eval.y, scale = eval.scale,
                    rotationDeg = eval.rotationDeg, flippedHorizontal = eval.flipped,
                    flippedVertical = eval.flippedVertical, pose = eval.pose,
                    handPose = eval.handPose, isSpeaking = eval.isSpeaking,
                    ikOffsets = nextIk
                )
                val filtered = sp.activityKeyframes.filterNot { abs(it.timeSec - t) < 0.08f }
                updateProject(recordUndo = false) { p ->
                    p.copy(spriteCharacters = p.spriteCharacters.map {
                        if (it.id == id) it.copy(ikOffsets = nextIk, activityKeyframes = (filtered + kf).sortedBy { k -> k.timeSec }) else it
                    })
                }
            } else {
                updateProject(recordUndo = false) { p ->
                    p.copy(spriteCharacters = p.spriteCharacters.map { if (it.id == id) it.copy(ikOffsets = nextIk) else it })
                }
            }
            return
        }

        proj.characters.firstOrNull { it.id == id }?.let { ch ->
            val eval = ChromaToonsSpriteRig.evaluateActivity(
                ch.startTimeSec, ch.endTimeSec, ch.startX, ch.startY, ch.endX, ch.endY,
                ch.scale, ch.flippedHorizontal, ch.pose, ChromaHandPose.NEUTRAL, ch.isSpeaking, ch.smoothMotion,
                ch.activityKeyframes, t, ch.rotationDeg, baseFlippedVertical = ch.flippedVertical, baseIkOffsets = ch.ikOffsets
            )
            val nextIk = applyDelta(eval.ikOffsets, eval.scale, eval.flipped, eval.flippedVertical)
            if (rec || ch.activityKeyframes.isNotEmpty()) {
                val kf = ActivityKeyframe(
                    timeSec = t, x = eval.x, y = eval.y, scale = eval.scale,
                    rotationDeg = eval.rotationDeg, flippedHorizontal = eval.flipped,
                    flippedVertical = eval.flippedVertical, pose = eval.pose,
                    emotion = ch.emotion, isSpeaking = eval.isSpeaking,
                    ikOffsets = nextIk
                )
                val filtered = ch.activityKeyframes.filterNot { abs(it.timeSec - t) < 0.08f }
                updateProject(recordUndo = false) { p ->
                    p.copy(characters = p.characters.map {
                        if (it.id == id) it.copy(ikOffsets = nextIk, activityKeyframes = (filtered + kf).sortedBy { k -> k.timeSec }) else it
                    })
                }
            } else {
                updateProject(recordUndo = false) { p ->
                    p.copy(characters = p.characters.map { if (it.id == id) it.copy(ikOffsets = nextIk) else it })
                }
            }
        }
    }

    fun insertFramesAtPlayhead(deltaSec: Float = 1.0f) {
        val t = _playheadSec.value
        val d = deltaSec.coerceAtLeast(0.1f)
        updateProject(recordUndo = true) { p ->
            p.copy(
                durationSec = p.durationSec + d,
                spriteCharacters = p.spriteCharacters.map { item ->
                    if (item.isLocked) item else {
                        val (ns, ne) = TimelineAndCameraMath.computeRippleInsertFrames(item.startTimeSec, item.endTimeSec, t, d)
                        item.copy(startTimeSec = ns, endTimeSec = ne, activityKeyframes = TimelineAndCameraMath.rippleKeyframesInsert(item.activityKeyframes, t, d))
                    }
                },
                characters = p.characters.map { item ->
                    if (item.isLocked) item else {
                        val (ns, ne) = TimelineAndCameraMath.computeRippleInsertFrames(item.startTimeSec, item.endTimeSec, t, d)
                        item.copy(startTimeSec = ns, endTimeSec = ne, activityKeyframes = TimelineAndCameraMath.rippleKeyframesInsert(item.activityKeyframes, t, d))
                    }
                },
                shapes = p.shapes.map { item ->
                    if (item.isLocked) item else {
                        val (ns, ne) = TimelineAndCameraMath.computeRippleInsertFrames(item.startTimeSec, item.endTimeSec, t, d)
                        item.copy(startTimeSec = ns, endTimeSec = ne, activityKeyframes = TimelineAndCameraMath.rippleKeyframesInsert(item.activityKeyframes, t, d))
                    }
                },
                props = p.props.map { item ->
                    if (item.isLocked) item else {
                        val (ns, ne) = TimelineAndCameraMath.computeRippleInsertFrames(item.startTimeSec, item.endTimeSec, t, d)
                        item.copy(startTimeSec = ns, endTimeSec = ne, activityKeyframes = TimelineAndCameraMath.rippleKeyframesInsert(item.activityKeyframes, t, d))
                    }
                },
                videos = p.videos.map { item ->
                    if (item.isLocked) item else {
                        val (ns, ne) = TimelineAndCameraMath.computeRippleInsertFrames(item.startTimeSec, item.endTimeSec, t, d)
                        item.copy(startTimeSec = ns, endTimeSec = ne, activityKeyframes = TimelineAndCameraMath.rippleKeyframesInsert(item.activityKeyframes, t, d))
                    }
                },
                textOverlays = p.textOverlays.map { item ->
                    if (item.isLocked) item else {
                        val (ns, ne) = TimelineAndCameraMath.computeRippleInsertFrames(item.startTimeSec, item.endTimeSec, t, d)
                        item.copy(startTimeSec = ns, endTimeSec = ne)
                    }
                },
                sceneKeyframes = p.sceneKeyframes.map { sc ->
                    if (sc.isLocked) sc else {
                        val (ns, ne) = TimelineAndCameraMath.computeRippleInsertFrames(sc.timestampSec, sc.timestampSec + sc.durationSec, t, d)
                        sc.copy(timestampSec = ns, durationSec = (ne - ns).coerceAtLeast(0.5f))
                    }
                },
                audioTracks = p.audioTracks.map { aud ->
                    if (aud.isLocked) aud else {
                        val (ns, ne) = TimelineAndCameraMath.computeRippleInsertFrames(aud.startTimeSec, aud.startTimeSec + aud.durationSec, t, d)
                        aud.copy(startTimeSec = ns, durationSec = (ne - ns).coerceAtLeast(0.2f))
                    }
                }
            )
        }
        showToast("+${String.format("%.1fs", d)} inserted")
    }

    fun deleteFramesAtPlayhead(deltaSec: Float = 1.0f) {
        val t = _playheadSec.value
        val d = deltaSec.coerceAtLeast(0.1f)
        updateProject(recordUndo = true) { p ->
            val nextDur = (p.durationSec - d).coerceAtLeast(2f)
            p.copy(
                durationSec = nextDur,
                spriteCharacters = p.spriteCharacters.mapNotNull { item ->
                    if (item.isLocked) item else {
                        val span = TimelineAndCameraMath.computeRippleDeleteFrames(item.startTimeSec, item.endTimeSec, t, d) ?: return@mapNotNull null
                        item.copy(startTimeSec = span.first, endTimeSec = span.second, activityKeyframes = TimelineAndCameraMath.rippleKeyframesDelete(item.activityKeyframes, t, d))
                    }
                },
                characters = p.characters.mapNotNull { item ->
                    if (item.isLocked) item else {
                        val span = TimelineAndCameraMath.computeRippleDeleteFrames(item.startTimeSec, item.endTimeSec, t, d) ?: return@mapNotNull null
                        item.copy(startTimeSec = span.first, endTimeSec = span.second, activityKeyframes = TimelineAndCameraMath.rippleKeyframesDelete(item.activityKeyframes, t, d))
                    }
                },
                shapes = p.shapes.mapNotNull { item ->
                    if (item.isLocked) item else {
                        val span = TimelineAndCameraMath.computeRippleDeleteFrames(item.startTimeSec, item.endTimeSec, t, d) ?: return@mapNotNull null
                        item.copy(startTimeSec = span.first, endTimeSec = span.second, activityKeyframes = TimelineAndCameraMath.rippleKeyframesDelete(item.activityKeyframes, t, d))
                    }
                },
                props = p.props.mapNotNull { item ->
                    if (item.isLocked) item else {
                        val span = TimelineAndCameraMath.computeRippleDeleteFrames(item.startTimeSec, item.endTimeSec, t, d) ?: return@mapNotNull null
                        item.copy(startTimeSec = span.first, endTimeSec = span.second, activityKeyframes = TimelineAndCameraMath.rippleKeyframesDelete(item.activityKeyframes, t, d))
                    }
                },
                videos = p.videos.mapNotNull { item ->
                    if (item.isLocked) item else {
                        val span = TimelineAndCameraMath.computeRippleDeleteFrames(item.startTimeSec, item.endTimeSec, t, d) ?: return@mapNotNull null
                        item.copy(startTimeSec = span.first, endTimeSec = span.second, activityKeyframes = TimelineAndCameraMath.rippleKeyframesDelete(item.activityKeyframes, t, d))
                    }
                },
                textOverlays = p.textOverlays.mapNotNull { item ->
                    if (item.isLocked) item else {
                        val span = TimelineAndCameraMath.computeRippleDeleteFrames(item.startTimeSec, item.endTimeSec, t, d) ?: return@mapNotNull null
                        item.copy(startTimeSec = span.first, endTimeSec = span.second)
                    }
                },
                sceneKeyframes = p.sceneKeyframes.mapNotNull { sc ->
                    if (sc.isLocked) sc else {
                        val span = TimelineAndCameraMath.computeRippleDeleteFrames(sc.timestampSec, sc.timestampSec + sc.durationSec, t, d) ?: return@mapNotNull null
                        sc.copy(timestampSec = span.first, durationSec = (span.second - span.first).coerceAtLeast(0.5f))
                    }
                },
                audioTracks = p.audioTracks.mapNotNull { aud ->
                    if (aud.isLocked) aud else {
                        val span = TimelineAndCameraMath.computeRippleDeleteFrames(aud.startTimeSec, aud.startTimeSec + aud.durationSec, t, d) ?: return@mapNotNull null
                        aud.copy(startTimeSec = span.first, durationSec = (span.second - span.first).coerceAtLeast(0.2f))
                    }
                }
            )
        }
        _playheadSec.value = _playheadSec.value.coerceIn(0f, _project.value.durationSec)
        showToast("-${String.format("%.1fs", d)} deleted")
    }

    fun updateSceneKeyframe(sceneId: String, transform: (SceneKeyframe) -> SceneKeyframe) {
        updateProject { p ->
            p.copy(sceneKeyframes = p.sceneKeyframes.map { if (it.id == sceneId) transform(it) else it })
        }
    }

    fun updateChromaKeyConfig(config: ChromaKeyConfig) {
        updateProject { it.copy(chromaKeyConfig = config, chromaKeyEnabled = config.enabled) }
    }

    fun updateColorGrading(config: ColorGradingConfig) {
        updateProject { it.copy(colorGrading = config) }
    }

    fun updateCameraShake(preset: CameraShakePreset) {
        updateProject { it.copy(cameraShakePreset = preset) }
    }

    // ==================== UNIFIED HIT-TEST, DRAG, TRIM, DUPLICATE ====================

    fun hitTestAtPoint(normX: Float, normY: Float): String? {
        val time = _playheadSec.value
        val proj = _project.value

        data class Candidate(val id: String, val z: Int)
        val candidates = mutableListOf<Candidate>()

        proj.videos.filter { it.isVisible && time in it.startTimeSec..it.endTimeSec }.forEach { vid ->
            val bounds = StudioStageRenderer.getSelectedObjectBounds(proj, vid.id, time)
            if (bounds != null && abs(normX - bounds.centerXNorm) < bounds.halfWNorm * 1.15f && abs(normY - bounds.centerYNorm) < bounds.halfHNorm * 1.15f) {
                candidates.add(Candidate(vid.id, vid.zOrder))
            }
        }
        proj.spriteCharacters.filter { it.isVisible && time in it.startTimeSec..it.endTimeSec }.forEach { sp ->
            val bounds = StudioStageRenderer.getSelectedObjectBounds(proj, sp.id, time)
            if (bounds != null && abs(normX - bounds.centerXNorm) < bounds.halfWNorm * 1.25f && abs(normY - bounds.centerYNorm) < bounds.halfHNorm * 1.15f) {
                candidates.add(Candidate(sp.id, sp.zOrder))
            }
        }
        proj.characters.filter { it.isVisible && time in it.startTimeSec..it.endTimeSec }.forEach { ch ->
            val bounds = StudioStageRenderer.getSelectedObjectBounds(proj, ch.id, time)
            if (bounds != null && abs(normX - bounds.centerXNorm) < bounds.halfWNorm * 1.25f && abs(normY - bounds.centerYNorm) < bounds.halfHNorm * 1.15f) {
                candidates.add(Candidate(ch.id, ch.zOrder))
            }
        }
        proj.props.filter { it.isVisible && time in it.startTimeSec..it.endTimeSec }.forEach { pr ->
            val bounds = StudioStageRenderer.getSelectedObjectBounds(proj, pr.id, time)
            if (bounds != null && abs(normX - bounds.centerXNorm) < bounds.halfWNorm * 1.25f && abs(normY - bounds.centerYNorm) < bounds.halfHNorm * 1.25f) {
                candidates.add(Candidate(pr.id, pr.zOrder))
            }
        }
        proj.shapes.filter { it.isVisible && time in it.startTimeSec..it.endTimeSec }.forEach { sh ->
            val bounds = StudioStageRenderer.getSelectedObjectBounds(proj, sh.id, time)
            if (bounds != null && abs(normX - bounds.centerXNorm) < bounds.halfWNorm * 1.25f && abs(normY - bounds.centerYNorm) < bounds.halfHNorm * 1.25f) {
                candidates.add(Candidate(sh.id, sh.zOrder))
            }
        }
        proj.textOverlays.filter { it.isVisible && time in it.startTimeSec..it.endTimeSec }.forEach { tx ->
            val bounds = StudioStageRenderer.getSelectedObjectBounds(proj, tx.id, time)
            if (bounds != null && abs(normX - bounds.centerXNorm) < bounds.halfWNorm * 1.15f && abs(normY - bounds.centerYNorm) < bounds.halfHNorm * 1.35f) {
                candidates.add(Candidate(tx.id, 9999))
            }
        }

        return candidates.maxByOrNull { it.z }?.id
    }

    fun hitTestAndSelect(normX: Float, normY: Float) {
        val bestId = hitTestAtPoint(normX, normY)
        selectLayer(bestId)
        if (bestId != null && isLayerLocked(bestId)) {
            showToast("Selected locked layer (unlock to move)")
        }
    }

    fun beginStageTransform() {
        if (undoStack.size >= 40) undoStack.removeFirst()
        undoStack.addLast(_project.value)
        redoStack.clear()
        _canUndo.value = true
        _canRedo.value = false
    }

    fun scaleSelectedLayerTo(newScale: Float) {
        val id = _selectedLayerId.value ?: return
        if (isLayerLocked(id)) return
        val clamped = newScale.coerceIn(0.25f, 4.0f)
        val proj = _project.value
        val t = _playheadSec.value
        val rec = _isRecordingActivity.value

        when {
            proj.spriteCharacters.any { it.id == id } -> {
                val sp = proj.spriteCharacters.first { it.id == id }
                if (rec || sp.activityKeyframes.isNotEmpty()) {
                    val eval = ChromaToonsSpriteRig.evaluateActivity(
                        sp.startTimeSec, sp.endTimeSec, sp.startX, sp.startY, sp.endX, sp.endY,
                        sp.scale, sp.flippedHorizontal, sp.pose, sp.handPose, sp.isSpeaking, sp.smoothMotion,
                        sp.activityKeyframes, t, sp.rotationDeg, sp.emotion, sp.eyeBlink, sp.eyeGazeX, sp.eyeGazeY,
                        sp.eyebrowRaise, sp.eyebrowTiltDeg, sp.headTiltDeg, sp.flippedVertical, sp.ikOffsets
                    )
                    val curEasing = sp.activityKeyframes.firstOrNull { abs(it.timeSec - t) < 0.08f }?.easing ?: EasingCurve.LINEAR
                    upsertSpriteKeyframe(
                        id,
                        ActivityKeyframe(
                            t, eval.x, eval.y, clamped, eval.rotationDeg,
                            flippedHorizontal = eval.flipped, flippedVertical = eval.flippedVertical,
                            pose = eval.pose, emotion = eval.emotion, handPose = eval.handPose,
                            isSpeaking = eval.isSpeaking, viseme = eval.viseme, speakEnergy = eval.speakEnergy,
                            eyeBlink = eval.eyeBlink, eyeGazeX = eval.eyeGazeX, eyeGazeY = eval.eyeGazeY,
                            eyebrowRaise = eval.eyebrowRaise, eyebrowTiltDeg = eval.eyebrowTiltDeg, headTiltDeg = eval.headTiltDeg,
                            easing = curEasing, ikOffsets = eval.ikOffsets, parentAttached = eval.parentAttached
                        )
                    )
                } else {
                    updateProject(recordUndo = false) { p ->
                        p.copy(spriteCharacters = p.spriteCharacters.map { if (it.id == id) it.copy(scale = clamped) else it })
                    }
                }
            }
            proj.characters.any { it.id == id } -> {
                val ch = proj.characters.first { it.id == id }
                if (rec || ch.activityKeyframes.isNotEmpty()) {
                    val eval = ChromaToonsSpriteRig.evaluateActivity(
                        ch.startTimeSec, ch.endTimeSec, ch.startX, ch.startY, ch.endX, ch.endY,
                        ch.scale, ch.flippedHorizontal, ch.pose, ChromaHandPose.NEUTRAL, ch.isSpeaking, ch.smoothMotion,
                        ch.activityKeyframes, t, ch.rotationDeg, ch.emotion, ch.eyeBlink, ch.eyeGazeX, ch.eyeGazeY,
                        ch.eyebrowRaise, ch.eyebrowTiltDeg, ch.headTiltDeg, ch.flippedVertical, ch.ikOffsets
                    )
                    val curEasing = ch.activityKeyframes.firstOrNull { abs(it.timeSec - t) < 0.08f }?.easing ?: EasingCurve.LINEAR
                    upsertCharacterKeyframe(
                        id,
                        ActivityKeyframe(
                            t, eval.x, eval.y, clamped, eval.rotationDeg,
                            flippedHorizontal = eval.flipped, flippedVertical = eval.flippedVertical,
                            pose = eval.pose, emotion = eval.emotion,
                            isSpeaking = eval.isSpeaking, viseme = eval.viseme, speakEnergy = eval.speakEnergy,
                            eyeBlink = eval.eyeBlink, eyeGazeX = eval.eyeGazeX, eyeGazeY = eval.eyeGazeY,
                            eyebrowRaise = eval.eyebrowRaise, eyebrowTiltDeg = eval.eyebrowTiltDeg, headTiltDeg = eval.headTiltDeg,
                            easing = curEasing, ikOffsets = eval.ikOffsets, parentAttached = eval.parentAttached
                        )
                    )
                } else {
                    updateProject(recordUndo = false) { p ->
                        p.copy(characters = p.characters.map { if (it.id == id) it.copy(scale = clamped) else it })
                    }
                }
            }
            proj.videos.any { it.id == id } -> {
                val vid = proj.videos.first { it.id == id }
                if (rec || vid.activityKeyframes.isNotEmpty()) {
                    val eval = ChromaToonsSpriteRig.evaluateActivity(
                        vid.startTimeSec, vid.endTimeSec, vid.startX, vid.startY, vid.endX, vid.endY,
                        vid.scale, vid.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, vid.smoothMotion,
                        vid.activityKeyframes, t, vid.rotationDeg, baseFlippedVertical = vid.flippedVertical
                    )
                    val curEasing = vid.activityKeyframes.firstOrNull { abs(it.timeSec - t) < 0.08f }?.easing ?: EasingCurve.LINEAR
                    upsertVideoKeyframe(id, ActivityKeyframe(t, eval.x, eval.y, clamped, eval.rotationDeg, flippedHorizontal = eval.flipped, flippedVertical = eval.flippedVertical, easing = curEasing, parentAttached = eval.parentAttached))
                } else {
                    updateProject(recordUndo = false) { p ->
                        p.copy(videos = p.videos.map { if (it.id == id) it.copy(scale = clamped) else it })
                    }
                }
            }
            proj.props.any { it.id == id } -> {
                val pr = proj.props.first { it.id == id }
                if (rec || pr.activityKeyframes.isNotEmpty()) {
                    val eval = ChromaToonsSpriteRig.evaluateActivity(
                        pr.startTimeSec, pr.endTimeSec, pr.startX, pr.startY, pr.endX, pr.endY,
                        pr.scale, pr.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, pr.smoothMotion,
                        pr.activityKeyframes, t, pr.rotationDeg, baseFlippedVertical = pr.flippedVertical
                    )
                    val curEasing = pr.activityKeyframes.firstOrNull { abs(it.timeSec - t) < 0.08f }?.easing ?: EasingCurve.LINEAR
                    upsertPropKeyframe(id, ActivityKeyframe(t, eval.x, eval.y, clamped, eval.rotationDeg, flippedHorizontal = eval.flipped, flippedVertical = eval.flippedVertical, easing = curEasing, parentAttached = eval.parentAttached))
                } else {
                    updateProject(recordUndo = false) { p ->
                        p.copy(props = p.props.map { if (it.id == id) it.copy(scale = clamped) else it })
                    }
                }
            }
            proj.shapes.any { it.id == id } -> {
                val sh = proj.shapes.first { it.id == id }
                if (rec || sh.activityKeyframes.isNotEmpty()) {
                    val eval = ChromaToonsSpriteRig.evaluateActivity(
                        sh.startTimeSec, sh.endTimeSec, sh.startX, sh.startY, sh.endX, sh.endY,
                        sh.scale, sh.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, sh.smoothMotion,
                        sh.activityKeyframes, t, sh.rotationDeg, baseFlippedVertical = sh.flippedVertical
                    )
                    val curEasing = sh.activityKeyframes.firstOrNull { abs(it.timeSec - t) < 0.08f }?.easing ?: EasingCurve.LINEAR
                    upsertShapeKeyframe(id, ActivityKeyframe(t, eval.x, eval.y, clamped, eval.rotationDeg, flippedHorizontal = eval.flipped, flippedVertical = eval.flippedVertical, easing = curEasing, parentAttached = eval.parentAttached))
                } else {
                    updateProject(recordUndo = false) { p ->
                        p.copy(shapes = p.shapes.map { if (it.id == id) it.copy(scale = clamped) else it })
                    }
                }
            }
            proj.textOverlays.any { it.id == id } -> {
                updateProject(recordUndo = false) { p ->
                    p.copy(textOverlays = p.textOverlays.map { if (it.id == id) it.copy(scale = clamped) else it })
                }
            }
        }
    }

    fun rotateSelectedLayerTo(newRotDeg: Float) {
        val id = _selectedLayerId.value ?: return
        if (isLayerLocked(id)) return
        val normalizedDeg = ((newRotDeg % 360f) + 360f) % 360f
        val signedDeg = if (normalizedDeg > 180f) normalizedDeg - 360f else normalizedDeg
        val proj = _project.value
        val t = _playheadSec.value
        val rec = _isRecordingActivity.value

        when {
            proj.spriteCharacters.any { it.id == id } -> {
                val sp = proj.spriteCharacters.first { it.id == id }
                if (rec || sp.activityKeyframes.isNotEmpty()) {
                    val eval = ChromaToonsSpriteRig.evaluateActivity(
                        sp.startTimeSec, sp.endTimeSec, sp.startX, sp.startY, sp.endX, sp.endY,
                        sp.scale, sp.flippedHorizontal, sp.pose, sp.handPose, sp.isSpeaking, sp.smoothMotion,
                        sp.activityKeyframes, t, sp.rotationDeg, sp.emotion, sp.eyeBlink, sp.eyeGazeX, sp.eyeGazeY,
                        sp.eyebrowRaise, sp.eyebrowTiltDeg, sp.headTiltDeg, sp.flippedVertical, sp.ikOffsets
                    )
                    val curEasing = sp.activityKeyframes.firstOrNull { abs(it.timeSec - t) < 0.08f }?.easing ?: EasingCurve.LINEAR
                    upsertSpriteKeyframe(
                        id,
                        ActivityKeyframe(
                            t, eval.x, eval.y, eval.scale, signedDeg,
                            flippedHorizontal = eval.flipped, flippedVertical = eval.flippedVertical,
                            pose = eval.pose, emotion = eval.emotion, handPose = eval.handPose,
                            isSpeaking = eval.isSpeaking, viseme = eval.viseme, speakEnergy = eval.speakEnergy,
                            eyeBlink = eval.eyeBlink, eyeGazeX = eval.eyeGazeX, eyeGazeY = eval.eyeGazeY,
                            eyebrowRaise = eval.eyebrowRaise, eyebrowTiltDeg = eval.eyebrowTiltDeg, headTiltDeg = eval.headTiltDeg,
                            easing = curEasing, ikOffsets = eval.ikOffsets, parentAttached = eval.parentAttached
                        )
                    )
                } else {
                    updateProject(recordUndo = false) { p ->
                        p.copy(spriteCharacters = p.spriteCharacters.map { if (it.id == id) it.copy(rotationDeg = signedDeg) else it })
                    }
                }
            }
            proj.characters.any { it.id == id } -> {
                val ch = proj.characters.first { it.id == id }
                if (rec || ch.activityKeyframes.isNotEmpty()) {
                    val eval = ChromaToonsSpriteRig.evaluateActivity(
                        ch.startTimeSec, ch.endTimeSec, ch.startX, ch.startY, ch.endX, ch.endY,
                        ch.scale, ch.flippedHorizontal, ch.pose, ChromaHandPose.NEUTRAL, ch.isSpeaking, ch.smoothMotion,
                        ch.activityKeyframes, t, ch.rotationDeg, ch.emotion, ch.eyeBlink, ch.eyeGazeX, ch.eyeGazeY,
                        ch.eyebrowRaise, ch.eyebrowTiltDeg, ch.headTiltDeg, ch.flippedVertical, ch.ikOffsets
                    )
                    val curEasing = ch.activityKeyframes.firstOrNull { abs(it.timeSec - t) < 0.08f }?.easing ?: EasingCurve.LINEAR
                    upsertCharacterKeyframe(
                        id,
                        ActivityKeyframe(
                            t, eval.x, eval.y, eval.scale, signedDeg,
                            flippedHorizontal = eval.flipped, flippedVertical = eval.flippedVertical,
                            pose = eval.pose, emotion = eval.emotion,
                            isSpeaking = eval.isSpeaking, viseme = eval.viseme, speakEnergy = eval.speakEnergy,
                            eyeBlink = eval.eyeBlink, eyeGazeX = eval.eyeGazeX, eyeGazeY = eval.eyeGazeY,
                            eyebrowRaise = eval.eyebrowRaise, eyebrowTiltDeg = eval.eyebrowTiltDeg, headTiltDeg = eval.headTiltDeg,
                            easing = curEasing, ikOffsets = eval.ikOffsets, parentAttached = eval.parentAttached
                        )
                    )
                } else {
                    updateProject(recordUndo = false) { p ->
                        p.copy(characters = p.characters.map { if (it.id == id) it.copy(rotationDeg = signedDeg) else it })
                    }
                }
            }
            proj.videos.any { it.id == id } -> {
                val vid = proj.videos.first { it.id == id }
                if (rec || vid.activityKeyframes.isNotEmpty()) {
                    val eval = ChromaToonsSpriteRig.evaluateActivity(
                        vid.startTimeSec, vid.endTimeSec, vid.startX, vid.startY, vid.endX, vid.endY,
                        vid.scale, vid.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, vid.smoothMotion,
                        vid.activityKeyframes, t, vid.rotationDeg, baseFlippedVertical = vid.flippedVertical
                    )
                    val curEasing = vid.activityKeyframes.firstOrNull { abs(it.timeSec - t) < 0.08f }?.easing ?: EasingCurve.LINEAR
                    upsertVideoKeyframe(id, ActivityKeyframe(t, eval.x, eval.y, eval.scale, signedDeg, flippedHorizontal = eval.flipped, flippedVertical = eval.flippedVertical, easing = curEasing, parentAttached = eval.parentAttached))
                } else {
                    updateProject(recordUndo = false) { p ->
                        p.copy(videos = p.videos.map { if (it.id == id) it.copy(rotationDeg = signedDeg) else it })
                    }
                }
            }
            proj.props.any { it.id == id } -> {
                val pr = proj.props.first { it.id == id }
                if (rec || pr.activityKeyframes.isNotEmpty()) {
                    val eval = ChromaToonsSpriteRig.evaluateActivity(
                        pr.startTimeSec, pr.endTimeSec, pr.startX, pr.startY, pr.endX, pr.endY,
                        pr.scale, pr.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, pr.smoothMotion,
                        pr.activityKeyframes, t, pr.rotationDeg, baseFlippedVertical = pr.flippedVertical
                    )
                    val curEasing = pr.activityKeyframes.firstOrNull { abs(it.timeSec - t) < 0.08f }?.easing ?: EasingCurve.LINEAR
                    upsertPropKeyframe(id, ActivityKeyframe(t, eval.x, eval.y, eval.scale, signedDeg, flippedHorizontal = eval.flipped, flippedVertical = eval.flippedVertical, easing = curEasing, parentAttached = eval.parentAttached))
                } else {
                    updateProject(recordUndo = false) { p ->
                        p.copy(props = p.props.map { if (it.id == id) it.copy(rotationDeg = signedDeg) else it })
                    }
                }
            }
            proj.shapes.any { it.id == id } -> {
                val sh = proj.shapes.first { it.id == id }
                if (rec || sh.activityKeyframes.isNotEmpty()) {
                    val eval = ChromaToonsSpriteRig.evaluateActivity(
                        sh.startTimeSec, sh.endTimeSec, sh.startX, sh.startY, sh.endX, sh.endY,
                        sh.scale, sh.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, sh.smoothMotion,
                        sh.activityKeyframes, t, sh.rotationDeg, baseFlippedVertical = sh.flippedVertical
                    )
                    val curEasing = sh.activityKeyframes.firstOrNull { abs(it.timeSec - t) < 0.08f }?.easing ?: EasingCurve.LINEAR
                    upsertShapeKeyframe(id, ActivityKeyframe(t, eval.x, eval.y, eval.scale, signedDeg, flippedHorizontal = eval.flipped, flippedVertical = eval.flippedVertical, easing = curEasing, parentAttached = eval.parentAttached))
                } else {
                    updateProject(recordUndo = false) { p ->
                        p.copy(shapes = p.shapes.map { if (it.id == id) it.copy(rotationDeg = signedDeg) else it })
                    }
                }
            }
            proj.textOverlays.any { it.id == id } -> {
                updateProject(recordUndo = false) { p ->
                    p.copy(textOverlays = p.textOverlays.map { if (it.id == id) it.copy(rotationDeg = signedDeg) else it })
                }
            }
        }
    }

    fun dragSelectedLayer(dxNorm: Float, dyNorm: Float) {
        val id = _selectedLayerId.value ?: return
        if (isLayerLocked(id)) return
        val proj = _project.value
        val t = _playheadSec.value
        val rec = _isRecordingActivity.value

        proj.spriteCharacters.firstOrNull { it.id == id }?.let { sp ->
            if (rec || sp.activityKeyframes.isNotEmpty()) {
                val eval = ChromaToonsSpriteRig.evaluateActivity(
                    sp.startTimeSec, sp.endTimeSec, sp.startX, sp.startY, sp.endX, sp.endY,
                    sp.scale, sp.flippedHorizontal, sp.pose, sp.handPose, sp.isSpeaking, sp.smoothMotion,
                    sp.activityKeyframes, t, sp.rotationDeg, sp.emotion, sp.eyeBlink, sp.eyeGazeX, sp.eyeGazeY,
                    sp.eyebrowRaise, sp.eyebrowTiltDeg, sp.headTiltDeg, sp.flippedVertical, sp.ikOffsets
                )
                val nx = (eval.x + dxNorm).coerceIn(0.06f, 0.94f)
                val ny = (eval.y + dyNorm).coerceIn(0.15f, 0.94f)
                val autoFlip = if (rec && abs(dxNorm) > 0.002f) dxNorm > 0f else eval.flipped
                val curEasing = sp.activityKeyframes.firstOrNull { abs(it.timeSec - t) < 0.08f }?.easing ?: EasingCurve.LINEAR
                upsertSpriteKeyframe(
                    id,
                    ActivityKeyframe(
                        t, nx, ny, eval.scale, eval.rotationDeg,
                        flippedHorizontal = autoFlip, flippedVertical = eval.flippedVertical,
                        pose = eval.pose, emotion = eval.emotion, handPose = eval.handPose,
                        isSpeaking = eval.isSpeaking, viseme = eval.viseme, speakEnergy = eval.speakEnergy,
                        eyeBlink = eval.eyeBlink, eyeGazeX = eval.eyeGazeX, eyeGazeY = eval.eyeGazeY,
                        eyebrowRaise = eval.eyebrowRaise, eyebrowTiltDeg = eval.eyebrowTiltDeg, headTiltDeg = eval.headTiltDeg,
                        easing = curEasing, ikOffsets = eval.ikOffsets, parentAttached = eval.parentAttached
                    )
                )
                return
            }
            updateProject(recordUndo = false) { p ->
                p.copy(spriteCharacters = p.spriteCharacters.map { item ->
                    if (item.id != id) item
                    else {
                        val moveBoth = abs(item.startX - item.endX) < 0.005f && abs(item.startY - item.endY) < 0.005f
                        when {
                            moveBoth -> {
                                val nx = (item.startX + dxNorm).coerceIn(0.06f, 0.94f)
                                val ny = (item.startY + dyNorm).coerceIn(0.15f, 0.94f)
                                item.copy(startX = nx, startY = ny, endX = nx, endY = ny)
                            }
                            _keyframeEditTarget.value == KeyframeEditTarget.START_POS -> item.copy(
                                startX = (item.startX + dxNorm).coerceIn(0.06f, 0.94f),
                                startY = (item.startY + dyNorm).coerceIn(0.15f, 0.94f)
                            )
                            else -> item.copy(
                                endX = (item.endX + dxNorm).coerceIn(0.06f, 0.94f),
                                endY = (item.endY + dyNorm).coerceIn(0.15f, 0.94f)
                            )
                        }
                    }
                })
            }
            return
        }

        proj.characters.firstOrNull { it.id == id }?.let { ch ->
            if (rec || ch.activityKeyframes.isNotEmpty()) {
                val eval = ChromaToonsSpriteRig.evaluateActivity(
                    ch.startTimeSec, ch.endTimeSec, ch.startX, ch.startY, ch.endX, ch.endY,
                    ch.scale, ch.flippedHorizontal, ch.pose, ChromaHandPose.NEUTRAL, ch.isSpeaking, ch.smoothMotion,
                    ch.activityKeyframes, t, ch.rotationDeg, ch.emotion, ch.eyeBlink, ch.eyeGazeX, ch.eyeGazeY,
                    ch.eyebrowRaise, ch.eyebrowTiltDeg, ch.headTiltDeg, ch.flippedVertical, ch.ikOffsets
                )
                val nx = (eval.x + dxNorm).coerceIn(0.06f, 0.94f)
                val ny = (eval.y + dyNorm).coerceIn(0.15f, 0.94f)
                val curEasing = ch.activityKeyframes.firstOrNull { abs(it.timeSec - t) < 0.08f }?.easing ?: EasingCurve.LINEAR
                upsertCharacterKeyframe(
                    id,
                    ActivityKeyframe(
                        t, nx, ny, eval.scale, eval.rotationDeg,
                        flippedHorizontal = eval.flipped, flippedVertical = eval.flippedVertical,
                        pose = eval.pose, emotion = eval.emotion,
                        isSpeaking = eval.isSpeaking, viseme = eval.viseme, speakEnergy = eval.speakEnergy,
                        eyeBlink = eval.eyeBlink, eyeGazeX = eval.eyeGazeX, eyeGazeY = eval.eyeGazeY,
                        eyebrowRaise = eval.eyebrowRaise, eyebrowTiltDeg = eval.eyebrowTiltDeg, headTiltDeg = eval.headTiltDeg,
                        easing = curEasing, ikOffsets = eval.ikOffsets, parentAttached = eval.parentAttached
                    )
                )
                return
            }
            updateProject(recordUndo = false) { p ->
                p.copy(characters = p.characters.map { item ->
                    if (item.id != id) item
                    else {
                        val moveBoth = abs(item.startX - item.endX) < 0.005f && abs(item.startY - item.endY) < 0.005f
                        when {
                            moveBoth -> {
                                val nx = (item.startX + dxNorm).coerceIn(0.06f, 0.94f)
                                val ny = (item.startY + dyNorm).coerceIn(0.15f, 0.94f)
                                item.copy(startX = nx, startY = ny, endX = nx, endY = ny)
                            }
                            _keyframeEditTarget.value == KeyframeEditTarget.START_POS -> item.copy(
                                startX = (item.startX + dxNorm).coerceIn(0.06f, 0.94f),
                                startY = (item.startY + dyNorm).coerceIn(0.15f, 0.94f)
                            )
                            else -> item.copy(
                                endX = (item.endX + dxNorm).coerceIn(0.06f, 0.94f),
                                endY = (item.endY + dyNorm).coerceIn(0.15f, 0.94f)
                            )
                        }
                    }
                })
            }
            return
        }

        proj.shapes.firstOrNull { it.id == id }?.let { sh ->
            if (rec || sh.activityKeyframes.isNotEmpty()) {
                val eval = ChromaToonsSpriteRig.evaluateActivity(
                    sh.startTimeSec, sh.endTimeSec, sh.startX, sh.startY, sh.endX, sh.endY,
                    sh.scale, sh.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, sh.smoothMotion,
                    sh.activityKeyframes, t, sh.rotationDeg, baseFlippedVertical = sh.flippedVertical
                )
                val nx = (eval.x + dxNorm).coerceIn(0.05f, 0.95f)
                val ny = (eval.y + dyNorm).coerceIn(0.05f, 0.95f)
                val curEasing = sh.activityKeyframes.firstOrNull { abs(it.timeSec - t) < 0.08f }?.easing ?: EasingCurve.LINEAR
                upsertShapeKeyframe(
                    id,
                    ActivityKeyframe(t, nx, ny, eval.scale, rotationDeg = eval.rotationDeg, flippedHorizontal = eval.flipped, flippedVertical = eval.flippedVertical, easing = curEasing, parentAttached = eval.parentAttached)
                )
                return
            }
            updateProject(recordUndo = false) { p ->
                p.copy(shapes = p.shapes.map { item ->
                    if (item.id != id) item
                    else {
                        val moveBoth = abs(item.startX - item.endX) < 0.005f && abs(item.startY - item.endY) < 0.005f
                        when {
                            moveBoth -> {
                                val nx = (item.startX + dxNorm).coerceIn(0.05f, 0.95f)
                                val ny = (item.startY + dyNorm).coerceIn(0.05f, 0.95f)
                                item.copy(startX = nx, startY = ny, endX = nx, endY = ny)
                            }
                            _keyframeEditTarget.value == KeyframeEditTarget.START_POS -> item.copy(
                                startX = (item.startX + dxNorm).coerceIn(0.05f, 0.95f),
                                startY = (item.startY + dyNorm).coerceIn(0.05f, 0.95f)
                            )
                            else -> item.copy(
                                endX = (item.endX + dxNorm).coerceIn(0.05f, 0.95f),
                                endY = (item.endY + dyNorm).coerceIn(0.05f, 0.95f)
                            )
                        }
                    }
                })
            }
            return
        }

        proj.props.firstOrNull { it.id == id }?.let { pr ->
            val eval = ChromaToonsSpriteRig.evaluateActivity(
                pr.startTimeSec, pr.endTimeSec, pr.startX, pr.startY, pr.endX, pr.endY,
                pr.scale, pr.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, pr.smoothMotion,
                pr.activityKeyframes, t, pr.rotationDeg, baseFlippedVertical = pr.flippedVertical
            )
            // When attached to a character hand/bone, dragging on stage directly adjusts grip offset!
            if (!pr.parentLink.parentLayerId.isNullOrBlank() &&
                pr.parentLink.targetBone != BoneAttachmentTarget.NONE &&
                eval.parentAttached
            ) {
                updateProject(recordUndo = false) { p ->
                    p.copy(props = p.props.map { item ->
                        if (item.id != id) item
                        else item.copy(
                            parentLink = item.parentLink.copy(
                                offsetXNorm = (item.parentLink.offsetXNorm + dxNorm).coerceIn(-0.45f, 0.45f),
                                offsetYNorm = (item.parentLink.offsetYNorm + dyNorm).coerceIn(-0.45f, 0.45f)
                            )
                        )
                    })
                }
                return
            }
            if (rec || pr.activityKeyframes.isNotEmpty()) {
                val nx = (eval.x + dxNorm).coerceIn(0.05f, 0.95f)
                val ny = (eval.y + dyNorm).coerceIn(0.05f, 0.95f)
                val curEasing = pr.activityKeyframes.firstOrNull { abs(it.timeSec - t) < 0.08f }?.easing ?: EasingCurve.LINEAR
                upsertPropKeyframe(
                    id,
                    ActivityKeyframe(t, nx, ny, eval.scale, rotationDeg = eval.rotationDeg, flippedHorizontal = eval.flipped, flippedVertical = eval.flippedVertical, easing = curEasing, parentAttached = eval.parentAttached)
                )
                return
            }
            updateProject(recordUndo = false) { p ->
                p.copy(props = p.props.map { item ->
                    if (item.id != id) item
                    else {
                        val moveBoth = abs(item.startX - item.endX) < 0.005f && abs(item.startY - item.endY) < 0.005f
                        when {
                            moveBoth -> {
                                val nx = (item.startX + dxNorm).coerceIn(0.05f, 0.95f)
                                val ny = (item.startY + dyNorm).coerceIn(0.05f, 0.95f)
                                item.copy(startX = nx, startY = ny, endX = nx, endY = ny)
                            }
                            _keyframeEditTarget.value == KeyframeEditTarget.START_POS -> item.copy(
                                startX = (item.startX + dxNorm).coerceIn(0.05f, 0.95f),
                                startY = (item.startY + dyNorm).coerceIn(0.05f, 0.95f)
                            )
                            else -> item.copy(
                                endX = (item.endX + dxNorm).coerceIn(0.05f, 0.95f),
                                endY = (item.endY + dyNorm).coerceIn(0.05f, 0.95f)
                            )
                        }
                    }
                })
            }
            return
        }

        proj.videos.firstOrNull { it.id == id }?.let { vid ->
            if (rec || vid.activityKeyframes.isNotEmpty()) {
                val eval = ChromaToonsSpriteRig.evaluateActivity(
                    vid.startTimeSec, vid.endTimeSec, vid.startX, vid.startY, vid.endX, vid.endY,
                    vid.scale, vid.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, vid.smoothMotion,
                    vid.activityKeyframes, t, vid.rotationDeg, baseFlippedVertical = vid.flippedVertical
                )
                val nx = (eval.x + dxNorm).coerceIn(0.05f, 0.95f)
                val ny = (eval.y + dyNorm).coerceIn(0.05f, 0.95f)
                val curEasing = vid.activityKeyframes.firstOrNull { abs(it.timeSec - t) < 0.08f }?.easing ?: EasingCurve.LINEAR
                upsertVideoKeyframe(
                    id,
                    ActivityKeyframe(t, nx, ny, eval.scale, rotationDeg = eval.rotationDeg, flippedHorizontal = eval.flipped, flippedVertical = eval.flippedVertical, easing = curEasing, parentAttached = eval.parentAttached)
                )
                return
            }
            updateProject(recordUndo = false) { p ->
                p.copy(videos = p.videos.map { item ->
                    if (item.id != id) item
                    else {
                        val moveBoth = abs(item.startX - item.endX) < 0.005f && abs(item.startY - item.endY) < 0.005f
                        when {
                            moveBoth -> {
                                val nx = (item.startX + dxNorm).coerceIn(0.05f, 0.95f)
                                val ny = (item.startY + dyNorm).coerceIn(0.05f, 0.95f)
                                item.copy(startX = nx, startY = ny, endX = nx, endY = ny)
                            }
                            _keyframeEditTarget.value == KeyframeEditTarget.START_POS -> item.copy(
                                startX = (item.startX + dxNorm).coerceIn(0.05f, 0.95f),
                                startY = (item.startY + dyNorm).coerceIn(0.05f, 0.95f)
                            )
                            else -> item.copy(
                                endX = (item.endX + dxNorm).coerceIn(0.05f, 0.95f),
                                endY = (item.endY + dyNorm).coerceIn(0.05f, 0.95f)
                            )
                        }
                    }
                })
            }
            return
        }

        proj.textOverlays.firstOrNull { it.id == id }?.let { tx ->
            val curX = tx.posX ?: 0.5f
            val curY = tx.posY ?: when (tx.trackType) {
                TextTrackType.HEADLINE_BANNER -> 0.12f
                TextTrackType.CENTER_CAPTION -> 0.50f
                TextTrackType.DIALOGUE_SUBTITLE -> 0.82f
                TextTrackType.BOTTOM_WATERMARK -> 0.92f
            }
            updateProject(recordUndo = false) { p ->
                p.copy(textOverlays = p.textOverlays.map {
                    if (it.id == id) it.copy(
                        posX = (curX + dxNorm).coerceIn(0.08f, 0.92f),
                        posY = (curY + dyNorm).coerceIn(0.06f, 0.94f)
                    ) else it
                })
            }
        }
    }

    fun trimSelectedLeftToPlayhead() {
        val id = _selectedLayerId.value ?: return
        if (isLayerLocked(id)) {
            showToast("Layer is locked — unlock to trim")
            return
        }
        resizeClipLeft(id, _playheadSec.value)
    }

    fun trimSelectedRightToPlayhead() {
        val id = _selectedLayerId.value ?: return
        if (isLayerLocked(id)) {
            showToast("Layer is locked — unlock to trim")
            return
        }
        resizeClipRight(id, _playheadSec.value)
    }

    fun duplicateSelectedLayer() {
        val id = _selectedLayerId.value ?: return
        val proj = _project.value
        val maxZ = currentMaxZ(proj) + 1
        proj.videos.firstOrNull { it.id == id }?.let { vid ->
            val newId = "vid_${UUID.randomUUID().toString().take(8)}"
            val dur = (vid.endTimeSec - vid.startTimeSec).coerceAtLeast(1f)
            val copy = vid.copy(
                id = newId,
                name = "${vid.name} Copy",
                isLocked = false,
                startTimeSec = vid.endTimeSec,
                endTimeSec = vid.endTimeSec + dur,
                zOrder = maxZ
            )
            updateProject { p ->
                p.copy(videos = p.videos + copy, durationSec = maxOf(p.durationSec, copy.endTimeSec))
            }
            selectLayer(newId)
            return
        }
        proj.spriteCharacters.firstOrNull { it.id == id }?.let { sp ->
            val newId = "sprite_${UUID.randomUUID().toString().take(8)}"
            val copy = sp.copy(id = newId, name = "${sp.name} Copy", isLocked = false, startX = (sp.startX + 0.08f).coerceAtMost(0.9f), endX = (sp.endX + 0.08f).coerceAtMost(0.9f), zOrder = maxZ)
            updateProject { it.copy(spriteCharacters = it.spriteCharacters + copy) }
            selectLayer(newId)
            return
        }
        proj.characters.firstOrNull { it.id == id }?.let { ch ->
            val newId = "char_${UUID.randomUUID().toString().take(8)}"
            val copy = ch.copy(id = newId, name = "${ch.name} Copy", isLocked = false, startX = (ch.startX + 0.08f).coerceAtMost(0.9f), endX = (ch.endX + 0.08f).coerceAtMost(0.9f), zOrder = maxZ)
            updateProject { it.copy(characters = it.characters + copy) }
            selectLayer(newId)
            return
        }
        proj.shapes.firstOrNull { it.id == id }?.let { sh ->
            val newId = "shape_${UUID.randomUUID().toString().take(8)}"
            val copy = sh.copy(id = newId, name = "${sh.name} Copy", isLocked = false, startX = (sh.startX + 0.06f).coerceAtMost(0.9f), endX = (sh.endX + 0.06f).coerceAtMost(0.9f), zOrder = maxZ)
            updateProject { it.copy(shapes = it.shapes + copy) }
            selectLayer(newId)
            return
        }
        proj.props.firstOrNull { it.id == id }?.let { pr ->
            val newId = "prop_${UUID.randomUUID().toString().take(8)}"
            val copy = pr.copy(id = newId, name = "${pr.name} Copy", isLocked = false, startX = (pr.startX + 0.06f).coerceAtMost(0.9f), endX = (pr.endX + 0.06f).coerceAtMost(0.9f), zOrder = maxZ)
            updateProject { it.copy(props = it.props + copy) }
            selectLayer(newId)
            return
        }
        proj.textOverlays.firstOrNull { it.id == id }?.let { tx ->
            val newId = "txt_${UUID.randomUUID().toString().take(8)}"
            val copy = tx.copy(id = newId, isLocked = false, startTimeSec = tx.endTimeSec, endTimeSec = tx.endTimeSec + (tx.endTimeSec - tx.startTimeSec).coerceAtLeast(1f))
            updateProject { p ->
                p.copy(
                    textOverlays = p.textOverlays + copy,
                    durationSec = maxOf(p.durationSec, copy.endTimeSec)
                )
            }
            selectLayer(newId)
            return
        }
        proj.audioTracks.firstOrNull { it.id == id }?.let { au ->
            duplicateAudioTrack(au.id)
        }
    }

    fun bringSelectedToFront() {
        val id = _selectedLayerId.value ?: return
        val maxZ = currentMaxZ(_project.value) + 1
        setLayerZOrder(id, maxZ)
    }

    fun sendSelectedToBack() {
        val id = _selectedLayerId.value ?: return
        val minZ = currentMinZ(_project.value) - 1
        setLayerZOrder(id, minZ)
    }

    private fun setLayerZOrder(id: String, z: Int) {
        updateProject { p ->
            p.copy(
                videos = p.videos.map { if (it.id == id) it.copy(zOrder = z) else it },
                spriteCharacters = p.spriteCharacters.map { if (it.id == id) it.copy(zOrder = z) else it },
                characters = p.characters.map { if (it.id == id) it.copy(zOrder = z) else it },
                shapes = p.shapes.map { if (it.id == id) it.copy(zOrder = z) else it },
                props = p.props.map { if (it.id == id) it.copy(zOrder = z) else it }
            )
        }
    }

    fun deleteSelectedLayer() {
        val id = _selectedLayerId.value ?: return
        if (isLayerLocked(id)) {
            showToast("Layer is locked — unlock before deleting")
            return
        }
        updateProject { p ->
            val next = p.copy(
                videos = p.videos.filterNot { it.id == id },
                spriteCharacters = p.spriteCharacters.filterNot { it.id == id },
                characters = p.characters.filterNot { it.id == id },
                shapes = p.shapes.filterNot { it.id == id },
                props = p.props.filterNot { it.id == id },
                sceneKeyframes = p.sceneKeyframes.filterNot { it.id == id },
                textOverlays = p.textOverlays.filterNot { it.id == id },
                audioTracks = p.audioTracks.filterNot { it.id == id }
            )
            viewModelScope.launch { rebuildAudioEnvelope(next) }
            next
        }
        selectLayer(null)
    }

    private fun currentMaxZ(p: StudioProject): Int {
        return listOfNotNull(
            p.videos.maxOfOrNull { it.zOrder },
            p.spriteCharacters.maxOfOrNull { it.zOrder },
            p.characters.maxOfOrNull { it.zOrder },
            p.shapes.maxOfOrNull { it.zOrder },
            p.props.maxOfOrNull { it.zOrder }
        ).maxOrNull() ?: 0
    }

    private fun currentMinZ(p: StudioProject): Int {
        return listOfNotNull(
            p.videos.minOfOrNull { it.zOrder },
            p.spriteCharacters.minOfOrNull { it.zOrder },
            p.characters.minOfOrNull { it.zOrder },
            p.shapes.minOfOrNull { it.zOrder },
            p.props.minOfOrNull { it.zOrder }
        ).minOrNull() ?: 1
    }

    // ==================== PROPS, BACKGROUND TRACK CLIPS & GALLERY IMPORT ====================

    fun addBuiltInProp(item: BuiltInPropItem) {
        val proj = _project.value
        val maxZ = currentMaxZ(proj) + 1
        val newId = "prop_${UUID.randomUUID().toString().take(8)}"
        val layer = PropLayer(
            id = newId,
            name = item.name,
            sourceType = PropSourceType.BUILT_IN_VECTOR_EMOJI,
            glyphOrPath = item.glyph,
            startTimeSec = 0f,
            endTimeSec = proj.durationSec,
            startX = 0.5f,
            startY = 0.42f,
            endX = 0.5f,
            endY = 0.42f,
            zOrder = maxZ
        )
        updateProject { it.copy(props = it.props + layer) }
        selectLayer(newId)
        closeSheet()
        showToast("Added ${item.name} prop")
    }

    fun attachPropToCharacterBone(propId: String, charId: String?, bone: BoneAttachmentTarget) {
        if (isLayerLocked(propId)) {
            showToast("Prop layer is locked")
            return
        }
        updateProject { proj ->
            if (charId.isNullOrBlank() || bone == BoneAttachmentTarget.NONE) {
                proj.copy(props = proj.props.map {
                    if (it.id == propId) it.copy(parentLink = ParentLinkConfig()) else it
                })
            } else {
                val charZ = proj.spriteCharacters.firstOrNull { it.id == charId }?.zOrder
                    ?: proj.characters.firstOrNull { it.id == charId }?.zOrder
                    ?: 1
                proj.copy(props = proj.props.map { pr ->
                    if (pr.id != propId) pr
                    else pr.copy(
                        zOrder = maxOf(pr.zOrder, charZ + 1),
                        parentLink = pr.parentLink.copy(
                            parentLayerId = charId,
                            targetBone = bone,
                            offsetXNorm = 0f,
                            offsetYNorm = 0f
                        )
                    )
                })
            }
        }
        showToast(if (charId.isNullOrBlank() || bone == BoneAttachmentTarget.NONE) "Prop detached" else "Held in ${bone.label}")
    }

    fun updateSelectedProp(transform: (PropLayer) -> PropLayer) {
        val id = _selectedLayerId.value ?: return
        if (isLayerLocked(id)) {
            showToast("Layer is locked — unlock to edit")
            return
        }
        val rec = _isRecordingActivity.value
        val t = _playheadSec.value
        updateProject(recordUndo = !rec) { proj ->
            proj.copy(props = proj.props.map { pr ->
                if (pr.id != id) pr
                else {
                    val updated = transform(pr)
                    val keyPropChanged = updated.scale != pr.scale ||
                        updated.rotationDeg != pr.rotationDeg ||
                        updated.flippedHorizontal != pr.flippedHorizontal ||
                        updated.flippedVertical != pr.flippedVertical ||
                        updated.startX != pr.startX ||
                        updated.startY != pr.startY ||
                        updated.endX != pr.endX ||
                        updated.endY != pr.endY
                    if ((rec || (updated.activityKeyframes.isNotEmpty() && keyPropChanged)) && updated.activityKeyframes == pr.activityKeyframes) {
                        val eval = ChromaToonsSpriteRig.evaluateActivity(
                            updated.startTimeSec, updated.endTimeSec, updated.startX, updated.startY,
                            updated.endX, updated.endY, updated.scale, updated.flippedHorizontal,
                            CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, updated.smoothMotion,
                            updated.activityKeyframes, t, updated.rotationDeg, baseFlippedVertical = updated.flippedVertical
                        )
                        val curEasing = updated.activityKeyframes.firstOrNull { abs(it.timeSec - t) < 0.08f }?.easing ?: EasingCurve.LINEAR
                        val kf = ActivityKeyframe(
                            timeSec = t,
                            x = eval.x,
                            y = eval.y,
                            scale = if (updated.scale != pr.scale) updated.scale else eval.scale,
                            rotationDeg = if (updated.rotationDeg != pr.rotationDeg) updated.rotationDeg else eval.rotationDeg,
                            flippedHorizontal = if (updated.flippedHorizontal != pr.flippedHorizontal) updated.flippedHorizontal else eval.flipped,
                            flippedVertical = if (updated.flippedVertical != pr.flippedVertical) updated.flippedVertical else eval.flippedVertical,
                            easing = curEasing,
                            parentAttached = eval.parentAttached
                        )
                        val filtered = updated.activityKeyframes.filterNot { abs(it.timeSec - t) < 0.08f }
                        updated.copy(activityKeyframes = (filtered + kf).sortedBy { it.timeSec })
                    } else updated
                }
            })
        }
    }

    fun insertOrUpdateSceneCut(vectorScene: BuiltInVectorScene) {
        val t = _playheadSec.value
        updateProject { proj ->
            val existingNear = proj.sceneKeyframes.firstOrNull { abs(it.timestampSec - t) < 0.4f }
            val updated = if (existingNear != null && !existingNear.isLocked) {
                proj.sceneKeyframes.map {
                    if (it.id == existingNear.id) {
                        it.copy(
                            backgroundMode = BackgroundMode.VECTOR_SCENE,
                            vectorSceneId = vectorScene.id,
                            imagePath = null,
                            label = vectorScene.name
                        )
                    } else it
                }
            } else {
                // Trim previous overlapping scene clip end cleanly if appending at playhead
                val newClipStart = if (t <= 0.1f && proj.sceneKeyframes.isNotEmpty()) {
                    val last = proj.sceneKeyframes.maxByOrNull { it.timestampSec }!!
                    last.timestampSec + last.durationSec
                } else t
                val defaultDur = 8f
                val adjustedPrev = proj.sceneKeyframes.map { sc ->
                    if (newClipStart > sc.timestampSec && newClipStart < sc.timestampSec + sc.durationSec) {
                        sc.copy(durationSec = (newClipStart - sc.timestampSec).coerceAtLeast(0.5f))
                    } else sc
                }
                adjustedPrev + SceneKeyframe(
                    id = "scene_${UUID.randomUUID().toString().take(8)}",
                    timestampSec = newClipStart,
                    durationSec = defaultDur,
                    backgroundMode = BackgroundMode.VECTOR_SCENE,
                    vectorSceneId = vectorScene.id,
                    label = vectorScene.name
                )
            }.sortedBy { it.timestampSec }
            val maxEnd = updated.maxOfOrNull { it.timestampSec + it.durationSec } ?: proj.durationSec
            proj.copy(
                sceneKeyframes = updated,
                durationSec = maxOf(proj.durationSec, maxEnd)
            )
        }
        closeSheet()
        showToast("Background '${vectorScene.name}' added!")
    }

    fun removeSceneKeyframe(id: String) {
        if (isLayerLocked(id)) {
            showToast("Background clip is locked")
            return
        }
        updateProject { proj ->
            proj.copy(sceneKeyframes = proj.sceneKeyframes.filterNot { it.id == id })
        }
        if (_selectedLayerId.value == id) selectLayer(null)
    }

    fun importGalleryImage(uri: Uri, asBackground: Boolean) {
        viewModelScope.launch {
            projectRepo.copyLocalUriToFiles(getApplication(), uri, "gallery", "png")
                .onSuccess { localPath ->
                    if (asBackground) {
                        val t = _playheadSec.value
                        updateProject { proj ->
                            val lastEnd = proj.sceneKeyframes.maxOfOrNull { it.timestampSec + it.durationSec } ?: 0f
                            val startAt = if (t <= 0.1f && proj.sceneKeyframes.isNotEmpty()) lastEnd else t
                            val newClip = SceneKeyframe(
                                id = "scene_${UUID.randomUUID().toString().take(8)}",
                                timestampSec = startAt,
                                durationSec = 8f,
                                backgroundMode = BackgroundMode.IMAGE_FILE,
                                imagePath = localPath,
                                label = "Photo BG ${proj.sceneKeyframes.size + 1}"
                            )
                            val updated = (proj.sceneKeyframes.map { sc ->
                                if (startAt > sc.timestampSec && startAt < sc.timestampSec + sc.durationSec) {
                                    sc.copy(durationSec = (startAt - sc.timestampSec).coerceAtLeast(0.5f))
                                } else sc
                            } + newClip).sortedBy { it.timestampSec }
                            val maxEnd = updated.maxOfOrNull { it.timestampSec + it.durationSec } ?: proj.durationSec
                            proj.copy(sceneKeyframes = updated, durationSec = maxOf(proj.durationSec, maxEnd))
                        }
                        showToast("Added photo background clip to timeline")
                    } else {
                        addImagePropFromFile(localPath, "Gallery Image", PropSourceType.LOCAL_IMAGE_FILE)
                    }
                    closeSheet()
                }
                .onFailure {
                    showToast("Failed to import image: ${it.message}")
                }
        }
    }

    fun addImagePropFromFile(path: String, title: String, sourceType: PropSourceType) {
        val proj = _project.value
        val maxZ = currentMaxZ(proj) + 1
        val newId = "prop_${UUID.randomUUID().toString().take(8)}"
        val prop = PropLayer(
            id = newId,
            name = title,
            sourceType = sourceType,
            glyphOrPath = path,
            startTimeSec = 0f,
            endTimeSec = proj.durationSec,
            startX = 0.5f,
            startY = 0.45f,
            endX = 0.5f,
            endY = 0.45f,
            zOrder = maxZ
        )
        updateProject { it.copy(props = it.props + prop) }
        selectLayer(newId)
    }

    fun replacePropImage(id: String, uri: Uri) {
        if (isLayerLocked(id)) {
            showToast("Layer is locked — unlock first")
            return
        }
        viewModelScope.launch {
            projectRepo.copyLocalUriToFiles(getApplication(), uri, "prop_img", "png")
                .onSuccess { localPath ->
                    updateProject { p ->
                        p.copy(props = p.props.map { pr ->
                            if (pr.id == id) pr.copy(
                                sourceType = PropSourceType.LOCAL_IMAGE_FILE,
                                glyphOrPath = localPath,
                                name = "Photo Overlay"
                            ) else pr
                        })
                    }
                    showToast("Image replaced!")
                }
                .onFailure { showToast("Replace failed: ${it.message}") }
        }
    }

    fun replaceSceneWithImage(sceneId: String, uri: Uri) {
        if (isLayerLocked(sceneId)) {
            showToast("Background clip is locked — unlock first")
            return
        }
        viewModelScope.launch {
            projectRepo.copyLocalUriToFiles(getApplication(), uri, "scene_bg", "png")
                .onSuccess { localPath ->
                    updateProject { p ->
                        p.copy(sceneKeyframes = p.sceneKeyframes.map { sc ->
                            if (sc.id == sceneId) sc.copy(
                                backgroundMode = BackgroundMode.IMAGE_FILE,
                                imagePath = localPath,
                                label = "Photo BG"
                            ) else sc
                        })
                    }
                    showToast("Background replaced!")
                }
                .onFailure { showToast("Replace BG failed: ${it.message}") }
        }
    }

    // ==================== VIDEO CLIP IMPORT & EDITING ====================

    fun importVideoFile(uri: Uri) {
        viewModelScope.launch {
            projectRepo.copyLocalUriToFiles(getApplication(), uri, "video_clip", "mp4")
                .onSuccess { localPath ->
                    val dur = VideoFrameExtractor.probeDurationSec(localPath)
                    val proj = _project.value
                    val startAt = _playheadSec.value.coerceAtLeast(0f)
                    val endAt = startAt + dur
                    val maxZ = currentMaxZ(proj) + 1
                    val newId = "vid_${UUID.randomUUID().toString().take(8)}"
                    val video = VideoLayer(
                        id = newId,
                        name = "Video ${proj.videos.size + 1}",
                        filePath = localPath,
                        sourceDurationSec = dur,
                        startTimeSec = startAt,
                        endTimeSec = endAt,
                        trimStartSec = 0f,
                        trimEndSec = dur,
                        zOrder = maxZ
                    )
                    updateProject { p ->
                        p.copy(
                            videos = p.videos + video,
                            durationSec = maxOf(p.durationSec, endAt)
                        )
                    }
                    selectLayer(newId)
                    showToast("Video clip added (${String.format("%.1fs", dur)})!")
                }
                .onFailure {
                    showToast("Video import failed: ${it.message}")
                }
        }
    }

    fun updateSelectedVideo(transform: (VideoLayer) -> VideoLayer) {
        val id = _selectedLayerId.value ?: return
        if (isLayerLocked(id)) {
            showToast("Video clip is locked — unlock to edit")
            return
        }
        val rec = _isRecordingActivity.value
        val t = _playheadSec.value
        updateProject(recordUndo = !rec) { proj ->
            proj.copy(videos = proj.videos.map { vid ->
                if (vid.id != id) vid
                else {
                    val updated = transform(vid)
                    if (rec || updated.activityKeyframes.isNotEmpty()) {
                        val eval = ChromaToonsSpriteRig.evaluateActivity(
                            updated.startTimeSec, updated.endTimeSec, updated.startX, updated.startY,
                            updated.endX, updated.endY, updated.scale, updated.flippedHorizontal,
                            CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, updated.smoothMotion,
                            updated.activityKeyframes, t, updated.rotationDeg
                        )
                        val kf = ActivityKeyframe(
                            timeSec = t,
                            x = eval.x,
                            y = eval.y,
                            scale = if (updated.scale != vid.scale) updated.scale else eval.scale,
                            rotationDeg = if (updated.rotationDeg != vid.rotationDeg) updated.rotationDeg else eval.rotationDeg,
                            flippedHorizontal = if (updated.flippedHorizontal != vid.flippedHorizontal) updated.flippedHorizontal else eval.flipped
                        )
                        val filtered = updated.activityKeyframes.filterNot { abs(it.timeSec - t) < 0.08f }
                        updated.copy(activityKeyframes = (filtered + kf).sortedBy { it.timeSec })
                    } else updated
                }
            })
        }
    }

    // ==================== TEXT OVERLAYS & HINDI/ENGLISH AUTO-CAPTION ====================

    fun addTextOverlay(
        type: TextTrackType,
        text: String,
        startSec: Float = _playheadSec.value,
        durationSec: Float = 5f,
        isAutoCaption: Boolean = false
    ) {
        if (text.isBlank()) return
        val start = startSec.coerceAtLeast(0f)
        val end = start + durationSec.coerceAtLeast(0.8f)
        val item = TextOverlayItem(
            id = "txt_${UUID.randomUUID().toString().take(8)}",
            trackType = type,
            text = text.trim(),
            startTimeSec = start,
            endTimeSec = end,
            fontSizeSp = when (type) {
                TextTrackType.HEADLINE_BANNER -> 22f
                TextTrackType.CENTER_CAPTION -> 20f
                TextTrackType.DIALOGUE_SUBTITLE -> 18f
                TextTrackType.BOTTOM_WATERMARK -> 13f
            },
            isAutoCaption = isAutoCaption
        )
        updateProject { p ->
            p.copy(
                textOverlays = p.textOverlays + item,
                durationSec = maxOf(p.durationSec, end)
            )
        }
        selectLayer(item.id)
        showToast("Added ${type.label}")
    }

    fun updateTextOverlay(id: String, transform: (TextOverlayItem) -> TextOverlayItem) {
        if (isLayerLocked(id)) {
            showToast("Text layer is locked")
            return
        }
        updateProject { p ->
            p.copy(textOverlays = p.textOverlays.map { if (it.id == id) transform(it) else it })
        }
    }

    fun deleteTextOverlay(id: String) {
        if (isLayerLocked(id)) {
            showToast("Text layer is locked")
            return
        }
        updateProject { it.copy(textOverlays = it.textOverlays.filterNot { t -> t.id == id }) }
        if (_selectedLayerId.value == id) selectLayer(null)
    }

    fun generateAutoCaptions(languageTag: String) {
        val proj = _project.value
        val voiceTrack = proj.audioTracks.firstOrNull { !it.isBgm && it.isVisible }
        val script = proj.scriptText.trim()
        val env = _audioEnvelope.value

        if (script.isEmpty() && voiceTrack == null) {
            showToast("Record voice or write Hindi/English script first for Auto-Caption")
            return
        }

        val sourceText = if (script.isNotEmpty()) {
            script
        } else if (languageTag.startsWith("hi")) {
            "नमस्ते दोस्तों! आज हम एक शानदार कहानी देखेंगे। कृपया ध्यान से सुनें और आनंद लें।"
        } else {
            "Hello friends! Watch this animated story carefully and enjoy every moment."
        }

        val startOffset = voiceTrack?.startTimeSec ?: 0f
        val targetDur = voiceTrack?.durationSec ?: proj.durationSec
        val segments = AudioMixerAndTtsEngine.buildAutoCaptionSegments(
            text = sourceText,
            totalDurationSec = targetDur,
            envelope = env,
            fps = 30
        )
        if (segments.isEmpty()) return

        val generatedItems = segments.map { (s, e, phrase) ->
            val absS = startOffset + s
            val absE = startOffset + e
            TextOverlayItem(
                id = "cap_${UUID.randomUUID().toString().take(8)}",
                trackType = TextTrackType.DIALOGUE_SUBTITLE,
                text = phrase,
                startTimeSec = absS,
                endTimeSec = absE,
                textColorHex = 0xFFFFEB3B,
                bgColorHex = 0xCC11131A,
                fontSizeSp = 18f,
                isAutoCaption = true
            )
        }
        val maxEnd = generatedItems.maxOfOrNull { it.endTimeSec } ?: proj.durationSec
        updateProject { p ->
            val nonAuto = p.textOverlays.filterNot { it.isAutoCaption }
            p.copy(
                textOverlays = nonAuto + generatedItems,
                durationSec = maxOf(p.durationSec, maxEnd)
            )
        }
        showToast("Generated ${generatedItems.size} Auto-Captions (${if (languageTag.startsWith("hi")) "Hindi" else "English"})!")
    }

    fun addRecognizedSpeechCaptions(recognizedText: String, languageTag: String) {
        val clean = recognizedText.trim()
        if (clean.isEmpty()) return
        val start = _playheadSec.value
        val estDur = (clean.length * 0.11f).coerceAtLeast(2.2f)
        val segments = AudioMixerAndTtsEngine.buildAutoCaptionSegments(
            text = clean,
            totalDurationSec = estDur,
            envelope = FloatArray(0),
            fps = 30
        )
        val items = segments.map { (s, e, phrase) ->
            TextOverlayItem(
                id = "cap_${UUID.randomUUID().toString().take(8)}",
                trackType = TextTrackType.DIALOGUE_SUBTITLE,
                text = phrase,
                startTimeSec = start + s,
                endTimeSec = start + e,
                textColorHex = 0xFFFFFFFF,
                bgColorHex = 0xCC141622,
                fontSizeSp = 18f,
                isAutoCaption = true
            )
        }
        val maxEnd = items.maxOfOrNull { it.endTimeSec } ?: _project.value.durationSec
        updateProject { p ->
            val updatedScript = if (p.scriptText.isBlank()) clean else "${p.scriptText}\n$clean"
            p.copy(
                scriptText = updatedScript,
                textOverlays = p.textOverlays + items,
                durationSec = maxOf(p.durationSec, maxEnd)
            )
        }
        showToast("Added ${items.size} voice captions (${if (languageTag.startsWith("hi")) "Hindi" else "English"})")
    }

    // ==================== VOICE RECORDER + VOICE CHANGER ====================

    fun startMicRecording() {
        pausePlayback()
        audioEngine.startMicRecording { amp ->
            _audioAmplitude.value = amp
        }.onSuccess {
            showToast("Mic recording ON — speak to animate character lip-sync & eyes!")
        }.onFailure { err ->
            showToast("Mic error: ${err.message}")
        }
    }

    fun stopMicRecordingAndAttach() {
        viewModelScope.launch {
            val wavFile = audioEngine.stopMicRecording()
            _audioAmplitude.value = 0f
            if (wavFile == null) {
                showToast("Recording too short — speak at least 1 second")
                return@launch
            }
            val (dur, env) = audioEngine.analyzeAudioFile(wavFile.absolutePath)
            trackEnvelopeCache[wavFile.absolutePath] = env
            val peaks = AudioMixerAndTtsEngine.computeWaveformPeaks(env)
            val startAt = _playheadSec.value.coerceAtLeast(0f)
            val track = AudioTrackItem(
                id = "mic_${UUID.randomUUID().toString().take(8)}",
                title = "Mic Voice (${String.format("%.1fs", dur)})",
                sourceType = AudioSourceType.VOICE_RECORDING,
                filePath = wavFile.absolutePath,
                rawFilePath = wavFile.absolutePath,
                voicePreset = VoiceChangerPreset.NORMAL,
                startTimeSec = startAt,
                durationSec = dur.coerceAtLeast(0.8f),
                volume = 1.0f,
                isBgm = false,
                waveformPeaks = peaks
            )
            replaceAudioTrackByRole(track)
            selectLayer(track.id)
            showToast("Voice recorded & synced (${String.format("%.1fs", dur)})!")
        }
    }

    fun applyVoiceChangerPreset(trackId: String, preset: VoiceChangerPreset) {
        val proj = _project.value
        val track = proj.audioTracks.firstOrNull { it.id == trackId } ?: return
        if (track.isLocked) {
            showToast("Audio track is locked — unlock first")
            return
        }
        val rawSource = track.rawFilePath ?: track.filePath
        viewModelScope.launch {
            _isChangingVoice.value = true
            audioEngine.applyVoiceChangerToFile(rawSource, preset)
                .onSuccess { processedFile ->
                    val (dur, env) = audioEngine.analyzeAudioFile(processedFile.absolutePath)
                    trackEnvelopeCache[processedFile.absolutePath] = env
                    val peaks = AudioMixerAndTtsEngine.computeWaveformPeaks(env)
                    updateProject { p ->
                        val updated = p.copy(
                            audioTracks = p.audioTracks.map { item ->
                                if (item.id != trackId) item
                                else item.copy(
                                    filePath = processedFile.absolutePath,
                                    rawFilePath = rawSource,
                                    voicePreset = preset,
                                    durationSec = dur.coerceAtLeast(item.durationSec),
                                    waveformPeaks = peaks
                                )
                            }
                        )
                        viewModelScope.launch { rebuildAudioEnvelope(updated) }
                        updated
                    }
                    showToast("Applied '${preset.label}' voice effect!")
                }
                .onFailure { err ->
                    showToast("Voice effect failed: ${err.message}")
                }
            _isChangingVoice.value = false
        }
    }

    // ==================== VOICE TO CHARACTER AI ANIMATION ====================

    fun clearVoiceAnimStatus() {
        _voiceAnimStatus.value = null
    }

    fun startVoiceToCharacterRecording(characterId: String, languageTag: String) {
        if (isLayerLocked(characterId)) {
            showToast("Character is locked — unlock first")
            return
        }
        _voiceAnimTargetCharId.value = characterId
        _voiceAnimStatus.value = if (languageTag.startsWith("hi", true)) {
            "Recording Hindi voice... बोलिए!"
        } else {
            "Recording English voice... Speak clearly!"
        }
        pausePlayback()
        audioEngine.startMicRecording { amp ->
            _audioAmplitude.value = amp
        }.onFailure { err ->
            _voiceAnimTargetCharId.value = null
            _voiceAnimStatus.value = "Mic error: ${err.message}"
            showToast("Mic error: ${err.message}")
        }
    }

    fun stopVoiceToCharacterRecordingAndAnimate(
        characterId: String,
        languageTag: String,
        useAiEnhancement: Boolean
    ) {
        viewModelScope.launch {
            val wavFile = audioEngine.stopMicRecording()
            _audioAmplitude.value = 0f
            _voiceAnimTargetCharId.value = null
            if (wavFile == null) {
                _voiceAnimStatus.value = "Recording too short — speak at least 1 second"
                showToast("Recording too short — speak at least 1 second")
                return@launch
            }
            val (dur, env) = audioEngine.analyzeAudioFile(wavFile.absolutePath)
            trackEnvelopeCache[wavFile.absolutePath] = env
            val peaks = AudioMixerAndTtsEngine.computeWaveformPeaks(env)
            val startAt = _playheadSec.value.coerceAtLeast(0f)
            val track = AudioTrackItem(
                id = "mic_${UUID.randomUUID().toString().take(8)}",
                title = "${if (languageTag.startsWith("hi", true)) "Hindi" else "English"} Voice (${String.format("%.1fs", dur)})",
                sourceType = AudioSourceType.VOICE_RECORDING,
                filePath = wavFile.absolutePath,
                rawFilePath = wavFile.absolutePath,
                voicePreset = VoiceChangerPreset.NORMAL,
                startTimeSec = startAt,
                durationSec = dur.coerceAtLeast(0.8f),
                volume = 1.0f,
                isBgm = false,
                syncedCharacterId = characterId,
                waveformPeaks = peaks
            )
            replaceAudioTrackByRole(track)
            val attachedTrack = _project.value.audioTracks.firstOrNull { it.filePath == wavFile.absolutePath } ?: track
            generateVoiceAnimationInternal(
                characterId = characterId,
                track = attachedTrack,
                languageTag = languageTag,
                useAiEnhancement = useAiEnhancement,
                resetSeed = true
            )
        }
    }

    fun generateVoiceAnimationFromTrack(
        characterId: String,
        audioTrackId: String?,
        languageTag: String,
        useAiEnhancement: Boolean
    ) {
        if (isLayerLocked(characterId)) {
            showToast("Character is locked — unlock first")
            return
        }
        val proj = _project.value
        val linkedId = proj.spriteCharacters.firstOrNull { it.id == characterId }?.linkedVoiceTrackId
            ?: proj.characters.firstOrNull { it.id == characterId }?.linkedVoiceTrackId
        val track = audioTrackId?.let { id -> proj.audioTracks.firstOrNull { it.id == id } }
            ?: linkedId?.let { id -> proj.audioTracks.firstOrNull { it.id == id } }
            ?: proj.audioTracks.firstOrNull { it.syncedCharacterId == characterId }
            ?: proj.audioTracks.firstOrNull { !it.isBgm }
        if (track == null) {
            _voiceAnimStatus.value = "Record or add a voice track first"
            showToast("Record or add a voice track first")
            return
        }
        viewModelScope.launch {
            generateVoiceAnimationInternal(
                characterId = characterId,
                track = track,
                languageTag = languageTag,
                useAiEnhancement = useAiEnhancement,
                resetSeed = true
            )
        }
    }

    fun regenerateVoiceAnimation(
        characterId: String,
        languageTag: String,
        useAiEnhancement: Boolean
    ) {
        if (isLayerLocked(characterId)) {
            showToast("Character is locked — unlock first")
            return
        }
        voiceAnimSeedCounter++
        val proj = _project.value
        val linkedId = proj.spriteCharacters.firstOrNull { it.id == characterId }?.linkedVoiceTrackId
            ?: proj.characters.firstOrNull { it.id == characterId }?.linkedVoiceTrackId
        val track = linkedId?.let { id -> proj.audioTracks.firstOrNull { it.id == id } }
            ?: proj.audioTracks.firstOrNull { it.syncedCharacterId == characterId }
            ?: proj.audioTracks.firstOrNull { !it.isBgm }
        if (track == null) {
            _voiceAnimStatus.value = "No linked voice track found to regenerate"
            showToast("Record voice first to regenerate")
            return
        }
        viewModelScope.launch {
            generateVoiceAnimationInternal(
                characterId = characterId,
                track = track,
                languageTag = languageTag,
                useAiEnhancement = useAiEnhancement,
                resetSeed = false
            )
        }
    }

    private suspend fun generateVoiceAnimationInternal(
        characterId: String,
        track: AudioTrackItem,
        languageTag: String,
        useAiEnhancement: Boolean,
        resetSeed: Boolean
    ) {
        if (resetSeed) voiceAnimSeedCounter = 0
        val proj = _project.value
        val sp = proj.spriteCharacters.firstOrNull { it.id == characterId }
        val ch = proj.characters.firstOrNull { it.id == characterId }
        if (sp == null && ch == null) return

        val baseX = sp?.startX ?: ch?.startX ?: 0.5f
        val baseY = sp?.startY ?: ch?.startY ?: 0.62f
        val baseScale = sp?.scale ?: ch?.scale ?: 1.0f
        val baseRot = sp?.rotationDeg ?: ch?.rotationDeg ?: 0f
        val baseFlipped = sp?.flippedHorizontal ?: ch?.flippedHorizontal ?: false

        _isGeneratingVoiceAnim.value = true
        _voiceAnimStatus.value = "Analyzing voice frequencies for lip-sync, blinks & gestures..."

        val result = VoiceToAnimationEngine.generateAnimationForAudio(
            audioFilePath = track.filePath,
            trackStartTimeSec = track.startTimeSec,
            baseX = baseX,
            baseY = baseY,
            baseScale = baseScale,
            baseRotationDeg = baseRot,
            baseFlipped = baseFlipped,
            languageTag = languageTag,
            expressiveMotion = useAiEnhancement,
            variationSeed = voiceAnimSeedCounter
        )

        val trackEndSec = track.startTimeSec + track.durationSec
        updateProject(recordUndo = true) { p ->
            p.copy(
                spriteCharacters = p.spriteCharacters.map { item ->
                    if (item.id != characterId) item
                    else item.copy(
                        startTimeSec = minOf(item.startTimeSec, track.startTimeSec),
                        endTimeSec = maxOf(item.endTimeSec, trackEndSec),
                        pose = CharacterPose.TALK,
                        isSpeaking = true,
                        emotion = result.detectedEmotion,
                        autoBlinkEnabled = true,
                        linkedVoiceTrackId = track.id,
                        voiceLanguageTag = languageTag,
                        activityKeyframes = result.keyframes
                    )
                },
                characters = p.characters.map { item ->
                    if (item.id != characterId) item
                    else item.copy(
                        startTimeSec = minOf(item.startTimeSec, track.startTimeSec),
                        endTimeSec = maxOf(item.endTimeSec, trackEndSec),
                        pose = CharacterPose.TALK,
                        isSpeaking = true,
                        emotion = result.detectedEmotion,
                        autoBlinkEnabled = true,
                        linkedVoiceTrackId = track.id,
                        voiceLanguageTag = languageTag,
                        activityKeyframes = result.keyframes
                    )
                },
                audioTracks = p.audioTracks.map { aud ->
                    if (aud.id == track.id) aud.copy(syncedCharacterId = characterId, isBgm = false) else aud
                },
                durationSec = maxOf(p.durationSec, trackEndSec)
            )
        }
        _playheadSec.value = track.startTimeSec
        _isGeneratingVoiceAnim.value = false
        _voiceAnimStatus.value = result.statusMessage
        showToast(result.statusMessage)
    }

    // ==================== OFFLINE DUAL AUDIO & TTS ====================

    fun updateScriptText(script: String) {
        updateProject(recordUndo = false) { it.copy(scriptText = script) }
    }

    fun speakOfflineLivePreview() {
        val script = _project.value.scriptText
        if (script.isBlank()) {
            showToast("Enter a Hindi or English script first")
            return
        }
        val settings = studioSettings.value
        audioEngine.speakLivePreview(
            script = script,
            speechRate = settings.offlineTtsSpeechRate,
            pitch = settings.offlineTtsPitch,
            preferHindi = settings.ttsLanguageTag.startsWith("hi", ignoreCase = true)
        )
    }

    fun synthesizeScriptToTimeline() {
        val script = _project.value.scriptText.trim()
        if (script.isEmpty()) {
            showToast("Please enter a script first")
            return
        }
        val settings = studioSettings.value
        val preferHindi = settings.ttsLanguageTag.startsWith("hi", ignoreCase = true)
        viewModelScope.launch {
            _isSynthesizingTts.value = true
            val result = audioEngine.synthesizeOfflineHindiWav(
                script = script,
                speechRate = settings.offlineTtsSpeechRate,
                pitch = settings.offlineTtsPitch,
                preferHindi = preferHindi
            )

            result.onSuccess { audioFile ->
                val (dur, env) = audioEngine.analyzeAudioFile(audioFile.absolutePath)
                trackEnvelopeCache[audioFile.absolutePath] = env
                val track = AudioTrackItem(
                    id = "voice_${UUID.randomUUID().toString().take(8)}",
                    title = "${if (preferHindi) "Hindi" else "English"} TTS (${String.format("%.1fs", dur)})",
                    sourceType = AudioSourceType.TTS_OFFLINE,
                    filePath = audioFile.absolutePath,
                    rawFilePath = audioFile.absolutePath,
                    voicePreset = VoiceChangerPreset.NORMAL,
                    startTimeSec = 0f,
                    durationSec = dur.coerceAtLeast(1f),
                    volume = 1.0f,
                    isBgm = false,
                    waveformPeaks = AudioMixerAndTtsEngine.computeWaveformPeaks(env)
                )
                replaceAudioTrackByRole(track)
                showToast("Offline speech added to timeline")
            }.onFailure { err ->
                showToast("TTS failed: ${err.message}")
            }
            _isSynthesizingTts.value = false
        }
    }

    fun importLocalAudio(uri: Uri, asBgm: Boolean) {
        viewModelScope.launch {
            projectRepo.copyLocalUriToFiles(getApplication(), uri, if (asBgm) "bgm" else "voice", "mp3")
                .onSuccess { path ->
                    val (dur, env) = audioEngine.analyzeAudioFile(path)
                    trackEnvelopeCache[path] = env
                    val track = AudioTrackItem(
                        id = "aud_${UUID.randomUUID().toString().take(8)}",
                        title = if (asBgm) "Uploaded BGM" else "Uploaded Voiceover",
                        sourceType = if (asBgm) AudioSourceType.LOCAL_BGM else AudioSourceType.VOICEOVER_FILE,
                        filePath = path,
                        rawFilePath = path,
                        voicePreset = VoiceChangerPreset.NORMAL,
                        startTimeSec = 0f,
                        durationSec = dur.coerceAtLeast(1f),
                        volume = if (asBgm) 0.35f else 1.0f,
                        isBgm = asBgm,
                        autoDuckingEnabled = studioSettings.value.autoDuckingDefault,
                        waveformPeaks = AudioMixerAndTtsEngine.computeWaveformPeaks(env)
                    )
                    replaceAudioTrackByRole(track)
                    showToast("${track.title} (${String.format("%.1fs", dur)}) loaded!")
                }
                .onFailure {
                    showToast("Audio import failed: ${it.message}")
                }
        }
    }

    private fun replaceAudioTrackByRole(newTrack: AudioTrackItem) {
        updateProject { proj ->
            val lastSameEnd = proj.audioTracks
                .filter { it.isBgm == newTrack.isBgm }
                .maxOfOrNull { it.startTimeSec + it.durationSec }
            val adjusted = if (lastSameEnd != null && proj.audioTracks.any {
                    it.isBgm == newTrack.isBgm && newTrack.startTimeSec < it.startTimeSec + it.durationSec &&
                        newTrack.startTimeSec + newTrack.durationSec > it.startTimeSec
                }
            ) {
                newTrack.copy(startTimeSec = lastSameEnd)
            } else {
                newTrack
            }
            val endAt = adjusted.startTimeSec + adjusted.durationSec
            val next = proj.copy(
                audioTracks = (proj.audioTracks + adjusted).sortedBy { it.startTimeSec },
                durationSec = maxOf(proj.durationSec, endAt)
            )
            viewModelScope.launch { rebuildAudioEnvelope(next) }
            next
        }
    }

    fun setTrackVolume(isBgm: Boolean, volume: Float) {
        val v = volume.coerceIn(0f, 1.2f)
        updateProject(recordUndo = false) { proj ->
            val next = proj.copy(audioTracks = proj.audioTracks.map {
                if (it.isBgm == isBgm) it.copy(volume = v) else it
            })
            viewModelScope.launch { rebuildAudioEnvelope(next) }
            next
        }
        val voiceVol = _project.value.audioTracks.firstOrNull { !it.isBgm && !it.isMuted }?.volume ?: 0f
        val bgmVol = _project.value.audioTracks.firstOrNull { it.isBgm && !it.isMuted }?.volume ?: 0f
        audioEngine.updatePlaybackVolumes(voiceVol, bgmVol)
    }

    fun updateAudioTrack(id: String, transform: (AudioTrackItem) -> AudioTrackItem) {
        if (isLayerLocked(id)) {
            showToast("Audio track is locked — unlock first")
            return
        }
        updateProject { proj ->
            var maxEnd = proj.durationSec
            val updated = proj.copy(audioTracks = proj.audioTracks.map {
                if (it.id == id) {
                    val item = transform(it)
                    maxEnd = maxOf(maxEnd, item.startTimeSec + item.durationSec)
                    item
                } else it
            })
            val finalProj = updated.copy(durationSec = maxEnd)
            viewModelScope.launch { rebuildAudioEnvelope(finalProj) }
            finalProj
        }
        val voiceVol = _project.value.audioTracks.firstOrNull { !it.isBgm && !it.isMuted }?.volume ?: 0f
        val bgmVol = _project.value.audioTracks.firstOrNull { it.isBgm && !it.isMuted }?.volume ?: 0f
        audioEngine.updatePlaybackVolumes(voiceVol, bgmVol)
    }

    fun toggleAudioMute(id: String) {
        updateAudioTrack(id) { it.copy(isMuted = !it.isMuted) }
    }

    fun duplicateAudioTrack(id: String) {
        val src = _project.value.audioTracks.firstOrNull { it.id == id } ?: return
        val newId = "aud_${UUID.randomUUID().toString().take(8)}"
        val copy = src.copy(
            id = newId,
            title = "${src.title} Copy",
            isLocked = false,
            startTimeSec = src.startTimeSec + src.durationSec
        )
        updateProject { proj ->
            val next = proj.copy(
                audioTracks = proj.audioTracks + copy,
                durationSec = maxOf(proj.durationSec, copy.startTimeSec + copy.durationSec)
            )
            viewModelScope.launch { rebuildAudioEnvelope(next) }
            next
        }
        selectLayer(newId)
    }

    fun syncAudioWithCharacter(audioId: String, characterId: String) {
        val proj = _project.value
        val track = proj.audioTracks.firstOrNull { it.id == audioId } ?: return
        val endSec = track.startTimeSec + track.durationSec
        updateProject { p ->
            val updated = p.copy(
                audioTracks = p.audioTracks.map {
                    if (it.id == audioId) it.copy(syncedCharacterId = characterId, isBgm = false) else it
                },
                spriteCharacters = p.spriteCharacters.map {
                    if (it.id == characterId) it.copy(
                        startTimeSec = minOf(it.startTimeSec, track.startTimeSec),
                        endTimeSec = maxOf(it.endTimeSec, endSec),
                        isSpeaking = true,
                        pose = CharacterPose.TALK
                    ) else it
                },
                characters = p.characters.map {
                    if (it.id == characterId) it.copy(
                        startTimeSec = minOf(it.startTimeSec, track.startTimeSec),
                        endTimeSec = maxOf(it.endTimeSec, endSec),
                        isSpeaking = true,
                        pose = CharacterPose.TALK
                    ) else it
                },
                durationSec = maxOf(p.durationSec, endSec)
            )
            viewModelScope.launch { rebuildAudioEnvelope(updated) }
            updated
        }
        showToast("Lip-sync linked with character!")
    }

    fun removeAudioTrack(id: String) {
        if (isLayerLocked(id)) {
            showToast("Audio track is locked — unlock to delete")
            return
        }
        updateProject { proj ->
            val next = proj.copy(audioTracks = proj.audioTracks.filterNot { it.id == id })
            viewModelScope.launch { rebuildAudioEnvelope(next) }
            next
        }
        if (_selectedLayerId.value == id) selectLayer(null)
    }

    // ==================== OFFLINE STUDIO SETTINGS ====================

    fun setOfflineTtsParams(rate: Float, pitch: Float) {
        viewModelScope.launch { studioPrefs.setOfflineTtsParams(rate, pitch) }
    }

    fun setTtsLanguageTag(languageTag: String) {
        val cur = studioSettings.value
        viewModelScope.launch {
            studioPrefs.setOfflineTtsParams(cur.offlineTtsSpeechRate, cur.offlineTtsPitch, languageTag)
        }
    }

    fun setAutoDuckingDefault(enabled: Boolean) {
        viewModelScope.launch { studioPrefs.setAutoDuckingDefault(enabled) }
    }

    fun setMagnetSnapDefault(enabled: Boolean) {
        snapModeOverridden = false
        viewModelScope.launch { studioPrefs.setMagnetSnapDefault(enabled) }
    }

    fun updateAudioFadeAndDucking(trackId: String, fadeInSec: Float, fadeOutSec: Float, autoDucking: Boolean) {
        updateAudioTrack(trackId) {
            it.copy(fadeInSec = fadeInSec, fadeOutSec = fadeOutSec, autoDuckingEnabled = autoDucking)
        }
    }

    // ==================== MULTI-FORMAT VIDEO EXPORT ====================

    fun exportProject(
        format: ExportFormat,
        exportAspect: AspectRatioMode = _project.value.aspectRatio,
        exportResolution: ExportResolutionPreset = ExportResolutionPreset.FHD_1080P,
        exportFps: Int = _project.value.fps
    ) {
        if (_isExporting.value) return
        pausePlayback()
        viewModelScope.launch {
            _isExporting.value = true
            _exportProgress.value = 0f
            _exportStatus.value = "Preparing ${format.title} (${exportResolution.label} @ ${exportFps}fps)..."
            _lastExportResult.value = null

            videoExporter.exportProject(
                project = _project.value,
                format = format,
                playheadSec = _playheadSec.value,
                audioEnvelope = _audioEnvelope.value,
                exportAspect = exportAspect,
                exportResolution = exportResolution,
                exportFps = exportFps,
                onProgress = { p, status ->
                    _exportProgress.value = p
                    _exportStatus.value = status
                }
            ).onSuccess { res ->
                _lastExportResult.value = res
                _exportStatus.value = "Saved to ${res.publicLocationLabel}/${res.fileName}"
                showToast("Exported ${res.fileName}!")
            }.onFailure { err ->
                _exportStatus.value = "Export failed: ${err.message}"
                showToast("Export error: ${err.message}")
            }
            _isExporting.value = false
        }
    }

    // ==================== OFFLINE PROJECT PERSISTENCE ====================

    fun createConfiguredProject(
        title: String,
        category: ProjectCategory,
        aspectRatio: AspectRatioMode,
        fps: Int,
        bgPreset: StageBgPreset
    ) {
        pausePlayback()
        undoStack.clear()
        redoStack.clear()
        _canUndo.value = false
        _canRedo.value = false
        _audioEnvelope.value = FloatArray(0)

        val bgMode = when {
            category == ProjectCategory.GREEN_SCREEN || bgPreset == StageBgPreset.CHROMA_GREEN -> BackgroundMode.CHROMA_GREEN
            bgPreset == StageBgPreset.VECTOR_SCENE -> BackgroundMode.VECTOR_SCENE
            else -> BackgroundMode.SOLID_PRESET
        }

        val fresh = StudioProject(
            id = "proj_${UUID.randomUUID().toString().take(8)}",
            title = title.trim().ifBlank { "New Project ${savedProjects.value.size + 1}" },
            category = category,
            aspectRatio = aspectRatio,
            fps = fps,
            bgPreset = bgPreset,
            chromaKeyEnabled = bgMode == BackgroundMode.CHROMA_GREEN,
            durationSec = 15f,
            sceneKeyframes = emptyList()
        )
        _project.value = fresh
        _playheadSec.value = 0f
        selectLayer(null)
        viewModelScope.launch { projectRepo.saveProject(fresh) }
        closeSheet()
        _showHomeScreen.value = false
        showToast("Created '${fresh.title}'")
    }

    fun duplicateProject(proj: StudioProject) {
        val copy = proj.copy(
            id = "proj_${UUID.randomUUID().toString().take(8)}",
            title = "${proj.title} Copy",
            updatedAtMs = System.currentTimeMillis()
        )
        viewModelScope.launch {
            projectRepo.saveProject(copy)
            showToast("Duplicated '${proj.title}'")
        }
    }

    fun createNewProject() {
        openNewProjectDialog(ProjectCategory.CARTOON_STORY)
    }

    fun loadProject(proj: StudioProject) {
        pausePlayback()
        undoStack.clear()
        redoStack.clear()
        _canUndo.value = false
        _canRedo.value = false
        _project.value = proj
        _playheadSec.value = 0f
        selectLayer(null)
        viewModelScope.launch { rebuildAudioEnvelope(proj) }
        closeSheet()
        _showHomeScreen.value = false
        showToast("Loaded '${proj.title}'")
    }

    fun deleteProject(id: String) {
        viewModelScope.launch {
            projectRepo.deleteProject(id)
            if (_project.value.id == id) {
                val next = savedProjects.value.firstOrNull { it.id != id } ?: createStarterProject()
                pausePlayback()
                undoStack.clear()
                redoStack.clear()
                _canUndo.value = false
                _canRedo.value = false
                _project.value = next
                _playheadSec.value = 0f
                selectLayer(null)
            }
            showToast("Deleted project")
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.release()
    }

    private fun createStarterProject(): StudioProject {
        return StudioProject(
            id = "proj_starter_01",
            title = "New Project 1",
            category = ProjectCategory.REELS_SHORTS,
            aspectRatio = AspectRatioMode.VERTICAL_9_16,
            fps = 30,
            bgPreset = StageBgPreset.DARK_VOID,
            durationSec = 15f,
            spriteCharacters = emptyList(),
            characters = emptyList(),
            shapes = emptyList(),
            props = emptyList(),
            videos = emptyList(),
            sceneKeyframes = emptyList(),
            textOverlays = emptyList(),
            audioTracks = emptyList(),
            scriptText = ""
        )
    }
}
