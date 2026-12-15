package com.typehush.writer.ui.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.typehush.writer.data.model.AiContextMode
import com.typehush.writer.data.model.AiProfile
import com.typehush.writer.data.model.AiQuickAction
import com.typehush.writer.data.model.ChatMessage
import com.typehush.writer.data.model.ChatRole
import com.typehush.writer.ui.theme.LocalTypeHushPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantSheet(
    profiles: List<AiProfile>,
    activeProfile: AiProfile,
    messages: List<ChatMessage>,
    isGenerating: Boolean,
    contextMode: AiContextMode,
    hasSelection: Boolean,
    selectedCharCount: Int,
    onDismiss: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onSelectContextMode: (AiContextMode) -> Unit,
    onSendMessage: (String) -> Unit,
    onStopGenerating: () -> Unit,
    onClearChat: () -> Unit,
    onInsertAtCursor: (String) -> Unit,
    onReplaceSelection: (String) -> Unit,
    onOpenAiSettings: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current

    var inputText by remember { mutableStateOf("") }
    var profileMenuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(messages.size, messages.lastOrNull()?.content?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.canvasBackground,
        contentColor = palette.inkPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Top bar: Model Switcher + Clear + Settings
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))

                Box(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { profileMenuOpen = true }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = activeProfile.name,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeProfile.modelName,
                                fontSize = 11.sp,
                                color = palette.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = "切換模型",
                            tint = palette.inkSecondary
                        )
                    }

                    DropdownMenu(
                        expanded = profileMenuOpen,
                        onDismissRequest = { profileMenuOpen = false }
                    ) {
                        profiles.forEach { profile ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(profile.name, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${profile.providerType.displayName} · ${profile.modelName}",
                                            fontSize = 11.sp,
                                            color = palette.inkSecondary
                                        )
                                    }
                                },
                                onClick = {
                                    profileMenuOpen = false
                                    onSelectProfile(profile.id)
                                }
                            )
                        }
                    }
                }

                IconButton(onClick = onClearChat) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "清空對話",
                        tint = palette.inkSecondary
                    )
                }
                IconButton(onClick = onOpenAiSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "設定 AI 金鑰",
                        tint = palette.inkSecondary
                    )
                }
            }

            // Context Scope Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = contextMode == AiContextMode.CURRENT_CHAPTER,
                    onClick = { onSelectContextMode(AiContextMode.CURRENT_CHAPTER) },
                    label = { Text("帶入當前章節", fontSize = 12.sp) }
                )
                FilterChip(
                    selected = contextMode == AiContextMode.SELECTED_TEXT,
                    enabled = hasSelection,
                    onClick = { onSelectContextMode(AiContextMode.SELECTED_TEXT) },
                    label = {
                        Text(
                            if (hasSelection) "選中段落 ($selectedCharCount 字)" else "選中段落",
                            fontSize = 12.sp
                        )
                    }
                )
                FilterChip(
                    selected = contextMode == AiContextMode.NONE,
                    onClick = { onSelectContextMode(AiContextMode.NONE) },
                    label = { Text("純對話", fontSize = 12.sp) }
                )
            }

            // Quick Novel Action Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AiQuickAction.entries.forEach { action ->
                    SuggestionChip(
                        onClick = {
                            if (!isGenerating) {
                                onSendMessage(action.promptTemplate)
                            }
                        },
                        label = { Text(action.label, fontSize = 12.sp) }
                    )
                }
            }

            HorizontalDivider(color = palette.divider, modifier = Modifier.padding(top = 4.dp))

            // Message Thread
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Spacer(modifier = Modifier.height(6.dp)) }

                if (messages.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp, horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "隨時與 ${activeProfile.name} 靈感碰撞",
                                    color = palette.inkPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "點上方「續寫下文 / 潤色文筆 / 後續大綱」快速觸發，或在下方直接提問。回覆內容可一鍵插入小說正文。",
                                    color = palette.inkSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp
                                )
                                if (activeProfile.apiKey.isBlank()) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    TextButton(onClick = onOpenAiSettings) {
                                        Text("前往設定填入 API Key →", color = palette.accent, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(messages, key = { it.id }) { msg ->
                        ChatBubble(
                            message = msg,
                            hasSelection = hasSelection,
                            onInsert = { onInsertAtCursor(msg.content) },
                            onReplace = { onReplaceSelection(msg.content) },
                            onCopy = { clipboard.setText(AnnotatedString(msg.content)) }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(8.dp)) }
            }

            HorizontalDivider(color = palette.divider)

            // Prompt Input Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("輸入你的創作想法或指令……", fontSize = 14.sp) },
                    maxLines = 4,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                )

                if (isGenerating) {
                    IconButton(
                        onClick = onStopGenerating,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(palette.accentSoft)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.StopCircle,
                            contentDescription = "停止生成",
                            tint = palette.accent
                        )
                    }
                } else {
                    IconButton(
                        enabled = inputText.isNotBlank(),
                        onClick = {
                            val prompt = inputText.trim()
                            if (prompt.isNotEmpty()) {
                                inputText = ""
                                onSendMessage(prompt)
                            }
                        },
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(
                                if (inputText.isNotBlank()) palette.accent else palette.surfaceElevated
                            )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "發送",
                            tint = if (inputText.isNotBlank()) palette.canvasBackground else palette.inkSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    hasSelection: Boolean,
    onInsert: () -> Unit,
    onReplace: () -> Unit,
    onCopy: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    val isUser = message.role == ChatRole.USER

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(if (isUser) 0.85f else 0.96f)
                .clip(
                    RoundedCornerShape(
                        topStart = 14.dp,
                        topEnd = 14.dp,
                        bottomStart = if (isUser) 14.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 14.dp
                    )
                )
                .background(if (isUser) palette.accentSoft else palette.surfaceElevated)
                .padding(horizontal = 13.dp, vertical = 10.dp)
        ) {
            Column {
                val displayText = when {
                    message.error != null -> "⚠ ${message.error}"
                    message.content.isEmpty() && message.isStreaming -> "思考中……"
                    else -> message.content
                }
                Text(
                    text = displayText,
                    color = if (message.error != null) palette.accent else palette.inkPrimary,
                    fontSize = 14.sp,
                    lineHeight = 22.sp
                )
            }
        }

        // Action row below completed assistant messages
        if (!isUser && !message.isStreaming && message.content.isNotBlank() && message.error == null) {
            Row(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SmallActionChip(
                    icon = Icons.Rounded.AddCircleOutline,
                    label = "插入游標處",
                    onClick = onInsert
                )
                if (hasSelection) {
                    SmallActionChip(
                        icon = Icons.Rounded.FindReplace,
                        label = "替換選中",
                        onClick = onReplace
                    )
                }
                SmallActionChip(
                    icon = Icons.Rounded.ContentCopy,
                    label = "複製",
                    onClick = onCopy
                )
            }
        }
    }
}

@Composable
private fun SmallActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val palette = LocalTypeHushPalette.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(palette.surfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = palette.accent,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            color = palette.inkPrimary,
            fontSize = 12.sp
        )
    }
}
