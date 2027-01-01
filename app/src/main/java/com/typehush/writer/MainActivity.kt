package com.typehush.writer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.KeyEvent
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.typehush.writer.data.input.HardwareKeyboardMonitor
import com.typehush.writer.data.input.HardwareKeyboardStatus
import com.typehush.writer.data.input.ImeLanguageHelper
import com.typehush.writer.data.input.SystemImeStatus
import com.typehush.writer.data.system.DoNotDisturbController
import com.typehush.writer.domain.LoreExportFormat
import com.typehush.writer.domain.LoreImportMode
import com.typehush.writer.ui.MainUiState
import com.typehush.writer.ui.MainViewModel
import com.typehush.writer.ui.ai.AiAssistantSheet
import com.typehush.writer.ui.components.ConflictResolutionDialog
import com.typehush.writer.ui.components.OtaUpdateDialog
import com.typehush.writer.ui.components.WebDavFolderPickerDialog
import com.typehush.writer.ui.drawer.ChapterTreeDrawer
import com.typehush.writer.ui.editor.EditorScreen
import com.typehush.writer.ui.settings.SettingsScreen
import com.typehush.writer.ui.theme.TypeHushTheme
import com.typehush.writer.ui.theme.toPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private lateinit var hardwareKeyboardMonitor: HardwareKeyboardMonitor
    private lateinit var doNotDisturbController: DoNotDisturbController
    private val systemImeStatus = MutableStateFlow(SystemImeStatus())
    private val dndPolicyAccessGranted = MutableStateFlow(false)
    private val isAppInForeground = MutableStateFlow(true)
    private val isDoNotDisturbActive = MutableStateFlow(false)
    private var imeSettingsObserver: ContentObserver? = null
    private var wentToBackground: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)

        hardwareKeyboardMonitor = HardwareKeyboardMonitor(applicationContext).also {
            it.start()
        }
        doNotDisturbController = DoNotDisturbController(applicationContext)
        refreshSystemImeStatus()
        refreshDndAccessState()
        registerImeSettingsObserver()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val hwStatus by hardwareKeyboardMonitor.status.collectAsStateWithLifecycle()
            val imeStatus by systemImeStatus.collectAsStateWithLifecycle()
            val hasDndAccess by dndPolicyAccessGranted.collectAsStateWithLifecycle()
            val appForeground by isAppInForeground.collectAsStateWithLifecycle()
            val dndActive by isDoNotDisturbActive.collectAsStateWithLifecycle()
            val effectiveHwConnected = hwStatus.isConnected || state.settings.editor.forceHardwareKeyboardMode
            val palette = state.settings.editor.theme.toPalette()

            val isFocusModeActive = state.activeFilePath != null &&
                !state.isPreviewMode &&
                state.settings.editor.focusModeEnabled
            val isPomeraDedicatedFocus = isFocusModeActive && state.settings.editor.pomeraFocusMachineMode
            val immersiveActive = state.isFullscreen || isPomeraDedicatedFocus

            // Synchronize Android system bars (Immersive Fullscreen + Pomera Dedicated Focus Mode)
            LaunchedEffect(immersiveActive, palette.isDark) {
                val controller = WindowInsetsControllerCompat(window, window.decorView)
                controller.isAppearanceLightStatusBars = !palette.isDark
                controller.isAppearanceLightNavigationBars = !palette.isDark
                if (immersiveActive) {
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }

            // Keep screen awake like a dedicated Pomera DM250 writing machine during Pomera Focus Mode
            LaunchedEffect(isPomeraDedicatedFocus) {
                if (isPomeraDedicatedFocus) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            // Optional user-controlled Android Do Not Disturb (default OFF; restores on app exit)
            val shouldSilenceNotifications = DoNotDisturbController.shouldEnableDoNotDisturb(
                mode = state.settings.editor.doNotDisturbMode,
                isFocusModeActive = isFocusModeActive,
                isAppInForeground = appForeground
            )
            LaunchedEffect(shouldSilenceNotifications, hasDndAccess) {
                isDoNotDisturbActive.value = if (hasDndAccess) {
                    doNotDisturbController.applyDesiredState(shouldSilenceNotifications)
                } else {
                    false
                }
            }

            // Only suppress soft IME when Android officially recognizes a standard physical keyboard
            // (where Gboard enters floating-pill mode) or when the user explicitly enables manual override.
            // Non-standard BLE keyboards (where Android Physical Keyboard = Not connected) remain fully
            // usable without fighting Gboard's IME window.
            val suppressSoftIme = HardwareKeyboardStatus.shouldSuppressSoftVirtualKeyboard(
                recognition = hwStatus.recognition,
                hideVirtualKeyboardSetting = state.settings.editor.hideVirtualKeyboardWithHardwareKeyboard,
                forceHardwareKeyboardMode = state.settings.editor.forceHardwareKeyboardMode
            )
            LaunchedEffect(suppressSoftIme) {
                applyWindowSoftInputMode(suppressSoftIme)
                if (suppressSoftIme) {
                    hideSoftKeyboardSafely()
                }
            }

            TypeHushTheme(readerTheme = state.settings.editor.theme) {
                TypeHushApp(
                    state = state,
                    viewModel = viewModel,
                    hardwareKeyboardStatus = hwStatus,
                    systemImeStatus = imeStatus,
                    effectiveHardwareKeyboardConnected = effectiveHwConnected,
                    shouldSuppressVirtualKeyboard = suppressSoftIme,
                    hasDndPolicyAccess = hasDndAccess,
                    isDoNotDisturbActive = dndActive,
                    onRequestHideSoftKeyboard = ::hideSoftKeyboardSafely,
                    onOpenSystemImePicker = {
                        ImeLanguageHelper.showInputMethodPicker(this@MainActivity)
                    },
                    onOpenPhysicalKeyboardSettings = {
                        ImeLanguageHelper.openPhysicalKeyboardSettings(this@MainActivity)
                    },
                    onOpenDndPolicySettings = {
                        doNotDisturbController.openPolicyAccessSettings()
                    }
                )
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (::hardwareKeyboardMonitor.isInitialized && event.action == KeyEvent.ACTION_DOWN) {
            hardwareKeyboardMonitor.notifyHardwareKeyEvent(event)
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onStart() {
        super.onStart()
        isAppInForeground.value = true
        if (wentToBackground) {
            wentToBackground = false
            viewModel.onAppForegrounded()
        }
    }

    override fun onResume() {
        super.onResume()
        hardwareKeyboardMonitor.refresh()
        refreshSystemImeStatus()
        refreshDndAccessState()
        viewModel.refreshInstallPermissionState()
    }

    override fun onPause() {
        viewModel.flushLocalSaveImmediately()
        super.onPause()
    }

    override fun onStop() {
        wentToBackground = true
        isAppInForeground.value = false
        if (::doNotDisturbController.isInitialized) {
            doNotDisturbController.restoreIfSilenced()
            isDoNotDisturbActive.value = false
        }
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            refreshSystemImeStatus()
            refreshDndAccessState()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        hardwareKeyboardMonitor.onConfigurationChanged(newConfig)
        refreshSystemImeStatus()
    }

    override fun onDestroy() {
        viewModel.flushLocalSaveImmediately()
        if (::doNotDisturbController.isInitialized) {
            doNotDisturbController.restoreIfSilenced()
        }
        imeSettingsObserver?.let {
            runCatching { contentResolver.unregisterContentObserver(it) }
        }
        imeSettingsObserver = null
        hardwareKeyboardMonitor.stop()
        super.onDestroy()
    }

    private fun refreshDndAccessState() {
        if (::doNotDisturbController.isInitialized) {
            dndPolicyAccessGranted.value = doNotDisturbController.hasPolicyAccess()
        }
    }

    private fun registerImeSettingsObserver() {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                refreshSystemImeStatus()
            }
        }
        imeSettingsObserver = observer
        runCatching {
            contentResolver.registerContentObserver(
                Settings.Secure.getUriFor("show_ime_with_hard_keyboard"),
                false,
                observer
            )
            contentResolver.registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.DEFAULT_INPUT_METHOD),
                false,
                observer
            )
        }
    }

    private fun refreshSystemImeStatus() {
        systemImeStatus.value = ImeLanguageHelper.readSystemImeStatus(applicationContext)
    }

    @Suppress("DEPRECATION")
    private fun applyWindowSoftInputMode(suppressSoftIme: Boolean) {
        if (suppressSoftIme) {
            window.setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            )
        } else {
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
    }

    private fun hideSoftKeyboardSafely() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val token = currentFocus?.windowToken ?: window.decorView.windowToken
        imm?.hideSoftInputFromWindow(token, 0)
        WindowInsetsControllerCompat(window, window.decorView).hide(WindowInsetsCompat.Type.ime())
    }
}

@Composable
private fun TypeHushApp(
    state: MainUiState,
    viewModel: MainViewModel,
    hardwareKeyboardStatus: HardwareKeyboardStatus,
    systemImeStatus: SystemImeStatus,
    effectiveHardwareKeyboardConnected: Boolean,
    shouldSuppressVirtualKeyboard: Boolean,
    hasDndPolicyAccess: Boolean,
    isDoNotDisturbActive: Boolean,
    onRequestHideSoftKeyboard: () -> Unit,
    onOpenSystemImePicker: () -> Unit,
    onOpenPhysicalKeyboardSettings: () -> Unit,
    onOpenDndPolicySettings: () -> Unit
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var pendingExportFormat by remember { mutableStateOf<LoreExportFormat?>(null) }
    var pendingImportMode by remember { mutableStateOf(LoreImportMode.OVERWRITE) }

    val exportDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val format = pendingExportFormat
        pendingExportFormat = null
        if (uri != null && format != null) {
            scope.launch {
                runCatching {
                    val (fileName, content) = viewModel.buildLoreExportPayload(format)
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(content.toByteArray(Charsets.UTF_8))
                        } ?: error("無法開啟寫入串流")
                    }
                    viewModel.showTransientStatus("已匯出：$fileName")
                }.onFailure { err ->
                    viewModel.showTransientStatus("匯出失敗：${err.message ?: "未知錯誤"}")
                }
            }
        }
    }

    val importDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val mode = pendingImportMode
            scope.launch {
                runCatching {
                    val (displayName, content) = withContext(Dispatchers.IO) {
                        val name = resolveUriDisplayName(context, uri)
                        val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                            it.readText()
                        } ?: error("無法讀取檔案")
                        name to text
                    }
                    viewModel.importLoreText(
                        rawContent = content,
                        fallbackFileName = displayName,
                        mode = mode
                    )
                }.onFailure { err ->
                    viewModel.showTransientStatus("讀取檔案失敗：${err.message ?: "未知錯誤"}")
                }
            }
        }
    }

    val openExternalUrl: (String) -> Unit = { url ->
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    val isPomeraDedicatedFocus = state.activeFilePath != null &&
        !state.isPreviewMode &&
        state.settings.editor.focusModeEnabled &&
        state.settings.editor.pomeraFocusMachineMode

    if (state.showSettings) {
        BackHandler { viewModel.closeSettings() }
        SettingsScreen(
            settings = state.settings,
            initialTab = state.settingsInitialTab,
            hardwareKeyboardStatus = hardwareKeyboardStatus,
            systemImeStatus = systemImeStatus,
            hasDndPolicyAccess = hasDndPolicyAccess,
            pendingCloudUploadCount = state.pendingCloudUploadCount,
            isTestingWebDav = state.isTestingWebDav,
            webDavTestResult = state.webDavTestResult,
            isTestingAi = state.isTestingAi,
            aiTestResult = state.aiTestResult,
            otaUpdateState = state.otaUpdateState,
            onBack = viewModel::closeSettings,
            onUpdateEditor = viewModel::updateEditorSettings,
            onOpenSystemImePicker = onOpenSystemImePicker,
            onOpenPhysicalKeyboardSettings = onOpenPhysicalKeyboardSettings,
            onOpenDndPolicySettings = onOpenDndPolicySettings,
            onUpdateWebDav = viewModel::updateWebDavConfig,
            onTestWebDav = viewModel::testWebDavConnection,
            onBrowseWebDavFolders = viewModel::openWebDavFolderBrowser,
            onSyncNow = { viewModel.syncAllWebDav(silent = false) },
            onSelectAiProfile = viewModel::selectAiProfile,
            onSaveAiProfile = viewModel::saveAiProfile,
            onDeleteAiProfile = viewModel::deleteAiProfile,
            onTestAiProfile = viewModel::testAiProfile,
            onUpdateOtaConfig = { cfg -> viewModel.updateOtaConfig(cfg) },
            onCheckForUpdates = { viewModel.checkForUpdates(manual = true) },
            onStartUpdateDownload = viewModel::startUpdateDownload,
            onOpenUpdateDialog = viewModel::openUpdateDialog,
            onInstallReadyApk = viewModel::installReadyApk,
            onOpenWebUrl = openExternalUrl,
            onClearIgnoredVersion = viewModel::clearIgnoredUpdateVersion
        )
    } else {
        // Press Back to exit Fullscreen or Pomera Dedicated Focus Mode naturally
        BackHandler(enabled = state.isFullscreen || isPomeraDedicatedFocus) {
            if (isPomeraDedicatedFocus) {
                viewModel.toggleFocusMode()
            } else {
                viewModel.toggleFullscreen()
            }
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = !state.isFullscreen && !isPomeraDedicatedFocus,
            drawerContent = {
                ChapterTreeDrawer(
                    tree = state.tree,
                    activeFilePath = state.activeFilePath,
                    collapsedFolderPaths = state.settings.collapsedFolderPaths,
                    webDavEnabled = state.settings.webDav.enabled,
                    syncPolicyLabel = state.settings.webDav.syncPolicyShortLabel,
                    pendingUploadCount = state.pendingCloudUploadCount,
                    isSyncing = state.isSyncing,
                    lastSyncLabel = state.lastSyncLabel,
                    searchQuery = state.librarySearchQuery,
                    searchResults = state.librarySearchResults,
                    isSearching = state.isSearchingLibrary,
                    onSearchQueryChange = viewModel::updateLibrarySearchQuery,
                    onSelectSearchMatch = { path, start, end ->
                        viewModel.openFile(path, selectionStart = start, selectionEnd = end)
                        scope.launch { drawerState.close() }
                    },
                    onSelectFile = { path ->
                        viewModel.openFile(path)
                        scope.launch { drawerState.close() }
                    },
                    onToggleFolderCollapsed = viewModel::toggleFolderCollapsed,
                    onCreateChapter = { folder, title ->
                        viewModel.createChapter(folder, title)
                        scope.launch { drawerState.close() }
                    },
                    onCreateFolder = viewModel::createFolder,
                    onRenameNode = viewModel::renameNode,
                    onDeleteNode = viewModel::deleteNode,
                    onSyncNow = {
                        scope.launch { drawerState.close() }
                        viewModel.syncAllWebDav(silent = false)
                    },
                    onOpenSettings = {
                        scope.launch { drawerState.close() }
                        viewModel.openSettings(0)
                    }
                )
            }
        ) {
            EditorScreen(
                chapterTitle = state.activeFileName,
                activeFilePath = state.activeFilePath,
                hasActiveFile = state.activeFilePath != null,
                textFieldValue = state.textFieldValue,
                stats = state.stats,
                dailyWritingSummary = state.dailyWritingSummary,
                allWorkspaceFiles = state.allWorkspaceFiles,
                editorSettings = state.settings.editor,
                isFullscreen = state.isFullscreen,
                isPreviewMode = state.isPreviewMode,
                isSplitScreenOpen = state.isSplitScreenOpen,
                splitPaneFilePath = state.splitPaneFilePath,
                splitPaneTextFieldValue = state.splitPaneTextFieldValue,
                splitPaneStats = state.splitPaneStats,
                splitPaneHasUnsavedChanges = state.splitPaneHasUnsavedChanges,
                isHardwareKeyboardConnected = effectiveHardwareKeyboardConnected,
                shouldSuppressVirtualKeyboard = shouldSuppressVirtualKeyboard,
                isDoNotDisturbActive = isDoNotDisturbActive,
                systemImeStatus = systemImeStatus,
                canUndo = state.canUndo,
                canRedo = state.canRedo,
                syncIndicator = state.topSyncIndicator,
                statusMessage = state.statusBanner,
                onValueChange = viewModel::onEditorValueChange,
                onToolbarAction = viewModel::handleToolbarAction,
                onOpenDrawer = { scope.launch { drawerState.open() } },
                onCreateFirstChapter = { title -> viewModel.createChapter(null, title) },
                onOpenFile = { path -> viewModel.openFile(path) },
                onOpenWebDavSettings = { viewModel.openSettings(initialTab = 1) },
                onToggleFocusMode = viewModel::toggleFocusMode,
                onToggleFullscreen = viewModel::toggleFullscreen,
                onTogglePreview = viewModel::togglePreviewMode,
                onToggleSplitScreen = viewModel::toggleSplitScreen,
                onCloseSplitScreen = viewModel::closeSplitScreen,
                onSelectSplitLoreCategory = viewModel::openLoreCategoryInSplitPane,
                onSelectSplitFile = viewModel::openFileInSplitPane,
                onSplitPaneValueChange = viewModel::onSplitPaneValueChange,
                onUpdateDailyWordGoal = viewModel::updateDailyWordGoal,
                onExportLoreToFile = { format ->
                    scope.launch {
                        val (suggestedName, _) = viewModel.buildLoreExportPayload(format)
                        pendingExportFormat = format
                        exportDocumentLauncher.launch(suggestedName)
                    }
                },
                onCopyLoreExportToClipboard = { format ->
                    scope.launch {
                        runCatching {
                            val (label, payload) = viewModel.buildLoreExportPayload(format)
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText(label, payload))
                            viewModel.showTransientStatus("已複製到剪貼簿（共 ${payload.length} 字元）")
                        }.onFailure { err ->
                            viewModel.showTransientStatus("複製失敗：${err.message ?: "未知錯誤"}")
                        }
                    }
                },
                onImportLoreFromFile = { mode ->
                    pendingImportMode = mode
                    importDocumentLauncher.launch(
                        arrayOf("text/*", "application/json", "application/octet-stream", "*/*")
                    )
                },
                onImportLoreFromClipboard = { mode ->
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val clipText = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                    if (clipText.isBlank()) {
                        viewModel.showTransientStatus("剪貼簿目前為空白")
                    } else {
                        viewModel.importLoreText(
                            rawContent = clipText,
                            fallbackFileName = null,
                            mode = mode
                        )
                    }
                },
                onOpenAiAssistant = viewModel::openAiSheet,
                onTriggerSync = { viewModel.syncAllWebDav(silent = false) },
                onOpenSettings = { viewModel.openSettings(0) },
                onRequestHideSoftKeyboard = onRequestHideSoftKeyboard,
                onOpenSystemImePicker = onOpenSystemImePicker,
                onOpenPhysicalKeyboardSettings = onOpenPhysicalKeyboardSettings
            )
        }

        if (state.showAiSheet) {
            AiAssistantSheet(
                profiles = state.settings.aiProfiles,
                activeProfile = state.settings.activeAiProfile,
                messages = state.chatMessages,
                isGenerating = state.isAiGenerating,
                contextMode = state.aiContextMode,
                hasSelection = state.selectedText.isNotEmpty(),
                selectedCharCount = state.selectedText.length,
                onDismiss = viewModel::closeAiSheet,
                onSelectProfile = viewModel::selectAiProfile,
                onSelectContextMode = viewModel::setAiContextMode,
                onSendMessage = viewModel::sendAiMessage,
                onStopGenerating = viewModel::stopAiGeneration,
                onClearChat = viewModel::clearAiChat,
                onInsertAtCursor = { text ->
                    viewModel.insertAiTextAtCursor(text)
                    viewModel.closeAiSheet()
                },
                onReplaceSelection = { text ->
                    viewModel.replaceSelectionWithAiText(text)
                    viewModel.closeAiSheet()
                },
                onOpenAiSettings = { viewModel.openSettings(initialTab = 2) }
            )
        }

        state.conflicts.firstOrNull()?.let { conflict ->
            ConflictResolutionDialog(
                conflict = conflict,
                onResolve = { resolution -> viewModel.resolveConflict(conflict, resolution) },
                onDismiss = viewModel::dismissCurrentConflict
            )
        }
    }

    if (state.webDavBrowserState.isOpen) {
        WebDavFolderPickerDialog(
            browserState = state.webDavBrowserState,
            requireSpecificFolder = state.settings.webDav.syncSpecificFolderOnly,
            onNavigateTo = viewModel::navigateWebDavBrowser,
            onNavigateUp = viewModel::navigateWebDavBrowserUp,
            onRefresh = viewModel::refreshWebDavBrowser,
            onCreateSubfolder = viewModel::createWebDavRemoteFolder,
            onSelectCurrentFolder = viewModel::selectWebDavBrowserFolder,
            onDismiss = viewModel::closeWebDavFolderBrowser
        )
    }

    if (state.showUpdateDialog) {
        OtaUpdateDialog(
            state = state.otaUpdateState,
            hasGithubToken = state.settings.update.githubToken.isNotBlank(),
            onStartDownload = viewModel::startUpdateDownload,
            onCancelDownload = viewModel::cancelUpdateDownload,
            onInstallReadyApk = viewModel::installReadyApk,
            onOpenInstallPermission = viewModel::openUnknownSourcesSettings,
            onOpenWebUrl = openExternalUrl,
            onOpenUpdateSettings = { viewModel.openSettings(initialTab = 3) },
            onIgnoreVersion = viewModel::ignoreUpdateVersion,
            onDismiss = viewModel::dismissUpdateDialog
        )
    }
}

private fun resolveUriDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else {
                null
            }
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
}
