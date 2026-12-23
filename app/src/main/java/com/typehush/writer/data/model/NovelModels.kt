package com.typehush.writer.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class SyncState {
    LOCAL_ONLY,
    REMOTE_ONLY,
    SYNCED,
    LOCAL_MODIFIED,
    REMOTE_MODIFIED,
    CONFLICT,
    SYNCING
}

data class NovelNode(
    val relativePath: String,
    val name: String,
    val isDirectory: Boolean,
    val lastModified: Long = 0L,
    val sizeBytes: Long = 0L,
    val syncState: SyncState = SyncState.LOCAL_ONLY,
    val children: List<NovelNode> = emptyList()
)

@Serializable
data class SyncRecord(
    val relativePath: String,
    val lastSyncedSha256: String,
    val remoteEtag: String? = null,
    val remoteLastModified: Long = 0L,
    val localLastModified: Long = 0L,
    val syncedAt: Long = 0L
)

@Serializable
data class SyncIndex(
    val version: Int = 1,
    val records: Map<String, SyncRecord> = emptyMap(),
    val lastFullSyncAt: Long = 0L
)

data class SyncConflict(
    val relativePath: String,
    val localContent: String,
    val remoteContent: String,
    val localLastModified: Long,
    val remoteLastModified: Long,
    val remoteEtag: String?
)

enum class ConflictResolution {
    KEEP_LOCAL,
    USE_REMOTE,
    KEEP_BOTH
}

data class SyncSummary(
    val uploadedCount: Int = 0,
    val downloadedCount: Int = 0,
    val conflicts: List<SyncConflict> = emptyList(),
    val errors: List<String> = emptyList(),
    val completedAt: Long = System.currentTimeMillis()
)

data class LibrarySearchMatch(
    val lineNumber: Int,
    val linePreview: String,
    val matchStartInFile: Int,
    val matchEndInFile: Int,
    val highlightStartInPreview: Int,
    val highlightEndInPreview: Int
)

data class LibrarySearchResult(
    val relativePath: String,
    val fileName: String,
    val folderPath: String,
    val titleMatched: Boolean,
    val totalMatchCount: Int,
    val matches: List<LibrarySearchMatch>
)
