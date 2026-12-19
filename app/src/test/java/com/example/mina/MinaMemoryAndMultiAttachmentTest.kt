package com.example.mina

import com.example.mina.data.ChatMessage
import com.example.mina.data.DocumentAttachmentHelper
import com.example.mina.data.MemoryMoment
import com.example.mina.data.MinaMemoryExtractor
import com.example.mina.data.OpenAiCompatibleClient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MinaMemoryAndMultiAttachmentTest {

    @Test
    fun extractNewFacts_detectsNameBirthdayCityAndJob() {
        val nameFacts = MinaMemoryExtractor.extractNewFacts(
            userMessage = "Oi Mina, meu nome é Daniel!",
            existingMemories = emptyList()
        )
        assertEquals(1, nameFacts.size)
        assertEquals("Seu nome é Daniel", nameFacts.first().title)

        val birthdayFacts = MinaMemoryExtractor.extractNewFacts(
            userMessage = "Meu aniversário é dia 12/05.",
            existingMemories = emptyList()
        )
        assertEquals(1, birthdayFacts.size)
        assertEquals("Aniversário: 12/05", birthdayFacts.first().title)

        val cityAndJob = MinaMemoryExtractor.extractNewFacts(
            userMessage = "Eu moro em Curitiba e trabalho como engenheiro de software.",
            existingMemories = emptyList(),
            maxFactsPerMessage = 2
        )
        assertEquals(2, cityAndJob.size)
        assertTrue(cityAndJob.any { it.title == "Mora em Curitiba" })
        assertTrue(cityAndJob.any { it.title == "Trabalho: engenheiro de software" })
    }

    @Test
    fun extractNewFacts_detectsFavoritesPetsAndLikes() {
        val favFacts = MinaMemoryExtractor.extractNewFacts(
            userMessage = "Meu jogo favorito é Hollow Knight e tenho um gato chamado Thor.",
            existingMemories = emptyList(),
            maxFactsPerMessage = 2
        )
        assertEquals(2, favFacts.size)
        assertTrue(favFacts.any { it.title == "Jogo favorito: Hollow Knight" })
        assertTrue(favFacts.any { it.title == "Tem gato chamado(a) Thor" })

        val seriesFact = MinaMemoryExtractor.extractNewFacts(
            userMessage = "Minha série favorita é Dark",
            existingMemories = emptyList()
        )
        assertEquals(1, seriesFact.size)
        assertEquals("Série favorita: Dark", seriesFact.first().title)

        val loveFact = MinaMemoryExtractor.extractNewFacts(
            userMessage = "Eu amo café gelado de manhã",
            existingMemories = emptyList()
        )
        assertEquals(1, loveFact.size)
        assertEquals("Ama café gelado de manhã", loveFact.first().title)
    }

    @Test
    fun extractNewFacts_deduplicatesAndIgnoresGenericOrDocumentMessages() {
        val existing = listOf(
            MemoryMoment(id = "m1", title = "Mora em Curitiba", iconType = "star")
        )
        val duplicate = MinaMemoryExtractor.extractNewFacts(
            userMessage = "Como te falei, moro em Curitiba!",
            existingMemories = existing
        )
        assertTrue(duplicate.isEmpty())

        val generic = MinaMemoryExtractor.extractNewFacts(
            userMessage = "Eu amo você demais!",
            existingMemories = emptyList()
        )
        assertTrue(generic.isEmpty())

        val docMessage = MinaMemoryExtractor.extractNewFacts(
            userMessage = "📎 relatorio.pdf Meu nome é Teste",
            existingMemories = emptyList()
        )
        assertTrue(docMessage.isEmpty())
    }

    @Test
    fun extractNewFacts_respectsMaxFactsPerMessageAndLengthClamp() {
        val many = MinaMemoryExtractor.extractNewFacts(
            userMessage = "Meu nome é Lucas, moro em Recife, trabalho como designer e estudo Kotlin.",
            existingMemories = emptyList(),
            maxFactsPerMessage = 2
        )
        assertEquals(2, many.size)

        val longFact = MinaMemoryExtractor.extractNewFacts(
            userMessage = "Eu gosto de " + "programar aplicativos Android ".repeat(6),
            existingMemories = emptyList()
        )
        assertTrue(longFact.isEmpty() || longFact.first().title.length <= 110)
    }

    @Test
    fun buildRequestJson_includesMultipleImageUrlBlocks() {
        val jsonText = OpenAiCompatibleClient.buildRequestJson(
            modelId = "google/gemini-2.5-flash",
            systemInstruction = "Você é Mina.",
            historyMessages = listOf(
                ChatMessage(id = "1", sender = "user", text = "Oi")
            ),
            userMessage = "Analise essas três imagens.",
            maxTokens = 256,
            imageBase64Jpeg = "IMG_PRIMARY",
            additionalImagesBase64Jpeg = listOf("IMG_SECOND", "   ", "IMG_THIRD")
        )

        val root = Json.parseToJsonElement(jsonText).jsonObject
        val messages = root["messages"]!!.jsonArray
        val lastContent = messages.last().jsonObject["content"]!!.jsonArray

        val imageUrls = lastContent
            .map { it.jsonObject }
            .filter { it["type"]?.jsonPrimitive?.content == "image_url" }
            .map { it["image_url"]!!.jsonObject["url"]!!.jsonPrimitive.content }

        assertEquals(
            listOf(
                "data:image/jpeg;base64,IMG_PRIMARY",
                "data:image/jpeg;base64,IMG_SECOND",
                "data:image/jpeg;base64,IMG_THIRD"
            ),
            imageUrls
        )
    }

    @Test
    fun documentLimits_allowFiveAttachmentsAndFivePdfPages() {
        assertEquals(5, DocumentAttachmentHelper.MAX_ATTACHMENTS_PER_MESSAGE)
        assertEquals(5, DocumentAttachmentHelper.MAX_PDF_RENDER_PAGES)
    }
}
