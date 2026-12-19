package com.example.mina.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class ParsedAiDevProject(
    val name: String,
    val stack: DevStack,
    val port: Int,
    val files: Map<String, String>
)

@Serializable
private data class AiDevFileDto(
    val path: String = "",
    val content: String = ""
)

@Serializable
private data class AiDevProjectDto(
    val name: String = "",
    val stack: String = "WEB_STATIC",
    val port: Int = 8765,
    val files: List<AiDevFileDto> = emptyList()
)

object MinaDevWorkspace {
    private const val PROJECTS_ROOT_DIR = "mina_projects"
    private val directiveRegex = Regex(
        "\\[MINA_DEV_PROJECT\\]\\s*([\\s\\S]*?)\\s*\\[/MINA_DEV_PROJECT\\]",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val jsonParser = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun projectsRootDir(context: Context): File =
        File(context.applicationContext.filesDir, PROJECTS_ROOT_DIR).apply { mkdirs() }

    fun slugify(rawName: String): String {
        val normalized = Normalizer.normalize(rawName.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
        return normalized.ifBlank { "projeto-mina" }.take(36)
    }

    fun inferLanguage(relativePath: String): String {
        return when (relativePath.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
            "html", "htm" -> "html"
            "css" -> "css"
            "js", "mjs", "cjs" -> "javascript"
            "py" -> "python"
            "json" -> "json"
            "md" -> "markdown"
            "sh" -> "bash"
            else -> "text"
        }
    }

    fun sanitizeRelativePath(relativePath: String): String? {
        val cleaned = relativePath.trim().replace('\\', '/').trimStart('/')
        if (cleaned.isBlank() || cleaned.contains("..")) return null
        return cleaned
    }

    fun resolveSafeFile(projectDir: File, relativePath: String): File? {
        val safeRel = sanitizeRelativePath(relativePath) ?: return null
        val rootCanonical = projectDir.canonicalFile
        val target = File(rootCanonical, safeRel).canonicalFile
        val rootPrefix = rootCanonical.path.let { if (it.endsWith(File.separator)) it else it + File.separator }
        return if (target.path.startsWith(rootPrefix)) target else null
    }

    fun scaffoldProject(
        baseRootDir: File,
        name: String,
        stack: DevStack,
        port: Int = 8765,
        customFiles: Map<String, String>? = null
    ): Pair<DevProjectRecord, Map<String, String>> {
        baseRootDir.mkdirs()
        val safeName = name.trim().take(48).ifBlank {
            if (stack == DevStack.WEB_CHAT) "Chat Web Local da Mina" else "Projeto Mina"
        }
        val baseSlug = slugify(safeName)
        var candidateSlug = baseSlug
        var suffix = 2
        while (File(baseRootDir, candidateSlug).exists()) {
            candidateSlug = "$baseSlug-$suffix"
            suffix++
        }

        val projectDir = File(baseRootDir, candidateSlug).apply { mkdirs() }
        val safePort = port.coerceIn(1024, 65535)
        val rawFiles = if (!customFiles.isNullOrEmpty()) {
            customFiles
        } else {
            defaultFilesForStack(safeName, candidateSlug, stack, safePort)
        }

        val writtenFiles = linkedMapOf<String, String>()
        val fileRecords = mutableListOf<DevProjectFile>()
        for ((rel, content) in rawFiles) {
            val target = resolveSafeFile(projectDir, rel) ?: continue
            target.parentFile?.mkdirs()
            target.writeText(content, Charsets.UTF_8)
            val safeRel = sanitizeRelativePath(rel) ?: continue
            writtenFiles[safeRel] = content
            fileRecords.add(DevProjectFile(relativePath = safeRel, language = inferLanguage(safeRel)))
        }

        val dateLabel = SimpleDateFormat("dd/MM HH:mm", Locale("pt", "BR")).format(Date())
        val record = DevProjectRecord(
            id = UUID.randomUUID().toString(),
            name = safeName,
            slug = candidateSlug,
            stack = stack,
            port = safePort,
            localDirPath = projectDir.absolutePath,
            termuxDirPath = "${TermuxBridge.TERMUX_HOME}/mina-projects/$candidateSlug",
            createdAtLabel = dateLabel,
            files = fileRecords
        )
        return record to writtenFiles
    }

    fun readProjectFiles(project: DevProjectRecord): Map<String, String> {
        val dir = File(project.localDirPath)
        val map = linkedMapOf<String, String>()
        for (file in project.files) {
            val resolved = resolveSafeFile(dir, file.relativePath)
            if (resolved != null && resolved.isFile) {
                runCatching { map[file.relativePath] = resolved.readText(Charsets.UTF_8) }
            }
        }
        return map
    }

    fun readSingleFile(project: DevProjectRecord, relativePath: String): String {
        val target = resolveSafeFile(File(project.localDirPath), relativePath) ?: return ""
        return if (target.isFile) runCatching { target.readText(Charsets.UTF_8) }.getOrDefault("") else ""
    }

    fun saveSingleFile(
        project: DevProjectRecord,
        relativePath: String,
        content: String
    ): DevProjectRecord {
        val safeRel = sanitizeRelativePath(relativePath) ?: return project
        val projectDir = File(project.localDirPath).apply { mkdirs() }
        val target = resolveSafeFile(projectDir, safeRel) ?: return project
        target.parentFile?.mkdirs()
        target.writeText(content, Charsets.UTF_8)

        val updatedFiles = if (project.files.any { it.relativePath == safeRel }) {
            project.files
        } else {
            project.files + DevProjectFile(relativePath = safeRel, language = inferLanguage(safeRel))
        }
        return project.copy(files = updatedFiles)
    }

    fun deleteProjectDir(project: DevProjectRecord) {
        runCatching {
            val dir = File(project.localDirPath)
            if (dir.exists()) dir.deleteRecursively()
        }
    }

    fun stripProjectDirective(aiText: String): String =
        directiveRegex.replace(aiText, "").trim()

    fun extractProjectDirective(aiText: String): ParsedAiDevProject? {
        val match = directiveRegex.find(aiText) ?: return null
        var payload = match.groupValues[1].trim()
        payload = payload
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        if (payload.isBlank()) return null

        return runCatching {
            val root = jsonParser.parseToJsonElement(payload).jsonObject
            val dto = jsonParser.decodeFromJsonElement(AiDevProjectDto.serializer(), root)
            val parsedFiles = linkedMapOf<String, String>()
            for (f in dto.files) {
                val safeRel = sanitizeRelativePath(f.path)
                if (safeRel != null && f.content.isNotBlank()) {
                    parsedFiles[safeRel] = f.content
                }
            }
            if (parsedFiles.isEmpty()) {
                val filesObj = root["files"] as? JsonObject
                filesObj?.forEach { (k, v) ->
                    val safeRel = sanitizeRelativePath(k)
                    val content = runCatching { v.jsonPrimitive.content }.getOrNull()
                    if (safeRel != null && !content.isNullOrBlank()) {
                        parsedFiles[safeRel] = content
                    }
                }
            }
            if (parsedFiles.isEmpty()) {
                root["files"]?.let { elem ->
                    runCatching {
                        elem.jsonArray.forEach { item ->
                            val obj = item.jsonObject
                            val p = obj["path"]?.jsonPrimitive?.content.orEmpty()
                            val c = obj["content"]?.jsonPrimitive?.content.orEmpty()
                            val safeRel = sanitizeRelativePath(p)
                            if (safeRel != null && c.isNotBlank()) parsedFiles[safeRel] = c
                        }
                    }
                }
            }
            if (parsedFiles.isEmpty()) return null
            val stack = parseStack(dto.stack)
            val port = if (dto.port in 1024..65535) dto.port else 8765
            val name = dto.name.ifBlank { "Projeto da Mina" }
            ParsedAiDevProject(name = name, stack = stack, port = port, files = parsedFiles)
        }.getOrNull()
    }

    private fun parseStack(raw: String): DevStack {
        val norm = raw.trim().uppercase(Locale.ROOT)
        return when {
            norm.contains("CHAT") -> DevStack.WEB_CHAT
            norm.contains("PY") -> DevStack.PYTHON
            norm.contains("NODE") || norm.contains("EXPRESS") -> DevStack.NODE
            else -> DevStack.WEB_STATIC
        }
    }

    private fun defaultFilesForStack(
        name: String,
        slug: String,
        stack: DevStack,
        port: Int
    ): Map<String, String> = when (stack) {
        DevStack.WEB_STATIC -> linkedMapOf(
            "index.html" to """
                <!DOCTYPE html>
                <html lang="pt-BR">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>$name • Mina Dev</title>
                  <link rel="stylesheet" href="style.css" />
                </head>
                <body>
                  <main class="card">
                    <span class="badge">HTML • CSS • JS</span>
                    <h1>$name</h1>
                    <p>Projeto criado e servido localmente pela Mina ♡</p>
                    <div class="actions">
                      <button id="pingBtn">Testar JavaScript</button>
                      <span id="statusText">Pronto na porta $port</span>
                    </div>
                  </main>
                  <script src="app.js"></script>
                </body>
                </html>
            """.trimIndent(),
            "style.css" to """
                :root {
                  --bg: #130722;
                  --card: #1f0e38;
                  --accent: #ff8fc4;
                  --violet: #7f4dff;
                  --text: #f7f1ff;
                }
                * { box-sizing: border-box; font-family: system-ui, -apple-system, sans-serif; }
                body {
                  margin: 0; min-height: 100vh; display: grid; place-items: center;
                  background: radial-gradient(circle at top, #2c1350, var(--bg));
                  color: var(--text); padding: 20px;
                }
                .card {
                  max-width: 520px; width: 100%; background: var(--card);
                  border: 1px solid rgba(255, 143, 196, 0.35);
                  border-radius: 20px; padding: 28px; box-shadow: 0 20px 50px rgba(0,0,0,0.45);
                }
                .badge {
                  display: inline-block; padding: 4px 10px; border-radius: 999px;
                  background: rgba(127, 77, 255, 0.25); color: var(--accent);
                  font-size: 12px; font-weight: 700; letter-spacing: .04em;
                }
                h1 { margin: 12px 0 8px; font-size: 1.7rem; }
                p { color: #d6c8eb; line-height: 1.5; }
                .actions { display: flex; align-items: center; gap: 12px; margin-top: 20px; flex-wrap: wrap; }
                button {
                  border: 0; border-radius: 12px; padding: 12px 18px; cursor: pointer;
                  background: linear-gradient(135deg, var(--violet), var(--accent));
                  color: #fff; font-weight: 700;
                }
                #statusText { font-size: 0.9rem; color: var(--accent); }
            """.trimIndent(),
            "app.js" to """
                const btn = document.getElementById('pingBtn');
                const status = document.getElementById('statusText');
                let clicks = 0;
                btn?.addEventListener('click', () => {
                  clicks += 1;
                  status.textContent = 'JS ativo! Interações: ' + clicks + ' ♡';
                });
            """.trimIndent(),
            "README.md" to """
                # $name ($slug)

                Projeto web HTML / CSS / JavaScript criado pela Mina.

                ## Como rodar no Termux
                ```bash
                python3 -m http.server $port
                ```
                Acesse `http://127.0.0.1:$port` no navegador ou diretamente pelo preview do app.
            """.trimIndent()
        )

        DevStack.PYTHON -> linkedMapOf(
            "server.py" to """
                import json
                import os
                import sys
                from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
                from urllib.parse import urlparse

                PORT = int(sys.argv[1]) if len(sys.argv) > 1 else $port
                BASE_DIR = os.path.dirname(os.path.abspath(__file__))

                class MinaPythonHandler(SimpleHTTPRequestHandler):
                    def translate_path(self, path):
                        clean = urlparse(path).path.lstrip("/")
                        if clean == "" or clean == "/":
                            return os.path.join(BASE_DIR, "templates", "index.html")
                        if clean.startswith("static/"):
                            return os.path.join(BASE_DIR, clean)
                        return os.path.join(BASE_DIR, clean)

                    def do_GET(self):
                        if self.path == "/api/status":
                            payload = json.dumps({"ok": True, "stack": "python", "project": "$name", "port": PORT}).encode("utf-8")
                            self.send_response(200)
                            self.send_header("Content-Type", "application/json; charset=utf-8")
                            self.send_header("Content-Length", str(len(payload)))
                            self.end_headers()
                            self.wfile.write(payload)
                            return
                        super().do_GET()

                if __name__ == "__main__":
                    print(f"🌸 Servidor Python da Mina em http://127.0.0.1:{PORT}")
                    ThreadingHTTPServer(("0.0.0.0", PORT), MinaPythonHandler).serve_forever()
            """.trimIndent(),
            "templates/index.html" to """
                <!DOCTYPE html>
                <html lang="pt-BR">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>$name • Python Server</title>
                  <link rel="stylesheet" href="static/style.css" />
                </head>
                <body>
                  <main class="panel">
                    <span class="tag">PYTHON 3 HTTP SERVER</span>
                    <h1>$name</h1>
                    <p>Servidor Python organizado pela Mina pronto para o Termux e preview local.</p>
                    <pre id="apiOut">Carregando /api/health...</pre>
                  </main>
                  <script src="static/app.js"></script>
                </body>
                </html>
            """.trimIndent(),
            "static/style.css" to """
                body {
                  margin: 0; min-height: 100vh; display: grid; place-items: center;
                  background: #120720; color: #f6eeff; font-family: system-ui, sans-serif; padding: 20px;
                }
                .panel {
                  max-width: 560px; width: 100%; background: #1e0f36;
                  border: 1px solid #ff8fc455; border-radius: 18px; padding: 24px;
                }
                .tag { color: #ff8fc4; font-size: 12px; font-weight: 700; }
                pre {
                  background: #0d0518; padding: 12px; border-radius: 10px;
                  overflow-x: auto; color: #a8f0c6;
                }
            """.trimIndent(),
            "static/app.js" to """
                fetch('/api/health').then(r => r.json()).then(d => {
                  document.getElementById('apiOut').textContent = JSON.stringify(d, null, 2);
                }).catch(() => {
                  document.getElementById('apiOut').textContent = 'Rodando via Termux Python server.py';
                });
            """.trimIndent(),
            "requirements.txt" to "# Biblioteca padrão do Python 3 já incluída!\n",
            "README.md" to """
                # $name ($slug)

                Servidor Python 3 organizado pela Mina.

                ## Como rodar no Termux
                ```bash
                python3 server.py $port
                ```
            """.trimIndent()
        )

        DevStack.NODE -> linkedMapOf(
            "server.js" to """
                const http = require('http');
                const fs = require('fs');
                const path = require('path');

                const PORT = Number(process.argv[2] || process.env.PORT || $port);
                const PUBLIC_DIR = path.join(__dirname, 'public');
                const MIME = {
                  '.html': 'text/html; charset=utf-8',
                  '.css': 'text/css; charset=utf-8',
                  '.js': 'application/javascript; charset=utf-8',
                  '.json': 'application/json; charset=utf-8'
                };

                const server = http.createServer((req, res) => {
                  const urlPath = (req.url || '/').split('?')[0];
                  if (urlPath === '/api/status') {
                    const body = JSON.stringify({ ok: true, stack: 'node', project: '$name', port: PORT });
                    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
                    res.end(body);
                    return;
                  }
                  const rel = urlPath === '/' ? 'index.html' : urlPath.replace(/^\/+/, '');
                  const full = path.resolve(PUBLIC_DIR, rel);
                  if (!full.startsWith(PUBLIC_DIR)) {
                    res.writeHead(403);
                    res.end('Forbidden');
                    return;
                  }
                  fs.readFile(full, (err, data) => {
                    if (err) {
                      res.writeHead(404);
                      res.end('Not found');
                      return;
                    }
                    const ext = path.extname(full);
                    res.writeHead(200, { 'Content-Type': MIME[ext] || 'text/plain; charset=utf-8' });
                    res.end(data);
                  });
                });

                server.listen(PORT, '0.0.0.0', () => {
                  console.log(`🚀 Servidor Node.js da Mina em http://127.0.0.1:${'$'}{PORT}`);
                });
            """.trimIndent(),
            "package.json" to """
                {
                  "name": "$slug",
                  "version": "1.0.0",
                  "description": "Projeto Node.js organizado pela Mina",
                  "main": "server.js",
                  "scripts": {
                    "start": "node server.js $port"
                  }
                }
            """.trimIndent(),
            "public/index.html" to """
                <!DOCTYPE html>
                <html lang="pt-BR">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>$name • Node.js</title>
                  <link rel="stylesheet" href="style.css" />
                </head>
                <body>
                  <main class="box">
                    <span class="chip">NODE.JS SERVER</span>
                    <h1>$name</h1>
                    <p>Servidor Node.js sem dependências externas pronto para subir no Termux.</p>
                    <pre id="nodeStatus">Verificando servidor...</pre>
                  </main>
                  <script src="app.js"></script>
                </body>
                </html>
            """.trimIndent(),
            "public/style.css" to """
                body {
                  margin: 0; min-height: 100vh; display: grid; place-items: center;
                  background: #0f071c; color: #f6efff; font-family: system-ui, sans-serif; padding: 20px;
                }
                .box {
                  max-width: 540px; width: 100%; background: #1c0f32;
                  border: 1px solid #7f4dff88; border-radius: 18px; padding: 24px;
                }
                .chip { color: #7ef7b8; font-size: 12px; font-weight: 700; }
                pre { background: #0a0413; padding: 12px; border-radius: 10px; color: #ff8fc4; overflow-x: auto; }
            """.trimIndent(),
            "public/app.js" to """
                fetch('/api/health').then(r => r.json()).then(d => {
                  document.getElementById('nodeStatus').textContent = JSON.stringify(d, null, 2);
                }).catch(() => {
                  document.getElementById('nodeStatus').textContent = 'Node.js pronto na porta $port';
                });
            """.trimIndent(),
            "README.md" to """
                # $name ($slug)

                Projeto Node.js organizado pela Mina.

                ## Como rodar no Termux
                ```bash
                node server.js $port
                ```
            """.trimIndent()
        )

        DevStack.WEB_CHAT -> linkedMapOf(
            "index.html" to """
                <!DOCTYPE html>
                <html lang="pt-BR">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>$name • Mina</title>
                  <link rel="stylesheet" href="style.css" />
                </head>
                <body>
                  <div class="shell">
                    <header class="topbar">
                      <div class="avatar">M♡</div>
                      <div class="top-info">
                        <h1>$name</h1>
                        <p id="connStatus">Conectado ao servidor local (porta $port)</p>
                      </div>
                    </header>
                    <div class="quick-pills">
                      <button class="pill" onclick="sendQuick('Status da bateria e sistema')">🔋 Bateria</button>
                      <button class="pill" onclick="sendQuick('Acender lanterna do celular')">🔦 Lanterna</button>
                      <button class="pill" onclick="sendQuick('Qual é a minha localização atual?')">📍 Localização</button>
                      <button class="pill" onclick="sendQuick('Como está a Manu, nossa colega de apartamento?')">👥 Manu</button>
                    </div>
                    <main id="chatList" class="messages"></main>
                    <div id="attachmentPreview" class="attachment-preview hidden">
                      <span id="previewName">Arquivo anexado</span>
                      <button type="button" onclick="removeAttachment()">✕</button>
                    </div>
                    <form id="chatForm" class="composer">
                      <input type="file" id="fileInput" accept="image/*,.pdf,.docx,.doc,.csv,.txt" style="display:none" />
                      <button type="button" id="attachBtn" class="icon-btn" title="Anexar imagem ou documento">📎</button>
                      <button type="button" id="micBtn" class="icon-btn" title="Falar por voz">🎙️</button>
                      <input id="msgInput" type="text" placeholder="Converse ou envie comandos para a Mina..." autocomplete="off" />
                      <button type="submit" id="sendBtn">Enviar</button>
                    </form>
                  </div>
                  <script src="chat.js"></script>
                </body>
                </html>
            """.trimIndent(),
            "style.css" to """
                :root {
                  --bg: #120720; --surface: #1d0e34; --sakura: #ff8fc4;
                  --violet: #7f4dff; --text: #f7f0ff; --muted: #bfaee0;
                }
                * { box-sizing: border-box; font-family: system-ui, -apple-system, sans-serif; }
                body { margin: 0; background: var(--bg); color: var(--text); height: 100dvh; display: flex; justify-content: center; }
                .shell {
                  width: 100%; max-width: 760px; height: 100dvh; display: flex; flex-direction: column;
                  background: linear-gradient(180deg, #1b0c31 0%, #120720 100%);
                  border-left: 1px solid rgba(255,143,196,.18); border-right: 1px solid rgba(255,143,196,.18);
                }
                .topbar {
                  display: flex; align-items: center; gap: 12px; padding: 12px 18px;
                  background: rgba(29, 14, 52, 0.95); border-bottom: 1px solid rgba(255,143,196,.25);
                }
                .avatar {
                  width: 42px; height: 42px; border-radius: 50%; display: grid; place-items: center;
                  background: linear-gradient(135deg, var(--violet), var(--sakura)); font-weight: 800;
                }
                .topbar h1 { margin: 0; font-size: 1rem; }
                .topbar p { margin: 2px 0 0; font-size: 0.78rem; color: #7ef7b8; }
                .quick-pills {
                  display: flex; gap: 8px; padding: 8px 16px; background: rgba(20, 8, 36, 0.85);
                  overflow-x: auto; border-bottom: 1px solid rgba(255,143,196,.12);
                }
                .pill {
                  background: rgba(127,77,255,0.2); border: 1px solid rgba(255,143,196,0.3); color: var(--sakura);
                  padding: 6px 12px; border-radius: 999px; font-size: 0.78rem; font-weight: 600; cursor: pointer;
                  white-space: nowrap; transition: 0.2s;
                }
                .pill:hover { background: rgba(127,77,255,0.4); }
                .messages { flex: 1; overflow-y: auto; padding: 16px; display: flex; flex-direction: column; gap: 10px; }
                .bubble {
                  max-width: 82%; padding: 10px 14px; border-radius: 16px; line-height: 1.45; white-space: pre-wrap;
                }
                .bubble.mina {
                  align-self: flex-start; background: var(--surface); border: 1px solid rgba(255,143,196,.3);
                  border-bottom-left-radius: 4px;
                }
                .bubble.user {
                  align-self: flex-end; background: linear-gradient(135deg, #4b2396, var(--violet));
                  border-bottom-right-radius: 4px;
                }
                .meta { display: block; margin-top: 4px; font-size: 0.7rem; color: var(--muted); text-align: right; }
                .attachment-preview {
                  display: flex; align-items: center; justify-content: space-between;
                  background: rgba(127, 77, 255, 0.25); border: 1px dashed var(--sakura);
                  padding: 8px 14px; margin: 0 12px 6px; border-radius: 10px; font-size: 0.85krem; color: var(--sakura);
                }
                .attachment-preview.hidden { display: none; }
                .attachment-preview button { background: none; border: 0; color: var(--sakura); cursor: pointer; font-weight: bold; }
                .composer {
                  display: flex; align-items: center; gap: 8px; padding: 12px; background: rgba(22, 10, 40, .98);
                  border-top: 1px solid rgba(255,143,196,.2);
                }
                .icon-btn {
                  background: rgba(127,77,255,0.25); border: 1px solid rgba(255,143,196,0.3); border-radius: 50%;
                  width: 42px; height: 42px; display: grid; place-items: center; cursor: pointer; font-size: 1.1rem;
                }
                .icon-btn.recording { background: #ff4d6d; animation: pulse 1.2s infinite; }
                @keyframes pulse { 0% { opacity: 1; } 50% { opacity: 0.5; } 100% { opacity: 1; } }
                .composer input[type="text"] {
                  flex: 1; border: 1px solid rgba(127,77,255,.5); border-radius: 22px;
                  padding: 12px 16px; background: #140826; color: var(--text); outline: none;
                }
                .composer button[type="submit"] {
                  border: 0; border-radius: 22px; padding: 0 20px; height: 42px; font-weight: 700; cursor: pointer;
                  background: linear-gradient(135deg, var(--violet), var(--sakura)); color: #fff;
                }
                .composer button:disabled { opacity: .6; cursor: wait; }
            """.trimIndent(),
            "chat.js" to """
                const list = document.getElementById('chatList');
                const form = document.getElementById('chatForm');
                const input = document.getElementById('msgInput');
                const sendBtn = document.getElementById('sendBtn');
                const attachBtn = document.getElementById('attachBtn');
                const fileInput = document.getElementById('fileInput');
                const micBtn = document.getElementById('micBtn');
                const previewDiv = document.getElementById('attachmentPreview');
                const previewName = document.getElementById('previewName');

                let currentAttachment = null;
                let isRecording = false;

                function render(messages) {
                  list.innerHTML = '';
                  (messages || []).forEach(m => {
                    const div = document.createElement('div');
                    div.className = 'bubble ' + (m.sender === 'user' ? 'user' : 'mina');
                    div.textContent = m.text;
                    const meta = document.createElement('span');
                    meta.className = 'meta';
                    meta.textContent = m.timeLabel || '';
                    div.appendChild(meta);
                    list.appendChild(div);
                  });
                  list.scrollTop = list.scrollHeight;
                }

                async function loadHistory() {
                  try {
                    const res = await fetch('/api/messages');
                    if (res.ok) render(await res.json());
                  } catch (e) {}
                }

                attachBtn.addEventListener('click', () => fileInput.click());

                fileInput.addEventListener('change', async (e) => {
                  const file = e.target.files[0];
                  if (!file) return;
                  const reader = new FileReader();
                  reader.onload = async () => {
                    const base64String = reader.result.split(',')[1];
                    try {
                      previewName.textContent = 'Enviando ' + file.name + '...';
                      previewDiv.classList.remove('hidden');
                      const res = await fetch('/api/upload', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ name: file.name, mime: file.type || 'application/octet-stream', data: base64String })
                      });
                      const data = await res.json();
                      if (data.ok && data.attachment) {
                        currentAttachment = data.attachment;
                        previewName.textContent = '📎 ' + currentAttachment.name + ' (' + currentAttachment.kind + ')';
                      } else {
                        previewName.textContent = 'Erro ao carregar anexo';
                      }
                    } catch (err) {
                      previewName.textContent = 'Falha no upload do anexo';
                    }
                  };
                  reader.readAsDataURL(file);
                });

                window.removeAttachment = function() {
                  currentAttachment = null;
                  fileInput.value = '';
                  previewDiv.classList.add('hidden');
                };

                window.sendQuick = function(text) {
                  input.value = text;
                  form.dispatchEvent(new Event('submit'));
                };

                if ('webkitSpeechRecognition' in window || 'SpeechRecognition' in window) {
                  const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
                  const recognition = new SpeechRecognition();
                  recognition.lang = 'pt-BR';
                  recognition.interimResults = false;

                  micBtn.addEventListener('click', () => {
                    if (isRecording) {
                      recognition.stop();
                      return;
                    }
                    recognition.start();
                  });

                  recognition.onstart = () => {
                    isRecording = true;
                    micBtn.classList.add('recording');
                    micBtn.textContent = '🛑';
                  };

                  recognition.onresult = (event) => {
                    const speechText = event.results[0][0].transcript;
                    input.value = speechText;
                  };

                  recognition.onend = () => {
                    isRecording = false;
                    micBtn.classList.remove('recording');
                    micBtn.textContent = '🎙️';
                    if (input.value.trim()) {
                      form.dispatchEvent(new Event('submit'));
                    }
                  };
                } else {
                  micBtn.style.display = 'none';
                }

                form.addEventListener('submit', async (e) => {
                  e.preventDefault();
                  const text = input.value.trim();
                  if (!text && !currentAttachment) return;
                  input.value = '';
                  sendBtn.disabled = true;

                  const payload = {
                    message: text || (currentAttachment ? 'Analise este arquivo anexado' : ''),
                    attachment: currentAttachment
                  };

                  const temp = document.createElement('div');
                  temp.className = 'bubble user';
                  temp.textContent = text + (currentAttachment ? ' \\n[📎 ' + currentAttachment.name + ']' : '');
                  list.appendChild(temp);
                  list.scrollTop = list.scrollHeight;

                  removeAttachment();

                  try {
                    const res = await fetch('/api/chat', {
                      method: 'POST',
                      headers: { 'Content-Type': 'application/json' },
                      body: JSON.stringify(payload)
                    });
                    const data = await res.json();
                    if (data.messages) render(data.messages);
                  } finally {
                    sendBtn.disabled = false;
                    input.focus();
                  }
                });

                loadHistory();
                setInterval(loadHistory, 3500);
            """.trimIndent(),
            "server.py" to """
                import json
                import os
                import sys
                from datetime import datetime
                from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer

                PORT = int(sys.argv[1]) if len(sys.argv) > 1 else $port
                BASE_DIR = os.path.dirname(os.path.abspath(__file__))
                MESSAGES = [
                    {"id": "1", "sender": "mina", "text": "Chat Web Local com suporte a anexos e voz ativo! ♡", "timeLabel": datetime.now().strftime("%H:%M")}
                ]

                class WebChatHandler(SimpleHTTPRequestHandler):
                    def translate_path(self, path):
                        clean = path.split("?")[0].lstrip("/")
                        return os.path.join(BASE_DIR, "index.html" if not clean else clean)

                    def do_GET(self):
                        if self.path == "/api/messages":
                            self._json(200, MESSAGES)
                            return
                        if self.path == "/api/health":
                            self._json(200, {"ok": True, "mode": "termux-python-extended", "port": PORT})
                            return
                        super().do_GET()

                    def do_POST(self):
                        length = int(self.headers.get("Content-Length", "0"))
                        body = json.loads(self.rfile.read(length) or b"{}")
                        now = datetime.now().strftime("%H:%M")

                        if self.path == "/api/upload":
                            name = body.get("name", "arquivo")
                            self._json(200, {"ok": True, "attachment": {"name": name, "kind": "Documento", "extractedText": "Conteúdo extraído via servidor Python."}})
                            return

                        if self.path == "/api/chat":
                            msg = str(body.get("message", "")).strip()
                            attach = body.get("attachment")
                            if attach:
                                msg += f" [Anexo: {attach.get('name')}]"
                            if msg:
                                MESSAGES.append({"id": str(len(MESSAGES) + 1), "sender": "user", "text": msg, "timeLabel": now})
                                reply = f"Recebi no servidor Python do Termux: '{msg}' ♡"
                                MESSAGES.append({"id": str(len(MESSAGES) + 1), "sender": "mina", "text": reply, "timeLabel": now})
                            self._json(200, {"reply": MESSAGES[-1]["text"], "messages": MESSAGES})
                            return

                        self.send_error(404)

                    def _json(self, code, data):
                        payload = json.dumps(data).encode("utf-8")
                        self.send_response(code)
                        self.send_header("Content-Type", "application/json; charset=utf-8")
                        self.send_header("Content-Length", str(len(payload)))
                        self.end_headers()
                        self.wfile.write(payload)

                if __name__ == "__main__":
                    print(f"🌸 Chat Web Local da Mina em http://127.0.0.1:{PORT}")
                    ThreadingHTTPServer(("0.0.0.0", PORT), WebChatHandler).serve_forever()
            """.trimIndent(),
            "server.js" to """
                const http = require('http');
                const fs = require('fs');
                const path = require('path');

                const PORT = Number(process.argv[2] || $port);
                const messages = [{ id: '1', sender: 'mina', text: 'Chat Web Local Node.js com anexos ativo! ♡', timeLabel: 'Agora' }];
                const MIME = { '.html': 'text/html; charset=utf-8', '.css': 'text/css; charset=utf-8', '.js': 'application/javascript; charset=utf-8' };

                http.createServer((req, res) => {
                  const urlPath = (req.url || '/').split('?')[0];
                  if (req.method === 'GET' && urlPath === '/api/messages') {
                    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
                    return res.end(JSON.stringify(messages));
                  }
                  if (req.method === 'POST' && (urlPath === '/api/chat' || urlPath === '/api/upload')) {
                    let raw = '';
                    req.on('data', chunk => { raw += chunk; });
                    req.on('end', () => {
                      const body = JSON.parse(raw || '{}');
                      if (urlPath === '/api/upload') {
                        res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
                        return res.end(JSON.stringify({ ok: true, attachment: { name: body.name || 'arquivo', kind: 'Documento', extractedText: 'Node.js upload ok' } }));
                      }
                      const text = String(body.message || '').strip();
                      if (text) {
                        messages.push({ id: String(messages.length + 1), sender: 'user', text, timeLabel: 'Agora' });
                        messages.push({ id: String(messages.length + 1), sender: 'mina', text: 'Recebi no Node.js local: ' + text + ' ♡', timeLabel: 'Agora' });
                      }
                      res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
                      res.end(JSON.stringify({ reply: messages[messages.length - 1].text, messages }));
                    });
                    return;
                  }
                  const rel = urlPath === '/' ? 'index.html' : urlPath.replace(/^\/+/, '');
                  const full = path.resolve(__dirname, rel);
                  if (!full.startsWith(__dirname)) { res.writeHead(403); return res.end('Forbidden'); }
                  fs.readFile(full, (err, data) => {
                    if (err) { res.writeHead(404); return res.end('Not found'); }
                    res.writeHead(200, { 'Content-Type': MIME[path.extname(full)] || 'text/plain; charset=utf-8' });
                    res.end(data);
                  });
                }).listen(PORT, '0.0.0.0', () => console.log(`💬 Web Chat Node em http://127.0.0.1:${'$'}{PORT}`));
            """.trimIndent(),
            "README.md" to """
                # $name ($slug)

                Chat Web Local completo com suporte a anexos (imagens, PDF, Word, CSV, TXT) e comando por voz criado pela Mina!
            """.trimIndent()
        )
    }
}
