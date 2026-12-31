package com.typehush.writer.ui.editor

import android.os.Build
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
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
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.typehush.writer.data.input.SystemImeStatus
import com.typehush.writer.data.model.EditorSettings
import com.typehush.writer.domain.CandidatePaginationState
import com.typehush.writer.domain.CjkCandidateKeyAction
import com.typehush.writer.domain.EditorHardwareShortcut
import com.typehush.writer.domain.FocusModeCalculator
import com.typehush.writer.domain.InDocumentSearchHelper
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
    hasActiveFile: Boolean,
    textFieldValue: TextFieldValue,
    stats: NovelTextStats,
    editorSettings: EditorSettings,
    isFullscreen: Boolean,
    isPreviewMode: Boolean,
    isHardwareKeyboardConnected: Boolean,
    systemImeStatus: SystemImeStatus,
    canUndo: Boolean,
    canRedo: Boolean,
    syncIndicator: TopSyncIndicator,
    statusMessage: String?,
    onValueChange: (TextFieldValue) -> Unit,
    onToolbarAction: (QuickToolbarAction) -> Unit,
    onOpenDrawer: () -> Unit,
    onCreateFirstChapter: (title: String) -> Unit,
    onOpenWebDavSettings: () -> Unit,
    onToggleFocusMode: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onTogglePreview: () -> Unit,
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

    var showCreateFirstChapterDialog by remember { mutableStateOf(false) }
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

    val isFocusModeActive = hasActiveFile && !isPreviewMode && editorSettings.focusModeEnabled
    val isComposingCjk = textFieldValue.composition != null
    val shouldSuppressVirtualKeyboard = isHardwareKeyboardConnected &&
        editorSettings.hideVirtualKeyboardWithHardwareKeyboard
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

    // Safety net: if an OEM still forces a full-height virtual keyboard (> 140dp) while a
    // Bluetooth keyboard is active, hide it while keeping Gboard's compact candidate strip (<= 140dp).
    LaunchedEffect(shouldSuppressVirtualKeyboard, isFullVirtualKeyboardVisible) {
        if (shouldSuppressVirtualKeyboard && isFullVirtualKeyboardVisible) {
            sawFullVirtualKeyboardWithHardware = true
            realKeyboardController?.hide()
            onRequestHideSoftKeyboard()
        } else if (!systemImeStatus.showVirtualKeyboardWithHardKeyboard && !isFullVirtualKeyboardVisible) {
            sawFullVirtualKeyboardWithHardware = false
        }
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
            "「」" -> onToolbarAction(QuickToolbarAction.InsertPair("「", "」"))
            "『』" -> onToolbarAction(QuickToolbarAction.InsertPair("『", "』"))
            "《》" -> onToolbarAction(QuickToolbarAction.InsertPair("《", "》"))
            "（）" -> onToolbarAction(QuickToolbarAction.InsertPair("（", "）"))
            "【】" -> onToolbarAction(QuickToolbarAction.InsertPair("【", "】"))
            else -> onToolbarAction(QuickToolbarAction.InsertText(symbol))
        }
    }

    // Belt-and-suspenders onKeyEvent { false } guarantees Compose 1.7 FocusOwnerImpl always
    // dispatches hardware keyboard KeyEvents to the focused AndroidView (NovelEditText).
    Column(
        modifier = modifier
            .fillMaxSize()
            .onKeyEvent { false }
            .background(palette.canvasBackground)
            .then(if (isFullscreen) Modifier else Modifier.statusBarsPadding())
            .imePadding()
    ) {
        // Normal Top Bar (collapses completely in Fullscreen Focus Mode)
        AnimatedVisibility(
            visible = !isFullscreen,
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
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = "章節目錄",
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenDrawer)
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
                                "$hwPrefix${stats.novelWordCount} 字 · 約 ${stats.estimatedReadMinutes} 分鐘$focusTag"
                            } else {
                                "空白工作區"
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
                        modifier = Modifier.size(36.dp)
                    ) {
                        when (syncIndicator) {
                            TopSyncIndicator.SYNCING -> CircularProgressIndicator(
                                modifier = Modifier.size(17.dp),
                                strokeWidth = 2.dp,
                                color = palette.accent
                            )
                            TopSyncIndicator.CONFLICT -> Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "同步衝突",
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            TopSyncIndicator.SYNCED -> Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = "已同步",
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            TopSyncIndicator.UNSAVED -> Icon(
                                imageVector = Icons.Rounded.CloudSync,
                                contentDescription = "待同步",
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            TopSyncIndicator.DISABLED -> Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = "未啟用 WebDAV",
                                tint = palette.inkSecondary.copy(alpha = 0.5f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // In-document search toggle (searches ONLY the currently open editing document)
                    if (hasActiveFile) {
                        IconButton(
                            onClick = {
                                if (isDocumentSearchOpen) closeDocumentSearch() else openDocumentSearch()
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "搜尋目前文件",
                                tint = if (isDocumentSearchOpen) palette.accent else palette.inkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Focus Mode toggle (forced center line + 3-line sharp band + outer blur)
                    if (hasActiveFile && !isPreviewMode) {
                        IconButton(
                            onClick = onToggleFocusMode,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CenterFocusStrong,
                                contentDescription = if (editorSettings.focusModeEnabled) "關閉專注模式" else "開啟專注模式",
                                tint = if (editorSettings.focusModeEnabled) palette.accent else palette.inkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onTogglePreview,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (isPreviewMode) Icons.Rounded.Edit else Icons.Rounded.Visibility,
                            contentDescription = if (isPreviewMode) "返回編輯" else "Markdown 預覽",
                            tint = if (isPreviewMode) palette.accent else palette.inkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = onOpenAiAssistant,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "AI 寫作助手",
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = onToggleFullscreen,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = "進入全屏模式",
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "設定",
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(20.dp)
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
                modifier = if (isFullscreen) Modifier.statusBarsPadding() else Modifier
            )
        }

        // Main Distraction-Free Writing / Preview Canvas (or clean empty workspace state)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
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
                        onClick = { showCreateFirstChapterDialog = true },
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
                val featherPx = with(density) { 14.dp.toPx() }
                val supportsGpuBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

                // Layer 0 (Focus Mode): Subtle centered active-line spotlight highlight
                if (isFocusModeActive && focusBandMetrics != null && viewportHeightPx > 0) {
                    val activeTop = focusBandMetrics.viewportActiveTop(topSpacerPx, scrollState.value.toFloat())
                    val activeBottom = focusBandMetrics.viewportActiveBottom(topSpacerPx, scrollState.value.toFloat())
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithContent {
                                val top = activeTop.coerceIn(0f, size.height)
                                val bottom = activeBottom.coerceIn(top, size.height)
                                if (bottom > top) {
                                    drawRect(
                                        color = palette.accent.copy(alpha = 0.065f),
                                        topLeft = Offset(0f, top - 2f),
                                        size = Size(size.width, (bottom - top) + 4f)
                                    )
                                }
                            }
                    )
                }

                // Layer 1 (Focus Mode on Android 12+): True Gaussian-blurred outer text layer
                // strictly outside the 3-line clear focus band (active line +/- 1 line).
                if (isFocusModeActive && supportsGpuBlur && focusBandMetrics != null && viewportHeightPx > 0) {
                    val clearTop = focusBandMetrics.viewportClearTop(topSpacerPx, scrollState.value.toFloat())
                    val clearBottom = focusBandMetrics.viewportClearBottom(topSpacerPx, scrollState.value.toFloat())
                    val inverseStops = FocusModeCalculator.computeMaskStops(
                        viewportHeightPx = viewportHeightPx.toFloat(),
                        clearTopInViewport = clearTop,
                        clearBottomInViewport = clearBottom,
                        featherPx = featherPx,
                        outerAlpha = 0f
                    ).map { (pos, sharpAlpha) ->
                        pos to Color.Black.copy(alpha = (1f - sharpAlpha).coerceIn(0f, 1f))
                    }.toTypedArray()

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.verticalGradient(*inverseStops),
                                    blendMode = BlendMode.DstIn
                                )
                            }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .layout { measurable, constraints ->
                                    val placeable = measurable.measure(
                                        constraints.copy(maxHeight = Constraints.Infinity)
                                    )
                                    layout(constraints.maxWidth, constraints.maxHeight) {
                                        placeable.place(0, -scrollState.value)
                                    }
                                }
                                .padding(horizontal = editorSettings.horizontalPaddingDp.dp)
                                .blur(radius = 4.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                                .graphicsLayer { alpha = 0.48f }
                        ) {
                            Spacer(modifier = Modifier.height(topSpacerDp))
                            NativeBlurMirrorText(
                                text = textFieldValue.text,
                                editorSettings = editorSettings,
                                palette = palette,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(bottomSpacerDp))
                        }
                    }
                }

                // Layer 2: Real interactive Android native EditText (sharp inside active line +/- 1 line;
                // smoothly masked out into the blurred layer above/below in Focus Mode)
                val focusMaskModifier = if (isFocusModeActive && focusBandMetrics != null && viewportHeightPx > 0) {
                    val clearTop = focusBandMetrics.viewportClearTop(topSpacerPx, scrollState.value.toFloat())
                    val clearBottom = focusBandMetrics.viewportClearBottom(topSpacerPx, scrollState.value.toFloat())
                    val sharpStops = FocusModeCalculator.computeMaskStops(
                        viewportHeightPx = viewportHeightPx.toFloat(),
                        clearTopInViewport = clearTop,
                        clearBottomInViewport = clearBottom,
                        featherPx = featherPx,
                        outerAlpha = if (supportsGpuBlur) 0f else 0.20f
                    ).map { (pos, alpha) ->
                        pos to Color.Black.copy(alpha = alpha)
                    }.toTypedArray()

                    Modifier
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.verticalGradient(*sharpStops),
                                blendMode = BlendMode.DstIn
                            )
                        }
                } else {
                    Modifier
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(focusMaskModifier)
                ) {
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
                                            CandidatePaginationState(CandidatePaginationState.NOVEL_CJK_SYMBOLS)
                                        }
                                        true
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
                                text = "${stats.novelWordCount} 字",
                                color = palette.inkSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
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

        // Hardware Keyboard Candidate Pagination Bar (1-9 select, Space/Right next page, Left prev page)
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
                modifier = Modifier.then(if (isFullscreen) Modifier else Modifier.navigationBarsPadding())
            )
        } else if (hasActiveFile && !isPreviewMode && shouldSuppressVirtualKeyboard && !forceShowToolbarWithHwKeyboard) {
            // Compact Bluetooth keyboard status bar — delegates language switching & candidate selection natively to Gboard
            val showSystemImeWarning = systemImeStatus.showVirtualKeyboardWithHardKeyboard ||
                sawFullVirtualKeyboardWithHardware

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.toolbarBackground)
                    .then(if (isFullscreen) Modifier else Modifier.navigationBarsPadding())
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
                                "選字中 · 由 ${systemImeStatus.activeImeLabel} 原生選字"
                            } else {
                                "藍牙鍵盤模式 · 由 ${systemImeStatus.activeImeLabel} 切換語言"
                            },
                            color = palette.inkSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                            text = "輸入法",
                            color = palette.inkSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onOpenSystemImePicker)
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                        Text(
                            text = "符號",
                            color = palette.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    candidateState = CandidatePaginationState(CandidatePaginationState.NOVEL_CJK_SYMBOLS)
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
                modifier = Modifier.then(if (isFullscreen) Modifier else Modifier.navigationBarsPadding())
            )
        }
    }

    if (showCreateFirstChapterDialog) {
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFirstChapterDialog = false },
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
                        showCreateFirstChapterDialog = false
                        onCreateFirstChapter(trimmed)
                    }
                ) {
                    Text("建立", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFirstChapterDialog = false }) {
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

