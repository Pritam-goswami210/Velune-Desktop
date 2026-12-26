package com.nikhil.desktop.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.lyrics.LyricsController
import com.nikhil.desktop.lyrics.LyricsUi
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.ui.components.CloseIcon
import com.nikhil.desktop.ui.components.IconButton
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneType

/**
 * Lyrics screen for the current track.
 * Displays plain or synchronized (timed) lyrics from real providers (LRCLIB), highlighting
 * and auto-following the current line. Clicking a timed line seeks playback. Stale lyrics
 * are cleared when the track changes; nothing is ever fabricated.
 */
@Composable
fun LyricsScreen(
    controller: LyricsController,
    currentTrack: DesktopTrack?,
    positionMs: Long,
    playbackState: PlaybackState = PlaybackState.Idle,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onSeek: (Long) -> Unit = {},
) {
    val trackId = currentTrack?.id
    val uiState by controller.state.collectAsState()

    // Request lyrics as a side effect of the track changing; never during composition.
    LaunchedEffect(trackId) {
        if (currentTrack != null) {
            controller.request(currentTrack)
        } else {
            controller.clear()
        }
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Lyrics",
                style = VeluneType.ScreenTitle,
                color = VelunePalette.OnSurface,
            )
            IconButton(
                icon = { CloseIcon(it) },
                label = "Close lyrics",
                onClick = onClose,
            )
        }

        currentTrack?.let { track ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TrackHeader(track)
            }
        }

        // Only the lyrics body scrolls, so the header and Close action stay reachable.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(scrollState),
        ) {
            val currentUiState = uiState
            when (currentUiState) {
                is LyricsUi.Idle -> {
                    if (trackId == null) {
                        LyricsEmpty(
                            title = "Nothing playing",
                            description = "Play a track to see its lyrics.",
                        )
                    } else {
                        LyricsEmpty(
                            title = "No lyrics available",
                            description = "Lyrics for “${currentTrack.title}” could not be found.",
                        )
                    }
                }
                is LyricsUi.Pending -> LyricsLoading()
                is LyricsUi.Available -> {
                    val result = currentUiState.result
                    val synced = result.synced
                    if (synced != null && synced.isNotEmpty()) {
                        TimedLyricsView(
                            lrc = synced,
                            positionMs = positionMs,
                            onSeek = onSeek,
                        )
                    } else {
                        PlainLyricsView(
                            text = result.plain,
                            source = result.source,
                        )
                    }
                }
                is LyricsUi.Error -> LyricsEmpty(
                    title = "Lyrics unavailable",
                    description = currentUiState.message,
                )
            }
        }
    }
}

/** Track header showing title and artist above the lyrics. */
@Composable
private fun TrackHeader(track: DesktopTrack) {
    Text(
        text = track.title,
        style = VeluneType.ScreenTitle,
        color = VelunePalette.OnSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        text = track.artistDisplay.ifBlank { "Unknown artist" },
        style = VeluneType.Body,
        color = VelunePalette.TextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun LyricsLoading() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 300.dp)
            .padding(top = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CircularProgressIndicator(
            color = VelunePalette.Accent,
            strokeWidth = 2.dp,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = "Loading lyrics…",
            style = VeluneType.Body,
            color = VelunePalette.TextSecondary,
        )
    }
}

@Composable
private fun LyricsEmpty(title: String, description: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 300.dp)
            .padding(top = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EmptyState(title = title, description = description)
    }
}

@Composable
private fun PlainLyricsView(text: String, source: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
    ) {
        Text(
            text = text,
            style = VeluneType.Body,
            color = VelunePalette.OnSurface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
        )
        Text(
            text = "Source: $source",
            style = VeluneType.Timestamp,
            color = VelunePalette.TextTertiary,
        )
    }
}

/** A single parsed LRC line with its offset in milliseconds. */
data class LrcLine(val offsetMs: Long, val text: String)

/** Parses LRC-formatted lyrics into a list of (offsetMs, line) pairs. */
private fun parseLrc(lrc: String): List<LrcLine> {
    return lrc.lines()
        .mapNotNull { line ->
            val tagEnd = line.indexOf(']')
            if (tagEnd <= 0) null else {
                val tag = line.substring(1, tagEnd)
                val ms = parseLrcTimestamp(tag)
                ms?.let { LrcLine(it, line.substring(tagEnd + 1).trim()) }
            }
        }
        .sortedBy { it.offsetMs }
}

/** Parses an LRC timestamp like [mm:ss.xx] or [mm:ss.x] into milliseconds. */
private fun parseLrcTimestamp(tag: String): Long? {
    return try {
        val parts = tag.split(":")
        if (parts.size != 2) return null
        val minutes = parts[0].toLong()
        val secondParts = parts[1].split(".")
        val seconds = secondParts[0].toLong()
        val centis = secondParts.getOrNull(1)?.let { it.take(2).padEnd(2, '0').toLongOrNull() } ?: 0L
        minutes * 60_000 + seconds * 1000 + centis * 10
    } catch (_: NumberFormatException) {
        null
    }
}

/** Returns the index of the lyric line that should be active at [positionMs]. */
private fun currentLineIndexFor(lines: List<LrcLine>, positionMs: Long): Int {
    var idx = -1
    for ((i, line) in lines.withIndex()) {
        if (line.offsetMs <= positionMs) idx = i else break
    }
    return idx
}

/** Timed lyrics view with current-line highlighting, auto-scroll and click-to-seek. */
@Composable
private fun TimedLyricsView(
    lrc: String,
    positionMs: Long,
    onSeek: (Long) -> Unit,
) {
    val lines = remember(lrc) { parseLrc(lrc) }
    val currentIndex = remember(positionMs, lines) { currentLineIndexFor(lines, positionMs) }
    val requesters = remember(lines) { List(lines.size) { BringIntoViewRequester() } }

    LaunchedEffect(currentIndex, lines) {
        requesters.getOrNull(currentIndex)?.bringIntoView()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
    ) {
        lines.forEachIndexed { index, line ->
            val isCurrent = index == currentIndex
            LyricsLine(
                text = line.text,
                isCurrent = isCurrent,
                onLineClick = { onSeek(line.offsetMs) },
                modifier = Modifier.bringIntoViewRequester(requesters[index]),
            )
        }
        // Bottom spacer so the last line can scroll into full view.
        Spacer(modifier = Modifier.height(100.dp))
    }
}

@Composable
private fun LyricsLine(
    text: String,
    isCurrent: Boolean,
    onLineClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Text(
        text = text,
        style = if (isCurrent) VeluneType.BodyBold.copy(color = VelunePalette.Accent) else VeluneType.Body,
        color = if (isCurrent) VelunePalette.Accent else VelunePalette.OnSurface,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp, horizontal = 8.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onLineClick,
            )
            .semantics { contentDescription = "Lyrics line: $text. Click to seek." },
        maxLines = Int.MAX_VALUE,
    )
}
