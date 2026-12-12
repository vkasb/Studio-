package com.example.viewmodel

import android.app.Application
import android.media.MediaPlayer
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ApiKeyPreferences
import com.example.data.local.BuiltInCatalog
import com.example.data.local.CachedAssetEntity
import com.example.data.local.ProjectRepository
import com.example.data.local.StudioApiSettings
import com.example.data.local.StudioDatabase
import com.example.data.network.GeminiAndCustomTtsClient
import com.example.data.network.MediaDownloadRepository
import com.example.engine.AudioMixerAndTtsEngine
import com.example.engine.ChromaToonsSpriteRig
import com.example.engine.ExportResult
import com.example.engine.VideoExporter
import com.example.model.ActivityKeyframe
import com.example.model.AspectRatioMode
import com.example.model.AudioSourceType
import com.example.model.AudioTrackItem
import com.example.model.BackgroundMode
import com.example.model.BuiltInPropItem
import com.example.model.BuiltInVectorScene
import com.example.model.CharacterEmotion
import com.example.model.CharacterLayer
import com.example.model.CharacterPose
import com.example.model.CharacterTemplate
import com.example.model.ChromaHandPose
import com.example.model.CustomApiConnection
import com.example.model.ExportFormat
import com.example.model.OnlineMediaResult
import com.example.model.PropLayer
import com.example.model.PropSourceType
import com.example.model.SceneKeyframe
import com.example.model.ShapeLayer
import com.example.model.SpriteCharacterLayer
import com.example.model.StageBgPreset
import com.example.model.StudioProject
import com.example.model.TextOverlayItem
import com.example.model.TextTrackType
import com.example.model.TtsEngineMode
import com.example.model.VectorShapeKind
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
    ADD_LAYER,      // Alight Motion '+' floating drawer (Chroma PNG, Characters, Shape, Media, Audio, Objects, Text)
    CHARACTERS,
    SCENES_PROPS,
    ONLINE_MEDIA,
    AUDIO_TTS,
    API_HUB,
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

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val db = StudioDatabase.getInstance(application)
    private val projectRepo = ProjectRepository(db.projectDao(), db.cachedAssetDao())
    private val mediaRepo = MediaDownloadRepository(application, projectRepo)
    private val apiPrefs = ApiKeyPreferences(application)
    private val geminiTtsClient = GeminiAndCustomTtsClient(application)
    val audioEngine = AudioMixerAndTtsEngine(application)
    private val videoExporter = VideoExporter(application)

    val apiSettings: StateFlow<StudioApiSettings> = apiPrefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, StudioApiSettings())

    val savedProjects: StateFlow<List<StudioProject>> = projectRepo.projectsFlow
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val cachedAssets: StateFlow<List<CachedAssetEntity>> = projectRepo.cachedAssetsFlow
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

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

    // Unified Selected Layer ID across SpriteChar, Character, Shape, Prop
    private val _selectedLayerId = MutableStateFlow<String?>("sprite_queen_1")
    val selectedLayerId: StateFlow<String?> = _selectedLayerId.asStateFlow()

    private val _selectedLayerTool = MutableStateFlow(SelectedLayerTool.NONE)
    val selectedLayerTool: StateFlow<SelectedLayerTool> = _selectedLayerTool.asStateFlow()

    private val _keyframeEditTarget = MutableStateFlow(KeyframeEditTarget.START_POS)
    val keyframeEditTarget: StateFlow<KeyframeEditTarget> = _keyframeEditTarget.asStateFlow()

    private val _activeSheet = MutableStateFlow(StudioSheetTab.NONE)
    val activeSheet: StateFlow<StudioSheetTab> = _activeSheet.asStateFlow()

    private val _audioAmplitude = MutableStateFlow(0f)
    val audioAmplitude: StateFlow<Float> = _audioAmplitude.asStateFlow()

    private val _audioEnvelope = MutableStateFlow(FloatArray(0))

    // Online Search state
    private val _onlineImages = MutableStateFlow<List<OnlineMediaResult>>(emptyList())
    val onlineImages: StateFlow<List<OnlineMediaResult>> = _onlineImages.asStateFlow()

    private val _onlineAudio = MutableStateFlow<List<OnlineMediaResult>>(emptyList())
    val onlineAudio: StateFlow<List<OnlineMediaResult>> = _onlineAudio.asStateFlow()

    private val _isSearchingOnline = MutableStateFlow(false)
    val isSearchingOnline: StateFlow<Boolean> = _isSearchingOnline.asStateFlow()

    private val _downloadingAssetId = MutableStateFlow<String?>(null)
    val downloadingAssetId: StateFlow<String?> = _downloadingAssetId.asStateFlow()

    private val _previewingAudioUrl = MutableStateFlow<String?>(null)
    val previewingAudioUrl: StateFlow<String?> = _previewingAudioUrl.asStateFlow()

    private var onlinePreviewPlayer: MediaPlayer? = null

    private val _isSynthesizingTts = MutableStateFlow(false)
    val isSynthesizingTts: StateFlow<Boolean> = _isSynthesizingTts.asStateFlow()

    private val _apiTestStatus = MutableStateFlow<String?>(null)
    val apiTestStatus: StateFlow<String?> = _apiTestStatus.asStateFlow()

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

    init {
        viewModelScope.launch {
            projectRepo.saveProject(_project.value)
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    private fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun openSheet(tab: StudioSheetTab) {
        _activeSheet.value = tab
    }

    fun closeSheet() {
        _activeSheet.value = StudioSheetTab.NONE
    }

    fun selectLayer(id: String?) {
        _selectedLayerId.value = id
        if (id == null) _selectedLayerTool.value = SelectedLayerTool.NONE
    }

    fun setSelectedLayerTool(tool: SelectedLayerTool) {
        _selectedLayerTool.value = if (_selectedLayerTool.value == tool) SelectedLayerTool.NONE else tool
    }

    fun setKeyframeEditTarget(target: KeyframeEditTarget) {
        _keyframeEditTarget.value = target
    }

    // ==================== UNDO / REDO ====================

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack.addLast(_project.value)
        val prev = undoStack.removeLast()
        _project.value = prev
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
        viewModelScope.launch { projectRepo.saveProject(prev) }
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack.addLast(_project.value)
        val next = redoStack.removeLast()
        _project.value = next
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
        viewModelScope.launch { projectRepo.saveProject(next) }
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
        val voiceTrack = proj.audioTracks.firstOrNull { !it.isBgm }
        val bgmTrack = proj.audioTracks.firstOrNull { it.isBgm }
        audioEngine.startTimelineAudioPlayback(
            voicePath = voiceTrack?.filePath,
            voiceVolume = voiceTrack?.volume ?: 1f,
            bgmPath = bgmTrack?.filePath,
            bgmVolume = bgmTrack?.volume ?: 0.35f,
            seekSec = _playheadSec.value
        )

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
        _audioAmplitude.value = 0f
    }

    fun stopPlayback() {
        pausePlayback()
        _playheadSec.value = 0f
    }

    fun jumpToStart() = seekTo(0f)
    fun jumpToEnd() = seekTo(_project.value.durationSec)

    fun seekTo(sec: Float) {
        val clamped = sec.coerceIn(0f, _project.value.durationSec)
        _playheadSec.value = clamped
        updateLiveAmplitude(clamped)
        if (_isPlaying.value) {
            val wasRec = _isRecordingActivity.value
            pausePlayback()
            startPlayback(wasRec)
        }
    }

    private fun updateLiveAmplitude(timeSec: Float) {
        val env = _audioEnvelope.value
        if (env.isEmpty()) {
            _audioAmplitude.value = 0f
            return
        }
        val frameIdx = (timeSec * 30f).toInt()
        _audioAmplitude.value = if (frameIdx in env.indices) env[frameIdx] else 0f
    }

    /**
     * Records a timestamped ActivityKeyframe at playheadSec for ANY selected layer
     * (Chroma Sprite Character, Vector Character, Shape, or Prop).
     */
    fun snapshotActivityKeyframeAtCurrentTime() {
        val id = _selectedLayerId.value ?: return
        val t = _playheadSec.value
        val proj = _project.value

        proj.spriteCharacters.firstOrNull { it.id == id }?.let { sp ->
            val eval = ChromaToonsSpriteRig.evaluateActivity(
                sp.startTimeSec, sp.endTimeSec, sp.startX, sp.startY, sp.endX, sp.endY,
                sp.scale, sp.flippedHorizontal, sp.pose, sp.handPose, sp.isSpeaking, sp.smoothMotion,
                sp.activityKeyframes, t
            )
            val kf = ActivityKeyframe(
                timeSec = t,
                x = eval.x,
                y = eval.y,
                scale = eval.scale,
                flippedHorizontal = eval.flipped,
                pose = eval.pose,
                handPose = eval.handPose,
                isSpeaking = eval.isSpeaking
            )
            upsertSpriteKeyframe(id, kf)
            if (!_isRecordingActivity.value) showToast("Keyframe added @ ${String.format("%.1fs", t)} — scrub & drag to move!")
            return
        }

        proj.characters.firstOrNull { it.id == id }?.let { ch ->
            val eval = ChromaToonsSpriteRig.evaluateActivity(
                ch.startTimeSec, ch.endTimeSec, ch.startX, ch.startY, ch.endX, ch.endY,
                ch.scale, ch.flippedHorizontal, ch.pose, ChromaHandPose.NEUTRAL, ch.isSpeaking, ch.smoothMotion,
                ch.activityKeyframes, t
            )
            val kf = ActivityKeyframe(
                timeSec = t,
                x = eval.x,
                y = eval.y,
                scale = eval.scale,
                flippedHorizontal = eval.flipped,
                pose = eval.pose,
                emotion = ch.emotion,
                isSpeaking = eval.isSpeaking
            )
            upsertCharacterKeyframe(id, kf)
            if (!_isRecordingActivity.value) showToast("Keyframe added @ ${String.format("%.1fs", t)} — scrub & drag to move!")
            return
        }

        proj.shapes.firstOrNull { it.id == id }?.let { sh ->
            val eval = ChromaToonsSpriteRig.evaluateActivity(
                sh.startTimeSec, sh.endTimeSec, sh.startX, sh.startY, sh.endX, sh.endY,
                sh.scale, sh.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, sh.smoothMotion,
                sh.activityKeyframes, t, sh.rotationDeg
            )
            val kf = ActivityKeyframe(
                timeSec = t,
                x = eval.x,
                y = eval.y,
                scale = eval.scale,
                rotationDeg = eval.rotationDeg,
                flippedHorizontal = eval.flipped
            )
            upsertShapeKeyframe(id, kf)
            if (!_isRecordingActivity.value) showToast("Shape keyframe @ ${String.format("%.1fs", t)} — scrub & drag to move!")
            return
        }

        proj.props.firstOrNull { it.id == id }?.let { pr ->
            val eval = ChromaToonsSpriteRig.evaluateActivity(
                pr.startTimeSec, pr.endTimeSec, pr.startX, pr.startY, pr.endX, pr.endY,
                pr.scale, pr.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, pr.smoothMotion,
                pr.activityKeyframes, t, pr.rotationDeg
            )
            val kf = ActivityKeyframe(
                timeSec = t,
                x = eval.x,
                y = eval.y,
                scale = eval.scale,
                rotationDeg = eval.rotationDeg,
                flippedHorizontal = eval.flipped
            )
            upsertPropKeyframe(id, kf)
            if (!_isRecordingActivity.value) showToast("Object keyframe @ ${String.format("%.1fs", t)} — scrub & drag to move!")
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

    fun clearRecordedActivity() {
        val id = _selectedLayerId.value ?: return
        updateProject { proj ->
            proj.copy(
                spriteCharacters = proj.spriteCharacters.map { if (it.id == id) it.copy(activityKeyframes = emptyList()) else it },
                characters = proj.characters.map { if (it.id == id) it.copy(activityKeyframes = emptyList()) else it },
                shapes = proj.shapes.map { if (it.id == id) it.copy(activityKeyframes = emptyList()) else it },
                props = proj.props.map { if (it.id == id) it.copy(activityKeyframes = emptyList()) else it }
            )
        }
        showToast("Cleared keyframes for selected layer")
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
        updateProject(recordUndo = false) { it.copy(cameraZoom = zoom.coerceIn(0.6f, 2.5f)) }
    }

    fun panCamera(dxNorm: Float, dyNorm: Float) {
        updateProject(recordUndo = false) {
            it.copy(
                cameraPanX = (it.cameraPanX + dxNorm).coerceIn(-0.6f, 0.6f),
                cameraPanY = (it.cameraPanY + dyNorm).coerceIn(-0.6f, 0.6f)
            )
        }
    }

    fun resetCamera() {
        updateProject { it.copy(cameraZoom = 1f, cameraPanX = 0f, cameraPanY = 0f) }
    }

    fun setProjectDuration(seconds: Float) {
        val clamped = seconds.coerceIn(5f, 1800f)
        updateProject { proj ->
            proj.copy(
                durationSec = clamped,
                spriteCharacters = proj.spriteCharacters.map { it.copy(endTimeSec = it.endTimeSec.coerceAtMost(clamped)) },
                characters = proj.characters.map { it.copy(endTimeSec = it.endTimeSec.coerceAtMost(clamped)) },
                shapes = proj.shapes.map { it.copy(endTimeSec = it.endTimeSec.coerceAtMost(clamped)) },
                props = proj.props.map { it.copy(endTimeSec = it.endTimeSec.coerceAtMost(clamped)) }
            )
        }
        if (_playheadSec.value > clamped) _playheadSec.value = clamped
    }

    fun renameProject(newTitle: String) {
        val clean = newTitle.trim().ifBlank { "New Project" }
        updateProject { it.copy(title = clean) }
    }

    // ==================== CHROMA TOONS PNG SPRITE SHEET CHARACTERS ====================

    fun addSampleChromaQueen() {
        addSpriteCharacterInternal("Rani (Chroma Sheet)", ChromaToonsSpriteRig.BUNDLED_SAMPLE_QUEEN)
    }

    fun importChromaToonsPngSheet(uri: Uri) {
        viewModelScope.launch {
            mediaRepo.copyLocalUriToFiles(uri, "chroma_sheet", "png")
                .onSuccess { localPath ->
                    addSpriteCharacterInternal("Custom Character PNG", localPath)
                    showToast("Chroma Toons PNG sheet rigged & added!")
                }
                .onFailure {
                    showToast("Failed to import PNG sheet: ${it.message}")
                }
        }
    }

    private fun addSpriteCharacterInternal(name: String, sheetPath: String) {
        val proj = _project.value
        val maxZ = currentMaxZ(proj) + 1
        val newId = "sprite_${UUID.randomUUID().toString().take(8)}"
        val offset = ((proj.spriteCharacters.size % 4) - 1) * 0.14f
        val layer = SpriteCharacterLayer(
            id = newId,
            name = name,
            spriteSheetPath = sheetPath,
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

    fun updateSelectedSpriteCharacter(transform: (SpriteCharacterLayer) -> SpriteCharacterLayer) {
        val id = _selectedLayerId.value ?: return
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
                            updated.activityKeyframes, t
                        )
                        val kf = ActivityKeyframe(
                            timeSec = t,
                            x = eval.x,
                            y = eval.y,
                            scale = if (updated.scale != sp.scale) updated.scale else eval.scale,
                            flippedHorizontal = if (updated.flippedHorizontal != sp.flippedHorizontal) updated.flippedHorizontal else eval.flipped,
                            pose = if (updated.pose != sp.pose) updated.pose else eval.pose,
                            handPose = if (updated.handPose != sp.handPose) updated.handPose else eval.handPose,
                            isSpeaking = if (updated.isSpeaking != sp.isSpeaking) updated.isSpeaking else eval.isSpeaking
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
            zOrder = maxZ
        )
        updateProject { it.copy(characters = it.characters + layer) }
        selectLayer(newId)
        closeSheet()
        showToast("Added ${template.name}")
    }

    fun updateSelectedCharacter(transform: (CharacterLayer) -> CharacterLayer) {
        val id = _selectedLayerId.value ?: return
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
                            updated.activityKeyframes, t
                        )
                        val kf = ActivityKeyframe(
                            timeSec = t,
                            x = eval.x,
                            y = eval.y,
                            scale = if (updated.scale != ch.scale) updated.scale else eval.scale,
                            flippedHorizontal = if (updated.flippedHorizontal != ch.flippedHorizontal) updated.flippedHorizontal else eval.flipped,
                            pose = if (updated.pose != ch.pose) updated.pose else eval.pose,
                            emotion = updated.emotion,
                            isSpeaking = if (updated.isSpeaking != ch.isSpeaking) updated.isSpeaking else eval.isSpeaking
                        )
                        val filtered = updated.activityKeyframes.filterNot { abs(it.timeSec - t) < 0.08f }
                        updated.copy(activityKeyframes = (filtered + kf).sortedBy { it.timeSec })
                    } else updated
                }
            })
        }
    }

    // ==================== VECTOR SHAPES (ALIGHT MOTION STYLE) ====================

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
                val nextFlip = !eval.flipped
                updateSelectedSpriteCharacter { it.copy(flippedHorizontal = nextFlip) }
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
        }
    }

    // ==================== UNIFIED HIT-TEST, DRAG, TRIM, SPLIT, VISIBILITY ====================

    fun hitTestAndSelect(normX: Float, normY: Float) {
        val time = _playheadSec.value
        val proj = _project.value

        data class Candidate(val id: String, val z: Int, val dist: Float)
        val candidates = mutableListOf<Candidate>()

        proj.spriteCharacters.filter { it.isVisible && time in it.startTimeSec..it.endTimeSec }.forEach { sp ->
            val eval = ChromaToonsSpriteRig.evaluateActivity(
                sp.startTimeSec, sp.endTimeSec, sp.startX, sp.startY, sp.endX, sp.endY,
                sp.scale, sp.flippedHorizontal, sp.pose, sp.handPose, sp.isSpeaking, sp.smoothMotion,
                sp.activityKeyframes, time
            )
            if (abs(normX - eval.x) < 0.14f * eval.scale && abs(normY - (eval.y - 0.06f)) < 0.22f * eval.scale) {
                candidates.add(Candidate(sp.id, sp.zOrder, abs(normX - eval.x)))
            }
        }
        proj.characters.filter { it.isVisible && time in it.startTimeSec..it.endTimeSec }.forEach { ch ->
            val eval = ChromaToonsSpriteRig.evaluateActivity(
                ch.startTimeSec, ch.endTimeSec, ch.startX, ch.startY, ch.endX, ch.endY,
                ch.scale, ch.flippedHorizontal, ch.pose, ChromaHandPose.NEUTRAL, ch.isSpeaking, ch.smoothMotion,
                ch.activityKeyframes, time
            )
            if (abs(normX - eval.x) < 0.14f * eval.scale && abs(normY - (eval.y - 0.06f)) < 0.22f * eval.scale) {
                candidates.add(Candidate(ch.id, ch.zOrder, abs(normX - eval.x)))
            }
        }
        proj.props.filter { it.isVisible && time in it.startTimeSec..it.endTimeSec }.forEach { pr ->
            val eval = ChromaToonsSpriteRig.evaluateActivity(
                pr.startTimeSec, pr.endTimeSec, pr.startX, pr.startY, pr.endX, pr.endY,
                pr.scale, pr.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, pr.smoothMotion,
                pr.activityKeyframes, time, pr.rotationDeg
            )
            if (abs(normX - eval.x) < 0.12f * eval.scale && abs(normY - eval.y) < 0.12f * eval.scale) {
                candidates.add(Candidate(pr.id, pr.zOrder, abs(normX - eval.x)))
            }
        }
        proj.shapes.filter { it.isVisible && time in it.startTimeSec..it.endTimeSec }.forEach { sh ->
            val eval = ChromaToonsSpriteRig.evaluateActivity(
                sh.startTimeSec, sh.endTimeSec, sh.startX, sh.startY, sh.endX, sh.endY,
                sh.scale, sh.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, sh.smoothMotion,
                sh.activityKeyframes, time, sh.rotationDeg
            )
            if (abs(normX - eval.x) < 0.13f * eval.scale && abs(normY - eval.y) < 0.13f * eval.scale) {
                candidates.add(Candidate(sh.id, sh.zOrder, abs(normX - eval.x)))
            }
        }

        val best = candidates.maxByOrNull { it.z }
        selectLayer(best?.id)
    }

    fun dragSelectedLayer(dxNorm: Float, dyNorm: Float) {
        val id = _selectedLayerId.value ?: return
        val proj = _project.value
        val t = _playheadSec.value
        val rec = _isRecordingActivity.value

        proj.spriteCharacters.firstOrNull { it.id == id }?.let { sp ->
            if (rec || sp.activityKeyframes.isNotEmpty()) {
                val eval = ChromaToonsSpriteRig.evaluateActivity(
                    sp.startTimeSec, sp.endTimeSec, sp.startX, sp.startY, sp.endX, sp.endY,
                    sp.scale, sp.flippedHorizontal, sp.pose, sp.handPose, sp.isSpeaking, sp.smoothMotion,
                    sp.activityKeyframes, t
                )
                val nx = (eval.x + dxNorm).coerceIn(0.06f, 0.94f)
                val ny = (eval.y + dyNorm).coerceIn(0.15f, 0.94f)
                // Chroma PNG faces LEFT when unflipped, so moving right (+dx) flips horizontal = true
                val autoFlip = if (rec && abs(dxNorm) > 0.002f) dxNorm > 0f else eval.flipped
                upsertSpriteKeyframe(
                    id,
                    ActivityKeyframe(t, nx, ny, eval.scale, flippedHorizontal = autoFlip, pose = eval.pose, handPose = eval.handPose, isSpeaking = eval.isSpeaking)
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
                    ch.activityKeyframes, t
                )
                val nx = (eval.x + dxNorm).coerceIn(0.06f, 0.94f)
                val ny = (eval.y + dyNorm).coerceIn(0.15f, 0.94f)
                upsertCharacterKeyframe(
                    id,
                    ActivityKeyframe(t, nx, ny, eval.scale, flippedHorizontal = eval.flipped, pose = eval.pose, emotion = ch.emotion, isSpeaking = eval.isSpeaking)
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
                    sh.activityKeyframes, t, sh.rotationDeg
                )
                val nx = (eval.x + dxNorm).coerceIn(0.05f, 0.95f)
                val ny = (eval.y + dyNorm).coerceIn(0.05f, 0.95f)
                upsertShapeKeyframe(
                    id,
                    ActivityKeyframe(t, nx, ny, eval.scale, rotationDeg = eval.rotationDeg, flippedHorizontal = eval.flipped)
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
            if (rec || pr.activityKeyframes.isNotEmpty()) {
                val eval = ChromaToonsSpriteRig.evaluateActivity(
                    pr.startTimeSec, pr.endTimeSec, pr.startX, pr.startY, pr.endX, pr.endY,
                    pr.scale, pr.flippedHorizontal, CharacterPose.STANDING, ChromaHandPose.NEUTRAL, false, pr.smoothMotion,
                    pr.activityKeyframes, t, pr.rotationDeg
                )
                val nx = (eval.x + dxNorm).coerceIn(0.05f, 0.95f)
                val ny = (eval.y + dyNorm).coerceIn(0.05f, 0.95f)
                upsertPropKeyframe(
                    id,
                    ActivityKeyframe(t, nx, ny, eval.scale, rotationDeg = eval.rotationDeg, flippedHorizontal = eval.flipped)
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
        }
    }

    fun toggleLayerVisibility(id: String) {
        updateProject { proj ->
            proj.copy(
                spriteCharacters = proj.spriteCharacters.map { if (it.id == id) it.copy(isVisible = !it.isVisible) else it },
                characters = proj.characters.map { if (it.id == id) it.copy(isVisible = !it.isVisible) else it },
                shapes = proj.shapes.map { if (it.id == id) it.copy(isVisible = !it.isVisible) else it },
                props = proj.props.map { if (it.id == id) it.copy(isVisible = !it.isVisible) else it }
            )
        }
    }

    fun trimSelectedLeftToPlayhead() {
        val id = _selectedLayerId.value ?: return
        val t = _playheadSec.value
        updateProject { p ->
            p.copy(
                spriteCharacters = p.spriteCharacters.map { if (it.id == id && t < it.endTimeSec - 0.3f) it.copy(startTimeSec = t) else it },
                characters = p.characters.map { if (it.id == id && t < it.endTimeSec - 0.3f) it.copy(startTimeSec = t) else it },
                shapes = p.shapes.map { if (it.id == id && t < it.endTimeSec - 0.3f) it.copy(startTimeSec = t) else it },
                props = p.props.map { if (it.id == id && t < it.endTimeSec - 0.3f) it.copy(startTimeSec = t) else it }
            )
        }
    }

    fun trimSelectedRightToPlayhead() {
        val id = _selectedLayerId.value ?: return
        val t = _playheadSec.value
        updateProject { p ->
            p.copy(
                spriteCharacters = p.spriteCharacters.map { if (it.id == id && t > it.startTimeSec + 0.3f) it.copy(endTimeSec = t) else it },
                characters = p.characters.map { if (it.id == id && t > it.startTimeSec + 0.3f) it.copy(endTimeSec = t) else it },
                shapes = p.shapes.map { if (it.id == id && t > it.startTimeSec + 0.3f) it.copy(endTimeSec = t) else it },
                props = p.props.map { if (it.id == id && t > it.startTimeSec + 0.3f) it.copy(endTimeSec = t) else it }
            )
        }
    }

    fun duplicateSelectedLayer() {
        val id = _selectedLayerId.value ?: return
        val proj = _project.value
        val maxZ = currentMaxZ(proj) + 1
        proj.spriteCharacters.firstOrNull { it.id == id }?.let { sp ->
            val newId = "sprite_${UUID.randomUUID().toString().take(8)}"
            val copy = sp.copy(id = newId, name = "${sp.name} Copy", startX = (sp.startX + 0.08f).coerceAtMost(0.9f), endX = (sp.endX + 0.08f).coerceAtMost(0.9f), zOrder = maxZ)
            updateProject { it.copy(spriteCharacters = it.spriteCharacters + copy) }
            selectLayer(newId)
            return
        }
        proj.characters.firstOrNull { it.id == id }?.let { ch ->
            val newId = "char_${UUID.randomUUID().toString().take(8)}"
            val copy = ch.copy(id = newId, name = "${ch.name} Copy", startX = (ch.startX + 0.08f).coerceAtMost(0.9f), endX = (ch.endX + 0.08f).coerceAtMost(0.9f), zOrder = maxZ)
            updateProject { it.copy(characters = it.characters + copy) }
            selectLayer(newId)
            return
        }
        proj.shapes.firstOrNull { it.id == id }?.let { sh ->
            val newId = "shape_${UUID.randomUUID().toString().take(8)}"
            val copy = sh.copy(id = newId, name = "${sh.name} Copy", startX = (sh.startX + 0.06f).coerceAtMost(0.9f), endX = (sh.endX + 0.06f).coerceAtMost(0.9f), zOrder = maxZ)
            updateProject { it.copy(shapes = it.shapes + copy) }
            selectLayer(newId)
            return
        }
        proj.props.firstOrNull { it.id == id }?.let { pr ->
            val newId = "prop_${UUID.randomUUID().toString().take(8)}"
            val copy = pr.copy(id = newId, name = "${pr.name} Copy", startX = (pr.startX + 0.06f).coerceAtMost(0.9f), endX = (pr.endX + 0.06f).coerceAtMost(0.9f), zOrder = maxZ)
            updateProject { it.copy(props = it.props + copy) }
            selectLayer(newId)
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
                spriteCharacters = p.spriteCharacters.map { if (it.id == id) it.copy(zOrder = z) else it },
                characters = p.characters.map { if (it.id == id) it.copy(zOrder = z) else it },
                shapes = p.shapes.map { if (it.id == id) it.copy(zOrder = z) else it },
                props = p.props.map { if (it.id == id) it.copy(zOrder = z) else it }
            )
        }
    }

    fun deleteSelectedLayer() {
        val id = _selectedLayerId.value ?: return
        updateProject { p ->
            p.copy(
                spriteCharacters = p.spriteCharacters.filterNot { it.id == id },
                characters = p.characters.filterNot { it.id == id },
                shapes = p.shapes.filterNot { it.id == id },
                props = p.props.filterNot { it.id == id }
            )
        }
        selectLayer(null)
    }

    private fun currentMaxZ(p: StudioProject): Int {
        return listOfNotNull(
            p.spriteCharacters.maxOfOrNull { it.zOrder },
            p.characters.maxOfOrNull { it.zOrder },
            p.shapes.maxOfOrNull { it.zOrder },
            p.props.maxOfOrNull { it.zOrder }
        ).maxOrNull() ?: 0
    }

    private fun currentMinZ(p: StudioProject): Int {
        return listOfNotNull(
            p.spriteCharacters.minOfOrNull { it.zOrder },
            p.characters.minOfOrNull { it.zOrder },
            p.shapes.minOfOrNull { it.zOrder },
            p.props.minOfOrNull { it.zOrder }
        ).minOrNull() ?: 1
    }

    // ==================== PROPS, SCENES & GALLERY IMPORT ====================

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

    fun updateSelectedProp(transform: (PropLayer) -> PropLayer) {
        val id = _selectedLayerId.value ?: return
        val rec = _isRecordingActivity.value
        val t = _playheadSec.value
        updateProject(recordUndo = !rec) { proj ->
            proj.copy(props = proj.props.map { pr ->
                if (pr.id != id) pr
                else {
                    val updated = transform(pr)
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
                            scale = if (updated.scale != pr.scale) updated.scale else eval.scale,
                            rotationDeg = if (updated.rotationDeg != pr.rotationDeg) updated.rotationDeg else eval.rotationDeg,
                            flippedHorizontal = if (updated.flippedHorizontal != pr.flippedHorizontal) updated.flippedHorizontal else eval.flipped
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
            val updated = if (existingNear != null) {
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
                proj.sceneKeyframes + SceneKeyframe(
                    id = "scene_${UUID.randomUUID().toString().take(8)}",
                    timestampSec = t,
                    backgroundMode = BackgroundMode.VECTOR_SCENE,
                    vectorSceneId = vectorScene.id,
                    label = vectorScene.name
                )
            }
            proj.copy(sceneKeyframes = updated.sortedBy { it.timestampSec })
        }
        closeSheet()
        showToast("Scene cut '${vectorScene.name}' set at ${String.format("%.1fs", t)}")
    }

    fun removeSceneKeyframe(id: String) {
        updateProject { proj ->
            if (proj.sceneKeyframes.size <= 1) proj
            else proj.copy(sceneKeyframes = proj.sceneKeyframes.filterNot { it.id == id })
        }
    }

    fun importGalleryImage(uri: Uri, asBackground: Boolean) {
        viewModelScope.launch {
            mediaRepo.copyLocalUriToFiles(uri, "gallery", "png")
                .onSuccess { localPath ->
                    if (asBackground) {
                        val t = _playheadSec.value
                        updateProject { proj ->
                            val existingNear = proj.sceneKeyframes.firstOrNull { abs(it.timestampSec - t) < 0.4f }
                            val updated = if (existingNear != null) {
                                proj.sceneKeyframes.map {
                                    if (it.id == existingNear.id) {
                                        it.copy(backgroundMode = BackgroundMode.IMAGE_FILE, imagePath = localPath, label = "Gallery BG")
                                    } else it
                                }
                            } else {
                                proj.sceneKeyframes + SceneKeyframe(
                                    id = "scene_${UUID.randomUUID().toString().take(8)}",
                                    timestampSec = t,
                                    backgroundMode = BackgroundMode.IMAGE_FILE,
                                    imagePath = localPath,
                                    label = "Gallery BG"
                                )
                            }
                            proj.copy(sceneKeyframes = updated.sortedBy { it.timestampSec })
                        }
                        showToast("Imported gallery background at ${String.format("%.1fs", t)}")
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

    // ==================== TEXT OVERLAYS ====================

    fun addTextOverlay(type: TextTrackType, text: String) {
        if (text.isBlank()) return
        val proj = _project.value
        val start = _playheadSec.value
        val end = (start + 6f).coerceAtMost(proj.durationSec).coerceAtLeast(start + 1f)
        val item = TextOverlayItem(
            id = "txt_${UUID.randomUUID().toString().take(8)}",
            trackType = type,
            text = text.trim(),
            startTimeSec = start,
            endTimeSec = end,
            fontSizeSp = when (type) {
                TextTrackType.HEADLINE_BANNER -> 22f
                TextTrackType.DIALOGUE_SUBTITLE -> 18f
                TextTrackType.BOTTOM_WATERMARK -> 13f
            }
        )
        updateProject { it.copy(textOverlays = it.textOverlays + item) }
        showToast("Added ${type.label}")
    }

    fun deleteTextOverlay(id: String) {
        updateProject { it.copy(textOverlays = it.textOverlays.filterNot { t -> t.id == id }) }
    }

    // ==================== ONLINE COPYRIGHT-FREE SEARCH ====================

    fun searchOnlineImages(query: String, illustrationsOnly: Boolean) {
        viewModelScope.launch {
            _isSearchingOnline.value = true
            mediaRepo.searchImages(query, illustrationsOnly)
                .onSuccess { _onlineImages.value = it }
                .onFailure { showToast(it.message ?: "Online image search failed") }
            _isSearchingOnline.value = false
        }
    }

    fun searchOnlineAudio(query: String) {
        viewModelScope.launch {
            _isSearchingOnline.value = true
            mediaRepo.searchAudio(query)
                .onSuccess { _onlineAudio.value = it }
                .onFailure { showToast(it.message ?: "Online audio search failed") }
            _isSearchingOnline.value = false
        }
    }

    fun toggleOnlineAudioPreview(url: String) {
        if (_previewingAudioUrl.value == url) {
            stopOnlineAudioPreview()
            return
        }
        stopOnlineAudioPreview()
        _previewingAudioUrl.value = url
        viewModelScope.launch {
            runCatching {
                onlinePreviewPlayer = MediaPlayer().apply {
                    setDataSource(url)
                    setOnPreparedListener { it.start() }
                    setOnCompletionListener { _previewingAudioUrl.value = null }
                    setOnErrorListener { _, _, _ ->
                        _previewingAudioUrl.value = null
                        true
                    }
                    prepareAsync()
                }
            }.onFailure {
                _previewingAudioUrl.value = null
                showToast("Unable to stream preview")
            }
        }
    }

    fun stopOnlineAudioPreview() {
        runCatching { onlinePreviewPlayer?.stop() }
        runCatching { onlinePreviewPlayer?.release() }
        onlinePreviewPlayer = null
        _previewingAudioUrl.value = null
    }

    fun downloadAndImportOnlineAsset(item: OnlineMediaResult, asBackground: Boolean = false) {
        viewModelScope.launch {
            _downloadingAssetId.value = item.id
            mediaRepo.downloadAndCache(item)
                .onSuccess { path ->
                    if (item.isAudio) {
                        val (dur, _) = audioEngine.analyzeAudioFile(path)
                        val track = AudioTrackItem(
                            id = "aud_${UUID.randomUUID().toString().take(8)}",
                            title = item.title,
                            sourceType = AudioSourceType.ONLINE_BGM,
                            filePath = path,
                            startTimeSec = 0f,
                            durationSec = if (dur > 0f) dur else item.durationSec,
                            volume = 0.35f,
                            isBgm = true
                        )
                        replaceAudioTrackByRole(track)
                        showToast("BGM '${item.title}' cached & added to timeline!")
                    } else if (asBackground) {
                        val t = _playheadSec.value
                        updateProject { proj ->
                            val existingNear = proj.sceneKeyframes.firstOrNull { abs(it.timestampSec - t) < 0.4f }
                            val updated = if (existingNear != null) {
                                proj.sceneKeyframes.map {
                                    if (it.id == existingNear.id) {
                                        it.copy(backgroundMode = BackgroundMode.IMAGE_FILE, imagePath = path, label = item.title.take(18))
                                    } else it
                                }
                            } else {
                                proj.sceneKeyframes + SceneKeyframe(
                                    id = "scene_${UUID.randomUUID().toString().take(8)}",
                                    timestampSec = t,
                                    backgroundMode = BackgroundMode.IMAGE_FILE,
                                    imagePath = path,
                                    label = item.title.take(18)
                                )
                            }
                            proj.copy(sceneKeyframes = updated.sortedBy { it.timestampSec })
                        }
                        closeSheet()
                        showToast("Online scene cached & applied!")
                    } else {
                        addImagePropFromFile(path, item.title, PropSourceType.ONLINE_CACHED_IMAGE)
                        closeSheet()
                        showToast("Online vector/clipart added to stage!")
                    }
                }
                .onFailure {
                    showToast("Download failed: ${it.message}")
                }
            _downloadingAssetId.value = null
        }
    }

    fun applyCachedAsset(asset: CachedAssetEntity, asBackground: Boolean = false) {
        if (asset.isAudio) {
            val track = AudioTrackItem(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                title = asset.title,
                sourceType = AudioSourceType.ONLINE_BGM,
                filePath = asset.localFilePath,
                startTimeSec = 0f,
                durationSec = asset.durationSec,
                volume = 0.35f,
                isBgm = true
            )
            replaceAudioTrackByRole(track)
            showToast("Offline cached BGM '${asset.title}' added!")
        } else if (asBackground) {
            val t = _playheadSec.value
            updateProject { proj ->
                val existingNear = proj.sceneKeyframes.firstOrNull { abs(it.timestampSec - t) < 0.4f }
                val updated = if (existingNear != null) {
                    proj.sceneKeyframes.map {
                        if (it.id == existingNear.id) it.copy(backgroundMode = BackgroundMode.IMAGE_FILE, imagePath = asset.localFilePath, label = asset.title.take(18))
                        else it
                    }
                } else {
                    proj.sceneKeyframes + SceneKeyframe(
                        id = "scene_${UUID.randomUUID().toString().take(8)}",
                        timestampSec = t,
                        backgroundMode = BackgroundMode.IMAGE_FILE,
                        imagePath = asset.localFilePath,
                        label = asset.title.take(18)
                    )
                }
                proj.copy(sceneKeyframes = updated.sortedBy { it.timestampSec })
            }
            closeSheet()
        } else {
            addImagePropFromFile(asset.localFilePath, asset.title, PropSourceType.ONLINE_CACHED_IMAGE)
            closeSheet()
        }
    }

    // ==================== DUAL AUDIO, TTS & API HUB ====================

    fun updateScriptText(script: String) {
        updateProject(recordUndo = false) { it.copy(scriptText = script) }
    }

    fun generateHindiScriptWithGemini(topic: String) {
        val key = apiSettings.value.geminiApiKey
        viewModelScope.launch {
            _isSynthesizingTts.value = true
            geminiTtsClient.generateHindiScriptWithGemini(key, topic)
                .onSuccess { generated ->
                    updateScriptText(generated)
                    showToast("Hindi script generated via your Gemini API key!")
                }
                .onFailure {
                    showToast(it.message ?: "Gemini script generation failed")
                }
            _isSynthesizingTts.value = false
        }
    }

    fun speakOfflineLivePreview() {
        val script = _project.value.scriptText
        if (script.isBlank()) {
            showToast("Enter a Hindi or English script first")
            return
        }
        val settings = apiSettings.value
        audioEngine.speakLivePreview(script, settings.offlineTtsSpeechRate, settings.offlineTtsPitch)
    }

    fun synthesizeScriptToTimeline() {
        val script = _project.value.scriptText.trim()
        if (script.isEmpty()) {
            showToast("Please enter a script first")
            return
        }
        val settings = apiSettings.value
        viewModelScope.launch {
            _isSynthesizingTts.value = true
            val result = when (settings.activeTtsEngine) {
                TtsEngineMode.DEVICE_OFFLINE -> {
                    audioEngine.synthesizeOfflineHindiWav(
                        script = script,
                        speechRate = settings.offlineTtsSpeechRate,
                        pitch = settings.offlineTtsPitch,
                        preferHindi = true
                    )
                }
                TtsEngineMode.GEMINI_API -> {
                    geminiTtsClient.synthesizeWithGeminiKey(
                        apiKey = settings.geminiApiKey,
                        text = script,
                        voiceName = settings.geminiVoiceName
                    )
                }
                TtsEngineMode.GOOGLE_CLOUD_TTS -> {
                    geminiTtsClient.synthesizeWithGoogleCloudTts(
                        apiKey = settings.googleCloudTtsKey,
                        text = script,
                        voiceName = settings.googleCloudVoiceName
                    )
                }
                TtsEngineMode.CUSTOM_API -> {
                    val activeConn = settings.customConnections.firstOrNull {
                        it.id == settings.activeCustomConnectionId
                    } ?: settings.customConnections.firstOrNull()
                    if (activeConn == null) {
                        Result.failure(IllegalStateException("Add and connect a Custom API first in API Hub"))
                    } else {
                        geminiTtsClient.synthesizeWithCustomApi(activeConn, script)
                    }
                }
            }

            result.onSuccess { audioFile ->
                val (dur, env) = audioEngine.analyzeAudioFile(audioFile.absolutePath)
                _audioEnvelope.value = env
                val sourceType = when (settings.activeTtsEngine) {
                    TtsEngineMode.DEVICE_OFFLINE -> AudioSourceType.TTS_OFFLINE
                    TtsEngineMode.GEMINI_API, TtsEngineMode.GOOGLE_CLOUD_TTS -> AudioSourceType.TTS_GEMINI
                    TtsEngineMode.CUSTOM_API -> AudioSourceType.TTS_CUSTOM_API
                }
                val track = AudioTrackItem(
                    id = "voice_${UUID.randomUUID().toString().take(8)}",
                    title = "${settings.activeTtsEngine.label} (${String.format("%.1fs", dur)})",
                    sourceType = sourceType,
                    filePath = audioFile.absolutePath,
                    startTimeSec = 0f,
                    durationSec = dur.coerceAtLeast(1f),
                    volume = 1.0f,
                    isBgm = false
                )
                replaceAudioTrackByRole(track)
                if (dur > _project.value.durationSec) {
                    setProjectDuration((dur + 1f).coerceAtMost(1800f))
                }
                showToast("Voiceover added with Chroma Toons lip-sync!")
            }.onFailure { err ->
                showToast("TTS failed: ${err.message}")
            }
            _isSynthesizingTts.value = false
        }
    }

    fun importLocalAudio(uri: Uri, asBgm: Boolean) {
        viewModelScope.launch {
            mediaRepo.copyLocalUriToFiles(uri, if (asBgm) "bgm" else "voice", "mp3")
                .onSuccess { path ->
                    val (dur, env) = audioEngine.analyzeAudioFile(path)
                    if (!asBgm && env.isNotEmpty()) {
                        _audioEnvelope.value = env
                    }
                    val track = AudioTrackItem(
                        id = "aud_${UUID.randomUUID().toString().take(8)}",
                        title = if (asBgm) "Uploaded BGM" else "Uploaded Voiceover",
                        sourceType = if (asBgm) AudioSourceType.LOCAL_BGM else AudioSourceType.VOICEOVER_FILE,
                        filePath = path,
                        startTimeSec = 0f,
                        durationSec = dur.coerceAtLeast(1f),
                        volume = if (asBgm) 0.35f else 1.0f,
                        isBgm = asBgm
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
            val filtered = proj.audioTracks.filter { it.isBgm != newTrack.isBgm }
            proj.copy(audioTracks = filtered + newTrack)
        }
    }

    fun setTrackVolume(isBgm: Boolean, volume: Float) {
        val v = volume.coerceIn(0f, 1.2f)
        updateProject(recordUndo = false) { proj ->
            proj.copy(audioTracks = proj.audioTracks.map {
                if (it.isBgm == isBgm) it.copy(volume = v) else it
            })
        }
        val voiceVol = _project.value.audioTracks.firstOrNull { !it.isBgm }?.volume ?: 1f
        val bgmVol = _project.value.audioTracks.firstOrNull { it.isBgm }?.volume ?: 0.35f
        audioEngine.updatePlaybackVolumes(voiceVol, bgmVol)
    }

    fun removeAudioTrack(id: String) {
        updateProject { proj ->
            val target = proj.audioTracks.firstOrNull { it.id == id }
            if (target?.isBgm == false) _audioEnvelope.value = FloatArray(0)
            proj.copy(audioTracks = proj.audioTracks.filterNot { it.id == id })
        }
    }

    // ==================== API HUB MANAGEMENT ====================

    fun saveGeminiKey(key: String) {
        viewModelScope.launch {
            apiPrefs.saveGeminiKey(key)
            showToast("Gemini API key saved locally")
        }
    }

    fun saveGoogleCloudTtsKey(key: String) {
        viewModelScope.launch {
            apiPrefs.saveGoogleCloudTtsKey(key)
            showToast("Google Cloud TTS key saved locally")
        }
    }

    fun setActiveTtsEngine(mode: TtsEngineMode) {
        viewModelScope.launch { apiPrefs.setActiveTtsEngine(mode) }
    }

    fun setGeminiVoice(voice: String) {
        viewModelScope.launch { apiPrefs.setGeminiVoice(voice) }
    }

    fun setGoogleCloudVoice(voice: String) {
        viewModelScope.launch { apiPrefs.setGoogleCloudVoice(voice) }
    }

    fun setOfflineTtsParams(rate: Float, pitch: Float) {
        viewModelScope.launch { apiPrefs.setOfflineTtsParams(rate, pitch) }
    }

    fun testGeminiConnection(key: String) {
        viewModelScope.launch {
            _apiTestStatus.value = "Testing Gemini API key..."
            geminiTtsClient.testGeminiKey(key)
                .onSuccess {
                    apiPrefs.saveGeminiKey(key)
                    _apiTestStatus.value = "Gemini: $it"
                }
                .onFailure {
                    _apiTestStatus.value = "Gemini Error: ${it.message}"
                }
        }
    }

    fun addOrUpdateCustomConnection(conn: CustomApiConnection) {
        viewModelScope.launch {
            _apiTestStatus.value = "Testing ${conn.name}..."
            val statusMsg = geminiTtsClient.testCustomConnection(conn).fold(
                onSuccess = { it },
                onFailure = { "Error: ${it.message}" }
            )
            val updatedConn = conn.copy(lastTestStatus = statusMsg)
            val currentList = apiSettings.value.customConnections.filterNot { it.id == conn.id }
            apiPrefs.saveCustomConnections(currentList + updatedConn, activeId = updatedConn.id)
            _apiTestStatus.value = "${conn.name}: $statusMsg"
        }
    }

    fun selectCustomConnection(id: String) {
        viewModelScope.launch {
            apiPrefs.setActiveCustomConnectionId(id)
            apiPrefs.setActiveTtsEngine(TtsEngineMode.CUSTOM_API)
        }
    }

    fun deleteCustomConnection(id: String) {
        viewModelScope.launch {
            val remaining = apiSettings.value.customConnections.filterNot { it.id == id }
            apiPrefs.saveCustomConnections(remaining, activeId = remaining.firstOrNull()?.id)
        }
    }

    // ==================== MULTI-FORMAT VIDEO EXPORT ====================

    fun exportProject(format: ExportFormat) {
        if (_isExporting.value) return
        pausePlayback()
        viewModelScope.launch {
            _isExporting.value = true
            _exportProgress.value = 0f
            _exportStatus.value = "Preparing ${format.title}..."
            _lastExportResult.value = null

            videoExporter.exportProject(
                project = _project.value,
                format = format,
                playheadSec = _playheadSec.value,
                audioEnvelope = _audioEnvelope.value,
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

        val bgMode = when (bgPreset) {
            StageBgPreset.CHROMA_GREEN -> BackgroundMode.CHROMA_GREEN
            StageBgPreset.VECTOR_SCENE -> BackgroundMode.VECTOR_SCENE
            else -> BackgroundMode.SOLID_PRESET
        }

        val fresh = StudioProject(
            id = "proj_${UUID.randomUUID().toString().take(8)}",
            title = title.trim().ifBlank { "New Project ${savedProjects.value.size + 1}" },
            aspectRatio = aspectRatio,
            fps = fps,
            bgPreset = bgPreset,
            chromaKeyEnabled = bgPreset == StageBgPreset.CHROMA_GREEN,
            durationSec = 15f,
            sceneKeyframes = listOf(
                SceneKeyframe(
                    id = "scene_0",
                    timestampSec = 0f,
                    backgroundMode = bgMode,
                    solidColorHex = bgPreset.colorHex,
                    label = bgPreset.label
                )
            )
        )
        _project.value = fresh
        _playheadSec.value = 0f
        selectLayer(null)
        viewModelScope.launch { projectRepo.saveProject(fresh) }
        closeSheet()
        showToast("Created '${fresh.title}'")
    }

    fun createNewProject() {
        openSheet(StudioSheetTab.NEW_PROJECT_MODAL)
    }

    fun loadProject(proj: StudioProject) {
        pausePlayback()
        undoStack.clear()
        redoStack.clear()
        _canUndo.value = false
        _canRedo.value = false
        _project.value = proj
        _playheadSec.value = 0f
        val firstId = proj.spriteCharacters.firstOrNull()?.id
            ?: proj.characters.firstOrNull()?.id
            ?: proj.shapes.firstOrNull()?.id
        selectLayer(firstId)
        viewModelScope.launch {
            val voice = proj.audioTracks.firstOrNull { !it.isBgm }
            if (voice != null) {
                val (_, env) = audioEngine.analyzeAudioFile(voice.filePath)
                _audioEnvelope.value = env
            } else {
                _audioEnvelope.value = FloatArray(0)
            }
        }
        closeSheet()
        showToast("Loaded '${proj.title}'")
    }

    fun deleteProject(id: String) {
        viewModelScope.launch {
            projectRepo.deleteProject(id)
            showToast("Deleted project")
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopOnlineAudioPreview()
        audioEngine.release()
    }

    private fun createStarterProject(): StudioProject {
        return StudioProject(
            id = "proj_starter_01",
            title = "New Project 1",
            aspectRatio = AspectRatioMode.VERTICAL_9_16,
            fps = 30,
            bgPreset = StageBgPreset.VECTOR_SCENE,
            durationSec = 15f,
            spriteCharacters = listOf(
                SpriteCharacterLayer(
                    id = "sprite_queen_1",
                    name = "Rani (Chroma Sheet)",
                    spriteSheetPath = ChromaToonsSpriteRig.BUNDLED_SAMPLE_QUEEN,
                    startTimeSec = 0f,
                    endTimeSec = 15f,
                    startX = 0.62f,
                    startY = 0.66f,
                    endX = 0.62f,
                    endY = 0.66f,
                    scale = 1.05f,
                    zOrder = 3,
                    pose = CharacterPose.TALK,
                    handPose = ChromaHandPose.NEUTRAL,
                    isSpeaking = true
                )
            ),
            characters = listOf(
                CharacterLayer(
                    id = "char_starter_1",
                    templateId = "kisan_pagdi",
                    name = "Pagdi Farmer",
                    startTimeSec = 0f,
                    endTimeSec = 15f,
                    startX = 0.30f,
                    startY = 0.66f,
                    endX = 0.30f,
                    endY = 0.66f,
                    scale = 1.0f,
                    zOrder = 2,
                    emotion = CharacterEmotion.HAPPY,
                    isSpeaking = false
                )
            ),
            sceneKeyframes = listOf(
                SceneKeyframe(
                    id = "scene_0",
                    timestampSec = 0f,
                    backgroundMode = BackgroundMode.VECTOR_SCENE,
                    vectorSceneId = "royal_darbar",
                    label = "Royal Darbar"
                )
            ),
            scriptText = "नमस्ते! मैं क्रोमा टून्स स्टाइल में बोल सकती हूँ और चल सकती हूँ।"
        )
    }
}
