package com.nikhil.desktop.ui.screens

import com.nikhil.desktop.music.DiscoveryAlbum
import com.nikhil.desktop.music.DiscoveryArtist
import com.nikhil.desktop.music.MusicPlaylistResult
import com.nikhil.desktop.music.MusicSearchResults
import com.nikhil.desktop.model.DesktopTrack

/** Category filters backed by real provider result types only. */
enum class SearchCategory(val label: String) {
    All("All"),
    Songs("Songs"),
    Albums("Albums"),
    Artists("Artists"),
    Playlists("Playlists"),
}

/** The single prominent result shown above the category sections. */
sealed interface TopSearchResult {
    data class Song(val track: DesktopTrack) : TopSearchResult
    data class Album(val album: DiscoveryAlbum) : TopSearchResult
    data class Artist(val artist: DiscoveryArtist) : TopSearchResult
    data class Playlist(val playlist: MusicPlaylistResult) : TopSearchResult
}

/** First real item in priority order: song, album, artist, playlist. */
fun topSearchResult(results: MusicSearchResults): TopSearchResult? = when {
    results.tracks.isNotEmpty() -> TopSearchResult.Song(results.tracks.first())
    results.albums.isNotEmpty() -> TopSearchResult.Album(results.albums.first())
    results.artists.isNotEmpty() -> TopSearchResult.Artist(results.artists.first())
    results.playlists.isNotEmpty() -> TopSearchResult.Playlist(results.playlists.first())
    else -> null
}

fun searchCategoryCount(results: MusicSearchResults, category: SearchCategory): Int = when (category) {
    SearchCategory.All -> results.tracks.size + results.albums.size + results.artists.size + results.playlists.size
    SearchCategory.Songs -> results.tracks.size
    SearchCategory.Albums -> results.albums.size
    SearchCategory.Artists -> results.artists.size
    SearchCategory.Playlists -> results.playlists.size
}

/** True when the provider request for a category failed, so an empty list must not be shown as "no results". */
fun isCategoryFailed(results: MusicSearchResults, category: SearchCategory): Boolean {
    val name = when (category) {
        SearchCategory.All -> return results.failedCategories.size == 4
        SearchCategory.Songs -> "Songs"
        SearchCategory.Albums -> "Albums"
        SearchCategory.Artists -> "Artists"
        SearchCategory.Playlists -> "Playlists"
    }
    return name in results.failedCategories
}

fun searchResultSummary(results: MusicSearchResults): String {
    val parts = buildList {
        if (results.tracks.isNotEmpty()) add("${results.tracks.size} ${plural(results.tracks.size, "song")}")
        if (results.albums.isNotEmpty()) add("${results.albums.size} ${plural(results.albums.size, "album")}")
        if (results.artists.isNotEmpty()) add("${results.artists.size} ${plural(results.artists.size, "artist")}")
        if (results.playlists.isNotEmpty()) add("${results.playlists.size} ${plural(results.playlists.size, "playlist")}")
    }
    return parts.joinToString(" · ").ifEmpty { "No results" }
}

fun searchFailureNotice(results: MusicSearchResults): String? {
    if (results.failedCategories.isEmpty()) return null
    return "Couldn't load ${results.failedCategories.joinToString(", ")} from YouTube Music."
}

private fun plural(count: Int, word: String) = if (count == 1) word else "${word}s"
