package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.database.MemoryEntity
import com.example.ui.components.MinaBottomNavBar
import com.example.ui.theme.*
import com.example.viewmodel.MinaViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tela Memórias & Personalidade (Screens 6 & 7 da prancha de design):
 * - Memórias:
 *   - "Sobre Você": Card com avatar da Mina, "Você é meu dono ♡", "Desde: 03/08/2026".
 *   - "Coisas que você gosta": chips de tags interativas [ Jogos ] [ Tecnologia ] [ Anime ] [ Pizza ] [ Música ] [ Conversar ].
 *   - "Momentos Marcantes": cartões com ícones de coração/estrela, título e data.
 *   - Botão para alternar para a tela "Personalidade".
 * - Personalidade:
 *   - Sliders de Carinho (90%), Brincadeira (85%), Timidez (20%), Iniciativa (80%).
 *   - Estilo de Conversa: chips [ Fofa ] [ Direta ] [ Provocante ].
 *   - Switches: "Ser mais carinhosa" e "Fazer piadas".
 *   - Rodapé: "Uma Mina ainda mais do seu jeito ♡".
 * - Barra de navegação inferior persistente.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryScreen(
    viewModel: MinaViewModel,
    onBack: () -> Unit,
    onNavigateHome: () -> Unit = onBack,
    onNavigateChat: () -> Unit = {},
    onNavigateConfig: () -> Unit = {}
) {
    val memories by viewModel.memories.collectAsState()
    val relationshipState by viewModel.relationshipState.collectAsState()

    var isPersonalityTab by remember { mutableStateOf(false) }

    // Personality state sliders
    var carinhoValue by remember { mutableFloatStateOf(0.90f) }
    var brincadeiraValue by remember { mutableFloatStateOf(0.85f) }
    var timidezValue by remember { mutableFloatStateOf(0.20f) }
    var iniciativaValue by remember { mutableFloatStateOf(0.80f) }
    var estiloConversa by remember { mutableStateOf("Fofa") }
    var serMaisCarinhosa by remember { mutableStateOf(true) }
    var fazerPiadas by remember { mutableStateOf(false) }

    // User preferences tags
    val userTags = remember {
        mutableStateListOf("Jogos", "Tecnologia", "Anime", "Pizza", "Música", "Conversar")
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var newKeyText by remember { mutableStateOf("") }
    var newContentText by remember { mutableStateOf("") }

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
                                if (isPersonalityTab) isPersonalityTab = false
                                else onBack()
                            },
                            modifier = Modifier.size(36.dp).testTag("memory_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Voltar",
                                tint = Color.White
                            )
                        }

                        Text(
                            text = if (isPersonalityTab) "Personalidade" else "Memórias ♡",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    // Botão no topo para alternar entre Memórias e Personalidade
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isPersonalityTab) SakuraPink.copy(alpha = 0.25f) else GlassFillDark,
                        modifier = Modifier
                            .border(1.dp, if (isPersonalityTab) SakuraPink else GlassBorder, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { isPersonalityTab = !isPersonalityTab }
                            .testTag("toggle_personality_tab_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isPersonalityTab) Icons.Default.MenuBook else Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = SakuraPinkBright,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isPersonalityTab) "Memórias" else "Personalidade",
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
                currentRoute = "memory",
                onNavigate = { route ->
                    when (route) {
                        "home" -> onNavigateHome()
                        "chat" -> onNavigateChat()
                        "memory" -> { isPersonalityTab = false }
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
            if (isPersonalityTab) {
                // ==========================================
                // SCREEN 7: PERSONALIDADE (Ajuste o comportamento)
                // ==========================================
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Spacer(modifier = Modifier.height(4.dp))

                    // Sliders com ícone de coração e porcentagem
                    PersonalitySlider(
                        label = "Carinho",
                        value = carinhoValue,
                        onValueChange = { carinhoValue = it }
                    )
                    PersonalitySlider(
                        label = "Brincadeira",
                        value = brincadeiraValue,
                        onValueChange = { brincadeiraValue = it }
                    )
                    PersonalitySlider(
                        label = "Timidez",
                        value = timidezValue,
                        onValueChange = { timidezValue = it }
                    )
                    PersonalitySlider(
                        label = "Iniciativa",
                        value = iniciativaValue,
                        onValueChange = { iniciativaValue = it }
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Estilo de Conversa: [ Fofa ] [ Direta ] [ Provocante ]
                    Text(
                        text = "Estilo de Conversa",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf("Fofa", "Direta", "Provocante").forEach { estilo ->
                            val isSelected = estiloConversa == estilo
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) SakuraPink.copy(alpha = 0.35f) else NightCard,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .border(
                                        1.dp,
                                        if (isSelected) SakuraPink else GlassBorder,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { estiloConversa = estilo }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = estilo,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) SakuraPinkBright else TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Switches: "Ser mais carinhosa" & "Fazer piadas"
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = NightCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Favorite, contentDescription = null, tint = SakuraPinkBright, modifier = Modifier.size(18.dp))
                                    Text("Ser mais carinhosa", fontSize = 14.sp, color = Color.White)
                                }
                                Switch(
                                    checked = serMaisCarinhosa,
                                    onCheckedChange = { serMaisCarinhosa = it },
                                    colors = SwitchDefaults.colors(checkedThumbColor = SakuraPink, checkedTrackColor = SakuraPink.copy(alpha = 0.4f))
                                )
                            }
                            HorizontalDivider(color = GlassBorder.copy(alpha = 0.2f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.SentimentVerySatisfied, contentDescription = null, tint = MinaHairGold, modifier = Modifier.size(18.dp))
                                    Text("Fazer piadas", fontSize = 14.sp, color = Color.White)
                                }
                                Switch(
                                    checked = fazerPiadas,
                                    onCheckedChange = { fazerPiadas = it },
                                    colors = SwitchDefaults.colors(checkedThumbColor = SakuraPink, checkedTrackColor = SakuraPink.copy(alpha = 0.4f))
                                )
                            }
                        }
                    }

                    // Rodapé Card "Uma Mina ainda mais do seu jeito ♡"
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF381C65),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                isPersonalityTab = false
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Uma Mina ainda mais do seu jeito ♡",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                }
            } else {
                // ==========================================
                // SCREEN 6: MEMÓRIAS (Guarde o que importa)
                // ==========================================
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(top = 10.dp, bottom = 20.dp)
                ) {
                    // SEÇÃO 1: "Sobre Você"
                    item {
                        Text(
                            text = "Sobre Você",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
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
                                    contentDescription = "Mina",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, SakuraPink, CircleShape)
                                )
                                Column {
                                    Text(
                                        text = if (relationshipState.userNickname.isNotBlank()) "Você é meu ${relationshipState.userNickname} ♡" else "Você é meu companheiro ♡",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Desde: 03/08/2026 • ${relationshipState.stage.labelPt}",
                                        fontSize = 12.sp,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    // SEÇÃO 2: "Coisas que você gosta" (Tag chips)
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Coisas que você gosta",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "+ Adicionar",
                                fontSize = 12.sp,
                                color = SakuraPinkBright,
                                modifier = Modifier.clickable { showAddDialog = true }
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        // Grid / Flow of Tags
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                userTags.take(3).forEach { tag ->
                                    TagChip(tag = tag, modifier = Modifier.weight(1f))
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                userTags.drop(3).take(3).forEach { tag ->
                                    TagChip(tag = tag, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    // SEÇÃO 3: "Momentos Marcantes"
                    item {
                        Text(
                            text = "Momentos Marcantes",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MomentCard(
                                icon = Icons.Default.Favorite,
                                iconColor = SakuraPink,
                                title = "Nossa primeira conversa",
                                date = "03/08/2026"
                            )
                            MomentCard(
                                icon = Icons.Default.Star,
                                iconColor = MinaHairGold,
                                title = "Você me chamou de linda ♡",
                                date = "03/08/2026"
                            )
                            // List any stored memories
                            memories.take(4).forEach { mem ->
                                MomentCard(
                                    icon = if (mem.isPinned) Icons.Default.Star else Icons.Default.Lightbulb,
                                    iconColor = if (mem.isPinned) MinaHairGold else LavenderGlow,
                                    title = "${mem.memoryKey}: ${mem.content.take(30)}",
                                    date = "Lembrança"
                                )
                            }
                        }
                    }

                    // SEÇÃO 4: Botão "Personalidade & Comportamento ➤"
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = NightCard,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { isPersonalityTab = true }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Ajustar Personalidade da Mina",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SakuraPinkBright
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    tint = SakuraPinkBright,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = NightCard,
            title = { Text("Adicionar Gosto ou Lembrança", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newKeyText,
                        onValueChange = { newKeyText = it },
                        label = { Text("Nome (Ex: Cinema)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (newKeyText.isNotBlank()) {
                        userTags.add(newKeyText.trim())
                        viewModel.addMemory("Preferência", newKeyText.trim(), "O usuário gosta de $newKeyText", isLongTerm = true, source = "manual")
                        newKeyText = ""
                        showAddDialog = false
                    }
                }) {
                    Text("Adicionar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun PersonalitySlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = null,
                    tint = SakuraPink,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    fontSize = 14.sp,
                    color = Color.White
                )
            }
            Text(
                text = "${(value * 100).toInt()}%",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = TextSecondary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = SakuraPink,
                activeTrackColor = SakuraPink,
                inactiveTrackColor = NightCardElevated
            )
        )
    }
}

@Composable
private fun TagChip(
    tag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = NightCard,
        modifier = modifier
            .height(38.dp)
            .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = tag,
                fontSize = 12.sp,
                color = Color.White,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun MomentCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconColor: Color,
    title: String,
    date: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = NightCard,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(iconColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = date,
                    fontSize = 11.sp,
                    color = TextTertiary
                )
            }
        }
    }
}
