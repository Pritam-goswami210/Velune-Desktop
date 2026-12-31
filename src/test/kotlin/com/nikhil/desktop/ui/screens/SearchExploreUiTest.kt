package com.nikhil.desktop.ui.screens

import com.nikhil.desktop.music.DiscoveryAlbum
import com.nikhil.desktop.music.DiscoveryArtist
import com.nikhil.desktop.music.DiscoverySection
import com.nikhil.desktop.music.ExploreContent
import com.nikhil.desktop.music.MusicPlaylistResult
import com.nikhil.desktop.music.MusicSearchResults
import com.nikhil.desktop.model.DesktopTrack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SearchExploreUiTest {

    private fun track(id: String = "v1") = DesktopTrack(
        id = id,
        title = "Track $id",
        artists = listOf(DesktopTrack.DesktopArtist(id = "a", name = "Artist")),
    )

    private val album = DiscoveryAlbum(browseId = "MPREb_1", title = "Album One", artistName = "Artist")
    private val artist = DiscoveryArtist(id = "UC1", name = "Artist One")
    private val playlist = MusicPlaylistResult(id = "PL1", title = "Mix", author = "Author", songCountText = "10 songs")

    @Test
    fun topResultPrefersSongsThenAlbumArtistPlaylist() {
        assertIs<TopSearchResult.Song>(topSearchResult(MusicSearchResults(tracks = listOf(track()), albums = listOf(album))))
        assertIs<TopSearchResult.Album>(topSearchResult(MusicSearchResults(albums = listOf(album), artists = listOf(artist))))
        assertIs<TopSearchResult.Artist>(topSearchResult(MusicSearchResults(artists = listOf(artist), playlists = listOf(playlist))))
        assertIs<TopSearchResult.Playlist>(topSearchResult(MusicSearchResults(playlists = listOf(playlist))))
        assertNull(topSearchResult(MusicSearchResults()))
    }

    @Test
    fun categoryCountsFiltersAndFailuresAreHonest() {
        val results = MusicSearchResults(
            tracks = listOf(track("1"), track("2")),
            albums = listOf(album),
            artists = listOf(artist),
            playlists = listOf(playlist),
            failedCategories = listOf("Albums"),
        )
        assertEquals(5, searchCategoryCount(results, SearchCategory.All))
        assertEquals(2, searchCategoryCount(results, SearchCategory.Songs))
        assertEquals(1, searchCategoryCount(results, SearchCategory.Albums))
        assertEquals(1, searchCategoryCount(results, SearchCategory.Artists))
        assertEquals(1, searchCategoryCount(results, SearchCategory.Playlists))

        assertTrue(isCategoryFailed(results, SearchCategory.Albums))
        assertFalse(isCategoryFailed(results, SearchCategory.Songs))
        assertFalse(isCategoryFailed(results, SearchCategory.All))
        assertEquals("Couldn't load Albums from YouTube Music.", searchFailureNotice(results))
    }

    @Test
    fun summaryUsesRealCountsAndSingularPlural() {
        val mixed = MusicSearchResults(
            tracks = listOf(track("1"), track("2")),
            albums = listOf(album),
            artists = listOf(artist),
            playlists = listOf(playlist),
        )
        assertEquals("2 songs · 1 album · 1 artist · 1 playlist", searchResultSummary(mixed))
        assertEquals("No results", searchResultSummary(MusicSearchResults()))
        assertNull(searchFailureNotice(MusicSearchResults()))
        assertTrue(MusicSearchResults().isEmpty)
        assertFalse(mixed.isEmpty)
    }

    @Test
    fun exploreSummaryReflectsRealContentOnly() {
        assertEquals("No new releases or picks returned yet", exploreSummary(ExploreContent()))
        val content = ExploreContent(
            newReleaseAlbums = listOf(album, album.copy(browseId = "b2")),
            homeSections = listOf(DiscoverySection("Shelf", listOf(track()))),
        )
        assertEquals("2 new releases · 1 pick shelf", exploreSummary(content))
        assertFalse(content.isEmpty)
    }
}
