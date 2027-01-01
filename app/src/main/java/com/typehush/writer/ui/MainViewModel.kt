package com.typehush.writer.ui

import android.app.Application
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.typehush.writer.BuildConfig
import com.typehush.writer.data.ai.AiService
import com.typehush.writer.data.model.AiContextMode
import com.typehush.writer.data.model.AiProfile
import com.typehush.writer.data.model.AppSettings
import com.typehush.writer.data.model.AppUpdateInfo
import com.typehush.writer.data.model.ChatMessage
import com.typehush.writer.data.model.ChatRole
import com.typehush.writer.data.model.ConflictResolution
import com.typehush.writer.data.model.EditorSettings
import com.typehush.writer.data.model.LibrarySearchResult
import com.typehush.writer.data.model.NovelNode
import com.typehush.writer.data.model.OtaUpdateState
import com.typehush.writer.data.model.SyncConflict
import com.typehush.writer.data.model.SyncState
import com.typehush.writer.data.model.UpdateCheckResult
import com.typehush.writer.data.model.UpdateConfig
import com.typehush.writer.data.model.WebDavConfig
import com.typehush.writer.data.storage.LocalNovelRepository
import com.typehush.writer.data.storage.SettingsRepository
import com.typehush.writer.data.update.ApkInstallLaunchResult
import com.typehush.writer.data.update.ApkInstaller
import com.typehush.writer.data.update.GitHubUpdateService
import com.typehush.writer.data.webdav.WebDavClient
import com.typehush.writer.data.webdav.WebDavSyncEngine
import com.typehush.writer.domain.MarkdownFormatter
import com.typehush.writer.domain.NovelTextStats
import com.typehush.writer.domain.TextEditResult
import com.typehush.writer.domain.TextSnapshot
import com.typehush.writer.domain.TextStatistics
import com.typehush.writer.domain.UndoRedoManager
import com.typehush.writer.ui.components.WebDavFolderBrowserState
import com.typehush.writer.ui.editor.QuickToolbarAction
import com.typehush.writer.ui.editor.TopSyncIndicator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MainUiState(
    val settings: AppSettings = AppSettings(),
    val tree: List<NovelNode> = emptyList(),
    val activeFilePath: String? = null,
    val textFieldValue: TextFieldValue = TextFieldValue(""),
    val stats: NovelTextStats = TextStatistics.compute(""),
    val isFullscreen: Boolean = false,
    val isPreviewMode: Boolean = false,
    val showSettings: Boolean = false,
    val settingsInitialTab: Int = 0,
    val showAiSheet: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val isSyncing: Boolean = false,
    val lastSyncLabel: String? = null,
    val statusBanner: String? = null,
    val conflicts: List<SyncConflict> = emptyList(),
    val chatMessages: List<ChatMessage> = emptyList(),
    val isAiGenerating: Boolean = false,
    val aiContextMode: AiContextMode = AiContextMode.CURRENT_CHAPTER,
    val isTestingWebDav: Boolean = false,
    val webDavTestResult: String? = null,
    val webDavBrowserState: WebDavFolderBrowserState = WebDavFolderBrowserState(),
    val isTestingAi: Boolean = false,
    val aiTestResult: String? = null,
    val librarySearchQuery: String = "",
    val librarySearchResults: List<LibrarySearchResult> = emptyList(),
    val isSearchingLibrary: Boolean = false,
    val otaUpdateState: OtaUpdateState = OtaUpdateState.Idle,
    val showUpdateDialog: Boolean = false
) {
    val activeFileName: String
        get() = activeFilePath?.substringAfterLast('/') ?: ""

    val selectedText: String
        get() {
            val sel = textFieldValue.selection
            if (sel.collapsed) return ""
            val start = minOf(sel.start, sel.end).coerceIn(0, textFieldValue.text.length)
            val end = maxOf(sel.start, sel.end).coerceIn(0, textFieldValue.text.length)
            return textFieldValue.text.substring(start, end)
        }

    val pendingCloudUploadCount: Int
        get() = countPendingUploads(tree)

    val topSyncIndicator: TopSyncIndicator
        get() = when {
            !settings.webDav.enabled -> TopSyncIndicator.DISABLED
            isSyncing -> TopSyncIndicator.SYNCING
            conflicts.isNotEmpty() -> TopSyncIndicator.CONFLICT
            hasUnsavedChanges || pendingCloudUploadCount > 0 -> TopSyncIndicator.UNSAVED
            else -> TopSyncIndicator.SYNCED
        }

    private fun countPendingUploads(nodes: List<NovelNode>): Int {
        var total = 0
        for (node in nodes) {
            if (node.isDirectory) {
                total += countPendingUploads(node.children)
            } else if (node.syncState == SyncState.LOCAL_MODIFIED || node.syncState == SyncState.LOCAL_ONLY) {
                total++
            }
        }
        return total
    }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepo = SettingsRepository(application)
    private val localRepo = LocalNovelRepository(File(application.filesDir, "novels"))
    private val webDavClient = WebDavClient()
    private val syncEngine = WebDavSyncEngine(localRepo, webDavClient)
    private val aiService = AiService()
    private val updateService = GitHubUpdateService()
    private val otaCacheDir = File(application.cacheDir, "ota_updates")
    private val undoRedoManager = UndoRedoManager()

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var autoSaveJob: Job? = null
    private var autoSyncJob: Job? = null
    private var periodicSyncJob: Job? = null
    private var activePeriodicScheduleKey: String? = null
    private var undoRecordJob: Job? = null
    private var aiJob: Job? = null
    private var bannerJob: Job? = null
    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null
    private var librarySearchJob: Job? = null
    private var webDavBrowseJob: Job? = null
    private var foregroundCheckJob: Job? = null
    private var lastForegroundCheckAtMillis: Long = 0L
    private var activeBrowserConfig: WebDavConfig? = null

    private val timeFormatter = SimpleDateFormat("HH:mm", Locale.getDefault())

    init {
        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { loaded ->
                _uiState.update { it.copy(settings = loaded) }
                reconcileWebDavSyncScheduler(loaded.webDav)
            }
        }
        viewModelScope.launch {
            initializeWorkspace()
        }
    }

    private suspend fun initializeWorkspace() {
        val settings = settingsRepo.getSettings()
        val tree = localRepo.loadTree()
        val lastPath = settings.lastOpenedFilePath
        val targetPath = when {
            !lastPath.isNullOrBlank() && localRepo.fileExists(lastPath) -> lastPath
            else -> localRepo.listAllMarkdownFiles().firstOrNull()?.relativePath
        }
        _uiState.update { it.copy(tree = tree) }
        if (targetPath != null) {
            openFile(targetPath)
        }
        reconcileWebDavSyncScheduler(settings.webDav)

        if (syncEngine.validateSyncScope(settings.webDav) == null) {
            if (settings.webDav.allowsAutomaticStartupSync) {
                syncAllWebDav(silent = true, preferLocalOnConflict = false)
            } else if (targetPath != null) {
                // In MANUAL_ONLY / INTERVAL modes, never interrupt mid-writing — only check
                // the active file on app startup or foreground resume to surface genuine cloud diffs.
                checkActiveFileCloudDiffOnForeground(force = true, explicitPath = targetPath)
            }
        }
        if (settings.update.autoCheckOnStartup) {
            checkForUpdates(manual = false)
        }
    }

    /**
     * Called ONLY when the user returns to TypeHush from background/another app.
     * Performs a lightweight single-file check on the currently open chapter so genuine
     * cloud changes from another device are surfaced with highlighted diff before writing.
     */
    fun onAppForegrounded() {
        checkActiveFileCloudDiffOnForeground(force = false)
    }

    private fun checkActiveFileCloudDiffOnForeground(
        force: Boolean,
        explicitPath: String? = null
    ) {
        val state = _uiState.value
        val config = state.settings.webDav
        val targetPath = explicitPath ?: state.activeFilePath ?: return
        if (syncEngine.validateSyncScope(config) != null) return
        if (state.isSyncing || state.showSettings || state.conflicts.isNotEmpty()) return

        val now = System.currentTimeMillis()
        if (!force && now - lastForegroundCheckAtMillis < 10_000L) return
        lastForegroundCheckAtMillis = now

        foregroundCheckJob?.cancel()
        foregroundCheckJob = viewModelScope.launch {
            flushSaveNow()
            val result = syncEngine.checkActiveFileCloudDiff(config, targetPath)
            result.onSuccess { conflict ->
                if (conflict != null) {
                    _uiState.update { cur ->
                        cur.copy(
                            conflicts = (cur.conflicts + conflict).distinctBy { it.relativePath }
                        )
                    }
                }
            }
        }
    }

    fun openFile(relativePath: String, selectionStart: Int? = null, selectionEnd: Int? = null) {
        viewModelScope.launch {
            flushSaveNow()
            val content = localRepo.readFile(relativePath)
            val safeStart = selectionStart?.coerceIn(0, content.length) ?: content.length
            val safeEnd = selectionEnd?.coerceIn(safeStart, content.length) ?: safeStart
            undoRedoManager.reset(content, safeEnd)
            _uiState.update {
                it.copy(
                    activeFilePath = relativePath,
                    textFieldValue = TextFieldValue(text = content, selection = TextRange(safeStart, safeEnd)),
                    stats = TextStatistics.compute(content),
                    canUndo = undoRedoManager.canUndo,
                    canRedo = undoRedoManager.canRedo,
                    hasUnsavedChanges = false,
                    isPreviewMode = if (selectionStart != null) false else it.isPreviewMode
                )
            }
            settingsRepo.updateSettings { it.copy(lastOpenedFilePath = relativePath) }
        }
    }

    fun onEditorValueChange(incoming: TextFieldValue) {
        val currentState = _uiState.value
        val previous = currentState.textFieldValue
        var finalValue = incoming

        // Smooth auto-indent when user presses Enter (only if no active IME composition)
        if (
            currentState.settings.editor.autoIndentOnNewLine &&
            incoming.composition == null &&
            incoming.selection.collapsed &&
            incoming.text.length == previous.text.length + 1
        ) {
            val insertedIndex = incoming.selection.start - 1
            if (insertedIndex in incoming.text.indices && incoming.text[insertedIndex] == '\n') {
                val prevLineStart = previous.text.lastIndexOf('\n', (insertedIndex - 1).coerceAtLeast(0))
                    .let { if (it == -1) 0 else it + 1 }
                val prevLine = previous.text.substring(prevLineStart, insertedIndex.coerceAtMost(previous.text.length))
                val isMarkdownStructural = prevLine.trimStart().let {
                    it.startsWith("#") || it.startsWith("-") || it.startsWith("*") || it.startsWith(">")
                }
                if (!isMarkdownStructural && prevLine.isNotBlank()) {
                    val indent = MarkdownFormatter.FULL_WIDTH_INDENT
                    val newText = incoming.text.substring(0, insertedIndex + 1) +
                        indent +
                        incoming.text.substring(insertedIndex + 1)
                    val newCursor = insertedIndex + 1 + indent.length
                    finalValue = incoming.copy(
                        text = newText,
                        selection = TextRange(newCursor)
                    )
                }
            }
        }

        val textChanged = finalValue.text != previous.text
        _uiState.update {
            it.copy(
                textFieldValue = finalValue,
                stats = if (textChanged) TextStatistics.compute(finalValue.text) else it.stats,
                hasUnsavedChanges = it.hasUnsavedChanges || textChanged
            )
        }

        if (textChanged) {
            scheduleUndoSnapshot(finalValue)
            scheduleAutoSaveAndSync()
        }
    }

    private fun scheduleUndoSnapshot(value: TextFieldValue) {
        undoRecordJob?.cancel()
        undoRecordJob = viewModelScope.launch {
            delay(450)
            undoRedoManager.record(
                TextSnapshot(value.text, value.selection.start, value.selection.end)
            )
            _uiState.update {
                it.copy(
                    canUndo = undoRedoManager.canUndo,
                    canRedo = undoRedoManager.canRedo
                )
            }
        }
    }

    private fun scheduleAutoSaveAndSync() {
        // Always perform dense local persistence (~750ms debounce) regardless of cloud sync mode
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(750)
            flushSaveNow()
        }

        val webDav = _uiState.value.settings.webDav
        when {
            webDav.allowsRealtimeAutoSync && syncEngine.validateSyncScope(webDav) == null -> {
                autoSyncJob?.cancel()
                autoSyncJob = viewModelScope.launch {
                    delay(5000)
                    syncActiveFileToWebDav()
                }
            }
            webDav.allowsIntervalAutoSync -> {
                autoSyncJob?.cancel()
                reconcileWebDavSyncScheduler(webDav)
            }
            else -> {
                // MANUAL_ONLY or disabled: never trigger automatic cloud sync
                autoSyncJob?.cancel()
            }
        }
    }

    private fun reconcileWebDavSyncScheduler(config: WebDavConfig) {
        if (!config.allowsRealtimeAutoSync) {
            autoSyncJob?.cancel()
        }
        if (!config.allowsIntervalAutoSync || syncEngine.validateSyncScope(config) != null) {
            periodicSyncJob?.cancel()
            periodicSyncJob = null
            activePeriodicScheduleKey = null
            return
        }

        val scheduleKey = listOf(
            config.enabled,
            config.effectiveSyncMode.name,
            config.safeSyncIntervalMinutes,
            config.serverUrl,
            config.remoteRootPath,
            config.syncSpecificFolderOnly
        ).joinToString("|")

        if (periodicSyncJob?.isActive == true && activePeriodicScheduleKey == scheduleKey) {
            return
        }

        periodicSyncJob?.cancel()
        activePeriodicScheduleKey = scheduleKey
        periodicSyncJob = viewModelScope.launch {
            while (isActive) {
                delay(config.syncIntervalMillis)
                val latestConfig = _uiState.value.settings.webDav
                if (!latestConfig.allowsIntervalAutoSync || syncEngine.validateSyncScope(latestConfig) != null) {
                    break
                }
                flushSaveNow()
                val pendingPaths = localRepo.listPendingUploadPaths()
                if (pendingPaths.isNotEmpty() && !_uiState.value.isSyncing) {
                    pushPendingFilesToWebDav(latestConfig, pendingPaths)
                }
            }
        }
    }

    private suspend fun flushSaveNow() {
        val state = _uiState.value
        val path = state.activeFilePath ?: return
        if (!state.hasUnsavedChanges) return
        localRepo.writeFile(path, state.textFieldValue.text)
        val refreshedTree = localRepo.loadTree()
        _uiState.update {
            it.copy(
                tree = refreshedTree,
                hasUnsavedChanges = false
            )
        }
    }

    /**
     * Immediately flushes any pending local edits to disk synchronously when the app moves
     * to the background or exits, guaranteeing zero data loss across restarts even when
     * cloud auto-sync is disabled or delayed.
     */
    fun flushLocalSaveImmediately() {
        autoSaveJob?.cancel()
        val state = _uiState.value
        val path = state.activeFilePath ?: return
        if (!state.hasUnsavedChanges) return
        runCatching {
            localRepo.writeFileBlocking(path, state.textFieldValue.text)
            _uiState.update { it.copy(hasUnsavedChanges = false) }
        }
    }

    override fun onCleared() {
        flushLocalSaveImmediately()
        super.onCleared()
    }

    fun handleToolbarAction(action: QuickToolbarAction) {
        when (action) {
            QuickToolbarAction.Undo -> {
                undoRecordJob?.cancel()
                val snapshot = undoRedoManager.undo() ?: return
                applySnapshot(snapshot)
            }

            QuickToolbarAction.Redo -> {
                undoRecordJob?.cancel()
                val snapshot = undoRedoManager.redo() ?: return
                applySnapshot(snapshot)
            }

            QuickToolbarAction.OpenAi -> openAiSheet()

            QuickToolbarAction.HideKeyboard -> Unit

            is QuickToolbarAction.InsertPair -> {
                applyEdit { text, start, end ->
                    MarkdownFormatter.wrapOrInsertPair(text, start, end, action.prefix, action.suffix)
                }
            }

            is QuickToolbarAction.InsertText -> {
                applyEdit { text, start, end ->
                    MarkdownFormatter.insertText(text, start, end, action.text)
                }
            }

            is QuickToolbarAction.ToggleLinePrefix -> {
                applyEdit { text, start, end ->
                    MarkdownFormatter.toggleLinePrefix(text, start, end, action.prefix)
                }
            }

            QuickToolbarAction.InsertIndentedParagraph -> {
                applyEdit { text, start, end ->
                    MarkdownFormatter.insertIndentedParagraph(text, start, end)
                }
            }

            QuickToolbarAction.InsertDenshoRuby -> {
                applyEdit { text, start, end ->
                    MarkdownFormatter.insertDenshoRuby(text, start, end)
                }
            }

            QuickToolbarAction.InsertDenshoPageBreak -> {
                applyEdit { text, start, end ->
                    MarkdownFormatter.insertDenshoPageBreak(text, start, end)
                }
            }

            QuickToolbarAction.InsertDenshoFootnote -> {
                applyEdit { text, start, end ->
                    MarkdownFormatter.insertDenshoFootnote(text, start, end)
                }
            }

            is QuickToolbarAction.InsertDenshoPageNumber -> {
                applyEdit { text, start, end ->
                    MarkdownFormatter.insertDenshoPageNumber(text, start, end, action.visible)
                }
            }

            QuickToolbarAction.InsertDenshoLink -> {
                applyEdit { text, start, end ->
                    MarkdownFormatter.insertDenshoLink(text, start, end)
                }
            }

            QuickToolbarAction.InsertDenshoImage -> {
                applyEdit { text, start, end ->
                    MarkdownFormatter.insertDenshoImage(text, start, end)
                }
            }

            QuickToolbarAction.InsertDenshoTable -> {
                applyEdit { text, start, end ->
                    MarkdownFormatter.insertDenshoTable(text, start, end)
                }
            }

            is QuickToolbarAction.MoveCursor -> {
                val cur = _uiState.value.textFieldValue
                val moved = MarkdownFormatter.moveCursor(cur.text, cur.selection.start, cur.selection.end, action.delta)
                _uiState.update {
                    it.copy(
                        textFieldValue = cur.copy(selection = TextRange(moved.selectionStart, moved.selectionEnd))
                    )
                }
            }
        }
    }

    private fun applySnapshot(snapshot: TextSnapshot) {
        val updated = TextFieldValue(
            text = snapshot.text,
            selection = TextRange(snapshot.selectionStart, snapshot.selectionEnd)
        )
        _uiState.update {
            it.copy(
                textFieldValue = updated,
                stats = TextStatistics.compute(updated.text),
                canUndo = undoRedoManager.canUndo,
                canRedo = undoRedoManager.canRedo,
                hasUnsavedChanges = true
            )
        }
        scheduleAutoSaveAndSync()
    }

    private fun applyEdit(transform: (String, Int, Int) -> TextEditResult) {
        val cur = _uiState.value.textFieldValue
        undoRedoManager.record(TextSnapshot(cur.text, cur.selection.start, cur.selection.end))
        val res = transform(cur.text, cur.selection.start, cur.selection.end)
        undoRedoManager.record(TextSnapshot(res.text, res.selectionStart, res.selectionEnd))
        val updated = TextFieldValue(
            text = res.text,
            selection = TextRange(res.selectionStart, res.selectionEnd)
        )
        _uiState.update {
            it.copy(
                textFieldValue = updated,
                stats = TextStatistics.compute(res.text),
                canUndo = undoRedoManager.canUndo,
                canRedo = undoRedoManager.canRedo,
                hasUnsavedChanges = true
            )
        }
        scheduleAutoSaveAndSync()
    }

    fun insertAiTextAtCursor(content: String) {
        val clean = content.trim()
        if (clean.isEmpty()) return
        val cur = _uiState.value.textFieldValue
        val insertPos = maxOf(cur.selection.start, cur.selection.end)
        val prefix = if (insertPos > 0 && cur.text.getOrNull(insertPos - 1) != '\n') "\n\n" else ""
        applyEdit { text, _, _ ->
            MarkdownFormatter.insertText(text, insertPos, insertPos, prefix + clean)
        }
        showTransientStatus("已插入至正文游標處")
    }

    fun replaceSelectionWithAiText(content: String) {
        val clean = content.trim()
        if (clean.isEmpty()) return
        applyEdit { text, start, end ->
            MarkdownFormatter.insertText(text, start, end, clean)
        }
        showTransientStatus("已替換選中段落")
    }

    fun createChapter(folderPath: String?, title: String) {
        viewModelScope.launch {
            runCatching {
                flushSaveNow()
                val newPath = localRepo.createChapter(folderPath, title)
                val tree = localRepo.loadTree()
                _uiState.update { it.copy(tree = tree) }
                openFile(newPath)
            }.onFailure { err ->
                showTransientStatus(err.message ?: "建立章節失敗")
            }
        }
    }

    fun createFolder(parentPath: String?, name: String) {
        viewModelScope.launch {
            runCatching {
                localRepo.createFolder(parentPath, name)
                val tree = localRepo.loadTree()
                _uiState.update { it.copy(tree = tree) }
            }.onFailure { err ->
                showTransientStatus(err.message ?: "建立資料夾失敗")
            }
        }
    }

    fun toggleFolderCollapsed(folderRelativePath: String) {
        val current = _uiState.value.settings.collapsedFolderPaths
        val updated = if (folderRelativePath in current) {
            current - folderRelativePath
        } else {
            current + folderRelativePath
        }
        _uiState.update { it.copy(settings = it.settings.copy(collapsedFolderPaths = updated)) }
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(collapsedFolderPaths = updated) }
        }
    }

    fun renameNode(relativePath: String, newName: String) {
        viewModelScope.launch {
            runCatching {
                flushSaveNow()
                val updatedPath = localRepo.renameNode(relativePath, newName)
                val tree = localRepo.loadTree()
                val currentActive = _uiState.value.activeFilePath
                val remappedActive = when {
                    currentActive == relativePath -> updatedPath
                    currentActive != null && currentActive.startsWith("$relativePath/") ->
                        updatedPath + currentActive.removePrefix(relativePath)
                    else -> currentActive
                }
                val currentCollapsed = _uiState.value.settings.collapsedFolderPaths
                val remappedCollapsed = currentCollapsed.map { path ->
                    when {
                        path == relativePath -> updatedPath
                        path.startsWith("$relativePath/") -> updatedPath + path.removePrefix(relativePath)
                        else -> path
                    }
                }.toSet()
                _uiState.update {
                    it.copy(
                        tree = tree,
                        activeFilePath = remappedActive,
                        settings = it.settings.copy(collapsedFolderPaths = remappedCollapsed)
                    )
                }
                if (remappedCollapsed != currentCollapsed) {
                    settingsRepo.updateSettings { it.copy(collapsedFolderPaths = remappedCollapsed) }
                }
            }.onFailure { err ->
                showTransientStatus(err.message ?: "重新命名失敗")
            }
        }
    }

    fun deleteNode(relativePath: String) {
        viewModelScope.launch {
            runCatching {
                localRepo.deleteNode(relativePath)
                val webDav = _uiState.value.settings.webDav
                if (webDav.allowsRealtimeAutoSync && syncEngine.validateSyncScope(webDav) == null) {
                    runCatching { webDavClient.deleteResource(webDav, relativePath) }
                }
                val tree = localRepo.loadTree()
                val curActive = _uiState.value.activeFilePath
                val activeWasDeleted = curActive == relativePath || (curActive != null && curActive.startsWith("$relativePath/"))
                val currentCollapsed = _uiState.value.settings.collapsedFolderPaths
                val cleanedCollapsed = currentCollapsed.filterNot { path ->
                    path == relativePath || path.startsWith("$relativePath/")
                }.toSet()
                _uiState.update {
                    it.copy(
                        tree = tree,
                        settings = it.settings.copy(collapsedFolderPaths = cleanedCollapsed)
                    )
                }
                if (cleanedCollapsed != currentCollapsed) {
                    settingsRepo.updateSettings { it.copy(collapsedFolderPaths = cleanedCollapsed) }
                }
                if (activeWasDeleted) {
                    val nextFile = localRepo.listAllMarkdownFiles().firstOrNull()?.relativePath
                    if (nextFile != null) {
                        openFile(nextFile)
                    } else {
                        _uiState.update {
                            it.copy(
                                activeFilePath = null,
                                textFieldValue = TextFieldValue(""),
                                stats = TextStatistics.compute(""),
                                hasUnsavedChanges = false
                            )
                        }
                    }
                }
                refreshActiveLibrarySearch()
            }.onFailure { err ->
                showTransientStatus(err.message ?: "刪除失敗")
            }
        }
    }

    fun syncAllWebDav(
        silent: Boolean = false,
        preferLocalOnConflict: Boolean = true
    ) {
        val config = _uiState.value.settings.webDav
        val scopeError = syncEngine.validateSyncScope(config)
        if (scopeError != null) {
            if (!silent) {
                if (!config.enabled || config.serverUrl.isBlank()) {
                    openSettings(initialTab = 1)
                } else {
                    showTransientStatus(scopeError)
                    openSettings(initialTab = 1)
                }
            }
            return
        }
        viewModelScope.launch {
            if (_uiState.value.isSyncing) return@launch
            flushSaveNow()
            _uiState.update { it.copy(isSyncing = true) }
            val summary = syncEngine.syncAll(
                config = config,
                preferLocalOnConflict = preferLocalOnConflict
            )
            val tree = localRepo.loadTree()

            // Reload active file if updated from remote, or open first synced file if workspace was empty
            val activePath = _uiState.value.activeFilePath
            if (activePath != null && summary.downloadedCount > 0 && summary.conflicts.none { it.relativePath == activePath }) {
                val diskContent = localRepo.readFile(activePath)
                if (diskContent != _uiState.value.textFieldValue.text) {
                    undoRedoManager.reset(diskContent, diskContent.length)
                    _uiState.update {
                        it.copy(
                            textFieldValue = TextFieldValue(diskContent, TextRange(diskContent.length)),
                            stats = TextStatistics.compute(diskContent),
                            hasUnsavedChanges = false
                        )
                    }
                }
            } else if (activePath == null && summary.downloadedCount > 0) {
                localRepo.listAllMarkdownFiles().firstOrNull()?.relativePath?.let { firstSynced ->
                    openFile(firstSynced)
                }
            }

            val stamp = timeFormatter.format(Date(summary.completedAt))
            _uiState.update {
                it.copy(
                    tree = tree,
                    isSyncing = false,
                    lastSyncLabel = stamp,
                    conflicts = summary.conflicts
                )
            }
            refreshActiveLibrarySearch()

            if (!silent || summary.errors.isNotEmpty() || summary.conflicts.isNotEmpty()) {
                val msg = when {
                    summary.errors.isNotEmpty() -> "同步錯誤：${summary.errors.first()}"
                    summary.conflicts.isNotEmpty() -> "發現 ${summary.conflicts.size} 個同步衝突，請處理"
                    summary.uploadedCount == 0 && summary.downloadedCount == 0 -> "已是最新狀態"
                    else -> "同步完成：上傳 ${summary.uploadedCount}，下載 ${summary.downloadedCount}"
                }
                showTransientStatus(msg)
            }
        }
    }

    private fun syncActiveFileToWebDav() {
        val state = _uiState.value
        val path = state.activeFilePath ?: return
        val config = state.settings.webDav
        if (!config.allowsRealtimeAutoSync || syncEngine.validateSyncScope(config) != null || state.isSyncing) return

        viewModelScope.launch {
            flushSaveNow()
            _uiState.update { it.copy(isSyncing = true) }
            // During active writing, local version takes priority over cloud (no mid-writing conflict popups)
            val result = syncEngine.syncSingleFile(config, path, preferLocalOnConflict = true)
            val tree = localRepo.loadTree()
            result.onSuccess { conflict ->
                val stamp = timeFormatter.format(Date())
                _uiState.update {
                    it.copy(
                        tree = tree,
                        isSyncing = false,
                        lastSyncLabel = stamp,
                        conflicts = if (conflict != null) (it.conflicts + conflict).distinctBy { c -> c.relativePath } else it.conflicts
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isSyncing = false) }
                showTransientStatus("自動同步失敗：${err.message}")
            }
        }
    }

    /**
     * Low-traffic batch push for INTERVAL mode: uploads ONLY files that have local modifications
     * or are local-only, prioritizing local edits over cloud without interrupting active writing.
     */
    private suspend fun pushPendingFilesToWebDav(config: WebDavConfig, pendingPaths: List<String>) {
        if (pendingPaths.isEmpty() || _uiState.value.isSyncing) return
        _uiState.update { it.copy(isSyncing = true) }
        var uploadedCount = 0
        val newConflicts = mutableListOf<SyncConflict>()
        var firstError: String? = null

        for (path in pendingPaths) {
            if (!localRepo.fileExists(path)) continue
            val result = syncEngine.syncSingleFile(config, path, preferLocalOnConflict = true)
            result.onSuccess { conflict ->
                if (conflict != null) {
                    newConflicts.add(conflict)
                } else {
                    uploadedCount++
                }
            }.onFailure { err ->
                if (firstError == null) {
                    firstError = err.message ?: "未知錯誤"
                }
            }
        }

        val tree = localRepo.loadTree()
        val stamp = timeFormatter.format(Date())
        _uiState.update { state ->
            state.copy(
                tree = tree,
                isSyncing = false,
                lastSyncLabel = if (uploadedCount > 0) stamp else state.lastSyncLabel,
                conflicts = (state.conflicts + newConflicts).distinctBy { it.relativePath }
            )
        }
        when {
            firstError != null -> showTransientStatus("定時推送失敗：$firstError")
            newConflicts.isNotEmpty() -> showTransientStatus("定時推送發現 ${newConflicts.size} 個衝突，請處理")
            uploadedCount > 0 -> showTransientStatus("定時推送完成：已上傳 $uploadedCount 份變更")
        }
    }

    fun resolveConflict(conflict: SyncConflict, resolution: ConflictResolution) {
        val config = _uiState.value.settings.webDav
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            val res = syncEngine.resolveConflict(config, conflict, resolution)
            val tree = localRepo.loadTree()
            res.onSuccess { resultingContent ->
                val isCurrent = _uiState.value.activeFilePath == conflict.relativePath
                if (isCurrent) {
                    undoRedoManager.reset(resultingContent, resultingContent.length)
                }
                _uiState.update { state ->
                    state.copy(
                        tree = tree,
                        isSyncing = false,
                        conflicts = state.conflicts.filterNot { it.relativePath == conflict.relativePath },
                        textFieldValue = if (isCurrent) {
                            TextFieldValue(resultingContent, TextRange(resultingContent.length))
                        } else {
                            state.textFieldValue
                        },
                        stats = if (isCurrent) TextStatistics.compute(resultingContent) else state.stats,
                        hasUnsavedChanges = false
                    )
                }
                showTransientStatus("衝突已解決並同步")
            }.onFailure { err ->
                _uiState.update { it.copy(isSyncing = false) }
                showTransientStatus("解決衝突失敗：${err.message}")
            }
        }
    }

    fun dismissCurrentConflict() {
        _uiState.update { it.copy(conflicts = it.conflicts.drop(1)) }
    }

    // --- AI Assistant Actions ---

    fun openAiSheet() {
        val hasSel = _uiState.value.selectedText.isNotEmpty()
        _uiState.update {
            it.copy(
                showAiSheet = true,
                aiContextMode = if (hasSel) AiContextMode.SELECTED_TEXT else it.aiContextMode
            )
        }
    }

    fun closeAiSheet() {
        _uiState.update { it.copy(showAiSheet = false) }
    }

    fun setAiContextMode(mode: AiContextMode) {
        _uiState.update { it.copy(aiContextMode = mode) }
    }

    fun clearAiChat() {
        stopAiGeneration()
        _uiState.update { it.copy(chatMessages = emptyList()) }
    }

    fun stopAiGeneration() {
        aiJob?.cancel()
        aiJob = null
        _uiState.update { state ->
            state.copy(
                isAiGenerating = false,
                chatMessages = state.chatMessages.map { if (it.isStreaming) it.copy(isStreaming = false) else it }
            )
        }
    }

    fun sendAiMessage(userPrompt: String) {
        val state = _uiState.value
        if (state.isAiGenerating || userPrompt.isBlank()) return

        val profile = state.settings.activeAiProfile
        val historySnapshot = state.chatMessages.takeLast(12)
        val userMessage = ChatMessage(role = ChatRole.USER, content = userPrompt)
        val assistantPlaceholder = ChatMessage(role = ChatRole.ASSISTANT, content = "", isStreaming = true)

        _uiState.update {
            it.copy(
                chatMessages = it.chatMessages + userMessage + assistantPlaceholder,
                isAiGenerating = true
            )
        }

        aiJob = viewModelScope.launch {
            val acc = StringBuilder()
            try {
                aiService.streamChat(
                    profile = profile,
                    history = historySnapshot,
                    userPrompt = userPrompt,
                    chapterTitle = state.activeFileName.removeSuffix(".md"),
                    chapterContent = state.textFieldValue.text,
                    selectedText = state.selectedText,
                    contextMode = state.aiContextMode
                ).collect { chunk ->
                    acc.append(chunk)
                    val updatedText = acc.toString()
                    _uiState.update { cur ->
                        cur.copy(
                            chatMessages = cur.chatMessages.map { msg ->
                                if (msg.id == assistantPlaceholder.id) msg.copy(content = updatedText) else msg
                            }
                        )
                    }
                }

                _uiState.update { cur ->
                    cur.copy(
                        isAiGenerating = false,
                        chatMessages = cur.chatMessages.map { msg ->
                            if (msg.id == assistantPlaceholder.id) msg.copy(isStreaming = false) else msg
                        }
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update { cur ->
                    cur.copy(
                        isAiGenerating = false,
                        chatMessages = cur.chatMessages.map { msg ->
                            if (msg.id == assistantPlaceholder.id) {
                                msg.copy(isStreaming = false, error = e.message ?: "請求失敗")
                            } else {
                                msg
                            }
                        }
                    )
                }
            }
        }
    }

    // --- UI Mode & Settings Actions ---

    fun toggleFullscreen() {
        _uiState.update { it.copy(isFullscreen = !it.isFullscreen) }
    }

    fun toggleFocusMode() {
        val currentEditor = _uiState.value.settings.editor
        val updatedEditor = currentEditor.copy(focusModeEnabled = !currentEditor.focusModeEnabled)
        _uiState.update { it.copy(settings = it.settings.copy(editor = updatedEditor)) }
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(editor = updatedEditor) }
        }
        showTransientStatus(
            if (updatedEditor.focusModeEnabled) "已開啟專注模式（居中聚焦）" else "已關閉專注模式"
        )
    }

    fun togglePreviewMode() {
        _uiState.update { it.copy(isPreviewMode = !it.isPreviewMode) }
    }

    fun openSettings(initialTab: Int = 0) {
        _uiState.update {
            it.copy(
                showSettings = true,
                showAiSheet = false,
                settingsInitialTab = initialTab,
                webDavTestResult = null,
                aiTestResult = null
            )
        }
    }

    fun closeSettings() {
        _uiState.update { it.copy(showSettings = false) }
    }

    fun updateEditorSettings(editor: EditorSettings) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(editor = editor) }
        }
    }

    fun updateWebDavConfig(config: WebDavConfig) {
        _uiState.update { it.copy(settings = it.settings.copy(webDav = config)) }
        reconcileWebDavSyncScheduler(config)
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(webDav = config) }
            showTransientStatus("WebDAV 設定已儲存（${config.syncPolicyShortLabel}）")
        }
    }

    fun testWebDavConnection(config: WebDavConfig) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingWebDav = true, webDavTestResult = null) }
            val result = webDavClient.testConnection(config)
            _uiState.update {
                it.copy(
                    isTestingWebDav = false,
                    webDavTestResult = result.fold(
                        onSuccess = { msg -> "✓ $msg" },
                        onFailure = { err -> "✗ ${err.message}" }
                    )
                )
            }
        }
    }

    // --- WebDAV Remote Folder Browser Actions ---

    fun openWebDavFolderBrowser(draftConfig: WebDavConfig) {
        activeBrowserConfig = draftConfig
        val initialPath = draftConfig.displayRemoteFolderPath
        _uiState.update {
            it.copy(
                webDavBrowserState = WebDavFolderBrowserState(
                    isOpen = true,
                    currentPath = initialPath,
                    folders = emptyList(),
                    isLoading = true,
                    error = null
                )
            )
        }
        loadWebDavBrowserDirectory(initialPath, fallbackToRootOnFailure = initialPath != "/")
    }

    fun navigateWebDavBrowser(path: String) {
        val normalized = path.trim().trim('/').let { if (it.isEmpty()) "/" else "/$it" }
        loadWebDavBrowserDirectory(normalized, fallbackToRootOnFailure = false)
    }

    fun navigateWebDavBrowserUp() {
        val current = _uiState.value.webDavBrowserState.currentPath.trim().trim('/')
        if (current.isEmpty()) return
        val parent = current.substringBeforeLast('/', "")
        val parentPath = if (parent.isEmpty()) "/" else "/$parent"
        loadWebDavBrowserDirectory(parentPath, fallbackToRootOnFailure = false)
    }

    fun refreshWebDavBrowser() {
        val current = _uiState.value.webDavBrowserState.currentPath
        loadWebDavBrowserDirectory(current, fallbackToRootOnFailure = false)
    }

    fun createWebDavRemoteFolder(folderName: String) {
        val config = activeBrowserConfig ?: _uiState.value.settings.webDav
        val parentPath = _uiState.value.webDavBrowserState.currentPath
        webDavBrowseJob?.cancel()
        webDavBrowseJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    webDavBrowserState = it.webDavBrowserState.copy(
                        isCreatingFolder = true,
                        error = null
                    )
                )
            }
            val created = webDavClient.createRemoteSubfolder(config, parentPath, folderName)
            created.onSuccess { newFolderPath ->
                _uiState.update {
                    it.copy(
                        webDavBrowserState = it.webDavBrowserState.copy(isCreatingFolder = false)
                    )
                }
                showTransientStatus("已於雲端建立資料夾：$newFolderPath")
                loadWebDavBrowserDirectory(newFolderPath, fallbackToRootOnFailure = false)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        webDavBrowserState = it.webDavBrowserState.copy(
                            isCreatingFolder = false,
                            error = err.message ?: "建立雲端資料夾失敗"
                        )
                    )
                }
            }
        }
    }

    fun selectWebDavBrowserFolder(selectedPath: String) {
        val normalized = selectedPath.trim().trim('/').let { if (it.isEmpty()) "/" else "/$it" }
        val baseConfig = activeBrowserConfig ?: _uiState.value.settings.webDav
        val updated = baseConfig.copy(remoteRootPath = normalized)
        activeBrowserConfig = null
        _uiState.update {
            it.copy(
                webDavBrowserState = WebDavFolderBrowserState(isOpen = false),
                settings = it.settings.copy(webDav = updated)
            )
        }
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(webDav = updated) }
            showTransientStatus("已指定 WebDAV 同步資料夾：$normalized")
        }
    }

    fun closeWebDavFolderBrowser() {
        webDavBrowseJob?.cancel()
        activeBrowserConfig = null
        _uiState.update {
            it.copy(webDavBrowserState = WebDavFolderBrowserState(isOpen = false))
        }
    }

    private fun loadWebDavBrowserDirectory(path: String, fallbackToRootOnFailure: Boolean) {
        val config = activeBrowserConfig ?: _uiState.value.settings.webDav
        val normalized = path.trim().trim('/').let { if (it.isEmpty()) "/" else "/$it" }
        webDavBrowseJob?.cancel()
        webDavBrowseJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    webDavBrowserState = it.webDavBrowserState.copy(
                        isOpen = true,
                        currentPath = normalized,
                        isLoading = true,
                        error = null
                    )
                )
            }
            val result = webDavClient.listRemoteFolders(config, normalized)
            result.onSuccess { folders ->
                _uiState.update {
                    it.copy(
                        webDavBrowserState = it.webDavBrowserState.copy(
                            currentPath = normalized,
                            folders = folders,
                            isLoading = false,
                            error = null
                        )
                    )
                }
            }.onFailure { err ->
                if (fallbackToRootOnFailure && normalized != "/") {
                    loadWebDavBrowserDirectory("/", fallbackToRootOnFailure = false)
                } else {
                    _uiState.update {
                        it.copy(
                            webDavBrowserState = it.webDavBrowserState.copy(
                                currentPath = normalized,
                                folders = emptyList(),
                                isLoading = false,
                                error = err.message ?: "讀取雲端資料夾失敗"
                            )
                        )
                    }
                }
            }
        }
    }

    // --- Library Full-Text Search Actions ---

    fun updateLibrarySearchQuery(query: String) {
        _uiState.update {
            it.copy(
                librarySearchQuery = query,
                isSearchingLibrary = query.isNotBlank(),
                librarySearchResults = if (query.isBlank()) emptyList() else it.librarySearchResults
            )
        }
        librarySearchJob?.cancel()
        if (query.isBlank()) return

        librarySearchJob = viewModelScope.launch {
            delay(150)
            executeLibrarySearch(query)
        }
    }

    private fun refreshActiveLibrarySearch() {
        val query = _uiState.value.librarySearchQuery
        if (query.isBlank()) return
        librarySearchJob?.cancel()
        librarySearchJob = viewModelScope.launch {
            executeLibrarySearch(query)
        }
    }

    private suspend fun executeLibrarySearch(query: String) {
        val state = _uiState.value
        val activeUnsavedPath = if (state.hasUnsavedChanges) state.activeFilePath else null
        val activeUnsavedContent = if (state.hasUnsavedChanges) state.textFieldValue.text else null
        val results = localRepo.searchAllFiles(
            query = query,
            activeUnsavedPath = activeUnsavedPath,
            activeUnsavedContent = activeUnsavedContent
        )
        // Guard against stale results if query changed while scanning disk
        if (_uiState.value.librarySearchQuery == query) {
            _uiState.update {
                it.copy(
                    librarySearchResults = results,
                    isSearchingLibrary = false
                )
            }
        }
    }

    fun selectAiProfile(profileId: String) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(activeAiProfileId = profileId) }
        }
    }

    fun saveAiProfile(profile: AiProfile) {
        viewModelScope.launch {
            settingsRepo.updateSettings { current ->
                val exists = current.aiProfiles.any { it.id == profile.id }
                val updatedList = if (exists) {
                    current.aiProfiles.map { if (it.id == profile.id) profile else it }
                } else {
                    current.aiProfiles + profile
                }
                current.copy(aiProfiles = updatedList, activeAiProfileId = profile.id)
            }
            showTransientStatus("AI 模型配置已儲存")
        }
    }

    fun deleteAiProfile(profileId: String) {
        viewModelScope.launch {
            settingsRepo.updateSettings { current ->
                val remaining = current.aiProfiles.filterNot { it.id == profileId }
                if (remaining.isEmpty()) current
                else current.copy(
                    aiProfiles = remaining,
                    activeAiProfileId = if (current.activeAiProfileId == profileId) remaining.first().id else current.activeAiProfileId
                )
            }
        }
    }

    fun testAiProfile(profile: AiProfile) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingAi = true, aiTestResult = null) }
            val res = aiService.testConnection(profile)
            _uiState.update {
                it.copy(
                    isTestingAi = false,
                    aiTestResult = res.fold(
                        onSuccess = { msg -> "✓ $msg" },
                        onFailure = { err -> "✗ ${err.message}" }
                    )
                )
            }
        }
    }

    // --- OTA Update Actions ---

    fun updateOtaConfig(config: UpdateConfig, showSavedNotice: Boolean = true) {
        val cleaned = config.copy(githubToken = GitHubUpdateService.sanitizeToken(config.githubToken))
        _uiState.update { it.copy(settings = it.settings.copy(update = cleaned)) }
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(update = cleaned) }
            if (showSavedNotice) {
                showTransientStatus("更新設定已儲存")
            }
        }
    }

    fun checkForUpdates(manual: Boolean = true) {
        val currentOta = _uiState.value.otaUpdateState
        if (currentOta is OtaUpdateState.Downloading) {
            if (manual) {
                _uiState.update { it.copy(showUpdateDialog = true) }
            }
            return
        }

        updateCheckJob?.cancel()
        updateCheckJob = viewModelScope.launch {
            if (manual) {
                _uiState.update { it.copy(otaUpdateState = OtaUpdateState.Checking) }
            }
            val updateCfg = if (manual) {
                _uiState.value.settings.update
            } else {
                settingsRepo.getSettings().update
            }

            val result = updateService.checkForUpdate(
                currentVersion = BuildConfig.VERSION_NAME,
                githubToken = updateCfg.githubToken
            )

            result.onSuccess { checkResult ->
                when (checkResult) {
                    is UpdateCheckResult.UpToDate -> {
                        _uiState.update {
                            it.copy(
                                otaUpdateState = OtaUpdateState.UpToDate(
                                    currentVersion = checkResult.currentVersion,
                                    checkedAtMillis = System.currentTimeMillis()
                                )
                            )
                        }
                        if (manual) {
                            showTransientStatus("目前已是最新版本 v${checkResult.currentVersion}")
                        }
                    }

                    is UpdateCheckResult.UpdateAvailable -> {
                        val info = checkResult.info
                        val skippedOnStartup = !manual &&
                            updateCfg.ignoredVersion.isNotBlank() &&
                            updateCfg.ignoredVersion == info.latestVersion
                        _uiState.update {
                            it.copy(
                                otaUpdateState = OtaUpdateState.UpdateAvailable(info),
                                showUpdateDialog = !skippedOnStartup
                            )
                        }
                    }
                }
            }.onFailure { err ->
                if (manual) {
                    _uiState.update {
                        it.copy(
                            otaUpdateState = OtaUpdateState.Error(
                                message = err.message ?: "檢查更新失敗，請確認網路連線"
                            )
                        )
                    }
                }
            }
        }
    }

    fun openUpdateDialog() {
        _uiState.update { it.copy(showUpdateDialog = true) }
    }

    fun dismissUpdateDialog() {
        _uiState.update { it.copy(showUpdateDialog = false) }
    }

    fun ignoreUpdateVersion(version: String) {
        val updated = _uiState.value.settings.update.copy(ignoredVersion = version)
        _uiState.update {
            it.copy(
                settings = it.settings.copy(update = updated),
                showUpdateDialog = false
            )
        }
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(update = updated) }
            showTransientStatus("已略過 v$version，隨時可於設定手動檢查")
        }
    }

    fun clearIgnoredUpdateVersion() {
        val updated = _uiState.value.settings.update.copy(ignoredVersion = "")
        updateOtaConfig(updated, showSavedNotice = false)
        showTransientStatus("已清除略過版本記錄")
    }

    fun startUpdateDownload(info: AppUpdateInfo) {
        if (updateDownloadJob?.isActive == true) return
        val token = _uiState.value.settings.update.githubToken

        _uiState.update {
            it.copy(
                showUpdateDialog = true,
                otaUpdateState = OtaUpdateState.Downloading(
                    info = info,
                    downloadedBytes = 0L,
                    totalBytes = info.fileSizeBytes,
                    stageLabel = "正在連線至 GitHub…"
                )
            )
        }

        updateDownloadJob = viewModelScope.launch {
            try {
                val res = updateService.downloadUpdate(
                    info = info,
                    targetDir = otaCacheDir,
                    githubToken = token
                ) { downloaded, total, stage ->
                    _uiState.update {
                        it.copy(
                            otaUpdateState = OtaUpdateState.Downloading(
                                info = info,
                                downloadedBytes = downloaded,
                                totalBytes = total,
                                stageLabel = stage
                            )
                        )
                    }
                }

                res.onSuccess { apkFile ->
                    launchApkInstall(info, apkFile)
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            showUpdateDialog = true,
                            otaUpdateState = OtaUpdateState.Error(
                                message = err.message ?: "下載更新失敗",
                                info = info
                            )
                        )
                    }
                }
            } catch (ce: CancellationException) {
                _uiState.update {
                    it.copy(
                        otaUpdateState = OtaUpdateState.UpdateAvailable(info),
                        showUpdateDialog = false
                    )
                }
                showTransientStatus("已取消下載更新")
                throw ce
            }
        }
    }

    fun cancelUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
    }

    fun installReadyApk() {
        val current = _uiState.value.otaUpdateState as? OtaUpdateState.ReadyToInstall ?: return
        launchApkInstall(current.info, File(current.apkFilePath))
    }

    fun openUnknownSourcesSettings() {
        val opened = ApkInstaller.openUnknownSourcesSettings(getApplication())
        if (!opened) {
            showTransientStatus("無法開啟系統安裝權限設定頁，請於系統設定手動允許安裝未知應用")
        }
    }

    fun refreshInstallPermissionState() {
        val current = _uiState.value.otaUpdateState as? OtaUpdateState.ReadyToInstall ?: return
        if (current.needsInstallPermission && ApkInstaller.canRequestPackageInstalls(getApplication())) {
            _uiState.update {
                it.copy(otaUpdateState = current.copy(needsInstallPermission = false))
            }
        }
    }

    private fun launchApkInstall(info: AppUpdateInfo, apkFile: File) {
        when (val launchResult = ApkInstaller.installApk(getApplication(), apkFile)) {
            ApkInstallLaunchResult.Launched -> {
                _uiState.update {
                    it.copy(
                        otaUpdateState = OtaUpdateState.ReadyToInstall(
                            info = info,
                            apkFilePath = apkFile.absolutePath,
                            needsInstallPermission = false
                        )
                    )
                }
                showTransientStatus("更新檔下載完成，正在啟動系統安裝…")
            }

            ApkInstallLaunchResult.PermissionRequired -> {
                _uiState.update {
                    it.copy(
                        showUpdateDialog = true,
                        otaUpdateState = OtaUpdateState.ReadyToInstall(
                            info = info,
                            apkFilePath = apkFile.absolutePath,
                            needsInstallPermission = true
                        )
                    )
                }
            }

            is ApkInstallLaunchResult.Failed -> {
                _uiState.update {
                    it.copy(
                        showUpdateDialog = true,
                        otaUpdateState = OtaUpdateState.Error(
                            message = launchResult.reason,
                            info = info
                        )
                    )
                }
            }
        }
    }

    private fun showTransientStatus(message: String) {
        bannerJob?.cancel()
        _uiState.update { it.copy(statusBanner = message) }
        bannerJob = viewModelScope.launch {
            delay(3200)
            _uiState.update { it.copy(statusBanner = null) }
        }
    }
}
