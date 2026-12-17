package com.example.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.Calendar

enum class TimeOfDayMode(
    val id: String,
    val label: String,
    val description: String,
    val icon: ImageVector
) {
    AUTO("auto", "Automático", "Sincronizado com o relógio real", Icons.Default.Schedule),
    MANHA("manha", "Manhã", "Luz dourada e suave (06h - 12h)", Icons.Default.LightMode),
    TARDE("tarde", "Tarde", "Iluminação vespertina vívida (12h - 18h)", Icons.Default.Brightness4),
    NOITE("noite", "Noite", "Crepúsculo violeta estrelado (18h - 00h)", Icons.Default.WbTwilight),
    MADRUGADA("madrugada", "Madrugada", "Azul petróleo e místico (00h - 06h)", Icons.Default.NightsStay);

    companion object {
        fun fromId(id: String?): TimeOfDayMode =
            entries.find { it.id.equals(id, ignoreCase = true) } ?: AUTO
    }
}

data class TimeLightingPreset(
    val mode: TimeOfDayMode,
    val colorMatrix: ColorMatrix,
    val auraPrimary: Color,
    val auraSecondary: Color,
    val ambientBackdropAlpha: Float,
    val greetingPhrase: String
)

object TimeOfDayEngine {
    fun getResolvedMode(configuredMode: TimeOfDayMode): TimeOfDayMode {
        if (configuredMode != TimeOfDayMode.AUTO) return configuredMode
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 6..11 -> TimeOfDayMode.MANHA
            in 12..17 -> TimeOfDayMode.TARDE
            in 18..23 -> TimeOfDayMode.NOITE
            else -> TimeOfDayMode.MADRUGADA
        }
    }

    fun getPreset(mode: TimeOfDayMode): TimeLightingPreset {
        val resolved = getResolvedMode(mode)
        return when (resolved) {
            TimeOfDayMode.MANHA -> TimeLightingPreset(
                mode = TimeOfDayMode.MANHA,
                colorMatrix = ColorMatrix(
                    floatArrayOf(
                        1.08f, 0.02f, 0.00f, 0f, 10f,  // Warm golden morning sun
                        0.02f, 1.04f, 0.01f, 0f, 6f,
                        0.00f, 0.01f, 0.96f, 0f, -4f,
                        0.00f, 0.00f, 0.00f, 1f, 0f
                    )
                ),
                auraPrimary = Color(0xFFFDE047), // Golden sun aura
                auraSecondary = SakuraPink,
                ambientBackdropAlpha = 0.38f,
                greetingPhrase = "Bom dia! Pronta para mais um dia incrível com você! ☀️"
            )
            TimeOfDayMode.TARDE -> TimeLightingPreset(
                mode = TimeOfDayMode.TARDE,
                colorMatrix = ColorMatrix(
                    floatArrayOf(
                        1.04f, 0.02f, 0.00f, 0f, 4f,   // Crisp vibrant daylight
                        0.01f, 1.02f, 0.02f, 0f, 3f,
                        0.00f, 0.02f, 1.02f, 0f, 4f,
                        0.00f, 0.00f, 0.00f, 1f, 0f
                    )
                ),
                auraPrimary = SakuraPinkBright,
                auraSecondary = LavenderGlow,
                ambientBackdropAlpha = 0.32f,
                greetingPhrase = "Boa tarde! Que bom ver você por aqui de novo! ✨"
            )
            TimeOfDayMode.NOITE -> TimeLightingPreset(
                mode = TimeOfDayMode.NOITE,
                colorMatrix = ColorMatrix(
                    floatArrayOf(
                        0.96f, 0.01f, 0.04f, 0f, -6f,  // Sakura twilight violet
                        0.01f, 0.94f, 0.05f, 0f, -8f,
                        0.04f, 0.04f, 1.06f, 0f, 8f,
                        0.00f, 0.00f, 0.00f, 1f, 0f
                    )
                ),
                auraPrimary = SakuraPink,
                auraSecondary = Color(0xFFA855F7), // Violet glow
                ambientBackdropAlpha = 0.26f,
                greetingPhrase = "Boa noite! Vamos relaxar um pouquinho juntos? 🌸"
            )
            TimeOfDayMode.MADRUGADA, TimeOfDayMode.AUTO -> TimeLightingPreset(
                mode = TimeOfDayMode.MADRUGADA,
                colorMatrix = ColorMatrix(
                    floatArrayOf(
                        0.88f, 0.00f, 0.08f, 0f, -14f, // Mystic midnight petroleum blue
                        0.00f, 0.88f, 0.10f, 0f, -14f,
                        0.06f, 0.08f, 1.12f, 0f, 12f,
                        0.00f, 0.00f, 0.00f, 1f, 0f
                    )
                ),
                auraPrimary = LavenderGlow,
                auraSecondary = Color(0xFF6366F1), // Indigo midnight
                ambientBackdropAlpha = 0.22f,
                greetingPhrase = "Ainda acordado na madrugada? Eu faço companhia pra você... ♡"
            )
        }
    }
}
