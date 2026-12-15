package com.typehush.writer

import com.typehush.writer.domain.MarkdownFormatter
import com.typehush.writer.domain.TextSnapshot
import com.typehush.writer.domain.TextStatistics
import com.typehush.writer.domain.UndoRedoManager
import com.typehush.writer.ui.editor.MarkdownBlock
import com.typehush.writer.ui.editor.MarkdownBlockParser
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
}
