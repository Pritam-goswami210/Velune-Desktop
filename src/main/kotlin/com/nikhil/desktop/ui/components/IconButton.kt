package com.nikhil.desktop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.ui.components.focusedRing
import com.nikhil.desktop.ui.theme.VelunePalette

/**
 * Icon-only button with hover background, focus ring, and accessible content description.
 *
 * Use this for all icon-only buttons (Close, Queue, Share, etc.) so they have consistent
 * sizing, stroke weight, hover state, and tooltips.
 *
 * @param icon A @Composable drawing function that takes a Color and draws the icon.
 * @param label Accessible label announced by screen readers.
 * @param onClick Click handler.
 * @param iconColor Color of the icon (defaults to TextSecondary, Accent on hover).
 * @param size Button size (defaults to 38dp to match transport buttons).
 */
@Composable
fun IconButton(
    icon: @Composable (Color) -> Unit,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    iconColor: Color = VelunePalette.TextSecondary,
    size: androidx.compose.ui.unit.Dp = 38.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }
    val tint = if (hovered) VelunePalette.OnSurface else (if (enabled) iconColor else VelunePalette.TextSecondary.copy(alpha = 0.35f))

    Box(
        modifier = modifier
            .size(size)
            .background(
                if (!enabled) Color.Transparent
                else if (hovered) VelunePalette.SurfaceRaised
                else Color.Transparent,
                CircleShape,
            )
            .then(focusedRing(focused, CircleShape))
            .focusable(interactionSource = interactionSource)
            .onFocusChanged { focused = it.isFocused }
            .then(
                if (enabled) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        icon(tint)
    }
}
