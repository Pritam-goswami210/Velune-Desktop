package com.nikhil.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.player.QueueManager
import com.nikhil.desktop.player.RepeatMode
import com.nikhil.desktop.player.playGlyphFor
import com.nikhil.desktop.ui.components.ArrowDownIcon
import com.nikhil.desktop.ui.components.ArrowUpIcon
import com.nikhil.desktop.ui.components.CloseIcon
import com.nikhil.desktop.ui.components.IconButton
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.components.RepeatIcon
import com.nikhil.desktop.ui.components.ShuffleIcon
import com.nikhil.desktop.ui.components.TrackArtwork
import com.nikhil.desktop.ui.components.TrashIcon
import com.nikhil.desktop.ui.components.artworkHue
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneType

/**
 * Queue screen — a view over the single [QueueManager] playback queue.
 * Current track is highlighted; rows can be played, reordered (up/down) or removed.
 * Shuffle, repeat, clear and close act on the real queue/playback state.
 */
@Composable
fun QueueScreen(
    queueManager: QueueManager,
    currentTrackId: String?,
    playbackState: PlaybackState = PlaybackState.Idle,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit = { _, _ -> },
    onRemoveFromQueue: (Int) -> Unit = {},
    onClearQueue: () -> Unit = {},
    onToggleShuffle: () -> Unit = {},
    onCycleRepeat: () -> Unit = {},
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val queue by queueManager.queue.collectAsState()
    val currentIndex by queueManager.currentIndex.collectAsState()
    val repeatMode by queueManager.repeatMode.collectAsState()
    val shuffleEnabled by queueManager.shuffleEnabled.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Queue",
                style = VeluneType.ScreenTitle,
                color = VelunePalette.OnSurface,
            )
            Row(
                modifier = Modifier.padding(end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    icon = { tint -> ShuffleIcon(if (shuffleEnabled) VelunePalette.Accent else tint) },
                    label = if (shuffleEnabled) "Shuffle on" else "Shuffle off",
                    onClick = onToggleShuffle,
                )
                IconButton(
                    icon = { tint ->
                        RepeatIcon(
                            if (repeatMode == RepeatMode.OFF) tint else VelunePalette.Accent,
                            one = repeatMode == RepeatMode.ONE,
                        )
                    },
                    label = when (repeatMode) {
                        RepeatMode.OFF -> "Repeat off"
                        RepeatMode.ALL -> "Repeat all"
                        else -> "Repeat one"
                    },
                    onClick = onCycleRepeat,
                )
                IconButton(
                    icon = { TrashIcon(it) },
                    label = "Clear queue",
                    onClick = onClearQueue,
                    enabled = queue.isNotEmpty(),
                )
                IconButton(
                    icon = { CloseIcon(it) },
                    label = "Close queue",
                    onClick = onClose,
                )
            }
        }

        if (queue.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 300.dp),
                contentAlignment = Alignment.Center,
            ) {
                EmptyState(
                    title = "Queue is empty",
                    description = "Play a track to start building your queue.",
                )
            }
            return@Column
        }

        // Current track section
        val currentTrack = queue.getOrNull(currentIndex)
        if (currentTrack != null) {
            Text(
                text = "Now playing",
                style = VeluneType.Subheading,
                color = VelunePalette.OnSurface,
                modifier = Modifier.padding(top = 24.dp, bottom = 10.dp),
            )
            QueueRow(
                track = currentTrack,
                isCurrent = true,
                playbackState = playbackState,
                index = currentIndex,
                canMoveUp = currentIndex > 0,
                canMoveDown = currentIndex < queue.lastIndex,
                onPlay = { onPlayTrack(currentTrack, queue) },
                onRemove = { onRemoveFromQueue(currentIndex) },
                onMoveUp = { queueManager.move(currentIndex, currentIndex - 1) },
                onMoveDown = { queueManager.move(currentIndex, currentIndex + 1) },
            )
        }

        // Up next = tracks after the current one (already-played tracks are not "up next").
        val upcomingIndices = queue.indices.filter { currentIndex < 0 || it > currentIndex }
        if (upcomingIndices.isNotEmpty()) {
            Text(
                text = "Up next",
                style = VeluneType.Subheading,
                color = VelunePalette.OnSurface,
                modifier = Modifier.padding(top = 24.dp, bottom = 10.dp),
            )
            Text(
                text = "${upcomingIndices.size} ${if (upcomingIndices.size == 1) "track" else "tracks"}",
                style = VeluneType.Small,
                color = VelunePalette.TextTertiary,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                upcomingIndices.forEach { i ->
                    val track = queue[i]
                    QueueRow(
                        track = track,
                        isCurrent = false,
                        playbackState = playbackState,
                        index = i,
                        canMoveUp = i > 0,
                        canMoveDown = i < queue.lastIndex,
                        onPlay = { onPlayTrack(track, queue) },
                        onRemove = { onRemoveFromQueue(i) },
                        onMoveUp = { queueManager.move(i, i - 1) },
                        onMoveDown = { queueManager.move(i, i + 1) },
                    )
                }
            }
        }
    }
}

/** A single row in the queue view. */
@Composable
private fun QueueRow(
    track: DesktopTrack,
    isCurrent: Boolean,
    playbackState: PlaybackState,
    index: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val glyph = playGlyphFor(isCurrent, playbackState)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = when {
                    isCurrent -> VelunePalette.SurfaceElev
                    hovered -> VelunePalette.SurfaceRaised
                    else -> VelunePalette.SurfaceMid
                },
                shape = RoundedCornerShape(10.dp),
            )
            .border(
                width = 1.dp,
                color = if (isCurrent) VelunePalette.Accent else VelunePalette.BorderSoft,
                shape = RoundedCornerShape(10.dp),
            )
            .hoverable(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onPlay)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .semantics { contentDescription = "Queue track ${track.title} by ${track.artistDisplay}" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${index + 1}",
            style = VeluneType.Timestamp,
            color = VelunePalette.TextTertiary,
            modifier = Modifier.width(26.dp),
        )
        TrackArtwork(
            url = track.artworkUrl,
            videoId = track.id,
            hue = artworkHue(track.id),
            shape = com.nikhil.desktop.ui.components.ArtworkShape,
            modifier = Modifier.size(42.dp),
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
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
        if (track.durationMs > 0) {
            Text(
                text = formatTrackTime(track.durationMs),
                style = VeluneType.Timestamp,
                color = VelunePalette.TextTertiary,
                modifier = Modifier.padding(end = 10.dp),
            )
        }
        Row(
            modifier = Modifier.padding(end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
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
            PillButton(
                text = "Remove",
                compact = true,
                onClick = onRemove,
            )
        }
        Box(
            modifier = Modifier.size(30.dp)
                .background(VelunePalette.Accent, com.nikhil.desktop.ui.components.CircleShape50),
            contentAlignment = Alignment.Center,
        ) {
            com.nikhil.desktop.ui.screens.PlayGlyphCanvas(glyph, glyphSize = 13.dp)
        }
    }
}

private fun formatTrackTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0)) / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
