package com.example.mina

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.mina.data.CustomOutfitRecord
import com.example.mina.data.LocalMinaStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MainActivityRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `home screen renders clean UI and start chat navigates`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_mina_menu_button").assertIsDisplayed()
        composeRule.onNodeWithTag("home_start_chat_button").assertIsDisplayed()
        composeRule.onNodeWithTag("home_start_chat_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_message_input").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_start_chat_button").assertIsDisplayed()
    }

    @Test
    fun `home menu is concise and settings separates personalization from system settings`() {
        composeRule.waitForIdle()

        // Home menu opens cleanly and navigates to Room & Memories
        composeRule.onNodeWithTag("home_mina_menu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_room_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("room_pet_button").assertIsDisplayed()
        composeRule.onNodeWithTag("room_close_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_mina_menu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_memories_tile").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Memórias ♡").assertIsDisplayed()
        composeRule.onNodeWithTag("memories_back_button").performClick()
        composeRule.waitForIdle()

        // Open Configurações -> Personalização tab (default)
        composeRule.onNodeWithTag("home_mina_menu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_settings_tile").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Configurações").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_tab_personalization").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_tab_system").assertIsDisplayed()

        // Navigate to Character from Personalização
        composeRule.onNodeWithTag("settings_character_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("character_apply_button").assertIsDisplayed()
        composeRule.onNodeWithTag("character_back_button").performClick()
        composeRule.waitForIdle()

        // Navigate to Personality from Personalização
        composeRule.onNodeWithTag("settings_personality_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Personalidade").assertIsDisplayed()
        composeRule.onNodeWithTag("personality_back_button").performClick()
        composeRule.waitForIdle()

        // Navigate to Album from Personalização
        composeRule.onNodeWithTag("settings_album_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("album_active_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("album_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("album_back_button").performClick()
        composeRule.waitForIdle()

        // Switch to Sistema tab and navigate to Modelos de IA
        composeRule.onNodeWithTag("settings_tab_system").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_ai_models_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Modelos de IA").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_models_back_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_start_chat_button").assertIsDisplayed()
    }

    @Test
    fun `updateCustomOutfitRecord updates metadata and switches outfit to scenario cleanly`() {
        val context = RuntimeEnvironment.getApplication()
        val store = LocalMinaStore(context)
        val original = CustomOutfitRecord(
            id = "custom_test_album_1",
            name = "Vestido Inicial",
            description = "Desc",
            category = "Casual",
            occasion = "Dia a Dia",
            imagePath = "/tmp/mina_album_test.jpg",
            isScenario = false,
            styleLevel = "Comportada"
        )
        store.addCustomOutfitRecord(original)
        assertEquals(original.id, store.getProfile().selectedOutfitId)

        val editedAsScenario = original.copy(
            name = "Pôr do Sol na Praia",
            occasion = "Praia",
            isScenario = true,
            styleLevel = "Leve"
        )
        store.updateCustomOutfitRecord(editedAsScenario)

        val saved = store.getCustomOutfits().first { it.id == original.id }
        assertEquals("Pôr do Sol na Praia", saved.name)
        assertEquals("/tmp/mina_album_test.jpg", saved.imagePath)
        assertEquals(true, saved.isScenario)
        assertEquals("loungewear_sakura", store.getProfile().selectedOutfitId)
        assertEquals(original.id, store.getSelectedScenarioId())

        val revertedToOutfit = saved.copy(isScenario = false)
        store.updateCustomOutfitRecord(revertedToOutfit)
        assertNull(store.getSelectedScenarioId())

        store.deleteCustomOutfitRecord(original.id)
    }

    @Test
    fun `chat screen displays assistant switcher and voice chat keeps mic button and scrollable reply visible`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_start_chat_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chat_mode_mina").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_mode_manu").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_mode_dual").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_mode_dual").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Vez: Manu").assertIsDisplayed()

        composeRule.onNodeWithTag("chat_voice_call_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("voice_reply_scroll_card").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_mic_button").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_mode_mina").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_mode_manu").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_mode_dual").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_hangup_button").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `manu panel opens from settings personalization tab and toggles dual mode`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_mina_menu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_settings_tile").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_manu_row").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("select_mina_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("select_manu_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("dual_mode_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("manu_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_start_chat_button").assertIsDisplayed()
    }

    @Test
    fun `home screen exposes direct Mina Manu Ambas switcher and editable character sheets persist`() {
        composeRule.waitForIdle()

        // Direct Home switcher pills must be visible right on HomeScreen
        composeRule.onNodeWithTag("home_mode_mina").assertIsDisplayed()
        composeRule.onNodeWithTag("home_mode_manu").assertIsDisplayed()
        composeRule.onNodeWithTag("home_mode_dual").assertIsDisplayed()
        composeRule.onNodeWithTag("home_edit_sheets_button").assertIsDisplayed()

        // Switch directly to Manu and then Ambas
        composeRule.onNodeWithTag("home_mode_manu").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_mode_dual").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Turnos alternados").assertIsDisplayed()

        // Open Character Sheets Editor straight from Home
        composeRule.onNodeWithTag("home_edit_sheets_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("manu_sheets_list").performScrollToNode(hasTestTag("sheet_tab_mina"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_tab_mina").assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_tab_manu").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("manu_sheets_list").performScrollToNode(hasTestTag("sheet_name_input"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_role_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_save_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_reset_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("manu_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_mode_mina").performClick()
        composeRule.waitForIdle()

        // Verify VirtualRoom also displays the assistant mode pills
        composeRule.onNodeWithTag("home_mina_menu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_room_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("room_mode_mina").assertIsDisplayed()
        composeRule.onNodeWithTag("room_mode_manu").assertIsDisplayed()
        composeRule.onNodeWithTag("room_mode_dual").assertIsDisplayed()
        composeRule.onNodeWithTag("room_close_button").performClick()
        composeRule.waitForIdle()

        // Verify LocalMinaStore persists and resets custom AssistantSheet edits cleanly
        val context = RuntimeEnvironment.getApplication()
        val store = LocalMinaStore(context)
        val updatedManu = store.sheetFor("manu").copy(
            roleTitle = "Engenheira de Software & Co-Assistente",
            personalitySummary = "Super prática e provocante."
        )
        store.saveAssistantSheet(updatedManu)
        assertEquals("Engenheira de Software & Co-Assistente", store.sheetFor("manu").roleTitle)
        assertEquals("Super prática e provocante.", store.sheetFor("manu").personalitySummary)

        store.resetAssistantSheet("manu")
        assertEquals("Colega de Apartamento & Co-Assistente", store.sheetFor("manu").roleTitle)

        // Verify offline engine gives Manu her own greeting & functional parity
        val offlineManu = com.example.mina.data.MinaOfflineAssistantEngine.execute(
            context = context,
            rawInput = "quem é você",
            profile = store.getProfile(),
            speakerRole = "manu",
            assistantSheets = store.getAssistantSheets()
        )
        assertTrue(offlineManu.replyText.contains("Manu"))
        assertTrue(offlineManu.replyText.contains("mesmas funções"))
    }
}

