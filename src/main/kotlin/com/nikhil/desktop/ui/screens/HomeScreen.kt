package com.nikhil.desktop.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nikhil.desktop.discovery.HomeFeed
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.music.DiscoveryAlbum
import com.nikhil.desktop.music.DiscoveryArtist
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.player.playGlyphFor
import com.nikhil.desktop.storage.HistoryEntry
import com.nikhil.desktop.ui.components.AlbumCard
import com.nikhil.desktop.ui.components.ArtworkShape
import com.nikhil.desktop.ui.components.ArtistCard
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.components.TrackArtwork
import com.nikhil.desktop.ui.components.TrackRow
import com.nikhil.desktop.ui.components.artworkHue
import com.nikhil.desktop.ui.components.focusedRing
import com.nikhil.desktop.ui.components.hoverScale
import com.nikhil.desktop.ui.layout.ResponsiveGrid
import com.nikhil.desktop.ui.layout.columnsFor
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneType
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private fun trackHue(track: DesktopTrack): Float =
    (track.id.hashCode().toInt() % 360).toFloat().absoluteValue

/**
 * Home screen.
 * Fresh installs: welcome hero, search/discovery entry points, real shortcuts, real YouTube
 * Music home shelves ("Discover something new") and new-release albums.
 * Returning users: Listen again (ranked by real play counts), Play recent, shortcuts,
 * Recently played (chronological history with timestamps), Saved music, and personalized
 * discovery sections (Made for you, More like what you listen to, Artists you may like,
 * Albums you might enjoy, Discover something new) built from genuine listening behaviour.
 * All content is real; empty sections are hidden.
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
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onSearchFocus: () -> Unit = {},
    onOpenExplore: () -> Unit = {},
    onOpenLibrary: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenAlbum: (DiscoveryAlbum) -> Unit = {},
    onPlayArtist: (DiscoveryArtist) -> Unit = {},
    onRetryFeed: () -> Unit = {},
    notice: String? = null,
    onDismissNotice: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val content = remember(recent, saved, playCounts) { buildHomeContent(recent, saved, playCounts) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 24.dp),
    ) {
        if (content.isFresh) {
            FreshHome(
                windowWidth = windowWidth,
                feed = feed,
                onSearchFocus = onSearchFocus,
                onOpenExplore = onOpenExplore,
                onOpenLibrary = onOpenLibrary,
                onOpenHistory = onOpenHistory,
                onOpenAlbum = onOpenAlbum,
                onPlayTrack = onPlayTrack,
                onRetryFeed = onRetryFeed,
                currentTrackId = currentTrackId,
                playbackState = playbackState,
            )
            return@Column
        }

        Text(
            text = "Your collection".uppercase(),
            style = VeluneType.Badge,
            color = VelunePalette.TextTertiary,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            text = if (content.recentQueue.isNotEmpty()) "Listen again." else "Saved for later.",
            style = VeluneType.ScreenTitle,
            color = VelunePalette.OnSurface,
            modifier = Modifier.padding(top = 6.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val queue = content.recentQueue.ifEmpty { content.savedQueue }
            PillButton(
                text = if (content.recentQueue.isNotEmpty()) "Play recent" else "Play saved",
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
            modifier = Modifier.padding(top = 16.dp),
        )

        if (notice != null) {
            Text(
                text = notice,
                style = VeluneType.Small,
                color = VelunePalette.TextSecondary,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissNotice,
                    )
                    .semantics { contentDescription = "Notice: $notice. Click to dismiss." },
            )
        }

        if (content.listenAgain.isNotEmpty()) {
            SectionHeading(
                label = "Listen again",
                subtle = if (playCounts.values.any { it > 1 }) "Your most played" else "From your history",
            )
            TrackShelf(
                tracks = content.listenAgain,
                currentTrackId = currentTrackId,
                playbackState = playbackState,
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
                    )
                }
            }
        }

        if (content.savedSongs.isNotEmpty()) {
            SectionHeading(label = "Saved music", subtle = "From your library")
            ResponsiveGrid(
                columns = columnsFor(windowWidth),
                itemCount = content.savedSongs.size,
            ) { index ->
                val track = content.savedSongs[index]
                HomeTrackCard(
                    track = track,
                    isCurrent = track.id == currentTrackId,
                    playbackState = playbackState,
                    caption = track.album?.title ?: "Saved track",
                    onPlay = { onPlayTrack(track, content.savedQueue) },
                )
            }
        }

        PersonalizedSections(
            feed = feed,
            currentTrackId = currentTrackId,
            playbackState = playbackState,
            onPlayTrack = onPlayTrack,
            onOpenAlbum = onOpenAlbum,
            onPlayArtist = onPlayArtist,
            onRetryFeed = onRetryFeed,
        )
    }
}

/** Async personalized / discovery sections. Hidden while empty; honest retry on error. */
@Composable
private fun PersonalizedSections(
    feed: HomeFeed,
    currentTrackId: String?,
    playbackState: PlaybackState,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onOpenAlbum: (DiscoveryAlbum) -> Unit,
    onPlayArtist: (DiscoveryArtist) -> Unit,
    onRetryFeed: () -> Unit,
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
            onPlay = { track -> onPlayTrack(track, feed.madeForYou) },
        )
    }
    if (feed.moreLikeYou.isNotEmpty()) {
        SectionHeading(label = "More like what you listen to", subtle = "From your recent tracks")
        TrackShelf(
            tracks = feed.moreLikeYou,
            currentTrackId = currentTrackId,
            playbackState = playbackState,
            onPlay = { track -> onPlayTrack(track, feed.moreLikeYou) },
        )
    }
    if (feed.artistsYouMayLike.isNotEmpty()) {
        SectionHeading(label = "Artists you may like", subtle = "Related to your taste")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            feed.artistsYouMayLike.forEach { artist ->
                ArtistCard(
                    artist = artist,
                    onClick = { onPlayArtist(artist) },
                    modifier = Modifier.width(128.dp),
                )
            }
        }
    }
    if (feed.albumsYouMayEnjoy.isNotEmpty()) {
        SectionHeading(label = "Albums you might enjoy", subtle = "From artists you listen to")
        DiscoveryCardRow(albums = feed.albumsYouMayEnjoy, onOpenAlbum = onOpenAlbum)
    }
    if (feed.discoverNew.isNotEmpty()) {
        SectionHeading(label = "Discover something new", subtle = "From YouTube Music")
        TrackShelf(
            tracks = feed.discoverNew,
            currentTrackId = currentTrackId,
            playbackState = playbackState,
            onPlay = { track -> onPlayTrack(track, feed.discoverNew) },
        )
    }
    if (feed.isLoading && !feed.hasAnything) {
        Row(
            modifier = Modifier.padding(top = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularProgressIndicator(
                color = VelunePalette.Accent,
                strokeWidth = 2.dp,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "Finding music for you…",
                style = VeluneType.Small,
                color = VelunePalette.TextTertiary,
            )
        }
    } else if (feed.isEmpty) {
        FeedMessage(
            text = "No personalized picks are available right now. YouTube Music discovery returned no data.",
            actionLabel = "Retry",
            onAction = onRetryFeed,
        )
    }
}

@Composable
private fun DiscoveryCardRow(
    albums: List<DiscoveryAlbum>,
    onOpenAlbum: (DiscoveryAlbum) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        albums.forEach { album ->
            AlbumCard(
                album = album,
                onClick = { onOpenAlbum(album) },
                modifier = Modifier.width(148.dp),
            )
        }
    }
}

@Composable
private fun FeedMessage(
    text: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    negative: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp)
            .background(VelunePalette.SurfaceMid, RoundedCornerShape(10.dp))
            .border(1.dp, VelunePalette.BorderSoft, RoundedCornerShape(10.dp))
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
    windowWidth: Dp,
    feed: HomeFeed,
    onSearchFocus: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenAlbum: (DiscoveryAlbum) -> Unit,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onRetryFeed: () -> Unit,
    currentTrackId: String?,
    playbackState: PlaybackState,
) {
    Text(
        text = "Welcome to Velune".uppercase(),
        style = VeluneType.Badge,
        color = VelunePalette.TextTertiary,
        modifier = Modifier.padding(top = 6.dp),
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
        modifier = Modifier.padding(top = 10.dp).fillMaxWidth(0.72f),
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
            .fillMaxWidth()
            .padding(top = 28.dp)
            .background(VelunePalette.SurfaceMid, RoundedCornerShape(12.dp))
            .border(1.dp, VelunePalette.BorderSoft, RoundedCornerShape(12.dp))
            .padding(20.dp),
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
        Row(
            modifier = Modifier.padding(top = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularProgressIndicator(
                color = VelunePalette.Accent,
                strokeWidth = 2.dp,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "Loading music from YouTube Music…",
                style = VeluneType.Small,
                color = VelunePalette.TextTertiary,
            )
        }
    }

    if (feed.discoverNew.isNotEmpty()) {
        SectionHeading(label = "Discover something new", subtle = "From YouTube Music")
        TrackShelf(
            tracks = feed.discoverNew,
            currentTrackId = currentTrackId,
            playbackState = playbackState,
            onPlay = { track -> onPlayTrack(track, feed.discoverNew) },
        )
    }
    if (feed.newReleases.isNotEmpty()) {
        SectionHeading(label = "New releases", subtle = "Fresh on YouTube Music")
        DiscoveryCardRow(albums = feed.newReleases, onOpenAlbum = onOpenAlbum)
    }
    if (!feed.isLoading && feed.error == null && !feed.hasAnything) {
        FeedMessage(
            text = "Discovery isn't reachable right now. Search still works — or open Explore and retry.",
            actionLabel = "Retry",
            onAction = onRetryFeed,
        )
    }
    if (windowWidth < 640.dp) {
        Box(Modifier.padding(top = 12.dp))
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
        modifier = modifier.fillMaxWidth(),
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

/** Localhost .section-heading: 18/700 label + 12px muted note, 24/16 margins. */
@Composable
internal fun SectionHeading(label: String, subtle: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = VeluneType.Subheading, color = VelunePalette.OnSurface)
        Text(text = subtle, style = VeluneType.Small, color = VelunePalette.TextTertiary)
    }
}

/** Localhost .marquee-wrap: horizontal card shelf with round prev/next controls. */
@Composable
internal fun TrackShelf(
    tracks: List<DesktopTrack>,
    currentTrackId: String?,
    playbackState: PlaybackState,
    onPlay: (DesktopTrack) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 44.dp),
) {
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                // Leave room for the round shelf arrows so they never cover the first/last card.
                .padding(contentPadding),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            tracks.forEach { track ->
                HomeTrackCard(
                    track = track,
                    isCurrent = track.id == currentTrackId,
                    playbackState = playbackState,
                    onPlay = { onPlay(track) },
                    modifier = Modifier.width(132.dp),
                    dimmed = true,
                )
            }
        }
        // Edge mask (localhost .marquee mask-image fades at 6% / 94%) — static visual.
        Box(
            Modifier
                .matchParentSize()
                .drawBehind {
                    drawRect(
                        Brush.horizontalGradient(
                            listOf(VelunePalette.Background, Color.Transparent),
                            startX = 0f,
                            endX = size.width * 0.06f,
                        ),
                    )
                    drawRect(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, VelunePalette.Background),
                            startX = size.width * 0.94f,
                            endX = size.width,
                        ),
                    )
                },
        )
        ShelfButton(
            glyph = "‹",
            label = "Scroll left",
            modifier = Modifier.align(Alignment.CenterStart),
            onClick = {
                val px = density.run { 150.dp.toPx() }
                scope.launch { scrollState.scrollBy(-px) }
            },
        )
        ShelfButton(
            glyph = "›",
            label = "Scroll right",
            modifier = Modifier.align(Alignment.CenterEnd),
            onClick = {
                val px = density.run { 150.dp.toPx() }
                scope.launch { scrollState.scrollBy(px) }
            },
        )
    }
}

@Composable
private fun ShelfButton(
    glyph: String,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    Box(
        modifier = modifier
            .size(34.dp)
            .hoverable(interactionSource)
            .background(
                color = if (hovered) VelunePalette.SurfaceRaised else VelunePalette.SurfaceMid,
                shape = CircleShape,
            )
            .border(
                width = 1.dp,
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
            fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
            color = if (hovered) VelunePalette.Accent else VelunePalette.OnSurface,
        )
    }
}

/**
 * Track card (localhost .track-card) for real DesktopTrack data: real artwork with gradient
 * fallback, volt hover disc showing play/pause/loading, title + artist + optional caption.
 */
@Composable
fun HomeTrackCard(
    track: DesktopTrack,
    isCurrent: Boolean,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    caption: String? = null,
    dimmed: Boolean = false,
    playbackState: PlaybackState = PlaybackState.Idle,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }

    val rootModifier = if (dimmed) {
        modifier.graphicsLayer { alpha = if (hovered || focused) 1f else 0.8f }
    } else {
        modifier
    }
    val glyph = playGlyphFor(isCurrent, playbackState)
    val label = when (glyph) {
        com.nikhil.desktop.player.PlayGlyph.LOADING -> "Loading ${track.title}"
        com.nikhil.desktop.player.PlayGlyph.PAUSE -> "Pause ${track.title} by ${track.artistDisplay}"
        com.nikhil.desktop.player.PlayGlyph.PLAY -> "Play ${track.title} by ${track.artistDisplay}"
    }

    Column(modifier = rootModifier.hoverScale(interactionSource)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .hoverable(interactionSource)
                .focusable(interactionSource = interactionSource)
                .onFocusChanged { focused = it.isFocused }
                .clickable(interactionSource = interactionSource, indication = null, onClick = onPlay)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.BottomEnd,
        ) {
            TrackArtwork(
                url = track.artworkUrl,
                videoId = track.id,
                hue = artworkHue(track.id),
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
            if (isCurrent) {
                Box(Modifier.matchParentSize().border(2.dp, VelunePalette.Accent, ArtworkShape))
            } else if (focused) {
                Box(Modifier.matchParentSize().border(2.dp, VelunePalette.Accent, ArtworkShape))
            }
            if (hovered || focused || isCurrent) {
                Box(
                    Modifier
                        .padding(12.dp)
                        .size(40.dp)
                        .background(VelunePalette.Accent, com.nikhil.desktop.ui.components.CircleShape50),
                    contentAlignment = Alignment.Center,
                ) {
                    PlayGlyphCanvas(glyph, glyphSize = 16.dp)
                }
            } else {
                Box(Modifier.size(8.dp))
            }
        }
        Text(
            text = track.title,
            style = VeluneType.TrackTitle,
            color = VelunePalette.OnSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(
            text = track.artistDisplay.ifBlank { "Unknown artist" },
            style = VeluneType.Small,
            color = VelunePalette.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
        if (caption != null) {
            Text(
                text = caption,
                style = VeluneType.Micro,
                color = VelunePalette.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
