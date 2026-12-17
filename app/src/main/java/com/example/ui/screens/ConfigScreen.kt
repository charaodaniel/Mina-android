package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.MinaBottomNavBar
import com.example.ui.components.VoiceSettingsSheet
import com.example.ui.theme.*
import com.example.viewmodel.MinaViewModel

/**
 * Tela Configurações & Modelos de IA (Screens 8 & 9 da prancha de design):
 * - Configurações:
 *   - Tema: Automático >
 *   - Voz e Áudio >
 *   - Idioma: Português >
 *   - Notificações [Switch]
 *   - Animações [Switch]
 *   - Privacidade >
 *   - Backup e Sincronização >
 *   - Modelos de IA & Desempenho >
 * - Modelos de IA (Screen 8):
 *   - Modelo Atual com logo e badge "• Disponível".
 *   - Dropdown de Provedor (Ollama Local, Firebase AI Gemini, etc.).
 *   - Lista de Modelos Disponíveis (Llama 3.1 8B, Qwen 2.5 7B, Mistral 7B, Gemini).
 *   - Switch "Modo Econômico: Reduz o uso de tokens".
 *   - Botão "Salvar Configurações".
 * - Barra de navegação inferior persistente.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfigScreen(
    viewModel: MinaViewModel,
    onBack: () -> Unit,
    onNavigateHome: () -> Unit = onBack,
    onNavigateChat: () -> Unit = {},
    onNavigateMemory: () -> Unit = {}
) {
    val modelConfigs by viewModel.modelConfigs.collectAsState()
    val manualProvider by viewModel.manualProviderId.collectAsState()
    val autoRouting by viewModel.autoRoutingEnabled.collectAsState()

    var isAiModelsTab by remember { mutableStateOf(false) }
    var showVoiceSheet by remember { mutableStateOf(false) }

    // Settings states
    var notificationsEnabled by remember { mutableStateOf(true) }
    var animationsEnabled by remember { mutableStateOf(true) }
    var economicMode by remember { mutableStateOf(true) }
    var selectedProvider by remember { mutableStateOf("Ollama (Local)") }
    var selectedModel by remember { mutableStateOf("Llama 3.1 8B") }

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
                                if (isAiModelsTab) isAiModelsTab = false
                                else onBack()
                            },
                            modifier = Modifier.size(36.dp).testTag("config_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Voltar",
                                tint = Color.White
                            )
                        }

                        Text(
                            text = if (isAiModelsTab) "Modelos de IA" else "Configurações",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    // Botão para alternar entre Configurações e Modelos de IA
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isAiModelsTab) SakuraPink.copy(alpha = 0.25f) else GlassFillDark,
                        modifier = Modifier
                            .border(1.dp, if (isAiModelsTab) SakuraPink else GlassBorder, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { isAiModelsTab = !isAiModelsTab }
                            .testTag("toggle_models_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isAiModelsTab) Icons.Default.Settings else Icons.Default.Memory,
                                contentDescription = null,
                                tint = SakuraPinkBright,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isAiModelsTab) "Geral" else "Modelos",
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
                currentRoute = "config",
                onNavigate = { route ->
                    when (route) {
                        "home" -> onNavigateHome()
                        "chat" -> onNavigateChat()
                        "memory" -> onNavigateMemory()
                        "config" -> { isAiModelsTab = false }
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
            if (isAiModelsTab) {
                // ==========================================
                // SCREEN 8: MODELOS DE IA
                // ==========================================
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Spacer(modifier = Modifier.height(4.dp))

                    // Modelo Atual
                    Text(
                        text = "Modelo Atual",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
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
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(LavenderContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = SakuraPinkBright,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedModel,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Row(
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
                                        text = "Disponível • Latência baixa",
                                        fontSize = 12.sp,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Provedor
                    Text(
                        text = "Provedor",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = NightCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = selectedProvider, fontSize = 14.sp, color = Color.White)
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = TextSecondary)
                        }
                    }

                    // Modelos Disponíveis
                    Text(
                        text = "Modelos Disponíveis",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val availableModels = listOf(
                            "Llama 3.1 8B" to "Execução local ou servidor Ollama",
                            "Qwen 2.5 7B" to "Rápido e multimodal inteligente",
                            "Mistral 7B" to "Alta precisão em raciocínio",
                            "Gemini 4 Hydrogen" to "Nuvem Firebase AI ultra-rápida"
                        )
                        availableModels.forEach { (modelName, desc) ->
                            val isChecked = selectedModel == modelName
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isChecked) SakuraPink.copy(alpha = 0.22f) else NightCard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (isChecked) SakuraPink else GlassBorder,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { selectedModel = modelName }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = modelName,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isChecked) SakuraPinkBright else Color.White
                                        )
                                        Text(
                                            text = desc,
                                            fontSize = 11.sp,
                                            color = TextSecondary
                                        )
                                    }
                                    if (isChecked) {
                                        Icon(Icons.Default.Check, contentDescription = "Selecionado", tint = SakuraPinkBright)
                                    } else {
                                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    // Modo Econômico
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = NightCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Modo Econômico",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Reduz o uso de tokens e acelera respostas",
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = economicMode,
                                onCheckedChange = { economicMode = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = SakuraPink, checkedTrackColor = SakuraPink.copy(alpha = 0.4f))
                            )
                        }
                    }

                    // Botão "Salvar Configurações"
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable {
                                isAiModelsTab = false
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MinaButtonGradient),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Salvar Configurações",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                }
            } else {
                // ==========================================
                // SCREEN 9: CONFIGURAÇÕES GERAIS
                // ==========================================
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Spacer(modifier = Modifier.height(6.dp))

                    SettingTile(
                        icon = Icons.Default.Brightness4,
                        title = "Tema",
                        trailingText = "Automático >",
                        onClick = {}
                    )

                    SettingTile(
                        icon = Icons.Default.VolumeUp,
                        title = "Voz e Áudio",
                        trailingText = ">",
                        onClick = { showVoiceSheet = true }
                    )

                    SettingTile(
                        icon = Icons.Default.Language,
                        title = "Idioma",
                        trailingText = "Português >",
                        onClick = {}
                    )

                    SettingSwitchTile(
                        icon = Icons.Default.Notifications,
                        title = "Notificações",
                        checked = notificationsEnabled,
                        onCheckedChange = { notificationsEnabled = it }
                    )

                    SettingSwitchTile(
                        icon = Icons.Default.MovieFilter,
                        title = "Animações",
                        checked = animationsEnabled,
                        onCheckedChange = { animationsEnabled = it }
                    )

                    SettingTile(
                        icon = Icons.Default.Lock,
                        title = "Privacidade",
                        trailingText = ">",
                        onClick = {}
                    )

                    SettingTile(
                        icon = Icons.Default.CloudSync,
                        title = "Backup e Sincronização",
                        trailingText = ">",
                        onClick = {}
                    )

                    SettingTile(
                        icon = Icons.Default.Speed,
                        title = "Desempenho & Modelos de IA",
                        trailingText = "$selectedModel >",
                        onClick = { isAiModelsTab = true }
                    )

                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }

    if (showVoiceSheet) {
        VoiceSettingsSheet(
            viewModel = viewModel,
            onDismiss = { showVoiceSheet = false }
        )
    }
}

@Composable
private fun SettingTile(
    icon: ImageVector,
    title: String,
    trailingText: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = NightCard,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = SakuraPinkBright,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    fontSize = 14.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Medium
                )
            }
            Text(
                text = trailingText,
                fontSize = 13.sp,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun SettingSwitchTile(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = NightCard,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = SakuraPinkBright,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    fontSize = 14.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Medium
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(checkedThumbColor = SakuraPink, checkedTrackColor = SakuraPink.copy(alpha = 0.4f))
            )
        }
    }
}
