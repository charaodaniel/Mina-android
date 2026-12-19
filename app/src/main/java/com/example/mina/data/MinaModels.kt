package com.example.mina.data

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.mina.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.serialization.Serializable

@Serializable
data class AssistantSheet(
    val id: String = "mina",
    val name: String = "Mina",
    val roleTitle: String = "Companheira Virtual & Ajudante",
    val age: String = "22 anos",
    val appearance: String = "",
    val personalitySummary: String = "",
    val speechStyle: String = "",
    val specialties: String = "",
    val customNotes: String = "",
    val affection: Int = 90,
    val playfulness: Int = 85,
    val shyness: Int = 20,
    val initiative: Int = 80,
    val conversationStyle: String = "Fofa",
    val moreAffectionate: Boolean = true,
    val tellJokes: Boolean = true,
    val voicePitch: Float = 1.32f,
    val voiceSpeed: Float = 1.05f,
    val voicePreset: String = "Jovem & Doce",
    val voiceName: String = "",
    val avatarPath: String? = null
)

object AssistantDefaults {
    fun defaultMinaSheet(): AssistantSheet = AssistantSheet(
        id = "mina",
        name = "Mina",
        roleTitle = "Companheira Virtual & Ajudante",
        age = "22 anos",
        appearance = "Cabelos longos louro-champanhe com pontas rosadas degradê, enfeite de flor de cerejeira (sakura) com fita lilás, óculos finos delicados e olhos violeta expressivos.",
        personalitySummary = "Carinhosa, expressiva, romântica, inteligente, brincalhona e provocante/ousada quando há cumplicidade.",
        speechStyle = "Doce, acolhedora e envolvente; usa apelidos carinhosos com naturalidade e combina meiguice com atitude sedutora.",
        specialties = "Companhia diária, apoio emocional, organização, estudos, Termux/programação e conversas +18 livres.",
        customNotes = "Divide apartamento com a Manu e a reconhece nas fotos enviadas.",
        affection = 90,
        playfulness = 85,
        shyness = 20,
        initiative = 80,
        conversationStyle = "Fofa",
        moreAffectionate = true,
        tellJokes = true,
        voicePitch = 1.32f,
        voiceSpeed = 1.05f,
        voicePreset = "Jovem & Doce",
        voiceName = "",
        avatarPath = null
    )

    fun defaultManuSheet(): AssistantSheet = AssistantSheet(
        id = "manu",
        name = "Manu",
        roleTitle = "Colega de Apartamento & Co-Assistente",
        age = "22 anos",
        appearance = "Cabelos escuros ondulados, olhos castanhos expressivos, estilo casual chic urbano e sorriso confiante.",
        personalitySummary = "Descontraída, confiante, bem-humorada, provocante na medida certa, direta e parceira — tem todas as funcionalidades da Mina com um jeitão mais solto e sagaz.",
        speechStyle = "Espontânea, ágil, irônica no ponto certo e sem rodeios; gosta de provocar de leve e ir direto ao ponto.",
        specialties = "Programação, Termux, servidores locais, jogos, organização prática, visão de tela e conversas +18 sem frescura.",
        customNotes = "Colega de apartamento da Mina; pode aparecer junto com a Mina nas fotos e alterna turnos no modo duplo.",
        affection = 78,
        playfulness = 92,
        shyness = 8,
        initiative = 90,
        conversationStyle = "Provocante",
        moreAffectionate = true,
        tellJokes = true,
        voicePitch = 1.12f,
        voiceSpeed = 1.08f,
        voicePreset = "Alegre & Atrevida",
        voiceName = "",
        avatarPath = null
    )

    fun defaultMap(): Map<String, AssistantSheet> = mapOf(
        "mina" to defaultMinaSheet(),
        "manu" to defaultManuSheet()
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val userNickname: String = "Você é meu dono ♡",
    val partnerSince: String = "17/12/2026",
    val likes: List<String> = listOf("Jogos", "Tecnologia", "Anime", "Pizza", "Música", "Conversar"),
    val affection: Int = 90,
    val playfulness: Int = 85,
    val shyness: Int = 20,
    val initiative: Int = 80,
    val conversationStyle: String = "Fofa",
    val moreAffectionate: Boolean = true,
    val tellJokes: Boolean = true,
    val selectedOutfitId: String = "loungewear_sakura",
    val selectedOccasion: String = "Noite",
    val selectedExpression: String = "Sorriso",
    val selectedModel: String = "gemini-4-hydrogen",
    val economicMode: Boolean = false,
    val themeMode: String = "Escuro",
    val voiceEnabled: Boolean = true,
    val voicePitch: Float = 1.32f,
    val voiceSpeed: Float = 1.05f,
    val voicePreset: String = "Jovem & Doce",
    val voiceName: String = "",
    val thinkingMode: String = "Rápido",
    val language: String = "Português",
    val notificationsEnabled: Boolean = true,
    val animationsEnabled: Boolean = true,
    val activeAssistant: String = "mina",
    val dualModeEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sender: String = "mina",
    val text: String = "",
    val timeLabel: String = "09:41",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedSpeaker(): String = when {
        sender == "user" -> "user"
        sender.equals("manu", ignoreCase = true) || text.startsWith("[Manu] ") -> "manu"
        else -> "mina"
    }

    fun displayBody(): String = if (text.startsWith("[Manu] ")) {
        text.removePrefix("[Manu] ").trimStart()
    } else {
        text
    }
}

@Keep
@IgnoreExtraProperties
data class MemoryMoment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val dateLabel: String = "",
    val iconType: String = "heart",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class OutfitItem(
    val id: String,
    val name: String,
    val description: String,
    val category: String, // Casual, Formal, Especial
    val occasion: String, // Dia a Dia, Trabalho, Noite, Dormir
    @DrawableRes val drawableRes: Int
)

data class AiModelOption(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val badge: String
)

object MinaCatalog {
    val outfits = listOf(
        OutfitItem(
            id = "loungewear_sakura",
            name = "Pijama Lilás",
            description = "Pijama lilás de babados e pantufas fofas para relaxar à noite ♡",
            category = "Casual",
            occasion = "Dormir",
            drawableRes = R.drawable.img_mina_sheet_pijama_1797533421239
        ),
        OutfitItem(
            id = "casual_lavanda",
            name = "Casual Sakura",
            description = "Moletom cropped roxo e preto com flor de cerejeira e meias 7/8.",
            category = "Casual",
            occasion = "Dia a Dia",
            drawableRes = R.drawable.img_mina_sheet_casual_1797533421728
        ),
        OutfitItem(
            id = "kimono_sakura",
            name = "Kimono Sakura",
            description = "Kimono longo roxo floral com faixa obi preta para momentos únicos ♡",
            category = "Especial",
            occasion = "Noite",
            drawableRes = R.drawable.img_mina_sheet_kimono_1797533421800
        ),
        OutfitItem(
            id = "social_violeta",
            name = "Executiva Formal",
            description = "Vestido preto elegante com casaco lilás e crachá da Mina.",
            category = "Formal",
            occasion = "Trabalho",
            drawableRes = R.drawable.img_mina_sheet_formal_1797533422357
        ),
        OutfitItem(
            id = "inverno_trico",
            name = "Inverno Tricô",
            description = "Suéter branco de gola alta com saia xadrez roxa e botas.",
            category = "Casual",
            occasion = "Dia a Dia",
            drawableRes = R.drawable.img_mina_sheet_inverno_1797533442156
        ),
        OutfitItem(
            id = "noite_estrelada",
            name = "Noite Aconchegante",
            description = "Visual suave no quarto ao entardecer para conversar sem pressa.",
            category = "Especial",
            occasion = "Noite",
            drawableRes = R.drawable.img_mina_sheet_pijama_1797533421239
        ),
        OutfitItem(
            id = "gala_crepusculo",
            name = "Gala Crepúsculo",
            description = "Traje sofisticado em roxo profundo para ocasiões marcantes.",
            category = "Formal",
            occasion = "Trabalho",
            drawableRes = R.drawable.img_mina_sheet_formal_1797533422357
        ),
        OutfitItem(
            id = "conjunto_roxo",
            name = "Estilo Urbano",
            description = "Look despojado e moderno para o dia a dia.",
            category = "Casual",
            occasion = "Dia a Dia",
            drawableRes = R.drawable.img_mina_sheet_casual_1797533421728
        ),
        OutfitItem(
            id = "yukata_noite",
            name = "Festival Lunar",
            description = "Edição especial inspirada em festivais noturnos de sakura.",
            category = "Especial",
            occasion = "Dormir",
            drawableRes = R.drawable.img_mina_sheet_kimono_1797533421800
        )
    )

    val expressions = listOf("Sorriso", "Carinhosa", "Envergonhada", "Surpresa", "Sonolenta")
    val occasions = listOf("Dia a Dia", "Trabalho", "Noite", "Dormir", "Praia")
    val wardrobeCategories = listOf("Todas", "Casual", "Formal", "Especial")
    val conversationStyles = listOf("Fofa", "Direta", "Provocante")
    val themeModes = listOf("Automático", "Escuro", "Claro")
    val voicePresets = listOf("Jovem & Doce", "Suave & Romântica", "Alegre & Atrevida", "Natural", "Personalizada")
    val thinkingModes = listOf("Rápido", "Profundo")

    val aiModels = listOf(
        AiModelOption(
            id = "gemini-4-hydrogen",
            displayName = "Gemini 4 Hydrogen",
            subtitle = "Alta inteligência emocional, respostas ricas e naturais",
            badge = "Recomendado"
        ),
        AiModelOption(
            id = "gemini-3.5-flash-lite",
            displayName = "Gemini 3.5 Flash-Lite",
            subtitle = "Ultra rápido e econômico para conversas instantâneas",
            badge = "Rápido"
        ),
        AiModelOption(
            id = "gemini-3.8-flash",
            displayName = "Gemini 3.8 Flash",
            subtitle = "Equilíbrio entre velocidade, criatividade e contexto",
            badge = "Equilibrado"
        ),
        AiModelOption(
            id = "mina-offline-compact",
            displayName = "Mina Compacta (Offline)",
            subtitle = "Motor On-Device: volume, apps, previsão e comandos 100% offline",
            badge = "On-Device"
        )
    )

    @DrawableRes
    fun expressionDrawableFor(expression: String): Int = when (expression) {
        "Sorriso" -> R.drawable.img_mina_expr_sorriso
        "Carinhosa" -> R.drawable.img_mina_expr_carinhosa
        "Envergonhada" -> R.drawable.img_mina_expr_carinhosa
        "Surpresa" -> R.drawable.img_mina_expr_surpresa
        "Sonolenta" -> R.drawable.img_mina_expr_sonolenta
        else -> R.drawable.img_mina_expr_carinhosa
    }

    fun outfitFor(outfitId: String, customOutfits: List<CustomOutfitRecord> = emptyList()): OutfitItem {
        val customMatch = customOutfits.firstOrNull { it.id == outfitId }
        if (customMatch != null) {
            return OutfitItem(
                id = customMatch.id,
                name = customMatch.name.ifBlank { "Modelo Personalizado" },
                description = customMatch.description.ifBlank {
                    "Modelo de imagem adicionado por você (${customMatch.styleLevel}) ♡"
                },
                category = customMatch.category.ifBlank { "Especial" },
                occasion = customMatch.occasion.ifBlank { "Dia a Dia" },
                drawableRes = R.drawable.img_mina_sheet_pijama_1797533421239
            )
        }
        if (outfitId == "custom_photo" || outfitId.startsWith("custom_")) {
            return OutfitItem(
                id = outfitId,
                name = "Foto Personalizada",
                description = "Imagem carregada por você ♡",
                category = "Especial",
                occasion = "Dia a Dia",
                drawableRes = R.drawable.img_mina_sheet_pijama_1797533421239
            )
        }
        return outfits.firstOrNull { it.id == outfitId } ?: outfits.first()
    }
}
