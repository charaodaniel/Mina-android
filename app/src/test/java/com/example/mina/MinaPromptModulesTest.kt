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
    }
}
