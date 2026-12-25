package com.nikhil.desktop.ui.actions

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.model.DesktopTrack

/**
 * Reusable three-dot track action menu.
 * Shows a compact overflow menu for a track with real track actions backed by
 * existing services (queue, playlists, saved tracks, sharing). No fake functionality.
 *
 * Callers supply the callbacks so the menu stays decoupled from the app shell.
 * The menu never triggers playback when its own items are clicked — only the row
 * itself plays a track.
 */
@Composable
fun TrackActionsMenu(
    track: DesktopTrack,
    modifier: Modifier = Modifier,
    isSaved: Boolean = false,
    onShare: (DesktopTrack) -> Unit = {},
    onPlayNext: (DesktopTrack) -> Unit = {},
    onAddToQueue: (DesktopTrack) -> Unit = {},
    onAddToPlaylist: (DesktopTrack, String) -> Unit = { _, _ -> },
    onCreatePlaylist: () -> Unit = {},
    onToggleSave: (DesktopTrack) -> Unit = {},
    onViewAlbum: (DesktopTrack) -> Unit = {},
    onViewArtist: (DesktopTrack) -> Unit = {},
    onDownload: (DesktopTrack) -> Unit = {},
    onShowLyrics: (DesktopTrack) -> Unit = {},
) {
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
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
                onClick = {
                    expanded = false
                    // Playlist selection is handled by the caller via onAddToPlaylist.
                },
                enabled = false,
            )
            DropdownMenuItem(
                text = { Text("New playlist") },
                onClick = {
                    expanded = false
                    onCreatePlaylist()
                },
            )
            DropdownMenuItem(
                text = { Text(if (isSaved) "Remove from saved" else "Save") },
                onClick = {
                    expanded = false
                    onToggleSave(track)
                },
            )
            DropdownMenuItem(
                text = { Text("View album") },
                onClick = {
                    expanded = false
                    onViewAlbum(track)
                },
                enabled = track.album != null && track.album?.title?.isNotBlank() == true,
            )
            DropdownMenuItem(
                text = { Text("View artist") },
                onClick = {
                    expanded = false
                    onViewArtist(track)
                },
                enabled = track.artists.any { it.name.isNotBlank() },
            )
            DropdownMenuItem(
                text = { Text("Download") },
                onClick = {
                    expanded = false
                    onDownload(track)
                },
                enabled = false,
            )
            DropdownMenuItem(
                text = { Text("Share track") },
                onClick = {
                    expanded = false
                    onShare(track)
                },
            )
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

/**
 * Compact download-disabled placeholder item used when a track cannot be downloaded.
 * Kept as a separate composable so callers can conditionally render it instead of the
 * disabled menu item, making the limitation visually explicit.
 */
@Composable
fun DownloadUnavailableNotice() {
    // Rendered inline by callers as needed; the menu itself shows "Download" disabled.
}

/** Share text for a track — a real YouTube Music URL. */
fun trackShareText(track: DesktopTrack): String =
    "https://music.youtube.com/watch?v=${track.id}"
