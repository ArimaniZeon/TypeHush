package com.typehush.writer.data.ai

import com.typehush.writer.data.model.AiContextMode
import com.typehush.writer.data.model.AiProfile
import com.typehush.writer.data.model.AiProviderType
import com.typehush.writer.data.model.ChatMessage
import com.typehush.writer.data.model.ChatRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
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
import java.util.concurrent.TimeUnit

/**
 * Unified SSE streaming AI service supporting:
 * 1. Google Gemini Native REST API (v1beta/models/{model}:streamGenerateContent?alt=sse)
 * 2. OpenAI-compatible Chat Completions API (OpenAI, DeepSeek, OpenRouter, Ollama, vLLM, etc.)
 */
class AiService(
    private val httpClient: OkHttpClient = defaultClient()
) {
    private val json = Json {
        ignoreUnknownKeys = true
    }

    fun streamChat(
        profile: AiProfile,
        history: List<ChatMessage>,
        userPrompt: String,
        chapterTitle: String? = null,
        chapterContent: String? = null,
        selectedText: String? = null,
        contextMode: AiContextMode = AiContextMode.CURRENT_CHAPTER
    ): Flow<String> = flow {
        require(profile.apiKey.isNotBlank() || profile.baseUrl.contains("localhost") || profile.baseUrl.contains("127.0.0.1") || profile.baseUrl.contains("10.0.2.2")) {
            "請先於「設定 → AI 模型配置」填入 ${profile.name} 的 API Key"
        }
        require(profile.modelName.isNotBlank()) { "請先設定模型名稱" }

        val enrichedPrompt = buildNovelContextPrompt(
            userPrompt = userPrompt,
            chapterTitle = chapterTitle,
            chapterContent = chapterContent,
            selectedText = selectedText,
            contextMode = contextMode
        )

        val request = when (profile.providerType) {
            AiProviderType.GEMINI -> buildGeminiStreamRequest(profile, history, enrichedPrompt)
            AiProviderType.OPENAI_COMPATIBLE -> buildOpenAiStreamRequest(profile, history, enrichedPrompt)
        }

        val call = httpClient.newCall(request)
        call.execute().use { response ->
            if (!response.isSuccessful) {
                val errBody = response.body?.string().orEmpty().take(600)
                throw IOException(extractFriendlyApiError(response.code, errBody))
            }
            val body = response.body ?: throw IOException("AI 伺服器回傳空白內容")
            val source = body.source()

            val dataBuffer = StringBuilder()
            while (currentCoroutineContext().isActive && !source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                if (line.startsWith("data:")) {
                    val payload = line.removePrefix("data:").trim()
                    if (payload == "[DONE]") break
                    if (payload.isNotEmpty()) {
                        dataBuffer.append(payload)
                        // Try parsing immediately (standard single-line SSE JSON)
                        val chunk = parseStreamChunk(profile.providerType, dataBuffer.toString())
                        if (chunk != null) {
                            dataBuffer.clear()
                            if (chunk.isNotEmpty()) emit(chunk)
                        }
                    }
                } else if (line.isBlank() && dataBuffer.isNotEmpty()) {
                    val chunk = parseStreamChunk(profile.providerType, dataBuffer.toString())
                    dataBuffer.clear()
                    if (!chunk.isNullOrEmpty()) emit(chunk)
                }
            }
            if (dataBuffer.isNotEmpty()) {
                val trailing = parseStreamChunk(profile.providerType, dataBuffer.toString())
                if (!trailing.isNullOrEmpty()) emit(trailing)
            }
        }
    }.flowOn(Dispatchers.IO)

    suspend fun testConnection(profile: AiProfile): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val sb = StringBuilder()
            streamChat(
                profile = profile,
                history = emptyList(),
                userPrompt = "請僅回覆「連接成功」四個字。",
                contextMode = AiContextMode.NONE
            ).collect { chunk ->
                sb.append(chunk)
            }
            val reply = sb.toString().trim()
            if (reply.isEmpty()) "已連線，但模型回傳空白" else "測試成功：$reply"
        }
    }

    internal fun buildGeminiStreamRequest(
        profile: AiProfile,
        history: List<ChatMessage>,
        enrichedUserPrompt: String
    ): Request {
        val baseUrl = profile.baseUrl.trim().trimEnd('/').ifEmpty { "https://generativelanguage.googleapis.com" }
        val model = profile.modelName.trim().removePrefix("models/")
        val encodedKey = URLEncoder.encode(profile.apiKey.trim(), "UTF-8")
        val url = "$baseUrl/v1beta/models/$model:streamGenerateContent?alt=sse&key=$encodedKey"

        val payload = buildJsonObject {
            if (profile.systemPrompt.isNotBlank()) {
                put("system_instruction", buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", profile.systemPrompt) })
                    })
                })
            }
            put("contents", buildJsonArray {
                history.filter { it.content.isNotBlank() && it.error == null }.forEach { msg ->
                    add(buildJsonObject {
                        put("role", if (msg.role == ChatRole.USER) "user" else "model")
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", msg.content) })
                        })
                    })
                }
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", enrichedUserPrompt) })
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("temperature", profile.temperature.toDouble())
            })
        }

        return Request.Builder()
            .url(url)
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
    }

    internal fun buildOpenAiStreamRequest(
        profile: AiProfile,
        history: List<ChatMessage>,
        enrichedUserPrompt: String
    ): Request {
        val normalizedBase = profile.baseUrl.trim().trimEnd('/')
            .ifEmpty { "https://api.openai.com/v1" }
        val url = when {
            normalizedBase.endsWith("/chat/completions") -> normalizedBase
            else -> "$normalizedBase/chat/completions"
        }

        val payload = buildJsonObject {
            put("model", profile.modelName.trim())
            put("stream", true)
            put("temperature", profile.temperature.toDouble())
            put("messages", buildJsonArray {
                if (profile.systemPrompt.isNotBlank()) {
                    add(buildJsonObject {
                        put("role", "system")
                        put("content", profile.systemPrompt)
                    })
                }
                history.filter { it.content.isNotBlank() && it.error == null }.forEach { msg ->
                    add(buildJsonObject {
                        put("role", if (msg.role == ChatRole.USER) "user" else "assistant")
                        put("content", msg.content)
                    })
                }
                add(buildJsonObject {
                    put("role", "user")
                    put("content", enrichedUserPrompt)
                })
            })
        }

        val builder = Request.Builder()
            .url(url)
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))

        if (profile.apiKey.isNotBlank()) {
            builder.header("Authorization", "Bearer ${profile.apiKey.trim()}")
        }
        return builder.build()
    }

    internal fun parseStreamChunk(providerType: AiProviderType, jsonPayload: String): String? {
        val element = runCatching { json.parseToJsonElement(jsonPayload) }.getOrNull() ?: return null
        val obj = element as? JsonObject ?: return null

        return when (providerType) {
            AiProviderType.GEMINI -> {
                val candidates = obj["candidates"] as? JsonArray ?: return ""
                val first = candidates.firstOrNull()?.jsonObject ?: return ""
                val content = first["content"]?.jsonObject ?: return ""
                val parts = content["parts"]?.jsonArray ?: return ""
                parts.mapNotNull { part ->
                    part.jsonObject["text"]?.jsonPrimitive?.contentOrNull
                }.joinToString("")
            }

            AiProviderType.OPENAI_COMPATIBLE -> {
                val choices = obj["choices"] as? JsonArray ?: return ""
                val first = choices.firstOrNull()?.jsonObject ?: return ""
                val delta = first["delta"]?.jsonObject
                    ?: first["message"]?.jsonObject
                    ?: return ""
                val content = (delta["content"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                content
            }
        }
    }

    private fun extractFriendlyApiError(code: Int, body: String): String {
        val parsedMsg = runCatching {
            val root = json.parseToJsonElement(body).jsonObject
            root["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                ?: root["message"]?.jsonPrimitive?.contentOrNull
        }.getOrNull()

        val hint = when (code) {
            401, 403 -> "API Key 無效或無權限"
            404 -> "找不到指定的模型或介面網址"
            429 -> "請求頻率過高或額度已用盡"
            else -> "伺服器錯誤"
        }
        return if (!parsedMsg.isNullOrBlank()) {
            "$hint（HTTP $code）：$parsedMsg"
        } else {
            "$hint（HTTP $code）"
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val MAX_CHAPTER_CONTEXT_CHARS = 12000

        fun buildNovelContextPrompt(
            userPrompt: String,
            chapterTitle: String?,
            chapterContent: String?,
            selectedText: String?,
            contextMode: AiContextMode
        ): String {
            return when (contextMode) {
                AiContextMode.NONE -> userPrompt

                AiContextMode.SELECTED_TEXT -> {
                    val snippet = selectedText?.trim().orEmpty()
                    if (snippet.isEmpty()) {
                        userPrompt
                    } else {
                        buildString {
                            appendLine("【作者選中段落】")
                            if (!chapterTitle.isNullOrBlank()) {
                                appendLine("所屬章節：$chapterTitle")
                            }
                            appendLine("```markdown")
                            appendLine(snippet)
                            appendLine("```")
                            appendLine()
                            appendLine("【作者需求】")
                            append(userPrompt)
                        }
                    }
                }

                AiContextMode.CURRENT_CHAPTER -> {
                    val content = chapterContent?.trim().orEmpty()
                    if (content.isEmpty()) {
                        userPrompt
                    } else {
                        val truncated = if (content.length > MAX_CHAPTER_CONTEXT_CHARS) {
                            "……（前文已省略）……\n" + content.takeLast(MAX_CHAPTER_CONTEXT_CHARS)
                        } else {
                            content
                        }
                        buildString {
                            appendLine("【當前小說章節上下文】")
                            if (!chapterTitle.isNullOrBlank()) {
                                appendLine("章節名稱：$chapterTitle")
                            }
                            appendLine("```markdown")
                            appendLine(truncated)
                            appendLine("```")
                            appendLine()
                            appendLine("【作者需求】")
                            append(userPrompt)
                        }
                    }
                }
            }
        }

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
