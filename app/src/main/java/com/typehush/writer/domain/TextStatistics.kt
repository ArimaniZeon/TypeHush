package com.typehush.writer.domain

data class NovelTextStats(
    val novelWordCount: Int,
    val totalNonWhitespaceChars: Int,
    val cjkCharCount: Int,
    val latinWordCount: Int,
    val paragraphCount: Int,
    val estimatedReadMinutes: Int
)

/**
 * Accurate word counter tailored for Chinese & mixed-language novels.
 * Counts each CJK ideograph as 1 word and each contiguous Latin/digit token as 1 word,
 * excluding pure Markdown formatting markers where appropriate.
 */
object TextStatistics {

    private val latinWordRegex = Regex("[A-Za-z0-9]+(?:['’-][A-Za-z0-9]+)*")

    fun compute(text: String): NovelTextStats {
        if (text.isEmpty()) {
            return NovelTextStats(0, 0, 0, 0, 0, 0)
        }

        var cjkCount = 0
        var nonWhitespace = 0

        for (ch in text) {
            if (!ch.isWhitespace() && ch != '\u3000') {
                nonWhitespace++
            }
            if (isCjkCharacter(ch)) {
                cjkCount++
            }
        }

        val latinWords = latinWordRegex.findAll(text).count()
        val novelWords = cjkCount + latinWords
        val paragraphs = text.lineSequence().count { line ->
            line.any { !it.isWhitespace() && it != '\u3000' }
        }
        val readMinutes = if (novelWords == 0) 0 else ((novelWords + 499) / 500).coerceAtLeast(1)

        return NovelTextStats(
            novelWordCount = novelWords,
            totalNonWhitespaceChars = nonWhitespace,
            cjkCharCount = cjkCount,
            latinWordCount = latinWords,
            paragraphCount = paragraphs,
            estimatedReadMinutes = readMinutes
        )
    }

    private fun isCjkCharacter(ch: Char): Boolean {
        val code = ch.code
        return (code in 0x4E00..0x9FFF) || // CJK Unified Ideographs
            (code in 0x3400..0x4DBF) ||    // CJK Extension A
            (code in 0xF900..0xFAFF)       // CJK Compatibility Ideographs
    }
}
