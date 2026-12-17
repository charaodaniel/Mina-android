package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.character.RelationshipState
import com.example.data.database.ChatMessageEntity
import com.example.data.database.MemoryEntity
import com.example.data.database.ModelConfigEntity
import com.example.tools.MinaToolRegistry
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "AiRepository"
private const val PRIMARY_TIMEOUT_MS = 45_000L
private const val FALLBACK_TIMEOUT_MS = 60_000L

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

sealed interface StreamEvent {
    data class Chunk(val accumulatedText: String, val modelLabel: String) : StreamEvent
    data class FailoverTriggered(val fromModel: String, val toModel: String, val reason: String) : StreamEvent
    data class Completed(val fullText: String, val modelLabel: String) : StreamEvent
}

data class ExtractedMemoryItem(
    val category: String,
    val key: String,
    val content: String,
    val pinned: Boolean = false
)

data class ExtractedMemoryBundle(
    val memories: List<ExtractedMemoryItem>,
    val stageId: String? = null,
    val bondDelta: Int = 0,
    val userNickname: String? = null,
    val dynamicSummary: String? = null,
    val milestone: String? = null
)

class AiRepository {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private fun createFirebaseModel(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        systemInstruction: String,
        temperature: Float
    ): GenerativeModel {
        val sysContent: Content? = if (systemInstruction.isNotBlank()) {
            content { text(systemInstruction) }
        } else null

        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                this.temperature = temperature.coerceIn(0f, 1.5f)
                thinkingConfig = thinkingConfig {
                    this.thinkingLevel = thinkingLevel
                }
            },
            systemInstruction = sysContent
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

    fun streamResponse(
        primaryConfig: ModelConfigEntity,
        allEnabledConfigs: List<ModelConfigEntity>,
        failoverEnabled: Boolean,
        prompt: String,
        systemInstruction: String,
        history: List<Pair<String, String>>,
        attachedBitmap: Bitmap? = null
    ): Flow<StreamEvent> = flow {
        val orderedChain = if (failoverEnabled) {
            buildList {
                add(primaryConfig)
                addAll(
                    allEnabledConfigs
                        .filter { it.providerId != primaryConfig.providerId }
                        .sortedBy { it.priority }
                )
            }
        } else {
            listOf(primaryConfig)
        }

        var lastError: Exception? = null

        for ((index, candidate) in orderedChain.withIndex()) {
            currentCoroutineContext().ensureActive()
            val isBackupHop = index > 0

            if (candidate.providerId == "gemini") {
                val requestedModel = candidate.modelName.takeIf {
                    it in listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite", "gemini-3.8-flash", "gemini-4-argon")
                } ?: "gemini-4-hydrogen"

                val primaryThinking = if (requestedModel == "gemini-3.5-flash-lite") {
                    ThinkingLevel.MINIMAL
                } else {
                    ThinkingLevel.LOW
                }

                val primaryModel = createFirebaseModel(
                    modelName = requestedModel,
                    thinkingLevel = primaryThinking,
                    systemInstruction = systemInstruction,
                    temperature = candidate.temperature
                )

                val label = if (isBackupHop) "$requestedModel (Failover)" else requestedModel
                try {
                    val result = streamWithFirebaseModel(
                        model = primaryModel,
                        modelLabel = label,
                        timeoutMs = if (isBackupHop) FALLBACK_TIMEOUT_MS else PRIMARY_TIMEOUT_MS,
                        prompt = prompt,
                        history = history,
                        bitmap = attachedBitmap,
                        onChunk = { acc -> emit(StreamEvent.Chunk(acc, label)) }
                    )
                    emit(StreamEvent.Completed(result.first, result.second))
                    return@flow
                } catch (e: TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                    lastError = e
                    if (!failoverEnabled) throw e
                    val reason = "Timeout após ${if (isBackupHop) FALLBACK_TIMEOUT_MS / 1000 else PRIMARY_TIMEOUT_MS / 1000}s"
                    Log.w(TAG, "$requestedModel timed out", e)
                    if (requestedModel != "gemini-3.5-flash-lite") {
                        emit(StreamEvent.FailoverTriggered(requestedModel, "gemini-3.5-flash-lite", reason))
                        val liteResult = tryFirebaseLiteFallback(
                            temperature = candidate.temperature,
                            systemInstruction = systemInstruction,
                            prompt = prompt,
                            history = history,
                            bitmap = attachedBitmap,
                            onChunk = { acc -> emit(StreamEvent.Chunk(acc, "gemini-3.5-flash-lite (Failover)")) }
                        )
                        if (liteResult != null) {
                            emit(StreamEvent.Completed(liteResult.first, liteResult.second))
                            return@flow
                        }
                    }
                    val nextCandidate = orderedChain.getOrNull(index + 1)
                    if (nextCandidate != null) {
                        val fromName = if (requestedModel != "gemini-3.5-flash-lite") "gemini-3.5-flash-lite" else requestedModel
                        emit(
                            StreamEvent.FailoverTriggered(
                                fromModel = fromName,
                                toModel = "${nextCandidate.providerName} (${nextCandidate.modelName})",
                                reason = reason
                            )
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (!isTransientAiFailure(e)) {
                        throw e
                    }
                    lastError = e
                    if (!failoverEnabled) throw e
                    val reason = e.localizedMessage?.take(80) ?: "Falha transitória"
                    Log.w(TAG, "$requestedModel transient failure", e)
                    if (requestedModel != "gemini-3.5-flash-lite") {
                        emit(StreamEvent.FailoverTriggered(requestedModel, "gemini-3.5-flash-lite", reason))
                        val liteResult = tryFirebaseLiteFallback(
                            temperature = candidate.temperature,
                            systemInstruction = systemInstruction,
                            prompt = prompt,
                            history = history,
                            bitmap = attachedBitmap,
                            onChunk = { acc -> emit(StreamEvent.Chunk(acc, "gemini-3.5-flash-lite (Failover)")) }
                        )
                        if (liteResult != null) {
                            emit(StreamEvent.Completed(liteResult.first, liteResult.second))
                            return@flow
                        }
                    }
                    val nextCandidate = orderedChain.getOrNull(index + 1)
                    if (nextCandidate != null) {
                        val fromName = if (requestedModel != "gemini-3.5-flash-lite") "gemini-3.5-flash-lite" else requestedModel
                        emit(
                            StreamEvent.FailoverTriggered(
                                fromModel = fromName,
                                toModel = "${nextCandidate.providerName} (${nextCandidate.modelName})",
                                reason = reason
                            )
                        )
                    }
                }
                continue
            }

            // Third-party OpenAI-compatible provider (OpenRouter / NVIDIA / Custom)
            if (candidate.apiKey.isBlank()) {
                lastError = IllegalStateException("${candidate.providerName}: API key não configurada.")
                if (!failoverEnabled) throw lastError
                val nextCandidate = orderedChain.getOrNull(index + 1)
                if (nextCandidate != null) {
                    emit(
                        StreamEvent.FailoverTriggered(
                            fromModel = "${candidate.providerName} (${candidate.modelName})",
                            toModel = "${nextCandidate.providerName} (${nextCandidate.modelName})",
                            reason = "API Key ausente"
                        )
                    )
                }
                continue
            }

            if (attachedBitmap != null) {
                lastError = IllegalStateException("${candidate.providerName} não recebeu imagem neste fluxo.")
                if (!failoverEnabled) throw lastError
                val nextCandidate = orderedChain.getOrNull(index + 1)
                if (nextCandidate != null) {
                    emit(
                        StreamEvent.FailoverTriggered(
                            fromModel = "${candidate.providerName} (${candidate.modelName})",
                            toModel = "${nextCandidate.providerName} (${nextCandidate.modelName})",
                            reason = "Rota multimodal direcionada"
                        )
                    )
                }
                continue
            }

            try {
                val url = when (candidate.providerId) {
                    "openrouter" -> "https://openrouter.ai/api/v1/chat/completions"
                    "nvidia" -> "https://integrate.api.nvidia.com/v1/chat/completions"
                    else -> candidate.baseUrl.ifBlank { "https://api.openai.com/v1/chat/completions" }
                }
                val reply = callOpenAICompatibleRest(
                    url = url,
                    apiKey = candidate.apiKey,
                    model = candidate.modelName,
                    prompt = prompt,
                    systemInstruction = systemInstruction,
                    history = history,
                    temperature = candidate.temperature
                )
                val label = if (isBackupHop) "${candidate.modelName} (Failover)" else candidate.modelName
                emit(StreamEvent.Completed(reply, label))
                return@flow
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Provider ${candidate.providerName} failed", e)
                lastError = e
                if (!failoverEnabled) throw e
                val nextCandidate = orderedChain.getOrNull(index + 1)
                if (nextCandidate != null) {
                    emit(
                        StreamEvent.FailoverTriggered(
                            fromModel = "${candidate.providerName} (${candidate.modelName})",
                            toModel = "${nextCandidate.providerName} (${nextCandidate.modelName})",
                            reason = e.localizedMessage?.take(80) ?: "Erro de API"
                        )
                    )
                }
            }
        }

        throw lastError ?: IllegalStateException("Nenhum provedor da cadeia de failover respondeu.")
    }.flowOn(Dispatchers.IO)

    private suspend fun tryFirebaseLiteFallback(
        temperature: Float,
        systemInstruction: String,
        prompt: String,
        history: List<Pair<String, String>>,
        bitmap: Bitmap?,
        onChunk: suspend (String) -> Unit
    ): Pair<String, String>? {
        return try {
            val fallbackModel = createFirebaseModel(
                modelName = "gemini-3.5-flash-lite",
                thinkingLevel = ThinkingLevel.MINIMAL,
                systemInstruction = systemInstruction,
                temperature = temperature
            )
            streamWithFirebaseModel(
                model = fallbackModel,
                modelLabel = "gemini-3.5-flash-lite (Failover)",
                timeoutMs = FALLBACK_TIMEOUT_MS,
                prompt = prompt,
                history = history,
                bitmap = bitmap,
                onChunk = onChunk
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "gemini-3.5-flash-lite fallback failed", e)
            null
        }
    }

    private suspend fun streamWithFirebaseModel(
        model: GenerativeModel,
        modelLabel: String,
        timeoutMs: Long,
        prompt: String,
        history: List<Pair<String, String>>,
        bitmap: Bitmap?,
        onChunk: suspend (String) -> Unit
    ): Pair<String, String> = withTimeout(timeoutMs) {
        val accumulated = StringBuilder()
        if (bitmap != null) {
            val multiPrompt = content("user") {
                image(bitmap)
                text(prompt)
            }
            model.generateContentStream(multiPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
        } else {
            val mappedHistory = history.map { (role, text) ->
                content(if (role == "mina") "model" else "user") { text(text) }
            }
            val chat = model.startChat(history = mappedHistory)
            chat.sendMessageStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
        }
        val finalResult = accumulated.toString()
        if (finalResult.isBlank()) {
            throw IllegalStateException("O modelo retornou uma resposta vazia.")
        }
        finalResult to modelLabel
    }

    suspend fun testConnection(config: ModelConfigEntity): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (config.providerId == "gemini") {
                val model = createFirebaseModel(
                    modelName = "gemini-3.5-flash-lite",
                    thinkingLevel = ThinkingLevel.MINIMAL,
                    systemInstruction = "Responda apenas: OK",
                    temperature = 0.2f
                )
                val response = withTimeout(20_000L) {
                    model.generateContent("Ping")
                }
                val txt = response.text?.trim().orEmpty()
                if (txt.isNotBlank()) {
                    Result.success("Firebase AI Logic conectado (${config.modelName}): \"$txt\"")
                } else {
                    Result.failure(Exception("Resposta vazia do Firebase AI Logic."))
                }
            } else {
                if (config.apiKey.isBlank()) {
                    return@withContext Result.failure(Exception("Insira uma API Key para ${config.providerName} antes de testar."))
                }
                val url = when (config.providerId) {
                    "openrouter" -> "https://openrouter.ai/api/v1/chat/completions"
                    "nvidia" -> "https://integrate.api.nvidia.com/v1/chat/completions"
                    else -> config.baseUrl.ifBlank { "https://api.openai.com/v1/chat/completions" }
                }
                val reply = callOpenAICompatibleRest(
                    url = url,
                    apiKey = config.apiKey,
                    model = config.modelName,
                    prompt = "Responda apenas: OK",
                    systemInstruction = "",
                    history = emptyList(),
                    temperature = 0.2f
                )
                Result.success("${config.providerName} conectado: \"$reply\"")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Connection test failed for ${config.providerId}", e)
            Result.failure(e)
        }
    }

    private fun callOpenAICompatibleRest(
        url: String,
        apiKey: String,
        model: String,
        prompt: String,
        systemInstruction: String,
        history: List<Pair<String, String>>,
        temperature: Float
    ): String {
        val messagesArray = JSONArray()
        if (systemInstruction.isNotBlank()) {
            messagesArray.put(JSONObject().apply {
                put("role", "system")
                put("content", systemInstruction)
            })
        }
        for ((role, text) in history) {
            messagesArray.put(JSONObject().apply {
                put("role", if (role == "mina") "assistant" else "user")
                put("content", text)
            })
        }
        messagesArray.put(JSONObject().apply {
            put("role", "user")
            put("content", prompt)
        })

        val jsonBody = JSONObject().apply {
            put("model", model)
            put("messages", messagesArray)
            put("temperature", temperature.toDouble())
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyString = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}: ${response.message} ${bodyString.take(140)}")
            }
            val json = JSONObject(bodyString)
            val choices = json.optJSONArray("choices")
            if (choices != null && choices.length() > 0) {
                val content = choices.getJSONObject(0)
                    .optJSONObject("message")
                    ?.optString("content")
                if (!content.isNullOrBlank()) {
                    return content
                }
            }
            throw IllegalStateException("Resposta sem choices válidos da API.")
        }
    }

    suspend fun extractMemoriesFromConversation(
        recentMessages: List<ChatMessageEntity>,
        existingMemories: List<MemoryEntity>,
        currentRelationship: RelationshipState,
        enabledConfigs: List<ModelConfigEntity>
    ): Result<ExtractedMemoryBundle> = withContext(Dispatchers.IO) {
        if (recentMessages.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Nenhuma conversa recente para analisar."))
        }

        val transcript = recentMessages.takeLast(20).joinToString("\n") { msg ->
            val speaker = if (msg.role == "user") "Usuário" else "Mina"
            "$speaker: ${msg.content}"
        }
        val existingKeys = existingMemories.take(25).joinToString(", ") { "${it.memoryKey}=${it.content}" }

        val extractionPrompt = """
            Analise o diálogo abaixo entre o Usuário e Mina e extraia APENAS fatos reais, preferências do usuário e sinais do status de relacionamento aprendidos na conversa.
            Não invente informações que não estejam explícitas ou claramente implícitas no diálogo.

            Estado atual do relacionamento:
            - Estágio: ${currentRelationship.stage.id} (${currentRelationship.bondScore}/100)
            - Apelido atual: ${currentRelationship.userNickname.ifBlank { "não definido" }}
            - Dinâmica: ${currentRelationship.currentDynamic}

            Memórias já salvas (evite duplicar exatamente o mesmo conteúdo):
            $existingKeys

            Diálogo recente:
            $transcript

            Retorne SOMENTE um JSON válido no formato exato (sem markdown):
            {
              "memories": [
                {"category": "Fato|Preferência|Relacionamento|Projeto", "key": "Título Curto", "content": "Descrição clara em português", "pinned": false}
              ],
              "relationship": {
                "stage": "conhecendo|amizade|cumplicidade|conexao_especial",
                "bond_delta": 2,
                "user_nickname": "",
                "dynamic": "resumo curto atualizado se houve evolução, ou vazio",
                "milestone": "marco recente da conversa se houver, ou vazio"
              }
            }
        """.trimIndent()

        try {
            val rawJsonText = try {
                val model = createFirebaseModel(
                    modelName = "gemini-3.5-flash-lite",
                    thinkingLevel = ThinkingLevel.MINIMAL,
                    systemInstruction = "Você é o módulo de consolidação de memória de longo prazo da Mina. Responda estritamente com JSON válido.",
                    temperature = 0.2f
                )
                withTimeout(25_000L) {
                    model.generateContent(extractionPrompt).text.orEmpty()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (primaryErr: Exception) {
                val backup = enabledConfigs
                    .filter { it.providerId != "gemini" && it.apiKey.isNotBlank() }
                    .minByOrNull { it.priority } ?: throw primaryErr
                val url = when (backup.providerId) {
                    "openrouter" -> "https://openrouter.ai/api/v1/chat/completions"
                    "nvidia" -> "https://integrate.api.nvidia.com/v1/chat/completions"
                    else -> backup.baseUrl.ifBlank { "https://api.openai.com/v1/chat/completions" }
                }
                callOpenAICompatibleRest(
                    url = url,
                    apiKey = backup.apiKey,
                    model = backup.modelName,
                    prompt = extractionPrompt,
                    systemInstruction = "Você é o módulo de consolidação de memória de longo prazo da Mina. Responda estritamente com JSON válido.",
                    history = emptyList(),
                    temperature = 0.2f
                )
            }

            val cleanedJson = rawJsonText
                .replace(Regex("```json\\s*", RegexOption.IGNORE_CASE), "")
                .replace("```", "")
                .trim()
            val startIdx = cleanedJson.indexOf('{')
            val endIdx = cleanedJson.lastIndexOf('}')
            if (startIdx == -1 || endIdx <= startIdx) {
                return@withContext Result.failure(IllegalStateException("Não foi possível interpretar a resposta de memória."))
            }

            val obj = JSONObject(cleanedJson.substring(startIdx, endIdx + 1))
            val arr = obj.optJSONArray("memories") ?: JSONArray()
            val items = mutableListOf<ExtractedMemoryItem>()
            for (i in 0 until arr.length()) {
                val itemObj = arr.optJSONObject(i) ?: continue
                val key = itemObj.optString("key").trim()
                val content = itemObj.optString("content").trim()
                if (key.isNotBlank() && content.isNotBlank()) {
                    items.add(
                        ExtractedMemoryItem(
                            category = MinaToolRegistry.normalizeMemoryCategory(itemObj.optString("category")),
                            key = key,
                            content = content,
                            pinned = itemObj.optBoolean("pinned", false)
                        )
                    )
                }
            }

            val relObj = obj.optJSONObject("relationship")
            val bundle = ExtractedMemoryBundle(
                memories = items,
                stageId = relObj?.optString("stage")?.takeIf { it.isNotBlank() },
                bondDelta = (relObj?.optInt("bond_delta", 0) ?: 0).coerceIn(-10, 15),
                userNickname = relObj?.optString("user_nickname")?.takeIf { it.isNotBlank() },
                dynamicSummary = relObj?.optString("dynamic")?.takeIf { it.isNotBlank() },
                milestone = relObj?.optString("milestone")?.takeIf { it.isNotBlank() }
            )
            Result.success(bundle)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Memory extraction failed", e)
            Result.failure(e)
        }
    }
}
