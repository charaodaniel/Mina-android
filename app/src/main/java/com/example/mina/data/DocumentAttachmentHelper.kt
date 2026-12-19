package com.example.mina.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.math.min

enum class AttachmentKind(val label: String) {
    IMAGE("Imagem"),
    PDF("PDF"),
    WORD("Word"),
    CSV("CSV"),
    TEXT("Texto")
}

data class PendingAttachment(
    val displayName: String,
    val kind: AttachmentKind,
    val extension: String,
    val fileSizeBytes: Long,
    val localPath: String? = null,
    val bitmap: Bitmap? = null,
    val extractedText: String? = null,
    val pageCount: Int? = null,
    val rowCount: Int? = null
) {
    fun shortMetaLabel(): String = buildString {
        append(kind.label)
        when {
            pageCount != null && pageCount > 0 -> append(" • $pageCount pág.")
            rowCount != null && rowCount > 0 -> append(" • $rowCount linhas")
        }
        val kb = fileSizeBytes / 1024L
        if (kb > 0) {
            append(if (kb >= 1024) " • ${"%.1f".format(Locale.US, kb / 1024.0)} MB" else " • $kb KB")
        }
    }

    fun buildPromptContext(): String? {
        val parts = mutableListOf<String>()
        if (kind != AttachmentKind.IMAGE) {
            parts.add("Arquivo anexado: \"$displayName\" (${shortMetaLabel()}).")
        }
        if (!extractedText.isNullOrBlank()) {
            parts.add("Conteúdo extraído do documento:\n\"\"\"\n${extractedText.take(DocumentAttachmentHelper.MAX_EXTRACTED_CHARS)}\n\"\"\"")
        } else if (kind == AttachmentKind.PDF && bitmap != null) {
            parts.add("As primeiras páginas do PDF foram renderizadas em imagem para análise visual. Leia todo o conteúdo visível com atenção.")
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString("\n\n")
    }
}

object DocumentAttachmentHelper {
    const val MAX_FILE_BYTES = 15L * 1024L * 1024L // 15 MB
    const val MAX_EXTRACTED_CHARS = 12_000
    const val MAX_ATTACHMENTS_PER_MESSAGE = 5
    private const val MAX_ZIP_ENTRY_BYTES = 10L * 1024L * 1024L // zip-bomb guard
    const val MAX_PDF_RENDER_PAGES = 5
    private const val MAX_RENDER_WIDTH_SINGLE = 960
    private const val MAX_RENDER_WIDTH_MULTI = 720

    val SUPPORTED_DOCUMENT_MIME_TYPES: Array<String> = arrayOf(
        "application/pdf",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/msword",
        "text/csv",
        "text/comma-separated-values",
        "application/csv",
        "text/plain",
        "text/markdown",
        "application/json",
        "image/*"
    )

    val ALL_DEVICE_FILE_MIME_TYPES: Array<String> = arrayOf("*/*")

    suspend fun loadFromUri(context: Context, uri: Uri): Result<PendingAttachment> =
        withContext(Dispatchers.IO) {
            val appContext = context.applicationContext
            val resolver = appContext.contentResolver
            val displayName = queryDisplayName(appContext, uri) ?: "arquivo"
            val mimeType = resolver.getType(uri).orEmpty().lowercase(Locale.ROOT)
            val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            val kind = detectKind(mimeType, ext)

            if (kind == AttachmentKind.IMAGE) {
                return@withContext ImageStorageHelper.savePickedImage(appContext, uri, subfolder = "chat_images")
                    .map { (path, bmp) ->
                        PendingAttachment(
                            displayName = displayName,
                            kind = AttachmentKind.IMAGE,
                            extension = ext.ifBlank { "jpg" },
                            fileSizeBytes = File(path).length(),
                            localPath = path,
                            bitmap = bmp
                        )
                    }
            }

            val tempFile = File(appContext.cacheDir, "doc_${UUID.randomUUID()}.${ext.ifBlank { "bin" }}")
            try {
                val totalBytes = copyUriSafely(appContext, uri, tempFile)
                val attachment = when (kind) {
                    AttachmentKind.PDF -> parsePdfFile(appContext, tempFile, displayName, ext, totalBytes)
                    AttachmentKind.WORD -> parseWordFile(tempFile, displayName, ext, totalBytes)
                    AttachmentKind.CSV -> parseCsvFile(tempFile, displayName, ext, totalBytes)
                    AttachmentKind.TEXT -> parseTextFile(tempFile, displayName, ext, totalBytes)
                    AttachmentKind.IMAGE -> error("Handled above")
                }
                Result.success(attachment)
            } catch (e: SecurityException) {
                Result.failure(IllegalStateException("Sem permissão para ler este arquivo. Tente selecioná-lo novamente.", e))
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException(
                        e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Não foi possível ler o arquivo selecionado.",
                        e
                    )
                )
            } finally {
                runCatching { tempFile.delete() }
            }
        }

    fun detectKind(mimeType: String, extension: String): AttachmentKind {
        val mime = mimeType.lowercase(Locale.ROOT)
        val ext = extension.lowercase(Locale.ROOT)
        return when {
            mime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp") -> AttachmentKind.IMAGE
            mime == "application/pdf" || ext == "pdf" -> AttachmentKind.PDF
            mime.contains("wordprocessingml") || mime == "application/msword" || ext in setOf("docx", "doc") -> AttachmentKind.WORD
            mime.contains("csv") || ext in setOf("csv", "tsv") -> AttachmentKind.CSV
            else -> AttachmentKind.TEXT
        }
    }

    fun isLikelyBinaryExtension(extension: String): Boolean {
        val ext = extension.lowercase(Locale.ROOT)
        return ext in setOf(
            "mp3", "wav", "m4a", "ogg", "aac", "flac",
            "mp4", "mkv", "mov", "avi", "webm",
            "zip", "rar", "7z", "tar", "gz", "apk", "exe", "bin"
        )
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() } else null
            } else null
        }
    } catch (_: Exception) {
        null
    } ?: uri.lastPathSegment?.substringAfterLast('/')

    private fun copyUriSafely(context: Context, uri: Uri, dest: File): Long {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Não foi possível abrir o arquivo selecionado.")
        input.use { stream ->
            FileOutputStream(dest).use { out ->
                val buf = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_FILE_BYTES) {
                        throw IllegalArgumentException("Arquivo muito grande (limite de 15 MB).")
                    }
                    out.write(buf, 0, read)
                }
                if (total == 0L) throw IllegalStateException("O arquivo selecionado está vazio.")
                return total
            }
        }
    }

    private fun parsePdfFile(
        context: Context,
        file: File,
        displayName: String,
        ext: String,
        sizeBytes: Long
    ): PendingAttachment {
        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        pfd.use { fd ->
            PdfRenderer(fd).use { renderer ->
                val pageCount = renderer.pageCount
                if (pageCount <= 0) {
                    throw IllegalStateException("O PDF parece estar vazio ou protegido por senha.")
                }
                val pagesToRender = min(pageCount, MAX_PDF_RENDER_PAGES)
                val renderWidth = if (pagesToRender <= 2) MAX_RENDER_WIDTH_SINGLE else MAX_RENDER_WIDTH_MULTI
                val maxPageHeight = if (pagesToRender <= 2) 1300 else 960
                val renderedBitmaps = mutableListOf<Bitmap>()
                try {
                    for (i in 0 until pagesToRender) {
                        renderer.openPage(i).use { page ->
                            val scale = renderWidth.toFloat() / page.width.coerceAtLeast(1).toFloat()
                            val targetW = (page.width * scale).toInt().coerceIn(320, renderWidth)
                            val targetH = (page.height * scale).toInt().coerceIn(320, maxPageHeight)
                            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(bmp)
                            canvas.drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            renderedBitmaps.add(bmp)
                        }
                    }

                    val combined = if (renderedBitmaps.size == 1) {
                        renderedBitmaps.first()
                    } else {
                        val width = renderedBitmaps.maxOf { it.width }
                        val totalHeight = renderedBitmaps.sumOf { it.height }
                        val merged = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(merged)
                        canvas.drawColor(Color.WHITE)
                        var y = 0f
                        for (pageBmp in renderedBitmaps) {
                            canvas.drawBitmap(pageBmp, 0f, y, null)
                            y += pageBmp.height
                            pageBmp.recycle()
                        }
                        merged
                    }

                    val previewDir = File(context.filesDir, "chat_docs").apply { mkdirs() }
                    val previewFile = File(previewDir, "pdf_${UUID.randomUUID()}.jpg")
                    FileOutputStream(previewFile).use { out ->
                        combined.compress(Bitmap.CompressFormat.JPEG, 80, out)
                    }

                    val note = if (pageCount > pagesToRender) {
                        "PDF com $pageCount páginas (as primeiras $pagesToRender páginas foram renderizadas em imagem para leitura)."
                    } else {
                        "PDF com $pageCount página(s) renderizado(s) em imagem para leitura."
                    }

                    return PendingAttachment(
                        displayName = displayName,
                        kind = AttachmentKind.PDF,
                        extension = ext.ifBlank { "pdf" },
                        fileSizeBytes = sizeBytes,
                        localPath = previewFile.absolutePath,
                        bitmap = combined,
                        extractedText = note,
                        pageCount = pageCount
                    )
                } catch (e: Exception) {
                    renderedBitmaps.forEach { if (!it.isRecycled) it.recycle() }
                    throw e
                }
            }
        }
    }

    suspend fun saveTextToLibraryFile(context: Context, text: String): String? =
        withContext(Dispatchers.IO) {
            if (text.isBlank()) return@withContext null
            runCatching {
                val dir = File(context.applicationContext.filesDir, "chat_docs").apply { mkdirs() }
                val file = File(dir, "doc_${UUID.randomUUID()}.txt")
                file.writeText(text.take(MAX_EXTRACTED_CHARS), Charsets.UTF_8)
                file.absolutePath
            }.getOrNull()
        }

    suspend fun loadSavedDocumentAsAttachment(
        context: Context,
        record: SavedDocumentRecord
    ): Result<PendingAttachment> = withContext(Dispatchers.IO) {
        try {
            val kind = runCatching { AttachmentKind.valueOf(record.kindName) }
                .getOrDefault(AttachmentKind.TEXT)
            val bitmap = record.previewPath?.let { ImageStorageHelper.loadBitmapFromPath(it, maxDim = 1024) }
            val text = record.textFilePath
                ?.takeIf { it.isNotBlank() }
                ?.let { path -> File(path).takeIf { it.exists() }?.readText(Charsets.UTF_8) }
                ?: record.snippet.takeIf { it.isNotBlank() }
            if (bitmap == null && text.isNullOrBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("O conteúdo deste documento não está mais disponível no aparelho.")
                )
            }
            Result.success(
                PendingAttachment(
                    displayName = record.displayName,
                    kind = kind,
                    extension = record.extension,
                    fileSizeBytes = record.fileSizeBytes,
                    localPath = record.previewPath,
                    bitmap = bitmap,
                    extractedText = text,
                    pageCount = record.pageCount,
                    rowCount = record.rowCount
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseWordFile(
        file: File,
        displayName: String,
        ext: String,
        sizeBytes: Long
    ): PendingAttachment {
        val text = if (ext == "docx" || looksLikeZip(file)) {
            FileInputStream(file).use { extractDocxText(it) }
        } else {
            // Legacy binary .doc fallback: extract readable runs without crashing
            val raw = extractPrintableStringsFromBinary(file.readBytes())
            if (raw.length >= 20) raw
            else throw IllegalStateException("Formato .doc antigo não suportado diretamente. Salve como .docx ou PDF e tente novamente.")
        }

        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            throw IllegalStateException("Não foi possível extrair texto deste documento Word.")
        }
        return PendingAttachment(
            displayName = displayName,
            kind = AttachmentKind.WORD,
            extension = ext.ifBlank { "docx" },
            fileSizeBytes = sizeBytes,
            extractedText = cleanText.take(MAX_EXTRACTED_CHARS)
        )
    }

    private fun parseCsvFile(
        file: File,
        displayName: String,
        ext: String,
        sizeBytes: Long
    ): PendingAttachment {
        val raw = file.readText(Charsets.UTF_8).replace("\uFEFF", "")
        val (formatted, rowCount) = formatCsvPreview(raw, MAX_EXTRACTED_CHARS)
        if (formatted.isBlank()) {
            throw IllegalStateException("O arquivo CSV está vazio.")
        }
        return PendingAttachment(
            displayName = displayName,
            kind = AttachmentKind.CSV,
            extension = ext.ifBlank { "csv" },
            fileSizeBytes = sizeBytes,
            extractedText = formatted,
            rowCount = rowCount
        )
    }

    private fun parseTextFile(
        file: File,
        displayName: String,
        ext: String,
        sizeBytes: Long
    ): PendingAttachment {
        val safeExt = ext.ifBlank { "txt" }
        if (isLikelyBinaryExtension(safeExt)) {
            return PendingAttachment(
                displayName = displayName,
                kind = AttachmentKind.TEXT,
                extension = safeExt,
                fileSizeBytes = sizeBytes,
                extractedText = "Arquivo do dispositivo anexado: \"$displayName\" (formato .$safeExt, ${sizeBytes / 1024L} KB). " +
                    "O conteúdo binário não foi convertido em texto, mas você pode comentar ou ajudar o usuário com base no nome e formato do arquivo."
            )
        }
        val raw = runCatching { file.readText(Charsets.UTF_8).trim() }.getOrDefault("")
        val looksBinary = raw.isEmpty() || raw.count { it == '\u0000' || it == '\uFFFD' } > (raw.length / 8).coerceAtLeast(3)
        if (looksBinary) {
            return PendingAttachment(
                displayName = displayName,
                kind = AttachmentKind.TEXT,
                extension = safeExt,
                fileSizeBytes = sizeBytes,
                extractedText = "Arquivo do dispositivo anexado: \"$displayName\" (formato .$safeExt, ${sizeBytes / 1024L} KB). " +
                    "Este arquivo parece ser binário ou codificado em um formato proprietário."
            )
        }
        return PendingAttachment(
            displayName = displayName,
            kind = AttachmentKind.TEXT,
            extension = safeExt,
            fileSizeBytes = sizeBytes,
            extractedText = raw.take(MAX_EXTRACTED_CHARS)
        )
    }

    private fun looksLikeZip(file: File): Boolean = try {
        FileInputStream(file).use { fis ->
            val header = ByteArray(4)
            fis.read(header) == 4 &&
                header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
        }
    } catch (_: Exception) {
        false
    }

    fun extractDocxText(zipInput: InputStream): String {
        ZipInputStream(zipInput).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val name = entry.name.replace('\\', '/')
                if (name == "word/document.xml") {
                    val xmlBytes = readBounded(zis, MAX_ZIP_ENTRY_BYTES)
                    return parseDocxDocumentXml(xmlBytes)
                }
                zis.closeEntry()
            }
        }
        throw IllegalStateException("Documento Word (.docx) inválido: word/document.xml não encontrado.")
    }

    internal fun parseDocxDocumentXml(xmlBytes: ByteArray): String {
        val factory = XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = true
        }
        val parser = factory.newPullParser().apply {
            // KXmlParser does not support Apache/SAX feature URIs; disable DOCDECL explicitly instead.
            runCatching { setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false) }
            runCatching { setFeature(XmlPullParser.FEATURE_VALIDATION, false) }
        }
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        val out = StringBuilder()
        var inText = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "t" -> inText = true
                    "tab" -> out.append('\t')
                    "br", "cr" -> out.append('\n')
                }
                XmlPullParser.TEXT -> {
                    if (inText) {
                        out.append(parser.text.orEmpty())
                        if (out.length > MAX_EXTRACTED_CHARS * 2) break
                    }
                }
                XmlPullParser.END_TAG -> when (parser.name) {
                    "t" -> inText = false
                    "p" -> if (out.isNotEmpty() && !out.endsWith("\n")) out.append('\n')
                }
            }
            event = parser.next()
        }
        return out.toString()
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
            .take(MAX_EXTRACTED_CHARS)
    }

    internal fun formatCsvPreview(rawCsv: String, maxChars: Int = MAX_EXTRACTED_CHARS): Pair<String, Int> {
        val lines = rawCsv.lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() }
            .toList()
        if (lines.isEmpty()) return "" to 0

        val firstLine = lines.first()
        val delimiter = if (firstLine.count { it == ';' } > firstLine.count { it == ',' }) ';' else ','
        val colCount = firstLine.split(delimiter).size

        val sb = StringBuilder()
        sb.appendLine("Tabela CSV (${lines.size} linhas, ~$colCount colunas, separador '$delimiter'):")
        for (line in lines) {
            if (sb.length + line.length + 1 > maxChars) {
                sb.appendLine("... (truncado para caber no limite de leitura)")
                break
            }
            sb.appendLine(line)
        }
        return sb.toString().trim() to lines.size
    }

    private fun readBounded(input: InputStream, limitBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > limitBytes) {
                throw IllegalArgumentException("Conteúdo interno do documento excede o limite de segurança.")
            }
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    private fun extractPrintableStringsFromBinary(bytes: ByteArray): String {
        val sb = StringBuilder()
        val current = StringBuilder()
        for (b in bytes) {
            val ch = b.toInt() and 0xFF
            if (ch in 32..126 || ch == 10 || ch == 13 || ch == 9) {
                current.append(ch.toChar())
            } else {
                if (current.length >= 6) {
                    sb.append(current).append('\n')
                    if (sb.length >= MAX_EXTRACTED_CHARS) break
                }
                current.clear()
            }
        }
        if (current.length >= 6 && sb.length < MAX_EXTRACTED_CHARS) {
            sb.append(current)
        }
        return sb.toString().trim().take(MAX_EXTRACTED_CHARS)
    }
}
