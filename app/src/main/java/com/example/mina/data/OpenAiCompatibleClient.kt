package com.example.mina.data

import android.graphics.Bitmap
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

class ProviderRequestException(
    val provider: AiProviderType,
    val statusCode: Int? = null,
    val isTransient: Boolean = true,
    override val message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)

object OpenAiCompatibleClient {

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 35_000
    private val jsonParser = Json { ignoreUnknownKeys = true }

    fun normalizeChatCompletionsUrl(rawBaseUrl: String): String {
        val trimmed = rawBaseUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) {
            throw IllegalArgumentException("URL do provedor não configurada.")
        }
        val uri = try {
            URI(trimmed)
        } catch (e: Exception) {
            throw IllegalArgumentException("URL inválida: $trimmed", e)
        }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") {
            throw IllegalArgumentException("Use uma URL iniciando com http:// ou https://")
        }
        return when {
            trimmed.endsWith("/chat/completions") -> trimmed
            trimmed.endsWith("/v1") -> "$trimmed/chat/completions"
            else -> "$trimmed/v1/chat/completions"
        }
    }

    fun isLoopbackOrPrivateHost(rawUrl: String): Boolean {
        val host = try {
            URI(rawUrl.trim()).host?.lowercase().orEmpty()
        } catch (_: Exception) {
            return false
        }
        return host == "localhost" ||
            host == "127.0.0.1" ||
            host == "10.0.2.2" ||
            host.startsWith("10.") ||
            host.startsWith("192.168.") ||
            Regex("^172\\.(1[6-9]|2\\d|3[01])\\.").containsMatchIn(host) ||
            host.endsWith(".local")
    }

    fun isTransientStatusCode(code: Int): Boolean =
        code == 408 || code == 425 || code == 429 || code in 500..599

    fun buildRequestJson(
        modelId: String,
        systemInstruction: String,
        historyMessages: List<ChatMessage>,
        userMessage: String,
        maxTokens: Int,
        imageBase64Jpeg: String? = null,
        additionalImagesBase64Jpeg: List<String> = emptyList()
    ): String {
        val allImages = buildList {
            if (!imageBase64Jpeg.isNullOrBlank()) add(imageBase64Jpeg)
            additionalImagesBase64Jpeg.filterTo(this) { it.isNotBlank() }
        }
        val messages = buildJsonArray {
            if (systemInstruction.isNotBlank()) {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", systemInstruction)
                })
            }
            for (msg in historyMessages.takeLast(14)) {
                add(buildJsonObject {
                    put("role", if (msg.sender == "user") "user" else "assistant")
                    put("content", msg.text)
                })
            }
            if (allImages.isNotEmpty()) {
                add(buildJsonObject {
                    put("role", "user")
                    put("content", buildJsonArray {
                        add(buildJsonObject {
                            put("type", "text")
                            put("text", userMessage)
                        })
                        for (b64 in allImages) {
                            add(buildJsonObject {
                                put("type", "image_url")
                                put("image_url", buildJsonObject {
                                    put("url", "data:image/jpeg;base64,$b64")
                                })
                            })
                        }
                    })
                })
            } else {
                add(buildJsonObject {
                    put("role", "user")
                    put("content", userMessage)
                })
            }
        }

        return buildJsonObject {
            put("model", modelId)
            put("messages", messages)
            put("max_tokens", maxTokens)
            put("temperature", 0.85)
            put("stream", false)
        }.toString()
    }

    fun parseChatCompletionContent(responseBody: String): String {
        val root = jsonParser.parseToJsonElement(responseBody).jsonObject
        val choices = root["choices"]?.jsonArray
            ?: throw IllegalStateException("Resposta sem campo 'choices'.")
        val first = choices.firstOrNull()?.jsonObject
            ?: throw IllegalStateException("Resposta vazia do provedor.")
        val messageObj = first["message"]?.jsonObject
            ?: throw IllegalStateException("Resposta sem mensagem.")
        val contentElement = messageObj["content"]
        return when (contentElement) {
            is JsonPrimitive -> contentElement.contentOrNull.orEmpty().trim()
            is JsonArray -> contentElement.mapNotNull { item ->
                (item as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull
            }.joinToString("").trim()
            else -> ""
        }
    }

    private fun encodeBitmapToBase64(bitmap: Bitmap): String? {
        if (bitmap.isRecycled) return null
        val safeBitmap = ImageStorageHelper.ensureSoftwareArgbBitmap(bitmap)
        val out = ByteArrayOutputStream()
        val ok = safeBitmap.compress(Bitmap.CompressFormat.JPEG, 78, out)
        if (safeBitmap !== bitmap && !safeBitmap.isRecycled) {
            safeBitmap.recycle()
        }
        if (!ok) return null
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    suspend fun generateReply(
        target: AiRouteTarget,
        systemInstruction: String,
        historyMessages: List<ChatMessage>,
        userMessage: String,
        maxTokens: Int,
        attachedImage: Bitmap? = null,
        attachedImages: List<Bitmap> = emptyList()
    ): String = withContext(Dispatchers.IO) {
        val endpoint = try {
            normalizeChatCompletionsUrl(target.baseUrl)
        } catch (e: IllegalArgumentException) {
            throw ProviderRequestException(
                provider = target.provider,
                isTransient = false,
                message = e.message ?: "Endpoint inválido.",
                cause = e
            )
        }

        if (target.provider.requiresApiKey && target.apiKey.isBlank()) {
            throw ProviderRequestException(
                provider = target.provider,
                isTransient = false,
                message = "Chave de API não configurada para ${target.provider.shortName}."
            )
        }

        val allBitmaps = buildList {
            if (attachedImage != null) add(attachedImage)
            addAll(attachedImages)
        }
        val encodedImages = allBitmaps.mapNotNull { encodeBitmapToBase64(it) }
        val payload = buildRequestJson(
            modelId = target.modelId,
            systemInstruction = systemInstruction,
            historyMessages = historyMessages,
            userMessage = userMessage,
            maxTokens = maxTokens,
            imageBase64Jpeg = encodedImages.firstOrNull(),
            additionalImagesBase64Jpeg = if (encodedImages.size > 1) encodedImages.drop(1) else emptyList()
        )

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "application/json")
            if (target.apiKey.isNotBlank()) {
                setRequestProperty("Authorization", "Bearer ${target.apiKey}")
            }
            if (target.provider == AiProviderType.OPENROUTER) {
                setRequestProperty("HTTP-Referer", "https://mina.app")
                setRequestProperty("X-Title", "Mina Companion")
            }
        }

        try {
            conn.outputStream.use { os ->
                os.write(payload.toByteArray(Charsets.UTF_8))
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code !in 200..299) {
                val snippet = body.take(240).ifBlank { conn.responseMessage.orEmpty() }
                throw ProviderRequestException(
                    provider = target.provider,
                    statusCode = code,
                    isTransient = isTransientStatusCode(code),
                    message = "${target.provider.shortName} retornou HTTP $code: $snippet"
                )
            }

            val parsed = try {
                parseChatCompletionContent(body)
            } catch (e: Exception) {
                throw ProviderRequestException(
                    provider = target.provider,
                    statusCode = code,
                    isTransient = true,
                    message = "Resposta inválida de ${target.provider.shortName}.",
                    cause = e
                )
            }

            if (parsed.isBlank()) {
                throw ProviderRequestException(
                    provider = target.provider,
                    statusCode = code,
                    isTransient = true,
                    message = "${target.provider.shortName} retornou uma resposta vazia."
                )
            }
            parsed
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: ProviderRequestException) {
            throw e
        } catch (e: Exception) {
            throw ProviderRequestException(
                provider = target.provider,
                isTransient = true,
                message = "Falha ao conectar em ${target.provider.shortName}: ${e.localizedMessage ?: "erro de rede"}",
                cause = e
            )
        } finally {
            conn.disconnect()
        }
    }
}
