package com.typehush.writer.data.update

import com.typehush.writer.data.model.AppUpdateInfo
import com.typehush.writer.data.model.UpdateCheckResult
import com.typehush.writer.data.model.UpdateSourceType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

/**
 * Built-in OTA updater backed by GitHub.
 *
 * Resolution order (zero-auth first):
 * 1. Check orphan `ota-latest` branch manifest (`latest.json`) on `raw.githubusercontent.com`
 *    (zero Token, zero GitHub API rate limit, direct `.apk` download + SHA-256 verification).
 * 2. Check GitHub Releases (`/releases/latest`) for a direct `.apk` asset (zero Token).
 * 3. Fallback to GitHub Actions Artifacts (`/actions/artifacts`) only if neither direct channel exists.
 */
class GitHubUpdateService(
    private val owner: String = DEFAULT_OWNER,
    private val repo: String = DEFAULT_REPO,
    private val otaBranch: String = DEFAULT_OTA_BRANCH,
    private val apiBaseUrl: String = DEFAULT_API_BASE_URL,
    private val rawBaseUrl: String = DEFAULT_RAW_BASE_URL,
    private val webBaseUrl: String = DEFAULT_WEB_BASE_URL,
    private val client: OkHttpClient = defaultHttpClient()
) {
    private val json = Json { ignoreUnknownKeys = true }

    private val noRedirectClient: OkHttpClient by lazy {
        client.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    suspend fun checkForUpdate(
        currentVersion: String,
        githubToken: String = ""
    ): Result<UpdateCheckResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanCurrent = normalizeVersion(currentVersion)
            val cleanToken = sanitizeToken(githubToken)

            var otaBranchCandidate: AppUpdateInfo? = null
            var releaseCandidate: AppUpdateInfo? = null
            var artifactCandidate: AppUpdateInfo? = null
            var lastError: Throwable? = null

            // 1. Primary zero-token channel: orphan ota-latest branch manifest
            runCatching { fetchOtaBranchCandidate(cleanCurrent) }
                .onSuccess { otaBranchCandidate = it }
                .onFailure { lastError = it }

            // 2. Zero-token GitHub Releases channel (if any Release is manually published)
            runCatching { fetchLatestReleaseCandidate(cleanCurrent, cleanToken) }
                .onSuccess { releaseCandidate = it }
                .onFailure { err ->
                    if (otaBranchCandidate == null && lastError == null) lastError = err
                }

            // 3. Fallback to Actions Artifacts only when neither zero-token channel is present
            if (otaBranchCandidate == null && releaseCandidate == null) {
                runCatching { fetchLatestArtifactCandidate(cleanCurrent, cleanToken) }
                    .onSuccess { artifactCandidate = it }
                    .onFailure { err ->
                        if (lastError == null) lastError = err
                    }
            }

            val chosen = chooseBestCandidate(otaBranchCandidate, releaseCandidate, artifactCandidate)
            if (chosen == null) {
                if (lastError != null) throw lastError!!
                return@runCatching UpdateCheckResult.UpToDate(currentVersion = cleanCurrent)
            }

            if (!isNewerVersion(chosen.latestVersion, cleanCurrent)) {
                return@runCatching UpdateCheckResult.UpToDate(
                    currentVersion = cleanCurrent,
                    latestKnownVersion = chosen.latestVersion
                )
            }

            val enriched = if (chosen.releaseNotes.isBlank()) {
                val notes = fetchChangelogSection(chosen.latestVersion)
                    ?: "包含最新功能改進與問題修復，歡迎下載安裝更新。"
                chosen.copy(releaseNotes = notes)
            } else {
                chosen
            }

            UpdateCheckResult.UpdateAvailable(enriched)
        }
    }

    suspend fun downloadUpdate(
        info: AppUpdateInfo,
        targetDir: File,
        githubToken: String = "",
        onProgress: (downloadedBytes: Long, totalBytes: Long, stageLabel: String) -> Unit = { _, _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        val safeFileName = sanitizeFileName(info.fileName.ifBlank { "TypeHush-v${info.latestVersion}.apk" })
        if (!targetDir.exists()) targetDir.mkdirs()

        // Remove stale downloaded files to keep cache tidy
        targetDir.listFiles()?.forEach { old ->
            if (old.isFile) runCatching { old.delete() }
        }

        val finalApkFile = File(targetDir, safeFileName)
        val partFile = File(targetDir, "$safeFileName.part")
        val zipPartFile = File(targetDir, "artifact-${info.latestVersion}.zip.part")

        try {
            when (info.sourceType) {
                UpdateSourceType.OTA_BRANCH,
                UpdateSourceType.GITHUB_RELEASE -> {
                    val req = Request.Builder()
                        .url(info.downloadUrl)
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "application/octet-stream")
                        .header("Cache-Control", "no-cache")
                        .get()
                        .build()

                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            throw IOException("下載 APK 失敗（HTTP ${resp.code}）")
                        }
                        val body = resp.body ?: throw IOException("伺服器未回傳檔案內容")
                        streamBodyToFile(
                            body = body,
                            fallbackTotalBytes = info.fileSizeBytes,
                            destination = partFile,
                            stageLabel = "正在下載更新檔…",
                            onProgress = onProgress
                        )
                    }
                    verifyApkArchiveHeader(partFile)
                    if (!info.sha256.isNullOrBlank()) {
                        onProgress(partFile.length(), partFile.length(), "正在校驗安裝包完整性…")
                        verifyFileSha256(partFile, info.sha256)
                    }
                    moveReplacing(partFile, finalApkFile)
                    Result.success(finalApkFile)
                }

                UpdateSourceType.GITHUB_ACTIONS_ARTIFACT -> {
                    val cleanToken = sanitizeToken(githubToken)
                    if (cleanToken.isBlank()) {
                        throw IllegalStateException("GitHub Actions 建置產物需要設定 GitHub Token 才能於 App 內直接下載")
                    }

                    val initialReq = Request.Builder()
                        .url(info.downloadUrl)
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "application/vnd.github+json")
                        .header("Authorization", "Bearer $cleanToken")
                        .get()
                        .build()

                    // GitHub artifact download API responds with 302 -> pre-signed Azure Blob URL.
                    // Handle the redirect hop explicitly so the GitHub Bearer token is NEVER forwarded.
                    noRedirectClient.newCall(initialReq).execute().use { firstResp ->
                        when {
                            firstResp.code in listOf(301, 302, 303, 307, 308) -> {
                                val location = firstResp.header("Location")
                                    ?: throw IOException("GitHub 未提供有效的下載跳轉網址")
                                val blobReq = Request.Builder()
                                    .url(location)
                                    .header("User-Agent", USER_AGENT)
                                    .get()
                                    .build()
                                client.newCall(blobReq).execute().use { blobResp ->
                                    if (!blobResp.isSuccessful) {
                                        throw IOException("下載建置壓縮包失敗（HTTP ${blobResp.code}）")
                                    }
                                    val body = blobResp.body ?: throw IOException("伺服器未回傳壓縮包內容")
                                    streamBodyToFile(
                                        body = body,
                                        fallbackTotalBytes = info.fileSizeBytes,
                                        destination = zipPartFile,
                                        stageLabel = "正在下載更新壓縮包…",
                                        onProgress = onProgress
                                    )
                                }
                            }

                            firstResp.isSuccessful -> {
                                val body = firstResp.body ?: throw IOException("伺服器未回傳壓縮包內容")
                                streamBodyToFile(
                                    body = body,
                                    fallbackTotalBytes = info.fileSizeBytes,
                                    destination = zipPartFile,
                                    stageLabel = "正在下載更新壓縮包…",
                                    onProgress = onProgress
                                )
                            }

                            firstResp.code == 401 -> throw IOException("GitHub Token 驗證失敗（HTTP 401），請確認 Token 是否有效或已過期")
                            firstResp.code == 403 -> throw IOException("GitHub Token 權限不足（HTTP 403），請確認具備 public_repo 或 actions:read 權限")
                            firstResp.code == 410 -> throw IOException("此建置產物已過期（HTTP 410），請重新檢查最新版本")
                            else -> throw IOException("請求建置產物失敗（HTTP ${firstResp.code}）")
                        }
                    }

                    currentCoroutineContext().ensureActive()
                    onProgress(zipPartFile.length(), zipPartFile.length(), "正在解壓安裝包…")
                    extractFirstApkFromZip(zipPartFile, partFile)
                    verifyApkArchiveHeader(partFile)
                    moveReplacing(partFile, finalApkFile)
                    runCatching { zipPartFile.delete() }
                    Result.success(finalApkFile)
                }
            }
        } catch (ce: CancellationException) {
            runCatching { partFile.delete() }
            runCatching { zipPartFile.delete() }
            throw ce
        } catch (e: Exception) {
            runCatching { partFile.delete() }
            runCatching { zipPartFile.delete() }
            Result.failure(e)
        }
    }

    private fun fetchOtaBranchCandidate(currentVersion: String): AppUpdateInfo? {
        val url = "${rawBaseUrl.trimEnd('/')}/$owner/$repo/$otaBranch/latest.json"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .header("Cache-Control", "no-cache")
            .get()
            .build()

        client.newCall(req).execute().use { resp ->
            if (resp.code == 404) return null // ota-latest branch not published yet
            if (!resp.isSuccessful) {
                throw IOException("讀取 OTA 版本資訊失敗（HTTP ${resp.code}）")
            }
            val bodyStr = resp.body?.string().orEmpty()
            val root = json.parseToJsonElement(bodyStr).jsonObject

            val versionRaw = root["versionName"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val parsedVersion = parseSemVer(versionRaw) ?: return null
            val fileName = root["fileName"]?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.isNotBlank() }
                ?: "TypeHush-v${parsedVersion.normalized}.apk"
            val apkUrl = root["apkUrl"]?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.isNotBlank() }
                ?: "${rawBaseUrl.trimEnd('/')}/$owner/$repo/$otaBranch/$fileName"
            val sizeBytes = root["sizeBytes"]?.jsonPrimitive?.longOrNull ?: -1L
            val sha256 = root["sha256"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
            val publishedAt = root["publishedAt"]?.jsonPrimitive?.contentOrNull
            val releaseNotes = root["releaseNotes"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()

            return AppUpdateInfo(
                latestVersion = parsedVersion.normalized,
                currentVersion = currentVersion,
                sourceType = UpdateSourceType.OTA_BRANCH,
                releaseNotes = releaseNotes,
                downloadUrl = apkUrl,
                fileName = fileName,
                fileSizeBytes = sizeBytes,
                sha256 = sha256,
                requiresAuthToken = false,
                webFallbackUrl = "${webBaseUrl.trimEnd('/')}/$owner/$repo/tree/$otaBranch",
                publishedAt = publishedAt
            )
        }
    }

    private fun fetchLatestReleaseCandidate(
        currentVersion: String,
        token: String
    ): AppUpdateInfo? {
        val url = "${apiBaseUrl.trimEnd('/')}/repos/$owner/$repo/releases/latest"
        val req = buildGitHubApiRequest(url, token)

        client.newCall(req).execute().use { resp ->
            if (resp.code == 404) return null // Repository has no published releases yet
            checkGitHubApiStatus(resp.code, resp.header("X-RateLimit-Remaining"), token.isNotBlank())
            val bodyStr = resp.body?.string().orEmpty()
            val root = json.parseToJsonElement(bodyStr).jsonObject

            val tagName = root["tag_name"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val parsedVersion = parseSemVer(tagName) ?: return null
            val assets = root["assets"]?.jsonArray ?: return null
            val apkAsset = assets
                .map { it.jsonObject }
                .firstOrNull { asset ->
                    val name = asset["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    name.endsWith(".apk", ignoreCase = true)
                } ?: return null

            val downloadUrl = apkAsset["browser_download_url"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (downloadUrl.isBlank()) return null

            val assetName = apkAsset["name"]?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.isNotBlank() }
                ?: "TypeHush-v${parsedVersion.normalized}.apk"
            val size = apkAsset["size"]?.jsonPrimitive?.longOrNull ?: -1L
            val htmlUrl = root["html_url"]?.jsonPrimitive?.contentOrNull
                ?: "${webBaseUrl.trimEnd('/')}/$owner/$repo/releases/latest"
            val body = root["body"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
            val publishedAt = root["published_at"]?.jsonPrimitive?.contentOrNull

            return AppUpdateInfo(
                latestVersion = parsedVersion.normalized,
                currentVersion = currentVersion,
                sourceType = UpdateSourceType.GITHUB_RELEASE,
                releaseNotes = body,
                downloadUrl = downloadUrl,
                fileName = assetName,
                fileSizeBytes = size,
                requiresAuthToken = false,
                webFallbackUrl = htmlUrl,
                publishedAt = publishedAt
            )
        }
    }

    private fun fetchLatestArtifactCandidate(
        currentVersion: String,
        token: String
    ): AppUpdateInfo? {
        val url = "${apiBaseUrl.trimEnd('/')}/repos/$owner/$repo/actions/artifacts?per_page=30"
        val req = buildGitHubApiRequest(url, token)

        client.newCall(req).execute().use { resp ->
            if (resp.code == 404) return null
            checkGitHubApiStatus(resp.code, resp.header("X-RateLimit-Remaining"), token.isNotBlank())
            val bodyStr = resp.body?.string().orEmpty()
            val root = json.parseToJsonElement(bodyStr).jsonObject
            val artifacts = root["artifacts"]?.jsonArray ?: return null

            data class RankedArtifact(
                val semVer: SemVer,
                val createdAt: String,
                val id: Long,
                val info: AppUpdateInfo
            )

            val ranked = artifacts.mapNotNull { elem ->
                val obj = elem.jsonObject
                val expired = obj["expired"]?.jsonPrimitive?.booleanOrNull ?: false
                if (expired) return@mapNotNull null

                val name = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val match = ARTIFACT_NAME_REGEX.matchEntire(name) ?: return@mapNotNull null
                val verStr = match.groupValues[1]
                val semVer = parseSemVer(verStr) ?: return@mapNotNull null

                val downloadUrl = obj["archive_download_url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (downloadUrl.isBlank()) return@mapNotNull null

                val sizeBytes = obj["size_in_bytes"]?.jsonPrimitive?.longOrNull ?: -1L
                val id = obj["id"]?.jsonPrimitive?.longOrNull ?: 0L
                val createdAt = obj["created_at"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val runId = obj["workflow_run"]?.jsonObject?.get("id")?.jsonPrimitive?.longOrNull
                val webUrl = if (runId != null) {
                    "${webBaseUrl.trimEnd('/')}/$owner/$repo/actions/runs/$runId"
                } else {
                    "${webBaseUrl.trimEnd('/')}/$owner/$repo/actions"
                }

                RankedArtifact(
                    semVer = semVer,
                    createdAt = createdAt,
                    id = id,
                    info = AppUpdateInfo(
                        latestVersion = semVer.normalized,
                        currentVersion = currentVersion,
                        sourceType = UpdateSourceType.GITHUB_ACTIONS_ARTIFACT,
                        releaseNotes = "",
                        downloadUrl = downloadUrl,
                        fileName = "TypeHush-v${semVer.normalized}.apk",
                        fileSizeBytes = sizeBytes,
                        requiresAuthToken = true,
                        webFallbackUrl = webUrl,
                        publishedAt = createdAt.ifBlank { null }
                    )
                )
            }

            return ranked
                .maxWithOrNull(
                    compareBy<RankedArtifact> { it.semVer }
                        .thenBy { it.createdAt }
                        .thenBy { it.id }
                )
                ?.info
        }
    }

    private fun fetchChangelogSection(version: String): String? {
        val url = "${rawBaseUrl.trimEnd('/')}/$owner/$repo/main/CHANGELOG.md"
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val md = resp.body?.string().orEmpty()
                extractChangelogForVersion(md, version)
            }
        }.getOrNull()
    }

    private fun buildGitHubApiRequest(url: String, token: String): Request {
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", USER_AGENT)
            .get()
        if (token.isNotBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        return builder.build()
    }

    private fun checkGitHubApiStatus(code: Int, rateLimitRemaining: String?, hasToken: Boolean) {
        when {
            code in 200..299 -> return
            code == 401 -> throw IOException(
                if (hasToken) "GitHub Token 無效或已過期（HTTP 401），請於設定中檢查或清除 Token"
                else "GitHub 驗證失敗（HTTP 401）"
            )
            code == 403 && rateLimitRemaining == "0" -> throw IOException(
                "GitHub API 請求次數已達上限，請稍後再試或於設定中填入 GitHub Token"
            )
            code == 403 -> throw IOException("GitHub API 拒絕存取（HTTP 403）")
            else -> throw IOException("檢查 GitHub 更新失敗（HTTP $code）")
        }
    }

    private suspend fun streamBodyToFile(
        body: ResponseBody,
        fallbackTotalBytes: Long,
        destination: File,
        stageLabel: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long, stageLabel: String) -> Unit
    ) {
        val contentLength = body.contentLength()
        val total = when {
            contentLength > 0L -> contentLength
            fallbackTotalBytes > 0L -> fallbackTotalBytes
            else -> -1L
        }

        var downloaded = 0L
        var lastEmitTime = 0L
        val buffer = ByteArray(16 * 1024)

        onProgress(0L, total, stageLabel)
        body.byteStream().use { input ->
            FileOutputStream(destination).use { output ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer)
                    if (read == -1) break
                    output.write(buffer, 0, read)
                    downloaded += read
                    val now = System.currentTimeMillis()
                    if (now - lastEmitTime >= 80L || (total > 0L && downloaded >= total)) {
                        lastEmitTime = now
                        onProgress(downloaded, total, stageLabel)
                    }
                }
                output.flush()
            }
        }
        onProgress(downloaded, if (total > 0L) total else downloaded, stageLabel)
    }

    private suspend fun extractFirstApkFromZip(zipFile: File, targetApkFile: File) {
        var foundApk = false
        ZipInputStream(FileInputStream(zipFile)).use { zis ->
            val buffer = ByteArray(16 * 1024)
            var entry = zis.nextEntry
            while (entry != null) {
                currentCoroutineContext().ensureActive()
                val entryName = entry.name
                if (!entry.isDirectory && entryName.endsWith(".apk", ignoreCase = true) && !entryName.contains("..")) {
                    FileOutputStream(targetApkFile).use { out ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = zis.read(buffer)
                            if (read == -1) break
                            out.write(buffer, 0, read)
                        }
                        out.flush()
                    }
                    foundApk = true
                    zis.closeEntry()
                    break
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        if (!foundApk) {
            throw IOException("壓縮包內找不到可用的 .apk 安裝檔")
        }
    }

    private fun verifyApkArchiveHeader(file: File) {
        if (!file.exists() || file.length() < 4L) {
            throw IOException("下載的安裝檔不完整或大小異常")
        }
        val header = ByteArray(4)
        FileInputStream(file).use { input ->
            val read = input.read(header)
            if (read < 4 ||
                header[0] != 0x50.toByte() ||
                header[1] != 0x4B.toByte() ||
                header[2] != 0x03.toByte() ||
                header[3] != 0x04.toByte()
            ) {
                throw IOException("下載的檔案格式無效，並非有效的 APK 安裝包")
            }
        }
    }

    private fun verifyFileSha256(file: File, expectedHex: String) {
        val normalizedExpected = expectedHex.trim().lowercase()
        if (normalizedExpected.isEmpty()) return
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        val actualHex = digest.digest().joinToString("") { "%02x".format(it) }
        if (actualHex != normalizedExpected) {
            throw IOException("下載的安裝包 SHA-256 校驗失敗，檔案可能不完整，請重試下載")
        }
    }

    private fun moveReplacing(source: File, target: File) {
        if (target.exists()) target.delete()
        if (!source.renameTo(target)) {
            source.copyTo(target, overwrite = true)
            source.delete()
        }
    }

    private fun chooseBestCandidate(
        otaBranch: AppUpdateInfo?,
        release: AppUpdateInfo?,
        artifact: AppUpdateInfo?
    ): AppUpdateInfo? {
        val candidates = listOfNotNull(otaBranch, release, artifact)
        if (candidates.isEmpty()) return null

        // Higher SemVer always wins; on ties prefer zero-auth direct channels (OTA_BRANCH / GITHUB_RELEASE)
        return candidates.maxWithOrNull(
            compareBy<AppUpdateInfo> { parseSemVer(it.latestVersion) ?: SemVer(0, 0, 0) }
                .thenBy {
                    when (it.sourceType) {
                        UpdateSourceType.OTA_BRANCH -> 3
                        UpdateSourceType.GITHUB_RELEASE -> 2
                        UpdateSourceType.GITHUB_ACTIONS_ARTIFACT -> 1
                    }
                }
        )
    }

    companion object {
        const val DEFAULT_OWNER = "ArimaniZeon"
        const val DEFAULT_REPO = "TypeHush"
        const val DEFAULT_OTA_BRANCH = "ota-latest"
        const val DEFAULT_API_BASE_URL = "https://api.github.com"
        const val DEFAULT_RAW_BASE_URL = "https://raw.githubusercontent.com"
        const val DEFAULT_WEB_BASE_URL = "https://github.com"
        private const val USER_AGENT = "TypeHush-Android-OTA"

        private val ARTIFACT_NAME_REGEX =
            Regex("""^TypeHush-v([0-9]+\.[0-9]+\.[0-9]+(?:-[0-9A-Za-z.-]+)?)-apk$""", RegexOption.IGNORE_CASE)

        private val SEMVER_REGEX =
            Regex("""^[vV]?([0-9]+)\.([0-9]+)\.([0-9]+)(?:-([0-9A-Za-z.-]+))?(?:\+[0-9A-Za-z.-]+)?$""")

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        fun normalizeVersion(raw: String): String =
            raw.trim().removePrefix("v").removePrefix("V")

        fun sanitizeToken(raw: String): String =
            raw.trim { it <= ' ' || it == '\u00A0' || it == '\u200B' || it == '\uFEFF' }

        fun sanitizeFileName(raw: String): String {
            val clean = raw.substringAfterLast('/').substringAfterLast('\\')
                .replace(Regex("""[^0-9A-Za-z._-]"""), "_")
            return if (clean.endsWith(".apk", ignoreCase = true)) clean else "$clean.apk"
        }

        fun parseSemVer(raw: String): SemVer? {
            val match = SEMVER_REGEX.matchEntire(raw.trim()) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: return null
            val patch = match.groupValues[3].toIntOrNull() ?: return null
            val preRelease = match.groupValues[4].takeIf { it.isNotEmpty() }
            return SemVer(major, minor, patch, preRelease)
        }

        fun isNewerVersion(candidate: String, current: String): Boolean {
            val candVer = parseSemVer(candidate) ?: return false
            val curVer = parseSemVer(current) ?: return false
            return candVer > curVer
        }

        fun extractChangelogForVersion(markdown: String, version: String): String? {
            val cleanVer = normalizeVersion(version)
            if (cleanVer.isBlank() || markdown.isBlank()) return null

            val headingRegex = Regex(
                """^##\s+\[?v?${Regex.escape(cleanVer)}\]?(?:\s|$|-)""",
                RegexOption.IGNORE_CASE
            )
            val lines = markdown.lines()
            val startIdx = lines.indexOfFirst { headingRegex.containsMatchIn(it.trim()) }
            if (startIdx == -1) return null

            val collected = mutableListOf<String>()
            for (i in (startIdx + 1) until lines.size) {
                val trimmed = lines[i].trim()
                if (trimmed.startsWith("## ") || trimmed == "---") break
                collected += lines[i]
            }
            return collected.joinToString("\n").trim().takeIf { it.isNotBlank() }
        }
    }
}

data class SemVer(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: String? = null
) : Comparable<SemVer> {

    val normalized: String
        get() = buildString {
            append("$major.$minor.$patch")
            if (!preRelease.isNullOrBlank()) {
                append("-$preRelease")
            }
        }

    override fun compareTo(other: SemVer): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)

        // Stable release > pre-release (e.g., 1.0.0 > 1.0.0-beta.1)
        if (preRelease == null && other.preRelease == null) return 0
        if (preRelease == null) return 1
        if (other.preRelease == null) return -1

        val aParts = preRelease.split('.')
        val bParts = other.preRelease.split('.')
        val len = maxOf(aParts.size, bParts.size)
        for (i in 0 until len) {
            val a = aParts.getOrNull(i) ?: return -1
            val b = bParts.getOrNull(i) ?: return 1
            val aInt = a.toIntOrNull()
            val bInt = b.toIntOrNull()
            val cmp = when {
                aInt != null && bInt != null -> aInt.compareTo(bInt)
                aInt != null -> -1
                bInt != null -> 1
                else -> a.compareTo(b)
            }
            if (cmp != 0) return cmp
        }
        return 0
    }
}
