package com.example.mina

import com.example.mina.data.CustomOutfitRecord
import com.example.mina.data.MinaCatalog
import com.example.mina.data.MinaShynessReactionHelper
import com.example.mina.data.UserProfile
import com.example.mina.data.prompts.MinaPromptModules
import com.example.mina.ui.screens.AlbumFilter
import com.example.mina.ui.screens.filterAlbumRecords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MinaShynessAndCustomOutfitsTest {

    @Test
    fun evaluateReaction_triggersStrongShynessForBoldModels() {
        val reaction = MinaShynessReactionHelper.evaluateReaction(
            outfitName = "Biquíni de Praia",
            styleLevel = "Ousada"
        )
        assertTrue(reaction.isShy)
        assertEquals("Envergonhada", reaction.suggestedExpression)
        assertTrue(reaction.blushIntensity >= 0.8f)
        assertTrue(reaction.message.contains("Biquíni de Praia"))
    }

    @Test
    fun evaluateReaction_infersLightAndBoldStylesFromOutfitMetadata() {
        assertEquals("Ousada", MinaShynessReactionHelper.inferStyleLevel("Look Biquíni Rosa", "", "Praia"))
        assertEquals("Leve", MinaShynessReactionHelper.inferStyleLevel("Pijama Lilás", "pijama confortável", "Dormir"))
        assertEquals("Comportada", MinaShynessReactionHelper.inferStyleLevel("Executiva Formal", "vestido elegante", "Trabalho"))
    }

    @Test
    fun evaluateReaction_isCalmForScenariosAndModestOutfits() {
        val modest = MinaShynessReactionHelper.evaluateReaction(
            outfitName = "Executiva Formal",
            styleLevel = "Comportada"
        )
        assertFalse(modest.isShy)
        assertEquals("Sorriso", modest.suggestedExpression)

        val scenario = MinaShynessReactionHelper.evaluateReaction(
            outfitName = "Praia ao Pôr do Sol",
            styleLevel = "Ousada",
            isScenario = true
        )
        assertFalse(scenario.isShy)
        assertTrue(scenario.message.contains("Praia ao Pôr do Sol"))
    }

    @Test
    fun outfitFor_resolvesCustomImageModelsById() {
        val customList = listOf(
            CustomOutfitRecord(
                id = "custom_abc12345",
                name = "Vestido de Verão",
                description = "Modelo leve feito por mim",
                category = "Casual",
                occasion = "Praia",
                imagePath = "/tmp/summer.jpg",
                isScenario = false,
                styleLevel = "Leve"
            )
        )
        val resolved = MinaCatalog.outfitFor("custom_abc12345", customList)
        assertEquals("Vestido de Verão", resolved.name)
        assertEquals("Casual", resolved.category)
        assertEquals("Praia", resolved.occasion)
    }

    @Test
    fun buildFullSystemInstruction_includesShynessReactionAndCustomScenario() {
        val customList = listOf(
            CustomOutfitRecord(
                id = "custom_beach1",
                name = "Traje de Verão",
                category = "Especial",
                occasion = "Praia",
                imagePath = "/tmp/beach.jpg",
                isScenario = false,
                styleLevel = "Ousada"
            ),
            CustomOutfitRecord(
                id = "custom_scene1",
                name = "Pôr do Sol Sakura",
                imagePath = "/tmp/scene.jpg",
                isScenario = true
            )
        )
        val prompt = MinaPromptModules.buildFullSystemInstruction(
            profile = UserProfile(
                selectedOutfitId = "custom_beach1",
                selectedOccasion = "Praia",
                selectedExpression = "Envergonhada"
            ),
            memories = emptyList(),
            customOutfits = customList,
            selectedScenarioId = "custom_scene1"
        )
        assertTrue(prompt.contains("Traje de Verão"))
        assertTrue(prompt.contains("Pôr do Sol Sakura"))
        assertTrue(prompt.contains("envergonhada"))
    }

    @Test
    fun filterAlbumRecords_filtersOutfitsScenariosAndShyModels() {
        val records = listOf(
            CustomOutfitRecord(id = "1", name = "Social", imagePath = "/1.jpg", isScenario = false, styleLevel = "Comportada"),
            CustomOutfitRecord(id = "2", name = "Praia", imagePath = "/2.jpg", isScenario = false, styleLevel = "Ousada"),
            CustomOutfitRecord(id = "3", name = "Pijama", imagePath = "/3.jpg", isScenario = false, styleLevel = "Leve"),
            CustomOutfitRecord(id = "4", name = "Quarto Sakura", imagePath = "/4.jpg", isScenario = true, styleLevel = "Ousada")
        )
        assertEquals(4, filterAlbumRecords(records, AlbumFilter.ALL).size)
        assertEquals(listOf("1", "2", "3"), filterAlbumRecords(records, AlbumFilter.OUTFITS).map { it.id })
        assertEquals(listOf("4"), filterAlbumRecords(records, AlbumFilter.SCENARIOS).map { it.id })
        assertEquals(listOf("2", "3"), filterAlbumRecords(records, AlbumFilter.SHY).map { it.id })
    }
}
