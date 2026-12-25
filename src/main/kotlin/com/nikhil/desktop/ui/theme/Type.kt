package com.nikhil.desktop.ui.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Type scale from the approved Volt design system (2026-10-24).
 *
 * Family note: Manrope (UI) and JetBrains Mono (timestamps/kbd) are bundled under
 * src/main/resources/fonts and loaded from the classpath — the same binaries the
 * localhost preview serves, so letterforms match the visual source exactly.
 */
@OptIn(ExperimentalTextApi::class)
object VeluneType {
    val Default: FontFamily = FontFamily("fonts/Manrope.ttf")
    val Mono: FontFamily = FontFamily("fonts/JetBrainsMono.ttf")

    /** Page heading — 31sp, 700, -0.3 tracking (localhost .screen-title) */
    val ScreenTitle = TextStyle(
        fontFamily = Default, fontSize = 31.sp, fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    )

    /** Section heading — 21sp, 700 (localhost .settings-section h2 / .heading) */
    val Heading = TextStyle(
        fontFamily = Default, fontSize = 21.sp, fontWeight = FontWeight.Bold,
    )

    /** Sub-section heading — 18sp, 700 (localhost .section-heading .label / .empty-state h3) */
    val Subheading = TextStyle(
        fontFamily = Default, fontSize = 18.sp, fontWeight = FontWeight.Bold,
    )

    /** Body and navigation — 14px, weight 500 */
    val Body = TextStyle(fontFamily = Default, fontSize = 14.sp, fontWeight = FontWeight.Medium)

    /** Emphasized body label — 14px, 700 */
    val BodyBold = TextStyle(fontFamily = Default, fontSize = 14.sp, fontWeight = FontWeight.Bold)

    /** Track title — 14px, 700 (localhost .track-title) */
    val TrackTitle = TextStyle(fontFamily = Default, fontSize = 14.sp, fontWeight = FontWeight.Bold)

    /** Button label — 13px, 800, 1.2 tracking, uppercase voice (applied by PillButton) */
    val ButtonLabel = TextStyle(
        fontFamily = Default, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp,
    )

    /** Nav link — active 14px/700, inactive 14px/600 (localhost .nav-item) */
    val NavActive = TextStyle(fontFamily = Default, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    val NavInactive = TextStyle(fontFamily = Default, fontSize = 14.sp, fontWeight = FontWeight(600))

    /** Metadata — 14px regular (localhost body / settings value / empty description) */
    val Caption = TextStyle(fontFamily = Default, fontSize = 14.sp, fontWeight = FontWeight.Normal)
    val CaptionBold = TextStyle(fontFamily = Default, fontSize = 14.sp, fontWeight = FontWeight(600))

    /** Counts/tags — 12px */
    val SmallBold = TextStyle(fontFamily = Default, fontSize = 12.sp, fontWeight = FontWeight(600))
    val Small = TextStyle(fontFamily = Default, fontSize = 12.sp, fontWeight = FontWeight.Normal)

    /** Tab label — 13px, 600 (localhost .tab) */
    val Tab = TextStyle(fontFamily = Default, fontSize = 13.sp, fontWeight = FontWeight(600))

    /** Badge/eyebrow — 11px, 600, 2.2 tracking, uppercase (localhost .eyebrow) */
    val Badge = TextStyle(fontFamily = Default, fontSize = 11.sp, fontWeight = FontWeight(600), letterSpacing = 2.2.sp)

    /** Micro/footnotes — 11px */
    val Micro = TextStyle(fontFamily = Default, fontSize = 11.sp, fontWeight = FontWeight.Normal)

    /** Player timestamps — 11px JetBrains Mono (localhost .timestamp / .kbd) */
    val Timestamp = TextStyle(fontFamily = Mono, fontSize = 11.sp, fontWeight = FontWeight.Normal)
}
