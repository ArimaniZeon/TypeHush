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
}
