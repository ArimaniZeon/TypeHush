package com.typehush.writer.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Standard novel reference/lore categories managed in the Split-Screen Reference Pane
 * under the workspace's `_設定集/` directory (stored as plain `.md` files so they sync via WebDAV).
 */
enum class LoreCategory(
    val shortLabel: String,
    val title: String,
    val fileName: String,
    val defaultTemplate: String
) {
    CHARACTERS(
        shortLabel = "人物",
        title = "人物設定",
        fileName = "人物設定.md",
        defaultTemplate = """
            # 人物設定

            ## 主角
            - **姓名**：
            - **年齡／身分**：
            - **性格與核心動機**：
            - **外貌與口頭禪**：
            - **人物關係**：
            - **成長弧線／秘密**：

            ## 重要配角
            - **姓名**：
        """.trimIndent() + "\n"
    ),
    OUTLINE(
        shortLabel = "大綱",
        title = "劇情大綱",
        fileName = "劇情大綱.md",
        defaultTemplate = """
            # 劇情大綱

            ## 一句話核心梗概
            - 

            ## 第一卷：起
            - **第一章**：
            - **核心衝突**：

            ## 第二卷：承
            - 

            ## 第三卷：轉與合
            - 
        """.trimIndent() + "\n"
    ),
    WORLD(
        shortLabel = "世界觀",
        title = "世界觀設定",
        fileName = "世界觀設定.md",
        defaultTemplate = """
            # 世界觀設定

            ## 時代背景與地理
            - 

            ## 力量體系／規則限制
            - 

            ## 主要勢力與陣營
            - 

            ## 專有名詞表
            - 
        """.trimIndent() + "\n"
    ),
    FORESHADOWING(
        shortLabel = "伏筆",
        title = "伏筆與時間線",
        fileName = "伏筆與時間線.md",
        defaultTemplate = """
            # 伏筆與時間線

            ## 已埋伏筆清單
            - [ ] （章節）伏筆內容 → 預計回收：

            ## 關鍵時間線
            - **時間點**：事件摘要
        """.trimIndent() + "\n"
    );

    val relativePath: String
        get() = "${NovelLoreTransferHelper.LORE_FOLDER_NAME}/$fileName"
}

@Serializable
data class LoreBundleEntry(
    val relativePath: String,
    val title: String,
    val content: String
)

@Serializable
data class TypeHushLoreBundle(
    val formatVersion: Int = 1,
    val exportedAt: String = "",
    val sourceApp: String = "TypeHush",
    val entries: List<LoreBundleEntry> = emptyList()
)

enum class LoreExportFormat(
    val displayName: String,
    val description: String,
    val mimeType: String,
    val fileExtension: String
) {
    AI_NOVEL_ORGANIZER_PACKAGE(
        displayName = "全書＋設定集 AI 整理包 (.md)",
        description = "打包全書所有章節、現有設定集與專屬整理 Prompt，直接交給外部 AI（ChatGPT / Claude / Gemini）梳理人物關係、抓邏輯漏洞並產出可匯回的設定檔",
        mimeType = "text/markdown",
        fileExtension = "md"
    ),
    LORE_MARKDOWN(
        displayName = "僅匯出設定集 (.md)",
        description = "將人物、大綱、世界觀、伏筆等設定合併為帶分段標記的標準 Markdown 檔案，便於閱讀、列印或給 AI 審閱後再整批匯回",
        mimeType = "text/markdown",
        fileExtension = "md"
    ),
    LORE_JSON(
        displayName = "結構化設定集封包 (.json)",
        description = "以結構化 JSON 完整備份所有設定檔路徑與內容，方便外部工具／AI 批次修改後一鍵還原至 TypeHush",
        mimeType = "application/json",
        fileExtension = "json"
    )
}

enum class LoreImportMode(val displayName: String) {
    OVERWRITE("覆蓋同名設定檔"),
    APPEND("附加至設定檔文末")
}

data class ParsedLoreImport(
    val entries: List<LoreBundleEntry>,
    val isMultiFilePackage: Boolean
)

/**
 * Pure domain helper for exporting & importing novel lore sheets (character profiles, outlines,
 * worldbuilding, foreshadowing) and packaging the full manuscript for external AI organization.
 */
object NovelLoreTransferHelper {

    const val LORE_FOLDER_NAME = "_設定集"
    private const val SECTION_MARKER_PREFIX = "<!-- TYPEHUSH_LORE:"
    private val sectionMarkerRegex = Regex("""<!--\s*TYPEHUSH_LORE:\s*([^\r\n]+?)\s*-->""")

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    fun isLorePath(relativePath: String): Boolean {
        val normalized = relativePath.trim().trimStart('/')
        return normalized == LORE_FOLDER_NAME || normalized.startsWith("$LORE_FOLDER_NAME/")
    }

    fun buildLoreJsonBundle(
        entries: List<LoreBundleEntry>,
        exportedAt: String = ""
    ): String {
        val bundle = TypeHushLoreBundle(
            formatVersion = 1,
            exportedAt = exportedAt,
            entries = entries
        )
        return json.encodeToString(bundle)
    }

    fun parseLoreJsonBundle(rawJson: String): TypeHushLoreBundle? {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("{")) return null
        return runCatching {
            val decoded = json.decodeFromString<TypeHushLoreBundle>(trimmed)
            if (decoded.entries.isNotEmpty()) decoded else null
        }.getOrNull()
    }

    fun buildLoreMarkdownBundle(
        entries: List<LoreBundleEntry>,
        exportedAt: String = ""
    ): String = buildString {
        appendLine("# TypeHush 小說設定集")
        if (exportedAt.isNotBlank()) {
            appendLine("> 匯出時間：$exportedAt")
        }
        appendLine("> 保留下方 `<!-- TYPEHUSH_LORE: ... -->` 標記即可在外部編輯或 AI 整理後，直接整批匯回對應設定檔。")
        appendLine()
        entries.forEach { entry ->
            val fileName = entry.relativePath.substringAfterLast('/')
            appendLine("$SECTION_MARKER_PREFIX $fileName -->")
            appendLine(entry.content.trimEnd())
            appendLine()
        }
    }

    /**
     * Packages the existing lore sheets together with all novel chapters and a ready-to-use
     * prompt instruction so the user can hand the entire book to any external AI (ChatGPT,
     * Claude, Gemini, NotebookLM, etc.) to extract/update character profiles, timelines, and
     * continuity checks, and then import the AI's output right back into TypeHush.
     */
    fun buildAiNovelOrganizerPackage(
        loreEntries: List<LoreBundleEntry>,
        chapterEntries: List<LoreBundleEntry>,
        exportedAt: String = ""
    ): String = buildString {
        val totalChapterWords = chapterEntries.sumOf { TextStatistics.compute(it.content).novelWordCount }
        appendLine("# TypeHush 全書小說與設定集（AI 整理專用包）")
        if (exportedAt.isNotBlank()) {
            appendLine("- 匯出時間：$exportedAt")
        }
        appendLine("- 收錄章節數：${chapterEntries.size} 篇（約 $totalChapterWords 字）")
        appendLine("- 收錄設定檔：${loreEntries.size} 份")
        appendLine()
        appendLine("## 給外部 AI 的整理指令（可直接整份上傳或貼上）")
        appendLine("請你擔任我的資深小說編輯，完整閱讀以下所有【現有設定集】與【小說正文】，協助我：")
        appendLine("1. 彙整並更新所有登場人物的設定（姓名、稱呼、外貌、性格、立場、人際關係與最新狀態）。")
        appendLine("2. 整理各章劇情大綱與關鍵時間線，標出尚未回收的伏筆。")
        appendLine("3. 檢查是否有設定前後矛盾（吃書）、時間錯亂或角色稱呼不一致之處。")
        appendLine("4. 若要方便我直接匯回 TypeHush，請在每份設定前保留以下分段標記：")
        appendLine("   - `$SECTION_MARKER_PREFIX 人物設定.md -->`")
        appendLine("   - `$SECTION_MARKER_PREFIX 劇情大綱.md -->`")
        appendLine("   - `$SECTION_MARKER_PREFIX 世界觀設定.md -->`")
        appendLine("   - `$SECTION_MARKER_PREFIX 伏筆與時間線.md -->`")
        appendLine()
        appendLine("===")
        appendLine()
        appendLine("# 第一部分：現有設定集")
        appendLine()
        if (loreEntries.isEmpty()) {
            appendLine("（目前尚未建立設定集，請直接根據下方小說正文為我自動整理出人物設定、劇情大綱、世界觀與伏筆清單。）")
            appendLine()
        } else {
            loreEntries.forEach { entry ->
                val fileName = entry.relativePath.substringAfterLast('/')
                appendLine("$SECTION_MARKER_PREFIX $fileName -->")
                appendLine(entry.content.trimEnd())
                appendLine()
            }
        }
        appendLine("===")
        appendLine()
        appendLine("# 第二部分：小說正文全章節")
        appendLine()
        if (chapterEntries.isEmpty()) {
            appendLine("（目前尚無章節內容。）")
        } else {
            chapterEntries.forEachIndexed { idx, chapter ->
                appendLine("## [${idx + 1}] ${chapter.relativePath}")
                appendLine()
                appendLine(chapter.content.trimEnd())
                appendLine()
                appendLine("---")
                appendLine()
            }
        }
    }

    /**
     * Parses any imported content (TypeHush JSON bundle, multi-section TypeHush Markdown with
     * `<!-- TYPEHUSH_LORE: ... -->` markers, or plain Markdown/text from an external AI).
     */
    fun parseImportContent(
        rawContent: String,
        fallbackRelativePath: String
    ): ParsedLoreImport {
        val trimmed = rawContent.trim()
        if (trimmed.isEmpty()) {
            return ParsedLoreImport(emptyList(), isMultiFilePackage = false)
        }

        // 1. Try structured TypeHush JSON bundle first
        parseLoreJsonBundle(trimmed)?.let { bundle ->
            val sanitized = bundle.entries.mapNotNull { entry ->
                val targetPath = normalizeImportedLorePath(entry.relativePath, fallbackRelativePath)
                val body = entry.content.trimEnd()
                if (body.isBlank()) null else LoreBundleEntry(
                    relativePath = targetPath,
                    title = entry.title.ifBlank { targetPath.substringAfterLast('/').removeSuffix(".md") },
                    content = "$body\n"
                )
            }
            if (sanitized.isNotEmpty()) {
                return ParsedLoreImport(sanitized, isMultiFilePackage = true)
            }
        }

        // 2. Try multi-section TypeHush Markdown markers (`<!-- TYPEHUSH_LORE: 人物設定.md -->`)
        val matches = sectionMarkerRegex.findAll(trimmed).toList()
        if (matches.isNotEmpty()) {
            val entries = mutableListOf<LoreBundleEntry>()
            for (i in matches.indices) {
                val marker = matches[i]
                val rawTarget = marker.groupValues[1].trim()
                val bodyStart = marker.range.last + 1
                val bodyEnd = if (i + 1 < matches.size) matches[i + 1].range.first else trimmed.length
                val body = trimmed.substring(bodyStart, bodyEnd).trim()
                if (body.isEmpty()) continue
                val targetPath = normalizeImportedLorePath(rawTarget, fallbackRelativePath)
                entries.add(
                    LoreBundleEntry(
                        relativePath = targetPath,
                        title = targetPath.substringAfterLast('/').removeSuffix(".md"),
                        content = "$body\n"
                    )
                )
            }
            if (entries.isNotEmpty()) {
                return ParsedLoreImport(entries, isMultiFilePackage = true)
            }
        }

        // 3. Fallback: single plain Markdown / text document imported into fallbackRelativePath
        val safePath = normalizeImportedLorePath(fallbackRelativePath, LoreCategory.CHARACTERS.relativePath)
        return ParsedLoreImport(
            entries = listOf(
                LoreBundleEntry(
                    relativePath = safePath,
                    title = safePath.substringAfterLast('/').removeSuffix(".md"),
                    content = "$trimmed\n"
                )
            ),
            isMultiFilePackage = false
        )
    }

    internal fun normalizeImportedLorePath(rawPath: String, fallbackPath: String): String {
        val cleaned = rawPath.trim().trimStart('/').replace('\\', '/')
        if (cleaned.isEmpty() || cleaned.contains("..")) return fallbackPath
        val baseName = cleaned.substringAfterLast('/')
            .replace(Regex("[:*?\"<>|]"), "_")
            .trim()
        if (baseName.isEmpty()) return fallbackPath
        val withExt = if (
            baseName.endsWith(".md", ignoreCase = true) ||
            baseName.endsWith(".txt", ignoreCase = true)
        ) {
            baseName
        } else {
            "$baseName.md"
        }
        return if (cleaned.startsWith("$LORE_FOLDER_NAME/")) {
            "$LORE_FOLDER_NAME/$withExt"
        } else if (cleaned.contains("/")) {
            // Keep imported lore neatly inside _設定集/ so arbitrary paths never overwrite chapters
            "$LORE_FOLDER_NAME/$withExt"
        } else {
            "$LORE_FOLDER_NAME/$withExt"
        }
    }
}
