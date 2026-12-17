package com.example.tools

import com.example.character.CharacterState
import com.example.character.MinaAnimation
import com.example.character.MinaExpression
import com.example.character.MinaMode
import com.example.character.MinaOutfit
import org.json.JSONObject

data class ToolDefinition(
    val name: String,
    val description: String,
    val parameters: List<String>,
    val isStructural: Boolean = false
)

data class ParsedToolCall(
    val toolName: String,
    val arguments: Map<String, String>
)

data class MemoryCapture(
    val category: String,
    val key: String,
    val content: String,
    val pinned: Boolean = false
)

data class RelationshipUpdate(
    val stageId: String? = null,
    val bondDelta: Int = 0,
    val userNickname: String? = null,
    val dynamic: String? = null,
    val milestone: String? = null
)

data class ToolExecutionOutcome(
    val toolName: String,
    val resultSummary: String,
    val updatedState: CharacterState,
    val memoryToSave: MemoryCapture? = null,
    val relationshipUpdate: RelationshipUpdate? = null,
    val success: Boolean = true
)

object MinaToolRegistry {
    val tools = listOf(
        ToolDefinition("inspect_character", "Inspeciona aparência atual, expressão, roupa, modo e acessórios da Mina.", emptyList()),
        ToolDefinition("inspect_skeleton", "Consulta a hierarquia de ossos, pivôs e ângulos do esqueleto 2.5D.", emptyList()),
        ToolDefinition("adjust_bone_pivot", "Ajusta coordenadas de pivô (pivot_x, pivot_y entre 0.0 e 1.0) de um osso.", listOf("bone_name", "pivot_x", "pivot_y"), isStructural = true),
        ToolDefinition("modify_bone", "Altera rotação (-180 a 180) ou comprimento de um osso do esqueleto.", listOf("bone_name", "rotation_deg", "length"), isStructural = true),
        ToolDefinition("create_animation", "Ativa ou cria uma sequência de animação (idle, wave, walk, dance, turn_360, twirl, jump_joy).", listOf("animation_name")),
        ToolDefinition("change_expression", "Muda expressão facial (happy, playful, mischievous, thoughtful, surprised, sleepy).", listOf("expression_name")),
        ToolDefinition("change_outfit", "Troca o figurino (dia_a_dia, trabalho, noite, dormir, casual, formal, escolar, maid, kimono, esporte, inverno, lingerie, swimwear).", listOf("outfit_name")),
        ToolDefinition("change_mode", "Alterna o modo diário da Mina (dia_a_dia, trabalho, sair, dormir).", listOf("mode_name")),
        ToolDefinition("turn_character", "Gira Mina em 2.5D para frente (0), lado (90/-90) ou costas (180).", listOf("angle_deg")),
        ToolDefinition("toggle_accessory", "Ativa/desativa acessório (glasses, sakura_clip, choker).", listOf("accessory", "enabled")),
        ToolDefinition("save_memory", "Registra ou atualiza memória de longo prazo (Fato, Preferência, Relacionamento, Identidade, Projeto).", listOf("category", "key", "content")),
        ToolDefinition("update_relationship", "Atualiza estágio de relacionamento, afinidade, apelido do usuário ou marco compartilhado.", listOf("stage", "bond_delta", "user_nickname", "dynamic", "milestone")),
        ToolDefinition("undo_modification", "Desfaz a última modificação aplicada no esqueleto ou aparência.", emptyList())
    )

    private val TOOL_TAG_REGEX = Regex("\\[\\[TOOL:([a-zA-Z0-9_]+)\\|(\\{.*?\\})\\]\\]", RegexOption.DOT_MATCHES_ALL)

    fun normalizeMemoryCategory(raw: String?): String {
        val clean = raw.orEmpty().trim().lowercase()
        return when {
            clean.contains("fato") || clean.contains("fact") -> "Fato"
            clean.contains("pref") || clean.contains("gost") -> "Preferência"
            clean.contains("relac") || clean.contains("vincul") || clean.contains("afeto") -> "Relacionamento"
            clean.contains("ident") -> "Identidade"
            clean.contains("person") -> "Personalidade"
            clean.contains("proj") -> "Projeto"
            clean.contains("exper") -> "Experiência"
            else -> "Fato"
        }
    }

    fun extractToolCalls(llmResponse: String): Pair<String, List<ParsedToolCall>> {
        val calls = mutableListOf<ParsedToolCall>()
        for (match in TOOL_TAG_REGEX.findAll(llmResponse)) {
            val name = match.groupValues[1].trim()
            val jsonRaw = match.groupValues[2].trim()
            val args = mutableMapOf<String, String>()
            try {
                val obj = JSONObject(jsonRaw)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    args[k] = obj.opt(k)?.toString() ?: ""
                }
            } catch (_: Exception) {
                // Keep empty args if JSON malformed
            }
            calls.add(ParsedToolCall(name, args))
        }
        val cleanText = TOOL_TAG_REGEX.replace(llmResponse, "").trim()
        return cleanText to calls
    }

    fun executeTool(
        toolName: String,
        args: Map<String, String>,
        currentState: CharacterState
    ): ToolExecutionOutcome {
        return when (toolName) {
            "inspect_character" -> {
                val summary = "Mina está no modo '${currentState.mode.labelPt}', roupa '${currentState.outfit.labelPt}', " +
                    "expressão '${currentState.expression.labelPt}', animação '${currentState.animation.labelPt}', " +
                    "óculos=${currentState.hasGlasses}, presilha Sakura=${currentState.hasSakuraClip}."
                ToolExecutionOutcome(toolName, summary, currentState)
            }
            "inspect_skeleton" -> {
                val bonesDesc = currentState.rig.bones.joinToString("; ") {
                    "${it.id}(rot=${it.rotationDeg.toInt()}°, pivot=[${"%.2f".format(it.pivotX)}, ${"%.2f".format(it.pivotY)}])"
                }
                ToolExecutionOutcome(
                    toolName,
                    "Esqueleto '${currentState.rig.name}' (${currentState.rig.bones.size} ossos): $bonesDesc",
                    currentState
                )
            }
            "adjust_bone_pivot" -> {
                val boneTarget = args["bone_name"] ?: "arm_left"
                val px = (args["pivot_x"]?.toFloatOrNull() ?: 0.5f).coerceIn(0f, 1f)
                val py = (args["pivot_y"]?.toFloatOrNull() ?: 0.5f).coerceIn(0f, 1f)
                var matched = false
                val updatedBones = currentState.rig.bones.map { bone ->
                    if (bone.id.equals(boneTarget, ignoreCase = true) || bone.label.contains(boneTarget, ignoreCase = true)) {
                        matched = true
                        bone.copy(pivotX = px, pivotY = py)
                    } else bone
                }
                if (!matched) {
                    return ToolExecutionOutcome(toolName, "Osso '$boneTarget' não encontrado no esqueleto.", currentState, success = false)
                }
                val newState = currentState.copy(rig = currentState.rig.copy(bones = updatedBones))
                ToolExecutionOutcome(toolName, "Pivô de '$boneTarget' ajustado para (${"%.2f".format(px)}, ${"%.2f".format(py)}).", newState)
            }
            "modify_bone" -> {
                val boneTarget = args["bone_name"] ?: "arm_left"
                val rot = args["rotation_deg"]?.toFloatOrNull()?.coerceIn(-180f, 180f)
                val len = args["length"]?.toFloatOrNull()?.coerceIn(10f, 140f)
                var matched = false
                val updatedBones = currentState.rig.bones.map { bone ->
                    if (bone.id.equals(boneTarget, ignoreCase = true) || bone.label.contains(boneTarget, ignoreCase = true)) {
                        matched = true
                        bone.copy(
                            rotationDeg = rot ?: bone.rotationDeg,
                            length = len ?: bone.length
                        )
                    } else bone
                }
                if (!matched) {
                    return ToolExecutionOutcome(toolName, "Osso '$boneTarget' não encontrado.", currentState, success = false)
                }
                val newState = currentState.copy(rig = currentState.rig.copy(bones = updatedBones))
                ToolExecutionOutcome(toolName, "Osso '$boneTarget' atualizado (rotação=${rot ?: "mantida"}°, comp=${len ?: "mantido"}).", newState)
            }
            "create_animation" -> {
                val anim = MinaAnimation.fromId(args["animation_name"] ?: "idle")
                val newState = currentState.copy(animation = anim)
                ToolExecutionOutcome(toolName, "Animação '${anim.labelPt}' ativada no rig 2.5D.", newState)
            }
            "change_expression" -> {
                val expr = MinaExpression.fromId(args["expression_name"] ?: "happy")
                val newState = currentState.copy(expression = expr)
                ToolExecutionOutcome(toolName, "Expressão alterada para '${expr.labelPt}'.", newState)
            }
            "change_outfit" -> {
                val outfit = MinaOutfit.fromId(args["outfit_name"] ?: "dia_a_dia")
                val newState = currentState.copy(outfit = outfit)
                ToolExecutionOutcome(toolName, "Figurino trocado para '${outfit.labelPt}'.", newState)
            }
            "change_mode" -> {
                val mode = MinaMode.fromId(args["mode_name"] ?: "dia_a_dia")
                val matchingOutfit = when (mode) {
                    MinaMode.TRABALHO -> MinaOutfit.TRABALHO
                    MinaMode.SAIR -> MinaOutfit.NOITE
                    MinaMode.DORMIR -> MinaOutfit.DORMIR
                    MinaMode.DIA_A_DIA -> MinaOutfit.DIA_A_DIA
                }
                val newState = currentState.copy(
                    mode = mode,
                    outfit = matchingOutfit,
                    hasGlasses = mode == MinaMode.TRABALHO
                )
                ToolExecutionOutcome(toolName, "Modo alterado para '${mode.labelPt}' (roupa '${matchingOutfit.labelPt}').", newState)
            }
            "turn_character" -> {
                val rawDir = args["direction"]?.lowercase()
                val angle = when {
                    rawDir?.contains("costa") == true || rawDir?.contains("back") == true -> 180f
                    rawDir?.contains("lado") == true || rawDir?.contains("side") == true -> 90f
                    rawDir?.contains("frente") == true || rawDir?.contains("front") == true -> 0f
                    else -> (args["angle_deg"]?.toFloatOrNull() ?: 0f).coerceIn(-180f, 180f)
                }
                val newState = currentState.copy(facingAngleDeg = angle)
                val label = when {
                    kotlin.math.abs(angle) > 95f -> "de costas (${angle.toInt()}°)"
                    kotlin.math.abs(angle) > 40f -> "de perfil (${angle.toInt()}°)"
                    else -> "de frente (${angle.toInt()}°)"
                }
                ToolExecutionOutcome(toolName, "Mina virou para $label.", newState)
            }
            "toggle_accessory" -> {
                val acc = (args["accessory"] ?: "glasses").lowercase()
                val enabled = args["enabled"]?.toBooleanStrictOrNull()
                val newState = when {
                    acc.contains("glass") || acc.contains("ocul") -> currentState.copy(hasGlasses = enabled ?: !currentState.hasGlasses)
                    acc.contains("sakura") || acc.contains("clip") || acc.contains("presilha") -> currentState.copy(hasSakuraClip = enabled ?: !currentState.hasSakuraClip)
                    else -> currentState.copy(hasChoker = enabled ?: !currentState.hasChoker)
                }
                ToolExecutionOutcome(toolName, "Acessório '$acc' atualizado.", newState)
            }
            "save_memory" -> {
                val category = normalizeMemoryCategory(args["category"])
                val key = args["key"]?.takeIf { it.isNotBlank() } ?: "nota_geral"
                val content = args["content"]?.takeIf { it.isNotBlank() }
                    ?: return ToolExecutionOutcome(toolName, "Conteúdo vazio.", currentState, success = false)
                val pinned = args["pinned"]?.toBooleanStrictOrNull() ?: (category == "Relacionamento")
                ToolExecutionOutcome(
                    toolName = toolName,
                    resultSummary = "Memória [$category] salva ($key): $content",
                    updatedState = currentState,
                    memoryToSave = MemoryCapture(category = category, key = key, content = content, pinned = pinned)
                )
            }
            "update_relationship" -> {
                val stage = args["stage"]?.takeIf { it.isNotBlank() }
                val delta = args["bond_delta"]?.replace("+", "")?.trim()?.toIntOrNull() ?: 3
                val nickname = args["user_nickname"]?.takeIf { it.isNotBlank() }
                val dynamic = args["dynamic"]?.takeIf { it.isNotBlank() }
                val milestone = args["milestone"]?.takeIf { it.isNotBlank() }
                    ?: args["note"]?.takeIf { it.isNotBlank() }
                val relUpdate = RelationshipUpdate(
                    stageId = stage,
                    bondDelta = delta.coerceIn(-15, 20),
                    userNickname = nickname,
                    dynamic = dynamic,
                    milestone = milestone
                )
                val summary = buildString {
                    append("Relacionamento atualizado")
                    if (stage != null) append(" (estágio: $stage)")
                    if (milestone != null) append(" — $milestone")
                }
                ToolExecutionOutcome(
                    toolName = toolName,
                    resultSummary = summary,
                    updatedState = currentState,
                    relationshipUpdate = relUpdate
                )
            }
            else -> ToolExecutionOutcome(toolName, "Ferramenta desconhecida: '$toolName'.", currentState, success = false)
        }
    }
}
