package com.nikhil.desktop.discovery

import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.music.DiscoveryAlbum
import com.nikhil.desktop.music.DiscoveryArtist
import com.nikhil.desktop.music.DiscoverySection
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HomeFeedControllerTest {

    private fun track(id: String, artist: String = "Artist") = DesktopTrack(
        id = id,
        title = "Track $id",
        artists = listOf(DesktopTrack.DesktopArtist(id = "a-$artist", name = artist)),
    )

    private inner class FakeSource : FeedSource {
        var homeCalls = 0
        var gate: CompletableDeferred<Unit>? = null
        var fail = false
        var home: () -> List<DiscoverySection> = {
            listOf(DiscoverySection("Shelf", listOf(track("fresh-1", "Fresh Artist"))))
        }
        var radio: (String) -> List<DesktopTrack> = { emptyList() }
        var top: (String) -> List<DesktopTrack> = { emptyList() }

        override suspend fun radioTracks(track: DesktopTrack): List<DesktopTrack> {
            gate?.await()
            return radio(track.id)
        }
        override suspend fun artistTopTracks(artistName: String): List<DesktopTrack> = top(artistName)
        override suspend fun searchArtists(query: String): List<DiscoveryArtist> = emptyList()
        override suspend fun searchAlbums(query: String): List<DiscoveryAlbum> = emptyList()
        override suspend fun homeSections(): List<DiscoverySection> {
            homeCalls++
            if (fail) throw IllegalStateException("home failed")
            return home()
        }
        override suspend fun newReleaseAlbums(): List<DiscoveryAlbum> = emptyList()
    }

    @Test
    fun freshProfileLoadsDiscoveryAndSkipsDuplicateRefresh() = runBlocking {
        val source = FakeSource()
        val controller = HomeFeedController(this, source, debounceMs = 0)
        val profile = buildTasteProfile(emptyList(), emptyList())

        controller.refresh(profile)
        val loaded = withTimeout(3_000) { controller.feed.first { !it.isLoading } }
        assertEquals(listOf("fresh-1"), loaded.discoverNew.map { it.id })
        assertEquals(1, source.homeCalls)

        // Same profile fingerprint: no new request.
        controller.refresh(profile)
        assertEquals(1, source.homeCalls)

        // Forced retry loads again.
        controller.retry(profile)
        withTimeout(3_000) { controller.feed.first { !it.isLoading } }
        assertEquals(2, source.homeCalls)
    }

    @Test
    fun newerProfileWinsOverStaleInFlightRequest() = runBlocking {
        val source = FakeSource()
        val gate = CompletableDeferred<Unit>()
        source.gate = gate
        source.radio = { seed -> listOf(track("radio-$seed", "Other")) }
        source.top = { name -> listOf(track("top-$name", name)) }

        val oldProfile = buildTasteProfile(listOf(track("old", "Old Artist")), emptyList(), mapOf("old" to 1))
        val newProfile = buildTasteProfile(listOf(track("new", "New Artist")), emptyList(), mapOf("new" to 1))

        val controller = HomeFeedController(this, source, debounceMs = 0)
        controller.refresh(oldProfile)
        // Let the old request get in flight (it awaits the gate inside radioTracks).
        delay(80)
        controller.refresh(newProfile)
        // Let the new request start too, then release both.
        delay(80)
        gate.complete(Unit)
        val finalFeed = withTimeout(3_000) {
            controller.feed.first { !it.isLoading && it.hasAnything }
        }
        val all = (finalFeed.madeForYou + finalFeed.moreLikeYou).map { it.id.lowercase() }
        assertTrue(all.any { "new" in it }, "newest profile should win: $all")
        assertTrue(all.none { "old" in it }, "stale response must not overwrite: $all")
    }

    @Test
    fun returningProfileShowsLoadFailureAndRecoversOnRetry() = runBlocking {
        val source = FakeSource()
        source.fail = true
        val controller = HomeFeedController(this, source, debounceMs = 0)
        val profile = buildTasteProfile(listOf(track("a1", "Artist A")), emptyList(), mapOf("a1" to 2))

        controller.refresh(profile)
        val failed = withTimeout(3_000) { controller.feed.first { !it.isLoading } }
        // Source failures degrade to empty sections (never fake data) and are not an error state.
        assertNull(failed.error)
        assertTrue(failed.madeForYou.isEmpty())
        assertTrue(failed.moreLikeYou.isEmpty())

        source.fail = false
        source.radio = { listOf(track("r1", "Other Artist")) }
        controller.retry(profile)
        val recovered = withTimeout(3_000) { controller.feed.first { !it.isLoading && it.hasAnything } }
        assertNull(recovered.error)
        assertTrue(recovered.moreLikeYou.any { it.id == "r1" })
    }
}
