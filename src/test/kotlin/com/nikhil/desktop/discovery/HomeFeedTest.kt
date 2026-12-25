package com.nikhil.desktop.discovery

import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.music.DiscoveryAlbum
import com.nikhil.desktop.music.DiscoveryArtist
import com.nikhil.desktop.music.DiscoverySection
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeFeedTest {

    private fun track(
        id: String,
        artist: String,
        album: String? = null,
    ) = DesktopTrack(
        id = id,
        title = "Track $id",
        artists = listOf(DesktopTrack.DesktopArtist(id = "a-$artist", name = artist)),
        album = album?.let { DesktopTrack.DesktopAlbum(id = "al-$it", title = it) },
    )

    // — Taste profile —

    @Test
    fun tasteProfileRanksArtistsByRealListeningAndSaves() {
        val recent = listOf(
            track("a1", "Artist A"),
            track("b1", "Artist B"),
            track("c1", "Artist C"),
            track("a2", "Artist A"),
        )
        val saved = listOf(track("d1", "Artist D"))
        val profile = buildTasteProfile(
            recent = recent,
            saved = saved,
            playCounts = mapOf("a1" to 5, "b1" to 1, "c1" to 1, "a2" to 2),
        )
        assertEquals("Artist A", profile.artists.first().name)
        assertTrue(profile.artists.map { it.name }.containsAll(listOf("Artist B", "Artist C", "Artist D")),
            "profile must span several artists, not only the top one")
        assertEquals(5, profile.knownTrackIds.size)
        assertEquals("Artist A", profile.lastPlayedArtist)
        assertTrue("artist d" in profile.knownArtistNames, "known artist names are normalised for matching")
    }

    @Test
    fun seedTracksPreferDistinctArtists() {
        val recent = listOf(
            track("a1", "Artist A"),
            track("a2", "Artist A"),
            track("b1", "Artist B"),
            track("c1", "Artist C"),
        )
        val profile = buildTasteProfile(
            recent = recent,
            saved = emptyList(),
            playCounts = mapOf("a1" to 9, "a2" to 8, "b1" to 2, "c1" to 1),
        )
        assertEquals(listOf("a1", "b1", "c1"), profile.seedTracks.map { it.id })
    }

    @Test
    fun freshProfileDetectedWhenNoHistoryOrSaves() {
        assertTrue(buildTasteProfile(emptyList(), emptyList()).isFresh)
        assertFalse(buildTasteProfile(listOf(track("a", "A")), emptyList()).isFresh)
        assertFalse(buildTasteProfile(emptyList(), listOf(track("a", "A"))).isFresh)
    }

    // — Mixing —

    @Test
    fun mixTracksRoundRobinsPoolsAndCapsArtists() {
        val poolA = listOf(track("a1", "A"), track("a2", "A"), track("a3", "A"))
        val poolB = listOf(track("b1", "B"), track("c1", "C"), track("d1", "D"))
        val mixed = mixTracks(listOf(poolA, poolB), maxPerArtist = 1, limit = 4)
        assertEquals(listOf("a1", "b1", "c1", "d1"), mixed.map { it.id })
    }

    @Test
    fun mixTracksSkipsExcludedAndDuplicateIds() {
        val pool = listOf(track("x", "A"), track("known", "B"), track("x", "A"), track("y", "C"))
        val mixed = mixTracks(listOf(pool), excludeIds = setOf("known"), limit = 10)
        assertEquals(listOf("x", "y"), mixed.map { it.id })
    }

    @Test
    fun mixTracksHonoursPerArtistCapOverride() {
        val pool = listOf(track("a1", "A"), track("b1", "B"), track("a2", "A"))
        val mixed = mixTracks(listOf(pool), maxPerArtist = 5, limit = 10, artistCaps = mapOf("a" to 1))
        assertEquals(listOf("a1", "b1"), mixed.map { it.id })
    }

    @Test
    fun artistsAndAlbumsExcludeKnownAndPreferArtwork() {
        val artists = pickArtistsYouMayLike(
            candidates = listOf(
                DiscoveryArtist("1", "Known Artist", null),
                DiscoveryArtist("2", "New Artist", "https://img"),
                DiscoveryArtist("3", "new artist", "https://img2"),
                DiscoveryArtist("4", "Other", null),
            ),
            knownArtistNames = setOf("known artist"),
            limit = 5,
        )
        assertEquals(listOf("New Artist", "Other"), artists.map { it.name })

        val albums = pickAlbumsYouMayEnjoy(
            candidates = listOf(
                DiscoveryAlbum("b1", title = "Known Album", artistName = "Artist A"),
                DiscoveryAlbum("b2", title = "Fresh Album", artistName = "Artist A"),
                DiscoveryAlbum("b2", title = "Fresh Album duplicate", artistName = "Artist A"),
            ),
            knownAlbumKeys = setOf("known album"),
        )
        assertEquals(listOf("b2"), albums.map { it.browseId })
    }

    @Test
    fun interleaveAndAlbumCapKeepAlbumsVariedAcrossArtists() {
        val mixed = interleave(
            listOf(
                listOf("a1", "a2", "a3", "a4"),
                listOf("b1", "b2"),
                listOf("c1"),
            ),
        )
        assertEquals(listOf("a1", "b1", "c1", "a2", "b2", "a3", "a4"), mixed)

        val albums = listOf(
            DiscoveryAlbum("a1", title = "A One", artistName = "Artist A"),
            DiscoveryAlbum("b1", title = "B One", artistName = "Artist B"),
            DiscoveryAlbum("a2", title = "A Two", artistName = "Artist A"),
            DiscoveryAlbum("b2", title = "B Two", artistName = "Artist B"),
            DiscoveryAlbum("a3", title = "A Three", artistName = "Artist A"),
            DiscoveryAlbum("a4", title = "A Four", artistName = "Artist A"),
        )
        val picked = pickAlbumsYouMayEnjoy(albums, knownAlbumKeys = emptySet(), limit = 10, maxPerArtist = 2)
        assertEquals(listOf("a1", "b1", "a2", "b2"), picked.map { it.browseId })
    }

    // — Feed building —

    private class FakeFeedSource : FeedSource {
        var radioCalls = mutableListOf<String>()
        var artistCalls = mutableListOf<String>()
        var radio: (String) -> List<DesktopTrack> = { emptyList() }
        var artistTracks: (String) -> List<DesktopTrack> = { emptyList() }
        var artists: (String) -> List<DiscoveryArtist> = { emptyList() }
        var albums: (String) -> List<DiscoveryAlbum> = { emptyList() }
        var home: () -> List<DiscoverySection> = { emptyList() }
        var releases: () -> List<DiscoveryAlbum> = { emptyList() }

        override suspend fun radioTracks(track: DesktopTrack): List<DesktopTrack> {
            radioCalls += track.id
            return radio(track.id)
        }
        override suspend fun artistTopTracks(artistName: String): List<DesktopTrack> {
            artistCalls += artistName
            return artistTracks(artistName)
        }
        override suspend fun searchArtists(query: String): List<DiscoveryArtist> = artists(query)
        override suspend fun searchAlbums(query: String): List<DiscoveryAlbum> = albums(query)
        override suspend fun homeSections(): List<DiscoverySection> = home()
        override suspend fun newReleaseAlbums(): List<DiscoveryAlbum> = releases()
    }

    @Test
    fun freshUserGetsRealHomeDiscoveryAndNewReleases() = runBlocking {
        val source = FakeFeedSource()
        source.home = {
            listOf(DiscoverySection("Fresh shelf", listOf(track("n1", "New Artist"), track("n2", "Other"))))
        }
        source.releases = { listOf(DiscoveryAlbum("b1", title = "New Album")) }

        val feed = buildHomeFeed(buildTasteProfile(emptyList(), emptyList()), source, fresh = true)
        assertEquals(listOf("n1", "n2"), feed.discoverNew.map { it.id })
        assertEquals(listOf("b1"), feed.newReleases.map { it.browseId })
        assertTrue(feed.madeForYou.isEmpty())
        assertTrue(source.radioCalls.isEmpty())
        assertTrue(feed.hasAnything)
    }

    @Test
    fun artistsYouMayLikeUseSearchResultsWithArtworkAcrossArtists() = runBlocking {
        val profile = buildTasteProfile(
            recent = listOf(track("a1", "Artist A"), track("b1", "Artist B")),
            saved = emptyList(),
            playCounts = mapOf("a1" to 3, "b1" to 2),
        )
        val source = FakeFeedSource()
        source.radio = { listOf(track("r1", "Artist A")) }
        source.artists = { name ->
            listOf(
                DiscoveryArtist("same", name, "https://img/$name"),
                DiscoveryArtist("rel", "Related $name", "https://img/rel-$name"),
            )
        }
        source.albums = { name ->
            (1..4).map { DiscoveryAlbum("alb-$name-$it", title = "$name Album $it", artistName = name) }
        }
        val feed = buildHomeFeed(profile, source)
        assertTrue(feed.artistsYouMayLike.all { !it.thumbnailUrl.isNullOrBlank() },
            "artist cards should have real artwork when search provides it")
        assertTrue(feed.artistsYouMayLike.none { it.name in setOf("Artist A", "Artist B") })
        // Albums stay varied across top artists even when each search returns many albums.
        assertTrue(feed.albumsYouMayEnjoy.map { it.artistName }.distinct().size >= 2)
    }

    @Test
    fun returningUserGetsMultiArtistRecommendationsNotOnlyTheLastArtist() = runBlocking {
        // User listens mostly to Artist A, but radio returns A + several other artists.
        val recent = listOf(track("a1", "Artist A"), track("b1", "Artist B", album = "Known Album"))
        val saved = listOf(track("c1", "Artist C"))
        val profile = buildTasteProfile(
            recent = recent,
            saved = saved,
            playCounts = mapOf("a1" to 4, "b1" to 1, "c1" to 2),
        )
        val source = FakeFeedSource()
        source.radio = { seed ->
            listOf(
                track("r-$seed-a", "Artist A"),
                track("r-$seed-x", "Artist X$seed"),
                track("r-$seed-y", "Artist Y$seed"),
            )
        }
        source.artistTracks = { name ->
            listOf(track("top-$name-1", name), track("top-$name-2", name))
        }
        source.artists = { name ->
            listOf(
                DiscoveryArtist("id-$name", name, "https://img/$name"),
                DiscoveryArtist("id-rel-$name", "Related $name", "https://img/rel"),
            )
        }
        source.albums = { name -> listOf(DiscoveryAlbum("alb-$name", title = "$name Album")) }
        source.home = { listOf(DiscoverySection("Shelf", listOf(track("home-1", "Home Artist")))) }

        val feed = buildHomeFeed(profile, source)

        // Known tracks never appear in recommendations.
        assertTrue(feed.madeForYou.none { it.id in profile.knownTrackIds })
        assertTrue(feed.moreLikeYou.none { it.id in profile.knownTrackIds })

        // Recommendations span multiple artists; the most recent artist gets capped at 1 in "more like".
        assertTrue(feed.madeForYou.map { it.artists.first().name }.distinct().size >= 2)
        assertEquals(1, feed.moreLikeYou.count { it.artists.first().name == "Artist A" })
        assertTrue(feed.moreLikeYou.any { it.artists.first().name != "Artist A" })

        // No duplication across recommendation sections.
        val overlap = feed.madeForYou.map { it.id }.toSet() intersect feed.moreLikeYou.map { it.id }.toSet()
        assertTrue(overlap.isEmpty())
        assertTrue(feed.discoverNew.none { it.id in profile.knownTrackIds })
        assertTrue(feed.discoverNew.none { it.id in feed.madeForYou.map { t -> t.id } })

        // Related artists exclude known artists (Artist A/B/C).
        assertTrue(feed.artistsYouMayLike.none { it.name in setOf("Artist A", "Artist B", "Artist C") })
        assertTrue(feed.artistsYouMayLike.any { it.name.startsWith("Related ") })

        // Albums exclude the album already in history.
        assertTrue(feed.albumsYouMayEnjoy.none { it.title == "Known Album" })
        assertTrue(feed.albumsYouMayEnjoy.isNotEmpty())

        // The radio seeds come from different artists.
        assertEquals(2, source.radioCalls.distinct().size)
        assertTrue(feed.hasAnything)
    }

    @Test
    fun singleArtistHistoryStillRecommendsBroaderArtistsFromRadio() = runBlocking {
        val profile = buildTasteProfile(
            recent = listOf(track("only", "Anirudh Ravichander")),
            saved = emptyList(),
            playCounts = mapOf("only" to 3),
        )
        val source = FakeFeedSource()
        source.radio = {
            listOf(
                track("same-artist", "Anirudh Ravichander"),
                track("other-1", "Charlie Puth"),
                track("other-2", "A. R. Rahman"),
            )
        }
        val feed = buildHomeFeed(profile, source)
        val all = (feed.madeForYou + feed.moreLikeYou).map { it.artists.first().name }.toSet()
        assertTrue(all.contains("Charlie Puth") || all.contains("A. R. Rahman"),
            "picks must not be restricted to the artist being listened to")
        assertFalse(feed.moreLikeYou.all { it.artists.first().name == "Anirudh Ravichander" })
    }

    @Test
    fun feedSourceFailuresDegradeToEmptySectionsWithoutThrowing() = runBlocking {
        val profile = buildTasteProfile(
            recent = listOf(track("a1", "Artist A")),
            saved = emptyList(),
            playCounts = mapOf("a1" to 2),
        )
        val source = FakeFeedSource()
        source.radio = { throw IllegalStateException("radio down") }
        source.artistTracks = { throw IllegalStateException("search down") }
        source.artists = { throw IllegalStateException("artist search down") }
        source.albums = { throw IllegalStateException("album search down") }
        source.home = { throw IllegalStateException("home down") }

        val returning = buildHomeFeed(profile, source)
        assertFalse(returning.hasAnything)
        assertTrue(returning.isEmpty)

        val fresh = buildHomeFeed(buildTasteProfile(emptyList(), emptyList()), source, fresh = true)
        assertFalse(fresh.hasAnything)
    }

    @Test
    fun fingerprintChangesWhenListeningOrSavesChange() {
        val p1 = buildTasteProfile(listOf(track("a1", "A")), emptyList(), mapOf("a1" to 1))
        val p2 = buildTasteProfile(listOf(track("a1", "A")), emptyList(), mapOf("a1" to 2))
        val p3 = buildTasteProfile(listOf(track("a1", "A")), listOf(track("b1", "B")), mapOf("a1" to 1))
        assertFalse(p1.fingerprint() == p2.fingerprint())
        assertFalse(p1.fingerprint() == p3.fingerprint())
        assertEquals(p1.fingerprint(), buildTasteProfile(listOf(track("a1", "A")), emptyList(), mapOf("a1" to 1)).fingerprint())
    }
}
