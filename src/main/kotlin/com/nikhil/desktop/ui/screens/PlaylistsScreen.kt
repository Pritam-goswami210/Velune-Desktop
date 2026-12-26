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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.player.PlayGlyph
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.player.playGlyphFor
import com.nikhil.desktop.storage.LibraryData
import com.nikhil.desktop.storage.VeluneStore
import com.nikhil.desktop.ui.components.ArrowDownIcon
import com.nikhil.desktop.ui.components.ArrowUpIcon
import com.nikhil.desktop.ui.components.ArtworkShape
import com.nikhil.desktop.ui.components.IconButton
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.components.PillShape
import com.nikhil.desktop.ui.components.TrackArtwork
import com.nikhil.desktop.ui.components.TrackRow
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneType
import kotlin.math.absoluteValue

/**
 * Local playlists: create/delete, add the current queue or all saved songs, reorder
 * (up/down), remove tracks and play a playlist. Everything persists in [VeluneStore].
 */
@Composable
fun PlaylistsScreen(
    store: VeluneStore,
    queueTracks: List<DesktopTrack>,
    currentTrackId: String?,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onPlayList: (List<DesktopTrack>) -> Unit,
    playbackState: PlaybackState = PlaybackState.Idle,
    modifier: Modifier = Modifier,
) {
    val data by store.data.collectAsState()
    var newName by remember { mutableStateOf("") }
    var createError by remember { mutableStateOf<String?>(null) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val selected = data.playlists.firstOrNull { it.id == selectedId }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 24.dp),
    ) {
        Text(text = "Playlists", style = VeluneType.ScreenTitle, color = VelunePalette.OnSurface)

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PlaylistNameField(
                value = newName,
                onValueChange = {
                    newName = it
                    createError = null
                },
                onSubmitted = {
                    val result = runCatching { store.createPlaylist(newName) }
                    result.onSuccess {
                        newName = ""
                        selectedId = it.id
                        createError = null
                    }.onFailure { createError = it.message }
                },
                modifier = Modifier.widthIn(max = 360.dp).weight(1f),
            )
            PillButton(
                text = "New playlist",
                primary = true,
                onClick = {
                    val result = runCatching { store.createPlaylist(newName) }
                    result.onSuccess {
                        newName = ""
                        selectedId = it.id
                        createError = null
                    }.onFailure { createError = it.message }
                },
            )
        }
        createError?.let {
            Text(
                text = it,
                style = VeluneType.Caption,
                color = VelunePalette.Negative,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        if (data.playlists.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().heightIn(min = 300.dp),
                contentAlignment = Alignment.Center,
            ) {
                EmptyState(
                    title = "No playlists yet",
                    description = "Name a playlist above, then add your current queue or saved songs.",
                )
            }
            return@Column
        }

        Column(
            modifier = Modifier.padding(top = 22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            data.playlists.asReversed().forEach { playlist ->
                val isSelected = playlist.id == selectedId
                PlaylistRow(
                    name = playlist.name,
                    subtitle = "${playlist.trackIds.size} ${if (playlist.trackIds.size == 1) "track" else "tracks"}",
                    highlighted = isSelected,
                ) {
                    PillButton(
                        text = if (isSelected) "Close" else "Open",
                        compact = true,
                        onClick = {
                            selectedId = if (isSelected) null else playlist.id
                            statusMessage = null
                        },
                    )
                    PillButton(
                        text = "Play",
                        compact = true,
                        primary = true,
                        enabled = playlist.trackIds.isNotEmpty(),
                        onClick = {
                            val tracks = playlist.trackIds.mapNotNull { data.tracks[it] }
                            if (tracks.isNotEmpty()) onPlayList(tracks)
                        },
                    )
                    PillButton(
                        text = "Delete",
                        compact = true,
                        onClick = {
                            store.deletePlaylist(playlist.id)
                            if (isSelected) selectedId = null
                            statusMessage = null
                        },
                    )
                }
            }
        }

        if (selected != null) {
            PlaylistDetail(
                playlist = selected,
                data = data,
                queueTracks = queueTracks,
                currentTrackId = currentTrackId,
                playbackState = playbackState,
                statusMessage = statusMessage,
                onStatus = { statusMessage = it },
                store = store,
                onPlayTrack = onPlayTrack,
                onPlayList = onPlayList,
            )
        }
    }
}

@Composable
private fun PlaylistDetail(
    playlist: com.nikhil.desktop.storage.Playlist,
    data: LibraryData,
    queueTracks: List<DesktopTrack>,
    currentTrackId: String?,
    playbackState: PlaybackState,
    statusMessage: String?,
    onStatus: (String?) -> Unit,
    store: VeluneStore,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onPlayList: (List<DesktopTrack>) -> Unit,
) {
    val tracks = playlist.trackIds.mapNotNull { data.tracks[it] }
    val saved = data.savedTracks.mapNotNull { data.tracks[it.trackId] }

    Column(modifier = Modifier.fillMaxWidth().padding(top = 28.dp)) {
        Text(text = playlist.name, style = VeluneType.Heading, color = VelunePalette.OnSurface)
        Text(
            text = "${playlist.trackIds.size} ${if (playlist.trackIds.size == 1) "track" else "tracks"} · stored locally",
            style = VeluneType.Small,
            color = VelunePalette.TextTertiary,
            modifier = Modifier.padding(top = 4.dp),
        )
        Row(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PillButton(
                text = "Play all",
                primary = true,
                enabled = tracks.isNotEmpty(),
                onClick = { if (tracks.isNotEmpty()) onPlayList(tracks) },
            )
            PillButton(
                text = "Add queue (${queueTracks.size})",
                enabled = queueTracks.isNotEmpty(),
                onClick = {
                    val added = store.addTracksToPlaylist(playlist.id, queueTracks)
                    onStatus(if (added > 0) "Added $added from the queue." else "Queue tracks are already in this playlist.")
                },
            )
            PillButton(
                text = "Add saved (${saved.size})",
                enabled = saved.isNotEmpty(),
                onClick = {
                    val added = store.addTracksToPlaylist(playlist.id, saved)
                    onStatus(if (added > 0) "Added $added saved songs." else "Saved songs are already in this playlist.")
                },
            )
        }
        statusMessage?.let {
            Text(
                text = it,
                style = VeluneType.Small,
                color = VelunePalette.Success,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        if (tracks.isEmpty()) {
            Text(
                text = "This playlist is empty. Play some music then use “Add queue”, or add saved songs.",
                style = VeluneType.Caption,
                color = VelunePalette.TextSecondary,
                modifier = Modifier.padding(top = 20.dp),
            )
            return@Column
        }

        Column(
            modifier = Modifier.padding(top = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tracks.forEachIndexed { index, track ->
                PlaylistTrackRow(
                    index = index,
                    track = track,
                    isCurrent = track.id == currentTrackId,
                    playbackState = playbackState,
                    canMoveUp = index > 0,
                    canMoveDown = index < tracks.lastIndex,
                    onPlay = { onPlayTrack(track, tracks) },
                    onMoveUp = { store.movePlaylistTrack(playlist.id, index, index - 1) },
                    onMoveDown = { store.movePlaylistTrack(playlist.id, index, index + 1) },
                    onRemove = { store.removeFromPlaylist(playlist.id, track.id) },
                )
            }
        }
    }
}

@Composable
private fun PlaylistRow(
    name: String,
    subtitle: String,
    highlighted: Boolean,
    actions: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(VelunePalette.SurfaceMid, RoundedCornerShape(10.dp))
            .border(
                width = 1.dp,
                color = if (highlighted) VelunePalette.Accent else VelunePalette.BorderSoft,
                shape = RoundedCornerShape(10.dp),
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(
                text = name,
                style = VeluneType.BodyBold,
                color = VelunePalette.OnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = VeluneType.Small,
                color = VelunePalette.TextSecondary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            actions()
        }
    }
}

@Composable
private fun PlaylistTrackRow(
    index: Int,
    track: DesktopTrack,
    isCurrent: Boolean,
    playbackState: PlaybackState,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onPlay: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
): Unit {
    TrackRow(
        track = track,
        index = index,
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
            PillButton(text = "Remove", compact = true, onClick = onRemove)
        },
    )
}

@Composable
private fun PlaylistNameField(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmitted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BasicTextField(
        value = value,
        onValueChange = { if (it.length <= 100) onValueChange(it) },
        singleLine = true,
        textStyle = VeluneType.Body.copy(color = VelunePalette.OnSurface),
        cursorBrush = SolidColor(VelunePalette.Accent),
        modifier = modifier.onPreviewKeyEvent { event ->
            if (event.type == KeyEventType.KeyDown && event.key == Key.Enter) {
                onSubmitted()
                true
            } else {
                false
            }
        },
        decorationBox = { inner ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(VelunePalette.SurfaceMid, PillShape)
                    .border(1.dp, VelunePalette.BorderSoft, PillShape)
                    .padding(horizontal = 18.dp, vertical = 11.dp),
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = "New playlist name",
                        style = VeluneType.Body,
                        color = VelunePalette.TextTertiary,
                    )
                }
                inner()
            }
        },
    )
}
