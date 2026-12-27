package com.nikhil.desktop.ui.actions

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.music.DiscoveryAlbum
import com.nikhil.desktop.music.DiscoveryArtist
import com.nikhil.desktop.storage.Playlist
import com.nikhil.desktop.ui.components.IconButton
import com.nikhil.desktop.ui.components.MoreOptionsIcon
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneSizing
import com.nikhil.desktop.ui.theme.VeluneType

/**
 * Reusable three-dot track action menu.
 * Every item maps to a real action backed by existing services (queue, playlists, saved
 * tracks, sharing, discovery, lyrics). Unsupported capabilities (downloads) are not shown.
 * The menu never triggers playback by itself — only the callbacks do.
 */
@Composable
fun TrackActionsMenu(
    track: DesktopTrack,
    modifier: Modifier = Modifier,
    isSaved: Boolean = false,
    playlists: List<Playlist> = emptyList(),
    onShare: (DesktopTrack) -> Unit = {},
    onPlayNext: (DesktopTrack) -> Unit = {},
    onAddToQueue: (DesktopTrack) -> Unit = {},
    onAddToPlaylist: (playlistId: String, track: DesktopTrack) -> Unit = { _, _ -> },
    onCreatePlaylistWithTrack: (name: String, track: DesktopTrack) -> Unit = { _, _ -> },
    onToggleSave: (DesktopTrack) -> Unit = {},
    onViewAlbum: (DesktopTrack) -> Unit = {},
    onViewArtist: (DesktopTrack) -> Unit = {},
    onShowLyrics: (DesktopTrack) -> Unit = {},
    iconSize: Dp = 18.dp,
    buttonSize: Dp = VeluneSizing.iconButton,
    showLyricsAction: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    var showPlaylists by remember { mutableStateOf(false) }
    var showNewPlaylist by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var newPlaylistError by remember { mutableStateOf<String?>(null) }

    Box(modifier = modifier) {
        IconButton(
            icon = { MoreOptionsIcon(it, iconSize) },
            label = "More actions for ${track.title}",
            onClick = {
                showPlaylists = false
                expanded = true
            },
            size = buttonSize,
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
                showPlaylists = false
            },
        ) {
            if (showPlaylists) {
                DropdownMenuItem(
                    text = { Text("Add to playlist") },
                    onClick = { showPlaylists = false },
                )
                if (playlists.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text("No playlists yet") },
                        onClick = {},
                        enabled = false,
                    )
                } else {
                    playlists.asReversed().forEach { playlist ->
                        DropdownMenuItem(
                            text = { Text(playlist.name) },
                            onClick = {
                                expanded = false
                                showPlaylists = false
                                onAddToPlaylist(playlist.id, track)
                            },
                        )
                    }
                }
            } else {
                DropdownMenuItem(
                    text = { Text("Play next") },
                    onClick = {
                        expanded = false
                        onPlayNext(track)
                    },
                )
                DropdownMenuItem(
                    text = { Text("Add to queue") },
                    onClick = {
                        expanded = false
                        onAddToQueue(track)
                    },
                )
                DropdownMenuItem(
                    text = { Text("Add to playlist") },
                    onClick = { showPlaylists = true },
                )
                DropdownMenuItem(
                    text = { Text("New playlist…") },
                    onClick = {
                        expanded = false
                        newPlaylistName = ""
                        newPlaylistError = null
                        showNewPlaylist = true
                    },
                )
                DropdownMenuItem(
                    text = { Text(if (isSaved) "Remove from saved" else "Save") },
                    onClick = {
                        expanded = false
                        onToggleSave(track)
                    },
                )
                if (track.album != null && track.album.title.isNotBlank()) {
                    DropdownMenuItem(
                        text = { Text("View album") },
                        onClick = {
                            expanded = false
                            onViewAlbum(track)
                        },
                    )
                }
                if (track.artists.any { it.name.isNotBlank() }) {
                    DropdownMenuItem(
                        text = { Text("View artist") },
                        onClick = {
                            expanded = false
                            onViewArtist(track)
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text("Share track") },
                    onClick = {
                        expanded = false
                        onShare(track)
                    },
                )
                if (showLyricsAction) {
                    DropdownMenuItem(
                        text = { Text("Show lyrics") },
                        onClick = {
                            expanded = false
                            onShowLyrics(track)
                        },
                    )
                }
            }
        }
    }

    if (showNewPlaylist) {
        AlertDialog(
            onDismissRequest = { showNewPlaylist = false },
            title = { Text("New playlist", style = VeluneType.Heading, color = VelunePalette.OnSurface) },
            text = {
                Column {
                    Text(
                        text = "Create a playlist with “${track.title}”.",
                        style = VeluneType.Body,
                        color = VelunePalette.TextSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = newPlaylistName,
                        onValueChange = {
                            newPlaylistName = it
                            newPlaylistError = null
                        },
                        singleLine = true,
                        isError = newPlaylistError != null,
                        placeholder = { Text("Playlist name") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    newPlaylistError?.let {
                        Text(
                            text = it,
                            style = VeluneType.Caption,
                            color = VelunePalette.Negative,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            },
            confirmButton = {
                PillButton(
                    text = "Create",
                    primary = true,
                    compact = true,
                    onClick = {
                        val error = playlistNameError(newPlaylistName)
                        if (error != null) {
                            newPlaylistError = error
                        } else {
                            showNewPlaylist = false
                            onCreatePlaylistWithTrack(newPlaylistName.trim(), track)
                        }
                    },
                )
            },
            dismissButton = {
                PillButton(text = "Cancel", compact = true, onClick = { showNewPlaylist = false })
            },
        )
    }
}

/**
 * Shared overload wired to [TrackActionHandlers]. Lyrics are only offered for the loaded
 * track because the Lyrics overlay follows the player's current track.
 */
@Composable
fun TrackActionsMenu(
    track: DesktopTrack,
    actions: TrackActionHandlers,
    isCurrent: Boolean,
    onShowLyrics: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 16.dp,
    buttonSize: Dp = 32.dp,
) {
    TrackActionsMenu(
        track = track,
        modifier = modifier,
        isSaved = track.id in actions.savedIds,
        playlists = actions.playlists,
        onShare = actions.onShare,
        onPlayNext = actions.onPlayNext,
        onAddToQueue = actions.onAddToQueue,
        onAddToPlaylist = actions.onAddToPlaylist,
        onCreatePlaylistWithTrack = actions.onCreatePlaylistWithTrack,
        onToggleSave = actions.onToggleSave,
        onViewAlbum = actions.onViewAlbum,
        onViewArtist = actions.onViewArtist,
        onShowLyrics = { onShowLyrics() },
        iconSize = iconSize,
        buttonSize = buttonSize,
        showLyricsAction = isCurrent,
    )
}

/** Validation shared by the new-playlist dialog; mirrors VeluneStore.createPlaylist rules. */
internal fun playlistNameError(name: String): String? {
    val clean = name.trim()
    return when {
        clean.isEmpty() -> "Playlist name cannot be empty"
        clean.length > 100 -> "Playlist name is too long"
        else -> null
    }
}

/** Share text for a track — a real YouTube Music URL. */
fun trackShareText(track: DesktopTrack): String =
    "https://music.youtube.com/watch?v=${track.id}"

/** Shared album detail target for a track; null when the track has no usable album metadata. */
fun albumDetailTarget(track: DesktopTrack): DiscoveryAlbum? {
    val album = track.album ?: return null
    if (album.id.isBlank() || album.title.isBlank()) return null
    return DiscoveryAlbum(
        browseId = album.id,
        title = album.title,
        artistName = track.artists.firstOrNull()?.name?.takeIf { it.isNotBlank() },
        thumbnailUrl = track.thumbnailUrl,
    )
}

/** Shared artist detail target from the track's first artist carrying a provider browse id. */
fun artistDetailTarget(track: DesktopTrack): DiscoveryArtist? {
    val artist = track.artists.firstOrNull { !it.id.isNullOrBlank() && it.name.isNotBlank() } ?: return null
    return DiscoveryArtist(
        id = artist.id,
        name = artist.name,
        thumbnailUrl = artist.thumbnailUrl,
    )
}
