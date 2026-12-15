package com.typehush.writer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.typehush.writer.data.model.ConflictResolution
import com.typehush.writer.data.model.SyncConflict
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
    var selectedTab by remember { mutableIntStateOf(0) }
    val dateFormat = remember { SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("偵測到 WebDAV 同步衝突", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(
                    text = conflict.relativePath,
                    fontSize = 12.sp,
                    color = palette.inkSecondary
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "本地與雲端版本均在上次同步後發生變更，請選擇保留方式：",
                    fontSize = 13.sp,
                    color = palette.inkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))

                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("本地 (${conflict.localContent.length}字)", fontSize = 12.sp) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("雲端 (${conflict.remoteContent.length}字)", fontSize = 12.sp) }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                val timeLabel = if (selectedTab == 0) {
                    "修改時間：${dateFormat.format(Date(conflict.localLastModified))}"
                } else {
                    if (conflict.remoteLastModified > 0L) {
                        "雲端時間：${dateFormat.format(Date(conflict.remoteLastModified))}"
                    } else {
                        "雲端版本"
                    }
                }
                Text(text = timeLabel, fontSize = 11.sp, color = palette.inkSecondary)
                Spacer(modifier = Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 100.dp, max = 220.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surfaceElevated)
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(
                        text = if (selectedTab == 0) conflict.localContent else conflict.remoteContent,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = palette.inkPrimary
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = { onResolve(ConflictResolution.KEEP_BOTH) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("保留兩者（本地另存衝突副本，最安全）")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onResolve(ConflictResolution.KEEP_LOCAL) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("保留本地", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { onResolve(ConflictResolution.USE_REMOTE) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("使用雲端", fontSize = 12.sp)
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
