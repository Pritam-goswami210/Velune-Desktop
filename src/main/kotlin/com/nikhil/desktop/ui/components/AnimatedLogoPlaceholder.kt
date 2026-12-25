package com.nikhil.desktop.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneType

/**
 * Temporary Velune brand mark (plan §8: "AnimatedLogoPlaceholder — temporary, replaced in M2").
 * Green circle + white V; gentle alpha pulse. Brand marks may use the accent green
 * (reference §4 Navigation: "Spotify logo top-left in green").
 */
@Composable
fun AnimatedLogoPlaceholder(modifier: Modifier = Modifier, compact: Boolean = false) {
    val transition = rememberInfiniteTransition(label = "logoPulse")
    val alpha by transition.animateFloat(
        label = "logoAlpha",
        initialValue = 0.85f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
    )
    val size = if (compact) 32.dp else 40.dp
    val fontSize = if (compact) 16.sp else 20.sp

    Box(
        modifier = modifier
            .graphicsLayer(alpha = alpha)
            .size(size)
            .background(VelunePalette.Accent, CircleShape50)
            .semantics { contentDescription = "Velune" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "V",
            color = VelunePalette.OnAccent,
            fontFamily = VeluneType.Default,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
        )
    }
}
