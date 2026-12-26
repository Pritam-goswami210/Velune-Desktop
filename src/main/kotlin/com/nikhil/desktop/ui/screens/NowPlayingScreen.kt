package com.nikhil.desktop.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.player.PlaybackController
import com.nikhil.desktop.player.PlaybackCoordinator
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.player.QueueManager
import com.nikhil.desktop.player.RepeatMode
import com.nikhil.desktop.player.SleepTimerController
import com.nikhil.desktop.player.SleepTimerState
import com.nikhil.desktop.player.barGlyphFor
import com.nikhil.desktop.player.formatSleepRemaining
import com.nikhil.desktop.player.playGlyphFor
import com.nikhil.desktop.storage.VeluneStore
import com.nikhil.desktop.ui.actions.TrackActionsMenu
import com.nikhil.desktop.ui.actions.copyTrackLink
import com.nikhil.desktop.ui.components.CloseIcon
import com.nikhil.desktop.ui.components.IconButton
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.components.QueueIcon
import com.nikhil.desktop.ui.components.RepeatIcon
import com.nikhil.desktop.ui.components.ShareIcon
import com.nikhil.desktop.ui.components.ShuffleIcon
import com.nikhil.desktop.ui.components.TrackArtwork
import com.nikhil.desktop.ui.components.artworkHue
import com.nikhil.desktop.ui.components.focusedRing
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneType
import com.nikhil.desktop.ui.theme.VeluneSpacing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Expanded Now Playing screen.
 *
 * Opens when the user clicks the artwork or metadata area of the compact Now Playing bar.
 * Shows real playback state, metadata, controls and additional actions (queue, sleep timer,
 * lyrics, track actions). Opening and closing does not restart playback, reset position,
 * clear the queue or create another player instance — all playback is driven by the
 * existing [PlaybackCoordinator]/[PlaybackController] and [QueueManager].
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
    onPlayArtist: (DesktopTrack, onResult: (String) -> Unit) -> Unit = { _, _ -> },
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .background(VelunePalette.Background),
    ) {
        // — Header —
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Now Playing",
                style = VeluneType.ScreenTitle,
                color = VelunePalette.OnSurface,
            )
            IconButton(
                icon = { CloseIcon(it) },
                label = "Close",
                onClick = onClose,
            )
        }

        if (track == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 300.dp),
                contentAlignment = Alignment.Center,
            ) {
                EmptyState(
                    title = "Nothing playing",
                    description = "Play a track to open the expanded player.",
                )
            }
            return@Column
        }

        // — Sleep timer notice (transient feedback) —
        if (noticeText != null && !noticeDismissed && noticeText.isNotBlank()) {
            Box(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .align(Alignment.CenterHorizontally)
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, bottom = 8.dp)
                    .background(VelunePalette.SurfaceMid, RoundedCornerShape(10.dp))
                    .border(1.dp, VelunePalette.BorderSoft, RoundedCornerShape(10.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = noticeText,
                        style = VeluneType.Small,
                        color = VelunePalette.TextSecondary,
                        modifier = Modifier.weight(1f).align(Alignment.CenterVertically),
                    )
                    IconButton(
                        icon = { CloseIcon(it) },
                        label = "Dismiss",
                        onClick = {
                            noticeDismissed = true
                            actionNotice = null
                            sleepTimer.clearNotice()
                        },
                    )
                }
            }
        }

        // — Artwork + metadata —
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .align(Alignment.CenterHorizontally)
                .fillMaxWidth()
                .padding(top = 12.dp)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(minOf(280.dp, (windowWidth - 96.dp).coerceAtLeast(160.dp)))
                    .aspectRatio(1f)
                    .shadow(
                        elevation = 24.dp,
                        shape = RoundedCornerShape(20.dp),
                        ambientColor = Color.Black.copy(alpha = 0.45f),
                        spotColor = Color.Black.copy(alpha = 0.45f),
                    ),
            ) {
                TrackArtwork(
                    url = track.artworkUrl,
                    videoId = track.id,
                    hue = artworkHue(track.id),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.matchParentSize(),
                )
            }

            Text(
                text = track.title,
                style = VeluneType.ScreenTitle,
                color = VelunePalette.OnSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 14.dp, start = 32.dp, end = 32.dp)
                    .fillMaxWidth(0.85f),
            )
            Text(
                text = track.artistDisplay.ifBlank { "Unknown artist" },
                style = VeluneType.BodyBold,
                color = VelunePalette.TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp),
            )
            val albumTitle = track.album?.title
            if (!albumTitle.isNullOrBlank()) {
                Text(
                    text = albumTitle,
                    style = VeluneType.Small,
                    color = VelunePalette.TextTertiary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            // Share + save actions
            Row(
                modifier = Modifier.padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PillButton(
                    text = if (isSaved) "Saved" else "Save",
                    compact = true,
                    primary = !isSaved,
                    onClick = { store.toggleTrackSaved(track) },
                )
                IconButton(
                    icon = { ShareIcon(it) },
                    label = "Copy link to clipboard",
                    onClick = { share(track) },
                )
                TrackActionsMenu(
                    track = track,
                    isSaved = isSaved,
                    playlists = libraryData.playlists,
                    onShare = share,
                    onPlayNext = { t ->
                        queueManager.playNext(listOf(t))
                        actionNotice = "“${t.title}” will play next."
                    },
                    onAddToQueue = { t ->
                        queueManager.addTrack(t)
                        actionNotice = "Added “${t.title}” to the queue."
                    },
                    onAddToPlaylist = { playlistId, t ->
                        val name = libraryData.playlists.firstOrNull { it.id == playlistId }?.name ?: "playlist"
                        val added = store.addToPlaylist(playlistId, t)
                        actionNotice = if (added) "Added “${t.title}” to $name." else "“${t.title}” is already in $name."
                    },
                    onCreatePlaylistWithTrack = { name, t ->
                        runCatching { store.createPlaylist(name) }
                            .onSuccess { playlist ->
                                store.addToPlaylist(playlist.id, t)
                                actionNotice = "Created playlist “${playlist.name}” with “${t.title}”."
                            }
                            .onFailure { actionNotice = it.message ?: "Couldn't create playlist." }
                    },
                    onToggleSave = { t ->
                        val saved = store.toggleTrackSaved(t)
                        actionNotice = if (saved) "Saved “${t.title}”." else "Removed “${t.title}” from saved."
                    },
                    onViewAlbum = onViewAlbum,
                    onPlayArtist = { t -> onPlayArtist(t) { message -> actionNotice = message } },
                    onShowLyrics = { onOpenLyrics() },
                )
            }
        }

        // — Playback progress —
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .align(Alignment.CenterHorizontally)
                .fillMaxWidth()
                .padding(top = 20.dp, start = 24.dp, end = 24.dp),
        ) {
            ProgressGroup(
                progress = if (durationMs > 0) positionMs.toFloat() / durationMs.toFloat() else 0f,
                positionMs = positionMs,
                durationMs = durationMs,
                onSeek = { posMs ->
                    scope.launch { controller?.seek(posMs) }
                },
            )
        }

        // — Playback controls —
        Row(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .align(Alignment.CenterHorizontally)
                .fillMaxWidth()
                .padding(start = 24.dp, top = 18.dp, end = 24.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TransportButton(
                label = if (shuffleEnabled) "Shuffle on" else "Shuffle off",
                onClick = { queueManager.toggleShuffle() },
                glyph = { tint ->
                    ShuffleIcon(if (shuffleEnabled) VelunePalette.Accent else tint)
                },
            )
            TransportButton("Previous track", { coordinator.skipPrevious() }) { tint ->
                PrevGlyph(tint)
            }
            PlayPauseButton(barGlyphFor(playbackState), { coordinator.togglePlayPause() })
            TransportButton("Next track", { coordinator.skipNext() }) { tint ->
                NextGlyph(tint)
            }
            TransportButton(
                label = when (repeatMode) {
                    RepeatMode.OFF -> "Repeat off"
                    RepeatMode.ALL -> "Repeat all"
                    RepeatMode.ONE -> "Repeat one"
                },
                onClick = { queueManager.cycleRepeatMode() },
                glyph = { tint ->
                    RepeatIcon(if (repeatMode == RepeatMode.OFF) tint else VelunePalette.Accent, one = repeatMode == RepeatMode.ONE)
                },
            )
        }

        // — Additional actions —
        Row(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .align(Alignment.CenterHorizontally)
                .fillMaxWidth()
                .padding(start = 24.dp, top = 14.dp, end = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                icon = { QueueIcon(it) },
                label = "Open queue",
                onClick = onOpenQueue,
            )
            PillButton(
                text = when {
                    sleepState.pauseAtEnd -> "Sleep: end of track"
                    sleepState.isActive && sleepRemaining != null -> "Sleep ${formatSleepRemaining(sleepRemaining)}"
                    else -> "Sleep timer"
                },
                compact = true,
                onClick = { showSleepDialog = true },
            )
            PillButton(
                text = "Lyrics",
                compact = true,
                onClick = onOpenLyrics,
            )
        }

        // — Sleep timer remaining (if active) —
        val st = sleepState
        val sr = sleepRemaining
        if (st.isActive) {
            Row(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .align(Alignment.CenterHorizontally)
                    .fillMaxWidth()
                    .padding(top = 14.dp, start = 24.dp, end = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = if (st.pauseAtEnd) {
                        "Sleep timer: stop after this track"
                    } else {
                        "Sleep timer: ${formatSleepRemaining(sr)}"
                    },
                    style = VeluneType.Small,
                    color = VelunePalette.TextSecondary,
                )
                IconButton(
                    icon = { CloseIcon(it) },
                    label = "Cancel sleep timer",
                    onClick = { sleepTimer.cancel() },
                )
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

/** Progress bar with timestamps and click/drag seek. */
@Composable
private fun ProgressGroup(
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = formatTime(positionMs),
            style = VeluneType.Timestamp,
            color = VelunePalette.TextTertiary,
            maxLines = 1,
            softWrap = false,
        )
        ProgressRail(
            progress = progress.coerceIn(0f, 1f),
            enabled = durationMs > 0,
            onSeekFraction = { fraction ->
                if (durationMs > 0) onSeek((fraction * durationMs.toFloat()).toLong())
            },
            modifier = Modifier.weight(1f),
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

/** Thin progress rail — click to seek. */
@Composable
private fun ProgressRail(
    progress: Float,
    enabled: Boolean,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = MutableInteractionSource()
    val hovered by interactionSource.collectIsHoveredAsState()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(16.dp)
            .hoverable(interactionSource)
            .padding(horizontal = 4.dp)
            .pointerInput(enabled) {
                detectTapGestures { offset ->
                    if (enabled) onSeekFraction((offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                }
            }
            .pointerInput(enabled) {
                detectDragGestures { change, _ ->
                    if (enabled) onSeekFraction((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                }
            }
            .semantics { contentDescription = "Playback position" },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(VelunePalette.SurfaceRaised, RoundedCornerShape(2.dp)),
        )
        Box(
            Modifier
                .fillMaxWidth(progress)
                .height(4.dp)
                .background(
                    color = if (hovered) VelunePalette.Accent else VelunePalette.TextTertiary,
                    shape = RoundedCornerShape(2.dp),
                ),
        )
    }
}

/** Transport control button with a hand-drawn glyph. */
@Composable
private fun TransportButton(
    label: String,
    onClick: () -> Unit,
    glyph: @Composable (Color) -> Unit,
) {
    val interactionSource = MutableInteractionSource()
    val hovered by interactionSource.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }
    val tint = if (hovered) VelunePalette.OnSurface else VelunePalette.TextSecondary

    Box(
        modifier = Modifier
            .size(38.dp)
            .background(if (hovered) VelunePalette.SurfaceRaised else Color.Transparent, RoundedCornerShape(500.dp))
            .then(focusedRing(focused, RoundedCornerShape(500.dp)))
            .focusable(interactionSource = interactionSource)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        glyph(tint)
    }
}

/** Circular play/pause control. */
@Composable
private fun PlayPauseButton(glyph: com.nikhil.desktop.player.PlayGlyph, onToggle: () -> Unit) {
    val interactionSource = MutableInteractionSource()
    var focused by remember { mutableStateOf(false) }
    val loading = glyph == com.nikhil.desktop.player.PlayGlyph.LOADING

    Box(
        modifier = Modifier
            .padding(horizontal = 10.dp)
            .size(56.dp)
            .background(VelunePalette.Accent, RoundedCornerShape(500.dp))
            .then(focusedRing(focused, RoundedCornerShape(500.dp)))
            .focusable(interactionSource = interactionSource)
            .onFocusChanged { focused = it.isFocused }
            .then(
                if (loading) Modifier
                else Modifier.clickable(interactionSource = interactionSource, indication = null, onClick = onToggle),
            )
            .semantics {
                contentDescription = when (glyph) {
                    com.nikhil.desktop.player.PlayGlyph.PAUSE -> "Pause"
                    com.nikhil.desktop.player.PlayGlyph.LOADING -> "Loading"
                    com.nikhil.desktop.player.PlayGlyph.PLAY -> "Play"
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val w = size.width
            val h = size.height
            when (glyph) {
                com.nikhil.desktop.player.PlayGlyph.PAUSE -> {
                    drawRect(VelunePalette.OnAccent, topLeft = Offset(w * 0.15f, 0f), size = Size(w * 0.26f, h))
                    drawRect(VelunePalette.OnAccent, topLeft = Offset(w * 0.59f, 0f), size = Size(w * 0.26f, h))
                }
                com.nikhil.desktop.player.PlayGlyph.LOADING -> {
                    drawArc(
                        color = VelunePalette.OnAccent,
                        startAngle = -90f,
                        sweepAngle = 270f,
                        useCenter = false,
                        style = Stroke(width = 2.5f, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                    )
                }
                com.nikhil.desktop.player.PlayGlyph.PLAY -> {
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

/** Previous glyph. */
@Composable
private fun PrevGlyph(color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        drawRect(color, topLeft = Offset(0f, 0f), size = Size(w * 0.14f, h))
        drawPath(
            color = color,
            path = Path().apply {
                moveTo(w * 0.9f, h * 0.08f)
                lineTo(w * 0.3f, h * 0.5f)
                lineTo(w * 0.9f, h * 0.92f)
                close()
            },
        )
    }
}

/** Next glyph. */
@Composable
private fun NextGlyph(color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        drawRect(color, topLeft = Offset(w * 0.86f, 0f), size = Size(w * 0.14f, h))
        drawPath(
            color = color,
            path = Path().apply {
                moveTo(w * 0.1f, h * 0.08f)
                lineTo(w * 0.7f, h * 0.5f)
                lineTo(w * 0.1f, h * 0.94f)
                close()
            },
        )
    }
}

/** Format milliseconds as m:ss. */
private fun formatTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0)) / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
