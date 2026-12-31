package com.nikhil.desktop.ui.navigation

/**
 * Sidebar destinations mirroring the verified Android app screen set
 * (plan §3.2; sourced from the ui/screens route map in the Android project).
 * M1 implements Home / Library / Settings screens; the rest are empty states.
 * NOTE: the Kotlin phrase "slash-star" must never appear here: block
 * comments NEST in Kotlin, so a stray "slash-star" inside text would open
 * a second comment level until end of file ("Unclosed comment" at EOF).
 */
sealed class DesktopDestination(
    val id: String,
    val label: String,
) {
    data object Home : DesktopDestination("home", "Home")
    data object Explore : DesktopDestination("explore", "Explore")
    data object Library : DesktopDestination("library", "Library")
    data object Playlists : DesktopDestination("playlists", "Playlists")
    data object History : DesktopDestination("history", "History")
    data object Stats : DesktopDestination("stats", "Stats")
    data object Settings : DesktopDestination("settings", "Settings")
    data object NowPlaying : DesktopDestination("nowplaying", "Now Playing")
    data object Queue : DesktopDestination("queue", "Queue")
    data object Lyrics : DesktopDestination("lyrics", "Lyrics")
    data object GitHubHub : DesktopDestination("github", "GitHub")
}

val mainDestinations: List<DesktopDestination> = listOf(
    DesktopDestination.Home,
    DesktopDestination.Explore,
    DesktopDestination.Library,
    DesktopDestination.Playlists,
    DesktopDestination.History,
    DesktopDestination.Stats,
    DesktopDestination.Settings,
)

/** Destinations reachable from the now-playing bar / expanded player (overlays). */
val overlayDestinations: List<DesktopDestination> = listOf(
    DesktopDestination.NowPlaying,
    DesktopDestination.Queue,
    DesktopDestination.Lyrics,
    DesktopDestination.GitHubHub,
)
