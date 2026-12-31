package com.nikhil.desktop.ui.actions

import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.storage.Playlist

/**
 * Track-action callbacks shared by Home, Library and Playlist rows/cards. Every action maps
 * to an existing service; the three-dot menu is never shown with an unsupported action.
 */
data class TrackActionHandlers(
    val savedIds: Set<String> = emptySet(),
    val playlists: List<Playlist> = emptyList(),
    val onShare: (DesktopTrack) -> Unit = {},
    val onPlayNext: (DesktopTrack) -> Unit = {},
    val onAddToQueue: (DesktopTrack) -> Unit = {},
    val onAddToPlaylist: (playlistId: String, track: DesktopTrack) -> Unit = { _, _ -> },
    val onCreatePlaylistWithTrack: (name: String, track: DesktopTrack) -> Unit = { _, _ -> },
    val onToggleSave: (DesktopTrack) -> Unit = {},
    val onViewAlbum: (DesktopTrack) -> Unit = {},
    val onViewArtist: (DesktopTrack) -> Unit = {},
    val onNotice: (String) -> Unit = {},
)
