package com.nikhil.desktop.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

/**
 * Dark-only theme (plan §5.3 — the reference mandates dark immersion; light surfaces are
 * explicitly forbidden by the reference's Do's/Don'ts).
 */
@Composable
fun VeluneDesktopTheme(
    forceDark: Boolean = true,
    content: @Composable () -> Unit,
) {
    // Dark-only system: system positioning ignored; 5.3 deviation recorded in the design plan.
    if (!forceDark && !isSystemInDarkTheme()) {
        // Fallback safety net — never used with default args, keeps MaterialTheme contract.
        MaterialTheme(content = content)
        return
    }
    MaterialTheme(
        colorScheme = veluneColorScheme(),
        typography = veluneTypography(),
        content = content,
    )
}

private fun veluneColorScheme() = darkColorScheme(
    background = VelunePalette.Background,
    onBackground = VelunePalette.OnSurface,
    surface = VelunePalette.Surface,
    onSurface = VelunePalette.OnSurface,
    surfaceVariant = VelunePalette.SurfaceMid,
    onSurfaceVariant = VelunePalette.TextSecondary,
    surfaceContainerLowest = VelunePalette.Background,
    surfaceContainerLow = VelunePalette.Surface,
    surfaceContainer = VelunePalette.SurfaceMid,
    surfaceContainerHigh = VelunePalette.SurfaceRaised,
    surfaceContainerHighest = VelunePalette.SurfaceRaised,
    surfaceTint = VelunePalette.SurfaceRaised,
    primary = VelunePalette.Accent,
    onPrimary = VelunePalette.OnAccent,
    primaryContainer = VelunePalette.Accent,
    onPrimaryContainer = VelunePalette.OnAccent,
    secondary = VelunePalette.TextSecondary,
    onSecondary = VelunePalette.OnAccent,
    secondaryContainer = VelunePalette.SurfaceElev,
    onSecondaryContainer = VelunePalette.OnSurface,
    tertiary = VelunePalette.TextSecondary,
    onTertiary = VelunePalette.OnAccent,
    inverseSurface = VelunePalette.OnSurface,
    inverseOnSurface = VelunePalette.Background,
    outline = VelunePalette.BorderSoft,
    outlineVariant = VelunePalette.Border,
    error = VelunePalette.Negative,
    onError = VelunePalette.OnAccent,
    scrim = VelunePalette.Scrim,
)

private fun veluneTypography() = Typography(
    headlineSmall = VeluneType.ScreenTitle,
    titleLarge = VeluneType.Heading,
    bodyLarge = VeluneType.Body,
    bodyMedium = VeluneType.Caption,
    labelLarge = VeluneType.ButtonLabel,
    labelMedium = VeluneType.SmallBold,
    labelSmall = VeluneType.Micro,
)
