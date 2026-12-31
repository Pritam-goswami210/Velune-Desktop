package com.nikhil.desktop.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nikhil.desktop.lyrics.LrcLine
import com.nikhil.desktop.lyrics.LyricsController
import com.nikhil.desktop.lyrics.LyricsUi
import com.nikhil.desktop.lyrics.currentLineIndexFor
import com.nikhil.desktop.lyrics.lyricsTrackKey
import com.nikhil.desktop.lyrics.parseLrc
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.ui.components.AmbientMode
import com.nikhil.desktop.ui.components.CloseIcon
import com.nikhil.desktop.ui.components.DynamicBackdrop
import com.nikhil.desktop.ui.components.IconButton
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.components.SkeletonLine
import com.nikhil.desktop.ui.components.focusedRing
import com.nikhil.desktop.ui.components.rememberAmbientArtwork
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneType
import kotlin.math.abs
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/**
 * Immersive Lyrics screen for the current track.
 * Uses the same artwork-driven dynamic background as Now Playing, centres a comfortably
 * wide lyrics column, highlights the active timed line with smooth size/colour/opacity
 * transitions and auto-scrolls it toward the vertical centre. Clicking a timed line seeks
 * playback. Untimed lyrics are shown as a polished static reading view — no timings are
 * ever invented. Stale lyrics are cleared when the track changes; nothing is fabricated.
 */
@Composable
fun LyricsScreen(
    controller: LyricsController,
    currentTrack: DesktopTrack?,
    positionMs: Long,
    playbackState: PlaybackState = PlaybackState.Idle,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onSeek: (Long) -> Unit = {},
) {
    val trackKey = remember(currentTrack) { currentTrack?.let(::lyricsTrackKey) }
    val rawState by controller.state.collectAsState()
    val ambience = rememberAmbientArtwork(currentTrack)

    // Request lyrics as a side effect of the exact track identity changing; never during composition.
    LaunchedEffect(trackKey) {
        if (currentTrack != null) {
            controller.request(currentTrack)
        } else {
            controller.clear()
        }
    }

    // Only trust controller state that belongs to this exact recording. Anything else is treated
    // as loading for the new track — previous lyrics can never flash while the new request runs.
    val uiState: LyricsUi = when {
        currentTrack == null -> LyricsUi.Idle
        trackKey != null && rawState.trackKey == trackKey -> rawState
        else -> LyricsUi.Pending(trackKey.orEmpty())
    }

    val sourceLabel = (uiState as? LyricsUi.Available)?.result?.let { result ->
        if (!result.synced.isNullOrBlank()) "${result.source} · synced" else result.source
    }

    Box(modifier = modifier.fillMaxSize()) {
        DynamicBackdrop(
            artwork = ambience,
            modifier = Modifier.matchParentSize(),
            mode = AmbientMode.Lyrics,
            intensity = 0.9f,
        )
        Column(modifier = Modifier.fillMaxSize()) {
            // Minimal header: the persistent playback bar already carries track identity.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 28.dp, top = 16.dp, end = 24.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "LYRICS",
                    style = VeluneType.Badge,
                    color = VelunePalette.TextTertiary,
                    modifier = Modifier.weight(1f),
                )
                if (sourceLabel != null) {
                    Text(
                        text = sourceLabel,
                        style = VeluneType.Timestamp,
                        color = VelunePalette.TextTertiary,
                        maxLines = 1,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                }
                IconButton(
                    icon = { CloseIcon(it) },
                    label = "Close lyrics",
                    onClick = onClose,
                )
            }

            // Body fills the remaining height; only the lyrics column scrolls.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                when (val currentUiState = uiState) {
                    is LyricsUi.Idle -> LyricsEmpty(
                        title = "Nothing playing",
                        description = "Play a track to see its lyrics.",
                    )
                    is LyricsUi.Pending -> LyricsLoading()
                    is LyricsUi.NotFound -> LyricsEmpty(
                        title = "No matching lyrics",
                        description = "No reliable lyrics match was found for “${currentTrack?.title.orEmpty()}”.",
                        onRetry = { currentTrack?.let { controller.request(it) } },
                    )
                    is LyricsUi.Available -> {
                        val result = currentUiState.result
                        val timedLines = remember(result.synced) { result.synced?.let(::parseLrc).orEmpty() }
                        if (timedLines.isNotEmpty()) {
                            TimedLyricsView(
                                lines = timedLines,
                                positionMs = positionMs,
                                onSeek = onSeek,
                            )
                        } else {
                            PlainLyricsView(text = result.plain)
                        }
                    }
                    is LyricsUi.Error -> LyricsEmpty(
                        title = "Lyrics unavailable",
                        description = currentUiState.message,
                        onRetry = { currentTrack?.let { controller.request(it) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun LyricsLoading() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SkeletonLine(fraction = 0.42f, height = 22.dp)
            repeat(7) { index ->
                SkeletonLine(fraction = if (index % 3 == 2) 0.58f else 0.82f, height = 16.dp)
            }
        }
    }
}

@Composable
private fun LyricsEmpty(
    title: String,
    description: String,
    onRetry: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            EmptyState(title = title, description = description)
            if (onRetry != null) {
                PillButton(text = "Try again", compact = true, onClick = onRetry)
            }
        }
    }
}

/** Polished static reading view for untimed lyrics: centred, comfortable measure, no fake sync. */
@Composable
private fun PlainLyricsView(text: String) {
    val scrollState = rememberScrollState()
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val spacerHeight = with(density) { (constraints.maxHeight * 0.18f).toDp() }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(spacerHeight))
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                text.lines().forEach { line ->
                    if (line.isBlank()) {
                        Spacer(Modifier.height(18.dp))
                    } else {
                        Text(
                            text = line,
                            style = VeluneType.Body.copy(
                                fontSize = 18.sp,
                                lineHeight = 30.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = VelunePalette.OnSurface.copy(alpha = 0.88f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(spacerHeight + 24.dp))
        }
    }
}

/**
 * Timed lyrics view with current-line emphasis, smooth opacity/colour/size transitions,
 * centred auto-scroll and click-to-seek. The active line is always derived from the real
 * playback position (binary lookup over parsed timestamps), so seeking, pausing and track
 * changes never accumulate an out-of-sync counter.
 */
@Composable
private fun TimedLyricsView(
    lines: List<LrcLine>,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentIndex = remember(positionMs, lines) { currentLineIndexFor(lines, positionMs) }
    val scrollState = remember(lines) { ScrollState(0) }
    val centers = remember(lines) { mutableStateMapOf<Int, Float>() }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val viewportPx = constraints.maxHeight.toFloat()
        val spacerHeight = with(density) { (viewportPx * 0.36f).toDp() }

        LaunchedEffect(currentIndex, lines, viewportPx) {
            if (lines.isEmpty()) return@LaunchedEffect
            if (currentIndex < 0) {
                scrollState.animateScrollTo(0, tween(320, easing = FastOutSlowInEasing))
                return@LaunchedEffect
            }
            val center = snapshotFlow { centers[currentIndex] }.filterNotNull().first()
            val target = (center - viewportPx / 2f).toInt().coerceIn(0, scrollState.maxValue)
            // Keep scroll tracking short enough that fast successive lines never leave the
            // active line behind the audio (a long tween gets cancelled before it arrives).
            scrollState.animateScrollTo(target, tween(300, easing = FastOutSlowInEasing))
        }

        // Lines are direct children of the scroll container so `positionInParent()` is the
        // scroll-content coordinate (including the top spacer) used for centring.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(spacerHeight))
            lines.forEachIndexed { index, line ->
                val lineWidth = Modifier
                    .widthIn(max = 820.dp)
                    .fillMaxWidth()
                if (line.text.isBlank()) {
                    Spacer(modifier = lineWidth.height(18.dp))
                } else {
                    val distance = if (currentIndex < 0) 99 else abs(index - currentIndex)
                    LyricsLine(
                        text = line.text,
                        isCurrent = index == currentIndex,
                        distance = distance,
                        onLineClick = { onSeek(line.offsetMs.coerceAtLeast(0L)) },
                        modifier = lineWidth.onGloballyPositioned { coordinates ->
                            val y = coordinates.positionInParent().y + coordinates.size.height / 2f
                            if (centers[index] != y) centers[index] = y
                        },
                    )
                }
            }
            Spacer(Modifier.height(spacerHeight))
        }
    }
}

@Composable
private fun LyricsLine(
    text: String,
    isCurrent: Boolean,
    distance: Int,
    onLineClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val emphasis by animateFloatAsState(
        targetValue = if (isCurrent) 1f else 0f,
        animationSpec = tween(360, easing = FastOutSlowInEasing),
        label = "lyricEmphasis",
    )
    val alpha by animateFloatAsState(
        targetValue = when {
            isCurrent -> 1f
            distance <= 1 -> 0.72f
            distance <= 3 -> 0.56f
            else -> 0.44f
        },
        animationSpec = tween(360),
        label = "lyricAlpha",
    )
    val color by animateColorAsState(
        targetValue = if (isCurrent) VelunePalette.Accent else VelunePalette.OnSurface,
        animationSpec = tween(320),
        label = "lyricColor",
    )
    val sizeSp = 21f + 11f * emphasis
    Text(
        text = text,
        color = color.copy(alpha = alpha),
        fontSize = sizeSp.sp,
        lineHeight = (sizeSp * 1.42f).sp,
        fontFamily = VeluneType.Default,
        fontWeight = FontWeight((500 + (300 * emphasis).toInt()).coerceIn(100, 900)),
        textAlign = TextAlign.Center,
        modifier = modifier
            .padding(vertical = 10.dp, horizontal = 8.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onLineClick,
            )
            .then(focusedRing(focused, RoundedCornerShape(10.dp)))
            .semantics { contentDescription = "Lyrics line: $text. Click to seek." },
        maxLines = Int.MAX_VALUE,
    )
}
