package com.example.ui.studio

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BuiltInCatalog
import com.example.engine.VectorCharacterRenderer
import com.example.model.BuiltInPropItem
import com.example.model.BuiltInVectorScene
import com.example.model.CharacterCategory
import com.example.model.CharacterLayer
import com.example.model.CharacterTemplate
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextSecondary

@Composable
fun CharacterLibrarySheetContent(
    onAddCharacter: (CharacterTemplate) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<CharacterCategory?>(null) }

    val filtered = remember(search, selectedCategory) {
        BuiltInCatalog.characterTemplates.filter { tmpl ->
            val catOk = selectedCategory == null || tmpl.category == selectedCategory
            val qOk = search.isBlank() ||
                tmpl.name.contains(search, ignoreCase = true) ||
                tmpl.category.displayName.contains(search, ignoreCase = true)
            catOk && qOk
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 6.dp)) {
        Text(
            text = "Characters (${BuiltInCatalog.characterTemplates.size})",
            style = MaterialTheme.typography.titleLarge,
            color = Color.White
        )
        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
            placeholder = { Text("Search characters...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("character_search_input")
        )
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { selectedCategory = null },
                label = { Text("All (${BuiltInCatalog.characterTemplates.size})") }
            )
            CharacterCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.displayName) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CoralPrimary.copy(alpha = 0.25f),
                        selectedLabelColor = CoralPrimary
                    )
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 110.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(filtered, key = { it.id }) { tmpl ->
                CharacterPreviewCard(template = tmpl, onClick = { onAddCharacter(tmpl) })
            }
        }
    }
}

@Composable
private fun CharacterPreviewCard(
    template: CharacterTemplate,
    onClick: () -> Unit
) {
    Surface(
        color = StudioSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, StudioBorder),
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("character_card_${template.id}")
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioSurface)
            ) {
                drawIntoCanvas { c ->
                    val previewLayer = CharacterLayer(
                        id = "prev",
                        templateId = template.id,
                        name = template.name,
                        startTimeSec = 0f,
                        endTimeSec = 10f,
                        startX = 0.5f,
                        startY = 0.65f,
                        endX = 0.5f,
                        endY = 0.65f,
                        scale = 1.6f
                    )
                    VectorCharacterRenderer.renderCharacter(
                        canvas = c.nativeCanvas,
                        layer = previewLayer,
                        stageWidth = size.width,
                        stageHeight = size.height,
                        timeSec = 0.5f,
                        audioAmplitude = 0f,
                        isSelected = false
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = template.name,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = template.category.displayName.substringBefore(' '),
                style = MaterialTheme.typography.labelSmall,
                color = CyanSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ScenesAndPropsSheetContent(
    onSelectScene: (BuiltInVectorScene) -> Unit,
    onAddProp: (BuiltInPropItem) -> Unit,
    onImportGalleryImage: (Uri, Boolean) -> Unit
) {
    var tabIdx by remember { mutableIntStateOf(0) }
    var propSearch by remember { mutableStateOf("") }
    var pendingGalleryAsBg by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onImportGalleryImage(uri, pendingGalleryAsBg)
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        TabRow(selectedTabIndex = tabIdx, containerColor = StudioSurface) {
            Tab(selected = tabIdx == 0, onClick = { tabIdx = 0 }, text = { Text("Scenes (${BuiltInCatalog.vectorScenes.size})") })
            Tab(selected = tabIdx == 1, onClick = { tabIdx = 1 }, text = { Text("Props (${BuiltInCatalog.builtInProps.size})") })
        }
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    pendingGalleryAsBg = true
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.weight(1f).testTag("import_gallery_bg_btn")
            ) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Gallery BG", maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    pendingGalleryAsBg = false
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.weight(1f).testTag("import_gallery_prop_btn")
            ) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Gallery PNG Prop", maxLines = 1)
            }
        }
        Spacer(Modifier.height(8.dp))

        if (tabIdx == 0) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 145.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(BuiltInCatalog.vectorScenes, key = { it.id }) { scene ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StudioBorder),
                        modifier = Modifier
                            .clickable { onSelectScene(scene) }
                            .testTag("scene_card_${scene.id}")
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(68.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color(scene.skyTopHex),
                                                Color(scene.skyBottomHex),
                                                Color(scene.groundTopHex)
                                            )
                                        )
                                    )
                            ) {
                                Text(
                                    text = scene.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .background(Color(0x88000000), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = scene.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.background(StudioSurfaceElevated).fillMaxWidth().padding(8.dp)
                            )
                        }
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = propSearch,
                onValueChange = { propSearch = it },
                placeholder = { Text("Search props...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            val filteredProps = remember(propSearch) {
                BuiltInCatalog.builtInProps.filter {
                    propSearch.isBlank() || it.name.contains(propSearch, ignoreCase = true) ||
                        it.category.contains(propSearch, ignoreCase = true)
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 86.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredProps, key = { it.id }) { prop ->
                    Surface(
                        color = StudioSurfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StudioBorder),
                        modifier = Modifier.clickable { onAddProp(prop) }
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(text = prop.glyph, fontSize = 28.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = prop.name,
                                style = MaterialTheme.typography.labelSmall,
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
}
