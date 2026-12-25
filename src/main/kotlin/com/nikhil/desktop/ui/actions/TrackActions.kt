package com.nikhil.desktop.ui.actions

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
 * Shows a compact overflow menu for a track with sharing and common track actions.
 * Keep actions desktop-relevant; do not add fake functionality.
 */
@Composable
fun TrackActionsMenu(
    track: DesktopTrack,
    modifier: Modifier = Modifier,
    onShare: (DesktopTrack) -> Unit = {},
    onAddToQueue: (DesktopTrack) -> Unit = {},
    onGoToArtist: (DesktopTrack) -> Unit = {},
    onShowLyrics: (DesktopTrack) -> Unit = {},
) {
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .padding(end = 8.dp),
        ) {
            // Placeholder for the three-dot button owned by the caller if preferred.
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = { Text("Share track") },
                onClick = {
                    expanded = false
                    onShare(track)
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
                text = { Text("Go to artist") },
                onClick = {
                    expanded = false
                    onGoToArtist(track)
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
