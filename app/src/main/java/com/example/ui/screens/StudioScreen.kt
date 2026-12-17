package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.animation.MinaSkeletonCanvas
import com.example.animation.renderRigSnapshotBitmap
import com.example.character.MinaAnimation
import com.example.character.MinaExpression
import com.example.character.MinaMode
import com.example.character.MinaOutfit
import com.example.ui.components.MinaGlassCard
import com.example.ui.components.MinaSakuraBackdrop
import com.example.ui.components.MinaSectionBanner
import com.example.ui.components.MinaTopBar
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassCardFill
import com.example.ui.theme.GlassFillDark
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NightCard
import com.example.ui.theme.NightVoid
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.SakuraPinkBright
import com.example.viewmodel.MinaViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(
    viewModel: MinaViewModel,
    initialTab: Int = 0,
    onBack: () -> Unit,
    onNavigateChat: () -> Unit
) {
    val characterState by viewModel.characterState.collectAsState()
    val isSpeaking by viewModel.isSpeaking.collectAsState()
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    var selectedBoneId by remember { mutableStateOf("arm_left") }
    var showBonesOverlay by remember { mutableStateOf(true) }
    var showJsonDialog by remember { mutableStateOf(false) }
    var expandedDrawableRes by remember { mutableStateOf<Int?>(null) }

    val selectedBone = characterState.rig.bones.find { it.id == selectedBoneId }
        ?: characterState.rig.bones.first()

    MinaSakuraBackdrop(backdropImageRes = R.drawable.mina_hero, imageAlpha = 0.08f) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                MinaTopBar(
                    title = "Mina Studio",
                    subtitle = "${characterState.outfit.labelPt} • ${characterState.expression.labelPt}",
                    onBack = onBack,
                    backTestTag = "studio_back_btn",
                    actions = {
                        IconButton(
                            onClick = { viewModel.executeManualTool("undo_modification", emptyMap()) },
                            modifier = Modifier.testTag("studio_undo_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Desfazer", tint = Color.White)
                        }
                        IconButton(
                            onClick = { showJsonDialog = true },
                            modifier = Modifier.testTag("studio_json_btn")
                        ) {
                            Icon(Icons.Default.Code, contentDescription = "Rig JSON", tint = SakuraPink)
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = GlassFillDark,
                    contentColor = SakuraPinkBright
                ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Rig 2.5D", maxLines = 1) },
                    icon = { Icon(Icons.Default.AccessibilityNew, contentDescription = null) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Guarda-Roupa", maxLines = 1) },
                    icon = { Icon(Icons.Default.Checkroom, contentDescription = null) }
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        MinaSkeletonCanvas(
                            characterState = characterState,
                            selectedBoneId = selectedBoneId,
                            onSelectBone = { selectedBoneId = it },
                            isSpeaking = isSpeaking,
                            showSkeletonOverlay = showBonesOverlay,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(340.dp)
                        )
                    }

                    // 2.5D Turnaround (Frente / Lado / Costas) & Skeleton Visibility Card
                    item {
                        MinaGlassCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Giro 2.5D (Frente / Lado / Costas)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    FilterChip(
                                        selected = showBonesOverlay,
                                        onClick = { showBonesOverlay = !showBonesOverlay },
                                        label = { Text(if (showBonesOverlay) "Ossos ON" else "Ossos OFF") },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    )
                                }
                                var yawVal by remember(characterState.facingAngleDeg) {
                                    mutableFloatStateOf(characterState.facingAngleDeg)
                                }
                                Slider(
                                    value = yawVal,
                                    onValueChange = { yawVal = it },
                                    onValueChangeFinished = {
                                        viewModel.executeManualTool(
                                            "turn_character",
                                            mapOf("angle_deg" to yawVal.toInt().toString())
                                        )
                                    },
                                    valueRange = -180f..180f
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        "Frente" to "0",
                                        "Lado Esq." to "-90",
                                        "Lado Dir." to "90",
                                        "Costas" to "180"
                                    ).forEach { (label, deg) ->
                                        OutlinedButton(
                                            onClick = {
                                                viewModel.executeManualTool("turn_character", mapOf("angle_deg" to deg))
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Text(label, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Visual Consciousness Inspection button
                    item {
                        Button(
                            onClick = {
                                val snapshot = renderRigSnapshotBitmap(characterState)
                                viewModel.sendMessage(
                                    userText = "Mina, observe sua imagem atual do esqueleto 2.5D (${characterState.rig.bones.size} ossos). Os pivôs e proporções parecem corretos?",
                                    attachedBitmap = snapshot
                                )
                                onNavigateChat()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("visual_inspect_ai_btn")
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Inspeção Visual do Rig com IA")
                        }
                    }

                    // Animation Picker
                    item {
                        Text("Animação Ativa", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MinaAnimation.entries.forEach { anim ->
                                FilterChip(
                                    selected = characterState.animation == anim,
                                    onClick = {
                                        viewModel.executeManualTool("create_animation", mapOf("animation_name" to anim.id))
                                    },
                                    label = { Text(anim.labelPt) }
                                )
                            }
                        }
                    }

                    // Bone Selector Chips
                    item {
                        Text("Selecionar Osso (${characterState.rig.bones.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            characterState.rig.bones.forEach { bone ->
                                FilterChip(
                                    selected = bone.id == selectedBoneId,
                                    onClick = { selectedBoneId = bone.id },
                                    label = { Text(bone.label) }
                                )
                            }
                        }
                    }

                    // Selected Bone Sliders
                    item {
                        MinaGlassCard(highlighted = true) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Editando: ${selectedBone.label} (${selectedBone.id})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SakuraPink,
                                    fontWeight = FontWeight.Bold
                                )

                                var rotVal by remember(selectedBone.id, selectedBone.rotationDeg) {
                                    mutableFloatStateOf(selectedBone.rotationDeg)
                                }
                                Text("Rotação: ${rotVal.toInt()}°", style = MaterialTheme.typography.bodySmall)
                                Slider(
                                    value = rotVal,
                                    onValueChange = { rotVal = it },
                                    onValueChangeFinished = {
                                        viewModel.executeManualTool(
                                            "modify_bone",
                                            mapOf("bone_name" to selectedBone.id, "rotation_deg" to rotVal.toString())
                                        )
                                    },
                                    valueRange = -150f..150f
                                )

                                var pivotXVal by remember(selectedBone.id, selectedBone.pivotX) {
                                    mutableFloatStateOf(selectedBone.pivotX)
                                }
                                Text("Pivô X: ${"%.2f".format(pivotXVal)}", style = MaterialTheme.typography.bodySmall)
                                Slider(
                                    value = pivotXVal,
                                    onValueChange = { pivotXVal = it },
                                    onValueChangeFinished = {
                                        viewModel.executeManualTool(
                                            "adjust_bone_pivot",
                                            mapOf(
                                                "bone_name" to selectedBone.id,
                                                "pivot_x" to pivotXVal.toString(),
                                                "pivot_y" to selectedBone.pivotY.toString()
                                            )
                                        )
                                    },
                                    valueRange = 0f..1f
                                )

                                var pivotYVal by remember(selectedBone.id, selectedBone.pivotY) {
                                    mutableFloatStateOf(selectedBone.pivotY)
                                }
                                Text("Pivô Y: ${"%.2f".format(pivotYVal)}", style = MaterialTheme.typography.bodySmall)
                                Slider(
                                    value = pivotYVal,
                                    onValueChange = { pivotYVal = it },
                                    onValueChangeFinished = {
                                        viewModel.executeManualTool(
                                            "adjust_bone_pivot",
                                            mapOf(
                                                "bone_name" to selectedBone.id,
                                                "pivot_x" to selectedBone.pivotX.toString(),
                                                "pivot_y" to pivotYVal.toString()
                                            )
                                        )
                                    },
                                    valueRange = 0f..1f
                                )
                            }
                        }
                    }
                }
            } else {
                // Tab 1: Guarda-Roupa, Modos e Referências Visuais
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(vertical = 16.dp)
                ) {
                    item {
                        MinaSectionBanner(
                            title = "Estilo & Personalidade da Mina",
                            description = "Troque minhas roupas, humor e acessórios — tudo reflete direto na minha voz e no meu esqueleto.",
                            characterState = characterState,
                            imageRes = R.drawable.mina_wardrobe
                        )
                    }

                    item {
                        Text("Modos Diários da Mina", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MinaMode.entries.chunked(2).forEach { rowModes ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowModes.forEach { mode ->
                                        val selected = characterState.mode == mode
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (selected) SakuraPink.copy(alpha = 0.22f) else GlassCardFill,
                                            modifier = Modifier
                                                .weight(1f)
                                                .border(
                                                    width = if (selected) 1.5.dp else 1.dp,
                                                    color = if (selected) SakuraPink else GlassBorder,
                                                    shape = RoundedCornerShape(16.dp)
                                                )
                                                .clickable {
                                                    viewModel.executeManualTool("change_mode", mapOf("mode_name" to mode.id))
                                                }
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Text(mode.labelPt, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                                                Text(mode.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text("Expressão Facial", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MinaExpression.entries.forEach { expr ->
                                FilterChip(
                                    selected = characterState.expression == expr,
                                    onClick = {
                                        viewModel.executeManualTool("change_expression", mapOf("expression_name" to expr.id))
                                    },
                                    label = { Text(expr.labelPt) }
                                )
                            }
                        }
                    }

                    item {
                        Text("Guarda-Roupa Completo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MinaOutfit.entries.forEach { outfit ->
                                val selected = characterState.outfit == outfit
                                val thumbRes = when (outfit) {
                                    MinaOutfit.LINGERIE, MinaOutfit.SWIMWEAR -> R.drawable.sprite_turn_lingerie_front
                                    MinaOutfit.DIA_A_DIA, MinaOutfit.CASUAL -> R.drawable.sprite_turn_casual_front
                                    MinaOutfit.TRABALHO, MinaOutfit.FORMAL -> R.drawable.sprite_outfit_formal
                                    MinaOutfit.ESCOLAR -> R.drawable.sprite_outfit_escolar
                                    MinaOutfit.MAID -> R.drawable.sprite_outfit_maid
                                    MinaOutfit.KIMONO -> R.drawable.sprite_outfit_kimono
                                    MinaOutfit.DORMIR -> R.drawable.sprite_outfit_dormir
                                    MinaOutfit.ESPORTE -> R.drawable.sprite_outfit_esporte
                                    MinaOutfit.INVERNO -> R.drawable.sprite_outfit_inverno
                                    MinaOutfit.NOITE -> R.drawable.sprite_outfit_noite
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(92.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) SakuraPink.copy(alpha = 0.22f) else GlassCardFill)
                                        .border(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) SakuraPink else GlassBorder,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable {
                                            viewModel.executeManualTool("change_outfit", mapOf("outfit_name" to outfit.id))
                                        }
                                        .padding(6.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = thumbRes),
                                        contentDescription = outfit.labelPt,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(106.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = outfit.labelPt,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) SakuraPinkBright else Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Text("Acessórios", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = characterState.hasGlasses,
                                onClick = {
                                    viewModel.executeManualTool("toggle_accessory", mapOf("accessory" to "glasses"))
                                },
                                label = { Text("Óculos") }
                            )
                            FilterChip(
                                selected = characterState.hasSakuraClip,
                                onClick = {
                                    viewModel.executeManualTool("toggle_accessory", mapOf("accessory" to "sakura_clip"))
                                },
                                label = { Text("Presilha Sakura") }
                            )
                            FilterChip(
                                selected = characterState.hasChoker,
                                onClick = {
                                    viewModel.executeManualTool("toggle_accessory", mapOf("accessory" to "choker"))
                                },
                                label = { Text("Gargantilha") }
                            )
                        }
                    }

                    item {
                        Text("Pranchas de Referência (Asset Studio)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val sheets = listOf(
                                R.drawable.img_mina_cutout_sheet_1797518792201 to "Modelos Cortados 2.5D",
                                R.drawable.img_mina_back_turnaround_1797518792442 to "Turnaround Frente/Lado/Costas",
                                R.drawable.mina_wardrobe to "Guarda-Roupa, Lingerie & Expressões",
                                R.drawable.mina_outfits to "Modos & Bio",
                                R.drawable.mina_modes to "Rotina Diária"
                            )
                            sheets.forEach { (resId, title) ->
                                Column(
                                    modifier = Modifier
                                        .width(170.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(NightCard)
                                        .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                                        .clickable { expandedDrawableRes = resId }
                                ) {
                                    Image(
                                        painter = painterResource(id = resId),
                                        contentDescription = title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(120.dp)
                                    )
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Rig JSON Import/Export Dialog
    if (showJsonDialog) {
        var jsonInput by remember { mutableStateOf(characterState.toJsonString()) }
        var jsonError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showJsonDialog = false },
            containerColor = NightCard,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Esqueleto & Estado JSON", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Exporte ou edite diretamente o JSON do esqueleto 2.5D da Mina:", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = { jsonInput = it },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    )
                    if (jsonError != null) {
                        Text(jsonError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val res = viewModel.importCharacterJson(jsonInput)
                    res.onSuccess { showJsonDialog = false }
                        .onFailure { jsonError = it.localizedMessage }
                }) {
                    Text("Aplicar JSON")
                }
            },
            dismissButton = {
                TextButton(onClick = { showJsonDialog = false }) {
                    Text("Fechar")
                }
            }
        )
    }

    // Reference Sheet Zoom Dialog
    expandedDrawableRes?.let { resId ->
        Dialog(onDismissRequest = { expandedDrawableRes = null }) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NightVoid,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SakuraPink, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.End) {
                    IconButton(onClick = { expandedDrawableRes = null }) {
                        Icon(Icons.Default.Close, contentDescription = "Fechar", tint = Color.White)
                    }
                    Image(
                        painter = painterResource(id = resId),
                        contentDescription = "Referência ampliada",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 460.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            }
        }
    }
    }
}
