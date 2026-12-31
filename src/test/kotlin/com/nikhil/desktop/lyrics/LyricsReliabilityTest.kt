package com.nikhil.desktop.lyrics

import com.nikhil.desktop.model.DesktopTrack
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals

class LyricsReliabilityTest {

    private fun track(
        id: String,
        title: String = "Song $id",
        artist: String = "Artist One",
        album: String? = "Album A",
        durationMs: Long = 180_000L,
    ) = DesktopTrack(
        id = id,
        title = title,
        artists = listOf(DesktopTrack.DesktopArtist(id = "a1", name = artist)),
        durationMs = durationMs,
        album = album?.let { DesktopTrack.DesktopAlbum(id = "al1", title = it) },
    )

    private fun result(t: DesktopTrack, plain: String = "plain-${t.id}", synced: String? = "[00:01.00] line-${t.id}") =
        LyricsResult(source = "Fake", plain = plain, synced = synced)

    private class FakeProvider(
        override val name: String = "Fake",
        private val handler: suspend (DesktopTrack) -> LyricsResult?,
    ) : LyricsProvider {
        override suspend fun fetch(track: DesktopTrack): LyricsResult? = handler(track)
    }

    private suspend fun awaitState(
        controller: LyricsController,
        predicate: (LyricsUi) -> Boolean,
    ): LyricsUi = withTimeout(5_000L) {
        while (true) {
            val state = controller.state.value
            if (predicate(state)) return@withTimeout state
            delay(5L)
        }
        @Suppress("UNREACHABLE_CODE")
        controller.state.value
    }

    @Test
    fun lateResponseForOlderTrackNeverOverwritesNewerTrack() = runBlocking {
        val gateA = CompletableDeferred<Unit>()
        val gateB = CompletableDeferred<Unit>()
        val provider = FakeProvider { t ->
            when (t.id) {
                "A" -> {
                    withContext(NonCancellable) { gateA.await() }
                    result(t)
                }
                "B" -> {
                    withContext(NonCancellable) { gateB.await() }
                    result(t)
                }
                else -> null
            }
        }
        val controller = LyricsController(
            scope = this,
            repository = LyricsRepository(ytProvider = provider, lrclibProvider = FakeProvider { null }),
        )
        val a = track("A")
        val b = track("B")

        controller.request(a)
        delay(30)
        controller.request(b)
        gateB.complete(Unit)
        awaitState(controller) { it is LyricsUi.Available && it.trackKey == lyricsTrackKey(b) }

        // A now finishes after B; it must be ignored.
        gateA.complete(Unit)
        delay(200)

        val state = assertIs<LyricsUi.Available>(controller.state.value)
        assertEquals(lyricsTrackKey(b), state.trackKey)
        assertEquals("plain-B", state.result.plain)
    }

    @Test
    fun rapidTrackSwitchAlwaysEndsOnLatestTrack() = runBlocking {
        val provider = FakeProvider { t ->
            // Older tracks are slower; NonCancellable lets them complete late to prove the guard.
            val n = t.id.toInt()
            withContext(NonCancellable) { delay((4 - n).coerceAtLeast(0) * 30L + 20L) }
            result(t)
        }
        val controller = LyricsController(
            scope = this,
            repository = LyricsRepository(ytProvider = provider, lrclibProvider = FakeProvider { null }),
        )
        val tracks = (0..4).map { track("$it") }
        tracks.forEach { controller.request(it) }
        val latest = tracks.last()
        awaitState(controller) { it is LyricsUi.Available && it.trackKey == lyricsTrackKey(latest) }
        delay(200)
        val state = assertIs<LyricsUi.Available>(controller.state.value)
        assertEquals(lyricsTrackKey(latest), state.trackKey)
        assertEquals("plain-4", state.result.plain)
    }

    @Test
    fun duplicateRequestsDuringPendingOrLoadedDoNotRefetch() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val provider = FakeProvider { t ->
            calls++
            withContext(NonCancellable) { gate.await() }
            result(t)
        }
        val controller = LyricsController(
            scope = this,
            repository = LyricsRepository(ytProvider = provider, lrclibProvider = FakeProvider { null }),
        )
        val t = track("A")
        controller.request(t)
        controller.request(t)
        controller.request(t)
        delay(50)
        assertEquals(1, calls)
        assertIs<LyricsUi.Pending>(controller.state.value)

        gate.complete(Unit)
        awaitState(controller) { it is LyricsUi.Available && it.trackKey == lyricsTrackKey(t) }
        controller.request(t)
        delay(50)
        assertEquals(1, calls)
        assertEquals("plain-A", assertIs<LyricsUi.Available>(controller.state.value).result.plain)
    }

    @Test
    fun closingDuringPendingThenReopeningLoadsCorrectTrack() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val provider = FakeProvider { t ->
            calls++
            withContext(NonCancellable) { gate.await() }
            result(t)
        }
        val controller = LyricsController(
            scope = this,
            repository = LyricsRepository(ytProvider = provider, lrclibProvider = FakeProvider { null }),
        )
        val t = track("A")
        controller.request(t)
        delay(30)
        controller.cancel()
        gate.complete(Unit)
        delay(120)
        // The cancelled request must not publish a result after close.
        assertIs<LyricsUi.Pending>(controller.state.value)

        controller.request(t)
        awaitState(controller) { it is LyricsUi.Available && it.trackKey == lyricsTrackKey(t) }
        assertEquals("plain-A", assertIs<LyricsUi.Available>(controller.state.value).result.plain)
        assertEquals(2, calls)
    }

    @Test
    fun reopenAfterClearUsesExactCacheHit() = runBlocking {
        var calls = 0
        val provider = FakeProvider { t ->
            calls++
            result(t)
        }
        val repository = LyricsRepository(ytProvider = provider, lrclibProvider = FakeProvider { null })
        val controller = LyricsController(scope = this, repository = repository)
        val t = track("A")
        controller.request(t)
        awaitState(controller) { it is LyricsUi.Available }
        controller.clear()
        assertIs<LyricsUi.Idle>(controller.state.value)

        controller.request(t)
        awaitState(controller) { it is LyricsUi.Available && it.trackKey == lyricsTrackKey(t) }
        assertEquals(1, calls, "reopening an unchanged recording must hit the exact cache entry")
    }

    @Test
    fun differentRecordingsWithSameTitleNeverShareCache() = runBlocking {
        var calls = 0
        val provider = FakeProvider { t ->
            calls++
            result(t, plain = "plain-${t.id}-${t.durationMs}-${t.album?.title}")
        }
        val repository = LyricsRepository(ytProvider = provider, lrclibProvider = FakeProvider { null })
        val original = track("v1", title = "One Sun One Moon", durationMs = 240_000)
        val live = track("v2", title = "One Sun One Moon", durationMs = 300_000)
        val otherAlbum = original.copy(album = DesktopTrack.DesktopAlbum(id = "al2", title = "Album B"))

        val r1 = repository.lyricsFor(original)!!
        val r2 = repository.lyricsFor(live)!!
        val r3 = repository.lyricsFor(otherAlbum)!!
        assertEquals(3, calls)
        assertNotEquals(r1.plain, r2.plain)
        assertNotEquals(r1.plain, r3.plain)
        // Exact repeat still hits cache.
        assertEquals(r1.plain, repository.lyricsFor(original)!!.plain)
        assertEquals(3, calls)
    }

    @Test
    fun networkErrorIsKeyedAndRetryRecovers() = runBlocking {
        var attempts = 0
        val provider = FakeProvider { t ->
            attempts++
            if (attempts == 1) throw LyricsNetworkException("Couldn't reach LRCLIB. Check your connection.")
            result(t)
        }
        val controller = LyricsController(
            scope = this,
            repository = LyricsRepository(ytProvider = provider, lrclibProvider = FakeProvider { null }),
        )
        val t = track("A")
        controller.request(t)
        val error = assertIs<LyricsUi.Error>(awaitState(controller) { it is LyricsUi.Error })
        assertEquals(lyricsTrackKey(t), error.trackKey)
        assertEquals("Couldn't reach LRCLIB. Check your connection.", error.message)

        controller.request(t)
        awaitState(controller) { it is LyricsUi.Available && it.trackKey == lyricsTrackKey(t) }
        assertEquals(2, attempts)
    }

    @Test
    fun emptyResponseBecomesNotFoundAndCanRetry() = runBlocking {
        var attempts = 0
        val provider = FakeProvider { t ->
            attempts++
            if (attempts == 1) null else result(t, plain = "found on retry")
        }
        val controller = LyricsController(
            scope = this,
            repository = LyricsRepository(ytProvider = provider, lrclibProvider = FakeProvider { null }),
        )
        val t = track("A")
        controller.request(t)
        val notFound = assertIs<LyricsUi.NotFound>(awaitState(controller) { it is LyricsUi.NotFound })
        assertEquals(lyricsTrackKey(t), notFound.trackKey)

        controller.request(t)
        val available = assertIs<LyricsUi.Available>(
            awaitState(controller) { it is LyricsUi.Available && it.trackKey == lyricsTrackKey(t) },
        )
        assertEquals("found on retry", available.result.plain)
    }

    @Test
    fun switchingTracksImmediatelyPublishesPendingForNewIdentity() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val provider = FakeProvider { t ->
            withContext(NonCancellable) { gate.await() }
            result(t)
        }
        val controller = LyricsController(
            scope = this,
            repository = LyricsRepository(ytProvider = provider, lrclibProvider = FakeProvider { null }),
        )
        val a = track("A")
        controller.request(a)
        gate.complete(Unit)
        awaitState(controller) { it is LyricsUi.Available && it.trackKey == lyricsTrackKey(a) }

        val b = track("B")
        val returned = controller.request(b)
        val pending = assertIs<LyricsUi.Pending>(returned)
        assertEquals(lyricsTrackKey(b), pending.trackKey)
        assertEquals(pending, controller.state.value, "old Available must be replaced synchronously")
    }
}
