# 更新日誌 (Changelog)

本專案遵循語意化版本規則（`vMAJOR.MINOR.PATCH`）：
- **MAJOR**：架構級改動或不相容的大版本更新
- **MINOR**：新增功能或體驗優化
- **PATCH**：問題修復（Bug Fix）與微調

---

## [v0.12.0] - 2027-01-01

### 新增功能與全面體驗升級
- **自動記憶前次編輯文件與游標位置（Cursor Memory）**：
  - 於 [`AppSettings.fileCursorPositions`](app/src/main/java/com/typehush/writer/data/model/AppSettings.kt) 與 [`MainViewModel`](app/src/main/java/com/typehush/writer/ui/MainViewModel.kt) 自動記錄每份文件的最後游標位置（最多保留 200 份文件，切頁、停筆與退背景即時寫入），重新開啟 App 或切換章節時自動還原至前次編輯處並平滑捲動定位，不再總是跳至文末。
- **整合極簡專用機介面至一般模式（去品牌化並純粹化專注模式）**：
  - 移除「Pomera」品牌字樣，將極簡頂欄與單行等寬底部狀態列（章節名、總字數、今日進度、`L:C` 行列、勿擾標記、時鐘、電量與快捷按鈕）直接整合進一般寫作模式，開啟即享純粹無雜訊介面；點擊「專注模式」後則純粹聚焦頁面中央行段並啟用外圍光學高斯模糊（[`EditorScreen.kt`](app/src/main/java/com/typehush/writer/ui/editor/EditorScreen.kt)、[`PomeraOverlays.kt`](app/src/main/java/com/typehush/writer/ui/editor/PomeraOverlays.kt)）。
- **新增 3 款內建開源字體與 30sp 大字體支援**：
  - 內建 **仿打字機（Courier Prime）**、**Google 開放字型（Roboto Slab）** 與 **macOS 預設風格（Inter）** 實體字型檔（`app/src/main/res/font/`），原生編輯器（[`NativeNovelEditText.kt`](app/src/main/java/com/typehush/writer/ui/editor/NativeNovelEditText.kt)）與預覽皆即時套用。
  - 字體大小調整上限自 26sp 提升至 **30sp**（`14sp–30sp`）。
- **移除強制中文段首縮排**：
  - 預設關閉換行段首縮排（`autoIndentOnNewLine = false`），移除換行與新建章節（[`LocalNovelRepository.createChapter`](app/src/main/java/com/typehush/writer/data/storage/LocalNovelRepository.kt)）時強制插入兩個中文全形空格的行為，完整相容中、英、日、韓等各語系寫作習慣。
- **通用 Markdown 快捷列 & 移除中文全形標點列**：
  - 去品牌化移除「電電MD」與「標點」分頁，於 [`QuickWritingToolbar`](app/src/main/java/com/typehush/writer/ui/editor/QuickWritingToolbar.kt) 及外接鍵盤 `Ctrl+/` 選單（[`CandidatePaginationState.MARKDOWN_FORMAT_ITEMS`](app/src/main/java/com/typehush/writer/domain/HardwareKeyboardInputController.kt)）直接呈現通用一鍵 Markdown 格式選項（`H1–H3`、粗體、斜體、刪除線、行內程式、引用、清單、待辦、連結、圖片、分隔線、表格、注腳、Ruby 注音、分頁符），同時移除中文全形標點輸入列以符合多語系寫作需求。
- **四語系多語言介面（i18n）**：
  - 新增 [`AppStrings.kt`](app/src/main/java/com/typehush/writer/ui/i18n/AppStrings.kt)，支援 **English（預設回退語系）**、**繁體中文**、**日本語**、**한국어**；預設跟隨裝置系統語言自動切換，亦可於「設定 → 外觀」隨時手動變更並即時生效。
- **多雲端雙向同步（WebDAV / Google Drive / OneDrive / Dropbox / GitHub）**：
  - 新增統一多雲端同步架構（[`CloudStorageBackend.kt`](app/src/main/java/com/typehush/writer/data/cloud/CloudStorageBackend.kt)、[`CloudProviderBackends.kt`](app/src/main/java/com/typehush/writer/data/cloud/CloudProviderBackends.kt)、[`UnifiedCloudSyncEngine.kt`](app/src/main/java/com/typehush/writer/data/cloud/UnifiedCloudSyncEngine.kt)）與 [`CloudSyncSettingsTab`](app/src/main/java/com/typehush/writer/ui/settings/SettingsScreen.kt)。
  - 除既有的 WebDAV 外，全面支援 **Google Drive（API v3）**、**OneDrive（Microsoft Graph v1.0）**、**Dropbox（API v2）** 與 **GitHub 倉庫（Contents API v3）**，所有服務皆支援憑證 AES-256-GCM 加密儲存、連線測試、視覺化瀏覽／新建雲端資料夾，以及 **「僅同步指定資料夾」** 安全隔離保護。

---

## [v0.11.0] - 2027-01-01

### 新增功能（Pomera DM250 沉浸式專用機體驗）
- **專注模式升級為 Pomera 專用機模式（Pomera Dedicated Machine Mode）**：
  - 新增高對比 **「Pomera 墨黑」** 專用機配色主題（[`TypeHushTheme.kt`](app/src/main/java/com/typehush/writer/ui/theme/TypeHushTheme.kt)），於「設定 → 外觀」可一鍵切換。
  - 啟用專注模式時（可於「設定 → 外觀」自由開關 **「專注模式啟用 Pomera 專用機介面」**，預設開啟），自動隱藏頂欄與 Android 系統列、鎖定螢幕常亮（`FLAG_KEEP_SCREEN_ON`），搭配既有 GPU 移軸三行聚焦高斯模糊，並於最底部顯示經典 Pomera DM250 單行等寬狀態列（[`PomeraDedicatedStatusBar`](app/src/main/java/com/typehush/writer/ui/editor/PomeraOverlays.kt)）：即時呈現章節名稱、本篇字數、今日進度、游標行列（`L:C`）、勿擾標記、時鐘與電量。
- **雙畫面分割（2 畫面編輯）＋人物設定等資料匯入／匯出（支援外部 AI 整理整部小說）**：
  - 導入自適應雙畫面分割（[`SplitReferencePane`](app/src/main/java/com/typehush/writer/ui/editor/SplitReferencePane.kt)）：橫屏／平板自動左右並排（主稿 58% / 設定集 42%），直屏手機自動上下分割（設定集 38% / 主稿 62%），點選頂欄分割圖示或按 `Ctrl+\` / `Alt+V` 一鍵開關。
  - 內建 `_設定集/` 四大分頁模板（**人物設定**、**劇情大綱**、**世界觀設定**、**伏筆與時間線**），皆以標準 `.md` 儲存並支援 WebDAV 同步，亦可透過下拉選單開啟書庫內任意章節並排對照編輯。
  - 內建 **「設定集與全書 AI 整理匯入／匯出」**（[`NovelLoreTransferHelper`](app/src/main/java/com/typehush/writer/domain/NovelLoreTransferHelper.kt)、[`NovelLoreTransferDialog`](app/src/main/java/com/typehush/writer/ui/editor/SplitReferencePane.kt)）：
    - **匯出**：支援一鍵存檔或複製剪貼簿——包含 **「全書＋設定集 AI 整理包 (.md)」**（自動附上給 ChatGPT／Claude／Gemini 的整理與抓吃書 Prompt 與回寫標記）、**「僅匯出設定集 (.md)」** 與 **「結構化設定集封包 (.json)」**。
    - **匯入**：支援透過系統檔案選擇器（SAF，無須額外儲存權限）或直接從剪貼簿匯入 `.json` 封包、含 `<!-- TYPEHUSH_LORE: ... -->` 分段標記的 AI 回覆 Markdown，以及任意 `.md`／`.txt` 檔案，並可選擇「覆蓋同名設定檔」或「附加至文末」。
- **全鍵盤流操作（Keyboard-First）與今日字數統計**：
  - 新增 **Pomera 全鍵盤指令面板（`Ctrl+K` / `Alt+M` / `F1`）**（[`KeyboardCommandPaletteDialog`](app/src/main/java/com/typehush/writer/ui/editor/PomeraOverlays.kt)），支援關鍵字篩選、`↑`/`↓` 選擇、`Enter` 執行與 `1–9` 數字直選。
  - 新增 **快速章節／設定檔切換器（`Ctrl+P` / `Alt+O`）**（[`QuickFileSwitcherDialog`](app/src/main/java/com/typehush/writer/ui/editor/PomeraOverlays.kt)），按 `Enter` 在主稿開啟、`Shift+Enter` 在分割畫面開啟。
  - 補齊全鍵盤流快捷鍵：`Alt+W`／`Ctrl+Shift+\` 切換主稿與分割畫面焦點、`Ctrl+Shift+E` 匯入匯出、`Ctrl+Shift+W` 今日字數統計、`Ctrl+B` 書庫、`Ctrl+N` 新章節、`Ctrl+Shift+P` 預覽、`Ctrl+J` AI 助手、`Ctrl+,` 設定、`Esc` 退出覆蓋層／專注／全屏，並於設定頁附完整快捷鍵一覽。
  - 新增 **今日字數統計與目標追蹤**（[`DailyWordCountTracker`](app/src/main/java/com/typehush/writer/domain/DailyWordCountTracker.kt)、[`DailyWordStatsDialog`](app/src/main/java/com/typehush/writer/ui/editor/PomeraOverlays.kt)）：即時統計今日淨增字數與累計寫入字數、連續寫作天數（Streak）、自訂每日目標（預設 2,000 字）與近 7 日碼字柱狀圖，並同步顯示於編輯頁頂欄、全屏浮動膠囊與 Pomera 底部狀態列。

---

## [v0.10.0] - 2027-01-01

### 新增功能
- **電電轉換器 Markdown（DDmd）快捷輸入面板**：
  - 參照 [電電轉換器 Markdown 語法](https://conv.denshochan.com/tw/markdown)，全面升級編輯器鍵盤上方 [`QuickWritingToolbar`](app/src/main/java/com/typehush/writer/ui/editor/QuickWritingToolbar.kt)，提供 **「電電MD」** 與 **「標點」** 雙分頁一鍵切換，讓電子書與中文小說排版輸入更流暢。
  - 新增完整電電轉換器專屬語法快捷鍵（含智慧游標定位與選取包覆）：
    - **Ruby 注音 `{漢字|注音}`**（選字後自動包覆並將游標移至 `|` 後方）、**縱中橫排 `^TCY^`**、**`H1`／`H2`／`H3`**、**`**粗體**`／`*斜體*`**（依電電建議優先採用 `*` 避免中日文黏字衝突）；
    - **換頁／分割檔案 `===`**（自動於上下補齊空行，防止被誤判為 Setext 一級標題）；
    - **自動編號注釋 `[^n]`**（掃描全文自動遞增編號並於文末建立 `[^n]: ` 定義，同時保持游標停留在正文原位不打斷寫作）；
    - **引用 `> `**、**無序／編號列表 `- `／`1. `**、**圖片 `![alt](img)`**、**連結 `[text](url)`**、**頁碼 `[%頁碼]`／顯頁 `[%%顯頁]`**、**定義 `: `**、**行內程式 `` `code` ``**、**表格模板**與**水平線 `---`**。
  - 同步升級外接藍牙鍵盤底部列的 **「電電MD」** 入口與 `Ctrl+/` 數字選字候選列（[`CandidatePaginationState.DENSHO_MARKDOWN_AND_SYMBOLS`](app/src/main/java/com/typehush/writer/domain/HardwareKeyboardInputController.kt)），共 3 頁 27 項常用電電語法與中文標點，支援 `1–9` 數字直選與空白鍵／方向鍵翻頁。
- **免 Android 通知打擾（寫作勿擾模式）**：
  - 於「設定 → 外觀」新增 **「免 Android 通知打擾（勿擾模式）」** 用戶自選設定（**預設關閉**），提供三種模式：
    - **關閉（預設）**：維持系統原本通知行為；
    - **僅在專注模式下開啟**：開啟「專注模式」時自動靜音系統通知，關閉專注模式即刻恢復；
    - **寫作期間持續開啟**：在 TypeHush 寫作期間全程屏蔽通知彈窗、訊息聲與來電干擾。
  - 透過 Android 官方 `ACCESS_NOTIFICATION_POLICY`（[`DoNotDisturbController`](app/src/main/java/com/typehush/writer/data/system/DoNotDisturbController.kt)）切換至「僅允許鬧鐘」勿擾等級，確保不漏聽鬧鐘；設定頁提供一鍵跳轉系統授權卡片，且於切換背景（`onStop`）、關閉 App 或退出專注模式時**自動還原使用者原先的系統勿擾狀態**；編輯頁標題列亦於啟用時顯示「`勿擾`」狀態提示。

---

## [v0.9.0] - 2027-01-01

### 核心體驗升級與問題修復
- **重寫專注模式為單一視圖原生移軸高斯模糊（徹底解決跳行與僅變淡色問題）**：
  - 移除原先獨立的第二層 `TextView`（`NativeBlurMirrorText`）與無效的 Compose `.blur()` 遮罩——修正因 `EditText` 與 `TextView` 換行策略不同在長篇小說中產生的跳行／重疊錯位，以及上下文字僅變淡色而未真正模糊的問題。
  - 改由 [`NovelEditText.onDraw()`](app/src/main/java/com/typehush/writer/ui/editor/NativeNovelEditText.kt) 直接從**同一份原生 `Layout`** 搭配 Android 12+ 硬體加速 `RenderNode` + `RenderEffect.createBlurEffect`（Android 8–11 降級為 `BlurMaskFilter`）即時繪製：僅保留中間三行（目前輸入行＋上下各一行）銳利清晰，三行之上與之下呈現微縮／移軸相片般的真實光學高斯模糊，且即使萬字長章也保證 0 像素錯位與流暢捲動。
- **修復碼字期間誤跳 WebDAV 衝突與「手動同步」未即時儲存問題**：
  - 修復「設定 → WebDAV」點擊同步策略卡片（`定時批次推送`／`禁止自動同步（僅手動同步）`／`即時同步`）或間隔選項時未立即儲存的問題，切換後立即生效，杜絕碼字中途背景偷同步打斷創作。
  - 根治 WebDAV `PUT` 未回傳 `ETag`／`Last-Modified`（如堅果雲）所引發的假衝突：比對遠端內容 SHA-256 與上次同步基準（`lastSyncedSha256`），若遠端實際未異動則直接靜默上傳本地版本。
  - **寫作同步優先以本地版本取代雲端**：碼字過程中手動按同步（`Ctrl+S` 或同步鈕）與定時推送均優先以本地最新稿件覆蓋雲端，絕不於創作中途跳出衝突彈窗打斷靈感。
  - **衝突檢查改為僅在「啟動 App」或「從背景切回 App」時輕量執行**：偵測到雲端真的有其他裝置修改過的差異時才跳出提醒。
- **升級 WebDAV 版本差異對比視窗（字元級明確高亮）**：
  - 新增 [`TextDiffHelper`](app/src/main/java/com/typehush/writer/domain/TextDiffHelper.kt) 與新版 [`ConflictResolutionDialog`](app/src/main/java/com/typehush/writer/ui/components/ConflictResolutionDialog.kt)，自動摺疊大量相同段落並直接跳至差異處，以**綠色高亮標示本地新增／修改字詞**、**紅色高亮加刪除線標示雲端舊文**，無須左右翻頁找不同，並將「優先使用本地覆蓋雲端」設為首要操作。

---

## [v0.8.1] - 2026-12-31

### 問題修復
- **修復未被系統「實體鍵盤」辨識的折疊／非標準 BLE 藍牙鍵盤造成系統鍵盤一直閃退與無法入字**：
  - 移除 `EditorScreen` 內偵測到輸入法高度 `> 140dp` 時反覆呼叫 `hideSoftInputFromWindow()`／`WindowInsetsController.hide(IME)` 強殺系統鍵盤的迴圈，徹底杜絕與 Gboard 搶奪視窗導致閃退與中斷組字會話的問題。
  - 升級 `HardwareKeyboardMonitor` 區分 **系統標準實體鍵盤（`SYSTEM_STANDARD`，如 Logitech K760）** 與 **非標準 HID 藍牙鍵盤（`NON_STANDARD_HID`，系統「實體鍵盤」顯示未連接的折疊 BLE 鍵盤）**：
    - 標準實體鍵盤維持自動隱藏虛擬鍵盤並與 Gboard 右下角浮島無縫配合；
    - 非標準 HID 折疊鍵盤自動啟用「免閃退相容模式」，維持編輯區自動聚焦、完整實體鍵盤打字（速成／繁中／日文／英文）與所有 `Ctrl+F`／`Ctrl+Z`／`Ctrl+S`／`Ctrl+/` 快捷鍵，且絕不強行關閉 Gboard。
  - 於「設定 → 外觀 → 藍牙／外接實體鍵盤狀態卡片」顯示即時 `HID` 與系統 `Configuration` 診斷資訊，方便一眼辨識目前鍵盤相容模式。

---

## [v0.8.0] - 2026-12-31

### 問題修復
- **根治外接藍牙鍵盤在原生 `EditText` 編輯區完全無法輸入文字的問題**：
  - 修復 Jetpack Compose 1.7 `FocusOwnerImpl.dispatchKeyEvent` 在內嵌 `AndroidView` 且樹中缺少 `KeyInputModifierNode` 時直接攔截丟棄實體鍵盤 `KeyEvent` 的底層缺陷；於 `NativeNovelEditor` 與編輯頁根節點補齊按鍵轉發鏈並延後至附著視窗後同步焦點，確保所有品牌／折疊型藍牙鍵盤皆可穩定輸入文字、刪除、換行與方向鍵移動。
  - **移除左下角 `繁中`／`日文`／`EN` 語言覆寫按鈕與 `imeHintLocales` 干預**：維持 Android 原生 `EditText` 編輯器核心（確保不彈出虛擬鍵盤），並將語言切換、快捷鍵與選字完全交回 Gboard／系統輸入法原生處理。

### 新增功能
- **左側書庫資料夾摺合狀態持久化記憶**：
  - 於 `AppSettings`（DataStore）永久儲存 `collapsedFolderPaths`，無論切換至設定頁或完全重新啟動 App，先前手動摺合的資料夾均會保持摺合狀態，不再自動展開；重新命名或刪除資料夾時亦同步更新記憶路徑。
- **編輯頁右上角「搜尋目前文件」功能**：
  - 於編輯頁頂部右上角（及全屏浮動膠囊）新增搜尋按鈕，並支援實體鍵盤 `Ctrl+F` 快捷鍵（不同於左側書庫的全書庫搜尋，此功能僅限於搜尋當前正在編輯的文件）。
  - 支援即時高亮文件中所有相符處、顯示目前進度計數（例如 `2/7`）、點擊 `↑`／`↓` 或按下 `Enter`／`Shift+Enter` 循環上下跳轉並平滑捲動定位至相符行，按 `Esc` 或關閉按鈕即可快速返回編輯並恢復游標焦點。

---

## [v0.7.0] - 2026-12-30

### 新增功能
- **WebDAV 省流量雲端同步策略（本機暫存＋定時推送／僅手動同步）**：
  - 於「設定 → WebDAV」新增三種雲端同步策略（完整向下相容舊版設定）：
    - **定時批次推送同步**：編輯內容照舊密集保存在本機，僅每隔自訂時間（提供 `5 / 10 / 15 / 30 / 60 分鐘` 快捷選項及 `1–120 分鐘` 微調滑桿）批次推送有異動的文件至雲端；無修改時完全不發起連線，大幅節省堅果雲等限流雲端的請求與流量。
    - **禁止自動同步（僅手動同步）**：完全禁止啟動與背景自動同步（含刪除時不主動發起遠端請求），所有編輯皆安全暫存於本機，僅在使用者手動按下「同步」按鈕（或 `Ctrl+S`）時才執行雙向同步。
    - **編輯停止後即時同步**：保留停筆約 5 秒後自動同步模式，供無流量限制的自架 NAS 使用。
  - **本機密集原子保存強化**：升級 `LocalNovelRepository` 為暫存檔原子寫入（`writeFileBlocking`），維持停筆 `0.75 秒` 自動保存並於 `MainActivity.onPause`／`onDestroy` 及 `ViewModel.onCleared` 立即同步刷寫至磁碟，確保重啟 App 時一律讀取最新本機更新、絕不遺失稿件。
  - **待上傳狀態即時提示**：頂部雲端狀態圖示、書庫側邊抽屜與 WebDAV 設定頁均即時顯示本機待上傳檔案數與目前同步策略，方便掌握本機暫存與雲端同步進度。

---

## [v0.6.0] - 2026-12-29

### 核心架構升級與問題修復
- **切換為 Android 原生 `EditText` 編輯器核心（徹底根治 Gboard 藍牙鍵盤相容性）**：
  - 移除先前因 Jetpack Compose 1.7 `BasicTextField` 內部無條件呼叫 `WindowInsetsController.show(IME)` 所引發的強制彈出虛擬鍵盤問題，改以原生 [`NovelEditText`](app/src/main/java/com/typehush/writer/ui/editor/NativeNovelEditText.kt) 搭配 Android 原生 `showSoftInputOnFocus` 與 `EditableInputConnection` 實作編輯區。
  - 連接藍牙鍵盤使用 Gboard 時，與其他原生 Android App 保持完全一致的實體鍵盤行為：點擊定位光標絕不彈出虛擬鍵盤、支援 Gboard 原生數字鍵 `1–9` 選字與方向鍵游標移動／翻頁、支援無須失焦重連的 `EditText.imeHintLocales`＋`restartInput()` 即時切換繁中／日文／英文。
  - 專注模式同步升級為讀取原生 `EditText.layout` 行高座標並搭配 `NativeBlurMirrorText` 原生鏡像模糊層，確保清晰三行與上下高斯模糊區域達成像素級對齊，完整保留所有護眼主題、字體行距、自動縮排、快捷欄、復原重做、全文搜尋跳轉、WebDAV 與 AI 寫作助手體驗。

---

## [v0.5.0] - 2026-12-23

### 新增功能與體驗優化
- **Gboard 外接藍牙鍵盤免地球鍵快速切換輸入語言（繁中／日文／英文）**：
  - 透過 Android 官方 `EditorInfo.hintLocales` 搭配無彈窗焦點重連機制，可在**不喚起虛擬鍵盤**的前提下，直接通知 Gboard 即時切換 **繁中（`zh-Hant-HK`/`zh-Hant-TW`）**、**日本語（`ja-JP`）** 與 **English（`en-US`）**。
  - 新增多組實體鍵盤切換快捷鍵：`Alt+Space`、`Ctrl+Space`、`Ctrl+Shift+L`、`F2` 或實體地球鍵（循環切換繁中→日文→英文）；`Alt+1`／`Alt+2`／`Alt+3` 一鍵直切繁中／日文／英文；`Ctrl+Alt+Space` 開啟系統輸入法選單（可用方向鍵與 Enter 選擇）。
  - 完整保留 `Shift+Space` 不攔截，確保 Gboard 原生實體鍵盤快速切換雙語功能正常運作；藍牙狀態列新增可點擊的 `繁中`／`日文`／`EN` 與 `輸入法` 精簡按鈕。
- **Gboard 實體鍵盤模式強化與虛擬鍵盤深度抑制**：
  - 為 `BasicTextField` 啟用 `KeyboardOptions(showKeyboardOnFocus = false)`，結合 `LocalSoftwareKeyboardController` 覆寫與視窗 `SOFT_INPUT_STATE_ALWAYS_HIDDEN`，確保點擊編輯區或切換語言時絕不彈出完整虛擬鍵盤。
  - 僅抑制高度超過 `140dp` 的完整虛擬鍵盤，完整保留 Gboard 實體鍵盤模式下的精簡候選字列與聯想列，並於組字期間無干擾放行數字鍵 `1–9`、空白鍵與方向鍵給 Gboard。
  - 新增 `ImeLanguageHelper` 即時偵測 Android 系統「實體鍵盤顯示螢幕鍵盤（`show_ime_with_hard_keyboard`）」狀態；若偵測到系統仍強制開啟螢幕鍵盤（會使 Gboard 停留觸控模式並導致數字鍵直接輸出數字），於藍牙狀態列與「設定 → 外觀」提供一鍵直達系統實體鍵盤設定頁關閉。

---

## [v0.4.1] - 2026-12-23

### 問題修復
- **修復折疊／複合型藍牙鍵盤未被偵測問題**：強化 `HardwareKeyboardMonitor` 透過 `hasKeys(Q/W/E/Enter)`、`isExternal`、`Configuration` 以及 `MainActivity.dispatchKeyEvent` 實體按鍵即時鎖定偵測藍牙鍵盤，並在「設定 → 外觀」顯示已偵測到的鍵盤名稱與「強制啟用藍牙鍵盤模式」手動覆寫開關。
- **修復點擊編輯區放置光標時仍跳出虛擬鍵盤**：於連接藍牙鍵盤時覆寫 `BasicTextField` 的 `LocalSoftwareKeyboardController`，徹底攔截點擊文字觸發的 `showSoftwareKeyboard()` 請求（同時保留 `InputConnection` 與輸入法正常運作），並主動隱藏高度大於候選列的完整虛擬鍵盤。
- **修復平常輸入時左右方向鍵（`←`/`→`）無法移動光標**：移除系統組字時誤攔截方向鍵的邏輯、停用會產生幽靈 `composition` 的 `autoCorrect`，並於非組字狀態下透過 `HardwareKeyboardCursorHelper` 明確支援 `←`、`→`、`Shift+←/→`、`Home`、`End` 光標移動與選取，同時在輸入法組字時完整放行方向鍵給輸入法處理。

---

## [v0.4.0] - 2026-12-23

### 新增功能
- **藍牙／外接實體鍵盤完整支援**：
  - 透過 `InputManager.InputDeviceListener` 與 `Configuration` 即時偵測藍牙／USB 實體鍵盤連線狀態（免重啟 Activity）。
  - 外接藍牙鍵盤時自動隱藏系統預設虛擬鍵盤與觸控快捷欄，釋放更大碼字視野，同時於中文／日文組字期間保持輸入法不中斷。
  - 新增中／日文選字與符號候選列按鍵控制：支援數字鍵 `1–9` 直接選字、空白鍵或右方向鍵（`→`）切換候選下一頁、左方向鍵（`←`）切換上一頁，並於系統輸入法組字時攔截溢出的方向鍵防止 Compose 焦點跳離編輯器。
  - 支援常用實體鍵盤快捷鍵：`Ctrl+Z` 撤銷、`Ctrl+Shift+Z`／`Ctrl+Y` 重做、`Ctrl+Shift+F`（或 `Alt+F`）切換專注模式、`Ctrl+S` 立即同步、`Ctrl+/` 開啟符號選字列、`F11` 切換全屏。
- **專注模式（Focus Mode）**：
  - 強制將使用者目前正在輸入的那一行垂直鎖定置於整個編輯頁面正中央（首行與末行皆可居中）。
  - 畫面聚焦當前輸入行並維持上下各一行（共三行）清晰銳利，再往上與往下的其餘行數平滑過渡為高斯模糊與柔霧淡化效果（Android 12+ 真實 GPU 模糊，舊版平滑淡化）。
  - 編輯器頂部欄、全屏浮動膠囊與「設定 → 外觀」均提供一鍵開關。

---

## [v0.3.0] - 2026-12-23

### 新增功能與體驗優化
- **免 GitHub Token 官方直連 OTA 通道（`ota-latest` 分支）**：
  - GitHub Actions（`.github/workflows/build-apk.yml`）維持僅輸出單一版本化 APK Artifact 且不發布 GitHub Release，同時於推送 `main` 時將最新版 APK 與 `latest.json`（含版本資訊、更新日誌與 SHA-256 校驗碼）強制覆寫推送至獨立 orphan 分支 `ota-latest`（不累積歷史體積）。
  - App 優先透過 `ota-latest/latest.json` 免 Token、免 API 速率限制檢查更新，直接下載 `.apk`（無需解壓 `.zip`）並於安裝前自動校驗 SHA-256 完整性。
  - 簡化「設定 → 軟體更新」介面，明確提示免 Token 直連狀態，並將備援 GitHub Token 收納至可折疊進階選項。
- **統一應用程式套件名稱（Application ID）**：
  - 移除 `app/build.gradle.kts` 中 `debug` 建置類型的 `.debug` 後綴，使 Debug 與 Release 統一使用 `com.typehush.writer`，搭配 GitHub Secrets 固定 Release Keystore 後可確保後續 OTA 無縫原地覆蓋升級。

---

## [v0.2.0] - 2026-12-23

### 新增功能
- **WebDAV 指定雲端資料夾同步與雲端目錄瀏覽器**：
  - 設定頁 WebDAV 新增「僅同步指定雲端資料夾（避免全盤同步）」保護開關（預設開啟），未指定專屬資料夾時將阻擋同步操作，避免誤同步整個雲端硬碟。
  - 新增互動式「瀏覽並選擇雲端資料夾」視窗，支援逐層瀏覽 WebDAV 遠端目錄、返回上一層、即時於雲端新建專屬資料夾並一鍵選定。
  - 強化 `parseMultiStatusXml` 路徑段邊界比對與同步引擎範圍校驗，確保僅同步指定資料夾內的檔案，嚴格隔離雲端硬碟其他目錄。
- **書庫全文件搜尋**：
  - 於書庫側邊抽屜新增即時全文搜尋欄，直接跨所有資料夾檢索全部 `.md`／`.markdown`／`.txt` 檔名與正文內容（包含當前尚未自動存檔的編輯緩衝區）。
  - 顯示命中文件數與總符合次數，並列出各章節行號與關鍵字高亮摘錄，點擊結果可直接開啟該章節並選取定位至相符位置。

### 體驗優化
- **取消內建範例小說**：移除首次啟動自動建立的「範例小說」資料夾與示範章節，改以完全空白、無任何多餘檔案的工作區提供給使用者，並新增極簡空白工作區引導畫面（支援一鍵建立第一章節或前往設定 WebDAV 指定資料夾同步）。

---

## [v0.1.0] - 2026-12-22

### 新增功能
- **內建 GitHub OTA 自動更新**：
  - 啟動時自動於背景檢查 GitHub 最新版本（可於設定開關），並在偵測到新版本時彈出更新視窗顯示版本號與更新日誌，支援略過特定版本或立即下載安裝。
  - 設定頁新增「軟體更新」分頁（點擊設定頁右上角版本號亦可直達），支援手動檢查更新、查看下載進度與安裝就緒狀態。
  - 雙來源智能相容：優先檢查 GitHub Releases（免 Token 直接下載 `.apk`），無 Release 或 Actions 建置較新時自動檢查 GitHub Actions 產物（`TypeHush-v*-apk`），並自動抓取 `CHANGELOG.md` 對應版本更新說明；維持 CI 僅輸出單一版本化 APK Artifact，不自動發布 Release。
  - 支援於設定中填寫選填 GitHub Token（以 Android Keystore AES-256-GCM 加密儲存），於 App 內一鍵下載 Actions 壓縮包、自動解壓驗證 APK 並喚起系統安裝（未填 Token 時可一鍵開啟 GitHub 下載頁面）。
  - 整合 `FileProvider` 與 `REQUEST_INSTALL_PACKAGES` 權限引導流程，授權未知來源安裝後返回 App 即可直接安裝。

---

## [v0.0.2] - 2026-12-15

### 問題修復
- **支援直連 WebDAV 根目錄（`/`）**：將預設遠端目錄由 `/Novels` 改為 `/`，且清空目錄欄位時不再強制還原成 `/Novels`。
- **兩階段連線測試與根目錄資料夾偵測**：測試連線時先驗證伺服器根目錄認證（`PROPFIND Depth: 0`）；若設定為根目錄 `/` 直接回報成功並列出根目錄下既有資料夾；若子目錄不存在且 `MKCOL` 遭唯讀根目錄拒絕（如堅果雲 `/dav/`），清楚區分「帳號認證已通過」與「目錄建立權限不足」，401 錯誤並附上帳號、密碼長度與伺服器回應診斷資訊。
- **憑證加密安全防護**：`CryptoHelper.encrypt` 新增 IV 長度與往返解密校驗，防止異常 Keystore 靜默清空已儲存密碼。

---

## [v0.0.1] - 2026-12-15

### 問題修復
- **WebDAV 認證與堅果雲相容性修復**：新增 OkHttp `Authenticator` 解決跨協定／跨源跳轉時 `Authorization` 標頭被清除導致 HTTP 401 的問題，並自動規範堅果雲伺服器網址為 `https://dav.jianguoyun.com/dav`。
- **憑證輸入清理與輸入法優化**：清除帳號與應用專用密碼前後空白及不可見字元，並於 WebDAV 欄位停用自動大寫與自動更正。
- **立即同步競態修正**：儲存 WebDAV 設定時即時更新 UI 狀態，避免按下「立即執行雙向全量同步」時讀到舊憑證。
- **目錄檢查與錯誤診斷補強**：`PROPFIND` 目錄請求補上尾斜線、區分 HTTP 401 與 403 提示並附上請求網址，`MKCOL` 收到 403 時先驗證既有目錄是否存在；`CryptoHelper` 金鑰存取加入同步保護。

---

## [v0.0.0] - 2026-12-15

### 新增功能（初始原型）
- **純粹 Markdown (`.md`) 小說工作區**：支援書籍資料夾與章節樹管理（新增、重新命名、刪除）、自動保存與內建範例小說。
- **全屏沉浸專注模式**：透過 Android `WindowInsetsControllerCompat` 隱藏狀態欄與導航欄，頂部欄自動收合，保留極簡浮動字數／AI／退出膠囊。
- **4 款護眼主題與排版自訂**：護眼米紙、墨水屏淺色、護眼豆沙綠、深夜純黑（OLED）；支援宋體／黑體／等寬字體、字號、行距、左右邊距、換行自動段首縮排（`　　`）與打字機底部留白。
- **原生 Markdown 閱讀預覽**：一鍵在編輯模式與閱讀預覽之間切換。
- **鍵盤上方碼字快捷欄**：撤銷／重做、一鍵段首縮排、成對中文標點（`「」`、`『』`、`《》` 自動定位游標於括號內）、`……`、`——`、常用全形標點、Markdown 快捷鍵與游標微調。
- **WebDAV 雙向同步與衝突處理**：RFC 4918 WebDAV 客戶端（支援堅果雲、Nextcloud、OwnCloud、Alist、NAS），離線優先自動同步，提供雙端衝突對比與解決方案（保留兩者／保留本地／使用雲端）。
- **AI 寫作助手**：同時支援 Google Gemini 原生 SSE 串流與 OpenAI 兼容接口（可自訂 Base URL／Model），可帶入當前章節或選中段落作為上下文，內建續寫／潤色／擴寫／邏輯檢查／大綱快捷指令，並支援一鍵插入游標處或替換選中。
- **本機憑證加密**：API Key 與 WebDAV 密碼透過 Android Keystore AES-256-GCM 加密儲存。
- **GitHub Actions 自動編譯**：單一 APK 自動建置流程（輸出 `TypeHush-v0.0.0-apk`）。
