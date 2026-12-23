package com.typehush.writer

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val palette = state.settings.editor.theme.toPalette()

            // Synchronize Android system bars (Immersive Fullscreen + Light/Dark status icons)
            LaunchedEffect(state.isFullscreen, palette.isDark) {
                val controller = WindowInsetsControllerCompat(window, window.decorView)
                controller.isAppearanceLightStatusBars = !palette.isDark
                controller.isAppearanceLightNavigationBars = !palette.isDark
                if (state.isFullscreen) {
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }

            TypeHushTheme(readerTheme = state.settings.editor.theme) {
                TypeHushApp(state = state, viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshInstallPermissionState()
    }
}

@Composable
private fun TypeHushApp(
    state: MainUiState,
    viewModel: MainViewModel
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val openExternalUrl: (String) -> Unit = { url ->
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    if (state.showSettings) {
        BackHandler { viewModel.closeSettings() }
        SettingsScreen(
            settings = state.settings,
            initialTab = state.settingsInitialTab,
            isTestingWebDav = state.isTestingWebDav,
            webDavTestResult = state.webDavTestResult,
            isTestingAi = state.isTestingAi,
            aiTestResult = state.aiTestResult,
            otaUpdateState = state.otaUpdateState,
            onBack = viewModel::closeSettings,
            onUpdateEditor = viewModel::updateEditorSettings,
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
        // Press Back to exit Fullscreen Focus Mode naturally
        BackHandler(enabled = state.isFullscreen) {
            viewModel.toggleFullscreen()
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = !state.isFullscreen,
            drawerContent = {
                ChapterTreeDrawer(
                    tree = state.tree,
                    activeFilePath = state.activeFilePath,
                    webDavEnabled = state.settings.webDav.enabled,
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
                hasActiveFile = state.activeFilePath != null,
                textFieldValue = state.textFieldValue,
                stats = state.stats,
                editorSettings = state.settings.editor,
                isFullscreen = state.isFullscreen,
                isPreviewMode = state.isPreviewMode,
                canUndo = state.canUndo,
                canRedo = state.canRedo,
                syncIndicator = state.topSyncIndicator,
                statusMessage = state.statusBanner,
                onValueChange = viewModel::onEditorValueChange,
                onToolbarAction = viewModel::handleToolbarAction,
                onOpenDrawer = { scope.launch { drawerState.open() } },
                onCreateFirstChapter = { title -> viewModel.createChapter(null, title) },
                onOpenWebDavSettings = { viewModel.openSettings(initialTab = 1) },
                onToggleFullscreen = viewModel::toggleFullscreen,
                onTogglePreview = viewModel::togglePreviewMode,
                onOpenAiAssistant = viewModel::openAiSheet,
                onTriggerSync = { viewModel.syncAllWebDav(silent = false) },
                onOpenSettings = { viewModel.openSettings(0) }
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
