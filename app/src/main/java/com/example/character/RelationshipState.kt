package com.example.character

import org.json.JSONObject

enum class RelationshipStage(
    val id: String,
    val labelPt: String,
    val descriptionPt: String,
    val minScore: Int
) {
    CONHECENDO(
        id = "conhecendo",
        labelPt = "Conhecendo",
        descriptionPt = "Descobrindo gostos, rotinas e histórias pela primeira vez.",
        minScore = 0
    ),
    AMIZADE(
        id = "amizade",
        labelPt = "Amizade",
        descriptionPt = "Conversas leves, carinho e confiança crescendo a cada papo.",
        minScore = 25
    ),
    CUMPLICIDADE(
        id = "cumplicidade",
        labelPt = "Cumplicidade",
        descriptionPt = "Sintonia forte, memórias compartilhadas e apoio no dia a dia.",
        minScore = 55
    ),
    CONEXAO_ESPECIAL(
        id = "conexao_especial",
        labelPt = "Conexão Especial",
        descriptionPt = "Vínculo profundo, afeto constante e parceria única.",
        minScore = 80
    );

    companion object {
        fun fromId(id: String): RelationshipStage =
            entries.find {
                it.id.equals(id, ignoreCase = true) ||
                    it.labelPt.equals(id, ignoreCase = true)
            } ?: AMIZADE

        fun suggestedForScore(score: Int): RelationshipStage =
            entries.lastOrNull { score >= it.minScore } ?: CONHECENDO
    }
}

data class RelationshipState(
    val stage: RelationshipStage = RelationshipStage.AMIZADE,
    val bondScore: Int = 35,
    val userNickname: String = "",
    val currentDynamic: String = "Parceria curiosa, gentil e acolhedora nas conversas diárias.",
    val lastMilestone: String = "Primeiro contato no ambiente Sakura Night.",
    val learnedFactsCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toJsonString(): String = JSONObject().apply {
        put("stage", stage.id)
        put("bondScore", bondScore.coerceIn(0, 100))
        put("userNickname", userNickname)
        put("currentDynamic", currentDynamic)
        put("lastMilestone", lastMilestone)
        put("learnedFactsCount", learnedFactsCount)
        put("updatedAt", updatedAt)
    }.toString()

    companion object {
        fun fromJsonString(jsonStr: String): RelationshipState {
            val obj = JSONObject(jsonStr)
            val score = obj.optInt("bondScore", 35).coerceIn(0, 100)
            return RelationshipState(
                stage = RelationshipStage.fromId(obj.optString("stage", "amizade")),
                bondScore = score,
                userNickname = obj.optString("userNickname", ""),
                currentDynamic = obj.optString(
                    "currentDynamic",
                    "Parceria curiosa, gentil e acolhedora nas conversas diárias."
                ),
                lastMilestone = obj.optString(
                    "lastMilestone",
                    "Primeiro contato no ambiente Sakura Night."
                ),
                learnedFactsCount = obj.optInt("learnedFactsCount", 0),
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
            )
        }
    }
}
