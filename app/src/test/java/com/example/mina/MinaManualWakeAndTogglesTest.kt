package com.example.mina

import com.example.mina.data.MinaManualKnowledge
import com.example.mina.data.MinaOfflineAssistantEngine
import com.example.mina.data.MinaWakeWordManager
import com.example.mina.data.VoiceSettingTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MinaManualWakeAndTogglesTest {

    @Test
    fun parseWakePhrase_matchesVariantsAndExtractsTrailingCommand() {
        val bare = MinaWakeWordManager.parseWakePhrase("Ei Mina")
        assertNotNull(bare)
        assertEquals("", bare!!.trailingCommand)

        val withCmd = MinaWakeWordManager.parseWakePhrase("Ei Mina, desativa a voz")
        assertNotNull(withCmd)
        assertEquals("desativa a voz", withCmd!!.trailingCommand)

        val accentCmd = MinaWakeWordManager.parseWakePhrase("Hey Mina, ativa o modo econômico")
        assertNotNull(accentCmd)
        assertEquals("ativa o modo econômico", accentCmd!!.trailingCommand)

        val eai = MinaWakeWordManager.parseWakePhrase("E aí Mina aumenta o volume")
        assertNotNull(eai)
        assertEquals("aumenta o volume", eai!!.trailingCommand)

        val unrelated = MinaWakeWordManager.parseWakePhrase("Hoje o dia foi muito bom")
        assertNull(unrelated)
    }

    @Test
    fun parseSettingToggleCommand_handlesAppSettingsReliably() {
        val voiceOff = MinaOfflineAssistantEngine.parseSettingToggleCommand("Desativar voz")
        assertEquals(VoiceSettingTarget.VOICE, voiceOff?.target)
        assertEquals(false, voiceOff?.enable)

        val voiceOn = MinaOfflineAssistantEngine.parseSettingToggleCommand("Ligar voz")
        assertEquals(VoiceSettingTarget.VOICE, voiceOn?.target)
        assertEquals(true, voiceOn?.enable)

        val wakeOff = MinaOfflineAssistantEngine.parseSettingToggleCommand("Desativar Ei Mina")
        assertEquals(VoiceSettingTarget.WAKE_WORD, wakeOff?.target)
        assertEquals(false, wakeOff?.enable)

        val handsFreeOff = MinaOfflineAssistantEngine.parseSettingToggleCommand("Desligar mãos livres")
        assertEquals(VoiceSettingTarget.HANDS_FREE, handsFreeOff?.target)
        assertEquals(false, handsFreeOff?.enable)

        val darkTheme = MinaOfflineAssistantEngine.parseSettingToggleCommand("Ativar modo escuro")
        assertEquals(VoiceSettingTarget.THEME_DARK, darkTheme?.target)
        assertEquals(true, darkTheme?.enable)

        val notifOff = MinaOfflineAssistantEngine.parseSettingToggleCommand("Desativar notificações")
        assertEquals(VoiceSettingTarget.NOTIFICATIONS, notifOff?.target)
        assertEquals(false, notifOff?.enable)

        val animOff = MinaOfflineAssistantEngine.parseSettingToggleCommand("Desativar animações")
        assertEquals(VoiceSettingTarget.ANIMATIONS, animOff?.target)
        assertEquals(false, animOff?.enable)

        val failoverOn = MinaOfflineAssistantEngine.parseSettingToggleCommand("Ativar failover")
        assertEquals(VoiceSettingTarget.FAILOVER, failoverOn?.target)
        assertEquals(true, failoverOn?.enable)

        val offlineOn = MinaOfflineAssistantEngine.parseSettingToggleCommand("Ativar modo offline")
        assertEquals(VoiceSettingTarget.OFFLINE_MODE, offlineOn?.target)
        assertEquals(true, offlineOn?.enable)

        val deepOn = MinaOfflineAssistantEngine.parseSettingToggleCommand("Ativar pensamento profundo")
        assertEquals(VoiceSettingTarget.THINKING_DEEP, deepOn?.target)
        assertEquals(true, deepOn?.enable)

        val ecoOn = MinaOfflineAssistantEngine.parseSettingToggleCommand("Ativar modo econômico")
        assertEquals(VoiceSettingTarget.ECONOMIC_MODE, ecoOn?.target)
        assertEquals(true, ecoOn?.enable)

        val jokesOff = MinaOfflineAssistantEngine.parseSettingToggleCommand("Desativar piadas")
        assertEquals(VoiceSettingTarget.TELL_JOKES, jokesOff?.target)
        assertEquals(false, jokesOff?.enable)
    }

    @Test
    fun parseSettingToggleCommand_doesNotHijackDeviceFlashlightOrVolume() {
        assertNull(MinaOfflineAssistantEngine.parseSettingToggleCommand("Liga a lanterna"))
        assertNull(MinaOfflineAssistantEngine.parseSettingToggleCommand("Aumenta o volume"))
    }

    @Test
    fun manualKnowledge_answersQuestionsAndDetectsHelpQueries() {
        assertTrue(MinaManualKnowledge.isHelpOrManualQuestion("Como ativo o Ei Mina?"))
        assertTrue(MinaManualKnowledge.isHelpOrManualQuestion("Abre o manual de comandos"))
        assertFalse(MinaManualKnowledge.isHelpOrManualQuestion("Boa noite, dorme bem!"))

        val wakeAnswer = MinaManualKnowledge.answerQuestion("Como ativar o Ei Mina?")
        assertEquals("wake_word", wakeAnswer.entry?.id)

        val docAnswer = MinaManualKnowledge.answerQuestion("Como enviar arquivo PDF e Word?")
        assertEquals("attachments_library", docAnswer.entry?.id)

        val filtered = MinaManualKnowledge.filterEntries("Comandos por Fala", "mãos livres")
        assertTrue(filtered.isNotEmpty())
    }
}
