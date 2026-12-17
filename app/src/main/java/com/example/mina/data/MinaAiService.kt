package com.example.mina.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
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

class MinaAiService {

    private fun buildSystemInstruction(
        profile: UserProfile,
        memories: List<MemoryMoment>,
        clonedRepoName: String = "",
        clonedArtifacts: List<ClonedArtifact> = emptyList()
    ): Content {
        val fullInstruction = com.example.mina.data.prompts.MinaPromptModules.buildFullSystemInstruction(
            profile = profile,
            memories = memories,
            clonedRepoName = clonedRepoName,
            clonedArtifacts = clonedArtifacts
        )
        return content { text(fullInstruction) }
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content,
        economicMode: Boolean
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            maxOutputTokens = if (economicMode) 350 else 1024
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemInstruction
    )

    private val fallbackTemplateModel by lazy {
        // Ensures lazy reference check is valid even before custom instructions are built
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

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
        val selectedModelName = if (profile.selectedModel == "mina-offline-compact") {
            "gemini-3.5-flash-lite"
        } else {
            profile.selectedModel
        }
        val primaryLevel = when (selectedModelName) {
            "gemini-3.5-flash-lite" -> ThinkingLevel.MINIMAL
            else -> ThinkingLevel.LOW
        }
        val primary = createModel(selectedModelName, primaryLevel, systemInstruction, profile.economicMode)
        val fallback = if (selectedModelName == "gemini-3.5-flash-lite") {
            primary
        } else {
            createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemInstruction, profile.economicMode)
        }

        val chatHistory = historyMessages.takeLast(14).map { msg ->
            content(role = if (msg.sender == "user") "user" else "model") {
                text(msg.text)
            }
        }

        val promptText = if (attachedImage != null && (userMessage.isBlank() || userMessage.contains("acha dessa imagem", ignoreCase = true))) {
            "$userMessage\n\n(Instrução de Visão: Olhe atentamente a imagem enviada, descreva os detalhes que você mais gostou ou reparou, e dê a sua opinião sincera, pessoal, carinhosa ou atrevida como a Mina ♡)"
        } else {
            userMessage
        }

        val promptContent = content(role = "user") {
            if (attachedImage != null) {
                image(attachedImage)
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

    suspend fun generateQuickReaction(
        actionPrompt: String,
        profile: UserProfile,
        memories: List<MemoryMoment>
    ): String {
        val systemInstruction = buildSystemInstruction(profile, memories)
        val primary = createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemInstruction, economicMode = true)
        return runWithFallback(primary, fallbackTemplateModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(actionPrompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString().trim().ifEmpty {
                throw IllegalStateException("Não foi possível gerar uma reação agora.")
            }
        }
    }
}
