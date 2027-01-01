package com.typehush.writer.data.cloud

import com.typehush.writer.data.model.CloudSyncConfig
import com.typehush.writer.data.model.CloudSyncProviderType
import com.typehush.writer.data.model.ConflictResolution
import com.typehush.writer.data.model.SyncConflict
import com.typehush.writer.data.model.SyncIndex
import com.typehush.writer.data.model.SyncRecord
import com.typehush.writer.data.model.SyncSummary
import com.typehush.writer.data.model.WebDavConfig
import com.typehush.writer.data.storage.LocalNovelRepository
import com.typehush.writer.data.webdav.WebDavClient
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Unified offline-first bidirectional cloud sync engine supporting WebDAV, Google Drive,
 * OneDrive, Dropbox, and GitHub repositories with specific-folder sync protection,
 * SHA-256 baseline verification, local-first writing sync, and foreground-only diff checks.
 */
class UnifiedCloudSyncEngine(
    private val localRepo: LocalNovelRepository,
    webDavClient: WebDavClient = WebDavClient(),
    private val webDavBackend: CloudStorageBackend = WebDavCloudBackend(webDavClient),
    private val googleDriveBackend: CloudStorageBackend = GoogleDriveCloudBackend(),
    private val oneDriveBackend: CloudStorageBackend = OneDriveCloudBackend(),
    private val dropboxBackend: CloudStorageBackend = DropboxCloudBackend(),
    private val gitHubBackend: CloudStorageBackend = GitHubCloudBackend()
) {
    private fun backendFor(provider: CloudSyncProviderType): CloudStorageBackend = when (provider) {
        CloudSyncProviderType.WEBDAV -> webDavBackend
        CloudSyncProviderType.GOOGLE_DRIVE -> googleDriveBackend
        CloudSyncProviderType.ONEDRIVE -> oneDriveBackend
        CloudSyncProviderType.DROPBOX -> dropboxBackend
        CloudSyncProviderType.GITHUB -> gitHubBackend
    }

    fun validateSyncScope(cloud: CloudSyncConfig, webDav: WebDavConfig): String? {
        if (!cloud.enabled) return "Cloud sync is disabled"
        when (cloud.provider) {
            CloudSyncProviderType.WEBDAV -> {
                if (webDav.serverUrl.isBlank()) return "WebDAV server URL is required"
            }
            CloudSyncProviderType.GOOGLE_DRIVE -> {
                if (cloud.googleDriveAccessToken.isBlank()) return "Google Drive access token is required"
            }
            CloudSyncProviderType.ONEDRIVE -> {
                if (cloud.oneDriveAccessToken.isBlank()) return "OneDrive access token is required"
            }
            CloudSyncProviderType.DROPBOX -> {
                if (cloud.dropboxAccessToken.isBlank()) return "Dropbox access token is required"
            }
            CloudSyncProviderType.GITHUB -> {
                if (cloud.githubRepository.isBlank() || !cloud.githubRepository.contains("/")) {
                    return "GitHub repository (owner/repo) is required"
                }
                if (cloud.githubToken.isBlank()) return "GitHub Personal Access Token is required"
            }
        }
        if (cloud.syncSpecificFolderOnly && !cloud.hasSpecificRemoteFolder) {
            return "Specific-folder protection is enabled: please choose a target cloud folder first"
        }
        return null
    }

    suspend fun testConnection(cloud: CloudSyncConfig, webDav: WebDavConfig): Result<String> {
        return backendFor(cloud.provider).testConnection(cloud, webDav)
    }

    suspend fun listFolders(cloud: CloudSyncConfig, webDav: WebDavConfig, folderPath: String): Result<List<String>> {
        return backendFor(cloud.provider).listFoldersAtPath(cloud, webDav, folderPath)
    }

    suspend fun createFolder(cloud: CloudSyncConfig, webDav: WebDavConfig, folderPath: String): Result<Unit> {
        return backendFor(cloud.provider).createFolderAtPath(cloud, webDav, folderPath)
    }

    suspend fun deleteRemoteFile(cloud: CloudSyncConfig, webDav: WebDavConfig, relativePath: String) {
        backendFor(cloud.provider).deleteFile(cloud, webDav, relativePath)
    }

    suspend fun syncAll(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        preferLocalOnConflict: Boolean = false
    ): SyncSummary {
        validateSyncScope(cloud, webDav)?.let { reason ->
            return SyncSummary(errors = listOf(reason))
        }
        val backend = backendFor(cloud.provider)
        val errors = mutableListOf<String>()
        val conflicts = mutableListOf<SyncConflict>()
        var uploaded = 0
        var downloaded = 0

        try {
            backend.ensureRootReady(cloud, webDav)
        } catch (e: Exception) {
            return SyncSummary(errors = listOf("Cloud connection failed: ${e.message}"))
        }

        val syncIndex = localRepo.readSyncIndex()
        val updatedRecords = syncIndex.records.toMutableMap()

        val remoteResources = try {
            backend.listAllFilesRecursively(cloud, webDav)
                .filter { !it.isDirectory && LocalNovelRepository.isSupportedTextFile(it.relativePath) }
                .associateBy { it.relativePath }
        } catch (e: Exception) {
            return SyncSummary(errors = listOf("Failed to list remote folder: ${e.message}"))
        }

        val localFiles = localRepo.listAllMarkdownFiles().associateBy { it.relativePath }
        val allPaths = (localFiles.keys + remoteResources.keys).sorted()

        for (path in allPaths) {
            val localNode = localFiles[path]
            val remoteRes = remoteResources[path]
            val record = updatedRecords[path]

            try {
                when {
                    localNode == null && remoteRes != null -> {
                        val result = backend.downloadFile(cloud, webDav, path)
                        val localMod = localRepo.writeFile(path, result.content)
                        updatedRecords[path] = SyncRecord(
                            relativePath = path,
                            lastSyncedSha256 = LocalNovelRepository.sha256(result.content),
                            remoteEtag = result.etag ?: remoteRes.etag,
                            remoteLastModified = result.lastModified.takeIf { it > 0L } ?: remoteRes.lastModified,
                            localLastModified = localMod,
                            syncedAt = System.currentTimeMillis()
                        )
                        downloaded++
                    }

                    localNode != null && remoteRes == null -> {
                        val localContent = localRepo.readFile(path)
                        val uploadRes = backend.uploadFile(cloud, webDav, path, localContent)
                        updatedRecords[path] = SyncRecord(
                            relativePath = path,
                            lastSyncedSha256 = LocalNovelRepository.sha256(localContent),
                            remoteEtag = uploadRes.etag,
                            remoteLastModified = uploadRes.lastModified,
                            localLastModified = localNode.lastModified,
                            syncedAt = System.currentTimeMillis()
                        )
                        uploaded++
                    }

                    localNode != null && remoteRes != null -> {
                        val localContent = localRepo.readFile(path)
                        val localSha = LocalNovelRepository.sha256(localContent)

                        if (record == null) {
                            if (preferLocalOnConflict) {
                                val uploadRes = backend.uploadFile(cloud, webDav, path, localContent)
                                updatedRecords[path] = SyncRecord(
                                    relativePath = path,
                                    lastSyncedSha256 = localSha,
                                    remoteEtag = uploadRes.etag ?: remoteRes.etag,
                                    remoteLastModified = uploadRes.lastModified.takeIf { it > 0L } ?: remoteRes.lastModified,
                                    localLastModified = localNode.lastModified,
                                    syncedAt = System.currentTimeMillis()
                                )
                                uploaded++
                            } else {
                                val remoteDownload = backend.downloadFile(cloud, webDav, path)
                                val remoteSha = LocalNovelRepository.sha256(remoteDownload.content)
                                if (localSha == remoteSha) {
                                    updatedRecords[path] = SyncRecord(
                                        relativePath = path,
                                        lastSyncedSha256 = localSha,
                                        remoteEtag = remoteDownload.etag ?: remoteRes.etag,
                                        remoteLastModified = remoteDownload.lastModified.takeIf { it > 0L } ?: remoteRes.lastModified,
                                        localLastModified = localNode.lastModified,
                                        syncedAt = System.currentTimeMillis()
                                    )
                                } else {
                                    conflicts.add(
                                        SyncConflict(
                                            relativePath = path,
                                            localContent = localContent,
                                            remoteContent = remoteDownload.content,
                                            localLastModified = localNode.lastModified,
                                            remoteLastModified = remoteDownload.lastModified.takeIf { it > 0L } ?: remoteRes.lastModified,
                                            remoteEtag = remoteDownload.etag ?: remoteRes.etag
                                        )
                                    )
                                }
                            }
                        } else {
                            val localChanged = localSha != record.lastSyncedSha256
                            val remoteChanged = hasRemoteChanged(remoteRes, record)

                            when {
                                !localChanged && !remoteChanged -> Unit

                                localChanged && (!remoteChanged || preferLocalOnConflict) -> {
                                    val uploadRes = backend.uploadFile(cloud, webDav, path, localContent)
                                    updatedRecords[path] = SyncRecord(
                                        relativePath = path,
                                        lastSyncedSha256 = localSha,
                                        remoteEtag = uploadRes.etag ?: remoteRes.etag,
                                        remoteLastModified = uploadRes.lastModified.takeIf { it > 0L } ?: remoteRes.lastModified,
                                        localLastModified = localNode.lastModified,
                                        syncedAt = System.currentTimeMillis()
                                    )
                                    uploaded++
                                }

                                !localChanged && remoteChanged -> {
                                    val remoteDownload = backend.downloadFile(cloud, webDav, path)
                                    val remoteSha = LocalNovelRepository.sha256(remoteDownload.content)
                                    if (remoteSha == localSha) {
                                        updatedRecords[path] = SyncRecord(
                                            relativePath = path,
                                            lastSyncedSha256 = localSha,
                                            remoteEtag = remoteDownload.etag ?: remoteRes.etag,
                                            remoteLastModified = remoteDownload.lastModified.takeIf { it > 0L } ?: remoteRes.lastModified,
                                            localLastModified = localNode.lastModified,
                                            syncedAt = System.currentTimeMillis()
                                        )
                                    } else {
                                        val localMod = localRepo.writeFile(path, remoteDownload.content)
                                        updatedRecords[path] = SyncRecord(
                                            relativePath = path,
                                            lastSyncedSha256 = remoteSha,
                                            remoteEtag = remoteDownload.etag ?: remoteRes.etag,
                                            remoteLastModified = remoteDownload.lastModified.takeIf { it > 0L } ?: remoteRes.lastModified,
                                            localLastModified = localMod,
                                            syncedAt = System.currentTimeMillis()
                                        )
                                        downloaded++
                                    }
                                }

                                else -> {
                                    val remoteDownload = backend.downloadFile(cloud, webDav, path)
                                    val remoteSha = LocalNovelRepository.sha256(remoteDownload.content)
                                    when {
                                        localSha == remoteSha -> {
                                            updatedRecords[path] = SyncRecord(
                                                relativePath = path,
                                                lastSyncedSha256 = localSha,
                                                remoteEtag = remoteDownload.etag ?: remoteRes.etag,
                                                remoteLastModified = remoteDownload.lastModified.takeIf { it > 0L } ?: remoteRes.lastModified,
                                                localLastModified = localNode.lastModified,
                                                syncedAt = System.currentTimeMillis()
                                            )
                                        }
                                        remoteSha == record.lastSyncedSha256 -> {
                                            val uploadRes = backend.uploadFile(cloud, webDav, path, localContent)
                                            updatedRecords[path] = SyncRecord(
                                                relativePath = path,
                                                lastSyncedSha256 = localSha,
                                                remoteEtag = uploadRes.etag ?: remoteRes.etag,
                                                remoteLastModified = uploadRes.lastModified.takeIf { it > 0L } ?: remoteRes.lastModified,
                                                localLastModified = localNode.lastModified,
                                                syncedAt = System.currentTimeMillis()
                                            )
                                            uploaded++
                                        }
                                        else -> {
                                            conflicts.add(
                                                SyncConflict(
                                                    relativePath = path,
                                                    localContent = localContent,
                                                    remoteContent = remoteDownload.content,
                                                    localLastModified = localNode.lastModified,
                                                    remoteLastModified = remoteDownload.lastModified.takeIf { it > 0L } ?: remoteRes.lastModified,
                                                    remoteEtag = remoteDownload.etag ?: remoteRes.etag
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                errors.add("$path: ${e.message ?: "Unknown error"}")
            }
        }

        localRepo.writeSyncIndex(
            SyncIndex(
                version = 1,
                records = updatedRecords,
                lastFullSyncAt = System.currentTimeMillis()
            )
        )

        return SyncSummary(
            uploadedCount = uploaded,
            downloadedCount = downloaded,
            conflicts = conflicts,
            errors = errors
        )
    }

    suspend fun syncSingleFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String,
        preferLocalOnConflict: Boolean = true
    ): Result<SyncConflict?> = runCatching {
        validateSyncScope(cloud, webDav)?.let { reason ->
            throw IllegalStateException(reason)
        }
        val backend = backendFor(cloud.provider)
        val localContent = localRepo.readFile(relativePath)
        val localSha = LocalNovelRepository.sha256(localContent)
        val index = localRepo.readSyncIndex()
        val existingRecord = index.records[relativePath]

        val remoteStat = backend.statFile(cloud, webDav, relativePath)
        if (!preferLocalOnConflict && remoteStat != null && existingRecord != null && hasRemoteChanged(remoteStat, existingRecord)) {
            val remoteDownload = backend.downloadFile(cloud, webDav, relativePath)
            val remoteSha = LocalNovelRepository.sha256(remoteDownload.content)
            if (remoteSha != localSha && remoteSha != existingRecord.lastSyncedSha256) {
                return@runCatching SyncConflict(
                    relativePath = relativePath,
                    localContent = localContent,
                    remoteContent = remoteDownload.content,
                    localLastModified = localRepo.resolveSafeFile(relativePath).lastModified(),
                    remoteLastModified = remoteDownload.lastModified.takeIf { it > 0L } ?: remoteStat.lastModified,
                    remoteEtag = remoteDownload.etag ?: remoteStat.etag
                )
            }
        }

        val uploadRes = backend.uploadFile(cloud, webDav, relativePath, localContent)
        val updatedRecords = index.records.toMutableMap()
        updatedRecords[relativePath] = SyncRecord(
            relativePath = relativePath,
            lastSyncedSha256 = localSha,
            remoteEtag = uploadRes.etag ?: remoteStat?.etag,
            remoteLastModified = uploadRes.lastModified.takeIf { it > 0L } ?: remoteStat?.lastModified ?: 0L,
            localLastModified = localRepo.resolveSafeFile(relativePath).lastModified(),
            syncedAt = System.currentTimeMillis()
        )
        localRepo.writeSyncIndex(index.copy(records = updatedRecords))
        null
    }

    suspend fun checkActiveFileCloudDiff(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String
    ): Result<SyncConflict?> = runCatching {
        if (validateSyncScope(cloud, webDav) != null) return@runCatching null
        if (!localRepo.fileExists(relativePath)) return@runCatching null
        val backend = backendFor(cloud.provider)
        val remoteStat = backend.statFile(cloud, webDav, relativePath) ?: return@runCatching null
        val index = localRepo.readSyncIndex()
        val existingRecord = index.records[relativePath]
        if (existingRecord != null && !hasRemoteChanged(remoteStat, existingRecord)) {
            return@runCatching null
        }

        val localContent = localRepo.readFile(relativePath)
        val localSha = LocalNovelRepository.sha256(localContent)
        val remoteDownload = backend.downloadFile(cloud, webDav, relativePath)
        val remoteSha = LocalNovelRepository.sha256(remoteDownload.content)

        if (remoteSha == localSha) {
            val updated = index.records.toMutableMap()
            updated[relativePath] = SyncRecord(
                relativePath = relativePath,
                lastSyncedSha256 = localSha,
                remoteEtag = remoteDownload.etag ?: remoteStat.etag,
                remoteLastModified = remoteDownload.lastModified.takeIf { it > 0L } ?: remoteStat.lastModified,
                localLastModified = localRepo.resolveSafeFile(relativePath).lastModified(),
                syncedAt = System.currentTimeMillis()
            )
            localRepo.writeSyncIndex(index.copy(records = updated))
            return@runCatching null
        }

        if (existingRecord != null && remoteSha == existingRecord.lastSyncedSha256) {
            return@runCatching null
        }

        SyncConflict(
            relativePath = relativePath,
            localContent = localContent,
            remoteContent = remoteDownload.content,
            localLastModified = localRepo.resolveSafeFile(relativePath).lastModified(),
            remoteLastModified = remoteDownload.lastModified.takeIf { it > 0L } ?: remoteStat.lastModified,
            remoteEtag = remoteDownload.etag ?: remoteStat.etag
        )
    }

    suspend fun resolveConflict(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        conflict: SyncConflict,
        resolution: ConflictResolution
    ): Result<String> = runCatching {
        val backend = backendFor(cloud.provider)
        val index = localRepo.readSyncIndex()
        val updatedRecords = index.records.toMutableMap()

        when (resolution) {
            ConflictResolution.KEEP_LOCAL -> {
                val uploadRes = backend.uploadFile(cloud, webDav, conflict.relativePath, conflict.localContent)
                val localMod = localRepo.writeFile(conflict.relativePath, conflict.localContent)
                updatedRecords[conflict.relativePath] = SyncRecord(
                    relativePath = conflict.relativePath,
                    lastSyncedSha256 = LocalNovelRepository.sha256(conflict.localContent),
                    remoteEtag = uploadRes.etag,
                    remoteLastModified = uploadRes.lastModified,
                    localLastModified = localMod,
                    syncedAt = System.currentTimeMillis()
                )
                localRepo.writeSyncIndex(index.copy(records = updatedRecords))
                conflict.localContent
            }

            ConflictResolution.USE_REMOTE -> {
                val localMod = localRepo.writeFile(conflict.relativePath, conflict.remoteContent)
                updatedRecords[conflict.relativePath] = SyncRecord(
                    relativePath = conflict.relativePath,
                    lastSyncedSha256 = LocalNovelRepository.sha256(conflict.remoteContent),
                    remoteEtag = conflict.remoteEtag,
                    remoteLastModified = conflict.remoteLastModified,
                    localLastModified = localMod,
                    syncedAt = System.currentTimeMillis()
                )
                localRepo.writeSyncIndex(index.copy(records = updatedRecords))
                conflict.remoteContent
            }

            ConflictResolution.KEEP_BOTH -> {
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val baseName = conflict.relativePath.substringBeforeLast('.')
                val ext = conflict.relativePath.substringAfterLast('.', "md")
                val backupPath = "${baseName}_cloud_$stamp.$ext"
                localRepo.writeFile(backupPath, conflict.remoteContent)
                val backupUpload = backend.uploadFile(cloud, webDav, backupPath, conflict.remoteContent)
                updatedRecords[backupPath] = SyncRecord(
                    relativePath = backupPath,
                    lastSyncedSha256 = LocalNovelRepository.sha256(conflict.remoteContent),
                    remoteEtag = backupUpload.etag,
                    remoteLastModified = backupUpload.lastModified,
                    localLastModified = localRepo.resolveSafeFile(backupPath).lastModified(),
                    syncedAt = System.currentTimeMillis()
                )

                val mainUpload = backend.uploadFile(cloud, webDav, conflict.relativePath, conflict.localContent)
                val localMod = localRepo.writeFile(conflict.relativePath, conflict.localContent)
                updatedRecords[conflict.relativePath] = SyncRecord(
                    relativePath = conflict.relativePath,
                    lastSyncedSha256 = LocalNovelRepository.sha256(conflict.localContent),
                    remoteEtag = mainUpload.etag,
                    remoteLastModified = mainUpload.lastModified,
                    localLastModified = localMod,
                    syncedAt = System.currentTimeMillis()
                )
                localRepo.writeSyncIndex(index.copy(records = updatedRecords))
                conflict.localContent
            }
        }
    }

    private fun hasRemoteChanged(remote: CloudRemoteFile, record: SyncRecord): Boolean {
        if (!remote.etag.isNullOrBlank() && !record.remoteEtag.isNullOrBlank()) {
            return remote.etag != record.remoteEtag
        }
        if (remote.lastModified > 0L && record.remoteLastModified > 0L) {
            return kotlin.math.abs(remote.lastModified - record.remoteLastModified) > 2_000L
        }
        return false
    }
}
