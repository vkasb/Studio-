package com.example.ui.studio

import android.content.Intent
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.ExportResult
import com.example.model.CharacterEmotion
import com.example.model.CharacterLayer
import com.example.model.CharacterPose
import com.example.model.ChromaHandPose
import com.example.model.ExportFormat
import com.example.model.PropLayer
import com.example.model.ShapeLayer
import com.example.model.SpriteCharacterLayer
import com.example.model.StudioProject
import com.example.model.TextTrackType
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
    projectDurationSec: Float,
    spriteCharacter: SpriteCharacterLayer?,
    character: CharacterLayer?,
    shape: ShapeLayer?,
    prop: PropLayer?,
    onUpdateSpriteCharacter: ((SpriteCharacterLayer) -> SpriteCharacterLayer) -> Unit,
    onUpdateCharacter: ((CharacterLayer) -> CharacterLayer) -> Unit,
    onUpdateShape: ((ShapeLayer) -> ShapeLayer) -> Unit,
    onUpdateProp: ((PropLayer) -> PropLayer) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = spriteCharacter?.name ?: character?.name ?: shape?.name ?: prop?.name ?: "Layer Inspector",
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
                    Text("Chroma Pose (${spriteCharacter.activityKeyframes.size} recorded keyframes)", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        CharacterPose.entries.take(4).forEach { p ->
                            FilterChip(
                                selected = spriteCharacter.pose == p,
                                onClick = { onUpdateSpriteCharacter { it.copy(pose = p) } },
                                label = { Text(p.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Text("Hand / Prop Variant", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ChromaHandPose.entries.take(3).forEach { hp ->
                            FilterChip(
                                selected = spriteCharacter.handPose == hp,
                                onClick = { onUpdateSpriteCharacter { it.copy(handPose = hp) } },
                                label = { Text(hp.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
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

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(CharacterPose.STANDING, CharacterPose.WALK, CharacterPose.SEATED_PADMASANA).forEach { p ->
                            FilterChip(
                                selected = character.pose == p,
                                onClick = { onUpdateCharacter { it.copy(pose = p) } },
                                label = { Text(p.label) }
                            )
                        }
                    }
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
                    OutlinedButton(onClick = { onUpdateShape { it.copy(flippedHorizontal = !it.flippedHorizontal) } }) {
                        Text(if (shape.flippedHorizontal) "Flipped L/R (Reset)" else "Flip Horizontal")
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
                    OutlinedButton(onClick = { onUpdateProp { it.copy(flippedHorizontal = !it.flippedHorizontal) } }) {
                        Text(if (prop.flippedHorizontal) "Flipped L/R (Reset)" else "Flip Horizontal")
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
    onRemoveSceneCut: (String) -> Unit
) {
    var selectedType by remember { mutableStateOf(TextTrackType.DIALOGUE_SUBTITLE) }
    var textInput by remember { mutableStateOf("") }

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
            Text("Text Overlays & Scene Cuts", style = MaterialTheme.typography.headlineSmall, color = Color.White)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
            Text("Active Text Layers", style = MaterialTheme.typography.titleSmall, color = CyanSecondary)
            project.textOverlays.forEach { item ->
                Surface(
                    color = StudioSurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder)
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.text, style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text("${item.trackType.label} • ${item.startTimeSec.toInt()}s-${item.endTimeSec.toInt()}s", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        IconButton(onClick = { onDeleteTextOverlay(item.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Text", tint = CrimsonError)
                        }
                    }
                }
            }
        }

        Text("Scene Keyframe Cuts (${project.sceneKeyframes.size})", style = MaterialTheme.typography.titleSmall, color = EmeraldSuccess)
        project.sceneKeyframes.forEach { sc ->
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder)
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(sc.label, style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text("@ ${String.format("%.1fs", sc.timestampSec)} • ${sc.backgroundMode.name}", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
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
    onStartExport: (ExportFormat) -> Unit
) {
    val context = LocalContext.current
    var selectedFormat by remember { mutableStateOf(ExportFormat.MP4_H264_AAC) }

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
            "Resolution: ${project.aspectRatio.widthPx}x${project.aspectRatio.heightPx} @ 30 FPS • Duration: ${project.durationSec.toInt()}s",
            style = MaterialTheme.typography.labelMedium,
            color = CyanSecondary
        )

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
            onClick = { onStartExport(selectedFormat) },
            enabled = !isExporting,
            colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("start_export_btn")
        ) {
            Text(if (isExporting) "Rendering ${ (exportProgress * 100).toInt() }%..." else "Export ${selectedFormat.extension.uppercase()}")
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
                    if (!isCurrent) {
                        IconButton(onClick = { onDeleteProject(proj.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Project", tint = CrimsonError)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
