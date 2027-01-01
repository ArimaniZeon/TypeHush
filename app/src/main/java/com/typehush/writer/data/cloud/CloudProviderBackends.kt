package com.typehush.writer.data.cloud

import com.typehush.writer.data.model.CloudSyncConfig
import com.typehush.writer.data.model.WebDavConfig
import com.typehush.writer.data.storage.LocalNovelRepository
import com.typehush.writer.data.webdav.WebDavClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.time.Instant
import java.util.Base64
import java.util.concurrent.TimeUnit

private val sharedJson = Json { ignoreUnknownKeys = true }
private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
private val octetStreamMediaType = "application/octet-stream".toMediaType()
private val plainTextMediaType = "text/plain; charset=utf-8".toMediaType()

private fun defaultCloudHttpClient(): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(20, TimeUnit.SECONDS)
    .readTimeout(35, TimeUnit.SECONDS)
    .writeTimeout(35, TimeUnit.SECONDS)
    .build()

private fun joinRemotePath(root: String, relative: String): String {
    val cleanRoot = root.trim().trim('/')
    val cleanRel = relative.trim().trim('/')
    return when {
        cleanRoot.isEmpty() -> cleanRel
        cleanRel.isEmpty() -> cleanRoot
        else -> "$cleanRoot/$cleanRel"
    }
}

private fun encodePathSegments(path: String): String {
    return path.trim().trim('/').split('/')
        .filter { it.isNotEmpty() }
        .joinToString("/") { seg ->
            URLEncoder.encode(seg, "UTF-8").replace("+", "%20")
        }
}

private fun parseIsoEpochMillis(raw: String?): Long {
    if (raw.isNullOrBlank()) return 0L
    return runCatching { Instant.parse(raw).toEpochMilli() }.getOrDefault(0L)
}

/**
 * Adapter wrapping the existing battle-tested [WebDavClient].
 */
class WebDavCloudBackend(
    private val webDavClient: WebDavClient
) : CloudStorageBackend {

    private fun effectiveWebDav(cloud: CloudSyncConfig, webDav: WebDavConfig): WebDavConfig {
        return webDav.copy(
            enabled = cloud.enabled,
            remoteRootPath = cloud.remoteRootPath.ifBlank { webDav.remoteRootPath },
            syncSpecificFolderOnly = cloud.syncSpecificFolderOnly,
            syncMode = cloud.syncMode,
            syncIntervalMinutes = cloud.safeSyncIntervalMinutes
        )
    }

    override suspend fun testConnection(cloud: CloudSyncConfig, webDav: WebDavConfig): Result<String> {
        return webDavClient.testConnection(effectiveWebDav(cloud, webDav))
    }

    override suspend fun listFoldersAtPath(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        folderPath: String
    ): Result<List<String>> {
        return webDavClient.listRemoteFolders(effectiveWebDav(cloud, webDav), folderPath)
    }

    override suspend fun createFolderAtPath(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        folderPath: String
    ): Result<Unit> {
        val clean = folderPath.trim().trim('/')
        if (clean.isEmpty()) return Result.success(Unit)
        val parent = clean.substringBeforeLast('/', "")
        val name = clean.substringAfterLast('/')
        return webDavClient.createRemoteSubfolder(
            effectiveWebDav(cloud, webDav),
            if (parent.isEmpty()) "/" else "/$parent",
            name
        ).map { Unit }
    }

    override suspend fun ensureRootReady(cloud: CloudSyncConfig, webDav: WebDavConfig) {
        webDavClient.ensureDirectoryHierarchy(effectiveWebDav(cloud, webDav), "")
    }

    override suspend fun listAllFilesRecursively(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig
    ): List<CloudRemoteFile> {
        return webDavClient.listAllResourcesRecursively(effectiveWebDav(cloud, webDav)).map {
            CloudRemoteFile(
                relativePath = it.relativePath,
                isDirectory = it.isDirectory,
                etag = it.etag,
                lastModified = it.lastModified
            )
        }
    }

    override suspend fun downloadFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String
    ): CloudFileContent {
        val res = webDavClient.downloadFile(effectiveWebDav(cloud, webDav), relativePath)
        return CloudFileContent(res.content, res.etag, res.lastModified)
    }

    override suspend fun uploadFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String,
        content: String
    ): CloudUploadReceipt {
        val res = webDavClient.uploadFile(effectiveWebDav(cloud, webDav), relativePath, content)
        return CloudUploadReceipt(res.etag, res.lastModified)
    }

    override suspend fun deleteFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String
    ) {
        webDavClient.deleteResource(effectiveWebDav(cloud, webDav), relativePath)
    }

    override suspend fun statFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String
    ): CloudRemoteFile? {
        val cfg = effectiveWebDav(cloud, webDav)
        val parentDir = relativePath.substringBeforeLast('/', "")
        val entries = runCatching { webDavClient.listDirectory(cfg, parentDir) }.getOrDefault(emptyList())
        return entries.firstOrNull { !it.isDirectory && it.relativePath == relativePath }?.let {
            CloudRemoteFile(it.relativePath, it.isDirectory, it.etag, it.lastModified)
        }
    }
}

/**
 * GitHub Repository Contents API v3 sync backend.
 * Syncs `.md` / `.txt` files inside a chosen folder of `owner/repo` on the configured branch.
 */
class GitHubCloudBackend(
    private val httpClient: OkHttpClient = defaultCloudHttpClient(),
    private val apiBaseUrl: String = "https://api.github.com"
) : CloudStorageBackend {

    private fun parseRepo(cloud: CloudSyncConfig): Pair<String, String> {
        val parts = cloud.githubRepository.trim().trim('/').split('/').filter { it.isNotBlank() }
        require(parts.size == 2) { "Invalid GitHub repository (use owner/repo)" }
        return parts[0] to parts[1]
    }

    private fun branch(cloud: CloudSyncConfig): String = cloud.githubBranch.trim().ifBlank { "main" }

    private fun baseRequest(url: String, token: String): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "TypeHush-Android")
        if (token.isNotBlank()) {
            builder.header("Authorization", "Bearer ${token.trim()}")
        }
        return builder
    }

    override suspend fun testConnection(cloud: CloudSyncConfig, webDav: WebDavConfig): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (owner, repo) = parseRepo(cloud)
                val req = baseRequest("${apiBaseUrl.trimEnd('/')}/repos/$owner/$repo", cloud.githubToken)
                    .get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IOException("HTTP ${resp.code}: ${resp.message}")
                    }
                    val obj = sharedJson.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                    val fullName = obj["full_name"]?.jsonPrimitive?.contentOrNull ?: "$owner/$repo"
                    "Connected to GitHub: $fullName (${branch(cloud)})"
                }
            }
        }

    override suspend fun listFoldersAtPath(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        folderPath: String
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val (owner, repo) = parseRepo(cloud)
            val encoded = encodePathSegments(folderPath)
            val suffix = if (encoded.isEmpty()) "" else "/$encoded"
            val url = "${apiBaseUrl.trimEnd('/')}/repos/$owner/$repo/contents$suffix?ref=${URLEncoder.encode(branch(cloud), "UTF-8")}"
            val req = baseRequest(url, cloud.githubToken).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.code == 404) return@runCatching emptyList()
                if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                val element = sharedJson.parseToJsonElement(resp.body?.string().orEmpty())
                val arr = element as? JsonArray ?: return@runCatching emptyList()
                arr.mapNotNull { item ->
                    val obj = item.jsonObject
                    if (obj["type"]?.jsonPrimitive?.contentOrNull == "dir") {
                        obj["name"]?.jsonPrimitive?.contentOrNull
                    } else null
                }.sortedBy { it.lowercase() }
            }
        }
    }

    override suspend fun createFolderAtPath(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        folderPath: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val (owner, repo) = parseRepo(cloud)
            val gitkeepPath = joinRemotePath(folderPath, ".gitkeep")
            val encoded = encodePathSegments(gitkeepPath)
            val bodyJson = buildJsonObject {
                put("message", "chore(typehush): create folder $folderPath")
                put("content", Base64.getEncoder().encodeToString("".toByteArray(Charsets.UTF_8)))
                put("branch", branch(cloud))
            }
            val url = "${apiBaseUrl.trimEnd('/')}/repos/$owner/$repo/contents/$encoded"
            val req = baseRequest(url, cloud.githubToken)
                .put(bodyJson.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 422) {
                    throw IOException("HTTP ${resp.code}: ${resp.message}")
                }
            }
        }
    }

    override suspend fun ensureRootReady(cloud: CloudSyncConfig, webDav: WebDavConfig) {
        // GitHub Contents API creates intermediate directories automatically on PUT.
        parseRepo(cloud)
    }

    override suspend fun listAllFilesRecursively(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig
    ): List<CloudRemoteFile> = withContext(Dispatchers.IO) {
        val (owner, repo) = parseRepo(cloud)
        val rootPrefix = cloud.trimmedRemoteFolder
        val result = mutableListOf<CloudRemoteFile>()

        fun walkDir(currentRepoPath: String) {
            val encoded = encodePathSegments(currentRepoPath)
            val suffix = if (encoded.isEmpty()) "" else "/$encoded"
            val url = "${apiBaseUrl.trimEnd('/')}/repos/$owner/$repo/contents$suffix?ref=${URLEncoder.encode(branch(cloud), "UTF-8")}"
            val req = baseRequest(url, cloud.githubToken).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.code == 404) return
                if (!resp.isSuccessful) throw IOException("GitHub list failed: HTTP ${resp.code}")
                val arr = sharedJson.parseToJsonElement(resp.body?.string().orEmpty()) as? JsonArray ?: return
                for (item in arr) {
                    val obj = item.jsonObject
                    val type = obj["type"]?.jsonPrimitive?.contentOrNull ?: continue
                    val path = obj["path"]?.jsonPrimitive?.contentOrNull ?: continue
                    val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: continue
                    if (name.startsWith(".")) continue
                    val relPath = if (rootPrefix.isEmpty()) {
                        path
                    } else {
                        path.removePrefix("$rootPrefix/")
                    }
                    if (type == "dir") {
                        walkDir(path)
                    } else if (type == "file" && LocalNovelRepository.isSupportedTextFile(name)) {
                        result.add(
                            CloudRemoteFile(
                                relativePath = relPath,
                                isDirectory = false,
                                etag = obj["sha"]?.jsonPrimitive?.contentOrNull,
                                lastModified = 0L
                            )
                        )
                    }
                }
            }
        }

        walkDir(rootPrefix)
        result
    }

    override suspend fun downloadFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String
    ): CloudFileContent = withContext(Dispatchers.IO) {
        val (owner, repo) = parseRepo(cloud)
        val fullPath = joinRemotePath(cloud.trimmedRemoteFolder, relativePath)
        val encoded = encodePathSegments(fullPath)
        val url = "${apiBaseUrl.trimEnd('/')}/repos/$owner/$repo/contents/$encoded?ref=${URLEncoder.encode(branch(cloud), "UTF-8")}"
        val req = baseRequest(url, cloud.githubToken).get().build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("GitHub download failed: HTTP ${resp.code}")
            val obj = sharedJson.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            val sha = obj["sha"]?.jsonPrimitive?.contentOrNull
            val encodedContent = obj["content"]?.jsonPrimitive?.contentOrNull?.replace("\n", "")?.replace("\r", "")
                ?: ""
            val decoded = String(Base64.getDecoder().decode(encodedContent), Charsets.UTF_8)
            CloudFileContent(content = decoded, etag = sha, lastModified = 0L)
        }
    }

    override suspend fun uploadFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String,
        content: String
    ): CloudUploadReceipt = withContext(Dispatchers.IO) {
        val (owner, repo) = parseRepo(cloud)
        val fullPath = joinRemotePath(cloud.trimmedRemoteFolder, relativePath)
        val encoded = encodePathSegments(fullPath)
        val existingSha = statFile(cloud, webDav, relativePath)?.etag
        val bodyJson = buildJsonObject {
            put("message", "docs(typehush): sync $relativePath")
            put("content", Base64.getEncoder().encodeToString(content.toByteArray(Charsets.UTF_8)))
            put("branch", branch(cloud))
            if (!existingSha.isNullOrBlank()) {
                put("sha", existingSha)
            }
        }
        val url = "${apiBaseUrl.trimEnd('/')}/repos/$owner/$repo/contents/$encoded"
        val req = baseRequest(url, cloud.githubToken)
            .put(bodyJson.toString().toRequestBody(jsonMediaType))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("GitHub upload failed: HTTP ${resp.code}")
            val obj = sharedJson.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            val newSha = obj["content"]?.jsonObject?.get("sha")?.jsonPrimitive?.contentOrNull
            CloudUploadReceipt(etag = newSha, lastModified = System.currentTimeMillis())
        }
    }

    override suspend fun deleteFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String
    ) = withContext(Dispatchers.IO) {
        val existingSha = statFile(cloud, webDav, relativePath)?.etag ?: return@withContext
        val (owner, repo) = parseRepo(cloud)
        val fullPath = joinRemotePath(cloud.trimmedRemoteFolder, relativePath)
        val encoded = encodePathSegments(fullPath)
        val bodyJson = buildJsonObject {
            put("message", "docs(typehush): delete $relativePath")
            put("sha", existingSha)
            put("branch", branch(cloud))
        }
        val url = "${apiBaseUrl.trimEnd('/')}/repos/$owner/$repo/contents/$encoded"
        val req = baseRequest(url, cloud.githubToken)
            .delete(bodyJson.toString().toRequestBody(jsonMediaType))
            .build()
        httpClient.newCall(req).execute().close()
    }

    override suspend fun statFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String
    ): CloudRemoteFile? = withContext(Dispatchers.IO) {
        val (owner, repo) = parseRepo(cloud)
        val fullPath = joinRemotePath(cloud.trimmedRemoteFolder, relativePath)
        val encoded = encodePathSegments(fullPath)
        val url = "${apiBaseUrl.trimEnd('/')}/repos/$owner/$repo/contents/$encoded?ref=${URLEncoder.encode(branch(cloud), "UTF-8")}"
        val req = baseRequest(url, cloud.githubToken).get().build()
        httpClient.newCall(req).execute().use { resp ->
            if (resp.code == 404) return@withContext null
            if (!resp.isSuccessful) throw IOException("GitHub stat failed: HTTP ${resp.code}")
            val obj = sharedJson.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            CloudRemoteFile(
                relativePath = relativePath,
                isDirectory = obj["type"]?.jsonPrimitive?.contentOrNull == "dir",
                etag = obj["sha"]?.jsonPrimitive?.contentOrNull,
                lastModified = 0L
            )
        }
    }
}

/**
 * Dropbox HTTP API v2 sync backend.
 */
class DropboxCloudBackend(
    private val httpClient: OkHttpClient = defaultCloudHttpClient(),
    private val apiBaseUrl: String = "https://api.dropboxapi.com",
    private val contentBaseUrl: String = "https://content.dropboxapi.com"
) : CloudStorageBackend {

    private fun dropboxPath(raw: String): String {
        val cleaned = raw.trim().trim('/')
        return if (cleaned.isEmpty()) "" else "/$cleaned"
    }

    private fun requireToken(cloud: CloudSyncConfig): String {
        val token = cloud.dropboxAccessToken.trim()
        require(token.isNotEmpty()) { "Missing Dropbox Access Token" }
        return token
    }

    override suspend fun testConnection(cloud: CloudSyncConfig, webDav: WebDavConfig): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = requireToken(cloud)
                val req = Request.Builder()
                    .url("${apiBaseUrl.trimEnd('/')}/2/users/get_current_account")
                    .header("Authorization", "Bearer $token")
                    .post("null".toRequestBody(jsonMediaType))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}: ${resp.message}")
                    val obj = sharedJson.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                    val name = obj["name"]?.jsonObject?.get("display_name")?.jsonPrimitive?.contentOrNull ?: "Dropbox"
                    "Connected to Dropbox: $name"
                }
            }
        }

    override suspend fun listFoldersAtPath(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        folderPath: String
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val token = requireToken(cloud)
            val body = buildJsonObject {
                put("path", dropboxPath(folderPath))
                put("recursive", false)
            }
            val req = Request.Builder()
                .url("${apiBaseUrl.trimEnd('/')}/2/files/list_folder")
                .header("Authorization", "Bearer $token")
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.code == 409) return@runCatching emptyList()
                if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                val entries = sharedJson.parseToJsonElement(resp.body?.string().orEmpty())
                    .jsonObject["entries"]?.jsonArray ?: return@runCatching emptyList()
                entries.mapNotNull { item ->
                    val obj = item.jsonObject
                    if (obj[".tag"]?.jsonPrimitive?.contentOrNull == "folder") {
                        obj["name"]?.jsonPrimitive?.contentOrNull
                    } else null
                }.sortedBy { it.lowercase() }
            }
        }
    }

    override suspend fun createFolderAtPath(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        folderPath: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val token = requireToken(cloud)
            val body = buildJsonObject {
                put("path", dropboxPath(folderPath))
                put("autorename", false)
            }
            val req = Request.Builder()
                .url("${apiBaseUrl.trimEnd('/')}/2/files/create_folder_v2")
                .header("Authorization", "Bearer $token")
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 409) {
                    throw IOException("HTTP ${resp.code}")
                }
            }
        }
    }

    override suspend fun ensureRootReady(cloud: CloudSyncConfig, webDav: WebDavConfig) {
        val root = cloud.trimmedRemoteFolder
        if (root.isNotEmpty()) {
            createFolderAtPath(cloud, webDav, root)
        }
    }

    override suspend fun listAllFilesRecursively(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig
    ): List<CloudRemoteFile> = withContext(Dispatchers.IO) {
        val token = requireToken(cloud)
        val rootDisplay = dropboxPath(cloud.trimmedRemoteFolder)
        val body = buildJsonObject {
            put("path", rootDisplay)
            put("recursive", true)
        }
        val req = Request.Builder()
            .url("${apiBaseUrl.trimEnd('/')}/2/files/list_folder")
            .header("Authorization", "Bearer $token")
            .post(body.toString().toRequestBody(jsonMediaType))
            .build()
        val result = mutableListOf<CloudRemoteFile>()
        httpClient.newCall(req).execute().use { resp ->
            if (resp.code == 409) return@withContext emptyList()
            if (!resp.isSuccessful) throw IOException("Dropbox list failed: HTTP ${resp.code}")
            val entries = sharedJson.parseToJsonElement(resp.body?.string().orEmpty())
                .jsonObject["entries"]?.jsonArray ?: return@withContext emptyList()
            val prefixLower = if (rootDisplay.isEmpty()) "/" else "${rootDisplay.lowercase()}/"
            for (item in entries) {
                val obj = item.jsonObject
                if (obj[".tag"]?.jsonPrimitive?.contentOrNull != "file") continue
                val pathDisplay = obj["path_display"]?.jsonPrimitive?.contentOrNull ?: continue
                val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: continue
                if (name.startsWith(".") || !LocalNovelRepository.isSupportedTextFile(name)) continue
                val rel = if (pathDisplay.lowercase().startsWith(prefixLower)) {
                    pathDisplay.substring(prefixLower.length)
                } else {
                    pathDisplay.trimStart('/')
                }
                result.add(
                    CloudRemoteFile(
                        relativePath = rel,
                        isDirectory = false,
                        etag = obj["rev"]?.jsonPrimitive?.contentOrNull,
                        lastModified = parseIsoEpochMillis(obj["server_modified"]?.jsonPrimitive?.contentOrNull)
                    )
                )
            }
        }
        result
    }

    override suspend fun downloadFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String
    ): CloudFileContent = withContext(Dispatchers.IO) {
        val token = requireToken(cloud)
        val fullPath = dropboxPath(joinRemotePath(cloud.trimmedRemoteFolder, relativePath))
        val arg = buildJsonObject { put("path", fullPath) }.toString()
        val req = Request.Builder()
            .url("${contentBaseUrl.trimEnd('/')}/2/files/download")
            .header("Authorization", "Bearer $token")
            .header("Dropbox-API-Arg", arg)
            .post(ByteArray(0).toRequestBody(octetStreamMediaType))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Dropbox download failed: HTTP ${resp.code}")
            val metaRaw = resp.header("dropbox-api-result")
            val metaObj = metaRaw?.let { runCatching { sharedJson.parseToJsonElement(it).jsonObject }.getOrNull() }
            CloudFileContent(
                content = resp.body?.string().orEmpty(),
                etag = metaObj?.get("rev")?.jsonPrimitive?.contentOrNull,
                lastModified = parseIsoEpochMillis(metaObj?.get("server_modified")?.jsonPrimitive?.contentOrNull)
            )
        }
    }

    override suspend fun uploadFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String,
        content: String
    ): CloudUploadReceipt = withContext(Dispatchers.IO) {
        val token = requireToken(cloud)
        val fullPath = dropboxPath(joinRemotePath(cloud.trimmedRemoteFolder, relativePath))
        val arg = buildJsonObject {
            put("path", fullPath)
            put("mode", "overwrite")
            put("autorename", false)
            put("mute", true)
        }.toString()
        val req = Request.Builder()
            .url("${contentBaseUrl.trimEnd('/')}/2/files/upload")
            .header("Authorization", "Bearer $token")
            .header("Dropbox-API-Arg", arg)
            .post(content.toByteArray(Charsets.UTF_8).toRequestBody(octetStreamMediaType))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Dropbox upload failed: HTTP ${resp.code}")
            val obj = sharedJson.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            CloudUploadReceipt(
                etag = obj["rev"]?.jsonPrimitive?.contentOrNull,
                lastModified = parseIsoEpochMillis(obj["server_modified"]?.jsonPrimitive?.contentOrNull)
            )
        }
    }

    override suspend fun deleteFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String
    ) = withContext(Dispatchers.IO) {
        val token = requireToken(cloud)
        val fullPath = dropboxPath(joinRemotePath(cloud.trimmedRemoteFolder, relativePath))
        val body = buildJsonObject { put("path", fullPath) }
        val req = Request.Builder()
            .url("${apiBaseUrl.trimEnd('/')}/2/files/delete_v2")
            .header("Authorization", "Bearer $token")
            .post(body.toString().toRequestBody(jsonMediaType))
            .build()
        httpClient.newCall(req).execute().close()
    }

    override suspend fun statFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String
    ): CloudRemoteFile? = withContext(Dispatchers.IO) {
        val token = requireToken(cloud)
        val fullPath = dropboxPath(joinRemotePath(cloud.trimmedRemoteFolder, relativePath))
        val body = buildJsonObject { put("path", fullPath) }
        val req = Request.Builder()
            .url("${apiBaseUrl.trimEnd('/')}/2/files/get_metadata")
            .header("Authorization", "Bearer $token")
            .post(body.toString().toRequestBody(jsonMediaType))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (resp.code == 409) return@withContext null
            if (!resp.isSuccessful) throw IOException("Dropbox stat failed: HTTP ${resp.code}")
            val obj = sharedJson.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            CloudRemoteFile(
                relativePath = relativePath,
                isDirectory = obj[".tag"]?.jsonPrimitive?.contentOrNull == "folder",
                etag = obj["rev"]?.jsonPrimitive?.contentOrNull,
                lastModified = parseIsoEpochMillis(obj["server_modified"]?.jsonPrimitive?.contentOrNull)
            )
        }
    }
}

/**
 * Microsoft OneDrive (Graph API v1.0) sync backend.
 */
class OneDriveCloudBackend(
    private val httpClient: OkHttpClient = defaultCloudHttpClient(),
    private val graphBaseUrl: String = "https://graph.microsoft.com/v1.0"
) : CloudStorageBackend {

    private fun requireToken(cloud: CloudSyncConfig): String {
        val token = cloud.oneDriveAccessToken.trim()
        require(token.isNotEmpty()) { "Missing OneDrive Access Token" }
        return token
    }

    private fun itemChildrenUrl(path: String): String {
        val encoded = encodePathSegments(path)
        return if (encoded.isEmpty()) {
            "${graphBaseUrl.trimEnd('/')}/me/drive/root/children"
        } else {
            "${graphBaseUrl.trimEnd('/')}/me/drive/root:/$encoded:/children"
        }
    }

    private fun itemPathUrl(path: String, suffix: String = ""): String {
        val encoded = encodePathSegments(path)
        return "${graphBaseUrl.trimEnd('/')}/me/drive/root:/$encoded:$suffix"
    }

    override suspend fun testConnection(cloud: CloudSyncConfig, webDav: WebDavConfig): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = requireToken(cloud)
                val req = Request.Builder()
                    .url("${graphBaseUrl.trimEnd('/')}/me/drive")
                    .header("Authorization", "Bearer $token")
                    .get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}: ${resp.message}")
                    val obj = sharedJson.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                    val driveType = obj["driveType"]?.jsonPrimitive?.contentOrNull ?: "OneDrive"
                    "Connected to OneDrive ($driveType)"
                }
            }
        }

    override suspend fun listFoldersAtPath(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        folderPath: String
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val token = requireToken(cloud)
            val req = Request.Builder()
                .url(itemChildrenUrl(folderPath))
                .header("Authorization", "Bearer $token")
                .get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.code == 404) return@runCatching emptyList()
                if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                val arr = sharedJson.parseToJsonElement(resp.body?.string().orEmpty())
                    .jsonObject["value"]?.jsonArray ?: return@runCatching emptyList()
                arr.mapNotNull { item ->
                    val obj = item.jsonObject
                    if (obj.containsKey("folder")) obj["name"]?.jsonPrimitive?.contentOrNull else null
                }.sortedBy { it.lowercase() }
            }
        }
    }

    override suspend fun createFolderAtPath(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        folderPath: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val token = requireToken(cloud)
            val clean = folderPath.trim().trim('/')
            if (clean.isEmpty()) return@runCatching
            val parent = clean.substringBeforeLast('/', "")
            val folderName = clean.substringAfterLast('/')
            val body = buildJsonObject {
                put("name", folderName)
                put("folder", JsonObject(emptyMap()))
                put("@microsoft.graph.conflictBehavior", "fail")
            }
            val req = Request.Builder()
                .url(itemChildrenUrl(parent))
                .header("Authorization", "Bearer $token")
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 409) {
                    throw IOException("HTTP ${resp.code}")
                }
            }
        }
    }

    override suspend fun ensureRootReady(cloud: CloudSyncConfig, webDav: WebDavConfig) {
        val parts = cloud.trimmedRemoteFolder.split('/').filter { it.isNotBlank() }
        var acc = ""
        for (part in parts) {
            acc = if (acc.isEmpty()) part else "$acc/$part"
            createFolderAtPath(cloud, webDav, acc)
        }
    }

    override suspend fun listAllFilesRecursively(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig
    ): List<CloudRemoteFile> = withContext(Dispatchers.IO) {
        val token = requireToken(cloud)
        val root = cloud.trimmedRemoteFolder
        val result = mutableListOf<CloudRemoteFile>()

        fun walk(dirPath: String, relPrefix: String) {
            val req = Request.Builder()
                .url(itemChildrenUrl(dirPath))
                .header("Authorization", "Bearer $token")
                .get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.code == 404) return
                if (!resp.isSuccessful) throw IOException("OneDrive list failed: HTTP ${resp.code}")
                val arr = sharedJson.parseToJsonElement(resp.body?.string().orEmpty())
                    .jsonObject["value"]?.jsonArray ?: return
                for (item in arr) {
                    val obj = item.jsonObject
                    val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: continue
                    if (name.startsWith(".")) continue
                    val nextRel = if (relPrefix.isEmpty()) name else "$relPrefix/$name"
                    val nextFull = joinRemotePath(dirPath, name)
                    if (obj.containsKey("folder")) {
                        walk(nextFull, nextRel)
                    } else if (LocalNovelRepository.isSupportedTextFile(name)) {
                        result.add(
                            CloudRemoteFile(
                                relativePath = nextRel,
                                isDirectory = false,
                                etag = obj["eTag"]?.jsonPrimitive?.contentOrNull,
                                lastModified = parseIsoEpochMillis(obj["lastModifiedDateTime"]?.jsonPrimitive?.contentOrNull)
                            )
                        )
                    }
                }
            }
        }

        walk(root, "")
        result
    }

    override suspend fun downloadFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String
    ): CloudFileContent = withContext(Dispatchers.IO) {
        val token = requireToken(cloud)
        val fullPath = joinRemotePath(cloud.trimmedRemoteFolder, relativePath)
        val meta = statFile(cloud, webDav, relativePath)
        val req = Request.Builder()
            .url(itemPathUrl(fullPath, "/content"))
            .header("Authorization", "Bearer $token")
            .get().build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("OneDrive download failed: HTTP ${resp.code}")
            CloudFileContent(
                content = resp.body?.string().orEmpty(),
                etag = meta?.etag,
                lastModified = meta?.lastModified ?: 0L
            )
        }
    }

    override suspend fun uploadFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String,
        content: String
    ): CloudUploadReceipt = withContext(Dispatchers.IO) {
        val token = requireToken(cloud)
        val fullPath = joinRemotePath(cloud.trimmedRemoteFolder, relativePath)
        val req = Request.Builder()
            .url(itemPathUrl(fullPath, "/content"))
            .header("Authorization", "Bearer $token")
            .put(content.toByteArray(Charsets.UTF_8).toRequestBody(plainTextMediaType))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("OneDrive upload failed: HTTP ${resp.code}")
            val obj = sharedJson.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            CloudUploadReceipt(
                etag = obj["eTag"]?.jsonPrimitive?.contentOrNull,
                lastModified = parseIsoEpochMillis(obj["lastModifiedDateTime"]?.jsonPrimitive?.contentOrNull)
            )
        }
    }

    override suspend fun deleteFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String
    ) = withContext(Dispatchers.IO) {
        val token = requireToken(cloud)
        val fullPath = joinRemotePath(cloud.trimmedRemoteFolder, relativePath)
        val req = Request.Builder()
            .url(itemPathUrl(fullPath))
            .header("Authorization", "Bearer $token")
            .delete().build()
        httpClient.newCall(req).execute().close()
    }

    override suspend fun statFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String
    ): CloudRemoteFile? = withContext(Dispatchers.IO) {
        val token = requireToken(cloud)
        val fullPath = joinRemotePath(cloud.trimmedRemoteFolder, relativePath)
        val req = Request.Builder()
            .url(itemPathUrl(fullPath))
            .header("Authorization", "Bearer $token")
            .get().build()
        httpClient.newCall(req).execute().use { resp ->
            if (resp.code == 404) return@withContext null
            if (!resp.isSuccessful) throw IOException("OneDrive stat failed: HTTP ${resp.code}")
            val obj = sharedJson.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            CloudRemoteFile(
                relativePath = relativePath,
                isDirectory = obj.containsKey("folder"),
                etag = obj["eTag"]?.jsonPrimitive?.contentOrNull,
                lastModified = parseIsoEpochMillis(obj["lastModifiedDateTime"]?.jsonPrimitive?.contentOrNull)
            )
        }
    }
}

/**
 * Google Drive REST API v3 sync backend.
 * Resolves human-readable folder paths (e.g. `/Novels/MyBook`) from Drive `root`, supports
 * visual folder browsing, folder creation, recursive file sync, and single-file read/write.
 */
class GoogleDriveCloudBackend(
    private val httpClient: OkHttpClient = defaultCloudHttpClient(),
    private val apiBaseUrl: String = "https://www.googleapis.com"
) : CloudStorageBackend {

    private val folderMime = "application/vnd.google-apps.folder"

    private fun requireToken(cloud: CloudSyncConfig): String {
        val token = cloud.googleDriveAccessToken.trim()
        require(token.isNotEmpty()) { "Missing Google Drive Access Token" }
        return token
    }

    private fun escapeQuery(value: String): String = value.replace("\\", "\\\\").replace("'", "\\'")

    private fun findChildItem(
        token: String,
        parentId: String,
        name: String,
        foldersOnly: Boolean? = null
    ): JsonObject? {
        val mimeClause = when (foldersOnly) {
            true -> " and mimeType='$folderMime'"
            false -> " and mimeType!='$folderMime'"
            null -> ""
        }
        val query = "'$parentId' in parents and name='${escapeQuery(name)}' and trashed=false$mimeClause"
        val url = "${apiBaseUrl.trimEnd('/')}/drive/v3/files?q=${URLEncoder.encode(query, "UTF-8")}&fields=files(id,name,mimeType,modifiedTime,md5Checksum)"
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .get().build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Google Drive query failed: HTTP ${resp.code}")
            val files = sharedJson.parseToJsonElement(resp.body?.string().orEmpty())
                .jsonObject["files"]?.jsonArray ?: return null
            return files.firstOrNull()?.jsonObject
        }
    }

    private fun resolveFolderId(token: String, folderPath: String, createIfMissing: Boolean): String? {
        val segments = folderPath.trim().trim('/').split('/').filter { it.isNotBlank() }
        var currentId = "root"
        for (seg in segments) {
            val existing = findChildItem(token, currentId, seg, foldersOnly = true)
            if (existing != null) {
                currentId = existing["id"]?.jsonPrimitive?.contentOrNull ?: return null
            } else if (createIfMissing) {
                val body = buildJsonObject {
                    put("name", seg)
                    put("mimeType", folderMime)
                    put("parents", JsonArray(listOf(JsonPrimitive(currentId))))
                }
                val req = Request.Builder()
                    .url("${apiBaseUrl.trimEnd('/')}/drive/v3/files?fields=id")
                    .header("Authorization", "Bearer $token")
                    .post(body.toString().toRequestBody(jsonMediaType))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("Google Drive create folder failed: HTTP ${resp.code}")
                    currentId = sharedJson.parseToJsonElement(resp.body?.string().orEmpty())
                        .jsonObject["id"]?.jsonPrimitive?.contentOrNull ?: return null
                }
            } else {
                return null
            }
        }
        return currentId
    }

    private fun resolveFileObject(token: String, fullPath: String): JsonObject? {
        val clean = fullPath.trim().trim('/')
        if (clean.isEmpty()) return null
        val parentPath = clean.substringBeforeLast('/', "")
        val fileName = clean.substringAfterLast('/')
        val parentId = resolveFolderId(token, parentPath, createIfMissing = false) ?: return null
        return findChildItem(token, parentId, fileName, foldersOnly = false)
    }

    override suspend fun testConnection(cloud: CloudSyncConfig, webDav: WebDavConfig): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = requireToken(cloud)
                val req = Request.Builder()
                    .url("${apiBaseUrl.trimEnd('/')}/drive/v3/about?fields=user(displayName,emailAddress)")
                    .header("Authorization", "Bearer $token")
                    .get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}: ${resp.message}")
                    val user = sharedJson.parseToJsonElement(resp.body?.string().orEmpty())
                        .jsonObject["user"]?.jsonObject
                    val label = user?.get("emailAddress")?.jsonPrimitive?.contentOrNull
                        ?: user?.get("displayName")?.jsonPrimitive?.contentOrNull
                        ?: "Google Drive"
                    "Connected to Google Drive: $label"
                }
            }
        }

    override suspend fun listFoldersAtPath(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        folderPath: String
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val token = requireToken(cloud)
            val parentId = resolveFolderId(token, folderPath, createIfMissing = false)
                ?: return@runCatching emptyList()
            val query = "'$parentId' in parents and mimeType='$folderMime' and trashed=false"
            val url = "${apiBaseUrl.trimEnd('/')}/drive/v3/files?q=${URLEncoder.encode(query, "UTF-8")}&fields=files(id,name)&pageSize=200"
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
                .get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                val arr = sharedJson.parseToJsonElement(resp.body?.string().orEmpty())
                    .jsonObject["files"]?.jsonArray ?: return@runCatching emptyList()
                arr.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull }
                    .sortedBy { it.lowercase() }
            }
        }
    }

    override suspend fun createFolderAtPath(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        folderPath: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val token = requireToken(cloud)
            resolveFolderId(token, folderPath, createIfMissing = true)
            Unit
        }
    }

    override suspend fun ensureRootReady(cloud: CloudSyncConfig, webDav: WebDavConfig) {
        withContext(Dispatchers.IO) {
            val token = requireToken(cloud)
            resolveFolderId(token, cloud.trimmedRemoteFolder, createIfMissing = true)
        }
    }

    override suspend fun listAllFilesRecursively(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig
    ): List<CloudRemoteFile> = withContext(Dispatchers.IO) {
        val token = requireToken(cloud)
        val rootId = resolveFolderId(token, cloud.trimmedRemoteFolder, createIfMissing = false)
            ?: return@withContext emptyList()
        val result = mutableListOf<CloudRemoteFile>()

        fun walk(folderId: String, prefix: String) {
            val query = "'$folderId' in parents and trashed=false"
            val url = "${apiBaseUrl.trimEnd('/')}/drive/v3/files?q=${URLEncoder.encode(query, "UTF-8")}&fields=files(id,name,mimeType,modifiedTime,md5Checksum)&pageSize=200"
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
                .get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("Google Drive list failed: HTTP ${resp.code}")
                val arr = sharedJson.parseToJsonElement(resp.body?.string().orEmpty())
                    .jsonObject["files"]?.jsonArray ?: return
                for (item in arr) {
                    val obj = item.jsonObject
                    val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: continue
                    val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: continue
                    if (name.startsWith(".")) continue
                    val mime = obj["mimeType"]?.jsonPrimitive?.contentOrNull ?: ""
                    val nextRel = if (prefix.isEmpty()) name else "$prefix/$name"
                    if (mime == folderMime) {
                        walk(id, nextRel)
                    } else if (LocalNovelRepository.isSupportedTextFile(name)) {
                        result.add(
                            CloudRemoteFile(
                                relativePath = nextRel,
                                isDirectory = false,
                                etag = obj["md5Checksum"]?.jsonPrimitive?.contentOrNull ?: id,
                                lastModified = parseIsoEpochMillis(obj["modifiedTime"]?.jsonPrimitive?.contentOrNull)
                            )
                        )
                    }
                }
            }
        }

        walk(rootId, "")
        result
    }

    override suspend fun downloadFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String
    ): CloudFileContent = withContext(Dispatchers.IO) {
        val token = requireToken(cloud)
        val fullPath = joinRemotePath(cloud.trimmedRemoteFolder, relativePath)
        val fileObj = resolveFileObject(token, fullPath)
            ?: throw IOException("File not found on Google Drive: $relativePath")
        val fileId = fileObj["id"]?.jsonPrimitive?.contentOrNull
            ?: throw IOException("Missing Drive file ID")
        val req = Request.Builder()
            .url("${apiBaseUrl.trimEnd('/')}/drive/v3/files/$fileId?alt=media")
            .header("Authorization", "Bearer $token")
            .get().build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Google Drive download failed: HTTP ${resp.code}")
            CloudFileContent(
                content = resp.body?.string().orEmpty(),
                etag = fileObj["md5Checksum"]?.jsonPrimitive?.contentOrNull ?: fileId,
                lastModified = parseIsoEpochMillis(fileObj["modifiedTime"]?.jsonPrimitive?.contentOrNull)
            )
        }
    }

    override suspend fun uploadFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String,
        content: String
    ): CloudUploadReceipt = withContext(Dispatchers.IO) {
        val token = requireToken(cloud)
        val fullPath = joinRemotePath(cloud.trimmedRemoteFolder, relativePath)
        val existing = resolveFileObject(token, fullPath)
        if (existing != null) {
            val fileId = existing["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IOException("Missing Drive file ID")
            val req = Request.Builder()
                .url("${apiBaseUrl.trimEnd('/')}/upload/drive/v3/files/$fileId?uploadType=media&fields=id,md5Checksum,modifiedTime")
                .header("Authorization", "Bearer $token")
                .patch(content.toByteArray(Charsets.UTF_8).toRequestBody(plainTextMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("Google Drive update failed: HTTP ${resp.code}")
                val obj = sharedJson.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                return@withContext CloudUploadReceipt(
                    etag = obj["md5Checksum"]?.jsonPrimitive?.contentOrNull ?: fileId,
                    lastModified = parseIsoEpochMillis(obj["modifiedTime"]?.jsonPrimitive?.contentOrNull)
                )
            }
        }

        val parentPath = fullPath.substringBeforeLast('/', "")
        val fileName = fullPath.substringAfterLast('/')
        val parentId = resolveFolderId(token, parentPath, createIfMissing = true) ?: "root"
        val boundary = "typehush_drive_boundary_${System.currentTimeMillis()}"
        val metaJson = buildJsonObject {
            put("name", fileName)
            put("parents", JsonArray(listOf(JsonPrimitive(parentId))))
        }.toString()
        val multipartBody = buildString {
            append("--$boundary\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(metaJson)
            append("\r\n--$boundary\r\n")
            append("Content-Type: text/markdown; charset=UTF-8\r\n\r\n")
            append(content)
            append("\r\n--$boundary--")
        }
        val req = Request.Builder()
            .url("${apiBaseUrl.trimEnd('/')}/upload/drive/v3/files?uploadType=multipart&fields=id,md5Checksum,modifiedTime")
            .header("Authorization", "Bearer $token")
            .post(multipartBody.toByteArray(Charsets.UTF_8).toRequestBody("multipart/related; boundary=$boundary".toMediaType()))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Google Drive upload failed: HTTP ${resp.code}")
            val obj = sharedJson.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            CloudUploadReceipt(
                etag = obj["md5Checksum"]?.jsonPrimitive?.contentOrNull ?: obj["id"]?.jsonPrimitive?.contentOrNull,
                lastModified = parseIsoEpochMillis(obj["modifiedTime"]?.jsonPrimitive?.contentOrNull)
            )
        }
    }

    override suspend fun deleteFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String
    ) = withContext(Dispatchers.IO) {
        val token = requireToken(cloud)
        val fullPath = joinRemotePath(cloud.trimmedRemoteFolder, relativePath)
        val existing = resolveFileObject(token, fullPath) ?: return@withContext
        val fileId = existing["id"]?.jsonPrimitive?.contentOrNull ?: return@withContext
        val req = Request.Builder()
            .url("${apiBaseUrl.trimEnd('/')}/drive/v3/files/$fileId")
            .header("Authorization", "Bearer $token")
            .delete().build()
        httpClient.newCall(req).execute().close()
    }

    override suspend fun statFile(
        cloud: CloudSyncConfig,
        webDav: WebDavConfig,
        relativePath: String
    ): CloudRemoteFile? = withContext(Dispatchers.IO) {
        val token = requireToken(cloud)
        val fullPath = joinRemotePath(cloud.trimmedRemoteFolder, relativePath)
        val obj = resolveFileObject(token, fullPath) ?: return@withContext null
        CloudRemoteFile(
            relativePath = relativePath,
            isDirectory = obj["mimeType"]?.jsonPrimitive?.contentOrNull == folderMime,
            etag = obj["md5Checksum"]?.jsonPrimitive?.contentOrNull ?: obj["id"]?.jsonPrimitive?.contentOrNull,
            lastModified = parseIsoEpochMillis(obj["modifiedTime"]?.jsonPrimitive?.contentOrNull)
        )
    }
}
