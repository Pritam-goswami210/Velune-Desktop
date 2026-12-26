package com.nikhil.desktop.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneRadius
import com.nikhil.desktop.ui.theme.VeluneSizing
import com.nikhil.desktop.ui.theme.VeluneType

/**
 * Search pill (localhost .search-pill): 44dp full-pill, --card bg, hover lifts to
 * --card-elev, focus shows a volt border. Ctrl+K focuses (plan §5.2).
 * Pressing Enter invokes [onSearchSubmitted].
 */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onFocused: (Boolean) -> Unit = {},
    onSearchSubmitted: () -> Unit = {},
    onClear: () -> Unit = {},
    placeholder: String = "Search",
) {
    var focused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val showPlaceholder = value.isEmpty()

    Row(
        modifier = modifier
            .height(VeluneSizing.searchHeight)
            .background(
                color = when {
                    focused || hovered -> VelunePalette.SurfaceElev
                    else -> VelunePalette.SurfaceMid
                },
                shape = PillShape,
            )
            .then(
                if (focused) Modifier.border(VeluneSizing.focusRing, VelunePalette.Accent, PillShape)
                else if (hovered) Modifier.border(VeluneSizing.border, VelunePalette.Border, PillShape)
                else Modifier,
            )
            .hoverable(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null) {
                focusRequester?.requestFocus()
            }
            .padding(start = 20.dp, end = 14.dp)
            .semantics { contentDescription = "Search. Press Control and K to focus." },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MagnifierGlyph()
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp, end = 4.dp),
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = VeluneType.Caption.copy(
                    fontWeight = FontWeight(600),
                    color = VelunePalette.OnSurface,
                ),
                cursorBrush = SolidColor(VelunePalette.OnSurface),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown && event.key == Key.Enter) {
                            onSearchSubmitted()
                            true
                        } else if (event.type == KeyEventType.KeyDown && event.key == Key.Escape && value.isNotEmpty()) {
                            onClear()
                            true
                        } else {
                            false
                        }
                    }
                    .onFocusChanged {
                        focused = it.isFocused
                        onFocused(it.isFocused)
                    },
            )
            if (showPlaceholder) {
                Text(
                    text = placeholder,
                    style = VeluneType.Caption.copy(color = VelunePalette.TextTertiary),
                )
            }
        }
        if (value.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clickable(interactionSource = interactionSource, indication = null, onClick = onClear)
                    .semantics { contentDescription = "Clear search" },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "×",
                    style = VeluneType.CaptionBold.copy(fontSize = 18.sp),
                    color = VelunePalette.TextSecondary,
                )
            }
        } else if (!focused) {
            // Localhost .kbd — JetBrains Mono 10px chip (Timestamp is the mono style)
            Text(
                text = "Ctrl+K",
                style = VeluneType.Timestamp.copy(fontSize = 10.sp, color = VelunePalette.TextTertiary),
                modifier = Modifier
                    .padding(horizontal = 6.dp, vertical = 1.dp)
                    .background(VelunePalette.Background, RoundedCornerShape(VeluneRadius.chip))
                    .border(VeluneSizing.border, VelunePalette.Border, RoundedCornerShape(VeluneRadius.chip)),
            )
        }
    }
}

/** Minimal magnifier glyph drawn with strokes (localhost .search-glyph, 16dp). */
@Composable
private fun MagnifierGlyph() {
    Canvas(modifier = Modifier.size(16.dp)) {
        val r = 5.dp.toPx()
        drawCircle(
            color = VelunePalette.TextTertiary,
            radius = r,
            style = Stroke(width = 2.dp.toPx()),
        )
        drawLine(
            color = VelunePalette.TextTertiary,
            start = center.copy(x = center.x + r * 0.72f, y = center.y + r * 0.72f),
            end = center.copy(x = center.x + r * 1.5f, y = center.y + r * 1.5f),
            strokeWidth = 2.dp.toPx(),
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
    }
}
