package com.nikhil.desktop.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Palette from the approved Volt design system (2026-10-24) — single source of truth
 * mirrored by desktop/web-preview/styles.css (:root tokens, v2).
 * Volt accent (#C7F36B) is functional-only: primary actions, selected states, playback indicators.
 */
object VelunePalette {
    val Background: Color = Color(0xFF0C0F0D)        // --bg: app background canvas
    val Surface: Color = Color(0xFF111512)           // --sidebar: sidebar / player bar surface
    val SurfaceMid: Color = Color(0xFF171B18)        // --card: cards, panels, search pill
    val SurfaceElev: Color = Color(0xFF1E241F)       // --card-elev: active nav / focused input surface
    val SurfaceRaised: Color = Color(0xFF2A302A)     // --hover: hover / selected surface
    val SurfaceAlt: Color = Color(0xFF171B18)        // Alternate card surface (same tier as cards)

    val OnSurface: Color = Color(0xFFF2F4EE)         // --text: primary text
    val TextSecondary: Color = Color(0xFFA6ADA4)     // --secondary: artists, metadata, secondary labels
    val TextTertiary: Color = Color(0xFF7D857B)      // --muted: de-emphasized labels, footnotes

    val Accent: Color = Color(0xFFC7F36B)            // --accent: volt — primary actions, selected states
    val AccentBorder: Color = Color(0xFFC7F36B)      // accent border variant
    /** Ink used on volt surfaces (contrast-safe instead of pure black). */
    val OnAccent: Color = Color(0xFF0C0F0D)          // --on-accent

    val Border: Color = Color(0xFF2A302A)            // --border: dividers, subtle separators
    val BorderSoft: Color = Color(0xFF1E241F)        // --border-soft: softer internal borders

    val Negative: Color = Color(0xFFFF7777)          // Error
    val Success: Color = Color(0xFFA6DB82)           // Confirmed actions
    val Warning: Color = Color(0xFFA6DB82)           // neutralized to Success tier (spec has no warning color)
    val Announcement: Color = Color(0xFF9A9F96)      // neutralized to Secondary tier (spec has no info color)

    /** Heavy dialog shadow at 50% opacity (reference §2 shadows). Spot color for elevated panels. */
    val ShadowDialog: Color = Color(0x80000000)
    /** Card shadow at 30% opacity (reference §2 shadows). */
    val ShadowCard: Color = Color(0x4D000000)
}

/** Spacing scale — base 8px; values from plan §4.3 (reference §5). */
object VeluneSpacing {
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 20.dp
    val xxl: Dp = 24.dp
    val xxxl: Dp = 32.dp
}
