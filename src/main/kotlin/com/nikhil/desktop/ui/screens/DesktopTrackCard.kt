/*
 * Velune Desktop — Milestone 2: real playback integration.
 * Track card for DesktopTrack (real data from InnerTube). Artwork is a deterministic
 * gradient derived from the track id hash until Coil image loading lands (M3).
 * Copyright (C) 2026 Velune Desktop port. Licensed under GPL-3.0.
 */

package com.nikhil.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.player.PlayGlyph
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.player.playGlyphFor
import com.nikhil.desktop.ui.components.ArtworkShape
import com.nikhil.desktop.ui.components.CircleShape50
import com.nikhil.desktop.ui.components.TrackArtwork
import com.nikhil.desktop.ui.components.hoverScale
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneType
import kotlin.math.absoluteValue

/**
 * Card for a real DesktopTrack: real YouTube Music artwork (gradient while loading/failed),
 * accent border while active, and a play/pause/loading disc reflecting the shared playback state.
 */
@Composable
fun DesktopTrackCard(
    track: DesktopTrack,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    isCurrent: Boolean = false,
    playbackState: PlaybackState = PlaybackState.Idle,
    actions: (@Composable () -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }

    val hue = remember(track.id) {
        (track.id.hashCode().toInt() % 360).toFloat().absoluteValue
    }
    val glyph = playGlyphFor(isCurrent, playbackState)
    val label = when (glyph) {
        PlayGlyph.LOADING -> "Loading ${track.title}"
        PlayGlyph.PAUSE -> "Pause ${track.title} by ${track.artistDisplay}"
        PlayGlyph.PLAY -> "Play ${track.title} by ${track.artistDisplay}"
    }

    Column(modifier = modifier.hoverScale(interactionSource)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .hoverable(interactionSource)
                .focusable(interactionSource = interactionSource)
                .onFocusChanged { focused = it.isFocused }
                .clickable(interactionSource = interactionSource, indication = null, onClick = onPlay)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.BottomEnd,
        ) {
            TrackArtwork(
                url = track.artworkUrl,
                videoId = track.id,
                hue = hue,
                shape = ArtworkShape,
                modifier = Modifier
                    .matchParentSize()
                    .shadow(
                        elevation = 12.dp,
                        shape = ArtworkShape,
                        ambientColor = Color.Black.copy(alpha = 0.35f),
                        spotColor = Color.Black.copy(alpha = 0.35f),
                    ),
            )
            if (isCurrent) {
                Box(Modifier.matchParentSize().border(2.dp, VelunePalette.Accent, ArtworkShape))
            }
            if (hovered || focused || isCurrent) {
                Box(
                    Modifier
                        .padding(12.dp)
                        .size(40.dp)
                        .background(VelunePalette.Accent, CircleShape50),
                    contentAlignment = Alignment.Center,
                ) {
                    PlayGlyphCanvas(glyph, glyphSize = 16.dp)
                }
            } else {
                Box(Modifier.size(8.dp))
            }
        }
        Text(
            text = track.title,
            style = VeluneType.TrackTitle,
            color = VelunePalette.OnSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(
            text = track.artistDisplay.ifBlank { "Unknown artist" },
            style = VeluneType.Small,
            color = VelunePalette.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
        if (actions != null) {
            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions()
            }
        }
    }
}

/** Shared 16dp play/pause/loading glyph used inside card discs. */
@Composable
internal fun PlayGlyphCanvas(glyph: PlayGlyph, glyphSize: androidx.compose.ui.unit.Dp = 16.dp) {
    Canvas(modifier = Modifier.size(glyphSize)) {
        val w = size.width
        val h = size.height
        when (glyph) {
            PlayGlyph.PAUSE -> {
                drawRect(VelunePalette.OnAccent, topLeft = androidx.compose.ui.geometry.Offset(w * 0.15f, 0f), size = androidx.compose.ui.geometry.Size(w * 0.26f, h))
                drawRect(VelunePalette.OnAccent, topLeft = androidx.compose.ui.geometry.Offset(w * 0.59f, 0f), size = androidx.compose.ui.geometry.Size(w * 0.26f, h))
            }
            PlayGlyph.LOADING -> {
                drawArc(
                    color = VelunePalette.OnAccent,
                    startAngle = -90f,
                    sweepAngle = 270f,
                    useCenter = false,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 2.dp.toPx(),
                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    ),
                )
            }
            PlayGlyph.PLAY -> {
                drawPath(
                    color = VelunePalette.OnAccent,
                    path = Path().apply {
                        moveTo(w * 0.22f, 0f)
                        lineTo(w * 0.96f, h * 0.5f)
                        lineTo(w * 0.22f, h)
                        close()
                    },
                )
            }
        }
    }
}
