package com.nikhil.desktop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.ui.components.hoverScale
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.player.PlayGlyph
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.player.playGlyphFor
import com.nikhil.desktop.ui.screens.PlayGlyphCanvas
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneSizing
import com.nikhil.desktop.ui.theme.VeluneSpacing
import com.nikhil.desktop.ui.theme.VeluneType

/**
 * Compact track row shared by Recently Played, album detail, history and playlist rows.
 * Real artwork, title/artist/caption, duration, state-aware play/pause/loading icon and
 * optional trailing actions. Clicking the row plays/toggles the track.
 */
@Composable
fun TrackRow(
    track: DesktopTrack,
    isCurrent: Boolean,
    playbackState: PlaybackState,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    index: Int? = null,
    caption: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    scaleOnHover: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val glyph = playGlyphFor(isCurrent, playbackState)
    val label = when (glyph) {
        PlayGlyph.LOADING -> "Loading ${track.title}"
        PlayGlyph.PAUSE -> "Pause ${track.title} by ${track.artistDisplay}"
        PlayGlyph.PLAY -> "Play ${track.title} by ${track.artistDisplay}"
    }
    val artists = track.artistDisplay.ifBlank { "Unknown artist" }
    val subtitle = if (caption.isNullOrBlank()) artists else "$artists · $caption"

    Row(
        modifier = modifier
            .then(if (scaleOnHover) Modifier.hoverScale(interactionSource, scale = HoverScaleRow) else Modifier)
            .fillMaxWidth()
            .background(
                color = if (hovered) VelunePalette.SurfaceElev else VelunePalette.SurfaceMid,
                shape = RowShape,
            )
            .border(
                width = VeluneSizing.border,
                color = if (isCurrent) VelunePalette.Accent else VelunePalette.BorderSoft,
                shape = RowShape,
            )
            .hoverable(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onPlay)
            .padding(horizontal = 14.dp, vertical = VeluneSpacing.sm)
            .semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (index != null) {
            Text(
                text = "${index + 1}",
                style = VeluneType.Timestamp,
                color = VelunePalette.TextTertiary,
                modifier = Modifier.width(26.dp),
            )
        }
        TrackArtwork(
            url = track.artworkUrl,
            videoId = track.id,
            hue = artworkHue(track.id),
            shape = ArtworkShape,
            modifier = Modifier.size(VeluneSizing.trackArtwork),
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = VeluneSpacing.md)) {
            Text(
                text = track.title,
                style = VeluneType.BodyBold,
                color = if (isCurrent) VelunePalette.Accent else VelunePalette.OnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = VeluneType.Small,
                color = VelunePalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        if (track.durationMs > 0) {
            Text(
                text = formatTrackTime(track.durationMs),
                style = VeluneType.Timestamp,
                color = VelunePalette.TextTertiary,
                modifier = Modifier.padding(end = 10.dp),
            )
        }
        if (trailing != null) {
            Row(
                modifier = Modifier.padding(end = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                trailing()
            }
        }
        // State icon only — the row itself handles the click (icon rule: no redundant label).
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(30.dp)
                .background(VelunePalette.Accent, com.nikhil.desktop.ui.components.CircleShape50),
            contentAlignment = Alignment.Center,
        ) {
            PlayGlyphCanvas(glyph, glyphSize = 13.dp)
        }
    }
}

internal fun formatTrackTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0)) / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
