package com.nikhil.desktop.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/** Subtle hover scale factor. 1.03 = 3% grow on hover. */
val HoverScale = 1.03f

/**
 * Applies a subtle scale-up animation when hovered.
 *
 * The [interactionSource] drives the hover state. Returns a [Modifier] that should be
 * applied to the song item's root container. The scale changes between 1.0f and [HoverScale]
 * when the mouse enters/leaves the item.
 */
@Composable
fun Modifier.hoverScale(
    interactionSource: MutableInteractionSource,
    scale: Float = HoverScale,
): Modifier {
    val hovered by interactionSource.collectIsHoveredAsState()
    val animScale = if (hovered) scale else 1f
    return this.graphicsLayer { scaleX = animScale; scaleY = animScale }
}
