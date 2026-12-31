package com.nikhil.desktop.ui.screens

import androidx.compose.ui.unit.dp
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.storage.FollowedArtist
import com.nikhil.desktop.storage.LibraryData
import com.nikhil.desktop.storage.Playlist
import com.nikhil.desktop.storage.SavedAlbum
import com.nikhil.desktop.storage.SavedTrack
import com.nikhil.desktop.ui.layout.contentGridColumns
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

class CollectionUiTest {

    private fun track(id: String, title: String = "Title $id") = DesktopTrack(
        id = id,
        title = title,
        artists = listOf(DesktopTrack.DesktopArtist(id = "ar-$id", name = "Artist $id")),
        durationMs = 180_000,
    )

    @Test
    fun tabsExposeRealLibraryCollectionsWithCounts() {
        val data = LibraryData(
            tracks = mapOf("a" to track("a")),
            savedTracks = listOf(SavedTrack("a", 1)),
            savedAlbums = listOf(SavedAlbum("al", "Album", "Artist", null, 1)),
            followedArtists = listOf(FollowedArtist("ar", "Artist", null, 1)),
            playlists = listOf(Playlist("pl-1", "Mix", listOf("a"), 1, 1)),
        )
        val tabs = libraryTabsFor(data)
        assertEquals(
            listOf(LibraryTabKey.SavedSongs, LibraryTabKey.Albums, LibraryTabKey.Artists, LibraryTabKey.Playlists),
            tabs.map { it.key },
        )
        assertEquals(listOf("Saved songs", "Albums", "Artists", "Playlists"), tabs.map { it.label })
        assertEquals(listOf(1, 1, 1, 1), tabs.map { it.count })
    }

    @Test
    fun savedAlbumsAndFollowedArtistsAreNewestFirst() {
        val data = LibraryData(
            savedAlbums = listOf(
                SavedAlbum("al-1", "Older", "Artist", null, 1),
                SavedAlbum("al-2", "Newer", "Artist", null, 2),
            ),
            followedArtists = listOf(
                FollowedArtist("ar-1", "Older", null, 1),
                FollowedArtist("ar-2", "Newer", null, 2),
            ),
        )
        assertEquals(listOf("al-2", "al-1"), savedAlbumsForLibrary(data).map { it.id })
        assertEquals(listOf("ar-2", "ar-1"), followedArtistsForLibrary(data).map { it.id })
    }

    @Test
    fun savedSongsAreNewestFirstAndSkipMissingCatalogEntries() {
        val data = LibraryData(
            tracks = mapOf("a" to track("a"), "b" to track("b")),
            savedTracks = listOf(SavedTrack("a", 1), SavedTrack("missing", 2), SavedTrack("b", 3)),
        )
        assertEquals(listOf("b", "a"), savedSongsForLibrary(data).map { it.id })
    }

    @Test
    fun playlistsAreNewestFirstAndKeepStoredTrackOrder() {
        val a = track("a")
        val b = track("b")
        val data = LibraryData(
            tracks = mapOf("a" to a, "b" to b),
            playlists = listOf(
                Playlist("pl-1", "Older", listOf("b"), 1, 1),
                Playlist("pl-2", "Newer", listOf("b", "missing", "a"), 2, 2),
            ),
        )
        assertEquals(listOf("pl-2", "pl-1"), playlistsNewestFirst(data).map { it.id })
        assertEquals(listOf("b", "a"), playlistTracksFor(data.playlists[1], data).map { it.id })
    }

    @Test
    fun countAndUpdatedLabelsUseRealMetadata() {
        assertEquals("0 tracks", trackCountLabel(0))
        assertEquals("1 track", trackCountLabel(1))
        assertEquals("4 tracks", trackCountLabel(4))
        // 2026-07-04T12:00:00Z
        assertEquals("Updated Jul 4, 2026", playlistUpdatedLabel(1_783_166_400_000, ZoneId.of("UTC")))
    }

    @Test
    fun playlistGridColumnsMatchTargetWindowSizes() {
        assertEquals(7, contentGridColumns(1920.dp))
        assertEquals(4, contentGridColumns(1200.dp))
        assertEquals(3, contentGridColumns(900.dp))
        assertEquals(2, contentGridColumns(640.dp))
    }
}
