package com.nikhil.desktop.github

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GitHubMarkdownTest {

    @Test
    fun parseHeadings() {
        val blocks = parseMarkdown("# Heading 1\n## Heading 2\n### Heading 3")
        assertEquals(3, blocks.size)
        assertEquals("Heading 1", (blocks[0] as MarkdownBlock.Heading).text)
        assertEquals(1, (blocks[0] as MarkdownBlock.Heading).level)
        assertEquals("Heading 2", (blocks[1] as MarkdownBlock.Heading).text)
        assertEquals(2, (blocks[1] as MarkdownBlock.Heading).level)
        assertEquals("Heading 3", (blocks[2] as MarkdownBlock.Heading).text)
        assertEquals(3, (blocks[2] as MarkdownBlock.Heading).level)
    }

    @Test
    fun parseCodeBlocks() {
        val blocks = parseMarkdown("```\ncode here\n```")
        assertEquals(1, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.CodeBlock)
        assertEquals("code here", (blocks[0] as MarkdownBlock.CodeBlock).text)
    }

    @Test
    fun parseListItems() {
        val blocks = parseMarkdown("- item 1\n- item 2")
        assertEquals(2, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.ListItem)
        assertEquals("item 1", (blocks[0] as MarkdownBlock.ListItem).text)
        assertEquals("item 2", (blocks[1] as MarkdownBlock.ListItem).text)
    }

    @Test
    fun parseParagraphs() {
        val blocks = parseMarkdown("Just a paragraph.")
        assertEquals(1, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.Paragraph)
        assertEquals("Just a paragraph.", (blocks[0] as MarkdownBlock.Paragraph).text)
    }

    @Test
    fun parseMixedContent() {
        val markdown = "# Title\n\nSome text.\n- list item\n- another item\n\n```\ncode block\n```"
        val blocks = parseMarkdown(markdown)
        assertEquals(5, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.Heading)
        assertTrue(blocks[1] is MarkdownBlock.Paragraph)
        assertTrue(blocks[2] is MarkdownBlock.ListItem)
        assertTrue(blocks[3] is MarkdownBlock.ListItem)
        assertTrue(blocks[4] is MarkdownBlock.CodeBlock)
    }

    @Test
    fun markdownStripsHTML() {
        // HTML tags should not be rendered as HTML - they should appear as text
        val blocks = parseMarkdown("<script>alert('xss')</script>")
        assertEquals(1, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.Paragraph)
        assertEquals("<script>alert('xss')</script>", (blocks[0] as MarkdownBlock.Paragraph).text)
    }

    @Test
    fun parseInlineReturnsSpans() {
        val spans = parseInline("This is **bold** text", Color(0xFFC7F36B.toInt()))
        assertNotNull(spans)
    }

    @Test
    fun buildInlineReturnsAnnotatedString() {
        val annotated = buildInline("Hello world", Color(0xFFC7F36B.toInt()))
        assertNotNull(annotated)
        assertEquals("Hello world", annotated.text)
    }
}
