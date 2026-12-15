package com.typehush.writer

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
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.typehush.writer.ui.MainUiState
import com.typehush.writer.ui.MainViewModel
import com.typehush.writer.ui.ai.AiAssistantSheet
import com.typehush.writer.ui.components.ConflictResolutionDialog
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
}

@Composable
private fun TypeHushApp(
    state: MainUiState,
    viewModel: MainViewModel
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    if (state.showSettings) {
        BackHandler { viewModel.closeSettings() }
        SettingsScreen(
            settings = state.settings,
            initialTab = state.settingsInitialTab,
            isTestingWebDav = state.isTestingWebDav,
            webDavTestResult = state.webDavTestResult,
            isTestingAi = state.isTestingAi,
            aiTestResult = state.aiTestResult,
            onBack = viewModel::closeSettings,
            onUpdateEditor = viewModel::updateEditorSettings,
            onUpdateWebDav = viewModel::updateWebDavConfig,
            onTestWebDav = viewModel::testWebDavConnection,
            onSyncNow = { viewModel.syncAllWebDav(silent = false) },
            onSelectAiProfile = viewModel::selectAiProfile,
            onSaveAiProfile = viewModel::saveAiProfile,
            onDeleteAiProfile = viewModel::deleteAiProfile,
            onTestAiProfile = viewModel::testAiProfile
        )
        return
    }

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
