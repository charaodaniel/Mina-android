package com.example.mina.data

import java.util.Locale

data class ExtractedMemoryFact(
    val title: String,
    val iconType: String
)

/**
 * Lightweight, zero-latency on-device extractor that detects durable personal facts
 * shared by the user in Portuguese chat messages and saves them into Memories.
 */
object MinaMemoryExtractor {

    private data class FactRule(
        val regex: Regex,
        val iconType: String,
        val formatter: (String) -> String
    )

    private val factRules: List<FactRule> = listOf(
        FactRule(
            regex = Regex("\\bmeu nome (?:é|e)\\s+([\\p{L}][\\p{L}\\s'-]{1,30})", RegexOption.IGNORE_CASE),
            iconType = "heart",
            formatter = { "Seu nome é ${cleanClause(it)}" }
        ),
        FactRule(
            regex = Regex("\\bme chamo\\s+([\\p{L}][\\p{L}\\s'-]{1,30})", RegexOption.IGNORE_CASE),
            iconType = "heart",
            formatter = { "Seu nome é ${cleanClause(it)}" }
        ),
        FactRule(
            regex = Regex("\\bmeu aniversário (?:é|e)\\s+(?:em|dia|no dia)?\\s*([\\d\\p{L}\\s/]{3,28})", RegexOption.IGNORE_CASE),
            iconType = "star",
            formatter = { "Aniversário: ${cleanClause(it)}" }
        ),
        FactRule(
            regex = Regex("\\b(?:moro|vivo)\\s+(?:em|na|no)\\s+([\\p{L}][\\p{L}\\s'-]{2,35})", RegexOption.IGNORE_CASE),
            iconType = "star",
            formatter = { "Mora em ${cleanClause(it)}" }
        ),
        FactRule(
            regex = Regex("\\btrabalho\\s+(?:como|com|na|no)\\s+([^.,!?;\\n]{3,45})", RegexOption.IGNORE_CASE),
            iconType = "sparkle",
            formatter = { "Trabalho: ${cleanClause(it)}" }
        ),
        FactRule(
            regex = Regex("\\bestou estudando\\s+([^.,!?;\\n]{3,45})", RegexOption.IGNORE_CASE),
            iconType = "sparkle",
            formatter = { "Estudando ${cleanClause(it)}" }
        ),
        FactRule(
            regex = Regex("\\b(?:eu amo|amo muito|eu adoro|adoro muito)\\s+([^.,!?;\\n]{3,45})", RegexOption.IGNORE_CASE),
            iconType = "heart",
            formatter = { "Ama ${cleanClause(it)}" }
        ),
        FactRule(
            regex = Regex("\\b(?:eu gosto de|gosto muito de)\\s+([^.,!?;\\n]{3,45})", RegexOption.IGNORE_CASE),
            iconType = "heart",
            formatter = { "Gosta de ${cleanClause(it)}" }
        )
    )

    private val favoriteRegex = Regex(
        "\\b(?:meu|minha)\\s+(jogo|filme|anime|livro|série|serie|música|musica|comida|bebida|cor)\\s+favorit[oa]\\s+(?:é|e)\\s+([^.,!?;\\n]{2,45})",
        RegexOption.IGNORE_CASE
    )
    private val petRegex = Regex(
        "\\btenho um(?:a)?\\s+(cachorr[oa]|gat[oa]|pet|calopsita|coelh[oa])\\s+(?:chamad[oa]|que se chama)\\s+([\\p{L}][\\p{L}\\s'-]{1,25})",
        RegexOption.IGNORE_CASE
    )

    private val clauseBreakRegex = Regex(
        "\\s+(?:e|mas|porém|porem|porque|pq|onde|então|entao|também|tambem|tbm|agora|hj|hoje)\\s+.*$",
        RegexOption.IGNORE_CASE
    )
    private val trailingFillerRegex = Regex(
        "\\s+(?:demais|muito|tanto|bastante|mesmo|aqui|sempre)$",
        RegexOption.IGNORE_CASE
    )
    private val ignoredPrefixes = listOf(
        "você", "vc", "voce", "te ", "falar com você", "conversar com você", "ficar aqui"
    )
    private val ignoredSnippets = setOf(
        "você", "vc", "voce", "isso", "aquilo", "tudo", "nada", "falar com você", "conversar com você",
        "te ver", "sua voz", "ficar aqui", "assim", "muito", "demais", "tanto"
    )

    fun extractNewFacts(
        userMessage: String,
        existingMemories: List<MemoryMoment>,
        maxFactsPerMessage: Int = 2
    ): List<ExtractedMemoryFact> {
        val text = userMessage.trim()
        if (text.length < 8 || text.startsWith("📎")) return emptyList()

        val existingNormalized = existingMemories.map { normalize(it.title) }.toSet()
        val found = mutableListOf<ExtractedMemoryFact>()
        val seenInMessage = mutableSetOf<String>()

        fun addIfUnique(rawTitle: String, iconType: String) {
            if (found.size >= maxFactsPerMessage) return
            val cleaned = rawTitle.trim().replace(Regex("\\s+"), " ").take(110)
            val norm = normalize(cleaned)
            if (cleaned.length < 6) return
            if (norm in seenInMessage) return
            if (existingNormalized.any { it == norm || (it.length > 8 && (it.contains(norm) || norm.contains(it))) }) return
            seenInMessage.add(norm)
            found.add(ExtractedMemoryFact(title = cleaned, iconType = iconType))
        }

        favoriteRegex.find(text)?.let { match ->
            val category = match.groupValues[1].replaceFirstChar { it.titlecase(Locale("pt", "BR")) }
            val value = cleanClause(match.groupValues[2])
            if (!isIgnored(value)) {
                val adj = if (category.lowercase(Locale("pt", "BR")) in setOf("série", "serie", "música", "musica", "comida", "bebida", "cor")) "favorita" else "favorito"
                addIfUnique("$category $adj: $value", "star")
            }
        }

        petRegex.find(text)?.let { match ->
            val species = match.groupValues[1].lowercase(Locale("pt", "BR"))
            val petName = cleanClause(match.groupValues[2])
            if (!isIgnored(petName)) {
                addIfUnique("Tem $species chamado(a) $petName", "heart")
            }
        }

        for (rule in factRules) {
            if (found.size >= maxFactsPerMessage) break
            val match = rule.regex.find(text) ?: continue
            val captured = cleanClause(match.groupValues.getOrNull(1).orEmpty())
            if (captured.length < 2 || isIgnored(captured)) continue
            addIfUnique(rule.formatter(captured), rule.iconType)
        }

        return found
    }

    private fun cleanClause(raw: String): String {
        val trimmed = raw.trim().trimEnd('.', '!', ',', '?', ';', ':')
        val withoutFollowingClause = trimmed.replace(clauseBreakRegex, "")
        return withoutFollowingClause.replace(trailingFillerRegex, "").trim()
    }

    private fun isIgnored(value: String): Boolean {
        val lower = normalize(value)
        if (lower.length < 2 || lower in ignoredSnippets) return true
        return ignoredPrefixes.any { prefix -> lower == prefix.trim() || lower.startsWith("$prefix ") }
    }

    private fun normalize(value: String): String =
        value.lowercase(Locale("pt", "BR"))
            .replace(Regex("[.,!?;:♡♥✨]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
}
