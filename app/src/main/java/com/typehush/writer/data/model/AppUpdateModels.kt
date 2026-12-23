package com.typehush.writer.data.model

enum class UpdateSourceType(val displayName: String) {
    OTA_BRANCH("GitHub OTA 直連"),
    GITHUB_RELEASE("GitHub Release"),
    GITHUB_ACTIONS_ARTIFACT("GitHub Actions 建置產物")
}

data class AppUpdateInfo(
    val latestVersion: String,
    val currentVersion: String,
    val sourceType: UpdateSourceType,
    val releaseNotes: String,
    val downloadUrl: String,
    val fileName: String,
    val fileSizeBytes: Long = -1L,
    val sha256: String? = null,
    val requiresAuthToken: Boolean = false,
    val webFallbackUrl: String,
    val publishedAt: String? = null
)

sealed interface UpdateCheckResult {
    data class UpToDate(
        val currentVersion: String,
        val latestKnownVersion: String? = null
    ) : UpdateCheckResult

    data class UpdateAvailable(
        val info: AppUpdateInfo
    ) : UpdateCheckResult
}

sealed interface OtaUpdateState {
    data object Idle : OtaUpdateState
    data object Checking : OtaUpdateState

    data class UpToDate(
        val currentVersion: String,
        val checkedAtMillis: Long
    ) : OtaUpdateState

    data class UpdateAvailable(
        val info: AppUpdateInfo
    ) : OtaUpdateState

    data class Downloading(
        val info: AppUpdateInfo,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val stageLabel: String = "正在下載更新檔…"
    ) : OtaUpdateState {
        val progress: Float?
            get() = if (totalBytes > 0L) {
                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else {
                null
            }
    }

    data class ReadyToInstall(
        val info: AppUpdateInfo,
        val apkFilePath: String,
        val needsInstallPermission: Boolean = false
    ) : OtaUpdateState

    data class Error(
        val message: String,
        val info: AppUpdateInfo? = null
    ) : OtaUpdateState
}
