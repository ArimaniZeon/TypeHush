package com.typehush.writer.data.model

import java.util.UUID

enum class ChatRole {
    USER,
    ASSISTANT
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: ChatRole,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isStreaming: Boolean = false,
    val error: String? = null
)

enum class AiContextMode(val label: String) {
    NONE("純對話"),
    CURRENT_CHAPTER("當前章節"),
    SELECTED_TEXT("選中段落")
}

enum class AiQuickAction(val label: String, val promptTemplate: String) {
    CONTINUE_WRITING(
        "續寫下文",
        "請承接上下文的文風、節奏與視角，自然續寫約 400–600 字的後續情節。直接輸出小說正文即可。"
    ),
    POLISH(
        "潤色文筆",
        "請在不改變原本劇情與意思的前提下，潤色這段文字的語句節奏、感官描寫與文學張力，直接給出潤色後的版本。"
    ),
    EXPAND_SCENE(
        "擴寫描寫",
        "請為當前場景補充環境氛圍、人物神態動作與心理活動，讓畫面更具沉浸感。"
    ),
    CHECK_LOGIC(
        "邏輯檢查",
        "請以資深編輯的角度，檢查這段內容在時間線、人物動機、情節連貫性與節奏上是否有漏洞或可改進之處。"
    ),
    OUTLINE(
        "後續大綱",
        "請根據現有劇情，提供 3 個不同走向的後續章節大綱選項（每個約 100 字），並標明各自的戲劇衝突。"
    )
}
