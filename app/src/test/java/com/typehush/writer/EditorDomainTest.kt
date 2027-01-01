package com.typehush.writer

import com.typehush.writer.data.model.DoNotDisturbMode
import com.typehush.writer.data.model.EditorSettings
import com.typehush.writer.data.system.DoNotDisturbController
import com.typehush.writer.domain.CandidatePaginationState
import com.typehush.writer.domain.MarkdownFormatter
import com.typehush.writer.domain.TextSnapshot
import com.typehush.writer.domain.TextStatistics
import com.typehush.writer.domain.UndoRedoManager
import com.typehush.writer.ui.editor.MarkdownBlock
import com.typehush.writer.ui.editor.MarkdownBlockParser
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorDomainTest {

    @Test
    fun `counts Chinese ideographs and mixed English words accurately`() {
        val sample = "# 第一章\n\n　　「你好，TypeHush 2026！」\n"
        val stats = TextStatistics.compute(sample)
        // CJK chars: 第一章 (3) + 你好 (2) = 5; Latin/digit words: TypeHush, 2026 = 2 -> total 7
        assertEquals(5, stats.cjkCharCount)
        assertEquals(2, stats.latinWordCount)
        assertEquals(7, stats.novelWordCount)
        assertEquals(2, stats.paragraphCount)
    }

    @Test
    fun `wraps selection or places cursor inside Chinese quotation marks`() {
        val inserted = MarkdownFormatter.wrapOrInsertPair("他說", 2, 2, "「", "」")
        assertEquals("他說「」", inserted.text)
        assertEquals(3, inserted.selectionStart)
        assertEquals(3, inserted.selectionEnd)

        val wrapped = MarkdownFormatter.wrapOrInsertPair("你好世界", 0, 2, "「", "」")
        assertEquals("「你好」世界", wrapped.text)
        assertEquals(4, wrapped.selectionEnd)
    }

    @Test
    fun `toggles Markdown heading prefix cleanly`() {
        val added = MarkdownFormatter.toggleLinePrefix("第一章", 3, 3, "# ")
        assertEquals("# 第一章", added.text)
        assertEquals(5, added.selectionStart)

        val removed = MarkdownFormatter.toggleLinePrefix("# 第一章", 5, 5, "# ")
        assertEquals("第一章", removed.text)
        assertEquals(3, removed.selectionStart)
    }

    @Test
    fun `undo and redo manager restores prior snapshots`() {
        val mgr = UndoRedoManager()
        mgr.reset("初稿", 2)
        assertFalse(mgr.canUndo)

        mgr.record(TextSnapshot("初稿修訂", 4, 4))
        mgr.record(TextSnapshot("初稿修訂完成", 6, 6))
        assertTrue(mgr.canUndo)

        val u1 = mgr.undo()
        assertEquals("初稿修訂", u1?.text)
        val u2 = mgr.undo()
        assertEquals("初稿", u2?.text)
        assertFalse(mgr.canUndo)
        assertTrue(mgr.canRedo)

        val r1 = mgr.redo()
        assertEquals("初稿修訂", r1?.text)
    }

    @Test
    fun `parses Markdown headings, quotes, dividers, and paragraphs`() {
        val blocks = MarkdownBlockParser.parse("# 標題\n\n> 引文\n\n---\n\n正文段落")
        assertEquals(4, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.Heading)
        assertTrue(blocks[1] is MarkdownBlock.BlockQuote)
        assertTrue(blocks[2] is MarkdownBlock.Divider)
        assertTrue(blocks[3] is MarkdownBlock.Paragraph)
    }

    @Test
    fun `formats Denshochan ruby syntax with and without selection`() {
        val empty = MarkdownFormatter.insertDenshoRuby("正文", 2, 2)
        assertEquals("正文{|}", empty.text)
        assertEquals(3, empty.selectionStart)
        assertEquals(3, empty.selectionEnd)

        val wrapped = MarkdownFormatter.insertDenshoRuby("她叫詠恩。", 2, 4)
        assertEquals("她叫{詠恩|}。", wrapped.text)
        assertEquals(6, wrapped.selectionStart) // right after '|'
        assertEquals(6, wrapped.selectionEnd)
    }

    @Test
    fun `pads Denshochan page break with blank lines to avoid Setext heading collision`() {
        val mid = MarkdownFormatter.insertDenshoPageBreak("第一段第二段", 3, 3)
        assertEquals("第一段\n\n===\n\n第二段", mid.text)
        assertEquals(10, mid.selectionStart)

        val alreadyBlank = MarkdownFormatter.insertDenshoPageBreak("第一段\n\n", 5, 5)
        assertEquals("第一段\n\n===\n\n", alreadyBlank.text)
    }

    @Test
    fun `inserts auto-numbered Denshochan footnotes and preserves inline cursor`() {
        val first = MarkdownFormatter.insertDenshoFootnote("這是一句正文。", 6, 6)
        assertEquals("這是一句正文[^1]。\n\n[^1]: ", first.text)
        assertEquals(10, first.selectionStart) // right after [^1]

        val second = MarkdownFormatter.insertDenshoFootnote(first.text, 2, 2)
        assertEquals("這是[^2]一句正文[^1]。\n\n[^1]: \n\n[^2]: ", second.text)
        assertEquals(6, second.selectionStart) // right after [^2]
    }

    @Test
    fun `inserts Denshochan page numbers, links, images, and tables`() {
        val hiddenPage = MarkdownFormatter.insertDenshoPageNumber("段落", 2, 2, visible = false)
        assertEquals("段落[%]", hiddenPage.text)
        assertEquals(4, hiddenPage.selectionStart)

        val visiblePage = MarkdownFormatter.insertDenshoPageNumber("36", 0, 2, visible = true)
        assertEquals("[%%36]", visiblePage.text)
        assertEquals(6, visiblePage.selectionEnd)

        val linkEmpty = MarkdownFormatter.insertDenshoLink("", 0, 0)
        assertEquals("[]()", linkEmpty.text)
        assertEquals(1, linkEmpty.selectionStart)

        val linkWrapped = MarkdownFormatter.insertDenshoLink("電電轉換器", 0, 5)
        assertEquals("[電電轉換器]()", linkWrapped.text)
        assertEquals(8, linkWrapped.selectionStart)

        val img = MarkdownFormatter.insertDenshoImage("封面", 0, 2)
        assertEquals("![封面]()", img.text)
        assertEquals(6, img.selectionStart)

        val table = MarkdownFormatter.insertDenshoTable("前文", 2, 2)
        assertTrue(table.text.startsWith("前文\n\n欄位1 | 欄位2\n----- | -----\n"))
    }

    @Test
    fun `Denshochan candidate preset provides 3 clean pages of 9 items`() {
        val state = CandidatePaginationState(CandidatePaginationState.DENSHO_MARKDOWN_AND_SYMBOLS)
        assertEquals(27, state.candidates.size)
        assertEquals(3, state.totalPages)
        assertEquals("{Ruby|}", state.selectOneBased(1))
        assertEquals("「」", state.nextPage().selectOneBased(1))
        assertEquals("# H1", state.nextPage().nextPage().selectOneBased(1))
    }

    @Test
    fun `DoNotDisturbController evaluates foreground and Focus Mode policy accurately`() {
        // OFF never silences
        assertFalse(DoNotDisturbController.shouldEnableDoNotDisturb(DoNotDisturbMode.OFF, true, true))
        assertFalse(DoNotDisturbController.shouldEnableDoNotDisturb(DoNotDisturbMode.OFF, false, true))

        // FOCUS_MODE_ONLY silences only when in foreground AND Focus Mode is active
        assertFalse(DoNotDisturbController.shouldEnableDoNotDisturb(DoNotDisturbMode.FOCUS_MODE_ONLY, false, true))
        assertTrue(DoNotDisturbController.shouldEnableDoNotDisturb(DoNotDisturbMode.FOCUS_MODE_ONLY, true, true))
        assertFalse(DoNotDisturbController.shouldEnableDoNotDisturb(DoNotDisturbMode.FOCUS_MODE_ONLY, true, false))

        // ALWAYS_IN_APP silences whenever in foreground, restores immediately in background
        assertTrue(DoNotDisturbController.shouldEnableDoNotDisturb(DoNotDisturbMode.ALWAYS_IN_APP, false, true))
        assertTrue(DoNotDisturbController.shouldEnableDoNotDisturb(DoNotDisturbMode.ALWAYS_IN_APP, true, true))
        assertFalse(DoNotDisturbController.shouldEnableDoNotDisturb(DoNotDisturbMode.ALWAYS_IN_APP, true, false))
    }

    @Test
    fun `EditorSettings defaults doNotDisturbMode to OFF and stays JSON backward compatible`() {
        assertEquals(DoNotDisturbMode.OFF, EditorSettings().doNotDisturbMode)
        val json = Json { ignoreUnknownKeys = true }
        val legacy = json.decodeFromString<EditorSettings>("""{"fontSizeSp":18.0}""")
        assertEquals(DoNotDisturbMode.OFF, legacy.doNotDisturbMode)
    }
}

