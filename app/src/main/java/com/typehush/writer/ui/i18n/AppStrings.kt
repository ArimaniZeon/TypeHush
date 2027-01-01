package com.typehush.writer.ui.i18n

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.typehush.writer.data.model.AppLanguage
import com.typehush.writer.data.model.CloudSyncProviderType
import com.typehush.writer.data.model.DoNotDisturbMode
import com.typehush.writer.data.model.EditorFontFamily
import com.typehush.writer.data.model.ReaderTheme
import com.typehush.writer.data.model.WebDavSyncMode
import com.typehush.writer.domain.LoreCategory
import com.typehush.writer.domain.LoreExportFormat
import com.typehush.writer.domain.LoreImportMode
import java.util.Locale

@Immutable
data class AppStrings(
    val resolvedLanguage: AppLanguage,
    // Common
    val cancel: String,
    val close: String,
    val done: String,
    val save: String,
    val create: String,
    val apply: String,
    val delete: String,
    val rename: String,
    val untitled: String,
    val settings: String,
    val back: String,
    // Editor & Status Bar
    val editorPlaceholder: String,
    val emptyWorkspaceTitle: String,
    val emptyWorkspaceBody: String,
    val createFirstChapter: String,
    val configureCloudSync: String,
    val createChapterTitle: String,
    val chapterNameLabel: String,
    val wordsUnit: String,
    val todayLabel: String,
    val focusTag: String,
    val dndTag: String,
    val splitBtn: String,
    val splitActiveBtn: String,
    val mdBtn: String,
    val menuBtn: String,
    val focusBtn: String,
    val exitFocusBtn: String,
    val toolbarBtn: String,
    val imeBtn: String,
    val hideSoftKbdHint: String,
    val searchDocPlaceholder: String,
    val searchDocTooltip: String,
    val toggleSplitTooltip: String,
    val toggleFocusTooltip: String,
    val togglePreviewTooltip: String,
    val aiAssistantTooltip: String,
    val fullscreenTooltip: String,
    val exitFullscreenTooltip: String,
    val syncNowTooltip: String,
    val chapterTreeTooltip: String,
    // Split Screen & Lore Transfer
    val otherFileMenu: String,
    val noOtherFiles: String,
    val importExportBtn: String,
    val savingEllipsis: String,
    val switchToMainHint: String,
    val splitPlaceholder: String,
    val loreTransferTitle: String,
    val exportForAiHeading: String,
    val exportFileBtn: String,
    val copyAllBtn: String,
    val importHeading: String,
    val importFormatHint: String,
    val pickFileImportBtn: String,
    val pasteClipboardImportBtn: String,
    // Overlays
    val commandPaletteTitle: String,
    val commandPaletteHint: String,
    val commandPaletteSearchPlaceholder: String,
    val quickSwitcherTitle: String,
    val quickSwitcherHint: String,
    val quickSwitcherPlaceholder: String,
    val noMatchingFiles: String,
    val mainBadge: String,
    val splitBadge: String,
    val openInSplitBtn: String,
    val dailyStatsTitle: String,
    val todayNetWordsPrefix: String,
    val grossAddedLabel: String,
    val currentDocLabel: String,
    val streakPrefix: String,
    val streakDaysUnit: String,
    val goalReachedTemplate: String,
    val goalRemainingTemplate: String,
    val last7DaysTitle: String,
    val dailyGoalTitle: String,
    val customGoalLabel: String,
    // Command Palette Items
    val cmdFocusOn: String,
    val cmdFocusOff: String,
    val cmdSplitOn: String,
    val cmdSplitOff: String,
    val cmdSwitchPaneFocus: String,
    val cmdQuickFile: String,
    val cmdLoreTransfer: String,
    val cmdDailyStats: String,
    val cmdSearchDoc: String,
    val cmdMarkdownPicker: String,
    val cmdNewChapter: String,
    val cmdOpenDrawer: String,
    val cmdSyncNow: String,
    val cmdPreviewOn: String,
    val cmdPreviewOff: String,
    val cmdAiAssistant: String,
    val cmdFullscreenOn: String,
    val cmdFullscreenOff: String,
    val cmdSettings: String,
    // Settings Tabs & Appearance
    val tabAppearance: String,
    val tabCloudSync: String,
    val tabAiModels: String,
    val tabUpdates: String,
    val sectionLanguage: String,
    val languageSystemOption: String,
    val sectionTheme: String,
    val sectionFontFamily: String,
    val fontSizeLabel: String,
    val lineHeightLabel: String,
    val horizontalPaddingLabel: String,
    val sectionWritingExperience: String,
    val focusModeSettingTitle: String,
    val focusModeSettingSubtitle: String,
    val dailyGoalSettingLabel: String,
    val typewriterSpaceTitle: String,
    val typewriterSpaceSubtitle: String,
    val fullscreenWordCountTitle: String,
    val fullscreenWordCountSubtitle: String,
    val sectionDnd: String,
    val dndNeedPermissionTitle: String,
    val dndNeedPermissionBody: String,
    val dndOpenPermissionBtn: String,
    val dndGrantedStatus: String,
    val sectionKeyboard: String,
    val shortcutsCheatSheetTitle: String,
    val shortcutsCheatSheetBody: String,
    // Cloud Sync Settings
    val cloudSyncTitle: String,
    val cloudProviderSection: String,
    val enableCloudSyncTitle: String,
    val enableCloudSyncSubtitle: String,
    val syncSpecificFolderOnlyTitle: String,
    val syncSpecificFolderOnlySubtitle: String,
    val remoteFolderLabel: String,
    val browseCloudFolderBtn: String,
    val testConnectionBtn: String,
    val saveCloudConfigBtn: String,
    val syncNowBtn: String,
    val syncStrategySection: String,
    val syncIntervalMinutesLabel: String,
    val tokenAccessLabel: String,
    val githubRepoLabel: String,
    val githubBranchLabel: String,
    val githubPatLabel: String,
    val webDavUrlLabel: String,
    val webDavUserLabel: String,
    val webDavPassLabel: String,
    // Drawer
    val libraryTitle: String,
    val searchLibraryPlaceholder: String,
    val newChapterBtn: String,
    val newFolderBtn: String,
    val emptyLibraryHint: String,
    // Markdown Toolbar
    val mdPickerTitle: String
) {
    fun themeName(theme: ReaderTheme): String = when (resolvedLanguage) {
        AppLanguage.TRADITIONAL_CHINESE -> when (theme) {
            ReaderTheme.WARM_PAPER -> "護眼米紙"
            ReaderTheme.EINK_LIGHT -> "墨水淺色"
            ReaderTheme.SAGE_EYE_CARE -> "護眼豆沙綠"
            ReaderTheme.OLED_DARK -> "深夜純黑"
            ReaderTheme.POMERA_DARK -> "墨黑專用"
        }
        AppLanguage.JAPANESE -> when (theme) {
            ReaderTheme.WARM_PAPER -> "生成り紙"
            ReaderTheme.EINK_LIGHT -> "E-Ink 明"
            ReaderTheme.SAGE_EYE_CARE -> "抹茶グリーン"
            ReaderTheme.OLED_DARK -> "純黒ダーク"
            ReaderTheme.POMERA_DARK -> "墨黒モノクロ"
        }
        AppLanguage.KOREAN -> when (theme) {
            ReaderTheme.WARM_PAPER -> "따뜻한 종이"
            ReaderTheme.EINK_LIGHT -> "전자잉크"
            ReaderTheme.SAGE_EYE_CARE -> "세이지 그린"
            ReaderTheme.OLED_DARK -> "OLED 블랙"
            ReaderTheme.POMERA_DARK -> "잉크 다크"
        }
        else -> when (theme) {
            ReaderTheme.WARM_PAPER -> "Warm Paper"
            ReaderTheme.EINK_LIGHT -> "E-Ink Light"
            ReaderTheme.SAGE_EYE_CARE -> "Sage Green"
            ReaderTheme.OLED_DARK -> "OLED Black"
            ReaderTheme.POMERA_DARK -> "Ink Dark"
        }
    }

    fun fontName(family: EditorFontFamily): String = when (resolvedLanguage) {
        AppLanguage.TRADITIONAL_CHINESE -> when (family) {
            EditorFontFamily.SERIF -> "宋體 / 襯線"
            EditorFontFamily.SANS_SERIF -> "黑體 / 無襯線"
            EditorFontFamily.MONOSPACE -> "等寬字體"
            EditorFontFamily.TYPEWRITER -> "仿打字機"
            EditorFontFamily.GOOGLE_OPEN -> "Google 開放字型"
            EditorFontFamily.MACOS_SYSTEM -> "macOS 預設風格"
        }
        AppLanguage.JAPANESE -> when (family) {
            EditorFontFamily.SERIF -> "明朝 / セリフ"
            EditorFontFamily.SANS_SERIF -> "ゴシック"
            EditorFontFamily.MONOSPACE -> "等幅"
            EditorFontFamily.TYPEWRITER -> "タイプライター"
            EditorFontFamily.GOOGLE_OPEN -> "Google オープン"
            EditorFontFamily.MACOS_SYSTEM -> "macOS 風"
        }
        AppLanguage.KOREAN -> when (family) {
            EditorFontFamily.SERIF -> "명조 / 세리프"
            EditorFontFamily.SANS_SERIF -> "고딕 / 산세리프"
            EditorFontFamily.MONOSPACE -> "고정폭"
            EditorFontFamily.TYPEWRITER -> "타자기체"
            EditorFontFamily.GOOGLE_OPEN -> "Google 오픈폰트"
            EditorFontFamily.MACOS_SYSTEM -> "macOS 기본 스타일"
        }
        else -> when (family) {
            EditorFontFamily.SERIF -> "Serif"
            EditorFontFamily.SANS_SERIF -> "Sans-Serif"
            EditorFontFamily.MONOSPACE -> "Monospace"
            EditorFontFamily.TYPEWRITER -> "Typewriter"
            EditorFontFamily.GOOGLE_OPEN -> "Google Open"
            EditorFontFamily.MACOS_SYSTEM -> "macOS Default"
        }
    }

    fun dndModeTitle(mode: DoNotDisturbMode): String = when (resolvedLanguage) {
        AppLanguage.TRADITIONAL_CHINESE -> mode.displayName
        AppLanguage.JAPANESE -> when (mode) {
            DoNotDisturbMode.OFF -> "オフ（既定）"
            DoNotDisturbMode.FOCUS_MODE_ONLY -> "フォーカスモード時のみ"
            DoNotDisturbMode.ALWAYS_IN_APP -> "執筆中は常にオン"
        }
        AppLanguage.KOREAN -> when (mode) {
            DoNotDisturbMode.OFF -> "끄기 (기본)"
            DoNotDisturbMode.FOCUS_MODE_ONLY -> "집중 모드에서만 켜기"
            DoNotDisturbMode.ALWAYS_IN_APP -> "집필 중 항상 켜기"
        }
        else -> when (mode) {
            DoNotDisturbMode.OFF -> "Off (Default)"
            DoNotDisturbMode.FOCUS_MODE_ONLY -> "Only in Focus Mode"
            DoNotDisturbMode.ALWAYS_IN_APP -> "Always While Writing"
        }
    }

    fun dndModeDescription(mode: DoNotDisturbMode): String = when (resolvedLanguage) {
        AppLanguage.TRADITIONAL_CHINESE -> mode.description
        AppLanguage.JAPANESE -> when (mode) {
            DoNotDisturbMode.OFF -> "Android の通知設定を変更しません"
            DoNotDisturbMode.FOCUS_MODE_ONLY -> "フォーカスモード中のみ通知をミュート（アラーム維持）、終了またはアプリ切替で自動復帰"
            DoNotDisturbMode.ALWAYS_IN_APP -> "TypeHush 利用中は通知をミュート（アラーム維持）、バックグラウンド移行時に自動復帰"
        }
        AppLanguage.KOREAN -> when (mode) {
            DoNotDisturbMode.OFF -> "Android 시스템 알림 설정을 변경하지 않습니다"
            DoNotDisturbMode.FOCUS_MODE_ONLY -> "집중 모드 동안 알림을 차단(알람 유지)하고, 종료하거나 앱을 나가면 자동 복원"
            DoNotDisturbMode.ALWAYS_IN_APP -> "TypeHush 사용 중 항상 알림을 차단(알람 유지)하며, 앱을 나가면 자동 복원"
        }
        else -> when (mode) {
            DoNotDisturbMode.OFF -> "Keep your normal Android notification behavior"
            DoNotDisturbMode.FOCUS_MODE_ONLY -> "Silence notifications & popups during Focus Mode (keeps alarms), auto-restoring on exit"
            DoNotDisturbMode.ALWAYS_IN_APP -> "Silence notifications & popups while TypeHush is open (keeps alarms), auto-restoring in background"
        }
    }

    fun loreCategoryShort(cat: LoreCategory): String = when (resolvedLanguage) {
        AppLanguage.TRADITIONAL_CHINESE -> cat.shortLabel
        AppLanguage.JAPANESE -> when (cat) {
            LoreCategory.CHARACTERS -> "登場人物"
            LoreCategory.OUTLINE -> "プロット"
            LoreCategory.WORLD -> "世界観"
            LoreCategory.FORESHADOWING -> "伏線"
        }
        AppLanguage.KOREAN -> when (cat) {
            LoreCategory.CHARACTERS -> "인물"
            LoreCategory.OUTLINE -> "줄거리"
            LoreCategory.WORLD -> "세계관"
            LoreCategory.FORESHADOWING -> "복선"
        }
        else -> when (cat) {
            LoreCategory.CHARACTERS -> "Cast"
            LoreCategory.OUTLINE -> "Outline"
            LoreCategory.WORLD -> "World"
            LoreCategory.FORESHADOWING -> "Plot Notes"
        }
    }

    fun loreExportName(format: LoreExportFormat): String = when (resolvedLanguage) {
        AppLanguage.TRADITIONAL_CHINESE -> format.displayName
        AppLanguage.JAPANESE -> when (format) {
            LoreExportFormat.AI_NOVEL_ORGANIZER_PACKAGE -> "全編＋設定集 AI 整理パック (.md)"
            LoreExportFormat.LORE_MARKDOWN -> "設定集のみエクスポート (.md)"
            LoreExportFormat.LORE_JSON -> "構造化設定集バンドル (.json)"
        }
        AppLanguage.KOREAN -> when (format) {
            LoreExportFormat.AI_NOVEL_ORGANIZER_PACKAGE -> "전체 소설+설정집 AI 정리 패키지 (.md)"
            LoreExportFormat.LORE_MARKDOWN -> "설정집만 내보내기 (.md)"
            LoreExportFormat.LORE_JSON -> "구조화 설정집 번들 (.json)"
        }
        else -> when (format) {
            LoreExportFormat.AI_NOVEL_ORGANIZER_PACKAGE -> "Full Novel + Notes AI Bundle (.md)"
            LoreExportFormat.LORE_MARKDOWN -> "Notes Only Markdown (.md)"
            LoreExportFormat.LORE_JSON -> "Structured Notes Bundle (.json)"
        }
    }

    fun loreExportDescription(format: LoreExportFormat): String = when (resolvedLanguage) {
        AppLanguage.TRADITIONAL_CHINESE -> format.description
        AppLanguage.JAPANESE -> when (format) {
            LoreExportFormat.AI_NOVEL_ORGANIZER_PACKAGE -> "全章・設定集・AI用プロンプトを一括出力。ChatGPT/Claude/Gemini に渡して人物表や矛盾チェックを整理できます"
            LoreExportFormat.LORE_MARKDOWN -> "人物・プロット・世界観・伏線を区切りマーカー付き Markdown で出力し、編集後そのまま再インポート可能"
            LoreExportFormat.LORE_JSON -> "全設定ファイルのパスと内容を JSON で完全バックアップ・一括復元できます"
        }
        AppLanguage.KOREAN -> when (format) {
            LoreExportFormat.AI_NOVEL_ORGANIZER_PACKAGE -> "모든 챕터, 설정집, 외부 AI 정리 프롬프트를 하나로 묶어 ChatGPT/Claude/Gemini에 바로 전달할 수 있습니다"
            LoreExportFormat.LORE_MARKDOWN -> "인물·줄거리·세계관·복선을 구분 마커가 포함된 Markdown으로 내보내어 쉽게 다시 가져올 수 있습니다"
            LoreExportFormat.LORE_JSON -> "모든 설정 파일 경로와 내용을 구조화된 JSON으로 백업 및 일괄 복원합니다"
        }
        else -> when (format) {
            LoreExportFormat.AI_NOVEL_ORGANIZER_PACKAGE -> "Bundles all chapters, notes, and a ready-made prompt for ChatGPT/Claude/Gemini to organize characters, timelines, and continuity checks"
            LoreExportFormat.LORE_MARKDOWN -> "Combines all reference notes into a marker-tagged Markdown file for easy editing and batch re-import"
            LoreExportFormat.LORE_JSON -> "Exports all note paths and contents as structured JSON for lossless backup or external tooling"
        }
    }

    fun loreImportModeName(mode: LoreImportMode): String = when (resolvedLanguage) {
        AppLanguage.TRADITIONAL_CHINESE -> mode.displayName
        AppLanguage.JAPANESE -> when (mode) {
            LoreImportMode.OVERWRITE -> "同名ファイルを上書き"
            LoreImportMode.APPEND -> "末尾に追記"
        }
        AppLanguage.KOREAN -> when (mode) {
            LoreImportMode.OVERWRITE -> "같은 파일 덮어쓰기"
            LoreImportMode.APPEND -> "문서 끝에 이어붙이기"
        }
        else -> when (mode) {
            LoreImportMode.OVERWRITE -> "Overwrite matching"
            LoreImportMode.APPEND -> "Append to end"
        }
    }

    fun syncModeTitle(mode: WebDavSyncMode): String = when (resolvedLanguage) {
        AppLanguage.TRADITIONAL_CHINESE -> mode.displayName
        AppLanguage.JAPANESE -> when (mode) {
            WebDavSyncMode.INTERVAL -> "定期バッチ送信（省通信）"
            WebDavSyncMode.MANUAL_ONLY -> "手動同期のみ（自動同期オフ）"
            WebDavSyncMode.REALTIME -> "編集後リアルタイム同期"
        }
        AppLanguage.KOREAN -> when (mode) {
            WebDavSyncMode.INTERVAL -> "주기적 일괄 푸시 (트래픽 절약)"
            WebDavSyncMode.MANUAL_ONLY -> "수동 동기화만 (자동 동기화 끔)"
            WebDavSyncMode.REALTIME -> "편집 직후 실시간 동기화"
        }
        else -> when (mode) {
            WebDavSyncMode.INTERVAL -> "Scheduled Batch Push"
            WebDavSyncMode.MANUAL_ONLY -> "Manual Sync Only"
            WebDavSyncMode.REALTIME -> "Real-Time Auto Sync"
        }
    }

    fun syncModeDescription(mode: WebDavSyncMode): String = when (resolvedLanguage) {
        AppLanguage.TRADITIONAL_CHINESE -> mode.description
        AppLanguage.JAPANESE -> when (mode) {
            WebDavSyncMode.INTERVAL -> "ローカルに頻繁に保存し、設定間隔ごとに変更分のみクラウドへ送信します"
            WebDavSyncMode.MANUAL_ONLY -> "自動同期を完全停止し、手動で「今すぐ同期」を押した時のみ同期します"
            WebDavSyncMode.REALTIME -> "ローカル保存の約 5 秒後に自動同期し、起動時にも自動取得します"
        }
        AppLanguage.KOREAN -> when (mode) {
            WebDavSyncMode.INTERVAL -> "로컬에 수시로 저장하고, 지정한 간격마다 변경된 파일만 클라우드로 전송합니다"
            WebDavSyncMode.MANUAL_ONLY -> "자동 동기화를 완전히 끄고, 사용자가 직접 동기화 버튼을 누를 때만 동기화합니다"
            WebDavSyncMode.REALTIME -> "로컬 저장 약 5초 후 자동 동기화하며, 앱 시작 시에도 자동으로 가져옵니다"
        }
        else -> when (mode) {
            WebDavSyncMode.INTERVAL -> "Saves densely to local storage and pushes changed files on your chosen interval"
            WebDavSyncMode.MANUAL_ONLY -> "Disables all automatic cloud sync; syncs only when you press Sync manually"
            WebDavSyncMode.REALTIME -> "Auto-syncs ~5 seconds after edits stop and pulls changes on startup"
        }
    }

    fun cloudProviderSetupHint(provider: CloudSyncProviderType): String = when (resolvedLanguage) {
        AppLanguage.TRADITIONAL_CHINESE -> when (provider) {
            CloudSyncProviderType.WEBDAV -> "支援堅果雲、Nextcloud、群暉／威聯通 NAS 等標準 WebDAV 伺服器。"
            CloudSyncProviderType.GOOGLE_DRIVE -> "使用 Google Drive API v3（Bearer OAuth2 Token）。連接後可瀏覽並指定單一雲端資料夾同步。"
            CloudSyncProviderType.ONEDRIVE -> "使用 Microsoft Graph OneDrive API（Bearer Access Token）。連接後可指定單一資料夾同步。"
            CloudSyncProviderType.DROPBOX -> "使用 Dropbox HTTP API v2（OAuth2 Access Token）。連接後可瀏覽並指定單一資料夾同步。"
            CloudSyncProviderType.GITHUB -> "直接同步至您的 GitHub 倉庫（填入 owner/repo、分支與 Personal Access Token），可限定只同步倉庫內單一資料夾。"
        }
        AppLanguage.JAPANESE -> when (provider) {
            CloudSyncProviderType.WEBDAV -> "Nextcloud、NAS、Jianguoyun など標準 WebDAV サーバーに対応しています。"
            CloudSyncProviderType.GOOGLE_DRIVE -> "Google Drive API v3（OAuth2 アクセストークン）で接続し、特定フォルダのみ同期できます。"
            CloudSyncProviderType.ONEDRIVE -> "Microsoft Graph OneDrive API（アクセストークン）で接続し、指定フォルダのみ同期できます。"
            CloudSyncProviderType.DROPBOX -> "Dropbox API v2（OAuth2 トークン）で接続し、指定フォルダのみ同期できます。"
            CloudSyncProviderType.GITHUB -> "GitHub リポジトリ（owner/repo、ブランチ、PAT）内の特定フォルダと Markdown を直接同期します。"
        }
        AppLanguage.KOREAN -> when (provider) {
            CloudSyncProviderType.WEBDAV -> "Nextcloud, NAS 등 표준 WebDAV 서버를 지원합니다."
            CloudSyncProviderType.GOOGLE_DRIVE -> "Google Drive API v3 (OAuth2 토큰)로 연결하여 지정한 단일 폴더만 동기화합니다."
            CloudSyncProviderType.ONEDRIVE -> "Microsoft Graph OneDrive API (액세스 토큰)로 연결하여 지정한 폴더만 동기화합니다."
            CloudSyncProviderType.DROPBOX -> "Dropbox API v2 (OAuth2 토큰)로 연결하여 지정한 폴더만 동기화합니다."
            CloudSyncProviderType.GITHUB -> "GitHub 저장소(owner/repo, 브랜치, PAT) 내 특정 폴더와 Markdown 파일을 직접 동기화합니다."
        }
        else -> when (provider) {
            CloudSyncProviderType.WEBDAV -> "Works with Nextcloud, NAS, Jianguoyun, and any standard WebDAV server."
            CloudSyncProviderType.GOOGLE_DRIVE -> "Connects via Google Drive API v3 (OAuth2 Bearer Token) and syncs strictly inside your chosen folder."
            CloudSyncProviderType.ONEDRIVE -> "Connects via Microsoft Graph OneDrive API (Bearer Token) with specific-folder sync."
            CloudSyncProviderType.DROPBOX -> "Connects via Dropbox API v2 (OAuth2 Access Token) with specific-folder sync."
            CloudSyncProviderType.GITHUB -> "Syncs Markdown files directly with a chosen folder inside your GitHub repository (owner/repo + branch + PAT)."
        }
    }

    companion object {
        /**
         * Resolves the effective language. When [selected] is [AppLanguage.SYSTEM],
         * matches Traditional Chinese, Japanese, or Korean from [deviceLocale], and
         * defaults to [AppLanguage.ENGLISH] for all other locales.
         */
        fun resolveLanguage(
            selected: AppLanguage,
            deviceLocale: Locale = Locale.getDefault()
        ): AppLanguage {
            if (selected != AppLanguage.SYSTEM) return selected
            val lang = deviceLocale.language.lowercase(Locale.US)
            val country = deviceLocale.country.uppercase(Locale.US)
            val script = deviceLocale.script
            return when {
                lang == "ja" -> AppLanguage.JAPANESE
                lang == "ko" -> AppLanguage.KOREAN
                lang == "zh" && (
                    script.equals("Hant", ignoreCase = true) ||
                        country in setOf("TW", "HK", "MO")
                    ) -> AppLanguage.TRADITIONAL_CHINESE
                else -> AppLanguage.ENGLISH
            }
        }

        fun forLanguage(
            selected: AppLanguage,
            deviceLocale: Locale = Locale.getDefault()
        ): AppStrings {
            return when (resolveLanguage(selected, deviceLocale)) {
                AppLanguage.TRADITIONAL_CHINESE -> TraditionalChineseStrings
                AppLanguage.JAPANESE -> JapaneseStrings
                AppLanguage.KOREAN -> KoreanStrings
                else -> EnglishStrings
            }
        }
    }
}

val LocalAppStrings = staticCompositionLocalOf { EnglishStrings }

val EnglishStrings = AppStrings(
    resolvedLanguage = AppLanguage.ENGLISH,
    cancel = "Cancel",
    close = "Close",
    done = "Done",
    save = "Save",
    create = "Create",
    apply = "Apply",
    delete = "Delete",
    rename = "Rename",
    untitled = "Untitled",
    settings = "Settings",
    back = "Back",
    editorPlaceholder = "Start writing here...",
    emptyWorkspaceTitle = "Empty Workspace",
    emptyWorkspaceBody = "No chapters or files yet.\nCreate your first chapter or connect a cloud folder to sync.",
    createFirstChapter = "Create First Chapter",
    configureCloudSync = "Configure Cloud Folder Sync",
    createChapterTitle = "New Chapter (.md)",
    chapterNameLabel = "Chapter name (e.g. Chapter 1)",
    wordsUnit = "words",
    todayLabel = "Today",
    focusTag = "Focus",
    dndTag = "DND",
    splitBtn = "Split",
    splitActiveBtn = "Split ✓",
    mdBtn = "MD",
    menuBtn = "Menu",
    focusBtn = "Focus",
    exitFocusBtn = "Exit Focus",
    toolbarBtn = "Bar",
    imeBtn = "IME",
    hideSoftKbdHint = "Hide Soft Kbd",
    searchDocPlaceholder = "Search in current document...",
    searchDocTooltip = "Search document",
    toggleSplitTooltip = "Toggle split screen",
    toggleFocusTooltip = "Toggle Focus Mode",
    togglePreviewTooltip = "Toggle Markdown preview",
    aiAssistantTooltip = "AI Writing Assistant",
    fullscreenTooltip = "Fullscreen",
    exitFullscreenTooltip = "Exit Fullscreen",
    syncNowTooltip = "Sync now",
    chapterTreeTooltip = "Library",
    otherFileMenu = "Other ▾",
    noOtherFiles = "No other files",
    importExportBtn = "Import/Export",
    savingEllipsis = "Saving...",
    switchToMainHint = "Alt+W Main",
    splitPlaceholder = "Keep character sheets, outlines, or world notes here...\nTap Import/Export to package your whole book for external AI organization.",
    loreTransferTitle = "Notes & Full Book AI Import / Export",
    exportForAiHeading = "Export for External AI (ChatGPT / Claude / Gemini) or Backup",
    exportFileBtn = "Export File",
    copyAllBtn = "Copy All",
    importHeading = "Import Notes or External AI Output",
    importFormatHint = "Supports TypeHush JSON bundles, multi-section Markdown with `<!-- TYPEHUSH_LORE: ... -->` markers, or plain .md / .txt files.",
    pickFileImportBtn = "Import File",
    pasteClipboardImportBtn = "From Clipboard",
    commandPaletteTitle = "Command Palette",
    commandPaletteHint = "↑↓ Select · Enter Run · 1-9 Quick · Esc Close",
    commandPaletteSearchPlaceholder = "Type a command or press 1–9...",
    quickSwitcherTitle = "Quick Switch File",
    quickSwitcherHint = "Enter Main · Shift+Enter Split",
    quickSwitcherPlaceholder = "Filter chapters or notes...",
    noMatchingFiles = "No matching files",
    mainBadge = "Main",
    splitBadge = "Split",
    openInSplitBtn = "Split",
    dailyStatsTitle = "Today's Word Count",
    todayNetWordsPrefix = "Today +",
    grossAddedLabel = "Total typed",
    currentDocLabel = "Current doc",
    streakPrefix = "Streak",
    streakDaysUnit = "d",
    goalReachedTemplate = "✓ Daily goal reached (%d%%)",
    goalRemainingTemplate = "%d words left to reach %d goal (%d%%)",
    last7DaysTitle = "Last 7 Days",
    dailyGoalTitle = "Daily Writing Goal",
    customGoalLabel = "Custom goal",
    cmdFocusOn = "Enable Focus Mode (Center Line + Blur)",
    cmdFocusOff = "Exit Focus Mode",
    cmdSplitOn = "Open Split Screen (Characters / Outline)",
    cmdSplitOff = "Close Split Screen",
    cmdSwitchPaneFocus = "Switch Cursor Focus (Main ↔ Split)",
    cmdQuickFile = "Quick Switch Chapter / Note",
    cmdLoreTransfer = "Import / Export Notes & AI Book Bundle",
    cmdDailyStats = "Today's Word Count & Goal",
    cmdSearchDoc = "Search Current Document",
    cmdMarkdownPicker = "Open Markdown Quick Picker",
    cmdNewChapter = "New Chapter (.md)",
    cmdOpenDrawer = "Open Library Drawer",
    cmdSyncNow = "Sync Cloud Now",
    cmdPreviewOn = "Markdown Preview",
    cmdPreviewOff = "Back to Editor",
    cmdAiAssistant = "Open AI Writing Assistant",
    cmdFullscreenOn = "Enter Fullscreen",
    cmdFullscreenOff = "Exit Fullscreen",
    cmdSettings = "Open Settings",
    tabAppearance = "Appearance",
    tabCloudSync = "Cloud Sync",
    tabAiModels = "AI Models",
    tabUpdates = "Updates",
    sectionLanguage = "Language",
    languageSystemOption = "System Default (English fallback)",
    sectionTheme = "Reading Theme",
    sectionFontFamily = "Font Family",
    fontSizeLabel = "Font Size",
    lineHeightLabel = "Line Spacing",
    horizontalPaddingLabel = "Horizontal Margins",
    sectionWritingExperience = "Focus & Writing Experience",
    focusModeSettingTitle = "Focus Mode (Center Line + Outer Blur)",
    focusModeSettingSubtitle = "Locks the active typing line to the center of the screen, keeping 3 lines sharp while blurring outer text",
    dailyGoalSettingLabel = "Daily Writing Goal",
    typewriterSpaceTitle = "Typewriter Bottom Padding",
    typewriterSpaceSubtitle = "Adds extra scroll room below text so your eyes stay comfortably centered",
    fullscreenWordCountTitle = "Show Word Count in Fullscreen",
    fullscreenWordCountSubtitle = "Display document and daily word count in the floating pill",
    sectionDnd = "Android Do Not Disturb",
    dndNeedPermissionTitle = "⚠ Notification Policy Access Required",
    dndNeedPermissionBody = "Once granted, TypeHush silences notifications and popups (keeping alarms) only while active, and automatically restores your previous setting on exit.",
    dndOpenPermissionBtn = "Open Android DND Permission Settings",
    dndGrantedStatus = "✓ DND access granted (blocks notifications while keeping alarms; restores automatically on exit)",
    sectionKeyboard = "Bluetooth / Hardware Keyboard & Gboard",
    shortcutsCheatSheetTitle = "⌨ Keyboard-First Shortcuts",
    shortcutsCheatSheetBody = "• Ctrl+K / Alt+M / F1: Command Palette (Menu)\n" +
        "• Ctrl+P / Alt+O: Quick File Switcher (Enter Main / Shift+Enter Split)\n" +
        "• Alt+F / Ctrl+Shift+F: Toggle Focus Mode\n" +
        "• Ctrl+\\ / Alt+V: Toggle Split Screen\n" +
        "• Alt+W / Ctrl+Shift+\\: Switch Main ↔ Split Focus\n" +
        "• Ctrl+Shift+E: Import / Export Notes & AI Book Bundle\n" +
        "• Ctrl+Shift+W: Today's Word Count & Goal\n" +
        "• Ctrl+/: Markdown Quick Picker (1–9 select)\n" +
        "• Ctrl+F Find · Ctrl+B Library · Ctrl+N New · Ctrl+S Sync · Ctrl+J AI · Esc Exit",
    cloudSyncTitle = "Cloud Synchronization",
    cloudProviderSection = "Cloud Service Provider",
    enableCloudSyncTitle = "Enable Cloud Sync",
    enableCloudSyncSubtitle = "Bidirectional sync between local Markdown workspace and your selected cloud folder",
    syncSpecificFolderOnlyTitle = "Sync Specific Cloud Folder Only",
    syncSpecificFolderOnlySubtitle = "Restricts sync strictly to the chosen folder instead of your entire cloud drive",
    remoteFolderLabel = "Target Cloud Folder Path (e.g. /Novels)",
    browseCloudFolderBtn = "Browse Cloud Folders",
    testConnectionBtn = "Test Connection",
    saveCloudConfigBtn = "Save Sync Settings",
    syncNowBtn = "Sync Now",
    syncStrategySection = "Sync Strategy",
    syncIntervalMinutesLabel = "Batch Push Interval",
    tokenAccessLabel = "OAuth2 Access Token",
    githubRepoLabel = "GitHub Repository (owner/repo)",
    githubBranchLabel = "Branch (default: main)",
    githubPatLabel = "GitHub Personal Access Token (PAT)",
    webDavUrlLabel = "WebDAV Server URL",
    webDavUserLabel = "Username",
    webDavPassLabel = "Password / App Password",
    libraryTitle = "Library",
    searchLibraryPlaceholder = "Search all documents...",
    newChapterBtn = "Chapter",
    newFolderBtn = "Folder",
    emptyLibraryHint = "No files yet. Tap + to create a chapter.",
    mdPickerTitle = "Markdown"
)

val TraditionalChineseStrings = AppStrings(
    resolvedLanguage = AppLanguage.TRADITIONAL_CHINESE,
    cancel = "取消",
    close = "關閉",
    done = "完成",
    save = "儲存",
    create = "建立",
    apply = "套用",
    delete = "刪除",
    rename = "重新命名",
    untitled = "未命名",
    settings = "設定",
    back = "返回",
    editorPlaceholder = "從這裡開始書寫……",
    emptyWorkspaceTitle = "空白工作區",
    emptyWorkspaceBody = "目前尚無任何章節或檔案。\n立即建立第一篇文稿，或連接雲端資料夾進行同步。",
    createFirstChapter = "建立第一章節",
    configureCloudSync = "設定雲端資料夾同步",
    createChapterTitle = "建立新章節 (.md)",
    chapterNameLabel = "章節名稱（例：第一章）",
    wordsUnit = "字",
    todayLabel = "今日",
    focusTag = "專注",
    dndTag = "勿擾",
    splitBtn = "分割",
    splitActiveBtn = "分割✓",
    mdBtn = "MD",
    menuBtn = "選單",
    focusBtn = "專注",
    exitFocusBtn = "退出專注",
    toolbarBtn = "快捷欄",
    imeBtn = "輸入法",
    hideSoftKbdHint = "關螢幕鍵盤",
    searchDocPlaceholder = "搜尋目前文件內容…",
    searchDocTooltip = "搜尋目前文件",
    toggleSplitTooltip = "雙畫面分割（設定集）",
    toggleFocusTooltip = "專注模式",
    togglePreviewTooltip = "Markdown 預覽",
    aiAssistantTooltip = "AI 寫作助手",
    fullscreenTooltip = "全屏模式",
    exitFullscreenTooltip = "退出全屏",
    syncNowTooltip = "立即同步",
    chapterTreeTooltip = "章節目錄",
    otherFileMenu = "其他檔 ▾",
    noOtherFiles = "尚無其他檔案",
    importExportBtn = "匯入/匯出",
    savingEllipsis = "儲存中…",
    switchToMainHint = "Alt+W 切回主稿",
    splitPlaceholder = "在此記錄人物設定、世界觀或劇情大綱…\n點擊右上「匯入/匯出」可打包全書交給外部 AI 整理，再一鍵匯回。",
    loreTransferTitle = "設定集與全書 AI 整理匯入／匯出",
    exportForAiHeading = "匯出給外部 AI（ChatGPT / Claude / Gemini）整理或備份",
    exportFileBtn = "匯出檔案",
    copyAllBtn = "複製全文",
    importHeading = "匯入設定檔或外部 AI 整理結果",
    importFormatHint = "支援自動識別 TypeHush JSON 封包、含 `<!-- TYPEHUSH_LORE: ... -->` 分段標記的多份設定，以及任意 .md / .txt 文字檔。",
    pickFileImportBtn = "選取檔案匯入",
    pasteClipboardImportBtn = "從剪貼簿匯入",
    commandPaletteTitle = "全鍵盤指令面板",
    commandPaletteHint = "↑↓選擇 · Enter執行 · 1-9直選 · Esc關閉",
    commandPaletteSearchPlaceholder = "輸入指令關鍵字，或直接按 1–9 快速執行…",
    quickSwitcherTitle = "快速切換章節／設定檔",
    quickSwitcherHint = "Enter 主稿 · Shift+Enter 分割",
    quickSwitcherPlaceholder = "輸入章節或設定檔名稱…",
    noMatchingFiles = "找不到符合的檔案",
    mainBadge = "主稿",
    splitBadge = "分割",
    openInSplitBtn = "開在分割",
    dailyStatsTitle = "今日字數統計",
    todayNetWordsPrefix = "今日淨增 ",
    grossAddedLabel = "累計新增",
    currentDocLabel = "當前章節",
    streakPrefix = "連續",
    streakDaysUnit = "天",
    goalReachedTemplate = "✓ 已達成今日目標（%d%%）",
    goalRemainingTemplate = "距離今日 %2\$d 字目標還差 %1\$d 字（%3\$d%%）",
    last7DaysTitle = "近 7 日碼字紀錄",
    dailyGoalTitle = "每日寫作目標",
    customGoalLabel = "自訂字數",
    cmdFocusOn = "開啟專注模式（居中行聚焦＋模糊）",
    cmdFocusOff = "關閉專注模式",
    cmdSplitOn = "開啟雙畫面分割（人物設定／大綱）",
    cmdSplitOff = "關閉雙畫面分割",
    cmdSwitchPaneFocus = "切換主稿與分割畫面游標焦點",
    cmdQuickFile = "快速切換章節／設定檔",
    cmdLoreTransfer = "匯入／匯出設定集與全書 AI 整理包",
    cmdDailyStats = "今日字數統計與目標設定",
    cmdSearchDoc = "搜尋目前文件內容",
    cmdMarkdownPicker = "開啟 Markdown 快捷選單",
    cmdNewChapter = "建立新章節 (.md)",
    cmdOpenDrawer = "開啟章節目錄側欄",
    cmdSyncNow = "立即雲端同步",
    cmdPreviewOn = "切換 Markdown 預覽",
    cmdPreviewOff = "返回編輯模式",
    cmdAiAssistant = "開啟內建 AI 寫作助手",
    cmdFullscreenOn = "進入全屏模式",
    cmdFullscreenOff = "退出全屏模式",
    cmdSettings = "開啟應用程式設定",
    tabAppearance = "外觀",
    tabCloudSync = "雲端同步",
    tabAiModels = "AI 模型",
    tabUpdates = "軟體更新",
    sectionLanguage = "顯示語言",
    languageSystemOption = "跟隨系統語言（預設英文）",
    sectionTheme = "護眼閱讀主題",
    sectionFontFamily = "字體風格",
    fontSizeLabel = "字體大小",
    lineHeightLabel = "行距倍數",
    horizontalPaddingLabel = "左右邊距",
    sectionWritingExperience = "專注模式與寫作體驗",
    focusModeSettingTitle = "專注模式（居中行聚焦＋上下模糊）",
    focusModeSettingSubtitle = "強制將目前正在輸入的行鎖定在頁面正中央，僅保持當前行與上下各一行清晰可見，其餘文字柔焦模糊",
    dailyGoalSettingLabel = "每日寫作目標",
    typewriterSpaceTitle = "打字機底部留白模式",
    typewriterSpaceSubtitle = "正文下方保留充裕捲動空間，讓視線常駐螢幕中段",
    fullscreenWordCountTitle = "全屏模式顯示精簡字數與今日進度",
    fullscreenWordCountSubtitle = "於右上角半透明浮動膠囊中顯示當前章節字數與今日進度",
    sectionDnd = "免 Android 系統通知打擾（勿擾模式）",
    dndNeedPermissionTitle = "⚠ 需要授權系統「勿擾權限」才能自動禁止通知",
    dndNeedPermissionBody = "授權後，TypeHush 僅會在您指定的寫作情境下暫時屏蔽系統通知與彈窗（保留鬧鐘），切出 App 時會自動恢復您原本的通知狀態。",
    dndOpenPermissionBtn = "前往系統設定開啟 TypeHush 勿擾權限",
    dndGrantedStatus = "✓ 已取得系統勿擾權限（生效時禁止通知與彈窗、保留鬧鐘，離開 App 自動恢復）",
    sectionKeyboard = "藍牙／外接實體鍵盤與 Gboard 支援",
    shortcutsCheatSheetTitle = "⌨ 全鍵盤流快捷鍵一覽",
    shortcutsCheatSheetBody = "• Ctrl+K / Alt+M / F1：開啟全鍵盤指令面板\n" +
        "• Ctrl+P / Alt+O：快速切換章節（Enter 主稿 / Shift+Enter 分割）\n" +
        "• Alt+F / Ctrl+Shift+F：開關專注模式（居中行聚焦）\n" +
        "• Ctrl+\\ / Alt+V：開關雙畫面分割（人物／大綱／世界觀／伏筆）\n" +
        "• Alt+W / Ctrl+Shift+\\：切換主稿 ↔ 分割畫面焦點\n" +
        "• Ctrl+Shift+E：匯入／匯出設定集與全書 AI 整理包\n" +
        "• Ctrl+Shift+W：今日字數統計與目標設定\n" +
        "• Ctrl+/：Markdown 格式 1–9 快速套用\n" +
        "• Ctrl+F 搜尋本文 · Ctrl+B 書庫 · Ctrl+N 新章節 · Ctrl+S 同步 · Ctrl+J AI助手 · Esc 退出",
    cloudSyncTitle = "雲端同步",
    cloudProviderSection = "選擇雲端服務",
    enableCloudSyncTitle = "啟用雲端同步",
    enableCloudSyncSubtitle = "將本機 Markdown 工作區與指定雲端資料夾雙向同步",
    syncSpecificFolderOnlyTitle = "僅同步指定雲端資料夾",
    syncSpecificFolderOnlySubtitle = "強制限定只與指定資料夾同步，不掃描整個雲端硬碟",
    remoteFolderLabel = "指定雲端資料夾路徑（例：/Novels）",
    browseCloudFolderBtn = "瀏覽並選擇雲端資料夾",
    testConnectionBtn = "測試連線",
    saveCloudConfigBtn = "儲存同步設定",
    syncNowBtn = "立即同步",
    syncStrategySection = "雲端同步策略",
    syncIntervalMinutesLabel = "定時推送間隔",
    tokenAccessLabel = "OAuth2 存取權杖 (Access Token)",
    githubRepoLabel = "GitHub 倉庫（格式：owner/repo）",
    githubBranchLabel = "分支（預設：main）",
    githubPatLabel = "GitHub Personal Access Token (PAT)",
    webDavUrlLabel = "WebDAV 伺服器網址",
    webDavUserLabel = "帳號",
    webDavPassLabel = "密碼 / 應用程式專用密碼",
    libraryTitle = "書庫目錄",
    searchLibraryPlaceholder = "搜尋全書庫文件…",
    newChapterBtn = "新章節",
    newFolderBtn = "新資料夾",
    emptyLibraryHint = "尚無任何檔案，點擊上方新增章節。",
    mdPickerTitle = "Markdown"
)

val JapaneseStrings = AppStrings(
    resolvedLanguage = AppLanguage.JAPANESE,
    cancel = "キャンセル",
    close = "閉じる",
    done = "完了",
    save = "保存",
    create = "作成",
    apply = "適用",
    delete = "削除",
    rename = "名前変更",
    untitled = "無題",
    settings = "設定",
    back = "戻る",
    editorPlaceholder = "ここから書き始める…",
    emptyWorkspaceTitle = "空のワークスペース",
    emptyWorkspaceBody = "章やファイルがまだありません。\n最初の章を作成するか、クラウドフォルダ同期を設定してください。",
    createFirstChapter = "最初の章を作成",
    configureCloudSync = "クラウドフォルダ同期を設定",
    createChapterTitle = "新しい章を作成 (.md)",
    chapterNameLabel = "章のタイトル（例：第一章）",
    wordsUnit = "文字",
    todayLabel = "今日",
    focusTag = "集中",
    dndTag = "マナー",
    splitBtn = "分割",
    splitActiveBtn = "分割✓",
    mdBtn = "MD",
    menuBtn = "メニュー",
    focusBtn = "集中",
    exitFocusBtn = "集中終了",
    toolbarBtn = "バー",
    imeBtn = "IME",
    hideSoftKbdHint = "画面キーボード非表示",
    searchDocPlaceholder = "現在の文書内を検索…",
    searchDocTooltip = "文書内検索",
    toggleSplitTooltip = "2画面分割",
    toggleFocusTooltip = "フォーカスモード",
    togglePreviewTooltip = "Markdown プレビュー",
    aiAssistantTooltip = "AI 執筆アシスタント",
    fullscreenTooltip = "全画面表示",
    exitFullscreenTooltip = "全画面を終了",
    syncNowTooltip = "今すぐ同期",
    chapterTreeTooltip = "ライブラリ",
    otherFileMenu = "他のファイル ▾",
    noOtherFiles = "他のファイルがありません",
    importExportBtn = "入出力",
    savingEllipsis = "保存中…",
    switchToMainHint = "Alt+W 本文へ",
    splitPlaceholder = "登場人物・世界観・プロットをここにメモ…\n右上の「入出力」から全編を外部 AI 整理用にエクスポートできます。",
    loreTransferTitle = "設定集・全編 AI 整理 インポート／エクスポート",
    exportForAiHeading = "外部 AI（ChatGPT / Claude / Gemini）整理・バックアップ用出力",
    exportFileBtn = "ファイル出力",
    copyAllBtn = "全文コピー",
    importHeading = "設定ファイルまたは AI 整理結果を取り込む",
    importFormatHint = "TypeHush JSON バンドル、`<!-- TYPEHUSH_LORE: ... -->` 区切り付き Markdown、通常の .md / .txt に対応。",
    pickFileImportBtn = "ファイル選択",
    pasteClipboardImportBtn = "クリップボードから",
    commandPaletteTitle = "コマンドパレット",
    commandPaletteHint = "↑↓選択 · Enter実行 · 1-9直接実行 · Esc閉じる",
    commandPaletteSearchPlaceholder = "コマンドを検索、または 1–9 で即実行…",
    quickSwitcherTitle = "ファイル高速切替",
    quickSwitcherHint = "Enter 本文 · Shift+Enter 分割",
    quickSwitcherPlaceholder = "章や設定ファイル名を入力…",
    noMatchingFiles = "一致するファイルがありません",
    mainBadge = "本文",
    splitBadge = "分割",
    openInSplitBtn = "分割で開く",
    dailyStatsTitle = "今日の執筆文字数",
    todayNetWordsPrefix = "今日 +",
    grossAddedLabel = "累計入力",
    currentDocLabel = "現在の章",
    streakPrefix = "連続",
    streakDaysUnit = "日",
    goalReachedTemplate = "✓ 本日の目標を達成しました（%d%%）",
    goalRemainingTemplate = "目標 %2\$d 文字まであと %1\$d 文字（%3\$d%%）",
    last7DaysTitle = "直近 7 日間の記録",
    dailyGoalTitle = "1日の目標文字数",
    customGoalLabel = "カスタム目標",
    cmdFocusOn = "フォーカスモード開始（中央行フォーカス）",
    cmdFocusOff = "フォーカスモード終了",
    cmdSplitOn = "2画面分割を開く（人物・プロット）",
    cmdSplitOff = "2画面分割を閉じる",
    cmdSwitchPaneFocus = "本文 ↔ 分割画面のカーソル切替",
    cmdQuickFile = "章・設定ファイルを高速切替",
    cmdLoreTransfer = "設定集・全編 AI パック入出力",
    cmdDailyStats = "今日の文字数と目標設定",
    cmdSearchDoc = "現在の文書を検索",
    cmdMarkdownPicker = "Markdown クイック入力を開く",
    cmdNewChapter = "新しい章を作成 (.md)",
    cmdOpenDrawer = "ライブラリを開く",
    cmdSyncNow = "クラウド同期を実行",
    cmdPreviewOn = "Markdown プレビュー",
    cmdPreviewOff = "編集画面へ戻る",
    cmdAiAssistant = "AI 執筆アシスタントを開く",
    cmdFullscreenOn = "全画面表示",
    cmdFullscreenOff = "全画面を終了",
    cmdSettings = "設定を開く",
    tabAppearance = "外観",
    tabCloudSync = "クラウド同期",
    tabAiModels = "AI モデル",
    tabUpdates = "アップデート",
    sectionLanguage = "表示言語",
    languageSystemOption = "システム設定に従う（既定: 英語）",
    sectionTheme = "配色テーマ",
    sectionFontFamily = "フォント",
    fontSizeLabel = "文字サイズ",
    lineHeightLabel = "行間倍率",
    horizontalPaddingLabel = "左右余白",
    sectionWritingExperience = "集中モード・執筆体験",
    focusModeSettingTitle = "フォーカスモード（中央行固定＋上下ぼかし）",
    focusModeSettingSubtitle = "入力中の行を画面中央に固定し、前後1行のみ鮮明に表示してそれ以外をぼかします",
    dailyGoalSettingLabel = "1日の執筆目標",
    typewriterSpaceTitle = "タイプライター下部余白",
    typewriterSpaceSubtitle = "末尾に十分なスクロール余白を確保し、視線を画面中央に保ちます",
    fullscreenWordCountTitle = "全画面時に文字数を表示",
    fullscreenWordCountSubtitle = "右上のミニカプセルに現在文字数と今日の進捗を表示します",
    sectionDnd = "Android 通知ミュート（おやすみモード）",
    dndNeedPermissionTitle = "⚠ 通知ポリシーへのアクセス許可が必要です",
    dndNeedPermissionBody = "許可すると指定した執筆モード中のみ通知をミュート（アラーム維持）し、アプリ終了時に自動で元に戻します。",
    dndOpenPermissionBtn = "システムの権限設定を開く",
    dndGrantedStatus = "✓ 通知ミュート権限あり（アラームは維持、アプリを離れると自動復元）",
    sectionKeyboard = "Bluetooth / 外付けキーボード & Gboard",
    shortcutsCheatSheetTitle = "⌨ キーボード操作ショートカット一覧",
    shortcutsCheatSheetBody = "• Ctrl+K / Alt+M / F1：コマンドパレット\n" +
        "• Ctrl+P / Alt+O：ファイル高速切替（Enter 本文 / Shift+Enter 分割）\n" +
        "• Alt+F / Ctrl+Shift+F：フォーカスモード切替\n" +
        "• Ctrl+\\ / Alt+V：2画面分割（人物・プロット・世界観・伏線）\n" +
        "• Alt+W / Ctrl+Shift+\\：本文 ↔ 分割画面フォーカス切替\n" +
        "• Ctrl+Shift+E：設定集・全編 AI パック入出力\n" +
        "• Ctrl+Shift+W：今日の文字数統計\n" +
        "• Ctrl+/：Markdown 書式 1–9 クイック適用\n" +
        "• Ctrl+F 検索 · Ctrl+B 書庫 · Ctrl+N 新規 · Ctrl+S 同期 · Ctrl+J AI · Esc 終了",
    cloudSyncTitle = "クラウド同期",
    cloudProviderSection = "クラウドサービス選択",
    enableCloudSyncTitle = "クラウド同期を有効化",
    enableCloudSyncSubtitle = "ローカルの Markdown と指定クラウドフォルダを双方向同期します",
    syncSpecificFolderOnlyTitle = "指定フォルダのみ同期",
    syncSpecificFolderOnlySubtitle = "クラウド全体ではなく指定フォルダ内のみ同期します",
    remoteFolderLabel = "同期対象フォルダパス（例：/Novels）",
    browseCloudFolderBtn = "クラウドフォルダを選択",
    testConnectionBtn = "接続テスト",
    saveCloudConfigBtn = "同期設定を保存",
    syncNowBtn = "今すぐ同期",
    syncStrategySection = "同期ポリシー",
    syncIntervalMinutesLabel = "定期送信間隔",
    tokenAccessLabel = "OAuth2 アクセストークン",
    githubRepoLabel = "GitHub リポジトリ（owner/repo）",
    githubBranchLabel = "ブランチ（既定：main）",
    githubPatLabel = "GitHub Personal Access Token (PAT)",
    webDavUrlLabel = "WebDAV サーバー URL",
    webDavUserLabel = "ユーザー名",
    webDavPassLabel = "パスワード / アプリパスワード",
    libraryTitle = "ライブラリ",
    searchLibraryPlaceholder = "全ファイルを検索…",
    newChapterBtn = "新規章",
    newFolderBtn = "フォルダ",
    emptyLibraryHint = "ファイルがありません。上から新規作成してください。",
    mdPickerTitle = "Markdown"
)

val KoreanStrings = AppStrings(
    resolvedLanguage = AppLanguage.KOREAN,
    cancel = "취소",
    close = "닫기",
    done = "완료",
    save = "저장",
    create = "만들기",
    apply = "적용",
    delete = "삭제",
    rename = "이름 변경",
    untitled = "제목 없음",
    settings = "설정",
    back = "뒤로",
    editorPlaceholder = "여기에 글을 작성하세요...",
    emptyWorkspaceTitle = "빈 작업 공간",
    emptyWorkspaceBody = "아직 챕터나 파일이 없습니다.\n첫 번째 챕터를 만들거나 클라우드 폴더 동기화를 연결하세요.",
    createFirstChapter = "첫 챕터 만들기",
    configureCloudSync = "클라우드 폴더 동기화 설정",
    createChapterTitle = "새 챕터 (.md)",
    chapterNameLabel = "챕터 이름 (예: 제1장)",
    wordsUnit = "자",
    todayLabel = "오늘",
    focusTag = "집중",
    dndTag = "방해금지",
    splitBtn = "분할",
    splitActiveBtn = "분할✓",
    mdBtn = "MD",
    menuBtn = "메뉴",
    focusBtn = "집중",
    exitFocusBtn = "집중 종료",
    toolbarBtn = "도구막대",
    imeBtn = "입력기",
    hideSoftKbdHint = "화면 키보드 끄기",
    searchDocPlaceholder = "현재 문서에서 검색...",
    searchDocTooltip = "현재 문서 검색",
    toggleSplitTooltip = "화면 분할 (설정집)",
    toggleFocusTooltip = "집중 모드",
    togglePreviewTooltip = "Markdown 미리보기",
    aiAssistantTooltip = "AI 집필 도우미",
    fullscreenTooltip = "전체 화면",
    exitFullscreenTooltip = "전체 화면 종료",
    syncNowTooltip = "지금 동기화",
    chapterTreeTooltip = "서재 목록",
    otherFileMenu = "다른 파일 ▾",
    noOtherFiles = "다른 파일 없음",
    importExportBtn = "가져오기/내보내기",
    savingEllipsis = "저장 중...",
    switchToMainHint = "Alt+W 본문으로",
    splitPlaceholder = "인물 설정, 세계관, 줄거리를 여기에 기록하세요...\n오른쪽 위 '가져오기/내보내기'로 전체 소설을 외부 AI 정리용으로 내보낼 수 있습니다.",
    loreTransferTitle = "설정집 & 전체 소설 AI 정리 가져오기/내보내기",
    exportForAiHeading = "외부 AI (ChatGPT / Claude / Gemini) 정리 및 백업용 내보내기",
    exportFileBtn = "파일로 내보내기",
    copyAllBtn = "전체 복사",
    importHeading = "설정 파일 또는 외부 AI 정리 결과 가져오기",
    importFormatHint = "TypeHush JSON 번들, `<!-- TYPEHUSH_LORE: ... -->` 구분 마커가 있는 Markdown, 일반 .md / .txt 파일을 지원합니다.",
    pickFileImportBtn = "파일 선택",
    pasteClipboardImportBtn = "클립보드에서",
    commandPaletteTitle = "명령 팔레트",
    commandPaletteHint = "↑↓ 선택 · Enter 실행 · 1-9 바로실행 · Esc 닫기",
    commandPaletteSearchPlaceholder = "명령어 검색 또는 1–9 키로 바로 실행...",
    quickSwitcherTitle = "파일 빠른 전환",
    quickSwitcherHint = "Enter 본문 · Shift+Enter 분할",
    quickSwitcherPlaceholder = "챕터 또는 설정 파일 이름 검색...",
    noMatchingFiles = "일치하는 파일이 없습니다",
    mainBadge = "본문",
    splitBadge = "분할",
    openInSplitBtn = "분할 열기",
    dailyStatsTitle = "오늘의 글자 수 통계",
    todayNetWordsPrefix = "오늘 +",
    grossAddedLabel = "누적 입력",
    currentDocLabel = "현재 문서",
    streakPrefix = "연속",
    streakDaysUnit = "일",
    goalReachedTemplate = "✓ 오늘 목표를 달성했습니다 (%d%%)",
    goalRemainingTemplate = "%2\$d자 목표까지 %1\$d자 남음 (%3\$d%%)",
    last7DaysTitle = "최근 7일 집필 기록",
    dailyGoalTitle = "일일 집필 목표",
    customGoalLabel = "직접 입력",
    cmdFocusOn = "집중 모드 켜기 (중앙 줄 고정 + 블러)",
    cmdFocusOff = "집중 모드 끄기",
    cmdSplitOn = "화면 분할 열기 (인물/줄거리)",
    cmdSplitOff = "화면 분할 닫기",
    cmdSwitchPaneFocus = "본문 ↔ 분할 화면 포커스 전환",
    cmdQuickFile = "챕터/설정 파일 빠른 전환",
    cmdLoreTransfer = "설정집 & 전체 소설 AI 패키지 가져오기/내보내기",
    cmdDailyStats = "오늘의 글자 수 및 목표 설정",
    cmdSearchDoc = "현재 문서 검색",
    cmdMarkdownPicker = "Markdown 서식 빠른 선택",
    cmdNewChapter = "새 챕터 만들기 (.md)",
    cmdOpenDrawer = "서재 목록 열기",
    cmdSyncNow = "클라우드 즉시 동기화",
    cmdPreviewOn = "Markdown 미리보기",
    cmdPreviewOff = "편집기로 돌아가기",
    cmdAiAssistant = "AI 집필 도우미 열기",
    cmdFullscreenOn = "전체 화면",
    cmdFullscreenOff = "전체 화면 종료",
    cmdSettings = "설정 열기",
    tabAppearance = "화면",
    tabCloudSync = "클라우드",
    tabAiModels = "AI 모델",
    tabUpdates = "업데이트",
    sectionLanguage = "표시 언어",
    languageSystemOption = "시스템 언어 따르기 (기본: 영어)",
    sectionTheme = "읽기 테마",
    sectionFontFamily = "글꼴 스타일",
    fontSizeLabel = "글자 크기",
    lineHeightLabel = "줄 간격",
    horizontalPaddingLabel = "좌우 여백",
    sectionWritingExperience = "집중 모드 및 집필 환경",
    focusModeSettingTitle = "집중 모드 (중앙 줄 고정 + 상하 블러)",
    focusModeSettingSubtitle = "현재 입력 중인 줄을 화면 정중앙에 고정하고 위아래 한 줄만 선명하게 유지하며 나머지를 부드럽게 흐립니다",
    dailyGoalSettingLabel = "일일 집필 목표",
    typewriterSpaceTitle = "타자기 하단 여백 모드",
    typewriterSpaceSubtitle = "본문 하단에 충분한 스크롤 공간을 확보하여 시선을 중앙에 유지합니다",
    fullscreenWordCountTitle = "전체 화면 글자 수 표시",
    fullscreenWordCountSubtitle = "오른쪽 위 플로팅 캡슐에 현재 글자 수와 오늘 진행률을 표시합니다",
    sectionDnd = "Android 알림 방해 금지 모드",
    dndNeedPermissionTitle = "⚠ 방해 금지 권한 허용이 필요합니다",
    dndNeedPermissionBody = "권한을 허용하면 지정한 집필 모드 중에만 알림과 팝업을 차단(알람 유지)하고, 앱을 나가면 원래 설정으로 자동 복원됩니다.",
    dndOpenPermissionBtn = "Android 방해 금지 권한 설정 열기",
    dndGrantedStatus = "✓ 방해 금지 권한 허용됨 (알람 유지, 앱 종료 시 자동 복원)",
    sectionKeyboard = "블루투스 / 외장 키보드 & Gboard",
    shortcutsCheatSheetTitle = "⌨ 키보드 단축키 안내",
    shortcutsCheatSheetBody = "• Ctrl+K / Alt+M / F1: 명령 팔레트\n" +
        "• Ctrl+P / Alt+O: 파일 빠른 전환 (Enter 본문 / Shift+Enter 분할)\n" +
        "• Alt+F / Ctrl+Shift+F: 집중 모드 전환\n" +
        "• Ctrl+\\ / Alt+V: 화면 분할 (인물/줄거리/세계관/복선)\n" +
        "• Alt+W / Ctrl+Shift+\\: 본문 ↔ 분할 포커스 전환\n" +
        "• Ctrl+Shift+E: 설정집 & AI 패키지 가져오기/내보내기\n" +
        "• Ctrl+Shift+W: 오늘의 글자 수 통계\n" +
        "• Ctrl+/: Markdown 서식 1–9 빠른 적용\n" +
        "• Ctrl+F 검색 · Ctrl+B 서재 · Ctrl+N 새 챕터 · Ctrl+S 동기화 · Ctrl+J AI · Esc 종료",
    cloudSyncTitle = "클라우드 동기화",
    cloudProviderSection = "클라우드 서비스 선택",
    enableCloudSyncTitle = "클라우드 동기화 사용",
    enableCloudSyncSubtitle = "로컬 Markdown 작업 공간과 지정한 클라우드 폴더를 양방향 동기화합니다",
    syncSpecificFolderOnlyTitle = "지정한 클라우드 폴더만 동기화",
    syncSpecificFolderOnlySubtitle = "전체 드라이브가 아닌 지정한 단일 폴더 내부만 동기화합니다",
    remoteFolderLabel = "동기화 대상 폴더 경로 (예: /Novels)",
    browseCloudFolderBtn = "클라우드 폴더 찾아보기",
    testConnectionBtn = "연결 테스트",
    saveCloudConfigBtn = "동기화 설정 저장",
    syncNowBtn = "지금 동기화",
    syncStrategySection = "동기화 전략",
    syncIntervalMinutesLabel = "주기적 전송 간격",
    tokenAccessLabel = "OAuth2 액세스 토큰",
    githubRepoLabel = "GitHub 저장소 (owner/repo)",
    githubBranchLabel = "브랜치 (기본: main)",
    githubPatLabel = "GitHub Personal Access Token (PAT)",
    webDavUrlLabel = "WebDAV 서버 주소",
    webDavUserLabel = "사용자 이름",
    webDavPassLabel = "비밀번호 / 앱 비밀번호",
    libraryTitle = "서재 목록",
    searchLibraryPlaceholder = "전체 문서 검색...",
    newChapterBtn = "새 챕터",
    newFolderBtn = "새 폴더",
    emptyLibraryHint = "파일이 없습니다. 위에서 새 챕터를 만들어 보세요.",
    mdPickerTitle = "Markdown"
)
