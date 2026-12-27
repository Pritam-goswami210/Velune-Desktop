package com.nikhil.desktop.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.music.DiscoveryAlbum
import com.nikhil.desktop.music.DiscoveryArtist
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.storage.LibraryData
import com.nikhil.desktop.storage.VeluneStore
import com.nikhil.desktop.ui.actions.TrackActionHandlers
import com.nikhil.desktop.ui.actions.TrackActionsMenu
import com.nikhil.desktop.ui.components.AlbumCard
import com.nikhil.desktop.ui.components.ArtistCard
import com.nikhil.desktop.ui.components.NoticeBanner
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.components.PillShape
import com.nikhil.desktop.ui.components.PlaylistCard
import com.nikhil.desktop.ui.components.SaveToggleButton
import com.nikhil.desktop.ui.components.TrackRow
import com.nikhil.desktop.ui.components.focusedRing
import com.nikhil.desktop.ui.layout.ResponsiveGrid
import com.nikhil.desktop.ui.layout.contentGridColumns
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneType

/**
 * Library: saved songs, saved albums, followed artists and local playlists — every tab is
 * backed by locally persisted data. Saved songs use the shared track row and action menu,
 * albums/artists reuse the shared discovery cards, and playlists use the shared collage card.
 */
@Composable
fun LibraryScreen(
    windowWidth: Dp,
    data: LibraryData,
    store: VeluneStore,
    actions: TrackActionHandlers,
    currentTrackId: String?,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onPlayList: (List<DesktopTrack>) -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onShowLyrics: () -> Unit,
    notice: String?,
    onDismissNotice: () -> Unit,
    onOpenAlbum: (DiscoveryAlbum) -> Unit = {},
    onOpenArtist: (DiscoveryArtist) -> Unit = {},
    playbackState: PlaybackState = PlaybackState.Idle,
    modifier: Modifier = Modifier,
) {
    val tabs = libraryTabsFor(data)
    var selectedTabIndex by remember { mutableStateOf(0) }
    val selectedTab = tabs.getOrNull(selectedTabIndex)?.key ?: LibraryTabKey.SavedSongs
    val savedSongs = remember(data.savedTracks, data.tracks) { savedSongsForLibrary(data) }
    val savedAlbums = remember(data.savedAlbums) { savedAlbumsForLibrary(data) }
    val followedArtists = remember(data.followedArtists) { followedArtistsForLibrary(data) }
    val playlists = remember(data.playlists) { playlistsNewestFirst(data) }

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
                    Text(text = "Library", style = VeluneType.ScreenTitle, color = VelunePalette.OnSurface)
                    Text(
                        text = "${savedSongs.size} songs · ${savedAlbums.size} albums · ${followedArtists.size} artists · ${playlists.size} playlists on this device",
                        style = VeluneType.Small,
                        color = VelunePalette.TextSecondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                when {
                    selectedTab == LibraryTabKey.SavedSongs && savedSongs.isNotEmpty() -> PillButton(
                        text = "Play all",
                        onClick = { onPlayList(savedSongs) },
                        primary = true,
                    )
                    selectedTab == LibraryTabKey.Playlists && playlists.isNotEmpty() -> PillButton(
                        text = "Open playlists",
                        onClick = onOpenPlaylists,
                    )
                }
            }
            Row(
                modifier = Modifier.padding(top = 16.dp, bottom = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                tabs.forEachIndexed { index, tab ->
                    LibraryTab(
                        tab = tab,
                        isSelected = index == selectedTabIndex,
                        onSelect = { selectedTabIndex = index },
                    )
                }
            }

            when (selectedTab) {
                LibraryTabKey.SavedSongs -> {
                    if (savedSongs.isEmpty()) {
                        LibraryEmpty(
                            title = "Your library is quiet",
                            description = "Save a song from search, Home, or any track's three-dot menu and it appears here.",
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            savedSongs.forEach { track ->
                                val album = track.album?.title?.takeIf { it.isNotBlank() }
                                TrackRow(
                                    track = track,
                                    isCurrent = track.id == currentTrackId,
                                    playbackState = playbackState,
                                    onPlay = { onPlayTrack(track, savedSongs) },
                                    caption = album,
                                    trailing = {
                                        SaveToggleButton(
                                            isSaved = true,
                                            onToggle = {
                                                if (store.removeTrack(track.id)) {
                                                    actions.onNotice("Removed “${track.title}” from saved.")
                                                }
                                            },
                                        )
                                        TrackActionsMenu(
                                            track = track,
                                            actions = actions,
                                            isCurrent = track.id == currentTrackId,
                                            onShowLyrics = onShowLyrics,
                                            buttonSize = 32.dp,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
                LibraryTabKey.Albums -> {
                    if (savedAlbums.isEmpty()) {
                        LibraryEmpty(
                            title = "No saved albums yet",
                            description = "Save an album from its page and it appears here for quick access.",
                        )
                    } else {
                        ResponsiveGrid(
                            columns = contentGridColumns(windowWidth),
                            itemCount = savedAlbums.size,
                        ) { index ->
                            val saved = savedAlbums[index]
                            val album = DiscoveryAlbum(
                                browseId = saved.id,
                                title = saved.title,
                                artistName = saved.artistName,
                                thumbnailUrl = saved.thumbnailUrl,
                            )
                            AlbumCard(album = album, onClick = { onOpenAlbum(album) })
                        }
                    }
                }
                LibraryTabKey.Artists -> {
                    if (followedArtists.isEmpty()) {
                        LibraryEmpty(
                            title = "No followed artists yet",
                            description = "Follow an artist from their page and they appear here.",
                        )
                    } else {
                        ResponsiveGrid(
                            columns = contentGridColumns(windowWidth),
                            itemCount = followedArtists.size,
                        ) { index ->
                            val followed = followedArtists[index]
                            val artist = DiscoveryArtist(
                                id = followed.id,
                                name = followed.name,
                                thumbnailUrl = followed.thumbnailUrl,
                            )
                            ArtistCard(artist = artist, onClick = { onOpenArtist(artist) })
                        }
                    }
                }
                LibraryTabKey.Playlists -> {
                    if (playlists.isEmpty()) {
                        LibraryEmpty(
                            title = "No playlists yet",
                            description = "Open Playlists to create one, then add tracks from your queue, saved songs, or any three-dot menu.",
                        )
                    } else {
                        ResponsiveGrid(
                            columns = contentGridColumns(windowWidth),
                            itemCount = playlists.size,
                        ) { index ->
                            val playlist = playlists[index]
                            val tracks = playlistTracksFor(playlist, data)
                            PlaylistCard(
                                playlist = playlist,
                                tracks = tracks,
                                store = store,
                                onOpen = { onOpenPlaylist(playlist.id) },
                                onPlay = { if (tracks.isNotEmpty()) onPlayList(tracks) },
                                onNotice = actions.onNotice,
                            )
                        }
                    }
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
}

@Composable
private fun LibraryEmpty(title: String, description: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 340.dp),
        contentAlignment = Alignment.Center,
    ) {
        EmptyState(title = title, description = description)
    }
}

/**
 * Library tab pill with a real count: active tab uses field + ink, idle tabs stay outlined.
 */
@Composable
private fun LibraryTab(
    tab: LibraryTab,
    isSelected: Boolean,
    onSelect: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }

    val borderColor = when {
        isSelected -> VelunePalette.Accent
        hovered -> VelunePalette.Border
        else -> VelunePalette.BorderSoft
    }
    val label = "${tab.label} · ${tab.count}"

    Box(
        modifier = Modifier
            .background(
                color = when {
                    isSelected -> VelunePalette.Accent
                    hovered -> VelunePalette.SurfaceRaised
                    else -> Color.Transparent
                },
                shape = PillShape,
            )
            .border(1.dp, borderColor, PillShape)
            .then(focusedRing(focused))
            .focusable(interactionSource = interactionSource)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onSelect)
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .semantics { contentDescription = "Library tab: $label" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = if (isSelected) VeluneType.Tab.copy(fontWeight = FontWeight.Bold) else VeluneType.Tab,
            color = if (isSelected) VelunePalette.OnAccent else VelunePalette.TextSecondary,
        )
    }
}

/**
 * Shared empty state (localhost .empty-state): 80dp rounded glyph tile, 18/700 title,
 * 14px secondary description. Public so search results and placeholder destinations
 * can reuse it, as planned in VELUNE_DESKTOP_DESIGN_PLAN.md §3.2/§6.
 */
@Composable
fun EmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .semantics {}
            .padding(horizontal = 24.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .background(VelunePalette.SurfaceMid, RoundedCornerShape(20.dp))
                .border(1.dp, VelunePalette.BorderSoft, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center,
        ) {
            // Localhost .empty-glyph music note (24-unit viewBox, rendered at 32dp)
            Canvas(modifier = Modifier.size(32.dp)) {
                val u = size.minDimension / 24f
                fun pt(x: Float, y: Float) = Offset(x * u, y * u)
                val stroke = 2.dp.toPx()
                val s = VelunePalette.TextSecondary
                drawLine(s, pt(9f, 16.5f), pt(9f, 6f), stroke, StrokeCap.Round)
                drawLine(s, pt(9f, 6f), pt(18f, 4f), stroke, StrokeCap.Round)
                drawLine(s, pt(18f, 4f), pt(18f, 13f), stroke, StrokeCap.Round)
                drawOval(
                    color = s,
                    topLeft = pt(4.6f, 14.6f),
                    size = Size(4.4f * u, 3.8f * u),
                )
                drawOval(
                    color = s,
                    topLeft = pt(13.6f, 11.1f),
                    size = Size(4.4f * u, 3.8f * u),
                )
            }
        }
        Text(
            text = title,
            style = VeluneType.Subheading,
            color = VelunePalette.OnSurface,
            modifier = Modifier.padding(top = 16.dp),
        )
        Text(
            text = description,
            style = VeluneType.Caption,
            color = VelunePalette.TextSecondary,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}
