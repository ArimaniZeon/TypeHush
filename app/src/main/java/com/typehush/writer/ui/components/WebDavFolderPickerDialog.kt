package com.typehush.writer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.typehush.writer.ui.theme.LocalTypeHushPalette

data class WebDavFolderBrowserState(
    val isOpen: Boolean = false,
    val currentPath: String = "/",
    val folders: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val isCreatingFolder: Boolean = false,
    val error: String? = null
)

@Composable
fun WebDavFolderPickerDialog(
    browserState: WebDavFolderBrowserState,
    requireSpecificFolder: Boolean,
    onNavigateTo: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onRefresh: () -> Unit,
    onCreateSubfolder: (String) -> Unit,
    onSelectCurrentFolder: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    var showCreateDialog by remember { mutableStateOf(false) }

    val normalizedPath = browserState.currentPath.trim().trim('/').let { if (it.isEmpty()) "/" else "/$it" }
    val isAtRoot = normalizedPath == "/"
    val canConfirm = !browserState.isLoading && (!requireSpecificFolder || !isAtRoot)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "瀏覽並選擇雲端資料夾",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "目前位置：$normalizedPath",
                    fontSize = 12.sp,
                    color = palette.accent,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Navigation & action toolbar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        enabled = !isAtRoot && !browserState.isLoading,
                        onClick = onNavigateUp
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "上一層",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("上一層", fontSize = 13.sp)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            enabled = !browserState.isLoading && !browserState.isCreatingFolder,
                            onClick = { showCreateDialog = true }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CreateNewFolder,
                                contentDescription = "在此新建資料夾",
                                tint = palette.accent
                            )
                        }
                        IconButton(
                            enabled = !browserState.isLoading,
                            onClick = onRefresh
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "重新整理",
                                tint = palette.inkSecondary
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.divider)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 260.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.surfaceElevated)
                        .border(0.8.dp, palette.divider, RoundedCornerShape(10.dp))
                ) {
                    when {
                        browserState.isLoading || browserState.isCreatingFolder -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp)
                                    .align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.5.dp,
                                    color = palette.accent
                                )
                                Text(
                                    text = if (browserState.isCreatingFolder) "正在建立資料夾…" else "正在讀取雲端目錄…",
                                    fontSize = 12.sp,
                                    color = palette.inkSecondary
                                )
                            }
                        }

                        !browserState.error.isNullOrBlank() -> {
                            Text(
                                text = browserState.error,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = palette.inkPrimary,
                                modifier = Modifier
                                    .padding(14.dp)
                                    .align(Alignment.Center)
                            )
                        }

                        browserState.folders.isEmpty() -> {
                            Text(
                                text = "此目錄下沒有子資料夾。\n您可以直接選定此資料夾，或點擊上方「新建資料夾」建立專屬小說目錄。",
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = palette.inkSecondary,
                                modifier = Modifier
                                    .padding(14.dp)
                                    .align(Alignment.Center)
                            )
                        }

                        else -> {
                            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                                items(browserState.folders, key = { it }) { folderName ->
                                    val childPath = if (isAtRoot) "/$folderName" else "$normalizedPath/$folderName"
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onNavigateTo(childPath) }
                                            .padding(horizontal = 12.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Folder,
                                            contentDescription = null,
                                            tint = palette.accent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = folderName,
                                            fontSize = 14.sp,
                                            color = palette.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = "進入資料夾",
                                            tint = palette.inkSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    HorizontalDivider(
                                        color = palette.divider.copy(alpha = 0.5f),
                                        thickness = 0.5.dp
                                    )
                                }
                            }
                        }
                    }
                }

                if (requireSpecificFolder && isAtRoot) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = palette.accentSoft,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "已開啟「僅同步指定資料夾」保護：請點擊進入下方子資料夾（或建立新資料夾）後再選定，避免同步整個雲端硬碟。",
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = palette.inkPrimary,
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                }

                Button(
                    enabled = canConfirm,
                    onClick = { onSelectCurrentFolder(normalizedPath) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isAtRoot && requireSpecificFolder) {
                            "請先進入指定子資料夾"
                        } else {
                            "選定此資料夾（$normalizedPath）"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )

    if (showCreateDialog) {
        var newFolderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("在雲端新建資料夾", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "父目錄：$normalizedPath",
                        fontSize = 12.sp,
                        color = palette.inkSecondary
                    )
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = { newFolderName = it },
                        label = { Text("資料夾名稱（例：TypeHush 或 我的小說）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = newFolderName.isNotBlank(),
                    onClick = {
                        val trimmed = newFolderName.trim()
                        showCreateDialog = false
                        onCreateSubfolder(trimmed)
                    }
                ) {
                    Text("建立", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("取消")
                }
            }
        )
    }
}
