package com.nikhil.desktop.ui.screens

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
import com.nikhil.desktop.ui.actions.TrackActionHandlers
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
import com.nikhil.desktop.ui.components.formatTrackTime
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
    actions: TrackActionHandlers = TrackActionHandlers(),
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onSearchFocus: () -> Unit = {},
    onOpenExplore: () -> Unit = {},
    onOpenLibrary: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenAlbum: (DiscoveryAlbum) -> Unit = {},
    onOpenArtist: (DiscoveryArtist) -> Unit = {},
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
            val heroTrack = recentEntries.firstOrNull()?.second
                ?: content.listenAgain.firstOrNull()
                ?: content.savedSongs.firstOrNull()
            val queue = content.recentQueue.ifEmpty { content.savedQueue }
            EditorialHero(
                greeting = greeting,
                heroTrack = heroTrack,
                isCurrent = heroTrack?.id == currentTrackId,
                playbackState = playbackState,
                canPlay = queue.isNotEmpty(),
                onResume = { queue.firstOrNull()?.let { onPlayTrack(it, queue) } },
                onPlayHero = { track -> onPlayTrack(track, queue) },
                recentCount = content.recentQueue.size,
                savedCount = content.savedQueue.size,
            )

            if (content.listenAgain.isNotEmpty()) {
                SectionHeading(
                    label = "Listen again",
                    subtle = if (playCounts.values.any { it > 1 }) "Your most played" else "From your history",
                )
                ListenAgainGrid(
                    tracks = content.listenAgain,
                    currentTrackId = currentTrackId,
                    playbackState = playbackState,
                    actions = resolvedActions,
                    onShowLyrics = onShowLyrics,
                    onPlay = { track -> onPlayTrack(track, content.recentQueue) },
                )
            }

            if (recentEntries.isNotEmpty()) {
                SectionHeading(label = "Recently played", subtle = "Latest plays")
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    recentEntries.take(6).forEach { (entry, track) ->
                        HomeRecentRow(
                            track = track,
                            isCurrent = track.id == currentTrackId,
                            playbackState = playbackState,
                            playedLabel = relativePlayedLabel(entry.playedAt),
                            actions = resolvedActions,
                            onShowLyrics = onShowLyrics,
                            onPlay = { onPlayTrack(track, content.recentQueue) },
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
                onOpenArtist = onOpenArtist,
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
    actions: TrackActionHandlers,
    isCurrent: Boolean,
    onShowLyrics: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    TrackActionsMenu(
        track = track,
        actions = actions,
        isCurrent = isCurrent,
        onShowLyrics = onShowLyrics,
        modifier = modifier,
        buttonSize = if (compact) 32.dp else 28.dp,
    )
}

/** Async personalized / discovery sections. Hidden while empty; honest retry on error. */
@Composable
private fun PersonalizedSections(
    gridColumns: Int,
    feed: HomeFeed,
    currentTrackId: String?,
    playbackState: PlaybackState,
    actions: TrackActionHandlers,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onOpenAlbum: (DiscoveryAlbum) -> Unit,
    onOpenArtist: (DiscoveryArtist) -> Unit,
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
                    onClick = { onOpenArtist(artist) },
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
    actions: TrackActionHandlers,
) {
    HomeHero {
        Text(
            text = "Welcome to Velune".uppercase(),
            style = VeluneType.Badge,
            color = VelunePalette.TextTertiary,
        )
        Text(
            text = "Your music, one search away.",
            style = VeluneType.ScreenTitle.copy(fontSize = 36.sp, lineHeight = 42.sp),
            color = VelunePalette.OnSurface,
            modifier = Modifier.padding(top = 8.dp),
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
    }
    Column(
        modifier = Modifier
            .padding(top = 20.dp)
            .widthIn(max = 820.dp)
            .fillMaxWidth()
            .background(VelunePalette.SurfaceMid.copy(alpha = 0.6f), RoundedCornerShape(VeluneRadius.panel))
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

/**
 * Editorial listening hero: greeting and resume action on the left, real featured track
 * artwork on the right. Stable dark surfaces with a restrained Volt accent — no ambient
 * artwork wash, no fabricated recommendations or statistics.
 */
@Composable
private fun EditorialHero(
    greeting: String,
    heroTrack: DesktopTrack?,
    isCurrent: Boolean,
    playbackState: PlaybackState,
    canPlay: Boolean,
    onResume: () -> Unit,
    onPlayHero: (DesktopTrack) -> Unit,
    recentCount: Int,
    savedCount: Int,
) {
    val shape = RoundedCornerShape(VeluneRadius.panelLarge)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(VelunePalette.SurfaceMid, shape)
            .border(VeluneSizing.border, VelunePalette.BorderSoft, shape)
            .padding(horizontal = 28.dp, vertical = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Your collection".uppercase(),
                style = VeluneType.Badge,
                color = VelunePalette.TextTertiary,
            )
            Text(
                text = greeting,
                style = VeluneType.ScreenTitle.copy(fontSize = 38.sp, lineHeight = 44.sp),
                color = VelunePalette.OnSurface,
                modifier = Modifier.padding(top = 10.dp),
            )
            Text(
                text = if (heroTrack != null) {
                    "Pick up with ${heroTrack.title}."
                } else {
                    "Your saved music, ready to play."
                },
                style = VeluneType.Caption,
                color = VelunePalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
            Row(
                modifier = Modifier.padding(top = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PillButton(
                    text = if (recentCount > 0) "Play recent" else "Play saved",
                    onClick = onResume,
                    enabled = canPlay,
                    primary = true,
                )
                Text(
                    text = "$recentCount recent · $savedCount saved",
                    style = VeluneType.Micro,
                    color = VelunePalette.TextTertiary,
                    modifier = Modifier.padding(start = 14.dp),
                )
            }
        }
        if (heroTrack != null) {
            BoxWithConstraints(modifier = Modifier.weight(0.9f)) {
            if (maxWidth < 300.dp) return@BoxWithConstraints
            val featuredInteraction = remember { MutableInteractionSource() }
            val featuredHovered by featuredInteraction.collectIsHoveredAsState()
            val glyph = playGlyphFor(isCurrent, playbackState)
            Row(
                modifier = Modifier
                    .padding(start = 28.dp)
                    .widthIn(max = 460.dp)
                    .hoverable(featuredInteraction)
                    .focusable(interactionSource = featuredInteraction)
                    .clickable(
                        interactionSource = featuredInteraction,
                        indication = null,
                        onClick = { onPlayHero(heroTrack) },
                    )
                    .semantics {
                        contentDescription = "Play ${heroTrack.title} by ${heroTrack.artistDisplay}"
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .shadow(
                            elevation = 18.dp,
                            shape = ArtworkShape,
                            ambientColor = Color.Black.copy(alpha = 0.5f),
                            spotColor = Color.Black.copy(alpha = 0.5f),
                        ),
                ) {
                    TrackArtwork(
                        url = heroTrack.artworkUrl,
                        videoId = heroTrack.id,
                        shape = ArtworkShape,
                        modifier = Modifier.matchParentSize(),
                    )
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(
                                VelunePalette.Background.copy(alpha = if (featuredHovered) 0.22f else 0.08f),
                                ArtworkShape,
                            ),
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(30.dp)
                            .background(VelunePalette.Accent, CircleShape50),
                        contentAlignment = Alignment.Center,
                    ) {
                        PlayGlyphCanvas(glyph, glyphSize = 12.dp)
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 16.dp),
                ) {
                    Text(
                        text = "LAST PLAYED".uppercase(),
                        style = VeluneType.Micro,
                        color = if (isCurrent) VelunePalette.Accent else VelunePalette.TextTertiary,
                    )
                    Text(
                        text = heroTrack.title,
                        style = VeluneType.Subheading,
                        color = VelunePalette.OnSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Text(
                        text = heroTrack.artistDisplay.ifBlank { "Unknown artist" },
                        style = VeluneType.Small,
                        color = VelunePalette.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
            }
        }
    }
}

/** Compact hero for fresh installs — same stable foundation, no ambient artwork wash. */
@Composable
private fun HomeHero(
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(VeluneRadius.panelLarge)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(VelunePalette.SurfaceMid, shape)
            .border(VeluneSizing.border, VelunePalette.BorderSoft, shape)
            .padding(horizontal = 30.dp, vertical = 26.dp),
    ) {
        content()
    }
}

/** Compact recent-play row: artwork anchor, clear title/artist/time hierarchy, aligned actions. */
@Composable
private fun HomeRecentRow(
    track: DesktopTrack,
    isCurrent: Boolean,
    playbackState: PlaybackState,
    playedLabel: String,
    actions: TrackActionHandlers,
    onShowLyrics: () -> Unit,
    onPlay: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val glyph = playGlyphFor(isCurrent, playbackState)
    val label = when (glyph) {
        PlayGlyph.LOADING -> "Loading ${track.title}"
        PlayGlyph.PAUSE -> "Pause ${track.title} by ${track.artistDisplay}"
        PlayGlyph.PLAY -> "Play ${track.title} by ${track.artistDisplay}"
    }
    val rowShape = RoundedCornerShape(VeluneRadius.row)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .hoverable(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onPlay)
            .background(
                color = when {
                    isCurrent -> VelunePalette.SurfaceElev
                    hovered -> VelunePalette.SurfaceMid
                    else -> Color.Transparent
                },
                shape = rowShape,
            )
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(44.dp)) {
            TrackArtwork(
                url = track.artworkUrl,
                videoId = track.id,
                shape = ArtworkShape,
                modifier = Modifier.matchParentSize(),
            )
            if (hovered || isCurrent) {
                Box(
                    Modifier
                        .matchParentSize()
                        .background(VelunePalette.Background.copy(alpha = 0.34f), ArtworkShape),
                    contentAlignment = Alignment.Center,
                ) {
                    PlayGlyphCanvas(glyph, glyphSize = 15.dp)
                }
            }
        }
        Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
            Text(
                text = track.title,
                style = VeluneType.BodyBold,
                color = if (isCurrent) VelunePalette.Accent else VelunePalette.OnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artistDisplay.ifBlank { "Unknown artist" },
                style = VeluneType.Small,
                color = VelunePalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Text(
            text = playedLabel,
            style = VeluneType.Micro,
            color = VelunePalette.TextTertiary,
            maxLines = 1,
            modifier = Modifier.padding(end = 16.dp),
        )
        if (track.durationMs > 0) {
            Text(
                text = formatTrackTime(track.durationMs),
                style = VeluneType.Timestamp,
                color = VelunePalette.TextTertiary,
                maxLines = 1,
                modifier = Modifier.padding(end = 12.dp),
            )
        }
        HomeActionsMenu(
            track = track,
            actions = actions,
            isCurrent = isCurrent,
            onShowLyrics = onShowLyrics,
            compact = true,
        )
    }
}

/**
 * Listen again as a responsive grid of compact horizontal cards: two columns when the content
 * area can give each card comfortable room, one column otherwise. Order and collection are
 * unchanged from [buildHomeContent]; every card plays the same recent queue as before.
 */
@Composable
private fun ListenAgainGrid(
    tracks: List<DesktopTrack>,
    currentTrackId: String?,
    playbackState: PlaybackState,
    actions: TrackActionHandlers,
    onShowLyrics: () -> Unit,
    onPlay: (DesktopTrack) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 560.dp) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            tracks.chunked(columns).forEach { rowTracks ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    rowTracks.forEach { track ->
                        ListenAgainCard(
                            track = track,
                            isCurrent = track.id == currentTrackId,
                            playbackState = playbackState,
                            actions = actions,
                            onShowLyrics = onShowLyrics,
                            onPlay = { onPlay(track) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(columns - rowTracks.size) {
                        Box(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ListenAgainCard(
    track: DesktopTrack,
    isCurrent: Boolean,
    playbackState: PlaybackState,
    actions: TrackActionHandlers,
    onShowLyrics: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }
    val glyph = playGlyphFor(isCurrent, playbackState)
    val label = when (glyph) {
        PlayGlyph.LOADING -> "Loading ${track.title}"
        PlayGlyph.PAUSE -> "Pause ${track.title} by ${track.artistDisplay}"
        PlayGlyph.PLAY -> "Play ${track.title} by ${track.artistDisplay}"
    }
    val shape = RoundedCornerShape(VeluneRadius.panel)
    val active = hovered || focused
    val cardScale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.985f
            active -> 1.015f
            else -> 1f
        },
        animationSpec = tween(140, easing = FastOutSlowInEasing),
        label = "listenCardScale",
    )
    val artworkScale by animateFloatAsState(
        targetValue = if (active) 1.045f else 1f,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "listenArtworkScale",
    )
    val overlayAlpha by animateFloatAsState(
        targetValue = if (active || isCurrent) 1f else 0f,
        animationSpec = tween(140),
        label = "listenPlayReveal",
    )
    val discAlpha by animateFloatAsState(
        targetValue = if (active || isCurrent) 1f else 0.86f,
        animationSpec = tween(140),
        label = "listenDiscAlpha",
    )
    val surface by animateColorAsState(
        targetValue = when {
            isCurrent || active -> VelunePalette.SurfaceElev
            else -> VelunePalette.SurfaceMid
        },
        animationSpec = tween(140),
        label = "listenSurface",
    )
    val borderColor = when {
        focused -> VelunePalette.Accent
        isCurrent -> VelunePalette.Accent.copy(alpha = 0.6f)
        hovered -> VelunePalette.Border
        else -> VelunePalette.BorderSoft
    }
    val borderWidth = if (focused) VeluneSizing.focusRing else VeluneSizing.border

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .hoverable(interactionSource)
            .focusable(interactionSource = interactionSource)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onPlay)
            .semantics {
                contentDescription = label
                if (isCurrent) stateDescription = "Now playing"
            }
            .background(surface, shape)
            .border(borderWidth, borderColor, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .graphicsLayer {
                    scaleX = artworkScale
                    scaleY = artworkScale
                },
        ) {
            TrackArtwork(
                url = track.artworkUrl,
                videoId = track.id,
                shape = ArtworkShape,
                modifier = Modifier
                    .matchParentSize()
                    .shadow(
                        elevation = 10.dp,
                        shape = ArtworkShape,
                        ambientColor = Color.Black.copy(alpha = 0.4f),
                        spotColor = Color.Black.copy(alpha = 0.4f),
                    ),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = overlayAlpha }
                    .background(VelunePalette.Background.copy(alpha = 0.42f), ArtworkShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .background(VelunePalette.Accent, CircleShape50),
                    contentAlignment = Alignment.Center,
                ) {
                    PlayGlyphCanvas(glyph, glyphSize = 11.dp)
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp),
        ) {
            Text(
                text = track.title,
                style = VeluneType.TrackTitle,
                color = if (isCurrent) VelunePalette.Accent else VelunePalette.OnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artistDisplay.ifBlank { "Unknown artist" },
                style = VeluneType.Small,
                color = VelunePalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .graphicsLayer { alpha = discAlpha }
                .background(VelunePalette.Accent, CircleShape50),
            contentAlignment = Alignment.Center,
        ) {
            PlayGlyphCanvas(glyph, glyphSize = 13.dp)
        }
        HomeActionsMenu(
            track = track,
            actions = actions,
            isCurrent = isCurrent,
            onShowLyrics = onShowLyrics,
            compact = true,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

/** Section heading: accent marker + larger label, muted note on one line, 34/12 rhythm. */
@Composable
internal fun SectionHeading(label: String, subtle: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 34.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(18.dp)
                    .background(VelunePalette.Accent, RoundedCornerShape(2.dp)),
            )
            Text(
                text = label,
                style = VeluneType.Heading,
                color = VelunePalette.OnSurface,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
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
    val step = with(density) { 236.dp.toPx() }

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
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
    actions: TrackActionHandlers? = null,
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
                modifier = Modifier.width(204.dp),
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
    actions: TrackActionHandlers? = null,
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
                        elevation = 16.dp,
                        shape = ArtworkShape,
                        ambientColor = Color.Black.copy(alpha = 0.42f),
                        spotColor = Color.Black.copy(alpha = 0.42f),
                    ),
            )
            if (hovered || focused) {
                Box(Modifier.matchParentSize().background(VelunePalette.Background.copy(alpha = 0.16f), ArtworkShape))
            }
            if (isCurrent || focused) {
                Box(Modifier.matchParentSize().border(VeluneSizing.focusRing, VelunePalette.Accent, ArtworkShape))
            }
            val discVisible = hovered || focused || isCurrent
            val discAlpha by animateFloatAsState(
                targetValue = if (discVisible) 1f else 0f,
                animationSpec = tween(durationMillis = 140),
                label = "playDiscAlpha",
            )
            val discScale by animateFloatAsState(
                targetValue = if (discVisible) 1f else 0.86f,
                animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
                label = "playDiscScale",
            )
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .size(38.dp)
                    .graphicsLayer {
                        alpha = discAlpha
                        scaleX = discScale
                        scaleY = discScale
                    }
                    .background(VelunePalette.Accent, CircleShape50)
                    .shadow(
                        elevation = 8.dp,
                        shape = CircleShape50,
                        ambientColor = Color.Black.copy(alpha = 0.45f),
                        spotColor = Color.Black.copy(alpha = 0.45f),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                PlayGlyphCanvas(glyph, glyphSize = 15.dp)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = VeluneType.TrackTitle,
                    color = if (isCurrent) VelunePalette.Accent else VelunePalette.OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
                        modifier = Modifier.padding(top = 3.dp),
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
