package com.example.mina.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.net.BindException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DevServerStatus(
    val isRunning: Boolean = false,
    val port: Int = 8765,
    val url: String = "",
    val primaryLanUrl: String = "",
    val lanUrls: List<String> = emptyList(),
    val projectId: String? = null,
    val projectName: String = "",
    val stack: DevStack? = null,
    val logs: List<String> = emptyList(),
    val errorMessage: String? = null
)

@Serializable
data class WebChatMessageDto(
    val id: String,
    val sender: String,
    val text: String,
    val timeLabel: String
)

class MinaLocalDevServer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _statusFlow = MutableStateFlow(DevServerStatus())
    val statusFlow: StateFlow<DevServerStatus> = _statusFlow.asStateFlow()

    @Volatile
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    private fun logLine(entry: String) {
        val stamp = SimpleDateFormat("HH:mm:ss", Locale("pt", "BR")).format(Date())
        val line = "[$stamp] $entry"
        val current = _statusFlow.value.logs
        _statusFlow.value = _statusFlow.value.copy(logs = (current + line).takeLast(30))
    }

    fun start(
        project: DevProjectRecord,
        getMessages: () -> List<ChatMessage>,
        onWebChatMessage: suspend (String) -> String
    ): DevServerStatus {
        stop(silent = true)

        val preferredPort = project.port.coerceIn(1024, 65535)
        var boundSocket: ServerSocket? = null
        var boundPort = preferredPort
        val wildcardBind = InetAddress.getByName("0.0.0.0")

        for (candidate in preferredPort..(preferredPort + 20).coerceAtMost(65535)) {
            try {
                boundSocket = ServerSocket(candidate, 50, wildcardBind).apply {
                    reuseAddress = true
                }
                boundPort = candidate
                break
            } catch (_: BindException) {
                // Try next port
            } catch (e: Exception) {
                val fail = DevServerStatus(
                    isRunning = false,
                    port = preferredPort,
                    errorMessage = e.localizedMessage ?: "Falha ao abrir porta na rede local."
                )
                _statusFlow.value = fail
                return fail
            }
        }

        val socket = boundSocket ?: run {
            val fail = DevServerStatus(
                isRunning = false,
                port = preferredPort,
                errorMessage = "Nenhuma porta disponível entre $preferredPort e ${preferredPort + 20}."
            )
            _statusFlow.value = fail
            return fail
        }

        serverSocket = socket
        val url = "http://127.0.0.1:$boundPort"
        val lanIps = detectLocalIpv4Addresses()
        val lanUrls = lanIps.map { "http://$it:$boundPort" }
        val primaryLanUrl = lanUrls.firstOrNull().orEmpty()

        val initialLogs = buildList {
            add("[Server] ${project.name} (${project.stack.label}) escutando em 0.0.0.0:$boundPort")
            if (primaryLanUrl.isNotBlank()) {
                add("[Rede Local] Acesse de outros dispositivos em $primaryLanUrl")
            } else {
                add("[Local] Nenhum IP Wi-Fi/LAN detectado; usando $url")
            }
        }

        val startedStatus = DevServerStatus(
            isRunning = true,
            port = boundPort,
            url = url,
            primaryLanUrl = primaryLanUrl,
            lanUrls = lanUrls,
            projectId = project.id,
            projectName = project.name,
            stack = project.stack,
            logs = initialLogs,
            errorMessage = null
        )
        _statusFlow.value = startedStatus

        acceptJob = scope.launch {
            while (isActive && !socket.isClosed) {
                try {
                    val client = socket.accept()
                    launch {
                        handleClient(
                            client = client,
                            project = project,
                            port = boundPort,
                            getMessages = getMessages,
                            onWebChatMessage = onWebChatMessage
                        )
                    }
                } catch (_: Exception) {
                    if (!socket.isClosed) {
                        logLine("Conexão encerrada")
                    }
                    break
                }
            }
        }

        return startedStatus
    }

    fun refreshLanAddresses() {
        val current = _statusFlow.value
        if (!current.isRunning) return
        val lanUrls = detectLocalIpv4Addresses().map { "http://$it:${current.port}" }
        _statusFlow.value = current.copy(
            lanUrls = lanUrls,
            primaryLanUrl = lanUrls.firstOrNull().orEmpty()
        )
    }

    fun stop(silent: Boolean = false) {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        if (!silent) {
            val prevLogs = _statusFlow.value.logs
            _statusFlow.value = DevServerStatus(
                isRunning = false,
                port = _statusFlow.value.port,
                logs = (prevLogs + "[Server] Parado pelo usuário").takeLast(30)
            )
        } else {
            _statusFlow.value = DevServerStatus(port = _statusFlow.value.port)
        }
    }

    private fun handleClient(
        client: Socket,
        project: DevProjectRecord,
        port: Int,
        getMessages: () -> List<ChatMessage>,
        onWebChatMessage: suspend (String) -> String
    ) {
        client.use { sock ->
            sock.soTimeout = 15_000
            val remoteIp = sock.inetAddress?.hostAddress.orEmpty()
            val input = BufferedInputStream(sock.getInputStream())
            val output = sock.getOutputStream()

            val headerBytes = readHeadersBytes(input) ?: return
            val headerText = String(headerBytes, Charsets.UTF_8)
            val lines = headerText.split("\r\n")
            if (lines.isEmpty()) return

            val requestParts = lines.first().split(" ")
            if (requestParts.size < 2) return
            val method = requestParts[0].uppercase(Locale.ROOT)
            val rawTarget = requestParts[1]
            val urlPath = rawTarget.substringBefore('?')

            var contentLength = 0
            for (line in lines.drop(1)) {
                val colon = line.indexOf(':')
                if (colon > 0) {
                    val key = line.substring(0, colon).trim().lowercase(Locale.ROOT)
                    if (key == "content-length") {
                        contentLength = line.substring(colon + 1).trim().toIntOrNull() ?: 0
                    }
                }
            }

            val bodyBytes = if (contentLength > 0) {
                val maxBody = contentLength.coerceAtMost(256 * 1024)
                val buf = ByteArray(maxBody)
                var readTotal = 0
                while (readTotal < maxBody) {
                    val r = input.read(buf, readTotal, maxBody - readTotal)
                    if (r <= 0) break
                    readTotal += r
                }
                buf.copyOf(readTotal)
            } else {
                ByteArray(0)
            }

            val clientTag = if (remoteIp.isNotBlank() && remoteIp != "127.0.0.1") " ($remoteIp)" else ""
            logLine("$method $urlPath$clientTag")

            if (method == "OPTIONS") {
                writeHttpResponse(
                    output = output,
                    status = "204 No Content",
                    contentType = "text/plain; charset=utf-8",
                    body = ByteArray(0)
                )
                return
            }

            if (method == "GET" && urlPath == "/api/health") {
                val lanUrlsJson = json.encodeToString(_statusFlow.value.lanUrls)
                val healthJson = """{"ok":true,"app":"Mina Local Dev Server","bind":"0.0.0.0","project":${json.encodeToString(project.name)},"stack":${json.encodeToString(project.stack.label)},"port":$port,"lanUrls":$lanUrlsJson}"""
                writeHttpResponse(
                    output = output,
                    status = "200 OK",
                    contentType = "application/json; charset=utf-8",
                    body = healthJson.toByteArray(Charsets.UTF_8)
                )
                return
            }

            if (method == "GET" && urlPath == "/api/messages") {
                val dtos = getMessages().takeLast(60).map {
                    WebChatMessageDto(id = it.id, sender = it.sender, text = it.text, timeLabel = it.timeLabel)
                }
                writeHttpResponse(
                    output = output,
                    status = "200 OK",
                    contentType = "application/json; charset=utf-8",
                    body = json.encodeToString(dtos).toByteArray(Charsets.UTF_8)
                )
                return
            }

            if (method == "POST" && urlPath == "/api/upload") {
                val bodyStr = String(bodyBytes, Charsets.UTF_8)
                val obj = runCatching { json.parseToJsonElement(bodyStr).jsonObject }.getOrNull()
                val name = obj?.get("name")?.jsonPrimitive?.content ?: "arquivo"
                val mime = obj?.get("mime")?.jsonPrimitive?.content.orEmpty()
                val base64Data = obj?.get("data")?.jsonPrimitive?.content.orEmpty()

                if (base64Data.isBlank()) {
                    writeHttpResponse(
                        output = output,
                        status = "400 Bad Request",
                        contentType = "application/json; charset=utf-8",
                        body = """{"error":"Dados do arquivo vazios"}""".toByteArray(Charsets.UTF_8)
                    )
                    return
                }

                val decodedBytes = runCatching { android.util.Base64.decode(base64Data, android.util.Base64.DEFAULT) }.getOrNull()
                if (decodedBytes == null || decodedBytes.isEmpty()) {
                    writeHttpResponse(
                        output = output,
                        status = "400 Bad Request",
                        contentType = "application/json; charset=utf-8",
                        body = """{"error":"Falha ao decodificar base64"}""".toByteArray(Charsets.UTF_8)
                    )
                    return
                }

                val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                val kind = DocumentAttachmentHelper.detectKind(mime, ext)
                val tempFile = File.createTempFile("upload_", ".$ext")
                var extractedText: String? = null
                try {
                    tempFile.writeBytes(decodedBytes)
                    extractedText = when (kind) {
                        AttachmentKind.TEXT, AttachmentKind.CSV -> tempFile.readText(Charsets.UTF_8)
                        AttachmentKind.WORD -> runCatching {
                            if (ext == "docx") DocumentAttachmentHelper.extractDocxText(FileInputStream(tempFile))
                            else String(decodedBytes, Charsets.UTF_8)
                        }.getOrNull()
                        AttachmentKind.PDF -> "PDF enviado (${decodedBytes.size / 1024} KB). Analise visual e textual solicitada."
                        AttachmentKind.IMAGE -> "Imagem enviada (${decodedBytes.size / 1024} KB)."
                    }
                } finally {
                    runCatching { tempFile.delete() }
                }

                val resp = buildString {
                    append("""{"ok":true,"attachment":{""")
                    append(""""name":${json.encodeToString(name)},""")
                    append(""""kind":${json.encodeToString(kind.label)},""")
                    append(""""size":${decodedBytes.size},""")
                    append(""""extractedText":${json.encodeToString(extractedText.orEmpty())}""")
                    append("}}")
                }
                writeHttpResponse(
                    output = output,
                    status = "200 OK",
                    contentType = "application/json; charset=utf-8",
                    body = resp.toByteArray(Charsets.UTF_8)
                )
                return
            }

            if (method == "POST" && urlPath == "/api/chat") {
                val bodyStr = String(bodyBytes, Charsets.UTF_8)
                val rootObj = runCatching { json.parseToJsonElement(bodyStr).jsonObject }.getOrNull()
                val userMsg = rootObj?.get("message")?.jsonPrimitive?.content.orEmpty()
                val attachObj = rootObj?.get("attachment")?.jsonObject

                val attachName = attachObj?.get("name")?.jsonPrimitive?.content.orEmpty()
                val attachKind = attachObj?.get("kind")?.jsonPrimitive?.content.orEmpty()
                val attachText = attachObj?.get("extractedText")?.jsonPrimitive?.content.orEmpty()

                val fullMessage = buildString {
                    append(userMsg.trim())
                    if (attachName.isNotBlank()) {
                        append("\n\n[Anexo no Chat Web: $attachName ($attachKind)]")
                        if (attachText.isNotBlank()) {
                            append("\n\"\"\"\n${attachText.take(4000)}\n\"\"\"")
                        }
                    }
                }

                if (fullMessage.isBlank()) {
                    writeHttpResponse(
                        output = output,
                        status = "400 Bad Request",
                        contentType = "application/json; charset=utf-8",
                        body = """{"error":"Mensagem vazia"}""".toByteArray(Charsets.UTF_8)
                    )
                    return
                }

                val reply = runBlocking {
                    onWebChatMessage(fullMessage.trim())
                }
                val dtos = getMessages().takeLast(60).map {
                    WebChatMessageDto(id = it.id, sender = it.sender, text = it.text, timeLabel = it.timeLabel)
                }
                val responseJson = buildString {
                    append("""{"reply":""")
                    append(json.encodeToString(reply))
                    append(""","messages":""")
                    append(json.encodeToString(dtos))
                    append("}")
                }
                writeHttpResponse(
                    output = output,
                    status = "200 OK",
                    contentType = "application/json; charset=utf-8",
                    body = responseJson.toByteArray(Charsets.UTF_8)
                )
                return
            }

            // Static file resolution with path traversal protection
            val decodedRel = runCatching { URLDecoder.decode(urlPath, "UTF-8") }
                .getOrDefault(urlPath)
                .trimStart('/')
                .ifBlank { "index.html" }

            if (decodedRel.contains("..")) {
                writeHttpResponse(
                    output = output,
                    status = "403 Forbidden",
                    contentType = "text/plain; charset=utf-8",
                    body = "Forbidden".toByteArray(Charsets.UTF_8)
                )
                return
            }

            val projectDir = File(project.localDirPath)
            val resolvedFile = resolveServeCandidate(projectDir, decodedRel)
            if (resolvedFile != null && resolvedFile.isFile) {
                val contentBytes = resolvedFile.readBytes()
                writeHttpResponse(
                    output = output,
                    status = "200 OK",
                    contentType = mimeTypeFor(resolvedFile.name),
                    body = contentBytes
                )
            } else {
                writeHttpResponse(
                    output = output,
                    status = "404 Not Found",
                    contentType = "text/html; charset=utf-8",
                    body = "<h1>404 - Arquivo não encontrado</h1><p>$decodedRel</p>".toByteArray(Charsets.UTF_8)
                )
            }
        }
    }

    private fun resolveServeCandidate(projectDir: File, relPath: String): File? {
        val candidates = buildList {
            add(relPath)
            if (relPath == "index.html") {
                add("templates/index.html")
                add("public/index.html")
            } else {
                add("public/$relPath")
            }
        }
        for (candidate in candidates) {
            val file = MinaDevWorkspace.resolveSafeFile(projectDir, candidate)
            if (file != null && file.isFile) return file
        }
        return null
    }

    private fun readHeadersBytes(input: BufferedInputStream): ByteArray? {
        val buffer = java.io.ByteArrayOutputStream()
        var matched = 0
        while (buffer.size() < 16_384) {
            val b = input.read()
            if (b == -1) break
            buffer.write(b)
            when (matched) {
                0 -> matched = if (b == '\r'.code) 1 else 0
                1 -> matched = if (b == '\n'.code) 2 else if (b == '\r'.code) 1 else 0
                2 -> matched = if (b == '\r'.code) 3 else 0
                3 -> {
                    if (b == '\n'.code) return buffer.toByteArray()
                    matched = if (b == '\r'.code) 1 else 0
                }
            }
        }
        return if (buffer.size() > 0) buffer.toByteArray() else null
    }

    private fun writeHttpResponse(
        output: java.io.OutputStream,
        status: String,
        contentType: String,
        body: ByteArray
    ) {
        val header = buildString {
            append("HTTP/1.1 $status\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${body.size}\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n")
            append("Access-Control-Allow-Headers: Content-Type\r\n")
            append("Access-Control-Allow-Private-Network: true\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(header.toByteArray(Charsets.US_ASCII))
        if (body.isNotEmpty()) output.write(body)
        output.flush()
    }

    private fun mimeTypeFor(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
        "html", "htm" -> "text/html; charset=utf-8"
        "css" -> "text/css; charset=utf-8"
        "js", "mjs" -> "application/javascript; charset=utf-8"
        "json" -> "application/json; charset=utf-8"
        "svg" -> "image/svg+xml"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "md", "py", "txt" -> "text/plain; charset=utf-8"
        else -> "application/octet-stream"
    }

    companion object {
        fun detectLocalIpv4Addresses(): List<String> = runCatching {
            val found = mutableListOf<Pair<Int, String>>()
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                val ifaceName = iface.name.lowercase(Locale.ROOT)
                val basePriority = when {
                    ifaceName.startsWith("wlan") || ifaceName.startsWith("ap") -> 0
                    ifaceName.startsWith("eth") || ifaceName.startsWith("en") -> 1
                    else -> 2
                }
                for (addr in iface.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        val ip = addr.hostAddress.orEmpty()
                        if (ip.isNotBlank()) {
                            val ipBonus = when {
                                ip.startsWith("192.168.") -> 0
                                ip.startsWith("172.") -> 1
                                ip.startsWith("10.") -> 2
                                else -> 3
                            }
                            found.add((basePriority * 10 + ipBonus) to ip)
                        }
                    }
                }
            }
            found.sortedBy { it.first }.map { it.second }.distinct()
        }.getOrDefault(emptyList())
    }
}
