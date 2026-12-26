package com.nikhil.desktop.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Contract tests for the V2 design tokens (docs/V2_DESIGN_SYSTEM.md). */
class DesignTokenTest {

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
    fun accentStaysVeluneVoltNotSpotifyGreen() {
        assertEquals(Color(0xFFC7F36B), VelunePalette.Accent)
        assertNotEquals(Color(0xFF1ED760), VelunePalette.Accent)
        assertNotEquals(VelunePalette.Accent, VelunePalette.AccentHover)
        assertNotEquals(VelunePalette.Accent, VelunePalette.AccentPressed)
        assertNotEquals(VelunePalette.AccentHover, VelunePalette.AccentPressed)
    }

    @Test
    fun interactiveStateColorsMeetWcagAa() {
        assertTrue(contrast(VelunePalette.OnAccent, VelunePalette.Accent) >= 4.5)
        assertTrue(contrast(VelunePalette.OnAccent, VelunePalette.AccentHover) >= 4.5)
        assertTrue(contrast(VelunePalette.OnAccent, VelunePalette.AccentPressed) >= 4.5)
        assertTrue(contrast(VelunePalette.OnSurface, VelunePalette.Background) >= 7.0)
        assertTrue(contrast(VelunePalette.OnSurface, VelunePalette.SurfaceMid) >= 7.0)
        assertTrue(contrast(VelunePalette.TextSecondary, VelunePalette.SurfaceMid) >= 4.5)
    }

    @Test
    fun radiiAndSpacingScaleAreMonotonic() {
        assertTrue(
            VeluneRadius.chip < VeluneRadius.tooltip && VeluneRadius.tooltip < VeluneRadius.card &&
                VeluneRadius.card < VeluneRadius.row && VeluneRadius.row < VeluneRadius.panel &&
                VeluneRadius.panel < VeluneRadius.bar && VeluneRadius.bar < VeluneRadius.panelLarge,
        )
        assertTrue(
            VeluneSpacing.xxs < VeluneSpacing.xs && VeluneSpacing.xs < VeluneSpacing.sm &&
                VeluneSpacing.sm < VeluneSpacing.md && VeluneSpacing.md < VeluneSpacing.lg &&
                VeluneSpacing.lg < VeluneSpacing.xl && VeluneSpacing.xl < VeluneSpacing.xxl &&
                VeluneSpacing.xxl < VeluneSpacing.xxxl,
        )
        assertTrue(
            VeluneSizing.controlCompact < VeluneSizing.control &&
                VeluneSizing.control < VeluneSizing.iconButton &&
                VeluneSizing.iconButton < VeluneSizing.searchHeight,
        )
        assertTrue(VeluneSizing.focusRing >= 2.dp && VeluneElevation.card > 0.dp)
    }

    @Test
    fun typeScaleRolesKeepHierarchy() {
        assertTrue(VeluneType.ScreenTitle.fontSize.value > VeluneType.Heading.fontSize.value)
        assertTrue(VeluneType.Heading.fontSize.value > VeluneType.Subheading.fontSize.value)
        assertTrue(VeluneType.Subheading.fontSize.value > VeluneType.Body.fontSize.value)
        assertTrue(VeluneType.Body.fontSize.value > VeluneType.Small.fontSize.value)
        assertTrue(VeluneType.Small.fontSize.value > VeluneType.Micro.fontSize.value)
        assertNotEquals(VeluneType.Default, VeluneType.Mono)
        assertEquals(VeluneType.Mono, VeluneType.Timestamp.fontFamily)
    }
}
