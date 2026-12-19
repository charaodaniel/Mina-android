package com.example.mina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.mina.data.AiProviderCatalog
import com.example.mina.data.AiProviderType
import com.example.mina.data.MinaScreenKey
import com.example.mina.data.MultiProviderSettings
import com.example.mina.data.ProviderEndpointConfig
import com.example.mina.data.ProviderTestResult
import com.example.mina.data.ScreenModelAssignment
import com.example.mina.ui.theme.MinaOnlineGreen
import com.example.mina.ui.theme.MinaSakuraPink
import com.example.mina.ui.theme.MinaVioletPrimary
import kotlinx.coroutines.launch

@Composable
fun MultiProviderSection(
    settings: MultiProviderSettings,
    onSettingsChange: (MultiProviderSettings) -> Unit,
    onTestProvider: (suspend (ProviderEndpointConfig) -> ProviderTestResult)? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Cloud,
                contentDescription = null,
                tint = MinaSakuraPink,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Provedores de IA Compatíveis",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = "Google funciona direto sem chave. OpenRouter, Ollama e FreeLLMAPI ficam salvos apenas neste aparelho (fora da nuvem).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        val editableProviders = listOf(
            AiProviderType.GOOGLE_FIREBASE,
            AiProviderType.OPENROUTER,
            AiProviderType.OLLAMA,
            AiProviderType.FREELLMAPI
        )
        editableProviders.forEach { provider ->
            val cfg = settings.configFor(provider)
            ProviderConfigCard(
                config = cfg,
                isUsable = settings.isProviderUsable(provider),
                onUpdate = { updated ->
                    val nextList = settings.providerConfigs.map {
                        if (it.provider == provider) updated else it
                    }
                    onSettingsChange(settings.copy(providerConfigs = nextList))
                },
                onTestProvider = onTestProvider
            )
        }
    }
}

@Composable
private fun ProviderConfigCard(
    config: ProviderEndpointConfig,
    isUsable: Boolean,
    onUpdate: (ProviderEndpointConfig) -> Unit,
    onTestProvider: (suspend (ProviderEndpointConfig) -> ProviderTestResult)?
) {
    val scope = rememberCoroutineScope()
    var expanded by remember(config.provider) { mutableStateOf(config.enabled && config.provider != AiProviderType.GOOGLE_FIREBASE) }
    var showApiKey by remember(config.provider) { mutableStateOf(false) }
    var isTesting by remember(config.provider) { mutableStateOf(false) }
    var testResult by remember(config.provider) { mutableStateOf<ProviderTestResult?>(null) }

    val statusText = when {
        !config.enabled -> "Desativado"
        isUsable -> "Pronto"
        config.provider.requiresApiKey && config.apiKey.isBlank() -> "Falta chave"
        else -> "Configurar URL"
    }
    val statusColor = when {
        !config.enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        isUsable -> MinaOnlineGreen
        else -> MinaSakuraPink
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (config.enabled) 1.5.dp else 1.dp,
                color = if (config.enabled) MinaVioletPrimary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                shape = RoundedCornerShape(18.dp)
            )
            .testTag("provider_card_${config.provider.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = config.provider.displayName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = statusColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = AiProviderCatalog.shortLabelForModel(config.defaultModel),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = config.enabled,
                    onCheckedChange = { enabled ->
                        onUpdate(config.copy(enabled = enabled))
                        if (enabled && config.provider != AiProviderType.GOOGLE_FIREBASE) {
                            expanded = true
                        }
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = MinaVioletPrimary),
                    modifier = Modifier.testTag("provider_toggle_${config.provider.name.lowercase()}")
                )
            }

            if (expanded) {
                if (config.provider == AiProviderType.GOOGLE_FIREBASE) {
                    Text(
                        text = "Usa o Firebase AI Logic automaticamente — nenhuma chave de API é necessária.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (config.provider.supportsCustomBaseUrl) {
                    OutlinedTextField(
                        value = config.baseUrl,
                        onValueChange = { onUpdate(config.copy(baseUrl = it)) },
                        label = {
                            Text(
                                if (config.provider == AiProviderType.OLLAMA) "URL do Ollama (ex: http://192.168.1.10:11434/v1)"
                                else "URL Base da API (OpenAI-compatível)"
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("provider_url_${config.provider.name.lowercase()}")
                    )
                }

                OutlinedTextField(
                    value = config.defaultModel,
                    onValueChange = { onUpdate(config.copy(defaultModel = it)) },
                    label = { Text("Modelo padrão") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("provider_model_${config.provider.name.lowercase()}")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiProviderCatalog.presetModelsFor(config.provider).forEach { preset ->
                        FilterChip(
                            selected = config.defaultModel == preset,
                            onClick = { onUpdate(config.copy(defaultModel = preset)) },
                            label = { Text(AiProviderCatalog.shortLabelForModel(preset)) }
                        )
                    }
                }

                if (config.provider.requiresApiKey) {
                    OutlinedTextField(
                        value = config.apiKey,
                        onValueChange = { onUpdate(config.copy(apiKey = it)) },
                        label = { Text("Chave de API (salva só localmente)") },
                        singleLine = true,
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    imageVector = if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showApiKey) "Ocultar chave" else "Mostrar chave"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("provider_key_${config.provider.name.lowercase()}")
                    )
                }

                if (onTestProvider != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            enabled = !isTesting,
                            onClick = {
                                scope.launch {
                                    isTesting = true
                                    testResult = null
                                    testResult = onTestProvider(config)
                                    isTesting = false
                                }
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("provider_test_${config.provider.name.lowercase()}")
                        ) {
                            if (isTesting) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MinaSakuraPink,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.NetworkCheck,
                                    contentDescription = "Testar conexão",
                                    tint = MinaSakuraPink,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isTesting) "Testando..." else "Testar Conexão")
                        }
                    }

                    val res = testResult
                    if (res != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = (if (res.success) MinaOnlineGreen else MaterialTheme.colorScheme.error).copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (res.success) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (res.success) MinaOnlineGreen else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = res.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (res.success) MinaOnlineGreen else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FailoverPrioritySection(
    settings: MultiProviderSettings,
    onSettingsChange: (MultiProviderSettings) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MinaVioletPrimary.copy(alpha = 0.45f),
                RoundedCornerShape(18.dp)
            )
    ) {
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = null,
                        tint = MinaSakuraPink,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Failover Automático",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Se um provedor falhar ou demorar, alterna automaticamente para o próximo da lista",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = settings.failoverEnabled,
                    onCheckedChange = { onSettingsChange(settings.copy(failoverEnabled = it)) },
                    colors = SwitchDefaults.colors(checkedTrackColor = MinaVioletPrimary),
                    modifier = Modifier.testTag("failover_enabled_switch")
                )
            }

            val order = (settings.failoverOrder + AiProviderCatalog.defaultFailoverOrder).distinct()
            order.forEachIndexed { index, provider ->
                val usable = settings.isProviderUsable(provider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${index + 1}.",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MinaSakuraPink,
                        modifier = Modifier.width(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = provider.shortName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (usable) "Ativo na fila" else "Inativo / pendente",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (usable) MinaOnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        enabled = index > 0,
                        onClick = {
                            val mutable = order.toMutableList()
                            val temp = mutable[index - 1]
                            mutable[index - 1] = mutable[index]
                            mutable[index] = temp
                            onSettingsChange(settings.copy(failoverOrder = mutable))
                        },
                        modifier = Modifier.testTag("failover_up_${provider.name.lowercase()}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowUpward,
                            contentDescription = "Subir prioridade de ${provider.shortName}"
                        )
                    }
                    IconButton(
                        enabled = index < order.lastIndex,
                        onClick = {
                            val mutable = order.toMutableList()
                            val temp = mutable[index + 1]
                            mutable[index + 1] = mutable[index]
                            mutable[index] = temp
                            onSettingsChange(settings.copy(failoverOrder = mutable))
                        },
                        modifier = Modifier.testTag("failover_down_${provider.name.lowercase()}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowDownward,
                            contentDescription = "Descer prioridade de ${provider.shortName}"
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PerScreenModelSection(
    settings: MultiProviderSettings,
    onSettingsChange: (MultiProviderSettings) -> Unit
) {
    var editingScreen by remember { mutableStateOf<MinaScreenKey?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Layers,
                contentDescription = null,
                tint = MinaSakuraPink,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Modelo por Tela / Aparência",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = "Defina um provedor e modelo específico para cada tela, incluindo papel de parede/aparência e visão de tela.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        MinaScreenKey.entries.forEach { screenKey ->
            val assignment = settings.screenAssignments[screenKey]
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .border(
                        1.dp,
                        if (assignment != null) MinaSakuraPink.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        RoundedCornerShape(16.dp)
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .testTag("screen_model_card_${screenKey.name.lowercase()}")
                    .clickable { editingScreen = screenKey }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = screenKey.label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = screenKey.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (assignment != null) MinaVioletPrimary.copy(alpha = 0.25f)
                        else MaterialTheme.colorScheme.surface
                    ) {
                        Text(
                            text = if (assignment != null) {
                                "${assignment.provider.shortName}\n${AiProviderCatalog.shortLabelForModel(assignment.modelId)}"
                            } else {
                                "Usar Padrão"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (assignment != null) MinaSakuraPink else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }

    val targetScreen = editingScreen
    if (targetScreen != null) {
        val current = settings.screenAssignments[targetScreen]
        var pickedProvider by remember(targetScreen) {
            mutableStateOf(current?.provider ?: AiProviderType.GOOGLE_FIREBASE)
        }
        var pickedModel by remember(targetScreen) {
            mutableStateOf(
                current?.modelId ?: settings.configFor(pickedProvider).defaultModel
            )
        }

        AlertDialog(
            onDismissRequest = { editingScreen = null },
            title = { Text("Modelo para ${targetScreen.label}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Provedor:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AiProviderType.entries.forEach { provider ->
                            FilterChip(
                                selected = pickedProvider == provider,
                                onClick = {
                                    pickedProvider = provider
                                    pickedModel = settings.configFor(provider).defaultModel
                                },
                                label = { Text(provider.shortName) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = pickedModel,
                        onValueChange = { pickedModel = it },
                        label = { Text("ID do modelo") },
                        singleLine = true,
                        enabled = pickedProvider != AiProviderType.OFFLINE,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AiProviderCatalog.presetModelsFor(pickedProvider).forEach { preset ->
                            FilterChip(
                                selected = pickedModel == preset,
                                onClick = { pickedModel = preset },
                                label = { Text(AiProviderCatalog.shortLabelForModel(preset)) }
                            )
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        val nextMap = settings.screenAssignments.toMutableMap()
                        nextMap.remove(targetScreen)
                        onSettingsChange(settings.copy(screenAssignments = nextMap))
                        editingScreen = null
                    }
                ) {
                    Text("Usar Padrão")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val nextMap = settings.screenAssignments.toMutableMap()
                        nextMap[targetScreen] = ScreenModelAssignment(
                            provider = pickedProvider,
                            modelId = pickedModel.trim().ifBlank { settings.configFor(pickedProvider).defaultModel }
                        )
                        onSettingsChange(settings.copy(screenAssignments = nextMap))
                        editingScreen = null
                    }
                ) {
                    Text("Aplicar")
                }
            }
        )
    }
}
