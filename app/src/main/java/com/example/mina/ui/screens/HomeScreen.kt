package com.example.mina.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.mina.data.ChatMessage
import com.example.mina.data.MinaCatalog
import com.example.mina.data.UserProfile
import com.example.mina.ui.components.MinaOutfitImage
import com.example.mina.ui.theme.MinaOnlineGreen
import com.example.mina.ui.theme.MinaSakuraPink
import com.example.mina.ui.theme.MinaVioletDeep
import com.example.mina.ui.theme.MinaVioletPrimary

@Composable
fun HomeScreen(
    profile: UserProfile,
    customOutfitPath: String?,
    messages: List<ChatMessage>,
    onStartChat: () -> Unit,
    onOpenVoiceChat: () -> Unit,
    onOpenCharacter: () -> Unit,
    onOpenWardrobe: () -> Unit,
    onOpenPersonality: () -> Unit,
    onOpenMemories: () -> Unit,
    onOpenAiModels: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRoom: () -> Unit,
    onMinaAutonomousChoose: () -> Unit = {}
) {
    val outfit = MinaCatalog.outfitFor(profile.selectedOutfitId)
    val lastMinaGreeting = messages.lastOrNull { it.sender == "mina" }?.text
        ?: "Oi! Que bom que você voltou. ♡"
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var menuExpanded by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF130722))
    ) {
        val isCompactViewport = maxHeight < 500.dp

        // Full-bleed edge-to-edge Mina artwork
        MinaOutfitImage(
            outfitId = profile.selectedOutfitId,
            customOutfitPath = customOutfitPath,
            contentDescription = outfit.name,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        // Subtle twilight scrims at top & bottom for readability while keeping Mina unobstructed
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0xBA150726),
                        0.18f to Color(0x33150726),
                        0.55f to Color.Transparent,
                        0.76f to Color(0x88160828),
                        1.0f to Color(0xEC120720)
                    )
                )
        )

        // Tap-outside backdrop when menu is expanded
        if (menuExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x660D041A))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { menuExpanded = false }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = topInset + if (isCompactViewport) 8.dp else 12.dp,
                    bottom = if (isCompactViewport) 12.dp else 20.dp
                ),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Clean minimal top bar: Online status on left, collapsible "Mina ♡" menu button on top-right
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Subtle Online indicator on left
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0x771E0E36),
                        modifier = Modifier.border(
                            1.dp,
                            Color.White.copy(alpha = 0.16f),
                            RoundedCornerShape(18.dp)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(MinaOnlineGreen)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Online",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = Color.White
                            )
                        }
                    }

                    // Top-right "Mina ♡" collapsible menu button maintaining the exact clean appearance
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (menuExpanded) Color(0xCC2A1449) else Color(0x551B0B32)
                            )
                            .border(
                                1.dp,
                                if (menuExpanded) MinaSakuraPink.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.16f),
                                RoundedCornerShape(18.dp)
                            )
                            .testTag("home_mina_menu_button")
                            .clickable { menuExpanded = !menuExpanded }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalFlorist,
                            contentDescription = "Abrir menu da Mina",
                            tint = MinaSakuraPink,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Mina ♡",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Icon(
                                    imageVector = if (menuExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = if (menuExpanded) "Ocultar menu" else "Mostrar menu",
                                    tint = MinaSakuraPink,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "Sua companheira virtual",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f),
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }

                // Collapsible frosted-glass menu containing Personagem, Configurações, Quarto, Memórias, etc.
                AnimatedVisibility(
                    visible = menuExpanded,
                    enter = fadeIn() + slideInVertically { -it / 4 },
                    exit = fadeOut() + slideOutVertically { -it / 4 }
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xEC1E0E36),
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .widthIn(min = 236.dp, max = 276.dp)
                            .shadow(18.dp, RoundedCornerShape(22.dp), spotColor = MinaVioletPrimary)
                            .border(
                                1.dp,
                                MinaSakuraPink.copy(alpha = 0.45f),
                                RoundedCornerShape(22.dp)
                            )
                            .testTag("home_mina_menu_drawer")
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 6.dp)
                        ) {
                            MinaMenuRow(
                                icon = Icons.Default.Face,
                                label = "Personalizar Personagem",
                                testTag = "home_character_tile",
                                onClick = {
                                    menuExpanded = false
                                    onOpenCharacter()
                                }
                            )
                            MinaMenuRow(
                                icon = Icons.Default.Checkroom,
                                label = "Guarda-Roupa",
                                testTag = "home_wardrobe_tile",
                                onClick = {
                                    menuExpanded = false
                                    onOpenWardrobe()
                                }
                            )
                            MinaMenuRow(
                                icon = Icons.Default.AutoAwesome,
                                label = "Mina, Escolha seu Figurino & Cenário",
                                testTag = "home_mina_choose_outfit_tile",
                                onClick = {
                                    menuExpanded = false
                                    onMinaAutonomousChoose()
                                }
                            )
                            MinaMenuRow(
                                icon = Icons.Default.Psychology,
                                label = "Personalidade",
                                testTag = "home_personality_tile",
                                onClick = {
                                    menuExpanded = false
                                    onOpenPersonality()
                                }
                            )
                            MinaMenuRow(
                                icon = Icons.Default.Weekend,
                                label = "Quarto Virtual",
                                testTag = "home_room_button",
                                onClick = {
                                    menuExpanded = false
                                    onOpenRoom()
                                }
                            )
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.1f),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                            )
                            MinaMenuRow(
                                icon = Icons.Default.AutoStories,
                                label = "Memórias ♡",
                                testTag = "home_memories_tile",
                                onClick = {
                                    menuExpanded = false
                                    onOpenMemories()
                                }
                            )
                            MinaMenuRow(
                                icon = Icons.Default.History,
                                label = "Histórico de Conversas",
                                testTag = "home_history_tile",
                                onClick = {
                                    menuExpanded = false
                                    onStartChat()
                                }
                            )
                            MinaMenuRow(
                                icon = Icons.Default.Mic,
                                label = "Conversa por Voz",
                                testTag = "home_voice_tile",
                                onClick = {
                                    menuExpanded = false
                                    onOpenVoiceChat()
                                }
                            )
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.1f),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                            )
                            MinaMenuRow(
                                icon = Icons.Default.Memory,
                                label = "Modelos de IA",
                                testTag = "home_ai_models_tile",
                                onClick = {
                                    menuExpanded = false
                                    onOpenAiModels()
                                }
                            )
                            MinaMenuRow(
                                icon = Icons.Default.Settings,
                                label = "Configurações",
                                testTag = "home_settings_tile",
                                onClick = {
                                    menuExpanded = false
                                    onOpenSettings()
                                }
                            )
                        }
                    }
                }
            }

            // Ultra-clean bottom stack: ONLY speech bubble + "Iniciar Conversa ▶"
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (isCompactViewport) 8.dp else 12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomEnd = 18.dp,
                        bottomStart = 4.dp
                    ),
                    color = Color(0xCC2C154B),
                    modifier = Modifier.border(
                        1.dp,
                        MinaSakuraPink.copy(alpha = 0.55f),
                        RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomEnd = 18.dp,
                            bottomStart = 4.dp
                        )
                    )
                ) {
                    Text(
                        text = lastMinaGreeting,
                        style = if (isCompactViewport) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(
                            horizontal = 14.dp,
                            vertical = if (isCompactViewport) 8.dp else 10.dp
                        )
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isCompactViewport) 50.dp else 54.dp)
                        .shadow(14.dp, RoundedCornerShape(27.dp), spotColor = MinaSakuraPink)
                        .clip(RoundedCornerShape(27.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(MinaVioletDeep, MinaVioletPrimary, Color(0xFFD96DFF))
                            )
                        )
                        .border(1.2.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(27.dp))
                        .testTag("home_start_chat_button")
                        .clickable { onStartChat() },
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Iniciar Conversa",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MinaMenuRow(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MinaSakuraPink,
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
