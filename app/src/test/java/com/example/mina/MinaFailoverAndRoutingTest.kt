package com.example.mina

import com.example.mina.data.AiProviderRouting
import com.example.mina.data.AiProviderType
import com.example.mina.data.ChatMessage
import com.example.mina.data.MinaAiService
import com.example.mina.data.MinaScreenKey
import com.example.mina.data.MultiProviderSettings
import com.example.mina.data.OpenAiCompatibleClient
import com.example.mina.data.ProviderEndpointConfig
import com.example.mina.data.ScreenModelAssignment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MinaFailoverAndRoutingTest {

    @Test
    fun buildCandidateChain_respectsFailoverOrderAndSkipsUnusableProviders() {
        val settings = MultiProviderSettings(
            failoverEnabled = true,
            failoverOrder = listOf(
                AiProviderType.OLLAMA,
                AiProviderType.OPENROUTER,
                AiProviderType.GOOGLE_FIREBASE,
                AiProviderType.FREELLMAPI,
                AiProviderType.OFFLINE
            ),
            providerConfigs = listOf(
                ProviderEndpointConfig(AiProviderType.GOOGLE_FIREBASE, enabled = true, defaultModel = MinaAiService.MODEL_HYDROGEN),
                // Missing API key -> unusable
                ProviderEndpointConfig(AiProviderType.OPENROUTER, enabled = true, baseUrl = "https://openrouter.ai/api/v1", defaultModel = "openrouter/auto", apiKey = ""),
                // Enabled local Ollama -> usable
                ProviderEndpointConfig(AiProviderType.OLLAMA, enabled = true, baseUrl = "http://192.168.1.5:11434/v1", defaultModel = "llama3.2"),
                // Enabled FreeLLMAPI with key -> usable
                ProviderEndpointConfig(AiProviderType.FREELLMAPI, enabled = true, baseUrl = "https://api.freellmapi.com/v1", defaultModel = "gpt-4o-mini", apiKey = "sk-test"),
                ProviderEndpointConfig(AiProviderType.OFFLINE, enabled = true, defaultModel = "mina-offline-compact")
            )
        )

        val chain = AiProviderRouting.buildCandidateChain(
            screenKey = MinaScreenKey.CHAT,
            defaultProfileModel = MinaAiService.MODEL_HYDROGEN,
            settings = settings,
            includeOfflineInChain = false
        )

        // Primary defaults to Google (enabled), then usable failover providers in order (Ollama, FreeLLMAPI); OpenRouter skipped for missing key
        assertEquals(
            listOf(AiProviderType.GOOGLE_FIREBASE, AiProviderType.OLLAMA, AiProviderType.FREELLMAPI),
            chain.map { it.provider }
        )
    }

    @Test
    fun buildCandidateChain_honorsPerScreenAssignmentAndFailoverDisabled() {
        val settings = MultiProviderSettings(
            failoverEnabled = false,
            providerConfigs = listOf(
                ProviderEndpointConfig(AiProviderType.GOOGLE_FIREBASE, enabled = true, defaultModel = MinaAiService.MODEL_HYDROGEN),
                ProviderEndpointConfig(AiProviderType.OPENROUTER, enabled = true, baseUrl = "https://openrouter.ai/api/v1", defaultModel = "openrouter/auto", apiKey = "sk-or-123"),
                ProviderEndpointConfig(AiProviderType.OLLAMA, enabled = true, baseUrl = "http://10.0.2.2:11434/v1", defaultModel = "qwen2.5:3b"),
                ProviderEndpointConfig(AiProviderType.FREELLMAPI, enabled = false),
                ProviderEndpointConfig(AiProviderType.OFFLINE, enabled = true, defaultModel = "mina-offline-compact")
            ),
            screenAssignments = mapOf(
                MinaScreenKey.SCREEN_VISION to ScreenModelAssignment(
                    provider = AiProviderType.OPENROUTER,
                    modelId = "google/gemini-2.5-flash"
                ),
                MinaScreenKey.HOME to ScreenModelAssignment(
                    provider = AiProviderType.OLLAMA,
                    modelId = "gemma3:4b"
                )
            )
        )

        val visionChain = AiProviderRouting.buildCandidateChain(
            screenKey = MinaScreenKey.SCREEN_VISION,
            defaultProfileModel = MinaAiService.MODEL_HYDROGEN,
            settings = settings
        )
        assertEquals(1, visionChain.size)
        assertEquals(AiProviderType.OPENROUTER, visionChain.first().provider)
        assertEquals("google/gemini-2.5-flash", visionChain.first().modelId)

        val homeChain = AiProviderRouting.buildCandidateChain(
            screenKey = MinaScreenKey.HOME,
            defaultProfileModel = MinaAiService.MODEL_HYDROGEN,
            settings = settings
        )
        assertEquals(1, homeChain.size)
        assertEquals(AiProviderType.OLLAMA, homeChain.first().provider)
        assertEquals("gemma3:4b", homeChain.first().modelId)
    }

    @Test
    fun normalizeChatCompletionsUrl_handlesOllamaOpenRouterAndFreeLlmApi() {
        assertEquals(
            "http://10.0.2.2:11434/v1/chat/completions",
            OpenAiCompatibleClient.normalizeChatCompletionsUrl("http://10.0.2.2:11434")
        )
        assertEquals(
            "https://openrouter.ai/api/v1/chat/completions",
            OpenAiCompatibleClient.normalizeChatCompletionsUrl("https://openrouter.ai/api/v1/")
        )
        assertEquals(
            "https://api.freellmapi.com/v1/chat/completions",
            OpenAiCompatibleClient.normalizeChatCompletionsUrl("https://api.freellmapi.com/v1/chat/completions")
        )
    }

    @Test
    fun isLoopbackOrPrivateHost_detectsLocalAddresses() {
        assertTrue(OpenAiCompatibleClient.isLoopbackOrPrivateHost("http://10.0.2.2:11434/v1"))
        assertTrue(OpenAiCompatibleClient.isLoopbackOrPrivateHost("http://192.168.0.42:11434/v1"))
        assertTrue(OpenAiCompatibleClient.isLoopbackOrPrivateHost("http://localhost:11434"))
        assertFalse(OpenAiCompatibleClient.isLoopbackOrPrivateHost("https://openrouter.ai/api/v1"))
    }

    @Test
    fun buildRequestJsonAndParseResponse_workWithTextAndVision() {
        val requestJson = OpenAiCompatibleClient.buildRequestJson(
            modelId = "google/gemini-2.5-flash",
            systemInstruction = "Você é a Mina.",
            historyMessages = listOf(ChatMessage(id = "1", sender = "user", text = "Oi", timeLabel = "10:00")),
            userMessage = "O que vê na tela?",
            maxTokens = 512,
            imageBase64Jpeg = "QUJD"
        )
        assertTrue(requestJson.contains("\"model\":\"google/gemini-2.5-flash\""))
        assertTrue(requestJson.contains("data:image/jpeg;base64,QUJD"))

        val stringResponse = """
            {"choices":[{"message":{"content":"Que wallpaper lindo, amor! ♡"}}]}
        """.trimIndent()
        assertEquals(
            "Que wallpaper lindo, amor! ♡",
            OpenAiCompatibleClient.parseChatCompletionContent(stringResponse)
        )

        val arrayResponse = """
            {"choices":[{"message":{"content":[{"type":"text","text":"Adorei "},{"type":"text","text":"esse visual!"}]}}]}
        """.trimIndent()
        assertEquals(
            "Adorei esse visual!",
            OpenAiCompatibleClient.parseChatCompletionContent(arrayResponse)
        )
    }
}
