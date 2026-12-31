package com.nikhil.desktop.lyrics

import com.nikhil.desktop.model.DesktopTrack
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class LyricsProviderTest {

    private fun track(id: String = "abc", title: String = "Shape of You", artist: String = "Ed Sheeran") =
        DesktopTrack(
            id = id,
            title = title,
            artists = listOf(DesktopTrack.DesktopArtist(id = "a1", name = artist)),
        )

    private class FakeProvider(
        override val name: String = "Fake",
        val handler: suspend (DesktopTrack) -> LyricsResult?,
    ) : LyricsProvider {
        override suspend fun fetch(track: DesktopTrack): LyricsResult? = handler(track)
    }

    @Test
    fun lrclibSearchUrlUsesSearchEndpointWithEncodedTitleAndArtist() {
        val url = lrclibSearchUrl(track(title = "Shape of You", artist = "Ed Sheeran"))
        assertEquals(
            "https://lrclib.net/api/search?track_name=Shape+of+You&artist_name=Ed+Sheeran",
            url,
        )
        assertTrue(!url.contains("getTracks"))
    }

    @Test
    fun controllerPublishesAvailableLyricsFromRepository() = runBlocking {
        val expected = LyricsResult(source = "Fake", plain = "line one", synced = "[00:01.00] line one")
        val controller = LyricsController(
            scope = this,
            repository = LyricsRepository(ytProvider = FakeProvider { expected }),
        )
        controller.request(track())
        withTimeout(2_000L) {
            while (controller.state.value !is LyricsUi.Available) delay(5L)
        }
        val state = assertIs<LyricsUi.Available>(controller.state.value)
        assertEquals("line one", state.result.plain)
        assertEquals("[00:01.00] line one", state.result.synced)
    }

    @Test
    fun controllerReportsNotFoundWhenNoLyricsAreFound() = runBlocking {
        val controller = LyricsController(
            scope = this,
            repository = LyricsRepository(
                ytProvider = FakeProvider { null },
                lrclibProvider = FakeProvider { null },
            ),
        )
        val requested = track()
        controller.request(requested)
        withTimeout(2_000L) {
            while (controller.state.value !is LyricsUi.NotFound) delay(5L)
        }
        val state = assertIs<LyricsUi.NotFound>(controller.state.value)
        assertEquals(lyricsTrackKey(requested), state.trackKey)
    }

    @Test
    fun controllerReportsErrorWhenProviderFails() = runBlocking {
        val controller = LyricsController(
            scope = this,
            repository = LyricsRepository(
                ytProvider = FakeProvider { throw LyricsNetworkException("Couldn't reach LRCLIB.") },
            ),
        )
        controller.request(track())
        withTimeout(2_000L) {
            while (controller.state.value !is LyricsUi.Error) delay(5L)
        }
        val state = assertIs<LyricsUi.Error>(controller.state.value)
        assertEquals("Couldn't reach LRCLIB.", state.message)
    }

    @Test
    fun clearReturnsToIdleAndIgnoresInFlightResult() = runBlocking {
        val controller = LyricsController(
            scope = this,
            repository = LyricsRepository(
                ytProvider = FakeProvider {
                    delay(30L)
                    LyricsResult(source = "Fake", plain = "too late")
                },
            ),
        )
        controller.request(track())
        controller.clear()
        delay(120L)
        assertIs<LyricsUi.Idle>(controller.state.value)
        Unit
    }

    @Test
    fun repositoryCachesPerTrack() = runBlocking {
        var calls = 0
        val repository = LyricsRepository(
            ytProvider = FakeProvider {
                calls++
                LyricsResult(source = "Fake", plain = "cached")
            },
        )
        val t = track()
        repository.lyricsFor(t)
        repository.lyricsFor(t)
        assertEquals(1, calls)
    }
}
