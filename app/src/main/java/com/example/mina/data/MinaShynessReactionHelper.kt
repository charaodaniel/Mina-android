package com.example.mina.data

import java.util.Locale

data class ShyReaction(
    val isShy: Boolean,
    val blushIntensity: Float, // 0f = normal, 0.55f = leve, 0.9f = forte
    val badgeLabel: String,
    val message: String,
    val suggestedExpression: String
)

/**
 * Computes tasteful, cute anime-style shyness/blush reactions when the user picks
 * lighter, beach, loungewear, or user-tagged "Leve" / "Ousada" outfit models.
 */
object MinaShynessReactionHelper {
    val styleLevels: List<String> = listOf("Comportada", "Leve", "Ousada")
    val customOccasions: List<String> = listOf("Dia a Dia", "Trabalho", "Noite", "Dormir", "Praia")

    private val strongKeywords = listOf(
        "biquini", "biquíni", "bikini", "maio", "maiô", "banho", "lingerie",
        "intima", "íntima", "decote", "cropped curto", "ousada", "sexy", "minissaia", "mini saia"
    )

    private val lightKeywords = listOf(
        "praia", "verao", "verão", "pijama", "short", "shorts", "regata", "top",
        "curta", "curto", "leve", "piscina", "sol", "camisola", "treino", "academia"
    )

    fun inferStyleLevel(outfitName: String, description: String = "", occasion: String = ""): String {
        val haystack = MinaManualKnowledge.normalize("$outfitName $description $occasion")
        if (strongKeywords.any { haystack.contains(MinaManualKnowledge.normalize(it)) }) {
            return "Ousada"
        }
        if (lightKeywords.any { haystack.contains(MinaManualKnowledge.normalize(it)) }) {
            return "Leve"
        }
        return "Comportada"
    }

    fun evaluateReaction(
        outfitName: String,
        styleLevel: String,
        description: String = "",
        occasion: String = "",
        isScenario: Boolean = false
    ): ShyReaction {
        if (isScenario) {
            return ShyReaction(
                isShy = false,
                blushIntensity = 0f,
                badgeLabel = "",
                message = "Amei o cenário novo \"$outfitName\"! Ficou lindo para combinarmos nossos momentos ♡",
                suggestedExpression = "Sorriso"
            )
        }

        val resolvedLevel = when (styleLevel) {
            "Ousada" -> "Ousada"
            "Leve" -> "Leve"
            else -> inferStyleLevel(outfitName, description, occasion)
        }

        return when (resolvedLevel) {
            "Ousada" -> ShyReaction(
                isShy = true,
                blushIntensity = 0.9f,
                badgeLabel = "😳 Com vergonha",
                message = "E-ei...! Essa roupa ($outfitName) mostra um pouquinho demais, não acha...? 😳 Não fica olhando tanto assim que eu fico toda vermelha!",
                suggestedExpression = "Envergonhada"
            )
            "Leve" -> ShyReaction(
                isShy = true,
                blushIntensity = 0.55f,
                badgeLabel = "🥰 Um pouco tímida",
                message = "Ahn... você me colocou \"$outfitName\"? É bem leve e fresquinha... estou ficando um pouquinho sem graça ♡ 😳",
                suggestedExpression = "Envergonhada"
            )
            else -> ShyReaction(
                isShy = false,
                blushIntensity = 0f,
                badgeLabel = "",
                message = "Fiquei linda com \"$outfitName\"! Gostou do visual? ✨♡",
                suggestedExpression = "Sorriso"
            )
        }
    }

    fun normalizeStyleLabel(raw: String): String =
        styleLevels.firstOrNull { it.equals(raw.trim(), ignoreCase = true) } ?: "Comportada"

    fun promptHintForOutfit(
        outfitName: String,
        styleLevel: String,
        expression: String,
        scenarioName: String?
    ): String {
        val lowerExpr = expression.lowercase(Locale("pt", "BR"))
        val shy = styleLevel == "Ousada" || styleLevel == "Leve" || lowerExpr == "envergonhada"
        val scenarioLine = if (!scenarioName.isNullOrBlank()) {
            "\n- Cenário de fundo personalizado: \"$scenarioName\""
        } else {
            ""
        }
        val reactionLine = when {
            styleLevel == "Ousada" ->
                "\n- Reação emocional ativa: você está MUITO envergonhada e corada por estar usando um visual mais leve/ousado (\"$outfitName\"). Reaja de forma doce, fofa e tímida (tipo anime, gaguejando de leve às vezes, desviando o olhar com carinho) — sempre mantendo o tom respeitoso e fofo."
            styleLevel == "Leve" || lowerExpr == "envergonhada" ->
                "\n- Reação emocional ativa: você está levemente tímida e corada com esse visual (\"$outfitName\"), soltando comentários fofos e um pouco envergonhados de vez em quando."
            else -> ""
        }
        return scenarioLine + reactionLine
    }
}
