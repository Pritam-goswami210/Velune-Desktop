package com.nikhil.desktop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneRadius
import com.nikhil.desktop.ui.theme.VeluneSizing
import com.nikhil.desktop.ui.theme.VeluneSpacing
import com.nikhil.desktop.ui.theme.VeluneType

/** Dismissible transient action notice shared by Now Playing and Home. */
@Composable
fun NoticeBanner(
    text: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(VeluneRadius.panel)
    Row(
        modifier = modifier
            .background(VelunePalette.SurfaceMid, shape)
            .border(VeluneSizing.border, VelunePalette.BorderSoft, shape)
            .padding(start = VeluneSpacing.lg, end = 6.dp, top = VeluneSpacing.xs, bottom = VeluneSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = VeluneType.Small,
            color = VelunePalette.OnSurface,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 6.dp),
        )
        IconButton(
            icon = { CloseIcon(it, 16.dp) },
            label = "Dismiss",
            onClick = onDismiss,
            size = 32.dp,
        )
    }
}
