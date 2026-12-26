package com.nikhil.desktop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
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

/** Pill radii per plan §5 radius scale: small pills = 9999px (full pill), large = 500px, circle = 50%. */
val PillShape = RoundedCornerShape(1000.dp)
val LargePillShape = RoundedCornerShape(500.dp)
val CircleShape50 = CircleShape

/** Artwork container radius (localhost .track-card .art 10px) and card/panel radii. */
val ArtworkShape = RoundedCornerShape(VeluneRadius.row)
val CardShape = RoundedCornerShape(VeluneRadius.card)
val PanelShape = RoundedCornerShape(VeluneRadius.panel)
val RowShape = RoundedCornerShape(VeluneRadius.row)

/**
 * Visible focus ring (plan §5.2): 2dp Accent border applied on top of the surface.
 * Draw order: background first, ring second, content last.
 */
internal fun focusedRing(focused: Boolean, shape: RoundedCornerShape = PillShape): Modifier =
    if (focused) Modifier.border(VeluneSizing.focusRing, VelunePalette.Accent, shape) else Modifier

/**
 * Pill button (localhost .pill): volt #C7F36B primary (ink #0C0F0D), secondary --card
 * pill with --hover hover, disabled = volt at 35% (localhost .pill:disabled opacity .35).
 * 2px volt focus ring; uppercase 13px/800 label. Hover swaps color instantly — the
 * desktop app owns motion; CSS filter/transform transitions are not ported.
 */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    compact: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }
    val idleColor: Color = when {
        !enabled -> if (primary) VelunePalette.Accent.copy(alpha = 0.35f) else VelunePalette.SurfaceMid.copy(alpha = 0.5f)
        primary -> VelunePalette.Accent
        else -> VelunePalette.SurfaceMid
    }
    val hoverColor: Color = if (primary) VelunePalette.AccentHover else VelunePalette.SurfaceRaised
    val pressedColor: Color = if (primary) VelunePalette.AccentPressed else VelunePalette.SurfaceElev

    Box(
        modifier = modifier
            .background(
                color = when {
                    !enabled -> idleColor
                    pressed -> pressedColor
                    focused || hovered -> hoverColor
                    else -> idleColor
                },
                shape = PillShape,
            )
            .then(focusedRing(focused))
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
            .heightIn(min = if (compact) VeluneSizing.controlCompact else VeluneSizing.control)
            .padding(horizontal = if (compact) 12.dp else 18.dp, vertical = if (compact) 4.dp else VeluneSpacing.sm)
            .semantics { contentDescription = "Pill button: $text" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text.uppercase(),
            style = VeluneType.ButtonLabel,
            color = when {
                !enabled -> if (primary) VelunePalette.OnAccent.copy(alpha = 0.35f) else VelunePalette.TextSecondary.copy(alpha = 0.5f)
                primary -> VelunePalette.OnAccent
                else -> VelunePalette.OnSurface
            },
        )
    }
}
