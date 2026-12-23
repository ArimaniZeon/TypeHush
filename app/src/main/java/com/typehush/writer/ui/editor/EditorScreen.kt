package com.typehush.writer.ui.editor

import android.os.Build
import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Menu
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.intl.Locale as ComposeLocale
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.typehush.writer.data.input.ImeLanguageHelper
import com.typehush.writer.data.input.SystemImeStatus
import com.typehush.writer.data.model.EditorSettings
import com.typehush.writer.domain.CandidatePaginationState
import com.typehush.writer.domain.CjkCandidateKeyAction
import com.typehush.writer.domain.EditorHardwareShortcut
import com.typehush.writer.domain.FocusModeCalculator
import com.typehush.writer.domain.HardwareKeyboardCursorHelper
import com.typehush.writer.domain.HardwareKeyboardKeyMapper
import com.typehush.writer.domain.InputLanguagePreset
import com.typehush.writer.domain.NovelTextStats
import com.typehush.writer.ui.theme.LocalTypeHushPalette
import com.typehush.writer.ui.theme.toComposeFontFamily
import kotlinx.coroutines.delay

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
    val focusManager = LocalFocusManager.current
    val editorFocusRequester = remember { FocusRequester() }
    val realKeyboardController = LocalSoftwareKeyboardController.current
    val scrollState = rememberScrollState()
    val fontFamily = editorSettings.fontFamily.toComposeFontFamily()
    val selectionColors = TextSelectionColors(
        handleColor = palette.accent,
        backgroundColor = palette.selectionBackground
    )

    var showCreateFirstChapterDialog by remember { mutableStateOf(false) }
    var viewportHeightPx by remember { mutableIntStateOf(0) }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    var candidateState by remember { mutableStateOf(CandidatePaginationState()) }
    var forceShowToolbarWithHwKeyboard by remember { mutableStateOf(false) }
    var activeInputLanguage by remember { mutableStateOf(InputLanguagePreset.AUTO) }
    var languageSwitchGeneration by remember { mutableIntStateOf(0) }
    var languageFeedbackMessage by remember { mutableStateOf<String?>(null) }
    var sawFullVirtualKeyboardWithHardware by remember { mutableStateOf(false) }

    val isFocusModeActive = hasActiveFile && !isPreviewMode && editorSettings.focusModeEnabled
    val isComposingCjk = textFieldValue.composition != null
    val shouldSuppressVirtualKeyboard = isHardwareKeyboardConnected &&
        editorSettings.hideVirtualKeyboardWithHardwareKeyboard
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val imeHeightDp = with(density) { imeBottomPx.toDp() }
    val isFullVirtualKeyboardVisible = imeHeightDp > 140.dp

    val editorHintLocales = remember(activeInputLanguage) {
        if (activeInputLanguage.bcp47Tags.isEmpty()) {
            LocaleList.Empty
        } else {
            LocaleList(activeInputLanguage.bcp47Tags.map { ComposeLocale(it) })
        }
    }

    fun switchInputLanguage(target: InputLanguagePreset) {
        activeInputLanguage = target
        languageSwitchGeneration += 1
        languageFeedbackMessage = "已切換：${target.displayName}"
    }

    // Briefly clear feedback label after a language switch
    LaunchedEffect(languageFeedbackMessage) {
        if (languageFeedbackMessage != null) {
            delay(2200)
            languageFeedbackMessage = null
        }
    }

    // Re-establish InputConnection with the newly selected EditorInfo.hintLocales so Gboard
    // switches immediately between 繁中 / 日文 / English without opening the virtual keyboard.
    LaunchedEffect(languageSwitchGeneration) {
        if (languageSwitchGeneration > 0 && hasActiveFile && !isPreviewMode) {
            delay(16)
            focusManager.clearFocus(force = true)
            delay(36)
            runCatching { editorFocusRequester.requestFocus() }
        }
    }

    // Override LocalSoftwareKeyboardController for BasicTextField so tapping text to place
    // the cursor NEVER requests Android to pop up the virtual keyboard while a Bluetooth
    // keyboard is active (keeping InputConnection alive for hardware typing and Gboard CJK).
    val editorKeyboardController = remember(
        shouldSuppressVirtualKeyboard,
        realKeyboardController,
        onRequestHideSoftKeyboard
    ) {
        if (shouldSuppressVirtualKeyboard) {
            object : SoftwareKeyboardController {
                override fun show() {
                    realKeyboardController?.hide()
                    onRequestHideSoftKeyboard()
                }

                override fun hide() {
                    realKeyboardController?.hide()
                    onRequestHideSoftKeyboard()
                }
            }
        } else {
            realKeyboardController
        }
    }

    // Automatically hide ONLY full-height virtual keyboards (> 140dp) while a Bluetooth keyboard
    // is active, preserving Gboard's compact physical-keyboard candidate/suggestion strips (<= 140dp).
    LaunchedEffect(shouldSuppressVirtualKeyboard, isFullVirtualKeyboardVisible) {
        if (shouldSuppressVirtualKeyboard && isFullVirtualKeyboardVisible) {
            sawFullVirtualKeyboardWithHardware = true
            realKeyboardController?.hide()
            onRequestHideSoftKeyboard()
        } else if (!systemImeStatus.showVirtualKeyboardWithHardKeyboard && !isFullVirtualKeyboardVisible) {
            sawFullVirtualKeyboardWithHardware = false
        }
    }

    val editorTextStyle = remember(
        palette.inkPrimary,
        editorSettings.fontSizeSp,
        editorSettings.lineHeightMultiplier,
        fontFamily
    ) {
        TextStyle(
            color = palette.inkPrimary,
            fontSize = editorSettings.fontSizeSp.sp,
            lineHeight = (editorSettings.fontSizeSp * editorSettings.lineHeightMultiplier).sp,
            fontFamily = fontFamily
        )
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
        textLayoutResult,
        textFieldValue.selection.end,
        textFieldValue.text.length,
        topSpacerPx,
        viewportHeightPx,
        scrollState.maxValue
    ) {
        val layout = textLayoutResult
        if (!isFocusModeActive || layout == null || layout.lineCount <= 0 || viewportHeightPx <= 0) {
            null
        } else {
            val safeOffset = textFieldValue.selection.end.coerceIn(0, textFieldValue.text.length)
            val activeLine = layout.getLineForOffset(safeOffset).coerceIn(0, layout.lineCount - 1)
            val lineTops = List(layout.lineCount) { layout.getLineTop(it) }
            val lineBottoms = List(layout.lineCount) { layout.getLineBottom(it) }
            FocusModeCalculator.computeFocusBand(
                lineTops = lineTops,
                lineBottoms = lineBottoms,
                activeLine = activeLine,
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

    Column(
        modifier = modifier
            .fillMaxSize()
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
                    IconButton(onClick = onOpenDrawer) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = "章節目錄",
                            tint = palette.inkPrimary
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
                    IconButton(onClick = onTriggerSync) {
                        when (syncIndicator) {
                            TopSyncIndicator.SYNCING -> CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = palette.accent
                            )
                            TopSyncIndicator.CONFLICT -> Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "同步衝突",
                                tint = palette.accent
                            )
                            TopSyncIndicator.SYNCED -> Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = "已同步",
                                tint = palette.inkSecondary
                            )
                            TopSyncIndicator.UNSAVED -> Icon(
                                imageVector = Icons.Rounded.CloudSync,
                                contentDescription = "待同步",
                                tint = palette.accent
                            )
                            TopSyncIndicator.DISABLED -> Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = "未啟用 WebDAV",
                                tint = palette.inkSecondary.copy(alpha = 0.5f)
                            )
                        }
                    }

                    // Focus Mode toggle (forced center line + 3-line sharp band + outer blur)
                    if (hasActiveFile && !isPreviewMode) {
                        IconButton(onClick = onToggleFocusMode) {
                            Icon(
                                imageVector = Icons.Rounded.CenterFocusStrong,
                                contentDescription = if (editorSettings.focusModeEnabled) "關閉專注模式" else "開啟專注模式",
                                tint = if (editorSettings.focusModeEnabled) palette.accent else palette.inkPrimary
                            )
                        }
                    }

                    IconButton(onClick = onTogglePreview) {
                        Icon(
                            imageVector = if (isPreviewMode) Icons.Rounded.Edit else Icons.Rounded.Visibility,
                            contentDescription = if (isPreviewMode) "返回編輯" else "Markdown 預覽",
                            tint = if (isPreviewMode) palette.accent else palette.inkPrimary
                        )
                    }

                    IconButton(onClick = onOpenAiAssistant) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "AI 寫作助手",
                            tint = palette.accent
                        )
                    }

                    IconButton(onClick = onToggleFullscreen) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = "進入全屏模式",
                            tint = palette.inkPrimary
                        )
                    }

                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "設定",
                            tint = palette.inkSecondary
                        )
                    }
                }
                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
            }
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
                            BasicText(
                                text = textFieldValue.text,
                                style = editorTextStyle,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(bottomSpacerDp))
                        }
                    }
                }

                // Layer 2: Real interactive BasicTextField (sharp inside active line +/- 1 line;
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

                        CompositionLocalProvider(
                            LocalTextSelectionColors provides selectionColors,
                            LocalSoftwareKeyboardController provides editorKeyboardController
                        ) {
                            BasicTextField(
                                value = textFieldValue,
                                onValueChange = onValueChange,
                                onTextLayout = { textLayoutResult = it },
                                keyboardOptions = KeyboardOptions(
                                    autoCorrectEnabled = false,
                                    showKeyboardOnFocus = !shouldSuppressVirtualKeyboard,
                                    hintLocales = editorHintLocales
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(editorFocusRequester)
                                    .onPreviewKeyEvent { keyEvent ->
                                        if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                        val keyCode = keyEvent.nativeKeyEvent.keyCode

                                        // 1. In-app CJK symbol/candidate pagination bar (1-9 select, Space/Right next, Left prev)
                                        if (candidateState.isActive && editorSettings.hardwareKeyboardCjkCandidateNav) {
                                            when (val action = HardwareKeyboardKeyMapper.mapCandidateKey(
                                                keyCode = keyCode,
                                                isCtrlPressed = keyEvent.isCtrlPressed,
                                                isAltPressed = keyEvent.isAltPressed,
                                                isMetaPressed = keyEvent.isMetaPressed
                                            )) {
                                                is CjkCandidateKeyAction.SelectIndex -> {
                                                    candidateState.selectZeroBased(action.zeroBasedIndex)?.let { chosen ->
                                                        insertCandidateSymbol(chosen)
                                                        candidateState = CandidatePaginationState()
                                                    }
                                                    return@onPreviewKeyEvent true
                                                }
                                                CjkCandidateKeyAction.NextPage -> {
                                                    candidateState = candidateState.nextPage()
                                                    return@onPreviewKeyEvent true
                                                }
                                                CjkCandidateKeyAction.PreviousPage -> {
                                                    candidateState = candidateState.previousPage()
                                                    return@onPreviewKeyEvent true
                                                }
                                                CjkCandidateKeyAction.CommitDefault -> {
                                                    candidateState.selectZeroBased(0)?.let { chosen ->
                                                        insertCandidateSymbol(chosen)
                                                    }
                                                    candidateState = CandidatePaginationState()
                                                    return@onPreviewKeyEvent true
                                                }
                                                CjkCandidateKeyAction.Cancel -> {
                                                    candidateState = CandidatePaginationState()
                                                    return@onPreviewKeyEvent true
                                                }
                                                null -> Unit
                                            }
                                        }

                                        // 2. Quick input language switching (works even while composing;
                                        // intentionally never consumes Shift+Space so Gboard native switch keeps working)
                                        when (val langShortcut = HardwareKeyboardKeyMapper.mapLanguageShortcut(
                                            keyCode = keyCode,
                                            isCtrlPressed = keyEvent.isCtrlPressed,
                                            isShiftPressed = keyEvent.isShiftPressed,
                                            isAltPressed = keyEvent.isAltPressed
                                        )) {
                                            EditorHardwareShortcut.CycleInputLanguage -> {
                                                val next = activeInputLanguage.nextCyclePreset(
                                                    detectedSystemLocaleTag = systemImeStatus.currentLocaleTag
                                                )
                                                switchInputLanguage(next)
                                                return@onPreviewKeyEvent true
                                            }
                                            is EditorHardwareShortcut.SelectInputLanguage -> {
                                                switchInputLanguage(langShortcut.preset)
                                                return@onPreviewKeyEvent true
                                            }
                                            EditorHardwareShortcut.OpenSystemImePicker -> {
                                                onOpenSystemImePicker()
                                                return@onPreviewKeyEvent true
                                            }
                                            else -> Unit
                                        }

                                        // 3. While system CJK IME (e.g. Gboard) is actively composing, pass all
                                        // candidate selection & navigation keys (1-9, Space, arrows, Enter) untouched.
                                        if (isComposingCjk) {
                                            return@onPreviewKeyEvent false
                                        }

                                        // 4. Normal editing: explicitly guarantee Left/Right/Home/End cursor navigation
                                        // (so horizontal arrow keys NEVER get swallowed or stolen by focus traversal)
                                        if (!keyEvent.isCtrlPressed && !keyEvent.isAltPressed && !keyEvent.isMetaPressed) {
                                            val extend = keyEvent.isShiftPressed
                                            val moved = when (keyCode) {
                                                KeyEvent.KEYCODE_DPAD_LEFT -> HardwareKeyboardCursorHelper.moveLeft(
                                                    text = textFieldValue.text,
                                                    selectionStart = textFieldValue.selection.start,
                                                    selectionEnd = textFieldValue.selection.end,
                                                    extendSelection = extend
                                                )
                                                KeyEvent.KEYCODE_DPAD_RIGHT -> HardwareKeyboardCursorHelper.moveRight(
                                                    text = textFieldValue.text,
                                                    selectionStart = textFieldValue.selection.start,
                                                    selectionEnd = textFieldValue.selection.end,
                                                    extendSelection = extend
                                                )
                                                KeyEvent.KEYCODE_MOVE_HOME -> HardwareKeyboardCursorHelper.moveToLineStart(
                                                    text = textFieldValue.text,
                                                    selectionStart = textFieldValue.selection.start,
                                                    selectionEnd = textFieldValue.selection.end,
                                                    extendSelection = extend
                                                )
                                                KeyEvent.KEYCODE_MOVE_END -> HardwareKeyboardCursorHelper.moveToLineEnd(
                                                    text = textFieldValue.text,
                                                    selectionStart = textFieldValue.selection.start,
                                                    selectionEnd = textFieldValue.selection.end,
                                                    extendSelection = extend
                                                )
                                                else -> null
                                            }
                                            if (moved != null) {
                                                onValueChange(
                                                    textFieldValue.copy(
                                                        selection = TextRange(moved.start, moved.end)
                                                    )
                                                )
                                                return@onPreviewKeyEvent true
                                            }
                                        }

                                        // 5. Hardware keyboard writing shortcuts
                                        when (HardwareKeyboardKeyMapper.mapEditorShortcut(
                                            keyCode = keyCode,
                                            isCtrlPressed = keyEvent.isCtrlPressed,
                                            isShiftPressed = keyEvent.isShiftPressed,
                                            isAltPressed = keyEvent.isAltPressed
                                        )) {
                                            EditorHardwareShortcut.Undo -> {
                                                onToolbarAction(QuickToolbarAction.Undo)
                                                return@onPreviewKeyEvent true
                                            }
                                            EditorHardwareShortcut.Redo -> {
                                                onToolbarAction(QuickToolbarAction.Redo)
                                                return@onPreviewKeyEvent true
                                            }
                                            EditorHardwareShortcut.ToggleFocusMode -> {
                                                onToggleFocusMode()
                                                return@onPreviewKeyEvent true
                                            }
                                            EditorHardwareShortcut.ToggleFullscreen -> {
                                                onToggleFullscreen()
                                                return@onPreviewKeyEvent true
                                            }
                                            EditorHardwareShortcut.TriggerSync -> {
                                                onTriggerSync()
                                                return@onPreviewKeyEvent true
                                            }
                                            EditorHardwareShortcut.ToggleCandidatePicker -> {
                                                candidateState = if (candidateState.isActive) {
                                                    CandidatePaginationState()
                                                } else {
                                                    CandidatePaginationState(CandidatePaginationState.NOVEL_CJK_SYMBOLS)
                                                }
                                                return@onPreviewKeyEvent true
                                            }
                                            EditorHardwareShortcut.CycleInputLanguage,
                                            is EditorHardwareShortcut.SelectInputLanguage,
                                            EditorHardwareShortcut.OpenSystemImePicker,
                                            null -> Unit
                                        }
                                        false
                                    },
                                textStyle = editorTextStyle,
                                cursorBrush = SolidColor(palette.cursorColor),
                                decorationBox = { innerTextField ->
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        if (textFieldValue.text.isEmpty()) {
                                            Text(
                                                text = "從這裡開始落筆……",
                                                style = TextStyle(
                                                    color = palette.inkSecondary.copy(alpha = 0.55f),
                                                    fontSize = editorSettings.fontSizeSp.sp,
                                                    fontFamily = fontFamily
                                                )
                                            )
                                        }
                                        innerTextField()
                                    }
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(bottomSpacerDp))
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
            // Compact Bluetooth keyboard status bar with instant 繁中 / 日文 / EN switching
            val displayedPreset = if (activeInputLanguage != InputLanguagePreset.AUTO) {
                activeInputLanguage
            } else {
                ImeLanguageHelper.detectCurrentPreset(systemImeStatus)
            }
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
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Keyboard,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(15.dp)
                        )
                        // Quick language pills (switches Gboard via EditorInfo.hintLocales without virtual keyboard)
                        InputLanguagePreset.QUICK_SWITCH_ORDER.forEach { preset ->
                            val isSelected = displayedPreset == preset
                            Text(
                                text = preset.shortLabel,
                                color = if (isSelected) palette.accent else palette.inkSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSelected) palette.accentSoft else Color.Transparent)
                                    .border(
                                        width = 0.6.dp,
                                        color = if (isSelected) palette.accent.copy(alpha = 0.55f) else palette.divider,
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .clickable { switchInputLanguage(preset) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = when {
                                languageFeedbackMessage != null -> languageFeedbackMessage!!
                                isComposingCjk && editorSettings.hardwareKeyboardCjkCandidateNav ->
                                    "選字中：1–9・空白／←→"
                                else ->
                                    "Alt+Space / F2 切換語言"
                            },
                            color = palette.inkSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 2.dp)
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
