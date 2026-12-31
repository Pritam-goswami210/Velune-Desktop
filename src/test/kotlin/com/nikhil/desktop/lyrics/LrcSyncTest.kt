package com.nikhil.desktop.lyrics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class LrcSyncTest {

    @Test
    fun parsesSupportedTimestampFormats() {
        val lines = parseLrc(
            """
            [00:01] whole
            [00:02.5] tenth
            [00:03.25] hundredth
            [00:04.123] thousandth
            [01:02:05.50] hour
            """.trimIndent(),
        )
        assertEquals(
            listOf(1_000L, 2_500L, 3_250L, 4_123L, 3_725_500L),
            lines.map { it.offsetMs },
        )
    }

    @Test
    fun appliesPositiveAndNegativeOffsetMetadata() {
        val positive = parseLrc("[offset:+500]\n[00:10.00] line")
        val negative = parseLrc("[offset:-500]\n[00:10.00] line")
        assertEquals(10_500L, positive.single().offsetMs)
        assertEquals(9_500L, negative.single().offsetMs)
    }

    @Test
    fun supportsMultipleTimestampsAndDuplicateOffsets() {
        val lines = parseLrc(
            """
            [00:10.00][00:30.00] chorus
            [00:20.00] first
            [00:20.00] second
            """.trimIndent(),
        )
        assertEquals(listOf(10_000L, 20_000L, 20_000L, 30_000L), lines.map { it.offsetMs })
        assertEquals(listOf("chorus", "first", "second", "chorus"), lines.map { it.text })
    }

    @Test
    fun duplicateTimestampsResolveDeterministicallyToLastLine() {
        val lines = parseLrc("[00:10.00] first\n[00:10.00] second\n[00:20.00] third")
        assertEquals(1, currentLineIndexFor(lines, 10_000L))
    }

    @Test
    fun blankTimedLinesAreIgnored() {
        val lines = parseLrc("[00:01.00] one\n[00:05.00]\n[00:09.00] two")
        assertEquals(listOf("one", "two"), lines.map { it.text })
        assertEquals(0, currentLineIndexFor(lines, 5_000L))
        assertEquals(1, currentLineIndexFor(lines, 9_000L))
    }

    @Test
    fun activeLineFollowsPlaybackPositionBoundaries() {
        val lines = parseLrc("[00:05.00] a\n[00:10.00] b\n[00:15.00] c")
        assertEquals(-1, currentLineIndexFor(lines, 4_999L), "before first")
        assertEquals(0, currentLineIndexFor(lines, 5_000L), "exactly at timestamp")
        assertEquals(0, currentLineIndexFor(lines, 9_999L), "immediately before next")
        assertEquals(1, currentLineIndexFor(lines, 10_000L), "between timestamps")
        assertEquals(1, currentLineIndexFor(lines, 14_999L), "just before third")
        assertEquals(2, currentLineIndexFor(lines, 15_000L), "immediately after next")
        assertEquals(2, currentLineIndexFor(lines, 999_000L), "far forward")
    }

    @Test
    fun forwardAndBackwardSeeksMoveActiveLineBothWays() {
        val lines = parseLrc("[00:01.00] a\n[00:11.00] b\n[00:21.00] c\n[00:31.00] d")
        assertEquals(0, currentLineIndexFor(lines, 2_000L))
        assertEquals(3, currentLineIndexFor(lines, 40_000L), "forward seek")
        assertEquals(1, currentLineIndexFor(lines, 12_000L), "backward seek")
        assertEquals(1, currentLineIndexFor(lines, 12_000L), "paused position is stable")
    }

    @Test
    fun mixedScriptLyricsArePreservedVerbatimInOrder() {
        val lrc = """
            [00:01.00] English opening line
            [00:02.00] நான் உன்னை நேசிக்கிறேன்
            [00:03.00] నేను నిన్ను ప్రేమిస్తున్నాను
            [00:04.00] මම ඔයාට ආදරෙයි
            [00:05.00] वापस English chorus — with punctuation!
        """.trimIndent()
        val lines = parseLrc(lrc)
        assertEquals(
            listOf(
                "English opening line",
                "நான் உன்னை நேசிக்கிறேன்",
                "నేను నిన్ను ప్రేమిస్తున్నాను",
                "මම ඔයාට ආදරෙයි",
                "वापस English chorus — with punctuation!",
            ),
            lines.map { it.text },
        )
        assertTrue(lines.size == 5)
    }

    @Test
    fun differentRecordingsShareTitleButNotIdentity() {
        fun t(id: String, album: String?, durationMs: Long) = com.nikhil.desktop.model.DesktopTrack(
            id = id,
            title = "One Sun One Moon",
            artists = listOf(com.nikhil.desktop.model.DesktopTrack.DesktopArtist(id = "a1", name = "Artist")),
            durationMs = durationMs,
            album = album?.let { com.nikhil.desktop.model.DesktopTrack.DesktopAlbum(id = "al", title = it) },
        )
        val studio = t("v1", "Album A", 240_000)
        val live = t("v2", "Album B", 300_000)
        val variant = t("v1", "Album A", 241_000)
        assertNotEquals(lyricsTrackKey(studio), lyricsTrackKey(live))
        assertNotEquals(lyricsTrackKey(studio), lyricsTrackKey(variant))
        assertEquals(lyricsTrackKey(studio), lyricsTrackKey(studio.copy()))
    }
}
