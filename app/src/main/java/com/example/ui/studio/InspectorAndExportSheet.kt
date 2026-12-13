package com.example.ui.studio

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.StudioSettings
import com.example.engine.ExportResult
import com.example.model.AspectRatioMode
import com.example.model.BoneAttachmentTarget
import com.example.model.CameraShakePreset
import com.example.model.CharacterEmotion
import com.example.model.CharacterLayer
import com.example.model.CharacterPose
import com.example.model.ChromaHandPose
import com.example.model.ChromaKeyConfig
import com.example.model.ColorGradingConfig
import com.example.model.ExportFormat
import com.example.model.ExportResolutionPreset
import com.example.model.ParentLinkConfig
import com.example.model.PropLayer
import com.example.model.ShapeLayer
import com.example.model.SpriteCharacterLayer
import com.example.model.StudioProject
import com.example.model.TextTrackType
import com.example.model.VideoLayer
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextSecondary

@Composable
fun LayerMotionInspectorDialog(
    project: StudioProject? = null,
    projectDurationSec: Float,
    spriteCharacter: SpriteCharacterLayer?,
    character: CharacterLayer?,
    video: VideoLayer?,
    shape: ShapeLayer?,
    prop: PropLayer?,
    onUpdateSpriteCharacter: ((SpriteCharacterLayer) -> SpriteCharacterLayer) -> Unit,
    onUpdateCharacter: ((CharacterLayer) -> CharacterLayer) -> Unit,
    onUpdateVideo: ((VideoLayer) -> VideoLayer) -> Unit,
    onUpdateShape: ((ShapeLayer) -> ShapeLayer) -> Unit,
    onUpdateProp: ((PropLayer) -> PropLayer) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = spriteCharacter?.name ?: character?.name ?: video?.name ?: shape?.name ?: prop?.name ?: "Layer Inspector",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (spriteCharacter != null) {
                    Text(
                        "Visible Timing: ${String.format("%.1fs", spriteCharacter.startTimeSec)} -> ${String.format("%.1fs", spriteCharacter.endTimeSec)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldSuccess
                    )
                    Slider(
                        value = spriteCharacter.startTimeSec,
                        onValueChange = { s ->
                            onUpdateSpriteCharacter { it.copy(startTimeSec = s.coerceAtMost(it.endTimeSec - 0.5f).coerceAtLeast(0f)) }
                        },
                        valueRange = 0f..(projectDurationSec - 0.5f).coerceAtLeast(0.5f)
                    )
                    Slider(
                        value = spriteCharacter.endTimeSec,
                        onValueChange = { e ->
                            onUpdateSpriteCharacter { it.copy(endTimeSec = e.coerceAtLeast(it.startTimeSec + 0.5f)) }
                        },
                        valueRange = 0.5f..projectDurationSec.coerceAtLeast(1f)
                    )
                    Text("Scale: ${String.format("%.2fx", spriteCharacter.scale)}", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = spriteCharacter.scale,
                        onValueChange = { sc -> onUpdateSpriteCharacter { it.copy(scale = sc) } },
                        valueRange = 0.4f..2.5f
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Smooth Motion Easing")
                        Switch(
                            checked = spriteCharacter.smoothMotion,
                            onCheckedChange = { sm -> onUpdateSpriteCharacter { it.copy(smoothMotion = sm) } }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onUpdateSpriteCharacter { it.copy(endX = (it.startX + 0.35f).coerceAtMost(0.9f), pose = CharacterPose.WALK) } },
                            modifier = Modifier.weight(1f)
                        ) { Text("Walk Right") }
                        OutlinedButton(
                            onClick = { onUpdateSpriteCharacter { it.copy(endX = it.startX, endY = it.startY) } },
                            modifier = Modifier.weight(1f)
                        ) { Text("Lock Still") }
                    }
                    Text("Chroma Pose (${spriteCharacter.activityKeyframes.size} keys)", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CharacterPose.entries.forEach { p ->
                            FilterChip(
                                selected = spriteCharacter.pose == p,
                                onClick = { onUpdateSpriteCharacter { it.copy(pose = p) } },
                                label = { Text(p.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onUpdateSpriteCharacter { it.copy(flippedHorizontal = !it.flippedHorizontal) } },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (spriteCharacter.flippedHorizontal) "H-Flip ON" else "H-Flip") }
                        OutlinedButton(
                            onClick = { onUpdateSpriteCharacter { it.copy(flippedVertical = !it.flippedVertical) } },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (spriteCharacter.flippedVertical) "V-Flip ON" else "V-Flip") }
                    }
                    Text("Hand / Prop Variant", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ChromaHandPose.entries.forEach { hp ->
                            FilterChip(
                                selected = spriteCharacter.handPose == hp,
                                onClick = { onUpdateSpriteCharacter { it.copy(handPose = hp) } },
                                label = { Text(hp.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    ParentLinkInspectorSection(
                        project = project,
                        selfId = spriteCharacter.id,
                        parentLink = spriteCharacter.parentLink,
                        allowedTargets = listOf(BoneAttachmentTarget.NONE, BoneAttachmentTarget.VEHICLE_SEAT),
                        onChange = { link -> onUpdateSpriteCharacter { it.copy(parentLink = link) } }
                    )
                } else if (character != null) {
                    Text(
                        "Visible Timing: ${String.format("%.1fs", character.startTimeSec)} -> ${String.format("%.1fs", character.endTimeSec)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanSecondary
                    )
                    Slider(
                        value = character.startTimeSec,
                        onValueChange = { s ->
                            onUpdateCharacter { it.copy(startTimeSec = s.coerceAtMost(it.endTimeSec - 0.5f).coerceAtLeast(0f)) }
                        },
                        valueRange = 0f..(projectDurationSec - 0.5f).coerceAtLeast(0.5f)
                    )
                    Slider(
                        value = character.endTimeSec,
                        onValueChange = { e ->
                            onUpdateCharacter { it.copy(endTimeSec = e.coerceAtLeast(it.startTimeSec + 0.5f)) }
                        },
                        valueRange = 0.5f..projectDurationSec.coerceAtLeast(1f)
                    )

                    Text("Scale: ${String.format("%.2fx", character.scale)}", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = character.scale,
                        onValueChange = { sc -> onUpdateCharacter { it.copy(scale = sc) } },
                        valueRange = 0.4f..2.5f
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Smooth Motion Easing")
                        Switch(
                            checked = character.smoothMotion,
                            onCheckedChange = { sm -> onUpdateCharacter { it.copy(smoothMotion = sm) } }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onUpdateCharacter { it.copy(endX = (it.startX + 0.35f).coerceAtMost(0.9f), pose = CharacterPose.WALK) } },
                            modifier = Modifier.weight(1f)
                        ) { Text("Walk Right") }
                        OutlinedButton(
                            onClick = { onUpdateCharacter { it.copy(endX = it.startX, endY = it.startY) } },
                            modifier = Modifier.weight(1f)
                        ) { Text("Lock Still") }
                    }

                    Text("Emotion", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        CharacterEmotion.entries.take(3).forEach { em ->
                            FilterChip(
                                selected = character.emotion == em,
                                onClick = { onUpdateCharacter { it.copy(emotion = em) } },
                                label = { Text(em.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        CharacterEmotion.entries.drop(3).forEach { em ->
                            FilterChip(
                                selected = character.emotion == em,
                                onClick = { onUpdateCharacter { it.copy(emotion = em) } },
                                label = { Text(em.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CharacterPose.entries.forEach { p ->
                            FilterChip(
                                selected = character.pose == p,
                                onClick = { onUpdateCharacter { it.copy(pose = p) } },
                                label = { Text(p.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onUpdateCharacter { it.copy(flippedHorizontal = !it.flippedHorizontal) } },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (character.flippedHorizontal) "H-Flip ON" else "H-Flip") }
                        OutlinedButton(
                            onClick = { onUpdateCharacter { it.copy(flippedVertical = !it.flippedVertical) } },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (character.flippedVertical) "V-Flip ON" else "V-Flip") }
                    }
                    ParentLinkInspectorSection(
                        project = project,
                        selfId = character.id,
                        parentLink = character.parentLink,
                        allowedTargets = listOf(BoneAttachmentTarget.NONE, BoneAttachmentTarget.VEHICLE_SEAT),
                        onChange = { link -> onUpdateCharacter { it.copy(parentLink = link) } }
                    )
                } else if (shape != null) {
                    Text(
                        "Visible Timing: ${String.format("%.1fs", shape.startTimeSec)} -> ${String.format("%.1fs", shape.endTimeSec)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanSecondary
                    )
                    Slider(
                        value = shape.startTimeSec,
                        onValueChange = { s -> onUpdateShape { it.copy(startTimeSec = s.coerceAtMost(it.endTimeSec - 0.5f).coerceAtLeast(0f)) } },
                        valueRange = 0f..(projectDurationSec - 0.5f).coerceAtLeast(0.5f)
                    )
                    Slider(
                        value = shape.endTimeSec,
                        onValueChange = { e -> onUpdateShape { it.copy(endTimeSec = e.coerceAtLeast(it.startTimeSec + 0.5f)) } },
                        valueRange = 0.5f..projectDurationSec.coerceAtLeast(1f)
                    )
                    Text("Scale: ${String.format("%.2fx", shape.scale)}")
                    Slider(
                        value = shape.scale,
                        onValueChange = { sc -> onUpdateShape { it.copy(scale = sc) } },
                        valueRange = 0.3f..3.0f
                    )
                    Text("Rotation: ${shape.rotationDeg.toInt()} deg")
                    Slider(
                        value = shape.rotationDeg,
                        onValueChange = { rot -> onUpdateShape { it.copy(rotationDeg = rot) } },
                        valueRange = -180f..180f
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Smooth Motion Easing")
                        Switch(
                            checked = shape.smoothMotion,
                            onCheckedChange = { sm -> onUpdateShape { it.copy(smoothMotion = sm) } }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onUpdateShape { it.copy(flippedHorizontal = !it.flippedHorizontal) } },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (shape.flippedHorizontal) "H-Flip ON" else "H-Flip") }
                        OutlinedButton(
                            onClick = { onUpdateShape { it.copy(flippedVertical = !it.flippedVertical) } },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (shape.flippedVertical) "V-Flip ON" else "V-Flip") }
                    }
                } else if (prop != null) {
                    Text(
                        "Visible Timing: ${String.format("%.1fs", prop.startTimeSec)} -> ${String.format("%.1fs", prop.endTimeSec)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberTertiary
                    )
                    Slider(
                        value = prop.startTimeSec,
                        onValueChange = { s -> onUpdateProp { it.copy(startTimeSec = s.coerceAtMost(it.endTimeSec - 0.5f).coerceAtLeast(0f)) } },
                        valueRange = 0f..(projectDurationSec - 0.5f).coerceAtLeast(0.5f)
                    )
                    Slider(
                        value = prop.endTimeSec,
                        onValueChange = { e -> onUpdateProp { it.copy(endTimeSec = e.coerceAtLeast(it.startTimeSec + 0.5f)) } },
                        valueRange = 0.5f..projectDurationSec.coerceAtLeast(1f)
                    )
                    Text("Scale: ${String.format("%.2fx", prop.scale)}")
                    Slider(
                        value = prop.scale,
                        onValueChange = { sc -> onUpdateProp { it.copy(scale = sc) } },
                        valueRange = 0.3f..3.0f
                    )
                    Text("Rotation: ${prop.rotationDeg.toInt()} deg")
                    Slider(
                        value = prop.rotationDeg,
                        onValueChange = { rot -> onUpdateProp { it.copy(rotationDeg = rot) } },
                        valueRange = -180f..180f
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Smooth Motion Easing")
                        Switch(
                            checked = prop.smoothMotion,
                            onCheckedChange = { sm -> onUpdateProp { it.copy(smoothMotion = sm) } }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onUpdateProp { it.copy(flippedHorizontal = !it.flippedHorizontal) } },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (prop.flippedHorizontal) "H-Flip ON" else "H-Flip") }
                        OutlinedButton(
                            onClick = { onUpdateProp { it.copy(flippedVertical = !it.flippedVertical) } },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (prop.flippedVertical) "V-Flip ON" else "V-Flip") }
                    }
                    ParentLinkInspectorSection(
                        project = project,
                        selfId = prop.id,
                        parentLink = prop.parentLink,
                        allowedTargets = BoneAttachmentTarget.entries.filter { it != BoneAttachmentTarget.VEHICLE_SEAT },
                        onChange = { link -> onUpdateProp { it.copy(parentLink = link) } }
                    )
                } else if (video != null) {
                    Text(
                        "Visible Timing: ${String.format("%.1fs", video.startTimeSec)} -> ${String.format("%.1fs", video.endTimeSec)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanSecondary
                    )
                    Slider(
                        value = video.startTimeSec,
                        onValueChange = { s -> onUpdateVideo { it.copy(startTimeSec = s.coerceAtMost(it.endTimeSec - 0.5f).coerceAtLeast(0f)) } },
                        valueRange = 0f..(projectDurationSec - 0.5f).coerceAtLeast(0.5f)
                    )
                    Slider(
                        value = video.endTimeSec,
                        onValueChange = { e -> onUpdateVideo { it.copy(endTimeSec = e.coerceAtLeast(it.startTimeSec + 0.5f)) } },
                        valueRange = 0.5f..projectDurationSec.coerceAtLeast(1f)
                    )
                    Text("Scale: ${String.format("%.2fx", video.scale)}")
                    Slider(
                        value = video.scale,
                        onValueChange = { sc -> onUpdateVideo { it.copy(scale = sc) } },
                        valueRange = 0.3f..3.0f
                    )
                    Text("Speed: ${String.format("%.2fx", video.speed)}")
                    Slider(
                        value = video.speed,
                        onValueChange = { sp -> onUpdateVideo { it.copy(speed = sp) } },
                        valueRange = 0.25f..3.0f
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Smooth Motion Easing")
                        Switch(
                            checked = video.smoothMotion,
                            onCheckedChange = { sm -> onUpdateVideo { it.copy(smoothMotion = sm) } }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Reverse Playback")
                        Switch(
                            checked = video.isReversed,
                            onCheckedChange = { rev -> onUpdateVideo { it.copy(isReversed = rev) } }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onUpdateVideo { it.copy(flippedHorizontal = !it.flippedHorizontal) } },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (video.flippedHorizontal) "H-Flip ON" else "H-Flip") }
                        OutlinedButton(
                            onClick = { onUpdateVideo { it.copy(flippedVertical = !it.flippedVertical) } },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (video.flippedVertical) "V-Flip ON" else "V-Flip") }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
fun TextOverlaySheetContent(
    project: StudioProject,
    onAddTextOverlay: (TextTrackType, String) -> Unit,
    onDeleteTextOverlay: (String) -> Unit,
    onRemoveSceneCut: (String) -> Unit,
    onToggleVisibility: (String) -> Unit = {},
    onToggleLock: (String) -> Unit = {},
    onGenerateAutoCaptions: (String) -> Unit = {},
    onAddRecognizedSpeechCaptions: (String, String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    var selectedType by remember { mutableStateOf(TextTrackType.DIALOGUE_SUBTITLE) }
    var textInput by remember { mutableStateOf("") }
    var captionLang by remember { mutableStateOf("hi-IN") }
    var speechErrorNote by remember { mutableStateOf<String?>(null) }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val matches = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                onAddRecognizedSpeechCaptions(spoken, captionLang)
                speechErrorNote = null
            }
        }
    }

    fun launchDictation() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, captionLang)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, captionLang)
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                if (captionLang == "hi-IN") "हिंदी या English में बोलें..." else "Speak in English or Hindi..."
            )
        }
        runCatching { speechLauncher.launch(intent) }
            .onFailure {
                speechErrorNote = "Device speech recognizer not installed — use Script & Voice Auto-Caption below."
            }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchDictation()
        else speechErrorNote = "Microphone permission needed for live voice-to-caption dictation."
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.TextFields, contentDescription = null, tint = AmberTertiary)
            Spacer(Modifier.width(8.dp))
            Text("Text, Captions & Auto-Subtitles", style = MaterialTheme.typography.headlineSmall, color = Color.White)
        }

        // Auto-Caption Studio (Hindi & English)
        Surface(
            color = StudioSurfaceElevated,
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, CyanSecondary.copy(alpha = 0.55f))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CyanSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Auto-Caption (Hindi & English)", style = MaterialTheme.typography.titleSmall, color = CyanSecondary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = captionLang == "hi-IN",
                        onClick = { captionLang = "hi-IN" },
                        label = { Text("Hindi (हिंदी)") }
                    )
                    FilterChip(
                        selected = captionLang == "en-IN",
                        onClick = { captionLang = "en-IN" },
                        label = { Text("English") }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onGenerateAutoCaptions(captionLang) },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = Color.Black),
                        modifier = Modifier.weight(1f).testTag("auto_caption_script_btn")
                    ) {
                        Text("Auto-Caption Voice", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (granted) launchDictation() else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        modifier = Modifier.weight(1f).testTag("auto_caption_mic_btn")
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Speak Caption", style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (speechErrorNote != null) {
                    Text(speechErrorNote!!, style = MaterialTheme.typography.labelSmall, color = AmberTertiary)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TextTrackType.entries.forEach { t ->
                FilterChip(
                    selected = selectedType == t,
                    onClick = { selectedType = t },
                    label = { Text(t.label.substringBefore(' '), style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = textInput,
                onValueChange = { textInput = it },
                label = { Text("Enter ${selectedType.label}") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("text_overlay_input")
            )
            Button(
                onClick = {
                    if (textInput.isNotBlank()) {
                        onAddTextOverlay(selectedType, textInput)
                        textInput = ""
                    }
                },
                modifier = Modifier.height(52.dp).testTag("add_text_overlay_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Text")
            }
        }

        if (project.textOverlays.isNotEmpty()) {
            Text("Active Text & Caption Clips (${project.textOverlays.size})", style = MaterialTheme.typography.titleSmall, color = CyanSecondary)
            project.textOverlays.forEach { item ->
                Surface(
                    color = StudioSurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder)
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.text, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 2)
                            Text(
                                "${item.trackType.label} • ${String.format("%.1fs", item.startTimeSec)}-${String.format("%.1fs", item.endTimeSec)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        IconButton(onClick = { onToggleVisibility(item.id) }) {
                            Icon(
                                if (item.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "Hide Text",
                                tint = if (item.isVisible) Color.White else TextSecondary
                            )
                        }
                        IconButton(onClick = { onToggleLock(item.id) }) {
                            Icon(
                                if (item.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = "Lock Text",
                                tint = if (item.isLocked) AmberTertiary else TextSecondary
                            )
                        }
                        IconButton(onClick = { onDeleteTextOverlay(item.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Text", tint = CrimsonError)
                        }
                    }
                }
            }
        }

        Text("Background Clips (${project.sceneKeyframes.size})", style = MaterialTheme.typography.titleSmall, color = EmeraldSuccess)
        project.sceneKeyframes.forEach { sc ->
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder)
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(sc.label, style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text(
                            "${String.format("%.1fs", sc.timestampSec)} • ${String.format("%.1fs", sc.durationSec)} dur • ${sc.backgroundMode.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSuccess
                        )
                    }
                    IconButton(onClick = { onToggleVisibility(sc.id) }) {
                        Icon(
                            if (sc.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = "Hide Background",
                            tint = if (sc.isVisible) Color.White else TextSecondary
                        )
                    }
                    IconButton(onClick = { onToggleLock(sc.id) }) {
                        Icon(
                            if (sc.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = "Lock Background",
                            tint = if (sc.isLocked) AmberTertiary else TextSecondary
                        )
                    }
                    if (project.sceneKeyframes.size > 1) {
                        IconButton(onClick = { onRemoveSceneCut(sc.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Scene Cut", tint = CrimsonError)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun MultiFormatExportSheetContent(
    project: StudioProject,
    isExporting: Boolean,
    exportProgress: Float,
    exportStatus: String,
    lastResult: ExportResult?,
    onStartExport: (ExportFormat, AspectRatioMode, ExportResolutionPreset, Int) -> Unit
) {
    val context = LocalContext.current
    var selectedFormat by remember { mutableStateOf(ExportFormat.MP4_H264_AAC) }
    var selectedAspect by remember(project.id) { mutableStateOf(project.aspectRatio) }
    var selectedResolution by remember { mutableStateOf(ExportResolutionPreset.FHD_1080P) }
    var selectedFps by remember(project.id) { mutableIntStateOf(project.fps.coerceIn(24, 60)) }

    val scale = selectedResolution.shortEdgePx.toFloat() / minOf(selectedAspect.widthPx, selectedAspect.heightPx).coerceAtLeast(1)
    val previewW = (((selectedAspect.widthPx * scale).toInt() + 8) / 16 * 16).coerceAtLeast(256)
    val previewH = (((selectedAspect.heightPx * scale).toInt() + 8) / 16 * 16).coerceAtLeast(256)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.MovieCreation, contentDescription = null, tint = CoralPrimary)
            Spacer(Modifier.width(8.dp))
            Text("Hardware Export Studio", style = MaterialTheme.typography.headlineSmall, color = Color.White)
        }
        Text(
            "Output: ${previewW}×${previewH} (${selectedAspect.shortLabel}) • ${selectedFps} FPS • Duration: ${String.format("%.1fs", project.durationSec)}",
            style = MaterialTheme.typography.labelMedium,
            color = CyanSecondary
        )

        // Screen Size / Aspect Ratio selector right inside Export!
        Text("Screen Size / Aspect Ratio", style = MaterialTheme.typography.titleSmall, color = Color.White)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AspectRatioMode.entries.forEach { ratio ->
                FilterChip(
                    selected = selectedAspect == ratio,
                    onClick = { if (!isExporting) selectedAspect = ratio },
                    label = { Text(ratio.shortLabel) }
                )
            }
        }

        // Resolution & FPS
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExportResolutionPreset.entries.forEach { res ->
                FilterChip(
                    selected = selectedResolution == res,
                    onClick = { if (!isExporting) selectedResolution = res },
                    label = { Text(res.label) }
                )
            }
            listOf(24, 30, 60).forEach { fpsOpt ->
                FilterChip(
                    selected = selectedFps == fpsOpt,
                    onClick = { if (!isExporting) selectedFps = fpsOpt },
                    label = { Text("${fpsOpt}fps") }
                )
            }
        }

        ExportFormat.entries.forEach { fmt ->
            val selected = selectedFormat == fmt
            Surface(
                color = if (selected) CoralPrimary.copy(alpha = 0.16f) else StudioSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) CoralPrimary else StudioBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isExporting) { selectedFormat = fmt }
                    .testTag("export_format_${fmt.name}")
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (selected) Icons.Default.CheckCircle else Icons.Default.MovieCreation,
                        contentDescription = null,
                        tint = if (selected) CoralPrimary else TextSecondary
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(fmt.title, style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text(fmt.description, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }
        }

        if (isExporting || exportStatus.isNotBlank()) {
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, CyanSecondary.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(exportStatus, style = MaterialTheme.typography.labelMedium, color = Color.White)
                    LinearProgressIndicator(
                        progress = { exportProgress },
                        color = EmeraldSuccess,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Button(
            onClick = { onStartExport(selectedFormat, selectedAspect, selectedResolution, selectedFps) },
            enabled = !isExporting,
            colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("start_export_btn")
        ) {
            Text(if (isExporting) "Rendering ${ (exportProgress * 100).toInt() }%..." else "Export ${selectedFormat.extension.uppercase()} (${selectedResolution.label.substringBefore(' ')})")
        }

        if (lastResult != null && !isExporting) {
            OutlinedButton(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = lastResult.format.mimeType
                        putExtra(Intent.EXTRA_STREAM, lastResult.shareUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share ${lastResult.fileName}"))
                },
                modifier = Modifier.fillMaxWidth().testTag("share_export_btn")
            ) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Share to VN / CapCut / Reels / YouTube")
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun ProjectsManagerSheetContent(
    currentProject: StudioProject,
    savedProjects: List<StudioProject>,
    onRenameCurrent: (String) -> Unit,
    onCreateNew: () -> Unit,
    onLoadProject: (StudioProject) -> Unit,
    onDeleteProject: (String) -> Unit
) {
    var titleInput by remember(currentProject.id) { mutableStateOf(currentProject.title) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = CyanSecondary)
            Spacer(Modifier.width(8.dp))
            Text("Offline Projects (Auto-Saved)", style = MaterialTheme.typography.headlineSmall, color = Color.White)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = titleInput,
                onValueChange = {
                    titleInput = it
                    onRenameCurrent(it)
                },
                label = { Text("Current Project Name") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = onCreateNew) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("New")
            }
        }

        savedProjects.forEach { proj ->
            val isCurrent = proj.id == currentProject.id
            Surface(
                color = if (isCurrent) EmeraldSuccess.copy(alpha = 0.14f) else StudioSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, if (isCurrent) EmeraldSuccess else StudioBorder),
                modifier = Modifier.fillMaxWidth().clickable { onLoadProject(proj) }
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(proj.title, style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text(
                            "${proj.aspectRatio.shortLabel} • ${proj.durationSec.toInt()}s • ${proj.spriteCharacters.size + proj.characters.size} Chars • ${proj.shapes.size + proj.props.size} Shapes/Props",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = { onDeleteProject(proj.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Project", tint = CrimsonError)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ParentLinkInspectorSection(
    project: StudioProject?,
    selfId: String,
    parentLink: ParentLinkConfig,
    allowedTargets: List<BoneAttachmentTarget>,
    onChange: (ParentLinkConfig) -> Unit
) {
    if (project == null) return
    val candidates = remember(project, selfId, allowedTargets) {
        if (BoneAttachmentTarget.VEHICLE_SEAT in allowedTargets) {
            project.props.filter { it.id != selfId }.map { it.id to it.name }
        } else {
            (project.spriteCharacters.map { it.id to it.name } + project.characters.map { it.id to it.name })
                .filter { it.first != selfId }
        }
    }
    if (candidates.isEmpty()) return

    HorizontalDivider(color = StudioBorder)
    Text("Parent Link", style = MaterialTheme.typography.labelMedium, color = CyanSecondary)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        FilterChip(
            selected = parentLink.parentLayerId == null,
            onClick = { onChange(ParentLinkConfig()) },
            label = { Text("None", style = MaterialTheme.typography.labelSmall) }
        )
        candidates.forEach { (cid, cname) ->
            FilterChip(
                selected = parentLink.parentLayerId == cid,
                onClick = {
                    val defTarget = allowedTargets.firstOrNull { it != BoneAttachmentTarget.NONE } ?: BoneAttachmentTarget.NONE
                    onChange(parentLink.copy(parentLayerId = cid, targetBone = if (parentLink.targetBone == BoneAttachmentTarget.NONE) defTarget else parentLink.targetBone))
                },
                label = { Text(cname.take(14), style = MaterialTheme.typography.labelSmall) }
            )
        }
    }
    if (parentLink.parentLayerId != null) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            allowedTargets.filter { it != BoneAttachmentTarget.NONE }.forEach { tgt ->
                FilterChip(
                    selected = parentLink.targetBone == tgt,
                    onClick = { onChange(parentLink.copy(targetBone = tgt)) },
                    label = { Text(tgt.label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        Text("Link Offset X ${(parentLink.offsetXNorm * 100).toInt()}% / Y ${(parentLink.offsetYNorm * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
        Slider(
            value = parentLink.offsetXNorm,
            onValueChange = { onChange(parentLink.copy(offsetXNorm = it)) },
            valueRange = -0.25f..0.25f
        )
        Slider(
            value = parentLink.offsetYNorm,
            onValueChange = { onChange(parentLink.copy(offsetYNorm = it)) },
            valueRange = -0.25f..0.25f
        )
    }
}

@Composable
fun ProjectFxAndSettingsDialog(
    project: StudioProject,
    studioSettings: StudioSettings,
    onUpdateChromaKey: (ChromaKeyConfig) -> Unit,
    onUpdateColorGrading: (ColorGradingConfig) -> Unit,
    onUpdateCameraShake: (CameraShakePreset) -> Unit,
    onToggleOnionSkin: () -> Unit,
    onSetAutoDuckingDefault: (Boolean) -> Unit,
    onSetMagnetSnapDefault: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val ck = project.chromaKeyConfig
    val cg = project.colorGrading
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Tune, contentDescription = null, tint = CyanSecondary)
                Text("Stage FX & Studio Settings", style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Onion Skin Ghost Frames", style = MaterialTheme.typography.labelLarge)
                    Switch(
                        checked = project.onionSkinEnabled,
                        onCheckedChange = { onToggleOnionSkin() },
                        modifier = Modifier.testTag("fx_onion_skin_switch")
                    )
                }

                HorizontalDivider(color = StudioBorder)
                Text("Camera Shake", style = MaterialTheme.typography.labelLarge, color = AmberTertiary)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CameraShakePreset.entries.forEach { preset ->
                        FilterChip(
                            selected = project.cameraShakePreset == preset,
                            onClick = { onUpdateCameraShake(preset) },
                            label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                HorizontalDivider(color = StudioBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Stage Chroma Key", style = MaterialTheme.typography.labelLarge, color = EmeraldSuccess)
                    Switch(
                        checked = ck.enabled,
                        onCheckedChange = { onUpdateChromaKey(ck.copy(enabled = it)) }
                    )
                }
                if (ck.enabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = ck.keyGreen,
                            onClick = { onUpdateChromaKey(ck.copy(keyGreen = true)) },
                            label = { Text("Green Screen") }
                        )
                        FilterChip(
                            selected = !ck.keyGreen,
                            onClick = { onUpdateChromaKey(ck.copy(keyGreen = false)) },
                            label = { Text("Blue Screen") }
                        )
                    }
                    Text("Key Tolerance ${(ck.threshold * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = ck.threshold,
                        onValueChange = { onUpdateChromaKey(ck.copy(threshold = it)) },
                        valueRange = 0.05f..0.60f
                    )
                    Text("Edge Smoothness ${(ck.smoothness * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = ck.smoothness,
                        onValueChange = { onUpdateChromaKey(ck.copy(smoothness = it)) },
                        valueRange = 0.02f..0.35f
                    )
                }

                HorizontalDivider(color = StudioBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Color Grading", style = MaterialTheme.typography.labelLarge, color = CoralPrimary)
                    TextButton(onClick = { onUpdateColorGrading(ColorGradingConfig()) }) {
                        Text("Reset")
                    }
                }
                Text("Brightness ${String.format("%.2f", cg.brightness)}", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = cg.brightness,
                    onValueChange = { onUpdateColorGrading(cg.copy(brightness = it)) },
                    valueRange = -0.5f..0.5f
                )
                Text("Contrast ${String.format("%.2fx", cg.contrast)}", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = cg.contrast,
                    onValueChange = { onUpdateColorGrading(cg.copy(contrast = it)) },
                    valueRange = 0.5f..1.8f
                )
                Text("Saturation ${String.format("%.2fx", cg.saturation)}", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = cg.saturation,
                    onValueChange = { onUpdateColorGrading(cg.copy(saturation = it)) },
                    valueRange = 0f..2.0f
                )

                HorizontalDivider(color = StudioBorder)
                Text("Timeline & Audio Defaults", style = MaterialTheme.typography.labelLarge, color = CyanSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Auto-Duck BGM under Voice", style = MaterialTheme.typography.labelMedium)
                    Switch(
                        checked = studioSettings.autoDuckingDefault,
                        onCheckedChange = onSetAutoDuckingDefault
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Magnetic Snap Default", style = MaterialTheme.typography.labelMedium)
                    Switch(
                        checked = studioSettings.magnetSnapDefault,
                        onCheckedChange = onSetMagnetSnapDefault
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        }
    )
}
