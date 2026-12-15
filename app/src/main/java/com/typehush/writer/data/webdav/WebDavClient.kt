package com.typehush.writer.data.webdav

import com.typehush.writer.data.model.WebDavConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory

data class WebDavResource(
    val relativePath: String,
    val href: String,
    val isDirectory: Boolean,
    val etag: String? = null,
    val lastModified: Long = 0L,
    val contentLength: Long = 0L
)

data class WebDavDownloadResult(
    val content: String,
    val etag: String?,
    val lastModified: Long
)

data class WebDavUploadResult(
    val etag: String?,
    val lastModified: Long
)

/**
 * Pure OkHttp RFC 4918 WebDAV client supporting Nextcloud, OwnCloud, Jianguoyun (堅果雲),
 * Alist, Synology NAS, Apache mod_dav, and nginx WebDAV.
 */
class WebDavClient(
    private val httpClient: OkHttpClient = defaultClient()
) {

    suspend fun testConnection(config: WebDavConfig): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val rootUrl = buildRemoteUrl(config, "", trailingSlash = true)
            val client = clientFor(config)
            val request = baseRequestBuilder(rootUrl, config)
                .method("PROPFIND", PROPFIND_BODY.toRequestBody(XML_MEDIA_TYPE))
                .header("Depth", "0")
                .build()

            client.newCall(request).execute().use { response ->
                when (response.code) {
                    in 200..299 -> "連接成功（HTTP ${response.code}）"
                    404 -> {
                        // Try creating the configured root folder automatically
                        ensureDirectoryHierarchy(config, "")
                        "連接成功，並已建立遠端目錄 ${config.remoteRootPath}"
                    }
                    401 -> {
                        val user = sanitizeCredential(config.username)
                        val pass = sanitizeCredential(config.password)
                        val detail = when {
                            user.isEmpty() || pass.isEmpty() -> "帳號或密碼為空"
                            rootUrl.contains("dav.jianguoyun.com", ignoreCase = true) ->
                                "請確認帳號為堅果雲註冊郵箱、密碼為網頁版生成的「應用專用密碼」（非登入密碼），且無多餘空白；請求網址：$rootUrl"
                            else -> "請檢查帳號與應用專用密碼；請求網址：$rootUrl"
                        }
                        throw IOException("認證失敗（HTTP 401）：$detail")
                    }
                    403 -> {
                        val hint = if (rootUrl.contains("dav.jianguoyun.com", ignoreCase = true)) {
                            "堅果雲拒絕存取（可能是遠端目錄權限、免費版頻率/流量限制，或需先於網頁端建立該目錄）；請求網址：$rootUrl"
                        } else {
                            "權限不足或目錄禁止存取；請求網址：$rootUrl"
                        }
                        throw IOException("拒絕存取（HTTP 403）：$hint")
                    }
                    else -> throw IOException("伺服器回應異常（HTTP ${response.code} ${response.message}）；請求網址：$rootUrl")
                }
            }
        }
    }

    suspend fun listAllResourcesRecursively(config: WebDavConfig): List<WebDavResource> = withContext(Dispatchers.IO) {
        val collected = mutableListOf<WebDavResource>()
        val visited = mutableSetOf<String>()

        suspend fun walk(relativeDir: String) {
            val normalizedDir = relativeDir.trim('/')
            if (!visited.add(normalizedDir)) return

            val entries = listDirectory(config, normalizedDir)
            for (entry in entries) {
                collected.add(entry)
                if (entry.isDirectory) {
                    walk(entry.relativePath)
                }
            }
        }

        walk("")
        collected
    }

    suspend fun listDirectory(config: WebDavConfig, relativeDir: String): List<WebDavResource> =
        withContext(Dispatchers.IO) {
            val cleanDir = relativeDir.trim('/')
            val url = buildRemoteUrl(config, cleanDir, trailingSlash = true)
            val request = baseRequestBuilder(url, config)
                .method("PROPFIND", PROPFIND_BODY.toRequestBody(XML_MEDIA_TYPE))
                .header("Depth", "1")
                .build()

            clientFor(config).newCall(request).execute().use { response ->
                if (response.code == 404) {
                    return@withContext emptyList()
                }
                if (response.code !in 200..299) {
                    throw IOException("PROPFIND 失敗（HTTP ${response.code}）：$url")
                }
                val xml = response.body?.string().orEmpty()
                parseMultiStatusXml(xml, config, cleanDir)
            }
        }

    suspend fun downloadFile(config: WebDavConfig, relativePath: String): WebDavDownloadResult =
        withContext(Dispatchers.IO) {
            val url = buildRemoteUrl(config, relativePath, trailingSlash = false)
            val request = baseRequestBuilder(url, config)
                .get()
                .build()

            clientFor(config).newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("下載失敗（HTTP ${response.code}）：$relativePath")
                }
                val bodyText = response.body?.string().orEmpty()
                val etag = response.header("ETag")?.trim()?.trim('"')
                val lastMod = parseHttpDate(response.header("Last-Modified"))
                WebDavDownloadResult(
                    content = bodyText,
                    etag = etag,
                    lastModified = lastMod
                )
            }
        }

    suspend fun uploadFile(
        config: WebDavConfig,
        relativePath: String,
        content: String
    ): WebDavUploadResult = withContext(Dispatchers.IO) {
        val parentRel = relativePath.trim('/').substringBeforeLast('/', "")
        ensureDirectoryHierarchy(config, parentRel)

        val url = buildRemoteUrl(config, relativePath, trailingSlash = false)
        val request = baseRequestBuilder(url, config)
            .put(content.toRequestBody(MARKDOWN_MEDIA_TYPE))
            .build()

        clientFor(config).newCall(request).execute().use { response ->
            if (response.code !in 200..299) {
                throw IOException("上傳失敗（HTTP ${response.code}）：$relativePath")
            }
            val etag = response.header("ETag")?.trim()?.trim('"')
            val lastMod = parseHttpDate(response.header("Last-Modified"))
                .takeIf { it > 0L } ?: System.currentTimeMillis()
            WebDavUploadResult(etag = etag, lastModified = lastMod)
        }
    }

    suspend fun ensureDirectoryHierarchy(config: WebDavConfig, relativeDir: String) =
        withContext(Dispatchers.IO) {
            // Ensure remote root itself exists first
            val rootPathSegments = config.remoteRootPath.trim('/').split('/').filter { it.isNotBlank() }
            val extraSegments = relativeDir.trim('/').split('/').filter { it.isNotBlank() }

            val baseServer = normalizeServerUrl(config.serverUrl)
            val client = clientFor(config)

            var currentPath = ""
            for (segment in rootPathSegments + extraSegments) {
                currentPath = if (currentPath.isEmpty()) segment else "$currentPath/$segment"
                val encodedPath = encodePathSegments(currentPath)
                val targetUrl = "$baseServer/$encodedPath/"
                val mkcolRequest = baseRequestBuilder(targetUrl, config)
                    .method("MKCOL", ByteArray(0).toRequestBody(null))
                    .build()
                client.newCall(mkcolRequest).execute().use { response ->
                    // 201 Created, 405 Method Not Allowed (already exists), 301/409 (already exists on some servers)
                    when (response.code) {
                        200, 201, 204, 301, 405, 409 -> Unit
                        401 -> throw IOException("建立遠端目錄失敗（HTTP 401）：認證失敗，請檢查帳號與應用專用密碼")
                        403 -> {
                            // Some WebDAV servers (including Jianguoyun) return 403 on MKCOL for an existing folder.
                            // Verify with PROPFIND Depth: 0 before reporting a permission error.
                            if (!directoryExists(client, targetUrl, config)) {
                                throw IOException("建立遠端目錄失敗（HTTP 403）：權限不足（$targetUrl）")
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }

    suspend fun deleteResource(config: WebDavConfig, relativePath: String) = withContext(Dispatchers.IO) {
        val url = buildRemoteUrl(config, relativePath, trailingSlash = false)
        val request = baseRequestBuilder(url, config)
            .delete()
            .build()
        clientFor(config).newCall(request).execute().use { response ->
            if (response.code !in listOf(200, 202, 204, 404)) {
                throw IOException("刪除遠端檔案失敗（HTTP ${response.code}）：$relativePath")
            }
        }
    }

    internal fun normalizeServerUrl(rawUrl: String): String {
        var url = sanitizeCredential(rawUrl).trimEnd('/')
        require(url.isNotBlank()) { "請先填寫 WebDAV 伺服器網址" }
        if (url.contains("://")) {
            require(
                url.startsWith("http://", ignoreCase = true) ||
                    url.startsWith("https://", ignoreCase = true)
            ) {
                "WebDAV 伺服器網址需以 http:// 或 https:// 開頭"
            }
        } else {
            url = "https://$url"
        }
        val parsed = url.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("WebDAV 伺服器網址格式無效：$rawUrl")
        if (parsed.host.equals("dav.jianguoyun.com", ignoreCase = true)) {
            val normalizedBuilder = parsed.newBuilder().scheme("https")
            if (parsed.port == 80) {
                normalizedBuilder.port(443)
            }
            if (parsed.encodedPath == "/" || parsed.encodedPath.isBlank()) {
                normalizedBuilder.encodedPath("/dav")
            }
            return normalizedBuilder.build().toString().trimEnd('/')
        }
        return parsed.toString().trimEnd('/')
    }

    internal fun buildRemoteUrl(
        config: WebDavConfig,
        relativePath: String,
        trailingSlash: Boolean = false
    ): String {
        val baseServer = normalizeServerUrl(config.serverUrl)
        val combinedParts = buildList {
            config.remoteRootPath.trim('/').split('/').filter { it.isNotBlank() }.forEach { add(it) }
            relativePath.trim('/').split('/').filter { it.isNotBlank() }.forEach { add(it) }
        }
        val encodedPath = combinedParts.joinToString("/") { encodePathSegment(it) }
        val joined = if (encodedPath.isEmpty()) baseServer else "$baseServer/$encodedPath"
        return if (trailingSlash && !joined.endsWith("/")) "$joined/" else joined
    }

    internal fun parseMultiStatusXml(
        xml: String,
        config: WebDavConfig,
        requestedRelativeDir: String
    ): List<WebDavResource> {
        if (xml.isBlank()) return emptyList()

        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        val doc = factory.newDocumentBuilder().parse(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))

        val rootBasePath = extractBasePath(config)
        val requestedFullPath = joinNormalizedPath(rootBasePath, requestedRelativeDir)

        val responseNodes = findElementsByLocalName(doc.documentElement, "response")
        val resources = mutableListOf<WebDavResource>()

        for (respEl in responseNodes) {
            val hrefRaw = findFirstTextByLocalName(respEl, "href")?.trim() ?: continue
            val decodedHrefPath = extractDecodedPathFromHref(hrefRaw)

            // Skip the directory itself returned by Depth: 1 PROPFIND
            if (decodedHrefPath == requestedFullPath) continue

            val relPath = when {
                rootBasePath.isEmpty() -> decodedHrefPath
                decodedHrefPath.startsWith("$rootBasePath/") ->
                    decodedHrefPath.removePrefix("$rootBasePath/")
                decodedHrefPath == rootBasePath -> continue
                else -> {
                    // Some WebDAV servers strip server prefix or return partial path; try fallback matching
                    val fallbackMarker = config.remoteRootPath.trim('/')
                    val idx = if (fallbackMarker.isNotEmpty()) decodedHrefPath.indexOf(fallbackMarker) else -1
                    if (idx >= 0) {
                        decodedHrefPath.substring(idx + fallbackMarker.length).trim('/')
                    } else {
                        continue
                    }
                }
            }.trim('/')

            if (relPath.isEmpty()) continue

            val isCollection = findElementsByLocalName(respEl, "collection").isNotEmpty() ||
                hrefRaw.endsWith("/")
            val etag = findFirstTextByLocalName(respEl, "getetag")?.trim()?.trim('"')
            val lastModStr = findFirstTextByLocalName(respEl, "getlastmodified")?.trim()
            val contentLenStr = findFirstTextByLocalName(respEl, "getcontentlength")?.trim()

            resources.add(
                WebDavResource(
                    relativePath = relPath,
                    href = hrefRaw,
                    isDirectory = isCollection,
                    etag = etag?.takeIf { it.isNotEmpty() },
                    lastModified = parseHttpDate(lastModStr),
                    contentLength = contentLenStr?.toLongOrNull() ?: 0L
                )
            )
        }

        return resources
    }

    private fun extractBasePath(config: WebDavConfig): String {
        val normalized = runCatching { normalizeServerUrl(config.serverUrl) }
            .getOrDefault(config.serverUrl.trim())
        val serverUrl = normalized.toHttpUrlOrNull()
        val serverPath = serverUrl?.encodedPath
            ?.split('/')
            ?.filter { it.isNotBlank() }
            ?.joinToString("/") { decodeSegment(it) }
            .orEmpty()
        return joinNormalizedPath(serverPath, config.remoteRootPath)
    }

    private fun extractDecodedPathFromHref(href: String): String {
        val pathPart = if (href.startsWith("http://") || href.startsWith("https://")) {
            href.toHttpUrlOrNull()?.encodedPath ?: href
        } else {
            href.substringBefore('?')
        }
        return pathPart.trim('/')
            .split('/')
            .filter { it.isNotBlank() }
            .joinToString("/") { decodeSegment(it) }
    }

    private fun joinNormalizedPath(a: String, b: String): String {
        val parts = (a.trim('/').split('/') + b.trim('/').split('/')).filter { it.isNotBlank() }
        return parts.joinToString("/")
    }

    private fun baseRequestBuilder(url: String, config: WebDavConfig): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", "TypeHush-Android/1.0")
        buildBasicCredential(config)?.let { credential ->
            builder.header("Authorization", credential)
        }
        return builder
    }

    private fun clientFor(config: WebDavConfig): OkHttpClient {
        val credential = buildBasicCredential(config) ?: return httpClient
        return httpClient.newBuilder()
            .authenticator { _, response ->
                // Re-apply Basic auth if a redirect (e.g. HTTP -> HTTPS) stripped the Authorization header,
                // while preventing infinite retry loops when credentials are genuinely rejected.
                if (authFailureCount(response) >= 2) return@authenticator null
                if (response.request.header("Authorization") == credential) return@authenticator null
                response.request.newBuilder()
                    .header("Authorization", credential)
                    .build()
            }
            .build()
    }

    private fun directoryExists(client: OkHttpClient, url: String, config: WebDavConfig): Boolean {
        val probeRequest = baseRequestBuilder(url, config)
            .method("PROPFIND", PROPFIND_BODY.toRequestBody(XML_MEDIA_TYPE))
            .header("Depth", "0")
            .build()
        return runCatching {
            client.newCall(probeRequest).execute().use { it.code in 200..299 }
        }.getOrDefault(false)
    }

    private fun buildBasicCredential(config: WebDavConfig): String? {
        val user = sanitizeCredential(config.username)
        val pass = sanitizeCredential(config.password)
        if (user.isEmpty() && pass.isEmpty()) return null
        return Credentials.basic(user, pass, Charsets.UTF_8)
    }

    private fun authFailureCount(response: Response): Int {
        var count = 0
        var current: Response? = response
        while (current != null) {
            if (current.code == 401) count++
            current = current.priorResponse
        }
        return count
    }

    private fun sanitizeCredential(value: String): String =
        value.trim { it <= ' ' || it == '\u00A0' || it == '\u200B' || it == '\uFEFF' }

    private fun findElementsByLocalName(parent: Element, localName: String): List<Element> {
        val result = mutableListOf<Element>()
        fun traverse(node: Node) {
            val children = node.childNodes
            for (i in 0 until children.length) {
                val child = children.item(i)
                if (child is Element) {
                    val name = child.localName ?: child.tagName.substringAfter(':')
                    if (name.equals(localName, ignoreCase = true)) {
                        result.add(child)
                    }
                    traverse(child)
                }
            }
        }
        traverse(parent)
        return result
    }

    private fun findFirstTextByLocalName(parent: Element, localName: String): String? {
        return findElementsByLocalName(parent, localName).firstOrNull()?.textContent
    }

    private fun encodePathSegments(path: String): String =
        path.trim('/').split('/').filter { it.isNotBlank() }.joinToString("/") { encodePathSegment(it) }

    private fun encodePathSegment(segment: String): String =
        URLEncoder.encode(segment, "UTF-8").replace("+", "%20")

    private fun decodeSegment(segment: String): String =
        runCatching { URLDecoder.decode(segment.replace("+", "%2B"), "UTF-8") }.getOrDefault(segment)

    companion object {
        private val XML_MEDIA_TYPE = "application/xml; charset=utf-8".toMediaType()
        private val MARKDOWN_MEDIA_TYPE = "text/markdown; charset=utf-8".toMediaType()

        private const val PROPFIND_BODY = """<?xml version="1.0" encoding="utf-8"?>
<d:propfind xmlns:d="DAV:">
  <d:prop>
    <d:resourcetype/>
    <d:getetag/>
    <d:getlastmodified/>
    <d:getcontentlength/>
  </d:prop>
</d:propfind>"""

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()

        internal fun parseHttpDate(dateHeader: String?): Long {
            if (dateHeader.isNullOrBlank()) return 0L
            val patterns = listOf(
                "EEE, dd MMM yyyy HH:mm:ss zzz",
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                "yyyy-MM-dd'T'HH:mm:ssXXX",
                "EEE, dd-MMM-yy HH:mm:ss zzz"
            )
            for (pattern in patterns) {
                runCatching {
                    val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("GMT")
                    }
                    sdf.parse(dateHeader.trim())?.time
                }.getOrNull()?.let { return it }
            }
            return 0L
        }
    }
}
