package com.example.mina.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.mina.data.AssistantDefaults
import com.example.mina.data.AssistantSheet
import com.example.mina.data.CustomOutfitRecord
import com.example.mina.data.ImageStorageHelper
import com.example.mina.data.MinaCatalog
import com.example.mina.data.MinaShynessReactionHelper
import com.example.mina.data.UserProfile
import com.example.mina.ui.RoomState
import com.example.mina.ui.components.MinaBlushOverlay
import com.example.mina.ui.components.MinaOutfitImage
import com.example.mina.ui.theme.MinaSakuraPink
import com.example.mina.ui.theme.MinaVioletDeep
import com.example.mina.ui.theme.MinaVioletPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VirtualRoomScreen(
    profile: UserProfile,
    customOutfitPath: String?,
    customOutfits: List<CustomOutfitRecord> = emptyList(),
    assistantSheets: Map<String, AssistantSheet> = emptyMap(),
    roomState: RoomState,
    onSelectAssistantMode: (String, Boolean) -> Unit = { _, _ -> },
    onAction: (String) -> Unit,
    onOpenWardrobe: () -> Unit,
    onOpenChat: () -> Unit,
    onBack: () -> Unit
) {
    val minaSheet = assistantSheets["mina"] ?: AssistantDefaults.defaultMinaSheet()
    val manuSheet = assistantSheets["manu"] ?: AssistantDefaults.defaultManuSheet()
    val isManuOnly = !profile.dualModeEnabled && profile.activeAssistant == "manu"
    val isMinaOnly = !profile.dualModeEnabled && profile.activeAssistant != "manu"
    val isDualMode = profile.dualModeEnabled
    val showingManuVisual = isManuOnly || (isDualMode && roomState.activeSpeaker == "manu")
    val manuAvatarBitmap = remember(manuSheet.avatarPath) {
        ImageStorageHelper.loadBitmapFromPath(manuSheet.avatarPath)
    }

    val outfit = MinaCatalog.outfitFor(profile.selectedOutfitId, customOutfits)
    val customRec = customOutfits.firstOrNull { it.id == profile.selectedOutfitId }
    val activeStyle = customRec?.styleLevel
        ?: MinaShynessReactionHelper.inferStyleLevel(outfit.name, outfit.description, profile.selectedOccasion)
    val shyReaction = MinaShynessReactionHelper.evaluateReaction(
        outfitName = outfit.name,
        styleLevel = activeStyle,
        description = outfit.description,
        occasion = profile.selectedOccasion
    )
    val isBlushing = !showingManuVisual && (shyReaction.isShy || profile.selectedExpression.equals("Envergonhada", ignoreCase = true))
    val currentTime = remember {
        SimpleDateFormat("HH:mm", Locale("pt", "BR")).format(Date())
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF120820))
    ) {
        if (showingManuVisual && manuAvatarBitmap != null) {
            Image(
                bitmap = manuAvatarBitmap.asImageBitmap(),
                contentDescription = "Quarto Virtual — ${manuSheet.name}",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            MinaOutfitImage(
                outfitId = profile.selectedOutfitId,
                customOutfitPath = customOutfitPath,
                customOutfits = customOutfits,
                contentDescription = "Quarto Virtual",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }

        MinaBlushOverlay(
            visible = isBlushing,
            intensity = if (shyReaction.isShy) shyReaction.blushIntensity else 0.55f,
            badgeLabel = if (shyReaction.badgeLabel.isNotBlank()) shyReaction.badgeLabel else "😳 Envergonhada",
            showBadge = false
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x99120820),
                            Color.Transparent,
                            Color(0x55120820),
                            Color(0xEC120820)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top controls row: "Noite • 21:45", Wardrobe & Exit + Mina/Manu/Ambas mode strip
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xBB1E0E36),
                        modifier = Modifier.border(
                            1.dp,
                            MinaVioletPrimary.copy(alpha = 0.5f),
                            RoundedCornerShape(20.dp)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.NightsStay,
                                contentDescription = null,
                                tint = MinaSakuraPink,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${profile.selectedOccasion} • $currentTime",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = onOpenWardrobe,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xBB1E0E36))
                                .testTag("room_wardrobe_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Checkroom,
                                contentDescription = "Guarda-Roupa",
                                tint = MinaSakuraPink
                            )
                        }
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xBB1E0E36))
                                .testTag("room_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Sair do Quarto",
                                tint = Color.White
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RoomModeChip(
                        label = "🌸 ${minaSheet.name}",
                        selected = isMinaOnly,
                        testTag = "room_mode_mina",
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectAssistantMode("mina", false) }
                    )
                    RoomModeChip(
                        label = "💜 ${manuSheet.name}",
                        selected = isManuOnly,
                        testTag = "room_mode_manu",
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectAssistantMode("manu", false) }
                    )
                    RoomModeChip(
                        label = "👥 Ambas",
                        selected = isDualMode,
                        testTag = "room_mode_dual",
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectAssistantMode(profile.activeAssistant, true) }
                    )
                }
            }

            // Floating glowing affection heart badge matching Phone 10 mockup
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(Color(0xEE59288F), Color(0xCC2C154B))
                                )
                            )
                            .border(1.5.dp, MinaSakuraPink.copy(alpha = 0.85f), CircleShape)
                            .clickable { onAction("pet") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = "Carinho",
                            tint = MinaSakuraPink,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    if (roomState.affectionBurst > 0) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xCC2C154B)
                        ) {
                            Text(
                                text = "+${roomState.affectionBurst}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Bottom speech bubble + 3 interactive room action buttons
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AnimatedVisibility(visible = roomState.errorMessage != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = roomState.errorMessage.orEmpty(),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xCC261242),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MinaSakuraPink.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val speakerBadge = if (roomState.activeSpeaker == "manu") {
                            "💜 ${manuSheet.name}"
                        } else {
                            "🌸 ${minaSheet.name}"
                        }
                        Text(
                            text = speakerBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MinaSakuraPink
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (roomState.isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MinaSakuraPink,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                            }
                            Text(
                                text = roomState.bubbleText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoomActionButton(
                        icon = Icons.Default.PanTool,
                        label = "Acariciar",
                        testTag = "room_pet_button",
                        enabled = !roomState.isBusy,
                        onClick = { onAction("pet") }
                    )
                    RoomActionButton(
                        icon = Icons.Default.CardGiftcard,
                        label = "Presente",
                        testTag = "room_gift_button",
                        enabled = !roomState.isBusy,
                        onClick = { onAction("gift") }
                    )
                    RoomActionButton(
                        icon = Icons.Default.ChatBubble,
                        label = "Conversar",
                        testTag = "room_chat_button",
                        enabled = true,
                        onClick = onOpenChat
                    )
                }
            }
        }
    }
}

@Composable
private fun RoomActionButton(
    icon: ImageVector,
    label: String,
    testTag: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xD96C3AC7), Color(0xCC2A1449))
                    )
                )
                .border(1.5.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                .testTag(testTag)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(25.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun RoomModeChip(
    label: String,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MinaVioletPrimary.copy(alpha = 0.85f) else Color(0xBB1E0E36),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .border(
                1.dp,
                if (selected) MinaSakuraPink else Color.White.copy(alpha = 0.25f),
                RoundedCornerShape(18.dp)
            )
            .clip(RoundedCornerShape(18.dp))
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

