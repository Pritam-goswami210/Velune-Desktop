package com.nikhil.desktop.ui.screens

import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.storage.LibraryData
import com.nikhil.desktop.storage.Playlist
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One Library collection tab with its real item count. */
data class LibraryTab(val label: String, val count: Int)

/** Library tabs backed by local data. Albums/Artists are omitted because no UI can populate them. */
fun libraryTabsFor(data: LibraryData): List<LibraryTab> = listOf(
    LibraryTab("Saved songs", data.savedTracks.size),
    LibraryTab("Playlists", data.playlists.size),
)

/** Saved songs newest-first, skipping ids whose full track is missing from the catalog. */
fun savedSongsForLibrary(data: LibraryData): List<DesktopTrack> =
    data.savedTracks.asReversed().mapNotNull { data.tracks[it.trackId] }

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
