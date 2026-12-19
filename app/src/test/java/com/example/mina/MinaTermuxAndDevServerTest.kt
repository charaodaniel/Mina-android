package com.example.mina

import com.example.mina.data.ChatMessage
import com.example.mina.data.DevStack
import com.example.mina.data.MinaDevWorkspace
import com.example.mina.data.MinaLocalDevServer
import com.example.mina.data.MinaOfflineAssistantEngine
import com.example.mina.data.TermuxBridge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.io.path.createTempDirectory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MinaTermuxAndDevServerTest {

    @Test
    fun scaffoldProject_createsAllStacksAndGuardsPathTraversal() {
        val tempRoot = createTempDirectory("mina_dev_test").toFile()
        try {
            DevStack.entries.forEach { stack ->
                val (record, files) = MinaDevWorkspace.scaffoldProject(
                    baseRootDir = tempRoot,
                    name = "Teste ${stack.badge}",
                    stack = stack,
                    port = 8900
                )
                assertTrue(files.isNotEmpty())
                assertTrue(File(record.localDirPath).exists())
                val firstFile = record.files.first().relativePath
                assertTrue(MinaDevWorkspace.readSingleFile(record, firstFile).isNotBlank())

                val updated = MinaDevWorkspace.saveSingleFile(record, "custom/note.txt", "hello mina")
                assertEquals("hello mina", MinaDevWorkspace.readSingleFile(updated, "custom/note.txt"))
                assertNull(MinaDevWorkspace.resolveSafeFile(File(record.localDirPath), "../../etc/passwd"))
            }
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun extractProjectDirective_parsesAndStripsAiProjectJson() {
        val reply = """
            Criei um site especial para você! ♡
            [MINA_DEV_PROJECT]
            {
              "name": "Portfolio Sakura",
              "stack": "WEB_STATIC",
              "port": 8810,
              "files": [
                {"path": "index.html", "content": "<h1>Oi Mina</h1>"},
                {"path": "style.css", "content": "body { color: pink; }"}
              ]
            }
            [/MINA_DEV_PROJECT]
        """.trimIndent()

        val parsed = MinaDevWorkspace.extractProjectDirective(reply)
        assertNotNull(parsed)
        assertEquals("Portfolio Sakura", parsed!!.name)
        assertEquals(DevStack.WEB_STATIC, parsed.stack)
        assertEquals(8810, parsed.port)
        assertEquals("<h1>Oi Mina</h1>", parsed.files["index.html"])

        val clean = MinaDevWorkspace.stripProjectDirective(reply)
        assertEquals("Criei um site especial para você! ♡", clean)
    }

    @Test
    fun termuxBridge_generatesExpectedSyncAndServerCommands() {
        val tempRoot = createTempDirectory("mina_termux_cmd").toFile()
        try {
            val (pyProj, files) = MinaDevWorkspace.scaffoldProject(tempRoot, "Py App", DevStack.PYTHON, 8822)
            val syncCmd = TermuxBridge.buildSyncProjectCommand(pyProj, files)
            assertTrue(syncCmd.contains("mkdir -p"))
            assertTrue(syncCmd.contains("base64 -d"))
            assertTrue(syncCmd.contains("server.py"))

            assertTrue(TermuxBridge.buildStartServerCommand(pyProj).contains("python3 server.py 8822"))
            assertTrue(TermuxBridge.buildStopServerCommand(8822).contains("8822"))

            val (nodeProj, _) = MinaDevWorkspace.scaffoldProject(tempRoot, "Node App", DevStack.NODE, 8833)
            assertTrue(TermuxBridge.buildStartServerCommand(nodeProj).contains("node server.js 8833"))

            val (staticProj, _) = MinaDevWorkspace.scaffoldProject(tempRoot, "Static App", DevStack.WEB_STATIC, 8844)
            assertTrue(TermuxBridge.buildStartServerCommand(staticProj).contains("http.server 8844 --bind 0.0.0.0"))
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun localDevServer_servesWebChatAndHandlesApiChatAndBlocksTraversal() {
        val tempRoot = createTempDirectory("mina_http_srv").toFile()
        val server = MinaLocalDevServer()
        try {
            val (project, _) = MinaDevWorkspace.scaffoldProject(
                baseRootDir = tempRoot,
                name = "Chat Web Test",
                stack = DevStack.WEB_CHAT,
                port = 18765
            )
            val messages = mutableListOf(
                ChatMessage(id = "1", userId = "local", sender = "mina", text = "Oi do servidor!", timeLabel = "10:00")
            )

            val status = server.start(
                project = project,
                getMessages = { messages.toList() },
                onWebChatMessage = { userText ->
                    messages.add(ChatMessage("2", "local", "user", userText, "10:01"))
                    val reply = "Eco da Mina: $userText"
                    messages.add(ChatMessage("3", "local", "mina", reply, "10:01"))
                    reply
                }
            )
            assertTrue("Server failed to start: ${status.errorMessage}", status.isRunning)

            // 1. GET /
            val homeConn = (URL("${status.url}/").openConnection() as HttpURLConnection)
            assertEquals(200, homeConn.responseCode)
            assertEquals("true", homeConn.getHeaderField("Access-Control-Allow-Private-Network"))
            val homeHtml = homeConn.inputStream.bufferedReader().readText()
            assertTrue(homeHtml.contains("Chat Web Test"))
            homeConn.disconnect()

            // 2. GET /api/health
            val healthConn = (URL("${status.url}/api/health").openConnection() as HttpURLConnection)
            assertEquals(200, healthConn.responseCode)
            val healthJson = healthConn.inputStream.bufferedReader().readText()
            assertTrue(healthJson.contains("\"ok\":true"))
            assertTrue(healthJson.contains("\"bind\":\"0.0.0.0\""))
            assertTrue(healthJson.contains("\"lanUrls\""))
            healthConn.disconnect()

            // 3. POST /api/chat
            val postConn = (URL("${status.url}/api/chat").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                outputStream.use { it.write("""{"message":"Tudo bem Mina?"}""".toByteArray(Charsets.UTF_8)) }
            }
            assertEquals(200, postConn.responseCode)
            val postJson = postConn.inputStream.bufferedReader().readText()
            assertTrue(postJson.contains("Eco da Mina: Tudo bem Mina?"))
            postConn.disconnect()

            // 4. Traversal blocked
            val traversalConn = (URL("${status.url}/../secret.txt").openConnection() as HttpURLConnection)
            assertEquals(403, traversalConn.responseCode)
            traversalConn.disconnect()
        } finally {
            server.stop(silent = true)
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun offlineEngine_detectsDevAndWebChatIntents() {
        assertEquals(
            "DEV_CREATE_WEB_CHAT",
            MinaOfflineAssistantEngine.parseDevIntent("Mina, cria um chat web através de um servidor localmente")
        )
        assertEquals(
            "DEV_STOP_SERVER",
            MinaOfflineAssistantEngine.parseDevIntent("parar servidor local")
        )
        assertEquals(
            "DEV_OPEN_TERMUX",
            MinaOfflineAssistantEngine.parseDevIntent("abre o termux")
        )
        assertEquals(
            "DEV_CREATE_PROJECT:PYTHON",
            MinaOfflineAssistantEngine.parseDevIntent("cria um projeto python")
        )
        assertEquals(
            "DEV_CREATE_PROJECT:NODE",
            MinaOfflineAssistantEngine.parseDevIntent("cria um projeto node")
        )
    }
}
