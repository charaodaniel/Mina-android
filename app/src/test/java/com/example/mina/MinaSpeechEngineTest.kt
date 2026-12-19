package com.example.mina

import com.example.mina.data.MinaAiService
import com.example.mina.data.MinaCatalog
import com.example.mina.data.MinaSpeechEngine
import com.google.firebase.ai.type.ThinkingLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MinaSpeechEngineTest {

    @Test
    fun cleanTextForSpeech_stripsAsteriskActionsAndMarkdown() {
        val raw = "*sorri docemente* Oi meu amor! *olha nos seus olhos* Como você está hoje? ♡🌸"
        val cleaned = MinaSpeechEngine.cleanTextForSpeech(raw)
        assertEquals("Oi meu amor! Como você está hoje?", cleaned)
    }

    @Test
    fun cleanTextForSpeech_handlesComplexEmojiUrlsAndStageDirections() {
        val raw = "Você está lindo hoje! 😏✨😂❤️💜🔥 [risos] Veja https://example.com/foto #parceiro **adoro você** ♡"
        val cleaned = MinaSpeechEngine.cleanTextForSpeech(raw)
        assertEquals("Você está lindo hoje! Veja parceiro adoro você", cleaned)
    }

    @Test
    fun cleanTextForSpeech_preservesPortugueseAccentsAndPunctuation() {
        val raw = "Que saudade, coração! Você quer conversar agora? Sim, não é?"
        val cleaned = MinaSpeechEngine.cleanTextForSpeech(raw)
        assertEquals("Que saudade, coração! Você quer conversar agora? Sim, não é?", cleaned)
    }

    @Test
    fun minaCatalog_andVoicePresets_areWithinSliderBounds() {
        assertTrue(MinaCatalog.voicePresets.contains("Jovem & Doce"))
        assertTrue(MinaCatalog.voicePresets.contains("Suave & Romântica"))
        assertTrue(MinaCatalog.voicePresets.contains("Alegre & Atrevida"))
        assertTrue(MinaCatalog.thinkingModes.contains("Rápido"))
        assertTrue(MinaCatalog.thinkingModes.contains("Profundo"))

        MinaCatalog.voicePresets.forEach { preset ->
            val cfg = MinaSpeechEngine.presetConfig(preset)
            assertTrue("Pitch out of range for $preset", cfg.pitch in MinaSpeechEngine.MIN_PITCH..MinaSpeechEngine.MAX_PITCH)
            assertTrue("Speed out of range for $preset", cfg.speed in MinaSpeechEngine.MIN_SPEED..MinaSpeechEngine.MAX_SPEED)
        }
    }

    @Test
    fun resolveThinkingLevel_neverUsesMinimalOnHydrogenOrFlash38() {
        listOf(MinaAiService.MODEL_HYDROGEN, MinaAiService.MODEL_FLASH_38).forEach { model ->
            listOf("Rápido", "Profundo").forEach { mode ->
                listOf(false, true).forEach { economic ->
                    val level = MinaAiService.resolveThinkingLevel(model, mode, economic)
                    assertNotEquals(
                        "$model must never use MINIMAL",
                        ThinkingLevel.MINIMAL,
                        level
                    )
                }
            }
        }
    }

    @Test
    fun resolveThinkingLevel_andTokens_optimizeModesCorrectly() {
        assertEquals(
            ThinkingLevel.LOW,
            MinaAiService.resolveThinkingLevel(MinaAiService.MODEL_HYDROGEN, "Rápido", economicMode = false)
        )
        assertEquals(
            ThinkingLevel.MEDIUM,
            MinaAiService.resolveThinkingLevel(MinaAiService.MODEL_HYDROGEN, "Profundo", economicMode = false)
        )
        assertEquals(
            ThinkingLevel.LOW,
            MinaAiService.resolveThinkingLevel(MinaAiService.MODEL_HYDROGEN, "Profundo", economicMode = true)
        )
        assertEquals(
            ThinkingLevel.MINIMAL,
            MinaAiService.resolveThinkingLevel(MinaAiService.MODEL_FLASH_LITE, "Rápido", economicMode = false)
        )
        assertEquals(
            ThinkingLevel.LOW,
            MinaAiService.resolveThinkingLevel(MinaAiService.MODEL_FLASH_LITE, "Profundo", economicMode = false)
        )
        assertEquals(
            MinaAiService.MODEL_FLASH_LITE,
            MinaAiService.resolveCloudModelName("mina-offline-compact")
        )
        assertEquals(2048, MinaAiService.resolveMaxOutputTokens("Rápido", economicMode = false))
        assertEquals(3072, MinaAiService.resolveMaxOutputTokens("Profundo", economicMode = false))
        assertEquals(800, MinaAiService.resolveMaxOutputTokens("Profundo", economicMode = true))
    }
}
