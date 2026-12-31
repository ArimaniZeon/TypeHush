package com.typehush.writer.domain

data class DocumentSearchMatch(
    val start: Int,
    val end: Int
)

/**
 * Pure in-document search helper scoped strictly to the currently open chapter text.
 */
object InDocumentSearchHelper {

    fun findMatches(
        text: String,
        query: String,
        ignoreCase: Boolean = true
    ): List<DocumentSearchMatch> {
        if (query.isEmpty() || text.isEmpty()) return emptyList()
        val matches = mutableListOf<DocumentSearchMatch>()
        var searchFrom = 0
        while (searchFrom <= text.length - query.length) {
            val found = text.indexOf(query, startIndex = searchFrom, ignoreCase = ignoreCase)
            if (found < 0) break
            val end = found + query.length
            matches.add(DocumentSearchMatch(start = found, end = end))
            searchFrom = end.coerceAtLeast(found + 1)
        }
        return matches
    }

    fun nextMatchIndex(currentIndex: Int, totalMatches: Int): Int {
        if (totalMatches <= 0) return -1
        return if (currentIndex < 0) 0 else (currentIndex + 1) % totalMatches
    }

    fun previousMatchIndex(currentIndex: Int, totalMatches: Int): Int {
        if (totalMatches <= 0) return -1
        return if (currentIndex <= 0) totalMatches - 1 else (currentIndex - 1) % totalMatches
    }
}
