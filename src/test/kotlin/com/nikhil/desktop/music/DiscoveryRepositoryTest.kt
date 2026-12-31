package com.nikhil.desktop.music

import com.nikhil.desktop.model.DesktopTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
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
        var albumDetailFn: (String) -> DiscoveryAlbumDetail? = { null }
        var artistDetailFn: (String) -> DiscoveryArtistDetail? = { null }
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
        override suspend fun albumDetail(browseId: String): DiscoveryAlbumDetail? = albumDetailFn(browseId)
        override suspend fun artistDetail(browseId: String): DiscoveryArtistDetail? = artistDetailFn(browseId)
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
        gateway.albumDetailFn = { throw IllegalStateException("boom") }
        gateway.artistDetailFn = { throw IllegalStateException("boom") }
        val repository = repo(gateway)
        assertTrue(repository.radioTracks(track("s")).isEmpty())
        assertTrue(repository.artistTopTracks("A").isEmpty())
        assertTrue(repository.searchArtists("A").isEmpty())
        assertTrue(repository.searchAlbums("A").isEmpty())
        assertTrue(repository.newReleaseAlbums().isEmpty())
        assertTrue(repository.homeSections().isEmpty())
        assertTrue(repository.albumTracks("b").isEmpty())
        assertNull(repository.albumDetail("b"))
        assertNull(repository.artistDetail("UC"))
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
        assertTrue(content.failedSources.isEmpty())
        assertTrue(!content.allFailed)
    }

    @Test
    fun exploreContentReportsPartialAndTotalProviderFailures(): Unit = runBlocking {
        val gateway = FakeGateway()
        gateway.releasesFn = { throw IllegalStateException("releases down") }
        gateway.homeFn = { listOf(DiscoverySection("Shelf", listOf(track("a")))) }
        val partial = repo(gateway).exploreContent()
        assertEquals(listOf("Shelf"), partial.homeSections.map { it.title })
        assertTrue(partial.newReleaseAlbums.isEmpty())
        assertEquals(listOf("New releases"), partial.failedSources)
        assertTrue(!partial.allFailed && !partial.isEmpty)

        gateway.homeFn = { throw IllegalStateException("home down") }
        val total = repo(gateway).exploreContent()
        assertTrue(total.isEmpty)
        assertEquals(listOf("New releases", "Home picks"), total.failedSources)
        assertTrue(total.allFailed)

        gateway.releasesFn = { throw CancellationException("cancelled") }
        assertFailsWith<CancellationException> { repo(gateway).exploreContent() }
    }

    @Test
    fun albumTracksReturnsGatewayTracks() = runBlocking {
        val gateway = FakeGateway()
        gateway.albumTracksFn = { id -> listOf(track("$id-1"), track("$id-2")) }
        assertEquals(listOf("b1-1", "b1-2"), repo(gateway).albumTracks("b1").map { it.id })
    }

    @Test
    fun albumDetailPreservesProviderIdsAndTrackRelationships() = runBlocking {
        val gateway = FakeGateway()
        gateway.albumDetailFn = {
            DiscoveryAlbumDetail(
                album = DiscoveryAlbum(
                    browseId = "MPREb_album",
                    playlistId = "OLAK5uy_pl",
                    title = "Album",
                    artistName = "Anirudh",
                    year = 2023,
                    thumbnailUrl = "https://cover",
                ),
                artists = listOf(
                    DiscoveryArtist("UC_a", "Anirudh Ravichander"),
                    DiscoveryArtist("UC_a", "Duplicate"),
                    DiscoveryArtist("UC_b", "Guest"),
                    DiscoveryArtist("", "  "),
                ),
                albumType = " Album ",
                releaseDate = "2023",
                tracks = listOf(
                    DesktopTrack(
                        id = "v1",
                        title = "One",
                        artists = listOf(DesktopTrack.DesktopArtist("UC_a", "Anirudh Ravichander")),
                        album = DesktopTrack.DesktopAlbum("MPREb_album", "Album"),
                    ),
                    DesktopTrack(
                        id = "v1",
                        title = "Duplicate",
                        artists = emptyList(),
                        album = DesktopTrack.DesktopAlbum("MPREb_album", "Album"),
                    ),
                    DesktopTrack(
                        id = "v2",
                        title = "Two",
                        artists = emptyList(),
                        album = DesktopTrack.DesktopAlbum("MPREb_album", "Album"),
                    ),
                ),
            )
        }
        val result = repo(gateway).albumDetail("MPREb_album")
        assertNotNull(result)
        assertEquals("MPREb_album", result.album.browseId)
        assertEquals("OLAK5uy_pl", result.album.playlistId)
        assertEquals(listOf("UC_a" to "Anirudh Ravichander", "UC_b" to "Guest"), result.artists.map { it.id to it.name })
        assertEquals("Album", result.albumType)
        assertEquals("2023", result.releaseDate)
        assertEquals(listOf("v1", "v2"), result.tracks.map { it.id })
        assertTrue(result.tracks.all { it.album?.id == result.album.browseId })
    }

    @Test
    fun albumDetailDistinguishesEmptyAlbumFromUnavailablePage(): Unit = runBlocking {
        val gateway = FakeGateway()
        var calls = 0
        gateway.albumDetailFn = { calls++; null }
        val repository = repo(gateway)
        assertNull(repository.albumDetail("  "))
        assertEquals(0, calls)
        assertNull(repository.albumDetail("MPREb_missing"))
        assertEquals(1, calls)

        gateway.albumDetailFn = {
            DiscoveryAlbumDetail(album = DiscoveryAlbum("MPREb_empty", title = "Empty"), tracks = emptyList())
        }
        val empty = repository.albumDetail("MPREb_empty")
        assertNotNull(empty)
        assertTrue(empty.tracks.isEmpty())
        assertTrue(empty.artists.isEmpty())
        assertNull(empty.albumType)
        assertNull(empty.releaseDate)

        gateway.albumDetailFn = { throw CancellationException("cancelled") }
        assertFailsWith<CancellationException> { repository.albumDetail("MPREb_cancel") }
    }

    @Test
    fun artistDetailMapsTopSongsAlbumsSinglesAndRelatedWithIds() = runBlocking {
        val gateway = FakeGateway()
        gateway.artistDetailFn = {
            DiscoveryArtistDetail(
                artist = DiscoveryArtist("UC_a", "Anirudh Ravichander", "https://artist"),
                description = "Composer",
                topSongs = listOf(track("s1"), track("s1"), track("s2")),
                albums = listOf(
                    DiscoveryAlbum("MPREb_1", title = "Album 1", artistName = "Anirudh Ravichander"),
                    DiscoveryAlbum("MPREb_1", title = "Duplicate"),
                    DiscoveryAlbum("", title = "No id"),
                    DiscoveryAlbum("MPREb_2", title = "  "),
                ),
                singles = listOf(
                    DiscoveryAlbum("MPREb_3", title = "Single 1"),
                    DiscoveryAlbum("MPREb_3", title = "Duplicate"),
                ),
                relatedArtists = listOf(
                    DiscoveryArtist("UC_r1", "Related 1"),
                    DiscoveryArtist(null, "No id"),
                    DiscoveryArtist("UC_r1", "Duplicate"),
                    DiscoveryArtist("UC_r2", " "),
                ),
                relatedTitle = " Fans might also like ",
            )
        }
        val result = repo(gateway).artistDetail("UC_a")
        assertNotNull(result)
        assertEquals("UC_a", result.artist.id)
        assertEquals("Composer", result.description)
        assertEquals(listOf("s1", "s2"), result.topSongs.map { it.id })
        assertEquals(listOf("MPREb_1"), result.albums.map { it.browseId })
        assertEquals(listOf("MPREb_3"), result.singles.map { it.browseId })
        assertEquals(listOf("UC_r1"), result.relatedArtists.map { it.id })
        assertEquals("Fans might also like", result.relatedTitle)
        assertTrue(!result.isEmpty)
    }

    @Test
    fun artistDetailDistinguishesEmptyArtistFromUnavailablePage(): Unit = runBlocking {
        val gateway = FakeGateway()
        var calls = 0
        gateway.artistDetailFn = { calls++; null }
        val repository = repo(gateway)
        assertNull(repository.artistDetail(""))
        assertEquals(0, calls)
        assertNull(repository.artistDetail("UC_missing"))
        assertEquals(1, calls)

        gateway.artistDetailFn = {
            DiscoveryArtistDetail(artist = DiscoveryArtist("UC_empty", "Nobody"))
        }
        val empty = repository.artistDetail("UC_empty")
        assertNotNull(empty)
        assertTrue(empty.isEmpty)
        assertNull(empty.relatedTitle)

        gateway.artistDetailFn = { throw CancellationException("cancelled") }
        assertFailsWith<CancellationException> { repository.artistDetail("UC_cancel") }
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
