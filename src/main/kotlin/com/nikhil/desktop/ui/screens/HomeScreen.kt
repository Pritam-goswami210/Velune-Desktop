package com.nikhil.desktop.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nikhil.desktop.discovery.HomeFeed
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.music.DiscoveryAlbum
import com.nikhil.desktop.music.DiscoveryArtist
import com.nikhil.desktop.player.PlayGlyph
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.player.playGlyphFor
import com.nikhil.desktop.storage.HistoryEntry
import com.nikhil.desktop.storage.Playlist
import com.nikhil.desktop.ui.actions.TrackActionsMenu
import com.nikhil.desktop.ui.components.AlbumCard
import com.nikhil.desktop.ui.components.ArtistCard
import com.nikhil.desktop.ui.components.ArtworkShape
import com.nikhil.desktop.ui.components.CircleShape50
import com.nikhil.desktop.ui.components.HoverScale
import com.nikhil.desktop.ui.components.NoticeBanner
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.components.SkeletonAlbumCard
import com.nikhil.desktop.ui.components.SkeletonArtistShelf
import com.nikhil.desktop.ui.components.SkeletonGrid
import com.nikhil.desktop.ui.components.SkeletonSectionHeader
import com.nikhil.desktop.ui.components.SkeletonTrackShelf
import com.nikhil.desktop.ui.components.TrackArtwork
import com.nikhil.desktop.ui.components.TrackRow
import com.nikhil.desktop.ui.components.hoverScale
import com.nikhil.desktop.ui.layout.ResponsiveGrid
import com.nikhil.desktop.ui.layout.homeGreeting
import com.nikhil.desktop.ui.layout.homeGridColumns
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneRadius
import com.nikhil.desktop.ui.theme.VeluneSizing
import com.nikhil.desktop.ui.theme.VeluneSpacing
import com.nikhil.desktop.ui.theme.VeluneType
import kotlinx.coroutines.launch
import java.time.LocalTime

/**
 * Track-action callbacks shared by Home cards, rows and shelves. Every action maps to an
 * existing service; the three-dot menu is never shown with an unsupported action.
 */
data class HomeTrackActions(
    val savedIds: Set<String> = emptySet(),
    val playlists: List<Playlist> = emptyList(),
    val onShare: (DesktopTrack) -> Unit = {},
    val onPlayNext: (DesktopTrack) -> Unit = {},
    val onAddToQueue: (DesktopTrack) -> Unit = {},
    val onAddToPlaylist: (playlistId: String, track: DesktopTrack) -> Unit = { _, _ -> },
    val onCreatePlaylistWithTrack: (name: String, track: DesktopTrack) -> Unit = { _, _ -> },
    val onToggleSave: (DesktopTrack) -> Unit = {},
    val onViewAlbum: (DesktopTrack) -> Unit = {},
    val onPlayArtist: (DesktopTrack) -> Unit = {},
)

/**
 * Home screen.
 * Fresh installs: welcome hero, search/discovery entry points, real shortcuts, real YouTube
 * Music home shelves ("Discover something new") and new-release albums.
 * Returning users: greeting header, Listen again (ranked by real play counts), Recently played
 * (chronological history with timestamps), Saved music, and personalized discovery sections
 * (Made for you, More like what you listen to, Artists you may like, Albums you might enjoy,
 * Discover something new, New releases) built from genuine listening behaviour.
 * All content is real; empty sections are hidden. Track cards and rows expose the shared
 * three-dot action menu backed by real services.
 */
@Composable
fun HomeScreen(
    windowWidth: Dp,
    recent: List<DesktopTrack>,
    recentEntries: List<Pair<HistoryEntry, DesktopTrack>> = emptyList(),
    saved: List<DesktopTrack>,
    playCounts: Map<String, Int> = emptyMap(),
    feed: HomeFeed = HomeFeed(),
    currentTrackId: String? = null,
    playbackState: PlaybackState = PlaybackState.Idle,
    actions: HomeTrackActions = HomeTrackActions(),
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onSearchFocus: () -> Unit = {},
    onOpenExplore: () -> Unit = {},
    onOpenLibrary: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenAlbum: (DiscoveryAlbum) -> Unit = {},
    onPlayArtist: (DiscoveryArtist) -> Unit = {},
    onRetryFeed: () -> Unit = {},
    onShowLyrics: () -> Unit = {},
    notice: String? = null,
    onDismissNotice: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val content = remember(recent, saved, playCounts) { buildHomeContent(recent, saved, playCounts) }
    val resolvedActions = remember(actions, saved) {
        actions.copy(savedIds = saved.mapTo(mutableSetOf()) { it.id })
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val gridColumns = homeGridColumns((maxWidth - 48.dp).coerceAtLeast(0.dp))
        Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, top = 18.dp, end = 24.dp, bottom = 32.dp),
        ) {
            if (content.isFresh) {
                FreshHome(
                    gridColumns = gridColumns,
                    feed = feed,
                    onSearchFocus = onSearchFocus,
                    onOpenExplore = onOpenExplore,
                    onOpenLibrary = onOpenLibrary,
                    onOpenHistory = onOpenHistory,
                    onOpenAlbum = onOpenAlbum,
                    onPlayTrack = onPlayTrack,
                    onRetryFeed = onRetryFeed,
                    onShowLyrics = onShowLyrics,
                    currentTrackId = currentTrackId,
                    playbackState = playbackState,
                    actions = resolvedActions,
                )
                return@Column
            }

            val greeting = remember { homeGreeting(LocalTime.now().hour) }
            val hasRecent = content.recentQueue.isNotEmpty()
            Text(
                text = "Your collection".uppercase(),
                style = VeluneType.Badge,
                color = VelunePalette.TextTertiary,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                text = greeting,
                style = VeluneType.ScreenTitle,
                color = VelunePalette.OnSurface,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text(
                text = if (hasRecent) "Welcome back. Pick up where you left off." else "Your saved music, ready to play.",
                style = VeluneType.Body,
                color = VelunePalette.TextSecondary,
                modifier = Modifier.padding(top = 6.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val queue = content.recentQueue.ifEmpty { content.savedQueue }
                PillButton(
                    text = if (hasRecent) "Play recent" else "Play saved",
                    onClick = { queue.firstOrNull()?.let { onPlayTrack(it, queue) } },
                    enabled = queue.isNotEmpty(),
                    primary = true,
                )
                Text(
                    text = "${content.recentQueue.size} recent · ${content.savedQueue.size} saved",
                    style = VeluneType.Micro,
                    color = VelunePalette.TextTertiary,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
            ShortcutRow(
                onSearchFocus = onSearchFocus,
                onOpenExplore = onOpenExplore,
                onOpenLibrary = onOpenLibrary,
                onOpenHistory = onOpenHistory,
                modifier = Modifier.padding(top = 14.dp),
            )

            if (content.listenAgain.isNotEmpty()) {
                SectionHeading(
                    label = "Listen again",
                    subtle = if (playCounts.values.any { it > 1 }) "Your most played" else "From your history",
                )
                TrackShelf(
                    tracks = content.listenAgain,
                    currentTrackId = currentTrackId,
                    playbackState = playbackState,
                    actions = resolvedActions,
                    onPlay = { track -> onPlayTrack(track, content.recentQueue) },
                )
            }

            if (recentEntries.isNotEmpty()) {
                SectionHeading(label = "Recently played", subtle = "Latest plays")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recentEntries.take(6).forEach { (entry, track) ->
                        TrackRow(
                            track = track,
                            isCurrent = track.id == currentTrackId,
                            playbackState = playbackState,
                            onPlay = { onPlayTrack(track, content.recentQueue) },
                            caption = relativePlayedLabel(entry.playedAt),
                            trailing = {
                                HomeActionsMenu(
                                    track = track,
                                    actions = resolvedActions,
                                    isCurrent = track.id == currentTrackId,
                                    onShowLyrics = onShowLyrics,
                                    compact = true,
                                )
                            },
                        )
                    }
                }
            }

            if (content.savedSongs.isNotEmpty()) {
                SectionHeading(label = "Saved music", subtle = "From your library")
                ResponsiveGrid(
                    columns = gridColumns,
                    itemCount = content.savedSongs.size,
                ) { index ->
                    val track = content.savedSongs[index]
                    HomeTrackCard(
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        playbackState = playbackState,
                        caption = track.album?.title ?: "Saved track",
                        actions = resolvedActions,
                        showLyrics = track.id == currentTrackId,
                        onShowLyrics = onShowLyrics,
                        onPlay = { onPlayTrack(track, content.savedQueue) },
                    )
                }
            }

            PersonalizedSections(
                gridColumns = gridColumns,
                feed = feed,
                currentTrackId = currentTrackId,
                playbackState = playbackState,
                actions = resolvedActions,
                onPlayTrack = onPlayTrack,
                onOpenAlbum = onOpenAlbum,
                onPlayArtist = onPlayArtist,
                onRetryFeed = onRetryFeed,
                onShowLyrics = onShowLyrics,
            )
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
}

/** Shared three-dot menu wired to real Home track actions. Lyrics only for the loaded track. */
@Composable
private fun HomeActionsMenu(
    track: DesktopTrack,
    actions: HomeTrackActions,
    isCurrent: Boolean,
    onShowLyrics: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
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
        onPlayArtist = actions.onPlayArtist,
        onShowLyrics = { onShowLyrics() },
        iconSize = 16.dp,
        buttonSize = if (compact) 32.dp else 28.dp,
        showLyricsAction = isCurrent,
    )
}

/** Async personalized / discovery sections. Hidden while empty; honest retry on error. */
@Composable
private fun PersonalizedSections(
    gridColumns: Int,
    feed: HomeFeed,
    currentTrackId: String?,
    playbackState: PlaybackState,
    actions: HomeTrackActions,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onOpenAlbum: (DiscoveryAlbum) -> Unit,
    onPlayArtist: (DiscoveryArtist) -> Unit,
    onRetryFeed: () -> Unit,
    onShowLyrics: () -> Unit,
) {
    if (feed.error != null) {
        FeedMessage(
            text = feed.error,
            actionLabel = "Retry",
            onAction = onRetryFeed,
            negative = true,
        )
        return
    }
    if (feed.madeForYou.isNotEmpty()) {
        SectionHeading(label = "Made for you", subtle = "Based on your listening")
        TrackShelf(
            tracks = feed.madeForYou,
            currentTrackId = currentTrackId,
            playbackState = playbackState,
            actions = actions,
            onPlay = { track -> onPlayTrack(track, feed.madeForYou) },
            onShowLyrics = onShowLyrics,
        )
    }
    if (feed.moreLikeYou.isNotEmpty()) {
        SectionHeading(label = "More like what you listen to", subtle = "From your recent tracks")
        TrackShelf(
            tracks = feed.moreLikeYou,
            currentTrackId = currentTrackId,
            playbackState = playbackState,
            actions = actions,
            onPlay = { track -> onPlayTrack(track, feed.moreLikeYou) },
            onShowLyrics = onShowLyrics,
        )
    }
    if (feed.artistsYouMayLike.isNotEmpty()) {
        SectionHeading(label = "Artists you may like", subtle = "Related to your taste")
        ShelfScroller {
            feed.artistsYouMayLike.forEach { artist ->
                ArtistCard(
                    artist = artist,
                    onClick = { onPlayArtist(artist) },
                    modifier = Modifier.width(136.dp),
                )
            }
        }
    }
    if (feed.albumsYouMayEnjoy.isNotEmpty()) {
        SectionHeading(label = "Albums you might enjoy", subtle = "From artists you listen to")
        AlbumGrid(columns = gridColumns, albums = feed.albumsYouMayEnjoy, onOpenAlbum = onOpenAlbum)
    }
    if (feed.discoverNew.isNotEmpty()) {
        SectionHeading(label = "Discover something new", subtle = "From YouTube Music")
        TrackShelf(
            tracks = feed.discoverNew,
            currentTrackId = currentTrackId,
            playbackState = playbackState,
            actions = actions,
            onPlay = { track -> onPlayTrack(track, feed.discoverNew) },
            onShowLyrics = onShowLyrics,
        )
    }
    if (feed.newReleases.isNotEmpty()) {
        SectionHeading(label = "New releases", subtle = "Fresh on YouTube Music")
        AlbumGrid(columns = gridColumns, albums = feed.newReleases, onOpenAlbum = onOpenAlbum)
    }
    if (feed.isLoading && !feed.hasAnything) {
        PersonalizedSkeleton(gridColumns)
    } else if (feed.isEmpty) {
        FeedMessage(
            text = "No personalized picks are available right now. YouTube Music discovery returned no data.",
            actionLabel = "Retry",
            onAction = onRetryFeed,
        )
    }
}

/** Loading skeleton shaped like the personalized sections so content replaces it in place. */
@Composable
private fun PersonalizedSkeleton(columns: Int) {
    repeat(2) {
        SkeletonSectionHeader()
        SkeletonTrackShelf()
    }
    SkeletonSectionHeader()
    SkeletonArtistShelf()
    SkeletonSectionHeader()
    SkeletonGrid(columns = columns, rows = 2) { _ -> SkeletonAlbumCard() }
}

@Composable
private fun FreshHomeSkeleton(columns: Int) {
    SkeletonSectionHeader()
    SkeletonTrackShelf()
    SkeletonSectionHeader()
    SkeletonGrid(columns = columns, rows = 2) { _ -> SkeletonAlbumCard() }
}

@Composable
private fun AlbumGrid(
    columns: Int,
    albums: List<DiscoveryAlbum>,
    onOpenAlbum: (DiscoveryAlbum) -> Unit,
) {
    ResponsiveGrid(columns = columns, itemCount = albums.size) { index ->
        val album = albums[index]
        AlbumCard(
            album = album,
            onClick = { onOpenAlbum(album) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun FeedMessage(
    text: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    negative: Boolean = false,
) {
    val shape = RoundedCornerShape(VeluneRadius.panel)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp)
            .background(VelunePalette.SurfaceMid, shape)
            .border(VeluneSizing.border, VelunePalette.BorderSoft, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = text,
            style = VeluneType.Small,
            color = if (negative) VelunePalette.Negative else VelunePalette.TextSecondary,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null) {
            PillButton(text = actionLabel, compact = true, primary = true, onClick = onAction)
        }
    }
}

@Composable
private fun FreshHome(
    gridColumns: Int,
    feed: HomeFeed,
    onSearchFocus: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenAlbum: (DiscoveryAlbum) -> Unit,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onRetryFeed: () -> Unit,
    onShowLyrics: () -> Unit,
    currentTrackId: String?,
    playbackState: PlaybackState,
    actions: HomeTrackActions,
) {
    Text(
        text = "Welcome to Velune".uppercase(),
        style = VeluneType.Badge,
        color = VelunePalette.TextTertiary,
        modifier = Modifier.padding(top = 4.dp),
    )
    Text(
        text = "Your music, one search away.",
        style = VeluneType.ScreenTitle,
        color = VelunePalette.OnSurface,
        modifier = Modifier.padding(top = 6.dp),
    )
    Text(
        text = "Search YouTube Music by song or artist. Tracks you play show up here under Listen again, and songs you save fill your library.",
        style = VeluneType.Body,
        color = VelunePalette.TextSecondary,
        modifier = Modifier
            .padding(top = 8.dp)
            .widthIn(max = 620.dp),
    )
    Row(
        modifier = Modifier.padding(top = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PillButton(text = "Search YouTube Music", onClick = onSearchFocus, primary = true)
        PillButton(text = "Explore new releases", onClick = onOpenExplore)
    }
    Column(
        modifier = Modifier
            .padding(top = 24.dp)
            .widthIn(max = 820.dp)
            .fillMaxWidth()
            .background(VelunePalette.SurfaceMid, RoundedCornerShape(VeluneRadius.panel))
            .border(VeluneSizing.border, VelunePalette.BorderSoft, RoundedCornerShape(VeluneRadius.panel))
            .padding(VeluneSpacing.xl),
    ) {
        Text(text = "Start here", style = VeluneType.Subheading, color = VelunePalette.OnSurface)
        Text(
            text = "Press Ctrl+K or click the search bar and start typing — results appear as you type. Save songs from search results to build your library; history and stats are recorded automatically while you listen.",
            style = VeluneType.Caption,
            color = VelunePalette.TextSecondary,
            modifier = Modifier.padding(top = 8.dp),
        )
        ShortcutRow(
            onSearchFocus = onSearchFocus,
            onOpenExplore = onOpenExplore,
            onOpenLibrary = onOpenLibrary,
            onOpenHistory = onOpenHistory,
            modifier = Modifier.padding(top = 16.dp),
        )
    }

    if (feed.error != null) {
        FeedMessage(
            text = feed.error,
            actionLabel = "Retry",
            onAction = onRetryFeed,
            negative = true,
        )
    } else if (feed.isLoading && !feed.hasAnything) {
        FreshHomeSkeleton(gridColumns)
    }

    if (feed.discoverNew.isNotEmpty()) {
        SectionHeading(label = "Discover something new", subtle = "From YouTube Music")
        TrackShelf(
            tracks = feed.discoverNew,
            currentTrackId = currentTrackId,
            playbackState = playbackState,
            actions = actions,
            onPlay = { track -> onPlayTrack(track, feed.discoverNew) },
            onShowLyrics = onShowLyrics,
        )
    }
    if (feed.newReleases.isNotEmpty()) {
        SectionHeading(label = "New releases", subtle = "Fresh on YouTube Music")
        AlbumGrid(columns = gridColumns, albums = feed.newReleases, onOpenAlbum = onOpenAlbum)
    }
    if (!feed.isLoading && feed.error == null && !feed.hasAnything) {
        FeedMessage(
            text = "Discovery isn't reachable right now. Search still works — or open Explore and retry.",
            actionLabel = "Retry",
            onAction = onRetryFeed,
        )
    }
}

@Composable
private fun ShortcutRow(
    onSearchFocus: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Shortcuts",
            style = VeluneType.Micro,
            color = VelunePalette.TextTertiary,
            modifier = Modifier.padding(end = 4.dp),
        )
        PillButton(text = "Search", compact = true, onClick = onSearchFocus)
        PillButton(text = "Explore", compact = true, onClick = onOpenExplore)
        PillButton(text = "Library", compact = true, onClick = onOpenLibrary)
        PillButton(text = "History", compact = true, onClick = onOpenHistory)
    }
}

/** Section heading: label + muted note on one line, consistent 28/12 vertical rhythm. */
@Composable
internal fun SectionHeading(label: String, subtle: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 28.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = VeluneType.Subheading, color = VelunePalette.OnSurface)
        Text(text = subtle, style = VeluneType.Small, color = VelunePalette.TextTertiary)
    }
}

/** Horizontal card shelf with edge fades and round scroll arrows that only show when scrollable. */
@Composable
private fun ShelfScroller(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val step = with(density) { 190.dp.toPx() }

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            content()
        }
        val canLeft = scrollState.value > 0
        val canRight = scrollState.value < scrollState.maxValue
        if (canLeft || canRight) {
            Box(
                Modifier
                    .matchParentSize()
                    .drawBehind {
                        if (canLeft) {
                            drawRect(
                                Brush.horizontalGradient(
                                    listOf(VelunePalette.Background, Color.Transparent),
                                    startX = 0f,
                                    endX = 40.dp.toPx(),
                                ),
                            )
                        }
                        if (canRight) {
                            drawRect(
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, VelunePalette.Background),
                                    startX = size.width - 40.dp.toPx(),
                                    endX = size.width,
                                ),
                            )
                        }
                    },
            )
        }
        if (canLeft) {
            ShelfButton(
                glyph = "‹",
                label = "Scroll left",
                modifier = Modifier.align(Alignment.CenterStart),
                onClick = { scope.launch { scrollState.scrollBy(-step) } },
            )
        }
        if (canRight) {
            ShelfButton(
                glyph = "›",
                label = "Scroll right",
                modifier = Modifier.align(Alignment.CenterEnd),
                onClick = { scope.launch { scrollState.scrollBy(step) } },
            )
        }
    }
}

/** Track shelf with consistent fixed-width cards. */
@Composable
internal fun TrackShelf(
    tracks: List<DesktopTrack>,
    currentTrackId: String?,
    playbackState: PlaybackState,
    onPlay: (DesktopTrack) -> Unit,
    modifier: Modifier = Modifier,
    actions: HomeTrackActions? = null,
    onShowLyrics: () -> Unit = {},
) {
    ShelfScroller(modifier = modifier) {
        tracks.forEach { track ->
            HomeTrackCard(
                track = track,
                isCurrent = track.id == currentTrackId,
                playbackState = playbackState,
                actions = actions,
                showLyrics = track.id == currentTrackId,
                onShowLyrics = onShowLyrics,
                onPlay = { onPlay(track) },
                modifier = Modifier.width(156.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShelfButton(
    glyph: String,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()

    TooltipArea(
        tooltip = {
            val shape = RoundedCornerShape(VeluneRadius.tooltip)
            Box(
                modifier = Modifier
                    .background(VelunePalette.SurfaceMid, shape)
                    .border(VeluneSizing.border, VelunePalette.BorderSoft, shape)
                    .padding(horizontal = VeluneSpacing.sm, vertical = VeluneSpacing.xs),
            ) {
                Text(text = label, style = VeluneType.Small, color = VelunePalette.OnSurface)
            }
        },
        delayMillis = 600,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .hoverable(interactionSource)
                .background(
                    color = when {
                        pressed -> VelunePalette.SurfaceElev
                        hovered -> VelunePalette.SurfaceRaised
                        else -> VelunePalette.SurfaceMid.copy(alpha = 0.92f)
                    },
                    shape = CircleShape,
                )
                .border(
                    width = VeluneSizing.border,
                    color = if (hovered) VelunePalette.Accent else VelunePalette.Border,
                    shape = CircleShape,
                )
                .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = glyph,
                fontFamily = VeluneType.Default,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (hovered) VelunePalette.Accent else VelunePalette.OnSurface,
            )
        }
    }
}

/**
 * Track card for real DesktopTrack data: real artwork with gradient fallback, animated volt
 * play disc showing play/pause/loading, title + artist + optional caption and the shared
 * three-dot action menu. Hover/press scale is a restrained 3% tween.
 */
@Composable
fun HomeTrackCard(
    track: DesktopTrack,
    isCurrent: Boolean,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    caption: String? = null,
    playbackState: PlaybackState = PlaybackState.Idle,
    actions: HomeTrackActions? = null,
    showLyrics: Boolean = isCurrent,
    onShowLyrics: () -> Unit = {},
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }
    val glyph = playGlyphFor(isCurrent, playbackState)
    val label = when (glyph) {
        PlayGlyph.LOADING -> "Loading ${track.title}"
        PlayGlyph.PAUSE -> "Pause ${track.title} by ${track.artistDisplay}"
        PlayGlyph.PLAY -> "Play ${track.title} by ${track.artistDisplay}"
    }

    Column(
        modifier = modifier
            .hoverScale(interactionSource, scale = HoverScale)
            .hoverable(interactionSource)
            .focusable(interactionSource = interactionSource)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onPlay)
            .semantics { contentDescription = label },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            contentAlignment = Alignment.BottomEnd,
        ) {
            TrackArtwork(
                url = track.artworkUrl,
                videoId = track.id,
                shape = ArtworkShape,
                modifier = Modifier
                    .matchParentSize()
                    .shadow(
                        elevation = 12.dp,
                        shape = ArtworkShape,
                        ambientColor = Color.Black.copy(alpha = 0.35f),
                        spotColor = Color.Black.copy(alpha = 0.35f),
                    ),
            )
            if (hovered || focused) {
                Box(Modifier.matchParentSize().background(VelunePalette.Background.copy(alpha = 0.12f), ArtworkShape))
            }
            if (isCurrent || focused) {
                Box(Modifier.matchParentSize().border(VeluneSizing.focusRing, VelunePalette.Accent, ArtworkShape))
            }
            val discVisible = hovered || focused || isCurrent
            val discAlpha by animateFloatAsState(
                targetValue = if (discVisible) 1f else 0f,
                animationSpec = tween(durationMillis = 120),
                label = "playDiscAlpha",
            )
            val discScale by animateFloatAsState(
                targetValue = if (discVisible) 1f else 0.82f,
                animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
                label = "playDiscScale",
            )
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .size(40.dp)
                    .graphicsLayer {
                        alpha = discAlpha
                        scaleX = discScale
                        scaleY = discScale
                    }
                    .background(VelunePalette.Accent, CircleShape50),
                contentAlignment = Alignment.Center,
            ) {
                PlayGlyphCanvas(glyph, glyphSize = 16.dp)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = VeluneType.TrackTitle,
                    color = if (isCurrent) VelunePalette.Accent else VelunePalette.OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    text = track.artistDisplay.ifBlank { "Unknown artist" },
                    style = VeluneType.Small,
                    color = VelunePalette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
                if (caption != null) {
                    Text(
                        text = caption,
                        style = VeluneType.Micro,
                        color = VelunePalette.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            if (actions != null) {
                HomeActionsMenu(
                    track = track,
                    actions = actions,
                    isCurrent = isCurrent,
                    onShowLyrics = onShowLyrics,
                    compact = false,
                )
            }
        }
    }
}
