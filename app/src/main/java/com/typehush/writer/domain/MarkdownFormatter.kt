package com.typehush.writer.domain

data class TextEditResult(
    val text: String,
    val selectionStart: Int,
    val selectionEnd: Int
)

/**
 * Pure text transformation helpers for the novel-writing quick toolbar:
 * paired Chinese quotes, paragraph indentation, Markdown headings/styles, and cursor nudging.
 */
object MarkdownFormatter {

    const val FULL_WIDTH_INDENT = "\u3000\u3000"

    /**
     * Wraps current selection with [prefix] and [suffix]. If nothing is selected, inserts both
     * and places the cursor directly inside them (ideal for 「」, 『』, **, *).
     */
    fun wrapOrInsertPair(
        text: String,
        selectionStart: Int,
        selectionEnd: Int,
        prefix: String,
        suffix: String
    ): TextEditResult {
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val selected = text.substring(start, end)
        val updated = buildString {
            append(text.substring(0, start))
            append(prefix)
            append(selected)
            append(suffix)
            append(text.substring(end))
        }
        return if (start == end) {
            val cursorInside = start + prefix.length
            TextEditResult(updated, cursorInside, cursorInside)
        } else {
            val newEnd = start + prefix.length + selected.length + suffix.length
            TextEditResult(updated, newEnd, newEnd)
        }
    }

    /**
     * Inserts plain text (e.g. ——, ……, ，, 。, or AI output) replacing current selection.
     */
    fun insertText(
        text: String,
        selectionStart: Int,
        selectionEnd: Int,
        insertion: String
    ): TextEditResult {
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val updated = buildString {
            append(text.substring(0, start))
            append(insertion)
            append(text.substring(end))
        }
        val newCursor = start + insertion.length
        return TextEditResult(updated, newCursor, newCursor)
    }

    /**
     * Toggles or applies a line-start Markdown prefix (e.g. "# ", "## ", "> ") on the active line.
     */
    fun toggleLinePrefix(
        text: String,
        selectionStart: Int,
        selectionEnd: Int,
        prefix: String
    ): TextEditResult {
        val cursor = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let {
            if (it == -1) 0 else it + 1
        }
        val alreadyHasPrefix = text.startsWith(prefix, startIndex = lineStart)
        return if (alreadyHasPrefix) {
            val updated = text.removeRange(lineStart, lineStart + prefix.length)
            val newCursor = (cursor - prefix.length).coerceAtLeast(lineStart)
            TextEditResult(updated, newCursor, newCursor)
        } else {
            val updated = text.substring(0, lineStart) + prefix + text.substring(lineStart)
            val newCursor = cursor + prefix.length
            TextEditResult(updated, newCursor, newCursor)
        }
    }

    /**
     * Inserts a new paragraph with two full-width Chinese spaces (　　).
     */
    fun insertIndentedParagraph(
        text: String,
        selectionStart: Int,
        selectionEnd: Int
    ): TextEditResult {
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val atLineStart = start == 0 || text[start - 1] == '\n'
        val insertion = if (atLineStart) FULL_WIDTH_INDENT else "\n\n$FULL_WIDTH_INDENT"
        return insertText(text, selectionStart, selectionEnd, insertion)
    }

    fun moveCursor(
        text: String,
        selectionStart: Int,
        selectionEnd: Int,
        delta: Int
    ): TextEditResult {
        val target = (selectionEnd + delta).coerceIn(0, text.length)
        return TextEditResult(text, target, target)
    }

    /**
     * Denshochan Markdown Ruby syntax: `{漢字|注音}`.
     * - If text is selected (e.g. "詠恩"), wraps as `{詠恩|}` and places cursor right after `|`.
     * - If nothing is selected, inserts `{|}` and places cursor between `{` and `|`.
     */
    fun insertDenshoRuby(
        text: String,
        selectionStart: Int,
        selectionEnd: Int
    ): TextEditResult {
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val selected = text.substring(start, end)
        val updated = buildString {
            append(text.substring(0, start))
            append("{")
            append(selected)
            append("|}")
            append(text.substring(end))
        }
        val cursor = if (selected.isEmpty()) {
            start + 1 // right after '{'
        } else {
            start + 1 + selected.length + 1 // right after '|'
        }
        return TextEditResult(updated, cursor, cursor)
    }

    /**
     * Denshochan Markdown Page Break / File Split (`===`), strictly padded by blank lines
     * above and below so it is never misparsed as a Setext H1 heading.
     */
    fun insertDenshoPageBreak(
        text: String,
        selectionStart: Int,
        selectionEnd: Int
    ): TextEditResult {
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val before = text.substring(0, start)
        val after = text.substring(end)

        val leadingNewlines = when {
            before.isEmpty() -> ""
            before.endsWith("\n\n") -> ""
            before.endsWith("\n") -> "\n"
            else -> "\n\n"
        }
        val trailingNewlines = when {
            after.startsWith("\n\n") -> ""
            after.startsWith("\n") -> "\n"
            else -> "\n\n"
        }
        val insertion = "${leadingNewlines}===${trailingNewlines}"
        return insertText(text, start, end, insertion)
    }

    /**
     * Denshochan Markdown Footnote (`[^n]` inline marker + `[^n]: ` definition at document end).
     * Automatically selects the next unused footnote number starting from 1 and keeps the cursor
     * right after the inline marker so writing flow is uninterrupted.
     */
    fun insertDenshoFootnote(
        text: String,
        selectionStart: Int,
        selectionEnd: Int
    ): TextEditResult {
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val nextNum = nextFootnoteNumber(text)
        val marker = "[^$nextNum]"
        val withMarker = text.substring(0, start) + marker + text.substring(end)
        val cursorAfterMarker = start + marker.length

        val defPrefix = "[^$nextNum]: "
        val updated = if (withMarker.contains(defPrefix)) {
            withMarker
        } else {
            val separator = when {
                withMarker.isEmpty() -> ""
                withMarker.endsWith("\n\n") -> ""
                withMarker.endsWith("\n") -> "\n"
                else -> "\n\n"
            }
            "$withMarker$separator$defPrefix"
        }
        return TextEditResult(updated, cursorAfterMarker, cursorAfterMarker)
    }

    /**
     * Denshochan Markdown Page Number marker: hidden `[%5]` or visible `[%%36]`.
     * Places cursor right before `]` so the user can type the page number immediately.
     */
    fun insertDenshoPageNumber(
        text: String,
        selectionStart: Int,
        selectionEnd: Int,
        visible: Boolean
    ): TextEditResult {
        val prefix = if (visible) "[%%" else "[%"
        return wrapOrInsertPair(text, selectionStart, selectionEnd, prefix, "]")
    }

    /**
     * Denshochan Markdown Direct Link: `[label](url)`.
     * - With selection: wraps as `[selection]()` and places cursor inside `()`.
     * - Without selection: inserts `[]()` and places cursor inside `[]`.
     */
    fun insertDenshoLink(
        text: String,
        selectionStart: Int,
        selectionEnd: Int
    ): TextEditResult {
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val selected = text.substring(start, end)
        val updated = text.substring(0, start) + "[$selected]()" + text.substring(end)
        val cursor = if (selected.isEmpty()) start + 1 else start + selected.length + 3
        return TextEditResult(updated, cursor, cursor)
    }

    /**
     * Denshochan Markdown Direct Image: `![alt](img.jpg)`.
     * Places cursor inside `()` so the image filename can be typed immediately.
     */
    fun insertDenshoImage(
        text: String,
        selectionStart: Int,
        selectionEnd: Int
    ): TextEditResult {
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val selected = text.substring(start, end)
        val updated = text.substring(0, start) + "![$selected]()" + text.substring(end)
        val cursor = start + selected.length + 4 // inside ()
        return TextEditResult(updated, cursor, cursor)
    }

    /**
     * Denshochan Markdown Table template padded cleanly by blank lines.
     */
    fun insertDenshoTable(
        text: String,
        selectionStart: Int,
        selectionEnd: Int
    ): TextEditResult {
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val before = text.substring(0, start)
        val lead = when {
            before.isEmpty() -> ""
            before.endsWith("\n\n") -> ""
            before.endsWith("\n") -> "\n"
            else -> "\n\n"
        }
        val template = "${lead}欄位1 | 欄位2\n----- | -----\n內容1 | 內容2\n\n"
        return insertText(text, start, end, template)
    }

    internal fun nextFootnoteNumber(text: String): Int {
        val regex = Regex("""\[\^(\d+)]""")
        var maxNum = 0
        for (match in regex.findAll(text)) {
            val n = match.groupValues[1].toIntOrNull() ?: continue
            if (n > maxNum) maxNum = n
        }
        return maxNum + 1
    }
}

