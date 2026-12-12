package com.example.ui.studio

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AspectRatioMode
import com.example.model.BuiltInPropItem
import com.example.model.BuiltInVectorScene
import com.example.model.CharacterTemplate
import com.example.model.ProjectCategory
import com.example.model.StageBgPreset
import com.example.model.StudioProject
import com.example.model.VectorShapeKind
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.StudioSheetTab
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class AddDrawerTab(val label: String, val icon: ImageVector) {
    CHROMA_PNG("Chroma PNG", Icons.Default.AccessibilityNew),
    SHAPE("Shape", Icons.Default.Category),
    CHARACTERS("109 Chars", Icons.Default.People),
    MEDIA("Media & BG", Icons.Default.PhotoLibrary)
}

private val drawerShapeColors = listOf(
    0xFFB0B7C6L,
    0xFF3E63B8L,
    0xFFD98762L,
    0xFFB3EA78L,
    0xFFCE778AL,
    0xFF00E5FFL,
    0xFF00D67DL
)

@Composable
fun AddLayerDrawerContent(
    project: StudioProject,
    onImportChromaPng: (Uri) -> Unit,
    onAddSampleChromaQueen: () -> Unit,
    onAddShape: (VectorShapeKind, Long) -> Unit,
    onAddCharacter: (CharacterTemplate) -> Unit,
    onSelectScene: (BuiltInVectorScene) -> Unit,
    onAddProp: (BuiltInPropItem) -> Unit,
    onImportGalleryImage: (Uri, Boolean) -> Unit,
    onJumpToTab: (StudioSheetTab) -> Unit,
    onClose: () -> Unit
) {
    var activeTab by remember { mutableStateOf(AddDrawerTab.CHROMA_PNG) }
    var selectedShapeColor by remember { mutableStateOf(0xFFB0B7C6L) }

    val chromaPngPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onImportChromaPng(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF191D2C))
    ) {
        // Screenshot-6 Top Icon Tabs Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF151826))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            AddDrawerTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val tint = if (selected) Color(0xFF00D67D) else Color.White
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { activeTab = tab }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("add_drawer_tab_${tab.name}"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(tab.icon, contentDescription = tab.label, tint = tint, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        fontSize = 11.sp,
                        color = tint,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }

        // Main Split Body: Left Content + Right Vertical Utility Rail (Freehand/Online, Audio, Text, X)
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(10.dp)
            ) {
                when (activeTab) {
                    AddDrawerTab.CHROMA_PNG -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Chroma Toons Character Sheet Rigging",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = "Upload any transparent Chroma Toons character PNG sheet. We auto-slice head (open & blink), 4 lip-sync mouths, torso, limbs & 6 hand/prop poses.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )

                            Button(
                                onClick = {
                                    chromaPngPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF00D67D),
                                    contentColor = Color.Black
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("upload_chroma_png_btn")
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Upload Character Sheet PNG", fontWeight = FontWeight.Bold)
                            }

                            Surface(
                                color = StudioSurfaceElevated,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, StudioBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onAddSampleChromaQueen)
                                    .testTag("load_sample_queen_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.sample_chromatoons_queen),
                                        contentDescription = "Rani Chroma Toons Sprite Sheet",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(72.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF0F121D))
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Rani Royal Sheet (Bundled)",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "2048×2048 Chroma PNG • 11 Poses • Sword/Cup hands • 4-frame Lip-Sync",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyanSecondary
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "+ Tap to add to stage",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldSuccess,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AddDrawerTab.SHAPE -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Color:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                drawerShapeColors.forEach { hex ->
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color(hex.toInt()))
                                            .border(
                                                width = if (selectedShapeColor == hex) 2.5.dp else 1.dp,
                                                color = if (selectedShapeColor == hex) Color(0xFF00D67D) else StudioBorder,
                                                shape = CircleShape
                                            )
                                            .clickable { selectedShapeColor = hex }
                                    )
                                }
                            }

                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 68.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                items(VectorShapeKind.entries) { kind ->
                                    Surface(
                                        color = Color(0xFF212638),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, StudioBorder),
                                        modifier = Modifier
                                            .height(74.dp)
                                            .clickable { onAddShape(kind, selectedShapeColor) }
                                            .testTag("add_shape_${kind.name}")
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize().padding(6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            ShapePreviewGlyph(
                                                kind = kind,
                                                color = Color(selectedShapeColor.toInt()),
                                                modifier = Modifier.size(34.dp)
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = kind.label.substringBefore(' '),
                                                fontSize = 10.sp,
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AddDrawerTab.CHARACTERS -> CharacterLibrarySheetContent(onAddCharacter = onAddCharacter)

                    AddDrawerTab.MEDIA -> ScenesAndPropsSheetContent(
                        onSelectScene = onSelectScene,
                        onAddProp = onAddProp,
                        onImportGalleryImage = onImportGalleryImage
                    )
                }
            }

            // Right Vertical Rail matching Screenshot 6 (Online Free, Audio & TTS, Text, Close 'X')
            Column(
                modifier = Modifier
                    .width(74.dp)
                    .fillMaxHeight()
                    .background(Color(0xFF151826))
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DrawerRailAction(
                    icon = Icons.Default.Cloud,
                    label = "Free\nOnline",
                    tint = CyanSecondary,
                    onClick = { onJumpToTab(StudioSheetTab.ONLINE_MEDIA) },
                    testTag = "rail_online_btn"
                )
                DrawerRailAction(
                    icon = Icons.Default.MusicNote,
                    label = "Audio\n& TTS",
                    tint = AmberTertiary,
                    onClick = { onJumpToTab(StudioSheetTab.AUDIO_TTS) },
                    testTag = "rail_audio_btn"
                )
                DrawerRailAction(
                    icon = Icons.Default.AutoAwesome,
                    label = "Props\n216+",
                    tint = CoralPrimary,
                    onClick = { onJumpToTab(StudioSheetTab.SCENES_PROPS) },
                    testTag = "rail_props_btn"
                )
                DrawerRailAction(
                    icon = Icons.Default.TextFields,
                    label = "Text",
                    tint = Color.White,
                    onClick = { onJumpToTab(StudioSheetTab.TEXT_OVERLAYS) },
                    testTag = "rail_text_btn"
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(44.dp).testTag("close_add_drawer_btn")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close Drawer", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun DrawerRailAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            lineHeight = 11.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ShapePreviewGlyph(
    kind: VectorShapeKind,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val r = minOf(size.width, size.height) * 0.44f
        val cx = size.width / 2f
        val cy = size.height / 2f
        when (kind) {
            VectorShapeKind.CIRCLE -> drawCircle(color = color, radius = r)
            VectorShapeKind.ROUNDED_RECT -> drawRoundRect(
                color = color,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2f, r * 2f),
                cornerRadius = CornerRadius(r * 0.3f, r * 0.3f)
            )
            VectorShapeKind.ARC -> drawArc(
                color = color,
                startAngle = -60f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = r * 0.24f, cap = StrokeCap.Round)
            )
            VectorShapeKind.STAR -> {
                val path = Path()
                for (i in 0 until 10) {
                    val a = -PI / 2.0 + i * PI / 5.0
                    val rad = if (i % 2 == 0) r * 1.05f else r * 0.44f
                    val px = cx + (cos(a) * rad).toFloat()
                    val py = cy + (sin(a) * rad).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(path, color)
            }
            VectorShapeKind.MULTIFOIL -> {
                val path = Path()
                for (i in 0..36) {
                    val a = i * 2.0 * PI / 36.0
                    val rad = r * (0.68f + 0.32f * cos(5.0 * a).toFloat())
                    val px = cx + (cos(a) * rad).toFloat()
                    val py = cy + (sin(a) * rad).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(path, color)
            }
            VectorShapeKind.TRIANGLE -> {
                val path = Path()
                for (i in 0 until 3) {
                    val a = -PI / 2.0 + i * 2.0 * PI / 3.0
                    val px = cx + (cos(a) * r).toFloat()
                    val py = cy + (sin(a) * r).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(path, color)
            }
            VectorShapeKind.HEXAGON -> {
                val path = Path()
                for (i in 0 until 6) {
                    val a = -PI / 2.0 + i * 2.0 * PI / 6.0
                    val px = cx + (cos(a) * r).toFloat()
                    val py = cy + (sin(a) * r).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(path, color)
            }
            VectorShapeKind.ARROW -> {
                val path = Path().apply {
                    moveTo(cx - r, cy - r * 0.25f)
                    lineTo(cx + r * 0.2f, cy - r * 0.25f)
                    lineTo(cx + r * 0.2f, cy - r * 0.65f)
                    lineTo(cx + r, cy)
                    lineTo(cx + r * 0.2f, cy + r * 0.65f)
                    lineTo(cx + r * 0.2f, cy + r * 0.25f)
                    lineTo(cx - r, cy + r * 0.25f)
                    close()
                }
                drawPath(path, color)
            }
        }
    }
}

/**
 * Screenshot-5 Style New Project Creation Modal
 */
@Composable
fun NewProjectModalContent(
    defaultTitle: String,
    initialCategory: ProjectCategory = ProjectCategory.CARTOON_STORY,
    onCreateProject: (String, ProjectCategory, AspectRatioMode, Int, StageBgPreset) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(defaultTitle) }
    var category by remember(initialCategory) { mutableStateOf(initialCategory) }
    var aspect by remember(initialCategory) { mutableStateOf(initialCategory.defaultAspect) }
    var fps by remember { mutableIntStateOf(30) }
    var bgPreset by remember(initialCategory) {
        mutableStateOf(
            if (initialCategory == ProjectCategory.GREEN_SCREEN) StageBgPreset.CHROMA_GREEN
            else StageBgPreset.VECTOR_SCENE
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioSurface)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Segmented Pill Header (PROJECT | CHROMA STUDIO)
        Surface(
            color = StudioSurfaceElevated,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(4.dp)) {
                Surface(
                    color = Color(0xFF101524),
                    shape = RoundedCornerShape(11.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "NEW PROJECT",
                        color = Color(0xFF00D67D),
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "VIDEO STUDIO",
                        color = TextSecondary,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                }
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Project Name") },
            trailingIcon = {
                if (title.isNotEmpty()) {
                    IconButton(onClick = { title = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("new_project_title_input")
        )

        Text("Project Category", style = MaterialTheme.typography.titleSmall, color = Color.White)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ProjectCategory.entries.forEach { cat ->
                val selected = category == cat
                FilterChip(
                    selected = selected,
                    onClick = {
                        category = cat
                        aspect = cat.defaultAspect
                        if (cat == ProjectCategory.GREEN_SCREEN) bgPreset = StageBgPreset.CHROMA_GREEN
                    },
                    label = { Text(cat.label) }
                )
            }
        }

        Text("Screen Size & Aspect Ratio", style = MaterialTheme.typography.titleSmall, color = Color.White)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AspectRatioMode.entries.forEach { ratio ->
                val selected = aspect == ratio
                Surface(
                    color = if (selected) Color(0xFF00E676) else StudioSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, if (selected) Color(0xFF00E676) else StudioBorder),
                    modifier = Modifier
                        .height(60.dp)
                        .clickable { aspect = ratio }
                        .testTag("aspect_card_${ratio.name}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = ratio.shortLabel,
                            color = if (selected) Color.Black else Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${ratio.widthPx}×${ratio.heightPx}",
                            fontSize = 10.sp,
                            color = if (selected) Color(0xFF102018) else TextSecondary
                        )
                    }
                }
            }
        }

        Surface(
            color = StudioSurfaceElevated,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Resolution", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    Text(
                        "Composition Size ${aspect.widthPx} × ${aspect.heightPx}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                Text("1080p (FHD)", style = MaterialTheme.typography.titleSmall, color = CyanSecondary)
            }
        }

        Text("Frame Rate", style = MaterialTheme.typography.titleSmall, color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(12, 24, 30, 60).forEach { rate ->
                FilterChip(
                    selected = fps == rate,
                    onClick = { fps = rate },
                    label = { Text("$rate fps") }
                )
            }
        }

        Text("Background", style = MaterialTheme.typography.titleSmall, color = Color.White)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StageBgPreset.entries.forEach { preset ->
                val selected = bgPreset == preset
                Surface(
                    color = if (selected) EmeraldSuccess.copy(alpha = 0.2f) else StudioSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (selected) EmeraldSuccess else StudioBorder),
                    modifier = Modifier.clickable { bgPreset = preset }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(preset.colorHex.toInt()))
                                .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(preset.label, style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        Button(
            onClick = { onCreateProject(title, category, aspect, fps, bgPreset) },
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF00D67D),
                contentColor = Color.Black
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("create_project_confirm_btn")
        ) {
            Text("CREATE PROJECT", fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Cancel")
        }
    }
}
