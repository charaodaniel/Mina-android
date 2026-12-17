package com.example.mina.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.max

@Serializable
data class ClonedArtifact(
    val path: String,
    val content: String,
    val sizeBytes: Int
)

data class CloneResult(
    val repoFullName: String,
    val branch: String,
    val savedImagePaths: List<String>,
    val artifacts: List<ClonedArtifact>,
    val clonedAtLabel: String
)

object GitHubCloneService {

    private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp")
    private val TEXT_EXTENSIONS = setOf(
        "md", "txt", "json", "kt", "kts", "xml", "java",
        "py", "js", "ts", "tsx", "jsx", "html", "css", "yaml", "yml", "properties"
    )
    private val REPO_SEGMENT_REGEX = Regex("^[A-Za-z0-9_.-]+$")

    private const val MAX_IMAGES = 25
    private const val MAX_TEXT_FILES = 35
    private const val MAX_TEXT_FILE_BYTES = 120_000
    private const val MAX_IMAGE_DIM = 1024

    fun parseOwnerAndRepo(rawInput: String): Pair<String, String>? {
        var cleaned = rawInput.trim()
            .removeSuffix("/")
            .removeSuffix(".git")
        if (cleaned.isEmpty()) return null

        cleaned = cleaned
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")

        val parts = cleaned.split("/").filter { it.isNotBlank() }
        if (parts.size < 2) return null
        val owner = parts[0]
        val repo = parts[1]
        if (!REPO_SEGMENT_REGEX.matches(owner) || !REPO_SEGMENT_REGEX.matches(repo)) {
            return null
        }
        return owner to repo
    }

    suspend fun cloneRepository(
        context: Context,
        repoInput: String,
        personalAccessToken: String? = null,
        onProgress: (String) -> Unit = {}
    ): Result<CloneResult> = withContext(Dispatchers.IO) {
        try {
            val (owner, repo) = parseOwnerAndRepo(repoInput)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("Use o formato usuario/repositorio ou link do GitHub.")
                )

            val token = personalAccessToken?.trim()?.takeIf { it.isNotEmpty() }
            onProgress("Conectando ao GitHub ($owner/$repo)...")

            val repoJsonText = fetchText(
                urlString = "https://api.github.com/repos/$owner/$repo",
                token = token
            )
            val repoJson = JSONObject(repoJsonText)
            val defaultBranch = repoJson.optString("default_branch", "main").ifBlank { "main" }

            onProgress("Lendo árvore de arquivos ($defaultBranch)...")
            val encodedBranch = URLEncoder.encode(defaultBranch, "UTF-8")
            val treeJsonText = fetchText(
                urlString = "https://api.github.com/repos/$owner/$repo/git/trees/$encodedBranch?recursive=1",
                token = token
            )
            val treeJson = JSONObject(treeJsonText)
            val treeArray = treeJson.optJSONArray("tree")
                ?: return@withContext Result.failure(
                    IllegalStateException("Não foi possível listar os arquivos do repositório.")
                )

            val imageEntries = mutableListOf<String>()
            val textEntries = mutableListOf<Pair<String, Int>>()

            for (i in 0 until treeArray.length()) {
                val entry = treeArray.optJSONObject(i) ?: continue
                if (entry.optString("type") != "blob") continue
                val path = entry.optString("path")
                if (path.isBlank()) continue
                val ext = path.substringAfterLast('.', "").lowercase(Locale.ROOT)
                val size = entry.optInt("size", 0)
                when {
                    ext in IMAGE_EXTENSIONS && imageEntries.size < MAX_IMAGES -> {
                        imageEntries.add(path)
                    }
                    ext in TEXT_EXTENSIONS && size in 1..MAX_TEXT_FILE_BYTES && textEntries.size < MAX_TEXT_FILES -> {
                        textEntries.add(path to size)
                    }
                }
            }

            val savedImages = mutableListOf<String>()
            val assetsDir = File(context.applicationContext.filesDir, "github_assets/${owner}_${repo}").apply {
                mkdirs()
            }

            imageEntries.forEachIndexed { index, path ->
                onProgress("Baixando imagem ${index + 1}/${imageEntries.size}: ${path.substringAfterLast('/')}")
                val rawUrl = buildRawUrl(owner, repo, defaultBranch, path)
                val downloaded = downloadAndSaveImage(rawUrl, token, assetsDir)
                if (downloaded != null) {
                    savedImages.add(downloaded)
                }
            }

            val artifacts = mutableListOf<ClonedArtifact>()
            textEntries.forEachIndexed { index, (path, size) ->
                onProgress("Carregando artefato ${index + 1}/${textEntries.size}: ${path.substringAfterLast('/')}")
                val rawUrl = buildRawUrl(owner, repo, defaultBranch, path)
                val content = runCatching { fetchText(rawUrl, token) }.getOrNull()
                if (!content.isNullOrBlank()) {
                    artifacts.add(
                        ClonedArtifact(
                            path = path,
                            content = content.take(8000),
                            sizeBytes = size
                        )
                    )
                }
            }

            val timestamp = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date())
            Result.success(
                CloneResult(
                    repoFullName = "$owner/$repo",
                    branch = defaultBranch,
                    savedImagePaths = savedImages,
                    artifacts = artifacts,
                    clonedAtLabel = timestamp
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun buildRawUrl(owner: String, repo: String, branch: String, path: String): String {
        val encodedPath = path.split("/").joinToString("/") { segment ->
            URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
        }
        return "https://raw.githubusercontent.com/$owner/$repo/$branch/$encodedPath"
    }

    private fun openConnection(urlString: String, token: String?): HttpURLConnection {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Mina-Android-Companion")
            if (!token.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
        }
        return conn
    }

    private fun fetchText(urlString: String, token: String?): String {
        val conn = openConnection(urlString, token)
        return try {
            val code = conn.responseCode
            if (code in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                val hint = when (code) {
                    404 -> "Repositório não encontrado (404). Se for privado, informe um Token do GitHub."
                    401, 403 -> "Acesso negado ou limite do GitHub atingido ($code). Tente informar um Token."
                    else -> "Erro HTTP $code ao acessar o GitHub."
                }
                throw IllegalStateException(hint)
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadAndSaveImage(urlString: String, token: String?, targetDir: File): String? {
        val conn = openConnection(urlString, token)
        return try {
            if (conn.responseCode !in 200..299) return null
            val bytes = conn.inputStream.use { it.readBytes() }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while (longest / sample > MAX_IMAGE_DIM) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return null
            val scaled = scaleDownIfNeeded(decoded, MAX_IMAGE_DIM)
            if (scaled !== decoded) decoded.recycle()

            val outFile = File(targetDir, "gh_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            scaled.recycle()
            outFile.absolutePath
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = max(w, h)
        if (longest <= maxDim) return bitmap
        val scale = maxDim.toFloat() / longest.toFloat()
        val newW = (w * scale).toInt().coerceAtLeast(1)
        val newH = (h * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
