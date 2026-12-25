package com.nikhil.desktop.ui.navigation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import com.nikhil.desktop.ui.components.AnimatedLogoPlaceholder
import com.nikhil.desktop.ui.components.CircleShape50
import com.nikhil.desktop.ui.components.PillShape
import com.nikhil.desktop.ui.components.focusedRing
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneSpacing
import com.nikhil.desktop.ui.theme.VeluneType

/**
 * Sidebar (plan §2/§5.1 + Volt spec): #141614 rail (distinct from the #101110 content
 * canvas) with nav pill rows. Full mode: logo + labeled pills. Rail mode: compact logo +
 * icon circles. Hidden: collapse. Selected item: #252925 pill + volt icon; inactive:
 * 14px/500 #9A9F96.
 */
@Composable
fun AppSidebar(
    mode: com.nikhil.desktop.ui.layout.SidebarMode,
    selected: DesktopDestination,
    onSelect: (DesktopDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (mode) {
        com.nikhil.desktop.ui.layout.SidebarMode.Hidden -> Unit
        com.nikhil.desktop.ui.layout.SidebarMode.Rail -> RailSidebar(selected, onSelect, modifier)
        com.nikhil.desktop.ui.layout.SidebarMode.Full -> FullSidebar(selected, onSelect, modifier)
    }
}

@Composable
private fun FullSidebar(
    selected: DesktopDestination,
    onSelect: (DesktopDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(260.dp)
            .fillMaxHeight()
            .background(VelunePalette.Surface)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        // Logo block (localhost .logo: 40dp mark + wordmark, 12dp gap, 8/8/6 inset)
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedLogoPlaceholder()
            Column(modifier = Modifier.padding(start = 12.dp)) {
                Text(
                    text = "velune",
                    style = TextStyle(
                        fontFamily = VeluneType.Default,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.2).sp,
                    ),
                    color = VelunePalette.OnSurface,
                )
                Text(
                    text = "Your music, your space".uppercase(),
                    style = TextStyle(
                        fontFamily = VeluneType.Default,
                        fontSize = 10.sp,
                        letterSpacing = 1.8.sp,
                    ),
                    color = VelunePalette.TextTertiary,
                )
            }
        }
        SidebarGap()
        mainDestinations.forEach { destination ->
            SidebarItem(mode = com.nikhil.desktop.ui.layout.SidebarMode.Full, destination, selected, onSelect)
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = "Velune Desktop · v1.0",
            style = VeluneType.Micro.copy(fontSize = 10.sp),
            color = VelunePalette.TextTertiary,
            modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 14.dp, bottom = 14.dp),
        )
    }
}

@Composable
private fun RailSidebar(
    selected: DesktopDestination,
    onSelect: (DesktopDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(72.dp)
            .fillMaxHeight()
            .background(VelunePalette.Surface)
            .padding(vertical = VeluneSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedLogoPlaceholder(modifier = Modifier, compact = true)
        SidebarGap()
        mainDestinations.forEach { destination ->
            SidebarItem(mode = com.nikhil.desktop.ui.layout.SidebarMode.Rail, destination, selected, onSelect)
        }
    }
}

@Composable
private fun SidebarGap() {
    // Localhost .sidebar-divider: 1px --border-soft line with 16/10 inset
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = VeluneSpacing.lg)
            .height(1.dp)
            .background(VelunePalette.BorderSoft),
    )
}

@Composable
private fun SidebarItem(
    mode: com.nikhil.desktop.ui.layout.SidebarMode,
    destination: DesktopDestination,
    selected: DesktopDestination,
    onSelect: (DesktopDestination) -> Unit,
) {
    val isSelected = destination == selected
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }

    if (mode == com.nikhil.desktop.ui.layout.SidebarMode.Rail) {
        Box(
            modifier = Modifier
                .padding(vertical = VeluneSpacing.xs)
                .size(48.dp)
                .background(
                    color = when {
                        isSelected -> VelunePalette.SurfaceElev
                        hovered -> VelunePalette.SurfaceRaised
                        else -> Color.Transparent
                    },
                    shape = CircleShape,
                )
                .then(focusedRing(focused, CircleShape))
                .focusable(interactionSource = interactionSource)
                .onFocusChanged { focused = it.isFocused }
                .clickable(interactionSource = interactionSource, indication = null) { onSelect(destination) }
                .semantics { contentDescription = "${destination.label} (navigation)" },
            contentAlignment = Alignment.Center,
        ) {
            NavGlyph(destination, color = if (isSelected) VelunePalette.Accent else VelunePalette.TextSecondary)
        }
        return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = VeluneSpacing.xxs)
            .background(
                color = when {
                    isSelected -> VelunePalette.SurfaceElev
                    hovered -> VelunePalette.SurfaceRaised
                    else -> Color.Transparent
                },
                shape = NavItemShape,
            )
            .then(focusedRing(focused, NavItemShape))
            .focusable(interactionSource = interactionSource)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = interactionSource, indication = null) { onSelect(destination) }
            .padding(horizontal = VeluneSpacing.md, vertical = VeluneSpacing.sm + 2.dp)
            .semantics { contentDescription = "${destination.label} (navigation)" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NavGlyph(destination, color = if (isSelected) VelunePalette.Accent else VelunePalette.TextSecondary)
        Text(
            text = destination.label,
            style = if (isSelected) VeluneType.NavActive else VeluneType.NavInactive,
            color = if (isSelected) VelunePalette.OnSurface else VelunePalette.TextSecondary,
            modifier = Modifier.padding(start = VeluneSpacing.md),
        )
    }
}

/**
 * Hand-drawn nav glyphs (no external icon library to honor minimum-dependency rule).
 * Paths mirror the localhost preview's inline SVGs (24-unit viewBox, stroke 2),
 * rendered at 18dp to match `.nav-item .glyph`.
 */
private val NavItemShape = RoundedCornerShape(10.dp)

@Composable
private fun NavGlyph(destination: DesktopDestination, color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val u = size.minDimension / 24f          // viewBox unit → px
        fun pt(x: Float, y: Float) = Offset(x * u, y * u)
        val stroke = 1.5.dp.toPx()               // stroke-width 2 at 18/24 render scale
        val line = Stroke(width = stroke, cap = StrokeCap.Round)
        val ring = Stroke(width = stroke)
        val s = color
        when (destination.id) {
            "home" -> {
                // M4 11.5 12 4l8 7.5 / M6.5 10v9.5h11V10
                drawLine(s, pt(4f, 11.5f), pt(12f, 4f), stroke, StrokeCap.Round)
                drawLine(s, pt(12f, 4f), pt(20f, 11.5f), stroke, StrokeCap.Round)
                drawLine(s, pt(6.5f, 10f), pt(6.5f, 19.5f), stroke, StrokeCap.Round)
                drawLine(s, pt(6.5f, 19.5f), pt(17.5f, 19.5f), stroke, StrokeCap.Round)
                drawLine(s, pt(17.5f, 19.5f), pt(17.5f, 10f), stroke, StrokeCap.Round)
            }
            "explore" -> {
                // circle r9 + m8.5 15.5 4-9 3 6z
                drawCircle(s, radius = 9f * u, style = ring)
                drawPath(
                    color = s,
                    path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(pt(8.5f, 15.5f).x, pt(8.5f, 15.5f).y)
                        lineTo(pt(12.5f, 6.5f).x, pt(12.5f, 6.5f).y)
                        lineTo(pt(15.5f, 12.5f).x, pt(15.5f, 12.5f).y)
                        close()
                    },
                    style = Stroke(width = stroke, join = StrokeJoin.Round),
                )
            }
            "library" -> {
                drawLine(s, pt(6f, 5f), pt(6f, 19f), stroke, StrokeCap.Round)
                drawLine(s, pt(11.5f, 5f), pt(11.5f, 19f), stroke, StrokeCap.Round)
                drawLine(s, pt(17f, 6f), pt(20f, 18f), stroke, StrokeCap.Round)
            }
            "playlists" -> {
                drawLine(s, pt(4f, 7f), pt(20f, 7f), stroke, StrokeCap.Round)
                drawLine(s, pt(4f, 13f), pt(14f, 13f), stroke, StrokeCap.Round)
                drawCircle(s, radius = 2.2f * u, center = pt(16.5f, 16f), style = ring)
                drawLine(s, pt(18.5f, 16f), pt(18.5f, 9.5f), stroke, StrokeCap.Round)
            }
            "history" -> {
                drawCircle(s, radius = 9f * u, style = ring)
                drawLine(s, pt(12f, 6.5f), pt(12f, 12f), stroke, StrokeCap.Round)
                drawLine(s, pt(12f, 12f), pt(15.5f, 14f), stroke, StrokeCap.Round)
            }
            "stats" -> {
                drawLine(s, pt(5f, 19f), pt(5f, 12f), stroke, StrokeCap.Round)
                drawLine(s, pt(12f, 19f), pt(12f, 6f), stroke, StrokeCap.Round)
                drawLine(s, pt(19f, 19f), pt(19f, 15f), stroke, StrokeCap.Round)
            }
            else -> { // settings — sliders icon
                drawLine(s, pt(4f, 7f), pt(20f, 7f), stroke, StrokeCap.Round)
                drawLine(s, pt(4f, 12f), pt(20f, 12f), stroke, StrokeCap.Round)
                drawLine(s, pt(4f, 17f), pt(20f, 17f), stroke, StrokeCap.Round)
                drawCircle(s, radius = 2f * u, center = pt(15f, 7f), style = ring)
                drawCircle(s, radius = 2f * u, center = pt(8f, 12f), style = ring)
                drawCircle(s, radius = 2f * u, center = pt(15f, 17f), style = ring)
            }
        }
    }
}
