package com.nikhil.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.music.DiscoveryAlbum
import com.nikhil.desktop.music.DiscoveryRepository
import com.nikhil.desktop.music.ExploreContent
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.ui.actions.TrackActionHandlers
import com.nikhil.desktop.ui.components.AlbumCard
import com.nikhil.desktop.ui.components.NoticeBanner
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.components.SkeletonAlbumCard
import com.nikhil.desktop.ui.components.SkeletonGrid
import com.nikhil.desktop.ui.components.SkeletonSectionHeader
import com.nikhil.desktop.ui.components.SkeletonTrackShelf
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
    return parts.joinToString(" \u00B7 ").ifEmpty { "No new releases or picks returned yet" }
}

/**
 * Explore screen backed by real YouTube Music discovery endpoints:
 * - New releases (YouTube Music new-release albums), opening the shared album detail
 * - "From YouTube Music" home shelves with the shared track actions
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
    onOpenAlbum: (DiscoveryAlbum) -> Unit,
    onShowLyrics: () -> Unit = {},
    notice: String? = null,
    onDismissNotice: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var content by remember { mutableStateOf<ExploreContent?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }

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
            loaded != null && loaded.allFailed -> ExploreEmpty(
                title = "Explore didn't load",
                description = "YouTube Music could not be reached for ${loaded.failedSources.joinToString(" or ")}. Check your connection and retry.",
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
                if (loaded.failedSources.isNotEmpty()) {
                    PartialFailureBanner(
                        text = "Couldn't load ${loaded.failedSources.joinToString(" or ")} from YouTube Music.",
                        onRetry = { refreshKey++ },
                    )
                }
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
                            onClick = { onOpenAlbum(albumItem) },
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
