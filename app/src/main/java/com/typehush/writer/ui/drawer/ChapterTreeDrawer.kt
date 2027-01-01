package com.typehush.writer.ui.drawer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.typehush.writer.data.model.LibrarySearchResult
import com.typehush.writer.data.model.NovelNode
import com.typehush.writer.data.model.SyncState
import com.typehush.writer.ui.i18n.LocalAppStrings
import com.typehush.writer.ui.theme.LocalTypeHushPalette

private data class FlattenedTreeItem(
    val node: NovelNode,
    val depth: Int
)

@Composable
fun ChapterTreeDrawer(
    tree: List<NovelNode>,
    activeFilePath: String?,
    collapsedFolderPaths: Set<String> = emptySet(),
    webDavEnabled: Boolean,
    syncPolicyLabel: String = "",
    pendingUploadCount: Int = 0,
    isSyncing: Boolean,
    lastSyncLabel: String?,
    searchQuery: String,
    searchResults: List<LibrarySearchResult>,
    isSearching: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSelectSearchMatch: (relativePath: String, matchStart: Int?, matchEnd: Int?) -> Unit,
    onSelectFile: (String) -> Unit,
    onToggleFolderCollapsed: (String) -> Unit = {},
    onCreateChapter: (folderPath: String?, title: String) -> Unit,
    onCreateFolder: (parentPath: String?, name: String) -> Unit,
    onRenameNode: (relativePath: String, newName: String) -> Unit,
    onDeleteNode: (relativePath: String) -> Unit,
    onSyncNow: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    val strings = LocalAppStrings.current

    var showNewChapterDialogFor by remember { mutableStateOf<String?>(null) }
    var isNewChapterRoot by remember { mutableStateOf(false) }
    var showNewFolderDialogFor by remember { mutableStateOf<String?>(null) }
    var isNewFolderRoot by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<NovelNode?>(null) }
    var deleteTarget by remember { mutableStateOf<NovelNode?>(null) }

    val flattened = remember(tree, collapsedFolderPaths) {
        val list = mutableListOf<FlattenedTreeItem>()
        fun walk(nodes: List<NovelNode>, depth: Int) {
            for (node in nodes) {
                list.add(FlattenedTreeItem(node, depth))
                if (node.isDirectory) {
                    val expanded = node.relativePath !in collapsedFolderPaths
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
                        text = strings.libraryTitle,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = when {
                            isSyncing -> "${strings.syncNowBtn}…"
                            !webDavEnabled -> "Offline"
                            pendingUploadCount > 0 -> {
                                val modePrefix = syncPolicyLabel.takeIf { it.isNotBlank() }?.let { "$it · " }.orEmpty()
                                "${modePrefix}$pendingUploadCount pending"
                            }
                            lastSyncLabel != null -> {
                                val modeSuffix = syncPolicyLabel.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                                "$lastSyncLabel$modeSuffix"
                            }
                            syncPolicyLabel.isNotBlank() -> syncPolicyLabel
                            else -> strings.tabCloudSync
                        },
                        fontSize = 12.sp,
                        color = if (webDavEnabled && pendingUploadCount > 0) palette.accent else palette.inkSecondary
                    )
                }

                IconButton(onClick = {
                    isNewFolderRoot = true
                    showNewFolderDialogFor = ""
                }) {
                    Icon(
                        imageVector = Icons.Rounded.CreateNewFolder,
                        contentDescription = strings.newFolderBtn,
                        tint = palette.inkPrimary
                    )
                }

                IconButton(onClick = {
                    isNewChapterRoot = true
                    showNewChapterDialogFor = ""
                }) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = strings.newChapterBtn,
                        tint = palette.accent
                    )
                }
            }

            // Full-Text Library Search Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.canvasBackground)
                    .border(0.8.dp, palette.divider, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = strings.searchLibraryPlaceholder,
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = strings.searchLibraryPlaceholder,
                            fontSize = 13.sp,
                            color = palette.inkSecondary.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = palette.inkPrimary,
                            fontSize = 13.sp
                        ),
                        cursorBrush = SolidColor(palette.cursorColor),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (isSearching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 1.8.dp,
                        color = palette.accent
                    )
                } else if (searchQuery.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "清除搜尋",
                        tint = palette.inkSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { onSearchQueryChange("") }
                    )
                }
            }

            HorizontalDivider(color = palette.divider)

            // File Tree or Full-Text Search Results
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
            ) {
                if (searchQuery.isNotBlank()) {
                    if (isSearching && searchResults.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "正在搜尋所有文件…",
                                    color = palette.inkSecondary,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    } else if (searchResults.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "找不到包含「${searchQuery.trim()}」的文件或正文",
                                    color = palette.inkSecondary,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    } else {
                        val totalHits = searchResults.sumOf { it.totalMatchCount }
                        item {
                            Text(
                                text = if (totalHits > 0) {
                                    "找到 ${searchResults.size} 份文件 · 共 $totalHits 處相符"
                                } else {
                                    "找到 ${searchResults.size} 份檔名相符的文件"
                                },
                                color = palette.inkSecondary,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                            )
                        }
                        items(searchResults, key = { "search:${it.relativePath}" }) { result ->
                            SearchResultCard(
                                result = result,
                                query = searchQuery.trim(),
                                isSelected = result.relativePath == activeFilePath,
                                onOpenFile = {
                                    val first = result.matches.firstOrNull()
                                    onSelectSearchMatch(
                                        result.relativePath,
                                        first?.matchStartInFile,
                                        first?.matchEndInFile
                                    )
                                },
                                onOpenSnippet = { match ->
                                    onSelectSearchMatch(
                                        result.relativePath,
                                        match.matchStartInFile,
                                        match.matchEndInFile
                                    )
                                }
                            )
                        }
                    }
                } else if (flattened.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.emptyLibraryHint,
                                color = palette.inkSecondary,
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )
                        }
                    }
                } else {
                    items(flattened, key = { it.node.relativePath }) { item ->
                        TreeNodeRow(
                            node = item.node,
                            depth = item.depth,
                            isSelected = !item.node.isDirectory && item.node.relativePath == activeFilePath,
                            isExpanded = item.node.relativePath !in collapsedFolderPaths,
                            onClick = {
                                if (item.node.isDirectory) {
                                    onToggleFolderCollapsed(item.node.relativePath)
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
                            contentDescription = strings.syncNowBtn,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = if (webDavEnabled) strings.syncNowBtn else strings.configureCloudSync,
                        color = palette.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = strings.settings,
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
private fun SearchResultCard(
    result: LibrarySearchResult,
    query: String,
    isSelected: Boolean,
    onOpenFile: () -> Unit,
    onOpenSnippet: (com.typehush.writer.data.model.LibrarySearchMatch) -> Unit
) {
    val palette = LocalTypeHushPalette.current
    val displayTitle = result.fileName.removeSuffix(".md")
    val highlightStyle = SpanStyle(
        background = palette.selectionBackground,
        color = palette.accent,
        fontWeight = FontWeight.Bold
    )

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) palette.accentSoft else palette.canvasBackground,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .border(
                width = if (isSelected) 1.dp else 0.7.dp,
                color = if (isSelected) palette.accent else palette.divider,
                shape = RoundedCornerShape(10.dp)
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // File title header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenFile)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = buildHighlightedText(displayTitle, query, highlightStyle),
                        color = palette.inkPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (result.folderPath.isNotEmpty()) {
                        Text(
                            text = result.folderPath,
                            color = palette.inkSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (result.totalMatchCount > 0) {
                    Text(
                        text = "${result.totalMatchCount} 處",
                        color = palette.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.accentSoft)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            if (result.matches.isNotEmpty()) {
                HorizontalDivider(color = palette.divider.copy(alpha = 0.6f), thickness = 0.5.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    result.matches.forEach { match ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenSnippet(match) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "L${match.lineNumber}",
                                color = palette.inkSecondary,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(top = 2.dp, end = 6.dp)
                            )
                            Text(
                                text = buildAnnotatedString {
                                    val preview = match.linePreview
                                    val start = match.highlightStartInPreview.coerceIn(0, preview.length)
                                    val end = match.highlightEndInPreview.coerceIn(start, preview.length)
                                    append(preview.substring(0, start))
                                    withStyle(highlightStyle) {
                                        append(preview.substring(start, end))
                                    }
                                    append(preview.substring(end))
                                },
                                color = palette.inkSecondary,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (result.totalMatchCount > result.matches.size) {
                        Text(
                            text = "還有 ${result.totalMatchCount - result.matches.size} 處相符…",
                            color = palette.inkSecondary.copy(alpha = 0.75f),
                            fontSize = 10.sp,
                            modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun buildHighlightedText(
    text: String,
    query: String,
    highlightStyle: SpanStyle
) = buildAnnotatedString {
    if (query.isBlank()) {
        append(text)
        return@buildAnnotatedString
    }
    var start = 0
    while (start < text.length) {
        val idx = text.indexOf(query, startIndex = start, ignoreCase = true)
        if (idx < 0) {
            append(text.substring(start))
            break
        }
        append(text.substring(start, idx))
        withStyle(highlightStyle) {
            append(text.substring(idx, idx + query.length))
        }
        start = idx + query.length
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
