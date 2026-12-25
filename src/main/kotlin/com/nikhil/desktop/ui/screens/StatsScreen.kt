package com.nikhil.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.storage.VeluneStore
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneType
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Listening statistics computed from the persisted history: totals, top tracks/artists
 * and a 14-day play-count chart. Honest empty state until the first play is recorded.
 */
@Composable
fun StatsScreen(
    store: VeluneStore,
    modifier: Modifier = Modifier,
) {
    val data by store.data.collectAsState()
    val stats = remember(data.history, data.tracks) { store.listeningStats() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 24.dp),
    ) {
        Text(text = "Stats", style = VeluneType.ScreenTitle, color = VelunePalette.OnSurface)

        if (stats.totalPlays == 0) {
            Box(
                modifier = Modifier.fillMaxWidth().heightIn(min = 340.dp),
                contentAlignment = Alignment.Center,
            ) {
                EmptyState(
                    title = "No statistics yet",
                    description = "Listening statistics accumulate from your first play onward.",
                )
            }
            return@Column
        }

        Column(modifier = Modifier.padding(top = 18.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("Total plays", stats.totalPlays.toString(), Modifier.weight(1f))
                StatTile("Unique tracks", stats.uniqueTracks.toString(), Modifier.weight(1f))
                StatTile("Listening time", formatMillis(stats.totalListeningMs), Modifier.weight(1f))
            }
        }

        Text(
            text = "Last 14 days",
            style = VeluneType.Subheading,
            color = VelunePalette.OnSurface,
            modifier = Modifier.padding(top = 28.dp, bottom = 12.dp),
        )
        ActivityChart(stats.last14Days.map { it.plays })

        Text(
            text = "Top tracks",
            style = VeluneType.Subheading,
            color = VelunePalette.OnSurface,
            modifier = Modifier.padding(top = 28.dp, bottom = 10.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            stats.topTracks.take(10).forEachIndexed { index, stat ->
                StatRow(
                    lead = "${index + 1}",
                    title = stat.track.title,
                    subtitle = stat.track.artistDisplay.ifBlank { "Unknown artist" },
                    value = "${stat.plays} ${if (stat.plays == 1) "play" else "plays"} · ${formatMillis(stat.listeningMs)}",
                )
            }
        }

        Text(
            text = "Top artists",
            style = VeluneType.Subheading,
            color = VelunePalette.OnSurface,
            modifier = Modifier.padding(top = 28.dp, bottom = 10.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            stats.topArtists.take(10).forEachIndexed { index, stat ->
                StatRow(
                    lead = "${index + 1}",
                    title = stat.name,
                    subtitle = "Artist",
                    value = "${stat.plays} ${if (stat.plays == 1) "play" else "plays"} · ${formatMillis(stat.listeningMs)}",
                )
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(VelunePalette.SurfaceMid, RoundedCornerShape(10.dp))
            .border(1.dp, VelunePalette.BorderSoft, RoundedCornerShape(10.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(text = label.uppercase(), style = VeluneType.Badge, color = VelunePalette.TextTertiary)
        Text(
            text = value,
            style = VeluneType.Heading,
            color = VelunePalette.OnSurface,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun ActivityChart(playsPerDay: List<Int>) {
    val max = playsPerDay.maxOrNull()?.coerceAtLeast(1) ?: 1
    val labels = remember(playsPerDay.size) {
        val today = java.time.LocalDate.now()
        (playsPerDay.size - 1 downTo 0).map { offset ->
            today.minusDays(offset.toLong()).format(DateTimeFormatter.ofPattern("d", Locale.US))
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(VelunePalette.SurfaceMid, RoundedCornerShape(10.dp))
            .border(1.dp, VelunePalette.BorderSoft, RoundedCornerShape(10.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        playsPerDay.forEachIndexed { index, plays ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier.height(84.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    val heightDp = if (plays == 0) 3.dp else (84f * plays / max).dp.coerceAtLeast(6.dp)
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(heightDp)
                            .background(
                                color = if (plays == 0) VelunePalette.Border else VelunePalette.Accent,
                                shape = RoundedCornerShape(3.dp),
                            ),
                    )
                }
                Text(
                    text = labels.getOrElse(index) { "" },
                    style = VeluneType.Timestamp,
                    color = VelunePalette.TextTertiary,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun StatRow(lead: String, title: String, subtitle: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(VelunePalette.SurfaceMid, RoundedCornerShape(10.dp))
            .border(1.dp, VelunePalette.BorderSoft, RoundedCornerShape(10.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = lead,
            style = VeluneType.Timestamp,
            color = VelunePalette.TextTertiary,
            modifier = Modifier.width(28.dp),
        )
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = VeluneType.BodyBold,
                color = VelunePalette.OnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = VeluneType.Small,
                color = VelunePalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(text = value, style = VeluneType.Small, color = VelunePalette.TextTertiary)
    }
}

private fun formatMillis(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return when {
        hours > 0 -> "${hours}h ${minutes}m"
        minutes > 0 -> "${minutes}m ${seconds}s"
        else -> "${seconds}s"
    }
}
