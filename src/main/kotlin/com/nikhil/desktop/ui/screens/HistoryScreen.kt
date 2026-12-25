package com.nikhil.desktop.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.storage.HistoryEntry
import com.nikhil.desktop.storage.VeluneStore
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.components.TrackRow
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Listening history grouped by day (Today / Yesterday / This week / Older), backed by
 * the persisted history in [VeluneStore]. Every row resolves to a real track.
 * The play icon shows the shared playback state (icon-only; accessible label only).
 */
@Composable
fun HistoryScreen(
    store: VeluneStore,
    currentTrackId: String?,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onPlayList: (List<DesktopTrack>) -> Unit,
    playbackState: PlaybackState = PlaybackState.Idle,
    modifier: Modifier = Modifier,
) {
    val data by store.data.collectAsState()
    val entries = remember(data.history, data.tracks) { store.recentHistory(limit = 300) }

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
            Text(text = "History", style = VeluneType.ScreenTitle, color = VelunePalette.OnSurface)
            if (entries.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(
                        text = "Play recent",
                        primary = true,
                        onClick = { onPlayList(entries.map { it.second }.distinctBy { it.id }) },
                    )
                    PillButton(
                        text = "Clear history",
                        onClick = { store.clearHistory() },
                    )
                }
            }
        }

        if (entries.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().heightIn(min = 340.dp),
                contentAlignment = Alignment.Center,
            ) {
                EmptyState(
                    title = "No listening history yet",
                    description = "Tracks you play are recorded here with their timestamps.",
                )
            }
            return@Column
        }

        val today = LocalDate.now()
        val grouped = entries.groupBy { (entry, _) -> historyBucket(entry.playedAt, today) }
        val orderedLabels = listOf("Today", "Yesterday", "This week", "Older")
        val allTracks = entries.map { it.second }.distinctBy { it.id }
        orderedLabels.forEach { label ->
            val rows = grouped[label] ?: return@forEach
            Text(
                text = label,
                style = VeluneType.Subheading,
                color = VelunePalette.OnSurface,
                modifier = Modifier.padding(top = 24.dp, bottom = 10.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { (entry, track) ->
                    HistoryRow(
                        entry = entry,
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        playbackState = playbackState,
                        onPlay = { onPlayTrack(track, allTracks) },
                        onRemove = { store.removeHistoryEntry(entry.entryId) },
                    )
                }
            }
        }
    }
}

private fun historyBucket(playedAt: Long, today: LocalDate): String {
    val date = Instant.ofEpochMilli(playedAt).atZone(ZoneId.systemDefault()).toLocalDate()
    return when {
        date == today -> "Today"
        date == today.minusDays(1) -> "Yesterday"
        date >= today.minusDays(6) -> "This week"
        else -> "Older"
    }
}

@Composable
private fun HistoryRow(
    entry: HistoryEntry,
    track: DesktopTrack,
    isCurrent: Boolean,
    playbackState: PlaybackState,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
) {
    val time = remember(entry.playedAt) {
        Instant.ofEpochMilli(entry.playedAt).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH:mm"))
    }
    val played = if (entry.playedMs >= 1000) " · ${formatDuration(entry.playedMs)}" else ""
    val completed = if (entry.completed) " · completed" else ""
    TrackRow(
        track = track,
        isCurrent = isCurrent,
        playbackState = playbackState,
        onPlay = onPlay,
        caption = "$time$played$completed",
        trailing = {
            PillButton(text = "Remove", compact = true, onClick = onRemove)
        },
    )
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
