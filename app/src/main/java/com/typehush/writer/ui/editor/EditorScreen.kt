package com.typehush.writer.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.typehush.writer.data.model.EditorSettings
import com.typehush.writer.domain.NovelTextStats
import com.typehush.writer.ui.theme.LocalTypeHushPalette
import com.typehush.writer.ui.theme.toComposeFontFamily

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
    canUndo: Boolean,
    canRedo: Boolean,
    syncIndicator: TopSyncIndicator,
    statusMessage: String?,
    onValueChange: (TextFieldValue) -> Unit,
    onToolbarAction: (QuickToolbarAction) -> Unit,
    onOpenDrawer: () -> Unit,
    onCreateFirstChapter: (title: String) -> Unit,
    onOpenWebDavSettings: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onTogglePreview: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onTriggerSync: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTypeHushPalette.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scrollState = rememberScrollState()
    val fontFamily = editorSettings.fontFamily.toComposeFontFamily()
    val selectionColors = TextSelectionColors(
        handleColor = palette.accent,
        backgroundColor = palette.selectionBackground
    )
    var showCreateFirstChapterDialog by remember { mutableStateOf(false) }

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
                                "${stats.novelWordCount} 字 · 約 ${stats.estimatedReadMinutes} 分鐘"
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
                            contentDescription = "進入全屏專注模式",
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
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(
                            horizontal = editorSettings.horizontalPaddingDp.dp,
                            vertical = if (isFullscreen) 28.dp else 18.dp
                        )
                ) {
                    if (isPreviewMode) {
                        MarkdownNovelPreview(
                            markdown = textFieldValue.text,
                            editorSettings = editorSettings
                        )
                    } else {
                        CompositionLocalProvider(LocalTextSelectionColors provides selectionColors) {
                            BasicTextField(
                                value = textFieldValue,
                                onValueChange = onValueChange,
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = TextStyle(
                                    color = palette.inkPrimary,
                                    fontSize = editorSettings.fontSizeSp.sp,
                                    lineHeight = (editorSettings.fontSizeSp * editorSettings.lineHeightMultiplier).sp,
                                    fontFamily = fontFamily
                                ),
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

                        // Typewriter bottom breathing room so the active line stays comfortably mid-screen
                        Spacer(
                            modifier = Modifier.height(
                                if (editorSettings.typewriterMode) 360.dp else 120.dp
                            )
                        )
                    }
                }
            }

            // Ultra-minimal floating control pill shown ONLY in Fullscreen Focus Mode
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

        // Quick Writing Toolbar pinned cleanly above keyboard (hidden in Preview mode or empty workspace)
        if (hasActiveFile && !isPreviewMode) {
            QuickWritingToolbar(
                canUndo = canUndo,
                canRedo = canRedo,
                onAction = { action ->
                    if (action is QuickToolbarAction.HideKeyboard) {
                        keyboardController?.hide()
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
