package com.typehush.writer.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.ImportExport
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.typehush.writer.data.model.EditorSettings
import com.typehush.writer.data.model.NovelNode
import com.typehush.writer.domain.LoreCategory
import com.typehush.writer.domain.LoreExportFormat
import com.typehush.writer.domain.LoreImportMode
import com.typehush.writer.domain.NovelTextStats
import com.typehush.writer.ui.theme.LocalTypeHushPalette
import com.typehush.writer.ui.theme.toComposeFontFamily

/**
 * Pomera DM250-style Split-Screen Reference & Lore Editor Pane.
 * Allows side-by-side (landscape) or top/bottom (portrait) editing of Character Profiles,
 * Outlines, Worldbuilding, Foreshadowing, or any existing chapter, with direct Export/Import
 * support for external AI novel organization.
 */
@Composable
fun SplitReferencePane(
    filePath: String?,
    textFieldValue: TextFieldValue,
    stats: NovelTextStats,
    hasUnsavedChanges: Boolean,
    allFiles: List<NovelNode>,
    editorSettings: EditorSettings,
    focusRequestToken: Int,
    onValueChange: (TextFieldValue) -> Unit,
    onSelectLoreCategory: (LoreCategory) -> Unit,
    onSelectAnyFile: (String) -> Unit,
    onOpenExportImport: () -> Unit,
    onSwitchFocusToMain: () -> Unit,
    onOpenCommandPalette: () -> Unit,
    onCloseSplitScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTypeHushPalette.current
    val focusRequester = remember { FocusRequester() }
    var isFocused by remember { mutableStateOf(false) }
    var showFileDropdown by remember { mutableStateOf(false) }

    LaunchedEffect(focusRequestToken) {
        if (focusRequestToken > 0) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val activeCategory = LoreCategory.entries.firstOrNull { it.relativePath == filePath }
    val displayTitle = activeCategory?.title
        ?: filePath?.substringAfterLast('/')?.removeSuffix(".md")
        ?: "人物設定"

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.surfaceElevated.copy(alpha = 0.72f))
    ) {
        // Compact header bar with Lore tabs + File picker + Export/Import + Close
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.toolbarBackground)
                .padding(horizontal = 8.dp, vertical = 5.dp),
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
                LoreCategory.entries.forEach { cat ->
                    val selected = cat == activeCategory
                    Text(
                        text = cat.shortLabel,
                        color = if (selected) palette.accent else palette.inkSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) palette.accentSoft else palette.surfaceElevated)
                            .border(
                                width = if (selected) 1.dp else 0.5.dp,
                                color = if (selected) palette.accent.copy(alpha = 0.6f) else palette.divider,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clickable { onSelectLoreCategory(cat) }
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }

                Box {
                    Text(
                        text = if (activeCategory == null) "📄 $displayTitle ▾" else "其他檔 ▾",
                        color = if (activeCategory == null) palette.accent else palette.inkSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.surfaceElevated)
                            .border(0.5.dp, palette.divider, RoundedCornerShape(6.dp))
                            .clickable { showFileDropdown = true }
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                    DropdownMenu(
                        expanded = showFileDropdown,
                        onDismissRequest = { showFileDropdown = false }
                    ) {
                        if (allFiles.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("尚無其他檔案", fontSize = 12.sp) },
                                onClick = { showFileDropdown = false }
                            )
                        } else {
                            allFiles.forEach { node ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = node.relativePath.removeSuffix(".md"),
                                            fontSize = 12.sp,
                                            fontWeight = if (node.relativePath == filePath) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        showFileDropdown = false
                                        onSelectAnyFile(node.relativePath)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Export / Import for external AI organization
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.accentSoft)
                    .border(0.6.dp, palette.accent.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .clickable(onClick = onOpenExportImport)
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ImportExport,
                    contentDescription = "匯入／匯出設定與 AI 整理包",
                    tint = palette.accent,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "匯入/匯出",
                    color = palette.accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            IconButton(
                onClick = onCloseSplitScreen,
                modifier = Modifier.size(26.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "關閉分割畫面",
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Subtle focus & status strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isFocused) palette.accentSoft else palette.surfaceElevated)
                .padding(horizontal = 10.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$displayTitle · ${stats.novelWordCount} 字${if (hasUnsavedChanges) " · 儲存中…" else ""}",
                color = if (isFocused) palette.accent else palette.inkSecondary,
                fontSize = 10.sp,
                fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Alt+W 切回主稿",
                color = palette.inkSecondary.copy(alpha = 0.75f),
                fontSize = 10.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onSwitchFocusToMain)
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }

        HorizontalDivider(
            color = if (isFocused) palette.accent.copy(alpha = 0.6f) else palette.divider,
            thickness = if (isFocused) 1.dp else 0.6.dp
        )

        // Editable Markdown body for character sheets / outlines / secondary chapter
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (textFieldValue.text.isEmpty()) {
                Text(
                    text = "在此記錄人物設定、世界觀或劇情大綱…\n點擊右上「匯入/匯出」可打包全書交給外部 AI 整理，再一鍵匯回。",
                    color = palette.inkSecondary.copy(alpha = 0.55f),
                    fontSize = (editorSettings.fontSizeSp - 3f).coerceAtLeast(13f).sp,
                    lineHeight = ((editorSettings.fontSizeSp - 3f).coerceAtLeast(13f) * 1.6f).sp
                )
            }
            BasicTextField(
                value = textFieldValue,
                onValueChange = onValueChange,
                textStyle = TextStyle(
                    color = palette.inkPrimary,
                    fontFamily = editorSettings.fontFamily.toComposeFontFamily(),
                    fontSize = (editorSettings.fontSizeSp - 3f).coerceAtLeast(13f).sp,
                    lineHeight = ((editorSettings.fontSizeSp - 3f).coerceAtLeast(13f) * 1.6f).sp
                ),
                cursorBrush = SolidColor(palette.cursorColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { isFocused = it.isFocused }
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown) {
                            when {
                                (event.isAltPressed && !event.isCtrlPressed && event.key == Key.W) ||
                                    (event.isCtrlPressed && event.isShiftPressed && event.key == Key.Backslash) -> {
                                    onSwitchFocusToMain()
                                    true
                                }
                                (event.isCtrlPressed && !event.isAltPressed && !event.isShiftPressed && event.key == Key.K) ||
                                    (event.isAltPressed && !event.isCtrlPressed && event.key == Key.M) ||
                                    (!event.isCtrlPressed && !event.isAltPressed && event.key == Key.F1) -> {
                                    onOpenCommandPalette()
                                    true
                                }
                                (event.isCtrlPressed && !event.isAltPressed && !event.isShiftPressed && event.key == Key.Backslash) ||
                                    (event.isAltPressed && !event.isCtrlPressed && event.key == Key.V) -> {
                                    onCloseSplitScreen()
                                    true
                                }
                                event.isCtrlPressed && event.isShiftPressed && event.key == Key.E -> {
                                    onOpenExportImport()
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
}

/**
 * Dialog for exporting novel lore sheets / Full Novel AI Organizer bundles and importing
 * Markdown, plain text, or TypeHush JSON lore files from storage or clipboard.
 */
@Composable
fun NovelLoreTransferDialog(
    onExportToFile: (LoreExportFormat) -> Unit,
    onCopyExportToClipboard: (LoreExportFormat) -> Unit,
    onImportFromFile: (LoreImportMode) -> Unit,
    onImportFromClipboard: (LoreImportMode) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    var importMode by remember { mutableStateOf(LoreImportMode.OVERWRITE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "設定集與全書 AI 整理匯入／匯出",
                    fontSize = 16.sp,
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
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "匯出給外部 AI（ChatGPT / Claude / Gemini）整理或備份",
                    color = palette.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )

                LoreExportFormat.entries.forEach { format ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.canvasBackground,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.8.dp, palette.divider, RoundedCornerShape(10.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = format.displayName,
                                color = palette.inkPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = format.description,
                                color = palette.inkSecondary,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onExportToFile(format) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SaveAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("匯出檔案", fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = { onCopyExportToClipboard(format) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("複製全文", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.divider)

                Text(
                    text = "匯入設定檔或外部 AI 整理結果",
                    color = palette.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "支援自動識別 TypeHush JSON 封包、含 `<!-- TYPEHUSH_LORE: ... -->` 分段標記的多份設定，以及任意 `.md` / `.txt` 文字檔。",
                    color = palette.inkSecondary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LoreImportMode.entries.forEach { mode ->
                        FilterChip(
                            selected = importMode == mode,
                            onClick = { importMode = mode },
                            label = { Text(mode.displayName, fontSize = 11.sp) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onImportFromFile(importMode) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("選取檔案匯入", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { onImportFromClipboard(importMode) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("從剪貼簿匯入", fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("關閉")
            }
        }
    )
}
