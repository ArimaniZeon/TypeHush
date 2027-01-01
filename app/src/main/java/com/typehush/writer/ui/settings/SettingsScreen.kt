package com.typehush.writer.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.typehush.writer.data.input.HardwareKeyboardRecognition
import com.typehush.writer.data.input.HardwareKeyboardStatus
import com.typehush.writer.data.input.SystemImeStatus
import com.typehush.writer.data.model.AiProfile
import com.typehush.writer.data.model.AiProviderType
import com.typehush.writer.data.model.AppLanguage
import com.typehush.writer.data.model.AppSettings
import com.typehush.writer.data.model.AppUpdateInfo
import com.typehush.writer.data.model.CloudSyncConfig
import com.typehush.writer.data.model.CloudSyncProviderType
import com.typehush.writer.data.model.DoNotDisturbMode
import com.typehush.writer.data.model.EditorFontFamily
import com.typehush.writer.data.model.EditorSettings
import com.typehush.writer.data.model.OtaUpdateState
import com.typehush.writer.data.model.ReaderTheme
import com.typehush.writer.data.model.UpdateConfig
import com.typehush.writer.data.model.WebDavConfig
import com.typehush.writer.data.model.WebDavSyncMode
import com.typehush.writer.ui.components.formatFileSize
import com.typehush.writer.ui.i18n.LocalAppStrings
import com.typehush.writer.ui.theme.LocalTypeHushPalette
import com.typehush.writer.ui.theme.toPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: AppSettings,
    initialTab: Int = 0,
    hardwareKeyboardStatus: HardwareKeyboardStatus = HardwareKeyboardStatus(),
    systemImeStatus: SystemImeStatus = SystemImeStatus(),
    hasDndPolicyAccess: Boolean = false,
    pendingCloudUploadCount: Int = 0,
    isTestingWebDav: Boolean,
    webDavTestResult: String?,
    isTestingAi: Boolean,
    aiTestResult: String?,
    otaUpdateState: OtaUpdateState,
    onBack: () -> Unit,
    onUpdateLanguage: (AppLanguage) -> Unit = {},
    onUpdateEditor: (EditorSettings) -> Unit,
    onOpenSystemImePicker: () -> Unit = {},
    onOpenPhysicalKeyboardSettings: () -> Unit = {},
    onOpenDndPolicySettings: () -> Unit = {},
    onUpdateCloudSync: (CloudSyncConfig, WebDavConfig) -> Unit,
    onTestCloudSync: (CloudSyncConfig, WebDavConfig) -> Unit,
    onBrowseCloudFolders: (CloudSyncConfig, WebDavConfig) -> Unit,
    onSyncNow: () -> Unit,
    onSelectAiProfile: (String) -> Unit,
    onSaveAiProfile: (AiProfile) -> Unit,
    onDeleteAiProfile: (String) -> Unit,
    onTestAiProfile: (AiProfile) -> Unit,
    onUpdateOtaConfig: (UpdateConfig) -> Unit,
    onCheckForUpdates: () -> Unit,
    onStartUpdateDownload: (AppUpdateInfo) -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onInstallReadyApk: () -> Unit,
    onOpenWebUrl: (String) -> Unit,
    onClearIgnoredVersion: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    val strings = LocalAppStrings.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvasBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = strings.back,
                    tint = palette.inkPrimary
                )
            }
            Text(
                text = strings.settings,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = palette.inkPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "TypeHush v${com.typehush.writer.BuildConfig.VERSION_NAME}",
                fontSize = 12.sp,
                color = palette.inkSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { selectedTab = 3 }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = palette.canvasBackground,
            contentColor = palette.accent
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(strings.tabAppearance, fontSize = 13.sp, maxLines = 1) })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(strings.tabCloudSync, fontSize = 13.sp, maxLines = 1) })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(strings.tabAiModels, fontSize = 13.sp, maxLines = 1) })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text(strings.tabUpdates, fontSize = 13.sp, maxLines = 1) })
        }

        HorizontalDivider(color = palette.divider)

        when (selectedTab) {
            0 -> AppearanceSettingsTab(
                language = settings.language,
                editor = settings.editor,
                hardwareKeyboardStatus = hardwareKeyboardStatus,
                systemImeStatus = systemImeStatus,
                hasDndPolicyAccess = hasDndPolicyAccess,
                onUpdateLanguage = onUpdateLanguage,
                onUpdate = onUpdateEditor,
                onOpenSystemImePicker = onOpenSystemImePicker,
                onOpenPhysicalKeyboardSettings = onOpenPhysicalKeyboardSettings,
                onOpenDndPolicySettings = onOpenDndPolicySettings
            )

            1 -> CloudSyncSettingsTab(
                cloudConfig = settings.effectiveCloudSync,
                webDavConfig = settings.webDav,
                pendingCloudUploadCount = pendingCloudUploadCount,
                isTesting = isTestingWebDav,
                testResult = webDavTestResult,
                onSave = onUpdateCloudSync,
                onTest = onTestCloudSync,
                onBrowseFolders = onBrowseCloudFolders,
                onSyncNow = onSyncNow
            )

            2 -> AiSettingsTab(
                profiles = settings.aiProfiles,
                activeId = settings.activeAiProfileId,
                isTesting = isTestingAi,
                testResult = aiTestResult,
                onSelect = onSelectAiProfile,
                onSaveProfile = onSaveAiProfile,
                onDeleteProfile = onDeleteAiProfile,
                onTestProfile = onTestAiProfile
            )

            3 -> UpdateSettingsTab(
                config = settings.update,
                otaState = otaUpdateState,
                onSaveConfig = onUpdateOtaConfig,
                onCheckForUpdates = onCheckForUpdates,
                onStartDownload = onStartUpdateDownload,
                onOpenUpdateDialog = onOpenUpdateDialog,
                onInstallReadyApk = onInstallReadyApk,
                onOpenWebUrl = onOpenWebUrl,
                onClearIgnoredVersion = onClearIgnoredVersion
            )
        }
    }
}

@Composable
private fun AppearanceSettingsTab(
    language: AppLanguage,
    editor: EditorSettings,
    hardwareKeyboardStatus: HardwareKeyboardStatus,
    systemImeStatus: SystemImeStatus,
    hasDndPolicyAccess: Boolean,
    onUpdateLanguage: (AppLanguage) -> Unit,
    onUpdate: (EditorSettings) -> Unit,
    onOpenSystemImePicker: () -> Unit,
    onOpenPhysicalKeyboardSettings: () -> Unit,
    onOpenDndPolicySettings: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    val strings = LocalAppStrings.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        SectionLabel(strings.sectionLanguage)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppLanguage.entries.forEach { lang ->
                val label = if (lang == AppLanguage.SYSTEM) strings.languageSystemOption else lang.nativeLabel
                FilterChip(
                    selected = language == lang,
                    onClick = { onUpdateLanguage(lang) },
                    label = { Text(label, fontSize = 12.sp) }
                )
            }
        }

        HorizontalDivider(color = palette.divider)

        SectionLabel(strings.sectionTheme)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ReaderTheme.entries.forEach { theme ->
                val themePalette = theme.toPalette()
                val isSelected = editor.theme == theme
                Column(
                    modifier = Modifier
                        .width(88.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(themePalette.canvasBackground)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) palette.accent else themePalette.divider,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onUpdate(editor.copy(theme = theme)) }
                        .padding(vertical = 12.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(themePalette.accent)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.themeName(theme),
                        color = themePalette.inkPrimary,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }

        SectionLabel(strings.sectionFontFamily)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EditorFontFamily.entries.forEach { family ->
                FilterChip(
                    selected = editor.fontFamily == family,
                    onClick = { onUpdate(editor.copy(fontFamily = family)) },
                    label = { Text(strings.fontName(family), fontSize = 12.sp) }
                )
            }
        }

        SectionLabel("${strings.fontSizeLabel}: ${editor.fontSizeSp.roundToInt()} sp")
        Slider(
            value = editor.fontSizeSp.coerceIn(14f, 30f),
            onValueChange = { onUpdate(editor.copy(fontSizeSp = it.coerceIn(14f, 30f))) },
            valueRange = 14f..30f
        )

        SectionLabel("${strings.lineHeightLabel}: ${String.format("%.2f", editor.lineHeightMultiplier)}x")
        Slider(
            value = editor.lineHeightMultiplier,
            onValueChange = { onUpdate(editor.copy(lineHeightMultiplier = it)) },
            valueRange = 1.3f..2.2f
        )

        SectionLabel("${strings.horizontalPaddingLabel}: ${editor.horizontalPaddingDp.roundToInt()} dp")
        Slider(
            value = editor.horizontalPaddingDp,
            onValueChange = { onUpdate(editor.copy(horizontalPaddingDp = it)) },
            valueRange = 10f..40f
        )

        HorizontalDivider(color = palette.divider)

        SectionLabel(strings.sectionWritingExperience)

        ToggleRow(
            title = strings.focusModeSettingTitle,
            subtitle = strings.focusModeSettingSubtitle,
            checked = editor.focusModeEnabled,
            onCheckedChange = { onUpdate(editor.copy(focusModeEnabled = it)) }
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "${strings.dailyGoalSettingLabel}: ${editor.dailyWordGoal}",
                color = palette.inkPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                com.typehush.writer.domain.DailyWordCountTracker.PRESET_DAILY_GOALS.forEach { goal ->
                    FilterChip(
                        selected = editor.dailyWordGoal == goal,
                        onClick = { onUpdate(editor.copy(dailyWordGoal = goal)) },
                        label = { Text("$goal", fontSize = 12.sp) }
                    )
                }
            }
        }

        ToggleRow(
            title = strings.typewriterSpaceTitle,
            subtitle = strings.typewriterSpaceSubtitle,
            checked = editor.typewriterMode,
            onCheckedChange = { onUpdate(editor.copy(typewriterMode = it)) }
        )

        ToggleRow(
            title = strings.fullscreenWordCountTitle,
            subtitle = strings.fullscreenWordCountSubtitle,
            checked = editor.showWordCountInFullscreen,
            onCheckedChange = { onUpdate(editor.copy(showWordCountInFullscreen = it)) }
        )

        HorizontalDivider(color = palette.divider)

        SectionLabel(strings.sectionDnd)

        DoNotDisturbMode.entries.forEach { dndMode ->
            val isSelected = editor.doNotDisturbMode == dndMode
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) palette.accentSoft else palette.surfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (isSelected) 1.5.dp else 0.8.dp,
                        color = if (isSelected) palette.accent else palette.divider,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable {
                        onUpdate(editor.copy(doNotDisturbMode = dndMode))
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, palette.inkSecondary.copy(alpha = 0.5f), CircleShape)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.dndModeTitle(dndMode),
                            color = palette.inkPrimary,
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = strings.dndModeDescription(dndMode),
                            color = palette.inkSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        }

        if (editor.doNotDisturbMode != DoNotDisturbMode.OFF) {
            if (!hasDndPolicyAccess) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.accentSoft,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.accent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = strings.dndNeedPermissionTitle,
                            color = palette.accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = strings.dndNeedPermissionBody,
                            color = palette.inkPrimary,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        )
                        Button(
                            onClick = onOpenDndPolicySettings,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(strings.dndOpenPermissionBtn)
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.surfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.8.dp, palette.divider, RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = strings.dndGrantedStatus,
                        color = palette.inkPrimary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(11.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = palette.divider)

        SectionLabel(strings.sectionKeyboard)

        val diagSuffix = hardwareKeyboardStatus.diagnosticDetail.takeIf { it.isNotBlank() }?.let { " [$it]" }.orEmpty()
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (hardwareKeyboardStatus.isConnected || editor.forceHardwareKeyboardMode) palette.accentSoft else palette.surfaceElevated,
            modifier = Modifier
                .fillMaxWidth()
                .border(0.8.dp, palette.divider, RoundedCornerShape(10.dp))
        ) {
            Text(
                text = when {
                    hardwareKeyboardStatus.recognition == HardwareKeyboardRecognition.SYSTEM_STANDARD -> {
                        val name = hardwareKeyboardStatus.detectedDeviceName?.let { ": $it" }.orEmpty()
                        "⌨ Standard Physical Keyboard$name (IME: ${systemImeStatus.activeImeLabel}$diagSuffix)"
                    }
                    hardwareKeyboardStatus.recognition == HardwareKeyboardRecognition.NON_STANDARD_HID -> {
                        val name = hardwareKeyboardStatus.detectedDeviceName?.let { ": $it" }.orEmpty()
                        "⌨ Compatible BLE Keyboard$name (IME: ${systemImeStatus.activeImeLabel}$diagSuffix)"
                    }
                    editor.forceHardwareKeyboardMode ->
                        "⌨ Manual Hardware Keyboard Mode (IME: ${systemImeStatus.activeImeLabel}$diagSuffix)"
                    else ->
                        "IME: ${systemImeStatus.activeImeLabel}$diagSuffix"
                },
                color = palette.inkPrimary,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(11.dp)
            )
        }

        if (systemImeStatus.showVirtualKeyboardWithHardKeyboard) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.accentSoft,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.accent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "⚠ Android 'Show on-screen keyboard' is enabled",
                        color = palette.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Button(
                        onClick = onOpenPhysicalKeyboardSettings,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.hideSoftKbdHint)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onOpenPhysicalKeyboardSettings,
                modifier = Modifier.weight(1f)
            ) {
                Text("Physical Keyboard", fontSize = 12.sp, maxLines = 1)
            }
            OutlinedButton(
                onClick = onOpenSystemImePicker,
                modifier = Modifier.weight(1f)
            ) {
                Text(strings.imeBtn, fontSize = 12.sp, maxLines = 1)
            }
        }

        ToggleRow(
            title = "Auto-hide soft keyboard with physical keyboard",
            subtitle = "Automatically hides full virtual keyboard when a standard physical keyboard is connected",
            checked = editor.hideVirtualKeyboardWithHardwareKeyboard,
            onCheckedChange = { onUpdate(editor.copy(hideVirtualKeyboardWithHardwareKeyboard = it)) }
        )

        ToggleRow(
            title = "Force hardware keyboard mode",
            subtitle = "Manually suppress virtual keyboard popup for non-standard BLE keyboards",
            checked = editor.forceHardwareKeyboardMode,
            onCheckedChange = { onUpdate(editor.copy(forceHardwareKeyboardMode = it)) }
        )

        ToggleRow(
            title = "Hardware keyboard quick picker (1–9)",
            subtitle = "Enable 1–9 selection and Space/Arrow paging for Ctrl+/ Markdown picker",
            checked = editor.hardwareKeyboardCjkCandidateNav,
            onCheckedChange = { onUpdate(editor.copy(hardwareKeyboardCjkCandidateNav = it)) }
        )

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = palette.surfaceElevated,
            modifier = Modifier
                .fillMaxWidth()
                .border(0.8.dp, palette.divider, RoundedCornerShape(10.dp))
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = strings.shortcutsCheatSheetTitle,
                    color = palette.accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = strings.shortcutsCheatSheetBody,
                    color = palette.inkSecondary,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )
            }
        }
    }
}

@Composable
private fun CloudSyncSettingsTab(
    cloudConfig: CloudSyncConfig,
    webDavConfig: WebDavConfig,
    pendingCloudUploadCount: Int,
    isTesting: Boolean,
    testResult: String?,
    onSave: (CloudSyncConfig, WebDavConfig) -> Unit,
    onTest: (CloudSyncConfig, WebDavConfig) -> Unit,
    onBrowseFolders: (CloudSyncConfig, WebDavConfig) -> Unit,
    onSyncNow: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    val strings = LocalAppStrings.current

    var provider by remember(cloudConfig) { mutableStateOf(cloudConfig.provider) }
    var enabled by remember(cloudConfig) { mutableStateOf(cloudConfig.enabled) }
    var remoteRoot by remember(cloudConfig) { mutableStateOf(cloudConfig.remoteRootPath) }
    var syncMode by remember(cloudConfig) { mutableStateOf(cloudConfig.syncMode) }
    var syncIntervalMinutes by remember(cloudConfig) { mutableIntStateOf(cloudConfig.safeSyncIntervalMinutes) }
    var syncSpecificFolderOnly by remember(cloudConfig) { mutableStateOf(cloudConfig.syncSpecificFolderOnly) }

    // WebDAV credentials
    var serverUrl by remember(webDavConfig) { mutableStateOf(webDavConfig.serverUrl) }
    var username by remember(webDavConfig) { mutableStateOf(webDavConfig.username) }
    var password by remember(webDavConfig) { mutableStateOf(webDavConfig.password) }

    // OAuth / API credentials for Google Drive, OneDrive, Dropbox, GitHub
    var googleDriveToken by remember(cloudConfig) { mutableStateOf(cloudConfig.googleDriveAccessToken) }
    var oneDriveToken by remember(cloudConfig) { mutableStateOf(cloudConfig.oneDriveAccessToken) }
    var dropboxToken by remember(cloudConfig) { mutableStateOf(cloudConfig.dropboxAccessToken) }
    var githubRepo by remember(cloudConfig) { mutableStateOf(cloudConfig.githubRepository) }
    var githubBranch by remember(cloudConfig) { mutableStateOf(cloudConfig.githubBranch.ifBlank { "main" }) }
    var githubToken by remember(cloudConfig) { mutableStateOf(cloudConfig.githubToken) }

    var secretVisible by remember { mutableStateOf(false) }

    fun sanitizeInput(raw: String): String =
        raw.trim { it <= ' ' || it == '\u00A0' || it == '\u200B' || it == '\uFEFF' }

    fun normalizedRemotePath(raw: String, requireFolder: Boolean): String {
        val cleaned = sanitizeInput(raw).trim('/')
        return when {
            cleaned.isNotEmpty() -> "/$cleaned"
            requireFolder -> ""
            else -> "/"
        }
    }

    fun currentDrafts(
        overrideProvider: CloudSyncProviderType = provider,
        overrideEnabled: Boolean = enabled,
        overrideSyncMode: WebDavSyncMode = syncMode,
        overrideInterval: Int = syncIntervalMinutes
    ): Pair<CloudSyncConfig, WebDavConfig> {
        val clampedInterval = overrideInterval.coerceIn(
            WebDavConfig.MIN_SYNC_INTERVAL_MINUTES,
            WebDavConfig.MAX_SYNC_INTERVAL_MINUTES
        )
        val normPath = normalizedRemotePath(remoteRoot, syncSpecificFolderOnly)
        val cloud = CloudSyncConfig(
            provider = overrideProvider,
            enabled = overrideEnabled,
            remoteRootPath = normPath,
            syncSpecificFolderOnly = syncSpecificFolderOnly,
            syncMode = overrideSyncMode,
            syncIntervalMinutes = clampedInterval,
            googleDriveAccessToken = sanitizeInput(googleDriveToken),
            oneDriveAccessToken = sanitizeInput(oneDriveToken),
            dropboxAccessToken = sanitizeInput(dropboxToken),
            githubRepository = sanitizeInput(githubRepo),
            githubBranch = sanitizeInput(githubBranch).ifBlank { "main" },
            githubToken = sanitizeInput(githubToken)
        )
        val webDav = WebDavConfig(
            enabled = overrideEnabled && overrideProvider == CloudSyncProviderType.WEBDAV,
            serverUrl = sanitizeInput(serverUrl),
            username = sanitizeInput(username),
            password = sanitizeInput(password),
            remoteRootPath = normPath,
            autoSyncEnabled = overrideSyncMode != WebDavSyncMode.MANUAL_ONLY,
            syncSpecificFolderOnly = syncSpecificFolderOnly,
            syncMode = overrideSyncMode,
            syncIntervalMinutes = clampedInterval
        )
        return cloud to webDav
    }

    val cleanedFolder = sanitizeInput(remoteRoot).trim('/')
    val missingRequiredFolder = syncSpecificFolderOnly && cleanedFolder.isEmpty()
    val hasProviderCredentials = when (provider) {
        CloudSyncProviderType.WEBDAV -> sanitizeInput(serverUrl).isNotBlank()
        CloudSyncProviderType.GOOGLE_DRIVE -> sanitizeInput(googleDriveToken).isNotBlank()
        CloudSyncProviderType.ONEDRIVE -> sanitizeInput(oneDriveToken).isNotBlank()
        CloudSyncProviderType.DROPBOX -> sanitizeInput(dropboxToken).isNotBlank()
        CloudSyncProviderType.GITHUB -> sanitizeInput(githubRepo).contains("/") && sanitizeInput(githubToken).isNotBlank()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ToggleRow(
            title = strings.enableCloudSyncTitle,
            subtitle = strings.enableCloudSyncSubtitle,
            checked = enabled,
            onCheckedChange = { checked ->
                enabled = checked
                val (c, w) = currentDrafts(overrideEnabled = checked)
                onSave(c, w)
            }
        )

        SectionLabel(strings.cloudProviderSection)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CloudSyncProviderType.entries.forEach { p ->
                FilterChip(
                    selected = provider == p,
                    onClick = {
                        provider = p
                        val (c, w) = currentDrafts(overrideProvider = p)
                        onSave(c, w)
                    },
                    label = { Text(p.displayName, fontSize = 12.sp, maxLines = 1) }
                )
            }
        }

        // Provider setup hint banner
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = palette.surfaceElevated,
            modifier = Modifier
                .fillMaxWidth()
                .border(0.8.dp, palette.divider, RoundedCornerShape(10.dp))
        ) {
            Text(
                text = strings.cloudProviderSetupHint(provider),
                color = palette.inkSecondary,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(11.dp)
            )
        }

        when (provider) {
            CloudSyncProviderType.WEBDAV -> {
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    label = { Text(strings.webDavUrlLabel) },
                    placeholder = { Text("https://dav.jianguoyun.com/dav") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Uri
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(strings.webDavUserLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Email
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(strings.webDavPassLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Password
                    ),
                    visualTransformation = if (secretVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { secretVisible = !secretVisible }) {
                            Icon(
                                imageVector = if (secretVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            CloudSyncProviderType.GOOGLE_DRIVE -> {
                OutlinedTextField(
                    value = googleDriveToken,
                    onValueChange = { googleDriveToken = it },
                    label = { Text("Google Drive · ${strings.tokenAccessLabel}") },
                    placeholder = { Text("ya29.a0...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Password
                    ),
                    visualTransformation = if (secretVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { secretVisible = !secretVisible }) {
                            Icon(
                                imageVector = if (secretVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            CloudSyncProviderType.ONEDRIVE -> {
                OutlinedTextField(
                    value = oneDriveToken,
                    onValueChange = { oneDriveToken = it },
                    label = { Text("OneDrive · ${strings.tokenAccessLabel}") },
                    placeholder = { Text("EwB...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Password
                    ),
                    visualTransformation = if (secretVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { secretVisible = !secretVisible }) {
                            Icon(
                                imageVector = if (secretVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            CloudSyncProviderType.DROPBOX -> {
                OutlinedTextField(
                    value = dropboxToken,
                    onValueChange = { dropboxToken = it },
                    label = { Text("Dropbox · ${strings.tokenAccessLabel}") },
                    placeholder = { Text("sl.u....") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Password
                    ),
                    visualTransformation = if (secretVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { secretVisible = !secretVisible }) {
                            Icon(
                                imageVector = if (secretVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            CloudSyncProviderType.GITHUB -> {
                OutlinedTextField(
                    value = githubRepo,
                    onValueChange = { githubRepo = it },
                    label = { Text(strings.githubRepoLabel) },
                    placeholder = { Text("username/my-novels") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Uri
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = githubBranch,
                    onValueChange = { githubBranch = it },
                    label = { Text(strings.githubBranchLabel) },
                    placeholder = { Text("main") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = githubToken,
                    onValueChange = { githubToken = it },
                    label = { Text(strings.githubPatLabel) },
                    placeholder = { Text("ghp_... / github_pat_...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Password
                    ),
                    visualTransformation = if (secretVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { secretVisible = !secretVisible }) {
                            Icon(
                                imageVector = if (secretVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        HorizontalDivider(color = palette.divider)

        ToggleRow(
            title = strings.syncSpecificFolderOnlyTitle,
            subtitle = strings.syncSpecificFolderOnlySubtitle,
            checked = syncSpecificFolderOnly,
            onCheckedChange = { checked ->
                syncSpecificFolderOnly = checked
                if (!checked && remoteRoot.isBlank()) {
                    remoteRoot = "/"
                } else if (checked && remoteRoot.trim() == "/") {
                    remoteRoot = ""
                }
            }
        )

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (missingRequiredFolder || (!syncSpecificFolderOnly && cleanedFolder.isEmpty())) {
                palette.accentSoft
            } else {
                palette.surfaceElevated
            },
            modifier = Modifier
                .fillMaxWidth()
                .border(0.8.dp, palette.divider, RoundedCornerShape(10.dp))
        ) {
            val scopeText = when {
                syncSpecificFolderOnly && cleanedFolder.isNotEmpty() ->
                    "✓ ${provider.displayName} · /$cleanedFolder"
                syncSpecificFolderOnly ->
                    "⚠ ${strings.remoteFolderLabel} — ${strings.browseCloudFolderBtn}"
                cleanedFolder.isEmpty() ->
                    "⚠ ${provider.displayName} · / (Root)"
                else ->
                    "${provider.displayName} · /$cleanedFolder"
            }
            Text(
                text = scopeText,
                color = palette.inkPrimary,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(11.dp)
            )
        }

        OutlinedTextField(
            value = remoteRoot,
            onValueChange = { remoteRoot = it },
            label = { Text(strings.remoteFolderLabel) },
            placeholder = {
                Text(
                    when (provider) {
                        CloudSyncProviderType.GITHUB -> "/novels or /chapters"
                        CloudSyncProviderType.WEBDAV -> "/TypeHush or /Novels"
                        else -> "/TypeHush"
                    }
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Uri
            ),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedButton(
            enabled = hasProviderCredentials,
            onClick = {
                val (c, w) = currentDrafts()
                onSave(c, w)
                onBrowseFolders(c, w)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.browseCloudFolderBtn)
        }

        HorizontalDivider(color = palette.divider)

        SectionLabel(strings.syncStrategySection)

        WebDavSyncMode.entries.forEach { mode ->
            val isSelected = syncMode == mode
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) palette.accentSoft else palette.surfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (isSelected) 1.5.dp else 0.8.dp,
                        color = if (isSelected) palette.accent else palette.divider,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable {
                        syncMode = mode
                        val (c, w) = currentDrafts(overrideSyncMode = mode)
                        onSave(c, w)
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, palette.inkSecondary.copy(alpha = 0.5f), CircleShape)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.syncModeTitle(mode),
                            color = palette.inkPrimary,
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = strings.syncModeDescription(mode),
                            color = palette.inkSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        }

        if (syncMode == WebDavSyncMode.INTERVAL) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.surfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.8.dp, palette.divider, RoundedCornerShape(10.dp))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${strings.syncIntervalMinutesLabel}: $syncIntervalMinutes min",
                        color = palette.inkPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WebDavConfig.PRESET_INTERVAL_MINUTES.forEach { preset ->
                            FilterChip(
                                selected = syncIntervalMinutes == preset,
                                onClick = {
                                    syncIntervalMinutes = preset
                                    val (c, w) = currentDrafts(overrideInterval = preset)
                                    onSave(c, w)
                                },
                                label = { Text("${preset}m", fontSize = 12.sp, maxLines = 1) }
                            )
                        }
                    }
                    Slider(
                        value = syncIntervalMinutes.toFloat().coerceIn(1f, 120f),
                        onValueChange = { syncIntervalMinutes = it.roundToInt().coerceIn(1, 120) },
                        onValueChangeFinished = {
                            val (c, w) = currentDrafts(overrideInterval = syncIntervalMinutes)
                            onSave(c, w)
                        },
                        valueRange = 1f..120f
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                enabled = !isTesting && hasProviderCredentials,
                onClick = {
                    val (c, w) = currentDrafts()
                    onSave(c, w)
                    onTest(c, w)
                },
                modifier = Modifier.weight(1f)
            ) {
                if (isTesting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(strings.testConnectionBtn)
            }

            Button(
                onClick = {
                    val (c, w) = currentDrafts()
                    onSave(c, w)
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(strings.saveCloudConfigBtn)
            }
        }

        if (enabled && hasProviderCredentials) {
            OutlinedButton(
                enabled = !missingRequiredFolder,
                onClick = {
                    val (c, w) = currentDrafts()
                    onSave(c, w)
                    onSyncNow()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                val pendingTag = if (pendingCloudUploadCount > 0) " ($pendingCloudUploadCount)" else ""
                val folderTag = if (cleanedFolder.isNotEmpty()) " · /$cleanedFolder" else ""
                Text("${strings.syncNowBtn}$folderTag$pendingTag")
            }
        }

        if (!testResult.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.surfaceElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = testResult,
                    color = palette.inkPrimary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun AiSettingsTab(
    profiles: List<AiProfile>,
    activeId: String,
    isTesting: Boolean,
    testResult: String?,
    onSelect: (String) -> Unit,
    onSaveProfile: (AiProfile) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onTestProfile: (AiProfile) -> Unit
) {
    val palette = LocalTypeHushPalette.current
    var editingProfile by remember { mutableStateOf<AiProfile?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SectionLabel("已配置的 AI 模型（點擊切換啟用）")
            TextButton(
                onClick = {
                    editingProfile = AiProfile(
                        id = UUID.randomUUID().toString(),
                        name = "自訂 AI 模型",
                        providerType = AiProviderType.OPENAI_COMPATIBLE,
                        baseUrl = "https://api.openai.com/v1",
                        apiKey = "",
                        modelName = "gpt-4o-mini"
                    )
                }
            ) {
                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("新增配置")
            }
        }

        profiles.forEach { profile ->
            val isActive = profile.id == activeId
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isActive) palette.accentSoft else palette.surfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (isActive) 1.5.dp else 0.8.dp,
                        color = if (isActive) palette.accent else palette.divider,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelect(profile.id) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isActive) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "目前啟用",
                                    tint = palette.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = profile.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = palette.inkPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "${profile.providerType.displayName} · ${profile.modelName}",
                            fontSize = 12.sp,
                            color = palette.inkSecondary
                        )
                        Text(
                            text = if (profile.apiKey.isBlank()) "尚未設定 API Key" else "API Key 已加密儲存",
                            fontSize = 11.sp,
                            color = if (profile.apiKey.isBlank()) palette.accent else palette.inkSecondary
                        )
                    }

                    IconButton(onClick = { editingProfile = profile }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "編輯", tint = palette.inkPrimary)
                    }
                    if (profiles.size > 1) {
                        IconButton(onClick = { onDeleteProfile(profile.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "刪除", tint = palette.inkSecondary)
                        }
                    }
                }
            }
        }

        if (!testResult.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.surfaceElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = testResult,
                    color = palette.inkPrimary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }

    editingProfile?.let { target ->
        AiProfileEditorDialog(
            initial = target,
            isTesting = isTesting,
            onDismiss = { editingProfile = null },
            onTest = onTestProfile,
            onSave = { updated ->
                onSaveProfile(updated)
                editingProfile = null
            }
        )
    }
}

@Composable
private fun AiProfileEditorDialog(
    initial: AiProfile,
    isTesting: Boolean,
    onDismiss: () -> Unit,
    onTest: (AiProfile) -> Unit,
    onSave: (AiProfile) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var providerType by remember { mutableStateOf(initial.providerType) }
    var baseUrl by remember { mutableStateOf(initial.baseUrl) }
    var apiKey by remember { mutableStateOf(initial.apiKey) }
    var modelName by remember { mutableStateOf(initial.modelName) }
    var systemPrompt by remember { mutableStateOf(initial.systemPrompt) }
    var temperature by remember { mutableFloatStateOf(initial.temperature) }
    var keyVisible by remember { mutableStateOf(false) }

    fun draft() = initial.copy(
        name = name.trim().ifEmpty { modelName.trim() },
        providerType = providerType,
        baseUrl = baseUrl.trim(),
        apiKey = apiKey.trim(),
        modelName = modelName.trim(),
        systemPrompt = systemPrompt.trim(),
        temperature = temperature
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("編輯 AI 模型配置", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AiProviderType.entries.forEach { type ->
                        FilterChip(
                            selected = providerType == type,
                            onClick = {
                                providerType = type
                                if (type == AiProviderType.GEMINI && !baseUrl.contains("googleapis")) {
                                    baseUrl = "https://generativelanguage.googleapis.com"
                                    if (modelName.isBlank() || modelName.contains("deepseek")) {
                                        modelName = "gemini-2.5-flash"
                                    }
                                } else if (type == AiProviderType.OPENAI_COMPATIBLE && baseUrl.contains("googleapis")) {
                                    baseUrl = "https://api.deepseek.com/v1"
                                    modelName = "deepseek-chat"
                                }
                            },
                            label = { Text(if (type == AiProviderType.GEMINI) "Gemini 原生" else "OpenAI 兼容", fontSize = 12.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("顯示名稱") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("API Base URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text("模型名稱（如 gemini-2.5-flash / deepseek-chat）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API Key") },
                    singleLine = true,
                    visualTransformation = if (keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { keyVisible = !keyVisible }) {
                            Icon(
                                imageVector = if (keyVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "創意度 Temperature：${String.format("%.2f", temperature)}",
                    fontSize = 12.sp
                )
                Slider(
                    value = temperature,
                    onValueChange = { temperature = it },
                    valueRange = 0f..1.5f
                )

                OutlinedTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    label = { Text("小說寫作系統提示詞 (System Prompt)") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    enabled = !isTesting && modelName.isNotBlank(),
                    onClick = { onTest(draft()) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text("測試此模型連線")
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = modelName.isNotBlank(),
                onClick = { onSave(draft()) }
            ) {
                Text("儲存", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
private fun UpdateSettingsTab(
    config: UpdateConfig,
    otaState: OtaUpdateState,
    onSaveConfig: (UpdateConfig) -> Unit,
    onCheckForUpdates: () -> Unit,
    onStartDownload: (AppUpdateInfo) -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onInstallReadyApk: () -> Unit,
    onOpenWebUrl: (String) -> Unit,
    onClearIgnoredVersion: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    var autoCheck by remember(config) { mutableStateOf(config.autoCheckOnStartup) }
    var githubToken by remember(config) { mutableStateOf(config.githubToken) }
    var tokenVisible by remember { mutableStateOf(false) }
    val timeFormatter = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    fun sanitizeInput(raw: String): String =
        raw.trim { it <= ' ' || it == '\u00A0' || it == '\u200B' || it == '\uFEFF' }

    fun currentDraft() = config.copy(
        autoCheckOnStartup = autoCheck,
        githubToken = sanitizeInput(githubToken)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.surfaceElevated,
            modifier = Modifier
                .fillMaxWidth()
                .border(0.8.dp, palette.divider, RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "TypeHush v${com.typehush.writer.BuildConfig.VERSION_NAME}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary
                )
                Text(
                    text = "版本代碼 Build ${com.typehush.writer.BuildConfig.VERSION_CODE} · GitHub：ArimaniZeon/TypeHush",
                    fontSize = 12.sp,
                    color = palette.inkSecondary
                )

                val statusText = when (otaState) {
                    OtaUpdateState.Idle -> "尚未檢查更新"
                    OtaUpdateState.Checking -> "正在向 GitHub 查詢最新版本…"
                    is OtaUpdateState.UpToDate ->
                        "✓ 已是最新版本（檢查於 ${timeFormatter.format(Date(otaState.checkedAtMillis))}）"
                    is OtaUpdateState.UpdateAvailable ->
                        "發現新版本 v${otaState.info.latestVersion}（來源：${otaState.info.sourceType.displayName}）"
                    is OtaUpdateState.Downloading -> {
                        val pct = otaState.progress?.let { "${(it * 100).toInt()}%" } ?: ""
                        "${otaState.stageLabel} $pct".trim()
                    }
                    is OtaUpdateState.ReadyToInstall ->
                        "✓ v${otaState.info.latestVersion} 安裝包已下載完成，等待安裝"
                    is OtaUpdateState.Error ->
                        "✗ ${otaState.message}"
                }

                Text(
                    text = statusText,
                    fontSize = 13.sp,
                    color = if (otaState is OtaUpdateState.UpdateAvailable || otaState is OtaUpdateState.ReadyToInstall) {
                        palette.accent
                    } else {
                        palette.inkPrimary
                    },
                    lineHeight = 19.sp
                )

                if (otaState is OtaUpdateState.Downloading) {
                    val progress = otaState.progress
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "${formatFileSize(otaState.downloadedBytes)} / ${formatFileSize(otaState.totalBytes)}",
                            fontSize = 11.sp,
                            color = palette.inkSecondary
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        // Primary action buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                enabled = otaState !is OtaUpdateState.Checking && otaState !is OtaUpdateState.Downloading,
                onClick = {
                    val draft = currentDraft()
                    if (draft != config) {
                        onSaveConfig(draft)
                    }
                    onCheckForUpdates()
                },
                modifier = Modifier.weight(1f)
            ) {
                if (otaState is OtaUpdateState.Checking) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("檢查更新")
            }

            when (otaState) {
                is OtaUpdateState.UpdateAvailable -> {
                    val info = otaState.info
                    val canDownloadInApp = !info.requiresAuthToken || sanitizeInput(githubToken).isNotBlank()
                    OutlinedButton(
                        onClick = {
                            if (canDownloadInApp) {
                                val draft = currentDraft()
                                if (draft != config) onSaveConfig(draft)
                                onStartDownload(info)
                            } else {
                                onOpenUpdateDialog()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("更新 v${info.latestVersion}")
                    }
                }

                is OtaUpdateState.Downloading -> {
                    OutlinedButton(
                        onClick = onOpenUpdateDialog,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("查看下載進度")
                    }
                }

                is OtaUpdateState.ReadyToInstall -> {
                    OutlinedButton(
                        onClick = onInstallReadyApk,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("立即安裝")
                    }
                }

                else -> {
                    OutlinedButton(
                        onClick = { onOpenWebUrl("https://github.com/ArimaniZeon/TypeHush/actions") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("開啟 GitHub")
                    }
                }
            }
        }

        HorizontalDivider(color = palette.divider)

        ToggleRow(
            title = "啟動時自動檢查更新",
            subtitle = "每次打開 App 時於背景比對 GitHub 最新版本，有更新時彈出提示視窗",
            checked = autoCheck,
            onCheckedChange = {
                autoCheck = it
                onSaveConfig(currentDraft().copy(autoCheckOnStartup = it))
            }
        )

        if (config.ignoredVersion.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "已於啟動時略過版本：v${config.ignoredVersion}",
                    fontSize = 12.sp,
                    color = palette.inkSecondary
                )
                TextButton(onClick = onClearIgnoredVersion) {
                    Text("重設提醒")
                }
            }
        }

        HorizontalDivider(color = palette.divider)

        var showAdvancedToken by remember(config.githubToken) { mutableStateOf(config.githubToken.isNotBlank()) }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = palette.surfaceElevated,
            modifier = Modifier
                .fillMaxWidth()
                .border(0.8.dp, palette.divider, RoundedCornerShape(10.dp))
        ) {
            Text(
                text = "✓ 已啟用免 Token 官方直連通道（ota-latest 分支），檢查與下載更新均無需填寫 GitHub Token，並自動進行 APK SHA-256 完整性校驗。",
                color = palette.inkPrimary,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(12.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showAdvancedToken = !showAdvancedToken }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SectionLabel("進階選項：備援 GitHub Token（一般無需填寫）")
            Text(
                text = if (showAdvancedToken) "收合" else "展開",
                fontSize = 12.sp,
                color = palette.accent
            )
        }

        if (showAdvancedToken) {
            OutlinedTextField(
                value = githubToken,
                onValueChange = { githubToken = it },
                label = { Text("GitHub Personal Access Token（選填）") },
                placeholder = { Text("僅當備援下載 Actions Artifact 時需要") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Password
                ),
                visualTransformation = if (tokenVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { tokenVisible = !tokenVisible }) {
                        Icon(
                            imageVector = if (tokenVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "顯示/隱藏 Token"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (githubToken.isNotBlank() || config.githubToken.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            githubToken = ""
                            onSaveConfig(currentDraft().copy(githubToken = ""))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("清除 Token")
                    }
                }
                Button(
                    onClick = { onSaveConfig(currentDraft()) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("儲存更新設定")
                }
            }

            Text(
                text = "若填入 Token，將以 Android Keystore AES-256-GCM 加密儲存於本機，僅作為無法存取 ota-latest 分支與 GitHub Releases 時的備援通道。",
                color = palette.inkSecondary,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    val palette = LocalTypeHushPalette.current
    Text(
        text = text,
        color = palette.inkSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalTypeHushPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = palette.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = palette.inkSecondary, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
