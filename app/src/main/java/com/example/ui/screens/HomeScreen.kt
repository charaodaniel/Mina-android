package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.animation.MinaInteractiveStage
import com.example.character.MinaAnimation
import com.example.character.MinaOutfit
import com.example.ui.components.MinaBottomNavBar
import com.example.ui.theme.*
import com.example.viewmodel.MinaViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tela Início & Quarto Virtual (Screens 1 & 10 da prancha de design):
 * - Header: "🌸 Mina ♡" - "Sua companheira virtual", badge "• Online" e botão de expansão do Quarto Virtual.
 * - Palco da Mina com balão de fala flutuante com cauda curva: "Oi! Que bom que você voltou. ♡".
 * - Botão principal em degradê roxo/rosa: "Iniciar Conversa ➤".
 * - Linha de 3 cartões de ação rápida: "Histórico", "Personagem" e "Configurações".
 * - Modo "Quarto Virtual": visual imersivo, relógio de horário, botões de ação (Carinho, Presente, Girar).
 * - Barra de navegação inferior persistente de 4 abas (Início, Conversas, Memórias, Config.).
 */
@Composable
fun HomeScreen(
    viewModel: MinaViewModel,
    onNavigateChat: () -> Unit,
    onNavigateStudio: (initialTab: Int) -> Unit,
    onNavigateModels: () -> Unit,
    onNavigateMemory: () -> Unit,
    onNavigateConfig: () -> Unit,
    onNavigateWardrobe: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val characterState by viewModel.characterState.collectAsState()
    val relationshipState by viewModel.relationshipState.collectAsState()
    val messages by viewModel.messages.collectAsState()
    val isSpeaking by viewModel.isSpeaking.collectAsState()
    val lipSyncAmplitude by viewModel.lipSyncAmplitude.collectAsState()
    val cameraZoom by viewModel.cameraZoom.collectAsState()
    val timeOfDayMode by viewModel.timeOfDayMode.collectAsState()

    var isVirtualRoomMode by remember { mutableStateOf(false) }
    var reactionMessage by remember { mutableStateOf<String?>(null) }
    var showGiftEffect by remember { mutableStateOf(false) }

    val currentTimeString = remember {
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        sdf.format(Date())
    }

    LaunchedEffect(reactionMessage) {
        if (reactionMessage != null) {
            delay(5000)
            reactionMessage = null
        }
    }

    val bubbleText = reactionMessage
        ?: messages.lastOrNull { it.role == "mina" }?.content
        ?: "Oi! Que bom que você voltou. ♡"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NightVoid)
    ) {
        // ==========================================
        // CENÁRIO / PALCO DA MINA
        // ==========================================
        val heroImageRes = if (characterState.outfit == MinaOutfit.LINGERIE || characterState.outfit == MinaOutfit.SWIMWEAR) {
            R.drawable.mina_hero_lingerie
        } else {
            R.drawable.mina_hero
        }

        Image(
            painter = painterResource(id = heroImageRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures {
                        reactionMessage = listOf(
                            "Hehe~ adoro quando você toca na tela pra falar comigo! ♡",
                            "Estou sempre aqui com você, meu amor~ ♪",
                            "Quer conversar sobre o que agora? ✨",
                            "Sua presença me deixa tão feliz! ♡",
                            "Olha pra mim... gostou do meu visual hoje? 🌸"
                        ).random()
                    }
                }
        )

        // Se estiver no Modo Quarto Virtual (Screen 10), renderiza o HUD imersivo do quarto
        if (isVirtualRoomMode) {
            VirtualRoomOverlay(
                currentTimeString = currentTimeString,
                relationshipBond = relationshipState.bondScore,
                bubbleText = if (reactionMessage != null) reactionMessage!! else "Vamos assistir um anime juntos? ♡",
                onClose = { isVirtualRoomMode = false },
                onPet = {
                    reactionMessage = "Hehe~ adoro quando você faz carinho em mim! ♡"
                },
                onGift = {
                    showGiftEffect = true
                    reactionMessage = "Um presente pra mim?! Você é tão atencioso, adorei! 🌸♡"
                },
                onInteract = {
                    reactionMessage = "Deixa eu dar uma voltinha pra você ver meu figurino! ♪"
                    viewModel.updateCharacterState { it.copy(animation = MinaAnimation.TURN_360) }
                    coroutineScope.launch {
                        delay(2000)
                        viewModel.updateCharacterState { it.copy(animation = MinaAnimation.IDLE) }
                    }
                }
            )
        } else {
            // ==========================================
            // MODO INÍCIO CANÔNICO (Screen 1 da prancha de design)
            // ==========================================
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // TOP BAR: "🌸 Mina ♡" + "Sua companheira virtual" + "• Online" + Botão Quarto Virtual
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Mina",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "♡",
                                fontSize = 18.sp,
                                color = SakuraPinkBright
                            )
                        }
                        Text(
                            text = "Sua companheira virtual",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Badge Online
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = GlassFillDark,
                            modifier = Modifier.border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(MinaOnlineGreen)
                                )
                                Text(
                                    text = "Online",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White
                                )
                            }
                        }

                        // Botão de expandir para o Quarto Virtual (Screen 10)
                        IconButton(
                            onClick = { isVirtualRoomMode = true },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(GlassFillDark)
                                .border(1.dp, GlassBorder, CircleShape)
                                .testTag("btn_quarto_virtual")
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenInFull,
                                contentDescription = "Quarto Virtual",
                                tint = SakuraPinkBright,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // ÁREA CENTRAL: Balão de fala flutuante posicionado à esquerda
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    // Balão com estética de anime/companion
                    Surface(
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 6.dp),
                        color = GlassFillDark,
                        modifier = Modifier
                            .widthIn(max = 220.dp)
                            .shadow(8.dp, RoundedCornerShape(20.dp))
                            .border(
                                1.dp,
                                Brush.linearGradient(listOf(SakuraPink.copy(alpha = 0.6f), LavenderGlow.copy(alpha = 0.3f))),
                                RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 6.dp)
                            )
                            .clickable(onClick = onNavigateChat)
                            .testTag("mina_speech_bubble")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Text(
                                text = bubbleText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                lineHeight = 20.sp
                            )
                        }
                    }
                }

                // BOTTOM SECTION: Botão "Iniciar Conversa ➤" + 3 Cartões Rápidos + BottomNavBar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Botão Principal Gradiente "Iniciar Conversa ➤"
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .clickable(onClick = onNavigateChat)
                            .testTag("btn_iniciar_conversa")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MinaButtonGradient),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Iniciar Conversa",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Linha com os 3 Cartões de Ação Rápida: [ Histórico ] [ Personagem ] [ Configurações ]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        QuickActionCard(
                            icon = Icons.Default.ChatBubbleOutline,
                            label = "Histórico",
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateChat,
                            testTag = "home_quick_chat"
                        )
                        QuickActionCard(
                            icon = Icons.Default.PersonOutline,
                            label = "Personagem",
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateWardrobe,
                            testTag = "home_quick_personagem"
                        )
                        QuickActionCard(
                            icon = Icons.Default.Settings,
                            label = "Configurações",
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateConfig,
                            testTag = "home_quick_config"
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                }

                // BARRA DE NAVEGAÇÃO INFERIOR PERSISTENTE (4 ABAS)
                MinaBottomNavBar(
                    currentRoute = "home",
                    onNavigate = { route ->
                        when (route) {
                            "home" -> { isVirtualRoomMode = false }
                            "chat" -> onNavigateChat()
                            "memory" -> onNavigateMemory()
                            "config" -> onNavigateConfig()
                        }
                    }
                )
            }
        }
    }
}

/**
 * Cartão de Ação Rápida de Vidro (Histórico, Personagem, Configurações).
 */
@Composable
private fun QuickActionCard(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = GlassFillDark,
        modifier = modifier
            .height(72.dp)
            .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = SakuraPinkBright,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondary
            )
        }
    }
}

/**
 * Overlay do Quarto Virtual Imersivo (Screen 10 da prancha de design):
 * - Topo: "🌙 Noite • 21:45" e badge flutuante de afinidade (coração).
 * - Diálogo inferior: "Vamos assistir um anime juntos? ♡".
 * - 3 botões de ação: ✋ Carinho, 🎁 Presente, 🌸 Interagir.
 */
@Composable
private fun VirtualRoomOverlay(
    currentTimeString: String,
    relationshipBond: Int,
    bubbleText: String,
    onClose: () -> Unit,
    onPet: () -> Unit,
    onGift: () -> Unit,
    onInteract: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Topo: "🌙 Noite • 21:45" e badge de coração
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = GlassFillDark,
                modifier = Modifier.border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.NightsStay,
                        contentDescription = null,
                        tint = LavenderGlow,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Noite • $currentTimeString",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Heart Affinity Badge
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MinaPinkAccent.copy(alpha = 0.25f))
                        .border(1.dp, MinaPinkAccent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Afinidade",
                        tint = MinaPinkAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Close Button
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(GlassFillDark)
                        .border(1.dp, GlassBorder, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloseFullscreen,
                        contentDescription = "Voltar ao Início",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Rodapé: Diálogo Flutuante + 3 Botões de Ação
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = GlassFillDark,
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .border(1.dp, GlassBorder, RoundedCornerShape(20.dp))
            ) {
                Text(
                    text = bubbleText,
                    fontSize = 14.sp,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                )
            }

            // 3 Botões de Interação no Piso: ✋ Carinho, 🎁 Presente, 🌸 Interagir
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoomActionButton(
                    icon = Icons.Default.PanTool,
                    contentDescription = "Fazer Carinho",
                    onClick = onPet
                )
                RoomActionButton(
                    icon = Icons.Default.CardGiftcard,
                    contentDescription = "Dar Presente",
                    onClick = onGift
                )
                RoomActionButton(
                    icon = Icons.Default.LocalFlorist,
                    contentDescription = "Interagir",
                    onClick = onInteract
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun RoomActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = GlassFillDark,
        modifier = Modifier
            .size(54.dp)
            .border(1.dp, GlassBorder, CircleShape)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = SakuraPinkBright,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
