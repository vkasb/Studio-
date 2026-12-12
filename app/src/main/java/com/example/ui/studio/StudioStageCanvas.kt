package com.example.ui.studio

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.StudioStageRenderer
import com.example.model.StudioProject
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TextSecondary

@Composable
fun StudioStageCanvas(
    project: StudioProject,
    playheadSec: Float,
    animTimeSec: Float = playheadSec,
    audioAmplitude: Float,
    selectedLayerId: String?,
    isRecordingActivity: Boolean,
    onTapStage: (Float, Float) -> Unit,
    onDragLayer: (Float, Float) -> Unit,
    onCameraZoomChange: (Float) -> Unit,
    onCameraPan: (Float, Float) -> Unit,
    onResetCamera: () -> Unit,
    onToggleAspectRatio: () -> Unit,
    onToggleChromaKey: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showCameraControls by remember { mutableStateOf(false) }

    val pulseTransition = rememberInfiniteTransition(label = "rec_pulse")
    val recAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
        label = "rec_alpha"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(StudioVoid),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Slim Control Strip ABOVE the canvas so NO floating glass buttons block the video preview
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF121420))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color(0xFF1D2234),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, StudioBorder),
                    modifier = Modifier
                        .clickable(onClick = onToggleAspectRatio)
                        .testTag("toggle_aspect_ratio_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AspectRatio,
                            contentDescription = "Aspect Ratio",
                            tint = CyanSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = project.aspectRatio.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Surface(
                    color = if (project.chromaKeyEnabled) EmeraldSuccess else Color(0xFF1D2234),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (project.chromaKeyEnabled) Color.White else StudioBorder),
                    modifier = Modifier
                        .clickable(onClick = onToggleChromaKey)
                        .testTag("toggle_chroma_key_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = "Chroma Key Green Screen",
                            tint = if (project.chromaKeyEnabled) Color.Black else EmeraldSuccess,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (project.chromaKeyEnabled) "Chroma ON" else "Chroma",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (project.chromaKeyEnabled) Color.Black else TextSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isRecordingActivity) {
                    Surface(
                        color = CrimsonError,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.alpha(recAlpha)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "REC LIVE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                Surface(
                    color = if (showCameraControls) CoralPrimary else Color(0xFF1D2234),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, StudioBorder),
                    modifier = Modifier
                        .clickable { showCameraControls = !showCameraControls }
                        .testTag("toggle_camera_controls_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomIn,
                            contentDescription = "Camera Zoom",
                            tint = if (showCameraControls) Color.Black else Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "${String.format("%.1fx", project.cameraZoom)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (showCameraControls) Color.Black else CyanSecondary
                        )
                    }
                }
            }
        }

        if (showCameraControls) {
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Zoom ${String.format("%.2fx", project.cameraZoom)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanSecondary
                    )
                    Slider(
                        value = project.cameraZoom,
                        onValueChange = onCameraZoomChange,
                        valueRange = 0.6f..2.5f,
                        colors = SliderDefaults.colors(
                            thumbColor = EmeraldSuccess,
                            activeTrackColor = EmeraldSuccess
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                            .height(26.dp)
                            .testTag("camera_zoom_slider")
                    )
                    IconButton(
                        onClick = onResetCamera,
                        modifier = Modifier.size(36.dp).testTag("reset_camera_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CenterFocusStrong,
                            contentDescription = "Reset Camera",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            val targetRatio = project.aspectRatio.widthPx.toFloat() / project.aspectRatio.heightPx.toFloat()
            val availRatio = if (maxHeight > 0.dp) maxWidth / maxHeight else 1f
            val stageMod = if (availRatio > targetRatio) {
                Modifier
                    .fillMaxHeight()
                    .aspectRatio(targetRatio)
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(targetRatio)
            }

            Box(
                modifier = stageMod
                    .clip(RoundedCornerShape(4.dp))
                    .border(
                        width = if (isRecordingActivity) 2.dp else 1.dp,
                        color = when {
                            isRecordingActivity -> CrimsonError
                            project.chromaKeyEnabled -> EmeraldSuccess
                            else -> StudioBorder.copy(alpha = 0.6f)
                        },
                        shape = RoundedCornerShape(4.dp)
                    )
                    .background(Color(0xFFE6E6E6))
                    .testTag("studio_stage_canvas")
            ) {
                val hasSelection = selectedLayerId != null
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(project.cameraZoom, project.cameraPanX, project.cameraPanY) {
                            detectTapGestures { offset ->
                                val nx = ((offset.x / size.width - 0.5f - project.cameraPanX) / project.cameraZoom + 0.5f)
                                    .coerceIn(0f, 1f)
                                val ny = ((offset.y / size.height - 0.5f - project.cameraPanY) / project.cameraZoom + 0.5f)
                                    .coerceIn(0f, 1f)
                                onTapStage(nx, ny)
                            }
                        }
                        .pointerInput(hasSelection, project.cameraZoom) {
                            if (hasSelection) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val dx = dragAmount.x / (size.width * project.cameraZoom)
                                    val dy = dragAmount.y / (size.height * project.cameraZoom)
                                    onDragLayer(dx, dy)
                                }
                            } else {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    if (zoom != 1f) {
                                        onCameraZoomChange(project.cameraZoom * zoom)
                                    }
                                    onCameraPan(pan.x / size.width, pan.y / size.height)
                                }
                            }
                        }
                ) {
                    drawIntoCanvas { canvas ->
                        StudioStageRenderer.renderFrame(
                            canvas = canvas.nativeCanvas,
                            project = project,
                            width = size.width,
                            height = size.height,
                            timeSec = playheadSec,
                            audioAmplitude = audioAmplitude,
                            context = context,
                            selectedLayerId = selectedLayerId,
                            showSelectionOverlay = true,
                            animTimeSec = animTimeSec
                        )
                    }
                }
            }
        }
    }
}

fun formatTime(seconds: Float): String {
    val totalTenths = (seconds * 10).toInt().coerceAtLeast(0)
    val mins = totalTenths / 600
    val secs = (totalTenths % 600) / 10
    val tenths = totalTenths % 10
    return String.format("%02d:%02d.%d", mins, secs, tenths)
}

fun formatTimecodeFrames(seconds: Float, fps: Int): String {
    val clamped = seconds.coerceAtLeast(0f)
    val totalSeconds = clamped.toInt()
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    val frames = ((clamped - totalSeconds) * fps.coerceAtLeast(1)).toInt().coerceIn(0, fps - 1)
    return String.format("%02d:%02d:%02d", mins, secs, frames)
}
