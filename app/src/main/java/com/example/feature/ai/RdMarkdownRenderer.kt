package com.example.feature.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ForestInk
import com.example.ui.theme.RdGreen
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdMint
import com.example.ui.theme.RdPaper
import com.example.ui.theme.TabularAmountStyle

// ============================================================================
// Pure Kotlin Markdown AST & Parser (unit-testable, zero external deps)
// ============================================================================

sealed interface RdMarkdownBlock {
    data class Heading(val level: Int, val content: List<RdInlineSpan>) : RdMarkdownBlock
    data class Paragraph(val content: List<RdInlineSpan>) : RdMarkdownBlock
    data class BulletItem(val level: Int, val content: List<RdInlineSpan>) : RdMarkdownBlock
    data class NumberedItem(val level: Int, val marker: String, val content: List<RdInlineSpan>) : RdMarkdownBlock
    data class Quote(val content: List<RdInlineSpan>) : RdMarkdownBlock
    data class CodeBlock(val language: String, val code: String) : RdMarkdownBlock
    data class Table(val headers: List<List<RdInlineSpan>>, val rows: List<List<List<RdInlineSpan>>>) : RdMarkdownBlock
    data object Divider : RdMarkdownBlock
}

sealed interface RdInlineSpan {
    data class Plain(val text: String) : RdInlineSpan
    data class Bold(val children: List<RdInlineSpan>) : RdInlineSpan
    data class Italic(val children: List<RdInlineSpan>) : RdInlineSpan
    data class BoldItalic(val children: List<RdInlineSpan>) : RdInlineSpan
    data class Strike(val children: List<RdInlineSpan>) : RdInlineSpan
    data class Code(val text: String) : RdInlineSpan
    data class Link(val label: String, val url: String) : RdInlineSpan
}

object RdMarkdownParser {

    private val headingRegex = Regex("^(#{1,6})\\s+(.+)$")
    private val dividerRegex = Regex("^\\s*(?:---+|\u2014\u2014+|\\*\\*\\*+|___+)\\s*$")
    private val orderedItemRegex = Regex("^(\\s*)(\\d+\\.)\\s+(.+)$")
    private val bulletItemRegex = Regex("^(\\s*)[-*+•]\\s+(.+)$")
    private val tableSeparatorRegex = Regex("^\\s*\\|?\\s*:?-{2,}:?(?:\\s*\\|\\s*:?-{2,}:?)*\\s*\\|?\\s*$")
    private val safeHtmlTagRegex = Regex("</?(?:br|p|div|span|b|strong|i|em|u|s|del|ul|ol|li|h[1-6]|hr|blockquote|code|pre|table|thead|tbody|tr|th|td)(?:\\s[^>]*)?/?>", RegexOption.IGNORE_CASE)
    private val brTagRegex = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
    private val urlSchemeRegex = Regex("^(https?://)[^\\s<>\"']+$", RegexOption.IGNORE_CASE)
    private val mathFractionRegex = Regex("\\\\frac\\{([^{}]+)\\}\\{([^{}]+)\\}")
    private val mathDisplayRegex = Regex("\\$\\$(.+?)\\$\\$", RegexOption.DOT_MATCHES_ALL)
    private val mathBlockBracketRegex = Regex("\\\\\\[(.+?)\\\\\\]", RegexOption.DOT_MATCHES_ALL)
    private val mathInlineParenRegex = Regex("\\\\\\((.+?)\\\\\\)", RegexOption.DOT_MATCHES_ALL)
    private val mathInlineDollarRegex = Regex("(?<!\\\\)\\$(?!\\s)([^$\\n]{1,64}?)(?<!\\s)(?<!\\\\)\\$(?!\\d)")

    /**
     * Stabilizes partial markdown text during streaming so incomplete heading markers,
     * unclosed bold/italic delimiters, or partial fenced code blocks never flicker raw syntax.
     */
    fun stabilizeStreamingMarkdown(raw: String): String {
        if (raw.isEmpty()) return raw
        var text = raw.replace("\r\n", "\n")

        // Trim a dangling lone heading prefix on the very last line (e.g. "###")
        val lastLineStart = text.lastIndexOf('\n') + 1
        val lastLine = text.substring(lastLineStart)
        if (lastLine.matches(Regex("^\\s*#{1,6}\\s*$"))) {
            text = text.substring(0, lastLineStart).trimEnd('\n')
        } else if (lastLine.matches(Regex("^\\s*[-*_]{1,2}\\s*$"))) {
            text = text.substring(0, lastLineStart).trimEnd('\n')
        } else if (lastLine.startsWith("|") && lastLine.indexOf('|', startIndex = 1) < 0 && text.contains("\n")) {
            // Incomplete partial table row currently arriving
            text = text.substring(0, lastLineStart).trimEnd('\n')
        }

        // Balance an unclosed fenced code block while streaming
        val fenceCount = Regex("```").findAll(text).count()
        if (fenceCount % 2 == 1) {
            return "$text\n```"
        }

        // Balance dangling ** or * or ` at the end of the active streaming paragraph
        val activeParaStart = text.lastIndexOf("\n\n").let { if (it >= 0) it + 2 else 0 }
        val activePrefix = text.substring(0, activeParaStart)
        var active = text.substring(activeParaStart)

        if (active.count { it == '`' } % 2 == 1) {
            active = active.dropLast(if (active.endsWith("`")) 1 else 0)
        } else {
            val boldMarkers = Regex("\\*\\*").findAll(active).count()
            if (boldMarkers % 2 == 1) {
                active = "$active**"
            } else {
                val singleStars = countStandaloneStars(active)
                if (singleStars % 2 == 1) {
                    val lastStar = active.lastIndexOf('*')
                    if (lastStar >= 0) {
                        val before = active.substring(0, lastStar)
                        val after = active.substring(lastStar + 1)
                        if (after.isNotBlank() && !after.startsWith(" ")) {
                            active = "$active*"
                        } else {
                            active = before + after
                        }
                    }
                }
            }
        }
        return activePrefix + active
    }

    private fun countStandaloneStars(s: String): Int {
        var count = 0
        var i = 0
        while (i < s.length) {
            if (s[i] == '*') {
                val nextStar = i + 1 < s.length && s[i + 1] == '*'
                val prevStar = i > 0 && s[i - 1] == '*'
                if (!nextStar && !prevStar) {
                    // Treat "5 * 3" (spaces on both sides) as a multiplication operator, not italic
                    val prevSpace = i == 0 || s[i - 1].isWhitespace()
                    val nextSpace = i + 1 >= s.length || s[i + 1].isWhitespace()
                    if (!(prevSpace && nextSpace)) {
                        count++
                    }
                } else if (nextStar) {
                    i++ // skip pair
                }
            }
            i++
        }
        return count
    }

    /** Parses full Markdown into structured Compose-ready blocks. */
    fun parse(rawInput: String, isStreaming: Boolean = false): List<RdMarkdownBlock> {
        val prepared = if (isStreaming) stabilizeStreamingMarkdown(rawInput) else rawInput
        if (prepared.isBlank()) return emptyList()

        val normalized = normalizeMathAndSafeHtml(prepared.replace("\r\n", "\n"))
        val lines = normalized.split('\n')
        val blocks = mutableListOf<RdMarkdownBlock>()
        val paragraphBuffer = mutableListOf<String>()

        fun flushParagraph() {
            if (paragraphBuffer.isNotEmpty()) {
                val text = paragraphBuffer.joinToString("\n").trim()
                if (text.isNotEmpty()) {
                    blocks.add(RdMarkdownBlock.Paragraph(parseInline(text)))
                }
                paragraphBuffer.clear()
            }
        }

        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            // 1. Blank line
            if (trimmed.isEmpty()) {
                flushParagraph()
                i++
                continue
            }

            // 2. Fenced code block
            if (trimmed.startsWith("```")) {
                flushParagraph()
                val lang = trimmed.removePrefix("```").trim()
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines.add(lines[i])
                    i++
                }
                if (i < lines.size) i++ // skip closing fence
                blocks.add(RdMarkdownBlock.CodeBlock(lang, codeLines.joinToString("\n")))
                continue
            }

            // 3. Horizontal divider
            if (dividerRegex.matches(trimmed)) {
                flushParagraph()
                blocks.add(RdMarkdownBlock.Divider)
                i++
                continue
            }

            // 4. ATX Heading (#, ##, ###)
            headingRegex.matchEntire(trimmed)?.let { match ->
                flushParagraph()
                val level = match.groupValues[1].length.coerceIn(1, 4)
                val titleText = match.groupValues[2].trim().trimEnd('#').trim()
                blocks.add(RdMarkdownBlock.Heading(level, parseInline(titleText)))
                i++
                continue
            }

            // 5. Markdown Table (header + separator + data rows)
            if (trimmed.contains("|") && i + 1 < lines.size && tableSeparatorRegex.matches(lines[i + 1].trim())) {
                flushParagraph()
                val headerCells = splitTableRow(trimmed).map { parseInline(it) }
                i += 2 // skip header and separator
                val dataRows = mutableListOf<List<List<RdInlineSpan>>>()
                while (i < lines.size) {
                    val rowTrimmed = lines[i].trim()
                    if (rowTrimmed.isEmpty() || !rowTrimmed.contains("|")) break
                    dataRows.add(splitTableRow(rowTrimmed).map { parseInline(it) })
                    i++
                }
                if (headerCells.isNotEmpty()) {
                    blocks.add(RdMarkdownBlock.Table(headerCells, dataRows))
                }
                continue
            }

            // 6. Blockquote
            if (trimmed.startsWith(">")) {
                flushParagraph()
                val quoteLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    quoteLines.add(lines[i].trim().removePrefix(">").trim())
                    i++
                }
                blocks.add(RdMarkdownBlock.Quote(parseInline(quoteLines.joinToString("\n"))))
                continue
            }

            // 7. Ordered list item
            orderedItemRegex.matchEntire(line)?.let { match ->
                flushParagraph()
                val indentLevel = (match.groupValues[1].replace("\t", "  ").length / 2).coerceIn(0, 3)
                val marker = match.groupValues[2]
                val itemText = match.groupValues[3].trim()
                blocks.add(RdMarkdownBlock.NumberedItem(indentLevel, marker, parseInline(itemText)))
                i++
                continue
            }

            // 8. Bullet list item
            bulletItemRegex.matchEntire(line)?.let { match ->
                flushParagraph()
                val indentLevel = (match.groupValues[1].replace("\t", "  ").length / 2).coerceIn(0, 3)
                val itemText = match.groupValues[2].trim()
                blocks.add(RdMarkdownBlock.BulletItem(indentLevel, parseInline(itemText)))
                i++
                continue
            }

            // 9. Regular paragraph line
            paragraphBuffer.add(line.trimEnd())
            i++
        }

        flushParagraph()
        return blocks
    }

    /** Converts Markdown into clean plain text suitable for Copy / Share actions. */
    fun toPlainText(rawInput: String): String {
        val blocks = parse(rawInput, isStreaming = false)
        if (blocks.isEmpty()) return rawInput.trim()
        return blocks.joinToString("\n\n") { block ->
            when (block) {
                is RdMarkdownBlock.Heading -> spansToPlain(block.content)
                is RdMarkdownBlock.Paragraph -> spansToPlain(block.content)
                is RdMarkdownBlock.BulletItem -> "${"  ".repeat(block.level)}• ${spansToPlain(block.content)}"
                is RdMarkdownBlock.NumberedItem -> "${"  ".repeat(block.level)}${block.marker} ${spansToPlain(block.content)}"
                is RdMarkdownBlock.Quote -> "\"${spansToPlain(block.content)}\""
                is RdMarkdownBlock.CodeBlock -> block.code
                is RdMarkdownBlock.Table -> buildString {
                    appendLine(block.headers.joinToString(" | ") { spansToPlain(it) })
                    block.rows.forEach { row ->
                        appendLine(row.joinToString(" | ") { spansToPlain(it) })
                    }
                }.trimEnd()
                RdMarkdownBlock.Divider -> "────────"
            }
        }
    }

    private fun spansToPlain(spans: List<RdInlineSpan>): String = buildString {
        spans.forEach { span ->
            when (span) {
                is RdInlineSpan.Plain -> append(span.text)
                is RdInlineSpan.Bold -> append(spansToPlain(span.children))
                is RdInlineSpan.Italic -> append(spansToPlain(span.children))
                is RdInlineSpan.BoldItalic -> append(spansToPlain(span.children))
                is RdInlineSpan.Strike -> append(spansToPlain(span.children))
                is RdInlineSpan.Code -> append(span.text)
                is RdInlineSpan.Link -> append("${span.label} (${span.url})")
            }
        }
    }

    private fun splitTableRow(row: String): List<String> {
        val stripped = row.trim().removePrefix("|").removeSuffix("|")
        return stripped.split("|").map { it.trim() }
    }

    private fun normalizeMathAndSafeHtml(input: String): String {
        var text = input
            .replace(brTagRegex, "\n")
            .replace(safeHtmlTagRegex, "")

        // Decode common HTML entities safely
        text = text
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")

        // Convert LaTeX delimiters to clean readable text while preserving financial "$" like "$100"
        text = mathBlockBracketRegex.replace(text) { simplifyLatex(it.groupValues[1]) }
        text = mathDisplayRegex.replace(text) { simplifyLatex(it.groupValues[1]) }
        text = mathInlineParenRegex.replace(text) { simplifyLatex(it.groupValues[1]) }
        text = mathInlineDollarRegex.replace(text) { match ->
            val inner = match.groupValues[1]
            // Leave literal currency like "$50 - $100" alone unless it contains LaTeX commands or math ops
            if (inner.contains("\\") || inner.contains("^") || inner.contains("_") || inner.contains("=")) {
                simplifyLatex(inner)
            } else {
                match.value
            }
        }
        // Also clean bare LaTeX commands emitted without delimiters (e.g. \frac{a}{b} \times 100\%)
        if (text.contains("\\frac{") || text.contains("\\times") || text.contains("\\div") ||
            text.contains("\\approx") || text.contains("\\leq") || text.contains("\\geq") ||
            text.contains("\\neq") || text.contains("\\pm") || text.contains("\\%")
        ) {
            text = simplifyLatex(text, stripBraces = false)
        }
        return text
    }

    private fun simplifyLatex(expr: String, stripBraces: Boolean = true): String {
        var s = expr.trim()
        repeat(3) {
            s = mathFractionRegex.replace(s) { "(${it.groupValues[1].trim()} / ${it.groupValues[2].trim()})" }
        }
        s = s
            .replace("\\times", "×")
            .replace("\\cdot", "·")
            .replace("\\div", "÷")
            .replace("\\approx", "≈")
            .replace("\\neq", "≠")
            .replace("\\leq", "≤")
            .replace("\\le", "≤")
            .replace("\\geq", "≥")
            .replace("\\ge", "≥")
            .replace("\\pm", "±")
            .replace("\\rightarrow", "→")
            .replace("\\to", "→")
            .replace("\\%", "%")
        if (stripBraces) {
            s = s.replace("\\text{", "")
                .replace("\\mathrm{", "")
                .replace("{", "")
                .replace("}", "")
        }
        return s.trim()
    }

    /**
     * Recursive inline tokenizer supporting nested combinations like:
     * **Prinsip *High Risk, High Return*** and **Bunga Majemuk (*Compound Interest*)**
     * while preserving literal multiplication stars (5 * 3), snake_case identifiers, and Rupiah strings.
     */
    fun parseInline(text: String): List<RdInlineSpan> {
        val result = mutableListOf<RdInlineSpan>()
        val plain = StringBuilder()

        fun flushPlain() {
            if (plain.isNotEmpty()) {
                result.add(RdInlineSpan.Plain(plain.toString()))
                plain.clear()
            }
        }

        var i = 0
        val n = text.length
        while (i < n) {
            val ch = text[i]

            // Escaped character \* \_ \`
            if (ch == '\\' && i + 1 < n && text[i + 1] in listOf('*', '_', '`', '#', '[', ']', '~')) {
                plain.append(text[i + 1])
                i += 2
                continue
            }

            // Inline code `...`
            if (ch == '`') {
                val close = text.indexOf('`', startIndex = i + 1)
                if (close > i + 1) {
                    flushPlain()
                    result.add(RdInlineSpan.Code(text.substring(i + 1, close)))
                    i = close + 1
                    continue
                }
            }

            // Markdown link [label](url) — strictly allow only http/https
            if (ch == '[') {
                val closeBracket = text.indexOf(']', startIndex = i + 1)
                if (closeBracket > i + 1 && closeBracket + 1 < n && text[closeBracket + 1] == '(') {
                    val closeParen = text.indexOf(')', startIndex = closeBracket + 2)
                    if (closeParen > closeBracket + 2) {
                        val label = text.substring(i + 1, closeBracket).trim()
                        val url = text.substring(closeBracket + 2, closeParen).trim()
                        if (urlSchemeRegex.matches(url)) {
                            flushPlain()
                            result.add(RdInlineSpan.Link(label.ifEmpty { url }, url))
                            i = closeParen + 1
                            continue
                        } else {
                            // Unsafe URL scheme (e.g., javascript:, data:) — keep only safe label text
                            flushPlain()
                            plain.append(label)
                            i = closeParen + 1
                            continue
                        }
                    }
                }
            }

            // Bare URL https://... or http://...
            if (text.startsWith("https://", i, ignoreCase = true) || text.startsWith("http://", i, ignoreCase = true)) {
                var end = i
                while (end < n && !text[end].isWhitespace() && text[end] !in listOf(')', ']', '>', '"', '\'')) {
                    end++
                }
                var url = text.substring(i, end)
                while (url.endsWith(".") || url.endsWith(",") || url.endsWith(";") || url.endsWith(":")) {
                    url = url.dropLast(1)
                    end--
                }
                if (urlSchemeRegex.matches(url)) {
                    flushPlain()
                    result.add(RdInlineSpan.Link(url, url))
                    i = end
                    continue
                }
            }

            // Bold+Italic ***...***
            if (text.startsWith("***", i)) {
                val close = findClosingDelimiter(text, "***", i + 3)
                if (close > i + 3) {
                    flushPlain()
                    result.add(RdInlineSpan.BoldItalic(parseInline(text.substring(i + 3, close))))
                    i = close + 3
                    continue
                }
            }

            // Bold **...** (handles inner *italic* ending together, e.g., **Prinsip *High Risk***)
            if (text.startsWith("**", i) && i + 2 < n && !text[i + 2].isWhitespace()) {
                val close = findClosingBoldDelimiter(text, i + 2)
                if (close > i + 2) {
                    flushPlain()
                    result.add(RdInlineSpan.Bold(parseInline(text.substring(i + 2, close))))
                    i = close + 2
                    continue
                }
            }

            // Strikethrough ~~...~~
            if (text.startsWith("~~", i) && i + 2 < n && !text[i + 2].isWhitespace()) {
                val close = text.indexOf("~~", startIndex = i + 2)
                if (close > i + 2) {
                    flushPlain()
                    result.add(RdInlineSpan.Strike(parseInline(text.substring(i + 2, close))))
                    i = close + 2
                    continue
                }
            }

            // Italic *...* (only when not a multiplication operator like "5 * 3")
            if (ch == '*' && i + 1 < n && !text[i + 1].isWhitespace() && text[i + 1] != '*') {
                val close = findClosingSingleStar(text, i + 1)
                if (close > i + 1) {
                    flushPlain()
                    result.add(RdInlineSpan.Italic(parseInline(text.substring(i + 1, close))))
                    i = close + 1
                    continue
                }
            }

            // Underscore bold __...__ (only at word boundaries so snake_case stays intact)
            if (text.startsWith("__", i) && isWordBoundaryBefore(text, i) && i + 2 < n && !text[i + 2].isWhitespace()) {
                val close = text.indexOf("__", startIndex = i + 2)
                if (close > i + 2 && isWordBoundaryAfter(text, close + 2)) {
                    flushPlain()
                    result.add(RdInlineSpan.Bold(parseInline(text.substring(i + 2, close))))
                    i = close + 2
                    continue
                }
            }

            // Underscore italic _..._ (strict word boundaries to preserve snake_case)
            if (ch == '_' && isWordBoundaryBefore(text, i) && i + 1 < n && !text[i + 1].isWhitespace() && text[i + 1] != '_') {
                val close = text.indexOf('_', startIndex = i + 1)
                if (close > i + 1 && !text[close - 1].isWhitespace() && isWordBoundaryAfter(text, close + 1)) {
                    flushPlain()
                    result.add(RdInlineSpan.Italic(parseInline(text.substring(i + 1, close))))
                    i = close + 1
                    continue
                }
            }

            plain.append(ch)
            i++
        }

        flushPlain()
        return result
    }

    private fun isWordBoundaryBefore(text: String, idx: Int): Boolean =
        idx == 0 || !text[idx - 1].isLetterOrDigit()

    private fun isWordBoundaryAfter(text: String, idxAfter: Int): Boolean =
        idxAfter >= text.length || !text[idxAfter].isLetterOrDigit()

    private fun findClosingDelimiter(text: String, delim: String, start: Int): Int {
        val idx = text.indexOf(delim, startIndex = start)
        return if (idx > start && !text[idx - 1].isWhitespace()) idx else -1
    }

    /**
     * Finds the matching closing `**` even when the bold span ends right after an italic span
     * (producing `***`, e.g. `**Prinsip *High Risk, High Return***` → outer closes at index+1).
     */
    private fun findClosingBoldDelimiter(text: String, start: Int): Int {
        var i = start
        var innerItalicOpen = false
        while (i < text.length - 1) {
            if (text[i] == '*' && text[i + 1] == '*') {
                val tripleStar = i + 2 < text.length && text[i + 2] == '*'
                if (tripleStar && innerItalicOpen) {
                    // Inner `*` closes at i, outer `**` closes at i + 1
                    return i + 1
                }
                if (!text[i - 1].isWhitespace()) {
                    return i
                }
            } else if (text[i] == '*' && (i == 0 || text[i - 1] != '*') && (i + 1 >= text.length || text[i + 1] != '*')) {
                val prevSpace = i == 0 || text[i - 1].isWhitespace()
                val nextSpace = i + 1 >= text.length || text[i + 1].isWhitespace()
                if (!(prevSpace && nextSpace)) {
                    innerItalicOpen = !innerItalicOpen
                }
            }
            i++
        }
        return -1
    }

    private fun findClosingSingleStar(text: String, start: Int): Int {
        var i = start
        while (i < text.length) {
            if (text[i] == '*') {
                val prevStar = i > 0 && text[i - 1] == '*'
                val nextStar = i + 1 < text.length && text[i + 1] == '*'
                if (!prevStar && !nextStar && !text[i - 1].isWhitespace()) {
                    return i
                }
            }
            i++
        }
        return -1
    }
}

// ============================================================================
// Jetpack Compose Renderer (Editorial RD Finance typography & tables)
// ============================================================================

@Composable
fun RdMarkdownContent(
    markdown: String,
    isStreaming: Boolean,
    modifier: Modifier = Modifier,
    baseStyle: TextStyle = MaterialTheme.typography.bodyMedium.copy(
        lineHeight = 22.sp,
        color = ForestInk
    )
) {
    val blocks = remember(markdown, isStreaming) {
        RdMarkdownParser.parse(markdown, isStreaming = isStreaming)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is RdMarkdownBlock.Heading -> {
                    val headingStyle = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = ForestInk)
                        2 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = ForestInk)
                        else -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = ForestInk)
                    }
                    Spacer(Modifier.height(2.dp))
                    RdRichInlineText(spans = block.content, style = headingStyle)
                }

                is RdMarkdownBlock.Paragraph -> {
                    RdRichInlineText(spans = block.content, style = baseStyle)
                }

                is RdMarkdownBlock.BulletItem -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.level * 16).dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = if (block.level == 0) "•" else "◦",
                            style = baseStyle.copy(fontWeight = FontWeight.Bold, color = RdGreen)
                        )
                        RdRichInlineText(
                            spans = block.content,
                            style = baseStyle,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is RdMarkdownBlock.NumberedItem -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.level * 16).dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = block.marker,
                            style = baseStyle.copy(fontWeight = FontWeight.SemiBold, color = RdGreen).merge(TabularAmountStyle),
                            modifier = Modifier.widthIn(min = 20.dp)
                        )
                        RdRichInlineText(
                            spans = block.content,
                            style = baseStyle,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is RdMarkdownBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .clip(RoundedCornerShape(8.dp))
                            .background(RdMint.copy(alpha = 0.22f))
                            .padding(end = 10.dp, top = 8.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .background(RdGreen, RoundedCornerShape(2.dp))
                        )
                        RdRichInlineText(
                            spans = block.content,
                            style = baseStyle.copy(color = ForestInk.copy(alpha = 0.88f)),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is RdMarkdownBlock.CodeBlock -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = ForestInk.copy(alpha = 0.06f),
                        border = BorderStroke(1.dp, ForestInk.copy(alpha = 0.12f))
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            if (block.language.isNotBlank()) {
                                Text(
                                    text = block.language.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(4.dp))
                            }
                            Text(
                                text = block.code,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 18.sp,
                                    color = ForestInk
                                ),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            )
                        }
                    }
                }

                is RdMarkdownBlock.Table -> {
                    RdMarkdownTable(
                        headers = block.headers,
                        rows = block.rows,
                        baseStyle = baseStyle
                    )
                }

                RdMarkdownBlock.Divider -> {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = ForestInk.copy(alpha = 0.12f)
                    )
                }
            }
        }
    }
}

@Composable
private fun RdMarkdownTable(
    headers: List<List<RdInlineSpan>>,
    rows: List<List<List<RdInlineSpan>>>,
    baseStyle: TextStyle
) {
    val colCount = maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 0)
    if (colCount == 0) return
    val useHorizontalScroll = colCount >= 3

    val tableContent: @Composable () -> Unit = {
        Column {
            Row(
                modifier = Modifier
                    .background(RdLime.copy(alpha = 0.5f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (c in 0 until colCount) {
                    val cellModifier = if (useHorizontalScroll) {
                        Modifier.widthIn(min = 96.dp, max = 160.dp)
                    } else {
                        Modifier.weight(1f)
                    }
                    RdRichInlineText(
                        spans = headers.getOrNull(c).orEmpty(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = ForestInk
                        ),
                        modifier = cellModifier
                    )
                }
            }
            HorizontalDivider(color = ForestInk.copy(alpha = 0.16f))
            rows.forEachIndexed { idx, row ->
                Row(
                    modifier = Modifier
                        .background(if (idx % 2 == 1) RdMint.copy(alpha = 0.14f) else Color.White)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (c in 0 until colCount) {
                        val cellModifier = if (useHorizontalScroll) {
                            Modifier.widthIn(min = 96.dp, max = 160.dp)
                        } else {
                            Modifier.weight(1f)
                        }
                        RdRichInlineText(
                            spans = row.getOrNull(c).orEmpty(),
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = ForestInk,
                                lineHeight = 18.sp
                            ).merge(TabularAmountStyle),
                            modifier = cellModifier
                        )
                    }
                }
                if (idx < rows.lastIndex) {
                    HorizontalDivider(color = ForestInk.copy(alpha = 0.08f))
                }
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = RdPaper,
        border = BorderStroke(1.dp, ForestInk.copy(alpha = 0.16f))
    ) {
        if (useHorizontalScroll) {
            Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                tableContent()
            }
        } else {
            tableContent()
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun RdRichInlineText(
    spans: List<RdInlineSpan>,
    style: TextStyle,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current
    val annotated = remember(spans) { buildAnnotatedFromSpans(spans) }
    val hasLink = remember(annotated) { annotated.getStringAnnotations("URL", 0, annotated.length).isNotEmpty() }

    if (hasLink) {
        ClickableText(
            text = annotated,
            style = style,
            modifier = modifier,
            onClick = { offset ->
                annotated.getStringAnnotations("URL", offset, offset).firstOrNull()?.let { ann ->
                    runCatching { uriHandler.openUri(ann.item) }
                }
            }
        )
    } else {
        Text(
            text = annotated,
            style = style,
            modifier = modifier
        )
    }
}

private fun buildAnnotatedFromSpans(spans: List<RdInlineSpan>): AnnotatedString = buildAnnotatedString {
    fun appendSpans(list: List<RdInlineSpan>) {
        list.forEach { span ->
            when (span) {
                is RdInlineSpan.Plain -> append(span.text)
                is RdInlineSpan.Bold -> {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    appendSpans(span.children)
                    pop()
                }
                is RdInlineSpan.Italic -> {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    appendSpans(span.children)
                    pop()
                }
                is RdInlineSpan.BoldItalic -> {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic))
                    appendSpans(span.children)
                    pop()
                }
                is RdInlineSpan.Strike -> {
                    pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                    appendSpans(span.children)
                    pop()
                }
                is RdInlineSpan.Code -> {
                    pushStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = ForestInk.copy(alpha = 0.08f),
                            fontSize = 13.sp
                        )
                    )
                    append(" ${span.text} ")
                    pop()
                }
                is RdInlineSpan.Link -> {
                    val start = length
                    pushStyle(
                        SpanStyle(
                            color = RdGreen,
                            fontWeight = FontWeight.Medium,
                            textDecoration = TextDecoration.Underline
                        )
                    )
                    append(span.label)
                    pop()
                    addStringAnnotation(tag = "URL", annotation = span.url, start = start, end = length)
                }
            }
        }
    }
    appendSpans(spans)
}
