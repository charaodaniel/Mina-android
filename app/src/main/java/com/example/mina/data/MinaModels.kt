package com.example.mina.data

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.mina.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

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
    val language: String = "Português",
    val notificationsEnabled: Boolean = true,
    val animationsEnabled: Boolean = true,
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
)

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

    val expressions = listOf("Sorriso", "Carinhosa", "Surpresa", "Sonolenta")
    val occasions = listOf("Dia a Dia", "Trabalho", "Noite", "Dormir")
    val wardrobeCategories = listOf("Todas", "Casual", "Formal", "Especial")
    val conversationStyles = listOf("Fofa", "Direta", "Provocante")
    val themeModes = listOf("Automático", "Escuro", "Claro")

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
        "Surpresa" -> R.drawable.img_mina_expr_surpresa
        "Sonolenta" -> R.drawable.img_mina_expr_sonolenta
        else -> R.drawable.img_mina_expr_carinhosa
    }

    fun outfitFor(outfitId: String): OutfitItem {
        if (outfitId == "custom_photo") {
            return OutfitItem(
                id = "custom_photo",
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
