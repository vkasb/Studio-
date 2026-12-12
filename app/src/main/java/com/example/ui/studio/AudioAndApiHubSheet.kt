package com.example.ui.studio

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.StudioApiSettings
import com.example.model.CustomApiConnection
import com.example.model.StudioProject
import com.example.model.TtsEngineMode
import com.example.model.VoiceChangerPreset
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextSecondary
import java.util.UUID

@Composable
fun AudioAndTtsSheetContent(
    project: StudioProject,
    apiSettings: StudioApiSettings,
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
    onSelectEngine: (TtsEngineMode) -> Unit,
    onSetOfflineParams: (Float, Float) -> Unit,
    onSpeakOfflinePreview: () -> Unit,
    onGenerateScriptWithGemini: (String) -> Unit,
    onSynthesizeToTimeline: () -> Unit,
    onImportLocalAudio: (Uri, Boolean) -> Unit,
    onVolumeChange: (Boolean, Float) -> Unit,
    onRemoveAudioTrack: (String) -> Unit,
    onOpenApiHub: () -> Unit,
    onOpenOnlineAudio: () -> Unit
) {
    val context = LocalContext.current
    var aiTopic by remember { mutableStateOf("") }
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
            micPermissionMsg = "Microphone permission is required to record voice."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Voice Recorder, Voice Changer & TTS", style = MaterialTheme.typography.headlineSmall, color = Color.White)
        Text(ttsStatus, style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)

        // 0. Live Mic Voice Recorder Card (Drives character lip-sync, eye-blinks & hand gestures live!)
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
                        Column {
                            Text(
                                text = if (isRecordingMic) "Recording Live (${String.format("%.1fs", micRecordSec)})" else "Record Character Voice",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Characters lip-sync, blink eyes & gesture with your voice",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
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
                        Icon(
                            if (isRecordingMic) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (isRecordingMic) "Stop" else "Record")
                    }
                }
                if (micPermissionMsg != null) {
                    Text(micPermissionMsg!!, style = MaterialTheme.typography.labelSmall, color = AmberTertiary)
                }

                // Quick Auto-Caption from Voice/Script in Hindi or English
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onGenerateAutoCaptions("hi-IN") },
                        modifier = Modifier.weight(1f).testTag("audio_autocaption_hi_btn")
                    ) {
                        Text("Auto-Caption (हिंदी)", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = { onGenerateAutoCaptions("en-IN") },
                        modifier = Modifier.weight(1f).testTag("audio_autocaption_en_btn")
                    ) {
                        Text("Auto-Caption (English)", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // 1. Engine Selector (Offline Android Engine + Gemini API + Google Cloud TTS + Custom API)
        Text("Select TTS Voice Engine", style = MaterialTheme.typography.titleSmall, color = CyanSecondary)
        TtsEngineMode.entries.forEach { mode ->
            val selected = apiSettings.activeTtsEngine == mode
            Surface(
                color = if (selected) CoralPrimary.copy(alpha = 0.16f) else StudioSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (selected) CoralPrimary else StudioBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectEngine(mode) }
                    .testTag("tts_engine_${mode.name}")
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (selected) Icons.Default.CheckCircle else Icons.Default.Mic,
                        contentDescription = null,
                        tint = if (selected) CoralPrimary else TextSecondary
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mode.label, style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text(mode.subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    if (mode != TtsEngineMode.DEVICE_OFFLINE) {
                        val hasKey = when (mode) {
                            TtsEngineMode.GEMINI_API -> apiSettings.geminiApiKey.isNotBlank()
                            TtsEngineMode.GOOGLE_CLOUD_TTS -> apiSettings.googleCloudTtsKey.isNotBlank()
                            TtsEngineMode.CUSTOM_API -> apiSettings.customConnections.isNotEmpty()
                            else -> true
                        }
                        if (!hasKey) {
                            OutlinedButton(
                                onClick = onOpenApiHub,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text("Add Key", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // Offline TTS Pitch & Rate
        if (apiSettings.activeTtsEngine == TtsEngineMode.DEVICE_OFFLINE) {
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, StudioBorder)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        "Offline Speed: ${String.format("%.2fx", apiSettings.offlineTtsSpeechRate)} • Pitch: ${String.format("%.2f", apiSettings.offlineTtsPitch)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                    Slider(
                        value = apiSettings.offlineTtsSpeechRate,
                        onValueChange = { onSetOfflineParams(it, apiSettings.offlineTtsPitch) },
                        valueRange = 0.6f..1.8f
                    )
                    Slider(
                        value = apiSettings.offlineTtsPitch,
                        onValueChange = { onSetOfflineParams(apiSettings.offlineTtsSpeechRate, it) },
                        valueRange = 0.6f..1.6f
                    )
                }
            }
        }

        // 2. Optional Gemini AI Script Generator (when Gemini key is pasted)
        if (apiSettings.geminiApiKey.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = aiTopic,
                    onValueChange = { aiTopic = it },
                    placeholder = { Text("Topic for Gemini Hindi script...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { if (aiTopic.isNotBlank()) onGenerateScriptWithGemini(aiTopic) },
                    enabled = !isSynthesizing,
                    colors = ButtonDefaults.buttonColors(containerColor = CyanSecondary, contentColor = Color.Black)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Write")
                }
            }
        }

        // 3. Unlimited Hindi/English Script Box
        OutlinedTextField(
            value = project.scriptText,
            onValueChange = onScriptChange,
            label = { Text("Unlimited Hindi / English Script (Auto-Chunked)") },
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
                Text("Speak Offline")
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

        // 4. Dual Track Mixer (Voiceover + BGM) & Voice Changer FX
        Text("Dual Track Mixer & Voice Changer", style = MaterialTheme.typography.titleSmall, color = AmberTertiary)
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
                Text("Upload Voice")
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
                Text("Upload BGM")
            }
            OutlinedButton(
                onClick = onOpenOnlineAudio,
                modifier = Modifier.weight(1f).testTag("find_online_bgm_btn")
            ) {
                Text("Free BGM")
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
                                "${track.sourceType.label} • ${track.voicePreset.label} • Vol ${(track.volume * 100).toInt()}%",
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
                    if (!track.isBgm) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (isChangingVoice) "Processing FX..." else "Voice Changer:",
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

@Composable
fun ApiKeysHubSheetContent(
    apiSettings: StudioApiSettings,
    apiTestStatus: String?,
    onSaveGeminiKey: (String) -> Unit,
    onTestGeminiKey: (String) -> Unit,
    onSetGeminiVoice: (String) -> Unit,
    onSaveGoogleCloudKey: (String) -> Unit,
    onSetGoogleCloudVoice: (String) -> Unit,
    onAddCustomConnection: (CustomApiConnection) -> Unit,
    onSelectCustomConnection: (String) -> Unit,
    onDeleteCustomConnection: (String) -> Unit
) {
    var geminiInput by remember(apiSettings.geminiApiKey) { mutableStateOf(apiSettings.geminiApiKey) }
    var gcloudInput by remember(apiSettings.googleCloudTtsKey) { mutableStateOf(apiSettings.googleCloudTtsKey) }
    var showKeys by remember { mutableStateOf(false) }

    var customName by remember { mutableStateOf("") }
    var customUrl by remember { mutableStateOf("https://") }
    var customKey by remember { mutableStateOf("") }
    var customHeader by remember { mutableStateOf("Authorization") }
    var customPrefix by remember { mutableStateOf("Bearer ") }
    var customVoiceModel by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Key, contentDescription = null, tint = CyanSecondary)
            Spacer(Modifier.width(8.dp))
            Text("API Keys & External Connectors", style = MaterialTheme.typography.headlineSmall, color = Color.White)
        }
        Text(
            "Paste your Gemini API key for Google TTS & AI scripts, or paste any other REST API key to connect & use it. App also works 100% offline using built-in Android TTS.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )

        if (!apiTestStatus.isNullOrBlank()) {
            Surface(
                color = CyanSecondary.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, CyanSecondary)
            ) {
                Text(
                    text = apiTestStatus,
                    style = MaterialTheme.typography.labelMedium,
                    color = CyanSecondary,
                    modifier = Modifier.fillMaxWidth().padding(10.dp)
                )
            }
        }

        FilterChip(
            selected = showKeys,
            onClick = { showKeys = !showKeys },
            label = { Text(if (showKeys) "Hide Pasted Keys" else "Show Pasted Keys") }
        )

        // 1. Gemini API Key Card
        Surface(
            color = StudioSurfaceElevated,
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("1. Google Gemini API Key (Gemini Voice TTS + Scripts)", style = MaterialTheme.typography.titleSmall, color = CoralPrimary)
                OutlinedTextField(
                    value = geminiInput,
                    onValueChange = { geminiInput = it },
                    label = { Text("Paste Gemini API Key (AIza...)") },
                    visualTransformation = if (showKeys) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("gemini_api_key_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Kore", "Puck", "Charon", "Aoede", "Zephyr").forEach { v ->
                        FilterChip(
                            selected = apiSettings.geminiVoiceName == v,
                            onClick = { onSetGeminiVoice(v) },
                            label = { Text(v, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onSaveGeminiKey(geminiInput) },
                        modifier = Modifier.weight(1f).testTag("save_gemini_key_btn")
                    ) { Text("Save Key") }
                    OutlinedButton(
                        onClick = { onTestGeminiKey(geminiInput) },
                        modifier = Modifier.weight(1f).testTag("test_gemini_key_btn")
                    ) { Text("Test & Connect") }
                }
            }
        }

        // 2. Google Cloud TTS Key Card
        Surface(
            color = StudioSurfaceElevated,
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("2. Google Cloud Text-to-Speech Key (Optional)", style = MaterialTheme.typography.titleSmall, color = CyanSecondary)
                OutlinedTextField(
                    value = gcloudInput,
                    onValueChange = { gcloudInput = it },
                    label = { Text("Paste Google Cloud TTS API Key") },
                    visualTransformation = if (showKeys) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("hi-IN-Wavenet-D", "hi-IN-Wavenet-A", "hi-IN-Neural2-A").forEach { v ->
                        FilterChip(
                            selected = apiSettings.googleCloudVoiceName == v,
                            onClick = { onSetGoogleCloudVoice(v) },
                            label = { Text(v.removePrefix("hi-IN-"), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Button(onClick = { onSaveGoogleCloudKey(gcloudInput) }) {
                    Text("Save Google TTS Key")
                }
            }
        }

        // 3. Any Other / Custom API Connector
        Surface(
            color = StudioSurfaceElevated,
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("3. Connect Any Other API Key (ElevenLabs, OpenAI, Custom)", style = MaterialTheme.typography.titleSmall, color = AmberTertiary)
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text("Provider Name (e.g. ElevenLabs / OpenAI)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_api_name_input")
                )
                OutlinedTextField(
                    value = customUrl,
                    onValueChange = { customUrl = it },
                    label = { Text("HTTPS Endpoint URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_api_url_input")
                )
                OutlinedTextField(
                    value = customKey,
                    onValueChange = { customKey = it },
                    label = { Text("Paste API Key") },
                    visualTransformation = if (showKeys) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_api_key_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customHeader,
                        onValueChange = { customHeader = it },
                        label = { Text("Header (e.g. xi-api-key)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customPrefix,
                        onValueChange = { customPrefix = it },
                        label = { Text("Prefix (Bearer / empty)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = customVoiceModel,
                    onValueChange = { customVoiceModel = it },
                    label = { Text("Model or Voice ID (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (customName.isNotBlank() && customUrl.startsWith("https://")) {
                            onAddCustomConnection(
                                CustomApiConnection(
                                    id = "api_${UUID.randomUUID().toString().take(8)}",
                                    name = customName.trim(),
                                    endpointUrl = customUrl.trim(),
                                    apiKey = customKey.trim(),
                                    headerName = customHeader.trim(),
                                    headerPrefix = customPrefix,
                                    modelOrVoiceId = customVoiceModel.trim()
                                )
                            )
                            customName = ""
                            customKey = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberTertiary, contentColor = Color.Black),
                    modifier = Modifier.fillMaxWidth().testTag("connect_custom_api_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Test & Connect Custom API")
                }
            }
        }

        if (apiSettings.customConnections.isNotEmpty()) {
            Text("Connected Custom APIs", style = MaterialTheme.typography.titleSmall, color = Color.White)
            apiSettings.customConnections.forEach { conn ->
                val isActive = apiSettings.activeCustomConnectionId == conn.id
                Surface(
                    color = if (isActive) EmeraldSuccess.copy(alpha = 0.14f) else StudioSurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (isActive) EmeraldSuccess else StudioBorder),
                    modifier = Modifier.fillMaxWidth().clickable { onSelectCustomConnection(conn.id) }
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(conn.name, style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text("${conn.endpointUrl} • ${conn.lastTestStatus}", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                        }
                        IconButton(onClick = { onDeleteCustomConnection(conn.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Connection", tint = CrimsonError)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
