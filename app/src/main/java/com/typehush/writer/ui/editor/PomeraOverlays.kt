package com.typehush.writer.ui.editor

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.typehush.writer.data.model.NovelNode
import com.typehush.writer.domain.DailyWordCountTracker
import com.typehush.writer.domain.DailyWritingSummary
import com.typehush.writer.domain.NovelLoreTransferHelper
import com.typehush.writer.ui.theme.LocalTypeHushPalette
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PomeraCommandItem(
    val id: String,
    val title: String,
    val shortcutHint: String,
    val keywords: String = "",
    val onExecute: () -> Unit
)

/**
 * Computes 1-based cursor line and column from [text] and [cursorOffset] for Pomera status strip.
 */
internal fun computeCursorLineAndColumn(text: String, cursorOffset: Int): Pair<Int, Int> {
    val safeOffset = cursorOffset.coerceIn(0, text.length)
    var line = 1
    var lastNewlineIndex = -1
    for (i in 0 until safeOffset) {
        if (text[i] == '\n') {
            line++
            lastNewlineIndex = i
        }
    }
    val col = safeOffset - lastNewlineIndex
    return line to col
}

/**
 * Authentic King Jim Pomera DM250-inspired dedicated machine status strip shown during
 * Focus Mode when Pomera Dedicated Machine Mode is active.
 */
@Composable
fun PomeraDedicatedStatusBar(
    chapterTitle: String,
    chapterWordCount: Int,
    dailySummary: DailyWritingSummary,
    cursorLine: Int,
    cursorCol: Int,
    isSplitScreenOpen: Boolean,
    isDoNotDisturbActive: Boolean,
    isHardwareKeyboardConnected: Boolean,
    onOpenDailyStats: () -> Unit,
    onToggleSplitScreen: () -> Unit,
    onOpenCommandPalette: () -> Unit,
    onOpenSymbolPicker: () -> Unit,
    onExitFocusMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTypeHushPalette.current
    val context = LocalContext.current
    var clockLabel by remember { mutableStateOf("") }
    var batteryPct by remember { mutableIntStateOf(-1) }

    LaunchedEffect(Unit) {
        val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            clockLabel = formatter.format(Date())
            batteryPct = readBatteryPercentage(context)
            delay(20_000L)
        }
    }

    val todayCount = if (dailySummary.todayNetWords > 0) dailySummary.todayNetWords else dailySummary.todayGrossAdded
    val progressPct = (dailySummary.goalProgressFraction * 100f).toInt()
    val mono = FontFamily.Monospace

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.toolbarBackground)
    ) {
        HorizontalDivider(color = palette.divider, thickness = 0.8.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isHardwareKeyboardConnected) "⌨ POMERA" else "POMERA",
                    color = palette.accent,
                    fontFamily = mono,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = chapterTitle.removeSuffix(".md").ifBlank { "未命名" },
                    color = palette.inkPrimary,
                    fontFamily = mono,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "│",
                    color = palette.divider,
                    fontFamily = mono,
                    fontSize = 11.sp
                )
                Text(
                    text = "本篇 $chapterWordCount 字",
                    color = palette.inkSecondary,
                    fontFamily = mono,
                    fontSize = 11.sp
                )
                Text(
                    text = "今日 +$todayCount/${dailySummary.dailyGoal} ($progressPct%)",
                    color = if (dailySummary.goalReached) palette.accent else palette.inkPrimary,
                    fontFamily = mono,
                    fontSize = 11.sp,
                    fontWeight = if (dailySummary.goalReached) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onOpenDailyStats)
                        .padding(horizontal = 3.dp, vertical = 1.dp)
                )
                Text(
                    text = "L$cursorLine:C$cursorCol",
                    color = palette.inkSecondary,
                    fontFamily = mono,
                    fontSize = 11.sp
                )
                if (isDoNotDisturbActive) {
                    Text(
                        text = "[勿擾]",
                        color = palette.accent,
                        fontFamily = mono,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (clockLabel.isNotEmpty()) {
                    val batSuffix = if (batteryPct in 0..100) " · ${batteryPct}%" else ""
                    Text(
                        text = "$clockLabel$batSuffix",
                        color = palette.inkSecondary,
                        fontFamily = mono,
                        fontSize = 11.sp
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PomeraMiniActionChip(
                    label = if (isSplitScreenOpen) "分割✓" else "分割",
                    highlighted = isSplitScreenOpen,
                    onClick = onToggleSplitScreen
                )
                PomeraMiniActionChip(
                    label = "電電MD",
                    highlighted = false,
                    onClick = onOpenSymbolPicker
                )
                PomeraMiniActionChip(
                    label = "MENU",
                    highlighted = true,
                    onClick = onOpenCommandPalette
                )
                PomeraMiniActionChip(
                    label = "退出",
                    highlighted = false,
                    onClick = onExitFocusMode
                )
            }
        }
    }
}

@Composable
private fun PomeraMiniActionChip(
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    Text(
        text = label,
        color = if (highlighted) palette.accent else palette.inkSecondary,
        fontFamily = FontFamily.Monospace,
        fontSize = 10.sp,
        fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(if (highlighted) palette.accentSoft else palette.surfaceElevated)
            .border(
                width = 0.6.dp,
                color = if (highlighted) palette.accent.copy(alpha = 0.5f) else palette.divider,
                shape = RoundedCornerShape(5.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

private fun readBatteryPercentage(context: android.content.Context): Int {
    return runCatching {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        if (level >= 0 && scale > 0) (level * 100) / scale else -1
    }.getOrDefault(-1)
}

/**
 * Pomera DM250 `MENU` / Keyboard-First Command Palette (`Ctrl+K` / `Alt+M` / `F1`).
 * Supports instant fuzzy filtering, Up/Down arrows, Enter execution, 1-9 direct launch
 * (when query is empty), and Esc dismissal.
 */
@Composable
fun KeyboardCommandPaletteDialog(
    commands: List<PomeraCommandItem>,
    onDismiss: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    val focusRequester = remember { FocusRequester() }
    var query by remember { mutableStateOf("") }
    var selectedIndex by remember { mutableIntStateOf(0) }

    val filtered = remember(commands, query) {
        val needle = query.trim()
        if (needle.isEmpty()) {
            commands
        } else {
            commands.filter {
                it.title.contains(needle, ignoreCase = true) ||
                    it.shortcutHint.contains(needle, ignoreCase = true) ||
                    it.keywords.contains(needle, ignoreCase = true)
            }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(filtered.size) {
        if (selectedIndex !in filtered.indices) {
            selectedIndex = 0
        }
    }

    fun executeCommand(item: PomeraCommandItem) {
        onDismiss()
        item.onExecute()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.surfaceElevated,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .border(1.dp, palette.divider, RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Keyboard,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Pomera 全鍵盤指令面板",
                        color = palette.inkPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "↑↓選擇 · Enter執行 · 1-9直選 · Esc關閉",
                        color = palette.inkSecondary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.canvasBackground)
                        .border(0.8.dp, palette.accent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 9.dp),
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
                                text = "輸入指令關鍵字，或直接按 1–9 快速執行…",
                                color = palette.inkSecondary.copy(alpha = 0.65f),
                                fontSize = 13.sp
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = {
                                query = it
                                selectedIndex = 0
                            },
                            singleLine = true,
                            textStyle = TextStyle(color = palette.inkPrimary, fontSize = 13.sp),
                            cursorBrush = SolidColor(palette.cursorColor),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    filtered.getOrNull(selectedIndex)?.let(::executeCommand)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .onPreviewKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyDown) {
                                        when (event.key) {
                                            Key.Escape -> {
                                                onDismiss()
                                                true
                                            }
                                            Key.DirectionDown -> {
                                                if (filtered.isNotEmpty()) {
                                                    selectedIndex = (selectedIndex + 1) % filtered.size
                                                }
                                                true
                                            }
                                            Key.DirectionUp -> {
                                                if (filtered.isNotEmpty()) {
                                                    selectedIndex = (selectedIndex - 1 + filtered.size) % filtered.size
                                                }
                                                true
                                            }
                                            Key.Enter, Key.NumPadEnter -> {
                                                filtered.getOrNull(selectedIndex)?.let(::executeCommand)
                                                true
                                            }
                                            Key.One, Key.Two, Key.Three, Key.Four, Key.Five,
                                            Key.Six, Key.Seven, Key.Eight, Key.Nine -> {
                                                if (query.isEmpty()) {
                                                    val idx = when (event.key) {
                                                        Key.One -> 0
                                                        Key.Two -> 1
                                                        Key.Three -> 2
                                                        Key.Four -> 3
                                                        Key.Five -> 4
                                                        Key.Six -> 5
                                                        Key.Seven -> 6
                                                        Key.Eight -> 7
                                                        Key.Nine -> 8
                                                        else -> -1
                                                    }
                                                    filtered.getOrNull(idx)?.let(::executeCommand)
                                                    true
                                                } else {
                                                    false
                                                }
                                            }
                                            else -> false
                                        }
                                    } else {
                                        false
                                    }
                                }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(filtered, key = { _, item -> item.id }) { idx, item ->
                        val isSelected = idx == selectedIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) palette.accentSoft else palette.canvasBackground.copy(alpha = 0.55f))
                                .border(
                                    width = if (isSelected) 1.dp else 0.5.dp,
                                    color = if (isSelected) palette.accent else palette.divider,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { executeCommand(item) }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (idx < 9) "${idx + 1}" else "·",
                                color = if (idx < 9) palette.accent else palette.inkSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(18.dp)
                            )
                            Text(
                                text = item.title,
                                color = palette.inkPrimary,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            if (item.shortcutHint.isNotBlank()) {
                                Text(
                                    text = item.shortcutHint,
                                    color = palette.inkSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(palette.toolbarBackground)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Keyboard-first fuzzy file switcher (`Ctrl+P` / `Alt+O`):
 * - `Enter`: Open in main editor
 * - `Shift+Enter`: Open in split reference pane
 */
@Composable
fun QuickFileSwitcherDialog(
    files: List<NovelNode>,
    activeFilePath: String?,
    splitPaneFilePath: String?,
    onOpenInMain: (String) -> Unit,
    onOpenInSplit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    val focusRequester = remember { FocusRequester() }
    var query by remember { mutableStateOf("") }
    var selectedIndex by remember { mutableIntStateOf(0) }

    val filtered = remember(files, query) {
        val needle = query.trim()
        if (needle.isEmpty()) {
            files
        } else {
            files.filter {
                it.relativePath.contains(needle, ignoreCase = true) ||
                    it.name.contains(needle, ignoreCase = true)
            }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(filtered.size) {
        if (selectedIndex !in filtered.indices) selectedIndex = 0
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.surfaceElevated,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .border(1.dp, palette.divider, RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "快速切換章節／設定檔",
                        color = palette.inkPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Enter 主稿 · Shift+Enter 分割",
                        color = palette.inkSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.canvasBackground)
                        .border(0.8.dp, palette.accent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 9.dp),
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
                                text = "輸入章節或設定檔名稱…",
                                color = palette.inkSecondary.copy(alpha = 0.65f),
                                fontSize = 13.sp
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = {
                                query = it
                                selectedIndex = 0
                            },
                            singleLine = true,
                            textStyle = TextStyle(color = palette.inkPrimary, fontSize = 13.sp),
                            cursorBrush = SolidColor(palette.cursorColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .onPreviewKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyDown) {
                                        when (event.key) {
                                            Key.Escape -> {
                                                onDismiss()
                                                true
                                            }
                                            Key.DirectionDown -> {
                                                if (filtered.isNotEmpty()) {
                                                    selectedIndex = (selectedIndex + 1) % filtered.size
                                                }
                                                true
                                            }
                                            Key.DirectionUp -> {
                                                if (filtered.isNotEmpty()) {
                                                    selectedIndex = (selectedIndex - 1 + filtered.size) % filtered.size
                                                }
                                                true
                                            }
                                            Key.Enter, Key.NumPadEnter -> {
                                                val chosen = filtered.getOrNull(selectedIndex)
                                                if (chosen != null) {
                                                    onDismiss()
                                                    if (event.isShiftPressed) {
                                                        onOpenInSplit(chosen.relativePath)
                                                    } else {
                                                        onOpenInMain(chosen.relativePath)
                                                    }
                                                }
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
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (filtered.isEmpty()) {
                    Text(
                        text = "找不到符合的檔案",
                        color = palette.inkSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(filtered, key = { _, node -> node.relativePath }) { idx, node ->
                            val isSelected = idx == selectedIndex
                            val isLore = NovelLoreTransferHelper.isLorePath(node.relativePath)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) palette.accentSoft else palette.canvasBackground.copy(alpha = 0.55f))
                                    .border(
                                        width = if (isSelected) 1.dp else 0.5.dp,
                                        color = if (isSelected) palette.accent else palette.divider,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        onDismiss()
                                        onOpenInMain(node.relativePath)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = if (isLore) palette.accent else palette.inkSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = node.name.removeSuffix(".md"),
                                        color = palette.inkPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val folder = node.relativePath.substringBeforeLast('/', "")
                                    if (folder.isNotEmpty()) {
                                        Text(
                                            text = folder,
                                            color = palette.inkSecondary,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (node.relativePath == activeFilePath) {
                                    Text(
                                        text = "主稿",
                                        color = palette.accent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(end = 6.dp)
                                    )
                                }
                                if (node.relativePath == splitPaneFilePath) {
                                    Text(
                                        text = "分割",
                                        color = palette.accent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(end = 6.dp)
                                    )
                                }
                                Text(
                                    text = "開在分割",
                                    color = palette.inkSecondary,
                                    fontSize = 10.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(palette.toolbarBackground)
                                        .clickable {
                                            onDismiss()
                                            onOpenInSplit(node.relativePath)
                                        }
                                        .padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Daily writing statistics, streak, goal configurator, and 7-day bar chart dialog (`Ctrl+Shift+W`).
 */
@Composable
fun DailyWordStatsDialog(
    summary: DailyWritingSummary,
    currentChapterWords: Int,
    onUpdateDailyGoal: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    var customGoalInput by remember(summary.dailyGoal) { mutableStateOf(summary.dailyGoal.toString()) }
    val todayDisplay = if (summary.todayNetWords > 0) summary.todayNetWords else summary.todayGrossAdded
    val progressPct = (summary.goalProgressFraction * 100f).toInt()
    val maxBarWords = remember(summary.last7Days, summary.dailyGoal) {
        maxOf(
            summary.dailyGoal,
            summary.last7Days.maxOfOrNull { maxOf(it.netWordsDelta, it.grossWordsAdded) } ?: 0,
            100
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "今日字數統計",
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "關閉",
                        tint = palette.inkSecondary
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.canvasBackground,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.8.dp, palette.divider, RoundedCornerShape(10.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "今日淨增 $todayDisplay 字",
                                    color = palette.accent,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "累計新增 ${summary.todayGrossAdded} 字 · 當前章節 $currentChapterWords 字",
                                    color = palette.inkSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.accentSoft)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "連續 ${summary.streakDays} 天",
                                    color = palette.accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { summary.goalProgressFraction },
                            color = palette.accent,
                            trackColor = palette.divider,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )

                        Text(
                            text = if (summary.goalReached) {
                                "✓ 已達成今日 ${summary.dailyGoal} 字目標（$progressPct%）"
                            } else {
                                "距離今日 ${summary.dailyGoal} 字目標還差 ${(summary.dailyGoal - todayDisplay).coerceAtLeast(0)} 字（$progressPct%）"
                            },
                            color = palette.inkSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                // Last 7 days mini bar chart
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "近 7 日碼字紀錄",
                        color = palette.inkPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.canvasBackground)
                            .border(0.6.dp, palette.divider, RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        summary.last7Days.forEach { rec ->
                            val words = maxOf(rec.netWordsDelta, 0).let { if (it > 0) it else rec.grossWordsAdded }
                            val ratio = (words.toFloat() / maxBarWords.toFloat()).coerceIn(0f, 1f)
                            val isToday = rec.dateKey == summary.todayDateKey
                            val dayLabel = rec.dateKey.takeLast(5) // MM-dd
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (words > 0) "$words" else "",
                                    color = if (isToday) palette.accent else palette.inkSecondary,
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Box(
                                    modifier = Modifier
                                        .width(16.dp)
                                        .height((44f * ratio).coerceAtLeast(3f).dp)
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(
                                            if (isToday) palette.accent
                                            else if (words >= summary.dailyGoal) palette.accent.copy(alpha = 0.7f)
                                            else palette.inkSecondary.copy(alpha = 0.38f)
                                        )
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (isToday) "今日" else dayLabel,
                                    color = if (isToday) palette.accent else palette.inkSecondary,
                                    fontSize = 9.sp,
                                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Daily goal selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "每日寫作目標",
                        color = palette.inkPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DailyWordCountTracker.PRESET_DAILY_GOALS.forEach { preset ->
                            FilterChip(
                                selected = summary.dailyGoal == preset,
                                onClick = {
                                    customGoalInput = preset.toString()
                                    onUpdateDailyGoal(preset)
                                },
                                label = { Text("${preset}字", fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customGoalInput,
                            onValueChange = { raw ->
                                customGoalInput = raw.filter { it.isDigit() }.take(5)
                            },
                            label = { Text("自訂字數") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                customGoalInput.toIntOrNull()?.let { goal ->
                                    onUpdateDailyGoal(goal)
                                }
                            }
                        ) {
                            Text("套用", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("完成", fontWeight = FontWeight.Bold)
            }
        }
    )
}
