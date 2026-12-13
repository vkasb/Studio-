package com.example.ui.studio

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.engine.ChromaToonsSpriteRig
import com.example.engine.VectorCharacterRenderer
import com.example.model.AudioTrackItem
import com.example.model.CharacterEmotion
import com.example.model.CharacterLayer
import com.example.model.CharacterPose
import com.example.model.MouthViseme
import com.example.model.NormalizedFaceRect
import com.example.model.PngRigMode
import com.example.model.SpriteCharacterLayer
import com.example.model.StudioProject
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

private enum class RigBoxTarget(val label: String, val color: Color) {
    MOUTH("Mouth Box", Color(0xFFFF6B4A)),
    EYES("Eyes Box", Color(0xFF00E5FF)),
    EYEBROWS("Eyebrows Box", Color(0xFFECA118))
}

@Composable
fun VoiceToCharacterDialog(
    project: StudioProject,
    selectedSprite: SpriteCharacterLayer?,
    selectedChar: CharacterLayer?,
    isRecordingMic: Boolean,
    micRecordSec: Float,
    audioAmplitude: Float,
    isGeneratingVoiceAnim: Boolean,
    voiceAnimStatus: String?,
    onStartVoiceRecording: (String, String) -> Unit,
    onStopVoiceRecordingAndAnimate: (String, String, Boolean) -> Unit,
    onGenerateFromAudioTrack: (String, String?, String, Boolean) -> Unit,
    onRegenerateVoiceAnim: (String, String, Boolean) -> Unit,
    onClearVoiceAnimStatus: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val characterId = selectedSprite?.id ?: selectedChar?.id ?: return
    val characterName = selectedSprite?.name ?: selectedChar?.name ?: "Character"
    val initialLang = selectedSprite?.voiceLanguageTag ?: selectedChar?.voiceLanguageTag ?: "hi-IN"
    val keyframeCount = selectedSprite?.activityKeyframes?.size ?: selectedChar?.activityKeyframes?.size ?: 0
    val linkedTrackId = selectedSprite?.linkedVoiceTrackId ?: selectedChar?.linkedVoiceTrackId

    var languageTag by remember(characterId) { mutableStateOf(initialLang) }
    var useAiEnhancement by remember { mutableStateOf(true) }
    var permissionDeniedNote by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNote = false
            onStartVoiceRecording(characterId, languageTag)
        } else {
            permissionDeniedNote = true
        }
    }

    val voiceTracks = remember(project.audioTracks) {
        project.audioTracks.filter { !it.isBgm }
    }

    Dialog(
        onDismissRequest = {
            if (!isRecordingMic && !isGeneratingVoiceAnim) {
                onClearVoiceAnimStatus()
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFF171B2B),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, StudioBorder),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 640.dp)
                .testTag("voice_to_char_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Voice to Character AI",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Auto Lip Sync, Eye Blink, Eyebrows & Head Motion for $characterName",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSuccess,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            if (!isRecordingMic && !isGeneratingVoiceAnim) {
                                onClearVoiceAnimStatus()
                                onDismiss()
                            }
                        }
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
                    }
                }

                // Language Selection (Hindi + English)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = languageTag.startsWith("hi", true),
                        onClick = { languageTag = "hi-IN" },
                        label = { Text("Hindi (हिंदी)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldSuccess.copy(alpha = 0.25f),
                            selectedLabelColor = EmeraldSuccess
                        ),
                        modifier = Modifier.weight(1f).testTag("voice_lang_hi")
                    )
                    FilterChip(
                        selected = !languageTag.startsWith("hi", true),
                        onClick = { languageTag = "en-IN" },
                        label = { Text("English") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanSecondary.copy(alpha = 0.25f),
                            selectedLabelColor = CyanSecondary
                        ),
                        modifier = Modifier.weight(1f).testTag("voice_lang_en")
                    )
                }

                // AI Expression Choreography Toggle
                Surface(
                    color = StudioSurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StudioBorder)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CyanSecondary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("AI Emotion & Body Choreography", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                Text("Uses Firebase AI Logic to direct eye gaze, eyebrows & expressions from speech", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                        Switch(
                            checked = useAiEnhancement,
                            onCheckedChange = { useAiEnhancement = it },
                            modifier = Modifier.testTag("voice_ai_toggle")
                        )
                    }
                }

                if (permissionDeniedNote) {
                    Text(
                        text = "Microphone permission is required to record your voice for lip-sync.",
                        style = MaterialTheme.typography.labelSmall,
                        color = CrimsonError
                    )
                }

                // Record Voice & Auto-Animate CTA
                Button(
                    onClick = {
                        if (isRecordingMic) {
                            onStopVoiceRecordingAndAnimate(characterId, languageTag, useAiEnhancement)
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                onStartVoiceRecording(characterId, languageTag)
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    enabled = !isGeneratingVoiceAnim,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRecordingMic) CrimsonError else Color(0xFF00D67D),
                        contentColor = if (isRecordingMic) Color.White else Color(0xFF0B1018)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("voice_record_anim_btn")
                ) {
                    Icon(
                        if (isRecordingMic) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isRecordingMic) {
                            "Stop & Generate Lip-Sync (${String.format("%.1fs", micRecordSec)})"
                        } else {
                            "Record Voice & Auto-Animate"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }

                if (isRecordingMic) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { audioAmplitude.coerceIn(0.05f, 1f) },
                            color = EmeraldSuccess,
                            trackColor = StudioSurfaceElevated,
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                        )
                        Text(
                            text = if (languageTag.startsWith("hi", true)) "Listening (Hindi)... बोलिए!" else "Listening (English)... Speak naturally!",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSuccess
                        )
                    }
                }

                if (isGeneratingVoiceAnim) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = CyanSecondary, strokeWidth = 2.dp)
                        Text(voiceAnimStatus ?: "Generating keyframes...", style = MaterialTheme.typography.labelMedium, color = CyanSecondary)
                    }
                } else if (!voiceAnimStatus.isNullOrBlank()) {
                    Surface(
                        color = EmeraldSuccess.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = voiceAnimStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSuccess,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Regenerate & Keyframe Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onRegenerateVoiceAnim(characterId, languageTag, useAiEnhancement) },
                        enabled = !isRecordingMic && !isGeneratingVoiceAnim && (linkedTrackId != null || voiceTracks.isNotEmpty()),
                        modifier = Modifier.weight(1f).height(44.dp).testTag("voice_regenerate_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Regenerate", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            onClearVoiceAnimStatus()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Text("Edit in Timeline ($keyframeCount)", maxLines = 1)
                    }
                }

                if (voiceTracks.isNotEmpty()) {
                    HorizontalDivider(color = StudioBorder)
                    Text(
                        text = "Or Generate Animation from Existing Voice Track",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    voiceTracks.forEach { track: AudioTrackItem ->
                        val isLinked = track.id == linkedTrackId || track.syncedCharacterId == characterId
                        Surface(
                            color = if (isLinked) CyanSecondary.copy(alpha = 0.14f) else StudioSurfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (isLinked) CyanSecondary else StudioBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isGeneratingVoiceAnim) {
                                    onGenerateFromAudioTrack(characterId, track.id, languageTag, useAiEnhancement)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = if (isLinked) CyanSecondary else AmberTertiary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${String.format("%.1fs", track.durationSec)} • @ ${String.format("%.1fs", track.startTimeSec)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                                Text(
                                    text = if (isLinked) "Synced" else "Animate",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isLinked) EmeraldSuccess else CyanSecondary,
                                    fontWeight = FontWeight.Bold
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
fun PngFaceRigDialog(
    selectedSprite: SpriteCharacterLayer?,
    selectedChar: CharacterLayer?,
    onUpdateSprite: ((SpriteCharacterLayer) -> SpriteCharacterLayer) -> Unit,
    onUpdateCharacter: ((CharacterLayer) -> CharacterLayer) -> Unit,
    onImportCustomViseme: (String, MouthViseme, Uri) -> Unit,
    onClearCustomViseme: (String, MouthViseme) -> Unit,
    onSnapshotKeyframe: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    if (selectedSprite == null && selectedChar == null) return

    var activeBox by remember { mutableStateOf(RigBoxTarget.MOUTH) }
    var testViseme by remember { mutableStateOf(MouthViseme.WIDE_OPEN) }
    var pendingVisemeUpload by remember { mutableStateOf<MouthViseme?>(null) }

    val visemePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val sid = selectedSprite?.id
        val viseme = pendingVisemeUpload
        if (uri != null && sid != null && viseme != null) {
            onImportCustomViseme(sid, viseme, uri)
        }
        pendingVisemeUpload = null
    }

    val curEmotion = selectedSprite?.emotion ?: selectedChar?.emotion ?: CharacterEmotion.NORMAL
    val curBlink = selectedSprite?.eyeBlink ?: selectedChar?.eyeBlink ?: 0f
    val curGazeX = selectedSprite?.eyeGazeX ?: selectedChar?.eyeGazeX ?: 0f
    val curGazeY = selectedSprite?.eyeGazeY ?: selectedChar?.eyeGazeY ?: 0f
    val curBrowRaise = selectedSprite?.eyebrowRaise ?: selectedChar?.eyebrowRaise ?: 0f
    val curBrowTilt = selectedSprite?.eyebrowTiltDeg ?: selectedChar?.eyebrowTiltDeg ?: 0f
    val curHeadTilt = selectedSprite?.headTiltDeg ?: selectedChar?.headTiltDeg ?: 0f
    val curAutoBlink = selectedSprite?.autoBlinkEnabled ?: selectedChar?.autoBlinkEnabled ?: true

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFF171B2B),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, StudioBorder),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 720.dp)
                .testTag("png_face_rig_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Face, contentDescription = null, tint = CyanSecondary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (selectedSprite != null) "PNG Mouth, Eyes & Face Rig" else "Eyes, Brows & Expression Rig",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = selectedSprite?.name ?: selectedChar?.name ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanSecondary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
                    }
                }

                // Live Preview Canvas (Checkerboard preserves transparent PNG visibility)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
                ) {
                    val currentTargetRect = when (activeBox) {
                        RigBoxTarget.MOUTH -> selectedSprite?.mouthBox
                        RigBoxTarget.EYES -> selectedSprite?.eyesBox
                        RigBoxTarget.EYEBROWS -> selectedSprite?.eyebrowsBox
                    }

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (selectedSprite != null && currentTargetRect != null) {
                                    Modifier.pointerInput(activeBox, selectedSprite.id) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            val dx = dragAmount.x / size.width.coerceAtLeast(1)
                                            val dy = dragAmount.y / size.height.coerceAtLeast(1)
                                            onUpdateSprite { sp ->
                                                when (activeBox) {
                                                    RigBoxTarget.MOUTH -> sp.copy(
                                                        mouthBox = ChromaToonsSpriteRig.clampFaceRect(
                                                            sp.mouthBox.copy(x = sp.mouthBox.x + dx, y = sp.mouthBox.y + dy)
                                                        )
                                                    )
                                                    RigBoxTarget.EYES -> sp.copy(
                                                        eyesBox = ChromaToonsSpriteRig.clampFaceRect(
                                                            sp.eyesBox.copy(x = sp.eyesBox.x + dx, y = sp.eyesBox.y + dy)
                                                        )
                                                    )
                                                    RigBoxTarget.EYEBROWS -> sp.copy(
                                                        eyebrowsBox = ChromaToonsSpriteRig.clampFaceRect(
                                                            sp.eyebrowsBox.copy(x = sp.eyebrowsBox.x + dx, y = sp.eyebrowsBox.y + dy)
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else Modifier
                            )
                    ) {
                        // Draw checkerboard for alpha transparency feedback
                        val cell = 18.dp.toPx()
                        val cols = (size.width / cell).toInt() + 1
                        val rows = (size.height / cell).toInt() + 1
                        for (r in 0 until rows) {
                            for (c in 0 until cols) {
                                drawRect(
                                    color = if ((r + c) % 2 == 0) Color(0xFF1F2436) else Color(0xFF282E44),
                                    topLeft = Offset(c * cell, r * cell),
                                    size = Size(cell, cell)
                                )
                            }
                        }

                        drawIntoCanvas { canvas ->
                            if (selectedSprite != null) {
                                val previewSprite = selectedSprite.copy(
                                    startX = 0.5f,
                                    startY = 0.52f,
                                    endX = 0.5f,
                                    endY = 0.52f,
                                    scale = 1.0f,
                                    rotationDeg = 0f,
                                    pose = CharacterPose.TALK,
                                    isSpeaking = testViseme != MouthViseme.CLOSED && testViseme != MouthViseme.NEUTRAL,
                                    activityKeyframes = listOf(
                                        com.example.model.ActivityKeyframe(
                                            timeSec = 0f,
                                            x = 0.5f,
                                            y = 0.52f,
                                            scale = 1.0f,
                                            pose = CharacterPose.TALK,
                                            emotion = selectedSprite.emotion,
                                            isSpeaking = true,
                                            viseme = testViseme,
                                            speakEnergy = if (testViseme == MouthViseme.WIDE_OPEN) 0.9f else 0.5f,
                                            eyeBlink = selectedSprite.eyeBlink,
                                            eyeGazeX = selectedSprite.eyeGazeX,
                                            eyeGazeY = selectedSprite.eyeGazeY,
                                            eyebrowRaise = selectedSprite.eyebrowRaise,
                                            eyebrowTiltDeg = selectedSprite.eyebrowTiltDeg,
                                            headTiltDeg = selectedSprite.headTiltDeg
                                        )
                                    )
                                )
                                ChromaToonsSpriteRig.renderSpriteCharacter(
                                    context = context,
                                    canvas = canvas.nativeCanvas,
                                    layer = previewSprite,
                                    stageWidth = size.width,
                                    stageHeight = size.height,
                                    timeSec = 0f,
                                    audioAmplitude = if (testViseme == MouthViseme.CLOSED) 0f else 0.7f,
                                    isSelected = false
                                )
                            } else if (selectedChar != null) {
                                val previewChar = selectedChar.copy(
                                    startX = 0.5f,
                                    startY = 0.56f,
                                    endX = 0.5f,
                                    endY = 0.56f,
                                    scale = 1.15f,
                                    rotationDeg = 0f,
                                    pose = CharacterPose.TALK,
                                    isSpeaking = true,
                                    activityKeyframes = listOf(
                                        com.example.model.ActivityKeyframe(
                                            timeSec = 0f,
                                            x = 0.5f,
                                            y = 0.56f,
                                            scale = 1.15f,
                                            pose = CharacterPose.TALK,
                                            emotion = selectedChar.emotion,
                                            isSpeaking = true,
                                            viseme = testViseme,
                                            speakEnergy = 0.7f,
                                            eyeBlink = selectedChar.eyeBlink,
                                            eyeGazeX = selectedChar.eyeGazeX,
                                            eyeGazeY = selectedChar.eyeGazeY,
                                            eyebrowRaise = selectedChar.eyebrowRaise,
                                            eyebrowTiltDeg = selectedChar.eyebrowTiltDeg,
                                            headTiltDeg = selectedChar.headTiltDeg
                                        )
                                    )
                                )
                                VectorCharacterRenderer.renderCharacter(
                                    canvas = canvas.nativeCanvas,
                                    layer = previewChar,
                                    stageWidth = size.width,
                                    stageHeight = size.height,
                                    timeSec = 0f,
                                    audioAmplitude = 0.7f,
                                    isSelected = false
                                )
                            }
                        }

                        // Draw interactive rigging boxes when in Single PNG mode or custom overlay enabled
                        if (selectedSprite != null && (selectedSprite.rigMode == PngRigMode.SINGLE_PNG_FACE_RIG || selectedSprite.useCustomFacialOverlay)) {
                            listOf(
                                Triple(RigBoxTarget.MOUTH, selectedSprite.mouthBox, activeBox == RigBoxTarget.MOUTH),
                                Triple(RigBoxTarget.EYES, selectedSprite.eyesBox, activeBox == RigBoxTarget.EYES),
                                Triple(RigBoxTarget.EYEBROWS, selectedSprite.eyebrowsBox, activeBox == RigBoxTarget.EYEBROWS)
                            ).forEach { (target, rect, isActive) ->
                                val bw = rect.w * size.width
                                val bh = rect.h * size.height
                                val bx = rect.x * size.width - bw / 2f
                                val by = rect.y * size.height - bh / 2f
                                drawRect(
                                    color = target.color.copy(alpha = if (isActive) 0.95f else 0.4f),
                                    topLeft = Offset(bx, by),
                                    size = Size(bw, bh),
                                    style = Stroke(width = if (isActive) 3.dp.toPx() else 1.5.dp.toPx())
                                )
                            }
                        }
                    }

                    // Test Viseme pill indicator top-left
                    Text(
                        text = if (selectedSprite != null) "Drag inside preview to move ${activeBox.label}" else "Live Face Preview",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .background(Color(0xAA0E121E), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                // Test Viseme Strip
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Test Lip:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    MouthViseme.entries.forEach { vis ->
                        FilterChip(
                            selected = testViseme == vis,
                            onClick = { testViseme = vis },
                            label = { Text(vis.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                if (selectedSprite != null) {
                    // Rig Mode Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PngRigMode.entries.forEach { mode ->
                            FilterChip(
                                selected = selectedSprite.rigMode == mode,
                                onClick = {
                                    onUpdateSprite {
                                        it.copy(
                                            rigMode = mode,
                                            useCustomFacialOverlay = mode == PngRigMode.SINGLE_PNG_FACE_RIG
                                        )
                                    }
                                },
                                label = { Text(mode.label, maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(
                                checked = selectedSprite.useCustomFacialOverlay,
                                onCheckedChange = { enabled ->
                                    onUpdateSprite { it.copy(useCustomFacialOverlay = enabled) }
                                }
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Facial Overlay", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                        TextButton(
                            onClick = {
                                onUpdateSprite {
                                    it.copy(
                                        mouthBox = NormalizedFaceRect(0.50f, 0.34f, 0.22f, 0.12f),
                                        eyesBox = NormalizedFaceRect(0.50f, 0.23f, 0.30f, 0.10f),
                                        eyebrowsBox = NormalizedFaceRect(0.50f, 0.17f, 0.32f, 0.08f)
                                    )
                                }
                            }
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset Boxes")
                        }
                    }

                    // Select Mouth / Eyes / Eyebrows box to drag & resize
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RigBoxTarget.entries.forEach { target ->
                            FilterChip(
                                selected = activeBox == target,
                                onClick = { activeBox = target },
                                label = { Text(target.label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = target.color.copy(alpha = 0.25f),
                                    selectedLabelColor = target.color
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    val boxRect = when (activeBox) {
                        RigBoxTarget.MOUTH -> selectedSprite.mouthBox
                        RigBoxTarget.EYES -> selectedSprite.eyesBox
                        RigBoxTarget.EYEBROWS -> selectedSprite.eyebrowsBox
                    }
                    RigCompactSlider(
                        label = "${activeBox.label} W: ${(boxRect.w * 100).roundToInt()}%",
                        value = boxRect.w,
                        range = 0.06f..0.65f
                    ) { nw ->
                        onUpdateSprite { sp ->
                            when (activeBox) {
                                RigBoxTarget.MOUTH -> sp.copy(mouthBox = ChromaToonsSpriteRig.clampFaceRect(sp.mouthBox.copy(w = nw)))
                                RigBoxTarget.EYES -> sp.copy(eyesBox = ChromaToonsSpriteRig.clampFaceRect(sp.eyesBox.copy(w = nw)))
                                RigBoxTarget.EYEBROWS -> sp.copy(eyebrowsBox = ChromaToonsSpriteRig.clampFaceRect(sp.eyebrowsBox.copy(w = nw)))
                            }
                        }
                    }
                    RigCompactSlider(
                        label = "${activeBox.label} H: ${(boxRect.h * 100).roundToInt()}%",
                        value = boxRect.h,
                        range = 0.04f..0.40f
                    ) { nh ->
                        onUpdateSprite { sp ->
                            when (activeBox) {
                                RigBoxTarget.MOUTH -> sp.copy(mouthBox = ChromaToonsSpriteRig.clampFaceRect(sp.mouthBox.copy(h = nh)))
                                RigBoxTarget.EYES -> sp.copy(eyesBox = ChromaToonsSpriteRig.clampFaceRect(sp.eyesBox.copy(h = nh)))
                                RigBoxTarget.EYEBROWS -> sp.copy(eyebrowsBox = ChromaToonsSpriteRig.clampFaceRect(sp.eyebrowsBox.copy(h = nh)))
                            }
                        }
                    }

                    // Custom Viseme PNG Upload Slots
                    Text(
                        text = "Custom Mouth Viseme PNGs (Optional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MouthViseme.entries.forEach { vis ->
                            val hasCustom = selectedSprite.customVisemePaths.containsKey(vis.name)
                            Surface(
                                color = if (hasCustom) EmeraldSuccess.copy(alpha = 0.18f) else StudioSurfaceElevated,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (hasCustom) EmeraldSuccess else StudioBorder),
                                modifier = Modifier.clickable {
                                    pendingVisemeUpload = vis
                                    visemePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.UploadFile, contentDescription = null, tint = if (hasCustom) EmeraldSuccess else TextSecondary, modifier = Modifier.size(14.dp))
                                    Text(vis.label, style = MaterialTheme.typography.labelSmall, color = Color.White)
                                    if (hasCustom) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Clear ${vis.label}",
                                            tint = CrimsonError,
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable { onClearCustomViseme(selectedSprite.id, vis) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = StudioBorder)

                // Emotion & Auto-Blink
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(
                            checked = curAutoBlink,
                            onCheckedChange = { enabled ->
                                if (selectedSprite != null) onUpdateSprite { it.copy(autoBlinkEnabled = enabled) }
                                else onUpdateCharacter { it.copy(autoBlinkEnabled = enabled) }
                            }
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Auto Eye Blink", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                    Button(
                        onClick = onSnapshotKeyframe,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberTertiary, contentColor = Color.Black),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save Key", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CharacterEmotion.entries.forEach { em ->
                        FilterChip(
                            selected = curEmotion == em,
                            onClick = {
                                if (selectedSprite != null) onUpdateSprite { it.copy(emotion = em) }
                                else onUpdateCharacter { it.copy(emotion = em) }
                            },
                            label = { Text(em.label) }
                        )
                    }
                }

                // Independent Eye, Eyebrow, and Head Controls
                RigCompactSlider("Eye Blink: ${(curBlink * 100).roundToInt()}%", curBlink, 0f..1f) { v ->
                    if (selectedSprite != null) onUpdateSprite { it.copy(eyeBlink = v) }
                    else onUpdateCharacter { it.copy(eyeBlink = v) }
                }
                RigCompactSlider("Eye Gaze X: ${String.format("%.2f", curGazeX)}", curGazeX, -1f..1f) { v ->
                    if (selectedSprite != null) onUpdateSprite { it.copy(eyeGazeX = v) }
                    else onUpdateCharacter { it.copy(eyeGazeX = v) }
                }
                RigCompactSlider("Eye Gaze Y: ${String.format("%.2f", curGazeY)}", curGazeY, -1f..1f) { v ->
                    if (selectedSprite != null) onUpdateSprite { it.copy(eyeGazeY = v) }
                    else onUpdateCharacter { it.copy(eyeGazeY = v) }
                }
                RigCompactSlider("Eyebrow Raise: ${String.format("%.2f", curBrowRaise)}", curBrowRaise, -0.5f..1f) { v ->
                    if (selectedSprite != null) onUpdateSprite { it.copy(eyebrowRaise = v) }
                    else onUpdateCharacter { it.copy(eyebrowRaise = v) }
                }
                RigCompactSlider("Eyebrow Tilt: ${curBrowTilt.roundToInt()}°", curBrowTilt, -25f..25f) { v ->
                    if (selectedSprite != null) onUpdateSprite { it.copy(eyebrowTiltDeg = v) }
                    else onUpdateCharacter { it.copy(eyebrowTiltDeg = v) }
                }
                RigCompactSlider("Head Tilt: ${curHeadTilt.roundToInt()}°", curHeadTilt, -20f..20f) { v ->
                    if (selectedSprite != null) onUpdateSprite { it.copy(headTiltDeg = v) }
                    else onUpdateCharacter { it.copy(headTiltDeg = v) }
                }
            }
        }
    }
}

@Composable
private fun RigCompactSlider(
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
            color = TextSecondary,
            modifier = Modifier.width(126.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = CyanSecondary, activeTrackColor = CyanSecondary),
            modifier = Modifier.weight(1f).height(28.dp)
        )
    }
}
