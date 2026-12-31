package com.nikhil.desktop.ui.screens

import com.nikhil.desktop.music.DiscoveryAlbum
import com.nikhil.desktop.music.DiscoveryAlbumDetail
import com.nikhil.desktop.music.DiscoveryArtist
import com.nikhil.desktop.music.DiscoveryArtistDetail
import com.nikhil.desktop.model.DesktopTrack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Pure album/artist header and summary helpers; no fabricated metadata for missing fields. */
class AlbumArtistUiTest {

    @Test
    fun albumTypeLabelUsesProviderTypeOrFallsBackToAlbum() {
        assertEquals("ALBUM", albumTypeLabel(null))
        assertEquals("ALBUM", albumTypeLabel("  "))
        assertEquals("SINGLE", albumTypeLabel(" Single "))
        assertEquals("EP", albumTypeLabel("EP"))
    }

    @Test
    fun albumMetaPartsBuildsOnlyAvailableTokens() {
        assertEquals(
            listOf("Album", "2023", "12 tracks"),
            albumMetaParts(albumType = "Album", releaseDate = "2023", year = 2023, trackCount = 12),
        )
        assertEquals(
            listOf("Album", "2024", "1 track"),
            albumMetaParts(albumType = "Album", releaseDate = null, year = 2024, trackCount = 1),
        )
        // Incomplete metadata: blank provider fields and unknown count are omitted.
        assertEquals(
            listOf("2020"),
            albumMetaParts(albumType = " ", releaseDate = "", year = 2020, trackCount = null),
        )
        assertTrue(albumMetaParts(albumType = null, releaseDate = " ", year = null, trackCount = 0).isEmpty())
    }

    @Test
    fun albumDetailEmptyTracksStillCarriesHeaderMetadata() {
        val detail = DiscoveryAlbumDetail(
            album = DiscoveryAlbum(browseId = "MPREb_x", title = "Empty Album"),
            artists = listOf(DiscoveryArtist("UC_a", "Artist")),
            albumType = null,
            releaseDate = null,
            tracks = emptyList(),
        )
        assertEquals("MPREb_x", detail.album.browseId)
        assertEquals("UC_a", detail.artists.single().id)
        assertTrue(detail.tracks.isEmpty())
        assertEquals("ALBUM", albumTypeLabel(detail.albumType))
        assertTrue(albumMetaParts(detail.albumType, detail.releaseDate, detail.album.year, detail.tracks.size).isEmpty())
    }

    @Test
    fun artistDetailIsEmptyOnlyWhenNoSongsOrShelves() {
        val empty = DiscoveryArtistDetail(artist = DiscoveryArtist("UC_1", "Nobody"))
        assertTrue(empty.isEmpty)

        val withSong = empty.copy(
            topSongs = listOf(
                DesktopTrack(id = "v1", title = "Song", artists = listOf(DesktopTrack.DesktopArtist("UC_1", "Nobody"))),
            ),
        )
        assertFalse(withSong.isEmpty)

        val withAlbumOnly = empty.copy(
            albums = listOf(DiscoveryAlbum(browseId = "MPREb_1", title = "Album", artistName = "Nobody")),
        )
        assertFalse(withAlbumOnly.isEmpty)

        val withRelatedOnly = empty.copy(
            relatedArtists = listOf(DiscoveryArtist("UC_2", "Related")),
            relatedTitle = "Fans might also like",
        )
        assertFalse(withRelatedOnly.isEmpty)
        assertEquals("Fans might also like", withRelatedOnly.relatedTitle)
    }
}
