package com.nikhil.desktop.ui.layout

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Columns for Home discovery grids based on the width available to the Home content area
 * (window width minus sidebar, minus Home's own 24dp side padding). Window-based
 * [columnsFor] overestimates at the 900–1200dp range where the full sidebar takes 260dp.
 */
fun homeGridColumns(availableWidth: Dp): Int = when {
    availableWidth < 380.dp -> 1
    availableWidth < 560.dp -> 2
    availableWidth < 760.dp -> 3
    availableWidth < 1020.dp -> 4
    availableWidth < 1280.dp -> 5
    availableWidth < 1560.dp -> 6
    else -> 7
}

/** Grid columns for a screen with 24dp side padding, accounting for the visible sidebar. */
fun contentGridColumns(windowWidth: Dp): Int {
    val sidebar = when (sidebarModeFor(windowWidth)) {
        SidebarMode.Full -> 260.dp
        SidebarMode.Rail -> 72.dp
        SidebarMode.Hidden -> 0.dp
    }
    return homeGridColumns((windowWidth - sidebar - 48.dp).coerceAtLeast(0.dp))
}

/** Time-of-day greeting for the returning-user Home header (5–11 morning, 12–16 afternoon, else evening). */
fun homeGreeting(hour: Int): String = when (hour) {
    in 5..11 -> "Good morning."
    in 12..16 -> "Good afternoon."
    else -> "Good evening."
}
