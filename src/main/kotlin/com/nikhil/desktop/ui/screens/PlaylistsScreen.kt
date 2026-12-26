package com.nikhil.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.storage.LibraryData
import com.nikhil.desktop.storage.Playlist
import com.nikhil.desktop.storage.VeluneStore
import com.nikhil.desktop.ui.actions.TrackActionHandlers
import com.nikhil.desktop.ui.actions.TrackActionsMenu
import com.nikhil.desktop.ui.actions.playlistNameError
import com.nikhil.desktop.ui.components.ArrowDownIcon
import com.nikhil.desktop.ui.components.ArrowUpIcon
import com.nikhil.desktop.ui.components.ConfirmDialog
import com.nikhil.desktop.ui.components.IconButton
import com.nikhil.desktop.ui.components.MoreOptionsIcon
import com.nikhil.desktop.ui.components.NoticeBanner
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.components.PlaylistCard
import com.nikhil.desktop.ui.components.PlaylistCover
import com.nikhil.desktop.ui.components.PlaylistNameDialog
import com.nikhil.desktop.ui.components.TrackRow
import com.nikhil.desktop.ui.components.TrashIcon
import com.nikhil.desktop.ui.layout.ResponsiveGrid
import com.nikhil.desktop.ui.layout.contentGridColumns
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneRadius
import com.nikhil.desktop.ui.theme.VeluneType

/**
 * Local playlists: real collage cards in a content-width grid plus an inline detail panel.
 * Create, rename, delete (confirmed), add queue/saved tracks, reorder, remove and play all
 * persist synchronously through [VeluneStore]; no fabricated covers, metadata or counts.
 */
@Composable
fun PlaylistsScreen(
    windowWidth: Dp,
    store: VeluneStore,
    queueTracks: List<DesktopTrack>,
    actions: TrackActionHandlers,
    currentTrackId: String?,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onPlayList: (List<DesktopTrack>) -> Unit,
    onShuffleList: (List<DesktopTrack>) -> Unit,
    onShowLyrics: () -> Unit,
    notice: String?,
    onDismissNotice: () -> Unit,
    playbackState: PlaybackState = PlaybackState.Idle,
    initialPlaylistId: String? = null,
    onConsumeInitialPlaylist: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val data by store.data.collectAsState()
    var selectedId by remember { mutableStateOf(initialPlaylistId) }
    var showCreate by remember { mutableStateOf(false) }
    val detailRequester = remember { BringIntoViewRequester() }
    val selected = data.playlists.firstOrNull { it.id == selectedId }
    val playlists = remember(data.playlists) { playlistsNewestFirst(data) }

    LaunchedEffect(initialPlaylistId) {
        if (initialPlaylistId != null) {
            selectedId = initialPlaylistId
            onConsumeInitialPlaylist()
        }
    }
    LaunchedEffect(selectedId) {
        if (selectedId != null) detailRequester.bringIntoView()
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                    Text(
                        text = "Your collection".uppercase(),
                        style = VeluneType.Badge,
                        color = VelunePalette.TextTertiary,
                    )
                    Text(
                        text = "Playlists",
                        style = VeluneType.ScreenTitle,
                        color = VelunePalette.OnSurface,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Text(
                        text = if (playlists.size == 1) "1 playlist · stored locally"
                        else "${playlists.size} playlists · stored locally",
                        style = VeluneType.Small,
                        color = VelunePalette.TextSecondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                PillButton(
                    text = "Create playlist",
                    primary = true,
                    onClick = { showCreate = true },
                )
            }

            if (playlists.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 320.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        EmptyState(
                            title = "No playlists yet",
                            description = "Create a playlist, then add your queue, saved songs, or individual tracks from any three-dot menu.",
                        )
                        PillButton(
                            text = "Create playlist",
                            primary = true,
                            onClick = { showCreate = true },
                        )
                    }
                }
            } else {
                ResponsiveGrid(
                    columns = contentGridColumns(windowWidth),
                    itemCount = playlists.size,
                    modifier = Modifier.padding(top = 22.dp),
                ) { index ->
                    val playlist = playlists[index]
                    val tracks = playlistTracksFor(playlist, data)
                    PlaylistCard(
                        playlist = playlist,
                        tracks = tracks,
                        store = store,
                        selected = playlist.id == selectedId,
                        onOpen = {
                            selectedId = if (selectedId == playlist.id) null else playlist.id
                        },
                        onPlay = { if (tracks.isNotEmpty()) onPlayList(tracks) },
                        onNotice = actions.onNotice,
                    )
                }
            }

            if (selected != null) {
                key(selected.id) {
                    PlaylistDetail(
                        playlist = selected,
                        data = data,
                        queueTracks = queueTracks,
                        actions = actions,
                        currentTrackId = currentTrackId,
                        playbackState = playbackState,
                        onPlayTrack = onPlayTrack,
                        onPlayList = onPlayList,
                        onShuffleList = onShuffleList,
                        onShowLyrics = onShowLyrics,
                        store = store,
                        onDeleted = { selectedId = null },
                        modifier = Modifier.bringIntoViewRequester(detailRequester),
                    )
                }
            }
        }

        if (notice != null) {
            NoticeBanner(
                text = notice,
                onDismiss = onDismissNotice,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .widthIn(max = 560.dp),
            )
        }
    }

    if (showCreate) {
        PlaylistNameDialog(
            title = "New playlist",
            initialName = "",
            confirmLabel = "Create",
            onDismiss = { showCreate = false },
            onConfirm = { name ->
                val error = playlistNameError(name)
                if (error != null) {
                    error
                } else {
                    runCatching { store.createPlaylist(name) }.fold(
                        onSuccess = { playlist ->
                            selectedId = playlist.id
                            actions.onNotice("Created playlist “${playlist.name}”.")
                            null
                        },
                        onFailure = { it.message ?: "Couldn't create playlist." },
                    )
                }
            },
        )
    }
}

@Composable
private fun PlaylistDetail(
    playlist: Playlist,
    data: LibraryData,
    queueTracks: List<DesktopTrack>,
    actions: TrackActionHandlers,
    currentTrackId: String?,
    playbackState: PlaybackState,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onPlayList: (List<DesktopTrack>) -> Unit,
    onShuffleList: (List<DesktopTrack>) -> Unit,
    onShowLyrics: () -> Unit,
    store: VeluneStore,
    onDeleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tracks = playlistTracksFor(playlist, data)
    val saved = savedSongsForLibrary(data)
    var menuExpanded by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    val panelShape = RoundedCornerShape(VeluneRadius.panel)

    Column(modifier = modifier.fillMaxWidth().padding(top = 28.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VelunePalette.SurfaceMid, panelShape)
                .border(1.dp, VelunePalette.BorderSoft, panelShape)
                .padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                PlaylistCover(
                    tracks = tracks,
                    modifier = Modifier.size(144.dp),
                )
                Column(modifier = Modifier.weight(1f).padding(start = 18.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Playlist".uppercase(),
                                style = VeluneType.Badge,
                                color = VelunePalette.TextTertiary,
                            )
                            Text(
                                text = playlist.name,
                                style = VeluneType.Heading,
                                color = VelunePalette.OnSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        Box {
                            IconButton(
                                icon = { MoreOptionsIcon(it, 16.dp) },
                                label = "More actions for ${playlist.name}",
                                onClick = { menuExpanded = true },
                                size = 32.dp,
                            )
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                            ) {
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
                    Text(
                        text = "${trackCountLabel(tracks.size)} · ${playlistUpdatedLabel(playlist.updatedAt)} · stored locally",
                        style = VeluneType.Small,
                        color = VelunePalette.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Row(
                        modifier = Modifier.padding(top = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PillButton(
                            text = "Play",
                            primary = true,
                            enabled = tracks.isNotEmpty(),
                            onClick = { if (tracks.isNotEmpty()) onPlayList(tracks) },
                        )
                        PillButton(
                            text = "Shuffle",
                            enabled = tracks.isNotEmpty(),
                            onClick = { if (tracks.isNotEmpty()) onShuffleList(tracks) },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PillButton(
                    text = "Add queue (${queueTracks.size})",
                    compact = true,
                    enabled = queueTracks.isNotEmpty(),
                    onClick = {
                        val added = store.addTracksToPlaylist(playlist.id, queueTracks)
                        actions.onNotice(
                            if (added > 0) "Added $added from the queue."
                            else "Queue tracks are already in this playlist.",
                        )
                    },
                )
                PillButton(
                    text = "Add saved (${saved.size})",
                    compact = true,
                    enabled = saved.isNotEmpty(),
                    onClick = {
                        val added = store.addTracksToPlaylist(playlist.id, saved)
                        actions.onNotice(
                            if (added > 0) "Added $added saved songs."
                            else "Saved songs are already in this playlist.",
                        )
                    },
                )
            }
        }

        if (tracks.isEmpty()) {
            Text(
                text = "This playlist is empty. Add your current queue or saved songs, or use a track's three-dot menu to add tracks.",
                style = VeluneType.Caption,
                color = VelunePalette.TextSecondary,
                modifier = Modifier.padding(top = 16.dp),
            )
        } else {
            Column(
                modifier = Modifier.padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tracks.forEachIndexed { index, track ->
                    PlaylistTrackRow(
                        index = index,
                        track = track,
                        caption = track.album?.title?.takeIf { it.isNotBlank() },
                        isCurrent = track.id == currentTrackId,
                        playbackState = playbackState,
                        canMoveUp = index > 0,
                        canMoveDown = index < tracks.lastIndex,
                        actions = actions,
                        onShowLyrics = onShowLyrics,
                        onPlay = { onPlayTrack(track, tracks) },
                        onMoveUp = {
                            if (store.movePlaylistTrack(playlist.id, index, index - 1)) {
                                actions.onNotice("Moved “${track.title}” up.")
                            } else {
                                actions.onNotice("Couldn't move “${track.title}”.")
                            }
                        },
                        onMoveDown = {
                            if (store.movePlaylistTrack(playlist.id, index, index + 1)) {
                                actions.onNotice("Moved “${track.title}” down.")
                            } else {
                                actions.onNotice("Couldn't move “${track.title}”.")
                            }
                        },
                        onRemove = {
                            if (store.removeFromPlaylist(playlist.id, track.id)) {
                                actions.onNotice("Removed “${track.title}” from “${playlist.name}”.")
                            } else {
                                actions.onNotice("Couldn't remove “${track.title}”.")
                            }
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
                if (error == null) actions.onNotice("Renamed playlist to “${name.trim()}”.")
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
                if (store.deletePlaylist(playlist.id)) {
                    onDeleted()
                    actions.onNotice("Deleted playlist “${playlist.name}”.")
                } else {
                    actions.onNotice("Playlist no longer exists.")
                }
            },
        )
    }
}

@Composable
private fun PlaylistTrackRow(
    index: Int,
    track: DesktopTrack,
    caption: String?,
    isCurrent: Boolean,
    playbackState: PlaybackState,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    actions: TrackActionHandlers,
    onShowLyrics: () -> Unit,
    onPlay: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    TrackRow(
        track = track,
        index = index,
        caption = caption,
        isCurrent = isCurrent,
        playbackState = playbackState,
        onPlay = onPlay,
        // Row controls must not move under the cursor on hover (hit-testing follows the scale).
        scaleOnHover = false,
        trailing = {
            IconButton(
                icon = { ArrowUpIcon(it) },
                label = "Move up",
                onClick = onMoveUp,
                enabled = canMoveUp,
                size = 32.dp,
            )
            IconButton(
                icon = { ArrowDownIcon(it) },
                label = "Move down",
                onClick = onMoveDown,
                enabled = canMoveDown,
                size = 32.dp,
            )
            IconButton(
                icon = { TrashIcon(it) },
                label = "Remove ${track.title} from playlist",
                onClick = onRemove,
                size = 32.dp,
            )
            TrackActionsMenu(
                track = track,
                actions = actions,
                isCurrent = isCurrent,
                onShowLyrics = onShowLyrics,
                buttonSize = 32.dp,
            )
        },
    )
}
