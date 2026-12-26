package com.nikhil.desktop.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneRadius
import com.nikhil.desktop.ui.theme.VeluneSizing
import com.nikhil.desktop.ui.theme.VeluneSpacing
import kotlin.math.ceil

/** Shared skeleton/shimmer dimensions; kept next to the composables so tests can pin them. */
object SkeletonSpec {
    /** Matches HomeScreen shelf track card width and HomeLayout/ShelfArtistCard. */
    val shelfTrackCardWidth: Dp = 156.dp
    val shelfArtistCardWidth: Dp = 136.dp
    val rowArtwork: Dp = VeluneSizing.trackArtwork
    val rowPlayDisc: Dp = 30.dp
    val gridGap: Dp = 20.dp
    val shelfGap: Dp = 16.dp
    val shimmerPeriodMs: Int = 1300
    val shimmerBandFraction: Float = 0.6f

    /** Rows of skeleton grid cells needed for [itemCount] items across [columns] columns. */
    fun gridRows(itemCount: Int, columns: Int): Int {
        if (itemCount <= 0 || columns <= 0) return 0
        return ceil(itemCount / columns.toFloat()).toInt()
    }
}

/**
 * Shared shimmer band math: a band of [bandFraction] of the box width sweeps from fully off
 * the left edge at progress 0 to fully off the right edge at progress 1.
 */
internal fun shimmerBandStart(boxWidth: Float, progress: Float, bandFraction: Float): Float {
    val band = boxWidth * bandFraction
    return -band + (boxWidth + band) * progress.coerceIn(0f, 1f)
}

private class ShimmerActivity {
    var subscribers by mutableIntStateOf(0)
    fun subscribe() { subscribers++ }
    fun unsubscribe() { if (subscribers > 0) subscribers-- }
}

private val LocalShimmerActivity = staticCompositionLocalOf { ShimmerActivity() }
private val LocalShimmerProgress = staticCompositionLocalOf<() -> Float> { { 0f } }

/** Whether the platform/user asked for reduced motion. Read once; overridable for tests. */
fun systemReducedMotion(): Boolean =
    System.getProperty("velune.reducedMotion")?.equals("true", ignoreCase = true) == true ||
        System.getenv("VELUNE_REDUCED_MOTION") == "1"

/**
 * Owns the single shimmer clock for the whole app. The clock only runs while at least one
 * visible skeleton is composed; when the last one leaves composition (or is scrolled off
 * screen) the loop is cancelled. Reduced motion keeps a static, unanimated placeholder.
 */
@Composable
fun ShimmerHost(
    reducedMotion: Boolean = remember { systemReducedMotion() },
    content: @Composable () -> Unit,
) {
    val activity = remember { ShimmerActivity() }
    val progress = remember { Animatable(0f) }
    val active = activity.subscribers > 0 && !reducedMotion
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        while (true) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(SkeletonSpec.shimmerPeriodMs, easing = LinearEasing))
        }
    }
    CompositionLocalProvider(
        LocalShimmerActivity provides activity,
        LocalShimmerProgress provides { progress.value },
        content = content,
    )
}

/** Base charcoal placeholder with the shared, low-contrast shimmer sweep. */
@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(VeluneRadius.chip),
) {
    val activity = LocalShimmerActivity.current
    val progress = LocalShimmerProgress.current
    val windowSize = LocalWindowInfo.current.containerSize
    var visible by remember { mutableStateOf(true) }
    DisposableEffect(activity, visible) {
        if (visible) activity.subscribe()
        onDispose { if (visible) activity.unsubscribe() }
    }
    Box(
        modifier = modifier
            .clip(shape)
            .onGloballyPositioned { coords ->
                val bounds = coords.boundsInWindow()
                val shown = bounds.width > 0f && bounds.height > 0f &&
                    bounds.right > 0f && bounds.bottom > 0f &&
                    bounds.left < windowSize.width && bounds.top < windowSize.height
                if (shown != visible) visible = shown
            }
            .drawBehind {
                drawRect(VelunePalette.SkeletonBase)
                val p = progress()
                if (p > 0f && p < 1f) {
                    val band = size.width * SkeletonSpec.shimmerBandFraction
                    val start = shimmerBandStart(size.width, p, SkeletonSpec.shimmerBandFraction)
                    drawRect(
                        Brush.horizontalGradient(
                            colors = listOf(
                                VelunePalette.SkeletonBase,
                                VelunePalette.SkeletonHighlight,
                                VelunePalette.SkeletonBase,
                            ),
                            startX = start,
                            endX = start + band,
                        ),
                    )
                }
            },
    )
}

@Composable
fun SkeletonText(
    width: Dp,
    height: Dp = 12.dp,
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(VeluneRadius.chip),
) {
    SkeletonBox(modifier = modifier.width(width).height(height), shape = shape)
}

/** Text-line width relative to the available column width, for titles/subtitles. */
@Composable
fun SkeletonLine(
    fraction: Float,
    height: Dp = 12.dp,
    modifier: Modifier = Modifier,
) {
    SkeletonBox(
        modifier = modifier
            .fillMaxWidth(fraction.coerceIn(0.05f, 1f))
            .height(height),
    )
}

@Composable
fun SkeletonSectionHeader(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 28.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        SkeletonText(width = 150.dp, height = 16.dp)
        SkeletonText(width = 82.dp, height = 10.dp)
    }
}

/**
 * Mirrors HomeTrackCard / DesktopTrackCard geometry: square artwork, title/artist lines,
 * and an action menu slot (default) or an action pill below the text ([actionBelow]).
 */
@Composable
fun SkeletonTrackCard(
    modifier: Modifier = Modifier,
    showActionSlot: Boolean = true,
    actionBelow: Boolean = false,
) {
    Column(modifier = modifier) {
        SkeletonBox(
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            shape = ArtworkShape,
        )
        if (actionBelow) {
            Box(Modifier.padding(top = 12.dp)) { SkeletonLine(0.72f, height = 11.dp) }
            Box(Modifier.padding(top = 4.dp)) { SkeletonLine(0.48f, height = 10.dp) }
            Box(Modifier.padding(top = 8.dp)) {
                SkeletonBox(Modifier.width(58.dp).height(26.dp), CircleShape)
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = androidx.compose.ui.Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Box(Modifier.padding(top = 4.dp)) { SkeletonLine(0.72f, height = 11.dp) }
                    Box(Modifier.padding(top = 3.dp)) { SkeletonLine(0.48f, height = 10.dp) }
                }
                if (showActionSlot) {
                    Box(Modifier.size(28.dp)) {
                        SkeletonBox(Modifier.size(16.dp).align(androidx.compose.ui.Alignment.Center), CircleShape)
                    }
                }
            }
        }
    }
}

/** Mirrors AlbumCard geometry: square artwork + title/subtitle lines. */
@Composable
fun SkeletonAlbumCard(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        SkeletonBox(
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            shape = ArtworkShape,
        )
        Box(Modifier.padding(top = 10.dp)) { SkeletonLine(0.78f, height = 13.dp) }
        Box(Modifier.padding(top = 3.dp)) { SkeletonLine(0.52f, height = 10.dp) }
    }
}

/** Mirrors ArtistCard geometry: 6dp-inset circular artwork + name/subtitle lines. */
@Composable
fun SkeletonArtistCard(modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .padding(6.dp),
        ) {
            SkeletonBox(Modifier.matchParentSize(), CircleShape)
        }
        Box(Modifier.padding(top = VeluneSpacing.sm)) { SkeletonLine(0.75f, height = 13.dp) }
        Box(Modifier.padding(top = VeluneSpacing.xxs)) { SkeletonLine(0.45f, height = 10.dp) }
    }
}

/** Mirrors TrackRow geometry (58dp tall: 42dp artwork + 8dp vertical padding). */
@Composable
fun SkeletonTrackRow(
    modifier: Modifier = Modifier,
    showIndex: Boolean = false,
    showTrailingPill: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(VelunePalette.SurfaceMid, RowShape)
            .border(VeluneSizing.border, VelunePalette.BorderSoft, RowShape)
            .padding(horizontal = 14.dp, vertical = VeluneSpacing.sm),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        if (showIndex) {
            Box(Modifier.width(26.dp)) { SkeletonText(width = 16.dp, height = 9.dp) }
        }
        SkeletonBox(
            modifier = Modifier.size(SkeletonSpec.rowArtwork),
            shape = ArtworkShape,
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = VeluneSpacing.md)) {
            SkeletonLine(0.46f, height = 12.dp)
            Box(Modifier.padding(top = 5.dp)) { SkeletonLine(0.30f, height = 10.dp) }
        }
        SkeletonText(width = 30.dp, height = 9.dp, modifier = Modifier.padding(end = 10.dp))
        if (showTrailingPill) {
            SkeletonBox(modifier = Modifier.padding(end = 10.dp).width(58.dp).height(26.dp), shape = CircleShape)
        }
        SkeletonBox(modifier = Modifier.size(SkeletonSpec.rowPlayDisc), shape = CircleShape)
    }
}

/** Mirrors LibraryRow / PlaylistRow / StatRow panel geometry. */
@Composable
fun SkeletonListRow(
    modifier: Modifier = Modifier,
    trailingWidth: Dp = 64.dp,
    showTrailing: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(VelunePalette.SurfaceMid, RoundedCornerShape(VeluneRadius.row))
            .border(VeluneSizing.border, VelunePalette.BorderSoft, RoundedCornerShape(VeluneRadius.row))
            .padding(horizontal = VeluneSpacing.lg, vertical = VeluneSpacing.md),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = VeluneSpacing.lg)) {
            SkeletonLine(0.40f, height = 12.dp)
            Box(Modifier.padding(top = 6.dp)) { SkeletonLine(0.22f, height = 10.dp) }
        }
        if (showTrailing) {
            SkeletonBox(
                modifier = Modifier.width(trailingWidth).height(26.dp),
                shape = CircleShape,
            )
        }
    }
}

/** Grid of skeleton cells with the exact 20dp gaps used by ResponsiveGrid. */
@Composable
fun SkeletonGrid(
    columns: Int,
    rows: Int,
    modifier: Modifier = Modifier,
    cell: @Composable (index: Int) -> Unit,
) {
    if (columns <= 0 || rows <= 0) return
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SkeletonSpec.gridGap),
    ) {
        repeat(rows) { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SkeletonSpec.gridGap),
            ) {
                repeat(columns) { col ->
                    Box(modifier = Modifier.weight(1f)) { cell(row * columns + col) }
                }
            }
        }
    }
}

/** Vertical list of skeleton rows with the 8dp gap used by track/playlist lists. */
@Composable
fun SkeletonList(
    count: Int,
    modifier: Modifier = Modifier,
    item: @Composable (index: Int) -> Unit,
) {
    if (count <= 0) return
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(VeluneSpacing.sm),
    ) {
        repeat(count) { index -> item(index) }
    }
}

/**
 * Horizontal shelf of fixed-width track cards. Clipped (not scrollable) because it is a
 * loading placeholder; card width matches HomeScreen's shelf cards.
 */
@Composable
fun SkeletonTrackShelf(
    modifier: Modifier = Modifier,
    count: Int = 6,
    cardWidth: Dp = SkeletonSpec.shelfTrackCardWidth,
) {
    Box(modifier = modifier.fillMaxWidth().clipToBounds()) {
        Row(horizontalArrangement = Arrangement.spacedBy(SkeletonSpec.shelfGap)) {
            repeat(count) { SkeletonTrackCard(modifier = Modifier.width(cardWidth)) }
        }
    }
}

/** Horizontal shelf of circular artist-card placeholders. */
@Composable
fun SkeletonArtistShelf(
    modifier: Modifier = Modifier,
    count: Int = 6,
    cardWidth: Dp = SkeletonSpec.shelfArtistCardWidth,
) {
    Box(modifier = modifier.fillMaxWidth().clipToBounds()) {
        Row(horizontalArrangement = Arrangement.spacedBy(SkeletonSpec.shelfGap)) {
            repeat(count) { SkeletonArtistCard(modifier = Modifier.width(cardWidth)) }
        }
    }
}

/** Neutral loading list used while playlist / album / library rows are fetched. */
@Composable
fun SkeletonTrackList(
    modifier: Modifier = Modifier,
    count: Int = 6,
    showIndex: Boolean = false,
    showTrailingPill: Boolean = false,
) {
    SkeletonList(count = count, modifier = modifier) {
        SkeletonTrackRow(showIndex = showIndex, showTrailingPill = showTrailingPill)
    }
}
