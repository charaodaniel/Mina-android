package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.MinaGlassCard
import com.example.ui.components.MinaSakuraBackdrop
import com.example.ui.components.MinaSectionBanner
import com.example.ui.components.MinaTopBar
import com.example.ui.theme.AmberNotice
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MinaHairGold
import com.example.ui.theme.MintOnline
import com.example.ui.theme.NightCardElevated
import com.example.ui.theme.NightVoid
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.SakuraPinkBright
import com.example.viewmodel.MinaViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelManagerScreen(
    viewModel: MinaViewModel,
    onBack: () -> Unit
) {
    val modelConfigs by viewModel.modelConfigs.collectAsState()
    val autoRouting by viewModel.autoRoutingEnabled.collectAsState()
    val failoverEnabled by viewModel.failoverEnabled.collectAsState()
    val failoverLogs by viewModel.failoverLogs.collectAsState()
    val isValidatingChain by viewModel.isValidatingChain.collectAsState()
    val connectionTestResult by viewModel.connectionTestResult.collectAsState()
    val characterState by viewModel.characterState.collectAsState()

    var editingProviderId by remember { mutableStateOf<String?>(null) }
    var modelNameInput by remember { mutableStateOf("") }
    var apiKeyInput by remember { mutableStateOf("") }
    var baseUrlInput by remember { mutableStateOf("") }
    var tempInput by remember { mutableFloatStateOf(0.7f) }
    var enabledInput by remember { mutableStateOf(true) }
    var defaultInput by remember { mutableStateOf(false) }

    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    val activeChainSummary = remember(modelConfigs, failoverEnabled) {
        val enabled = modelConfigs.filter { it.isEnabled }.sortedBy { it.priority }
        if (!failoverEnabled) {
            "Failover desativado: apenas o provedor selecionado será tentado."
        } else if (enabled.isEmpty()) {
            "Nenhum provedor ativo (usará Firebase AI padrão)."
        } else {
            enabled.mapIndexed { idx, cfg ->
                val modelInfo = if (cfg.providerId == "gemini" && cfg.modelName != "gemini-3.5-flash-lite") {
                    "${cfg.modelName} → gemini-3.5-flash-lite"
                } else {
                    cfg.modelName
                }
                "${idx + 1}º ${cfg.providerName} ($modelInfo)"
            }.joinToString("  →  ")
        }
    }

    MinaSakuraBackdrop(backdropImageRes = R.drawable.mina_hero, imageAlpha = 0.08f) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                MinaTopBar(
                    title = "Modelos & Failover",
                    subtitle = if (failoverEnabled) "Roteamento inteligente com failover ativo" else "Failover automático pausado",
                    onBack = onBack,
                    backTestTag = "models_back_btn"
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(vertical = 16.dp)
            ) {
                item {
                    MinaSectionBanner(
                        title = "Cérebro da Mina & Cadeia de Reserva",
                        description = "Configure meu modelo principal, ative provedores extras e defina a fila automática de failover.",
                        characterState = characterState,
                        imageRes = R.drawable.mina_hero,
                        badgeText = "${modelConfigs.count { it.isEnabled }} ativos"
                    )
                }

                // Contextual Router Toggle Card
                item {
                    MinaGlassCard(highlighted = autoRouting) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Contextual Model Router",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Seleciona automaticamente o melhor provedor por contexto (Cotidiano, Studio/Código, Multimodal).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = autoRouting,
                                onCheckedChange = { viewModel.setAutoRouting(it) },
                                modifier = Modifier.testTag("auto_router_switch")
                            )
                        }
                    }
                }

                // Failover System Card
                item {
                    MinaGlassCard(highlighted = failoverEnabled) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SyncProblem,
                                            contentDescription = null,
                                            tint = AmberNotice,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Failover Automático Multi-Modelo",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Em timeout, cota (429) ou erro transitório (503/504), troca automaticamente para o próximo modelo/provedor da fila.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = failoverEnabled,
                                    onCheckedChange = { viewModel.setFailoverEnabled(it) },
                                    modifier = Modifier.testTag("failover_enabled_switch")
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = NightVoid.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Ordem da Cadeia Ativa:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MinaHairGold,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = activeChainSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White
                                    )
                                }
                            }

                            Button(
                                onClick = { viewModel.validateFailoverChain() },
                                enabled = !isValidatingChain,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("validate_failover_btn")
                            ) {
                                if (isValidatingChain) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = NightVoid,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Validando cadeia...")
                                } else {
                                    Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Validar Cadeia de Failover")
                                }
                            }
                        }
                    }
                }

                if (connectionTestResult != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = NightCardElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, SakuraPink.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = connectionTestResult ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { viewModel.clearConnectionTestResult() }) {
                                    Icon(Icons.Default.Close, contentDescription = "Fechar", tint = Color.White)
                                }
                            }
                        }
                    }
                }

                itemsIndexed(modelConfigs, key = { _, item -> item.providerId }) { index, config ->
                    val isGemini = config.providerId == "gemini"
                    MinaGlassCard(highlighted = config.isDefault) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Badge(containerColor = if (config.isEnabled) NightVoid else Color.DarkGray) {
                                            Text(
                                                text = "#${index + 1}",
                                                color = if (config.isEnabled) MinaHairGold else Color.LightGray,
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            )
                                        }
                                        Text(
                                            text = config.providerName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Modelo: ${config.modelName} • Temp: ${"%.1f".format(config.temperature)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (config.isDefault) {
                                        Badge(containerColor = SakuraPink) {
                                            Text("Padrão", color = NightVoid, modifier = Modifier.padding(horizontal = 4.dp))
                                        }
                                    }
                                    IconButton(
                                        onClick = { viewModel.moveProviderPriority(config.providerId, moveUp = true) },
                                        enabled = index > 0,
                                        modifier = Modifier.testTag("move_up_${config.providerId}")
                                    ) {
                                        Icon(
                                            Icons.Default.KeyboardArrowUp,
                                            contentDescription = "Subir prioridade de ${config.providerName}"
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.moveProviderPriority(config.providerId, moveUp = false) },
                                        enabled = index < modelConfigs.lastIndex,
                                        modifier = Modifier.testTag("move_down_${config.providerId}")
                                    ) {
                                        Icon(
                                            Icons.Default.KeyboardArrowDown,
                                            contentDescription = "Descer prioridade de ${config.providerName}"
                                        )
                                    }
                                }
                            }

                            if (isGemini) {
                                Text(
                                    text = "Firebase AI Logic + App Check • Fallback interno para gemini-3.5-flash-lite",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MintOnline
                                )
                            } else {
                                val hasKey = config.apiKey.isNotBlank()
                                val statusPrefix = if (config.isEnabled) "Ativo no failover • " else "Inativo • "
                                Text(
                                    text = statusPrefix + if (hasKey) "API Key salva (••••${config.apiKey.takeLast(4)})" else "API Key não configurada",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (hasKey && config.isEnabled) MintOnline else MaterialTheme.colorScheme.outline
                                )
                            }

                            if (editingProviderId == config.providerId) {
                                if (isGemini) {
                                    Text("Modelos suportados:", style = MaterialTheme.typography.labelSmall, color = SakuraPink)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite", "gemini-3.8-flash", "gemini-4-argon").forEach { m ->
                                            FilterChip(
                                                selected = modelNameInput == m,
                                                onClick = { modelNameInput = m },
                                                label = { Text(m) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = SakuraPink.copy(alpha = 0.25f),
                                                    selectedLabelColor = SakuraPinkBright
                                                )
                                            )
                                        }
                                    }
                                } else {
                                    OutlinedTextField(
                                        value = modelNameInput,
                                        onValueChange = { modelNameInput = it },
                                        label = { Text("ID do Modelo") },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    OutlinedTextField(
                                        value = apiKeyInput,
                                        onValueChange = { apiKeyInput = it },
                                        label = { Text("API Key") },
                                        visualTransformation = PasswordVisualTransformation(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("api_key_input_${config.providerId}"),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    if (config.providerId == "custom") {
                                        OutlinedTextField(
                                            value = baseUrlInput,
                                            onValueChange = { baseUrlInput = it },
                                            label = { Text("Endpoint URL") },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                    }
                                }

                                Text("Temperatura: ${"%.1f".format(tempInput)}", style = MaterialTheme.typography.bodySmall)
                                Slider(
                                    value = tempInput,
                                    onValueChange = { tempInput = it },
                                    valueRange = 0.0f..1.3f
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = enabledInput,
                                            onCheckedChange = { enabledInput = it },
                                            modifier = Modifier.testTag("enable_failover_chk_${config.providerId}")
                                        )
                                        Text("Ativo no Failover", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = defaultInput,
                                            onCheckedChange = {
                                                defaultInput = it
                                                if (it) enabledInput = true
                                            },
                                            modifier = Modifier.testTag("default_provider_chk_${config.providerId}")
                                        )
                                        Text("Provedor Padrão", style = MaterialTheme.typography.bodySmall)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = { editingProviderId = null }) {
                                        Text("Cancelar")
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = {
                                            viewModel.saveModelConfig(
                                                providerId = config.providerId,
                                                name = config.providerName,
                                                model = modelNameInput.ifBlank { config.modelName },
                                                key = if (isGemini) "" else apiKeyInput.trim(),
                                                baseUrl = baseUrlInput.trim(),
                                                temperature = tempInput,
                                                isEnabled = enabledInput,
                                                isDefault = defaultInput
                                            )
                                            editingProviderId = null
                                        },
                                        modifier = Modifier.testTag("save_config_btn_${config.providerId}")
                                    ) {
                                        Text("Salvar")
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (!config.isDefault && (isGemini || config.apiKey.isNotBlank())) {
                                        TextButton(
                                            onClick = { viewModel.setDefaultProvider(config.providerId) },
                                            modifier = Modifier.testTag("set_default_btn_${config.providerId}")
                                        ) {
                                            Text("Usar Padrão")
                                        }
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.testProviderConnection(config) },
                                        modifier = Modifier.testTag("test_conn_btn_${config.providerId}")
                                    ) {
                                        Icon(Icons.Default.WifiTethering, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Testar")
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = {
                                            editingProviderId = config.providerId
                                            modelNameInput = config.modelName
                                            apiKeyInput = config.apiKey
                                            baseUrlInput = config.baseUrl
                                            tempInput = config.temperature
                                            enabledInput = config.isEnabled
                                            defaultInput = config.isDefault
                                        },
                                        modifier = Modifier.testTag("edit_config_btn_${config.providerId}")
                                    ) {
                                        Text("Configurar")
                                    }
                                }
                            }
                        }
                    }
                }

                // Failover Events History Section
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Histórico de Failover",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        if (failoverLogs.isNotEmpty()) {
                            TextButton(
                                onClick = { viewModel.clearFailoverLogs() },
                                modifier = Modifier.testTag("clear_failover_logs_btn")
                            ) {
                                Text("Limpar")
                            }
                        }
                    }
                }

                if (failoverLogs.isEmpty()) {
                    item {
                        MinaGlassCard {
                            Text(
                                text = "Nenhum failover disparado nesta sessão. Se o modelo principal atingir timeout ou limite de cota, os desvios aparecerão aqui.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(failoverLogs) { log ->
                        MinaGlassCard(highlighted = true) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${log.fromModel} → ${log.toModel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = AmberNotice,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = timeFormat.format(Date(log.timestamp)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "Motivo: ${log.reason}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
