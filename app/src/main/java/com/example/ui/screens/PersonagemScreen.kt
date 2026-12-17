package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.character.MinaExpression
import com.example.character.MinaMode
import com.example.character.MinaOutfit
import com.example.ui.components.MinaBottomNavBar
import com.example.ui.theme.*
import com.example.viewmodel.MinaViewModel

/**
 * Tela Personagem & Guarda-Roupa (Screens 4 & 5 da prancha de design):
 * - Screen 4: Personagem (Personalize sua Mina):
 *   - Modelo 2.5D de corpo inteiro com canal alfa puro.
 *   - Coluna vertical à direita para seleção rápida de expressões.
 *   - Segmented bar de modos de rotina: [ Dia a Dia ] [ Trabalho ] [ Noite ] [ Dormir ].
 *   - Carrossel horizontal de figurinos rápidos.
 *   - Botão "Aplicar Mudanças ✓".
 * - Screen 5: Guarda-Roupa (Diversos estilos para Mina):
 *   - Filtro de categorias: [ Todas ] [ Casual ] [ Formal ] [ Especial ].
 *   - Grid de figurinos com cartões elegantes.
 *   - Card do figurino selecionado: miniatura, título "Kimono Sakura", descrição "Roupa especial...".
 *   - Botão "Selecionar" / "Aplicar Visual".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonagemScreen(
    viewModel: MinaViewModel,
    initialSubScreen: Int = 0, // 0 = Personagem, 1 = Guarda-Roupa
    onBack: () -> Unit,
    onNavigateHome: () -> Unit = onBack,
    onNavigateChat: () -> Unit = {},
    onNavigateMemory: () -> Unit = {},
    onNavigateConfig: () -> Unit = {}
) {
    val characterState by viewModel.characterState.collectAsState()
    val isSpeaking by viewModel.isSpeaking.collectAsState()
    val lipSyncAmplitude by viewModel.lipSyncAmplitude.collectAsState()
    val cameraZoom by viewModel.cameraZoom.collectAsState()
    val timeOfDayMode by viewModel.timeOfDayMode.collectAsState()

    var activeSubScreen by remember { mutableIntStateOf(initialSubScreen) }
    var selectedOutfit by remember { mutableStateOf(characterState.outfit) }
    var selectedCategory by remember { mutableStateOf("Todas") }

    Scaffold(
        containerColor = NightVoid,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Surface(
                color = GlassFillDark,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, GlassBorder, RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (activeSubScreen == 1) activeSubScreen = 0
                                else onBack()
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Voltar",
                                tint = Color.White
                            )
                        }

                        Text(
                            text = if (activeSubScreen == 1) "Guarda-Roupa" else "Personagem",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    // Botão para alternar entre Personagem e Guarda-Roupa
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (activeSubScreen == 1) SakuraPink.copy(alpha = 0.25f) else GlassFillDark,
                        modifier = Modifier
                            .border(1.dp, if (activeSubScreen == 1) SakuraPink else GlassBorder, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { activeSubScreen = if (activeSubScreen == 0) 1 else 0 }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (activeSubScreen == 1) Icons.Default.Person else Icons.Default.Checkroom,
                                contentDescription = null,
                                tint = SakuraPinkBright,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (activeSubScreen == 1) "Personagem" else "Guarda-Roupa",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            MinaBottomNavBar(
                currentRoute = "home",
                onNavigate = { route ->
                    when (route) {
                        "home" -> onNavigateHome()
                        "chat" -> onNavigateChat()
                        "memory" -> onNavigateMemory()
                        "config" -> onNavigateConfig()
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (activeSubScreen == 0) {
                // ==========================================
                // SCREEN 4: PERSONAGEM (Personalize sua Mina)
                // ==========================================
                Box(modifier = Modifier.fillMaxSize()) {
                    // Palco 2.5D com a Mina no centro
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
                                    // Tap reaction on character screen
                                }
                            }
                    )

                    // Coluna Vertical à Direita: Seletor de Expressões
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 16.dp, end = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(
                            MinaExpression.FELIZ to "😊",
                            MinaExpression.BRINCALHONA to "😜",
                            MinaExpression.PROVOCATIVA to "😏",
                            MinaExpression.PENSATIVA to "🤔",
                            MinaExpression.SONOLENTA to "🥱"
                        ).forEach { (expr, emoji) ->
                            val isSelected = characterState.expression == expr
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) SakuraPink.copy(alpha = 0.35f) else NightCard,
                                modifier = Modifier
                                    .size(44.dp)
                                    .border(
                                        1.dp,
                                        if (isSelected) SakuraPinkBright else GlassBorder,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { viewModel.updateExpression(expr) }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(text = emoji, fontSize = 20.sp)
                                }
                            }
                        }
                    }

                    // Painel Inferior: Modos de Rotina + Carrossel de Roupas + Botão Aplicar
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Segmented bar dos Modos: [ Dia a Dia ] [ Trabalho ] [ Noite ] [ Dormir ]
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = GlassFillDark,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MinaMode.entries.forEach { mode ->
                                    val isSelected = characterState.mode == mode
                                    Surface(
                                        shape = RoundedCornerShape(13.dp),
                                        color = if (isSelected) Color(0xFF3B1D64) else Color.Transparent,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(13.dp))
                                            .clickable { viewModel.updateMode(mode) }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = mode.labelPt,
                                                fontSize = 11.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) SakuraPinkBright else TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Carrossel Horizontal de Roupas
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            listOf(
                                MinaOutfit.DIA_A_DIA to "Casual",
                                MinaOutfit.LINGERIE to "Lingerie",
                                MinaOutfit.KIMONO to "Kimono",
                                MinaOutfit.MAID to "Maid",
                                MinaOutfit.SWIMWEAR to "Swimwear",
                                MinaOutfit.DORMIR to "Dormir"
                            ).forEach { (outfit, label) ->
                                val isSelected = characterState.outfit == outfit
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) SakuraPink.copy(alpha = 0.25f) else NightCard,
                                    modifier = Modifier
                                        .size(width = 72.dp, height = 72.dp)
                                        .border(
                                            1.dp,
                                            if (isSelected) SakuraPink else GlassBorder,
                                            RoundedCornerShape(14.dp)
                                        )
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { viewModel.updateOutfit(outfit) }
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Checkroom,
                                            contentDescription = label,
                                            tint = if (isSelected) SakuraPinkBright else TextSecondary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = label,
                                            fontSize = 10.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) SakuraPinkBright else Color.White
                                        )
                                    }
                                }
                            }
                        }

                        // Botão "Aplicar Mudanças ✓"
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .clickable { onBack() }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MinaButtonGradient),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Aplicar Mudanças ✓",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            } else {
                // ==========================================
                // SCREEN 5: GUARDA-ROUPA (Diversos estilos para Mina)
                // ==========================================
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Spacer(modifier = Modifier.height(2.dp))

                    // Chips de Categorias: [ Todas ] [ Casual ] [ Formal ] [ Especial ]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Todas", "Modos", "Guarda-Roupa", "Especial").forEach { cat ->
                            val isSelected = selectedCategory == cat
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) Color(0xFF381C65) else NightCard,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .border(
                                        1.dp,
                                        if (isSelected) SakuraPink else GlassBorder,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedCategory = cat }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = cat,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) SakuraPinkBright else TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Grid de Figurinos
                    val filteredOutfits = MinaOutfit.entries.filter {
                        selectedCategory == "Todas" || it.category.equals(selectedCategory, ignoreCase = true)
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(filteredOutfits) { outfit ->
                            val isSelected = selectedOutfit == outfit
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) SakuraPink.copy(alpha = 0.28f) else NightCard,
                                modifier = Modifier
                                    .height(95.dp)
                                    .border(
                                        1.dp,
                                        if (isSelected) SakuraPink else GlassBorder,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        selectedOutfit = outfit
                                        viewModel.updateOutfit(outfit)
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Checkroom,
                                        contentDescription = outfit.labelPt,
                                        tint = if (isSelected) SakuraPinkBright else TextSecondary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = outfit.labelPt,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) SakuraPinkBright else Color.White,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Card do Figurino Selecionado
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = NightCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.mina_avatar_face),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, SakuraPink, CircleShape)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedOutfit.labelPt,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "${selectedOutfit.category} • Roupa especial para momentos únicos ♡",
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    // Botão "Selecionar" / "Aplicar"
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable {
                                viewModel.updateOutfit(selectedOutfit)
                                onBack()
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MinaButtonGradient),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Selecionar",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }
}
