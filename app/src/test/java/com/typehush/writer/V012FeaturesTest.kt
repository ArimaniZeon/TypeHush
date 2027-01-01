package com.typehush.writer

import com.typehush.writer.data.cloud.DropboxCloudBackend
import com.typehush.writer.data.cloud.GitHubCloudBackend
import com.typehush.writer.data.cloud.GoogleDriveCloudBackend
import com.typehush.writer.data.cloud.OneDriveCloudBackend
import com.typehush.writer.data.cloud.UnifiedCloudSyncEngine
import com.typehush.writer.data.model.AppLanguage
import com.typehush.writer.data.model.AppSettings
import com.typehush.writer.data.model.CloudSyncConfig
import com.typehush.writer.data.model.CloudSyncProviderType
import com.typehush.writer.data.model.EditorFontFamily
import com.typehush.writer.data.model.EditorSettings
import com.typehush.writer.data.model.WebDavConfig
import com.typehush.writer.data.storage.LocalNovelRepository
import com.typehush.writer.domain.CandidatePaginationState
import com.typehush.writer.ui.i18n.AppStrings
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Base64
import java.util.Locale

class V012FeaturesTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun `language resolution defaults to English and maps zh-Hant ja ko properly`() {
        assertEquals(
            AppLanguage.ENGLISH,
            AppStrings.resolveLanguage(AppLanguage.SYSTEM, Locale.US)
        )
        assertEquals(
            AppLanguage.ENGLISH,
            AppStrings.resolveLanguage(AppLanguage.SYSTEM, Locale.FRANCE)
        )
        assertEquals(
            AppLanguage.ENGLISH,
            AppStrings.resolveLanguage(AppLanguage.SYSTEM, Locale.GERMANY)
        )
        assertEquals(
            AppLanguage.TRADITIONAL_CHINESE,
            AppStrings.resolveLanguage(AppLanguage.SYSTEM, Locale.TAIWAN)
        )
        assertEquals(
            AppLanguage.TRADITIONAL_CHINESE,
            AppStrings.resolveLanguage(AppLanguage.SYSTEM, Locale("zh", "HK"))
        )
        assertEquals(
            AppLanguage.JAPANESE,
            AppStrings.resolveLanguage(AppLanguage.SYSTEM, Locale.JAPAN)
        )
        assertEquals(
            AppLanguage.KOREAN,
            AppStrings.resolveLanguage(AppLanguage.SYSTEM, Locale.KOREA)
        )
        // Explicit user override takes precedence over device locale
        assertEquals(
            AppLanguage.JAPANESE,
            AppStrings.resolveLanguage(AppLanguage.JAPANESE, Locale.US)
        )
    }

    @Test
    fun `all 4 locales provide localized labels for all 6 font families`() {
        val locales = listOf(
            AppLanguage.ENGLISH,
            AppLanguage.TRADITIONAL_CHINESE,
            AppLanguage.JAPANESE,
            AppLanguage.KOREAN
        )
        assertEquals(6, EditorFontFamily.entries.size)
        assertTrue(EditorFontFamily.entries.contains(EditorFontFamily.TYPEWRITER))
        assertTrue(EditorFontFamily.entries.contains(EditorFontFamily.GOOGLE_OPEN))
        assertTrue(EditorFontFamily.entries.contains(EditorFontFamily.MACOS_SYSTEM))

        for (lang in locales) {
            val strings = AppStrings.forLanguage(lang)
            for (font in EditorFontFamily.entries) {
                assertTrue(
                    "Font ${font.name} label blank for $lang",
                    strings.fontName(font).isNotBlank()
                )
            }
        }
    }

    @Test
    fun `auto indent is disabled by default and createChapter adds no CJK full-width spaces`() = runBlocking {
        assertFalse(EditorSettings().autoIndentOnNewLine)

        val tempDir = Files.createTempDirectory("typehush_v012_chapter").toFile()
        try {
            val repo = LocalNovelRepository(tempDir)
            val path = repo.createChapter(folderRelativePath = null, title = "Chapter 1")
            val content = repo.readFile(path)
            assertFalse("Must not force full-width spaces", content.contains("\u3000\u3000"))
            assertTrue(content.startsWith("# Chapter 1"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `cursor positions persist in JSON and legacy settings migrate seamlessly`() {
        val original = AppSettings(
            language = AppLanguage.KOREAN,
            lastOpenedFilePath = "book/ch2.md",
            fileCursorPositions = mapOf("book/ch1.md" to 42, "book/ch2.md" to 128),
            editor = EditorSettings(
                fontFamily = EditorFontFamily.TYPEWRITER,
                fontSizeSp = 30f
            ),
            cloudSync = CloudSyncConfig(
                provider = CloudSyncProviderType.GITHUB,
                enabled = true,
                remoteRootPath = "/novels",
                githubRepository = "writer/stories",
                githubBranch = "main",
                githubToken = "ghp_test"
            )
        )
        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<AppSettings>(encoded)
        assertEquals(AppLanguage.KOREAN, decoded.language)
        assertEquals("book/ch2.md", decoded.lastOpenedFilePath)
        assertEquals(42, decoded.fileCursorPositions["book/ch1.md"])
        assertEquals(128, decoded.fileCursorPositions["book/ch2.md"])
        assertEquals(30f, decoded.editor.fontSizeSp, 0.01f)
        assertEquals(EditorFontFamily.TYPEWRITER, decoded.editor.fontFamily)
        assertEquals(CloudSyncProviderType.GITHUB, decoded.effectiveCloudSync.provider)

        // Legacy v0.11 JSON without language/cloudSync/fileCursorPositions
        val legacyJson = """{"webDav":{"enabled":true,"serverUrl":"https://dav.example.com","remoteRootPath":"/MyNovel","syncSpecificFolderOnly":true}}"""
        val legacyDecoded = json.decodeFromString<AppSettings>(legacyJson)
        assertEquals(AppLanguage.SYSTEM, legacyDecoded.language)
        assertTrue(legacyDecoded.fileCursorPositions.isEmpty())
        assertTrue(legacyDecoded.effectiveCloudSync.enabled)
        assertEquals(CloudSyncProviderType.WEBDAV, legacyDecoded.effectiveCloudSync.provider)
        assertEquals("/MyNovel", legacyDecoded.effectiveCloudSync.remoteRootPath)
    }

    @Test
    fun `markdown picker contains universal markdown items without CJK punctuation`() {
        val items = CandidatePaginationState.MARKDOWN_FORMAT_ITEMS
        assertEquals(18, items.size)
        val forbiddenPunctuation = listOf("「", "」", "『", "』", "……", "——", "，", "。", "、")
        for (item in items) {
            for (punct in forbiddenPunctuation) {
                assertFalse(
                    "Markdown picker item '$item' should not contain '$punct'",
                    item.contains(punct)
                )
            }
        }
        val state = CandidatePaginationState(candidates = items, pageSize = 9)
        assertEquals(2, state.totalPages)
        assertEquals(9, state.visibleCandidates.size)
        assertEquals(9, state.nextPage().visibleCandidates.size)
    }

    @Test
    fun `unified sync engine enforces specific folder protection across all providers`() {
        val tempDir = Files.createTempDirectory("typehush_v012_scope").toFile()
        try {
            val engine = UnifiedCloudSyncEngine(LocalNovelRepository(tempDir))
            val providers = listOf(
                CloudSyncConfig(
                    provider = CloudSyncProviderType.GOOGLE_DRIVE,
                    enabled = true,
                    syncSpecificFolderOnly = true,
                    remoteRootPath = "",
                    googleDriveAccessToken = "token"
                ),
                CloudSyncConfig(
                    provider = CloudSyncProviderType.ONEDRIVE,
                    enabled = true,
                    syncSpecificFolderOnly = true,
                    remoteRootPath = "/",
                    oneDriveAccessToken = "token"
                ),
                CloudSyncConfig(
                    provider = CloudSyncProviderType.DROPBOX,
                    enabled = true,
                    syncSpecificFolderOnly = true,
                    remoteRootPath = "",
                    dropboxAccessToken = "token"
                ),
                CloudSyncConfig(
                    provider = CloudSyncProviderType.GITHUB,
                    enabled = true,
                    syncSpecificFolderOnly = true,
                    remoteRootPath = "",
                    githubRepository = "owner/repo",
                    githubToken = "ghp_token"
                )
            )
            for (cfg in providers) {
                val err = engine.validateSyncScope(cfg, WebDavConfig())
                assertNotNull("Provider ${cfg.provider} must reject empty target folder", err)
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `github backend tests connection, lists folders, and syncs specific folder`() = runBlocking {
        val server = MockWebServer()
        val remoteBody = "# Remote Chapter\n\nSynced from GitHub."
        val remoteBase64 = Base64.getEncoder().encodeToString(remoteBody.toByteArray(Charsets.UTF_8))
        val uploadedPaths = mutableListOf<String>()

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    request.method == "GET" && path == "/repos/author/my-novel" ->
                        MockResponse().setResponseCode(200).setBody("""{"full_name":"author/my-novel"}""")

                    request.method == "GET" && path.startsWith("/repos/author/my-novel/contents?") ->
                        MockResponse().setResponseCode(200).setBody(
                            """[{"type":"dir","name":"Manuscript","path":"Manuscript"},{"type":"file","name":"README.md","path":"README.md"}]"""
                        )

                    request.method == "GET" && path.startsWith("/repos/author/my-novel/contents/Manuscript?") ->
                        MockResponse().setResponseCode(200).setBody(
                            """[{"type":"file","name":"remote.md","path":"Manuscript/remote.md","sha":"sha-remote-1"}]"""
                        )

                    request.method == "GET" && path.startsWith("/repos/author/my-novel/contents/Manuscript/remote.md") ->
                        MockResponse().setResponseCode(200).setBody(
                            """{"type":"file","name":"remote.md","sha":"sha-remote-1","content":"$remoteBase64"}"""
                        )

                    request.method == "GET" && path.startsWith("/repos/author/my-novel/contents/Manuscript/local.md") ->
                        MockResponse().setResponseCode(404)

                    request.method == "PUT" && path.startsWith("/repos/author/my-novel/contents/Manuscript/local.md") -> {
                        uploadedPaths.add(path)
                        MockResponse().setResponseCode(201).setBody("""{"content":{"sha":"sha-local-1"}}""")
                    }

                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()

        val tempDir = Files.createTempDirectory("typehush_v012_gh").toFile()
        try {
            val baseUrl = server.url("").toString().trimEnd('/')
            val repo = LocalNovelRepository(tempDir)
            repo.writeFile("local.md", "# Local Draft\n\nHello GitHub!")

            val backend = GitHubCloudBackend(OkHttpClient(), apiBaseUrl = baseUrl)
            val engine = UnifiedCloudSyncEngine(localRepo = repo, gitHubBackend = backend)
            val config = CloudSyncConfig(
                provider = CloudSyncProviderType.GITHUB,
                enabled = true,
                remoteRootPath = "/Manuscript",
                syncSpecificFolderOnly = true,
                githubRepository = "author/my-novel",
                githubBranch = "main",
                githubToken = "ghp_secret"
            )

            val conn = engine.testConnection(config, WebDavConfig())
            assertTrue(conn.isSuccess)
            assertTrue(conn.getOrThrow().contains("author/my-novel"))

            val folders = engine.listFolders(config, WebDavConfig(), "/").getOrThrow()
            assertEquals(listOf("Manuscript"), folders)

            val summary = engine.syncAll(config, WebDavConfig())
            assertTrue("Expected no sync errors, got: ${summary.errors}", summary.errors.isEmpty())
            assertEquals(1, summary.uploadedCount)
            assertEquals(1, summary.downloadedCount)
            assertEquals(remoteBody, repo.readFile("remote.md"))
            assertEquals(1, uploadedPaths.size)
            assertTrue(uploadedPaths.first().contains("/Manuscript/local.md"))
        } finally {
            server.shutdown()
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `dropbox, onedrive, and google drive backends connect and list scoped folders`() = runBlocking {
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    // Dropbox
                    path == "/2/users/get_current_account" ->
                        MockResponse().setResponseCode(200).setBody("""{"name":{"display_name":"Novel Writer"}}""")
                    path == "/2/files/list_folder" ->
                        MockResponse().setResponseCode(200).setBody(
                            """{"entries":[{".tag":"folder","name":"Novels","path_display":"/Novels"},{".tag":"file","name":"ch1.md","path_display":"/Novels/ch1.md","rev":"rev1","server_modified":"2027-01-01T00:00:00Z"}]}"""
                        )
                    // OneDrive
                    path == "/me/drive" ->
                        MockResponse().setResponseCode(200).setBody("""{"driveType":"personal"}""")
                    path == "/me/drive/root/children" ->
                        MockResponse().setResponseCode(200).setBody(
                            """{"value":[{"name":"Books","folder":{}},{"name":"notes.txt"}]}"""
                        )
                    path.startsWith("/me/drive/root:/Books/ch1.md:/content") ->
                        MockResponse().setResponseCode(200).setBody("""{"eTag":"etag-od-1","lastModifiedDateTime":"2027-01-01T00:00:00Z"}""")
                    // Google Drive
                    path.startsWith("/drive/v3/about") ->
                        MockResponse().setResponseCode(200).setBody("""{"user":{"emailAddress":"writer@example.com"}}""")
                    path.startsWith("/drive/v3/files") ->
                        MockResponse().setResponseCode(200).setBody("""{"files":[{"id":"fld_1","name":"TypeHush"}]}""")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()

        try {
            val baseUrl = server.url("").toString().trimEnd('/')
            val client = OkHttpClient()

            // Dropbox
            val dropbox = DropboxCloudBackend(client, apiBaseUrl = baseUrl, contentBaseUrl = baseUrl)
            val dbxCfg = CloudSyncConfig(
                provider = CloudSyncProviderType.DROPBOX,
                enabled = true,
                remoteRootPath = "/Novels",
                dropboxAccessToken = "sl.test"
            )
            assertTrue(dropbox.testConnection(dbxCfg, WebDavConfig()).getOrThrow().contains("Novel Writer"))
            assertEquals(listOf("Novels"), dropbox.listFoldersAtPath(dbxCfg, WebDavConfig(), "/").getOrThrow())
            val dbxFiles = dropbox.listAllFilesRecursively(dbxCfg, WebDavConfig())
            assertEquals(1, dbxFiles.size)
            assertEquals("ch1.md", dbxFiles.first().relativePath)

            // OneDrive
            val oneDrive = OneDriveCloudBackend(client, graphBaseUrl = baseUrl)
            val odCfg = CloudSyncConfig(
                provider = CloudSyncProviderType.ONEDRIVE,
                enabled = true,
                remoteRootPath = "/Books",
                oneDriveAccessToken = "od.test"
            )
            assertTrue(oneDrive.testConnection(odCfg, WebDavConfig()).getOrThrow().contains("personal"))
            assertEquals(listOf("Books"), oneDrive.listFoldersAtPath(odCfg, WebDavConfig(), "/").getOrThrow())
            val odReceipt = oneDrive.uploadFile(odCfg, WebDavConfig(), "ch1.md", "# Chapter 1")
            assertEquals("etag-od-1", odReceipt.etag)

            // Google Drive
            val gdrive = GoogleDriveCloudBackend(client, apiBaseUrl = baseUrl)
            val gdCfg = CloudSyncConfig(
                provider = CloudSyncProviderType.GOOGLE_DRIVE,
                enabled = true,
                remoteRootPath = "/TypeHush",
                googleDriveAccessToken = "ya29.test"
            )
            assertTrue(gdrive.testConnection(gdCfg, WebDavConfig()).getOrThrow().contains("writer@example.com"))
            assertEquals(listOf("TypeHush"), gdrive.listFoldersAtPath(gdCfg, WebDavConfig(), "/").getOrThrow())
        } finally {
            server.shutdown()
        }
    }
}
