package com.typehush.writer.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class ReaderTheme(val displayName: String) {
    WARM_PAPER("護眼米紙"),
    EINK_LIGHT("墨水屏淺色"),
    SAGE_EYE_CARE("護眼豆沙綠"),
    OLED_DARK("深夜純黑")
}

@Serializable
enum class EditorFontFamily(val displayName: String) {
    SERIF("宋體 / 襯線"),
    SANS_SERIF("黑體 / 無襯線"),
    MONOSPACE("等寬字體")
}

@Serializable
data class EditorSettings(
    val theme: ReaderTheme = ReaderTheme.WARM_PAPER,
    val fontFamily: EditorFontFamily = EditorFontFamily.SERIF,
    val fontSizeSp: Float = 18f,
    val lineHeightMultiplier: Float = 1.75f,
    val horizontalPaddingDp: Float = 20f,
    val autoIndentOnNewLine: Boolean = true,
    val typewriterMode: Boolean = true,
    val showWordCountInFullscreen: Boolean = true,
    val focusModeEnabled: Boolean = false,
    val hideVirtualKeyboardWithHardwareKeyboard: Boolean = true,
    val hardwareKeyboardCjkCandidateNav: Boolean = true,
    val forceHardwareKeyboardMode: Boolean = false
)

@Serializable
data class WebDavConfig(
    val enabled: Boolean = false,
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val remoteRootPath: String = "",
    val autoSyncEnabled: Boolean = true,
    val syncSpecificFolderOnly: Boolean = true
) {
    val trimmedRemoteFolder: String
        get() = remoteRootPath.trim().trim('/')

    val hasSpecificRemoteFolder: Boolean
        get() = trimmedRemoteFolder.isNotEmpty()

    val displayRemoteFolderPath: String
        get() = if (trimmedRemoteFolder.isEmpty()) "/" else "/$trimmedRemoteFolder"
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
            "你是一位資深中文小說創作顧問與共同作者。請使用流暢、具畫面感與情感張力的繁體中文協助作者進行續寫、潤色、人物塑造、劇情推演與邏輯檢查。若作者要求續寫或改寫，請直接輸出正文並保持原文語氣與風格一致。"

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
                name = "DeepSeek / OpenAI 兼容",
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
    val editor: EditorSettings = EditorSettings(),
    val webDav: WebDavConfig = WebDavConfig(),
    val aiProfiles: List<AiProfile> = AiProfile.defaultProfiles(),
    val activeAiProfileId: String = "gemini-2.5-flash",
    val lastOpenedFilePath: String? = null,
    val update: UpdateConfig = UpdateConfig()
) {
    val activeAiProfile: AiProfile
        get() = aiProfiles.firstOrNull { it.id == activeAiProfileId }
            ?: aiProfiles.firstOrNull()
            ?: AiProfile.defaultProfiles().first()
}
