package com.example.mina.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.mina.data.MinaCatalog
import com.example.mina.data.UserProfile
import com.example.mina.ui.theme.MinaSakuraPink
import com.example.mina.ui.theme.MinaVioletDeep
import com.example.mina.ui.theme.MinaVioletPrimary
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalityScreen(
    profile: UserProfile,
    onSavePersonality: (
        affection: Int,
        playfulness: Int,
        shyness: Int,
        initiative: Int,
        conversationStyle: String,
        moreAffectionate: Boolean,
        tellJokes: Boolean
    ) -> Unit,
    onBack: () -> Unit
) {
    var affection by remember(profile.affection) { mutableFloatStateOf(profile.affection.toFloat()) }
    var playfulness by remember(profile.playfulness) { mutableFloatStateOf(profile.playfulness.toFloat()) }
    var shyness by remember(profile.shyness) { mutableFloatStateOf(profile.shyness.toFloat()) }
    var initiative by remember(profile.initiative) { mutableFloatStateOf(profile.initiative.toFloat()) }
    var conversationStyle by remember(profile.conversationStyle) { mutableStateOf(profile.conversationStyle) }
    var moreAffectionate by remember(profile.moreAffectionate) { mutableStateOf(profile.moreAffectionate) }
    var tellJokes by remember(profile.tellJokes) { mutableStateOf(profile.tellJokes) }

    LaunchedEffect(profile) {
        affection = profile.affection.toFloat()
        playfulness = profile.playfulness.toFloat()
        shyness = profile.shyness.toFloat()
        initiative = profile.initiative.toFloat()
        conversationStyle = profile.conversationStyle
        moreAffectionate = profile.moreAffectionate
        tellJokes = profile.tellJokes
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("personality_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                },
                title = {
                    Text(
                        text = "Personalidade",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MinaVioletPrimary.copy(alpha = 0.45f),
                                RoundedCornerShape(22.dp)
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TraitSliderRow(
                                label = "Carinho",
                                icon = Icons.Default.Favorite,
                                value = affection,
                                onValueChange = { affection = it }
                            )
                            TraitSliderRow(
                                label = "Brincadeira",
                                icon = Icons.Default.EmojiEmotions,
                                value = playfulness,
                                onValueChange = { playfulness = it }
                            )
                            TraitSliderRow(
                                label = "Timidez",
                                icon = Icons.Default.Visibility,
                                value = shyness,
                                onValueChange = { shyness = it }
                            )
                            TraitSliderRow(
                                label = "Iniciativa",
                                icon = Icons.Default.AutoAwesome,
                                value = initiative,
                                onValueChange = { initiative = it }
                            )
                        }
                    }
                }

                // Conversation Style segmented chips
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Estilo de Conversa",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MinaCatalog.conversationStyles.forEach { style ->
                                val isSelected = style == conversationStyle
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(
                                            if (isSelected) {
                                                Brush.horizontalGradient(listOf(MinaVioletDeep, MinaVioletPrimary))
                                            } else {
                                                Brush.horizontalGradient(
                                                    listOf(
                                                        MaterialTheme.colorScheme.surfaceVariant,
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                    )
                                                )
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            if (isSelected) MinaSakuraPink else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                            RoundedCornerShape(24.dp)
                                        )
                                        .testTag("personality_style_${style.lowercase()}")
                                        .clickable { conversationStyle = style },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = style,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Active Personality Modules Card
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MinaSakuraPink.copy(alpha = 0.5f),
                                RoundedCornerShape(22.dp)
                            )
                            .testTag("personality_modules_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "🌸",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Modo Íntimo Secreto Ativo",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MinaSakuraPink
                                )
                            }
                            Text(
                                text = "Mina combina suas três facetas naturalmente em qualquer conversa:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("💕 Carinhosa", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                Text("😏 Provocante", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                Text("🔥 Ousada", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Módulos modulares sincronizados:\n• mina_core.md • mina_intimate.md\n• mina_memory.md • mina_behavior.md",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }

                // Behavior switches
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                RoundedCornerShape(20.dp)
                            )
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Ser mais carinhosa",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Switch(
                                    checked = moreAffectionate,
                                    onCheckedChange = { moreAffectionate = it },
                                    colors = SwitchDefaults.colors(checkedTrackColor = MinaVioletPrimary),
                                    modifier = Modifier.testTag("personality_affectionate_switch")
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Fazer piadas",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Switch(
                                    checked = tellJokes,
                                    onCheckedChange = { tellJokes = it },
                                    colors = SwitchDefaults.colors(checkedTrackColor = MinaVioletPrimary),
                                    modifier = Modifier.testTag("personality_jokes_switch")
                                )
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.horizontalGradient(listOf(MinaVioletDeep, MinaVioletPrimary, MinaSakuraPink))
                    )
                    .testTag("personality_save_button")
                    .clickable {
                        onSavePersonality(
                            affection.roundToInt(),
                            playfulness.roundToInt(),
                            shyness.roundToInt(),
                            initiative.roundToInt(),
                            conversationStyle,
                            moreAffectionate,
                            tellJokes
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Uma Mina ainda mais do seu jeito ♡",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun TraitSliderRow(
    label: String,
    icon: ImageVector,
    value: Float,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MinaSakuraPink,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = "${value.roundToInt()}%",
                style = MaterialTheme.typography.labelLarge,
                color = MinaSakuraPink
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = MinaSakuraPink,
                activeTrackColor = MinaVioletPrimary,
                inactiveTrackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            )
        )
    }
}
