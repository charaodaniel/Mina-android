package com.example.mina.ui.screens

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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.mina.data.CustomOutfitRecord
import com.example.mina.data.MinaCatalog
import com.example.mina.data.MinaShynessReactionHelper
import com.example.mina.data.UserProfile
import com.example.mina.ui.components.MinaBlushOverlay
import com.example.mina.ui.components.MinaOutfitImage
import com.example.mina.ui.theme.MinaSakuraPink
import com.example.mina.ui.theme.MinaVioletDeep
import com.example.mina.ui.theme.MinaVioletPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterScreen(
    profile: UserProfile,
    customOutfitPath: String?,
    customOutfits: List<CustomOutfitRecord> = emptyList(),
    onApplyAppearance: (outfitId: String, occasion: String, expression: String) -> Unit,
    onOpenWardrobe: () -> Unit,
    onMinaAutonomousChoose: () -> Unit = {},
    onBack: () -> Unit
) {
    var selectedOutfitId by remember(profile.selectedOutfitId) { mutableStateOf(profile.selectedOutfitId) }
    var selectedOccasion by remember(profile.selectedOccasion) { mutableStateOf(profile.selectedOccasion) }
    var selectedExpression by remember(profile.selectedExpression) { mutableStateOf(profile.selectedExpression) }

    LaunchedEffect(profile.selectedOutfitId, profile.selectedOccasion, profile.selectedExpression) {
        selectedOutfitId = profile.selectedOutfitId
        selectedOccasion = profile.selectedOccasion
        selectedExpression = profile.selectedExpression
    }

    val currentOutfit = MinaCatalog.outfitFor(selectedOutfitId, customOutfits)
    val customRec = customOutfits.firstOrNull { it.id == selectedOutfitId }
    val activeStyle = customRec?.styleLevel
        ?: MinaShynessReactionHelper.inferStyleLevel(currentOutfit.name, currentOutfit.description, selectedOccasion)
    val shyReaction = MinaShynessReactionHelper.evaluateReaction(
        outfitName = currentOutfit.name,
        styleLevel = activeStyle,
        description = currentOutfit.description,
        occasion = selectedOccasion
    )
    val isBlushing = shyReaction.isShy || selectedExpression.equals("Envergonhada", ignoreCase = true)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("character_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                },
                title = {
                    Text(
                        text = "Personagem",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(
                        onClick = onOpenWardrobe,
                        modifier = Modifier.testTag("character_wardrobe_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Checkroom,
                            contentDescription = "Abrir Guarda-Roupa",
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
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero portrait + 4 rounded-portrait Expression thumbnails on right (matching 4th phone)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier
                                .weight(1f)
                                .height(292.dp)
                                .border(
                                    1.dp,
                                    MinaVioletPrimary.copy(alpha = 0.45f),
                                    RoundedCornerShape(24.dp)
                                )
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                MinaOutfitImage(
                                    outfitId = selectedOutfitId,
                                    customOutfitPath = customOutfitPath,
                                    customOutfits = customOutfits,
                                    contentDescription = currentOutfit.name,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                MinaBlushOverlay(
                                    visible = isBlushing,
                                    intensity = if (shyReaction.isShy) shyReaction.blushIntensity else 0.6f,
                                    badgeLabel = if (shyReaction.badgeLabel.isNotBlank()) shyReaction.badgeLabel else "😳 Envergonhada",
                                    badgeAlignment = Alignment.TopStart
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(Color.Transparent, Color(0xCC120820))
                                            )
                                        )
                                )
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = currentOutfit.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "$selectedExpression • $selectedOccasion",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MinaSakuraPink
                                    )
                                }
                            }
                        }

                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(86.dp)
                        ) {
                            MinaCatalog.expressions.forEach { expr ->
                                val isSelected = expr == selectedExpression
                                Box(
                                    modifier = Modifier
                                        .size(67.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) MinaSakuraPink else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .testTag("character_expr_${expr.lowercase()}")
                                        .clickable { selectedExpression = expr }
                                ) {
                                    Image(
                                        painter = painterResource(id = MinaCatalog.expressionDrawableFor(expr)),
                                        contentDescription = expr,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color.Transparent, Color(0xCC120820))
                                                )
                                            )
                                    )
                                    Text(
                                        text = expr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) MinaSakuraPink else Color.White,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = 4.dp, start = 4.dp, end = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 4 Underline Occasion Tabs matching 4th phone ("Dia a Dia | Trabalho | Noite | Dormir")
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MinaCatalog.occasions.forEach { occ ->
                            val isSelected = occ == selectedOccasion
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("character_occasion_${occ.lowercase().replace(" ", "_")}")
                                    .clickable { selectedOccasion = occ },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = occ,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.75f)
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(if (isSelected) MinaSakuraPink else Color.Transparent)
                                )
                            }
                        }
                    }
                }

                // Outfit vertical thumbnails strip matching 4th phone
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(MinaCatalog.outfits, key = { it.id }) { outfit ->
                            val isSelected = outfit.id == selectedOutfitId
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                modifier = Modifier
                                    .width(86.dp)
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) MinaSakuraPink else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .clip(RoundedCornerShape(16.dp))
                                    .testTag("character_outfit_${outfit.id}")
                                    .clickable { selectedOutfitId = outfit.id }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(104.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = outfit.drawableRes),
                                        contentDescription = outfit.name,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                    if (isSelected) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MinaSakuraPink,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(5.dp)
                                                .size(20.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = "Selecionada",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Mina autonomous choice button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MinaVioletPrimary.copy(alpha = 0.22f))
                    .border(1.dp, MinaSakuraPink.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
                    .testTag("character_mina_choose_button")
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

            // Bottom primary CTA: "Aplicar Mudanças ✓"
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .height(52.dp)
                    .shadow(8.dp, RoundedCornerShape(26.dp), spotColor = MinaSakuraPink)
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.horizontalGradient(listOf(MinaVioletDeep, MinaVioletPrimary, MinaSakuraPink))
                    )
                    .testTag("character_apply_button")
                    .clickable {
                        onApplyAppearance(selectedOutfitId, selectedOccasion, selectedExpression)
                    },
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Aplicar Mudanças",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
