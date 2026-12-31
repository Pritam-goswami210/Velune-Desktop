package com.nikhil.desktop.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneRadius
import com.nikhil.desktop.ui.theme.VeluneSizing
import com.nikhil.desktop.ui.theme.VeluneSpacing
import com.nikhil.desktop.ui.theme.VeluneType

/**
 * Icon-only button with hover background, pressed feedback, focus ring, tooltip and
 * accessible content description.
 *
 * Use this for all icon-only buttons (Close, Queue, Share, etc.) so they have consistent
 * sizing, stroke weight, hover state, and tooltips.
 *
 * @param icon A @Composable drawing function that takes a Color and draws the icon.
 * @param label Accessible label announced by screen readers; also shown as the tooltip.
 * @param onClick Click handler.
 * @param iconColor Color of the icon (defaults to TextSecondary, Accent on hover).
 * @param size Button size (defaults to 38dp to match transport buttons).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IconButton(
    icon: @Composable (Color) -> Unit,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    iconColor: Color = VelunePalette.TextSecondary,
    size: androidx.compose.ui.unit.Dp = VeluneSizing.iconButton,
    /** Selected/toggled state (shuffle on, repeat on, active sleep timer) — Volt icon. */
    active: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }
    val tint = when {
        !enabled -> VelunePalette.TextSecondary.copy(alpha = 0.35f)
        active -> if (hovered || pressed) VelunePalette.AccentHover else VelunePalette.Accent
        hovered || pressed -> VelunePalette.OnSurface
        else -> iconColor
    }

    TooltipArea(
        tooltip = {
            val tooltipShape = RoundedCornerShape(VeluneRadius.tooltip)
            Box(
                modifier = Modifier
                    .background(VelunePalette.SurfaceMid, tooltipShape)
                    .border(VeluneSizing.border, VelunePalette.BorderSoft, tooltipShape)
                    .padding(horizontal = VeluneSpacing.sm, vertical = VeluneSpacing.xs),
            ) {
                Text(text = label, style = VeluneType.Small, color = VelunePalette.OnSurface)
            }
        },
        delayMillis = 600,
    ) {
        Box(
            modifier = modifier
                .size(size)
                .alpha(if (pressed) 0.75f else 1f)
                .background(
                    when {
                        !enabled -> Color.Transparent
                        pressed -> VelunePalette.SurfaceElev
                        hovered -> VelunePalette.SurfaceRaised
                        else -> Color.Transparent
                    },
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
}
