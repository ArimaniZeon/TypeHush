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
import com.typehush.writer.ui.i18n.LocalAppStrings
import com.typehush.writer.ui.theme.LocalTypeHushPalette
import com.typehush.writer.ui.theme.toComposeFontFamily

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
    val strings = LocalAppStrings.current
    val focusRequester = remember { FocusRequester() }
    var isFocused by remember { mutableStateOf(false) }
    var showFileDropdown by remember { mutableStateOf(false) }

    LaunchedEffect(focusRequestToken) {
        if (focusRequestToken > 0) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val activeCategory = LoreCategory.entries.firstOrNull { it.relativePath == filePath }
    val displayTitle = activeCategory?.let { strings.loreCategoryShort(it) }
        ?: filePath?.substringAfterLast('/')?.removeSuffix(".md")
        ?: strings.loreCategoryShort(LoreCategory.CHARACTERS)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.surfaceElevated.copy(alpha = 0.72f))
    ) {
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
                        text = strings.loreCategoryShort(cat),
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
                        text = if (activeCategory == null) "📄 $displayTitle ▾" else strings.otherFileMenu,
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
                                text = { Text(strings.noOtherFiles, fontSize = 12.sp) },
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
                    contentDescription = strings.importExportBtn,
                    tint = palette.accent,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = strings.importExportBtn,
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
                    contentDescription = strings.close,
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isFocused) palette.accentSoft else palette.surfaceElevated)
                .padding(horizontal = 10.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$displayTitle · ${stats.novelWordCount} ${strings.wordsUnit}${if (hasUnsavedChanges) " · ${strings.savingEllipsis}" else ""}",
                color = if (isFocused) palette.accent else palette.inkSecondary,
                fontSize = 10.sp,
                fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = strings.switchToMainHint,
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

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (textFieldValue.text.isEmpty()) {
                Text(
                    text = strings.splitPlaceholder,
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

@Composable
fun NovelLoreTransferDialog(
    onExportToFile: (LoreExportFormat) -> Unit,
    onCopyExportToClipboard: (LoreExportFormat) -> Unit,
    onImportFromFile: (LoreImportMode) -> Unit,
    onImportFromClipboard: (LoreImportMode) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    val strings = LocalAppStrings.current
    var importMode by remember { mutableStateOf(LoreImportMode.OVERWRITE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.loreTransferTitle,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = strings.close,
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
                    text = strings.exportForAiHeading,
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
                                text = strings.loreExportName(format),
                                color = palette.inkPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = strings.loreExportDescription(format),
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
                                    Text(strings.exportFileBtn, fontSize = 12.sp)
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
                                    Text(strings.copyAllBtn, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.divider)

                Text(
                    text = strings.importHeading,
                    color = palette.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = strings.importFormatHint,
                    color = palette.inkSecondary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LoreImportMode.entries.forEach { mode ->
                        FilterChip(
                            selected = importMode == mode,
                            onClick = { importMode = mode },
                            label = { Text(strings.loreImportModeName(mode), fontSize = 11.sp) }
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
                        Text(strings.pickFileImportBtn, fontSize = 12.sp)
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
                        Text(strings.pasteClipboardImportBtn, fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.close)
            }
        }
    )
}
