package com.typehush.writer

import android.view.KeyEvent
import com.typehush.writer.data.model.AppSettings
import com.typehush.writer.data.model.DailyWritingRecord
import com.typehush.writer.data.model.EditorSettings
import com.typehush.writer.data.model.ReaderTheme
import com.typehush.writer.domain.DailyWordCountTracker
import com.typehush.writer.domain.EditorHardwareShortcut
import com.typehush.writer.domain.HardwareKeyboardKeyMapper
import com.typehush.writer.domain.LoreBundleEntry
import com.typehush.writer.domain.LoreCategory
import com.typehush.writer.domain.NovelLoreTransferHelper
import com.typehush.writer.ui.editor.computeCursorLineAndColumn
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PomeraExperienceTest {

    @Test
    fun `DailyWordCountTracker tracks net and gross word deltas, streaks, and 7-day history`() {
        val today = LocalDate.of(2027, 1, 5)
        var history = emptyMap<String, DailyWritingRecord>()
        history = DailyWordCountTracker.recordDelta(history, 400, "2027-01-03")
        history = DailyWordCountTracker.recordDelta(history, 1200, "2027-01-04")
        history = DailyWordCountTracker.recordDelta(history, 850, "2027-01-05")
        history = DailyWordCountTracker.recordDelta(history, -150, "2027-01-05")

        val summary = DailyWordCountTracker.summarize(history, dailyGoal = 1000, today = today)
        assertEquals(700, summary.todayNetWords)
        assertEquals(850, summary.todayGrossAdded)
        assertEquals(1000, summary.dailyGoal)
        assertEquals(0.7f, summary.goalProgressFraction, 0.001f)
        assertFalse(summary.goalReached)
        assertEquals(3, summary.streakDays)
        assertEquals(7, summary.last7Days.size)
        assertEquals("2027-01-05", summary.last7Days.last().dateKey)
    }

    @Test
    fun `DailyWordCountTracker prunes history older than MAX_HISTORY_DAYS`() {
        var history = emptyMap<String, DailyWritingRecord>()
        val base = LocalDate.of(2026, 10, 1)
        for (i in 0 until 75) {
            val key = base.plusDays(i.toLong()).toString()
            history = DailyWordCountTracker.recordDelta(history, 100, key)
        }
        assertEquals(DailyWordCountTracker.MAX_HISTORY_DAYS, history.size)
        assertFalse(history.containsKey("2026-10-01"))
        assertTrue(history.containsKey(base.plusDays(74).toString()))
    }

    @Test
    fun `NovelLoreTransferHelper round-trips structured JSON lore bundles`() {
        val entries = listOf(
            LoreBundleEntry("_設定集/人物設定.md", "人物設定", "# 人物設定\n\n- 林硯：主角"),
            LoreBundleEntry("_設定集/劇情大綱.md", "劇情大綱", "# 劇情大綱\n\n- 第一卷：起")
        )
        val rawJson = NovelLoreTransferHelper.buildLoreJsonBundle(entries, exportedAt = "2027-01-01 09:30")
        val parsed = NovelLoreTransferHelper.parseImportContent(
            rawContent = rawJson,
            fallbackRelativePath = LoreCategory.CHARACTERS.relativePath
        )
        assertTrue(parsed.isMultiFilePackage)
        assertEquals(2, parsed.entries.size)
        assertEquals("_設定集/人物設定.md", parsed.entries[0].relativePath)
        assertTrue(parsed.entries[0].content.contains("林硯"))
        assertEquals("_設定集/劇情大綱.md", parsed.entries[1].relativePath)
    }

    @Test
    fun `NovelLoreTransferHelper exports AI Novel Organizer package and parses multi-section Markdown back`() {
        val lore = listOf(
            LoreBundleEntry("_設定集/人物設定.md", "人物設定", "# 人物\n- 主角 A")
        )
        val chapters = listOf(
            LoreBundleEntry("第一章.md", "第一章", "# 第一章\n\n主角 A 推開了門。")
        )
        val aiPkg = NovelLoreTransferHelper.buildAiNovelOrganizerPackage(
            loreEntries = lore,
            chapterEntries = chapters,
            exportedAt = "2027-01-01 09:30"
        )
        assertTrue(aiPkg.contains("給外部 AI 的整理指令"))
        assertTrue(aiPkg.contains("<!-- TYPEHUSH_LORE: 人物設定.md -->"))
        assertTrue(aiPkg.contains("主角 A 推開了門。"))

        // Simulate external AI returning two updated lore sections with markers
        val aiReturned = """
            好的，已根據全書整理完畢：
            <!-- TYPEHUSH_LORE: 人物設定.md -->
            # 人物設定
            - 主角 A：已推開門進入密室
            <!-- TYPEHUSH_LORE: 伏筆與時間線.md -->
            # 伏筆與時間線
            - [ ] 密室門後的鑰匙來源
        """.trimIndent()

        val parsed = NovelLoreTransferHelper.parseImportContent(
            rawContent = aiReturned,
            fallbackRelativePath = LoreCategory.CHARACTERS.relativePath
        )
        assertTrue(parsed.isMultiFilePackage)
        assertEquals(2, parsed.entries.size)
        assertEquals("_設定集/人物設定.md", parsed.entries[0].relativePath)
        assertEquals("_設定集/伏筆與時間線.md", parsed.entries[1].relativePath)
        assertTrue(parsed.entries[1].content.contains("鑰匙來源"))
    }

    @Test
    fun `NovelLoreTransferHelper safely sandboxes imported paths inside lore folder`() {
        val plainImport = NovelLoreTransferHelper.parseImportContent(
            rawContent = "# 新角色卡\n- 神秘客",
            fallbackRelativePath = "../escape.md"
        )
        assertFalse(plainImport.isMultiFilePackage)
        assertEquals(1, plainImport.entries.size)
        assertTrue(NovelLoreTransferHelper.isLorePath(plainImport.entries[0].relativePath))
    }

    @Test
    fun `HardwareKeyboardKeyMapper maps full Pomera keyboard-flow shortcuts cleanly`() {
        assertEquals(
            EditorHardwareShortcut.OpenCommandPalette,
            HardwareKeyboardKeyMapper.mapNativeEditorShortcut(KeyEvent.KEYCODE_K, isCtrlPressed = true, isShiftPressed = false, isAltPressed = false)
        )
        assertEquals(
            EditorHardwareShortcut.OpenCommandPalette,
            HardwareKeyboardKeyMapper.mapNativeEditorShortcut(KeyEvent.KEYCODE_M, isCtrlPressed = false, isShiftPressed = false, isAltPressed = true)
        )
        assertEquals(
            EditorHardwareShortcut.OpenCommandPalette,
            HardwareKeyboardKeyMapper.mapNativeEditorShortcut(KeyEvent.KEYCODE_F1, isCtrlPressed = false, isShiftPressed = false, isAltPressed = false)
        )
        assertEquals(
            EditorHardwareShortcut.OpenQuickFileSwitcher,
            HardwareKeyboardKeyMapper.mapNativeEditorShortcut(KeyEvent.KEYCODE_P, isCtrlPressed = true, isShiftPressed = false, isAltPressed = false)
        )
        assertEquals(
            EditorHardwareShortcut.ToggleSplitScreen,
            HardwareKeyboardKeyMapper.mapNativeEditorShortcut(KeyEvent.KEYCODE_BACKSLASH, isCtrlPressed = true, isShiftPressed = false, isAltPressed = false)
        )
        assertEquals(
            EditorHardwareShortcut.SwitchSplitPaneFocus,
            HardwareKeyboardKeyMapper.mapNativeEditorShortcut(KeyEvent.KEYCODE_W, isCtrlPressed = false, isShiftPressed = false, isAltPressed = true)
        )
        assertEquals(
            EditorHardwareShortcut.OpenLoreTransfer,
            HardwareKeyboardKeyMapper.mapNativeEditorShortcut(KeyEvent.KEYCODE_E, isCtrlPressed = true, isShiftPressed = true, isAltPressed = false)
        )
        assertEquals(
            EditorHardwareShortcut.OpenDailyWordStats,
            HardwareKeyboardKeyMapper.mapNativeEditorShortcut(KeyEvent.KEYCODE_W, isCtrlPressed = true, isShiftPressed = true, isAltPressed = false)
        )
        assertEquals(
            EditorHardwareShortcut.ExitImmersiveOrOverlay,
            HardwareKeyboardKeyMapper.mapNativeEditorShortcut(KeyEvent.KEYCODE_ESCAPE, isCtrlPressed = false, isShiftPressed = false, isAltPressed = false)
        )
    }

    @Test
    fun `computeCursorLineAndColumn returns accurate 1-based line and column`() {
        val sample = "第一行\n第二行測試\n第三行"
        assertEquals(1 to 1, computeCursorLineAndColumn(sample, 0))
        assertEquals(1 to 4, computeCursorLineAndColumn(sample, 3))
        assertEquals(2 to 1, computeCursorLineAndColumn(sample, 4))
        assertEquals(2 to 4, computeCursorLineAndColumn(sample, 7))
        assertEquals(3 to 4, computeCursorLineAndColumn(sample, sample.length))
    }

    @Test
    fun `Pomera settings stay JSON backward compatible and include POMERA_DARK theme`() {
        val json = Json { ignoreUnknownKeys = true }
        val legacySettings = json.decodeFromString<AppSettings>("""{"editor":{"fontSizeSp":19.0}}""")
        assertTrue(legacySettings.editor.pomeraFocusMachineMode)
        assertEquals(2000, legacySettings.editor.dailyWordGoal)
        assertTrue(legacySettings.dailyWritingHistory.isEmpty())
        assertNotNull(EditorSettings(theme = ReaderTheme.POMERA_DARK))
    }
}
