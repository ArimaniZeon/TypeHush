package com.typehush.writer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.typehush.writer.data.model.AppUpdateInfo
import com.typehush.writer.data.model.OtaUpdateState
import com.typehush.writer.ui.theme.LocalTypeHushPalette
import java.util.Locale

@Composable
fun OtaUpdateDialog(
    state: OtaUpdateState,
    hasGithubToken: Boolean,
    onStartDownload: (AppUpdateInfo) -> Unit,
    onCancelDownload: () -> Unit,
    onInstallReadyApk: () -> Unit,
    onOpenInstallPermission: () -> Unit,
    onOpenWebUrl: (String) -> Unit,
    onOpenUpdateSettings: () -> Unit,
    onIgnoreVersion: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTypeHushPalette.current

    when (state) {
        is OtaUpdateState.UpdateAvailable -> {
            val info = state.info
            val canDownloadInApp = !info.requiresAuthToken || hasGithubToken

            AlertDialog(
                onDismissRequest = onDismiss,
                title = {
                    Column {
                        Text(
                            text = "發現新版本 v${info.latestVersion}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val sizeText = if (info.fileSizeBytes > 0L) " · ${formatFileSize(info.fileSizeBytes)}" else ""
                        Text(
                            text = "目前 v${info.currentVersion} → v${info.latestVersion}$sizeText",
                            fontSize = 12.sp,
                            color = palette.inkSecondary
                        )
                    }
                },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "來源：${info.sourceType.displayName}",
                            fontSize = 12.sp,
                            color = palette.inkSecondary
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 72.dp, max = 220.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.surfaceElevated)
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp)
                        ) {
                            Text(
                                text = info.releaseNotes.ifBlank { "包含最新功能改進與問題修復。" },
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = palette.inkPrimary
                            )
                        }

                        if (!canDownloadInApp) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.accentSoft,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "此更新位於 GitHub Actions 建置產物，GitHub API 要求提供 Token 才可於 App 內直接下載。您可開啟瀏覽器下載，或前往「設定 → 軟體更新」填入 GitHub Token 開啟一鍵內建下載。",
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = palette.inkPrimary,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (canDownloadInApp) {
                                Button(
                                    onClick = { onStartDownload(info) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("立即下載更新")
                                }
                            } else {
                                Button(
                                    onClick = { onOpenWebUrl(info.webFallbackUrl) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("開啟 GitHub 下載頁面")
                                }
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenUpdateSettings()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("前往設定填入 GitHub Token")
                                }
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { onIgnoreVersion(info.latestVersion) }) {
                            Text("略過此版本")
                        }
                        TextButton(onClick = onDismiss) {
                            Text("稍後再說")
                        }
                    }
                }
            )
        }

        is OtaUpdateState.Downloading -> {
            val progress = state.progress
            AlertDialog(
                onDismissRequest = onDismiss,
                title = {
                    Text(
                        text = "正在更新至 v${state.info.latestVersion}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = state.stageLabel,
                            fontSize = 13.sp,
                            color = palette.inkPrimary
                        )

                        if (progress != null) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth()
                            )
                            val percent = (progress * 100f).toInt().coerceIn(0, 100)
                            Text(
                                text = "$percent% · ${formatFileSize(state.downloadedBytes)} / ${formatFileSize(state.totalBytes)}",
                                fontSize = 12.sp,
                                color = palette.inkSecondary
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            if (state.downloadedBytes > 0L) {
                                Text(
                                    text = "已下載 ${formatFileSize(state.downloadedBytes)}",
                                    fontSize = 12.sp,
                                    color = palette.inkSecondary
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = onDismiss) {
                        Text("背景下載")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onCancelDownload) {
                        Text("取消下載")
                    }
                }
            )
        }

        is OtaUpdateState.ReadyToInstall -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = {
                    Text(
                        text = "v${state.info.latestVersion} 已準備就緒",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (state.needsInstallPermission) {
                                "更新安裝包已下載完成。Android 需要您先授權 TypeHush「安裝未知應用程式」權限，授權後返回即可立即安裝。"
                            } else {
                                "更新安裝包已下載並校驗完成（${state.info.fileName}），點擊下方按鈕啟動系統安裝程式。"
                            },
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = palette.inkPrimary
                        )

                        if (state.needsInstallPermission) {
                            Button(
                                onClick = onOpenInstallPermission,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("前往開啟安裝權限")
                            }
                            OutlinedButton(
                                onClick = onInstallReadyApk,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("已授權，立即安裝")
                            }
                        } else {
                            Button(
                                onClick = onInstallReadyApk,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("立即安裝")
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text("稍後安裝")
                    }
                }
            )
        }

        is OtaUpdateState.Error -> {
            val info = state.info
            AlertDialog(
                onDismissRequest = onDismiss,
                title = {
                    Text(
                        text = "更新發生錯誤",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.surfaceElevated,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.message,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = palette.inkPrimary,
                                modifier = Modifier.padding(12.dp)
                            )
                        }

                        if (info != null) {
                            if (!info.requiresAuthToken || hasGithubToken) {
                                Button(
                                    onClick = { onStartDownload(info) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("重試下載")
                                }
                            }
                            OutlinedButton(
                                onClick = { onOpenWebUrl(info.webFallbackUrl) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("開啟 GitHub 下載頁面")
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = onDismiss) {
                        Text("關閉")
                    }
                }
            )
        }

        else -> Unit
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f MB", mb)
}
