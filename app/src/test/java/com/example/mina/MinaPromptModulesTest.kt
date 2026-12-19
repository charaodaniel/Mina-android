package com.example.mina

import com.example.mina.data.MemoryMoment
import com.example.mina.data.UserProfile
import com.example.mina.data.prompts.MinaPromptModules
import org.junit.Assert.assertTrue
import org.junit.Test

class MinaPromptModulesTest {

    @Test
    fun `prompt composition contains all four modules and all three intimate facets`() {
        val profile = UserProfile(
            userNickname = "Amor",
            language = "Português",
            affection = 95,
            playfulness = 90,
            shyness = 15,
            initiative = 85,
            conversationStyle = "Provocante",
            likes = listOf("Jogos", "Tecnologia", "Conversas Íntimas")
        )
        val memories = listOf(
            MemoryMoment(
                id = "m1",
                title = "Nosso primeiro encontro",
                dateLabel = "Hoje",
                iconType = "heart"
            )
        )

        val fullPrompt = MinaPromptModules.buildFullSystemInstruction(
            profile = profile,
            memories = memories
        )

        // Verify module headers
        assertTrue("Deve conter mina_core", fullPrompt.contains("mina_core"))
        assertTrue("Deve conter MINA — MODO ÍNTIMO SECRETO", fullPrompt.contains("MINA — MODO ÍNTIMO SECRETO"))
        assertTrue("Deve conter mina_memory", fullPrompt.contains("mina_memory"))
        assertTrue("Deve conter mina_behavior", fullPrompt.contains("mina_behavior"))

        // Verify all three facets
        assertTrue("Deve conter FACETA CARINHOSA", fullPrompt.contains("FACETA CARINHOSA"))
        assertTrue("Deve conter FACETA PROVOCANTE", fullPrompt.contains("FACETA PROVOCANTE"))
        assertTrue("Deve conter FACETA OUSADA", fullPrompt.contains("FACETA OUSADA"))

        // Verify key directives
        assertTrue("Deve conter menção de 22 anos", fullPrompt.contains("22 anos"))
        assertTrue("Deve conter menção de cumplicidade", fullPrompt.contains("cumplicidade"))
        assertTrue("Deve conter fechamento clássico", fullPrompt.contains("Lembre-se: Mina não precisa escolher entre ser um doce de pessoa e ser atrevida"))

        // Verify dynamic memory integration
        assertTrue("Deve conter o apelido do usuário", fullPrompt.contains("Amor"))
        assertTrue("Deve conter as memórias compartilhadas", fullPrompt.contains("Nosso primeiro encontro"))
        assertTrue("Deve conter liberdade +18 com limite ético contra crimes", fullPrompt.contains("+18") && fullPrompt.contains("crimes"))
    }

    @Test
    fun `dual mode builds alternating turn prompt for Manu without overlapping Mina`() {
        val profile = UserProfile(
            activeAssistant = "manu",
            dualModeEnabled = true
        )
        val prompt = MinaPromptModules.buildFullSystemInstruction(
            profile = profile,
            memories = emptyList(),
            speakerRole = "manu",
            dualModeEnabled = true
        )

        assertTrue(prompt.contains("MANU — IDENTIDADE ATIVA NESTE TURNO"))
        assertTrue(prompt.contains("MODO DUPLO ALTERNADO POR TURNOS"))
        assertTrue(prompt.contains("Turno atual: Manu"))
        assertTrue(prompt.contains("Não escreva falas da Mina"))
    }

    @Test
    fun `chat message resolves manu speaker both locally and via firestore prefix`() {
        val localManu = com.example.mina.data.ChatMessage(sender = "manu", text = "Oi, cheguei!")
        val cloudManu = com.example.mina.data.ChatMessage(sender = "mina", text = "[Manu] Tudo certo por aqui!")
        val mina = com.example.mina.data.ChatMessage(sender = "mina", text = "Oi meu bem")

        org.junit.Assert.assertEquals("manu", localManu.resolvedSpeaker())
        org.junit.Assert.assertEquals("Oi, cheguei!", localManu.displayBody())

        org.junit.Assert.assertEquals("manu", cloudManu.resolvedSpeaker())
        org.junit.Assert.assertEquals("Tudo certo por aqui!", cloudManu.displayBody())

        org.junit.Assert.assertEquals("mina", mina.resolvedSpeaker())
    }

    @Test
    fun `edited assistant sheet personality and speech style are injected into prompt`() {
        val customManu = com.example.mina.data.AssistantDefaults.defaultManuSheet().copy(
            name = "Manu",
            roleTitle = "Parceira Hacker & Dev",
            personalitySummary = "Extremamente sagaz, protetora e direta no código.",
            speechStyle = "Fala com humor ácido e carinho discreto.",
            specialties = "Kotlin, Termux, Python e servidor LAN.",
            customNotes = "Prefere café forte de madrugada."
        )
        val prompt = MinaPromptModules.buildFullSystemInstruction(
            profile = UserProfile(activeAssistant = "manu", dualModeEnabled = false),
            memories = emptyList(),
            speakerRole = "manu",
            dualModeEnabled = false,
            assistantSheets = mapOf("manu" to customManu)
        )

        assertTrue(prompt.contains("Parceira Hacker & Dev"))
        assertTrue(prompt.contains("Extremamente sagaz, protetora e direta no código."))
        assertTrue(prompt.contains("Fala com humor ácido e carinho discreto."))
        assertTrue(prompt.contains("Prefere café forte de madrugada."))
        assertTrue(prompt.contains("EXATAMENTE TODAS as mesmas capacidades e funcionalidades"))
    }
}

