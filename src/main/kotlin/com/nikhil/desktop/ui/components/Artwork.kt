package com.nikhil.desktop.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Localhost cover treatment (web-preview/styles.css `.track-card .art` + `.art::before`,
 * same math as app.js artworkCss): base HSL gradient, soft light sweep, dark diagonal,
 * and the white top-right highlight. Static visual only — hover lift/brightness motion
 * belongs to the desktop app's own interaction model and is intentionally not ported.
 */
fun Modifier.artworkBackground(hue: Float): Modifier = this.drawBehind {
    val h2 = (hue + 24f) % 360f
    val h3 = (hue + 168f) % 360f
    // linear-gradient(180deg, hsl(hue 52% 58%), hsl(h2 48% 30%))
    drawRect(
        Brush.verticalGradient(
            listOf(Color.hsl(hue, 0.52f, 0.58f), Color.hsl(h2, 0.48f, 0.30f)),
        ),
    )
    // linear-gradient(150deg, transparent 46%, hsl(h2 48% 22% / .55) 100%)
    drawRect(
        angledGradient(
            150f,
            *arrayOf(
                0f to Color.Transparent,
                0.46f to Color.Transparent,
                1f to Color.hsl(h2, 0.48f, 0.22f, 0.55f),
            ),
        ),
    )
    // radial-gradient(115% 80% at 76% 10%, hsl(h3 72% 68% / .32) 0%, transparent 50%)
    drawRect(
        Brush.radialGradient(
            *arrayOf(
                0f to Color.hsl(h3, 0.72f, 0.68f, 0.32f),
                0.5f to Color.Transparent,
            ),
            center = Offset(size.width * 0.76f, size.height * 0.10f),
            radius = (size.width * 1.15f + size.height * 0.8f) / 2f,
        ),
    )
    // .art::before — radial white light + dark diagonal
    drawRect(
        Brush.radialGradient(
            *arrayOf(
                0f to Color.White.copy(alpha = 0.14f),
                1f to Color.Transparent,
            ),
            center = Offset(size.width * 0.76f, size.height * 0.08f),
            radius = (size.width * 1.10f + size.height * 0.8f) / 2f,
        ),
    )
    drawRect(
        angledGradient(
            155f,
            *arrayOf(
                0f to Color.Transparent,
                0.44f to Color.Transparent,
                1f to Color.Black.copy(alpha = 0.30f),
            ),
        ),
    )
}

/** CSS-style linear gradient: angle measured from "to top", clockwise (0 = up, 90 = right). */
private fun DrawScope.angledGradient(angleDeg: Float, vararg stops: Pair<Float, Color>): Brush {
    val theta = Math.toRadians(angleDeg.toDouble())
    val dx = sin(theta).toFloat()
    val dy = -cos(theta).toFloat()
    val half = (size.width * abs(dx) + size.height * abs(dy)) / 2f
    return Brush.linearGradient(
        *stops,
        start = Offset(size.width / 2f - dx * half, size.height / 2f - dy * half),
        end = Offset(size.width / 2f + dx * half, size.height / 2f + dy * half),
    )
}
