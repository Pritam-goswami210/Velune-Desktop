package com.nikhil.desktop.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.music.DiscoveryAlbum
import com.nikhil.desktop.music.DiscoveryArtist
import com.nikhil.desktop.music.DiscoveryArtistDetail
import com.nikhil.desktop.music.DiscoveryRepository
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.ui.DetailController
import com.nikhil.desktop.ui.actions.TrackActionHandlers
import com.nikhil.desktop.ui.actions.TrackActionsMenu
import com.nikhil.desktop.ui.components.AlbumCard
import com.nikhil.desktop.ui.components.ArtistCard
import com.nikhil.desktop.ui.components.BackIcon
import com.nikhil.desktop.ui.components.IconButton
import com.nikhil.desktop.ui.components.NoticeBanner
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.components.SaveToggleButton
import com.nikhil.desktop.ui.components.SkeletonAlbumCard
import com.nikhil.desktop.ui.components.SkeletonGrid
import com.nikhil.desktop.ui.components.SkeletonTrackList
import com.nikhil.desktop.ui.components.TrackArtwork
import com.nikhil.desktop.ui.components.TrackRow
import com.nikhil.desktop.ui.layout.ResponsiveGrid
import com.nikhil.desktop.ui.layout.contentGridColumns
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneSpacing
import com.nikhil.desktop.ui.theme.VeluneType

/**
 * Dedicated artist page backed by YouTube Music's artist browse endpoint: header with
 * Play/Shuffle, provider top songs, albums, singles & EPs and related artists only when
 * the provider returned them. Stale requests are cancelled via [DetailController].
 */
@Composable
fun ArtistDetailScreen(
    artist: DiscoveryArtist,
    repository: DiscoveryRepository,
    windowWidth: Dp,
    currentTrackId: String?,
    playbackState: PlaybackState,
    actions: TrackActionHandlers,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onShuffle: (List<DesktopTrack>) -> Unit,
    onBack: () -> Unit,
    onOpenAlbum: (DiscoveryAlbum) -> Unit,
    onOpenArtist: (DiscoveryArtist) -> Unit,
    onShowLyrics: () -> Unit,
    isArtistFollowed: Boolean = false,
    onToggleArtistFollow: (DiscoveryArtist) -> Unit = {},
    notice: String? = null,
    onDismissNotice: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val controller = remember(scope) { DetailController(scope) { id -> repository.artistDetail(id) } }
    val state by controller.state.collectAsState()
    val artistId = artist.id.orEmpty()
    LaunchedEffect(artistId) { controller.load(artistId) }
    DisposableEffect(Unit) { onDispose { controller.clear() } }

    val detail: DiscoveryArtistDetail? = state.data
    val shownArtist = detail?.artist ?: artist
    val topSongs = detail?.topSongs.orEmpty()
    val columns = contentGridColumns(windowWidth)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                icon = { BackIcon(it) },
                label = "Back",
                onClick = onBack,
            )
            Text(
                text = "Back",
                style = VeluneType.Body,
                color = VelunePalette.TextSecondary,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
        if (notice != null) {
            NoticeBanner(
                text = notice,
                onDismiss = onDismissNotice,
                modifier = Modifier.fillMaxWidth().padding(top = VeluneSpacing.md),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
            verticalAlignment = Alignment.Top,
        ) {
            TrackArtwork(
                url = shownArtist.thumbnailUrl ?: artist.thumbnailUrl,
                shape = CircleShape,
                modifier = Modifier.size(168.dp),
            )
            Column(modifier = Modifier.weight(1f).padding(start = 22.dp)) {
                Text(
                    text = "ARTIST",
                    style = VeluneType.Badge,
                    color = VelunePalette.Accent,
                )
                Text(
                    text = shownArtist.name.ifBlank { artist.name },
                    style = VeluneType.ScreenTitle,
                    color = VelunePalette.OnSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
                detail?.description?.let { description ->
                    Text(
                        text = description,
                        style = VeluneType.Small,
                        color = VelunePalette.TextSecondary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Row(
                    modifier = Modifier.padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PillButton(
                        text = "Play",
                        primary = true,
                        enabled = topSongs.isNotEmpty(),
                        onClick = { topSongs.firstOrNull()?.let { onPlayTrack(it, topSongs) } },
                    )
                    PillButton(
                        text = "Shuffle",
                        enabled = topSongs.isNotEmpty(),
                        onClick = { onShuffle(topSongs) },
                    )
                    PillButton(
                        text = if (isArtistFollowed) "Following" else "Follow",
                        enabled = !artist.id.isNullOrBlank(),
                        onClick = { onToggleArtistFollow(shownArtist) },
                    )
                }
            }
        }

        when {
            state.loading && detail == null -> {
                SectionHeading(label = "Popular songs", subtle = "YouTube Music")
                SkeletonTrackList(count = 5, showIndex = true, showTrailingPill = true)
                SectionHeading(label = "Albums", subtle = "YouTube Music")
                SkeletonGrid(columns = columns, rows = 1) { _ -> SkeletonAlbumCard() }
            }
            state.error != null -> DetailMessage(
                title = "Artist didn't load",
                description = state.error ?: "YouTube Music could not be reached.",
                actionLabel = "Retry",
                onAction = controller::retry,
            )
            detail == null || detail.isEmpty -> DetailMessage(
                title = "Nothing to show for this artist yet",
                description = "YouTube Music returned no top songs or albums for this artist.",
                actionLabel = "Retry",
                onAction = controller::retry,
            )
            else -> {
                if (topSongs.isNotEmpty()) {
                    SectionHeading(label = "Popular songs", subtle = "${topSongs.size} on YouTube Music")
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        topSongs.forEachIndexed { index, track ->
                            val isCurrent = track.id == currentTrackId
                            TrackRow(
                                track = track,
                                index = index,
                                isCurrent = isCurrent,
                                playbackState = playbackState,
                                onPlay = { onPlayTrack(track, topSongs) },
                                trailing = {
                                    SaveToggleButton(
                                        isSaved = track.id in actions.savedIds,
                                        onToggle = { actions.onToggleSave(track) },
                                    )
                                    TrackActionsMenu(
                                        track = track,
                                        actions = actions,
                                        isCurrent = isCurrent,
                                        onShowLyrics = onShowLyrics,
                                    )
                                },
                            )
                        }
                    }
                }
                if (detail.albums.isNotEmpty()) {
                    SectionHeading(label = "Albums", subtle = "${detail.albums.size} on YouTube Music")
                    ResponsiveGrid(columns = columns, itemCount = detail.albums.size) { index ->
                        val album = detail.albums[index]
                        AlbumCard(album = album, onClick = { onOpenAlbum(album) })
                    }
                }
                if (detail.singles.isNotEmpty()) {
                    SectionHeading(label = "Singles & EPs", subtle = "${detail.singles.size} on YouTube Music")
                    ResponsiveGrid(columns = columns, itemCount = detail.singles.size) { index ->
                        val album = detail.singles[index]
                        AlbumCard(album = album, onClick = { onOpenAlbum(album) })
                    }
                }
                if (detail.relatedArtists.isNotEmpty()) {
                    SectionHeading(
                        label = detail.relatedTitle ?: "Related artists",
                        subtle = "From YouTube Music",
                    )
                    ResponsiveGrid(columns = columns, itemCount = detail.relatedArtists.size) { index ->
                        val related = detail.relatedArtists[index]
                        ArtistCard(
                            artist = related,
                            onClick = { onOpenArtist(related) },
                            subtitle = "Artist",
                        )
                    }
                }
            }
        }
    }
}
