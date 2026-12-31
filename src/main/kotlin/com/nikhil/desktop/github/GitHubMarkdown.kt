package com.nikhil.desktop.github

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneSpacing
import com.nikhil.desktop.ui.theme.VeluneType

/** Upper bound on Markdown parsed/rendered so untrusted release notes cannot freeze the UI. */
const val MAX_MARKDOWN_CHARS = 200_000

/** Upper bound for a single inline run (list item / paragraph). */
private const val MAX_INLINE_CHARS = 4_000

/**
 * Safe Markdown renderer for GitHub release notes.
 *
 * Supports headings (#-###), fenced code blocks, unordered lists, bold, italic and
 * HTTPS links. Raw HTML is never interpreted; it stays literal text. Link targets
 * must be absolute HTTPS URLs (javascript:, file:, data: and http: links are dropped).
 * Malformed or oversized input degrades to plain text without throwing.
 */
@Composable
fun GitHubMarkdown(
    markdown: String,
    modifier: Modifier = Modifier,
    onLinkClick: ((String) -> Unit)? = null,
    linkColor: Color = VelunePalette.Accent,
) {
    val blocks = parseMarkdown(markdown)
    Column(modifier = modifier) {
        blocks.forEachIndexed { index, block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    val headingStyle = when (block.level) {
                        1 -> VeluneType.ScreenTitle
                        2 -> VeluneType.Heading
                        3 -> VeluneType.Subheading
                        else -> TextStyle(
                            fontFamily = VeluneType.Default,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = block.text,
                        style = headingStyle,
                        color = VelunePalette.OnSurface,
                        modifier = Modifier.padding(
                            start = 0.dp,
                            top = if (index == 0) 0.dp else VeluneSpacing.lg,
                            end = 0.dp,
                            bottom = VeluneSpacing.sm,
                        ),
                    )
                }
                is MarkdownBlock.CodeBlock -> {
                    Text(
                        text = block.text,
                        style = VeluneType.Timestamp,
                        color = VelunePalette.TextSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = VeluneSpacing.md,
                                top = VeluneSpacing.sm,
                                end = VeluneSpacing.md,
                                bottom = VeluneSpacing.md,
                            )
                            .background(VelunePalette.SurfaceElev),
                    )
                }
                is MarkdownBlock.ListItem -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = VeluneSpacing.md, top = VeluneSpacing.xxs, bottom = VeluneSpacing.xxs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "\u2022",
                            style = TextStyle(
                                fontFamily = VeluneType.Default,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Normal,
                            ),
                            color = VelunePalette.TextSecondary,
                            modifier = Modifier.width(12.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = buildInline(block.text, linkColor, onLinkClick),
                            style = TextStyle(
                                fontFamily = VeluneType.Default,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Normal,
                            ),
                            color = VelunePalette.OnSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                is MarkdownBlock.Paragraph -> {
                    Text(
                        text = buildInline(block.text, linkColor, onLinkClick),
                        style = TextStyle(
                            fontFamily = VeluneType.Default,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Normal,
                        ),
                        color = VelunePalette.OnSurface,
                    )
                    Spacer(modifier = Modifier.height(VeluneSpacing.sm))
                }
            }
        }
    }
}

/** Parsed markdown block. */
sealed class MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock()
    data class CodeBlock(val text: String) : MarkdownBlock()
    data class ListItem(val text: String) : MarkdownBlock()
    data class Paragraph(val text: String) : MarkdownBlock()
}

/** Parse markdown text into blocks. Never throws; oversized input is truncated. */
fun parseMarkdown(markdown: String): List<MarkdownBlock> {
    val capped = if (markdown.length > MAX_MARKDOWN_CHARS) {
        markdown.take(MAX_MARKDOWN_CHARS) + "\n\u2026"
    } else {
        markdown
    }
    val lines = capped.lines()
    val blocks = mutableListOf<MarkdownBlock>()
    val codeBuffer = mutableListOf<String>()
    var inCodeBlock = false

    for (line in lines) {
        if (line.trimStart().startsWith("```")) {
            if (!inCodeBlock) {
                inCodeBlock = true
                codeBuffer.clear()
            } else {
                blocks.add(MarkdownBlock.CodeBlock(codeBuffer.joinToString("\n")))
                inCodeBlock = false
                codeBuffer.clear()
            }
            continue
        }
        if (inCodeBlock) {
            codeBuffer.add(line)
            continue
        }

        val trimmed = line.trim()
        when {
            trimmed.startsWith("# ") -> {
                blocks.add(MarkdownBlock.Heading(1, trimmed.substring(2).trim()))
            }
            trimmed.startsWith("### ") -> {
                blocks.add(MarkdownBlock.Heading(3, trimmed.substring(4).trim()))
            }
            trimmed.startsWith("## ") -> {
                blocks.add(MarkdownBlock.Heading(2, trimmed.substring(3).trim()))
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                blocks.add(MarkdownBlock.ListItem(trimmed.substring(2).trim()))
            }
            trimmed.isBlank() -> {
                // Skip blank lines between blocks
            }
            else -> {
                blocks.add(MarkdownBlock.Paragraph(trimmed))
            }
        }
    }
    if (codeBuffer.isNotEmpty()) {
        blocks.add(MarkdownBlock.CodeBlock(codeBuffer.joinToString("\n")))
    }
    return blocks
}

/** Inline style span for bold/italic/link. Offsets refer to the cleaned inline text. */
data class InlineSpan(
    val start: Int,
    val end: Int,
    val style: SpanStyle,
)

/** One cleaned inline run with its style and optional HTTPS link target. */
internal data class InlinePiece(
    val text: String,
    val style: SpanStyle,
    val linkUrl: String? = null,
)

/**
 * Build an AnnotatedString from inline markdown (bold **, italic *, links [](https url)).
 * Markers are removed; unsupported or unsafe constructs remain literal text.
 */
fun buildInline(
    text: String,
    linkColor: Color,
    onLinkClick: ((String) -> Unit)? = null,
): AnnotatedString {
    val pieces = parseInlinePieces(text, linkColor)
    return buildAnnotatedString {
        for (piece in pieces) {
            val start = length
            append(piece.text)
            val end = length
            if (piece.style != SpanStyle()) addStyle(piece.style, start, end)
            val url = piece.linkUrl
            if (url != null && onLinkClick != null) {
                addLink(
                    LinkAnnotation.Url(
                        url = url,
                        styles = TextLinkStyles(style = piece.style),
                        linkInteractionListener = { onLinkClick(url) },
                    ),
                    start = start,
                    end = end,
                )
            }
        }
    }
}

/** Parse inline markdown into style spans relative to the cleaned text. */
internal fun parseInline(text: String, linkColor: Color): List<InlineSpan> {
    val spans = mutableListOf<InlineSpan>()
    var position = 0
    for (piece in parseInlinePieces(text, linkColor)) {
        val start = position
        position += piece.text.length
        val styled = piece.linkUrl != null || piece.style.fontWeight != null || piece.style.fontStyle != null
        if (styled && position > start) {
            spans.add(InlineSpan(start, position, piece.style))
        }
    }
    return spans
}

internal fun parseInlinePieces(text: String, linkColor: Color): List<InlinePiece> {
    if (text.isEmpty()) return emptyList()
    val input = if (text.length > MAX_INLINE_CHARS) text.take(MAX_INLINE_CHARS) + "\u2026" else text
    val pieces = mutableListOf<InlinePiece>()
    val plain = StringBuilder()

    fun flushPlain() {
        if (plain.isNotEmpty()) {
            pieces.add(InlinePiece(plain.toString(), SpanStyle()))
            plain.clear()
        }
    }

    var i = 0
    while (i < input.length) {
        val c = input[i]
        if (c == '*') {
            if (input.startsWith("**", i)) {
                val end = input.indexOf("**", i + 2)
                if (end > i + 2) {
                    flushPlain()
                    pieces.add(
                        InlinePiece(
                            text = input.substring(i + 2, end),
                            style = SpanStyle(fontWeight = FontWeight.Bold),
                        )
                    )
                    i = end + 2
                    continue
                }
            } else {
                val end = input.indexOf('*', i + 1)
                if (end > i + 1 && !input.startsWith("**", end)) {
                    flushPlain()
                    pieces.add(
                        InlinePiece(
                            text = input.substring(i + 1, end),
                            style = SpanStyle(fontStyle = FontStyle.Italic),
                        )
                    )
                    i = end + 1
                    continue
                }
            }
        } else if (c == '[') {
            val closeBracket = input.indexOf(']', i + 1)
            if (closeBracket > i + 1 && closeBracket + 1 < input.length && input[closeBracket + 1] == '(') {
                val closeParen = input.indexOf(')', closeBracket + 2)
                if (closeParen > closeBracket + 2) {
                    val label = input.substring(i + 1, closeBracket)
                    val url = input.substring(closeBracket + 2, closeParen).trim()
                    if (label.isNotEmpty() && isSafeBrowserUrl(url)) {
                        flushPlain()
                        pieces.add(
                            InlinePiece(
                                text = label,
                                style = SpanStyle(
                                    color = linkColor,
                                    textDecoration = TextDecoration.Underline,
                                ),
                                linkUrl = url,
                            )
                        )
                        i = closeParen + 1
                        continue
                    }
                }
            }
        }
        plain.append(c)
        i++
    }
    flushPlain()
    return pieces
}
