# TypeHush — 專注小說創作的 Android Markdown 碼字 App

使用 **Kotlin + Jetpack Compose** 在 Linux 上開發的原生 Android 沉浸式小說寫作應用，專為長篇中文創作與全屏專注打字設計。

> 目前版本：**`v0.0.0`**（更新紀錄請見 [CHANGELOG.md](CHANGELOG.md)）

## 核心功能

- **純粹 Markdown (`.md`) 與章節書庫**
  - 本機儲存標準 `.md` 檔案與多層資料夾（書目／分卷／章節），支援新建、重命名、刪除與離線優先自動保存。
  - 原生 Jetpack Compose Markdown 閱讀預覽，一鍵切換寫作與閱讀模式。
- **全屏沉浸專注模式與護眼主題**
  - 呼叫 Android 原生 `WindowInsetsControllerCompat` 徹底隱藏狀態欄與導航欄，頂部欄自動收合，僅留極簡半透明浮動膠囊（字數／AI／退出全屏）。
  - 內建 4 款護眼主題：**護眼米紙**、**墨水屏淺色**、**護眼豆沙綠**、**深夜純黑 (OLED)**。
  - 可調整宋體／黑體／等寬字體、字號、行距、左右邊距、換行自動段首縮排（`　　`）及打字機底部留白模式。
- **鍵盤上方碼字快捷欄**
  - 貼合軟鍵盤上方，提供撤銷／重做、一鍵段首縮排、成對中文標點（`「」`、`『』`、`《》` 自動將游標置於括號內）、`……`、`——`、Markdown 標題／加粗／引用快捷鍵與游標微調。
- **WebDAV 雙向同步與衝突保護**
  - 內建 RFC 4918 WebDAV 客戶端（支援堅果雲、Nextcloud、OwnCloud、Alist、Synology NAS、Apache/nginx WebDAV）。
  - 以本機 SHA-256 雜湊與遠端 ETag / Last-Modified 比對，實現離線優先自動同步與全量雙向同步；雙端衝突時可選擇「保留兩者（另存衝突副本）」、「保留本地」或「使用雲端」。
- **內建 AI 寫作助手（Gemini + OpenAI 兼容）**
  - 支援 **Google Gemini 原生串流 API**（`streamGenerateContent?alt=sse`）與 **OpenAI 兼容接口**（DeepSeek、OpenRouter、Ollama 等）。
  - 可帶入「當前章節」或「選中段落」作為上下文，內建續寫、潤色、擴寫、邏輯檢查與大綱快捷指令，回覆可一鍵 **插入游標處** 或 **替換選中**。
  - 所有 API Key 與 WebDAV 密碼均透過 **Android Keystore AES-256-GCM** 加密儲存於本機。

## 版本管理與 GitHub Actions 自動編譯

- **單一版本來源**：[`version.properties`](version.properties) 同時控制 Android `versionName` / `versionCode` 與 GitHub Actions 產出名稱。
- **變更紀錄**：每次功能更新或修復 BUG 皆記錄於 [`CHANGELOG.md`](CHANGELOG.md)。
- **自動化編譯**：[`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) 在每次推送到 `main` 或手動執行時：
  1. 執行全部單元測試（`./gradlew testDebugUnitTest`）。
  2. 僅產出 **1 個 APK**（未設定簽名 Secrets 時為 Debug APK；設定後為簽名 Release APK），並作為 Actions Artifact **`TypeHush-v{VERSION}-apk`** 上傳（目前為 `TypeHush-v0.0.0-apk`，內含 `TypeHush-v0.0.0.apk`），暫不自動發布 GitHub Release。

### （可選）設定正式簽名 Secrets
若日後希望 Actions 改為產出簽名 Release APK，於本機產生金鑰並在 GitHub **Settings → Secrets and variables → Actions** 加入 4 個 Secrets：
- `SIGNING_KEYSTORE_BASE64`
- `SIGNING_KEYSTORE_PASSWORD`
- `SIGNING_KEY_ALIAS`
- `SIGNING_KEY_PASSWORD`

## 本機 Linux 編譯指令

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
