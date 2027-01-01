package com.typehush.writer.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class AppLanguage(val nativeLabel: String) {
    SYSTEM("System / Follow Device"),
    ENGLISH("English"),
    TRADITIONAL_CHINESE("繁體中文"),
    JAPANESE("日本語"),
    KOREAN("한국어")
}

@Serializable
enum class ReaderTheme(val displayName: String) {
    WARM_PAPER("護眼米紙"),
    EINK_LIGHT("墨水屏淺色"),
    SAGE_EYE_CARE("護眼豆沙綠"),
    OLED_DARK("深夜純黑"),
    POMERA_DARK("墨黑專用")
}

@Serializable
enum class EditorFontFamily(val displayName: String) {
    SERIF("宋體 / 襯線"),
    SANS_SERIF("黑體 / 無襯線"),
    MONOSPACE("等寬字體"),
    TYPEWRITER("仿打字機"),
    GOOGLE_OPEN("Google 開放字型"),
    MACOS_SYSTEM("macOS 預設風格")
}

@Serializable
enum class DoNotDisturbMode(
    val displayName: String,
    val description: String
) {
    OFF(
        displayName = "關閉（預設）",
        description = "不更動系統通知設定，照常接收 Android 系統通知"
    ),
    FOCUS_MODE_ONLY(
        displayName = "僅在專注模式下開啟",
        description = "開啟專注模式時自動靜音並阻擋系統通知與彈窗（保留鬧鐘），關閉專注模式或離開 App 時自動恢復"
    ),
    ALWAYS_IN_APP(
        displayName = "寫作期間持續開啟",
        description = "停留在 TypeHush 內即持續禁止系統通知與彈窗（保留鬧鐘），切換離開 App 時自動恢復"
    )
}

@Serializable
data class DailyWritingRecord(
    val dateKey: String,
    val netWordsDelta: Int = 0,
    val grossWordsAdded: Int = 0
)

@Serializable
data class EditorSettings(
    val theme: ReaderTheme = ReaderTheme.WARM_PAPER,
    val fontFamily: EditorFontFamily = EditorFontFamily.SERIF,
    val fontSizeSp: Float = 18f,
    val lineHeightMultiplier: Float = 1.75f,
    val horizontalPaddingDp: Float = 20f,
    val autoIndentOnNewLine: Boolean = false,
    val typewriterMode: Boolean = true,
    val showWordCountInFullscreen: Boolean = true,
    val focusModeEnabled: Boolean = false,
    val pomeraFocusMachineMode: Boolean = true,
    val dailyWordGoal: Int = 2000,
    val doNotDisturbMode: DoNotDisturbMode = DoNotDisturbMode.OFF,
    val hideVirtualKeyboardWithHardwareKeyboard: Boolean = true,
    val hardwareKeyboardCjkCandidateNav: Boolean = true,
    val forceHardwareKeyboardMode: Boolean = false
)

@Serializable
enum class CloudSyncProviderType(val displayName: String) {
    WEBDAV("WebDAV"),
    GOOGLE_DRIVE("Google Drive"),
    ONEDRIVE("OneDrive"),
    DROPBOX("Dropbox"),
    GITHUB("GitHub")
}

@Serializable
enum class WebDavSyncMode(
    val displayName: String,
    val description: String
) {
    INTERVAL(
        displayName = "定時批次推送同步",
        description = "編輯內容照舊密集保存於本機，僅每隔指定時間自動推送有異動的文件至雲端（無修改時不消耗流量）"
    ),
    MANUAL_ONLY(
        displayName = "禁止自動同步（僅手動同步）",
        description = "完全禁止啟動與背景自動同步，所有編輯暫存於本機，僅在您手動點擊「同步」按鈕時才同步"
    ),
    REALTIME(
        displayName = "編輯停止後即時同步",
        description = "本地自動保存後約 5 秒自動背景同步，並於啟動時自動拉取（適合無流量限制的自架 NAS）"
    )
}

@Serializable
data class WebDavConfig(
    val enabled: Boolean = false,
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val remoteRootPath: String = "",
    val autoSyncEnabled: Boolean = true,
    val syncSpecificFolderOnly: Boolean = true,
    val syncMode: WebDavSyncMode? = null,
    val syncIntervalMinutes: Int = DEFAULT_SYNC_INTERVAL_MINUTES
) {
    val trimmedRemoteFolder: String
        get() = remoteRootPath.trim().trim('/')

    val hasSpecificRemoteFolder: Boolean
        get() = trimmedRemoteFolder.isNotEmpty()

    val displayRemoteFolderPath: String
        get() = if (trimmedRemoteFolder.isEmpty()) "/" else "/$trimmedRemoteFolder"

    /**
     * Backward-compatible effective sync policy:
     * - If syncMode is explicitly stored, honor it.
     * - Otherwise migrate legacy v0.6.0 autoSyncEnabled flag cleanly.
     */
    val effectiveSyncMode: WebDavSyncMode
        get() = syncMode ?: if (autoSyncEnabled) WebDavSyncMode.REALTIME else WebDavSyncMode.MANUAL_ONLY

    val safeSyncIntervalMinutes: Int
        get() = syncIntervalMinutes.coerceIn(MIN_SYNC_INTERVAL_MINUTES, MAX_SYNC_INTERVAL_MINUTES)

    val syncIntervalMillis: Long
        get() = safeSyncIntervalMinutes * 60_000L

    val allowsAutomaticStartupSync: Boolean
        get() = effectiveSyncMode == WebDavSyncMode.REALTIME

    val allowsRealtimeAutoSync: Boolean
        get() = effectiveSyncMode == WebDavSyncMode.REALTIME

    val allowsIntervalAutoSync: Boolean
        get() = effectiveSyncMode == WebDavSyncMode.INTERVAL

    val isManualSyncOnly: Boolean
        get() = effectiveSyncMode == WebDavSyncMode.MANUAL_ONLY

    val syncPolicyShortLabel: String
        get() = when (effectiveSyncMode) {
            WebDavSyncMode.INTERVAL -> "每 ${safeSyncIntervalMinutes} 分鐘推送"
            WebDavSyncMode.MANUAL_ONLY -> "僅手動同步"
            WebDavSyncMode.REALTIME -> "即時自動同步"
        }

    companion object {
        const val MIN_SYNC_INTERVAL_MINUTES = 1
        const val MAX_SYNC_INTERVAL_MINUTES = 180
        const val DEFAULT_SYNC_INTERVAL_MINUTES = 10
        val PRESET_INTERVAL_MINUTES: List<Int> = listOf(5, 10, 15, 30, 60)
    }
}

/**
 * Unified multi-cloud synchronization configuration supporting WebDAV, Google Drive,
 * OneDrive, Dropbox, and GitHub repositories with specific-folder sync scope.
 */
@Serializable
data class CloudSyncConfig(
    val provider: CloudSyncProviderType = CloudSyncProviderType.WEBDAV,
    val enabled: Boolean = false,
    val remoteRootPath: String = "",
    val syncSpecificFolderOnly: Boolean = true,
    val syncMode: WebDavSyncMode = WebDavSyncMode.INTERVAL,
    val syncIntervalMinutes: Int = WebDavConfig.DEFAULT_SYNC_INTERVAL_MINUTES,
    // Google Drive OAuth2 Bearer Token
    val googleDriveAccessToken: String = "",
    // Microsoft OneDrive Graph Bearer Token
    val oneDriveAccessToken: String = "",
    // Dropbox API v2 OAuth2 Access Token
    val dropboxAccessToken: String = "",
    // GitHub Repository Contents API (owner/repo + branch + Personal Access Token)
    val githubRepository: String = "",
    val githubBranch: String = "main",
    val githubToken: String = ""
) {
    val trimmedRemoteFolder: String
        get() = remoteRootPath.trim().trim('/')

    val hasSpecificRemoteFolder: Boolean
        get() = trimmedRemoteFolder.isNotEmpty()

    val displayRemoteFolderPath: String
        get() = if (trimmedRemoteFolder.isEmpty()) "/" else "/$trimmedRemoteFolder"

    val safeSyncIntervalMinutes: Int
        get() = syncIntervalMinutes.coerceIn(
            WebDavConfig.MIN_SYNC_INTERVAL_MINUTES,
            WebDavConfig.MAX_SYNC_INTERVAL_MINUTES
        )

    val syncIntervalMillis: Long
        get() = safeSyncIntervalMinutes * 60_000L

    val allowsAutomaticStartupSync: Boolean
        get() = syncMode == WebDavSyncMode.REALTIME

    val allowsRealtimeAutoSync: Boolean
        get() = syncMode == WebDavSyncMode.REALTIME

    val allowsIntervalAutoSync: Boolean
        get() = syncMode == WebDavSyncMode.INTERVAL

    val isManualSyncOnly: Boolean
        get() = syncMode == WebDavSyncMode.MANUAL_ONLY
}

@Serializable
enum class AiProviderType(val displayName: String) {
    GEMINI("Google Gemini 原生"),
    OPENAI_COMPATIBLE("OpenAI 兼容接口")
}

@Serializable
data class AiProfile(
    val id: String,
    val name: String,
    val providerType: AiProviderType,
    val baseUrl: String,
    val apiKey: String = "",
    val modelName: String,
    val systemPrompt: String = DEFAULT_NOVEL_SYSTEM_PROMPT,
    val temperature: Float = 0.8f
) {
    companion object {
        const val DEFAULT_NOVEL_SYSTEM_PROMPT =
            "You are a seasoned fiction editor and co-writer. Help the author with continuation, polishing, character development, plot brainstorming, and continuity checks in the same language and tone as the manuscript."

        fun defaultProfiles(): List<AiProfile> = listOf(
            AiProfile(
                id = "gemini-2.5-flash",
                name = "Gemini 2.5 Flash",
                providerType = AiProviderType.GEMINI,
                baseUrl = "https://generativelanguage.googleapis.com",
                apiKey = "",
                modelName = "gemini-2.5-flash",
                temperature = 0.85f
            ),
            AiProfile(
                id = "gemini-2.5-pro",
                name = "Gemini 2.5 Pro",
                providerType = AiProviderType.GEMINI,
                baseUrl = "https://generativelanguage.googleapis.com",
                apiKey = "",
                modelName = "gemini-2.5-pro",
                temperature = 0.8f
            ),
            AiProfile(
                id = "openai-compatible",
                name = "DeepSeek / OpenAI Compatible",
                providerType = AiProviderType.OPENAI_COMPATIBLE,
                baseUrl = "https://api.deepseek.com/v1",
                apiKey = "",
                modelName = "deepseek-chat",
                temperature = 0.85f
            )
        )
    }
}

@Serializable
data class UpdateConfig(
    val autoCheckOnStartup: Boolean = true,
    val githubToken: String = "",
    val ignoredVersion: String = ""
)

@Serializable
data class AppSettings(
    val language: AppLanguage = AppLanguage.SYSTEM,
    val editor: EditorSettings = EditorSettings(),
    val webDav: WebDavConfig = WebDavConfig(),
    val cloudSync: CloudSyncConfig? = null,
    val aiProfiles: List<AiProfile> = AiProfile.defaultProfiles(),
    val activeAiProfileId: String = "gemini-2.5-flash",
    val lastOpenedFilePath: String? = null,
    val lastSplitPaneFilePath: String? = null,
    val fileCursorPositions: Map<String, Int> = emptyMap(),
    val collapsedFolderPaths: Set<String> = emptySet(),
    val dailyWritingHistory: Map<String, DailyWritingRecord> = emptyMap(),
    val update: UpdateConfig = UpdateConfig()
) {
    val effectiveCloudSync: CloudSyncConfig
        get() = cloudSync ?: CloudSyncConfig(
            provider = CloudSyncProviderType.WEBDAV,
            enabled = webDav.enabled,
            remoteRootPath = webDav.remoteRootPath,
            syncSpecificFolderOnly = webDav.syncSpecificFolderOnly,
            syncMode = webDav.effectiveSyncMode,
            syncIntervalMinutes = webDav.safeSyncIntervalMinutes
        )

    val activeAiProfile: AiProfile
        get() = aiProfiles.firstOrNull { it.id == activeAiProfileId }
            ?: aiProfiles.firstOrNull()
            ?: AiProfile.defaultProfiles().first()
}
