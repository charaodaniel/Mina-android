package com.example.mina

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.mina.data.MinaOfflineAssistantEngine
import com.example.mina.data.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MinaOfflineAssistantEngineTest {

    private lateinit var context: Context
    private val testProfile = UserProfile(userNickname = "Meu amor")

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `detects volume and device commands accurately`() {
        assertTrue(MinaOfflineAssistantEngine.isDeviceOrOfflineCommand("aumenta o volume"))
        assertTrue(MinaOfflineAssistantEngine.isDeviceOrOfflineCommand("baixa o volume"))
        assertTrue(MinaOfflineAssistantEngine.isDeviceOrOfflineCommand("abre o whatsapp"))
        assertTrue(MinaOfflineAssistantEngine.isDeviceOrOfflineCommand("previsão do tempo"))
        assertTrue(MinaOfflineAssistantEngine.isDeviceOrOfflineCommand("pesquisa sobre bolo de chocolate"))
    }

    @Test
    fun `executes volume commands with mina voice`() {
        val upResult = MinaOfflineAssistantEngine.execute(context, "aumenta o volume", testProfile)
        assertEquals("VOLUME_UP", upResult.executedAction)
        assertTrue(upResult.replyText.contains("Aumentei o volume"))

        val downResult = MinaOfflineAssistantEngine.execute(context, "diminui o volume", testProfile)
        assertEquals("VOLUME_DOWN", downResult.executedAction)
        assertTrue(downResult.replyText.contains("Abaixei o volume"))

        val muteResult = MinaOfflineAssistantEngine.execute(context, "mudo", testProfile)
        assertEquals("VOLUME_MUTE", muteResult.executedAction)
        assertTrue(muteResult.replyText.contains("silenciei o som"))
    }

    @Test
    fun `executes weather query and creates web search intent`() {
        val result = MinaOfflineAssistantEngine.execute(context, "previsão do tempo", testProfile)
        assertEquals("WEATHER", result.executedAction)
        assertNotNull(result.openIntent)
        assertTrue(result.replyText.contains("previsão do tempo"))
    }

    @Test
    fun `executes web search with extracted query`() {
        val result = MinaOfflineAssistantEngine.execute(context, "pesquisa sobre tecnologia no brasil", testProfile)
        assertEquals("SEARCH", result.executedAction)
        assertNotNull(result.openIntent)
        assertTrue(result.replyText.contains("tecnologia no brasil"))
    }

    @Test
    fun `executes open app command for known apps`() {
        val result = MinaOfflineAssistantEngine.execute(context, "abre as configurações", testProfile)
        assertEquals("OPEN_APP_Configurações", result.executedAction)
        assertNotNull(result.openIntent)
        assertTrue(result.replyText.contains("Configurações"))
    }

    @Test
    fun `handles offline photo reception`() {
        val result = MinaOfflineAssistantEngine.execute(context, "olha essa foto", testProfile, hasAttachedImage = true)
        assertEquals("FOTO_OFFLINE", result.executedAction)
        assertTrue(result.replyText.contains("Olhei a sua imagem/tela"))
    }

    @Test
    fun `answers offline companion questions with personality`() {
        val whoResult = MinaOfflineAssistantEngine.execute(context, "quem é você?", testProfile)
        assertTrue(whoResult.replyText.contains("Eu sou a Mina"))

        val whatResult = MinaOfflineAssistantEngine.execute(context, "o que você pode fazer offline?", testProfile)
        assertTrue(whatResult.replyText.contains("volume") || whatResult.replyText.contains("aplicativos"))
    }
}
