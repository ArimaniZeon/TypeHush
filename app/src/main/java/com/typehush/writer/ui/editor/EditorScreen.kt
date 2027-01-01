package com.typehush.writer.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.typehush.writer.data.input.SystemImeStatus
import com.typehush.writer.data.model.EditorSettings
import com.typehush.writer.data.model.NovelNode
import com.typehush.writer.domain.CandidatePaginationState
import com.typehush.writer.domain.CjkCandidateKeyAction
import com.typehush.writer.domain.DailyWritingSummary
import com.typehush.writer.domain.EditorHardwareShortcut
import com.typehush.writer.domain.FocusModeCalculator
import com.typehush.writer.domain.InDocumentSearchHelper
import com.typehush.writer.domain.LoreCategory
import com.typehush.writer.domain.LoreExportFormat
import com.typehush.writer.domain.LoreImportMode
import com.typehush.writer.domain.NovelTextStats
import com.typehush.writer.ui.i18n.LocalAppStrings
import com.typehush.writer.ui.theme.LocalTypeHushPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class TopSyncIndicator {
    DISABLED,
    SYNCED,
    UNSAVED,
    SYNCING,
    CONFLICT
}

@Composable
fun EditorScreen(
    chapterTitle: String,
    activeFilePath: String?,
    hasActiveFile: Boolean,
    textFieldValue: TextFieldValue,
    cursorRestoreToken: Int = 0,
    stats: NovelTextStats,
    dailyWritingSummary: DailyWritingSummary,
    allWorkspaceFiles: List<NovelNode>,
    editorSettings: EditorSettings,
    isFullscreen: Boolean,
    isPreviewMode: Boolean,
    isSplitScreenOpen: Boolean,
    splitPaneFilePath: String?,
    splitPaneTextFieldValue: TextFieldValue,
    splitPaneStats: NovelTextStats,
    splitPaneHasUnsavedChanges: Boolean,
    isHardwareKeyboardConnected: Boolean,
    shouldSuppressVirtualKeyboard: Boolean,
    isDoNotDisturbActive: Boolean = false,
    systemImeStatus: SystemImeStatus,
    canUndo: Boolean,
    canRedo: Boolean,
    syncIndicator: TopSyncIndicator,
    statusMessage: String?,
    onValueChange: (TextFieldValue) -> Unit,
    onToolbarAction: (QuickToolbarAction) -> Unit,
    onOpenDrawer: () -> Unit,
    onCreateFirstChapter: (title: String) -> Unit,
    onOpenFile: (String) -> Unit,
    onOpenWebDavSettings: () -> Unit,
    onToggleFocusMode: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onTogglePreview: () -> Unit,
    onToggleSplitScreen: () -> Unit,
    onCloseSplitScreen: () -> Unit,
    onSelectSplitLoreCategory: (LoreCategory) -> Unit,
    onSelectSplitFile: (String) -> Unit,
    onSplitPaneValueChange: (TextFieldValue) -> Unit,
    onUpdateDailyWordGoal: (Int) -> Unit,
    onExportLoreToFile: (LoreExportFormat) -> Unit,
    onCopyLoreExportToClipboard: (LoreExportFormat) -> Unit,
    onImportLoreFromFile: (LoreImportMode) -> Unit,
    onImportLoreFromClipboard: (LoreImportMode) -> Unit,
    onOpenAiAssistant: () -> Unit,
    onTriggerSync: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestHideSoftKeyboard: () -> Unit,
    onOpenSystemImePicker: () -> Unit,
    onOpenPhysicalKeyboardSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTypeHushPalette.current
    val strings = LocalAppStrings.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val realKeyboardController = LocalSoftwareKeyboardController.current
    val scrollState = rememberScrollState()
    val searchFocusRequester = remember { FocusRequester() }

    var showCreateChapterDialog by remember { mutableStateOf(false) }
    var showCommandPalette by remember { mutableStateOf(false) }
    var showQuickFileSwitcher by remember { mutableStateOf(false) }
    var showDailyStatsDialog by remember { mutableStateOf(false) }
    var showLoreTransferDialog by remember { mutableStateOf(false) }
    var viewportHeightPx by remember { mutableIntStateOf(0) }
    var editorLineMetrics by remember { mutableStateOf<EditorLineMetrics?>(null) }
    var candidateState by remember { mutableStateOf(CandidatePaginationState()) }
    var forceShowToolbarWithHwKeyboard by remember { mutableStateOf(false) }
    var sawFullVirtualKeyboardWithHardware by remember { mutableStateOf(false) }

    // In-document search state (strictly scoped to the currently open editing document)
    var isDocumentSearchOpen by remember { mutableStateOf(false) }
    var documentSearchQuery by remember { mutableStateOf("") }
    var activeSearchMatchIndex by remember { mutableIntStateOf(-1) }
    var editTextRef by remember { mutableStateOf<NovelEditText?>(null) }
    var editorFocusRequestToken by remember { mutableIntStateOf(0) }
    var splitFocusRequestToken by remember { mutableIntStateOf(0) }

    val isFocusModeActive = hasActiveFile && !isPreviewMode && editorSettings.focusModeEnabled
    val isImmersiveChromeHidden = isFullscreen
    val todayWordDisplay = if (dailyWritingSummary.todayNetWords > 0) {
        dailyWritingSummary.todayNetWords
    } else {
        dailyWritingSummary.todayGrossAdded
    }
    val (cursorLine, cursorCol) = remember(textFieldValue.text, textFieldValue.selection.end) {
        computeCursorLineAndColumn(textFieldValue.text, textFieldValue.selection.end)
    }
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val imeHeightDp = with(density) { imeBottomPx.toDp() }
    val isFullVirtualKeyboardVisible = imeHeightDp > 140.dp

    val documentSearchMatches = remember(isDocumentSearchOpen, hasActiveFile, textFieldValue.text, documentSearchQuery) {
        if (isDocumentSearchOpen && hasActiveFile && documentSearchQuery.isNotEmpty()) {
            InDocumentSearchHelper.findMatches(textFieldValue.text, documentSearchQuery)
        } else {
            emptyList()
        }
    }

    LaunchedEffect(hasActiveFile) {
        if (!hasActiveFile) {
            isDocumentSearchOpen = false
            documentSearchQuery = ""
            activeSearchMatchIndex = -1
        }
    }

    LaunchedEffect(isDocumentSearchOpen) {
        if (isDocumentSearchOpen) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    // Passive diagnostic ONLY: never call hideSoftInputFromWindow() in a loop here
    LaunchedEffect(shouldSuppressVirtualKeyboard, isFullVirtualKeyboardVisible) {
        sawFullVirtualKeyboardWithHardware = shouldSuppressVirtualKeyboard && isFullVirtualKeyboardVisible
    }

    val normalVerticalPaddingDp = if (isFullscreen) 28.dp else 18.dp
    val topSpacerPx = remember(isFocusModeActive, viewportHeightPx, normalVerticalPaddingDp, density) {
        if (isFocusModeActive && viewportHeightPx > 0) {
            viewportHeightPx / 2f
        } else {
            with(density) { normalVerticalPaddingDp.toPx() }
        }
    }
    val topSpacerDp = with(density) { topSpacerPx.toDp() }
    val bottomSpacerDp = when {
        isFocusModeActive && viewportHeightPx > 0 -> with(density) { (viewportHeightPx / 2f).toDp() }
        editorSettings.typewriterMode -> 360.dp
        else -> 120.dp
    }

    val focusBandMetrics = remember(
        isFocusModeActive,
        editorLineMetrics,
        topSpacerPx,
        viewportHeightPx,
        scrollState.maxValue
    ) {
        val metrics = editorLineMetrics
        if (!isFocusModeActive || metrics == null || metrics.lineTops.isEmpty() || viewportHeightPx <= 0) {
            null
        } else {
            FocusModeCalculator.computeFocusBand(
                lineTops = metrics.lineTops,
                lineBottoms = metrics.lineBottoms,
                activeLine = metrics.activeLine,
                topSpacerPx = topSpacerPx,
                viewportHeightPx = viewportHeightPx.toFloat(),
                maxScrollPx = scrollState.maxValue,
                surroundingClearLines = FocusModeCalculator.DEFAULT_SURROUNDING_CLEAR_LINES
            )
        }
    }

    // Force the active typing line to stay vertically centered in Focus Mode
    LaunchedEffect(isFocusModeActive, focusBandMetrics?.targetScrollYPx, viewportHeightPx) {
        if (isFocusModeActive && focusBandMetrics != null) {
            scrollState.animateScrollTo(focusBandMetrics.targetScrollYPx)
        }
    }

    fun scrollToDocumentOffset(offset: Int) {
        val lineTop = editTextRef?.getLineTopForOffset(offset) ?: return
        val viewport = viewportHeightPx.toFloat()
        val anchorRatio = if (isFocusModeActive) 0.5f else 0.33f
        val targetY = (topSpacerPx + lineTop - viewport * anchorRatio)
            .toInt()
            .coerceIn(0, scrollState.maxValue)
        coroutineScope.launch {
            scrollState.animateScrollTo(targetY)
        }
    }

    // Scroll smoothly to the restored cursor position whenever a document is opened
    LaunchedEffect(cursorRestoreToken, editTextRef, viewportHeightPx) {
        if (cursorRestoreToken > 0 && hasActiveFile && !isPreviewMode && viewportHeightPx > 0) {
            delay(80)
            scrollToDocumentOffset(textFieldValue.selection.end)
        }
    }

    fun jumpToSearchMatch(index: Int) {
        val match = documentSearchMatches.getOrNull(index) ?: return
        activeSearchMatchIndex = index
        onValueChange(
            textFieldValue.copy(
                selection = TextRange(match.start, match.end)
            )
        )
        scrollToDocumentOffset(match.start)
    }

    fun openDocumentSearch() {
        if (!hasActiveFile) return
        if (isPreviewMode) {
            onTogglePreview()
        }
        isDocumentSearchOpen = true
    }

    fun closeDocumentSearch() {
        isDocumentSearchOpen = false
        activeSearchMatchIndex = -1
        editorFocusRequestToken += 1
    }

    LaunchedEffect(isDocumentSearchOpen, documentSearchQuery, documentSearchMatches) {
        if (!isDocumentSearchOpen || documentSearchMatches.isEmpty()) {
            activeSearchMatchIndex = -1
        } else if (activeSearchMatchIndex !in documentSearchMatches.indices) {
            activeSearchMatchIndex = 0
            scrollToDocumentOffset(documentSearchMatches[0].start)
        }
    }

    fun insertCandidateSymbol(symbol: String) {
        when (symbol) {
            "# H1" -> onToolbarAction(QuickToolbarAction.ToggleLinePrefix("# "))
            "## H2" -> onToolbarAction(QuickToolbarAction.ToggleLinePrefix("## "))
            "### H3" -> onToolbarAction(QuickToolbarAction.ToggleLinePrefix("### "))
            "**B**", "**粗體**" -> onToolbarAction(QuickToolbarAction.InsertPair("**", "**"))
            "*I*", "*斜體*" -> onToolbarAction(QuickToolbarAction.InsertPair("*", "*"))
            "~~S~~" -> onToolbarAction(QuickToolbarAction.InsertPair("~~", "~~"))
            "`Code`", "`程式`" -> onToolbarAction(QuickToolbarAction.InsertPair("`", "`"))
            "> Quote", "> 引用" -> onToolbarAction(QuickToolbarAction.ToggleLinePrefix("> "))
            "- List", "- 列表" -> onToolbarAction(QuickToolbarAction.ToggleLinePrefix("- "))
            "1. List", "1. 編號" -> onToolbarAction(QuickToolbarAction.ToggleLinePrefix("1. "))
            "- [ ]" -> onToolbarAction(QuickToolbarAction.ToggleLinePrefix("- [ ] "))
            "[Link]()", "[連結]()" -> onToolbarAction(QuickToolbarAction.InsertDenshoLink)
            "![Img]()", "![圖]()" -> onToolbarAction(QuickToolbarAction.InsertDenshoImage)
            "---" -> onToolbarAction(QuickToolbarAction.InsertText("\n\n---\n\n"))
            "Table", "表格" -> onToolbarAction(QuickToolbarAction.InsertDenshoTable)
            "[^n]", "[^n]注釋" -> onToolbarAction(QuickToolbarAction.InsertDenshoFootnote)
            "{Ruby|}" -> onToolbarAction(QuickToolbarAction.InsertDenshoRuby)
            "===", "===換頁" -> onToolbarAction(QuickToolbarAction.InsertDenshoPageBreak)
            else -> onToolbarAction(QuickToolbarAction.InsertText(symbol))
        }
    }

    val keyboardCommands = remember(
        strings,
        editorSettings.focusModeEnabled,
        isSplitScreenOpen,
        isPreviewMode,
        isFullscreen,
        hasActiveFile
    ) {
        listOf(
            PomeraCommandItem(
                id = "focus",
                title = if (editorSettings.focusModeEnabled) strings.cmdFocusOff else strings.cmdFocusOn,
                shortcutHint = "Alt+F / Ctrl+Shift+F",
                keywords = "focus 專注 集中 집중",
                onExecute = onToggleFocusMode
            ),
            PomeraCommandItem(
                id = "split",
                title = if (isSplitScreenOpen) strings.cmdSplitOff else strings.cmdSplitOn,
                shortcutHint = "Ctrl+\\ / Alt+V",
                keywords = "split dual character lore 分割 人物 大綱 設定",
                onExecute = onToggleSplitScreen
            ),
            PomeraCommandItem(
                id = "switch_split_focus",
                title = strings.cmdSwitchPaneFocus,
                shortcutHint = "Alt+W / Ctrl+Shift+\\",
                keywords = "focus pane switch 焦點 切換",
                onExecute = {
                    if (!isSplitScreenOpen) {
                        onToggleSplitScreen()
                    }
                    splitFocusRequestToken += 1
                }
            ),
            PomeraCommandItem(
                id = "quick_file",
                title = strings.cmdQuickFile,
                shortcutHint = "Ctrl+P / Alt+O",
                keywords = "open file chapter switch 章節 檔案",
                onExecute = { showQuickFileSwitcher = true }
            ),
            PomeraCommandItem(
                id = "lore_transfer",
                title = strings.cmdLoreTransfer,
                shortcutHint = "Ctrl+Shift+E",
                keywords = "export import json md ai 匯入 匯出 整理",
                onExecute = { showLoreTransferDialog = true }
            ),
            PomeraCommandItem(
                id = "daily_stats",
                title = strings.cmdDailyStats,
                shortcutHint = "Ctrl+Shift+W",
                keywords = "stats word count goal today 字數 今日 目標",
                onExecute = { showDailyStatsDialog = true }
            ),
            PomeraCommandItem(
                id = "search",
                title = strings.cmdSearchDoc,
                shortcutHint = "Ctrl+F",
                keywords = "find search 搜尋 尋找",
                onExecute = { if (hasActiveFile) openDocumentSearch() }
            ),
            PomeraCommandItem(
                id = "markdown_picker",
                title = strings.cmdMarkdownPicker,
                shortcutHint = "Ctrl+/",
                keywords = "markdown format heading bold italic",
                onExecute = {
                    candidateState = CandidatePaginationState(CandidatePaginationState.MARKDOWN_FORMAT_ITEMS)
                }
            ),
            PomeraCommandItem(
                id = "new_chapter",
                title = strings.cmdNewChapter,
                shortcutHint = "Ctrl+N",
                keywords = "new create chapter 新增 章節",
                onExecute = { showCreateChapterDialog = true }
            ),
            PomeraCommandItem(
                id = "drawer",
                title = strings.cmdOpenDrawer,
                shortcutHint = "Ctrl+B",
                keywords = "drawer tree library 書庫 目錄",
                onExecute = onOpenDrawer
            ),
            PomeraCommandItem(
                id = "sync",
                title = strings.cmdSyncNow,
                shortcutHint = "Ctrl+S",
                keywords = "sync cloud webdav drive github dropbox onedrive 同步 雲端",
                onExecute = onTriggerSync
            ),
            PomeraCommandItem(
                id = "preview",
                title = if (isPreviewMode) strings.cmdPreviewOff else strings.cmdPreviewOn,
                shortcutHint = "Ctrl+Shift+P",
                keywords = "preview markdown 預覽",
                onExecute = onTogglePreview
            ),
            PomeraCommandItem(
                id = "ai",
                title = strings.cmdAiAssistant,
                shortcutHint = "Ctrl+J",
                keywords = "ai assistant gemini 助手",
                onExecute = onOpenAiAssistant
            ),
            PomeraCommandItem(
                id = "fullscreen",
                title = if (isFullscreen) strings.cmdFullscreenOff else strings.cmdFullscreenOn,
                shortcutHint = "F11",
                keywords = "fullscreen 全屏",
                onExecute = onToggleFullscreen
            ),
            PomeraCommandItem(
                id = "settings",
                title = strings.cmdSettings,
                shortcutHint = "Ctrl+,",
                keywords = "settings preferences 設定",
                onExecute = onOpenSettings
            )
        )
    }

    // Belt-and-suspenders onKeyEvent { false } guarantees Compose 1.7 FocusOwnerImpl always
    // dispatches hardware keyboard KeyEvents to the focused AndroidView (NovelEditText).
    Column(
        modifier = modifier
            .fillMaxSize()
            .onKeyEvent { false }
            .background(palette.canvasBackground)
            .then(if (isImmersiveChromeHidden) Modifier else Modifier.statusBarsPadding())
            .imePadding()
    ) {
        // Ultra-minimal Top Bar integrated into normal mode (collapses only in manual Fullscreen)
        AnimatedVisibility(
            visible = !isImmersiveChromeHidden,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = strings.chapterTreeTooltip,
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = { showDailyStatsDialog = true })
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = if (hasActiveFile) chapterTitle.removeSuffix(".md") else "TypeHush",
                            color = palette.inkPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (statusMessage != null) {
                            Text(
                                text = statusMessage,
                                color = palette.accent,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Cloud sync status trigger
                    IconButton(
                        onClick = onTriggerSync,
                        modifier = Modifier.size(34.dp)
                    ) {
                        when (syncIndicator) {
                            TopSyncIndicator.SYNCING -> CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = palette.accent
                            )
                            TopSyncIndicator.CONFLICT -> Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = strings.syncNowTooltip,
                                tint = palette.accent,
                                modifier = Modifier.size(19.dp)
                            )
                            TopSyncIndicator.SYNCED -> Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = strings.syncNowTooltip,
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                            TopSyncIndicator.UNSAVED -> Icon(
                                imageVector = Icons.Rounded.CloudSync,
                                contentDescription = strings.syncNowTooltip,
                                tint = palette.accent,
                                modifier = Modifier.size(19.dp)
                            )
                            TopSyncIndicator.DISABLED -> Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = strings.syncNowTooltip,
                                tint = palette.inkSecondary.copy(alpha = 0.45f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    // Split-Screen toggle
                    IconButton(
                        onClick = onToggleSplitScreen,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ViewSidebar,
                            contentDescription = strings.toggleSplitTooltip,
                            tint = if (isSplitScreenOpen) palette.accent else palette.inkPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // In-document search toggle
                    if (hasActiveFile) {
                        IconButton(
                            onClick = {
                                if (isDocumentSearchOpen) closeDocumentSearch() else openDocumentSearch()
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = strings.searchDocTooltip,
                                tint = if (isDocumentSearchOpen) palette.accent else palette.inkPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    // Focus Mode toggle (locks active line to center + blurs outer text)
                    if (hasActiveFile && !isPreviewMode) {
                        IconButton(
                            onClick = onToggleFocusMode,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CenterFocusStrong,
                                contentDescription = strings.toggleFocusTooltip,
                                tint = if (editorSettings.focusModeEnabled) palette.accent else palette.inkPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onTogglePreview,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = if (isPreviewMode) Icons.Rounded.Edit else Icons.Rounded.Visibility,
                            contentDescription = strings.togglePreviewTooltip,
                            tint = if (isPreviewMode) palette.accent else palette.inkPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    IconButton(
                        onClick = onOpenAiAssistant,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = strings.aiAssistantTooltip,
                            tint = palette.accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    IconButton(
                        onClick = onToggleFullscreen,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = strings.fullscreenTooltip,
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = strings.settings,
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
            }
        }

        // In-Document Search Bar (scoped strictly to the currently open document)
        AnimatedVisibility(
            visible = hasActiveFile && isDocumentSearchOpen,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut()
        ) {
            DocumentSearchBar(
                query = documentSearchQuery,
                matchCount = documentSearchMatches.size,
                activeMatchIndex = activeSearchMatchIndex,
                focusRequester = searchFocusRequester,
                onQueryChange = { newQuery ->
                    documentSearchQuery = newQuery
                    activeSearchMatchIndex = -1
                },
                onPreviousMatch = {
                    val prev = InDocumentSearchHelper.previousMatchIndex(
                        activeSearchMatchIndex,
                        documentSearchMatches.size
                    )
                    if (prev >= 0) jumpToSearchMatch(prev)
                },
                onNextMatch = {
                    val next = InDocumentSearchHelper.nextMatchIndex(
                        activeSearchMatchIndex,
                        documentSearchMatches.size
                    )
                    if (next >= 0) jumpToSearchMatch(next)
                },
                onClose = { closeDocumentSearch() },
                modifier = if (isImmersiveChromeHidden) Modifier.statusBarsPadding() else Modifier
            )
        }

        // Adaptive Main Writing Canvas + Optional Pomera Split-Screen Reference / Lore Pane
        val mainWritingPane: @Composable (Modifier) -> Unit = { paneModifier ->
            Box(
                modifier = paneModifier
                    .clipToBounds()
                    .onSizeChanged { viewportHeightPx = it.height }
            ) {
                if (!hasActiveFile) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp)
                            .navigationBarsPadding(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = strings.emptyWorkspaceTitle,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = strings.emptyWorkspaceBody,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = palette.inkSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(22.dp))
                        Button(
                            onClick = { showCreateChapterDialog = true },
                            modifier = Modifier.fillMaxWidth(0.76f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.createFirstChapter)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onOpenWebDavSettings,
                            modifier = Modifier.fillMaxWidth(0.76f)
                        ) {
                            Text(strings.configureCloudSync)
                        }
                    }
                } else if (isPreviewMode) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(
                                horizontal = editorSettings.horizontalPaddingDp.dp,
                                vertical = normalVerticalPaddingDp
                            )
                    ) {
                        MarkdownNovelPreview(
                            markdown = textFieldValue.text,
                            editorSettings = editorSettings
                        )
                    }
                } else {
                    // Single-view native EditText: handles both normal writing and Focus Mode's
                    // GPU RenderEffect tilt-shift blur from ONE Layout (zero line-wrap drift).
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(horizontal = editorSettings.horizontalPaddingDp.dp)
                    ) {
                        Spacer(modifier = Modifier.height(topSpacerDp))

                        NativeNovelEditor(
                            textFieldValue = textFieldValue,
                            editorSettings = editorSettings,
                            palette = palette,
                            suppressVirtualKeyboard = shouldSuppressVirtualKeyboard,
                            autoFocusForHardwareKeyboard = isHardwareKeyboardConnected,
                            isFocusModeActive = isFocusModeActive,
                            isSymbolCandidateBarActive = candidateState.isActive,
                            searchMatches = documentSearchMatches,
                            activeSearchMatchIndex = activeSearchMatchIndex,
                            focusRequestToken = editorFocusRequestToken,
                            onValueChange = onValueChange,
                            onLineMetricsChanged = { editorLineMetrics = it },
                            onSymbolCandidateKeyAction = { action ->
                                when (action) {
                                    is CjkCandidateKeyAction.SelectIndex -> {
                                        candidateState.selectZeroBased(action.zeroBasedIndex)?.let { chosen ->
                                            insertCandidateSymbol(chosen)
                                            candidateState = CandidatePaginationState()
                                        }
                                        true
                                    }
                                    CjkCandidateKeyAction.NextPage -> {
                                        candidateState = candidateState.nextPage()
                                        true
                                    }
                                    CjkCandidateKeyAction.PreviousPage -> {
                                        candidateState = candidateState.previousPage()
                                        true
                                    }
                                    CjkCandidateKeyAction.CommitDefault -> {
                                        candidateState.selectZeroBased(0)?.let { chosen ->
                                            insertCandidateSymbol(chosen)
                                        }
                                        candidateState = CandidatePaginationState()
                                        true
                                    }
                                    CjkCandidateKeyAction.Cancel -> {
                                        candidateState = CandidatePaginationState()
                                        true
                                    }
                                }
                            },
                            onHardwareShortcut = { shortcut ->
                                when (shortcut) {
                                    EditorHardwareShortcut.ToggleDocumentSearch -> {
                                        if (isDocumentSearchOpen) closeDocumentSearch() else openDocumentSearch()
                                        true
                                    }
                                    EditorHardwareShortcut.OpenSystemImePicker -> {
                                        onOpenSystemImePicker()
                                        true
                                    }
                                    EditorHardwareShortcut.Undo -> {
                                        onToolbarAction(QuickToolbarAction.Undo)
                                        true
                                    }
                                    EditorHardwareShortcut.Redo -> {
                                        onToolbarAction(QuickToolbarAction.Redo)
                                        true
                                    }
                                    EditorHardwareShortcut.ToggleFocusMode -> {
                                        onToggleFocusMode()
                                        true
                                    }
                                    EditorHardwareShortcut.ToggleFullscreen -> {
                                        onToggleFullscreen()
                                        true
                                    }
                                    EditorHardwareShortcut.TriggerSync -> {
                                        onTriggerSync()
                                        true
                                    }
                                    EditorHardwareShortcut.ToggleCandidatePicker -> {
                                        candidateState = if (candidateState.isActive) {
                                            CandidatePaginationState()
                                        } else {
                                            CandidatePaginationState(CandidatePaginationState.MARKDOWN_FORMAT_ITEMS)
                                        }
                                        true
                                    }
                                    EditorHardwareShortcut.OpenCommandPalette -> {
                                        showCommandPalette = true
                                        true
                                    }
                                    EditorHardwareShortcut.OpenQuickFileSwitcher -> {
                                        showQuickFileSwitcher = true
                                        true
                                    }
                                    EditorHardwareShortcut.ToggleDrawer -> {
                                        onOpenDrawer()
                                        true
                                    }
                                    EditorHardwareShortcut.CreateNewChapter -> {
                                        showCreateChapterDialog = true
                                        true
                                    }
                                    EditorHardwareShortcut.ToggleSplitScreen -> {
                                        onToggleSplitScreen()
                                        true
                                    }
                                    EditorHardwareShortcut.SwitchSplitPaneFocus -> {
                                        if (!isSplitScreenOpen) {
                                            onToggleSplitScreen()
                                        }
                                        splitFocusRequestToken += 1
                                        true
                                    }
                                    EditorHardwareShortcut.OpenLoreTransfer -> {
                                        showLoreTransferDialog = true
                                        true
                                    }
                                    EditorHardwareShortcut.OpenDailyWordStats -> {
                                        showDailyStatsDialog = true
                                        true
                                    }
                                    EditorHardwareShortcut.TogglePreviewMode -> {
                                        onTogglePreview()
                                        true
                                    }
                                    EditorHardwareShortcut.OpenAiAssistant -> {
                                        onOpenAiAssistant()
                                        true
                                    }
                                    EditorHardwareShortcut.OpenSettings -> {
                                        onOpenSettings()
                                        true
                                    }
                                    EditorHardwareShortcut.ExitImmersiveOrOverlay -> {
                                        when {
                                            isDocumentSearchOpen -> {
                                                closeDocumentSearch()
                                                true
                                            }
                                            candidateState.isActive -> {
                                                candidateState = CandidatePaginationState()
                                                true
                                            }
                                            isFocusModeActive -> {
                                                onToggleFocusMode()
                                                true
                                            }
                                            isFullscreen -> {
                                                onToggleFullscreen()
                                                true
                                            }
                                            else -> false
                                        }
                                    }
                                    EditorHardwareShortcut.CycleInputLanguage,
                                    is EditorHardwareShortcut.SelectInputLanguage -> false
                                }
                            },
                            placeholderText = strings.editorPlaceholder,
                            onEditTextReady = { editTextRef = it },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(bottomSpacerDp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    editTextRef?.requestFocus()
                                }
                        )
                    }
                }

                // Ultra-minimal floating control pill shown ONLY in Fullscreen Mode
                androidx.compose.animation.AnimatedVisibility(
                    visible = isFullscreen,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 12.dp, end = 12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.surfaceElevated.copy(alpha = 0.78f),
                        tonalElevation = 1.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (editorSettings.showWordCountInFullscreen) {
                                Text(
                                    text = "${stats.novelWordCount} · ${strings.todayLabel}+$todayWordDisplay",
                                    color = palette.inkSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showDailyStatsDialog = true }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onToggleSplitScreen)
                                    .padding(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ViewSidebar,
                                    contentDescription = strings.toggleSplitTooltip,
                                    tint = if (isSplitScreenOpen) palette.accent else palette.inkPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (hasActiveFile) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            if (isDocumentSearchOpen) closeDocumentSearch() else openDocumentSearch()
                                        }
                                        .padding(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = strings.searchDocTooltip,
                                        tint = if (isDocumentSearchOpen) palette.accent else palette.inkPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (hasActiveFile && !isPreviewMode) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(onClick = onToggleFocusMode)
                                        .padding(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CenterFocusStrong,
                                        contentDescription = strings.toggleFocusTooltip,
                                        tint = if (editorSettings.focusModeEnabled) palette.accent else palette.inkPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onOpenAiAssistant)
                                    .padding(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = strings.aiAssistantTooltip,
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onToggleFullscreen)
                                    .padding(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FullscreenExit,
                                    contentDescription = strings.exitFullscreenTooltip,
                                    tint = palette.inkPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val useHorizontalSplit = maxWidth >= 600.dp
            if (!isSplitScreenOpen) {
                mainWritingPane(Modifier.fillMaxSize())
            } else if (useHorizontalSplit) {
                Row(modifier = Modifier.fillMaxSize()) {
                    mainWritingPane(
                        Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                    )
                    VerticalDivider(color = palette.divider, thickness = 1.dp)
                    SplitReferencePane(
                        filePath = splitPaneFilePath,
                        textFieldValue = splitPaneTextFieldValue,
                        stats = splitPaneStats,
                        hasUnsavedChanges = splitPaneHasUnsavedChanges,
                        allFiles = allWorkspaceFiles,
                        editorSettings = editorSettings,
                        focusRequestToken = splitFocusRequestToken,
                        onValueChange = onSplitPaneValueChange,
                        onSelectLoreCategory = onSelectSplitLoreCategory,
                        onSelectAnyFile = onSelectSplitFile,
                        onOpenExportImport = { showLoreTransferDialog = true },
                        onSwitchFocusToMain = { editorFocusRequestToken += 1 },
                        onOpenCommandPalette = { showCommandPalette = true },
                        onCloseSplitScreen = {
                            onCloseSplitScreen()
                            editorFocusRequestToken += 1
                        },
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    SplitReferencePane(
                        filePath = splitPaneFilePath,
                        textFieldValue = splitPaneTextFieldValue,
                        stats = splitPaneStats,
                        hasUnsavedChanges = splitPaneHasUnsavedChanges,
                        allFiles = allWorkspaceFiles,
                        editorSettings = editorSettings,
                        focusRequestToken = splitFocusRequestToken,
                        onValueChange = onSplitPaneValueChange,
                        onSelectLoreCategory = onSelectSplitLoreCategory,
                        onSelectAnyFile = onSelectSplitFile,
                        onOpenExportImport = { showLoreTransferDialog = true },
                        onSwitchFocusToMain = { editorFocusRequestToken += 1 },
                        onOpenCommandPalette = { showCommandPalette = true },
                        onCloseSplitScreen = {
                            onCloseSplitScreen()
                            editorFocusRequestToken += 1
                        },
                        modifier = Modifier
                            .weight(0.38f)
                            .fillMaxWidth()
                    )
                    HorizontalDivider(color = palette.divider, thickness = 1.dp)
                    mainWritingPane(
                        Modifier
                            .weight(0.62f)
                            .fillMaxWidth()
                    )
                }
            }
        }

        // Unified minimal bottom bar integrated into normal mode & Focus Mode alike
        if (hasActiveFile && !isPreviewMode && candidateState.isActive) {
            HardwareCandidateBar(
                state = candidateState,
                onSelect = { chosen ->
                    insertCandidateSymbol(chosen)
                    candidateState = CandidatePaginationState()
                },
                onPrevPage = { candidateState = candidateState.previousPage() },
                onNextPage = { candidateState = candidateState.nextPage() },
                onClose = { candidateState = CandidatePaginationState() },
                modifier = Modifier.then(if (isImmersiveChromeHidden) Modifier else Modifier.navigationBarsPadding())
            )
        } else if (hasActiveFile && !isPreviewMode) {
            val showSystemImeWarning = shouldSuppressVirtualKeyboard &&
                (systemImeStatus.showVirtualKeyboardWithHardKeyboard || sawFullVirtualKeyboardWithHardware)
            val showQuickMarkdownBar = !shouldSuppressVirtualKeyboard || forceShowToolbarWithHwKeyboard

            if (showQuickMarkdownBar) {
                QuickWritingToolbar(
                    canUndo = canUndo,
                    canRedo = canRedo,
                    onAction = { action ->
                        if (action is QuickToolbarAction.HideKeyboard) {
                            realKeyboardController?.hide()
                            onRequestHideSoftKeyboard()
                            if (shouldSuppressVirtualKeyboard) {
                                forceShowToolbarWithHwKeyboard = false
                            }
                        } else {
                            onToolbarAction(action)
                        }
                    }
                )
            }

            PomeraDedicatedStatusBar(
                chapterTitle = chapterTitle,
                chapterWordCount = stats.novelWordCount,
                dailySummary = dailyWritingSummary,
                cursorLine = cursorLine,
                cursorCol = cursorCol,
                isFocusModeActive = isFocusModeActive,
                isSplitScreenOpen = isSplitScreenOpen,
                isDoNotDisturbActive = isDoNotDisturbActive,
                isHardwareKeyboardConnected = isHardwareKeyboardConnected,
                showSoftKeyboardWarning = showSystemImeWarning,
                onOpenDailyStats = { showDailyStatsDialog = true },
                onToggleSplitScreen = onToggleSplitScreen,
                onToggleFocusMode = onToggleFocusMode,
                onOpenCommandPalette = { showCommandPalette = true },
                onOpenMarkdownPicker = {
                    candidateState = CandidatePaginationState(CandidatePaginationState.MARKDOWN_FORMAT_ITEMS)
                },
                onToggleQuickToolbar = if (shouldSuppressVirtualKeyboard) {
                    { forceShowToolbarWithHwKeyboard = !forceShowToolbarWithHwKeyboard }
                } else {
                    null
                },
                onOpenPhysicalKeyboardSettings = onOpenPhysicalKeyboardSettings,
                modifier = Modifier.then(if (isImmersiveChromeHidden) Modifier else Modifier.navigationBarsPadding())
            )
        }
    }

    if (showCommandPalette) {
        KeyboardCommandPaletteDialog(
            commands = keyboardCommands,
            onDismiss = {
                showCommandPalette = false
                editorFocusRequestToken += 1
            }
        )
    }

    if (showQuickFileSwitcher) {
        QuickFileSwitcherDialog(
            files = allWorkspaceFiles,
            activeFilePath = activeFilePath,
            splitPaneFilePath = splitPaneFilePath,
            onOpenInMain = { path ->
                onOpenFile(path)
                editorFocusRequestToken += 1
            },
            onOpenInSplit = { path ->
                onSelectSplitFile(path)
                splitFocusRequestToken += 1
            },
            onDismiss = {
                showQuickFileSwitcher = false
                editorFocusRequestToken += 1
            }
        )
    }

    if (showDailyStatsDialog) {
        DailyWordStatsDialog(
            summary = dailyWritingSummary,
            currentChapterWords = stats.novelWordCount,
            onUpdateDailyGoal = onUpdateDailyWordGoal,
            onDismiss = {
                showDailyStatsDialog = false
                editorFocusRequestToken += 1
            }
        )
    }

    if (showLoreTransferDialog) {
        NovelLoreTransferDialog(
            onExportToFile = { format ->
                showLoreTransferDialog = false
                onExportLoreToFile(format)
            },
            onCopyExportToClipboard = { format ->
                showLoreTransferDialog = false
                onCopyLoreExportToClipboard(format)
            },
            onImportFromFile = { mode ->
                showLoreTransferDialog = false
                onImportLoreFromFile(mode)
            },
            onImportFromClipboard = { mode ->
                showLoreTransferDialog = false
                onImportLoreFromClipboard(mode)
            },
            onDismiss = {
                showLoreTransferDialog = false
                editorFocusRequestToken += 1
            }
        )
    }

    if (showCreateChapterDialog) {
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = {
                showCreateChapterDialog = false
                editorFocusRequestToken += 1
            },
            title = { Text(strings.createChapterTitle) },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.chapterNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = title.isNotBlank(),
                    onClick = {
                        val trimmed = title.trim()
                        showCreateChapterDialog = false
                        onCreateFirstChapter(trimmed)
                    }
                ) {
                    Text(strings.create, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showCreateChapterDialog = false
                        editorFocusRequestToken += 1
                    }
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun HardwareCandidateBar(
    state: CandidatePaginationState,
    onSelect: (String) -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTypeHushPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.toolbarBackground)
    ) {
        HorizontalDivider(color = palette.divider, thickness = 0.8.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                state.visibleCandidates.forEachIndexed { idx, candidate ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surfaceElevated)
                            .border(0.6.dp, palette.divider, RoundedCornerShape(8.dp))
                            .clickable { onSelect(candidate) }
                            .padding(horizontal = 7.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "${idx + 1}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.accent
                        )
                        Text(
                            text = if (candidate == "　　") "縮排" else candidate,
                            fontSize = 13.sp,
                            color = palette.inkPrimary
                        )
                    }
                }
            }
            Text(
                text = "←",
                fontSize = 13.sp,
                color = palette.inkPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onPrevPage)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
            Text(
                text = "${state.clampedPage + 1}/${state.totalPages}",
                fontSize = 11.sp,
                color = palette.inkSecondary
            )
            Text(
                text = "→",
                fontSize = 13.sp,
                color = palette.inkPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onNextPage)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
            Text(
                text = "Esc",
                fontSize = 11.sp,
                color = palette.inkSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onClose)
                    .padding(horizontal = 5.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun DocumentSearchBar(
    query: String,
    matchCount: Int,
    activeMatchIndex: Int,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
    onPreviousMatch: () -> Unit,
    onNextMatch: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTypeHushPalette.current
    val hasMatches = matchCount > 0

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.surfaceElevated)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.canvasBackground)
                    .border(0.8.dp, palette.divider, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = LocalAppStrings.current.searchDocPlaceholder,
                            color = palette.inkSecondary.copy(alpha = 0.65f),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = palette.inkPrimary,
                            fontSize = 13.sp
                        ),
                        cursorBrush = SolidColor(palette.cursorColor),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onNextMatch() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown) {
                                    when (event.key) {
                                        Key.Escape -> {
                                            onClose()
                                            true
                                        }
                                        Key.Enter -> {
                                            if (event.isShiftPressed) onPreviousMatch() else onNextMatch()
                                            true
                                        }
                                        else -> false
                                    }
                                } else {
                                    false
                                }
                            }
                    )
                }
                if (query.isNotEmpty()) {
                    Text(
                        text = if (hasMatches) {
                            "${(activeMatchIndex + 1).coerceIn(1, matchCount)}/$matchCount"
                        } else {
                            "0/0"
                        },
                        color = if (hasMatches) palette.accent else palette.inkSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }

            IconButton(
                onClick = onPreviousMatch,
                enabled = hasMatches,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "上一個相符處",
                    tint = if (hasMatches) palette.inkPrimary else palette.inkSecondary.copy(alpha = 0.35f),
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onNextMatch,
                enabled = hasMatches,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "下一個相符處",
                    tint = if (hasMatches) palette.inkPrimary else palette.inkSecondary.copy(alpha = 0.35f),
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "關閉文件搜尋",
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
    }
}

