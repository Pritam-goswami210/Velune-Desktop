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
    /** Hover lift on volt surfaces (localhost filter brightness(1.06) equivalent). */
    val AccentHover: Color = Color(0xFFD3FF71)
    /** Pressed state on volt surfaces — drops darker than idle for tactile feedback. */
    val AccentPressed: Color = Color(0xFFB4DF5C)
    /** Ink used on volt surfaces (contrast-safe instead of pure black). */
    val OnAccent: Color = Color(0xFF0C0F0D)          // --on-accent
    /** 85% canvas scrim behind transient overlays. */
    val Scrim: Color = Color(0xD90C0F0D)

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

    /** Neutral charcoal skeleton base / highlight (low-contrast shimmer). */
    val SkeletonBase: Color = Color(0xFF1D221E)
    val SkeletonHighlight: Color = Color(0xFF272D28)
    /** Neutral artwork placeholder shown after artwork loading fails. */
    val SkeletonFallback: Color = Color(0xFF181D19)
    val SkeletonFallbackDeep: Color = Color(0xFF121613)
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

/** Corner radius scale. Existing shared shapes in components/PillButton.kt derive from these. */
object VeluneRadius {
    val chip: Dp = 4.dp         // kbd hint chips
    val tooltip: Dp = 6.dp      // tooltip surface
    val card: Dp = 8.dp         // compact cards, inputs (CardShape)
    val row: Dp = 10.dp         // track rows, artwork, nav items
    val panel: Dp = 12.dp       // panels (PanelShape)
    val bar: Dp = 18.dp         // now-playing bar pill container
    val panelLarge: Dp = 20.dp  // empty-state tile, large overlays
}

/** Control sizing and stroke rules shared across components. */
object VeluneSizing {
    val border: Dp = 1.dp
    val focusRing: Dp = 2.dp
    val controlCompact: Dp = 26.dp
    val control: Dp = 36.dp
    val iconButton: Dp = 38.dp
    val searchHeight: Dp = 44.dp
    val trackArtwork: Dp = 42.dp
}

/** Elevation levels in dp paired with VelunePalette.ShadowCard / ShadowDialog. */
object VeluneElevation {
    val card: Dp = 10.dp
}
