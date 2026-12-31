package com.nikhil.desktop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.player.PlayGlyph
import com.nikhil.desktop.storage.Playlist
import com.nikhil.desktop.storage.VeluneStore
import com.nikhil.desktop.ui.actions.playlistNameError
import com.nikhil.desktop.ui.screens.trackCountLabel
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneRadius
import com.nikhil.desktop.ui.theme.VeluneType

/**
 * Square playlist cover: one track's real artwork, a 2x2 collage for 2+ tracks, or a neutral
 * charcoal tile for an empty playlist. Collage cells use the shared artwork shimmer while
 * thumbnails load, so hand-made playlists carry no decorative colour shell.
 */
@Composable
fun PlaylistCover(tracks: List<DesktopTrack>, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(ArtworkShape)
            .background(VelunePalette.SurfaceElev),
    ) {
        when {
            tracks.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    QueueIcon(color = VelunePalette.TextTertiary, iconSize = 30.dp)
                }
            }
            tracks.size == 1 -> {
                TrackArtwork(
                    url = tracks[0].artworkUrl,
                    videoId = tracks[0].id,
                    shape = ArtworkShape,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.weight(1f).fillMaxWidth()) {
                        CoverCell(tracks.getOrNull(0))
                        CoverCell(tracks.getOrNull(1))
                    }
                    Row(Modifier.weight(1f).fillMaxWidth()) {
                        CoverCell(tracks.getOrNull(2))
                        CoverCell(tracks.getOrNull(3))
                    }
                }
            }
        }
        Box(Modifier.matchParentSize().border(1.dp, VelunePalette.BorderSoft, ArtworkShape))
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.CoverCell(track: DesktopTrack?) {
    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
        if (track != null) {
            TrackArtwork(
                url = track.artworkUrl,
                videoId = track.id,
                shape = RectangleShape,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(Modifier.fillMaxSize().background(VelunePalette.SurfaceElev))
        }
    }
}

/**
 * Playlist collection card shared by the Playlists screen and Library's Playlists tab.
 * Click opens the playlist; the play disc starts it; the overflow menu exposes real
 * Open / Play / Rename / Delete actions. Rename and Delete use dialogs and persist via [store].
 */
@Composable
fun PlaylistCard(
    playlist: Playlist,
    tracks: List<DesktopTrack>,
    store: VeluneStore,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(VeluneRadius.panel)

    Column(
        modifier = modifier
            .hoverScale(interactionSource, scale = 1.02f)
            .background(VelunePalette.SurfaceMid, shape)
            .border(
                width = 1.dp,
                color = when {
                    selected -> VelunePalette.Accent
                    focused || hovered -> VelunePalette.Border
                    else -> VelunePalette.BorderSoft
                },
                shape = shape,
            )
            .then(focusedRing(focused, shape))
            .hoverable(interactionSource)
            .focusable(interactionSource = interactionSource)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onOpen)
            .padding(10.dp),
    ) {
        Box(Modifier.fillMaxWidth()) {
            PlaylistCover(tracks = tracks, modifier = Modifier.fillMaxWidth())
            if (tracks.isNotEmpty()) {
                PlayCircleButton(
                    glyph = PlayGlyph.PLAY,
                    label = "Play playlist ${playlist.name}",
                    onClick = onPlay,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp),
                    size = 40.dp,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = VeluneType.TrackTitle,
                    color = VelunePalette.OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = trackCountLabel(tracks.size),
                    style = VeluneType.Small,
                    color = VelunePalette.TextSecondary,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            Box {
                IconButton(
                    icon = { MoreOptionsIcon(it, 16.dp) },
                    label = "More actions for ${playlist.name}",
                    onClick = { menuExpanded = true },
                    size = 30.dp,
                )
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("Open playlist") },
                        onClick = {
                            menuExpanded = false
                            onOpen()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Play") },
                        enabled = tracks.isNotEmpty(),
                        onClick = {
                            menuExpanded = false
                            onPlay()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Rename…") },
                        onClick = {
                            menuExpanded = false
                            showRename = true
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete playlist…") },
                        onClick = {
                            menuExpanded = false
                            showDelete = true
                        },
                    )
                }
            }
        }
    }

    if (showRename) {
        PlaylistNameDialog(
            title = "Rename playlist",
            initialName = playlist.name,
            confirmLabel = "Rename",
            onDismiss = { showRename = false },
            onConfirm = { name ->
                val error = playlistNameError(name)
                    ?: if (store.renamePlaylist(playlist.id, name)) null else "Playlist no longer exists."
                if (error == null) onNotice("Renamed playlist to “${name.trim()}”.")
                error
            },
        )
    }
    if (showDelete) {
        ConfirmDialog(
            title = "Delete playlist?",
            message = "“${playlist.name}” will be deleted from this device. Saved songs and other playlists are not affected.",
            confirmLabel = "Delete",
            onDismiss = { showDelete = false },
            onConfirm = {
                showDelete = false
                if (store.deletePlaylist(playlist.id)) onNotice("Deleted playlist “${playlist.name}”.")
            },
        )
    }
}

/**
 * Shared playlist rename dialog. [onConfirm] receives the raw field text, validates and returns
 * an error message, or null on success; success closes the dialog.
 */
@Composable
fun PlaylistNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> String?,
) {
    var name by remember { mutableStateOf(initialName) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, style = VeluneType.Heading, color = VelunePalette.OnSurface) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        if (it.length <= 100) {
                            name = it
                            error = null
                        }
                    },
                    singleLine = true,
                    isError = error != null,
                    placeholder = { Text("Playlist name") },
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let {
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
                text = confirmLabel,
                primary = true,
                compact = true,
                onClick = {
                    val failure = onConfirm(name)
                    if (failure == null) onDismiss() else error = failure
                },
            )
        },
        dismissButton = {
            PillButton(text = "Cancel", compact = true, onClick = onDismiss)
        },
    )
}
