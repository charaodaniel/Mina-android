package com.example.mina.ui.components

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.mina.data.CustomOutfitRecord
import com.example.mina.data.ImageStorageHelper
import com.example.mina.data.MinaShynessReactionHelper
import com.example.mina.ui.theme.MinaSakuraPink
import com.example.mina.ui.theme.MinaVioletPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddCustomOutfitDialog(
    imageUri: Uri,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        description: String,
        category: String,
        occasion: String,
        isScenario: Boolean,
        styleLevel: String
    ) -> Unit
) {
    CustomOutfitFormDialog(
        dialogTitle = "Adicionar Modelo de Imagem",
        confirmLabel = "Salvar modelo",
        imageUri = imageUri,
        existingPath = null,
        initialName = "",
        initialDescription = "",
        initialCategory = "Especial",
        initialOccasion = "Dia a Dia",
        initialIsScenario = false,
        initialStyleLevel = "Comportada",
        onDismiss = onDismiss,
        onSave = onSave
    )
}

@Composable
fun EditCustomOutfitDialog(
    record: CustomOutfitRecord,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        description: String,
        category: String,
        occasion: String,
        isScenario: Boolean,
        styleLevel: String
    ) -> Unit
) {
    CustomOutfitFormDialog(
        dialogTitle = "Editar Foto do Álbum",
        confirmLabel = "Salvar alterações",
        imageUri = null,
        existingPath = record.imagePath,
        initialName = record.name,
        initialDescription = record.description,
        initialCategory = record.category,
        initialOccasion = record.occasion,
        initialIsScenario = record.isScenario,
        initialStyleLevel = record.styleLevel,
        onDismiss = onDismiss,
        onSave = onSave
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomOutfitFormDialog(
    dialogTitle: String,
    confirmLabel: String,
    imageUri: Uri?,
    existingPath: String?,
    initialName: String,
    initialDescription: String,
    initialCategory: String,
    initialOccasion: String,
    initialIsScenario: Boolean,
    initialStyleLevel: String,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        description: String,
        category: String,
        occasion: String,
        isScenario: Boolean,
        styleLevel: String
    ) -> Unit
) {
    val context = LocalContext.current
    var name by remember(initialName) { mutableStateOf(initialName) }
    var description by remember(initialDescription) { mutableStateOf(initialDescription) }
    var isScenario by remember(initialIsScenario) { mutableStateOf(initialIsScenario) }
    var category by remember(initialCategory) { mutableStateOf(initialCategory) }
    var occasion by remember(initialOccasion) { mutableStateOf(initialOccasion) }
    var styleLevel by remember(initialStyleLevel) { mutableStateOf(initialStyleLevel) }

    val previewBitmap by produceState<android.graphics.Bitmap?>(initialValue = null, imageUri, existingPath) {
        value = withContext(Dispatchers.IO) {
            when {
                !existingPath.isNullOrBlank() -> ImageStorageHelper.loadBitmapFromPath(existingPath)
                imageUri != null -> runCatching {
                    context.contentResolver.openInputStream(imageUri)?.use { input ->
                        val bytes = input.readBytes()
                        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }
                }.getOrNull()
                else -> null
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = dialogTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, MinaSakuraPink.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = previewBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Prévia da imagem",
                            modifier = Modifier.fillMaxWidth().height(140.dp),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(
                            text = "Prévia da imagem",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = "Tipo do modelo",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TypeTogglePill(
                        label = "Roupa da Mina",
                        icon = Icons.Default.Checkroom,
                        selected = !isScenario,
                        onClick = { isScenario = false },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_type_outfit")
                    )
                    TypeTogglePill(
                        label = "Cenário / Fundo",
                        icon = Icons.Default.Image,
                        selected = isScenario,
                        onClick = { isScenario = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_type_scenario")
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(32) },
                    label = { Text(if (isScenario) "Nome do cenário" else "Nome da roupa") },
                    placeholder = { Text(if (isScenario) "Ex: Praia ao pôr do sol" else "Ex: Vestido de Verão") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_outfit_name_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(100) },
                    label = { Text("Descrição (opcional)") },
                    placeholder = { Text("Ex: Visual leve que criei para a Mina") },
                    singleLine = false,
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (!isScenario) {
                    Text(
                        text = "Categoria",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("Casual", "Formal", "Especial").forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MinaVioletPrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    Text(
                        text = "Reação da Mina ao vestir",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        MinaShynessReactionHelper.styleLevels.forEach { level ->
                            val chipLabel = when (level) {
                                "Leve" -> "Leve (tímida)"
                                "Ousada" -> "Ousada (vergonha)"
                                else -> "Comportada"
                            }
                            FilterChip(
                                selected = styleLevel == level,
                                onClick = { styleLevel = level },
                                label = { Text(chipLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = if (level == "Ousada") Color(0xFFD84C8C) else MinaVioletPrimary,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("custom_style_${level.lowercase()}")
                            )
                        }
                    }
                    if (styleLevel != "Comportada") {
                        Text(
                            text = if (styleLevel == "Ousada") {
                                "😳 A Mina vai ficar corada e envergonhada quando vestir esse modelo!"
                            } else {
                                "🥰 A Mina vai demonstrar uma timidez fofa com esse visual."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MinaSakuraPink
                        )
                    }
                }

                Text(
                    text = "Ocasião / Clima",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MinaShynessReactionHelper.customOccasions.forEach { occ ->
                        FilterChip(
                            selected = occasion == occ,
                            onClick = { occasion = occ },
                            label = { Text(occ) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MinaVioletPrimary,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeName = name.trim().ifBlank {
                        if (isScenario) "Cenário Personalizado" else "Roupa Personalizada"
                    }
                    onSave(safeName, description.trim(), category, occasion, isScenario, styleLevel)
                },
                colors = ButtonDefaults.buttonColors(containerColor = MinaVioletPrimary, contentColor = Color.White),
                modifier = Modifier.testTag("save_custom_outfit_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun TypeTogglePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MinaVioletPrimary.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .height(48.dp)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) MinaSakuraPink else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                shape = RoundedCornerShape(14.dp)
            )
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MinaSakuraPink else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}
