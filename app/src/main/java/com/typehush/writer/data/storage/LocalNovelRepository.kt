package com.typehush.writer.data.storage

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

    suspend fun ensureStarterWorkspaceIfEmpty(): String? = withContext(Dispatchers.IO) {
        val existingFiles = listAllMarkdownFiles()
        if (existingFiles.isNotEmpty()) {
            return@withContext existingFiles.first().relativePath
        }

        val sampleDir = resolveSafeFile("範例小說")
        sampleDir.mkdirs()

        val chapter1Path = "範例小說/第一章_雨夜來客.md"
        val chapter1Content = """
            # 第一章 雨夜來客

            　　亥時剛過，青石巷裡便落起了細雨。

            　　屋簷下的銅鈴被穿堂風撞得輕響，書案上的油燈搖曳不定，將紙頁上的墨跡拉出細長的影子。沈硯放下手中的狼毫，抬眸望向半掩的木窗。

            　　「這場雨，怕是要下到天明。」他低聲自語。

            　　巷口忽然傳來一陣急促卻刻意壓低的腳步聲，踩碎了積水中的燈影。

            ---

            > **TypeHush 小貼士**：
            > - 點擊右上角 **全屏圖標** 進入零干擾沉浸碼字模式。
            > - 點擊 **AI 助手** 圖標，可直接帶入本章節內容讓 Gemini / OpenAI 幫你續寫、潤色或構思劇情。
            > - 前往 **設定 → WebDAV 同步** 連結你的堅果雲、Nextcloud 或 NAS，隨時多端同步 `.md` 手稿。
        """.trimIndent() + "\n"

        val worldSettingPath = "範例小說/世界觀與角色設定.md"
        val worldSettingContent = """
            # 世界觀與角色設定

            ## 主角
            - **沈硯**：隱居於青石巷的古籍修復師，身世成謎。
            - **性格**：沉靜寡言、觀察入微。

            ## 伏筆清單
            - 殘缺的《山河異志》下半卷下落
            - 雨夜造訪者的真實身份
        """.trimIndent() + "\n"

        writeFile(chapter1Path, chapter1Content)
        writeFile(worldSettingPath, worldSettingContent)
        chapter1Path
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

    suspend fun readFile(relativePath: String): String = withContext(Dispatchers.IO) {
        val file = resolveSafeFile(relativePath)
        if (!file.exists() || !file.isFile) return@withContext ""
        file.readText(Charsets.UTF_8)
    }

    suspend fun writeFile(relativePath: String, content: String): Long = withContext(Dispatchers.IO) {
        val file = resolveSafeFile(relativePath)
        file.parentFile?.mkdirs()
        file.writeText(content, Charsets.UTF_8)
        file.lastModified()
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
