package com.typehush.writer.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.KeyboardHide
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.typehush.writer.ui.theme.LocalTypeHushPalette

sealed interface QuickToolbarAction {
    data object Undo : QuickToolbarAction
    data object Redo : QuickToolbarAction
    data class InsertPair(val prefix: String, val suffix: String) : QuickToolbarAction
    data class InsertText(val text: String) : QuickToolbarAction
    data class ToggleLinePrefix(val prefix: String) : QuickToolbarAction
    data object InsertIndentedParagraph : QuickToolbarAction
    data object InsertDenshoRuby : QuickToolbarAction
    data object InsertDenshoPageBreak : QuickToolbarAction
    data object InsertDenshoFootnote : QuickToolbarAction
    data class InsertDenshoPageNumber(val visible: Boolean) : QuickToolbarAction
    data object InsertDenshoLink : QuickToolbarAction
    data object InsertDenshoImage : QuickToolbarAction
    data object InsertDenshoTable : QuickToolbarAction
    data class MoveCursor(val delta: Int) : QuickToolbarAction
    data object OpenAi : QuickToolbarAction
    data object HideKeyboard : QuickToolbarAction
}

private enum class QuickToolbarTab(val label: String) {
    DENSHO_MD("電電MD"),
    PUNCTUATION("標點")
}

@Composable
fun QuickWritingToolbar(
    canUndo: Boolean,
    canRedo: Boolean,
    onAction: (QuickToolbarAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTypeHushPalette.current
    val scrollState = rememberScrollState()
    var activeTab by remember { mutableStateOf(QuickToolbarTab.DENSHO_MD) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.toolbarBackground)
    ) {
        HorizontalDivider(
            color = palette.divider,
            thickness = 0.8.dp,
            modifier = Modifier.align(Alignment.TopCenter)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .horizontalScroll(scrollState)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ToolbarIconChip(
                icon = Icons.AutoMirrored.Rounded.Undo,
                contentDescription = "撤銷",
                enabled = canUndo,
                onClick = { onAction(QuickToolbarAction.Undo) }
            )
            ToolbarIconChip(
                icon = Icons.AutoMirrored.Rounded.Redo,
                contentDescription = "重做",
                enabled = canRedo,
                onClick = { onAction(QuickToolbarAction.Redo) }
            )

            ToolbarDivider()

            // Quick switch between Denshochan Markdown (電電MD) and Chinese novel punctuation (標點)
            QuickToolbarTab.entries.forEach { tab ->
                val selected = activeTab == tab
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) palette.accentSoft else palette.surfaceElevated)
                        .border(
                            width = if (selected) 1.dp else 0.5.dp,
                            color = if (selected) palette.accent else palette.divider,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { activeTab = tab }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        color = if (selected) palette.accent else palette.inkSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }

            ToolbarDivider()

            when (activeTab) {
                QuickToolbarTab.DENSHO_MD -> {
                    // Denshochan Converter Markdown (DDmd) quick input palette
                    ToolbarTextChip(label = "Ruby{}", highlight = true) {
                        onAction(QuickToolbarAction.InsertDenshoRuby)
                    }
                    ToolbarTextChip(label = "^縱中橫^") {
                        onAction(QuickToolbarAction.InsertPair("^", "^"))
                    }
                    ToolbarTextChip(label = "縮排") {
                        onAction(QuickToolbarAction.InsertIndentedParagraph)
                    }
                    ToolbarTextChip(label = "「」") {
                        onAction(QuickToolbarAction.InsertPair("「", "」"))
                    }
                    ToolbarTextChip(label = "H1") {
                        onAction(QuickToolbarAction.ToggleLinePrefix("# "))
                    }
                    ToolbarTextChip(label = "H2") {
                        onAction(QuickToolbarAction.ToggleLinePrefix("## "))
                    }
                    ToolbarTextChip(label = "H3") {
                        onAction(QuickToolbarAction.ToggleLinePrefix("### "))
                    }
                    ToolbarTextChip(label = "粗體**") {
                        onAction(QuickToolbarAction.InsertPair("**", "**"))
                    }
                    ToolbarTextChip(label = "斜體*") {
                        onAction(QuickToolbarAction.InsertPair("*", "*"))
                    }
                    ToolbarTextChip(label = "換頁===", highlight = true) {
                        onAction(QuickToolbarAction.InsertDenshoPageBreak)
                    }
                    ToolbarTextChip(label = "注釋[^]") {
                        onAction(QuickToolbarAction.InsertDenshoFootnote)
                    }
                    ToolbarTextChip(label = "引用>") {
                        onAction(QuickToolbarAction.ToggleLinePrefix("> "))
                    }
                    ToolbarTextChip(label = "列表-") {
                        onAction(QuickToolbarAction.ToggleLinePrefix("- "))
                    }
                    ToolbarTextChip(label = "編號1.") {
                        onAction(QuickToolbarAction.ToggleLinePrefix("1. "))
                    }
                    ToolbarTextChip(label = "圖片") {
                        onAction(QuickToolbarAction.InsertDenshoImage)
                    }
                    ToolbarTextChip(label = "連結") {
                        onAction(QuickToolbarAction.InsertDenshoLink)
                    }
                    ToolbarTextChip(label = "[%頁碼]") {
                        onAction(QuickToolbarAction.InsertDenshoPageNumber(visible = false))
                    }
                    ToolbarTextChip(label = "[%%顯頁]") {
                        onAction(QuickToolbarAction.InsertDenshoPageNumber(visible = true))
                    }
                    ToolbarTextChip(label = "定義:") {
                        onAction(QuickToolbarAction.ToggleLinePrefix(": "))
                    }
                    ToolbarTextChip(label = "`程式`") {
                        onAction(QuickToolbarAction.InsertPair("`", "`"))
                    }
                    ToolbarTextChip(label = "表格") {
                        onAction(QuickToolbarAction.InsertDenshoTable)
                    }
                    ToolbarTextChip(label = "水平線") {
                        onAction(QuickToolbarAction.InsertText("\n\n---\n\n"))
                    }
                }

                QuickToolbarTab.PUNCTUATION -> {
                    // Classic CJK novel punctuation & indentation
                    ToolbarTextChip(label = "縮排", highlight = true) {
                        onAction(QuickToolbarAction.InsertIndentedParagraph)
                    }
                    ToolbarTextChip(label = "「」") {
                        onAction(QuickToolbarAction.InsertPair("「", "」"))
                    }
                    ToolbarTextChip(label = "『』") {
                        onAction(QuickToolbarAction.InsertPair("『", "』"))
                    }
                    ToolbarTextChip(label = "《》") {
                        onAction(QuickToolbarAction.InsertPair("《", "》"))
                    }
                    ToolbarTextChip(label = "……") {
                        onAction(QuickToolbarAction.InsertText("……"))
                    }
                    ToolbarTextChip(label = "——") {
                        onAction(QuickToolbarAction.InsertText("——"))
                    }
                    ToolbarTextChip(label = "，") {
                        onAction(QuickToolbarAction.InsertText("，"))
                    }
                    ToolbarTextChip(label = "。") {
                        onAction(QuickToolbarAction.InsertText("。"))
                    }
                    ToolbarTextChip(label = "！") {
                        onAction(QuickToolbarAction.InsertText("！"))
                    }
                    ToolbarTextChip(label = "？") {
                        onAction(QuickToolbarAction.InsertText("？"))
                    }
                    ToolbarTextChip(label = "、") {
                        onAction(QuickToolbarAction.InsertText("、"))
                    }
                    ToolbarTextChip(label = "：") {
                        onAction(QuickToolbarAction.InsertText("："))
                    }
                    ToolbarTextChip(label = "；") {
                        onAction(QuickToolbarAction.InsertText("；"))
                    }
                    ToolbarTextChip(label = "（）") {
                        onAction(QuickToolbarAction.InsertPair("（", "）"))
                    }
                    ToolbarTextChip(label = "【】") {
                        onAction(QuickToolbarAction.InsertPair("【", "】"))
                    }
                }
            }

            ToolbarDivider()

            // Cursor nudge & AI / keyboard controls
            ToolbarIconChip(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = "游標左移",
                onClick = { onAction(QuickToolbarAction.MoveCursor(-1)) }
            )
            ToolbarIconChip(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "游標右移",
                onClick = { onAction(QuickToolbarAction.MoveCursor(1)) }
            )
            ToolbarIconChip(
                icon = Icons.Rounded.AutoAwesome,
                contentDescription = "AI 寫作助手",
                tintAccent = true,
                onClick = { onAction(QuickToolbarAction.OpenAi) }
            )
            ToolbarIconChip(
                icon = Icons.Rounded.KeyboardHide,
                contentDescription = "收起鍵盤",
                onClick = { onAction(QuickToolbarAction.HideKeyboard) }
            )
        }
    }
}

@Composable
private fun ToolbarTextChip(
    label: String,
    highlight: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (highlight) palette.accentSoft else palette.surfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (highlight) palette.accent else palette.inkPrimary,
            fontSize = 13.sp,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun ToolbarIconChip(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean = true,
    tintAccent: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    val tint = when {
        !enabled -> palette.inkSecondary.copy(alpha = 0.35f)
        tintAccent -> palette.accent
        else -> palette.inkPrimary
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (tintAccent) palette.accentSoft else palette.surfaceElevated)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ToolbarDivider() {
    val palette = LocalTypeHushPalette.current
    Box(
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .height(20.dp)
            .background(palette.divider)
            .padding(horizontal = 0.5.dp)
    )
}
