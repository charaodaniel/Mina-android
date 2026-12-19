package com.example.mina.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.HarmBlockThreshold
import com.google.firebase.ai.type.HarmCategory
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.SafetySetting
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "MinaAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiReplyResult(
    val text: String,
    val provider: AiProviderType,
    val modelId: String,
    val usedFailover: Boolean
)

data class ProviderTestResult(
    val success: Boolean,
    val latencyMs: Long,
    val message: String
)

class MinaAiService {

    private val adultCompanionSafetySettings = listOf(
        SafetySetting(HarmCategory.HARASSMENT, HarmBlockThreshold.OFF),
        SafetySetting(HarmCategory.SEXUALLY_EXPLICIT, HarmBlockThreshold.OFF),
        SafetySetting(HarmCategory.DANGEROUS_CONTENT, HarmBlockThreshold.MEDIUM_AND_ABOVE),
        SafetySetting(HarmCategory.HATE_SPEECH, HarmBlockThreshold.MEDIUM_AND_ABOVE)
    )

    private fun buildSystemInstructionText(
        profile: UserProfile,
        memories: List<MemoryMoment>,
        clonedRepoName: String = "",
        clonedArtifacts: List<ClonedArtifact> = emptyList(),
        customOutfits: List<CustomOutfitRecord> = emptyList(),
        selectedScenarioId: String? = null,
        userLocationSummary: String = "",
        devProjects: List<DevProjectRecord> = emptyList(),
        devServerUrl: String = "",
        speakerRole: String = profile.activeAssistant,
        dualModeEnabled: Boolean = profile.dualModeEnabled,
        assistantSheets: Map<String, AssistantSheet> = emptyMap()
    ): String = com.example.mina.data.prompts.MinaPromptModules.buildFullSystemInstruction(
        profile = profile,
        memories = memories,
        clonedRepoName = clonedRepoName,
        clonedArtifacts = clonedArtifacts,
        customOutfits = customOutfits,
        selectedScenarioId = selectedScenarioId,
        userLocationSummary = userLocationSummary,
        devProjects = devProjects,
        devServerUrl = devServerUrl,
        speakerRole = speakerRole,
        dualModeEnabled = dualModeEnabled,
        assistantSheets = assistantSheets
    )

    private fun buildSystemInstruction(
        profile: UserProfile,
        memories: List<MemoryMoment>,
        clonedRepoName: String = "",
        clonedArtifacts: List<ClonedArtifact> = emptyList()
    ): Content = content {
        text(buildSystemInstructionText(profile, memories, clonedRepoName, clonedArtifacts))
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content,
        maxTokens: Int
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            // maxOutputTokens is shared with internal thinking tokens.
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        safetySettings = adultCompanionSafetySettings,
        systemInstruction = systemInstruction
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun runGoogleStream(
        modelName: String,
        promptText: String,
        historyMessages: List<ChatMessage>,
        systemInstruction: Content,
        profile: UserProfile,
        attachedImages: List<Bitmap>,
        onChunk: (String) -> Unit
    ): String {
        val selectedModelName = resolveCloudModelName(modelName)
        val primaryLevel = resolveThinkingLevel(selectedModelName, profile.thinkingMode, profile.economicMode)
        val primaryTokens = resolveMaxOutputTokens(profile.thinkingMode, profile.economicMode)
        val primary = createModel(selectedModelName, primaryLevel, systemInstruction, primaryTokens)
        val fallbackTokens = resolveMaxOutputTokens("Rápido", profile.economicMode)
        val fallback = if (selectedModelName == MODEL_FLASH_LITE && primaryLevel == ThinkingLevel.MINIMAL) {
            primary
        } else {
            createModel(MODEL_FLASH_LITE, ThinkingLevel.MINIMAL, systemInstruction, fallbackTokens)
        }

        val chatHistory = historyMessages.takeLast(14).map { msg ->
            val speaker = msg.resolvedSpeaker()
            val body = msg.displayBody()
            val formattedText = when (speaker) {
                "manu" -> "[Manu]: $body"
                "mina" -> if (profile.dualModeEnabled || profile.activeAssistant == "manu") "[Mina]: $body" else body
                else -> body
            }
            content(role = if (speaker == "user") "user" else "model") {
                text(formattedText)
            }
        }

        val safeAttachedImages = attachedImages
            .filter { !it.isRecycled }
            .map { ImageStorageHelper.ensureSoftwareArgbBitmap(it) }

        val promptContent = content(role = "user") {
            for (img in safeAttachedImages) {
                image(img)
            }
            text(promptText)
        }

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = chatHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            val result = accumulated.toString().trim()
            if (result.isEmpty()) {
                throw IllegalStateException("A Mina ficou sem resposta no momento. Tente novamente.")
            }
            result
        }
    }

    suspend fun streamReply(
        userMessage: String,
        historyMessages: List<ChatMessage>,
        profile: UserProfile,
        memories: List<MemoryMoment>,
        attachedImage: Bitmap? = null,
        clonedRepoName: String = "",
        clonedArtifacts: List<ClonedArtifact> = emptyList(),
        onChunk: (String) -> Unit
    ): String {
        val systemInstruction = buildSystemInstruction(
            profile = profile,
            memories = memories,
            clonedRepoName = clonedRepoName,
            clonedArtifacts = clonedArtifacts
        )
        val promptText = formatPromptWithVisionHint(userMessage, attachedImage != null)
        return runGoogleStream(
            modelName = profile.selectedModel,
            promptText = promptText,
            historyMessages = historyMessages,
            systemInstruction = systemInstruction,
            profile = profile,
            attachedImages = listOfNotNull(attachedImage),
            onChunk = onChunk
        )
    }

    suspend fun streamReplyWithFailover(
        userMessage: String,
        historyMessages: List<ChatMessage>,
        profile: UserProfile,
        memories: List<MemoryMoment>,
        screenKey: MinaScreenKey,
        providerSettings: MultiProviderSettings,
        attachedImage: Bitmap? = null,
        attachedImages: List<Bitmap> = emptyList(),
        clonedRepoName: String = "",
        clonedArtifacts: List<ClonedArtifact> = emptyList(),
        customOutfits: List<CustomOutfitRecord> = emptyList(),
        selectedScenarioId: String? = null,
        userLocationSummary: String = "",
        devProjects: List<DevProjectRecord> = emptyList(),
        devServerUrl: String = "",
        speakerRole: String = profile.activeAssistant,
        dualModeEnabled: Boolean = profile.dualModeEnabled,
        assistantSheets: Map<String, AssistantSheet> = emptyMap(),
        onProviderStatus: (provider: AiProviderType, modelId: String, isFailover: Boolean) -> Unit = { _, _, _ -> },
        onChunk: (String) -> Unit
    ): AiReplyResult {
        val allImages = buildList {
            if (attachedImage != null) add(attachedImage)
            addAll(attachedImages)
        }
        val systemText = buildSystemInstructionText(
            profile = profile,
            memories = memories,
            clonedRepoName = clonedRepoName,
            clonedArtifacts = clonedArtifacts,
            customOutfits = customOutfits,
            selectedScenarioId = selectedScenarioId,
            userLocationSummary = userLocationSummary,
            devProjects = devProjects,
            devServerUrl = devServerUrl,
            speakerRole = speakerRole,
            dualModeEnabled = dualModeEnabled,
            assistantSheets = assistantSheets
        )
        val systemContent = content { text(systemText) }
        val activeDisplayName = assistantSheets[speakerRole]?.name?.takeIf { it.isNotBlank() }
            ?: if (speakerRole.equals("manu", ignoreCase = true)) "Manu" else "Mina"
        val promptText = formatPromptWithVisionHint(userMessage, allImages.isNotEmpty(), activeDisplayName)
        val maxTokens = resolveMaxOutputTokens(profile.thinkingMode, profile.economicMode)

        val effectiveScreenKey = if (allImages.isNotEmpty() && providerSettings.screenAssignments[MinaScreenKey.SCREEN_VISION] != null) {
            MinaScreenKey.SCREEN_VISION
        } else {
            screenKey
        }

        val candidates = AiProviderRouting.buildCandidateChain(
            screenKey = effectiveScreenKey,
            defaultProfileModel = profile.selectedModel,
            settings = providerSettings,
            includeOfflineInChain = false
        )

        if (candidates.isEmpty()) {
            throw IllegalStateException("Nenhum provedor de IA está ativo e configurado no momento.")
        }

        var lastError: Exception? = null
        candidates.forEachIndexed { index, target ->
            val isFailoverAttempt = index > 0
            onProviderStatus(target.provider, target.modelId, isFailoverAttempt)
            try {
                val reply = when (target.provider) {
                    AiProviderType.GOOGLE_FIREBASE -> runGoogleStream(
                        modelName = target.modelId,
                        promptText = promptText,
                        historyMessages = historyMessages,
                        systemInstruction = systemContent,
                        profile = profile,
                        attachedImages = allImages,
                        onChunk = onChunk
                    )

                    AiProviderType.OPENROUTER,
                    AiProviderType.OLLAMA,
                    AiProviderType.FREELLMAPI -> {
                        val text = withTimeout(FALLBACK_TIMEOUT_MS) {
                            OpenAiCompatibleClient.generateReply(
                                target = target,
                                systemInstruction = systemText,
                                historyMessages = historyMessages,
                                userMessage = promptText,
                                maxTokens = maxTokens,
                                attachedImages = allImages
                            )
                        }
                        onChunk(text)
                        text
                    }

                    AiProviderType.OFFLINE -> {
                        throw IllegalStateException("Provedor offline deve ser tratado localmente.")
                    }
                }
                return AiReplyResult(
                    text = reply,
                    provider = target.provider,
                    modelId = target.modelId,
                    usedFailover = isFailoverAttempt
                )
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Provider ${target.provider.shortName} (${target.modelId}) timed out; failover=${providerSettings.failoverEnabled}", e)
                lastError = e
                if (!providerSettings.failoverEnabled) throw e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Provider ${target.provider.shortName} (${target.modelId}) failed: ${e.message}", e)
                lastError = e
                if (!providerSettings.failoverEnabled) throw e
            }
        }

        throw lastError ?: IllegalStateException("Todos os provedores de IA falharam ao responder.")
    }

    suspend fun testProviderConnection(config: ProviderEndpointConfig): ProviderTestResult {
        val startMs = System.currentTimeMillis()
        if (config.provider == AiProviderType.OFFLINE) {
            return ProviderTestResult(
                success = true,
                latencyMs = 0L,
                message = "Motor offline pronto no aparelho ✓"
            )
        }
        return try {
            when (config.provider) {
                AiProviderType.GOOGLE_FIREBASE -> {
                    val modelName = resolveCloudModelName(config.defaultModel)
                    val level = resolveThinkingLevel(modelName, "Rápido", economicMode = true)
                    val model = createModel(
                        modelName = modelName,
                        level = level,
                        systemInstruction = content { text("Responda de forma mínima.") },
                        maxTokens = 32
                    )
                    val reply = withTimeout(12_000L) {
                        val buf = StringBuilder()
                        model.generateContentStream("Diga apenas: OK").collect { chunk ->
                            chunk.text?.let { buf.append(it) }
                        }
                        buf.toString().trim()
                    }
                    val elapsed = System.currentTimeMillis() - startMs
                    if (reply.isNotBlank()) {
                        ProviderTestResult(true, elapsed, "Conectado • ${elapsed} ms")
                    } else {
                        ProviderTestResult(false, elapsed, "Resposta vazia do servidor Google.")
                    }
                }
                AiProviderType.OPENROUTER,
                AiProviderType.OLLAMA,
                AiProviderType.FREELLMAPI -> {
                    val target = AiRouteTarget(
                        provider = config.provider,
                        modelId = config.defaultModel.trim(),
                        baseUrl = config.baseUrl.trim(),
                        apiKey = config.apiKey.trim()
                    )
                    val reply = withTimeout(15_000L) {
                        OpenAiCompatibleClient.generateReply(
                            target = target,
                            systemInstruction = "Responda apenas OK.",
                            historyMessages = emptyList(),
                            userMessage = "OK",
                            maxTokens = 16
                        )
                    }
                    val elapsed = System.currentTimeMillis() - startMs
                    if (reply.isNotBlank()) {
                        ProviderTestResult(true, elapsed, "Conectado • ${elapsed} ms")
                    } else {
                        ProviderTestResult(false, elapsed, "Resposta vazia de ${config.provider.shortName}.")
                    }
                }
                AiProviderType.OFFLINE -> ProviderTestResult(true, 0L, "Pronto")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - startMs
            ProviderTestResult(
                success = false,
                latencyMs = elapsed,
                message = e.localizedMessage?.take(140) ?: "Falha ao conectar."
            )
        }
    }

    suspend fun generateQuickReaction(
        actionPrompt: String,
        profile: UserProfile,
        memories: List<MemoryMoment>,
        screenKey: MinaScreenKey = MinaScreenKey.ROOM,
        providerSettings: MultiProviderSettings? = null,
        speakerRole: String = profile.activeAssistant,
        dualModeEnabled: Boolean = profile.dualModeEnabled,
        assistantSheets: Map<String, AssistantSheet> = emptyMap()
    ): String {
        if (providerSettings != null) {
            val candidates = AiProviderRouting.buildCandidateChain(
                screenKey = screenKey,
                defaultProfileModel = profile.selectedModel,
                settings = providerSettings,
                includeOfflineInChain = false
            )
            if (candidates.isNotEmpty()) {
                val systemText = buildSystemInstructionText(
                    profile = profile,
                    memories = memories,
                    speakerRole = speakerRole,
                    dualModeEnabled = dualModeEnabled,
                    assistantSheets = assistantSheets
                )
                val systemContent = content { text(systemText) }
                val primaryTokens = resolveMaxOutputTokens("Rápido", economicMode = true)
                var lastErr: Exception? = null

                for (target in candidates) {
                    try {
                        return when (target.provider) {
                            AiProviderType.GOOGLE_FIREBASE -> {
                                val resolved = resolveCloudModelName(target.modelId)
                                val level = resolveThinkingLevel(resolved, "Rápido", economicMode = true)
                                val primary = createModel(resolved, level, systemContent, primaryTokens)
                                val fallback = createModel(
                                    MODEL_HYDROGEN,
                                    ThinkingLevel.LOW,
                                    systemContent,
                                    resolveMaxOutputTokens("Rápido", economicMode = false)
                                )
                                runWithFallback(primary, fallback) { model ->
                                    val buffer = StringBuilder()
                                    model.generateContentStream(actionPrompt).collect { chunk ->
                                        val delta = chunk.text
                                        if (!delta.isNullOrEmpty()) buffer.append(delta)
                                    }
                                    buffer.toString().trim().ifEmpty {
                                        throw IllegalStateException("Não foi possível gerar uma reação agora.")
                                    }
                                }
                            }
                            AiProviderType.OPENROUTER,
                            AiProviderType.OLLAMA,
                            AiProviderType.FREELLMAPI -> withTimeout(PRIMARY_TIMEOUT_MS) {
                                OpenAiCompatibleClient.generateReply(
                                    target = target,
                                    systemInstruction = systemText,
                                    historyMessages = emptyList(),
                                    userMessage = actionPrompt,
                                    maxTokens = primaryTokens
                                )
                            }
                            AiProviderType.OFFLINE -> throw IllegalStateException("Offline")
                        }
                    } catch (e: TimeoutCancellationException) {
                        currentCoroutineContext().ensureActive()
                        lastErr = e
                        if (!providerSettings.failoverEnabled) throw e
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        lastErr = e
                        if (!providerSettings.failoverEnabled) throw e
                    }
                }
                if (lastErr != null) throw lastErr
            }
        }

        val systemInstruction = buildSystemInstruction(profile, memories)
        val primaryTokens = resolveMaxOutputTokens("Rápido", economicMode = true)
        val primary = createModel(MODEL_FLASH_LITE, ThinkingLevel.MINIMAL, systemInstruction, primaryTokens)
        // Mirror systemInstruction and token budget on fallback so Mina stays in character
        val fallback = createModel(MODEL_HYDROGEN, ThinkingLevel.LOW, systemInstruction, resolveMaxOutputTokens("Rápido", economicMode = false))
        return runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(actionPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString().trim().ifEmpty {
                throw IllegalStateException("Não foi possível gerar uma reação agora.")
            }
        }
    }

    private fun formatPromptWithVisionHint(
        userMessage: String,
        hasImage: Boolean,
        speakerName: String = "Mina"
    ): String {
        val name = when {
            speakerName.equals("manu", ignoreCase = true) -> "Manu"
            speakerName.equals("mina", ignoreCase = true) -> "Mina"
            speakerName.isNotBlank() -> speakerName
            else -> "Mina"
        }
        return if (hasImage && (userMessage.isBlank() || userMessage.contains("acha dessa imagem", ignoreCase = true))) {
            "$userMessage\n\n(Instrução de Visão: Olhe atentamente a imagem enviada, descreva os detalhes que você mais gostou ou reparou, e dê a sua opinião sincera, pessoal, carinhosa ou atrevida como a $name ♡)"
        } else {
            userMessage
        }
    }

    companion object {
        const val MODEL_HYDROGEN = "gemini-4-hydrogen"
        const val MODEL_FLASH_LITE = "gemini-3.5-flash-lite"
        const val MODEL_FLASH_38 = "gemini-3.8-flash"

        fun resolveCloudModelName(selectedModel: String): String = when (selectedModel) {
            "mina-offline-compact" -> MODEL_FLASH_LITE
            MODEL_HYDROGEN, MODEL_FLASH_LITE, MODEL_FLASH_38 -> selectedModel
            else -> MODEL_HYDROGEN
        }

        fun resolveThinkingLevel(
            modelName: String,
            thinkingMode: String,
            economicMode: Boolean
        ): ThinkingLevel {
            val useDeep = thinkingMode == "Profundo" && !economicMode
            return when (modelName) {
                MODEL_FLASH_LITE -> if (useDeep) ThinkingLevel.LOW else ThinkingLevel.MINIMAL
                // gemini-4-hydrogen and gemini-3.8-flash reject ThinkingLevel.MINIMAL with HTTP 400
                else -> if (useDeep) ThinkingLevel.MEDIUM else ThinkingLevel.LOW
            }
        }

        fun resolveMaxOutputTokens(
            thinkingMode: String,
            economicMode: Boolean
        ): Int = when {
            economicMode -> 800
            thinkingMode == "Profundo" -> 3072
            else -> 2048
        }
    }
}
