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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.IkJointKind
import com.example.engine.StudioStageRenderer
import com.example.engine.TimelineAndCameraMath
import com.example.model.StudioProject
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class StageGestureMode {
    TAP_MAYBE,
    PINCH_ZOOM,
    DRAG_IK_JOINT,
    MOVE_OBJECT,
    RESIZE_OBJECT,
    ROTATE_OBJECT,
    CAMERA_PAN
}

@Composable
fun StudioStageCanvas(
    project: StudioProject,
    playheadSec: Float,
    animTimeSec: Float = playheadSec,
    audioAmplitude: Float,
    selectedLayerId: String?,
    isRecordingActivity: Boolean,
    hitTestAtPoint: (Float, Float) -> String?,
    onTapStage: (Float, Float) -> Unit,
    onBeginStageTransform: () -> Unit,
    onDragLayer: (Float, Float) -> Unit,
    onScaleLayer: (Float) -> Unit,
    onRotateLayer: (Float) -> Unit,
    onCameraZoomChange: (Float) -> Unit,
    onCameraPan: (Float, Float) -> Unit,
    onCameraPinchPan: (Float, Float, Float) -> Unit,
    onCameraZoomIn: () -> Unit,
    onCameraZoomOut: () -> Unit,
    onCameraZoom100: () -> Unit,
    onCameraFit: () -> Unit,
    onResetCamera: () -> Unit,
    onToggleAspectRatio: () -> Unit,
    onToggleChromaKey: () -> Unit,
    modifier: Modifier = Modifier,
    ikModeEnabled: Boolean = false,
    onToggleIkMode: () -> Unit = {},
    onToggleOnionSkin: () -> Unit = {},
    onDragIkJoint: (IkJointKind, Float, Float) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var showCameraControls by remember { mutableStateOf(false) }

    val selectedBounds = remember(project, selectedLayerId, playheadSec, animTimeSec) {
        StudioStageRenderer.getSelectedObjectBounds(project, selectedLayerId, playheadSec, animTimeSec)
    }
    val ikHandles = remember(project, selectedLayerId, playheadSec, animTimeSec, ikModeEnabled) {
        if (ikModeEnabled) StudioStageRenderer.getCharacterIkHandles(project, selectedLayerId, playheadSec, animTimeSec)
        else emptyList()
    }

    val curProject by rememberUpdatedState(project)
    val curSelectedLayerId by rememberUpdatedState(selectedLayerId)
    val curSelectedBounds by rememberUpdatedState(selectedBounds)
    val curIkMode by rememberUpdatedState(ikModeEnabled)
    val curIkHandles by rememberUpdatedState(ikHandles)
    val curHitTestAtPoint by rememberUpdatedState(hitTestAtPoint)
    val curOnTapStage by rememberUpdatedState(onTapStage)
    val curOnBeginTransform by rememberUpdatedState(onBeginStageTransform)
    val curOnDragLayer by rememberUpdatedState(onDragLayer)
    val curOnScaleLayer by rememberUpdatedState(onScaleLayer)
    val curOnRotateLayer by rememberUpdatedState(onRotateLayer)
    val curOnDragIkJoint by rememberUpdatedState(onDragIkJoint)
    val curOnCameraPan by rememberUpdatedState(onCameraPan)
    val curOnCameraPinchPan by rememberUpdatedState(onCameraPinchPan)

    val rotStemPx = with(density) { 26.dp.toPx() }
    val cornerHitRadiusPx = with(density) { 26.dp.toPx() }
    val rotHitRadiusPx = with(density) { 28.dp.toPx() }
    val ikHitRadiusPx = with(density) { 22.dp.toPx() }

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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF121420))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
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
                    Icon(Icons.Default.AspectRatio, contentDescription = "Aspect Ratio", tint = CyanSecondary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(project.aspectRatio.shortLabel, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }

            Surface(
                color = if (ikModeEnabled) CyanSecondary else Color(0xFF1D2234),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (ikModeEnabled) Color.White else StudioBorder),
                modifier = Modifier
                    .clickable(onClick = onToggleIkMode)
                    .testTag("toggle_ik_bones_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AccessibilityNew, contentDescription = "IK Bones", tint = if (ikModeEnabled) Color.Black else CyanSecondary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("IK Bones", style = MaterialTheme.typography.labelSmall, color = if (ikModeEnabled) Color.Black else Color.White, fontWeight = FontWeight.SemiBold)
                }
            }

            Surface(
                color = if (project.onionSkinEnabled) AmberTertiary else Color(0xFF1D2234),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (project.onionSkinEnabled) Color.White else StudioBorder),
                modifier = Modifier
                    .clickable(onClick = onToggleOnionSkin)
                    .testTag("toggle_onion_skin_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.FilterNone, contentDescription = "Onion Skin", tint = if (project.onionSkinEnabled) Color.Black else AmberTertiary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Onion", style = MaterialTheme.typography.labelSmall, color = if (project.onionSkinEnabled) Color.Black else TextSecondary, fontWeight = FontWeight.Medium)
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
                    Icon(Icons.Default.Layers, contentDescription = "Chroma Key", tint = if (project.chromaKeyEnabled) Color.Black else EmeraldSuccess, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (project.chromaKeyEnabled) "Chroma ON" else "Chroma", style = MaterialTheme.typography.labelSmall, color = if (project.chromaKeyEnabled) Color.Black else TextSecondary, fontWeight = FontWeight.Medium)
                }
            }

            if (isRecordingActivity) {
                Surface(color = CrimsonError, shape = RoundedCornerShape(8.dp), modifier = Modifier.alpha(recAlpha)) {
                    Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(Color.White))
                        Spacer(Modifier.width(4.dp))
                        Text("REC", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }

            Surface(color = Color(0xFF1D2234), shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, StudioBorder)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp)) {
                    Box(modifier = Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)).clickable(onClick = onCameraZoomOut).testTag("camera_zoom_out_btn"), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Remove, contentDescription = "Camera Zoom Out", tint = Color.White, modifier = Modifier.size(15.dp))
                    }
                    Text(
                        text = "${(project.cameraZoom * 100f).roundToInt()}%",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CyanSecondary,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onCameraZoom100).padding(horizontal = 6.dp, vertical = 2.dp).testTag("camera_zoom_100_btn")
                    )
                    Box(modifier = Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)).clickable(onClick = onCameraZoomIn).testTag("camera_zoom_in_btn"), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Add, contentDescription = "Camera Zoom In", tint = Color.White, modifier = Modifier.size(15.dp))
                    }
                }
            }

            Surface(color = Color(0xFF1D2234), shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, StudioBorder), modifier = Modifier.clickable(onClick = onCameraFit).testTag("camera_fit_btn")) {
                Row(modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.FitScreen, contentDescription = "Fit Stage View", tint = EmeraldSuccess, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Fit", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }

            Surface(
                color = if (showCameraControls) CoralPrimary else Color(0xFF1D2234),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, StudioBorder),
                modifier = Modifier.clickable { showCameraControls = !showCameraControls }.testTag("toggle_camera_controls_btn")
            ) {
                Box(modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Tune, contentDescription = "Camera Zoom Slider", tint = if (showCameraControls) Color.Black else Color.White, modifier = Modifier.size(14.dp))
                }
            }
        }

        if (showCameraControls) {
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${String.format("%.2fx", project.cameraZoom)}", style = MaterialTheme.typography.labelSmall, color = CyanSecondary)
                    Slider(
                        value = project.cameraZoom.coerceIn(0.4f, 4.0f),
                        onValueChange = onCameraZoomChange,
                        valueRange = 0.4f..4.0f,
                        colors = SliderDefaults.colors(thumbColor = EmeraldSuccess, activeTrackColor = EmeraldSuccess),
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp).height(26.dp).testTag("camera_zoom_slider")
                    )
                    IconButton(onClick = onResetCamera, modifier = Modifier.size(34.dp).testTag("reset_camera_btn")) {
                        Icon(Icons.Default.CenterFocusStrong, contentDescription = "Reset Camera", tint = Color.White, modifier = Modifier.size(17.dp))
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
                Modifier.fillMaxHeight().aspectRatio(targetRatio)
            } else {
                Modifier.fillMaxWidth().aspectRatio(targetRatio)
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
                    .background(Color(0xFF181C2B))
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var mode = StageGestureMode.TAP_MAYBE
                            val downPos = down.position

                            var activeIkKind: IkJointKind? = null
                            var transformCenter = Offset.Zero
                            var startDist = 1f
                            var baseScale = 1f
                            var startAngleRad = 0.0
                            var baseRotationDeg = 0f

                            fun computeHandles(bounds: StudioStageRenderer.StageObjectBounds, p: StudioProject): Pair<Offset, List<Offset>> {
                                val (cx, cy) = TimelineAndCameraMath.stageNormToScreen(
                                    bounds.centerXNorm, bounds.centerYNorm,
                                    w, h, p.cameraZoom, p.cameraPanX, p.cameraPanY
                                )
                                val hw = (bounds.halfWNorm * w * p.cameraZoom).coerceAtLeast(18f)
                                val hh = (bounds.halfHNorm * h * p.cameraZoom).coerceAtLeast(18f)
                                val rad = bounds.rotationDeg * PI / 180.0
                                val cosA = cos(rad).toFloat()
                                val sinA = sin(rad).toFloat()
                                fun localToScreen(lx: Float, ly: Float): Offset = Offset(
                                    cx + lx * cosA - ly * sinA,
                                    cy + lx * sinA + ly * cosA
                                )
                                val rawCorners = listOf(
                                    localToScreen(-hw, -hh),
                                    localToScreen(hw, -hh),
                                    localToScreen(hw, hh),
                                    localToScreen(-hw, hh)
                                )
                                val rawRotKnob = localToScreen(0f, -hh - rotStemPx)
                                if (abs(bounds.rotationDeg) < 1f && w > 24f && h > 24f) {
                                    val pad = (rotStemPx * 0.15f).coerceIn(6f, 16f)
                                    val minX = minOf(rawCorners[0].x, rawCorners[2].x).coerceIn(pad, w - pad * 2f)
                                    val maxX = maxOf(rawCorners[0].x, rawCorners[2].x).coerceIn(minX + pad, w - pad)
                                    val minY = minOf(rawCorners[0].y, rawCorners[2].y).coerceIn(pad, h - pad * 2f)
                                    val maxY = maxOf(rawCorners[0].y, rawCorners[2].y).coerceIn(minY + pad, h - pad)
                                    val clampedCorners = listOf(
                                        Offset(minX, minY),
                                        Offset(maxX, minY),
                                        Offset(maxX, maxY),
                                        Offset(minX, maxY)
                                    )
                                    val clampedRotKnob = Offset((minX + maxX) * 0.5f, (minY - rotStemPx).coerceAtLeast(pad * 2f))
                                    return Offset(cx, cy) to (clampedCorners + clampedRotKnob)
                                }
                                return Offset(cx, cy) to (rawCorners + rawRotKnob)
                            }

                            val initialBounds = curSelectedBounds
                            if (currentEvent.changes.count { it.pressed } >= 2) {
                                mode = StageGestureMode.PINCH_ZOOM
                            } else if (initialBounds != null && !initialBounds.isLocked) {
                                val p = curProject
                                // 1. Check IK bone handles first if IK mode is active
                                if (curIkMode && curIkHandles.isNotEmpty()) {
                                    val hitJoint = curIkHandles.minByOrNull { joint ->
                                        val (jx, jy) = TimelineAndCameraMath.stageNormToScreen(
                                            joint.stageXNorm, joint.stageYNorm, w, h, p.cameraZoom, p.cameraPanX, p.cameraPanY
                                        )
                                        hypot(downPos.x - jx, downPos.y - jy)
                                    }
                                    if (hitJoint != null) {
                                        val (jx, jy) = TimelineAndCameraMath.stageNormToScreen(
                                            hitJoint.stageXNorm, hitJoint.stageYNorm, w, h, p.cameraZoom, p.cameraPanX, p.cameraPanY
                                        )
                                        if (hypot(downPos.x - jx, downPos.y - jy) <= ikHitRadiusPx) {
                                            mode = StageGestureMode.DRAG_IK_JOINT
                                            activeIkKind = hitJoint.kind
                                            curOnBeginTransform()
                                            down.consume()
                                        }
                                    }
                                }
                                // 2. Corner resize / Rotate handles
                                if (mode == StageGestureMode.TAP_MAYBE) {
                                    val (center, handles) = computeHandles(initialBounds, p)
                                    val rotKnob = handles.last()
                                    val corners = handles.take(4)
                                    when {
                                        hypot(downPos.x - rotKnob.x, downPos.y - rotKnob.y) <= rotHitRadiusPx -> {
                                            mode = StageGestureMode.ROTATE_OBJECT
                                            transformCenter = center
                                            startAngleRad = atan2((downPos.y - center.y).toDouble(), (downPos.x - center.x).toDouble())
                                            baseRotationDeg = initialBounds.rotationDeg
                                            curOnBeginTransform()
                                            down.consume()
                                        }
                                        corners.any { c -> hypot(downPos.x - c.x, downPos.y - c.y) <= cornerHitRadiusPx } -> {
                                            mode = StageGestureMode.RESIZE_OBJECT
                                            transformCenter = center
                                            startDist = hypot(downPos.x - center.x, downPos.y - center.y).coerceAtLeast(12f)
                                            baseScale = initialBounds.currentScale
                                            curOnBeginTransform()
                                            down.consume()
                                        }
                                    }
                                }
                            }

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) {
                                    if (mode == StageGestureMode.TAP_MAYBE) {
                                        val p = curProject
                                        val (nx, ny) = TimelineAndCameraMath.screenToStageNorm(
                                            downPos.x, downPos.y, w, h, p.cameraZoom, p.cameraPanX, p.cameraPanY
                                        )
                                        curOnTapStage(nx.coerceIn(0f, 1f), ny.coerceIn(0f, 1f))
                                    }
                                    break
                                }

                                if (pressed.size >= 2) {
                                    mode = StageGestureMode.PINCH_ZOOM
                                    val zoomChange = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = true)
                                    val p = curProject
                                    val cam = TimelineAndCameraMath.computeCameraPinchPan(
                                        currentZoom = p.cameraZoom,
                                        currentPanX = p.cameraPanX,
                                        currentPanY = p.cameraPanY,
                                        zoomChange = zoomChange,
                                        panDeltaXPx = pan.x,
                                        panDeltaYPx = pan.y,
                                        centroidXPx = centroid.x,
                                        centroidYPx = centroid.y,
                                        stageWidthPx = w,
                                        stageHeightPx = h
                                    )
                                    curOnCameraPinchPan(cam.zoom, cam.panX, cam.panY)
                                    event.changes.forEach { it.consume() }
                                    continue
                                }

                                if (mode == StageGestureMode.PINCH_ZOOM) continue

                                val active = pressed.first()
                                when (mode) {
                                    StageGestureMode.TAP_MAYBE -> {
                                        val distMoved = hypot(active.position.x - downPos.x, active.position.y - downPos.y)
                                        if (distMoved >= viewConfiguration.touchSlop) {
                                            val p = curProject
                                            val (dnx, dny) = TimelineAndCameraMath.screenToStageNorm(
                                                downPos.x, downPos.y, w, h, p.cameraZoom, p.cameraPanX, p.cameraPanY
                                            )
                                            val hitId = curHitTestAtPoint(dnx.coerceIn(0f, 1f), dny.coerceIn(0f, 1f))
                                            val curSel = curSelectedLayerId
                                            if (hitId != null && hitId != curSel) {
                                                curOnTapStage(dnx.coerceIn(0f, 1f), dny.coerceIn(0f, 1f))
                                            }
                                            val hasMovableSelection = (curSel != null && curSelectedBounds?.isLocked != true) || hitId != null
                                            if (hasMovableSelection) {
                                                curOnBeginTransform()
                                                mode = StageGestureMode.MOVE_OBJECT
                                                val delta = active.positionChange()
                                                curOnDragLayer(delta.x / (w * p.cameraZoom), delta.y / (h * p.cameraZoom))
                                            } else {
                                                mode = StageGestureMode.CAMERA_PAN
                                                val delta = active.positionChange()
                                                curOnCameraPan(delta.x / w, delta.y / h)
                                            }
                                            active.consume()
                                        }
                                    }
                                    StageGestureMode.DRAG_IK_JOINT -> {
                                        val delta = active.positionChange()
                                        val p = curProject
                                        activeIkKind?.let { kind ->
                                            curOnDragIkJoint(kind, delta.x / (w * p.cameraZoom), delta.y / (h * p.cameraZoom))
                                        }
                                        active.consume()
                                    }
                                    StageGestureMode.MOVE_OBJECT -> {
                                        val delta = active.positionChange()
                                        val p = curProject
                                        curOnDragLayer(delta.x / (w * p.cameraZoom), delta.y / (h * p.cameraZoom))
                                        active.consume()
                                    }
                                    StageGestureMode.CAMERA_PAN -> {
                                        val delta = active.positionChange()
                                        curOnCameraPan(delta.x / w, delta.y / h)
                                        active.consume()
                                    }
                                    StageGestureMode.RESIZE_OBJECT -> {
                                        val curDist = hypot(active.position.x - transformCenter.x, active.position.y - transformCenter.y)
                                            .coerceAtLeast(8f)
                                        val ratio = (curDist / startDist).coerceIn(0.15f, 6.0f)
                                        curOnScaleLayer((baseScale * ratio).coerceIn(0.25f, 4.0f))
                                        active.consume()
                                    }
                                    StageGestureMode.ROTATE_OBJECT -> {
                                        val curAngleRad = atan2(
                                            (active.position.y - transformCenter.y).toDouble(),
                                            (active.position.x - transformCenter.x).toDouble()
                                        )
                                        val deltaDeg = ((curAngleRad - startAngleRad) * 180.0 / PI).toFloat()
                                        curOnRotateLayer(baseRotationDeg + deltaDeg)
                                        active.consume()
                                    }
                                    StageGestureMode.PINCH_ZOOM -> Unit
                                }
                            }
                        }
                    }
                    .testTag("studio_stage_canvas")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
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
                            showSelectionOverlay = false,
                            animTimeSec = animTimeSec,
                            applyPreviewCamera = true
                        )
                    }
                }

                val bounds = selectedBounds
                if (bounds != null) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val (cx, cy) = TimelineAndCameraMath.stageNormToScreen(
                            bounds.centerXNorm, bounds.centerYNorm,
                            size.width, size.height,
                            project.cameraZoom, project.cameraPanX, project.cameraPanY
                        )
                        val hw = (bounds.halfWNorm * size.width * project.cameraZoom).coerceAtLeast(18f)
                        val hh = (bounds.halfHNorm * size.height * project.cameraZoom).coerceAtLeast(18f)
                        val rad = bounds.rotationDeg * PI / 180.0
                        val cosA = cos(rad).toFloat()
                        val sinA = sin(rad).toFloat()
                        fun pt(lx: Float, ly: Float) = Offset(
                            cx + lx * cosA - ly * sinA,
                            cy + lx * sinA + ly * cosA
                        )

                        val rawTl = pt(-hw, -hh)
                        val rawTr = pt(hw, -hh)
                        val rawBr = pt(hw, hh)
                        val rawBl = pt(-hw, hh)

                        val isUnrotated = abs(bounds.rotationDeg) < 1f && size.width > 24f && size.height > 24f
                        val pad = 4.dp.toPx()
                        val minX = minOf(rawTl.x, rawBr.x).coerceIn(pad, (size.width - pad * 2f).coerceAtLeast(pad))
                        val maxX = maxOf(rawTl.x, rawBr.x).coerceIn(minX + pad, (size.width - pad).coerceAtLeast(minX + pad))
                        val minY = minOf(rawTl.y, rawBr.y).coerceIn(pad, (size.height - pad * 2f).coerceAtLeast(pad))
                        val maxY = maxOf(rawTl.y, rawBr.y).coerceIn(minY + pad, (size.height - pad).coerceAtLeast(minY + pad))

                        val tl = if (isUnrotated) Offset(minX, minY) else rawTl
                        val tr = if (isUnrotated) Offset(maxX, minY) else rawTr
                        val br = if (isUnrotated) Offset(maxX, maxY) else rawBr
                        val bl = if (isUnrotated) Offset(minX, maxY) else rawBl
                        val borderPath = Path().apply {
                            moveTo(tl.x, tl.y)
                            lineTo(tr.x, tr.y)
                            lineTo(br.x, br.y)
                            lineTo(bl.x, bl.y)
                            close()
                        }

                        val boxColor = if (bounds.isLocked) AmberTertiary else Color.White
                        drawPath(path = borderPath, color = boxColor, style = Stroke(width = 2.dp.toPx()))

                        if (!bounds.isLocked) {
                            val topMid = if (isUnrotated) Offset((minX + maxX) * 0.5f, minY) else pt(0f, -hh)
                            val rotKnob = if (isUnrotated) {
                                Offset((minX + maxX) * 0.5f, (minY - rotStemPx).coerceAtLeast(10.dp.toPx()))
                            } else {
                                pt(0f, -hh - rotStemPx)
                            }
                            drawLine(color = CyanSecondary, start = topMid, end = rotKnob, strokeWidth = 2.dp.toPx())
                            drawCircle(color = Color.White, radius = 9.dp.toPx(), center = rotKnob)
                            drawCircle(color = CyanSecondary, radius = 6.5.dp.toPx(), center = rotKnob)

                            val cornerR = 6.5.dp.toPx()
                            listOf(tl, tr, br, bl).forEach { corner ->
                                drawCircle(color = CyanSecondary, radius = cornerR + 1.5.dp.toPx(), center = corner)
                                drawCircle(color = Color.White, radius = cornerR, center = corner)
                            }
                        }

                        // Interactive IK Skeleton Bone Handles when enabled
                        if (ikModeEnabled && ikHandles.isNotEmpty() && !bounds.isLocked) {
                            val ptMap = ikHandles.associate { joint ->
                                val (jx, jy) = TimelineAndCameraMath.stageNormToScreen(
                                    joint.stageXNorm, joint.stageYNorm,
                                    size.width, size.height,
                                    project.cameraZoom, project.cameraPanX, project.cameraPanY
                                )
                                joint.kind to Offset(jx, jy)
                            }
                            fun drawBoneLine(a: IkJointKind, b: IkJointKind) {
                                val p1 = ptMap[a] ?: return
                                val p2 = ptMap[b] ?: return
                                drawLine(color = CyanSecondary.copy(alpha = 0.85f), start = p1, end = p2, strokeWidth = 2.5.dp.toPx())
                            }
                            drawBoneLine(IkJointKind.HEAD, IkJointKind.TORSO)
                            drawBoneLine(IkJointKind.TORSO, IkJointKind.LEFT_ELBOW)
                            drawBoneLine(IkJointKind.LEFT_ELBOW, IkJointKind.LEFT_HAND)
                            drawBoneLine(IkJointKind.TORSO, IkJointKind.RIGHT_ELBOW)
                            drawBoneLine(IkJointKind.RIGHT_ELBOW, IkJointKind.RIGHT_HAND)
                            drawBoneLine(IkJointKind.TORSO, IkJointKind.LEFT_KNEE)
                            drawBoneLine(IkJointKind.LEFT_KNEE, IkJointKind.LEFT_FOOT)
                            drawBoneLine(IkJointKind.TORSO, IkJointKind.RIGHT_KNEE)
                            drawBoneLine(IkJointKind.RIGHT_KNEE, IkJointKind.RIGHT_FOOT)

                            ptMap.forEach { (kind, pos) ->
                                val dotColor = when (kind) {
                                    IkJointKind.HEAD -> AmberTertiary
                                    IkJointKind.TORSO -> EmeraldSuccess
                                    else -> CyanSecondary
                                }
                                drawCircle(color = Color.Black.copy(alpha = 0.7f), radius = 7.dp.toPx(), center = pos)
                                drawCircle(color = dotColor, radius = 5.2.dp.toPx(), center = pos)
                            }
                        }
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
