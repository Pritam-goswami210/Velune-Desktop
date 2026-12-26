package com.nikhil.desktop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.music.DiscoveryAlbum
import com.nikhil.desktop.music.DiscoveryArtist
import com.nikhil.desktop.player.PlayGlyph
import com.nikhil.desktop.ui.screens.PlayGlyphCanvas
import com.nikhil.desktop.ui.theme.VeluneElevation
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneSizing
import com.nikhil.desktop.ui.theme.VeluneSpacing
import com.nikhil.desktop.ui.theme.VeluneType
import kotlin.math.absoluteValue

/** Stable gradient hue fallback used while artwork loads or fails. */
internal fun artworkHue(key: String): Float =
    (key.hashCode().toInt() % 360).toFloat().absoluteValue

/** Album card with real artwork; click opens the album track list. */
@Composable
fun AlbumCard(
    album: DiscoveryAlbum,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }
    val subtitle = album.artistName?.takeIf { it.isNotBlank() }
        ?: album.year?.toString()
        ?: "Album"

    Column(
        modifier = modifier
            .hoverScale(interactionSource)
            .hoverable(interactionSource)
            .focusable(interactionSource = interactionSource)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .semantics { contentDescription = "Open album ${album.title} by $subtitle" },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .shadow(
                    elevation = VeluneElevation.card,
                    shape = ArtworkShape,
                    ambientColor = VelunePalette.ShadowCard,
                    spotColor = VelunePalette.ShadowCard,
                ),
        ) {
            TrackArtwork(
                url = album.thumbnailUrl,
                hue = artworkHue(album.browseId),
                shape = ArtworkShape,
                modifier = Modifier.matchParentSize(),
            )
            if (pressed) {
                Box(Modifier.matchParentSize().background(VelunePalette.Background.copy(alpha = 0.25f), ArtworkShape))
            }
            if (hovered || focused) {
                Box(Modifier.matchParentSize().border(VeluneSizing.focusRing, VelunePalette.Accent, ArtworkShape))
            }
            if (album.year != null && album.artistName.isNullOrBlank()) {
                Text(
                    text = album.year.toString(),
                    style = VeluneType.Micro,
                    color = VelunePalette.OnSurface,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(VeluneSpacing.sm)
                        .background(VelunePalette.Background.copy(alpha = 0.7f), PillShape)
                        .padding(horizontal = 6.dp, vertical = VeluneSpacing.xxs),
                )
            }
        }
        Text(
            text = album.title,
            style = VeluneType.TrackTitle,
            color = VelunePalette.OnSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 10.dp),
        )
        Text(
            text = subtitle,
            style = VeluneType.Small,
            color = VelunePalette.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}

/** Circular artist card with real artwork; click plays the artist's top songs. */
@Composable
fun ArtistCard(
    artist: DiscoveryArtist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String = "Artist",
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .hoverScale(interactionSource)
            .hoverable(interactionSource)
            .focusable(interactionSource = interactionSource)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .semantics { contentDescription = "Play top songs by ${artist.name}" },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .padding(6.dp)
                .shadow(
                    elevation = VeluneElevation.card,
                    shape = CircleShape,
                    ambientColor = VelunePalette.ShadowCard,
                    spotColor = VelunePalette.ShadowCard,
                ),
            contentAlignment = Alignment.Center,
        ) {
            TrackArtwork(
                url = artist.thumbnailUrl,
                hue = artworkHue(artist.name),
                shape = CircleShape,
                modifier = Modifier.matchParentSize(),
            )
            if (pressed) {
                Box(Modifier.matchParentSize().background(VelunePalette.Background.copy(alpha = 0.25f), CircleShape))
            }
            if (hovered || focused) {
                Box(Modifier.matchParentSize().border(VeluneSizing.focusRing, VelunePalette.Accent, CircleShape))
            }
        }
        Text(
            text = artist.name,
            style = VeluneType.TrackTitle,
            color = VelunePalette.OnSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = VeluneSpacing.sm),
        )
        Text(
            text = subtitle,
            style = VeluneType.Small,
            color = VelunePalette.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = VeluneSpacing.xxs),
        )
    }
}

/**
 * Small circular play/pause/loading icon control. The icon communicates the action and
 * state on its own (contentDescription carries the accessible label; no text label).
 */
@Composable
fun PlayCircleButton(
    glyph: PlayGlyph,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 34.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }
    val loading = glyph == PlayGlyph.LOADING
    val enabled = !loading

    Box(
        modifier = modifier
            .size(size)
            .background(
                color = when {
                    pressed && enabled -> VelunePalette.AccentPressed
                    hovered && enabled -> VelunePalette.AccentHover
                    else -> VelunePalette.Accent
                },
                shape = CircleShape,
            )
            .then(focusedRing(focused, CircleShape))
            .focusable(interactionSource = interactionSource)
            .onFocusChanged { focused = it.isFocused }
            .then(
                if (enabled) {
                    Modifier
                        .hoverable(interactionSource)
                        .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
                } else Modifier
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        PlayGlyphCanvas(glyph, glyphSize = size * 0.40f)
    }
}
