package com.example.mina

import com.example.mina.data.AttachmentKind
import com.example.mina.data.DocumentAttachmentHelper
import com.example.mina.data.PendingAttachment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DocumentAttachmentHelperTest {

    @Test
    fun detectKind_identifiesImagesPdfWordCsvAndText() {
        assertEquals(AttachmentKind.IMAGE, DocumentAttachmentHelper.detectKind("image/jpeg", "jpg"))
        assertEquals(AttachmentKind.IMAGE, DocumentAttachmentHelper.detectKind("", "heic"))
        assertEquals(AttachmentKind.IMAGE, DocumentAttachmentHelper.detectKind("image/webp", "webp"))
        assertEquals(AttachmentKind.PDF, DocumentAttachmentHelper.detectKind("application/pdf", "pdf"))
        assertEquals(
            AttachmentKind.WORD,
            DocumentAttachmentHelper.detectKind(
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "docx"
            )
        )
        assertEquals(AttachmentKind.WORD, DocumentAttachmentHelper.detectKind("application/msword", "doc"))
        assertEquals(AttachmentKind.CSV, DocumentAttachmentHelper.detectKind("text/csv", "csv"))
        assertEquals(AttachmentKind.CSV, DocumentAttachmentHelper.detectKind("", "csv"))
        assertEquals(AttachmentKind.TEXT, DocumentAttachmentHelper.detectKind("text/plain", "txt"))
    }

    @Test
    fun formatCsvPreview_detectsSemicolonAndCommaAndCountsRows() {
        val brCsv = "Nome;Idade;Cidade\nMina;22;São Paulo\nAlex;25;Curitiba\n"
        val (formattedBr, rowsBr) = DocumentAttachmentHelper.formatCsvPreview(brCsv)
        assertEquals(3, rowsBr)
        assertTrue(formattedBr.contains("separador ';'"))
        assertTrue(formattedBr.contains("Mina;22;São Paulo"))

        val usCsv = "item,price\nSakura,10\nChá,8\n"
        val (formattedUs, rowsUs) = DocumentAttachmentHelper.formatCsvPreview(usCsv)
        assertEquals(3, rowsUs)
        assertTrue(formattedUs.contains("separador ','"))
    }

    @Test
    fun extractDocxText_readsParagraphsTabsAndBreaksFromZip() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p><w:r><w:t>Olá Mina!</w:t></w:r></w:p>
                <w:p><w:r><w:t>Item</w:t><w:tab/><w:t>Valor</w:t><w:br/><w:t>Resumo concluído.</w:t></w:r></w:p>
              </w:body>
            </w:document>
        """.trimIndent()

        val zipBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("word/document.xml"))
                zos.write(xml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            baos.toByteArray()
        }

        val extracted = DocumentAttachmentHelper.extractDocxText(ByteArrayInputStream(zipBytes))
        assertTrue(extracted.contains("Olá Mina!"))
        assertTrue(extracted.contains("Item\tValor"))
        assertTrue(extracted.contains("Resumo concluído."))
    }

    @Test
    fun buildPromptContext_includesMetadataAndExtractedContent() {
        val doc = PendingAttachment(
            displayName = "vendas_2026.csv",
            kind = AttachmentKind.CSV,
            extension = "csv",
            fileSizeBytes = 2048L,
            extractedText = "Produto;Total\nPlano Pro;1200",
            rowCount = 2
        )
        val context = doc.buildPromptContext().orEmpty()
        assertTrue(context.contains("vendas_2026.csv"))
        assertTrue(context.contains("2 linhas"))
        assertTrue(context.contains("Plano Pro;1200"))
    }
}
