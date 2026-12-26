package com.example

import com.example.core.ai.RdAiErrorFormatter
import com.example.feature.ai.RdInlineSpan
import com.example.feature.ai.RdMarkdownBlock
import com.example.feature.ai.RdMarkdownParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class RdMarkdownParserTest {

    @Test
    fun parseHeadingsAndDividers() {
        val md = """
            # Judul Besar
            ## Subjudul
            ### Konsep Dasar Investasi
            ---
            Paragraf isi.
        """.trimIndent()

        val blocks = RdMarkdownParser.parse(md)
        assertEquals(5, blocks.size)
        assertEquals(1, (blocks[0] as RdMarkdownBlock.Heading).level)
        assertEquals(2, (blocks[1] as RdMarkdownBlock.Heading).level)
        assertEquals(3, (blocks[2] as RdMarkdownBlock.Heading).level)
        assertTrue(blocks[3] is RdMarkdownBlock.Divider)
        assertTrue(blocks[4] is RdMarkdownBlock.Paragraph)
    }

    @Test
    fun parseNestedBoldAndItalicFromRealScreenshotBug() {
        val line = "1. **Prinsip *High Risk, High Return***"
        val blocks = RdMarkdownParser.parse(line)
        val item = blocks.single() as RdMarkdownBlock.NumberedItem
        assertEquals("1.", item.marker)
        val bold = item.content.single() as RdInlineSpan.Bold
        assertTrue(bold.children.any { it is RdInlineSpan.Italic })
        val plain = RdMarkdownParser.toPlainText(line)
        assertFalse("Raw asterisk leaked: $plain", plain.contains('*'))
        assertEquals("1. Prinsip High Risk, High Return", plain)
    }

    @Test
    fun parseBoldWrappingParenthesizedItalic() {
        val line = "2. **Pertumbuhan Majemuk (*Compound Growth*)**"
        val plain = RdMarkdownParser.toPlainText(line)
        assertFalse("Raw asterisk leaked: $plain", plain.contains('*'))
        assertEquals("2. Pertumbuhan Majemuk (Compound Growth)", plain)
    }

    @Test
    fun preservesMathOperatorsCurrencyPercentagesAndSnakeCase() {
        val line = "Hitung 5 * 4 = 20, zakat 2,5% dari Rp2.500.000, saldo > 0, x < 10, field total_saldo_idr."
        val plain = RdMarkdownParser.toPlainText(line)
        assertTrue(plain.contains("5 * 4 = 20"))
        assertTrue(plain.contains("2,5%"))
        assertTrue(plain.contains("Rp2.500.000"))
        assertTrue(plain.contains("saldo > 0"))
        assertTrue(plain.contains("x < 10"))
        assertTrue(plain.contains("total_saldo_idr"))
    }

    @Test
    fun convertsLatexMathCleanly() {
        val md = "Rumus: \\frac{a}{b} \\times 100\\% \\approx 25\\%"
        val blocks = RdMarkdownParser.parse(md)
        val plain = RdMarkdownParser.toPlainText(md)
        assertTrue(blocks.isNotEmpty())
        assertTrue(plain.contains("(a / b)"))
        assertTrue(plain.contains("×"))
        assertTrue(plain.contains("≈"))
        assertFalse(plain.contains("\\frac"))
    }

    @Test
    fun parsesTablesAndNestedLists() {
        val md = """
            | Instrumen | Risiko | Akad |
            | --- | --- | --- |
            | Sukuk | Rendah | Ijarah |
            | Reksa Dana Syariah | Menengah | Wakalah |

            - Utama
              - Sub item
        """.trimIndent()
        val blocks = RdMarkdownParser.parse(md)
        val table = blocks.first() as RdMarkdownBlock.Table
        assertEquals(3, table.headers.size)
        assertEquals(2, table.rows.size)
        val bullets = blocks.filterIsInstance<RdMarkdownBlock.BulletItem>()
        assertEquals(2, bullets.size)
        assertEquals(0, bullets[0].level)
        assertEquals(1, bullets[1].level)
    }

    @Test
    fun blocksUnsafeLinkSchemesAndAllowsHttps() {
        val md = "Aman: [RD Finance](https://finance.rahmatdarmawan.com) dan berbahaya: [klik](javascript:alert(1))"
        val blocks = RdMarkdownParser.parse(md)
        val para = blocks.single() as RdMarkdownBlock.Paragraph
        val links = para.content.filterIsInstance<RdInlineSpan.Link>()
        assertEquals(1, links.size)
        assertEquals("https://finance.rahmatdarmawan.com", links.single().url)
        val plain = RdMarkdownParser.toPlainText(md)
        assertFalse(plain.contains("javascript:"))
        assertTrue(plain.contains("klik"))
    }

    @Test
    fun stabilizesIncompleteStreamingMarkdown() {
        val partialHeading = "Pembukaan\n###"
        val stabilizedHeading = RdMarkdownParser.stabilizeStreamingMarkdown(partialHeading)
        assertFalse(stabilizedHeading.endsWith("###"))

        val partialBold = "Ini teks **sedang diketik"
        val blocks = RdMarkdownParser.parse(partialBold, isStreaming = true)
        val plain = RdMarkdownParser.toPlainText(RdMarkdownParser.stabilizeStreamingMarkdown(partialBold))
        assertTrue(blocks.isNotEmpty())
        assertFalse("Unclosed bold leaked: $plain", plain.contains("**"))

        val partialFence = "Contoh:\n```kotlin\nval x = 1"
        val codeBlocks = RdMarkdownParser.parse(partialFence, isStreaming = true)
        assertTrue(codeBlocks.any { it is RdMarkdownBlock.CodeBlock })
    }

    @Test
    fun stripsAccidentalHtmlMarkupWithoutDamagingComparisons() {
        val md = "Nilai <b>penting</b><br/>jika saldo > 0 dan beban < 100."
        val plain = RdMarkdownParser.toPlainText(md)
        assertFalse(plain.contains("<b>"))
        assertFalse(plain.contains("<br/>"))
        assertTrue(plain.contains("saldo > 0"))
        assertTrue(plain.contains("beban < 100"))
    }

    @Test
    fun parsesCodeBlockAndBlockquote() {
        val md = """
            > Utamakan dana darurat sebelum investasi.

            ```text
            Pemasukan - Pengeluaran = Surplus
            ```
        """.trimIndent()
        val blocks = RdMarkdownParser.parse(md)
        assertTrue(blocks[0] is RdMarkdownBlock.Quote)
        assertTrue(blocks[1] is RdMarkdownBlock.CodeBlock)
    }

    @Test
    fun errorFormatterNeverLeaksRawInternalDetails() {
        val unknown = RuntimeException("InternalStackTrace: key=secret_value_123 json={bad}")
        val msg = RdAiErrorFormatter.toUserMessage(unknown)
        assertFalse(msg.contains("secret_value_123"))
        assertFalse(msg.contains("InternalStackTrace"))
        val offline = RdAiErrorFormatter.toUserMessage(IOException("Unable to resolve host"))
        assertTrue(offline.contains("offline"))
    }
}
