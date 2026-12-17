package com.example.mina

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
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
    fun `mina collapsible menu opens and navigates to character room memories and settings`() {
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_mina_menu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_character_tile").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("character_apply_button").assertIsDisplayed()
        composeRule.onNodeWithTag("character_back_button").performClick()
        composeRule.waitForIdle()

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

        composeRule.onNodeWithTag("home_mina_menu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_personality_tile").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Personalidade").assertIsDisplayed()
        composeRule.onNodeWithTag("personality_back_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_mina_menu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_ai_models_tile").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Modelos de IA").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_models_back_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_mina_menu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_settings_tile").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Configurações").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_start_chat_button").assertIsDisplayed()
    }
}
