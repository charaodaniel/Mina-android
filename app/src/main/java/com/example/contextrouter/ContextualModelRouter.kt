package com.example.contextrouter

import com.example.data.database.ModelConfigEntity

enum class ConversationContext(val label: String, val description: String) {
    CASUAL("Conversa Cotidiana", "Diálogo natural e personalidade da Mina"),
    ENGINEERING("Studio & Programação", "Ajuste de esqueleto, JSON e ferramentas"),
    MULTIMODAL("Consciência Visual", "Análise de imagem, pose e aparência"),
    CREATIVE("Criativo & Expressivo", "Narrativa, cenários e roleplay seguro")
}

data class RoutingDecision(
    val context: ConversationContext,
    val selectedProvider: ModelConfigEntity,
    val reason: String
)

object ContextualModelRouter {
    fun detectContext(prompt: String, hasImage: Boolean): ConversationContext {
        if (hasImage) return ConversationContext.MULTIMODAL
        val lower = prompt.lowercase()
        return when {
            listOf("osso", "bone", "pivô", "pivot", "esqueleto", "skeleton", "json", "código", "code", "bug", "rig", "animação").any { it in lower } ->
                ConversationContext.ENGINEERING
            listOf("história", "roleplay", "sonho", "noite", "fantasia", "criar cena", "escreve").any { it in lower } ->
                ConversationContext.CREATIVE
            else -> ConversationContext.CASUAL
        }
    }

    fun route(
        prompt: String,
        hasImage: Boolean,
        autoRoutingEnabled: Boolean,
        manualProviderId: String,
        configs: List<ModelConfigEntity>
    ): RoutingDecision {
        val context = detectContext(prompt, hasImage)
        val enabled = configs.filter { it.isEnabled }
        val fallbackGemini = configs.find { it.providerId == "gemini" } ?: ModelConfigEntity(
            providerId = "gemini",
            providerName = "Firebase AI (Gemini)",
            modelName = "gemini-4-hydrogen",
            apiKey = "",
            isEnabled = true,
            isDefault = true
        )

        if (!autoRoutingEnabled) {
            val chosen = configs.find { it.providerId == manualProviderId } ?: fallbackGemini
            return RoutingDecision(context, chosen, "Seleção manual: ${chosen.providerName}")
        }

        if (hasImage) {
            // Visual consciousness routes to Gemini multimodal (Firebase AI)
            return RoutingDecision(context, fallbackGemini, "Roteamento automático multimodal -> ${fallbackGemini.providerName}")
        }

        val chosen = when (context) {
            ConversationContext.ENGINEERING -> {
                enabled.find { it.providerId == "nvidia" && it.apiKey.isNotBlank() }
                    ?: enabled.find { it.providerId == "openrouter" && it.apiKey.isNotBlank() }
                    ?: fallbackGemini
            }
            ConversationContext.CREATIVE -> {
                enabled.find { it.providerId == "openrouter" && it.apiKey.isNotBlank() }
                    ?: fallbackGemini
            }
            else -> {
                enabled.find { it.isDefault } ?: fallbackGemini
            }
        }

        return RoutingDecision(
            context = context,
            selectedProvider = chosen,
            reason = "Auto (${context.label}) -> ${chosen.providerName}"
        )
    }
}
