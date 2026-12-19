package com.example.mina.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class AiProviderType(
    val displayName: String,
    val shortName: String,
    val requiresApiKey: Boolean,
    val supportsCustomBaseUrl: Boolean,
    val isLocalOrDevice: Boolean
) {
    GOOGLE_FIREBASE(
        displayName = "Google (Firebase AI Logic)",
        shortName = "Google",
        requiresApiKey = false,
        supportsCustomBaseUrl = false,
        isLocalOrDevice = false
    ),
    OPENROUTER(
        displayName = "OpenRouter",
        shortName = "OpenRouter",
        requiresApiKey = true,
        supportsCustomBaseUrl = true,
        isLocalOrDevice = false
    ),
    OLLAMA(
        displayName = "Ollama (Local / LAN)",
        shortName = "Ollama",
        requiresApiKey = false,
        supportsCustomBaseUrl = true,
        isLocalOrDevice = true
    ),
    FREELLMAPI(
        displayName = "FreeLLMAPI",
        shortName = "FreeLLMAPI",
        requiresApiKey = true,
        supportsCustomBaseUrl = true,
        isLocalOrDevice = false
    ),
    OFFLINE(
        displayName = "Mina Compacta (Offline)",
        shortName = "Offline",
        requiresApiKey = false,
        supportsCustomBaseUrl = false,
        isLocalOrDevice = true
    )
}

@Serializable
enum class MinaScreenKey(
    val label: String,
    val description: String
) {
    HOME(
        label = "Início / Papel de Parede",
        description = "Reações e ações na tela inicial e wallpaper"
    ),
    CHAT(
        label = "Conversa",
        description = "Bate-papo principal de texto e imagens"
    ),
    VOICE(
        label = "Chamada de Voz",
        description = "Respostas rápidas para TTS/STT em tempo real"
    ),
    ROOM(
        label = "Quarto Virtual",
        description = "Interações de carinho, presente e humor"
    ),
    WARDROBE(
        label = "Guarda-Roupa / Aparência",
        description = "Escolha autônoma de figurino e cenário"
    ),
    SCREEN_VISION(
        label = "Ver a Tela",
        description = "Análise visual e comentários sobre capturas de tela"
    )
}

@Serializable
data class ProviderEndpointConfig(
    val provider: AiProviderType,
    val enabled: Boolean,
    val baseUrl: String = "",
    val defaultModel: String = "",
    // Kept strictly in device-local SharedPreferences (excluded from cloud backup & Firestore).
    val apiKey: String = ""
)

@Serializable
data class ScreenModelAssignment(
    val provider: AiProviderType,
    val modelId: String
)

@Serializable
data class MultiProviderSettings(
    val failoverEnabled: Boolean = true,
    val failoverOrder: List<AiProviderType> = AiProviderCatalog.defaultFailoverOrder,
    val providerConfigs: List<ProviderEndpointConfig> = AiProviderCatalog.defaultProviderConfigs,
    val screenAssignments: Map<MinaScreenKey, ScreenModelAssignment> = emptyMap()
) {
    fun configFor(provider: AiProviderType): ProviderEndpointConfig =
        providerConfigs.firstOrNull { it.provider == provider }
            ?: AiProviderCatalog.defaultConfigFor(provider)

    fun isProviderUsable(provider: AiProviderType): Boolean {
        val cfg = configFor(provider)
        if (!cfg.enabled) return false
        return when (provider) {
            AiProviderType.GOOGLE_FIREBASE, AiProviderType.OFFLINE -> true
            AiProviderType.OLLAMA -> cfg.baseUrl.isNotBlank() && cfg.defaultModel.isNotBlank()
            AiProviderType.OPENROUTER, AiProviderType.FREELLMAPI ->
                cfg.baseUrl.isNotBlank() && cfg.defaultModel.isNotBlank() && cfg.apiKey.isNotBlank()
        }
    }
}

data class AiRouteTarget(
    val provider: AiProviderType,
    val modelId: String,
    val baseUrl: String = "",
    val apiKey: String = ""
)

object AiProviderCatalog {
    val defaultFailoverOrder: List<AiProviderType> = listOf(
        AiProviderType.GOOGLE_FIREBASE,
        AiProviderType.OPENROUTER,
        AiProviderType.FREELLMAPI,
        AiProviderType.OLLAMA,
        AiProviderType.OFFLINE
    )

    val defaultProviderConfigs: List<ProviderEndpointConfig> = listOf(
        ProviderEndpointConfig(
            provider = AiProviderType.GOOGLE_FIREBASE,
            enabled = true,
            baseUrl = "",
            defaultModel = MinaAiService.MODEL_HYDROGEN
        ),
        ProviderEndpointConfig(
            provider = AiProviderType.OPENROUTER,
            enabled = false,
            baseUrl = "https://openrouter.ai/api/v1",
            defaultModel = "openrouter/auto"
        ),
        ProviderEndpointConfig(
            provider = AiProviderType.OLLAMA,
            enabled = false,
            baseUrl = "http://10.0.2.2:11434/v1",
            defaultModel = "llama3.2"
        ),
        ProviderEndpointConfig(
            provider = AiProviderType.FREELLMAPI,
            enabled = false,
            baseUrl = "https://api.freellmapi.com/v1",
            defaultModel = "gpt-4o-mini"
        ),
        ProviderEndpointConfig(
            provider = AiProviderType.OFFLINE,
            enabled = true,
            baseUrl = "",
            defaultModel = "mina-offline-compact"
        )
    )

    fun defaultConfigFor(provider: AiProviderType): ProviderEndpointConfig =
        defaultProviderConfigs.first { it.provider == provider }

    fun presetModelsFor(provider: AiProviderType): List<String> = when (provider) {
        AiProviderType.GOOGLE_FIREBASE -> listOf(
            MinaAiService.MODEL_HYDROGEN,
            MinaAiService.MODEL_FLASH_LITE,
            MinaAiService.MODEL_FLASH_38
        )
        AiProviderType.OPENROUTER -> listOf(
            "openrouter/auto",
            "google/gemini-2.5-flash",
            "meta-llama/llama-3.3-70b-instruct:free",
            "anthropic/claude-3.5-haiku"
        )
        AiProviderType.OLLAMA -> listOf(
            "llama3.2",
            "qwen2.5:3b",
            "gemma3:4b",
            "llava"
        )
        AiProviderType.FREELLMAPI -> listOf(
            "gpt-4o-mini",
            "llama-3.3-70b",
            "deepseek-chat",
            "gemini-2.5-flash"
        )
        AiProviderType.OFFLINE -> listOf("mina-offline-compact")
    }

    fun shortLabelForModel(modelId: String): String = when (modelId) {
        MinaAiService.MODEL_HYDROGEN -> "Gemini 4 Hydrogen"
        MinaAiService.MODEL_FLASH_LITE -> "Gemini 3.5 Flash-Lite"
        MinaAiService.MODEL_FLASH_38 -> "Gemini 3.8 Flash"
        "mina-offline-compact" -> "Mina Compacta (Offline)"
        else -> modelId.substringAfterLast('/')
    }
}

object AiProviderRouting {

    fun resolvePrimaryTarget(
        screenKey: MinaScreenKey,
        defaultProfileModel: String,
        settings: MultiProviderSettings
    ): AiRouteTarget {
        val assigned = settings.screenAssignments[screenKey]
        if (assigned != null) {
            val cfg = settings.configFor(assigned.provider)
            val resolvedModel = assigned.modelId.trim().ifBlank { cfg.defaultModel }
            return AiRouteTarget(
                provider = assigned.provider,
                modelId = resolvedModel,
                baseUrl = cfg.baseUrl.trim(),
                apiKey = cfg.apiKey.trim()
            )
        }

        if (defaultProfileModel == "mina-offline-compact") {
            return AiRouteTarget(
                provider = AiProviderType.OFFLINE,
                modelId = "mina-offline-compact"
            )
        }

        // Prefer the first usable provider in failoverOrder if Google is disabled
        val googleCfg = settings.configFor(AiProviderType.GOOGLE_FIREBASE)
        if (googleCfg.enabled) {
            return AiRouteTarget(
                provider = AiProviderType.GOOGLE_FIREBASE,
                modelId = MinaAiService.resolveCloudModelName(defaultProfileModel)
            )
        }

        val firstUsable = settings.failoverOrder.firstOrNull { settings.isProviderUsable(it) }
        if (firstUsable != null) {
            val cfg = settings.configFor(firstUsable)
            return AiRouteTarget(
                provider = firstUsable,
                modelId = cfg.defaultModel.trim(),
                baseUrl = cfg.baseUrl.trim(),
                apiKey = cfg.apiKey.trim()
            )
        }

        return AiRouteTarget(
            provider = AiProviderType.GOOGLE_FIREBASE,
            modelId = MinaAiService.resolveCloudModelName(defaultProfileModel)
        )
    }

    /**
     * Builds the ordered execution chain of providers to try.
     * The primary target (per-screen assignment or default) always comes first if usable;
     * when failover is enabled, all remaining usable providers in [MultiProviderSettings.failoverOrder] follow.
     * The OFFLINE provider is excluded from the HTTP/Cloud chain unless explicitly requested,
     * since the ViewModel invokes MinaOfflineAssistantEngine when cloud/local HTTP providers fail.
     */
    fun buildCandidateChain(
        screenKey: MinaScreenKey,
        defaultProfileModel: String,
        settings: MultiProviderSettings,
        includeOfflineInChain: Boolean = false
    ): List<AiRouteTarget> {
        val result = mutableListOf<AiRouteTarget>()
        val seenProviders = mutableSetOf<AiProviderType>()

        val primary = resolvePrimaryTarget(screenKey, defaultProfileModel, settings)
        val primaryAllowed = (primary.provider != AiProviderType.OFFLINE || includeOfflineInChain)
        if (primaryAllowed && settings.isProviderUsable(primary.provider)) {
            result.add(primary)
            seenProviders.add(primary.provider)
        }

        if (settings.failoverEnabled || result.isEmpty()) {
            val order = (settings.failoverOrder + AiProviderCatalog.defaultFailoverOrder).distinct()
            for (provider in order) {
                if (provider in seenProviders) continue
                if (provider == AiProviderType.OFFLINE && !includeOfflineInChain) continue
                if (!settings.isProviderUsable(provider)) continue

                val cfg = settings.configFor(provider)
                val modelId = if (provider == AiProviderType.GOOGLE_FIREBASE) {
                    MinaAiService.resolveCloudModelName(
                        cfg.defaultModel.ifBlank { defaultProfileModel }
                    )
                } else {
                    cfg.defaultModel.trim()
                }
                result.add(
                    AiRouteTarget(
                        provider = provider,
                        modelId = modelId,
                        baseUrl = cfg.baseUrl.trim(),
                        apiKey = cfg.apiKey.trim()
                    )
                )
                seenProviders.add(provider)
                if (!settings.failoverEnabled) break
            }
        }

        return result
    }
}

class LocalAiProviderStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _settingsFlow = MutableStateFlow(loadSettings())
    val settingsFlow: StateFlow<MultiProviderSettings> = _settingsFlow.asStateFlow()

    fun getSettings(): MultiProviderSettings = _settingsFlow.value

    fun saveSettings(settings: MultiProviderSettings) {
        val sanitized = normalizeSettings(settings)
        prefs.edit().putString(KEY_SETTINGS, json.encodeToString(sanitized)).apply()
        _settingsFlow.value = sanitized
    }

    private fun loadSettings(): MultiProviderSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return MultiProviderSettings()
        return try {
            normalizeSettings(json.decodeFromString<MultiProviderSettings>(raw))
        } catch (_: Exception) {
            MultiProviderSettings()
        }
    }

    private fun normalizeSettings(raw: MultiProviderSettings): MultiProviderSettings {
        val existingByProvider = raw.providerConfigs.associateBy { it.provider }
        val mergedConfigs = AiProviderType.entries.map { type ->
            val existing = existingByProvider[type]
            val default = AiProviderCatalog.defaultConfigFor(type)
            if (existing == null) default
            else existing.copy(
                baseUrl = existing.baseUrl.trim(),
                defaultModel = existing.defaultModel.trim().ifBlank { default.defaultModel },
                apiKey = existing.apiKey.trim()
            )
        }
        val mergedOrder = (raw.failoverOrder + AiProviderCatalog.defaultFailoverOrder).distinct()
        return raw.copy(
            failoverOrder = mergedOrder,
            providerConfigs = mergedConfigs
        )
    }

    companion object {
        const val PREFS_NAME = "mina_ai_providers_local"
        private const val KEY_SETTINGS = "multi_provider_settings_v1"
    }
}
