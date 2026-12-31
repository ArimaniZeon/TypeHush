package com.typehush.writer.ui.editor

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Editable
import android.text.InputType
import android.text.Spanned
import android.text.TextWatcher
import android.text.method.ArrowKeyMovementMethod
import android.text.style.BackgroundColorSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.viewinterop.AndroidView
import com.typehush.writer.data.model.EditorFontFamily
import com.typehush.writer.data.model.EditorSettings
import com.typehush.writer.domain.CjkCandidateKeyAction
import com.typehush.writer.domain.DocumentSearchMatch
import com.typehush.writer.domain.EditorHardwareShortcut
import com.typehush.writer.domain.HardwareKeyboardKeyMapper
import com.typehush.writer.ui.theme.TypeHushPalette

/**
 * Snapshot of Android TextView Layout line metrics used by Focus Mode and in-document search
 * to center the active typing line or smoothly scroll to a matched occurrence.
 */
data class EditorLineMetrics(
    val lineTops: List<Float>,
    val lineBottoms: List<Float>,
    val activeLine: Int
)

private class SearchHighlightSpan(color: Int) : BackgroundColorSpan(color)

/**
 * Native Android EditText tailored for distraction-free novel writing with Bluetooth keyboards & Gboard.
 *
 * Uses Android's genuine EditableInputConnection and framework showSoftInputOnFocus so Gboard
 * natively manages physical-keyboard typing, candidate selection, and input language switching
 * without Compose 1.7's forced WindowInsetsController.show(IME).
 */
@SuppressLint("AppCompatCustomView")
class NovelEditText(context: Context) : EditText(context) {

    var isSyncingFromCompose: Boolean = false
    var suppressAutoBringIntoView: Boolean = false

    var isSymbolCandidateBarActive: () -> Boolean = { false }
    var hardwareCjkCandidateNavEnabled: () -> Boolean = { true }
    var onSymbolCandidateKeyAction: (CjkCandidateKeyAction) -> Boolean = { false }
    var onHardwareShortcut: (EditorHardwareShortcut) -> Boolean = { false }
    var onEditorStateChanged: (TextFieldValue) -> Unit = {}
    var onLineMetricsChanged: (EditorLineMetrics) -> Unit = {}

    internal var lastReportedText: String = ""
    internal var lastReportedSelection: TextRange = TextRange.Zero
    private var lastEmittedMetrics: EditorLineMetrics? = null
    private var appliedPalette: TypeHushPalette? = null
    private var appliedFontFamily: EditorFontFamily? = null
    private var appliedFontSizeSp: Float = -1f
    private var appliedLineHeightMultiplier: Float = -1f
    private var appliedHighlightSignature: String = ""

    init {
        background = null
        gravity = Gravity.TOP or Gravity.START
        setPadding(0, 0, 0, 0)
        includeFontPadding = false
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
        movementMethod = ArrowKeyMovementMethod.getInstance()
        inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_MULTI_LINE or
            InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
        hint = "從這裡開始落筆……"
        minLines = 14
        isFocusable = true
        isFocusableInTouchMode = true

        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (isSyncingFromCompose) return
                reportCurrentEditorState()
                post { emitLineMetricsIfAvailable() }
            }
        })
    }

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        if (isSyncingFromCompose) return
        // TextView's constructor calls onSelectionChanged before subclass fields finish initializing
        @Suppress("SENSELESS_COMPARISON")
        if (onEditorStateChanged == null) return
        reportCurrentEditorState()
        emitLineMetricsIfAvailable()
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        emitLineMetricsIfAvailable()
    }

    override fun requestRectangleOnScreen(rectangle: Rect?, immediate: Boolean): Boolean {
        if (suppressAutoBringIntoView) {
            return false
        }
        return super.requestRectangleOnScreen(rectangle, immediate)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null) {
            val isCtrl = event.isCtrlPressed
            val isAlt = event.isAltPressed
            val isShift = event.isShiftPressed
            val isMeta = event.isMetaPressed

            // 1. In-app CJK novel punctuation picker (Ctrl+/)
            if (isSymbolCandidateBarActive() && hardwareCjkCandidateNavEnabled()) {
                val action = HardwareKeyboardKeyMapper.mapCandidateKey(
                    keyCode = keyCode,
                    isCtrlPressed = isCtrl,
                    isAltPressed = isAlt,
                    isMetaPressed = isMeta
                )
                if (action != null && onSymbolCandidateKeyAction(action)) {
                    return true
                }
            }

            // 2. While Gboard / CJK IME has an active composing span, let Android & Gboard
            // handle all digits, space, arrows, language keys, and Enter natively without interference.
            val editable = text
            val isComposing = editable != null && BaseInputConnection.getComposingSpanStart(editable) >= 0
            if (isComposing) {
                return super.onKeyDown(keyCode, event)
            }

            // 3. Pure writing shortcuts (Ctrl+Z, Ctrl+Shift+Z, Ctrl+Y, Ctrl+S, Ctrl+F, Ctrl+Shift+F,
            // Alt+F, F11, Ctrl+/). Never intercepts any IME language-switch keys (delegated to Gboard).
            val editorShortcut = HardwareKeyboardKeyMapper.mapNativeEditorShortcut(
                keyCode = keyCode,
                isCtrlPressed = isCtrl,
                isShiftPressed = isShift,
                isAltPressed = isAlt
            )
            if (editorShortcut != null && onHardwareShortcut(editorShortcut)) {
                return true
            }
        }

        // 4. All normal typing and Left/Right/Up/Down/Home/End cursor navigation handled natively by EditText
        return super.onKeyDown(keyCode, event)
    }

    fun syncFromCompose(incoming: TextFieldValue) {
        val currentEditable = text
        val currentText = currentEditable?.toString().orEmpty()
        val textDiffers = currentText != incoming.text

        val safeStart = incoming.selection.start.coerceIn(0, incoming.text.length)
        val safeEnd = incoming.selection.end.coerceIn(0, incoming.text.length)
        val targetSelection = TextRange(safeStart, safeEnd)

        if (textDiffers) {
            isSyncingFromCompose = true
            try {
                setText(incoming.text)
                setSelection(safeStart, safeEnd)
                lastReportedText = incoming.text
                lastReportedSelection = targetSelection
                appliedHighlightSignature = ""
            } finally {
                isSyncingFromCompose = false
            }
            post { emitLineMetricsIfAvailable() }
            return
        }

        // Only push selection back into EditText if it was changed externally (e.g. search jump
        // or toolbar cursor nudge) and no IME composing span is currently active.
        val isComposing = currentEditable != null && BaseInputConnection.getComposingSpanStart(currentEditable) >= 0
        if (!isComposing && targetSelection != lastReportedSelection) {
            if (selectionStart != safeStart || selectionEnd != safeEnd) {
                isSyncingFromCompose = true
                try {
                    setSelection(safeStart, safeEnd)
                    lastReportedSelection = targetSelection
                } finally {
                    isSyncingFromCompose = false
                }
                emitLineMetricsIfAvailable()
            }
        }
    }

    /**
     * Highlights in-document search matches inside the Editable using dedicated marker spans
     * without mutating text or disrupting Gboard's IME composing spans.
     */
    fun applySearchHighlights(
        matches: List<DocumentSearchMatch>,
        activeMatchIndex: Int,
        activeColorArgb: Int,
        passiveColorArgb: Int
    ) {
        val editable = text ?: return
        val signature = "${editable.length}|${matches.size}|$activeMatchIndex|${matches.firstOrNull()?.start}|${matches.lastOrNull()?.end}|$activeColorArgb"
        if (signature == appliedHighlightSignature) return
        appliedHighlightSignature = signature

        isSyncingFromCompose = true
        try {
            val existing = editable.getSpans(0, editable.length, SearchHighlightSpan::class.java)
            for (span in existing) {
                editable.removeSpan(span)
            }
            val len = editable.length
            matches.forEachIndexed { idx, match ->
                val s = match.start.coerceIn(0, len)
                val e = match.end.coerceIn(s, len)
                if (e > s) {
                    val color = if (idx == activeMatchIndex) activeColorArgb else passiveColorArgb
                    editable.setSpan(
                        SearchHighlightSpan(color),
                        s,
                        e,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }
            }
        } finally {
            isSyncingFromCompose = false
        }
    }

    fun getLineTopForOffset(offset: Int): Float? {
        val textLayout = layout ?: return null
        val textLen = text?.length ?: 0
        if (textLayout.lineCount <= 0) return null
        val safe = offset.coerceIn(0, textLen)
        val line = textLayout.getLineForOffset(safe).coerceIn(0, textLayout.lineCount - 1)
        return textLayout.getLineTop(line).toFloat()
    }

    fun applyThemeAndTypography(
        palette: TypeHushPalette,
        settings: EditorSettings,
        densityScale: Float
    ) {
        if (appliedPalette != palette) {
            appliedPalette = palette
            setTextColor(palette.inkPrimary.toArgb())
            setHintTextColor(palette.inkSecondary.copy(alpha = 0.55f).toArgb())
            highlightColor = palette.selectionBackground.toArgb()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val cursorWidthPx = (2f * densityScale).toInt().coerceAtLeast(2)
                textCursorDrawable = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    setSize(cursorWidthPx, 0)
                    setColor(palette.cursorColor.toArgb())
                }
                val accentArgb = palette.accent.toArgb()
                textSelectHandle?.mutate()?.setTint(accentArgb)
                textSelectHandleLeft?.mutate()?.setTint(accentArgb)
                textSelectHandleRight?.mutate()?.setTint(accentArgb)
            }
        }

        if (appliedFontFamily != settings.fontFamily) {
            appliedFontFamily = settings.fontFamily
            typeface = settings.fontFamily.toAndroidTypeface()
        }
        if (appliedFontSizeSp != settings.fontSizeSp) {
            appliedFontSizeSp = settings.fontSizeSp
            setTextSize(TypedValue.COMPLEX_UNIT_SP, settings.fontSizeSp)
        }
        if (appliedLineHeightMultiplier != settings.lineHeightMultiplier) {
            appliedLineHeightMultiplier = settings.lineHeightMultiplier
            setLineSpacing(0f, settings.lineHeightMultiplier)
        }
    }

    private fun reportCurrentEditorState() {
        val editable = text ?: return
        val currentText = editable.toString()
        val rawStart = selectionStart.coerceIn(0, currentText.length)
        val rawEnd = selectionEnd.coerceIn(0, currentText.length)
        val currentSelection = TextRange(rawStart, rawEnd)

        val compStart = BaseInputConnection.getComposingSpanStart(editable)
        val compEnd = BaseInputConnection.getComposingSpanEnd(editable)
        val composition = if (compStart >= 0 && compEnd >= compStart && compEnd <= currentText.length) {
            TextRange(compStart, compEnd)
        } else {
            null
        }

        lastReportedText = currentText
        lastReportedSelection = currentSelection
        onEditorStateChanged(
            TextFieldValue(
                text = currentText,
                selection = currentSelection,
                composition = composition
            )
        )
    }

    private fun emitLineMetricsIfAvailable() {
        val textLayout = layout ?: return
        val count = textLayout.lineCount
        if (count <= 0) return

        val textLen = text?.length ?: 0
        val safeCursor = selectionEnd.coerceIn(0, textLen)
        val activeLine = textLayout.getLineForOffset(safeCursor).coerceIn(0, count - 1)
        val tops = List(count) { textLayout.getLineTop(it).toFloat() }
        val bottoms = List(count) { textLayout.getLineBottom(it).toFloat() }
        val metrics = EditorLineMetrics(
            lineTops = tops,
            lineBottoms = bottoms,
            activeLine = activeLine
        )
        if (metrics != lastEmittedMetrics) {
            lastEmittedMetrics = metrics
            onLineMetricsChanged(metrics)
        }
    }
}

@Composable
fun NativeNovelEditor(
    textFieldValue: TextFieldValue,
    editorSettings: EditorSettings,
    palette: TypeHushPalette,
    suppressVirtualKeyboard: Boolean,
    autoFocusForHardwareKeyboard: Boolean,
    isFocusModeActive: Boolean,
    isSymbolCandidateBarActive: Boolean,
    searchMatches: List<DocumentSearchMatch>,
    activeSearchMatchIndex: Int,
    focusRequestToken: Int,
    onValueChange: (TextFieldValue) -> Unit,
    onLineMetricsChanged: (EditorLineMetrics) -> Unit,
    onSymbolCandidateKeyAction: (CjkCandidateKeyAction) -> Boolean,
    onHardwareShortcut: (EditorHardwareShortcut) -> Boolean,
    onEditTextReady: (NovelEditText) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnLineMetrics by rememberUpdatedState(onLineMetricsChanged)
    val latestIsSymbolBarActive by rememberUpdatedState(isSymbolCandidateBarActive)
    val latestCjkNavEnabled by rememberUpdatedState(editorSettings.hardwareKeyboardCjkCandidateNav)
    val latestOnSymbolAction by rememberUpdatedState(onSymbolCandidateKeyAction)
    val latestOnShortcut by rememberUpdatedState(onHardwareShortcut)
    val latestOnReady by rememberUpdatedState(onEditTextReady)

    var editTextRef by remember { mutableStateOf<NovelEditText?>(null) }

    // Defer requestFocus until attached to window so AndroidViewHolder's OnGlobalFocusChangeListener
    // syncs Compose FocusOwner cleanly (preventing dropped hardware keyboard events).
    LaunchedEffect(editTextRef, suppressVirtualKeyboard, autoFocusForHardwareKeyboard, focusRequestToken) {
        val view = editTextRef ?: return@LaunchedEffect
        view.showSoftInputOnFocus = !suppressVirtualKeyboard
        if ((suppressVirtualKeyboard || autoFocusForHardwareKeyboard || focusRequestToken > 0) && !view.hasFocus()) {
            view.post {
                if (view.isAttachedToWindow && !view.hasFocus()) {
                    view.requestFocus()
                }
            }
        }
    }

    val activeHighlightArgb = palette.accent.copy(alpha = 0.36f).toArgb()
    val passiveHighlightArgb = palette.accent.copy(alpha = 0.16f).toArgb()

    // CRITICAL: Modifier.onKeyEvent { false } guarantees a KeyInputModifierNode exists in
    // Compose 1.7's FocusOwnerImpl.dispatchKeyEvent so hardware keyboard KeyEvents are ALWAYS
    // forwarded via onFocusedItem -> ViewGroup.dispatchKeyEvent -> NovelEditText!
    AndroidView(
        modifier = modifier.onKeyEvent { false },
        factory = { context ->
            NovelEditText(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                showSoftInputOnFocus = !suppressVirtualKeyboard
                suppressAutoBringIntoView = isFocusModeActive
                applyThemeAndTypography(
                    palette = palette,
                    settings = editorSettings,
                    densityScale = context.resources.displayMetrics.density
                )
                syncFromCompose(textFieldValue)
                applySearchHighlights(
                    matches = searchMatches,
                    activeMatchIndex = activeSearchMatchIndex,
                    activeColorArgb = activeHighlightArgb,
                    passiveColorArgb = passiveHighlightArgb
                )
                editTextRef = this
                latestOnReady(this)
            }
        },
        update = { view ->
            editTextRef = view
            latestOnReady(view)
            view.isSymbolCandidateBarActive = { latestIsSymbolBarActive }
            view.hardwareCjkCandidateNavEnabled = { latestCjkNavEnabled }
            view.onSymbolCandidateKeyAction = { latestOnSymbolAction(it) }
            view.onHardwareShortcut = { latestOnShortcut(it) }
            view.onEditorStateChanged = { latestOnValueChange(it) }
            view.onLineMetricsChanged = { latestOnLineMetrics(it) }
            view.showSoftInputOnFocus = !suppressVirtualKeyboard
            view.suppressAutoBringIntoView = isFocusModeActive
            view.applyThemeAndTypography(
                palette = palette,
                settings = editorSettings,
                densityScale = view.resources.displayMetrics.density
            )
            view.syncFromCompose(textFieldValue)
            view.applySearchHighlights(
                matches = searchMatches,
                activeMatchIndex = activeSearchMatchIndex,
                activeColorArgb = activeHighlightArgb,
                passiveColorArgb = passiveHighlightArgb
            )
        }
    )
}

/**
 * Non-interactive native TextView mirror rendered ONLY for Focus Mode's blurred outer layer
 * on Android 12+, guaranteeing exact pixel-for-pixel line-wrap alignment with NovelEditText.
 */
@Composable
fun NativeBlurMirrorText(
    text: String,
    editorSettings: EditorSettings,
    palette: TypeHushPalette,
    modifier: Modifier = Modifier
) {
    val targetColor = palette.inkPrimary.toArgb()
    val targetTypeface = editorSettings.fontFamily.toAndroidTypeface()
    val targetFontSize = editorSettings.fontSizeSp
    val targetLineSpacing = editorSettings.lineHeightMultiplier

    AndroidView(
        modifier = modifier,
        factory = { context ->
            TextView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                setBackgroundColor(AndroidColor.TRANSPARENT)
                gravity = Gravity.TOP or Gravity.START
                setPadding(0, 0, 0, 0)
                includeFontPadding = false
                isFocusable = false
                isClickable = false
                isLongClickable = false
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                minLines = 14
                setTextColor(targetColor)
                typeface = targetTypeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, targetFontSize)
                setLineSpacing(0f, targetLineSpacing)
                this.text = text
            }
        },
        update = { view ->
            if (view.currentTextColor != targetColor) {
                view.setTextColor(targetColor)
            }
            if (view.typeface != targetTypeface) {
                view.typeface = targetTypeface
            }
            if (view.lineSpacingMultiplier != targetLineSpacing) {
                view.setLineSpacing(0f, targetLineSpacing)
            }
            val expectedPx = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP,
                targetFontSize,
                view.resources.displayMetrics
            )
            if (kotlin.math.abs(view.textSize - expectedPx) > 0.5f) {
                view.setTextSize(TypedValue.COMPLEX_UNIT_SP, targetFontSize)
            }
            if (view.text.toString() != text) {
                view.text = text
            }
        }
    )
}

internal fun EditorFontFamily.toAndroidTypeface(): Typeface = when (this) {
    EditorFontFamily.SERIF -> Typeface.SERIF
    EditorFontFamily.SANS_SERIF -> Typeface.SANS_SERIF
    EditorFontFamily.MONOSPACE -> Typeface.MONOSPACE
}
