package com.example.mina

import com.example.mina.data.DocumentAttachmentHelper
import com.example.mina.data.MinaCatalog
import com.example.mina.data.MinaDeviceHelper
import com.example.mina.data.MinaLocationInfo
import com.example.mina.data.MinaSpeechEngine
import com.example.mina.data.UserProfile
import com.example.mina.data.prompts.MinaPromptModules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MinaDeviceAndVoiceTest {

    @Test
    fun formatLocationLabel_deduplicatesAndSkipsBlanks() {
        assertEquals(
            "Pinheiros, São Paulo, SP",
            MinaDeviceHelper.formatLocationLabel("Pinheiros", "São Paulo", "SP")
        )
        assertEquals(
            "Curitiba, PR",
            MinaDeviceHelper.formatLocationLabel(" ", "Curitiba", "PR")
        )
        assertEquals(
            "Brasília",
            MinaDeviceHelper.formatLocationLabel("Brasília", "Brasília", null)
        )
    }

    @Test
    fun locationInfo_formatsChatMessageWithMapsLink() {
        val info = MinaLocationInfo(
            latitude = -23.55052,
            longitude = -46.63331,
            label = "Centro, São Paulo, SP"
        )
        val msg = info.toChatMessage()
        assertTrue(msg.contains("Centro, São Paulo, SP"))
        assertTrue(msg.contains("-23.55052, -46.63331"))
        assertTrue(msg.contains("https://maps.google.com/?q=-23.55052, -46.63331"))
    }

    @Test
    fun isLikelyBinaryExtension_distinguishesBinaryFromText() {
        assertTrue(DocumentAttachmentHelper.isLikelyBinaryExtension("mp3"))
        assertTrue(DocumentAttachmentHelper.isLikelyBinaryExtension("ZIP"))
        assertTrue(DocumentAttachmentHelper.isLikelyBinaryExtension("mp4"))
        assertFalse(DocumentAttachmentHelper.isLikelyBinaryExtension("txt"))
        assertFalse(DocumentAttachmentHelper.isLikelyBinaryExtension("json"))
        assertFalse(DocumentAttachmentHelper.isLikelyBinaryExtension("csv"))
    }

    @Test
    fun buildFullSystemInstruction_includesUserLocationWhenShared() {
        val withLoc = MinaPromptModules.buildFullSystemInstruction(
            profile = UserProfile(),
            memories = emptyList(),
            userLocationSummary = "Copacabana, Rio de Janeiro, RJ"
        )
        assertTrue(withLoc.contains("Copacabana, Rio de Janeiro, RJ"))

        val withoutLoc = MinaPromptModules.buildFullSystemInstruction(
            profile = UserProfile(),
            memories = emptyList(),
            userLocationSummary = ""
        )
        assertFalse(withoutLoc.contains("Localização atual compartilhada"))
    }

    @Test
    fun voiceBounds_supportWiderTonalityAndPersonalizadaPreset() {
        assertEquals(0.5f, MinaSpeechEngine.MIN_PITCH, 0.001f)
        assertEquals(2.0f, MinaSpeechEngine.MAX_PITCH, 0.001f)
        assertTrue(MinaCatalog.voicePresets.contains("Personalizada"))
    }
}
