package com.nikhil.desktop.music

import com.nikhil.desktop.model.DesktopTrack
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DiscoveryRepositoryTest {

    private fun track(id: String, artist: String = "Artist") = DesktopTrack(
        id = id,
        title = "Track $id",
        artists = listOf(DesktopTrack.DesktopArtist(id = "a-$artist", name = artist)),
    )

    private class FakeGateway : DiscoveryGateway {
        var visitor: String? = "visitor-1"
        var visitorCalls = 0
        var radioFn: (String) -> List<DesktopTrack> = { emptyList() }
        var tracksFn: (String) -> List<DesktopTrack> = { emptyList() }
        var artistsFn: (String) -> List<DiscoveryArtist> = { emptyList() }
        var albumsFn: (String) -> List<DiscoveryAlbum> = { emptyList() }
        var releasesFn: () -> List<DiscoveryAlbum> = { emptyList() }
        var homeFn: () -> List<DiscoverySection> = { emptyList() }
        var albumTracksFn: (String) -> List<DesktopTrack> = { emptyList() }
        var moodsFn: () -> List<String> = { emptyList() }

        override suspend fun visitorData(): Result<String> {
            visitorCalls++
            return visitor?.let { Result.success(it) } ?: Result.failure(IllegalStateException("no visitor"))
        }
        override suspend fun radioTracks(videoId: String): List<DesktopTrack> = radioFn(videoId)
        override suspend fun searchTracks(query: String): List<DesktopTrack> = tracksFn(query)
        override suspend fun searchArtists(query: String): List<DiscoveryArtist> = artistsFn(query)
        override suspend fun searchAlbums(query: String): List<DiscoveryAlbum> = albumsFn(query)
        override suspend fun newReleaseAlbums(): List<DiscoveryAlbum> = releasesFn()
        override suspend fun homeSections(): List<DiscoverySection> = homeFn()
        override suspend fun albumTracks(browseId: String): List<DesktopTrack> = albumTracksFn(browseId)
        override suspend fun moodGenres(): List<String> = moodsFn()
    }

    private fun repo(gateway: FakeGateway, state: Array<String?> = arrayOf("visitor-1")): DiscoveryRepository {
        var visitor: String? = state[0]
        return DiscoveryRepository(
            gateway = gateway,
            visitorData = { visitor },
            setVisitorData = { visitor = it; state[0] = it },
        )
    }

    @Test
    fun radioExcludesSeedAndDuplicatesAndTrims() = runBlocking {
        val gateway = FakeGateway()
        gateway.radioFn = { listOf(track("seed"), track("a"), track("a"), track("b")) }
        val result = repo(gateway).radioTracks(track("seed"))
        assertEquals(listOf("a", "b"), result.map { it.id })
        // session already present: gateway.visitorData not called
        assertEquals(0, gateway.visitorCalls)
    }

    @Test
    fun missingVisitorIsFetchedOnce() = runBlocking {
        val gateway = FakeGateway()
        gateway.radioFn = { listOf(track("a")) }
        val state = arrayOf<String?>(null)
        val repository = repo(gateway, state)
        repository.radioTracks(track("seed"))
        repository.radioTracks(track("seed"))
        assertEquals("visitor-1", state[0])
        assertEquals(1, gateway.visitorCalls)
    }

    @Test
    fun artistTopTracksPrefersTracksByThatArtist() = runBlocking {
        val gateway = FakeGateway()
        gateway.tracksFn = {
            listOf(
                track("by-a1", "Anirudh Ravichander"),
                track("other", "Charlie Puth"),
                track("by-a2", "Anirudh Ravichander"),
            )
        }
        val result = repo(gateway).artistTopTracks("Anirudh Ravichander")
        assertEquals(listOf("by-a1", "by-a2"), result.map { it.id })
    }

    @Test
    fun artistTopTracksFallsBackToRawSearchWhenNothingMatches() = runBlocking {
        val gateway = FakeGateway()
        gateway.tracksFn = { listOf(track("x", "Somebody Else"), track("y", "Another")) }
        val result = repo(gateway).artistTopTracks("Unknown Artist")
        assertEquals(listOf("x", "y"), result.map { it.id })
    }

    @Test
    fun searchesFilterBlankAndDuplicates() = runBlocking {
        val gateway = FakeGateway()
        gateway.artistsFn = {
            listOf(
                DiscoveryArtist("1", "Artist A", "https://a"),
                DiscoveryArtist("2", "artist a", "https://b"),
                DiscoveryArtist(null, "  "),
            )
        }
        gateway.albumsFn = {
            listOf(DiscoveryAlbum("b1", title = "Album 1"), DiscoveryAlbum("b1", title = "Dup"))
        }
        val repository = repo(gateway)
        assertEquals(listOf("Artist A"), repository.searchArtists("q").map { it.name })
        assertEquals(listOf("b1"), repository.searchAlbums("q").map { it.browseId })
        assertTrue(repository.searchArtists("   ").isEmpty())
        assertTrue(repository.searchAlbums("").isEmpty())
    }

    @Test
    fun gatewayFailuresDegradeToEmptyLists() = runBlocking {
        val gateway = FakeGateway()
        gateway.radioFn = { throw IllegalStateException("boom") }
        gateway.tracksFn = { throw IllegalStateException("boom") }
        gateway.artistsFn = { throw IllegalStateException("boom") }
        gateway.albumsFn = { throw IllegalStateException("boom") }
        gateway.releasesFn = { throw IllegalStateException("boom") }
        gateway.homeFn = { throw IllegalStateException("boom") }
        gateway.albumTracksFn = { throw IllegalStateException("boom") }
        val repository = repo(gateway)
        assertTrue(repository.radioTracks(track("s")).isEmpty())
        assertTrue(repository.artistTopTracks("A").isEmpty())
        assertTrue(repository.searchArtists("A").isEmpty())
        assertTrue(repository.searchAlbums("A").isEmpty())
        assertTrue(repository.newReleaseAlbums().isEmpty())
        assertTrue(repository.homeSections().isEmpty())
        assertTrue(repository.albumTracks("b").isEmpty())
        assertTrue(repository.exploreContent().isEmpty)
    }

    @Test
    fun homeSectionsDropEmptyShelvesAndDedupeTracks() = runBlocking {
        val gateway = FakeGateway()
        gateway.homeFn = {
            listOf(
                DiscoverySection("Empty", emptyList()),
                DiscoverySection("Shelf", listOf(track("a"), track("a"), track("b"))),
            )
        }
        val sections = repo(gateway).homeSections()
        assertEquals(1, sections.size)
        assertEquals("Shelf", sections.first().title)
        assertEquals(listOf("a", "b"), sections.first().tracks.map { it.id })
    }

    @Test
    fun exploreContentCombinesReleasesAndSections() = runBlocking {
        val gateway = FakeGateway()
        gateway.releasesFn = { listOf(DiscoveryAlbum("b1", title = "Release One")) }
        gateway.homeFn = { listOf(DiscoverySection("Shelf", listOf(track("a")))) }
        val content = repo(gateway).exploreContent()
        assertEquals(listOf("Release One"), content.newReleaseAlbums.map { it.title })
        assertEquals(1, content.homeSections.size)
    }

    @Test
    fun albumTracksReturnsGatewayTracks() = runBlocking {
        val gateway = FakeGateway()
        gateway.albumTracksFn = { id -> listOf(track("$id-1"), track("$id-2")) }
        assertEquals(listOf("b1-1", "b1-2"), repo(gateway).albumTracks("b1").map { it.id })
    }

    @Test
    fun browseCategoriesTrimDedupeAndDegradeToEmpty() = runBlocking {
        val gateway = FakeGateway()
        gateway.moodsFn = { listOf(" Pop ", "pop", "", "Rock", "Jazz") }
        assertEquals(listOf("Pop", "Rock", "Jazz"), repo(gateway).browseCategories())
        gateway.moodsFn = { throw IllegalStateException("boom") }
        assertTrue(repo(gateway).browseCategories().isEmpty())
    }
}
