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
import com.typehush.writer.ui.theme.LocalTypeHushPalette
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
    val isPomeraDedicatedFocus = isFocusModeActive && editorSettings.pomeraFocusMachineMode
    val isImmersiveChromeHidden = isFullscreen || isPomeraDedicatedFocus
    val todayWordDisplay = if (dailyWritingSummary.todayNetWords > 0) {
        dailyWritingSummary.todayNetWords
    } else {
        dailyWritingSummary.todayGrossAdded
    }
    val (cursorLine, cursorCol) = remember(textFieldValue.text, textFieldValue.selection.end) {
        computeCursorLineAndColumn(textFieldValue.text, textFieldValue.selection.end)
    }
    val isComposingCjk = textFieldValue.composition != null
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

    // Passive diagnostic ONLY: never call hideSoftInputFromWindow() in a loop here, because
    // forcibly killing Gboard whenever its window exceeds 140dp interrupts CJK composing and
    // causes an endless flash-close loop on BLE keyboards that do not trigger Gboard's floating pill.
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

    // Keep activeSearchMatchIndex aligned when query or document content changes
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
            "{Ruby|}" -> onToolbarAction(QuickToolbarAction.InsertDenshoRuby)
            "^縱中橫^" -> onToolbarAction(QuickToolbarAction.InsertPair("^", "^"))
            "**粗體**" -> onToolbarAction(QuickToolbarAction.InsertPair("**", "**"))
            "*斜體*" -> onToolbarAction(QuickToolbarAction.InsertPair("*", "*"))
            "# H1" -> onToolbarAction(QuickToolbarAction.ToggleLinePrefix("# "))
            "## H2" -> onToolbarAction(QuickToolbarAction.ToggleLinePrefix("## "))
            "### H3" -> onToolbarAction(QuickToolbarAction.ToggleLinePrefix("### "))
            "===換頁" -> onToolbarAction(QuickToolbarAction.InsertDenshoPageBreak)
            "[^n]注釋" -> onToolbarAction(QuickToolbarAction.InsertDenshoFootnote)
            "> 引用" -> onToolbarAction(QuickToolbarAction.ToggleLinePrefix("> "))
            "- 列表" -> onToolbarAction(QuickToolbarAction.ToggleLinePrefix("- "))
            "1. 編號" -> onToolbarAction(QuickToolbarAction.ToggleLinePrefix("1. "))
            "![圖]()" -> onToolbarAction(QuickToolbarAction.InsertDenshoImage)
            "[連結]()" -> onToolbarAction(QuickToolbarAction.InsertDenshoLink)
            "[%頁碼]" -> onToolbarAction(QuickToolbarAction.InsertDenshoPageNumber(visible = false))
            "[%%顯頁]" -> onToolbarAction(QuickToolbarAction.InsertDenshoPageNumber(visible = true))
            "`程式`" -> onToolbarAction(QuickToolbarAction.InsertPair("`", "`"))
            "表格" -> onToolbarAction(QuickToolbarAction.InsertDenshoTable)
            "「」" -> onToolbarAction(QuickToolbarAction.InsertPair("「", "」"))
            "『』" -> onToolbarAction(QuickToolbarAction.InsertPair("『", "』"))
            "《》" -> onToolbarAction(QuickToolbarAction.InsertPair("《", "》"))
            "（）" -> onToolbarAction(QuickToolbarAction.InsertPair("（", "）"))
            "【】" -> onToolbarAction(QuickToolbarAction.InsertPair("【", "】"))
            else -> onToolbarAction(QuickToolbarAction.InsertText(symbol))
        }
    }

    val pomeraCommands = remember(
        editorSettings.focusModeEnabled,
        isSplitScreenOpen,
        isPreviewMode,
        isFullscreen,
        hasActiveFile
    ) {
        listOf(
            PomeraCommandItem(
                id = "focus",
                title = if (editorSettings.focusModeEnabled) "退出專注模式（Pomera 專用機）" else "開啟專注模式（Pomera 專用機）",
                shortcutHint = "Alt+F / Ctrl+Shift+F",
                keywords = "focus pomera 專注 專用機",
                onExecute = onToggleFocusMode
            ),
            PomeraCommandItem(
                id = "split",
                title = if (isSplitScreenOpen) "關閉雙畫面分割" else "開啟雙畫面分割（人物設定／大綱）",
                shortcutHint = "Ctrl+\\ / Alt+V",
                keywords = "split dual character lore 分割 人物 大綱 設定",
                onExecute = onToggleSplitScreen
            ),
            PomeraCommandItem(
                id = "switch_split_focus",
                title = "切換主稿與分割畫面游標焦點",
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
                title = "快速切換章節／設定檔",
                shortcutHint = "Ctrl+P / Alt+O",
                keywords = "open file chapter switch 章節 檔案",
                onExecute = { showQuickFileSwitcher = true }
            ),
            PomeraCommandItem(
                id = "lore_transfer",
                title = "匯入／匯出設定集與全書 AI 整理包",
                shortcutHint = "Ctrl+Shift+E",
                keywords = "export import json md ai 匯入 匯出 整理",
                onExecute = { showLoreTransferDialog = true }
            ),
            PomeraCommandItem(
                id = "daily_stats",
                title = "今日字數統計與目標設定",
                shortcutHint = "Ctrl+Shift+W",
                keywords = "stats word count goal today 字數 今日 目標",
                onExecute = { showDailyStatsDialog = true }
            ),
            PomeraCommandItem(
                id = "search",
                title = "搜尋目前文件內容",
                shortcutHint = "Ctrl+F",
                keywords = "find search 搜尋 尋找",
                onExecute = { if (hasActiveFile) openDocumentSearch() }
            ),
            PomeraCommandItem(
                id = "densho_md",
                title = "開啟電電轉換器 Markdown 選字面板",
                shortcutHint = "Ctrl+/",
                keywords = "markdown ruby densho 電電 注音 符號",
                onExecute = {
                    candidateState = CandidatePaginationState(CandidatePaginationState.DENSHO_MARKDOWN_AND_SYMBOLS)
                }
            ),
            PomeraCommandItem(
                id = "new_chapter",
                title = "建立新章節 (.md)",
                shortcutHint = "Ctrl+N",
                keywords = "new create chapter 新增 章節",
                onExecute = { showCreateChapterDialog = true }
            ),
            PomeraCommandItem(
                id = "drawer",
                title = "開啟章節目錄側欄",
                shortcutHint = "Ctrl+B",
                keywords = "drawer tree library 書庫 目錄",
                onExecute = onOpenDrawer
            ),
            PomeraCommandItem(
                id = "sync",
                title = "立即 WebDAV 雲端同步",
                shortcutHint = "Ctrl+S",
                keywords = "sync webdav save 同步 雲端",
                onExecute = onTriggerSync
            ),
            PomeraCommandItem(
                id = "preview",
                title = if (isPreviewMode) "返回編輯模式" else "切換 Markdown 預覽",
                shortcutHint = "Ctrl+Shift+P",
                keywords = "preview markdown 預覽",
                onExecute = onTogglePreview
            ),
            PomeraCommandItem(
                id = "ai",
                title = "開啟內建 AI 寫作助手",
                shortcutHint = "Ctrl+J",
                keywords = "ai assistant gemini 助手",
                onExecute = onOpenAiAssistant
            ),
            PomeraCommandItem(
                id = "fullscreen",
                title = if (isFullscreen) "退出全屏模式" else "進入全屏模式",
                shortcutHint = "F11",
                keywords = "fullscreen 全屏",
                onExecute = onToggleFullscreen
            ),
            PomeraCommandItem(
                id = "settings",
                title = "開啟應用程式設定",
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
        // Normal Top Bar (collapses completely in Fullscreen OR Pomera Dedicated Focus Mode)
        AnimatedVisibility(
            visible = !isImmersiveChromeHidden,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = "章節目錄",
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(21.dp)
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
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = statusMessage ?: if (hasActiveFile) {
                                val hwPrefix = if (isHardwareKeyboardConnected) "⌨ " else ""
                                val focusTag = if (editorSettings.focusModeEnabled) " · 專注" else ""
                                val dndTag = if (isDoNotDisturbActive) " · 勿擾" else ""
                                "$hwPrefix${stats.novelWordCount} 字 · 今日 +$todayWordDisplay$focusTag$dndTag"
                            } else {
                                "空白工作區 · 今日 +$todayWordDisplay 字"
                            },
                            color = palette.inkSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // WebDAV sync status trigger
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
                                contentDescription = "同步衝突",
                                tint = palette.accent,
                                modifier = Modifier.size(19.dp)
                            )
                            TopSyncIndicator.SYNCED -> Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = "已同步",
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                            TopSyncIndicator.UNSAVED -> Icon(
                                imageVector = Icons.Rounded.CloudSync,
                                contentDescription = "待同步",
                                tint = palette.accent,
                                modifier = Modifier.size(19.dp)
                            )
                            TopSyncIndicator.DISABLED -> Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = "未啟用 WebDAV",
                                tint = palette.inkSecondary.copy(alpha = 0.5f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    // Pomera Split-Screen Reference / Lore Pane toggle
                    IconButton(
                        onClick = onToggleSplitScreen,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ViewSidebar,
                            contentDescription = if (isSplitScreenOpen) "關閉分割畫面" else "開啟雙畫面分割（設定集）",
                            tint = if (isSplitScreenOpen) palette.accent else palette.inkPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // In-document search toggle (searches ONLY the currently open editing document)
                    if (hasActiveFile) {
                        IconButton(
                            onClick = {
                                if (isDocumentSearchOpen) closeDocumentSearch() else openDocumentSearch()
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "搜尋目前文件",
                                tint = if (isDocumentSearchOpen) palette.accent else palette.inkPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    // Focus Mode toggle (Pomera Dedicated Machine Mode + 3-line tilt-shift Gaussian blur)
                    if (hasActiveFile && !isPreviewMode) {
                        IconButton(
                            onClick = onToggleFocusMode,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CenterFocusStrong,
                                contentDescription = if (editorSettings.focusModeEnabled) "關閉專注模式" else "開啟專注模式",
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
                            contentDescription = if (isPreviewMode) "返回編輯" else "Markdown 預覽",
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
                            contentDescription = "AI 寫作助手",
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
                            contentDescription = "進入全屏模式",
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
                            contentDescription = "設定",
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
                            text = "空白工作區",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "目前尚無任何章節或檔案。\n您可以立即建立第一篇小說，或連結 WebDAV 同步指定雲端資料夾。",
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
                            Text("建立第一章節")
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onOpenWebDavSettings,
                            modifier = Modifier.fillMaxWidth(0.76f)
                        ) {
                            Text("設定 WebDAV 指定資料夾同步")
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
                                            CandidatePaginationState(CandidatePaginationState.DENSHO_MARKDOWN_AND_SYMBOLS)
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
                                            isPomeraDedicatedFocus -> {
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

                // Ultra-minimal floating control pill shown ONLY in manual Fullscreen (not Pomera Dedicated Focus)
                androidx.compose.animation.AnimatedVisibility(
                    visible = isFullscreen && !isPomeraDedicatedFocus,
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
                                    text = "${stats.novelWordCount} 字 · 今日+$todayWordDisplay",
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
                                    contentDescription = "雙畫面分割",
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
                                        contentDescription = "搜尋目前文件",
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
                                        contentDescription = "專注模式",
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
                                    contentDescription = "AI 助手",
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
                                    contentDescription = "退出全屏",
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

        // Bottom Bars: Candidate Bar -> Pomera Dedicated Status Bar -> Bluetooth Status / Quick Toolbar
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
        } else if (isPomeraDedicatedFocus) {
            // In Pomera Dedicated Focus Mode, show QuickWritingToolbar above status strip only when
            // touchscreen typing (not suppressing virtual keyboard) or explicitly requested
            if (!shouldSuppressVirtualKeyboard || forceShowToolbarWithHwKeyboard) {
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
                isSplitScreenOpen = isSplitScreenOpen,
                isDoNotDisturbActive = isDoNotDisturbActive,
                isHardwareKeyboardConnected = isHardwareKeyboardConnected,
                onOpenDailyStats = { showDailyStatsDialog = true },
                onToggleSplitScreen = onToggleSplitScreen,
                onOpenCommandPalette = { showCommandPalette = true },
                onOpenSymbolPicker = {
                    candidateState = CandidatePaginationState(CandidatePaginationState.DENSHO_MARKDOWN_AND_SYMBOLS)
                },
                onExitFocusMode = onToggleFocusMode
            )
        } else if (hasActiveFile && !isPreviewMode && shouldSuppressVirtualKeyboard && !forceShowToolbarWithHwKeyboard) {
            // Compact Bluetooth keyboard status bar — delegates language switching & candidate selection natively to Gboard
            val showSystemImeWarning = systemImeStatus.showVirtualKeyboardWithHardKeyboard ||
                sawFullVirtualKeyboardWithHardware

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.toolbarBackground)
                    .then(if (isImmersiveChromeHidden) Modifier else Modifier.navigationBarsPadding())
            ) {
                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Keyboard,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isComposingCjk) {
                                "選字中 · ${systemImeStatus.activeImeLabel}"
                            } else {
                                "今日+$todayWordDisplay/${dailyWritingSummary.dailyGoal} · Ctrl+K指令"
                            },
                            color = palette.inkSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { showDailyStatsDialog = true }
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (showSystemImeWarning) {
                            Text(
                                text = "關螢幕鍵盤",
                                color = palette.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(palette.accentSoft)
                                    .clickable(onClick = onOpenPhysicalKeyboardSettings)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = "MENU",
                            color = palette.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { showCommandPalette = true }
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                        Text(
                            text = "輸入法",
                            color = palette.inkSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onOpenSystemImePicker)
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                        Text(
                            text = "電電MD",
                            color = palette.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    candidateState = CandidatePaginationState(CandidatePaginationState.DENSHO_MARKDOWN_AND_SYMBOLS)
                                }
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                        Text(
                            text = "快捷欄",
                            color = palette.inkSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { forceShowToolbarWithHwKeyboard = true }
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        } else if (hasActiveFile && !isPreviewMode) {
            // Quick Writing Toolbar pinned cleanly above keyboard (hidden in Preview mode or empty workspace)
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
                },
                modifier = Modifier.then(if (isImmersiveChromeHidden) Modifier else Modifier.navigationBarsPadding())
            )
        }
    }

    if (showCommandPalette) {
        KeyboardCommandPaletteDialog(
            commands = pomeraCommands,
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
            title = { Text("建立新章節 (.md)") },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("章節名稱（例：第一章）") },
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
                    Text("建立", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showCreateChapterDialog = false
                        editorFocusRequestToken += 1
                    }
                ) {
                    Text("取消")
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
                            text = "搜尋目前文件內容…",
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

