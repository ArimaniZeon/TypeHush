package com.typehush.writer.domain

import android.view.KeyEvent

sealed interface CjkCandidateKeyAction {
    data class SelectIndex(val zeroBasedIndex: Int) : CjkCandidateKeyAction
    data object NextPage : CjkCandidateKeyAction
    data object PreviousPage : CjkCandidateKeyAction
    data object CommitDefault : CjkCandidateKeyAction
    data object Cancel : CjkCandidateKeyAction
}

/**
 * Preferred input language presets passed to Gboard / Android IME via EditorInfo.hintLocales
 * so users can switch between Traditional Chinese, Japanese, and English directly from a
 * Bluetooth keyboard or compact bar without opening the virtual keyboard or tapping the globe key.
 */
enum class InputLanguagePreset(
    val shortLabel: String,
    val displayName: String,
    val bcp47Tags: List<String>
) {
    AUTO("自動", "跟隨 Gboard", emptyList()),
    TRADITIONAL_CHINESE("繁中", "中文（繁體）", listOf("zh-Hant-HK", "zh-Hant-TW", "zh-HK", "zh-TW", "zh-Hant")),
    JAPANESE("日文", "日本語", listOf("ja-JP", "ja")),
    ENGLISH("EN", "English", listOf("en-US", "en-GB", "en"));

    fun nextCyclePreset(detectedSystemLocaleTag: String? = null): InputLanguagePreset {
        val base = if (this == AUTO) {
            fromLocaleTag(detectedSystemLocaleTag) ?: TRADITIONAL_CHINESE
        } else {
            this
        }
        return when (base) {
            AUTO, TRADITIONAL_CHINESE -> JAPANESE
            JAPANESE -> ENGLISH
            ENGLISH -> TRADITIONAL_CHINESE
        }
    }

    companion object {
        val QUICK_SWITCH_ORDER: List<InputLanguagePreset> = listOf(
            TRADITIONAL_CHINESE,
            JAPANESE,
            ENGLISH
        )

        fun fromLocaleTag(tag: String?): InputLanguagePreset? {
            val normalized = tag?.trim()?.lowercase()?.replace('_', '-') ?: return null
            return when {
                normalized.startsWith("ja") -> JAPANESE
                normalized.startsWith("en") -> ENGLISH
                normalized.startsWith("zh") -> TRADITIONAL_CHINESE
                else -> null
            }
        }
    }
}

sealed interface EditorHardwareShortcut {
    data object Undo : EditorHardwareShortcut
    data object Redo : EditorHardwareShortcut
    data object ToggleFocusMode : EditorHardwareShortcut
    data object ToggleFullscreen : EditorHardwareShortcut
    data object TriggerSync : EditorHardwareShortcut
    data object ToggleCandidatePicker : EditorHardwareShortcut
    data object ToggleDocumentSearch : EditorHardwareShortcut
    data object OpenCommandPalette : EditorHardwareShortcut
    data object OpenQuickFileSwitcher : EditorHardwareShortcut
    data object ToggleDrawer : EditorHardwareShortcut
    data object CreateNewChapter : EditorHardwareShortcut
    data object ToggleSplitScreen : EditorHardwareShortcut
    data object SwitchSplitPaneFocus : EditorHardwareShortcut
    data object OpenLoreTransfer : EditorHardwareShortcut
    data object OpenDailyWordStats : EditorHardwareShortcut
    data object TogglePreviewMode : EditorHardwareShortcut
    data object OpenAiAssistant : EditorHardwareShortcut
    data object OpenSettings : EditorHardwareShortcut
    data object ExitImmersiveOrOverlay : EditorHardwareShortcut
    data object CycleInputLanguage : EditorHardwareShortcut
    data class SelectInputLanguage(val preset: InputLanguagePreset) : EditorHardwareShortcut
    data object OpenSystemImePicker : EditorHardwareShortcut
}

/**
 * Pure pagination state for CJK / punctuation candidate selection via hardware keyboard:
 * - Digits 1..9 select items on the current page.
 * - Space or Right Arrow advances to the next page (wrapping smoothly).
 * - Left Arrow returns to the previous page (wrapping smoothly).
 */
data class CandidatePaginationState(
    val candidates: List<String> = emptyList(),
    val pageSize: Int = 9,
    val currentPage: Int = 0
) {
    val isActive: Boolean
        get() = candidates.isNotEmpty()

    val safePageSize: Int
        get() = pageSize.coerceIn(1, 9)

    val totalPages: Int
        get() = if (candidates.isEmpty()) 0 else (candidates.size + safePageSize - 1) / safePageSize

    val clampedPage: Int
        get() = if (totalPages == 0) 0 else currentPage.coerceIn(0, totalPages - 1)

    val visibleCandidates: List<String>
        get() {
            if (candidates.isEmpty()) return emptyList()
            val start = clampedPage * safePageSize
            val end = (start + safePageSize).coerceAtMost(candidates.size)
            return candidates.subList(start, end)
        }

    fun nextPage(): CandidatePaginationState {
        if (totalPages <= 1) return this
        return copy(currentPage = (clampedPage + 1) % totalPages)
    }

    fun previousPage(): CandidatePaginationState {
        if (totalPages <= 1) return this
        return copy(currentPage = (clampedPage - 1 + totalPages) % totalPages)
    }

    fun selectOneBased(number: Int): String? {
        if (number !in 1..safePageSize) return null
        return visibleCandidates.getOrNull(number - 1)
    }

    fun selectZeroBased(index: Int): String? {
        return visibleCandidates.getOrNull(index)
    }

    companion object {
        /**
         * Built-in novel writing CJK punctuation & symbol candidate set usable directly
         * from a Bluetooth keyboard with 1-9 selection and Space/Right/Left paging.
         */
        val NOVEL_CJK_SYMBOLS: List<String> = listOf(
            "「」", "『』", "《》", "……", "——", "，", "。", "、", "？",
            "！", "：", "；", "（）", "【】", "·", "～", "　　", "—"
        )

        /**
         * Denshochan Converter Markdown (DDmd) + novel punctuation preset for Bluetooth keyboard
         * 1-9 instant insertion and Space/Arrow paging (Ctrl+/).
         */
        val DENSHO_MARKDOWN_AND_SYMBOLS: List<String> = listOf(
            // Page 1: Denshochan Markdown essentials
            "{Ruby|}", "^縱中橫^", "**粗體**", "*斜體*", "## H2", "===換頁", "[^n]注釋", "> 引用", "![圖]()",
            // Page 2: Novel CJK punctuation
            "「」", "『』", "《》", "……", "——", "，", "。", "？", "！",
            // Page 3: Extended Denshochan Markdown & formatting
            "# H1", "### H3", "- 列表", "1. 編號", "[連結]()", "[%頁碼]", "[%%顯頁]", "`程式`", "表格"
        )

        /**
         * Universal, language-agnostic Markdown formatting items for quick 1-9 hardware
         * keyboard application (`Ctrl+/`) — zero forced CJK punctuation.
         */
        val MARKDOWN_FORMAT_ITEMS: List<String> = listOf(
            // Page 1: Core Markdown formatting
            "# H1", "## H2", "### H3", "**B**", "*I*", "~~S~~", "`Code`", "> Quote", "- List",
            // Page 2: Structure & extended Markdown
            "1. List", "- [ ]", "[Link]()", "![Img]()", "---", "Table", "[^n]", "{Ruby|}", "==="
        )
    }
}

object HardwareKeyboardKeyMapper {

    /**
     * Maps a raw Android KeyEvent keyCode into a CJK candidate selection/paging action
     * when candidate navigation is active.
     */
    fun mapCandidateKey(
        keyCode: Int,
        isCtrlPressed: Boolean = false,
        isAltPressed: Boolean = false,
        isMetaPressed: Boolean = false
    ): CjkCandidateKeyAction? {
        if (isCtrlPressed || isAltPressed || isMetaPressed) return null
        return when (keyCode) {
            KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_NUMPAD_1 -> CjkCandidateKeyAction.SelectIndex(0)
            KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_NUMPAD_2 -> CjkCandidateKeyAction.SelectIndex(1)
            KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_NUMPAD_3 -> CjkCandidateKeyAction.SelectIndex(2)
            KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_NUMPAD_4 -> CjkCandidateKeyAction.SelectIndex(3)
            KeyEvent.KEYCODE_5, KeyEvent.KEYCODE_NUMPAD_5 -> CjkCandidateKeyAction.SelectIndex(4)
            KeyEvent.KEYCODE_6, KeyEvent.KEYCODE_NUMPAD_6 -> CjkCandidateKeyAction.SelectIndex(5)
            KeyEvent.KEYCODE_7, KeyEvent.KEYCODE_NUMPAD_7 -> CjkCandidateKeyAction.SelectIndex(6)
            KeyEvent.KEYCODE_8, KeyEvent.KEYCODE_NUMPAD_8 -> CjkCandidateKeyAction.SelectIndex(7)
            KeyEvent.KEYCODE_9, KeyEvent.KEYCODE_NUMPAD_9 -> CjkCandidateKeyAction.SelectIndex(8)
            KeyEvent.KEYCODE_SPACE,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_PAGE_DOWN -> CjkCandidateKeyAction.NextPage
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_PAGE_UP -> CjkCandidateKeyAction.PreviousPage
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER -> CjkCandidateKeyAction.CommitDefault
            KeyEvent.KEYCODE_ESCAPE -> CjkCandidateKeyAction.Cancel
            else -> null
        }
    }

    /**
     * Maps hardware keyboard language-switching shortcuts (safe to check even while composing).
     * Intentionally NEVER consumes Shift+Space so Gboard's own native Shift+Space language switch
     * continues to work unobstructed.
     */
    fun mapLanguageShortcut(
        keyCode: Int,
        isCtrlPressed: Boolean,
        isShiftPressed: Boolean,
        isAltPressed: Boolean
    ): EditorHardwareShortcut? {
        return when {
            // Ctrl+Alt+Space opens Android's native IME picker dialog
            isCtrlPressed && isAltPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_SPACE ->
                EditorHardwareShortcut.OpenSystemImePicker
            // Ctrl+Space (if unconsumed by OS/Gboard), Alt+Space, Ctrl+Shift+L, F2, or dedicated Globe key
            (isCtrlPressed && !isAltPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_SPACE) ||
                (isAltPressed && !isCtrlPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_SPACE) ||
                (isCtrlPressed && isShiftPressed && !isAltPressed && keyCode == KeyEvent.KEYCODE_L) ||
                (!isCtrlPressed && !isAltPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_F2) ||
                (!isCtrlPressed && !isAltPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_LANGUAGE_SWITCH) ->
                EditorHardwareShortcut.CycleInputLanguage
            // Direct language switching: Alt+1 (繁中), Alt+2 (日文), Alt+3 (English)
            isAltPressed && !isCtrlPressed && !isShiftPressed &&
                (keyCode == KeyEvent.KEYCODE_1 || keyCode == KeyEvent.KEYCODE_NUMPAD_1) ->
                EditorHardwareShortcut.SelectInputLanguage(InputLanguagePreset.TRADITIONAL_CHINESE)
            isAltPressed && !isCtrlPressed && !isShiftPressed &&
                (keyCode == KeyEvent.KEYCODE_2 || keyCode == KeyEvent.KEYCODE_NUMPAD_2) ->
                EditorHardwareShortcut.SelectInputLanguage(InputLanguagePreset.JAPANESE)
            isAltPressed && !isCtrlPressed && !isShiftPressed &&
                (keyCode == KeyEvent.KEYCODE_3 || keyCode == KeyEvent.KEYCODE_NUMPAD_3) ->
                EditorHardwareShortcut.SelectInputLanguage(InputLanguagePreset.ENGLISH)
            else -> null
        }
    }

    /**
     * Maps pure writing/editor shortcuts for native EditText (intentionally does NOT intercept
     * any IME language-switching keys so Gboard & Android OS manage input language natively).
     */
    fun mapNativeEditorShortcut(
        keyCode: Int,
        isCtrlPressed: Boolean,
        isShiftPressed: Boolean,
        isAltPressed: Boolean
    ): EditorHardwareShortcut? {
        return when {
            isCtrlPressed && !isAltPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_Z ->
                EditorHardwareShortcut.Undo
            isCtrlPressed && !isAltPressed && isShiftPressed && keyCode == KeyEvent.KEYCODE_Z ->
                EditorHardwareShortcut.Redo
            isCtrlPressed && !isAltPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_Y ->
                EditorHardwareShortcut.Redo
            isCtrlPressed && !isAltPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_S ->
                EditorHardwareShortcut.TriggerSync
            isCtrlPressed && !isAltPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_F ->
                EditorHardwareShortcut.ToggleDocumentSearch
            (isCtrlPressed && isShiftPressed && keyCode == KeyEvent.KEYCODE_F) ||
                (isAltPressed && !isCtrlPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_F) ->
                EditorHardwareShortcut.ToggleFocusMode
            keyCode == KeyEvent.KEYCODE_F11 ->
                EditorHardwareShortcut.ToggleFullscreen
            isCtrlPressed && !isAltPressed && keyCode == KeyEvent.KEYCODE_SLASH ->
                EditorHardwareShortcut.ToggleCandidatePicker
            // Pomera DM250 full-keyboard-flow shortcuts
            (isCtrlPressed && !isAltPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_K) ||
                (isAltPressed && !isCtrlPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_M) ||
                (!isCtrlPressed && !isAltPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_F1) ->
                EditorHardwareShortcut.OpenCommandPalette
            (isCtrlPressed && !isAltPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_P) ||
                (isAltPressed && !isCtrlPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_O) ->
                EditorHardwareShortcut.OpenQuickFileSwitcher
            isCtrlPressed && !isAltPressed && isShiftPressed && keyCode == KeyEvent.KEYCODE_P ->
                EditorHardwareShortcut.TogglePreviewMode
            isCtrlPressed && !isAltPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_B ->
                EditorHardwareShortcut.ToggleDrawer
            isCtrlPressed && !isAltPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_N ->
                EditorHardwareShortcut.CreateNewChapter
            (isCtrlPressed && !isAltPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_BACKSLASH) ||
                (isAltPressed && !isCtrlPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_V) ->
                EditorHardwareShortcut.ToggleSplitScreen
            (isCtrlPressed && !isAltPressed && isShiftPressed && keyCode == KeyEvent.KEYCODE_BACKSLASH) ||
                (isAltPressed && !isCtrlPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_W) ->
                EditorHardwareShortcut.SwitchSplitPaneFocus
            isCtrlPressed && !isAltPressed && isShiftPressed && keyCode == KeyEvent.KEYCODE_E ->
                EditorHardwareShortcut.OpenLoreTransfer
            isCtrlPressed && !isAltPressed && isShiftPressed && keyCode == KeyEvent.KEYCODE_W ->
                EditorHardwareShortcut.OpenDailyWordStats
            isCtrlPressed && !isAltPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_J ->
                EditorHardwareShortcut.OpenAiAssistant
            isCtrlPressed && !isAltPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_COMMA ->
                EditorHardwareShortcut.OpenSettings
            !isCtrlPressed && !isAltPressed && !isShiftPressed && keyCode == KeyEvent.KEYCODE_ESCAPE ->
                EditorHardwareShortcut.ExitImmersiveOrOverlay
            else -> null
        }
    }

    /**
     * Maps hardware keyboard editor shortcuts when not actively composing CJK candidates.
     */
    fun mapEditorShortcut(
        keyCode: Int,
        isCtrlPressed: Boolean,
        isShiftPressed: Boolean,
        isAltPressed: Boolean
    ): EditorHardwareShortcut? {
        mapLanguageShortcut(keyCode, isCtrlPressed, isShiftPressed, isAltPressed)?.let { return it }
        return mapNativeEditorShortcut(keyCode, isCtrlPressed, isShiftPressed, isAltPressed)
    }

    fun isDirectionalNavigationKey(keyCode: Int): Boolean {
        return keyCode == KeyEvent.KEYCODE_DPAD_LEFT ||
            keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ||
            keyCode == KeyEvent.KEYCODE_DPAD_UP ||
            keyCode == KeyEvent.KEYCODE_DPAD_DOWN ||
            keyCode == KeyEvent.KEYCODE_PAGE_UP ||
            keyCode == KeyEvent.KEYCODE_PAGE_DOWN
    }
}

data class CursorSelectionRange(
    val start: Int,
    val end: Int
)

/**
 * Pure cursor navigation helper for Bluetooth/hardware keyboard Left, Right, Home, and End keys
 * during normal (non-composing) text editing, preserving surrogate pairs and Shift selection.
 */
object HardwareKeyboardCursorHelper {

    fun moveLeft(
        text: String,
        selectionStart: Int,
        selectionEnd: Int,
        extendSelection: Boolean = false
    ): CursorSelectionRange {
        val safeStart = selectionStart.coerceIn(0, text.length)
        val safeEnd = selectionEnd.coerceIn(0, text.length)
        if (!extendSelection && safeStart != safeEnd) {
            val target = minOf(safeStart, safeEnd)
            return CursorSelectionRange(target, target)
        }
        val prev = previousCodePointIndex(text, safeEnd)
        return if (extendSelection) {
            CursorSelectionRange(safeStart, prev)
        } else {
            CursorSelectionRange(prev, prev)
        }
    }

    fun moveRight(
        text: String,
        selectionStart: Int,
        selectionEnd: Int,
        extendSelection: Boolean = false
    ): CursorSelectionRange {
        val safeStart = selectionStart.coerceIn(0, text.length)
        val safeEnd = selectionEnd.coerceIn(0, text.length)
        if (!extendSelection && safeStart != safeEnd) {
            val target = maxOf(safeStart, safeEnd)
            return CursorSelectionRange(target, target)
        }
        val next = nextCodePointIndex(text, safeEnd)
        return if (extendSelection) {
            CursorSelectionRange(safeStart, next)
        } else {
            CursorSelectionRange(next, next)
        }
    }

    fun moveToLineStart(
        text: String,
        selectionStart: Int,
        selectionEnd: Int,
        extendSelection: Boolean = false
    ): CursorSelectionRange {
        val safeStart = selectionStart.coerceIn(0, text.length)
        val safeEnd = selectionEnd.coerceIn(0, text.length)
        val lineStart = if (safeEnd == 0) {
            0
        } else {
            val prevNl = text.lastIndexOf('\n', safeEnd - 1)
            if (prevNl < 0) 0 else prevNl + 1
        }
        return if (extendSelection) {
            CursorSelectionRange(safeStart, lineStart)
        } else {
            CursorSelectionRange(lineStart, lineStart)
        }
    }

    fun moveToLineEnd(
        text: String,
        selectionStart: Int,
        selectionEnd: Int,
        extendSelection: Boolean = false
    ): CursorSelectionRange {
        val safeStart = selectionStart.coerceIn(0, text.length)
        val safeEnd = selectionEnd.coerceIn(0, text.length)
        val nextNl = text.indexOf('\n', safeEnd)
        val lineEnd = if (nextNl < 0) text.length else nextNl
        return if (extendSelection) {
            CursorSelectionRange(safeStart, lineEnd)
        } else {
            CursorSelectionRange(lineEnd, lineEnd)
        }
    }

    private fun previousCodePointIndex(text: String, index: Int): Int {
        if (index <= 0) return 0
        return runCatching { Character.offsetByCodePoints(text, index, -1) }
            .getOrElse { (index - 1).coerceAtLeast(0) }
    }

    private fun nextCodePointIndex(text: String, index: Int): Int {
        if (index >= text.length) return text.length
        return runCatching { Character.offsetByCodePoints(text, index, 1) }
            .getOrElse { (index + 1).coerceAtMost(text.length) }
    }
}
