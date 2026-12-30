package com.typehush.writer

import com.typehush.writer.data.model.ConflictResolution
import com.typehush.writer.data.model.WebDavConfig
import com.typehush.writer.data.storage.LocalNovelRepository
import com.typehush.writer.data.webdav.WebDavClient
import com.typehush.writer.data.webdav.WebDavSyncEngine
import kotlinx.coroutines.test.runTest
import okhttp3.Credentials
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.URLDecoder
import java.nio.file.Files

class WebDavAndSyncTest {

    private lateinit var tempDir: File
    private lateinit var localRepo: LocalNovelRepository
    private lateinit var server: MockWebServer
    private val remoteFiles = linkedMapOf<String, Pair<String, String>>() // path -> (content, etag)
    private var etagCounter = 1

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("typehush_test").toFile()
        localRepo = LocalNovelRepository(tempDir)
        remoteFiles.clear()
        etagCounter = 1

        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val rawPath = URLDecoder.decode(request.path.orEmpty(), "UTF-8")
                val rel = rawPath.removePrefix("/dav/Novels").trim('/')
                return when (request.method) {
                    "MKCOL" -> MockResponse().setResponseCode(201)

                    "PROPFIND" -> {
                        val depth = request.getHeader("Depth") ?: "1"
                        if (depth == "0") {
                            MockResponse().setResponseCode(207).setBody(
                                """<?xml version="1.0" encoding="utf-8"?>
                                <d:multistatus xmlns:d="DAV:">
                                  <d:response>
                                    <d:href>/dav/Novels/</d:href>
                                    <d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat>
                                  </d:response>
                                </d:multistatus>"""
                            )
                        } else {
                            val entriesXml = buildString {
                                append(
                                    """<d:response>
                                      <d:href>/dav/Novels/${if (rel.isEmpty()) "" else "$rel/"}</d:href>
                                      <d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat>
                                    </d:response>"""
                                )
                                val directFolders = mutableSetOf<String>()
                                remoteFiles.forEach { (path, pair) ->
                                    val matchesDir = if (rel.isEmpty()) true else path.startsWith("$rel/")
                                    if (!matchesDir) return@forEach
                                    val sub = if (rel.isEmpty()) path else path.removePrefix("$rel/")
                                    if (sub.contains('/')) {
                                        val childFolder = sub.substringBefore('/')
                                        val fullFolder = if (rel.isEmpty()) childFolder else "$rel/$childFolder"
                                        if (directFolders.add(fullFolder)) {
                                            append(
                                                """<d:response>
                                                  <d:href>/dav/Novels/$fullFolder/</d:href>
                                                  <d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat>
                                                </d:response>"""
                                            )
                                        }
                                    } else {
                                        append(
                                            """<d:response>
                                              <d:href>/dav/Novels/$path</d:href>
                                              <d:propstat><d:prop>
                                                <d:resourcetype/>
                                                <d:getetag>"${pair.second}"</d:getetag>
                                                <d:getcontentlength>${pair.first.toByteArray().size}</d:getcontentlength>
                                              </d:prop></d:propstat>
                                            </d:response>"""
                                        )
                                    }
                                }
                            }
                            MockResponse().setResponseCode(207).setBody(
                                """<?xml version="1.0" encoding="utf-8"?><d:multistatus xmlns:d="DAV:">$entriesXml</d:multistatus>"""
                            )
                        }
                    }

                    "GET" -> {
                        val found = remoteFiles[rel]
                        if (found != null) {
                            MockResponse()
                                .setResponseCode(200)
                                .setHeader("ETag", "\"${found.second}\"")
                                .setBody(found.first)
                        } else {
                            MockResponse().setResponseCode(404)
                        }
                    }

                    "PUT" -> {
                        val content = request.body.readUtf8()
                        val newEtag = "etag-${etagCounter++}"
                        remoteFiles[rel] = content to newEtag
                        MockResponse()
                            .setResponseCode(201)
                            .setHeader("ETag", "\"$newEtag\"")
                    }

                    "DELETE" -> {
                        remoteFiles.remove(rel)
                        MockResponse().setResponseCode(204)
                    }

                    else -> MockResponse().setResponseCode(405)
                }
            }
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
        tempDir.deleteRecursively()
    }

    private fun testConfig(): WebDavConfig = WebDavConfig(
        enabled = true,
        serverUrl = server.url("/dav").toString().trimEnd('/'),
        username = "author",
        password = "secret",
        remoteRootPath = "/Novels",
        autoSyncEnabled = true
    )

    @Test
    fun `bidirectional sync uploads local chapter and downloads remote chapter`() = runTest {
        val client = WebDavClient()
        val engine = WebDavSyncEngine(localRepo, client)

        localRepo.writeFile("新書/第一章.md", "# 第一章\n\n本地初稿。")
        remoteFiles["新書/第二章.md"] = "# 第二章\n\n雲端章節。" to "etag-remote-1"

        val summary = engine.syncAll(testConfig())

        assertTrue(summary.errors.isEmpty())
        assertTrue(summary.conflicts.isEmpty())
        assertEquals(1, summary.uploadedCount)
        assertEquals(1, summary.downloadedCount)

        assertEquals("# 第一章\n\n本地初稿。", remoteFiles["新書/第一章.md"]?.first)
        assertEquals("# 第二章\n\n雲端章節。", localRepo.readFile("新書/第二章.md"))
    }

    @Test
    fun `detects conflict when both local and remote edit same chapter and resolves keep both`() = runTest {
        val client = WebDavClient()
        val engine = WebDavSyncEngine(localRepo, client)
        val config = testConfig()

        localRepo.writeFile("仙俠/序章.md", "初始版本")
        val initialSync = engine.syncAll(config)
        assertEquals(1, initialSync.uploadedCount)

        // Mutate both sides independently
        localRepo.writeFile("仙俠/序章.md", "本地改寫的版本")
        remoteFiles["仙俠/序章.md"] = "電腦端改寫的版本" to "etag-remote-modified"

        val conflictSync = engine.syncAll(config)
        assertEquals(1, conflictSync.conflicts.size)
        val conflict = conflictSync.conflicts.first()
        assertEquals("本地改寫的版本", conflict.localContent)
        assertEquals("電腦端改寫的版本", conflict.remoteContent)

        val resolved = engine.resolveConflict(config, conflict, ConflictResolution.KEEP_BOTH)
        assertTrue(resolved.isSuccess)
        assertEquals("電腦端改寫的版本", localRepo.readFile("仙俠/序章.md"))
        val allLocal = localRepo.listAllMarkdownFiles()
        assertEquals(2, allLocal.size)
        assertTrue(allLocal.any { it.relativePath.contains("衝突副本") })
    }

    @Test
    fun `normalizes Jianguoyun server URLs to HTTPS with dav path`() {
        val client = WebDavClient()
        assertEquals("https://dav.jianguoyun.com/dav", client.normalizeServerUrl("http://dav.jianguoyun.com/dav/"))
        assertEquals("https://dav.jianguoyun.com/dav", client.normalizeServerUrl("dav.jianguoyun.com/dav"))
        assertEquals("https://dav.jianguoyun.com/dav", client.normalizeServerUrl("https://dav.jianguoyun.com"))
        assertEquals(
            "https://dav.jianguoyun.com/dav/Novels",
            client.normalizeServerUrl("https://dav.jianguoyun.com/dav/Novels/")
        )
    }

    @Test
    fun `trims credential whitespace and re-authenticates after cross-origin redirect`() = runTest {
        val expectedAuth = Credentials.basic("user@example.com", "appPass123", Charsets.UTF_8)
        val targetServer = MockWebServer()
        val redirectServer = MockWebServer()
        try {
            targetServer.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    return if (request.getHeader("Authorization") == expectedAuth) {
                        MockResponse().setResponseCode(207).setBody(
                            """<?xml version="1.0" encoding="utf-8"?><d:multistatus xmlns:d="DAV:"></d:multistatus>"""
                        )
                    } else {
                        MockResponse()
                            .setResponseCode(401)
                            .setHeader("WWW-Authenticate", "Basic realm=\"nutstore\"")
                    }
                }
            }
            targetServer.start()

            redirectServer.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val destination = targetServer.url(request.path.orEmpty()).toString()
                    return MockResponse()
                        .setResponseCode(308)
                        .setHeader("Location", destination)
                }
            }
            redirectServer.start()

            val client = WebDavClient()
            val config = WebDavConfig(
                enabled = true,
                serverUrl = redirectServer.url("/dav").toString().trimEnd('/'),
                username = " user@example.com\u00A0",
                password = "appPass123 \n",
                remoteRootPath = "/Novels"
            )

            val result = client.testConnection(config)
            assertTrue("Expected success after redirect re-auth, got: ${result.exceptionOrNull()}", result.isSuccess)
        } finally {
            redirectServer.shutdown()
            targetServer.shutdown()
        }
    }

    @Test
    fun `ensureDirectoryHierarchy tolerates HTTP 403 on MKCOL when directory already exists`() = runTest {
        val strictServer = MockWebServer()
        try {
            strictServer.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    return when (request.method) {
                        "MKCOL" -> MockResponse().setResponseCode(403)
                        "PROPFIND" -> MockResponse().setResponseCode(207).setBody(
                            """<?xml version="1.0" encoding="utf-8"?><d:multistatus xmlns:d="DAV:"></d:multistatus>"""
                        )
                        else -> MockResponse().setResponseCode(405)
                    }
                }
            }
            strictServer.start()

            val client = WebDavClient()
            val config = WebDavConfig(
                enabled = true,
                serverUrl = strictServer.url("/dav").toString().trimEnd('/'),
                username = "author",
                password = "secret",
                remoteRootPath = "/Novels"
            )

            client.ensureDirectoryHierarchy(config, "")
        } finally {
            strictServer.shutdown()
        }
    }

    @Test
    fun `testConnection succeeds directly on root directory and lists top-level folders`() = runTest {
        val rootServer = MockWebServer()
        try {
            rootServer.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val depth = request.getHeader("Depth") ?: "0"
                    return when {
                        request.method == "PROPFIND" && request.path == "/dav/" && depth == "0" ->
                            MockResponse().setResponseCode(207).setBody(
                                """<?xml version="1.0" encoding="UTF-8"?><d:multistatus xmlns:d="DAV:">
                                  <d:response><d:href>/dav/</d:href><d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat></d:response>
                                </d:multistatus>"""
                            )
                        request.method == "PROPFIND" && request.path == "/dav/" && depth == "1" ->
                            MockResponse().setResponseCode(207).setBody(
                                """<?xml version="1.0" encoding="UTF-8"?><d:multistatus xmlns:d="DAV:">
                                  <d:response><d:href>/dav/</d:href><d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat></d:response>
                                  <d:response><d:href>/dav/%e6%88%91%e7%9a%84%e5%9d%9a%e6%9e%9c%e4%ba%91/</d:href><d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat></d:response>
                                  <d:response><d:href>/dav/My%20Books/</d:href><d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat></d:response>
                                </d:multistatus>"""
                            )
                        else -> MockResponse().setResponseCode(403)
                    }
                }
            }
            rootServer.start()

            val client = WebDavClient()
            val config = WebDavConfig(
                enabled = true,
                serverUrl = rootServer.url("/dav/").toString(),
                username = "author@example.com",
                password = "apppassword",
                remoteRootPath = "/"
            )

            val result = client.testConnection(config)
            assertTrue("Expected root connection success, got: ${result.exceptionOrNull()}", result.isSuccess)
            val msg = result.getOrThrow()
            assertTrue(msg.contains("我的坚果云"))
            assertTrue(msg.contains("My Books"))
        } finally {
            rootServer.shutdown()
        }
    }

    @Test
    fun `testConnection explains auth succeeded when top-level MKCOL returns 403`() = runTest {
        val readOnlyRootServer = MockWebServer()
        try {
            readOnlyRootServer.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    return when {
                        request.method == "PROPFIND" && request.path == "/dav/" ->
                            MockResponse().setResponseCode(207).setBody(
                                """<?xml version="1.0" encoding="UTF-8"?><d:multistatus xmlns:d="DAV:"></d:multistatus>"""
                            )
                        request.method == "PROPFIND" && request.path == "/dav/Novels/" ->
                            MockResponse().setResponseCode(404)
                        request.method == "MKCOL" ->
                            MockResponse().setResponseCode(403)
                        else -> MockResponse().setResponseCode(405)
                    }
                }
            }
            readOnlyRootServer.start()

            val client = WebDavClient()
            val config = WebDavConfig(
                enabled = true,
                serverUrl = readOnlyRootServer.url("/dav/").toString(),
                username = "author@example.com",
                password = "apppassword",
                remoteRootPath = "/Novels"
            )

            val result = client.testConnection(config)
            assertTrue(result.isFailure)
            val errMsg = result.exceptionOrNull()?.message.orEmpty()
            assertTrue("Expected auth-passed hint in: $errMsg", errMsg.contains("帳號認證已通過"))
        } finally {
            readOnlyRootServer.shutdown()
        }
    }

    @Test
    fun `blocks syncing whole drive root when syncSpecificFolderOnly is enabled`() = runTest {
        val client = WebDavClient()
        val engine = WebDavSyncEngine(localRepo, client)

        val rootConfig = WebDavConfig(
            enabled = true,
            serverUrl = server.url("/dav").toString().trimEnd('/'),
            username = "author",
            password = "secret",
            remoteRootPath = "/",
            syncSpecificFolderOnly = true
        )

        val summary = engine.syncAll(rootConfig)
        assertEquals(0, summary.uploadedCount)
        assertEquals(0, summary.downloadedCount)
        assertTrue(summary.errors.isNotEmpty())
        assertTrue(summary.errors.first().contains("僅同步指定資料夾"))
    }

    @Test
    fun `syncs only inside specified cloud folder and ignores other cloud folders`() = runTest {
        val scopedServer = MockWebServer()
        try {
            scopedServer.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = URLDecoder.decode(request.path.orEmpty(), "UTF-8")
                    return when {
                        request.method == "MKCOL" -> MockResponse().setResponseCode(201)
                        request.method == "PROPFIND" && path == "/dav/我的坚果云/TypeHush/" ->
                            MockResponse().setResponseCode(207).setBody(
                                """<?xml version="1.0" encoding="utf-8"?><d:multistatus xmlns:d="DAV:">
                                  <d:response><d:href>/dav/%E6%88%91%E7%9A%84%E5%9D%9A%E6%9E%9C%E4%BA%91/TypeHush/</d:href><d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat></d:response>
                                  <d:response><d:href>/dav/%E6%88%91%E7%9A%84%E5%9D%9A%E6%9E%9C%E4%BA%91/TypeHush/%E7%AC%AC%E4%B8%80%E7%AB%A0.md</d:href><d:propstat><d:prop><d:resourcetype/><d:getetag>"e1"</d:getetag></d:prop></d:propstat></d:response>
                                  <d:response><d:href>/dav/%E6%88%91%E7%9A%84%E5%9D%9A%E6%9E%9C%E4%BA%91/TypeHushBackup/unrelated.md</d:href><d:propstat><d:prop><d:resourcetype/><d:getetag>"e2"</d:getetag></d:prop></d:propstat></d:response>
                                  <d:response><d:href>/dav/OtherFolder/private.md</d:href><d:propstat><d:prop><d:resourcetype/><d:getetag>"e3"</d:getetag></d:prop></d:propstat></d:response>
                                </d:multistatus>"""
                            )
                        request.method == "GET" && path == "/dav/我的坚果云/TypeHush/第一章.md" ->
                            MockResponse().setResponseCode(200).setHeader("ETag", "\"e1\"").setBody("# 第一章\n\n專屬資料夾內容")
                        else -> MockResponse().setResponseCode(404)
                    }
                }
            }
            scopedServer.start()

            val client = WebDavClient()
            val engine = WebDavSyncEngine(localRepo, client)
            val config = WebDavConfig(
                enabled = true,
                serverUrl = scopedServer.url("/dav").toString().trimEnd('/'),
                username = "author",
                password = "secret",
                remoteRootPath = "/我的坚果云/TypeHush",
                syncSpecificFolderOnly = true
            )

            val summary = engine.syncAll(config)
            assertTrue("Unexpected errors: ${summary.errors}", summary.errors.isEmpty())
            assertEquals(1, summary.downloadedCount)
            val files = localRepo.listAllMarkdownFiles()
            assertEquals(listOf("第一章.md"), files.map { it.relativePath })
            assertEquals("# 第一章\n\n專屬資料夾內容", localRepo.readFile("第一章.md"))
        } finally {
            scopedServer.shutdown()
        }
    }

    @Test
    fun `listRemoteFolders and createRemoteSubfolder browse and create nested folders`() = runTest {
        val browserServer = MockWebServer()
        val createdPaths = mutableListOf<String>()
        try {
            browserServer.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = URLDecoder.decode(request.path.orEmpty(), "UTF-8")
                    return when {
                        request.method == "PROPFIND" && path == "/dav/" ->
                            MockResponse().setResponseCode(207).setBody(
                                """<?xml version="1.0" encoding="utf-8"?><d:multistatus xmlns:d="DAV:">
                                  <d:response><d:href>/dav/</d:href><d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat></d:response>
                                  <d:response><d:href>/dav/%E6%88%91%E7%9A%84%E5%9D%9A%E6%9E%9C%E4%BA%91/</d:href><d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat></d:response>
                                  <d:response><d:href>/dav/readme.md</d:href><d:propstat><d:prop><d:resourcetype/></d:prop></d:propstat></d:response>
                                </d:multistatus>"""
                            )
                        request.method == "PROPFIND" && path == "/dav/我的坚果云/" ->
                            MockResponse().setResponseCode(207).setBody(
                                """<?xml version="1.0" encoding="utf-8"?><d:multistatus xmlns:d="DAV:">
                                  <d:response><d:href>/dav/%E6%88%91%E7%9A%84%E5%9D%9A%E6%9E%9C%E4%BA%91/</d:href><d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat></d:response>
                                  <d:response><d:href>/dav/%E6%88%91%E7%9A%84%E5%9D%9A%E6%9E%9C%E4%BA%91/Novels/</d:href><d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat></d:response>
                                  <d:response><d:href>/dav/%E6%88%91%E7%9A%84%E5%9D%9A%E6%9E%9C%E4%BA%91/Archive/</d:href><d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat></d:response>
                                </d:multistatus>"""
                            )
                        request.method == "MKCOL" -> {
                            createdPaths.add(path)
                            MockResponse().setResponseCode(201)
                        }
                        else -> MockResponse().setResponseCode(404)
                    }
                }
            }
            browserServer.start()

            val client = WebDavClient()
            val config = WebDavConfig(
                enabled = true,
                serverUrl = browserServer.url("/dav").toString().trimEnd('/'),
                username = "author",
                password = "secret"
            )

            val rootFolders = client.listRemoteFolders(config, "/").getOrThrow()
            assertEquals(listOf("我的坚果云"), rootFolders)

            val nestedFolders = client.listRemoteFolders(config, "/我的坚果云").getOrThrow()
            assertEquals(listOf("Archive", "Novels"), nestedFolders)

            val created = client.createRemoteSubfolder(config, "/我的坚果云", "TypeHush").getOrThrow()
            assertEquals("/我的坚果云/TypeHush", created)
            assertEquals(listOf("/dav/我的坚果云/TypeHush/"), createdPaths)
        } finally {
            browserServer.shutdown()
        }
    }

    @Test
    fun `webdav sync policy supports interval batch push, manual only, and legacy config migration`() {
        // Legacy configs without explicit syncMode migrate cleanly from autoSyncEnabled
        val legacyAuto = WebDavConfig(enabled = true, autoSyncEnabled = true, syncMode = null)
        assertEquals(com.typehush.writer.data.model.WebDavSyncMode.REALTIME, legacyAuto.effectiveSyncMode)
        assertTrue(legacyAuto.allowsAutomaticStartupSync)
        assertTrue(legacyAuto.allowsRealtimeAutoSync)
        assertTrue(!legacyAuto.allowsIntervalAutoSync)

        val legacyManual = WebDavConfig(enabled = true, autoSyncEnabled = false, syncMode = null)
        assertEquals(com.typehush.writer.data.model.WebDavSyncMode.MANUAL_ONLY, legacyManual.effectiveSyncMode)
        assertTrue(legacyManual.isManualSyncOnly)
        assertTrue(!legacyManual.allowsAutomaticStartupSync)
        assertTrue(!legacyManual.allowsRealtimeAutoSync)
        assertTrue(!legacyManual.allowsIntervalAutoSync)

        // Option A: Interval batch push (no startup sync, no 5s realtime sync, clamped interval)
        val intervalLow = WebDavConfig(
            enabled = true,
            syncMode = com.typehush.writer.data.model.WebDavSyncMode.INTERVAL,
            syncIntervalMinutes = 0
        )
        assertEquals(1, intervalLow.safeSyncIntervalMinutes)
        assertEquals(60_000L, intervalLow.syncIntervalMillis)
        assertTrue(intervalLow.allowsIntervalAutoSync)
        assertTrue(!intervalLow.allowsAutomaticStartupSync)
        assertTrue(!intervalLow.allowsRealtimeAutoSync)

        val intervalHigh = WebDavConfig(
            enabled = true,
            syncMode = com.typehush.writer.data.model.WebDavSyncMode.INTERVAL,
            syncIntervalMinutes = 999
        )
        assertEquals(WebDavConfig.MAX_SYNC_INTERVAL_MINUTES, intervalHigh.safeSyncIntervalMinutes)

        // Option B: Manual only
        val manual = WebDavConfig(
            enabled = true,
            syncMode = com.typehush.writer.data.model.WebDavSyncMode.MANUAL_ONLY
        )
        assertTrue(manual.isManualSyncOnly)
        assertTrue(!manual.allowsAutomaticStartupSync)
        assertTrue(!manual.allowsIntervalAutoSync)
        assertTrue(!manual.allowsRealtimeAutoSync)
    }

    @Test
    fun `atomic local saves survive restart and track pending uploads until manual sync`() = runTest {
        val engine = WebDavSyncEngine(localRepo, WebDavClient())
        val config = testConfig()

        // 1. Create and sync a chapter once
        localRepo.writeFileBlocking("ch1.md", "第一章初稿")
        assertEquals(listOf("ch1.md"), localRepo.listPendingUploadPaths())

        val initialSync = engine.syncAll(config)
        assertEquals(1, initialSync.uploadedCount)
        assertTrue(localRepo.listPendingUploadPaths().isEmpty())

        // 2. Edit locally while cloud auto-sync is disabled/paused + create a new local chapter
        localRepo.writeFileBlocking("ch1.md", "第一章初稿\n新增本機段落（尚未同步）")
        localRepo.writeFileBlocking("ch2.md", "第二章本機暫存")

        // 3. Simulate full app restart by instantiating a brand-new LocalNovelRepository on the same directory
        val restartedRepo = LocalNovelRepository(tempDir)
        assertEquals("第一章初稿\n新增本機段落（尚未同步）", restartedRepo.readFile("ch1.md"))
        assertEquals("第二章本機暫存", restartedRepo.readFile("ch2.md"))
        assertEquals(listOf("ch1.md", "ch2.md"), restartedRepo.listPendingUploadPaths())

        // 4. Manual/interval batch sync uploads pending files and clears pending list
        val restartedEngine = WebDavSyncEngine(restartedRepo, WebDavClient())
        val manualSync = restartedEngine.syncAll(config)
        assertEquals(2, manualSync.uploadedCount)
        assertTrue(restartedRepo.listPendingUploadPaths().isEmpty())
        assertEquals("第一章初稿\n新增本機段落（尚未同步）", remoteFiles["ch1.md"]?.first)
        assertEquals("第二章本機暫存", remoteFiles["ch2.md"]?.first)
    }
}
