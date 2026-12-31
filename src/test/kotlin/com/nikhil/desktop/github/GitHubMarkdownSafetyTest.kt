package com.nikhil.desktop.github

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GitHubMarkdownSafetyTest {

    private val color = Color.Green

    @Test
    fun parsesLinksBoldItalicAndStripsMarkers() {
        val blocks = parseMarkdown("# Title\n\n**Bold** and *italic* [release](https://github.com/o/r)\n\n- item")
        assertEquals(3, blocks.size)
        assertEquals(MarkdownBlock.Heading(1, "Title"), blocks[0])
        val pieces = parseInlinePieces((blocks[1] as MarkdownBlock.Paragraph).text, color)
        assertEquals("Bold", pieces[0].text)
        assertEquals(" and ", pieces[1].text)
        assertEquals("italic", pieces[2].text)
        assertEquals(" ", pieces[3].text)
        assertEquals("release", pieces[4].text)
        assertEquals("https://github.com/o/r", pieces[4].linkUrl)
        assertEquals("item", (blocks[2] as MarkdownBlock.ListItem).text)
    }

    @Test
    fun malformedAndHostileMarkdownNeverThrows() {
        val inputs = listOf(
            "", "[", "[]()", "[x](", "[x](javascript:alert(1))", "[x](file:///C:/secret)",
            "**", "****", "*a", "**a", "[a](https://github.com) [b](http://evil.example)",
            "![img](https://evil.example/x)", "<script>alert(1)</script>",
            "`code` ```fence\nline\n```", "a".repeat(MAX_MARKDOWN_CHARS + 5000),
        )
        for (input in inputs) {
            val blocks = parseMarkdown(input)
            for (block in blocks) {
                val text = when (block) {
                    is MarkdownBlock.Heading -> block.text
                    is MarkdownBlock.CodeBlock -> block.text
                    is MarkdownBlock.ListItem -> block.text
                    is MarkdownBlock.Paragraph -> block.text
                }
                val spans = parseInline(text, color)
                assertTrue(spans.all { it.start >= 0 && it.end <= text.length && it.start < it.end }, "bad span for $input")
                buildInline(text, color, onLinkClick = {})
            }
        }
    }

    @Test
    fun unsafeLinkTargetsAreNotClickable() {
        val pieces = parseInlinePieces("[click](javascript:alert(1)) and [ok](https://github.com/o/r)", color)
        assertTrue(pieces.none { it.linkUrl?.startsWith("javascript") == true })
        assertTrue(pieces.any { it.linkUrl == "https://github.com/o/r" })
    }
}
