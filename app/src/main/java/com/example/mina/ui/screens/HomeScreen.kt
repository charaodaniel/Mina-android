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
import androidx.compose.foundation.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.mina.data.AssistantDefaults
import com.example.mina.data.AssistantSheet
import com.example.mina.data.ChatMessage
import com.example.mina.data.CustomOutfitRecord
import com.example.mina.data.ImageStorageHelper
import com.example.mina.data.MinaCatalog
import com.example.mina.data.MinaShynessReactionHelper
import com.example.mina.data.ScreenCaptureResult
import com.example.mina.data.UserProfile
import com.example.mina.ui.components.MinaBlushOverlay
import com.example.mina.ui.components.MinaOutfitImage
import com.example.mina.ui.components.ScreenVisionPickerDialog
import com.example.mina.ui.components.rememberScreenVisionActions
import com.example.mina.ui.theme.MinaOnlineGreen
import com.example.mina.ui.theme.MinaSakuraPink
import com.example.mina.ui.theme.MinaVioletDeep
import com.example.mina.ui.theme.MinaVioletPrimary

@Composable
fun HomeScreen(
    profile: UserProfile,
    customOutfitPath: String?,
    messages: List<ChatMessage>,
    customOutfits: List<CustomOutfitRecord> = emptyList(),
    assistantSheets: Map<String, AssistantSheet> = emptyMap(),
    onSelectAssistantMode: (String, Boolean) -> Unit = { _, _ -> },
    onStartChat: () -> Unit,
    onOpenVoiceChat: () -> Unit,
    onOpenCharacter: () -> Unit,
    onOpenWardrobe: () -> Unit,
    onOpenPersonality: () -> Unit,
    onOpenMemories: () -> Unit,
    onOpenAiModels: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRoom: () -> Unit,
    onOpenManual: () -> Unit = {},
    onOpenAlbum: () -> Unit = {},
    onOpenDevStudio: () -> Unit = {},
    onOpenManu: () -> Unit = {},
    wakeWordEnabled: Boolean = false,
    onToggleWakeWord: (Boolean) -> Unit = {},
    onMinaAutonomousChoose: () -> Unit = {},
    onShareScreenToChat: (ScreenCaptureResult) -> Unit = {},
    onScreenCaptureError: (String) -> Unit = {}
) {
    val minaSheet = assistantSheets["mina"] ?: AssistantDefaults.defaultMinaSheet()
    val manuSheet = assistantSheets["manu"] ?: AssistantDefaults.defaultManuSheet()
    val isManuOnly = !profile.dualModeEnabled && profile.activeAssistant == "manu"
    val isDualMode = profile.dualModeEnabled
    val isMinaOnly = !isDualMode && !isManuOnly

    val outfit = MinaCatalog.outfitFor(profile.selectedOutfitId, customOutfits)
    val customRec = customOutfits.firstOrNull { it.id == profile.selectedOutfitId }
    val activeStyleLevel = customRec?.styleLevel
        ?: MinaShynessReactionHelper.inferStyleLevel(outfit.name, outfit.description, profile.selectedOccasion)
    val shyReaction = MinaShynessReactionHelper.evaluateReaction(
        outfitName = outfit.name,
        styleLevel = activeStyleLevel,
        description = outfit.description,
        occasion = profile.selectedOccasion
    )
    val isBlushing = !isManuOnly && (shyReaction.isShy || profile.selectedExpression.equals("Envergonhada", ignoreCase = true))
    val lastAssistantMsg = messages.lastOrNull { it.resolvedSpeaker() != "user" }
    val lastManuMsg = messages.lastOrNull { it.resolvedSpeaker() == "manu" }
    val lastMinaMsg = messages.lastOrNull { it.resolvedSpeaker() == "mina" }
    val bubbleSpeakerName = when {
        isManuOnly -> "💜 ${manuSheet.name}"
        isDualMode && lastAssistantMsg != null ->
            if (lastAssistantMsg.resolvedSpeaker() == "manu") "💜 ${manuSheet.name}" else "🌸 ${minaSheet.name}"
        isDualMode -> "👥 ${minaSheet.name} & ${manuSheet.name}"
        else -> "🌸 ${minaSheet.name}"
    }
    val lastMinaGreeting = when {
        isManuOnly -> lastManuMsg?.displayBody()
            ?: "E aí! Tô por aqui se quiser papo, código ou companhia 💜"
        isDualMode -> lastAssistantMsg?.displayBody()
            ?: "${minaSheet.name} e ${manuSheet.name} prontas para alternar com você! ♡"
        isBlushing && shyReaction.isShy -> shyReaction.message
        else -> lastMinaMsg?.displayBody() ?: "Oi! Que bom que você voltou. ♡"
    }
    val manuAvatarBitmap = remember(manuSheet.avatarPath) {
        ImageStorageHelper.loadBitmapFromPath(manuSheet.avatarPath)
    }
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var menuExpanded by remember { mutableStateOf(false) }
    var showScreenVisionDialog by remember { mutableStateOf(false) }
    val screenVisionActions = rememberScreenVisionActions(
        onCaptured = onShareScreenToChat,
        onError = onScreenCaptureError
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF130722))
    ) {
        val isCompactViewport = maxHeight < 500.dp

        // Full-bleed edge-to-edge active character artwork
        if (isManuOnly && manuAvatarBitmap != null) {
            Image(
                bitmap = manuAvatarBitmap.asImageBitmap(),
                contentDescription = manuSheet.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            MinaOutfitImage(
                outfitId = profile.selectedOutfitId,
                customOutfitPath = customOutfitPath,
                customOutfits = customOutfits,
                contentDescription = outfit.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }

        // Subtle pink blush aura when Mina is wearing a lighter/bold model or feeling shy
        MinaBlushOverlay(
            visible = isBlushing,
            intensity = if (shyReaction.isShy) shyReaction.blushIntensity else 0.55f,
            badgeLabel = if (shyReaction.badgeLabel.isNotBlank()) shyReaction.badgeLabel else "😳 Envergonhada",
            showBadge = false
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
                    // Subtle Online + "Ei Mina" wake-word indicator on left
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (wakeWordEnabled) MinaVioletPrimary.copy(alpha = 0.55f) else Color(0x661E0E36),
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    if (wakeWordEnabled) MinaSakuraPink.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.16f),
                                    RoundedCornerShape(18.dp)
                                )
                                .testTag("home_wake_word_badge")
                                .clickable { onToggleWakeWord(!wakeWordEnabled) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (wakeWordEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                                    contentDescription = if (wakeWordEnabled) "Desativar Ei Mina" else "Ativar Ei Mina",
                                    tint = if (wakeWordEnabled) MinaSakuraPink else Color.White.copy(alpha = 0.72f),
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Ei Mina",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (wakeWordEnabled) Color.White else Color.White.copy(alpha = 0.82f)
                                )
                            }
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
                            contentDescription = "Abrir menu das assistentes",
                            tint = MinaSakuraPink,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = when {
                                        isDualMode -> "${minaSheet.name} & ${manuSheet.name}"
                                        isManuOnly -> "${manuSheet.name} 💜"
                                        else -> "${minaSheet.name} ♡"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
                                text = when {
                                    isDualMode -> "Turnos alternados"
                                    isManuOnly -> manuSheet.roleTitle
                                    else -> minaSheet.roleTitle
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f),
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                                icon = Icons.Default.Person,
                                label = "Fichas: ${minaSheet.name} & ${manuSheet.name}",
                                testTag = "home_manu_tile",
                                onClick = {
                                    menuExpanded = false
                                    onOpenManu()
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
                            MinaMenuRow(
                                icon = Icons.Default.Weekend,
                                label = "Quarto Virtual",
                                testTag = "home_room_button",
                                onClick = {
                                    menuExpanded = false
                                    onOpenRoom()
                                }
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
                                icon = Icons.Default.Visibility,
                                label = "Ver a Tela & Comentar",
                                testTag = "home_view_screen_tile",
                                onClick = {
                                    menuExpanded = false
                                    showScreenVisionDialog = true
                                }
                            )
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.1f),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                            )
                            MinaMenuRow(
                                icon = Icons.Default.Terminal,
                                label = "Estúdio Dev & Termux",
                                testTag = "home_dev_studio_tile",
                                onClick = {
                                    menuExpanded = false
                                    onOpenDevStudio()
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

            // Bottom stack: Immediate Mina / Manu / Ambas switcher + speech bubble + "Iniciar Conversa ▶"
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (isCompactViewport) 8.dp else 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HomeAssistantModePill(
                        label = "🌸 ${minaSheet.name}",
                        selected = isMinaOnly,
                        testTag = "home_mode_mina",
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectAssistantMode("mina", false) }
                    )
                    HomeAssistantModePill(
                        label = "💜 ${manuSheet.name}",
                        selected = isManuOnly,
                        testTag = "home_mode_manu",
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectAssistantMode("manu", false) }
                    )
                    HomeAssistantModePill(
                        label = "👥 Ambas",
                        selected = isDualMode,
                        testTag = "home_mode_dual",
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectAssistantMode(profile.activeAssistant, true) }
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color(0xCC24113D),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .border(
                                1.dp,
                                MinaSakuraPink.copy(alpha = 0.6f),
                                CircleShape
                            )
                            .clip(CircleShape)
                            .testTag("home_edit_sheets_button")
                            .clickable { onOpenManu() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Editar fichas da Mina e Manu",
                                tint = MinaSakuraPink,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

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
                    Column(
                        modifier = Modifier.padding(
                            horizontal = 14.dp,
                            vertical = if (isCompactViewport) 8.dp else 10.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = bubbleSpeakerName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MinaSakuraPink
                        )
                        Text(
                            text = lastMinaGreeting,
                            style = if (isCompactViewport) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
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

    if (showScreenVisionDialog) {
        ScreenVisionPickerDialog(
            onDismiss = { showScreenVisionDialog = false },
            onCaptureCurrentApp = screenVisionActions.captureInApp,
            onCaptureSystemScreen = screenVisionActions.captureSystemScreen,
            onPickScreenshot = screenVisionActions.pickScreenshot
        )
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

@Composable
private fun HomeAssistantModePill(
    label: String,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (selected) MinaVioletPrimary.copy(alpha = 0.85f) else Color(0xBD1D0D33),
        modifier = modifier
            .height(48.dp)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) MinaSakuraPink else Color.White.copy(alpha = 0.22f),
                shape = RoundedCornerShape(22.dp)
            )
            .clip(RoundedCornerShape(22.dp))
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

