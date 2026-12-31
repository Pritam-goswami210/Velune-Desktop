package com.nikhil.desktop.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.ui.layout.SidebarMode
import com.nikhil.desktop.ui.layout.contentGridColumns
import com.nikhil.desktop.ui.layout.sidebarModeFor
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneSizing
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Contract tests for the Phase 5 skeleton system and artwork loading phases. */
class SkeletonTest {

    private fun channel(c: Float): Double {
        val d = c.toDouble()
        return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(c: Color): Double =
        0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)

    private fun contrast(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    @Test
    fun skeletonDimensionsMatchRealContent() {
        assertEquals(156.dp, SkeletonSpec.shelfTrackCardWidth)
        assertEquals(136.dp, SkeletonSpec.shelfArtistCardWidth)
        assertEquals(VeluneSizing.trackArtwork, SkeletonSpec.rowArtwork)
        assertEquals(20.dp, SkeletonSpec.gridGap)
        assertEquals(16.dp, SkeletonSpec.shelfGap)
    }

    @Test
    fun shimmerBandStartsOffLeftAndEndsOffRight() {
        val width = 200f
        val band = width * SkeletonSpec.shimmerBandFraction
        assertEquals(-band, shimmerBandStart(width, 0f, SkeletonSpec.shimmerBandFraction))
        assertEquals(width, shimmerBandStart(width, 1f, SkeletonSpec.shimmerBandFraction))
        val quarter = shimmerBandStart(width, 0.25f, SkeletonSpec.shimmerBandFraction)
        val half = shimmerBandStart(width, 0.5f, SkeletonSpec.shimmerBandFraction)
        val threeQuarter = shimmerBandStart(width, 0.75f, SkeletonSpec.shimmerBandFraction)
        assertTrue(quarter < half && half < threeQuarter)
        // Progress outside [0, 1] is clamped rather than drawing a runaway band.
        assertEquals(-band, shimmerBandStart(width, -1f, SkeletonSpec.shimmerBandFraction))
        assertEquals(width, shimmerBandStart(width, 2f, SkeletonSpec.shimmerBandFraction))
    }

    @Test
    fun skeletonRowsRoundUpAndHandleEmptyInputs() {
        assertEquals(0, SkeletonSpec.gridRows(0, 4))
        assertEquals(0, SkeletonSpec.gridRows(4, 0))
        assertEquals(1, SkeletonSpec.gridRows(1, 4))
        assertEquals(1, SkeletonSpec.gridRows(4, 4))
        assertEquals(2, SkeletonSpec.gridRows(5, 4))
        assertEquals(3, SkeletonSpec.gridRows(9, 4))
    }

    @Test
    fun skeletonPaletteIsNeutralLowContrastAndNotVolt() {
        val base = VelunePalette.SkeletonBase
        val highlight = VelunePalette.SkeletonHighlight
        assertTrue(kotlin.math.abs(base.red - base.blue) < 0.04f, "skeleton must stay neutral grey/charcoal")
        assertTrue(kotlin.math.abs(highlight.green - highlight.blue) < 0.04f, "highlight must stay neutral")
        val ratio = contrast(base, highlight)
        assertTrue(ratio in 1.0..1.25, "shimmer contrast should be subtle, was $ratio")
        assertEquals(listOf(VelunePalette.SkeletonBase, VelunePalette.SkeletonHighlight), listOf(base, highlight))
        assertTrue(base != VelunePalette.Accent && highlight != VelunePalette.Accent)
        val fallbackRatio = contrast(VelunePalette.SkeletonFallback, VelunePalette.SkeletonFallbackDeep)
        assertTrue(fallbackRatio < 1.35, "artwork fallback must not reintroduce a loud gradient ($fallbackRatio)")
    }

    @Test
    fun contentGridColumnsMatchesHomeGridsAfterSidebar() {
        assertTrue(contentGridColumns(900.dp) < contentGridColumns(1200.dp))
        assertTrue(contentGridColumns(1200.dp) < contentGridColumns(1920.dp))
        // 900dp: full sidebar 260 + 48 padding leaves 592dp -> 3 columns.
        assertEquals(3, contentGridColumns(900.dp))
        // 1200dp: 1200 - 260 - 48 = 892dp -> 4 columns.
        assertEquals(4, contentGridColumns(1200.dp))
        // 1920dp: 1920 - 260 - 48 = 1612dp -> 7 columns.
        assertEquals(7, contentGridColumns(1920.dp))
        assertEquals(SidebarMode.Full, sidebarModeFor(900.dp))
        assertFalse(contentGridColumns(320.dp) <= 0)
    }

    @Test
    fun artworkPhaseStartsLoadingOnlyForUsableUrls() {
        assertEquals(ArtworkPhase.Loading, initialArtworkPhase("https://lh3.googleusercontent.com/abc", null))
        assertEquals(ArtworkPhase.Loading, initialArtworkPhase(null, "vid123"))
        assertEquals(ArtworkPhase.Failed, initialArtworkPhase(null, null))
        assertEquals(ArtworkPhase.Failed, initialArtworkPhase("   ", ""))
        assertEquals(ArtworkPhase.Failed, initialArtworkPhase("file:///etc/passwd", null))
        assertEquals(ArtworkPhase.Failed, artworkPhaseAfterLoad(null))
        assertEquals(ArtworkPhase.Loaded, artworkPhaseAfterLoad(ImageBitmap(2, 2)))
    }
}
