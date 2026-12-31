package com.nikhil.desktop.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import com.nikhil.desktop.ui.theme.VelunePalette

/**
 * Neutral charcoal artwork placeholder painted only after artwork loading fails (or when a
 * track has no artwork URL). Loading states use the shimmer skeleton in [TrackArtwork].
 * The old per-key HSL gradient shell was retired in Phase 5: real artwork is the only
 * source of colour on cards and heroes.
 */
fun Modifier.artworkFallback(): Modifier = this.drawBehind {
    drawRect(
        Brush.verticalGradient(
            listOf(VelunePalette.SkeletonFallback, VelunePalette.SkeletonFallbackDeep),
        ),
    )
    // Restrained top-end sheen, far below the retired HSL gradient's contrast.
    drawRect(
        Brush.radialGradient(
            0f to VelunePalette.SkeletonHighlight.copy(alpha = 0.35f),
            1f to VelunePalette.SkeletonFallback.copy(alpha = 0f),
            center = Offset(size.width * 0.75f, size.height * 0.08f),
            radius = (size.width + size.height) * 0.55f,
        ),
    )
}
