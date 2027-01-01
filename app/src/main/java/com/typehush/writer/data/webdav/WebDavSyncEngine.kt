package com.typehush.writer.data.webdav

import com.typehush.writer.data.model.ConflictResolution
import com.typehush.writer.data.model.SyncConflict
import com.typehush.writer.data.model.SyncIndex
import com.typehush.writer.data.model.SyncRecord
import com.typehush.writer.data.model.SyncSummary
import com.typehush.writer.data.model.WebDavConfig
import com.typehush.writer.data.storage.LocalNovelRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Offline-first bidirectional WebDAV synchronization engine.
 * Compares SHA-256 local content hashes and remote ETag/LastModified timestamps against
 * the persisted SyncIndex to cleanly pull, push, or surface true 3-way conflicts.
 */
class WebDavSyncEngine(
    private val localRepo: LocalNovelRepository,
    private val webDavClient: WebDavClient
) {

    fun validateSyncScope(config: WebDavConfig): String? {
        if (!config.enabled || config.serverUrl.isBlank()) {
            return "尚未啟用或配置 WebDAV 伺服器"
        }
        if (config.syncSpecificFolderOnly && !config.hasSpecificRemoteFolder) {
            return "已啟用「僅同步指定資料夾」保護：請先於設定中瀏覽並選擇雲端同步資料夾，避免同步整個雲端硬碟"
        }
        return null
    }

    suspend fun syncAll(
        config: WebDavConfig,
        preferLocalOnConflict: Boolean = false
    ): SyncSummary {
        validateSyncScope(config)?.let { reason ->
            return SyncSummary(errors = listOf(reason))
        }

        val errors = mutableListOf<String>()
        val conflicts = mutableListOf<SyncConflict>()
        var uploaded = 0
        var downloaded = 0

        try {
            webDavClient.ensureDirectoryHierarchy(config, "")
        } catch (e: Exception) {
            return SyncSummary(errors = listOf("無法連接 WebDAV 伺服器：${e.message}"))
        }

        val syncIndex = localRepo.readSyncIndex()
        val updatedRecords = syncIndex.records.toMutableMap()

        val remoteResources = try {
            webDavClient.listAllResourcesRecursively(config)
                .filter { !it.isDirectory && LocalNovelRepository.isSupportedTextFile(it.relativePath) }
                .associateBy { it.relativePath }
        } catch (e: Exception) {
            return SyncSummary(errors = listOf("讀取遠端目錄失敗：${e.message}"))
        }

        val localFiles = localRepo.listAllMarkdownFiles().associateBy { it.relativePath }
        val allPaths = (localFiles.keys + remoteResources.keys).sorted()

        for (path in allPaths) {
            val localNode = localFiles[path]
            val remoteRes = remoteResources[path]
            val record = updatedRecords[path]

            try {
                when {
                    // Case 1: Only exists on remote -> download locally
                    localNode == null && remoteRes != null -> {
                        val result = webDavClient.downloadFile(config, path)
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

                    // Case 2: Only exists locally -> upload to remote
                    localNode != null && remoteRes == null -> {
                        val localContent = localRepo.readFile(path)
                        val uploadRes = webDavClient.uploadFile(config, path, localContent)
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

                    // Case 3: Exists on both local and remote
                    localNode != null && remoteRes != null -> {
                        val localContent = localRepo.readFile(path)
                        val localSha = LocalNovelRepository.sha256(localContent)

                        if (record == null) {
                            if (preferLocalOnConflict) {
                                // Writing/manual sync prioritizes local edits over remote without interrupting
                                val uploadRes = webDavClient.uploadFile(config, path, localContent)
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
                                // Never synced before -> fetch remote to check if identical or conflict
                                val remoteDownload = webDavClient.downloadFile(config, path)
                                val remoteSha = LocalNovelRepository.sha256(remoteDownload.content)
                                if (localSha == remoteSha) {
                                    updatedRecords[path] = SyncRecord(
                                        relativePath = path,
                                        lastSyncedSha256 = localSha,
                                        remoteEtag = remoteDownload.etag ?: remoteRes.etag,
                                        remoteLastModified = remoteDownload.lastModified.takeIf { it > 0L }
                                            ?: remoteRes.lastModified,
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
                                            remoteLastModified = remoteDownload.lastModified.takeIf { it > 0L }
                                                ?: remoteRes.lastModified,
                                            remoteEtag = remoteDownload.etag ?: remoteRes.etag
                                        )
                                    )
                                }
                            }
                        } else {
                            val localChanged = localSha != record.lastSyncedSha256
                            val remoteChanged = hasRemoteChanged(remoteRes, record)

                            when {
                                !localChanged && !remoteChanged -> {
                                    // Already in sync
                                }

                                localChanged && (!remoteChanged || preferLocalOnConflict) -> {
                                    val uploadRes = webDavClient.uploadFile(config, path, localContent)
                                    updatedRecords[path] = SyncRecord(
                                        relativePath = path,
                                        lastSyncedSha256 = localSha,
                                        remoteEtag = uploadRes.etag ?: remoteRes.etag,
                                        remoteLastModified = uploadRes.lastModified.takeIf { it > 0L }
                                            ?: remoteRes.lastModified,
                                        localLastModified = localNode.lastModified,
                                        syncedAt = System.currentTimeMillis()
                                    )
                                    uploaded++
                                }

                                !localChanged && remoteChanged -> {
                                    val remoteDownload = webDavClient.downloadFile(config, path)
                                    val remoteSha = LocalNovelRepository.sha256(remoteDownload.content)
                                    if (remoteSha == localSha) {
                                        // Remote ETag/timestamp shifted without actual text change
                                        updatedRecords[path] = SyncRecord(
                                            relativePath = path,
                                            lastSyncedSha256 = localSha,
                                            remoteEtag = remoteDownload.etag ?: remoteRes.etag,
                                            remoteLastModified = remoteDownload.lastModified.takeIf { it > 0L }
                                                ?: remoteRes.lastModified,
                                            localLastModified = localNode.lastModified,
                                            syncedAt = System.currentTimeMillis()
                                        )
                                    } else {
                                        val localMod = localRepo.writeFile(path, remoteDownload.content)
                                        updatedRecords[path] = SyncRecord(
                                            relativePath = path,
                                            lastSyncedSha256 = remoteSha,
                                            remoteEtag = remoteDownload.etag ?: remoteRes.etag,
                                            remoteLastModified = remoteDownload.lastModified.takeIf { it > 0L }
                                                ?: remoteRes.lastModified,
                                            localLastModified = localMod,
                                            syncedAt = System.currentTimeMillis()
                                        )
                                        downloaded++
                                    }
                                }

                                else -> {
                                    // Both local and remote appear changed -> verify true content SHA-256
                                    val remoteDownload = webDavClient.downloadFile(config, path)
                                    val remoteSha = LocalNovelRepository.sha256(remoteDownload.content)
                                    when {
                                        localSha == remoteSha -> {
                                            updatedRecords[path] = SyncRecord(
                                                relativePath = path,
                                                lastSyncedSha256 = localSha,
                                                remoteEtag = remoteDownload.etag ?: remoteRes.etag,
                                                remoteLastModified = remoteDownload.lastModified.takeIf { it > 0L }
                                                    ?: remoteRes.lastModified,
                                                localLastModified = localNode.lastModified,
                                                syncedAt = System.currentTimeMillis()
                                            )
                                        }
                                        // False-positive remote change (e.g. server omitted ETag on PUT):
                                        // remote still holds our exact last-synced baseline -> safe to upload local!
                                        remoteSha == record.lastSyncedSha256 -> {
                                            val uploadRes = webDavClient.uploadFile(config, path, localContent)
                                            updatedRecords[path] = SyncRecord(
                                                relativePath = path,
                                                lastSyncedSha256 = localSha,
                                                remoteEtag = uploadRes.etag ?: remoteRes.etag,
                                                remoteLastModified = uploadRes.lastModified.takeIf { it > 0L }
                                                    ?: remoteRes.lastModified,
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
                                                    remoteLastModified = remoteDownload.lastModified.takeIf { it > 0L }
                                                        ?: remoteRes.lastModified,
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
                errors.add("$path：${e.message ?: "未知錯誤"}")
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
        config: WebDavConfig,
        relativePath: String,
        preferLocalOnConflict: Boolean = true
    ): Result<SyncConflict?> {
        if (validateSyncScope(config) != null) {
            return Result.success(null)
        }
        return runCatching {
            val localContent = localRepo.readFile(relativePath)
            val localSha = LocalNovelRepository.sha256(localContent)
            val syncIndex = localRepo.readSyncIndex()
            val record = syncIndex.records[relativePath]

            // When not forcing local priority, verify remote wasn't genuinely modified by another device
            if (!preferLocalOnConflict) {
                val parentDir = relativePath.substringBeforeLast('/', "")
                val remoteEntry = runCatching {
                    webDavClient.listDirectory(config, parentDir)
                        .firstOrNull { !it.isDirectory && it.relativePath == relativePath }
                }.getOrNull()

                if (remoteEntry != null && record != null && hasRemoteChanged(remoteEntry, record)) {
                    val remoteDownload = webDavClient.downloadFile(config, relativePath)
                    val remoteSha = LocalNovelRepository.sha256(remoteDownload.content)
                    if (remoteSha != localSha && remoteSha != record.lastSyncedSha256) {
                        return@runCatching SyncConflict(
                            relativePath = relativePath,
                            localContent = localContent,
                            remoteContent = remoteDownload.content,
                            localLastModified = localRepo.resolveSafeFile(relativePath).lastModified(),
                            remoteLastModified = remoteDownload.lastModified.takeIf { it > 0L }
                                ?: remoteEntry.lastModified,
                            remoteEtag = remoteDownload.etag ?: remoteEntry.etag
                        )
                    }
                }
            }

            val uploadRes = webDavClient.uploadFile(config, relativePath, localContent)
            val updatedRecords = syncIndex.records.toMutableMap()
            updatedRecords[relativePath] = SyncRecord(
                relativePath = relativePath,
                lastSyncedSha256 = localSha,
                remoteEtag = uploadRes.etag,
                remoteLastModified = uploadRes.lastModified,
                localLastModified = localRepo.resolveSafeFile(relativePath).lastModified(),
                syncedAt = System.currentTimeMillis()
            )
            localRepo.writeSyncIndex(syncIndex.copy(records = updatedRecords))
            null
        }
    }

    /**
     * Lightweight check intended ONLY for app launch or foreground resume.
     * Inspects the currently active chapter against WebDAV and returns a [SyncConflict]
     * only when the cloud copy genuinely differs from BOTH local text and our last synced baseline
     * (never triggering false conflicts from ETag/timestamp quirks or local-only edits).
     */
    suspend fun checkActiveFileCloudDiff(
        config: WebDavConfig,
        relativePath: String
    ): Result<SyncConflict?> {
        if (validateSyncScope(config) != null) {
            return Result.success(null)
        }
        return runCatching {
            if (!localRepo.fileExists(relativePath)) return@runCatching null
            val localContent = localRepo.readFile(relativePath)
            val localSha = LocalNovelRepository.sha256(localContent)
            val syncIndex = localRepo.readSyncIndex()
            val record = syncIndex.records[relativePath]

            val parentDir = relativePath.substringBeforeLast('/', "")
            val remoteEntry = webDavClient.listDirectory(config, parentDir)
                .firstOrNull { !it.isDirectory && it.relativePath == relativePath }
                ?: return@runCatching null

            val maybeRemoteChanged = record == null || hasRemoteChanged(remoteEntry, record)
            if (!maybeRemoteChanged) return@runCatching null

            val remoteDownload = webDavClient.downloadFile(config, relativePath)
            val remoteSha = LocalNovelRepository.sha256(remoteDownload.content)
            val effectiveEtag = remoteDownload.etag ?: remoteEntry.etag
            val effectiveLastMod = remoteDownload.lastModified.takeIf { it > 0L } ?: remoteEntry.lastModified

            // Case A: Content is already identical -> refresh metadata silently
            if (remoteSha == localSha) {
                val updatedRecords = syncIndex.records.toMutableMap()
                updatedRecords[relativePath] = SyncRecord(
                    relativePath = relativePath,
                    lastSyncedSha256 = localSha,
                    remoteEtag = effectiveEtag,
                    remoteLastModified = effectiveLastMod,
                    localLastModified = localRepo.resolveSafeFile(relativePath).lastModified(),
                    syncedAt = System.currentTimeMillis()
                )
                localRepo.writeSyncIndex(syncIndex.copy(records = updatedRecords))
                return@runCatching null
            }

            // Case B: Remote still matches our exact last synced baseline (only local has newer edits)
            // -> NOT a remote change; silently refresh metadata and do not interrupt user
            if (record != null && remoteSha == record.lastSyncedSha256) {
                val updatedRecords = syncIndex.records.toMutableMap()
                updatedRecords[relativePath] = record.copy(
                    remoteEtag = effectiveEtag,
                    remoteLastModified = effectiveLastMod
                )
                localRepo.writeSyncIndex(syncIndex.copy(records = updatedRecords))
                return@runCatching null
            }

            // Case C: Genuine cloud difference (modified on another device or never synced before)
            SyncConflict(
                relativePath = relativePath,
                localContent = localContent,
                remoteContent = remoteDownload.content,
                localLastModified = localRepo.resolveSafeFile(relativePath).lastModified(),
                remoteLastModified = effectiveLastMod,
                remoteEtag = effectiveEtag
            )
        }
    }

    suspend fun resolveConflict(
        config: WebDavConfig,
        conflict: SyncConflict,
        resolution: ConflictResolution
    ): Result<String> = runCatching {
        val syncIndex = localRepo.readSyncIndex()
        val updatedRecords = syncIndex.records.toMutableMap()

        when (resolution) {
            ConflictResolution.KEEP_LOCAL -> {
                val uploadRes = webDavClient.uploadFile(config, conflict.relativePath, conflict.localContent)
                updatedRecords[conflict.relativePath] = SyncRecord(
                    relativePath = conflict.relativePath,
                    lastSyncedSha256 = LocalNovelRepository.sha256(conflict.localContent),
                    remoteEtag = uploadRes.etag,
                    remoteLastModified = uploadRes.lastModified,
                    localLastModified = localRepo.resolveSafeFile(conflict.relativePath).lastModified(),
                    syncedAt = System.currentTimeMillis()
                )
                localRepo.writeSyncIndex(syncIndex.copy(records = updatedRecords))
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
                localRepo.writeSyncIndex(syncIndex.copy(records = updatedRecords))
                conflict.remoteContent
            }

            ConflictResolution.KEEP_BOTH -> {
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val baseName = conflict.relativePath.substringBeforeLast('.')
                val ext = conflict.relativePath.substringAfterLast('.', "md")
                val conflictCopyPath = "${baseName}_衝突副本_${stamp}.$ext"

                // Save local version as conflict copy and upload it; restore remote version to original path
                val copyMod = localRepo.writeFile(conflictCopyPath, conflict.localContent)
                val copyUpload = webDavClient.uploadFile(config, conflictCopyPath, conflict.localContent)
                updatedRecords[conflictCopyPath] = SyncRecord(
                    relativePath = conflictCopyPath,
                    lastSyncedSha256 = LocalNovelRepository.sha256(conflict.localContent),
                    remoteEtag = copyUpload.etag,
                    remoteLastModified = copyUpload.lastModified,
                    localLastModified = copyMod,
                    syncedAt = System.currentTimeMillis()
                )

                val mainMod = localRepo.writeFile(conflict.relativePath, conflict.remoteContent)
                updatedRecords[conflict.relativePath] = SyncRecord(
                    relativePath = conflict.relativePath,
                    lastSyncedSha256 = LocalNovelRepository.sha256(conflict.remoteContent),
                    remoteEtag = conflict.remoteEtag,
                    remoteLastModified = conflict.remoteLastModified,
                    localLastModified = mainMod,
                    syncedAt = System.currentTimeMillis()
                )
                localRepo.writeSyncIndex(syncIndex.copy(records = updatedRecords))
                conflict.remoteContent
            }
        }
    }

    private fun hasRemoteChanged(remote: WebDavResource, record: SyncRecord): Boolean {
        if (!remote.etag.isNullOrBlank() && !record.remoteEtag.isNullOrBlank()) {
            return remote.etag != record.remoteEtag
        }
        if (remote.lastModified > 0L && record.remoteLastModified > 0L) {
            return remote.lastModified != record.remoteLastModified
        }
        return true
    }
}
