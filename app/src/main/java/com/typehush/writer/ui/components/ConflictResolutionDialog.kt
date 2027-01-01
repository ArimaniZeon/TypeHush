package com.typehush.writer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.typehush.writer.data.model.ConflictResolution
import com.typehush.writer.data.model.SyncConflict
import com.typehush.writer.domain.DiffDisplayLine
import com.typehush.writer.domain.DiffLineKind
import com.typehush.writer.domain.TextDiffHelper
import com.typehush.writer.ui.theme.LocalTypeHushPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ConflictResolutionDialog(
    conflict: SyncConflict,
    onResolve: (ConflictResolution) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    var selectedTab by remember(conflict.relativePath) { mutableIntStateOf(0) }
    val dateFormat = remember { SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()) }

    val diffSummary = remember(conflict.localContent, conflict.remoteContent) {
        TextDiffHelper.computeDiff(
            localText = conflict.localContent,
            remoteText = conflict.remoteContent,
            contextLines = 1
        )
    }

    // Theme-aware diff colors (high contrast on both light paper and OLED dark themes)
    val localRowBg = if (palette.isDark) Color(0xFF12301E) else Color(0xFFE6F6EC)
    val localHighlightBg = if (palette.isDark) Color(0xFF1E6B3A) else Color(0xFF9CE3B5)
    val localTagColor = if (palette.isDark) Color(0xFF6BE59B) else Color(0xFF137333)

    val remoteRowBg = if (palette.isDark) Color(0xFF34161A) else Color(0xFFFDEAEA)
    val remoteHighlightBg = if (palette.isDark) Color(0xFF7D2530) else Color(0xFFF7B2B7)
    val remoteTagColor = if (palette.isDark) Color(0xFFFF8A95) else Color(0xFFC5221F)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("偵測到雲端版本差異", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(
                    text = conflict.relativePath,
                    fontSize = 12.sp,
                    color = palette.inkSecondary
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                val charDelta = conflict.localContent.length - conflict.remoteContent.length
                val deltaText = when {
                    charDelta > 0 -> "本地多 $charDelta 字"
                    charDelta < 0 -> "雲端多 ${-charDelta} 字"
                    else -> "總字數相同"
                }
                Text(
                    text = "已自動標出 ${diffSummary.changedLineCount} 處差異（$deltaText），無須手動翻找：",
                    fontSize = 12.sp,
                    color = palette.inkSecondary
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Legend + timestamps
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(localHighlightBg)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text("＋本地", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = localTagColor)
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${conflict.localContent.length}字",
                            fontSize = 11.sp,
                            color = palette.inkSecondary
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(remoteHighlightBg)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text("－雲端", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = remoteTagColor)
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${conflict.remoteContent.length}字",
                            fontSize = 11.sp,
                            color = palette.inkSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("差異高亮", fontSize = 12.sp, maxLines = 1) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("本地全文", fontSize = 12.sp, maxLines = 1) }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("雲端全文", fontSize = 12.sp, maxLines = 1) }
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                val timeLabel = when (selectedTab) {
                    0 -> buildString {
                        append("本地：${dateFormat.format(Date(conflict.localLastModified))}")
                        if (conflict.remoteLastModified > 0L) {
                            append(" · 雲端：${dateFormat.format(Date(conflict.remoteLastModified))}")
                        }
                    }
                    1 -> "本地修改時間：${dateFormat.format(Date(conflict.localLastModified))}"
                    else -> if (conflict.remoteLastModified > 0L) {
                        "雲端修改時間：${dateFormat.format(Date(conflict.remoteLastModified))}"
                    } else {
                        "雲端版本"
                    }
                }
                Text(text = timeLabel, fontSize = 11.sp, color = palette.inkSecondary)
                Spacer(modifier = Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 260.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surfaceElevated)
                        .border(0.8.dp, palette.divider, RoundedCornerShape(8.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(8.dp)
                ) {
                    when (selectedTab) {
                        0 -> {
                            if (diffSummary.isIdentical) {
                                Text(
                                    text = "兩邊文字內容完全一致。",
                                    fontSize = 13.sp,
                                    color = palette.inkSecondary
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    diffSummary.hunks.forEachIndexed { hunkIdx, hunk ->
                                        if (hunk.skippedBeforeCount > 0) {
                                            if (hunkIdx > 0) {
                                                HorizontalDivider(
                                                    color = palette.divider.copy(alpha = 0.6f),
                                                    modifier = Modifier.padding(vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                text = "⋯ 略過 ${hunk.skippedBeforeCount} 行相同內容 ⋯",
                                                fontSize = 11.sp,
                                                color = palette.inkSecondary.copy(alpha = 0.75f),
                                                modifier = Modifier.padding(vertical = 2.dp)
                                            )
                                        }
                                        hunk.lines.forEach { diffLine ->
                                            DiffLineRow(
                                                line = diffLine,
                                                localRowBg = localRowBg,
                                                localHighlightBg = localHighlightBg,
                                                localTagColor = localTagColor,
                                                remoteRowBg = remoteRowBg,
                                                remoteHighlightBg = remoteHighlightBg,
                                                remoteTagColor = remoteTagColor,
                                                inkPrimary = palette.inkPrimary,
                                                inkSecondary = palette.inkSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        1 -> Text(
                            text = conflict.localContent,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = palette.inkPrimary
                        )

                        else -> Text(
                            text = conflict.remoteContent,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = palette.inkPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = { onResolve(ConflictResolution.KEEP_LOCAL) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("優先使用本地覆蓋雲端（推薦）")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onResolve(ConflictResolution.USE_REMOTE) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("套用雲端版本", fontSize = 12.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onResolve(ConflictResolution.KEEP_BOTH) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("保留兩者副本", fontSize = 12.sp, maxLines = 1)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("稍後處理")
            }
        }
    )
}

@Composable
private fun DiffLineRow(
    line: DiffDisplayLine,
    localRowBg: Color,
    localHighlightBg: Color,
    localTagColor: Color,
    remoteRowBg: Color,
    remoteHighlightBg: Color,
    remoteTagColor: Color,
    inkPrimary: Color,
    inkSecondary: Color
) {
    val rowBg = when (line.kind) {
        DiffLineKind.LOCAL_ADDED -> localRowBg
        DiffLineKind.REMOTE_REMOVED -> remoteRowBg
        DiffLineKind.CONTEXT -> Color.Transparent
    }
    val prefixLabel = when (line.kind) {
        DiffLineKind.LOCAL_ADDED -> "本+"
        DiffLineKind.REMOTE_REMOVED -> "雲-"
        DiffLineKind.CONTEXT -> "  "
    }
    val prefixColor = when (line.kind) {
        DiffLineKind.LOCAL_ADDED -> localTagColor
        DiffLineKind.REMOTE_REMOVED -> remoteTagColor
        DiffLineKind.CONTEXT -> inkSecondary.copy(alpha = 0.6f)
    }

    val annotated = buildAnnotatedString {
        line.segments.forEach { seg ->
            val display = seg.text.ifEmpty { if (seg.isChanged) "（空行）" else "" }
            if (seg.isChanged) {
                val style = when (line.kind) {
                    DiffLineKind.LOCAL_ADDED -> SpanStyle(
                        background = localHighlightBg,
                        color = inkPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    DiffLineKind.REMOTE_REMOVED -> SpanStyle(
                        background = remoteHighlightBg,
                        color = inkPrimary,
                        textDecoration = TextDecoration.LineThrough
                    )
                    DiffLineKind.CONTEXT -> SpanStyle(color = inkSecondary)
                }
                withStyle(style) { append(display) }
            } else {
                withStyle(
                    SpanStyle(
                        color = if (line.kind == DiffLineKind.CONTEXT) inkSecondary else inkPrimary
                    )
                ) {
                    append(display)
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(rowBg)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "L${line.lineNumber}",
            fontSize = 10.sp,
            color = inkSecondary.copy(alpha = 0.7f),
            modifier = Modifier
                .width(30.dp)
                .padding(top = 2.dp)
        )
        Text(
            text = prefixLabel,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = prefixColor,
            modifier = Modifier
                .width(24.dp)
                .padding(top = 2.dp)
        )
        Text(
            text = annotated,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f)
        )
    }
}
