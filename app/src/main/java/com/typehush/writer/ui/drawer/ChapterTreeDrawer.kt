package com.typehush.writer.ui.drawer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import com.typehush.writer.data.model.NovelNode
import com.typehush.writer.data.model.SyncState
import com.typehush.writer.ui.theme.LocalTypeHushPalette

private data class FlattenedTreeItem(
    val node: NovelNode,
    val depth: Int
)

@Composable
fun ChapterTreeDrawer(
    tree: List<NovelNode>,
    activeFilePath: String?,
    webDavEnabled: Boolean,
    isSyncing: Boolean,
    lastSyncLabel: String?,
    onSelectFile: (String) -> Unit,
    onCreateChapter: (folderPath: String?, title: String) -> Unit,
    onCreateFolder: (parentPath: String?, name: String) -> Unit,
    onRenameNode: (relativePath: String, newName: String) -> Unit,
    onDeleteNode: (relativePath: String) -> Unit,
    onSyncNow: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    val expandedFolders = remember { mutableStateMapOf<String, Boolean>() }

    var showNewChapterDialogFor by remember { mutableStateOf<String?>(null) }
    var isNewChapterRoot by remember { mutableStateOf(false) }
    var showNewFolderDialogFor by remember { mutableStateOf<String?>(null) }
    var isNewFolderRoot by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<NovelNode?>(null) }
    var deleteTarget by remember { mutableStateOf<NovelNode?>(null) }

    val flattened = remember(tree, expandedFolders.toMap()) {
        val list = mutableListOf<FlattenedTreeItem>()
        fun walk(nodes: List<NovelNode>, depth: Int) {
            for (node in nodes) {
                list.add(FlattenedTreeItem(node, depth))
                if (node.isDirectory) {
                    val expanded = expandedFolders[node.relativePath] ?: true
                    if (expanded) {
                        walk(node.children, depth + 1)
                    }
                }
            }
        }
        walk(tree, 0)
        list
    }

    ModalDrawerSheet(
        drawerContainerColor = palette.surfaceElevated,
        drawerContentColor = palette.inkPrimary,
        modifier = Modifier.width(310.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
        ) {
            // Drawer Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TypeHush · 書庫",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = when {
                            isSyncing -> "正在同步 WebDAV……"
                            !webDavEnabled -> "本地離線模式"
                            lastSyncLabel != null -> "上次同步：$lastSyncLabel"
                            else -> "WebDAV 已啟用"
                        },
                        fontSize = 12.sp,
                        color = palette.inkSecondary
                    )
                }

                IconButton(onClick = {
                    isNewFolderRoot = true
                    showNewFolderDialogFor = ""
                }) {
                    Icon(
                        imageVector = Icons.Rounded.CreateNewFolder,
                        contentDescription = "新增書目資料夾",
                        tint = palette.inkPrimary
                    )
                }

                IconButton(onClick = {
                    isNewChapterRoot = true
                    showNewChapterDialogFor = ""
                }) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "新增章節",
                        tint = palette.accent
                    )
                }
            }

            HorizontalDivider(color = palette.divider)

            // File Tree List
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
            ) {
                if (flattened.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "尚無章節，點擊右上角「+」開始創作",
                                color = palette.inkSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }
                } else {
                    items(flattened, key = { it.node.relativePath }) { item ->
                        TreeNodeRow(
                            node = item.node,
                            depth = item.depth,
                            isSelected = !item.node.isDirectory && item.node.relativePath == activeFilePath,
                            isExpanded = expandedFolders[item.node.relativePath] ?: true,
                            onClick = {
                                if (item.node.isDirectory) {
                                    val cur = expandedFolders[item.node.relativePath] ?: true
                                    expandedFolders[item.node.relativePath] = !cur
                                } else {
                                    onSelectFile(item.node.relativePath)
                                }
                            },
                            onNewChapterInside = {
                                isNewChapterRoot = false
                                showNewChapterDialogFor = item.node.relativePath
                            },
                            onNewFolderInside = {
                                isNewFolderRoot = false
                                showNewFolderDialogFor = item.node.relativePath
                            },
                            onRename = { renameTarget = item.node },
                            onDelete = { deleteTarget = item.node }
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.divider)

            // Footer Actions (Sync & Settings)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accentSoft)
                        .clickable(enabled = !isSyncing, onClick = onSyncNow)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = palette.accent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = "同步 WebDAV",
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = if (webDavEnabled) "立即同步" else "配置 WebDAV",
                        color = palette.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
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
        }
    }

    // Dialog: New Chapter
    if (showNewChapterDialogFor != null) {
        val folderPath = if (isNewChapterRoot) null else showNewChapterDialogFor
        NameInputDialog(
            title = "新增章節 (.md)",
            label = "章節名稱（例：第二章_夜探古閣）",
            initialValue = "",
            confirmText = "建立",
            onDismiss = { showNewChapterDialogFor = null },
            onConfirm = { name ->
                onCreateChapter(folderPath, name)
                showNewChapterDialogFor = null
            }
        )
    }

    // Dialog: New Folder / Book
    if (showNewFolderDialogFor != null) {
        val parentPath = if (isNewFolderRoot) null else showNewFolderDialogFor
        NameInputDialog(
            title = "新增書籍／資料夾",
            label = "資料夾名稱",
            initialValue = "",
            confirmText = "建立",
            onDismiss = { showNewFolderDialogFor = null },
            onConfirm = { name ->
                onCreateFolder(parentPath, name)
                showNewFolderDialogFor = null
            }
        )
    }

    // Dialog: Rename
    renameTarget?.let { target ->
        NameInputDialog(
            title = if (target.isDirectory) "重新命名資料夾" else "重新命名章節",
            label = "新名稱",
            initialValue = target.name.removeSuffix(".md"),
            confirmText = "儲存",
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                onRenameNode(target.relativePath, newName)
                renameTarget = null
            }
        )
    }

    // Dialog: Delete Confirmation
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("確認刪除") },
            text = {
                Text(
                    if (target.isDirectory) {
                        "確定要刪除資料夾「${target.name}」及其內部所有章節嗎？此操作無法還原。"
                    } else {
                        "確定要刪除章節「${target.name}」嗎？此操作無法還原。"
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteNode(target.relativePath)
                        deleteTarget = null
                    }
                ) {
                    Text("刪除", color = palette.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun TreeNodeRow(
    node: NovelNode,
    depth: Int,
    isSelected: Boolean,
    isExpanded: Boolean,
    onClick: () -> Unit,
    onNewChapterInside: () -> Unit,
    onNewFolderInside: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) palette.accentSoft else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = (8 + depth * 16).dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (node.isDirectory) {
            Icon(
                imageVector = if (isExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                contentDescription = null,
                tint = palette.inkSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = if (isExpanded) Icons.Rounded.FolderOpen else Icons.Rounded.Folder,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(18.dp)
            )
        } else {
            Spacer(modifier = Modifier.width(12.dp))
            Icon(
                imageVector = Icons.Rounded.Description,
                contentDescription = null,
                tint = if (isSelected) palette.accent else palette.inkSecondary,
                modifier = Modifier.size(17.dp)
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = if (node.isDirectory) node.name else node.name.removeSuffix(".md"),
            color = if (isSelected) palette.accent else palette.inkPrimary,
            fontSize = 14.sp,
            fontWeight = if (isSelected || node.isDirectory) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (!node.isDirectory) {
            when (node.syncState) {
                SyncState.SYNCED -> Icon(
                    imageVector = Icons.Rounded.CloudDone,
                    contentDescription = "已同步",
                    tint = palette.inkSecondary.copy(alpha = 0.55f),
                    modifier = Modifier.size(14.dp)
                )
                SyncState.LOCAL_MODIFIED -> Icon(
                    imageVector = Icons.Rounded.CloudSync,
                    contentDescription = "本地已修改",
                    tint = palette.accent,
                    modifier = Modifier.size(14.dp)
                )
                else -> {}
            }
        }

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "更多操作",
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                if (node.isDirectory) {
                    DropdownMenuItem(
                        text = { Text("在此新增章節") },
                        leadingIcon = { Icon(Icons.Rounded.Add, null) },
                        onClick = {
                            menuExpanded = false
                            onNewChapterInside()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("在此新增子資料夾") },
                        leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null) },
                        onClick = {
                            menuExpanded = false
                            onNewFolderInside()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text("重新命名") },
                    leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, null) },
                    onClick = {
                        menuExpanded = false
                        onRename()
                    }
                )
                DropdownMenuItem(
                    text = { Text("刪除") },
                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    }
                )
            }
        }
    }
}

@Composable
private fun NameInputDialog(
    title: String,
    label: String,
    initialValue: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                enabled = value.isNotBlank(),
                onClick = { onConfirm(value.trim()) }
            ) {
                Text(confirmText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
