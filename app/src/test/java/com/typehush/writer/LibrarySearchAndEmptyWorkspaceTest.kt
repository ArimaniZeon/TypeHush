package com.typehush.writer

import com.typehush.writer.data.storage.LocalNovelRepository
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class LibrarySearchAndEmptyWorkspaceTest {

    private lateinit var tempDir: File
    private lateinit var repo: LocalNovelRepository

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("typehush_library_test").toFile()
        repo = LocalNovelRepository(tempDir)
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun `fresh workspace starts completely empty without sample files`() = runTest {
        assertTrue(repo.loadTree().isEmpty())
        assertTrue(repo.listAllMarkdownFiles().isEmpty())
        assertEquals(0, tempDir.listFiles()?.size ?: 0)
    }

    @Test
    fun `full-text search scans all documents, counts matches, and builds accurate highlights`() = runTest {
        repo.writeFile(
            "星河紀/第一章_啟程.md",
            """
            # 第一章 啟程

            青霜劍在劍鞘中微微鳴響。
            林寒握緊青霜劍，望向遠方的星海。
            """.trimIndent()
        )
        repo.writeFile(
            "星河紀/設定/武器清單.txt",
            "主武器：青霜劍（上古玄鐵鍛造）"
        )
        repo.writeFile(
            "雜記/青霜劍傳說.md",
            "這是一篇關於古老神兵的標題筆記。"
        )
        repo.writeFile(
            "雜記/無關筆記.md",
            "今日無風無雨。"
        )

        val results = repo.searchAllFiles("青霜劍")
        assertEquals(3, results.size)

        // File with 2 content hits should rank first
        val first = results[0]
        assertEquals("星河紀/第一章_啟程.md", first.relativePath)
        assertEquals(2, first.totalMatchCount)
        assertEquals(2, first.matches.size)
        assertEquals(3, first.matches[0].lineNumber)
        assertEquals(4, first.matches[1].lineNumber)

        val firstSnippet = first.matches[0]
        assertEquals(
            "青霜劍",
            firstSnippet.linePreview.substring(
                firstSnippet.highlightStartInPreview,
                firstSnippet.highlightEndInPreview
            )
        )

        // Verify file offset matches actual file text
        val fileContent = repo.readFile(first.relativePath)
        assertEquals(
            "青霜劍",
            fileContent.substring(firstSnippet.matchStartInFile, firstSnippet.matchEndInFile)
        )

        // Title-only match should still be returned
        val titleOnly = results.first { it.relativePath == "雜記/青霜劍傳說.md" }
        assertTrue(titleOnly.titleMatched)
        assertEquals(0, titleOnly.totalMatchCount)
    }

    @Test
    fun `full-text search includes unsaved in-memory content of active chapter`() = runTest {
        repo.writeFile("第一章.md", "磁碟上的舊草稿")

        val results = repo.searchAllFiles(
            query = "未儲存關鍵詞",
            activeUnsavedPath = "第一章.md",
            activeUnsavedContent = "第一行\n這段文字包含未儲存關鍵詞的內容"
        )

        assertEquals(1, results.size)
        assertEquals("第一章.md", results[0].relativePath)
        assertEquals(1, results[0].totalMatchCount)
        assertEquals(2, results[0].matches[0].lineNumber)
    }

    @Test
    fun `in-document search finds all case-insensitive occurrences and wraps next and previous indices`() {
        val doc = "林寒握緊青霜劍，說道：TypeHush 記錄了青霜劍與 typehush 的傳說。"

        val cjkMatches = com.typehush.writer.domain.InDocumentSearchHelper.findMatches(doc, "青霜劍")
        assertEquals(2, cjkMatches.size)
        assertEquals("青霜劍", doc.substring(cjkMatches[0].start, cjkMatches[0].end))
        assertEquals("青霜劍", doc.substring(cjkMatches[1].start, cjkMatches[1].end))

        val enMatches = com.typehush.writer.domain.InDocumentSearchHelper.findMatches(doc, "typehush")
        assertEquals(2, enMatches.size)
        assertEquals("TypeHush", doc.substring(enMatches[0].start, enMatches[0].end))
        assertEquals("typehush", doc.substring(enMatches[1].start, enMatches[1].end))

        assertTrue(com.typehush.writer.domain.InDocumentSearchHelper.findMatches(doc, "").isEmpty())
        assertEquals(-1, com.typehush.writer.domain.InDocumentSearchHelper.nextMatchIndex(0, 0))
        assertEquals(-1, com.typehush.writer.domain.InDocumentSearchHelper.previousMatchIndex(0, 0))

        // Wrap-around navigation across 3 matches
        assertEquals(0, com.typehush.writer.domain.InDocumentSearchHelper.nextMatchIndex(-1, 3))
        assertEquals(1, com.typehush.writer.domain.InDocumentSearchHelper.nextMatchIndex(0, 3))
        assertEquals(0, com.typehush.writer.domain.InDocumentSearchHelper.nextMatchIndex(2, 3))
        assertEquals(2, com.typehush.writer.domain.InDocumentSearchHelper.previousMatchIndex(0, 3))
        assertEquals(1, com.typehush.writer.domain.InDocumentSearchHelper.previousMatchIndex(2, 3))
    }

    @Test
    fun `AppSettings persists collapsedFolderPaths and defaults safely on legacy JSON`() {
        val json = kotlinx.serialization.json.Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
        val settings = com.typehush.writer.data.model.AppSettings(
            collapsedFolderPaths = setOf("第一卷", "第一卷/設定集")
        )
        val encoded = json.encodeToString(com.typehush.writer.data.model.AppSettings.serializer(), settings)
        val decoded = json.decodeFromString(com.typehush.writer.data.model.AppSettings.serializer(), encoded)
        assertEquals(setOf("第一卷", "第一卷/設定集"), decoded.collapsedFolderPaths)

        // Legacy settings JSON without collapsedFolderPaths must default to emptySet
        val legacyDecoded = json.decodeFromString(com.typehush.writer.data.model.AppSettings.serializer(), "{}")
        assertTrue(legacyDecoded.collapsedFolderPaths.isEmpty())
    }
}

