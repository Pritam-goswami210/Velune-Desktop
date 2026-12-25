package com.nikhil.desktop.player

import com.nikhil.desktop.model.DesktopTrack
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QueueManagerTest {

    private fun track(id: String) = DesktopTrack(
        id = id,
        title = "Track $id",
        artists = listOf(DesktopTrack.DesktopArtist(id = "a-$id", name = "Artist $id")),
    )

    private fun queueOf(vararg ids: String): Pair<QueueManager, List<DesktopTrack>> {
        val tracks = ids.map(::track)
        val q = QueueManager(Random(42))
        q.setQueue(tracks, 0)
        return q to tracks
    }

    @Test
    fun setQueueHonoursStartIndexAndBoundsChecks() {
        val tracks = listOf(track("a"), track("b"), track("c"))
        val q = QueueManager()
        q.setQueue(tracks, 1)
        assertEquals("b", q.currentTrack?.id)
        assertEquals(1, q.currentIndex.value)
        q.setQueue(tracks, 99)
        assertNull(q.currentTrack)
        assertEquals(-1, q.currentIndex.value)
        q.setQueue(emptyList(), 0)
        assertNull(q.currentTrack)
    }

    @Test
    fun nextWrapsOnlyWithRepeatAllAndStopsWithRepeatOff() {
        val (q, _) = queueOf("a", "b", "c")
        assertEquals(RepeatMode.OFF, q.repeatMode.value)
        assertEquals("b", q.next()?.id)
        assertEquals("c", q.next()?.id)
        assertNull(q.next())
        assertEquals("c", q.currentTrack?.id)

        q.setRepeatMode(RepeatMode.ALL)
        assertEquals("a", q.next()?.id)
        assertEquals("b", q.next()?.id)

        q.setRepeatMode(RepeatMode.OFF)
        q.moveTo(0)
        assertEquals("b", q.next()?.id)
    }

    @Test
    fun repeatOneReplaysOnlyOnNaturalCompletionManualSkipAdvances() {
        val (q, _) = queueOf("a", "b")
        q.setRepeatMode(RepeatMode.ONE)
        assertEquals("a", q.next(autoComplete = true)?.id)
        assertEquals("a", q.currentTrack?.id)
        assertEquals("b", q.next(autoComplete = false)?.id)
        assertEquals("b", q.next(autoComplete = true)?.id)
        assertEquals("b", q.currentTrack?.id)
    }

    @Test
    fun cycleRepeatModeOrderIsOffAllOne() {
        val (q, _) = queueOf("a")
        assertEquals(RepeatMode.ALL, q.cycleRepeatMode())
        assertEquals(RepeatMode.ONE, q.cycleRepeatMode())
        assertEquals(RepeatMode.OFF, q.cycleRepeatMode())
    }

    @Test
    fun previousStaysAtStartWhenRepeatOffAndWrapsWhenRepeatAll() {
        val (q, _) = queueOf("a", "b", "c")
        assertEquals("a", q.previous()?.id)
        q.moveTo(2)
        assertEquals("b", q.previous()?.id)
        assertEquals("a", q.previous()?.id)
        assertEquals("a", q.previous()?.id)

        q.moveTo(0)
        q.setRepeatMode(RepeatMode.ALL)
        assertEquals("c", q.previous()?.id)
        assertTrue(q.currentIndex.value == 2)
    }

    @Test
    fun nextOnEmptyQueueReturnsNull() {
        val q = QueueManager()
        assertNull(q.next())
        assertNull(q.previous())
        assertEquals(-1, q.currentIndex.value)
        assertNull(q.currentTrack)
    }

    @Test
    fun shuffleKeepsCurrentTrackFirstAndVisitsEveryTrackOnce() {
        val (q, _) = queueOf("a", "b", "c", "d", "e")
        q.moveTo(2) // c
        assertTrue(q.toggleShuffle())
        assertTrue(q.shuffleEnabled.value)
        assertEquals("c", q.currentTrack?.id)

        val visited = mutableListOf("c")
        while (true) {
            val next = q.next() ?: break
            visited += next.id
        }
        assertEquals(listOf("a", "b", "c", "d", "e"), visited.sorted())
        assertEquals(5, visited.size)
        assertEquals("c", visited.first())

        // Toggling shuffle off restores linear order from the current track.
        q.moveTo(3)
        assertFalse(q.toggleShuffle())
        assertEquals("e", q.next()?.id)
    }

    @Test
    fun shuffleWithUnsetCurrentStartsAtFirstShuffledTrack() {
        val q = QueueManager(Random(7))
        q.setShuffleEnabled(true)
        q.setQueue(listOf(track("a"), track("b"), track("c")))
        assertEquals(0, q.currentIndex.value)
        val visited = mutableListOf("a")
        while (true) {
            visited += q.next()?.id ?: break
        }
        assertEquals(3, visited.size)
        assertEquals(setOf("a", "b", "c"), visited.toSet())
    }

    @Test
    fun playNextInsertsAfterCurrent() {
        val (q, _) = queueOf("a", "b", "c")
        q.moveTo(0)
        q.playNext(listOf(track("x"), track("y")))
        assertEquals(listOf("a", "x", "y", "b", "c"), q.queue.value.map { it.id })
        assertEquals("a", q.currentTrack?.id)
        assertEquals("x", q.next()?.id)
        assertEquals("y", q.next()?.id)

        val empty = QueueManager()
        empty.playNext(listOf(track("only")))
        assertEquals(listOf("only"), empty.queue.value.map { it.id })
        assertEquals(0, empty.currentIndex.value)
    }

    @Test
    fun addTracksAppendsAndPlayNowSelectsLastAdded() {
        val (q, _) = queueOf("a")
        q.addTracks(listOf(track("b"), track("c")))
        assertEquals(listOf("a", "b", "c"), q.queue.value.map { it.id })
        assertEquals("a", q.currentTrack?.id)
        q.addTracks(listOf(track("d")), playNow = true)
        assertEquals("d", q.currentTrack?.id)
        assertEquals(3, q.currentIndex.value)
    }

    @Test
    fun addTracksToIdleQueueStartsAtFirstAdded() {
        val q = QueueManager()
        q.addTracks(listOf(track("a"), track("b")))
        assertEquals(0, q.currentIndex.value)
        assertEquals("a", q.currentTrack?.id)
        q.addTracks(emptyList(), playNow = true)
        assertEquals("a", q.currentTrack?.id)
    }

    @Test
    fun removeAtBoundsAndCurrentTracking() {
        val (q, _) = queueOf("a", "b", "c", "d")
        q.moveTo(2) // c
        assertFalse(q.removeAt(-1))
        assertFalse(q.removeAt(4))
        assertTrue(q.removeAt(0)) // remove before current
        assertEquals(listOf("b", "c", "d"), q.queue.value.map { it.id })
        assertEquals("c", q.currentTrack?.id)
        assertEquals(1, q.currentIndex.value)

        assertTrue(q.removeAt(1)) // remove current -> next takes its place
        assertEquals(listOf("b", "d"), q.queue.value.map { it.id })
        assertEquals("d", q.currentTrack?.id)

        assertTrue(q.removeAt(1)) // remove current at end -> clamp to last
        assertEquals("b", q.currentTrack?.id)
        assertEquals(0, q.currentIndex.value)

        assertTrue(q.removeAt(0))
        assertTrue(q.queue.value.isEmpty())
        assertEquals(-1, q.currentIndex.value)
        assertNull(q.currentTrack)
    }

    @Test
    fun clearResetsEverything() {
        val (q, _) = queueOf("a", "b")
        q.setShuffleEnabled(true)
        q.clear()
        assertTrue(q.queue.value.isEmpty())
        assertEquals(-1, q.currentIndex.value)
        assertNull(q.currentTrack)
        assertNull(q.next())
        assertNull(q.previous())
    }

    @Test
    fun moveReordersAndKeepsCurrentTrackSelected() {
        val (q, _) = queueOf("a", "b", "c", "d")
        q.moveTo(1) // b
        assertTrue(q.move(3, 0)) // d to front: d,a,b,c
        assertEquals(listOf("d", "a", "b", "c"), q.queue.value.map { it.id })
        assertEquals("b", q.currentTrack?.id)
        assertEquals(2, q.currentIndex.value)

        assertTrue(q.move(0, 3)) // d to back: a,b,c,d
        assertEquals(listOf("a", "b", "c", "d"), q.queue.value.map { it.id })
        assertEquals("b", q.currentTrack?.id)
        assertEquals(1, q.currentIndex.value)

        assertFalse(q.move(1, 1))
        assertFalse(q.move(-1, 0))
        assertFalse(q.move(0, 9))
        assertEquals(listOf("a", "b", "c", "d"), q.queue.value.map { it.id })
    }

    @Test
    fun moveToIgnoresInvalidIndex() {
        val (q, _) = queueOf("a", "b")
        q.moveTo(1)
        q.moveTo(5)
        q.moveTo(-2)
        assertEquals("b", q.currentTrack?.id)
    }
}
