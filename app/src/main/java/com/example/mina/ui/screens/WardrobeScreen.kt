package com.example.mina.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.mina.data.CustomOutfitRecord
import com.example.mina.data.ImageStorageHelper
import com.example.mina.data.MinaCatalog
import com.example.mina.data.MinaShynessReactionHelper
import com.example.mina.data.OutfitItem
import com.example.mina.data.UserProfile
import com.example.mina.ui.components.AddCustomOutfitDialog
import com.example.mina.ui.components.MinaOutfitImage
import com.example.mina.ui.theme.MinaSakuraPink
import com.example.mina.ui.theme.MinaVioletDeep
import com.example.mina.ui.theme.MinaVioletPrimary

private data class WardrobeDisplayItem(
    val outfit: OutfitItem,
    val customRecord: CustomOutfitRecord? = null,
    val styleLevel: String = "Comportada"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WardrobeScreen(
    profile: UserProfile,
    customOutfitPath: String?,
    customOutfits: List<CustomOutfitRecord> = emptyList(),
    selectedScenarioId: String? = null,
    onSelectOutfit: (OutfitItem) -> Unit,
    onUploadCustomOutfit: (Uri) -> Unit = {},
    onAddCustomOutfitModel: (
        uri: Uri,
        name: String,
        description: String,
        category: String,
        occasion: String,
        isScenario: Boolean,
        styleLevel: String
    ) -> Unit = { uri, _, _, _, _, _, _ -> onUploadCustomOutfit(uri) },
    onDeleteCustomOutfit: (String) -> Unit = {},
    onSelectCustomScenario: (String?) -> Unit = {},
    onMinaAutonomousChoose: () -> Unit = {},
    onOpenAlbum: () -> Unit = {},
    onBack: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf("Todas") }
    var highlightedOutfitId by remember(profile.selectedOutfitId) {
        mutableStateOf(profile.selectedOutfitId)
    }
    var pendingImageUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingImageUri = uri
        }
    }

    val customOutfitModels = remember(customOutfits) { customOutfits.filter { !it.isScenario } }
    val customScenarios = remember(customOutfits) { customOutfits.filter { it.isScenario } }

    val allDisplayItems = remember(customOutfitModels, selectedCategory) {
        val customEntries = customOutfitModels.map { rec ->
            WardrobeDisplayItem(
                outfit = MinaCatalog.outfitFor(rec.id, customOutfitModels),
                customRecord = rec,
                styleLevel = rec.styleLevel
            )
        }
        val builtInEntries = MinaCatalog.outfits.map { item ->
            WardrobeDisplayItem(
                outfit = item,
                customRecord = null,
                styleLevel = MinaShynessReactionHelper.inferStyleLevel(item.name, item.description, item.occasion)
            )
        }
        val combined = customEntries + builtInEntries
        if (selectedCategory == "Todas") combined else combined.filter { it.outfit.category == selectedCategory }
    }

    val outfitRows = remember(allDisplayItems) { allDisplayItems.chunked(3) }
    val highlightedRecord = customOutfitModels.firstOrNull { it.id == highlightedOutfitId }
    val highlightedOutfit = MinaCatalog.outfitFor(highlightedOutfitId, customOutfitModels)
    val highlightedStyleLevel = highlightedRecord?.styleLevel
        ?: MinaShynessReactionHelper.inferStyleLevel(
            highlightedOutfit.name,
            highlightedOutfit.description,
            highlightedOutfit.occasion
        )
    val highlightedReaction = MinaShynessReactionHelper.evaluateReaction(
        outfitName = highlightedOutfit.name,
        styleLevel = highlightedStyleLevel,
        description = highlightedOutfit.description,
        occasion = highlightedOutfit.occasion,
        isScenario = false
    )

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("wardrobe_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                },
                title = {
                    Text(
                        text = "Guarda-Roupa",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(
                        onClick = onOpenAlbum,
                        modifier = Modifier.testTag("wardrobe_album_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = "Abrir álbum da Mina",
                            tint = MinaSakuraPink
                        )
                    }
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("wardrobe_upload_icon_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = "Adicionar modelo de imagem",
                            tint = MinaSakuraPink
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Underline category tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                MinaCatalog.wardrobeCategories.forEach { category ->
                    val isSelected = category == selectedCategory
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("wardrobe_tab_${category.lowercase()}")
                            .clickable { selectedCategory = category },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = category,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MinaSakuraPink else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (isSelected) {
                                        Brush.horizontalGradient(listOf(MinaVioletPrimary, MinaSakuraPink))
                                    } else {
                                        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                    }
                                )
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (customScenarios.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Meus Cenários / Fundos",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MinaSakuraPink
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(customScenarios, key = { it.id }) { scenario ->
                                    val isActive = selectedScenarioId == scenario.id
                                    ScenarioThumbnailChip(
                                        record = scenario,
                                        isActive = isActive,
                                        onSelect = {
                                            onSelectCustomScenario(if (isActive) null else scenario.id)
                                        },
                                        onDelete = { onDeleteCustomOutfit(scenario.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                items(outfitRows) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { entry ->
                            val isSelected = entry.outfit.id == highlightedOutfitId
                            WardrobeGridTile(
                                entry = entry,
                                isSelected = isSelected,
                                modifier = Modifier.weight(1f),
                                onClick = { highlightedOutfitId = entry.outfit.id },
                                onDelete = entry.customRecord?.let { rec -> { onDeleteCustomOutfit(rec.id) } }
                            )
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                item {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .height(48.dp)
                            .testTag("wardrobe_upload_image_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = null,
                            tint = MinaSakuraPink,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Adicionar Modelo (Roupa ou Cenário)")
                    }
                }
            }

            // Featured selected outfit showcase card
            Card(
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (highlightedReaction.isShy) Color(0xFFFF88BA).copy(alpha = 0.7f) else MinaVioletPrimary.copy(alpha = 0.4f),
                        RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MinaOutfitImage(
                            outfitId = highlightedOutfitId,
                            customOutfitPath = customOutfitPath,
                            customOutfits = customOutfitModels,
                            contentDescription = highlightedOutfit.name,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.5.dp, MinaSakuraPink, RoundedCornerShape(16.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = highlightedOutfit.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MinaSakuraPink.copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = highlightedOutfit.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MinaSakuraPink,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = highlightedOutfit.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (highlightedReaction.isShy) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0x33FF6CA8),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0x88FF88BA), RoundedCornerShape(14.dp))
                                .testTag("wardrobe_shy_reaction_banner")
                        ) {
                            Text(
                                text = highlightedReaction.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(MinaVioletPrimary.copy(alpha = 0.25f))
                            .border(1.dp, MinaSakuraPink.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                            .testTag("wardrobe_mina_choose_button")
                            .clickable { onMinaAutonomousChoose() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Mina, escolha você mesma ♡",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MinaSakuraPink
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(25.dp))
                            .background(
                                Brush.horizontalGradient(listOf(MinaVioletDeep, MinaVioletPrimary, MinaSakuraPink))
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(25.dp))
                            .testTag("wardrobe_select_button")
                            .clickable { onSelectOutfit(highlightedOutfit) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Selecionar",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }

    pendingImageUri?.let { uri ->
        AddCustomOutfitDialog(
            imageUri = uri,
            onDismiss = { pendingImageUri = null },
            onSave = { name, desc, cat, occ, isScenario, style ->
                onAddCustomOutfitModel(uri, name, desc, cat, occ, isScenario, style)
                pendingImageUri = null
            }
        )
    }
}

@Composable
private fun WardrobeGridTile(
    entry: WardrobeDisplayItem,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val outfit = entry.outfit
    val customBitmap = remember(entry.customRecord?.imagePath) {
        entry.customRecord?.imagePath?.let { ImageStorageHelper.loadBitmapFromPath(it) }
    }
    val isShyStyle = entry.styleLevel == "Leve" || entry.styleLevel == "Ousada"

    Box(
        modifier = modifier
            .height(142.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) MinaSakuraPink else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                shape = RoundedCornerShape(16.dp)
            )
            .testTag("wardrobe_item_${outfit.id}")
            .clickable(onClick = onClick)
    ) {
        if (customBitmap != null) {
            Image(
                bitmap = customBitmap.asImageBitmap(),
                contentDescription = outfit.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Image(
                painter = painterResource(id = outfit.drawableRes),
                contentDescription = outfit.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0xBB120820))
                    )
                )
        )

        if (isShyStyle) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xCC3B1033),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
            ) {
                Text(
                    text = if (entry.styleLevel == "Ousada") "😳" else "🥰",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }

        if (onDelete != null) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .testTag("wardrobe_delete_${outfit.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(0xAA1A0A2A)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Remover modelo",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        } else if (isSelected) {
            Surface(
                shape = CircleShape,
                color = MinaSakuraPink,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(22.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selecionada",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            if (entry.customRecord != null) {
                Text(
                    text = "Modelo",
                    style = MaterialTheme.typography.labelSmall,
                    color = MinaSakuraPink,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = outfit.name,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ScenarioThumbnailChip(
    record: CustomOutfitRecord,
    isActive: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    val bmp = remember(record.imagePath) { ImageStorageHelper.loadBitmapFromPath(record.imagePath) }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) MinaVioletPrimary.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) MinaSakuraPink else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                shape = RoundedCornerShape(14.dp)
            )
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onSelect)
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1F0E35)),
                contentAlignment = Alignment.Center
            ) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = record.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = null,
                        tint = MinaSakuraPink,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column {
                Text(
                    text = record.name,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isActive) "Cenário ativo" else record.occasion,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isActive) MinaSakuraPink else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Remover cenário",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
