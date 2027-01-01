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
import com.typehush.writer.data.model.AppSettings
import com.typehush.writer.data.model.AppUpdateInfo
import com.typehush.writer.data.model.DoNotDisturbMode
import com.typehush.writer.data.model.EditorFontFamily
import com.typehush.writer.data.model.EditorSettings
import com.typehush.writer.data.model.OtaUpdateState
import com.typehush.writer.data.model.ReaderTheme
import com.typehush.writer.data.model.UpdateConfig
import com.typehush.writer.data.model.WebDavConfig
import com.typehush.writer.data.model.WebDavSyncMode
import com.typehush.writer.ui.components.formatFileSize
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
    onUpdateEditor: (EditorSettings) -> Unit,
    onOpenSystemImePicker: () -> Unit = {},
    onOpenPhysicalKeyboardSettings: () -> Unit = {},
    onOpenDndPolicySettings: () -> Unit = {},
    onUpdateWebDav: (WebDavConfig) -> Unit,
    onTestWebDav: (WebDavConfig) -> Unit,
    onBrowseWebDavFolders: (WebDavConfig) -> Unit,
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
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvasBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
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
                    contentDescription = "返回",
                    tint = palette.inkPrimary
                )
            }
            Text(
                text = "設定",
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
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("外觀", fontSize = 13.sp, maxLines = 1) })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("WebDAV", fontSize = 13.sp, maxLines = 1) })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("AI 模型", fontSize = 13.sp, maxLines = 1) })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("軟體更新", fontSize = 13.sp, maxLines = 1) })
        }

        HorizontalDivider(color = palette.divider)

        when (selectedTab) {
            0 -> AppearanceSettingsTab(
                editor = settings.editor,
                hardwareKeyboardStatus = hardwareKeyboardStatus,
                systemImeStatus = systemImeStatus,
                hasDndPolicyAccess = hasDndPolicyAccess,
                onUpdate = onUpdateEditor,
                onOpenSystemImePicker = onOpenSystemImePicker,
                onOpenPhysicalKeyboardSettings = onOpenPhysicalKeyboardSettings,
                onOpenDndPolicySettings = onOpenDndPolicySettings
            )

            1 -> WebDavSettingsTab(
                config = settings.webDav,
                pendingCloudUploadCount = pendingCloudUploadCount,
                isTesting = isTestingWebDav,
                testResult = webDavTestResult,
                onSave = onUpdateWebDav,
                onTest = onTestWebDav,
                onBrowseFolders = onBrowseWebDavFolders,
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
    editor: EditorSettings,
    hardwareKeyboardStatus: HardwareKeyboardStatus,
    systemImeStatus: SystemImeStatus,
    hasDndPolicyAccess: Boolean,
    onUpdate: (EditorSettings) -> Unit,
    onOpenSystemImePicker: () -> Unit,
    onOpenPhysicalKeyboardSettings: () -> Unit,
    onOpenDndPolicySettings: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        SectionLabel("護眼閱讀主題")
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
                        .width(86.dp)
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
                        text = theme.displayName,
                        color = themePalette.inkPrimary,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }

        SectionLabel("字體風格")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EditorFontFamily.entries.forEach { family ->
                FilterChip(
                    selected = editor.fontFamily == family,
                    onClick = { onUpdate(editor.copy(fontFamily = family)) },
                    label = { Text(family.displayName, fontSize = 13.sp) }
                )
            }
        }

        SectionLabel("字體大小：${editor.fontSizeSp.roundToInt()} sp")
        Slider(
            value = editor.fontSizeSp,
            onValueChange = { onUpdate(editor.copy(fontSizeSp = it)) },
            valueRange = 14f..26f
        )

        SectionLabel("行距倍數：${String.format("%.2f", editor.lineHeightMultiplier)}x")
        Slider(
            value = editor.lineHeightMultiplier,
            onValueChange = { onUpdate(editor.copy(lineHeightMultiplier = it)) },
            valueRange = 1.3f..2.2f
        )

        SectionLabel("左右邊距：${editor.horizontalPaddingDp.roundToInt()} dp")
        Slider(
            value = editor.horizontalPaddingDp,
            onValueChange = { onUpdate(editor.copy(horizontalPaddingDp = it)) },
            valueRange = 10f..40f
        )

        HorizontalDivider(color = palette.divider)

        SectionLabel("Pomera 專用機與專注體驗")

        ToggleRow(
            title = "專注模式（居中行聚焦＋上下模糊）",
            subtitle = "強制將目前正在輸入的行鎖定在頁面正中央，僅保持當前行與上下各一行清晰可見，其餘文字柔焦模糊",
            checked = editor.focusModeEnabled,
            onCheckedChange = { onUpdate(editor.copy(focusModeEnabled = it)) }
        )

        ToggleRow(
            title = "專注模式啟用 Pomera 專用機介面",
            subtitle = "開啟專注模式時自動隱藏頂欄與系統列、保持螢幕常亮，並於底部顯示 Pomera DM250 風格單行等寬狀態列（章節字數／今日進度／行列／時鐘／電量）",
            checked = editor.pomeraFocusMachineMode,
            onCheckedChange = { onUpdate(editor.copy(pomeraFocusMachineMode = it)) }
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "每日寫作目標：${editor.dailyWordGoal} 字",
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
                        label = { Text("${goal}字", fontSize = 12.sp) }
                    )
                }
            }
        }

        ToggleRow(
            title = "換行自動段首縮排（　　）",
            subtitle = "按下 Enter 換行時自動加入兩個全形中文空格",
            checked = editor.autoIndentOnNewLine,
            onCheckedChange = { onUpdate(editor.copy(autoIndentOnNewLine = it)) }
        )

        ToggleRow(
            title = "打字機底部留白模式",
            subtitle = "正文下方保留充裕捲動空間，讓視線常駐螢幕中段",
            checked = editor.typewriterMode,
            onCheckedChange = { onUpdate(editor.copy(typewriterMode = it)) }
        )

        ToggleRow(
            title = "全屏模式顯示精簡字數與今日進度",
            subtitle = "於右上角半透明浮動膠囊中顯示當前章節字數與今日寫作進度",
            checked = editor.showWordCountInFullscreen,
            onCheckedChange = { onUpdate(editor.copy(showWordCountInFullscreen = it)) }
        )

        HorizontalDivider(color = palette.divider)

        SectionLabel("免 Android 系統通知打擾（勿擾模式）")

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
                                contentDescription = "已選擇",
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
                            text = dndMode.displayName,
                            color = palette.inkPrimary,
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = dndMode.description,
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
                            text = "⚠ 需要授權系統「勿擾權限」才能自動禁止通知",
                            color = palette.accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "授權後，TypeHush 僅會在您指定的寫作情境下暫時屏蔽系統通知與彈窗（保留鬧鐘），切出 App 時會自動恢復您原本的通知狀態。",
                            color = palette.inkPrimary,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        )
                        Button(
                            onClick = onOpenDndPolicySettings,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("前往系統設定開啟 TypeHush 勿擾權限")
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
                        text = "✓ 已取得系統勿擾權限（生效時禁止所有通知與彈窗、保留系統鬧鐘，離開 App 自動恢復）",
                        color = palette.inkPrimary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(11.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = palette.divider)

        SectionLabel("藍牙／外接實體鍵盤與 Gboard 支援")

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
                        val name = hardwareKeyboardStatus.detectedDeviceName?.let { "：$it" }.orEmpty()
                        "⌨ 已偵測到系統標準實體鍵盤$name（目前輸入法：${systemImeStatus.activeImeLabel}$diagSuffix）\n語言切換與組字選字完整交由 Gboard 原生處理 · 快捷鍵：Ctrl+F 搜尋目前文件 · Ctrl+/ 符號選字 · Ctrl+Shift+F 專注模式 · Ctrl+S 同步"
                    }
                    hardwareKeyboardStatus.recognition == HardwareKeyboardRecognition.NON_STANDARD_HID -> {
                        val name = hardwareKeyboardStatus.detectedDeviceName?.let { "：$it" }.orEmpty()
                        "⌨ 已偵測到相容模式藍牙鍵盤$name（系統「實體鍵盤」未辨識此裝置$diagSuffix）\nTypeHush 已啟用免閃退相容模式：實體鍵盤輸入與 Ctrl+F／Ctrl+Z／Ctrl+S／Ctrl+/ 快捷鍵皆可正常使用，且不會強行關閉 Gboard 以避免輸入法閃退"
                    }
                    editor.forceHardwareKeyboardMode ->
                        "⌨ 已手動強制啟用實體鍵盤模式（目前輸入法：${systemImeStatus.activeImeLabel}$diagSuffix；點擊編輯區不主動彈出虛擬鍵盤）"
                    else ->
                        "目前未偵測到外接藍牙／實體鍵盤（目前輸入法：${systemImeStatus.activeImeLabel}$diagSuffix）；連接後或按下任意實體鍵將自動啟用"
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
                        text = "⚠ 偵測到系統「實體鍵盤顯示螢幕鍵盤」目前為開啟狀態",
                        color = palette.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "此 Android 系統開關會強制 Gboard 停留在觸控鍵盤模式，導致連接藍牙鍵盤時仍反覆彈出虛擬鍵盤，且按下數字鍵 1–9 會直接輸入數字而非選字。建議關閉該系統開關，讓 Gboard 進入實體鍵盤模式。",
                        color = palette.inkPrimary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                    Button(
                        onClick = onOpenPhysicalKeyboardSettings,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("前往系統實體鍵盤設定關閉螢幕鍵盤")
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
                Text("系統實體鍵盤設定", fontSize = 12.sp, maxLines = 1)
            }
            OutlinedButton(
                onClick = onOpenSystemImePicker,
                modifier = Modifier.weight(1f)
            ) {
                Text("切換系統輸入法", fontSize = 12.sp, maxLines = 1)
            }
        }

        ToggleRow(
            title = "外接標準實體鍵盤時自動隱藏虛擬鍵盤",
            subtitle = "連接系統辨識的標準實體鍵盤（如羅技）時自動隱藏完整虛擬鍵盤並保留 Gboard 浮島；未獲系統辨識的折疊 BLE 鍵盤則自動走免閃退相容模式，絕不打斷 Gboard 選字",
            checked = editor.hideVirtualKeyboardWithHardwareKeyboard,
            onCheckedChange = { onUpdate(editor.copy(hideVirtualKeyboardWithHardwareKeyboard = it)) }
        )

        ToggleRow(
            title = "強制啟用實體鍵盤不彈窗模式（手動覆寫）",
            subtitle = "若使用未被系統「實體鍵盤」辨識的折疊鍵盤，但希望點擊正文時不主動彈出虛擬鍵盤（且不會強殺正在組字的 Gboard），可手動開啟此項",
            checked = editor.forceHardwareKeyboardMode,
            onCheckedChange = { onUpdate(editor.copy(forceHardwareKeyboardMode = it)) }
        )

        ToggleRow(
            title = "實體鍵盤符號／選字快捷鍵",
            subtitle = "符號候選列支援 1–9 選字、空白／右鍵下一頁、左鍵上一頁；Gboard 組字時完整放行 1–9 與方向鍵，平常書寫時左右鍵正常移動光標",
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
                    text = "⌨ Pomera 全鍵盤流快捷鍵一覽",
                    color = palette.accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "• Ctrl+K / Alt+M / F1：開啟 Pomera 全鍵盤指令面板（MENU）\n" +
                        "• Ctrl+P / Alt+O：快速切換章節（Enter 主稿 / Shift+Enter 分割）\n" +
                        "• Alt+F / Ctrl+Shift+F：專注模式（Pomera 專用機）\n" +
                        "• Ctrl+\\ / Alt+V：開關雙畫面分割（人物／大綱／世界觀／伏筆）\n" +
                        "• Alt+W / Ctrl+Shift+\\：切換主稿 ↔ 分割畫面焦點\n" +
                        "• Ctrl+Shift+E：匯入／匯出設定集與全書 AI 整理包\n" +
                        "• Ctrl+Shift+W：今日字數統計與目標設定\n" +
                        "• Ctrl+/：電電轉換器 Markdown 與中文標點 1–9 選字\n" +
                        "• Ctrl+F 搜尋本文 · Ctrl+B 書庫 · Ctrl+N 新章節 · Ctrl+S 同步 · Ctrl+J AI助手 · Esc 退出專注/全屏",
                    color = palette.inkSecondary,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )
            }
        }
    }
}

@Composable
private fun WebDavSettingsTab(
    config: WebDavConfig,
    pendingCloudUploadCount: Int,
    isTesting: Boolean,
    testResult: String?,
    onSave: (WebDavConfig) -> Unit,
    onTest: (WebDavConfig) -> Unit,
    onBrowseFolders: (WebDavConfig) -> Unit,
    onSyncNow: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    var enabled by remember(config) { mutableStateOf(config.enabled) }
    var serverUrl by remember(config) { mutableStateOf(config.serverUrl) }
    var username by remember(config) { mutableStateOf(config.username) }
    var password by remember(config) { mutableStateOf(config.password) }
    var remoteRoot by remember(config) { mutableStateOf(config.remoteRootPath) }
    var syncMode by remember(config) { mutableStateOf(config.effectiveSyncMode) }
    var syncIntervalMinutes by remember(config) { mutableIntStateOf(config.safeSyncIntervalMinutes) }
    var syncSpecificFolderOnly by remember(config) { mutableStateOf(config.syncSpecificFolderOnly) }
    var passwordVisible by remember { mutableStateOf(false) }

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

    fun currentDraft() = WebDavConfig(
        enabled = enabled,
        serverUrl = sanitizeInput(serverUrl),
        username = sanitizeInput(username),
        password = sanitizeInput(password),
        remoteRootPath = normalizedRemotePath(remoteRoot, syncSpecificFolderOnly),
        autoSyncEnabled = syncMode != WebDavSyncMode.MANUAL_ONLY,
        syncSpecificFolderOnly = syncSpecificFolderOnly,
        syncMode = syncMode,
        syncIntervalMinutes = syncIntervalMinutes.coerceIn(
            WebDavConfig.MIN_SYNC_INTERVAL_MINUTES,
            WebDavConfig.MAX_SYNC_INTERVAL_MINUTES
        )
    )

    val cleanedFolder = sanitizeInput(remoteRoot).trim('/')
    val missingRequiredFolder = syncSpecificFolderOnly && cleanedFolder.isEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ToggleRow(
            title = "啟用 WebDAV 雲端同步",
            subtitle = "支援堅果雲、Nextcloud、OwnCloud、Alist 及家用 NAS",
            checked = enabled,
            onCheckedChange = {
                enabled = it
                onSave(currentDraft().copy(enabled = it))
            }
        )

        OutlinedTextField(
            value = serverUrl,
            onValueChange = { serverUrl = it },
            label = { Text("伺服器網址 (Server URL)") },
            placeholder = { Text("例如 https://dav.jianguoyun.com/dav") },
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
            label = { Text("帳號 (Username)") },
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
            label = { Text("密碼 / 應用專用密碼") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Password
            ),
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = "顯示/隱藏密碼"
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        HorizontalDivider(color = palette.divider)

        SectionLabel("同步範圍（指定雲端資料夾）")

        ToggleRow(
            title = "僅同步指定雲端資料夾（避免全盤同步）",
            subtitle = "開啟後僅與下方指定的專屬資料夾雙向同步，不會掃描或同步整個雲端硬碟",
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

        // Scope summary banner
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
                    "✓ 僅同步指定資料夾：/$cleanedFolder（已隔離雲端硬碟其他目錄）"
                syncSpecificFolderOnly ->
                    "⚠ 尚未指定同步資料夾：請點擊下方「瀏覽並選擇雲端資料夾」或手動輸入路徑，指定前不會執行同步"
                cleanedFolder.isEmpty() ->
                    "⚠ 全盤同步模式：將同步伺服器根目錄 / 下所有支援的文字檔"
                else ->
                    "目前同步目錄：/$cleanedFolder"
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
            label = {
                Text(
                    if (syncSpecificFolderOnly) {
                        "指定雲端同步資料夾路徑（必填）"
                    } else {
                        "遠端目錄路徑（留空或 / 連至根目錄）"
                    }
                )
            },
            placeholder = { Text("例如 /我的坚果云/TypeHush 或 /Novels") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Uri
            ),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedButton(
            enabled = serverUrl.isNotBlank(),
            onClick = {
                val draft = currentDraft()
                onSave(draft)
                onBrowseFolders(draft)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("瀏覽並選擇雲端資料夾")
        }

        HorizontalDivider(color = palette.divider)

        SectionLabel("雲端同步策略（省流量與本機暫存）")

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
                        onSave(
                            currentDraft().copy(
                                syncMode = mode,
                                autoSyncEnabled = mode != WebDavSyncMode.MANUAL_ONLY
                            )
                        )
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
                                contentDescription = "已選擇",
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
                            text = mode.displayName,
                            color = palette.inkPrimary,
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = mode.description,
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
                        text = "定時推送間隔：每 $syncIntervalMinutes 分鐘推送一次",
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
                                    onSave(currentDraft().copy(syncIntervalMinutes = preset))
                                },
                                label = { Text("${preset}分", fontSize = 12.sp, maxLines = 1) }
                            )
                        }
                    }
                    Slider(
                        value = syncIntervalMinutes.toFloat().coerceIn(1f, 120f),
                        onValueChange = { syncIntervalMinutes = it.roundToInt().coerceIn(1, 120) },
                        onValueChangeFinished = {
                            onSave(currentDraft().copy(syncIntervalMinutes = syncIntervalMinutes))
                        },
                        valueRange = 1f..120f
                    )
                    Text(
                        text = "僅在該時段內有本地編輯修改時才會批次上傳異動檔案；若未編輯則完全不發起 WebDAV 連線。",
                        color = palette.inkSecondary,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = palette.surfaceElevated,
            modifier = Modifier
                .fillMaxWidth()
                .border(0.8.dp, palette.divider, RoundedCornerShape(10.dp))
        ) {
            val pendingSuffix = if (pendingCloudUploadCount > 0) {
                "\n目前本機有 $pendingCloudUploadCount 份已安全保存的檔案等待推送至雲端。"
            } else {
                ""
            }
            Text(
                text = "✓ 本機密集保存始終開啟：無論選擇哪種雲端同步策略，每次編輯停筆約 0.75 秒及切換背景時都會以原子寫入安全保存在本機，下次重啟直接讀取最新進度，不會遺失任何稿件。$pendingSuffix",
                color = palette.inkSecondary,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(11.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                enabled = !isTesting && serverUrl.isNotBlank(),
                onClick = {
                    val draft = currentDraft()
                    onSave(draft)
                    onTest(draft)
                },
                modifier = Modifier.weight(1f)
            ) {
                if (isTesting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("測試連接")
            }

            Button(
                onClick = { onSave(currentDraft()) },
                modifier = Modifier.weight(1f)
            ) {
                Text("儲存設定")
            }
        }

        if (enabled && serverUrl.isNotBlank()) {
            OutlinedButton(
                enabled = !missingRequiredFolder,
                onClick = {
                    onSave(currentDraft())
                    onSyncNow()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                val pendingTag = if (pendingCloudUploadCount > 0) "（$pendingCloudUploadCount 份待上傳）" else ""
                Text(
                    if (missingRequiredFolder) {
                        "請先指定雲端資料夾再執行同步"
                    } else if (cleanedFolder.isNotEmpty()) {
                        "立即與 /$cleanedFolder 雙向同步$pendingTag"
                    } else {
                        "立即執行雙向全量同步$pendingTag"
                    }
                )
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

        Text(
            text = "提示：建議先填寫網址與帳密，點擊「瀏覽並選擇雲端資料夾」直接進入雲端目錄並選擇或新建專屬小說資料夾（如 /我的坚果云/TypeHush）；所有憑證均以 Android Keystore AES-256-GCM 加密儲存於本機。",
            color = palette.inkSecondary,
            fontSize = 12.sp,
            lineHeight = 18.sp
        )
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
