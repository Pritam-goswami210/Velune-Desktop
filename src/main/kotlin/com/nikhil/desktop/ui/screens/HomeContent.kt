package com.nikhil.desktop.ui.screens

import com.nikhil.desktop.model.DesktopTrack
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pure Home layout decision: fresh users get the welcome/search hierarchy, returning users
 * get real history/library sections. Queues always use the full list, never the truncated shelf.
 * "Listen again" ranks unique history tracks by real play count, then recency; each list is
 * de-duplicated by track id.
 */
data class HomeContent(
    val isFresh: Boolean,
    val listenAgain: List<DesktopTrack>,
    val savedSongs: List<DesktopTrack>,
    val recentQueue: List<DesktopTrack>,
    val savedQueue: List<DesktopTrack>,
)

fun buildHomeContent(
    recent: List<DesktopTrack>,
    saved: List<DesktopTrack>,
    playCounts: Map<String, Int> = emptyMap(),
): HomeContent {
    val uniqueRecent = recent.distinctBy { it.id }
    val uniqueSaved = saved.distinctBy { it.id }
    val listenAgain = uniqueRecent.withIndex()
        .sortedWith(
            compareByDescending<IndexedValue<DesktopTrack>> { playCounts[it.value.id] ?: 1 }
                .thenBy { it.index },
        )
        .map { it.value }
        .take(12)
    return HomeContent(
        isFresh = uniqueRecent.isEmpty() && uniqueSaved.isEmpty(),
        listenAgain = listenAgain,
        savedSongs = uniqueSaved.take(8),
        recentQueue = uniqueRecent,
        savedQueue = uniqueSaved,
    )
}

/** Short human label for a real playback timestamp: "just now", "5 min ago", "2 h ago", "Yesterday", date. */
fun relativePlayedLabel(playedAt: Long, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): String {
    val diff = (now - playedAt).coerceAtLeast(0L)
    val minutes = diff / 60_000L
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes min ago"
        minutes < 24 * 60 -> "${minutes / 60} h ago"
        else -> {
            val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            val day = Instant.ofEpochMilli(playedAt).atZone(zone).toLocalDate()
            when {
                day == today.minusDays(1) -> "Yesterday"
                else -> day.format(DateTimeFormatter.ofPattern("d MMM", Locale.US))
            }
        }
    }
}
