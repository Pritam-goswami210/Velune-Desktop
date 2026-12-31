package com.nikhil.desktop.ui.screens

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NowPlayingLayoutTest {
    @Test
    fun wideLayoutStartsAtBreakpoint() {
        assertFalse(isWideNowPlaying(999.dp))
        assertTrue(isWideNowPlaying(1000.dp))
        assertTrue(isWideNowPlaying(1920.dp))
    }

    @Test
    fun artworkSizeStaysUsableAcrossWindowSizes() {
        // Compact min window (900x620 window -> ~490dp of overlay height).
        assertEquals(168.dp, nowPlayingArtworkSize(900.dp, 490.dp))
        // Default 1200x800 window and maximized desktop both cap at 440dp.
        assertEquals(440.dp, nowPlayingArtworkSize(1200.dp, 670.dp))
        assertEquals(440.dp, nowPlayingArtworkSize(1920.dp, 1000.dp))
        // Short wide window shrinks instead of overflowing the viewport.
        assertEquals(380.dp, nowPlayingArtworkSize(1200.dp, 490.dp))
        assertTrue(nowPlayingArtworkSize(1200.dp, 490.dp) <= nowPlayingArtworkSize(1200.dp, 670.dp))
    }

    @Test
    fun tightHeightAppliesToShortWindowsOnly() {
        assertTrue(nowPlayingTightHeight(490.dp))
        assertFalse(nowPlayingTightHeight(670.dp))
    }
}
