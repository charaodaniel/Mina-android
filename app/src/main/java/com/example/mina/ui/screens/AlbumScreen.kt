package com.example.mina.ui.screens

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.mina.data.CustomOutfitRecord
import com.example.mina.data.ImageStorageHelper
import com.example.mina.data.MinaCatalog
import com.example.mina.data.MinaShynessReactionHelper
import com.example.mina.data.UserProfile
import com.example.mina.ui.components.AddCustomOutfitDialog
import com.example.mina.ui.components.EditCustomOutfitDialog
import com.example.mina.ui.components.MinaOutfitImage
import com.example.mina.ui.theme.MinaDangerRed
import com.example.mina.ui.theme.MinaSakuraPink
import com.example.mina.ui.theme.MinaVioletDeep
import com.example.mina.ui.theme.MinaVioletPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class AlbumFilter(val label: String, val testTag: String) {
    ALL("Todas", "album_filter_all"),
    OUTFITS("Roupas", "album_filter_outfits"),
    SCENARIOS("Cenários", "album_filter_scenarios"),
    SHY("Tímidas / Ousadas", "album_filter_shy")
}

internal fun filterAlbumRecords(
    records: List<CustomOutfitRecord>,
    filter: AlbumFilter
): List<CustomOutfitRecord> = when (filter) {
    AlbumFilter.ALL -> records
    AlbumFilter.OUTFITS -> records.filter { !it.isScenario }
    AlbumFilter.SCENARIOS -> records.filter { it.isScenario }
    AlbumFilter.SHY -> records.filter {
        !it.isScenario && (it.styleLevel == "Leve" || it.styleLevel == "Ousada")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumScreen(
    profile: UserProfile,
    customOutfitPath: String?,
    customOutfits: List<CustomOutfitRecord>,
    selectedScenarioId: String?,
    onApplyOutfit: (outfitId: String, occasion: String, expression: String) -> Unit,
    onSelectScenario: (String?) -> Unit,
    onAddCustomOutfitModel: (
        uri: Uri,
        name: String,
        description: String,
        category: String,
        occasion: String,
        isScenario: Boolean,
        styleLevel: String
    ) -> Unit,
    onUpdateCustomOutfitModel: (
        recordId: String,
        name: String,
        description: String,
        category: String,
        occasion: String,
        isScenario: Boolean,
        styleLevel: String
    ) -> Unit,
    onDeleteCustomOutfitModel: (String) -> Unit,
    onBack: () -> Unit
) {
    var activeFilter by remember { mutableStateOf(AlbumFilter.ALL) }
    var pendingNewImageUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var showAddSourceDialog by remember { mutableStateOf(false) }
    var cameraErrorText by remember { mutableStateOf<String?>(null) }
    var editingRecord by remember { mutableStateOf<CustomOutfitRecord?>(null) }
    var previewRecord by remember { mutableStateOf<CustomOutfitRecord?>(null) }
    var deletingRecord by remember { mutableStateOf<CustomOutfitRecord?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingNewImageUri = uri
        }
    }

    val takePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (saved && uri != null) {
            pendingNewImageUri = uri
        }
    }

    fun launchCameraForAlbum() {
        runCatching {
            val (uri, _) = com.example.mina.data.MinaDeviceHelper.createTempCameraCapture(context)
            pendingCameraUri = uri
            takePhotoLauncher.launch(uri)
        }.onFailure { err ->
            cameraErrorText = err.localizedMessage ?: "Não foi possível abrir a câmera."
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraForAlbum()
        } else {
            cameraErrorText = "Permissão de câmera necessária para tirar fotos."
        }
    }

    val openPicker = { showAddSourceDialog = true }

    val filteredRecords = remember(customOutfits, activeFilter) {
        filterAlbumRecords(customOutfits, activeFilter)
    }
    val gridRows = remember(filteredRecords) { filteredRecords.chunked(2) }
    val activeScenarioRecord = remember(customOutfits, selectedScenarioId) {
        customOutfits.firstOrNull { it.id == selectedScenarioId }
    }
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("album_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Álbum da Mina",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${customOutfits.size} ${if (customOutfits.size == 1) "foto salva" else "fotos salvas"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = openPicker,
                        modifier = Modifier.testTag("album_add_icon_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = "Adicionar foto ao álbum",
                            tint = MinaSakuraPink
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = openPicker,
                containerColor = MinaVioletPrimary,
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("album_fab_add")
            ) {
                Icon(
                    imageVector = Icons.Default.AddPhotoAlternate,
                    contentDescription = "Adicionar nova foto de roupa ou cenário"
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = navBottomPadding + 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ActiveVisualSummaryCard(
                    profile = profile,
                    customOutfitPath = customOutfitPath,
                    customOutfits = customOutfits,
                    activeScenario = activeScenarioRecord,
                    onClearScenario = { onSelectScenario(null) }
                )
            }

            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(AlbumFilter.entries) { filter ->
                        val count = filterAlbumRecords(customOutfits, filter).size
                        val isSelected = activeFilter == filter
                        FilterChip(
                            selected = isSelected,
                            onClick = { activeFilter = filter },
                            label = {
                                Text(
                                    text = "${filter.label} ($count)",
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MinaVioletPrimary,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag(filter.testTag)
                        )
                    }
                }
            }

            if (filteredRecords.isEmpty()) {
                item {
                    AlbumEmptyStateCard(
                        hasAnyPhotos = customOutfits.isNotEmpty(),
                        activeFilter = activeFilter,
                        onResetFilter = { activeFilter = AlbumFilter.ALL },
                        onAddPhoto = openPicker
                    )
                }
            } else {
                items(gridRows, key = { row -> row.joinToString("-") { it.id } }) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowItems.forEach { record ->
                            val isActive = if (record.isScenario) {
                                selectedScenarioId == record.id
                            } else {
                                profile.selectedOutfitId == record.id
                            }
                            AlbumPhotoCard(
                                record = record,
                                isActive = isActive,
                                onPreview = { previewRecord = record },
                                onApplyOrToggle = {
                                    if (record.isScenario) {
                                        onSelectScenario(if (isActive) null else record.id)
                                    } else {
                                        onApplyOutfit(
                                            record.id,
                                            record.occasion,
                                            profile.selectedExpression
                                        )
                                    }
                                },
                                onEdit = { editingRecord = record },
                                onDelete = { deletingRecord = record },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    if (showAddSourceDialog) {
        AlertDialog(
            onDismissRequest = { showAddSourceDialog = false },
            title = {
                Text(
                    text = "Adicionar foto ao álbum",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            showAddSourceDialog = false
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MinaVioletPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("album_source_gallery_button")
                    ) {
                        Icon(imageVector = Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Escolher da galeria")
                    }
                    OutlinedButton(
                        onClick = {
                            showAddSourceDialog = false
                            if (com.example.mina.data.MinaDeviceHelper.hasCameraPermission(context)) {
                                launchCameraForAlbum()
                            } else {
                                cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("album_source_camera_button")
                    ) {
                        Icon(imageVector = Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Tirar foto com a câmera")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddSourceDialog = false }) {
                    Text("Fechar")
                }
            }
        )
    }

    cameraErrorText?.let { msg ->
        AlertDialog(
            onDismissRequest = { cameraErrorText = null },
            title = { Text("Câmera indisponível") },
            text = { Text(msg) },
            confirmButton = {
                TextButton(onClick = { cameraErrorText = null }) { Text("OK") }
            }
        )
    }

    pendingNewImageUri?.let { uri ->
        AddCustomOutfitDialog(
            imageUri = uri,
            onDismiss = { pendingNewImageUri = null },
            onSave = { name, desc, cat, occ, isScenario, style ->
                onAddCustomOutfitModel(uri, name, desc, cat, occ, isScenario, style)
                pendingNewImageUri = null
            }
        )
    }

    editingRecord?.let { record ->
        EditCustomOutfitDialog(
            record = record,
            onDismiss = { editingRecord = null },
            onSave = { name, desc, cat, occ, isScenario, style ->
                onUpdateCustomOutfitModel(record.id, name, desc, cat, occ, isScenario, style)
                if (previewRecord?.id == record.id) {
                    previewRecord = record.copy(
                        name = name,
                        description = desc,
                        category = cat,
                        occasion = occ,
                        isScenario = isScenario,
                        styleLevel = style
                    )
                }
                editingRecord = null
            }
        )
    }

    previewRecord?.let { record ->
        val isActive = if (record.isScenario) {
            selectedScenarioId == record.id
        } else {
            profile.selectedOutfitId == record.id
        }
        AlbumPreviewDialog(
            record = record,
            isActive = isActive,
            onDismiss = { previewRecord = null },
            onApplyOrToggle = {
                if (record.isScenario) {
                    onSelectScenario(if (isActive) null else record.id)
                } else {
                    onApplyOutfit(record.id, record.occasion, profile.selectedExpression)
                }
                previewRecord = null
            },
            onEdit = {
                editingRecord = record
            },
            onDelete = {
                deletingRecord = record
            }
        )
    }

    deletingRecord?.let { record ->
        AlertDialog(
            onDismissRequest = { deletingRecord = null },
            title = {
                Text(
                    text = "Remover foto do álbum?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Tem certeza que deseja excluir \"${record.name}\"? Essa ação não pode ser desfeita."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCustomOutfitModel(record.id)
                        if (previewRecord?.id == record.id) {
                            previewRecord = null
                        }
                        deletingRecord = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MinaDangerRed,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("album_confirm_delete_button")
                ) {
                    Text("Excluir")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingRecord = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun ActiveVisualSummaryCard(
    profile: UserProfile,
    customOutfitPath: String?,
    customOutfits: List<CustomOutfitRecord>,
    activeScenario: CustomOutfitRecord?,
    onClearScenario: () -> Unit
) {
    val activeOutfit = remember(profile.selectedOutfitId, customOutfits) {
        MinaCatalog.outfitFor(profile.selectedOutfitId, customOutfits)
    }
    val customOutfitRec = remember(profile.selectedOutfitId, customOutfits) {
        customOutfits.firstOrNull { it.id == profile.selectedOutfitId }
    }
    val styleLevel = customOutfitRec?.styleLevel ?: MinaShynessReactionHelper.inferStyleLevel(
        activeOutfit.name,
        activeOutfit.description,
        profile.selectedOccasion
    )
    val isShy = styleLevel == "Leve" || styleLevel == "Ousada" ||
        profile.selectedExpression.equals("Envergonhada", ignoreCase = true)

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MinaSakuraPink.copy(alpha = 0.4f),
                RoundedCornerShape(22.dp)
            )
            .testTag("album_active_summary_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Visual ativo agora",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MinaSakuraPink
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Active outfit slot
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MinaOutfitImage(
                        outfitId = profile.selectedOutfitId,
                        customOutfitPath = customOutfitPath,
                        customOutfits = customOutfits,
                        contentDescription = "Roupa ativa: ${activeOutfit.name}",
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.5.dp, MinaSakuraPink, RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Roupa",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = activeOutfit.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isShy) {
                                if (styleLevel == "Ousada") "😳 Envergonhada" else "🥰 Tímida"
                            } else {
                                profile.selectedOccasion
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isShy) MinaSakuraPink else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            // Active scenario slot
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val scenarioBmp by produceState<Bitmap?>(initialValue = null, activeScenario?.imagePath) {
                    value = activeScenario?.imagePath?.let { path ->
                        withContext(Dispatchers.IO) { ImageStorageHelper.loadBitmapFromPath(path) }
                    }
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(
                            1.dp,
                            if (activeScenario != null) MinaVioletPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                            RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = scenarioBmp
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = activeScenario?.name ?: "Cenário",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Landscape,
                            contentDescription = null,
                            tint = MinaVioletPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cenário",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = activeScenario?.name ?: "Cenário padrão",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (activeScenario != null) {
                    IconButton(
                        onClick = onClearScenario,
                        modifier = Modifier.testTag("album_clear_scenario_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Restaurar cenário padrão",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumPhotoCard(
    record: CustomOutfitRecord,
    isActive: Boolean,
    onPreview: () -> Unit,
    onApplyOrToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, record.imagePath) {
        value = withContext(Dispatchers.IO) {
            ImageStorageHelper.loadBitmapFromPath(record.imagePath)
        }
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier
            .border(
                width = if (isActive) 2.dp else 1.dp,
                color = if (isActive) MinaSakuraPink else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                shape = RoundedCornerShape(18.dp)
            )
            .testTag("album_card_${record.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .background(Color(0xFF1F0E35))
                    .clickable(onClick = onPreview),
                contentAlignment = Alignment.Center
            ) {
                val bmp = bitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = record.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        imageVector = if (record.isScenario) Icons.Default.Image else Icons.Default.Checkroom,
                        contentDescription = null,
                        tint = MinaSakuraPink.copy(alpha = 0.7f),
                        modifier = Modifier.size(36.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color(0x660F061A),
                                0.35f to Color.Transparent,
                                0.75f to Color.Transparent,
                                1f to Color(0xAA0F061A)
                            )
                        )
                )

                // Top-left type + shyness badge
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xCC1E0E36),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    val emojiPrefix = when {
                        record.isScenario -> ""
                        record.styleLevel == "Ousada" -> "😳 "
                        record.styleLevel == "Leve" -> "🥰 "
                        else -> ""
                    }
                    Text(
                        text = "$emojiPrefix${if (record.isScenario) "Cenário" else "Roupa"}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }

                // Top-right Active badge
                if (isActive) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MinaSakuraPink,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Ativo",
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Ativo",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = record.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (record.isScenario) record.occasion else "${record.category} • ${record.occasion}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onApplyOrToggle,
                    modifier = Modifier.testTag("album_apply_${record.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = if (isActive) "Visual ativo" else "Aplicar visual",
                        tint = if (isActive) MinaSakuraPink else MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("album_edit_${record.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Editar foto",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("album_delete_${record.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Excluir foto",
                        tint = MinaDangerRed.copy(alpha = 0.9f)
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumEmptyStateCard(
    hasAnyPhotos: Boolean,
    activeFilter: AlbumFilter,
    onResetFilter: () -> Unit,
    onAddPhoto: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                RoundedCornerShape(22.dp)
            )
            .testTag("album_empty_state")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MinaVioletPrimary.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoLibrary,
                    contentDescription = null,
                    tint = MinaSakuraPink,
                    modifier = Modifier.size(32.dp)
                )
            }
            Text(
                text = if (!hasAnyPhotos) {
                    "Seu álbum ainda está vazio"
                } else {
                    "Nenhuma foto em \"${activeFilter.label}\""
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (!hasAnyPhotos) {
                    "Adicione fotos de roupas e cenários personalizados da Mina para trocar o visual rapidamente quando quiser."
                } else {
                    "Tente outro filtro ou adicione uma nova foto ao álbum."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (hasAnyPhotos) {
                OutlinedButton(
                    onClick = onResetFilter,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Ver todas as fotos")
                }
            }
            Button(
                onClick = onAddPhoto,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MinaVioletPrimary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("album_empty_add_button")
            ) {
                Icon(
                    imageVector = Icons.Default.AddPhotoAlternate,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Adicionar Foto ao Álbum")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlbumPreviewDialog(
    record: CustomOutfitRecord,
    isActive: Boolean,
    onDismiss: () -> Unit,
    onApplyOrToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, record.imagePath) {
        value = withContext(Dispatchers.IO) {
            ImageStorageHelper.loadBitmapFromPath(record.imagePath)
        }
    }
    val reaction = remember(record) {
        MinaShynessReactionHelper.evaluateReaction(
            outfitName = record.name,
            styleLevel = record.styleLevel,
            description = record.description,
            occasion = record.occasion,
            isScenario = record.isScenario
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .border(1.dp, MinaSakuraPink.copy(alpha = 0.45f), RoundedCornerShape(26.dp))
                .testTag("album_preview_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = record.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Fechar prévia"
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 380.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF140822)),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = bitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = record.name,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Icon(
                            imageVector = if (record.isScenario) Icons.Default.Image else Icons.Default.Checkroom,
                            contentDescription = null,
                            tint = MinaSakuraPink,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PreviewMetaChip(if (record.isScenario) "Cenário / Fundo" else "Roupa da Mina")
                    if (!record.isScenario) {
                        PreviewMetaChip(record.category)
                    }
                    PreviewMetaChip(record.occasion)
                    if (!record.isScenario && record.styleLevel != "Comportada") {
                        PreviewMetaChip(
                            if (record.styleLevel == "Ousada") "😳 Ousada" else "🥰 Leve"
                        )
                    }
                }

                if (record.description.isNotBlank()) {
                    Text(
                        text = record.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!record.isScenario && reaction.isShy) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0x33FF6CA8),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0x88FF88BA), RoundedCornerShape(14.dp))
                    ) {
                        Text(
                            text = reaction.message,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                Button(
                    onClick = onApplyOrToggle,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isActive && record.isScenario) MinaVioletDeep else MinaVioletPrimary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("album_preview_apply_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        when {
                            isActive && record.isScenario -> "Desativar cenário"
                            isActive -> "Visual já está ativo"
                            else -> "Usar agora"
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onEdit,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("album_preview_edit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Editar")
                    }
                    OutlinedButton(
                        onClick = onDelete,
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MinaDangerRed),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("album_preview_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Excluir")
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewMetaChip(text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MinaVioletPrimary.copy(alpha = 0.18f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MinaSakuraPink,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
