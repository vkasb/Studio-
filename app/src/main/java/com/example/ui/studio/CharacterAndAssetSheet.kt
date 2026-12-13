package com.example.ui.studio

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.local.BuiltInCatalog
import com.example.data.local.CachedAssetEntity
import com.example.engine.VectorCharacterRenderer
import com.example.model.BuiltInPropItem
import com.example.model.BuiltInVectorScene
import com.example.model.CharacterCategory
import com.example.model.CharacterLayer
import com.example.model.CharacterTemplate
import com.example.model.OnlineAssetCategory
import com.example.model.OnlineMediaResult
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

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

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Text(
            text = "109 Procedural Vector Characters",
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White
        )
        Text(
            text = "Tap any character to add to stage simultaneously",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
            placeholder = { Text("Search Kisan, Maharaja, Bhoot, ISRO, Rishi...") },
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
        border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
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
            Tab(selected = tabIdx == 0, onClick = { tabIdx = 0 }, text = { Text("18 Vector Scenes") })
            Tab(selected = tabIdx == 1, onClick = { tabIdx = 1 }, text = { Text("216 Offline Props") })
        }
        Spacer(Modifier.height(8.dp))

        // Gallery Photo Picker Row (zero storage permissions!)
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
                        border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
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
                placeholder = { Text("Search 216 props (Tree, Rocket, Sword, Diya...)") },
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
                        border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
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

private enum class OnlinePreviewMotion(val label: String) {
    IDLE("Idle"),
    WALK("Walk"),
    TALK("Talk"),
    HAPPY("Happy"),
    SURPRISED("Surprised")
}

@Composable
fun OnlineMediaSearchSheetContent(
    onlineImages: List<OnlineMediaResult>,
    onlineAudio: List<OnlineMediaResult>,
    cachedAssets: List<CachedAssetEntity>,
    selectedCategory: OnlineAssetCategory,
    isSearching: Boolean,
    downloadingId: String?,
    downloadProgress: Float,
    downloadError: String?,
    previewingAudioUrl: String?,
    onSearchImages: (String, Boolean, OnlineAssetCategory) -> Unit,
    onSearchAudio: (String) -> Unit,
    onToggleAudioPreview: (String) -> Unit,
    onDownloadAndImport: (OnlineMediaResult, Boolean, Boolean) -> Unit,
    onClearDownloadError: () -> Unit,
    onApplyCachedAsset: (CachedAssetEntity, Boolean) -> Unit
) {
    var tabIdx by remember { mutableIntStateOf(0) }
    var activeCategory by remember(selectedCategory) { mutableStateOf(selectedCategory) }
    var query by remember { mutableStateOf("cartoon character png") }
    var illustrationsOnly by remember { mutableStateOf(true) }
    var previewItem by remember { mutableStateOf<OnlineMediaResult?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Text(
            text = "Copyright-Free Media Search",
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White
        )
        Text(
            text = "Openverse & Wikimedia Commons (Commercial CC0/CC-BY) • Full Resolution",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
        Spacer(Modifier.height(6.dp))

        TabRow(selectedTabIndex = tabIdx, containerColor = StudioSurface) {
            Tab(selected = tabIdx == 0, onClick = { tabIdx = 0 }, text = { Text("Library Assets") })
            Tab(selected = tabIdx == 1, onClick = { tabIdx = 1 }, text = { Text("Music & SFX") })
            Tab(selected = tabIdx == 2, onClick = { tabIdx = 2 }, text = { Text("Offline (${cachedAssets.size})") })
        }

        Spacer(Modifier.height(8.dp))

        if (tabIdx != 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text(if (tabIdx == 0) "Search characters, cars, props, backgrounds..." else "Search cinematic, flute, epic...")
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("online_search_input")
                )
                Button(
                    onClick = {
                        if (tabIdx == 0) onSearchImages(query, illustrationsOnly, activeCategory)
                        else onSearchAudio(query)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary, contentColor = Color.Black),
                    modifier = Modifier.height(52.dp).testTag("online_search_btn")
                ) {
                    Icon(Icons.Default.Search, contentDescription = "Search")
                }
            }

            if (tabIdx == 0) {
                // Category Filter Chips: All / Characters / Vehicles / Objects / BG Photos
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OnlineAssetCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = activeCategory == cat,
                            onClick = {
                                activeCategory = cat
                                query = cat.defaultQuery
                                if (cat == OnlineAssetCategory.BACKGROUNDS) illustrationsOnly = false
                                else illustrationsOnly = true
                                onSearchImages(query, illustrationsOnly, cat)
                            },
                            label = { Text(cat.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanSecondary.copy(alpha = 0.24f),
                                selectedLabelColor = CyanSecondary
                            ),
                            modifier = Modifier.testTag("online_cat_${cat.name.lowercase()}")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = illustrationsOnly,
                        onClick = { illustrationsOnly = true },
                        label = { Text("Vectors / Clipart") }
                    )
                    FilterChip(
                        selected = !illustrationsOnly,
                        onClick = { illustrationsOnly = false },
                        label = { Text("All Photos") }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (isSearching) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CyanSecondary)
            }
        } else {
            when (tabIdx) {
                0 -> {
                    if (onlineImages.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text(
                                "Tap a category chip or Search to browse real copyright-free characters, vehicles, objects & backgrounds.",
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(onlineImages, key = { it.id }) { item ->
                                val isDownloadingThis = downloadingId == item.id
                                Surface(
                                    color = StudioSurfaceElevated,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, StudioBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onClearDownloadError()
                                            previewItem = item
                                        }
                                        .testTag("online_item_${item.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(68.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFF23283B)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AsyncImage(
                                                model = item.previewUrl,
                                                contentDescription = item.title,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize().padding(4.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            val dimLabel = if (item.widthPx > 0 && item.heightPx > 0) " • ${item.widthPx}×${item.heightPx}" else ""
                                            Text("${item.sourceProvider} • ${item.license}$dimLabel", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess, maxLines = 1)
                                            Text(item.creator, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
                                            if (isDownloadingThis) {
                                                Spacer(Modifier.height(4.dp))
                                                LinearProgressIndicator(
                                                    progress = { downloadProgress.coerceIn(0.05f, 1f) },
                                                    color = EmeraldSuccess,
                                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                                                )
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Button(
                                                    onClick = { onDownloadAndImport(item, false, false) },
                                                    enabled = downloadingId == null,
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier.height(32.dp)
                                                ) {
                                                    Text(if (isDownloadingThis) "${(downloadProgress * 100).roundToInt()}%" else "+ Prop", style = MaterialTheme.typography.labelSmall)
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        onClearDownloadError()
                                                        previewItem = item
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier.height(32.dp)
                                                ) {
                                                    Text("Preview", style = MaterialTheme.typography.labelSmall)
                                                }
                                                OutlinedButton(
                                                    onClick = { onDownloadAndImport(item, true, false) },
                                                    enabled = downloadingId == null,
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier.height(32.dp)
                                                ) {
                                                    Text("Set BG", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    if (onlineAudio.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text("Search copyright-free BGM & sound effects from Openverse Audio API.", color = TextSecondary, textAlign = TextAlign.Center)
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(onlineAudio, key = { it.id }) { item ->
                                val isPreviewing = previewingAudioUrl == item.previewUrl
                                Surface(
                                    color = StudioSurfaceElevated,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, StudioBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { onToggleAudioPreview(item.previewUrl) },
                                            modifier = Modifier.size(44.dp).background(CyanSecondary.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
                                        ) {
                                            Icon(
                                                if (isPreviewing) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                contentDescription = "Preview Audio",
                                                tint = CyanSecondary
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${item.durationSec.toInt()}s • ${item.license} • ${item.creator}", style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
                                        }
                                        Button(
                                            onClick = { onDownloadAndImport(item, false, false) },
                                            enabled = downloadingId == null,
                                            colors = ButtonDefaults.buttonColors(containerColor = AmberTertiary, contentColor = Color.Black)
                                        ) {
                                            Icon(Icons.Default.CloudDownload, contentDescription = "Use BGM", modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (downloadingId == item.id) "..." else "Use")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(cachedAssets, key = { it.id }) { asset ->
                            Surface(
                                color = StudioSurfaceElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, StudioBorder)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        if (asset.isAudio) Icons.Default.MusicNote else Icons.Default.Image,
                                        contentDescription = null,
                                        tint = if (asset.isAudio) CyanSecondary else EmeraldSuccess
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(asset.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1)
                                        Text("${asset.sourceProvider} • Cached Offline", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                                    }
                                    if (asset.isAudio) {
                                        Button(onClick = { onApplyCachedAsset(asset, false) }) { Text("Add BGM") }
                                    } else {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Button(onClick = { onApplyCachedAsset(asset, false) }) { Text("+Prop") }
                                            OutlinedButton(onClick = { onApplyCachedAsset(asset, true) }) { Text("BG") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    previewItem?.let { item ->
        OnlineAssetPreviewDialog(
            item = item,
            isDownloading = downloadingId == item.id,
            downloadProgress = downloadProgress,
            downloadError = downloadError,
            onDownloadAndImport = { asBg, asChar ->
                onDownloadAndImport(item, asBg, asChar)
            },
            onDismiss = { previewItem = null }
        )
    }
}

@Composable
private fun OnlineAssetPreviewDialog(
    item: OnlineMediaResult,
    isDownloading: Boolean,
    downloadProgress: Float,
    downloadError: String?,
    onDownloadAndImport: (Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var zoom by remember(item.id) { mutableStateOf(1f) }
    var panOffset by remember(item.id) { mutableStateOf(Offset.Zero) }
    var previewMotion by remember(item.id) { mutableStateOf(OnlinePreviewMotion.IDLE) }

    val infTransition = rememberInfiniteTransition(label = "online_preview_anim")
    val animPhase by infTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    val motionTx = when (previewMotion) {
        OnlinePreviewMotion.WALK -> sin(animPhase) * 18f
        else -> 0f
    }
    val motionTy = when (previewMotion) {
        OnlinePreviewMotion.IDLE -> sin(animPhase) * 4f
        OnlinePreviewMotion.WALK -> -abs(sin(animPhase * 2f)) * 12f
        OnlinePreviewMotion.TALK -> sin(animPhase * 3f) * 3f
        OnlinePreviewMotion.HAPPY -> -abs(sin(animPhase * 2f)) * 16f
        OnlinePreviewMotion.SURPRISED -> -abs(cos(animPhase * 2f)) * 8f
    }
    val motionRot = when (previewMotion) {
        OnlinePreviewMotion.IDLE -> sin(animPhase) * 1.2f
        OnlinePreviewMotion.WALK -> sin(animPhase * 2f) * 4.5f
        OnlinePreviewMotion.TALK -> sin(animPhase * 3f) * 2.5f
        OnlinePreviewMotion.HAPPY -> sin(animPhase * 2f) * 6f
        OnlinePreviewMotion.SURPRISED -> -4f + sin(animPhase * 4f) * 2f
    }
    val motionScale = when (previewMotion) {
        OnlinePreviewMotion.SURPRISED -> 1.08f
        else -> 1f
    }

    Dialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFF171B2B),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, StudioBorder),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 680.dp)
                .testTag("online_asset_preview_dialog")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val dims = if (item.widthPx > 0 && item.heightPx > 0) "${item.widthPx}×${item.heightPx} • " else ""
                        Text(
                            text = "$dims${item.sourceProvider} • ${item.license}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSuccess
                        )
                    }
                    IconButton(onClick = { if (!isDownloading) onDismiss() }) {
                        Icon(Icons.Default.Close, contentDescription = "Close Preview", tint = TextSecondary)
                    }
                }

                // Checkerboard Full-Quality Preview Viewport with Pinch & Motion
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
                        .pointerInput(item.id) {
                            detectTransformGestures { _, pan, zChange, _ ->
                                zoom = (zoom * zChange).coerceIn(0.5f, 4.0f)
                                panOffset += pan
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cell = 20.dp.toPx()
                        val cols = (size.width / cell).toInt() + 1
                        val rows = (size.height / cell).toInt() + 1
                        for (r in 0 until rows) {
                            for (c in 0 until cols) {
                                drawRect(
                                    color = if ((r + c) % 2 == 0) Color(0xFF202538) else Color(0xFF293048),
                                    topLeft = Offset(c * cell, r * cell),
                                    size = Size(cell, cell)
                                )
                            }
                        }
                    }

                    AsyncImage(
                        model = item.downloadUrl.ifBlank { item.previewUrl },
                        contentDescription = item.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp)
                            .graphicsLayer {
                                scaleX = zoom * motionScale
                                scaleY = zoom * motionScale
                                translationX = panOffset.x + motionTx
                                translationY = panOffset.y + motionTy
                                rotationZ = motionRot
                            }
                    )

                    // Zoom & Live Badge Controls
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .background(Color(0xBB0D111C), RoundedCornerShape(8.dp))
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { zoom = (zoom - 0.25f).coerceIn(0.5f, 4f) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        Text("${(zoom * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        IconButton(
                            onClick = { zoom = (zoom + 0.25f).coerceIn(0.5f, 4f) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = {
                                zoom = 1f
                                panOffset = Offset.Zero
                            },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = "Reset View", tint = CyanSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // Live Motion & Expression Preview Strip
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Test Motion:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    OnlinePreviewMotion.entries.forEach { motion ->
                        FilterChip(
                            selected = previewMotion == motion,
                            onClick = { previewMotion = motion },
                            label = { Text(motion.label) }
                        )
                    }
                }

                if (isDownloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { downloadProgress.coerceIn(0.05f, 1f) },
                            color = EmeraldSuccess,
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                        )
                        Text(
                            text = "Downloading full-resolution asset... ${(downloadProgress * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSuccess
                        )
                    }
                }

                if (!downloadError.isNullOrBlank()) {
                    Text(
                        text = downloadError,
                        style = MaterialTheme.typography.labelSmall,
                        color = CrimsonError
                    )
                }

                // Import Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onDownloadAndImport(false, false) },
                        enabled = !isDownloading,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberTertiary, contentColor = Color.Black),
                        modifier = Modifier.weight(1f).height(44.dp).testTag("preview_add_prop_btn")
                    ) {
                        Text("+ Prop", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Button(
                        onClick = { onDownloadAndImport(false, true) },
                        enabled = !isDownloading,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00D67D), contentColor = Color.Black),
                        modifier = Modifier.weight(1.3f).height(44.dp).testTag("preview_add_char_btn")
                    ) {
                        Icon(Icons.Default.AccessibilityNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("As Character", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onDownloadAndImport(true, false) },
                        enabled = !isDownloading,
                        modifier = Modifier.weight(1f).height(44.dp).testTag("preview_set_bg_btn")
                    ) {
                        Text("Set BG", maxLines = 1)
                    }
                }
            }
        }
    }
}

