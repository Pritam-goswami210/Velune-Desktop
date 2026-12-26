package com.nikhil.desktop.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.player.PlayGlyph
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.player.RepeatMode
import com.nikhil.desktop.player.barGlyphFor
import com.nikhil.desktop.ui.components.PillShape
import com.nikhil.desktop.ui.components.RepeatIcon
import com.nikhil.desktop.ui.components.ShuffleIcon
import com.nikhil.desktop.ui.components.TrackArtwork
import com.nikhil.desktop.ui.components.focusedRing
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneRadius
import com.nikhil.desktop.ui.theme.VeluneType
import kotlin.math.absoluteValue

/**
 * Floating now-playing pill: circular artwork disc, title/artist, transport, timeline and
 * volume inside a rounded capsule. Hidden entirely when nothing is loaded — the caller only
 * shows it once a track is playing/loading/paused.
 * Connected to PlaybackController — play/pause/skip/seek/volume drive real vlcj playback.
 * Responsive: meta hides <1024dp, volume hides <640dp.
 */
@Composable
fun NowPlayingBar(
    currentTrack: DesktopTrack?,
    playbackState: PlaybackState,
    onTogglePlay: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    onSeek: (Long) -> Unit,
    positionMs: Long = 0,
    durationMs: Long = 0,
    windowWidth: Dp = 1200.dp,
    shuffleEnabled: Boolean = false,
    onToggleShuffle: (() -> Unit)? = null,
    repeatMode: RepeatMode = RepeatMode.OFF,
    onCycleRepeat: (() -> Unit)? = null,
    errorMessage: String? = null,
    onDismissError: (() -> Unit)? = null,
    onExpand: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (currentTrack == null) return
    val progress = if (durationMs > 0) positionMs.toFloat() / durationMs.toFloat() else 0f
    val wide = windowWidth >= 1024.dp
    val narrow = windowWidth < 640.dp
    val pillShape = RoundedCornerShape(38.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp),
    ) {
        // Playback error strip (negative text, click to dismiss) above the pill.
        if (errorMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .background(VelunePalette.SurfaceMid, RoundedCornerShape(VeluneRadius.bar))
                    .border(1.dp, VelunePalette.BorderSoft, RoundedCornerShape(VeluneRadius.bar))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onDismissError?.invoke() },
                    )
                    .padding(horizontal = 18.dp, vertical = 8.dp)
                    .semantics { contentDescription = "Dismiss error: $errorMessage" },
            ) {
                Text(
                    text = "$errorMessage  ·  click to dismiss",
                    style = VeluneType.Small,
                    color = VelunePalette.Negative,
                    maxLines = 2,
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = pillShape,
                    ambientColor = Color.Black.copy(alpha = 0.45f),
                    spotColor = Color.Black.copy(alpha = 0.45f),
                )
                .background(VelunePalette.SurfaceMid, pillShape)
                .border(1.dp, VelunePalette.BorderSoft, pillShape)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // — Left: circular artwork disc + metadata (click to expand) —
            val leftModifier = if (wide) Modifier.weight(1f) else Modifier
            val rowModifier = leftModifier.then(
                if (onExpand != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onExpand,
                    )
                        .semantics { contentDescription = "Expand to now playing" }
                } else {
                    Modifier
                }
            )
            Row(
                modifier = rowModifier,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .border(1.dp, VelunePalette.Border, CircleShape)
                        .padding(4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    TrackArtwork(
                        url = currentTrack.artworkUrl,
                        videoId = currentTrack.id,
                        hue = trackHue(currentTrack),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(50.dp)
                            .shadow(
                                elevation = 4.dp,
                                shape = CircleShape,
                                ambientColor = Color.Black.copy(alpha = 0.40f),
                                spotColor = Color.Black.copy(alpha = 0.40f),
                            ),
                    )
                }
                if (wide) {
                    Column(modifier = Modifier.padding(start = 14.dp)) {
                        Text(
                            text = currentTrack.title,
                            style = VeluneType.TrackTitle,
                            color = VelunePalette.OnSurface,
                            maxLines = 1,
                        )
                        Text(
                            text = currentTrack.artistDisplay.ifBlank { "Unknown artist" },
                            style = VeluneType.Small,
                            color = VelunePalette.TextSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }

            // — Center: transport controls —
            Row(
                modifier = Modifier.weight(if (wide) 1.2f else 1f),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onToggleShuffle != null) {
                    TransportButton(
                        label = if (shuffleEnabled) "Shuffle on" else "Shuffle off",
                        onClick = onToggleShuffle,
                    ) { tint ->
                        ShuffleIcon(if (shuffleEnabled) VelunePalette.Accent else tint)
                    }
                }
                TransportButton("Previous track", onSkipPrevious) { tint -> PrevGlyph(tint) }
                PlayPauseButton(barGlyphFor(playbackState), onTogglePlay)
                TransportButton("Next track", onSkipNext) { tint -> NextGlyph(tint) }
                if (onCycleRepeat != null) {
                    TransportButton(
                        label = when (repeatMode) {
                            RepeatMode.OFF -> "Repeat off"
                            RepeatMode.ALL -> "Repeat all"
                            RepeatMode.ONE -> "Repeat one"
                        },
                        onClick = onCycleRepeat,
                    ) { tint ->
                        RepeatIcon(
                            if (repeatMode == RepeatMode.OFF) tint else VelunePalette.Accent,
                            one = repeatMode == RepeatMode.ONE,
                        )
                    }
                }
            }

            // — Right: timeline + volume —
            val rightModifier = if (wide) Modifier.weight(1f) else Modifier
            Row(
                modifier = rightModifier,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProgressGroup(
                    progress = progress,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    onSeek = onSeek,
                    modifier = if (wide) Modifier.weight(1f) else Modifier,
                    railWidth = if (wide) null else if (narrow) 100.dp else 160.dp,
                )
                if (!narrow) {
                    VolumeControl(
                        volume = volume,
                        onVolumeChange = onVolumeChange,
                        modifier = Modifier.padding(start = 14.dp),
                    )
                }
            }
        }
    }
}

private fun trackHue(track: DesktopTrack): Float =
    (track.id.hashCode().toInt() % 360).toFloat().absoluteValue

/** Localhost .progress-wrap: mono timestamps around a 4dp rail; volt fill on hover. */
@Composable
private fun ProgressGroup(
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    railWidth: Dp? = null,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = formatTime(positionMs),
            style = VeluneType.Timestamp,
            color = VelunePalette.TextTertiary,
        )
        ProgressRail(
            progress = progress,
            enabled = durationMs > 0,
            onSeekFraction = { fraction ->
                if (durationMs > 0) onSeek((fraction * durationMs.toFloat()).toLong())
            },
            modifier = Modifier
                .then(if (railWidth != null) Modifier.width(railWidth) else Modifier.weight(1f)),
        )
        Text(
            text = formatTime(durationMs),
            style = VeluneType.Timestamp,
            color = VelunePalette.TextTertiary,
        )
    }
}

/**
 * Thin progress rail (localhost .progress-rail/.progress-fill): 4dp track, muted fill that
 * turns volt on hover, click/drag to seek. No thumb and no width transition — playback
 * position updates flow from the engine, as before.
 */
@Composable
private fun ProgressRail(
    progress: Float,
    enabled: Boolean,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val fraction = progress.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .height(16.dp)
            .hoverable(interactionSource)
            .pointerInput(enabled) {
                detectTapGestures { offset ->
                    if (enabled) onSeekFraction(offset.x / size.width)
                }
            }
            .pointerInput(enabled) {
                detectDragGestures { change, _ ->
                    if (enabled) onSeekFraction(change.position.x / size.width)
                }
            }
            .semantics { contentDescription = "Playback position" },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(VelunePalette.SurfaceRaised, PillShape),
        )
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .height(4.dp)
                .background(
                    color = if (hovered) VelunePalette.Accent else VelunePalette.TextTertiary,
                    shape = PillShape,
                ),
        )
    }
}

private fun formatTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0)) / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

/** Shared volume icon + slider; the expanded player passes [fillWidth] to stretch the slider. */
@Composable
internal fun VolumeControl(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Canvas(modifier = Modifier.size(18.dp)) {
            val w = size.width
            val h = size.height
            drawRect(
                color = VelunePalette.TextSecondary,
                topLeft = Offset(w * 0.12f, h * 0.36f),
                size = Size(w * 0.16f, h * 0.28f),
            )
            drawPath(
                color = VelunePalette.TextSecondary,
                path = Path().apply {
                    moveTo(w * 0.28f, h * 0.5f)
                    lineTo(w * 0.52f, h * 0.24f)
                    lineTo(w * 0.52f, h * 0.76f)
                    close()
                },
                style = Stroke(width = 2.dp.toPx()),
            )
            drawLine(
                color = VelunePalette.TextSecondary,
                start = Offset(w * 0.66f, h * 0.42f),
                end = Offset(w * 0.74f, h * 0.5f),
                strokeWidth = 2.dp.toPx(),
            )
            drawLine(
                color = VelunePalette.TextSecondary,
                start = Offset(w * 0.66f, h * 0.58f),
                end = Offset(w * 0.74f, h * 0.5f),
                strokeWidth = 2.dp.toPx(),
            )
        }
        Slider(
            value = volume,
            onValueChange = onVolumeChange,
            modifier = (if (fillWidth) Modifier.weight(1f) else Modifier.size(width = 96.dp, height = 28.dp))
                .height(28.dp)
                .semantics { contentDescription = "Volume" },
            colors = SliderDefaults.colors(
                activeTrackColor = VelunePalette.Accent,
                inactiveTrackColor = VelunePalette.Border,
                thumbColor = VelunePalette.Accent,
            ),
        )
    }
}

@Composable
private fun TransportButton(
    label: String,
    onClick: () -> Unit,
    glyph: @Composable (Color) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }
    val tint = if (hovered || pressed) VelunePalette.OnSurface else VelunePalette.TextSecondary

    Box(
        modifier = Modifier
            .size(38.dp)
            .background(
                when {
                    pressed -> VelunePalette.SurfaceElev
                    hovered -> VelunePalette.SurfaceRaised
                    else -> Color.Transparent
                },
                CircleShape,
            )
            .then(focusedRing(focused, CircleShape))
            .focusable(interactionSource = interactionSource)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        glyph(tint)
    }
}

/**
 * Circular play control (localhost .play-circle): volt disc in every state with obsidian
 * ink. Hover scale/brightness transitions belong to the localhost motion system and are
 * not ported — the desktop app keeps its instant hover states.
 */
@Composable
private fun PlayPauseButton(glyph: PlayGlyph, onToggle: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }
    val loading = glyph == PlayGlyph.LOADING

    Box(
        modifier = Modifier
            .padding(horizontal = 10.dp)
            .size(48.dp)
            .background(
                when {
                    loading -> VelunePalette.Accent
                    pressed -> VelunePalette.AccentPressed
                    hovered || focused -> VelunePalette.AccentHover
                    else -> VelunePalette.Accent
                },
                CircleShape,
            )
            .then(focusedRing(focused, CircleShape))
            .focusable(interactionSource = interactionSource)
            .onFocusChanged { focused = it.isFocused }
            .then(
                if (loading) Modifier
                else Modifier.clickable(interactionSource = interactionSource, indication = null, onClick = onToggle),
            )
            .semantics {
                contentDescription = when (glyph) {
                    PlayGlyph.PAUSE -> "Pause"
                    PlayGlyph.LOADING -> "Loading"
                    PlayGlyph.PLAY -> "Play"
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(18.dp)) {
            val w = size.width
            val h = size.height
            when (glyph) {
                PlayGlyph.PAUSE -> {
                    drawRect(VelunePalette.OnAccent, topLeft = Offset(w * 0.15f, 0f), size = Size(w * 0.26f, h))
                    drawRect(VelunePalette.OnAccent, topLeft = Offset(w * 0.59f, 0f), size = Size(w * 0.26f, h))
                }
                PlayGlyph.LOADING -> {
                    drawArc(
                        color = VelunePalette.OnAccent,
                        startAngle = -90f,
                        sweepAngle = 270f,
                        useCenter = false,
                        style = Stroke(width = 2.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                    )
                }
                PlayGlyph.PLAY -> {
                    drawPath(
                        color = VelunePalette.OnAccent,
                        path = Path().apply {
                            moveTo(w * 0.25f, h * 0.06f)
                            lineTo(w * 0.9f, h * 0.5f)
                            lineTo(w * 0.25f, h * 0.94f)
                            close()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PrevGlyph(color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        drawRect(color, topLeft = Offset(0f, 0f), size = Size(w * 0.14f, h))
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

@Composable
private fun NextGlyph(color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        drawRect(color, topLeft = Offset(w * 0.86f, 0f), size = Size(w * 0.14f, h))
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
