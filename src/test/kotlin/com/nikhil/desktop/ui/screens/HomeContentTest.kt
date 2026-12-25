package com.nikhil.desktop.ui.screens

import com.nikhil.desktop.model.DesktopTrack
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeContentTest {

    private fun track(id: String) = DesktopTrack(
        id = id,
        title = "Track $id",
        artists = listOf(DesktopTrack.DesktopArtist(id = "a", name = "Artist")),
    )

    @Test
    fun freshUserGetsWelcomeHierarchyAndNoSections() {
        val content = buildHomeContent(emptyList(), emptyList())
        assertTrue(content.isFresh)
        assertTrue(content.listenAgain.isEmpty())
        assertTrue(content.savedSongs.isEmpty())
        assertTrue(content.recentQueue.isEmpty())
        assertTrue(content.savedQueue.isEmpty())
    }

    @Test
    fun recentHistoryFillsListenAgainAndKeepsFullQueue() {
        val recent = (1..20).map { track("r$it") }
        val content = buildHomeContent(recent, emptyList())
        assertFalse(content.isFresh)
        assertEquals(12, content.listenAgain.size)
        assertEquals(20, content.recentQueue.size, "click queue must use the full history list")
        assertEquals("r1", content.listenAgain.first().id)
        assertTrue(content.savedSongs.isEmpty())
    }

    @Test
    fun savedOnlyUserStillGetsRealHomeContent() {
        val saved = (1..12).map { track("s$it") }
        val content = buildHomeContent(emptyList(), saved)
        assertFalse(content.isFresh)
        assertTrue(content.listenAgain.isEmpty())
        assertEquals(8, content.savedSongs.size)
        assertEquals(12, content.savedQueue.size)
        assertEquals("s1", content.savedSongs.first().id)
    }

    @Test
    fun bothSectionsAndDuplicatesAreRemoved() {
        val recent = listOf(track("a"), track("a"), track("b"))
        val saved = listOf(track("b"), track("c"))
        val content = buildHomeContent(recent, saved)
        assertFalse(content.isFresh)
        assertEquals(listOf("a", "b"), content.listenAgain.map { it.id })
        assertEquals(listOf("b", "c"), content.savedSongs.map { it.id })
        assertEquals(listOf("a", "b"), content.recentQueue.map { it.id })
        assertEquals(listOf("b", "c"), content.savedQueue.map { it.id })
    }

    @Test
    fun listenAgainRanksByRealPlayCountThenRecency() {
        val recent = listOf(track("new"), track("liked"), track("most"))
        val counts = mapOf("new" to 1, "liked" to 3, "most" to 7)
        val content = buildHomeContent(recent, emptyList(), counts)
        assertEquals(listOf("most", "liked", "new"), content.listenAgain.map { it.id })
    }

    @Test
    fun relativePlayedLabelFormatsRealTimestamps() {
        val now = 1_800_000_000_000L
        val zone = ZoneId.of("UTC")
        assertEquals("just now", relativePlayedLabel(now - 20_000L, now, zone))
        assertEquals("5 min ago", relativePlayedLabel(now - 5 * 60_000L, now, zone))
        assertEquals("2 h ago", relativePlayedLabel(now - 2 * 3_600_000L, now, zone))
        assertEquals("Yesterday", relativePlayedLabel(now - 30 * 3_600_000L, now, zone))
        assertTrue(relativePlayedLabel(now - 5 * 86_400_000L, now, zone).matches(Regex("\\d{1,2} \\w{3}")))
    }
}
