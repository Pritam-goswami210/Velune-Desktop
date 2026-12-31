package com.nikhil.desktop.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.player.PlayGlyph
import com.nikhil.desktop.player.PlaybackController
import com.nikhil.desktop.player.PlaybackCoordinator
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.player.QueueManager
import com.nikhil.desktop.player.RepeatMode
import com.nikhil.desktop.player.SleepTimerController
import com.nikhil.desktop.player.SleepTimerState
import com.nikhil.desktop.player.barGlyphFor
import com.nikhil.desktop.player.formatSleepRemaining
import com.nikhil.desktop.storage.Playlist
import com.nikhil.desktop.storage.VeluneStore
import com.nikhil.desktop.ui.actions.TrackActionsMenu
import com.nikhil.desktop.ui.actions.copyTrackLink
import com.nikhil.desktop.ui.components.AmbientArtwork
import com.nikhil.desktop.ui.components.AmbientMode
import com.nikhil.desktop.ui.components.CloseIcon
import com.nikhil.desktop.ui.components.DynamicBackdrop
import com.nikhil.desktop.ui.components.IconButton
import com.nikhil.desktop.ui.components.LyricsIcon
import com.nikhil.desktop.ui.components.MoonIcon
import com.nikhil.desktop.ui.components.NextIcon
import com.nikhil.desktop.ui.components.NoticeBanner
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.components.PillShape
import com.nikhil.desktop.ui.components.PrevIcon
import com.nikhil.desktop.ui.components.QueueIcon
import com.nikhil.desktop.ui.components.RepeatIcon
import com.nikhil.desktop.ui.components.SaveToggleButton
import com.nikhil.desktop.ui.components.ShareIcon
import com.nikhil.desktop.ui.components.ShuffleIcon
import com.nikhil.desktop.ui.components.TrackArtwork
import com.nikhil.desktop.ui.components.focusedRing
import com.nikhil.desktop.ui.components.rememberAmbientArtwork
import com.nikhil.desktop.ui.player.VolumeControl
import com.nikhil.desktop.ui.theme.VeluneElevation
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneRadius
import com.nikhil.desktop.ui.theme.VeluneSizing
import com.nikhil.desktop.ui.theme.VeluneSpacing
import com.nikhil.desktop.ui.theme.VeluneType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Expanded Now Playing screen.
 *
 * Opens when the user clicks the artwork or metadata area of the compact Now Playing bar.
 * Wide windows (≥1000dp) use a two-column stage: square artwork on the left, track identity,
 * progress, primary transport, volume and supporting actions on the right. Narrower windows
 * stack the same hierarchy in a centered single column. Opening and closing does not restart
 * playback, reset position, clear the queue or create another player instance — all playback
 * is driven by the existing [PlaybackCoordinator]/[PlaybackController] and [QueueManager].
 */
@Composable
fun NowPlayingScreen(
    coordinator: PlaybackCoordinator,
    queueManager: QueueManager,
    store: VeluneStore,
    controller: PlaybackController?,
    sleepTimer: SleepTimerController,
    currentTrack: DesktopTrack?,
    playbackState: PlaybackState,
    positionMs: Long,
    durationMs: Long,
    windowWidth: Dp,
    onClose: () -> Unit,
    scope: CoroutineScope,
    modifier: Modifier = Modifier,
    onOpenQueue: () -> Unit = {},
    onOpenLyrics: () -> Unit = {},
    onViewAlbum: (DesktopTrack) -> Unit = {},
    onViewArtist: (DesktopTrack, onResult: (String) -> Unit) -> Unit = { _, _ -> },
    volume: Float = 0f,
    onVolumeChange: (Float) -> Unit = {},
) {
    val track = currentTrack
    val libraryData by store.data.collectAsState()
    val isSaved = track != null && libraryData.savedTracks.any { it.trackId == track.id }
    val repeatMode by queueManager.repeatMode.collectAsState()
    val shuffleEnabled by queueManager.shuffleEnabled.collectAsState()
    val sleepState by sleepTimer.state.collectAsState()
    val sleepRemaining by sleepTimer.remainingMs.collectAsState()
    val sleepNotice by sleepTimer.notice.collectAsState()

    var actionNotice by remember { mutableStateOf<String?>(null) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var noticeDismissed by remember { mutableStateOf(false) }
    val noticeText = actionNotice ?: sleepNotice

    LaunchedEffect(actionNotice) {
        if (actionNotice != null) {
            delay(4000)
            actionNotice = null
        }
    }
    LaunchedEffect(noticeText) {
        if (noticeText != null) noticeDismissed = false
    }

    val share: (DesktopTrack) -> Unit = { t ->
        actionNotice = copyTrackLink(t).fold(
            onSuccess = { url -> "Link copied to clipboard: $url" },
            onFailure = { "Couldn't copy link to clipboard." },
        )
    }
    val sleepLabel = when {
        sleepState.pauseAtEnd -> "Sleep timer · end of track"
        sleepState.isActive && sleepRemaining != null -> "Sleep timer · ${formatSleepRemaining(sleepRemaining)}"
        else -> "Sleep timer"
    }
    val wide = isWideNowPlaying(windowWidth)
    val ambience = rememberAmbientArtwork(track)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(VelunePalette.Background),
    ) {
        DynamicBackdrop(
            artwork = ambience,
            modifier = Modifier.matchParentSize(),
            mode = AmbientMode.NowPlaying,
        )
        val viewportHeight = maxHeight
        val artworkSize = nowPlayingArtworkSize(windowWidth, viewportHeight)
        val tight = nowPlayingTightHeight(viewportHeight)
        val horizontalPadding = if (wide) VeluneSpacing.xxxl else VeluneSpacing.xl
        val verticalPadding = if (tight) VeluneSpacing.md else VeluneSpacing.xl

        // Outer scroll always allows reaching every control at short heights; the inner column
        // enforces at least viewport height so tall windows get a vertically centered stage.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = viewportHeight)
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 1160.dp)
                        .fillMaxWidth(),
                ) {
                    // — Header: compact eyebrow + close X aligned with the stage —
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = if (tight) VeluneSpacing.xs else VeluneSpacing.sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "NOW PLAYING",
                            style = VeluneType.Badge,
                            color = VelunePalette.TextSecondary,
                        )
                        IconButton(
                            icon = { CloseIcon(it, 20.dp) },
                            label = "Close now playing",
                            onClick = onClose,
                        )
                    }

                    // — Transient notice (share result, queue/playlist action, sleep timer) —
                    val notice = noticeText?.takeIf { !noticeDismissed && it.isNotBlank() }
                    if (notice != null) {
                        NoticeBanner(
                            text = notice,
                            onDismiss = {
                                noticeDismissed = true
                                actionNotice = null
                                sleepTimer.clearNotice()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = VeluneSpacing.md),
                        )
                    }

                    if (track == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 260.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            EmptyState(
                                title = "Nothing playing",
                                description = "Play a track to open the expanded player.",
                            )
                        }
                    } else if (wide) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = if (tight) VeluneSpacing.xs else VeluneSpacing.sm),
                            horizontalArrangement = Arrangement.spacedBy(if (tight) 28.dp else 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ArtworkHero(track = track, size = artworkSize, ambience = ambience)
                            Column(modifier = Modifier.weight(1f)) {
                                TrackIdentity(
                                    track = track,
                                    isSaved = isSaved,
                                    onToggleSave = { store.toggleTrackSaved(track) },
                                    centered = false,
                                    compact = tight,
                                )
                                ProgressGroup(
                                    progress = progressOf(positionMs, durationMs),
                                    positionMs = positionMs,
                                    durationMs = durationMs,
                                    onSeek = { posMs -> scope.launch { controller?.seek(posMs) } },
                                    modifier = Modifier.padding(top = if (tight) VeluneSpacing.md else 22.dp),
                                )
                                MainTransport(
                                    shuffleEnabled = shuffleEnabled,
                                    repeatMode = repeatMode,
                                    playbackState = playbackState,
                                    onToggleShuffle = { queueManager.toggleShuffle() },
                                    onSkipPrevious = { coordinator.skipPrevious() },
                                    onTogglePlayPause = { coordinator.togglePlayPause() },
                                    onSkipNext = { coordinator.skipNext() },
                                    onCycleRepeat = { queueManager.cycleRepeatMode() },
                                    modifier = Modifier.padding(top = if (tight) VeluneSpacing.sm else VeluneSpacing.md),
                                )
                                VolumeRow(
                                    volume = volume,
                                    onVolumeChange = onVolumeChange,
                                    modifier = Modifier.padding(top = if (tight) VeluneSpacing.xs else VeluneSpacing.sm),
                                )
                                SectionDivider(
                                    modifier = Modifier.padding(top = if (tight) 10.dp else VeluneSpacing.lg),
                                )
                                StageSupportingActions(
                                    track = track,
                                    isSaved = isSaved,
                                    playlists = libraryData.playlists,
                                    queueManager = queueManager,
                                    store = store,
                                    sleepActive = sleepState.isActive,
                                    sleepLabel = sleepLabel,
                                    onOpenLyrics = onOpenLyrics,
                                    onOpenQueue = onOpenQueue,
                                    onOpenSleepTimer = { showSleepDialog = true },
                                    onShare = share,
                                    onViewAlbum = onViewAlbum,
                                    onViewArtist = onViewArtist,
                                    onNotice = { actionNotice = it },
                                    modifier = Modifier.padding(top = if (tight) VeluneSpacing.xs else 10.dp),
                                )
                                SleepTimerStatus(
                                    sleepState = sleepState,
                                    sleepRemaining = sleepRemaining,
                                    onCancel = { sleepTimer.cancel() },
                                    modifier = Modifier.padding(top = VeluneSpacing.xs),
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .fillMaxWidth()
                                .padding(top = VeluneSpacing.xs),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            ArtworkHero(track = track, size = artworkSize, ambience = ambience)
                            TrackIdentity(
                                track = track,
                                isSaved = isSaved,
                                onToggleSave = { store.toggleTrackSaved(track) },
                                centered = true,
                                compact = true,
                                modifier = Modifier.padding(top = VeluneSpacing.md),
                            )
                            ProgressGroup(
                                progress = progressOf(positionMs, durationMs),
                                positionMs = positionMs,
                                durationMs = durationMs,
                                onSeek = { posMs -> scope.launch { controller?.seek(posMs) } },
                                modifier = Modifier.padding(top = VeluneSpacing.md),
                            )
                            MainTransport(
                                shuffleEnabled = shuffleEnabled,
                                repeatMode = repeatMode,
                                playbackState = playbackState,
                                onToggleShuffle = { queueManager.toggleShuffle() },
                                onSkipPrevious = { coordinator.skipPrevious() },
                                onTogglePlayPause = { coordinator.togglePlayPause() },
                                onSkipNext = { coordinator.skipNext() },
                                onCycleRepeat = { queueManager.cycleRepeatMode() },
                                modifier = Modifier.padding(top = VeluneSpacing.sm),
                            )
                            VolumeRow(
                                volume = volume,
                                onVolumeChange = onVolumeChange,
                                modifier = Modifier.padding(top = VeluneSpacing.xs),
                            )
                            SectionDivider(modifier = Modifier.padding(top = 10.dp))
                            StageSupportingActions(
                                track = track,
                                isSaved = isSaved,
                                playlists = libraryData.playlists,
                                queueManager = queueManager,
                                store = store,
                                sleepActive = sleepState.isActive,
                                sleepLabel = sleepLabel,
                                onOpenLyrics = onOpenLyrics,
                                onOpenQueue = onOpenQueue,
                                onOpenSleepTimer = { showSleepDialog = true },
                                onShare = share,
                                onViewAlbum = onViewAlbum,
                                onViewArtist = onViewArtist,
                                onNotice = { actionNotice = it },
                                modifier = Modifier.padding(top = VeluneSpacing.sm),
                            )
                            SleepTimerStatus(
                                sleepState = sleepState,
                                sleepRemaining = sleepRemaining,
                                onCancel = { sleepTimer.cancel() },
                                modifier = Modifier.padding(top = VeluneSpacing.xs),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSleepDialog) {
        SleepTimerDialog(
            sleepTimer = sleepTimer,
            sleepState = sleepState,
            remainingMs = sleepRemaining,
            activeTrackId = currentTrack?.id,
            onDismiss = { showSleepDialog = false },
        )
    }
}

private fun progressOf(positionMs: Long, durationMs: Long): Float =
    if (durationMs > 0) positionMs.toFloat() / durationMs.toFloat() else 0f

/**
 * Principal visual anchor: square artwork with a restrained artwork-coloured glow, deep
 * grounded shadow and a subtle top-edge light. New tracks ease in without a flash.
 */
@Composable
private fun ArtworkHero(
    track: DesktopTrack,
    size: Dp,
    ambience: AmbientArtwork,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(VeluneRadius.panelLarge)
    val glow by animateColorAsState(ambience.palette.primary, tween(1200), label = "artworkGlow")
    val rim by animateColorAsState(ambience.palette.secondary, tween(1200), label = "artworkRim")
    var entered by remember(track.id) { mutableStateOf(false) }
    LaunchedEffect(track.id) { entered = true }
    val enterAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0.55f,
        animationSpec = tween(420),
        label = "artworkEnterAlpha",
    )
    val enterScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.97f,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "artworkEnterScale",
    )
    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                val radius = this.size.maxDimension * 0.88f
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to glow.copy(alpha = 0.34f),
                        0.5f to glow.copy(alpha = 0.12f),
                        1f to Color.Transparent,
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )
                // Low secondary rim light grounds the artwork without competing with it.
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to rim.copy(alpha = 0.12f),
                        1f to Color.Transparent,
                        center = Offset(center.x, this.size.height * 0.92f),
                        radius = this.size.maxDimension * 0.62f,
                    ),
                    radius = this.size.maxDimension * 0.62f,
                    center = Offset(center.x, this.size.height * 0.92f),
                )
            }
            .graphicsLayer {
                alpha = enterAlpha
                scaleX = enterScale
                scaleY = enterScale
            }
            .shadow(
                elevation = VeluneElevation.card + 18.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.72f),
                spotColor = Color.Black.copy(alpha = 0.55f),
            )
            .border(VeluneSizing.border, VelunePalette.BorderSoft.copy(alpha = 0.7f), shape),
    ) {
        TrackArtwork(
            url = track.artworkUrl,
            videoId = track.id,
            shape = shape,
            modifier = Modifier.matchParentSize(),
        )
    }
}

/** Title → artist → album → save, with long-text ellipsis and optional centering. */
@Composable
private fun TrackIdentity(
    track: DesktopTrack,
    isSaved: Boolean,
    onToggleSave: () -> Unit,
    centered: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val align = if (centered) TextAlign.Center else TextAlign.Start
    val horizontal = if (centered) Alignment.CenterHorizontally else Alignment.Start
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = horizontal,
    ) {
        Text(
            text = track.title,
            style = VeluneType.ScreenTitle.copy(fontSize = 32.sp, lineHeight = 38.sp),
            color = VelunePalette.OnSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = align,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = track.artistDisplay.ifBlank { "Unknown artist" },
            style = VeluneType.Subheading.copy(fontSize = 16.sp),
            color = VelunePalette.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = align,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = VeluneSpacing.xs),
        )
        val albumTitle = track.album?.title
        if (!albumTitle.isNullOrBlank()) {
            Text(
                text = albumTitle,
                style = VeluneType.Small,
                color = VelunePalette.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = align,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = VeluneSpacing.xxs),
            )
        }
        Row(
            modifier = Modifier.padding(top = if (compact) VeluneSpacing.sm else VeluneSpacing.md),
            horizontalArrangement = if (centered) Arrangement.Center else Arrangement.Start,
        ) {
            SaveToggleButton(
                isSaved = isSaved,
                onToggle = onToggleSave,
                size = if (compact) 34.dp else 38.dp,
                iconSize = if (compact) 16.dp else 18.dp,
            )
        }
    }
}

/** Rail + horizontally aligned mono timestamps; click or drag to seek. */
@Composable
private fun ProgressGroup(
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        ProgressRail(
            progress = progress.coerceIn(0f, 1f),
            enabled = durationMs > 0,
            onSeekFraction = { fraction ->
                if (durationMs > 0) onSeek((fraction * durationMs.toFloat()).toLong())
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = VeluneSpacing.xxs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatTime(positionMs),
                style = VeluneType.Timestamp,
                color = VelunePalette.TextSecondary,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = formatTime(durationMs),
                style = VeluneType.Timestamp,
                color = VelunePalette.TextTertiary,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * Seek rail: Volt fill, thumb indicator, hover/drag growth and brighter fill while active.
 * Dragging seeks continuously through the existing controller callback.
 */
@Composable
private fun ProgressRail(
    progress: Float,
    enabled: Boolean,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    var dragging by remember { mutableStateOf(false) }
    val active = hovered || pressed || dragging
    val fraction = progress.coerceIn(0f, 1f)
    val fill by animateColorAsState(
        targetValue = if (active && enabled) VelunePalette.AccentHover else VelunePalette.Accent,
        animationSpec = tween(120),
        label = "seekFill",
    )
    val railHeight = if (active) 7.dp else 5.dp
    val thumbSize = if (active) 15.dp else 11.dp

    Box(
        modifier = modifier
            .height(24.dp)
            .hoverable(interactionSource)
            .pointerInput(enabled) {
                detectTapGestures { offset ->
                    if (enabled) onSeekFraction((offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                }
            }
            .pointerInput(enabled) {
                detectDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { change, _ ->
                    if (enabled) onSeekFraction((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                }
            }
            .semantics { contentDescription = "Playback position" },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(railHeight)
                .background(VelunePalette.SurfaceRaised, PillShape),
        )
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .height(railHeight)
                .background(fill, PillShape),
        )
        if (enabled) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val radius = thumbSize.toPx() / 2f
                val cx = (fraction * size.width).coerceIn(radius, (size.width - radius).coerceAtLeast(radius))
                drawCircle(
                    color = if (active) VelunePalette.AccentHover else VelunePalette.Accent,
                    radius = radius,
                    center = Offset(cx, size.height / 2f),
                )
            }
        }
    }
}

/** Shuffle, previous, play/pause, next, repeat — one balanced primary transport row. */
@Composable
private fun MainTransport(
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    playbackState: PlaybackState,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            icon = { ShuffleIcon(it, 20.dp) },
            label = if (shuffleEnabled) "Shuffle on" else "Shuffle off",
            onClick = onToggleShuffle,
            size = 44.dp,
            active = shuffleEnabled,
        )
        IconButton(
            icon = { PrevIcon(it, 22.dp) },
            label = "Previous track",
            onClick = onSkipPrevious,
            size = 44.dp,
            iconColor = VelunePalette.OnSurface,
        )
        PlayPauseButton(
            glyph = barGlyphFor(playbackState),
            onToggle = onTogglePlayPause,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        IconButton(
            icon = { NextIcon(it, 22.dp) },
            label = "Next track",
            onClick = onSkipNext,
            size = 44.dp,
            iconColor = VelunePalette.OnSurface,
        )
        IconButton(
            icon = { RepeatIcon(it, 20.dp, one = repeatMode == RepeatMode.ONE) },
            label = when (repeatMode) {
                RepeatMode.OFF -> "Repeat off"
                RepeatMode.ALL -> "Repeat all"
                RepeatMode.ONE -> "Repeat one"
            },
            onClick = onCycleRepeat,
            size = 44.dp,
            active = repeatMode != RepeatMode.OFF,
        )
    }
}

/** Dominant play/pause disc: Volt fill, hover lift, pressed drop, focus ring and tooltip. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlayPauseButton(
    glyph: PlayGlyph,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }
    val loading = glyph == PlayGlyph.LOADING
    val label = when (glyph) {
        PlayGlyph.PAUSE -> "Pause"
        PlayGlyph.LOADING -> "Loading"
        PlayGlyph.PLAY -> "Play"
    }
    val background by animateColorAsState(
        targetValue = when {
            loading -> VelunePalette.Accent
            pressed -> VelunePalette.AccentPressed
            hovered || focused -> VelunePalette.AccentHover
            else -> VelunePalette.Accent
        },
        animationSpec = tween(120),
        label = "playPause",
    )
    val discScale by animateFloatAsState(
        targetValue = when {
            loading -> 1f
            pressed -> 0.93f
            hovered || focused -> 1.06f
            else -> 1f
        },
        animationSpec = tween(140, easing = FastOutSlowInEasing),
        label = "playPauseScale",
    )

    TooltipArea(
        tooltip = {
            val tooltipShape = RoundedCornerShape(VeluneRadius.tooltip)
            Box(
                modifier = Modifier
                    .background(VelunePalette.SurfaceMid, tooltipShape)
                    .border(VeluneSizing.border, VelunePalette.BorderSoft, tooltipShape)
                    .padding(horizontal = VeluneSpacing.sm, vertical = VeluneSpacing.xs),
            ) {
                Text(text = label, style = VeluneType.Small, color = VelunePalette.OnSurface)
            }
        },
        delayMillis = 600,
    ) {
        Box(
            modifier = modifier
                .size(64.dp)
                .graphicsLayer {
                    scaleX = discScale
                    scaleY = discScale
                }
                .drawBehind {
                    val radius = this.size.minDimension * 1.05f
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to background.copy(alpha = if (hovered || focused) 0.36f else 0.22f),
                            1f to Color.Transparent,
                            center = center,
                            radius = radius,
                        ),
                        radius = radius,
                        center = center,
                    )
                }
                .background(background, CircleShape)
                .then(focusedRing(focused, CircleShape))
                .focusable(interactionSource = interactionSource)
                .onFocusChanged { focused = it.isFocused }
                .then(
                    if (loading) Modifier
                    else Modifier.clickable(interactionSource = interactionSource, indication = null, onClick = onToggle),
                )
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(24.dp)) {
                val w = size.width
                val h = size.height
                when (glyph) {
                    PlayGlyph.PAUSE -> {
                        drawRect(VelunePalette.OnAccent, topLeft = Offset(w * 0.15f, 0f), size = Size(w * 0.26f, h))
                        drawRect(VelunePalette.OnAccent, topLeft = Offset(w * 0.59f, 0f), size = Size(w * 0.26f, h))
                    }
                    PlayGlyph.LOADING -> {
                        drawArc(
                            color = VelunePalette.OnAccent,
                            startAngle = -90f,
                            sweepAngle = 270f,
                            useCenter = false,
                            style = Stroke(width = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                        )
                    }
                    PlayGlyph.PLAY -> {
                        drawPath(
                            color = VelunePalette.OnAccent,
                            path = Path().apply {
                                moveTo(w * 0.25f, h * 0.06f)
                                lineTo(w * 0.9f, h * 0.5f)
                                lineTo(w * 0.25f, h * 0.94f)
                                close()
                            },
                        )
                    }
                }
            }
        }
    }
}

/** Volume uses the same icon + Slider as the compact bar, centered under the transport. */
@Composable
private fun VolumeRow(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        VolumeControl(
            volume = volume,
            onVolumeChange = onVolumeChange,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .fillMaxWidth(),
            fillWidth = true,
        )
    }
}

@Composable
private fun SectionDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(VeluneSizing.border)
            .background(VelunePalette.BorderSoft),
    )
}

/** Wires the existing queue/store/discovery callbacks into the supporting action row. */
@Composable
private fun StageSupportingActions(
    track: DesktopTrack,
    isSaved: Boolean,
    playlists: List<Playlist>,
    queueManager: QueueManager,
    store: VeluneStore,
    sleepActive: Boolean,
    sleepLabel: String,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onShare: (DesktopTrack) -> Unit,
    onViewAlbum: (DesktopTrack) -> Unit,
    onViewArtist: (DesktopTrack, onResult: (String) -> Unit) -> Unit,
    onNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    SupportingActions(
        track = track,
        isSaved = isSaved,
        libraryData = playlists,
        sleepActive = sleepActive,
        sleepLabel = sleepLabel,
        onOpenLyrics = onOpenLyrics,
        onOpenQueue = onOpenQueue,
        onOpenSleepTimer = onOpenSleepTimer,
        onShare = onShare,
        onPlayNext = { t ->
            queueManager.playNext(listOf(t))
            onNotice("“${t.title}” will play next.")
        },
        onAddToQueue = { t ->
            queueManager.addTrack(t)
            onNotice("Added “${t.title}” to the queue.")
        },
        onAddToPlaylist = { playlistId, t ->
            val name = playlists.firstOrNull { it.id == playlistId }?.name ?: "playlist"
            val added = store.addToPlaylist(playlistId, t)
            onNotice(if (added) "Added “${t.title}” to $name." else "“${t.title}” is already in $name.")
        },
        onCreatePlaylistWithTrack = { name, t ->
            runCatching { store.createPlaylist(name) }
                .onSuccess { playlist ->
                    store.addToPlaylist(playlist.id, t)
                    onNotice("Created playlist “${playlist.name}” with “${t.title}”.")
                }
                .onFailure { onNotice(it.message ?: "Couldn't create playlist.") }
        },
        onToggleSave = { t ->
            val saved = store.toggleTrackSaved(t)
            onNotice(if (saved) "Saved “${t.title}”." else "Removed “${t.title}” from saved.")
        },
        onViewAlbum = onViewAlbum,
        onViewArtist = { t -> onViewArtist(t) { message -> onNotice(message) } },
        modifier = modifier,
    )
}

/** Lyrics, queue, sleep timer, share, and the existing three-dot action menu. */
@Composable
private fun SupportingActions(
    track: DesktopTrack,
    isSaved: Boolean,
    libraryData: List<Playlist>,
    sleepActive: Boolean,
    sleepLabel: String,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onShare: (DesktopTrack) -> Unit,
    onPlayNext: (DesktopTrack) -> Unit,
    onAddToQueue: (DesktopTrack) -> Unit,
    onAddToPlaylist: (playlistId: String, track: DesktopTrack) -> Unit,
    onCreatePlaylistWithTrack: (name: String, track: DesktopTrack) -> Unit,
    onToggleSave: (DesktopTrack) -> Unit,
    onViewAlbum: (DesktopTrack) -> Unit,
    onViewArtist: (DesktopTrack) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dockShape = RoundedCornerShape(VeluneRadius.panelLarge)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(VelunePalette.SurfaceMid.copy(alpha = 0.55f), dockShape)
            .border(VeluneSizing.border, VelunePalette.BorderSoft.copy(alpha = 0.8f), dockShape)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            icon = { LyricsIcon(it, 20.dp) },
            label = "Lyrics",
            onClick = onOpenLyrics,
            size = 44.dp,
        )
        IconButton(
            icon = { QueueIcon(it, 20.dp) },
            label = "Queue",
            onClick = onOpenQueue,
            size = 44.dp,
        )
        IconButton(
            icon = { MoonIcon(it, 20.dp) },
            label = sleepLabel,
            onClick = onOpenSleepTimer,
            size = 44.dp,
            active = sleepActive,
        )
        IconButton(
            icon = { ShareIcon(it, 20.dp) },
            label = "Copy link",
            onClick = { onShare(track) },
            size = 44.dp,
        )
        TrackActionsMenu(
            track = track,
            isSaved = isSaved,
            playlists = libraryData,
            onShare = onShare,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
            onCreatePlaylistWithTrack = onCreatePlaylistWithTrack,
            onToggleSave = onToggleSave,
            onViewAlbum = onViewAlbum,
            onViewArtist = onViewArtist,
            onShowLyrics = { onOpenLyrics() },
            iconSize = 20.dp,
            buttonSize = 44.dp,
        )
    }
}

@Composable
private fun SleepTimerStatus(
    sleepState: SleepTimerState,
    sleepRemaining: Long?,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!sleepState.isActive) return
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MoonIcon(VelunePalette.Accent, 14.dp)
        Text(
            text = if (sleepState.pauseAtEnd) {
                "Sleep timer · stops after this track"
            } else {
                "Sleep timer · ${formatSleepRemaining(sleepRemaining)}"
            },
            style = VeluneType.Small,
            color = VelunePalette.TextSecondary,
            modifier = Modifier.padding(start = 6.dp),
        )
        IconButton(
            icon = { CloseIcon(it, 14.dp) },
            label = "Cancel sleep timer",
            onClick = onCancel,
            size = 30.dp,
            modifier = Modifier.padding(start = 2.dp),
        )
    }
}

/** Duration picker + active-timer summary; all options call the real [SleepTimerController]. */
@Composable
private fun SleepTimerDialog(
    sleepTimer: SleepTimerController,
    sleepState: SleepTimerState,
    remainingMs: Long?,
    activeTrackId: String?,
    onDismiss: () -> Unit,
) {
    val durations = listOf(15, 30, 45, 60)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sleep timer", style = VeluneType.Heading, color = VelunePalette.OnSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = when {
                        sleepState.pauseAtEnd -> "Playback stops after the current track."
                        sleepState.timerEndsAtMs != null -> "Playback pauses in ${formatSleepRemaining(remainingMs)}."
                        else -> "Pause playback after a set time."
                    },
                    style = VeluneType.Body,
                    color = VelunePalette.TextSecondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    durations.forEach { minutes ->
                        PillButton(
                            text = "$minutes min",
                            compact = true,
                            onClick = {
                                sleepTimer.startTimer(minutes * 60_000L, activeTrackId)
                                onDismiss()
                            },
                        )
                    }
                }
                if (activeTrackId != null) {
                    PillButton(
                        text = "End of track",
                        compact = true,
                        onClick = {
                            sleepTimer.startPauseAtEnd(activeTrackId)
                            onDismiss()
                        },
                    )
                } else {
                    Text(
                        text = "End-of-track stop needs a playing track.",
                        style = VeluneType.Caption,
                        color = VelunePalette.TextTertiary,
                    )
                }
                if (sleepState.isActive) {
                    PillButton(
                        text = "Cancel timer",
                        compact = true,
                        onClick = {
                            sleepTimer.cancel()
                            onDismiss()
                        },
                    )
                }
            }
        },
        confirmButton = {
            PillButton(text = "Close", compact = true, onClick = onDismiss)
        },
    )
}

/** Format milliseconds as m:ss. */
private fun formatTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0)) / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
