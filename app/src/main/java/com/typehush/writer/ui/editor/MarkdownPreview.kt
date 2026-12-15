package com.typehush.writer.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.typehush.writer.data.model.EditorSettings
import com.typehush.writer.ui.theme.TypeHushPalette
import com.typehush.writer.ui.theme.LocalTypeHushPalette
import com.typehush.writer.ui.theme.toComposeFontFamily

internal sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class BlockQuote(val text: String) : MarkdownBlock
    data class BulletItem(val marker: String, val text: String) : MarkdownBlock
    data class CodeBlock(val code: String) : MarkdownBlock
    data object Divider : MarkdownBlock
}

internal object MarkdownBlockParser {
    private val headingRegex = Regex("^(#{1,4})\\s+(.*)$")
    private val orderedListRegex = Regex("^(\\d+\\.)\\s+(.*)$")

    fun parse(markdown: String): List<MarkdownBlock> {
        val lines = markdown.lines()
        val blocks = mutableListOf<MarkdownBlock>()
        var i = 0
        while (i < lines.size) {
            val raw = lines[i]
            val trimmed = raw.trim()
            when {
                trimmed.isEmpty() -> i++

                trimmed.startsWith("```") -> {
                    val codeLines = mutableListOf<String>()
                    i++
                    while (i < lines.size && !lines[i].trim().startsWith("```")) {
                        codeLines.add(lines[i])
                        i++
                    }
                    if (i < lines.size) i++
                    blocks.add(MarkdownBlock.CodeBlock(codeLines.joinToString("\n")))
                }

                trimmed == "---" || trimmed == "***" || trimmed == "___" -> {
                    blocks.add(MarkdownBlock.Divider)
                    i++
                }

                headingRegex.matches(trimmed) -> {
                    val match = headingRegex.matchEntire(trimmed)!!
                    blocks.add(
                        MarkdownBlock.Heading(
                            level = match.groupValues[1].length,
                            text = match.groupValues[2]
                        )
                    )
                    i++
                }

                trimmed.startsWith(">") -> {
                    val quoteLines = mutableListOf<String>()
                    while (i < lines.size && lines[i].trim().startsWith(">")) {
                        quoteLines.add(lines[i].trim().removePrefix(">").trimStart())
                        i++
                    }
                    blocks.add(MarkdownBlock.BlockQuote(quoteLines.joinToString("\n")))
                }

                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    blocks.add(MarkdownBlock.BulletItem("•", trimmed.drop(2)))
                    i++
                }

                orderedListRegex.matches(trimmed) -> {
                    val match = orderedListRegex.matchEntire(trimmed)!!
                    blocks.add(MarkdownBlock.BulletItem(match.groupValues[1], match.groupValues[2]))
                    i++
                }

                else -> {
                    // Preserve each novel paragraph line nicely (important for Chinese novels where single newline = paragraph)
                    blocks.add(MarkdownBlock.Paragraph(raw))
                    i++
                }
            }
        }
        return blocks
    }
}

@Composable
fun MarkdownNovelPreview(
    markdown: String,
    editorSettings: EditorSettings,
    modifier: Modifier = Modifier
) {
    val palette = LocalTypeHushPalette.current
    val fontFamily = editorSettings.fontFamily.toComposeFontFamily()
    val blocks = remember(markdown) { MarkdownBlockParser.parse(markdown) }
    val baseSize = editorSettings.fontSizeSp
    val lineHeight = (baseSize * editorSettings.lineHeightMultiplier).sp

    SelectionContainer {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (blocks.isEmpty()) {
                Text(
                    text = "此章節尚無內容……",
                    color = palette.inkSecondary,
                    fontSize = baseSize.sp,
                    fontFamily = fontFamily
                )
            }
            for (block in blocks) {
                when (block) {
                    is MarkdownBlock.Heading -> {
                        val headingSize = when (block.level) {
                            1 -> (baseSize * 1.48f).sp
                            2 -> (baseSize * 1.28f).sp
                            3 -> (baseSize * 1.14f).sp
                            else -> (baseSize * 1.05f).sp
                        }
                        Spacer(modifier = Modifier.height(if (block.level == 1) 8.dp else 4.dp))
                        Text(
                            text = parseInlineMarkdown(block.text, palette),
                            style = TextStyle(
                                color = palette.inkPrimary,
                                fontSize = headingSize,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily,
                                lineHeight = (headingSize.value * 1.35f).sp
                            )
                        )
                    }

                    is MarkdownBlock.Paragraph -> {
                        Text(
                            text = parseInlineMarkdown(block.text, palette),
                            style = TextStyle(
                                color = palette.inkPrimary,
                                fontSize = baseSize.sp,
                                fontFamily = fontFamily,
                                lineHeight = lineHeight
                            )
                        )
                    }

                    is MarkdownBlock.BlockQuote -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.surfaceElevated)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(22.dp)
                                    .background(palette.quoteBar, RoundedCornerShape(2.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = parseInlineMarkdown(block.text, palette),
                                style = TextStyle(
                                    color = palette.inkSecondary,
                                    fontSize = (baseSize * 0.94f).sp,
                                    fontFamily = fontFamily,
                                    fontStyle = FontStyle.Italic,
                                    lineHeight = lineHeight
                                )
                            )
                        }
                    }

                    is MarkdownBlock.BulletItem -> {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = block.marker,
                                color = palette.accent,
                                fontSize = baseSize.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Text(
                                text = parseInlineMarkdown(block.text, palette),
                                style = TextStyle(
                                    color = palette.inkPrimary,
                                    fontSize = baseSize.sp,
                                    fontFamily = fontFamily,
                                    lineHeight = lineHeight
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    is MarkdownBlock.CodeBlock -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.codeBackground)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = block.code,
                                style = TextStyle(
                                    color = palette.inkPrimary,
                                    fontSize = (baseSize * 0.85f).sp,
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = (baseSize * 1.25f).sp
                                )
                            )
                        }
                    }

                    MarkdownBlock.Divider -> {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = palette.divider,
                            thickness = 1.dp
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(120.dp))
        }
    }
}

private fun parseInlineMarkdown(text: String, palette: TypeHushPalette): AnnotatedString {
    return buildAnnotatedString {
        var idx = 0
        while (idx < text.length) {
            when {
                text.startsWith("**", idx) -> {
                    val end = text.indexOf("**", idx + 2)
                    if (end > idx + 2) {
                        pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                        append(text.substring(idx + 2, end))
                        pop()
                        idx = end + 2
                    } else {
                        append("**")
                        idx += 2
                    }
                }

                text.startsWith("~~", idx) -> {
                    val end = text.indexOf("~~", idx + 2)
                    if (end > idx + 2) {
                        pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = palette.inkSecondary))
                        append(text.substring(idx + 2, end))
                        pop()
                        idx = end + 2
                    } else {
                        append("~~")
                        idx += 2
                    }
                }

                text[idx] == '*' && !text.startsWith("**", idx) -> {
                    val end = text.indexOf('*', idx + 1)
                    if (end > idx + 1) {
                        pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                        append(text.substring(idx + 1, end))
                        pop()
                        idx = end + 1
                    } else {
                        append('*')
                        idx++
                    }
                }

                text[idx] == '`' -> {
                    val end = text.indexOf('`', idx + 1)
                    if (end > idx + 1) {
                        pushStyle(
                            SpanStyle(
                                fontFamily = FontFamily.Monospace,
                                background = palette.codeBackground,
                                color = palette.accent
                            )
                        )
                        append(" ${text.substring(idx + 1, end)} ")
                        pop()
                        idx = end + 1
                    } else {
                        append('`')
                        idx++
                    }
                }

                else -> {
                    append(text[idx])
                    idx++
                }
            }
        }
    }
}
