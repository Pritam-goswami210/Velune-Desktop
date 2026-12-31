package com.nikhil.desktop.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as GeometrySize
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nikhil.desktop.ui.theme.VelunePalette
import kotlin.math.cos
import kotlin.math.sin

/** Consistent icon size used across the app (18dp). */
val IconSize = 18.dp

/** Consistent icon stroke width (2dp). */
val IconStroke = 2f

/** Draw an X / close icon. */
@Composable
fun CloseIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        val pad = w * 0.22f
        drawLine(
            color = color,
            start = Offset(pad, pad),
            end = Offset(w - pad, h - pad),
            strokeWidth = IconStroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(w - pad, pad),
            end = Offset(pad, h - pad),
            strokeWidth = IconStroke,
            cap = StrokeCap.Round,
        )
    }
}

/** Draw a queue / list icon (three horizontal lines with dots on the right). */
@Composable
fun QueueIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        val lineH = h * 0.08f
        val gap = h * 0.16f
        val startY = (h - (3 * lineH + 2 * gap)) / 2f
        for (i in 0..2) {
            val y = startY + i * (lineH + gap)
            drawLine(
                color = color,
                start = Offset(w * 0.2f, y + lineH / 2f),
                end = Offset(w * 0.75f, y + lineH / 2f),
                strokeWidth = IconStroke,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = color,
                center = Offset(w * 0.75f, y + lineH / 2f),
                radius = lineH / 2f,
            )
        }
    }
}

/** Draw a share icon (three dots connected to a central point with upward arrows). */
@Composable
fun ShareIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        drawCircle(color = color, center = Offset(cx, cy), radius = w * 0.1f)
        val branches = listOf(
            Pair(Offset(w * 0.22f, h * 0.78f), Offset(w * 0.28f, h * 0.55f)),
            Pair(Offset(cx, h * 0.88f), Offset(cx, h * 0.62f)),
            Pair(Offset(w * 0.78f, h * 0.78f), Offset(w * 0.72f, h * 0.55f)),
        )
        for ((start, end) in branches) {
            drawPath(
                color = color,
                path = Path().apply {
                    moveTo(start.x, start.y)
                    cubicTo(start.x, start.y, end.x, end.y, end.x, end.y)
                },
                style = Stroke(width = IconStroke, cap = StrokeCap.Round),
            )
            drawCircle(color = color, center = start, radius = w * 0.06f)
        }
    }
}

/** Draw a magnifying glass / search icon. */
@Composable
fun SearchIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        val r = w * 0.26f
        val cx = w * 0.58f
        val cy = h * 0.58f
        drawCircle(
            color = color,
            center = Offset(cx, cy),
            radius = r,
            style = Stroke(width = IconStroke, cap = StrokeCap.Round),
        )
        drawLine(
            color = color,
            start = Offset(cx + r * 0.72f, cy + r * 0.72f),
            end = Offset(w * 0.92f, h * 0.92f),
            strokeWidth = IconStroke,
            cap = StrokeCap.Round,
        )
    }
}

/** Draw a play triangle icon. */
@Composable
fun PlayIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        drawPath(
            color = color,
            path = Path().apply {
                moveTo(w * 0.22f, h * 0.06f)
                lineTo(w * 0.94f, h * 0.5f)
                lineTo(w * 0.22f, h * 0.94f)
                close()
            },
        )
    }
}

/** Draw a pause icon (two vertical bars). */
@Composable
fun PauseIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        drawRect(
            color = color,
            topLeft = Offset(w * 0.22f, 0f),
            size = GeometrySize(w * 0.22f, h),
        )
        drawRect(
            color = color,
            topLeft = Offset(w * 0.56f, 0f),
            size = GeometrySize(w * 0.22f, h),
        )
    }
}

/** Draw a download arrow icon. */
@Composable
fun DownloadIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        drawLine(
            color = color,
            start = Offset(w * 0.5f, h * 0.12f),
            end = Offset(w * 0.5f, h * 0.78f),
            strokeWidth = IconStroke,
            cap = StrokeCap.Round,
        )
        drawPath(
            color = color,
            path = Path().apply {
                moveTo(w * 0.3f, h * 0.62f)
                lineTo(w * 0.5f, h * 0.82f)
                lineTo(w * 0.7f, h * 0.62f)
                close()
            },
        )
    }
}

/** Draw a more options / three vertical dots icon. */
@Composable
fun MoreOptionsIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        val dotR = w * 0.09f
        val cx = w / 2f
        for (y in listOf(h * 0.34f, h * 0.5f, h * 0.66f)) {
            drawCircle(color = color, center = Offset(cx, y), radius = dotR)
        }
    }
}

/** Draw a back / left arrow icon. */
@Composable
fun BackIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        drawLine(
            color = color,
            start = Offset(w * 0.78f, h * 0.22f),
            end = Offset(w * 0.3f, h * 0.5f),
            strokeWidth = IconStroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(w * 0.78f, h * 0.78f),
            end = Offset(w * 0.3f, h * 0.5f),
            strokeWidth = IconStroke,
            cap = StrokeCap.Round,
        )
    }
}

/** Draw a gear / settings icon. */
@Composable
fun SettingsIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val rOuter = w * 0.35f
        val rInner = w * 0.14f
        val teeth = 8
        val toothLen = w * 0.06f
        val path = Path()
        for (i in 0 until teeth) {
            val angle1 = (i * 2 * Math.PI / teeth).toFloat()
            val angle2 = ((i + 0.5f) * 2 * Math.PI / teeth).toFloat()
            val angle3 = ((i + 1f) * 2 * Math.PI / teeth).toFloat()
            path.moveTo(
                cx + (rOuter - toothLen) * cos(angle1),
                cy + (rOuter - toothLen) * sin(angle1),
            )
            path.lineTo(cx + rOuter * cos(angle2), cy + rOuter * sin(angle2))
            path.lineTo(
                cx + (rOuter - toothLen) * cos(angle3),
                cy + (rOuter - toothLen) * sin(angle3),
            )
        }
        path.close()
        drawPath(color = color, path = path)
        drawCircle(color = color, center = Offset(cx, cy), radius = rInner)
    }
}

/** Draw a plus icon (for add to playlist, etc.). */
@Composable
fun PlusIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        val pad = w * 0.28f
        drawRect(
            color = color,
            topLeft = Offset(w / 2f - IconStroke / 2f, pad),
            size = GeometrySize(IconStroke, h - 2 * pad),
        )
        drawRect(
            color = color,
            topLeft = Offset(pad, h / 2f - IconStroke / 2f),
            size = GeometrySize(w - 2 * pad, IconStroke),
        )
    }
}

/** Draw a heart / favorite icon. */
@Composable
fun HeartIcon(color: Color, iconSize: Dp = IconSize, filled: Boolean = false) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.82f)
            cubicTo(
                w * 0.5f, h * 0.82f,
                w * 0.12f, h * 0.38f,
                w * 0.3f, h * 0.18f,
            )
            cubicTo(
                w * 0.38f, h * 0.1f,
                w * 0.5f, h * 0.22f,
                w * 0.5f, h * 0.32f,
            )
            cubicTo(
                w * 0.5f, h * 0.22f,
                w * 0.62f, h * 0.1f,
                w * 0.7f, h * 0.18f,
            )
            cubicTo(
                w * 0.88f, h * 0.38f,
                w * 0.5f, h * 0.82f,
                w * 0.5f, h * 0.82f,
            )
            close()
        }
        if (filled) {
            drawPath(color = color, path = path, style = Fill)
        } else {
            drawPath(color = color, path = path, style = Stroke(width = IconStroke, cap = StrokeCap.Round))
        }
    }
}

/** Draw a save / bookmark icon. */
@Composable
fun SaveIcon(color: Color, iconSize: Dp = IconSize, filled: Boolean = false) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.22f, h * 0.62f)
            lineTo(w * 0.5f, h * 0.34f)
            lineTo(w * 0.78f, h * 0.62f)
            lineTo(w * 0.78f, h * 0.9f)
            lineTo(w * 0.22f, h * 0.9f)
            close()
        }
        if (filled) {
            drawPath(color = color, path = path, style = Fill)
        } else {
            drawPath(color = color, path = path, style = Stroke(width = IconStroke, cap = StrokeCap.Round))
        }
    }
}

/** Filled triangular arrowhead at [tip] pointing along the unit vector ([dirX], [dirY]). */
private fun DrawScope.arrowHead(
    color: Color,
    tip: Offset,
    dirX: Float,
    dirY: Float,
    length: Float,
    halfWidth: Float,
) {
    val bx = tip.x - dirX * length
    val by = tip.y - dirY * length
    val px = -dirY
    val py = dirX
    drawPath(
        color = color,
        path = Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(bx + px * halfWidth, by + py * halfWidth)
            lineTo(bx - px * halfWidth, by - py * halfWidth)
            close()
        },
    )
}

/** Draw a shuffle icon (two crossing arrows). */
@Composable
fun ShuffleIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        val sx = 0.76f * w
        val sy = 0.40f * h
        val len = kotlin.math.hypot(sx, sy)
        val ux = sx / len
        val uy = sy / len
        drawLine(
            color = color,
            start = Offset(w * 0.12f, h * 0.32f),
            end = Offset(w * 0.68f, h * 0.62f),
            strokeWidth = IconStroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(w * 0.12f, h * 0.68f),
            end = Offset(w * 0.68f, h * 0.38f),
            strokeWidth = IconStroke,
            cap = StrokeCap.Round,
        )
        arrowHead(color, Offset(w * 0.9f, h * 0.74f), ux, uy, w * 0.22f, w * 0.12f)
        arrowHead(color, Offset(w * 0.9f, h * 0.26f), ux, -uy, w * 0.22f, w * 0.12f)
    }
}

/** Draw a repeat icon: thick circular arrow matching the reference replay glyph. */
@Composable
fun RepeatIcon(color: Color, iconSize: Dp = IconSize, one: Boolean = false) {
    Box(
        modifier = Modifier.size(iconSize),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(iconSize)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val r = w * 0.36f
            drawArc(
                color = color,
                startAngle = 125f,
                sweepAngle = -250f,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = GeometrySize(r * 2f, r * 2f),
                style = Stroke(width = w * 0.12f, cap = StrokeCap.Round),
            )
            // Arrowhead at the arc end (upper-left), pointing left-down like the reference.
            val end = Math.toRadians(-125.0)
            val ex = cx + r * cos(end).toFloat()
            val ey = cy + r * sin(end).toFloat()
            val dx = sin(end).toFloat()
            val dy = -cos(end).toFloat()
            arrowHead(color, Offset(ex + dx * w * 0.24f, ey + dy * w * 0.24f), dx, dy, w * 0.30f, w * 0.19f)
        }
        if (one) {
            Text(
                text = "1",
                style = TextStyle(
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = color,
                ),
            )
        }
    }
}

/** Draw a previous track icon. */
@Composable
fun PrevIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        drawRect(
            color = color,
            topLeft = Offset(0f, 0f),
            size = GeometrySize(w * 0.18f, h),
        )
        drawPath(
            color = color,
            path = Path().apply {
                moveTo(w * 0.9f, h * 0.08f)
                lineTo(w * 0.3f, h * 0.5f)
                lineTo(w * 0.9f, h * 0.92f)
                close()
            },
        )
    }
}

/** Draw a next track icon. */
@Composable
fun NextIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        drawRect(
            color = color,
            topLeft = Offset(w * 0.82f, 0f),
            size = GeometrySize(w * 0.18f, h),
        )
        drawPath(
            color = color,
            path = Path().apply {
                moveTo(w * 0.1f, h * 0.08f)
                lineTo(w * 0.7f, h * 0.5f)
                lineTo(w * 0.1f, h * 0.94f)
                close()
            },
        )
    }
}

/** Draw an album icon (square with music note). */
@Composable
fun AlbumIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        val pad = w * 0.18f
        drawRect(
            color = color,
            topLeft = Offset(pad, pad),
            size = GeometrySize(w - 2 * pad, h - 2 * pad),
            style = Stroke(width = IconStroke, cap = StrokeCap.Round),
        )
        drawLine(
            color = color,
            start = Offset(w * 0.4f, h * 0.4f),
            end = Offset(w * 0.4f, h * 0.7f),
            strokeWidth = IconStroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(w * 0.4f, h * 0.7f),
            end = Offset(w * 0.65f, h * 0.5f),
            strokeWidth = IconStroke,
            cap = StrokeCap.Round,
        )
    }
}

/** Draw an artist icon (person silhouette). */
@Composable
fun ArtistIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        drawCircle(
            color = color,
            center = Offset(w * 0.5f, h * 0.3f),
            radius = w * 0.16f,
            style = Stroke(width = IconStroke, cap = StrokeCap.Round),
        )
        drawPath(
            color = color,
            path = Path().apply {
                moveTo(w * 0.28f, h * 0.48f)
                lineTo(w * 0.28f, h * 0.82f)
                lineTo(w * 0.72f, h * 0.82f)
                lineTo(w * 0.72f, h * 0.48f)
                close()
            },
            style = Stroke(width = IconStroke, cap = StrokeCap.Round),
        )
    }
}

/** Draw a checkmark / check icon. */
@Composable
fun CheckIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        drawPath(
            color = color,
            path = Path().apply {
                moveTo(w * 0.28f, h * 0.5f)
                lineTo(w * 0.44f, h * 0.66f)
                lineTo(w * 0.72f, h * 0.34f)
            },
            style = Stroke(width = IconStroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/** Crescent moon — sleep timer. */
@Composable
fun MoonIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        drawPath(
            color = color,
            path = Path().apply {
                moveTo(w * 0.62f, h * 0.1f)
                cubicTo(w * 0.3f, h * 0.16f, w * 0.12f, h * 0.48f, w * 0.24f, h * 0.74f)
                cubicTo(w * 0.34f, h * 0.96f, w * 0.66f, h * 0.98f, w * 0.84f, h * 0.74f)
                cubicTo(w * 0.54f, h * 0.8f, w * 0.36f, h * 0.5f, w * 0.62f, h * 0.1f)
                close()
            },
        )
    }
}

/** Microphone — lyrics. */
@Composable
fun LyricsIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.36f, h * 0.06f),
            size = GeometrySize(w * 0.28f, h * 0.46f),
            cornerRadius = CornerRadius(w * 0.14f),
        )
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.22f, h * 0.2f),
            size = GeometrySize(w * 0.56f, h * 0.52f),
            style = Stroke(width = IconStroke, cap = StrokeCap.Round),
        )
        drawLine(color, Offset(w * 0.5f, h * 0.72f), Offset(w * 0.5f, h * 0.92f), strokeWidth = IconStroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.32f, h * 0.92f), Offset(w * 0.68f, h * 0.92f), strokeWidth = IconStroke, cap = StrokeCap.Round)
    }
}

/** Trash can — clear queue / delete. */
@Composable
fun TrashIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        drawLine(color, Offset(w * 0.16f, h * 0.26f), Offset(w * 0.84f, h * 0.26f), strokeWidth = IconStroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.38f, h * 0.26f), Offset(w * 0.42f, h * 0.12f), strokeWidth = IconStroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.62f, h * 0.26f), Offset(w * 0.58f, h * 0.12f), strokeWidth = IconStroke, cap = StrokeCap.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.24f, h * 0.26f),
            size = GeometrySize(w * 0.52f, h * 0.64f),
            cornerRadius = CornerRadius(w * 0.06f),
            style = Stroke(width = IconStroke),
        )
        drawLine(color, Offset(w * 0.42f, h * 0.42f), Offset(w * 0.42f, h * 0.74f), strokeWidth = IconStroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.58f, h * 0.42f), Offset(w * 0.58f, h * 0.74f), strokeWidth = IconStroke, cap = StrokeCap.Round)
    }
}

/** Arrow pointing up — move item up. */
@Composable
fun ArrowUpIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        drawLine(color, Offset(w * 0.5f, h * 0.86f), Offset(w * 0.5f, h * 0.16f), strokeWidth = IconStroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.24f, h * 0.42f), Offset(w * 0.5f, h * 0.16f), strokeWidth = IconStroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.76f, h * 0.42f), Offset(w * 0.5f, h * 0.16f), strokeWidth = IconStroke, cap = StrokeCap.Round)
    }
}

/** Arrow pointing down — move item down. */
@Composable
fun ArrowDownIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        drawLine(color, Offset(w * 0.5f, h * 0.14f), Offset(w * 0.5f, h * 0.84f), strokeWidth = IconStroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.24f, h * 0.58f), Offset(w * 0.5f, h * 0.84f), strokeWidth = IconStroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.76f, h * 0.58f), Offset(w * 0.5f, h * 0.84f), strokeWidth = IconStroke, cap = StrokeCap.Round)
    }
}

/** GitHub octocat-style mark (hand-drawn, monochrome). */
@Composable
fun GitHubIcon(color: Color, iconSize: Dp = IconSize) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = w * 0.42f
        // Outer circle
        drawCircle(color, center = Offset(cx, cy), radius = r, style = Stroke(width = IconStroke, cap = StrokeCap.Round))
        // Inner shape — simplified octocat head
        val innerR = w * 0.26f
        drawCircle(color, center = Offset(cx, cy - h * 0.08f), radius = innerR, style = Stroke(width = IconStroke, cap = StrokeCap.Round))
        // Eyes
        drawCircle(color, center = Offset(cx - w * 0.11f, cy - h * 0.14f), radius = w * 0.03f)
        drawCircle(color, center = Offset(cx + w * 0.11f, cy - h * 0.14f), radius = w * 0.03f)
        // Mouth
        drawArc(
            color = color,
            startAngle = 200f,
            sweepAngle = -140f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.09f, cy - h * 0.02f),
            size = androidx.compose.ui.geometry.Size(w * 0.18f, h * 0.18f),
            style = Stroke(width = IconStroke, cap = StrokeCap.Round),
        )
    }
}
