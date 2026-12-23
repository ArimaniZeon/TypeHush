package com.typehush.writer

import com.typehush.writer.data.model.UpdateCheckResult
import com.typehush.writer.data.model.UpdateSourceType
import com.typehush.writer.data.update.GitHubUpdateService
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class GitHubUpdateServiceTest {

    private lateinit var server: MockWebServer
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        server = MockWebServer()
        tempDir = Files.createTempDirectory("typehush_ota_test").toFile()
    }

    @After
    fun tearDown() {
        server.shutdown()
        tempDir.deleteRecursively()
    }

    @Test
    fun semVerComparisonHandlesStandardAndPreReleaseVersions() {
        assertTrue(GitHubUpdateService.isNewerVersion("0.1.0", "0.0.2"))
        assertTrue(GitHubUpdateService.isNewerVersion("0.0.10", "0.0.2"))
        assertTrue(GitHubUpdateService.isNewerVersion("v1.0.0", "0.9.9"))
        assertTrue(GitHubUpdateService.isNewerVersion("0.1.0", "0.1.0-beta.1"))
        assertTrue(GitHubUpdateService.isNewerVersion("0.1.0-beta.2", "0.1.0-beta.1"))

        assertFalse(GitHubUpdateService.isNewerVersion("0.0.2", "0.0.2"))
        assertFalse(GitHubUpdateService.isNewerVersion("v0.0.2", "0.0.2"))
        assertFalse(GitHubUpdateService.isNewerVersion("0.0.1", "0.0.2"))
        assertFalse(GitHubUpdateService.isNewerVersion("invalid", "0.0.2"))
    }

    @Test
    fun extractsChangelogSectionForSpecificVersion() {
        val md = """
            # 更新日誌 (Changelog)
            
            ---
            
            ## [v0.1.0] - 2026-12-22
            
            ### 新增功能
            - 內建 GitHub OTA 自動更新。
            - 新增軟體更新設定頁。
            
            ---
            
            ## [v0.0.2] - 2026-12-15
            
            ### 問題修復
            - 支援直連 WebDAV 根目錄。
        """.trimIndent()

        val notes = GitHubUpdateService.extractChangelogForVersion(md, "0.1.0")
        assertTrue(notes != null && notes.contains("內建 GitHub OTA 自動更新"))
        assertFalse(notes!!.contains("支援直連 WebDAV 根目錄"))
        assertNull(GitHubUpdateService.extractChangelogForVersion(md, "9.9.9"))
    }

    @Test
    fun checkAndDownloadFromGitHubReleaseWithoutToken() = runTest {
        val fakeApkBytes = createFakeApkBytes("TypeHush-v0.2.0")
        val baseUrl = server.url("/").toString().trimEnd('/')

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when (request.path) {
                    "/repos/ArimaniZeon/TypeHush/releases/latest" -> MockResponse()
                        .setResponseCode(200)
                        .setBody(
                            """
                            {
                              "tag_name": "v0.2.0",
                              "html_url": "$baseUrl/ArimaniZeon/TypeHush/releases/tag/v0.2.0",
                              "body": "### 新功能\n- 支援雲端書架同步",
                              "published_at": "2026-12-22T10:00:00Z",
                              "assets": [
                                {
                                  "name": "TypeHush-v0.2.0.apk",
                                  "size": ${fakeApkBytes.size},
                                  "browser_download_url": "$baseUrl/download/TypeHush-v0.2.0.apk"
                                }
                              ]
                            }
                            """.trimIndent()
                        )

                    "/repos/ArimaniZeon/TypeHush/actions/artifacts?per_page=30" -> MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"artifacts": []}""")

                    "/download/TypeHush-v0.2.0.apk" -> MockResponse()
                        .setResponseCode(200)
                        .setBody(Buffer().write(fakeApkBytes))

                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val service = GitHubUpdateService(
            apiBaseUrl = baseUrl,
            rawBaseUrl = baseUrl,
            webBaseUrl = baseUrl
        )

        val check = service.checkForUpdate(currentVersion = "0.1.0").getOrThrow()
        assertTrue(check is UpdateCheckResult.UpdateAvailable)
        val info = (check as UpdateCheckResult.UpdateAvailable).info
        assertEquals("0.2.0", info.latestVersion)
        assertEquals(UpdateSourceType.GITHUB_RELEASE, info.sourceType)
        assertFalse(info.requiresAuthToken)
        assertTrue(info.releaseNotes.contains("支援雲端書架同步"))

        var lastStage = ""
        val downloaded = service.downloadUpdate(info, tempDir) { _, _, stage ->
            lastStage = stage
        }.getOrThrow()

        assertTrue(downloaded.exists())
        assertEquals("TypeHush-v0.2.0.apk", downloaded.name)
        assertEquals(fakeApkBytes.size.toLong(), downloaded.length())
        assertTrue(lastStage.isNotBlank())
    }

    @Test
    fun fallsBackToActionsArtifactExtractsApkAndDoesNotLeakTokenOnRedirect() = runTest {
        val fakeApkBytes = createFakeApkBytes("TypeHush-v0.1.1")
        val artifactZipBytes = createZipContainingApk("TypeHush-v0.1.1.apk", fakeApkBytes)
        val baseUrl = server.url("/").toString().trimEnd('/')
        var apiAuthHeader: String? = null
        var blobAuthHeader: String? = "UNSET"

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when (request.path) {
                    "/repos/ArimaniZeon/TypeHush/releases/latest" -> MockResponse().setResponseCode(404)

                    "/repos/ArimaniZeon/TypeHush/actions/artifacts?per_page=30" -> MockResponse()
                        .setResponseCode(200)
                        .setBody(
                            """
                            {
                              "artifacts": [
                                {
                                  "id": 100,
                                  "name": "TypeHush-v0.9.9-apk",
                                  "size_in_bytes": 999,
                                  "expired": true,
                                  "created_at": "2026-12-22T12:00:00Z",
                                  "archive_download_url": "$baseUrl/artifacts/100/zip",
                                  "workflow_run": { "id": 9001 }
                                },
                                {
                                  "id": 101,
                                  "name": "TypeHush-v0.1.1-apk",
                                  "size_in_bytes": ${artifactZipBytes.size},
                                  "expired": false,
                                  "created_at": "2026-12-22T11:00:00Z",
                                  "archive_download_url": "$baseUrl/artifacts/101/zip",
                                  "workflow_run": { "id": 9002 }
                                }
                              ]
                            }
                            """.trimIndent()
                        )

                    "/ArimaniZeon/TypeHush/main/CHANGELOG.md" -> MockResponse()
                        .setResponseCode(200)
                        .setBody(
                            """
                            ## [v0.1.1] - 2026-12-22
                            ### 問題修復
                            - 修正 Actions OTA 自動解壓流程。
                            """.trimIndent()
                        )

                    "/artifacts/101/zip" -> {
                        apiAuthHeader = request.getHeader("Authorization")
                        MockResponse()
                            .setResponseCode(302)
                            .addHeader("Location", "$baseUrl/blob/signed-artifact.zip")
                    }

                    "/blob/signed-artifact.zip" -> {
                        blobAuthHeader = request.getHeader("Authorization")
                        MockResponse()
                            .setResponseCode(200)
                            .setBody(Buffer().write(artifactZipBytes))
                    }

                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val service = GitHubUpdateService(
            apiBaseUrl = baseUrl,
            rawBaseUrl = baseUrl,
            webBaseUrl = baseUrl
        )

        val check = service.checkForUpdate(currentVersion = "0.1.0", githubToken = "ghp_test123").getOrThrow()
        assertTrue(check is UpdateCheckResult.UpdateAvailable)
        val info = (check as UpdateCheckResult.UpdateAvailable).info
        assertEquals("0.1.1", info.latestVersion)
        assertEquals(UpdateSourceType.GITHUB_ACTIONS_ARTIFACT, info.sourceType)
        assertTrue(info.requiresAuthToken)
        assertEquals("$baseUrl/ArimaniZeon/TypeHush/actions/runs/9002", info.webFallbackUrl)
        assertTrue(info.releaseNotes.contains("修正 Actions OTA 自動解壓流程"))

        // Without token should fail cleanly before network download
        val missingTokenResult = service.downloadUpdate(info, tempDir, githubToken = "")
        assertTrue(missingTokenResult.isFailure)

        // With token should follow 302 without forwarding Authorization header and extract APK
        val downloadedApk = service.downloadUpdate(info, tempDir, githubToken = "ghp_test123").getOrThrow()
        assertEquals("Bearer ghp_test123", apiAuthHeader)
        assertNull(blobAuthHeader)
        assertTrue(downloadedApk.exists())
        assertEquals("TypeHush-v0.1.1.apk", downloadedApk.name)
        assertEquals(fakeApkBytes.size.toLong(), downloadedApk.length())
    }

    @Test
    fun prefersReleaseWhenVersionMatchesArtifactAndReportsUpToDateWhenCurrent() = runTest {
        val baseUrl = server.url("/").toString().trimEnd('/')

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when (request.path) {
                    "/repos/ArimaniZeon/TypeHush/releases/latest" -> MockResponse()
                        .setResponseCode(200)
                        .setBody(
                            """
                            {
                              "tag_name": "v0.1.0",
                              "html_url": "$baseUrl/releases/v0.1.0",
                              "body": "正式版",
                              "assets": [
                                {
                                  "name": "TypeHush-v0.1.0.apk",
                                  "size": 1024,
                                  "browser_download_url": "$baseUrl/download/v0.1.0.apk"
                                }
                              ]
                            }
                            """.trimIndent()
                        )

                    "/repos/ArimaniZeon/TypeHush/actions/artifacts?per_page=30" -> MockResponse()
                        .setResponseCode(200)
                        .setBody(
                            """
                            {
                              "artifacts": [
                                {
                                  "id": 50,
                                  "name": "TypeHush-v0.1.0-apk",
                                  "size_in_bytes": 1024,
                                  "expired": false,
                                  "created_at": "2026-12-22T09:00:00Z",
                                  "archive_download_url": "$baseUrl/artifacts/50/zip"
                                }
                              ]
                            }
                            """.trimIndent()
                        )

                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val service = GitHubUpdateService(apiBaseUrl = baseUrl, rawBaseUrl = baseUrl, webBaseUrl = baseUrl)

        val updateFromOlder = service.checkForUpdate(currentVersion = "0.0.2").getOrThrow()
        assertTrue(updateFromOlder is UpdateCheckResult.UpdateAvailable)
        assertEquals(
            UpdateSourceType.GITHUB_RELEASE,
            (updateFromOlder as UpdateCheckResult.UpdateAvailable).info.sourceType
        )

        val upToDate = service.checkForUpdate(currentVersion = "0.1.0").getOrThrow()
        assertTrue(upToDate is UpdateCheckResult.UpToDate)
    }

    @Test
    fun checksAndDownloadsDirectlyFromOtaLatestBranchWithoutTokenAndVerifiesSha256() = runTest {
        val fakeApkBytes = createFakeApkBytes("TypeHush-v0.3.0")
        val validSha256 = sha256Hex(fakeApkBytes)
        val baseUrl = server.url("/").toString().trimEnd('/')

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when (request.path) {
                    "/ArimaniZeon/TypeHush/ota-latest/latest.json" -> MockResponse()
                        .setResponseCode(200)
                        .setBody(
                            """
                            {
                              "versionName": "0.3.0",
                              "versionCode": 6,
                              "fileName": "TypeHush-v0.3.0.apk",
                              "apkUrl": "$baseUrl/ArimaniZeon/TypeHush/ota-latest/TypeHush-v0.3.0.apk",
                              "sizeBytes": ${fakeApkBytes.size},
                              "sha256": "$validSha256",
                              "buildType": "release",
                              "publishedAt": "2026-12-23T01:00:00Z",
                              "releaseNotes": "### 新增功能\n- 免 Token 官方直連 OTA 更新"
                            }
                            """.trimIndent()
                        )

                    "/ArimaniZeon/TypeHush/ota-latest/TypeHush-v0.3.0.apk" -> MockResponse()
                        .setResponseCode(200)
                        .setBody(Buffer().write(fakeApkBytes))

                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val service = GitHubUpdateService(apiBaseUrl = baseUrl, rawBaseUrl = baseUrl, webBaseUrl = baseUrl)
        val check = service.checkForUpdate(currentVersion = "0.2.0", githubToken = "").getOrThrow()
        assertTrue(check is UpdateCheckResult.UpdateAvailable)
        val info = (check as UpdateCheckResult.UpdateAvailable).info
        assertEquals("0.3.0", info.latestVersion)
        assertEquals(UpdateSourceType.OTA_BRANCH, info.sourceType)
        assertFalse(info.requiresAuthToken)
        assertEquals(validSha256, info.sha256)

        val downloaded = service.downloadUpdate(info, tempDir, githubToken = "").getOrThrow()
        assertTrue(downloaded.exists())
        assertEquals("TypeHush-v0.3.0.apk", downloaded.name)
        assertEquals(fakeApkBytes.size.toLong(), downloaded.length())

        // Tampered checksum must be rejected cleanly
        val tampered = service.downloadUpdate(
            info = info.copy(sha256 = "0".repeat(64)),
            targetDir = tempDir,
            githubToken = ""
        )
        assertTrue(tampered.isFailure)
        assertTrue(tampered.exceptionOrNull()?.message.orEmpty().contains("SHA-256"))
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        return digest.digest(bytes).joinToString("") { "%02x".format(it) }
    }

    private fun createFakeApkBytes(marker: String): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zos.write(marker.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        return baos.toByteArray()
    }

    private fun createZipContainingApk(apkName: String, apkBytes: ByteArray): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry(apkName))
            zos.write(apkBytes)
            zos.closeEntry()
        }
        return baos.toByteArray()
    }
}
