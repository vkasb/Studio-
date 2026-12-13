package com.example.ui.studio

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.StudioSettings
import com.example.model.StudioProject
import com.example.model.VoiceChangerPreset
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextSecondary

@Composable
fun AudioAndTtsSheetContent(
    project: StudioProject,
    studioSettings: StudioSettings,
    ttsStatus: String,
    isSynthesizing: Boolean,
    isRecordingMic: Boolean,
    micRecordSec: Float,
    isChangingVoice: Boolean,
    onStartMicRecording: () -> Unit,
    onStopMicRecording: () -> Unit,
    onApplyVoicePreset: (String, VoiceChangerPreset) -> Unit,
    onGenerateAutoCaptions: (String) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onScriptChange: (String) -> Unit,
    onSetOfflineParams: (Float, Float) -> Unit,
    onSetTtsLanguage: (String) -> Unit,
    onSpeakOfflinePreview: () -> Unit,
    onSynthesizeToTimeline: () -> Unit,
    onImportLocalAudio: (Uri, Boolean) -> Unit,
    onVolumeChange: (Boolean, Float) -> Unit,
    onUpdateAudioFadeAndDucking: (String, Float, Float, Boolean) -> Unit,
    onRemoveAudioTrack: (String) -> Unit
) {
    val context = LocalContext.current
    var importAsBgm by remember { mutableStateOf(false) }
    var micPermissionMsg by remember { mutableStateOf<String?>(null) }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportLocalAudio(uri, importAsBgm)
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionMsg = null
            onStartMicRecording()
        } else {
            micPermissionMsg = "Microphone permission required"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Audio, Voice Changer & Offline Speech", style = MaterialTheme.typography.headlineSmall, color = Color.White)
        Text(ttsStatus, style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)

        // Mic Recorder Card
        Surface(
            color = if (isRecordingMic) CrimsonError.copy(alpha = 0.14f) else StudioSurfaceElevated,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, if (isRecordingMic) CrimsonError else CyanSecondary.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (isRecordingMic) CrimsonError else CyanSecondary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (isRecordingMic) Icons.Default.GraphicEq else Icons.Default.Mic,
                                contentDescription = null,
                                tint = if (isRecordingMic) Color.White else CyanSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (isRecordingMic) "Recording (${String.format("%.1fs", micRecordSec)})" else "Record Mic Voice",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Button(
                        onClick = {
                            if (isRecordingMic) {
                                onStopMicRecording()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    micPermissionMsg = null
                                    onStartMicRecording()
                                } else {
                                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRecordingMic) CrimsonError else Color(0xFF00D67D),
                            contentColor = if (isRecordingMic) Color.White else Color.Black
                        ),
                        modifier = Modifier.testTag("mic_record_toggle_btn")
                    ) {
                        Icon(if (isRecordingMic) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isRecordingMic) "Stop" else "Record")
                    }
                }
                if (micPermissionMsg != null) {
                    Text(micPermissionMsg!!, style = MaterialTheme.typography.labelSmall, color = AmberTertiary)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onGenerateAutoCaptions("hi-IN") },
                        modifier = Modifier.weight(1f).testTag("audio_autocaption_hi_btn")
                    ) {
                        Text("Caption (हिंदी)", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = { onGenerateAutoCaptions("en-IN") },
                        modifier = Modifier.weight(1f).testTag("audio_autocaption_en_btn")
                    ) {
                        Text("Caption (English)", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Offline Android TTS Card (Hindi / English + Speed / Pitch)
        Surface(
            color = StudioSurfaceElevated,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, StudioBorder)
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = studioSettings.ttsLanguageTag.startsWith("hi", true),
                        onClick = { onSetTtsLanguage("hi-IN") },
                        label = { Text("Hindi (hi-IN)") },
                        modifier = Modifier.weight(1f).testTag("tts_lang_hi")
                    )
                    FilterChip(
                        selected = !studioSettings.ttsLanguageTag.startsWith("hi", true),
                        onClick = { onSetTtsLanguage("en-IN") },
                        label = { Text("English (en-IN)") },
                        modifier = Modifier.weight(1f).testTag("tts_lang_en")
                    )
                }
                Text(
                    "Speed: ${String.format("%.2fx", studioSettings.offlineTtsSpeechRate)} • Pitch: ${String.format("%.2f", studioSettings.offlineTtsPitch)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
                Slider(
                    value = studioSettings.offlineTtsSpeechRate,
                    onValueChange = { onSetOfflineParams(it, studioSettings.offlineTtsPitch) },
                    valueRange = 0.6f..1.8f
                )
                Slider(
                    value = studioSettings.offlineTtsPitch,
                    onValueChange = { onSetOfflineParams(studioSettings.offlineTtsSpeechRate, it) },
                    valueRange = 0.6f..1.6f
                )
            }
        }

        OutlinedTextField(
            value = project.scriptText,
            onValueChange = onScriptChange,
            label = { Text("Dialogue Script (Hindi / English)") },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth().testTag("tts_script_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onSpeakOfflinePreview,
                modifier = Modifier.weight(1f).testTag("tts_speak_preview_btn")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Speak")
            }
            Button(
                onClick = onSynthesizeToTimeline,
                enabled = !isSynthesizing,
                colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary, contentColor = Color.Black),
                modifier = Modifier.weight(1.3f).testTag("tts_generate_timeline_btn")
            ) {
                if (isSynthesizing) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.Black, strokeWidth = 2.dp)
                } else {
                    Text("Generate & Lip-Sync")
                }
            }
        }

        // Local Audio Importer & Mixer
        Text("Audio Mixer & Voice Changer", style = MaterialTheme.typography.titleSmall, color = AmberTertiary)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    importAsBgm = false
                    audioPicker.launch(arrayOf("audio/*"))
                },
                modifier = Modifier.weight(1f).testTag("upload_voiceover_btn")
            ) {
                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Voice File")
            }
            OutlinedButton(
                onClick = {
                    importAsBgm = true
                    audioPicker.launch(arrayOf("audio/*"))
                },
                modifier = Modifier.weight(1f).testTag("upload_bgm_btn")
            ) {
                Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Music / BGM")
            }
        }

        project.audioTracks.forEach { track ->
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (track.isLocked) AmberTertiary else StudioBorder)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (track.isBgm) Icons.Default.MusicNote else Icons.Default.Mic,
                            contentDescription = null,
                            tint = if (track.isBgm) AmberTertiary else CyanSecondary
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text(
                                "${track.sourceType.label} • ${track.voicePreset.label} • ${(track.volume * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        IconButton(onClick = { onToggleVisibility(track.id) }) {
                            Icon(
                                if (track.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "Mute / Hide Audio",
                                tint = if (track.isVisible) Color.White else TextSecondary
                            )
                        }
                        IconButton(onClick = { onToggleLock(track.id) }) {
                            Icon(
                                if (track.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = "Lock Audio",
                                tint = if (track.isLocked) AmberTertiary else TextSecondary
                            )
                        }
                        IconButton(onClick = { onRemoveAudioTrack(track.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove Audio", tint = CrimsonError)
                        }
                    }

                    Slider(
                        value = track.volume,
                        onValueChange = { onVolumeChange(track.isBgm, it) },
                        valueRange = 0f..1.2f
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Fade In: ${String.format("%.1fs", track.fadeInSec)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Slider(
                                value = track.fadeInSec,
                                onValueChange = { onUpdateAudioFadeAndDucking(track.id, it, track.fadeOutSec, track.autoDuckingEnabled) },
                                valueRange = 0f..3f
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Fade Out: ${String.format("%.1fs", track.fadeOutSec)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Slider(
                                value = track.fadeOutSec,
                                onValueChange = { onUpdateAudioFadeAndDucking(track.id, track.fadeInSec, it, track.autoDuckingEnabled) },
                                valueRange = 0f..3f
                            )
                        }
                    }

                    if (track.isBgm) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Auto-Duck under Voice", style = MaterialTheme.typography.labelMedium, color = CyanSecondary)
                            Switch(
                                checked = track.autoDuckingEnabled,
                                onCheckedChange = { duck ->
                                    onUpdateAudioFadeAndDucking(track.id, track.fadeInSec, track.fadeOutSec, duck)
                                },
                                modifier = Modifier.testTag("bgm_autoduck_switch_${track.id}")
                            )
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (isChangingVoice) "Processing..." else "Voice FX:",
                                style = MaterialTheme.typography.labelSmall,
                                color = CoralPrimary
                            )
                            if (isChangingVoice) {
                                Spacer(Modifier.width(6.dp))
                                CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp, color = CoralPrimary)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            VoiceChangerPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = track.voicePreset == preset,
                                    enabled = !isChangingVoice && !track.isLocked,
                                    onClick = { onApplyVoicePreset(track.id, preset) },
                                    label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CoralPrimary.copy(alpha = 0.25f),
                                        selectedLabelColor = CoralPrimary
                                    ),
                                    modifier = Modifier.testTag("voice_preset_${preset.name}")
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}
