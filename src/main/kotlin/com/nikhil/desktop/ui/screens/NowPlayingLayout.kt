package com.nikhil.desktop.ui.screens

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Window widths at or above this use the two-column desktop stage. */
internal val NowPlayingWideBreakpoint: Dp = 1000.dp

internal fun isWideNowPlaying(windowWidth: Dp): Boolean = windowWidth >= NowPlayingWideBreakpoint

/** Height below which the stage uses tighter vertical gaps so controls stay visible. */
internal fun nowPlayingTightHeight(windowHeight: Dp): Boolean = windowHeight < 560.dp

/**
 * Square artwork edge for the expanded player, bounded by both axes:
 * two-column stage 220–440dp, single-column compact 168–240dp.
 */
internal fun nowPlayingArtworkSize(windowWidth: Dp, windowHeight: Dp): Dp {
    if (!isWideNowPlaying(windowWidth)) {
        val byHeight = (windowHeight * 0.34f).coerceIn(168.dp, 240.dp)
        val byWidth = (windowWidth - 96.dp).coerceAtLeast(140.dp)
        return minOf(byHeight, byWidth)
    }
    val byHeight = (windowHeight - 110.dp).coerceIn(220.dp, 440.dp)
    val byWidth = (windowWidth - 480.dp).coerceIn(220.dp, 440.dp)
    return minOf(byHeight, byWidth)
}
