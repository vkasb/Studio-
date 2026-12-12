package com.example.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AspectRatioMode
import com.example.model.ProjectCategory
import com.example.model.StageBgPreset
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextSecondary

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
