package com.typehush.writer.data.storage

import com.typehush.writer.data.model.LibrarySearchMatch
import com.typehush.writer.data.model.LibrarySearchResult
import com.typehush.writer.data.model.NovelNode
import com.typehush.writer.data.model.SyncIndex
import com.typehush.writer.data.model.SyncRecord
import com.typehush.writer.data.model.SyncState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

/**
 * Manages the local Markdown novel workspace on disk and tracks sync metadata in .typehush_sync_index.json.
 * Designed with pure java.io.File so both Android runtime and JVM unit tests operate identically.
 */
class LocalNovelRepository(
    val rootDir: File
) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val syncIndexFile: File
        get() = File(rootDir, SYNC_INDEX_FILENAME)

    init {
        if (!rootDir.exists()) {
            rootDir.mkdirs()
        }
    }

    /**
     * Full-text search across every supported document (.md/.markdown/.txt) in the workspace.
     * Matches both file names/paths and full document contents, returning highlighted preview snippets.
     */
    suspend fun searchAllFiles(
        query: String,
        activeUnsavedPath: String? = null,
        activeUnsavedContent: String? = null,
        maxSnippetsPerFile: Int = 3
    ): List<LibrarySearchResult> = withContext(Dispatchers.IO) {
        val needle = query.trim()
        if (needle.isEmpty()) return@withContext emptyList()

        val allFiles = listAllMarkdownFiles()
        val results = mutableListOf<LibrarySearchResult>()

        for (node in allFiles) {
            val content = if (node.relativePath == activeUnsavedPath && activeUnsavedContent != null) {
                activeUnsavedContent
            } else {
                readFile(node.relativePath)
            }

            val titleMatched = node.name.contains(needle, ignoreCase = true) ||
                node.relativePath.contains(needle, ignoreCase = true)

            val matches = mutableListOf<LibrarySearchMatch>()
            var totalContentMatches = 0
            var searchFrom = 0
            var currentLine = 1
            var lastCountedIndex = 0

            while (searchFrom <= content.length - needle.length) {
                val foundIdx = content.indexOf(needle, startIndex = searchFrom, ignoreCase = true)
                if (foundIdx < 0) break

                // Advance line counter incrementally from lastCountedIndex to foundIdx
                for (i in lastCountedIndex until foundIdx) {
                    if (content[i] == '\n') currentLine++
                }
                lastCountedIndex = foundIdx

                totalContentMatches++
                if (matches.size < maxSnippetsPerFile) {
                    matches.add(buildMatchSnippet(content, foundIdx, needle.length, currentLine))
                }
                searchFrom = foundIdx + needle.length.coerceAtLeast(1)
            }

            if (titleMatched || totalContentMatches > 0) {
                val folderPath = node.relativePath.substringBeforeLast('/', "")
                results.add(
                    LibrarySearchResult(
                        relativePath = node.relativePath,
                        fileName = node.name,
                        folderPath = folderPath,
                        titleMatched = titleMatched,
                        totalMatchCount = totalContentMatches,
                        matches = matches
                    )
                )
            }
        }

        results.sortedWith(
            compareByDescending<LibrarySearchResult> { it.totalMatchCount > 0 }
                .thenByDescending { it.totalMatchCount }
                .thenByDescending { it.titleMatched }
                .thenBy { it.relativePath.lowercase() }
        )
    }

    private fun buildMatchSnippet(
        content: String,
        matchStart: Int,
        matchLength: Int,
        lineNumber: Int
    ): LibrarySearchMatch {
        val matchEnd = (matchStart + matchLength).coerceAtMost(content.length)
        val lineStart = content.lastIndexOf('\n', (matchStart - 1).coerceAtLeast(0))
            .let { if (it < 0) 0 else it + 1 }
        val lineEnd = content.indexOf('\n', matchEnd).let { if (it < 0) content.length else it }

        val contextBefore = 18
        val contextAfter = 38
        val sliceStart = maxOf(lineStart, matchStart - contextBefore)
        val sliceEnd = minOf(lineEnd, matchEnd + contextAfter)

        val prefixEllipsis = if (sliceStart > lineStart) "…" else ""
        val suffixEllipsis = if (sliceEnd < lineEnd) "…" else ""
        val rawSlice = content.substring(sliceStart, sliceEnd)
            .replace('\r', ' ')
            .replace('\t', ' ')

        val preview = prefixEllipsis + rawSlice + suffixEllipsis
        val highlightStart = prefixEllipsis.length + (matchStart - sliceStart)
        val highlightEnd = (highlightStart + (matchEnd - matchStart)).coerceIn(highlightStart, preview.length)

        return LibrarySearchMatch(
            lineNumber = lineNumber,
            linePreview = preview,
            matchStartInFile = matchStart,
            matchEndInFile = matchEnd,
            highlightStartInPreview = highlightStart,
            highlightEndInPreview = highlightEnd
        )
    }

    suspend fun loadTree(syncIndex: SyncIndex? = null): List<NovelNode> = withContext(Dispatchers.IO) {
        val index = syncIndex ?: readSyncIndex()
        buildTree(rootDir, "", index)
    }

    private fun buildTree(dir: File, prefix: String, syncIndex: SyncIndex): List<NovelNode> {
        val entries = dir.listFiles()
            ?.filter { !it.name.startsWith(".") }
            ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
            ?: emptyList()

        return entries.mapNotNull { file ->
            val relPath = if (prefix.isEmpty()) file.name else "$prefix/${file.name}"
            if (file.isDirectory) {
                NovelNode(
                    relativePath = relPath,
                    name = file.name,
                    isDirectory = true,
                    lastModified = file.lastModified(),
                    syncState = SyncState.SYNCED,
                    children = buildTree(file, relPath, syncIndex)
                )
            } else if (isSupportedTextFile(file.name)) {
                val state = computeLocalSyncState(relPath, file, syncIndex.records[relPath])
                NovelNode(
                    relativePath = relPath,
                    name = file.name,
                    isDirectory = false,
                    lastModified = file.lastModified(),
                    sizeBytes = file.length(),
                    syncState = state
                )
            } else {
                null
            }
        }
    }

    suspend fun listAllMarkdownFiles(): List<NovelNode> = withContext(Dispatchers.IO) {
        val result = mutableListOf<NovelNode>()
        val index = readSyncIndex()
        fun walk(dir: File, prefix: String) {
            val entries = dir.listFiles()
                ?.filter { !it.name.startsWith(".") }
                ?.sortedBy { it.name.lowercase() }
                ?: return
            for (file in entries) {
                val rel = if (prefix.isEmpty()) file.name else "$prefix/${file.name}"
                if (file.isDirectory) {
                    walk(file, rel)
                } else if (isSupportedTextFile(file.name)) {
                    result.add(
                        NovelNode(
                            relativePath = rel,
                            name = file.name,
                            isDirectory = false,
                            lastModified = file.lastModified(),
                            sizeBytes = file.length(),
                            syncState = computeLocalSyncState(rel, file, index.records[rel])
                        )
                    )
                }
            }
        }
        walk(rootDir, "")
        result
    }

    suspend fun listPendingUploadPaths(): List<String> = withContext(Dispatchers.IO) {
        listAllMarkdownFiles()
            .filter { it.syncState == SyncState.LOCAL_MODIFIED || it.syncState == SyncState.LOCAL_ONLY }
            .map { it.relativePath }
    }

    suspend fun readFile(relativePath: String): String = withContext(Dispatchers.IO) {
        val file = resolveSafeFile(relativePath)
        if (!file.exists() || !file.isFile) return@withContext ""
        file.readText(Charsets.UTF_8)
    }

    suspend fun writeFile(relativePath: String, content: String): Long = withContext(Dispatchers.IO) {
        writeFileBlocking(relativePath, content)
    }

    /**
     * Crash-safe atomic local disk write (temp file + rename fallback) so dense local auto-saves
     * and Activity onPause/onCleared flushes never lose or truncate edits on unexpected restart.
     */
    fun writeFileBlocking(relativePath: String, content: String): Long {
        val file = resolveSafeFile(relativePath)
        val parent = file.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tempFile = File(parent ?: rootDir, ".${file.name}.tmp")
        return try {
            tempFile.writeText(content, Charsets.UTF_8)
            if (tempFile.renameTo(file)) {
                file.lastModified()
            } else {
                file.writeText(content, Charsets.UTF_8)
                tempFile.delete()
                file.lastModified()
            }
        } catch (_: Exception) {
            runCatching { tempFile.delete() }
            file.writeText(content, Charsets.UTF_8)
            file.lastModified()
        }
    }

    suspend fun createChapter(folderRelativePath: String?, title: String): String = withContext(Dispatchers.IO) {
        val cleanName = sanitizeName(title).let {
            if (it.endsWith(".md", ignoreCase = true) || it.endsWith(".txt", ignoreCase = true)) it else "$it.md"
        }
        val relPath = if (folderRelativePath.isNullOrBlank()) cleanName else "${folderRelativePath.trim('/')}/$cleanName"
        val file = resolveSafeFile(relPath)
        require(!file.exists()) { "檔案已存在：$relPath" }
        file.parentFile?.mkdirs()
        val displayTitle = cleanName.substringBeforeLast('.')
        file.writeText("# $displayTitle\n\n　　", Charsets.UTF_8)
        relPath
    }

    suspend fun createFolder(parentRelativePath: String?, folderName: String): String = withContext(Dispatchers.IO) {
        val cleanName = sanitizeName(folderName)
        val relPath = if (parentRelativePath.isNullOrBlank()) cleanName else "${parentRelativePath.trim('/')}/$cleanName"
        val dir = resolveSafeFile(relPath)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        relPath
    }

    suspend fun renameNode(oldRelativePath: String, newName: String): String = withContext(Dispatchers.IO) {
        val oldFile = resolveSafeFile(oldRelativePath)
        require(oldFile.exists()) { "找不到項目：$oldRelativePath" }
        val sanitized = sanitizeName(newName).let { name ->
            if (!oldFile.isDirectory && !name.endsWith(".md", ignoreCase = true) && !name.endsWith(".txt", ignoreCase = true)) {
                "$name.md"
            } else {
                name
            }
        }
        val parentRel = oldRelativePath.substringBeforeLast('/', "")
        val newRelPath = if (parentRel.isEmpty()) sanitized else "$parentRel/$sanitized"
        val newFile = resolveSafeFile(newRelPath)
        require(!newFile.exists()) { "目標名稱已存在：$newRelPath" }
        check(oldFile.renameTo(newFile)) { "重新命名失敗" }

        // Migrate sync index record(s) if present
        val index = readSyncIndex()
        val updatedRecords = index.records.toMutableMap()
        if (oldFile.isDirectory || newFile.isDirectory) {
            val oldPrefix = "$oldRelativePath/"
            val newPrefix = "$newRelPath/"
            index.records.forEach { (key, value) ->
                if (key.startsWith(oldPrefix)) {
                    updatedRecords.remove(key)
                    val migratedKey = newPrefix + key.removePrefix(oldPrefix)
                    updatedRecords[migratedKey] = value.copy(relativePath = migratedKey)
                }
            }
        } else {
            val existing = updatedRecords.remove(oldRelativePath)
            if (existing != null) {
                updatedRecords[newRelPath] = existing.copy(relativePath = newRelPath)
            }
        }
        writeSyncIndex(index.copy(records = updatedRecords))
        newRelPath
    }

    suspend fun deleteNode(relativePath: String): Boolean = withContext(Dispatchers.IO) {
        val target = resolveSafeFile(relativePath)
        val deleted = if (target.isDirectory) target.deleteRecursively() else target.delete()
        if (deleted) {
            val index = readSyncIndex()
            val updated = index.records.filterKeys { key ->
                key != relativePath && !key.startsWith("$relativePath/")
            }
            writeSyncIndex(index.copy(records = updated))
        }
        deleted
    }

    suspend fun fileExists(relativePath: String): Boolean = withContext(Dispatchers.IO) {
        resolveSafeFile(relativePath).exists()
    }

    suspend fun readSyncIndex(): SyncIndex = withContext(Dispatchers.IO) {
        if (!syncIndexFile.exists()) return@withContext SyncIndex()
        runCatching {
            json.decodeFromString<SyncIndex>(syncIndexFile.readText(Charsets.UTF_8))
        }.getOrElse { SyncIndex() }
    }

    suspend fun writeSyncIndex(index: SyncIndex) = withContext(Dispatchers.IO) {
        rootDir.mkdirs()
        syncIndexFile.writeText(json.encodeToString(index), Charsets.UTF_8)
    }

    fun resolveSafeFile(relativePath: String): File {
        val normalized = relativePath.trim().trimStart('/').replace('\\', '/')
        require(normalized.isNotEmpty() && !normalized.contains("..")) {
            "無效的檔案路徑：$relativePath"
        }
        val candidate = File(rootDir, normalized).canonicalFile
        val canonicalRoot = rootDir.canonicalFile
        require(candidate.path == canonicalRoot.path || candidate.path.startsWith(canonicalRoot.path + File.separator)) {
            "禁止存取工作區以外的路徑：$relativePath"
        }
        return candidate
    }

    private fun computeLocalSyncState(relPath: String, file: File, record: SyncRecord?): SyncState {
        if (record == null) return SyncState.LOCAL_ONLY
        val currentHash = sha256(file.readText(Charsets.UTF_8))
        return if (currentHash == record.lastSyncedSha256) {
            SyncState.SYNCED
        } else {
            SyncState.LOCAL_MODIFIED
        }
    }

    companion object {
        private const val SYNC_INDEX_FILENAME = ".typehush_sync_index.json"

        fun isSupportedTextFile(name: String): Boolean {
            val lower = name.lowercase()
            return lower.endsWith(".md") || lower.endsWith(".markdown") || lower.endsWith(".txt")
        }

        fun sanitizeName(raw: String): String {
            val cleaned = raw.trim().replace(Regex("[/\\\\:*?\"<>|]"), "_")
            require(cleaned.isNotBlank()) { "名稱不可為空白" }
            return cleaned
        }

        fun sha256(content: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            return digest.digest(content.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
        }
    }
}
