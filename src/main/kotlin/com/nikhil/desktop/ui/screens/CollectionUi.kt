package com.nikhil.desktop.ui.screens

import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.storage.FollowedArtist
import com.nikhil.desktop.storage.LibraryData
import com.nikhil.desktop.storage.Playlist
import com.nikhil.desktop.storage.SavedAlbum
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Stable identity for a Library tab so selection cannot drift if tab order changes. */
enum class LibraryTabKey { SavedSongs, Albums, Artists, Playlists }

/** One Library collection tab with its real item count. */
data class LibraryTab(val key: LibraryTabKey, val label: String, val count: Int)

/** Library tabs backed by locally persisted data; every tab has a real save/follow/playlist entry point. */
fun libraryTabsFor(data: LibraryData): List<LibraryTab> = listOf(
    LibraryTab(LibraryTabKey.SavedSongs, "Saved songs", data.savedTracks.size),
    LibraryTab(LibraryTabKey.Albums, "Albums", data.savedAlbums.size),
    LibraryTab(LibraryTabKey.Artists, "Artists", data.followedArtists.size),
    LibraryTab(LibraryTabKey.Playlists, "Playlists", data.playlists.size),
)

/** Saved songs newest-first, skipping ids whose full track is missing from the catalog. */
fun savedSongsForLibrary(data: LibraryData): List<DesktopTrack> =
    data.savedTracks.asReversed().mapNotNull { data.tracks[it.trackId] }

/** Saved albums newest-first, matching the store's append order. */
fun savedAlbumsForLibrary(data: LibraryData): List<SavedAlbum> = data.savedAlbums.asReversed()

/** Followed artists newest-first, matching the store's append order. */
fun followedArtistsForLibrary(data: LibraryData): List<FollowedArtist> = data.followedArtists.asReversed()

/** Playlists newest-created-first, matching the existing store order convention. */
fun playlistsNewestFirst(data: LibraryData): List<Playlist> = data.playlists.asReversed()

/** Resolve a playlist's ordered track ids against the catalog; missing ids are ignored. */
fun playlistTracksFor(playlist: Playlist, data: LibraryData): List<DesktopTrack> =
    playlist.trackIds.mapNotNull { data.tracks[it] }

fun trackCountLabel(count: Int): String = "$count ${if (count == 1) "track" else "tracks"}"

fun playlistUpdatedLabel(updatedAt: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val date = Instant.ofEpochMilli(updatedAt).atZone(zone).toLocalDate()
    return "Updated " + date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))
}
