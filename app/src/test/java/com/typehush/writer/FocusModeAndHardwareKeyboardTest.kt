package com.typehush.writer

import android.view.KeyEvent
import com.typehush.writer.domain.CandidatePaginationState
import com.typehush.writer.domain.CjkCandidateKeyAction
import com.typehush.writer.domain.EditorHardwareShortcut
import com.typehush.writer.domain.FocusModeCalculator
import com.typehush.writer.domain.HardwareKeyboardKeyMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusModeAndHardwareKeyboardTest {

    @Test
    fun `focus mode forces active line to exact viewport center and keeps surrounding 2 lines clear`() {
        val lineHeight = 40f
        val lineCount = 20
        val lineTops = List(lineCount) { it * lineHeight }
        val lineBottoms = List(lineCount) { (it + 1) * lineHeight }
        val viewportHeight = 800f
        val topSpacer = viewportHeight / 2f
        val maxScroll = 2000

        // Middle line (line 10): clear band must cover lines 9, 10, 11
        val midMetrics = FocusModeCalculator.computeFocusBand(
            lineTops = lineTops,
            lineBottoms = lineBottoms,
            activeLine = 10,
            topSpacerPx = topSpacer,
            viewportHeightPx = viewportHeight,
            maxScrollPx = maxScroll
        )
        assertNotNull(midMetrics)
        assertEquals(10, midMetrics!!.activeLineIndex)
        assertEquals(9, midMetrics.clearStartLineIndex)
        assertEquals(11, midMetrics.clearEndLineIndex)
        assertEquals(360f, midMetrics.clearBandTopPx, 0.01f)
        assertEquals(480f, midMetrics.clearBandBottomPx, 0.01f)

        // Verify active line center sits dead-center in viewport at targetScrollY
        val activeCenterInViewport =
            (midMetrics.viewportActiveTop(topSpacer, midMetrics.targetScrollYPx.toFloat()) +
                midMetrics.viewportActiveBottom(topSpacer, midMetrics.targetScrollYPx.toFloat())) / 2f
        assertEquals(viewportHeight / 2f, activeCenterInViewport, 1.0f)

        // First line (line 0) must still center cleanly and clamp clearStart to 0
        val firstMetrics = FocusModeCalculator.computeFocusBand(
            lineTops = lineTops,
            lineBottoms = lineBottoms,
            activeLine = 0,
            topSpacerPx = topSpacer,
            viewportHeightPx = viewportHeight,
            maxScrollPx = maxScroll
        )!!
        assertEquals(0, firstMetrics.clearStartLineIndex)
        assertEquals(1, firstMetrics.clearEndLineIndex)
        val firstCenterInViewport =
            (firstMetrics.viewportActiveTop(topSpacer, firstMetrics.targetScrollYPx.toFloat()) +
                firstMetrics.viewportActiveBottom(topSpacer, firstMetrics.targetScrollYPx.toFloat())) / 2f
        assertEquals(viewportHeight / 2f, firstCenterInViewport, 1.0f)
    }

    @Test
    fun `focus mode mask stops stay monotonic with full opacity inside clear band`() {
        val stops = FocusModeCalculator.computeMaskStops(
            viewportHeightPx = 800f,
            clearTopInViewport = 340f,
            clearBottomInViewport = 460f,
            featherPx = 20f,
            outerAlpha = 0f
        )
        assertEquals(6, stops.size)
        for (i in 1 until stops.size) {
            assertTrue("Stops must be non-decreasing", stops[i].first >= stops[i - 1].first)
        }
        assertEquals(0f, stops[0].second, 0.001f)
        assertEquals(1f, stops[2].second, 0.001f)
        assertEquals(1f, stops[3].second, 0.001f)
        assertEquals(0f, stops[5].second, 0.001f)
    }

    @Test
    fun `candidate pagination supports 1 to 9 selection and wrap-around paging`() {
        val state = CandidatePaginationState(CandidatePaginationState.NOVEL_CJK_SYMBOLS)
        assertEquals(2, state.totalPages)
        assertEquals(9, state.visibleCandidates.size)
        assertEquals("「」", state.selectOneBased(1))
        assertEquals("？", state.selectOneBased(9))
        assertNull(state.selectOneBased(10))

        val page2 = state.nextPage()
        assertEquals(1, page2.clampedPage)
        assertEquals("！", page2.selectOneBased(1))

        // Wrapping nextPage -> back to page 0; previousPage from 0 -> wraps to last page
        assertEquals(0, page2.nextPage().clampedPage)
        assertEquals(1, state.previousPage().clampedPage)
    }

    @Test
    fun `hardware keyboard key mapper maps digits, space, right, left, and editor shortcuts`() {
        assertEquals(
            CjkCandidateKeyAction.SelectIndex(0),
            HardwareKeyboardKeyMapper.mapCandidateKey(KeyEvent.KEYCODE_1)
        )
        assertEquals(
            CjkCandidateKeyAction.SelectIndex(8),
            HardwareKeyboardKeyMapper.mapCandidateKey(KeyEvent.KEYCODE_NUMPAD_9)
        )
        assertEquals(
            CjkCandidateKeyAction.NextPage,
            HardwareKeyboardKeyMapper.mapCandidateKey(KeyEvent.KEYCODE_SPACE)
        )
        assertEquals(
            CjkCandidateKeyAction.NextPage,
            HardwareKeyboardKeyMapper.mapCandidateKey(KeyEvent.KEYCODE_DPAD_RIGHT)
        )
        assertEquals(
            CjkCandidateKeyAction.PreviousPage,
            HardwareKeyboardKeyMapper.mapCandidateKey(KeyEvent.KEYCODE_DPAD_LEFT)
        )
        assertNull(
            HardwareKeyboardKeyMapper.mapCandidateKey(KeyEvent.KEYCODE_1, isCtrlPressed = true)
        )

        assertEquals(
            EditorHardwareShortcut.Undo,
            HardwareKeyboardKeyMapper.mapEditorShortcut(KeyEvent.KEYCODE_Z, isCtrlPressed = true, isShiftPressed = false, isAltPressed = false)
        )
        assertEquals(
            EditorHardwareShortcut.Redo,
            HardwareKeyboardKeyMapper.mapEditorShortcut(KeyEvent.KEYCODE_Z, isCtrlPressed = true, isShiftPressed = true, isAltPressed = false)
        )
        assertEquals(
            EditorHardwareShortcut.ToggleFocusMode,
            HardwareKeyboardKeyMapper.mapEditorShortcut(KeyEvent.KEYCODE_F, isCtrlPressed = true, isShiftPressed = true, isAltPressed = false)
        )
        assertEquals(
            EditorHardwareShortcut.ToggleCandidatePicker,
            HardwareKeyboardKeyMapper.mapEditorShortcut(KeyEvent.KEYCODE_SLASH, isCtrlPressed = true, isShiftPressed = false, isAltPressed = false)
        )
    }

    @Test
    fun `hardware keyboard cursor helper moves left, right, home, end and extends selection cleanly`() {
        val text = "第一行文字\n第二行內容"

        // Move left & right normally
        val left = com.typehush.writer.domain.HardwareKeyboardCursorHelper.moveLeft(text, 3, 3)
        assertEquals(2, left.start)
        assertEquals(2, left.end)

        val right = com.typehush.writer.domain.HardwareKeyboardCursorHelper.moveRight(text, 3, 3)
        assertEquals(4, right.start)
        assertEquals(4, right.end)

        // Collapsing selection on left/right without Shift
        val collapseLeft = com.typehush.writer.domain.HardwareKeyboardCursorHelper.moveLeft(text, 1, 4, extendSelection = false)
        assertEquals(1, collapseLeft.start)
        assertEquals(1, collapseLeft.end)

        val collapseRight = com.typehush.writer.domain.HardwareKeyboardCursorHelper.moveRight(text, 1, 4, extendSelection = false)
        assertEquals(4, collapseRight.start)
        assertEquals(4, collapseRight.end)

        // Extending selection with Shift
        val extendRight = com.typehush.writer.domain.HardwareKeyboardCursorHelper.moveRight(text, 2, 2, extendSelection = true)
        assertEquals(2, extendRight.start)
        assertEquals(3, extendRight.end)

        // Home and End on second line (index 6..11)
        val home = com.typehush.writer.domain.HardwareKeyboardCursorHelper.moveToLineStart(text, 8, 8)
        assertEquals(6, home.start)
        assertEquals(6, home.end)

        val end = com.typehush.writer.domain.HardwareKeyboardCursorHelper.moveToLineEnd(text, 8, 8)
        assertEquals(11, end.start)
        assertEquals(11, end.end)
    }

    @Test
    fun `input language preset cycles cleanly and parses locale tags`() {
        val tc = com.typehush.writer.domain.InputLanguagePreset.TRADITIONAL_CHINESE
        val jp = com.typehush.writer.domain.InputLanguagePreset.JAPANESE
        val en = com.typehush.writer.domain.InputLanguagePreset.ENGLISH
        val auto = com.typehush.writer.domain.InputLanguagePreset.AUTO

        assertEquals(jp, tc.nextCyclePreset())
        assertEquals(en, jp.nextCyclePreset())
        assertEquals(tc, en.nextCyclePreset())

        // AUTO resolves smart starting point from system locale tag
        assertEquals(jp, auto.nextCyclePreset(detectedSystemLocaleTag = "zh-Hant-HK"))
        assertEquals(en, auto.nextCyclePreset(detectedSystemLocaleTag = "ja-JP"))
        assertEquals(tc, auto.nextCyclePreset(detectedSystemLocaleTag = "en_US"))
        assertEquals(jp, auto.nextCyclePreset(detectedSystemLocaleTag = null))

        assertEquals(tc, com.typehush.writer.domain.InputLanguagePreset.fromLocaleTag("zh_TW"))
        assertEquals(jp, com.typehush.writer.domain.InputLanguagePreset.fromLocaleTag("ja-JP"))
        assertEquals(en, com.typehush.writer.domain.InputLanguagePreset.fromLocaleTag("en-GB"))
        assertNull(com.typehush.writer.domain.InputLanguagePreset.fromLocaleTag("fr-FR"))
    }

    @Test
    fun `language shortcuts switch languages without stealing Shift+Space or bare Gboard candidate keys`() {
        val tc = com.typehush.writer.domain.InputLanguagePreset.TRADITIONAL_CHINESE
        val jp = com.typehush.writer.domain.InputLanguagePreset.JAPANESE
        val en = com.typehush.writer.domain.InputLanguagePreset.ENGLISH

        // Cycle shortcuts
        assertEquals(
            EditorHardwareShortcut.CycleInputLanguage,
            HardwareKeyboardKeyMapper.mapLanguageShortcut(KeyEvent.KEYCODE_SPACE, isCtrlPressed = true, isShiftPressed = false, isAltPressed = false)
        )
        assertEquals(
            EditorHardwareShortcut.CycleInputLanguage,
            HardwareKeyboardKeyMapper.mapLanguageShortcut(KeyEvent.KEYCODE_SPACE, isCtrlPressed = false, isShiftPressed = false, isAltPressed = true)
        )
        assertEquals(
            EditorHardwareShortcut.CycleInputLanguage,
            HardwareKeyboardKeyMapper.mapLanguageShortcut(KeyEvent.KEYCODE_L, isCtrlPressed = true, isShiftPressed = true, isAltPressed = false)
        )
        assertEquals(
            EditorHardwareShortcut.CycleInputLanguage,
            HardwareKeyboardKeyMapper.mapLanguageShortcut(KeyEvent.KEYCODE_F2, isCtrlPressed = false, isShiftPressed = false, isAltPressed = false)
        )
        assertEquals(
            EditorHardwareShortcut.CycleInputLanguage,
            HardwareKeyboardKeyMapper.mapLanguageShortcut(KeyEvent.KEYCODE_LANGUAGE_SWITCH, isCtrlPressed = false, isShiftPressed = false, isAltPressed = false)
        )

        // Direct language shortcuts Alt+1 / Alt+2 / Alt+3
        assertEquals(
            EditorHardwareShortcut.SelectInputLanguage(tc),
            HardwareKeyboardKeyMapper.mapLanguageShortcut(KeyEvent.KEYCODE_1, isCtrlPressed = false, isShiftPressed = false, isAltPressed = true)
        )
        assertEquals(
            EditorHardwareShortcut.SelectInputLanguage(jp),
            HardwareKeyboardKeyMapper.mapLanguageShortcut(KeyEvent.KEYCODE_NUMPAD_2, isCtrlPressed = false, isShiftPressed = false, isAltPressed = true)
        )
        assertEquals(
            EditorHardwareShortcut.SelectInputLanguage(en),
            HardwareKeyboardKeyMapper.mapLanguageShortcut(KeyEvent.KEYCODE_3, isCtrlPressed = false, isShiftPressed = false, isAltPressed = true)
        )

        // System IME picker
        assertEquals(
            EditorHardwareShortcut.OpenSystemImePicker,
            HardwareKeyboardKeyMapper.mapLanguageShortcut(KeyEvent.KEYCODE_SPACE, isCtrlPressed = true, isShiftPressed = false, isAltPressed = true)
        )

        // CRITICAL: Shift+Space must NEVER be consumed (reserved for Gboard native language switch)
        assertNull(
            HardwareKeyboardKeyMapper.mapLanguageShortcut(KeyEvent.KEYCODE_SPACE, isCtrlPressed = false, isShiftPressed = true, isAltPressed = false)
        )
        assertNull(
            HardwareKeyboardKeyMapper.mapEditorShortcut(KeyEvent.KEYCODE_SPACE, isCtrlPressed = false, isShiftPressed = true, isAltPressed = false)
        )

        // CRITICAL: Bare digits 1-9 and arrows must NEVER be consumed by language shortcuts
        assertNull(
            HardwareKeyboardKeyMapper.mapLanguageShortcut(KeyEvent.KEYCODE_1, isCtrlPressed = false, isShiftPressed = false, isAltPressed = false)
        )
        assertNull(
            HardwareKeyboardKeyMapper.mapLanguageShortcut(KeyEvent.KEYCODE_DPAD_RIGHT, isCtrlPressed = false, isShiftPressed = false, isAltPressed = false)
        )
    }

    @Test
    fun `native EditText line metrics drive Focus Mode centering identically`() {
        val metrics = com.typehush.writer.ui.editor.EditorLineMetrics(
            lineTops = listOf(0f, 50f, 100f, 150f, 200f),
            lineBottoms = listOf(50f, 100f, 150f, 200f, 250f),
            activeLine = 2
        )
        val band = FocusModeCalculator.computeFocusBand(
            lineTops = metrics.lineTops,
            lineBottoms = metrics.lineBottoms,
            activeLine = metrics.activeLine,
            topSpacerPx = 400f,
            viewportHeightPx = 800f,
            maxScrollPx = 1000
        )!!
        assertEquals(2, band.activeLineIndex)
        assertEquals(1, band.clearStartLineIndex)
        assertEquals(3, band.clearEndLineIndex)
        assertEquals(50f, band.clearBandTopPx, 0.01f)
        assertEquals(200f, band.clearBandBottomPx, 0.01f)
    }

    @Test
    fun `native editor shortcut mapper supports Ctrl+F search and leaves all language keys to Gboard`() {
        assertEquals(
            EditorHardwareShortcut.ToggleDocumentSearch,
            HardwareKeyboardKeyMapper.mapNativeEditorShortcut(
                KeyEvent.KEYCODE_F,
                isCtrlPressed = true,
                isShiftPressed = false,
                isAltPressed = false
            )
        )
        assertEquals(
            EditorHardwareShortcut.ToggleFocusMode,
            HardwareKeyboardKeyMapper.mapNativeEditorShortcut(
                KeyEvent.KEYCODE_F,
                isCtrlPressed = true,
                isShiftPressed = true,
                isAltPressed = false
            )
        )
        assertEquals(
            EditorHardwareShortcut.TriggerSync,
            HardwareKeyboardKeyMapper.mapNativeEditorShortcut(
                KeyEvent.KEYCODE_S,
                isCtrlPressed = true,
                isShiftPressed = false,
                isAltPressed = false
            )
        )

        // Language switching keys must NOT be intercepted in native EditText mode (handled by Gboard/OS)
        assertNull(
            HardwareKeyboardKeyMapper.mapNativeEditorShortcut(
                KeyEvent.KEYCODE_SPACE,
                isCtrlPressed = true,
                isShiftPressed = false,
                isAltPressed = false
            )
        )
        assertNull(
            HardwareKeyboardKeyMapper.mapNativeEditorShortcut(
                KeyEvent.KEYCODE_SPACE,
                isCtrlPressed = false,
                isShiftPressed = true,
                isAltPressed = false
            )
        )
        assertNull(
            HardwareKeyboardKeyMapper.mapNativeEditorShortcut(
                KeyEvent.KEYCODE_SPACE,
                isCtrlPressed = false,
                isShiftPressed = false,
                isAltPressed = true
            )
        )
        assertNull(
            HardwareKeyboardKeyMapper.mapNativeEditorShortcut(
                KeyEvent.KEYCODE_1,
                isCtrlPressed = false,
                isShiftPressed = false,
                isAltPressed = true
            )
        )
        assertNull(
            HardwareKeyboardKeyMapper.mapNativeEditorShortcut(
                KeyEvent.KEYCODE_F2,
                isCtrlPressed = false,
                isShiftPressed = false,
                isAltPressed = false
            )
        )
        assertNull(
            HardwareKeyboardKeyMapper.mapNativeEditorShortcut(
                KeyEvent.KEYCODE_LANGUAGE_SWITCH,
                isCtrlPressed = false,
                isShiftPressed = false,
                isAltPressed = false
            )
        )
        assertNull(
            HardwareKeyboardKeyMapper.mapNativeEditorShortcut(
                KeyEvent.KEYCODE_A,
                isCtrlPressed = false,
                isShiftPressed = false,
                isAltPressed = false
            )
        )
    }

    @Test
    fun `soft virtual keyboard suppression only triggers automatically for system-standard physical keyboards`() {
        val standard = com.typehush.writer.data.input.HardwareKeyboardRecognition.SYSTEM_STANDARD
        val nonStandard = com.typehush.writer.data.input.HardwareKeyboardRecognition.NON_STANDARD_HID
        val none = com.typehush.writer.data.input.HardwareKeyboardRecognition.NONE

        // Standard keyboard (e.g. Logitech K760): suppresses soft IME automatically when setting is ON
        assertTrue(
            com.typehush.writer.data.input.HardwareKeyboardStatus.shouldSuppressSoftVirtualKeyboard(
                recognition = standard,
                hideVirtualKeyboardSetting = true,
                forceHardwareKeyboardMode = false
            )
        )
        // Non-standard BLE keyboard (Android Physical Keyboard = Not connected): must NOT auto-suppress
        // so Gboard can stay alive for CJK composing without flashing/crashing
        assertEquals(
            false,
            com.typehush.writer.data.input.HardwareKeyboardStatus.shouldSuppressSoftVirtualKeyboard(
                recognition = nonStandard,
                hideVirtualKeyboardSetting = true,
                forceHardwareKeyboardMode = false
            )
        )
        // Manual override still allows suppressing soft keyboard on focus if user explicitly turns it on
        assertTrue(
            com.typehush.writer.data.input.HardwareKeyboardStatus.shouldSuppressSoftVirtualKeyboard(
                recognition = nonStandard,
                hideVirtualKeyboardSetting = true,
                forceHardwareKeyboardMode = true
            )
        )
        // Turning off hideVirtualKeyboardSetting always disables suppression
        assertEquals(
            false,
            com.typehush.writer.data.input.HardwareKeyboardStatus.shouldSuppressSoftVirtualKeyboard(
                recognition = standard,
                hideVirtualKeyboardSetting = false,
                forceHardwareKeyboardMode = true
            )
        )
        assertEquals(
            false,
            com.typehush.writer.data.input.HardwareKeyboardStatus.shouldSuppressSoftVirtualKeyboard(
                recognition = none,
                hideVirtualKeyboardSetting = true,
                forceHardwareKeyboardMode = false
            )
        )
    }
}


