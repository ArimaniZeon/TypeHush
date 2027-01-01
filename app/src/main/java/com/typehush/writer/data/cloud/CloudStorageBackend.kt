package com.typehush.writer.data.cloud

import com.typehush.writer.data.model.CloudSyncConfig
import com.typehush.writer.data.model.WebDavConfig

data class CloudRemoteFile(
    val relativePath: String,
    val isDirectory: Boolean,
    val etag: String? = null,
    val lastModified: Long = 0L
)

data class CloudFileContent(
    val content: String,
    val etag: String? = null,
    val lastModified: Long = 0L
)

data class CloudUploadReceipt(
    val etag: String? = null,
    val lastModified: Long = 0L
)

/**
 * Common abstraction implemented by WebDAV, Google Drive, OneDrive, Dropbox, and GitHub backends.
 * All relative paths are scoped strictly inside [CloudSyncConfig.trimmedRemoteFolder].
 */
interface CloudStorageBackend {
    suspend fun testConnection(cloud: CloudSyncConfig, webDav: WebDavConfig): Result<String>
    suspend fun listFoldersAtPath(cloud: CloudSyncConfig, webDav: WebDavConfig, folderPath: String): Result<List<String>>
    suspend fun createFolderAtPath(cloud: CloudSyncConfig, webDav: WebDavConfig, folderPath: String): Result<Unit>
    suspend fun ensureRootReady(cloud: CloudSyncConfig, webDav: WebDavConfig)
    suspend fun listAllFilesRecursively(cloud: CloudSyncConfig, webDav: WebDavConfig): List<CloudRemoteFile>
    suspend fun downloadFile(cloud: CloudSyncConfig, webDav: WebDavConfig, relativePath: String): CloudFileContent
    suspend fun uploadFile(cloud: CloudSyncConfig, webDav: WebDavConfig, relativePath: String, content: String): CloudUploadReceipt
    suspend fun deleteFile(cloud: CloudSyncConfig, webDav: WebDavConfig, relativePath: String)
    suspend fun statFile(cloud: CloudSyncConfig, webDav: WebDavConfig, relativePath: String): CloudRemoteFile?
}
