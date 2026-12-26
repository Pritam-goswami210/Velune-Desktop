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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.music.DiscoveryAlbum
import com.nikhil.desktop.music.DiscoveryRepository
import com.nikhil.desktop.music.ExploreContent
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.ui.actions.TrackActionHandlers
import com.nikhil.desktop.ui.actions.TrackActionsMenu
import com.nikhil.desktop.ui.components.AlbumCard
import com.nikhil.desktop.ui.components.ArtworkShape
import com.nikhil.desktop.ui.components.BackIcon
import com.nikhil.desktop.ui.components.IconButton
import com.nikhil.desktop.ui.components.NoticeBanner
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.components.SaveToggleButton
import com.nikhil.desktop.ui.components.SkeletonAlbumCard
import com.nikhil.desktop.ui.components.SkeletonGrid
import com.nikhil.desktop.ui.components.SkeletonSectionHeader
import com.nikhil.desktop.ui.components.SkeletonTrackList
import com.nikhil.desktop.ui.components.SkeletonTrackShelf
import com.nikhil.desktop.ui.components.TrackArtwork
import com.nikhil.desktop.ui.components.TrackRow
import com.nikhil.desktop.ui.layout.ResponsiveGrid
import com.nikhil.desktop.ui.layout.contentGridColumns
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneSpacing
import com.nikhil.desktop.ui.theme.VeluneType
import kotlinx.coroutines.CancellationException

/** Honest subtitle built only from what YouTube Music actually returned. */
internal fun exploreSummary(content: ExploreContent): String {
    val parts = buildList {
        if (content.newReleaseAlbums.isNotEmpty()) {
            val count = content.newReleaseAlbums.size
            add("$count new ${if (count == 1) "release" else "releases"}")
        }
        if (content.homeSections.isNotEmpty()) {
            val count = content.homeSections.size
            add("$count ${if (count == 1) "pick shelf" else "pick shelves"}")
        }
    }
    return parts.joinToString(" · ").ifEmpty { "No new releases or picks returned yet" }
}

/**
 * Explore screen backed by real YouTube Music discovery endpoints:
 * - New releases (YouTube Music new-release albums), opening the real album track list
 * - "From YouTube Music" home shelves with the shared track actions
 * - Album detail with Play all, Save and the shared three-dot action menu
 * Shows loading, empty and retry states; never shows fabricated content.
 */
@Composable
fun ExploreScreen(
    repository: DiscoveryRepository,
    windowWidth: Dp,
    currentTrackId: String?,
    playbackState: PlaybackState,
    actions: TrackActionHandlers,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    initialAlbum: DiscoveryAlbum? = null,
    onConsumeInitialAlbum: () -> Unit = {},
    onShowLyrics: () -> Unit = {},
    notice: String? = null,
    onDismissNotice: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var content by remember { mutableStateOf<ExploreContent?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }

    var selectedAlbum by remember { mutableStateOf<DiscoveryAlbum?>(null) }
    var albumTracks by remember { mutableStateOf<List<DesktopTrack>>(emptyList()) }
    var albumLoading by remember { mutableStateOf(false) }
    var albumError by remember { mutableStateOf<String?>(null) }
    var albumRetryKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshKey) {
        loading = true
        error = null
        try {
            content = repository.exploreContent()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load Explore"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(initialAlbum) {
        val requested = initialAlbum ?: return@LaunchedEffect
        selectedAlbum = requested
        onConsumeInitialAlbum()
    }

    LaunchedEffect(selectedAlbum, albumRetryKey) {
        val album = selectedAlbum ?: return@LaunchedEffect
        albumLoading = true
        albumError = null
        albumTracks = emptyList()
        try {
            albumTracks = repository.albumTracks(album.browseId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            albumError = e.message ?: "Could not load this album."
        } finally {
            albumLoading = false
        }
    }

    val album = selectedAlbum
    if (album != null) {
        AlbumDetailView(
            album = album,
            tracks = albumTracks,
            loading = albumLoading,
            error = albumError,
            currentTrackId = currentTrackId,
            playbackState = playbackState,
            actions = actions,
            onBack = { selectedAlbum = null },
            onRetry = { albumRetryKey++ },
            onPlayTrack = onPlayTrack,
            onShowLyrics = onShowLyrics,
            notice = notice,
            onDismissNotice = onDismissNotice,
            modifier = modifier,
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "DISCOVER", style = VeluneType.Badge, color = VelunePalette.Accent)
                Text(
                    text = "Explore",
                    style = VeluneType.ScreenTitle,
                    color = VelunePalette.OnSurface,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            PillButton(
                text = "Refresh",
                compact = true,
                enabled = !loading,
                onClick = { refreshKey++ },
            )
        }
        Text(
            text = content?.let { exploreSummary(it) } ?: "New releases and picks from YouTube Music",
            style = VeluneType.Micro,
            color = VelunePalette.TextTertiary,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (notice != null) {
            NoticeBanner(
                text = notice,
                onDismiss = onDismissNotice,
                modifier = Modifier.fillMaxWidth().padding(top = VeluneSpacing.md),
            )
        }

        val loaded = content
        when {
            loading && loaded == null -> ExploreSkeleton(contentGridColumns(windowWidth))
            error != null -> ExploreEmpty(
                title = "Explore didn't load",
                description = error ?: "YouTube Music could not be reached.",
                actionLabel = "Retry",
                onAction = { refreshKey++ },
            )
            loaded == null || loaded.isEmpty -> ExploreEmpty(
                title = "Nothing to explore right now",
                description = "YouTube Music returned no new releases or home picks. Check your connection and retry.",
                actionLabel = "Retry",
                onAction = { refreshKey++ },
            )
            else -> {
                if (loaded.newReleaseAlbums.isNotEmpty()) {
                    SectionHeading(
                        label = "New releases",
                        subtle = "${loaded.newReleaseAlbums.size} ${if (loaded.newReleaseAlbums.size == 1) "album" else "albums"}",
                    )
                    ResponsiveGrid(
                        columns = contentGridColumns(windowWidth),
                        itemCount = loaded.newReleaseAlbums.size,
                    ) { index ->
                        val albumItem = loaded.newReleaseAlbums[index]
                        AlbumCard(
                            album = albumItem,
                            onClick = { selectedAlbum = albumItem },
                        )
                    }
                }
                loaded.homeSections.forEach { section ->
                    SectionHeading(
                        label = section.title,
                        subtle = "From YouTube Music",
                    )
                    TrackShelf(
                        tracks = section.tracks,
                        currentTrackId = currentTrackId,
                        playbackState = playbackState,
                        onPlay = { track -> onPlayTrack(track, section.tracks) },
                        actions = actions,
                        onShowLyrics = onShowLyrics,
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumDetailView(
    album: DiscoveryAlbum,
    tracks: List<DesktopTrack>,
    loading: Boolean,
    error: String?,
    currentTrackId: String?,
    playbackState: PlaybackState,
    actions: TrackActionHandlers,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onShowLyrics: () -> Unit,
    notice: String?,
    onDismissNotice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                icon = { BackIcon(it) },
                label = "Back to Explore",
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
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrackArtwork(
                url = album.thumbnailUrl,
                shape = ArtworkShape,
                modifier = Modifier.size(168.dp),
            )
            Column(modifier = Modifier.weight(1f).padding(start = 22.dp)) {
                Text(
                    text = "ALBUM",
                    style = VeluneType.Badge,
                    color = VelunePalette.Accent,
                )
                Text(
                    text = album.title,
                    style = VeluneType.ScreenTitle,
                    color = VelunePalette.OnSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
                val byline = listOfNotNull(
                    album.artistName?.takeIf { it.isNotBlank() },
                    album.year?.toString(),
                    if (tracks.isNotEmpty()) "${tracks.size} ${if (tracks.size == 1) "track" else "tracks"}" else null,
                ).joinToString(" · ")
                if (byline.isNotBlank()) {
                    Text(
                        text = byline,
                        style = VeluneType.Caption,
                        color = VelunePalette.TextSecondary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Row(
                    modifier = Modifier.padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PillButton(
                        text = "Play all",
                        primary = true,
                        enabled = tracks.isNotEmpty(),
                        onClick = {
                            tracks.firstOrNull()?.let { onPlayTrack(it, tracks) }
                        },
                    )
                }
            }
        }

        when {
            loading -> {
                SectionHeading(label = "Tracks", subtle = "YouTube Music")
                SkeletonTrackList(count = 7, showIndex = true, showTrailingPill = true)
            }
            error != null -> ExploreEmpty(
                title = "Album didn't load",
                description = error,
                actionLabel = "Retry",
                onAction = onRetry,
            )
            tracks.isEmpty() -> ExploreEmpty(
                title = "No tracks in this album",
                description = "YouTube Music returned no playable tracks for this album. It may be empty or temporarily unreachable.",
                actionLabel = "Retry",
                onAction = onRetry,
            )
            else -> {
                SectionHeading(label = "Tracks", subtle = "${tracks.size} on YouTube Music")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tracks.forEachIndexed { index, track ->
                        val isCurrent = track.id == currentTrackId
                        TrackRow(
                            track = track,
                            index = index,
                            isCurrent = isCurrent,
                            playbackState = playbackState,
                            onPlay = { onPlayTrack(track, tracks) },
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
        }
    }
}

@Composable
private fun ExploreSkeleton(columns: Int) {
    SkeletonSectionHeader()
    SkeletonGrid(columns = columns, rows = 2) { _ -> SkeletonAlbumCard() }
    repeat(2) {
        SkeletonSectionHeader()
        SkeletonTrackShelf()
    }
}

@Composable
private fun ExploreEmpty(
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 300.dp)
            .padding(top = 24.dp)
            .background(VelunePalette.SurfaceMid, RoundedCornerShape(12.dp))
            .border(1.dp, VelunePalette.BorderSoft, RoundedCornerShape(12.dp))
            .padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EmptyState(title = title, description = description)
        if (actionLabel != null) {
            PillButton(text = actionLabel, primary = true, onClick = onAction)
        }
    }
}
