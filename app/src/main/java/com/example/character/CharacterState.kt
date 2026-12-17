package com.example.character

import org.json.JSONArray
import org.json.JSONObject

enum class MinaExpression(val id: String, val labelPt: String) {
    FELIZ("happy", "Feliz"),
    BRINCALHONA("playful", "Brincalhona"),
    PROVOCATIVA("mischievous", "Provocativa"),
    PENSATIVA("thoughtful", "Pensativa"),
    SURPRESA("surprised", "Surpresa"),
    SONOLENTA("sleepy", "Sonolenta");

    companion object {
        fun fromId(id: String): MinaExpression =
            entries.find {
                it.id.equals(id, ignoreCase = true) || it.labelPt.equals(id, ignoreCase = true)
            } ?: FELIZ
    }
}

enum class MinaOutfit(val id: String, val labelPt: String, val category: String) {
    DIA_A_DIA("dia_a_dia", "Dia a Dia", "Modos"),
    TRABALHO("trabalho", "Trabalho", "Modos"),
    NOITE("noite", "Noite", "Modos"),
    DORMIR("dormir", "Dormir", "Modos"),
    CASUAL("casual", "Casual", "Guarda-Roupa"),
    FORMAL("formal", "Formal", "Guarda-Roupa"),
    ESCOLAR("escolar", "Escolar", "Guarda-Roupa"),
    MAID("maid", "Maid", "Guarda-Roupa"),
    KIMONO("kimono", "Kimono", "Guarda-Roupa"),
    ESPORTE("esporte", "Esporte", "Guarda-Roupa"),
    INVERNO("inverno", "Inverno", "Guarda-Roupa"),
    LINGERIE("lingerie", "Lingerie", "Especial"),
    SWIMWEAR("swimwear", "Swimwear", "Especial");

    companion object {
        fun fromId(id: String): MinaOutfit =
            entries.find {
                it.id.equals(id, ignoreCase = true) || it.labelPt.equals(id, ignoreCase = true)
            } ?: DIA_A_DIA
    }
}

enum class MinaMode(val id: String, val labelPt: String, val subtitle: String) {
    DIA_A_DIA("dia_a_dia", "Dia a Dia", "Confortável e estilosa para a rotina"),
    TRABALHO("trabalho", "Trabalho", "Foco, produtividade e estilo"),
    SAIR("sair", "Sair / Noite", "Relaxar e aproveitar o mundo"),
    DORMIR("dormir", "Dormir", "Para descansar com tranquilidade");

    companion object {
        fun fromId(id: String): MinaMode =
            entries.find {
                it.id.equals(id, ignoreCase = true) || it.labelPt.equals(id, ignoreCase = true)
            } ?: DIA_A_DIA
    }
}

enum class MinaAnimation(val id: String, val labelPt: String) {
    IDLE("idle", "Respiração (Idle)"),
    WAVE("wave", "Acenar"),
    WALK("walk", "Caminhar"),
    DANCE("dance", "Dançar"),
    TURN_360("turn_360", "Giro 2.5D (Frente/Costas)"),
    TWIRL("twirl", "Pirueta Alegre"),
    JUMP_JOY("jump_joy", "Pulo Alegre");

    companion object {
        fun fromId(id: String): MinaAnimation =
            entries.find {
                it.id.equals(id, ignoreCase = true) || it.labelPt.equals(id, ignoreCase = true)
            } ?: IDLE
    }
}

data class BoneNode(
    val id: String,
    val label: String,
    val parentId: String?,
    val length: Float,
    val rotationDeg: Float,
    val pivotX: Float = 0.5f,
    val pivotY: Float = 0.08f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("label", label)
        put("parentId", parentId ?: JSONObject.NULL)
        put("length", length.toDouble())
        put("rotationDeg", rotationDeg.toDouble())
        put("pivotX", pivotX.toDouble())
        put("pivotY", pivotY.toDouble())
        put("offsetX", offsetX.toDouble())
        put("offsetY", offsetY.toDouble())
    }

    companion object {
        fun fromJson(obj: JSONObject): BoneNode = BoneNode(
            id = obj.getString("id"),
            label = obj.optString("label", obj.getString("id")),
            parentId = if (obj.isNull("parentId")) null else obj.optString("parentId"),
            length = obj.optDouble("length", 40.0).toFloat(),
            rotationDeg = obj.optDouble("rotationDeg", 0.0).toFloat(),
            pivotX = obj.optDouble("pivotX", 0.5).toFloat(),
            pivotY = obj.optDouble("pivotY", 0.08).toFloat(),
            offsetX = obj.optDouble("offsetX", 0.0).toFloat(),
            offsetY = obj.optDouble("offsetY", 0.0).toFloat()
        )
    }
}

data class SkeletonRig(
    val name: String = "Mina_2_5D_Rig",
    val version: String = "2.0",
    val bones: List<BoneNode> = defaultBones()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name)
        put("version", version)
        put("bones", JSONArray().apply {
            bones.forEach { put(it.toJson()) }
        })
    }

    companion object {
        // Proximal anatomical joint pivots: pivotY near 0.05-0.10 means rotation happens right at the joint socket
        fun defaultBones(): List<BoneNode> = listOf(
            BoneNode("root", "Raiz (Quadril)", null, 14f, 0f, 0.5f, 0.5f),
            BoneNode("spine", "Cintura / Abdômen", "root", 34f, 0f, 0.5f, 0.06f),
            BoneNode("chest", "Tórax / Ombros", "spine", 38f, 0f, 0.5f, 0.06f),
            BoneNode("neck", "Pescoço", "chest", 14f, 0f, 0.5f, 0.08f),
            BoneNode("head", "Cabeça", "neck", 42f, 0f, 0.5f, 0.12f),
            BoneNode("hair_back", "Cabelo Longo", "head", 118f, 2f, 0.5f, 0.06f),
            BoneNode("arm_left", "Braço Esquerdo", "chest", 42f, 14f, 0.5f, 0.06f),
            BoneNode("forearm_left", "Antebraço Esq.", "arm_left", 40f, 8f, 0.5f, 0.06f),
            BoneNode("arm_right", "Braço Direito", "chest", 42f, -14f, 0.5f, 0.06f),
            BoneNode("forearm_right", "Antebraço Dir.", "arm_right", 40f, -8f, 0.5f, 0.06f),
            BoneNode("thigh_left", "Coxa Esquerda", "root", 58f, 4f, 0.5f, 0.06f),
            BoneNode("shin_left", "Perna Esquerda", "thigh_left", 58f, -2f, 0.5f, 0.06f),
            BoneNode("thigh_right", "Coxa Direita", "root", 58f, -4f, 0.5f, 0.06f),
            BoneNode("shin_right", "Perna Direita", "thigh_right", 58f, 2f, 0.5f, 0.06f)
        )

        fun fromJson(obj: JSONObject): SkeletonRig {
            val arr = obj.optJSONArray("bones") ?: return SkeletonRig()
            val list = (0 until arr.length()).map { BoneNode.fromJson(arr.getJSONObject(it)) }
            return SkeletonRig(
                name = obj.optString("name", "Mina_2_5D_Rig"),
                version = obj.optString("version", "2.0"),
                bones = list.ifEmpty { defaultBones() }
            )
        }
    }
}

data class CharacterState(
    val expression: MinaExpression = MinaExpression.FELIZ,
    val outfit: MinaOutfit = MinaOutfit.DIA_A_DIA,
    val mode: MinaMode = MinaMode.DIA_A_DIA,
    val animation: MinaAnimation = MinaAnimation.IDLE,
    val hasGlasses: Boolean = false,
    val hasSakuraClip: Boolean = true,
    val hasChoker: Boolean = true,
    val facingAngleDeg: Float = 0f, // -180..180 (0 = frente, +-90 = lado, +-180 = costas)
    val scale: Float = 1.0f,
    val rig: SkeletonRig = SkeletonRig()
) {
    fun toJsonString(): String = JSONObject().apply {
        put("expression", expression.id)
        put("outfit", outfit.id)
        put("mode", mode.id)
        put("animation", animation.id)
        put("hasGlasses", hasGlasses)
        put("hasSakuraClip", hasSakuraClip)
        put("hasChoker", hasChoker)
        put("facingAngleDeg", facingAngleDeg.toDouble())
        put("scale", scale.toDouble())
        put("rig", rig.toJson())
    }.toString(2)

    companion object {
        fun fromJsonString(jsonStr: String): CharacterState {
            val obj = JSONObject(jsonStr)
            return CharacterState(
                expression = MinaExpression.fromId(obj.optString("expression", "happy")),
                outfit = MinaOutfit.fromId(obj.optString("outfit", "dia_a_dia")),
                mode = MinaMode.fromId(obj.optString("mode", "dia_a_dia")),
                animation = MinaAnimation.fromId(obj.optString("animation", "idle")),
                hasGlasses = obj.optBoolean("hasGlasses", false),
                hasSakuraClip = obj.optBoolean("hasSakuraClip", true),
                hasChoker = obj.optBoolean("hasChoker", true),
                facingAngleDeg = obj.optDouble("facingAngleDeg", 0.0).toFloat().coerceIn(-180f, 180f),
                scale = obj.optDouble("scale", 1.0).toFloat(),
                rig = obj.optJSONObject("rig")?.let { SkeletonRig.fromJson(it) } ?: SkeletonRig()
            )
        }
    }
}
