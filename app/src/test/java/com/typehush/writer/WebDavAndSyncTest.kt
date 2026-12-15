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
}
