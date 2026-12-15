package com.typehush.writer

import com.typehush.writer.data.ai.AiService
import com.typehush.writer.data.model.AiContextMode
import com.typehush.writer.data.model.AiProfile
import com.typehush.writer.data.model.AiProviderType
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AiServiceTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `streams tokens from Google Gemini SSE endpoint`() = runTest {
        val sseBody = listOf(
            """data: {"candidates":[{"content":{"parts":[{"text":"夜雨敲窗，"}]}}]}""",
            "",
            """data: {"candidates":[{"content":{"parts":[{"text":"青燈如豆。"}]}}]}""",
            ""
        ).joinToString("\n")

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "text/event-stream")
                .setBody(sseBody)
        )

        val profile = AiProfile(
            id = "test-gemini",
            name = "Gemini Test",
            providerType = AiProviderType.GEMINI,
            baseUrl = server.url("").toString().trimEnd('/'),
            apiKey = "fake-key-123",
            modelName = "gemini-2.5-flash"
        )

        val service = AiService()
        val chunks = service.streamChat(
            profile = profile,
            history = emptyList(),
            userPrompt = "續寫兩句",
            chapterTitle = "第一章",
            chapterContent = "沈硯推開窗。",
            contextMode = AiContextMode.CURRENT_CHAPTER
        ).toList()

        assertEquals("夜雨敲窗，青燈如豆。", chunks.joinToString(""))

        val recorded = server.takeRequest()
        assertTrue(recorded.path!!.contains("/v1beta/models/gemini-2.5-flash:streamGenerateContent?alt=sse"))
        val requestJson = recorded.body.readUtf8()
        assertTrue(requestJson.contains("沈硯推開窗"))
    }

    @Test
    fun `streams tokens from OpenAI-compatible SSE endpoint`() = runTest {
        val sseBody = listOf(
            """data: {"choices":[{"delta":{"content":"風起於青萍之末，"}}]}""",
            "",
            """data: {"choices":[{"delta":{"content":"浪成於微瀾之間。"}}]}""",
            "",
            "data: [DONE]",
            ""
        ).joinToString("\n")

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "text/event-stream")
                .setBody(sseBody)
        )

        val profile = AiProfile(
            id = "test-openai",
            name = "DeepSeek Test",
            providerType = AiProviderType.OPENAI_COMPATIBLE,
            baseUrl = server.url("/v1").toString().trimEnd('/'),
            apiKey = "sk-test-token",
            modelName = "deepseek-chat"
        )

        val service = AiService()
        val chunks = service.streamChat(
            profile = profile,
            history = emptyList(),
            userPrompt = "潤色這句",
            selectedText = "風從草間吹起。",
            contextMode = AiContextMode.SELECTED_TEXT
        ).toList()

        assertEquals("風起於青萍之末，浪成於微瀾之間。", chunks.joinToString(""))

        val recorded = server.takeRequest()
        assertEquals("/v1/chat/completions", recorded.path)
        assertEquals("Bearer sk-test-token", recorded.getHeader("Authorization"))
        assertTrue(recorded.body.readUtf8().contains("風從草間吹起"))
    }
}
