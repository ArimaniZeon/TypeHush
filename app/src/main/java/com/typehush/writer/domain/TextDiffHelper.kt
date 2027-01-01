package com.typehush.writer.domain

enum class DiffLineKind {
    CONTEXT,
    REMOTE_REMOVED,
    LOCAL_ADDED
}

data class InlineDiffSegment(
    val text: String,
    val isChanged: Boolean
)

data class DiffDisplayLine(
    val kind: DiffLineKind,
    val lineNumber: Int,
    val segments: List<InlineDiffSegment>
)

data class DiffHunk(
    val skippedBeforeCount: Int,
    val lines: List<DiffDisplayLine>
)

data class DocumentDiffSummary(
    val hunks: List<DiffHunk>,
    val changedLineCount: Int,
    val localAddedChars: Int,
    val remoteRemovedChars: Int
) {
    val isIdentical: Boolean
        get() = hunks.isEmpty()
}

/**
 * Pure-Kotlin line + inline-character diff engine designed for long CJK novel chapters.
 * Automatically trims identical prefix/suffix paragraphs, collapses unchanged middle sections
 * into compact hunks with 1-line context, and highlights exact changed words inside modified lines.
 */
object TextDiffHelper {

    private enum class RawOp { EQUAL, REMOTE_ONLY, LOCAL_ONLY }

    private data class RawDiffLine(
        val op: RawOp,
        val remoteLineNo: Int?,
        val localLineNo: Int?,
        val text: String
    )

    fun computeDiff(
        localText: String,
        remoteText: String,
        contextLines: Int = 1
    ): DocumentDiffSummary {
        val normLocal = localText.replace("\r\n", "\n")
        val normRemote = remoteText.replace("\r\n", "\n")
        if (normLocal == normRemote) {
            return DocumentDiffSummary(
                hunks = emptyList(),
                changedLineCount = 0,
                localAddedChars = 0,
                remoteRemovedChars = 0
            )
        }

        val remoteLines = normRemote.split('\n')
        val localLines = normLocal.split('\n')

        // 1. Fast prefix/suffix trimming keeps DP tiny even for 10,000-word chapters
        var prefix = 0
        val minLen = minOf(remoteLines.size, localLines.size)
        while (prefix < minLen && remoteLines[prefix] == localLines[prefix]) {
            prefix++
        }

        var suffix = 0
        while (
            suffix < (remoteLines.size - prefix) &&
            suffix < (localLines.size - prefix) &&
            remoteLines[remoteLines.size - 1 - suffix] == localLines[localLines.size - 1 - suffix]
        ) {
            suffix++
        }

        val rawOps = mutableListOf<RawDiffLine>()
        for (i in 0 until prefix) {
            rawOps.add(RawDiffLine(RawOp.EQUAL, i + 1, i + 1, localLines[i]))
        }

        val remMid = remoteLines.subList(prefix, remoteLines.size - suffix)
        val locMid = localLines.subList(prefix, localLines.size - suffix)
        appendMiddleDiff(rawOps, remMid, locMid, remoteOffset = prefix, localOffset = prefix)

        val remSuffixStart = remoteLines.size - suffix
        val locSuffixStart = localLines.size - suffix
        for (i in 0 until suffix) {
            rawOps.add(
                RawDiffLine(
                    op = RawOp.EQUAL,
                    remoteLineNo = remSuffixStart + i + 1,
                    localLineNo = locSuffixStart + i + 1,
                    text = localLines[locSuffixStart + i]
                )
            )
        }

        // 2. Pair adjacent REMOTE_ONLY / LOCAL_ONLY runs for character-level inline highlighting
        val displayLines = mutableListOf<Pair<Boolean, DiffDisplayLine>>() // (isChanged, line)
        var addedChars = 0
        var removedChars = 0
        var changedCount = 0

        var idx = 0
        while (idx < rawOps.size) {
            val item = rawOps[idx]
            if (item.op == RawOp.EQUAL) {
                displayLines.add(
                    false to DiffDisplayLine(
                        kind = DiffLineKind.CONTEXT,
                        lineNumber = item.localLineNo ?: item.remoteLineNo ?: 1,
                        segments = listOf(InlineDiffSegment(item.text, isChanged = false))
                    )
                )
                idx++
                continue
            }

            val removedRun = mutableListOf<RawDiffLine>()
            val addedRun = mutableListOf<RawDiffLine>()
            while (idx < rawOps.size && rawOps[idx].op != RawOp.EQUAL) {
                if (rawOps[idx].op == RawOp.REMOTE_ONLY) {
                    removedRun.add(rawOps[idx])
                } else {
                    addedRun.add(rawOps[idx])
                }
                idx++
            }

            val pairCount = minOf(removedRun.size, addedRun.size)
            for (p in 0 until pairCount) {
                val r = removedRun[p]
                val l = addedRun[p]
                val (remSegs, locSegs) = computeInlineCharDiff(r.text, l.text)
                removedChars += remSegs.filter { it.isChanged }.sumOf { it.text.length }
                addedChars += locSegs.filter { it.isChanged }.sumOf { it.text.length }
                changedCount++
                displayLines.add(
                    true to DiffDisplayLine(
                        kind = DiffLineKind.REMOTE_REMOVED,
                        lineNumber = r.remoteLineNo ?: 1,
                        segments = remSegs
                    )
                )
                displayLines.add(
                    true to DiffDisplayLine(
                        kind = DiffLineKind.LOCAL_ADDED,
                        lineNumber = l.localLineNo ?: 1,
                        segments = locSegs
                    )
                )
            }
            for (p in pairCount until removedRun.size) {
                val r = removedRun[p]
                removedChars += r.text.length
                changedCount++
                displayLines.add(
                    true to DiffDisplayLine(
                        kind = DiffLineKind.REMOTE_REMOVED,
                        lineNumber = r.remoteLineNo ?: 1,
                        segments = listOf(InlineDiffSegment(r.text, isChanged = true))
                    )
                )
            }
            for (p in pairCount until addedRun.size) {
                val l = addedRun[p]
                addedChars += l.text.length
                changedCount++
                displayLines.add(
                    true to DiffDisplayLine(
                        kind = DiffLineKind.LOCAL_ADDED,
                        lineNumber = l.localLineNo ?: 1,
                        segments = listOf(InlineDiffSegment(l.text, isChanged = true))
                    )
                )
            }
        }

        // 3. Collapse unchanged sections into compact hunks around changed lines
        val keepMask = BooleanArray(displayLines.size)
        for (i in displayLines.indices) {
            if (displayLines[i].first) {
                val start = (i - contextLines).coerceAtLeast(0)
                val end = (i + contextLines).coerceAtMost(displayLines.lastIndex)
                for (k in start..end) keepMask[k] = true
            }
        }

        val hunks = mutableListOf<DiffHunk>()
        var cursor = 0
        while (cursor < displayLines.size) {
            var skipped = 0
            while (cursor < displayLines.size && !keepMask[cursor]) {
                skipped++
                cursor++
            }
            if (cursor >= displayLines.size) break
            val hunkLines = mutableListOf<DiffDisplayLine>()
            while (cursor < displayLines.size && keepMask[cursor]) {
                hunkLines.add(displayLines[cursor].second)
                cursor++
            }
            hunks.add(DiffHunk(skippedBeforeCount = skipped, lines = hunkLines))
        }

        return DocumentDiffSummary(
            hunks = hunks,
            changedLineCount = changedCount,
            localAddedChars = addedChars,
            remoteRemovedChars = removedChars
        )
    }

    /**
     * Highlights the exact differing substring between two paired lines using prefix/suffix trimming.
     */
    fun computeInlineCharDiff(
        remoteLine: String,
        localLine: String
    ): Pair<List<InlineDiffSegment>, List<InlineDiffSegment>> {
        if (remoteLine == localLine) {
            val seg = listOf(InlineDiffSegment(localLine, isChanged = false))
            return seg to seg
        }

        var prefix = 0
        val minLen = minOf(remoteLine.length, localLine.length)
        while (prefix < minLen && remoteLine[prefix] == localLine[prefix]) {
            prefix++
        }

        var suffix = 0
        while (
            suffix < (remoteLine.length - prefix) &&
            suffix < (localLine.length - prefix) &&
            remoteLine[remoteLine.length - 1 - suffix] == localLine[localLine.length - 1 - suffix]
        ) {
            suffix++
        }

        fun buildSegments(line: String): List<InlineDiffSegment> {
            val result = mutableListOf<InlineDiffSegment>()
            if (prefix > 0) {
                result.add(InlineDiffSegment(line.substring(0, prefix), isChanged = false))
            }
            val midEnd = line.length - suffix
            if (midEnd > prefix) {
                result.add(InlineDiffSegment(line.substring(prefix, midEnd), isChanged = true))
            }
            if (suffix > 0) {
                result.add(InlineDiffSegment(line.substring(midEnd), isChanged = false))
            }
            if (result.isEmpty()) {
                result.add(InlineDiffSegment("", isChanged = true))
            }
            return result
        }

        return buildSegments(remoteLine) to buildSegments(localLine)
    }

    private fun appendMiddleDiff(
        out: MutableList<RawDiffLine>,
        remMid: List<String>,
        locMid: List<String>,
        remoteOffset: Int,
        localOffset: Int
    ) {
        val m = remMid.size
        val n = locMid.size
        if (m == 0) {
            for (j in 0 until n) {
                out.add(RawDiffLine(RawOp.LOCAL_ONLY, null, localOffset + j + 1, locMid[j]))
            }
            return
        }
        if (n == 0) {
            for (i in 0 until m) {
                out.add(RawDiffLine(RawOp.REMOTE_ONLY, remoteOffset + i + 1, null, remMid[i]))
            }
            return
        }

        // Guard memory for huge completely-rewritten chapters
        if (m.toLong() * n.toLong() > 200_000L) {
            for (i in 0 until m) {
                out.add(RawDiffLine(RawOp.REMOTE_ONLY, remoteOffset + i + 1, null, remMid[i]))
            }
            for (j in 0 until n) {
                out.add(RawDiffLine(RawOp.LOCAL_ONLY, null, localOffset + j + 1, locMid[j]))
            }
            return
        }

        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in m - 1 downTo 0) {
            for (j in n - 1 downTo 0) {
                dp[i][j] = if (remMid[i] == locMid[j]) {
                    dp[i + 1][j + 1] + 1
                } else {
                    maxOf(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }

        var i = 0
        var j = 0
        while (i < m && j < n) {
            when {
                remMid[i] == locMid[j] -> {
                    out.add(RawDiffLine(RawOp.EQUAL, remoteOffset + i + 1, localOffset + j + 1, locMid[j]))
                    i++
                    j++
                }
                dp[i + 1][j] >= dp[i][j + 1] -> {
                    out.add(RawDiffLine(RawOp.REMOTE_ONLY, remoteOffset + i + 1, null, remMid[i]))
                    i++
                }
                else -> {
                    out.add(RawDiffLine(RawOp.LOCAL_ONLY, null, localOffset + j + 1, locMid[j]))
                    j++
                }
            }
        }
        while (i < m) {
            out.add(RawDiffLine(RawOp.REMOTE_ONLY, remoteOffset + i + 1, null, remMid[i]))
            i++
        }
        while (j < n) {
            out.add(RawDiffLine(RawOp.LOCAL_ONLY, null, localOffset + j + 1, locMid[j]))
            j++
        }
    }
}
