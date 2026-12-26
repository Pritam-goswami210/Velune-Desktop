package com.nikhil.desktop.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/** Subtle hover scale factor for cards. 1.03 = 3% grow on hover. */
val HoverScale = 1.03f

/** Narrower scale for full-width rows so they never overlap the page padding. */
const val HoverScaleRow = 1.012f

/** Pressed state dips slightly below rest for tactile feedback. */
private const val PressScale = 0.985f

/**
 * Applies a smooth, subtle scale animation on hover and press.
 *
 * [interactionSource] must be wired to the hoverable/clickable root the modifier is applied to.
 * The scale is animated (not snapped) and needs no layout space, so neighbours never jump.
 */
@Composable
fun Modifier.hoverScale(
    interactionSource: MutableInteractionSource,
    scale: Float = HoverScale,
): Modifier {
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val target = when {
        pressed -> PressScale
        hovered -> scale
        else -> 1f
    }
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
        label = "hoverScale",
    )
    return this.graphicsLayer {
        scaleX = animated
        scaleY = animated
    }
}
