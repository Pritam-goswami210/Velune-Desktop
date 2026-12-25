package com.nikhil.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.storage.LibraryData
import com.nikhil.desktop.storage.VeluneStore
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.components.PillShape
import com.nikhil.desktop.ui.components.focusedRing
import com.nikhil.desktop.ui.layout.ResponsiveGrid
import com.nikhil.desktop.ui.layout.columnsFor
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneType

/**
 * Library screen (plan §3.2): Songs / Albums / Artists / Playlists tabs backed by the
 * persistent [VeluneStore]. Shows the shared empty state when a tab has no entries.
 */
@Composable
fun LibraryScreen(
    windowWidth: Dp,
    data: LibraryData,
    store: VeluneStore,
    currentTrackId: String?,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onPlayList: (List<DesktopTrack>) -> Unit,
    playbackState: PlaybackState = PlaybackState.Idle,
    modifier: Modifier = Modifier,
) {
    // Albums/Artists tabs were removed: nothing in the UI can save albums or follow artists,
    // so those tabs could never populate. Songs and Playlists are fully functional.
    val tabs = listOf("Songs", "Playlists")
    var selectedTab by remember { mutableStateOf(tabs.first()) }

    val savedSongs = remember(data.savedTracks, data.tracks) {
        data.savedTracks.asReversed().mapNotNull { data.tracks[it.trackId] }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = "Library", style = VeluneType.ScreenTitle, color = VelunePalette.OnSurface)
            if (selectedTab == "Songs" && savedSongs.isNotEmpty()) {
                PillButton(
                    text = "Play all",
                    onClick = { onPlayList(savedSongs) },
                    primary = true,
                )
            }
        }
        Row(
            modifier = Modifier.padding(top = 10.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            tabs.forEach { tab ->
                LibraryTab(tab = tab, isSelected = tab == selectedTab, onSelect = { selectedTab = tab })
            }
        }

        when (selectedTab) {
            "Songs" -> {
                if (savedSongs.isEmpty()) {
                    LibraryEmpty(
                        title = "Your library is quiet",
                        description = "Save a song from search results or history and it appears here.",
                    )
                } else {
                    ResponsiveGrid(
                        columns = columnsFor(windowWidth),
                        itemCount = savedSongs.size,
                    ) { index ->
                        val track = savedSongs[index]
                        DesktopTrackCard(
                            track = track,
                            isCurrent = track.id == currentTrackId,
                            playbackState = playbackState,
                            onPlay = { onPlayTrack(track, savedSongs) },
                            actions = {
                                PillButton(
                                    text = "Remove",
                                    compact = true,
                                    onClick = { store.removeTrack(track.id) },
                                )
                            },
                        )
                    }
                }
            }
            else -> {
                val playlists = data.playlists
                if (playlists.isEmpty()) {
                    LibraryEmpty(
                        title = "No playlists yet",
                        description = "Create a playlist on the Playlists screen, then add tracks from your queue or library.",
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        playlists.asReversed().forEach { playlist ->
                            val tracks = playlist.trackIds.mapNotNull { data.tracks[it] }
                            LibraryRow(
                                title = playlist.name,
                                subtitle = "${playlist.trackIds.size} ${if (playlist.trackIds.size == 1) "track" else "tracks"}",
                            ) {
                                PillButton(
                                    text = "Play",
                                    compact = true,
                                    primary = true,
                                    enabled = tracks.isNotEmpty(),
                                    onClick = { onPlayList(tracks) },
                                )
                                PillButton(
                                    text = "Delete",
                                    compact = true,
                                    onClick = { store.deletePlaylist(playlist.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryEmpty(title: String, description: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 340.dp),
        contentAlignment = Alignment.Center,
    ) {
        EmptyState(title = title, description = description)
    }
}

@Composable
private fun LibraryRow(
    title: String,
    subtitle: String,
    actions: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(VelunePalette.SurfaceMid, RoundedCornerShape(10.dp))
            .border(1.dp, VelunePalette.BorderSoft, RoundedCornerShape(10.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(
                text = title,
                style = VeluneType.BodyBold,
                color = VelunePalette.OnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = VeluneType.Small,
                color = VelunePalette.TextSecondary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            actions()
        }
    }
}

/**
 * Library tab pill (localhost .tab): 13/600, --border-soft outline, volt fill when active,
 * --hover surface on hover. Instant state swaps — no ported CSS transitions.
 */
@Composable
private fun LibraryTab(
    tab: String,
    isSelected: Boolean,
    onSelect: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }

    val borderColor = when {
        isSelected -> VelunePalette.Accent
        hovered -> VelunePalette.Border
        else -> VelunePalette.BorderSoft
    }

    Box(
        modifier = Modifier
            .background(
                color = when {
                    isSelected -> VelunePalette.Accent
                    hovered -> VelunePalette.SurfaceRaised
                    else -> Color.Transparent
                },
                shape = PillShape,
            )
            .border(1.dp, borderColor, PillShape)
            .then(focusedRing(focused))
            .focusable(interactionSource = interactionSource)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onSelect)
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .semantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = tab,
            style = if (isSelected) VeluneType.Tab.copy(fontWeight = FontWeight.Bold) else VeluneType.Tab,
            color = if (isSelected) VelunePalette.OnAccent else VelunePalette.TextSecondary,
        )
    }
}

/**
 * Shared empty state (localhost .empty-state): 80dp rounded glyph tile, 18/700 title,
 * 14px secondary description. Public so search results and placeholder destinations
 * can reuse it, as planned in VELUNE_DESKTOP_DESIGN_PLAN.md §3.2/§6.
 */
@Composable
fun EmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .semantics {}
            .padding(horizontal = 24.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .background(VelunePalette.SurfaceMid, RoundedCornerShape(20.dp))
                .border(1.dp, VelunePalette.BorderSoft, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center,
        ) {
            // Localhost .empty-glyph music note (24-unit viewBox, rendered at 32dp)
            Canvas(modifier = Modifier.size(32.dp)) {
                val u = size.minDimension / 24f
                fun pt(x: Float, y: Float) = Offset(x * u, y * u)
                val stroke = 2.dp.toPx()
                val s = VelunePalette.TextSecondary
                drawLine(s, pt(9f, 16.5f), pt(9f, 6f), stroke, StrokeCap.Round)
                drawLine(s, pt(9f, 6f), pt(18f, 4f), stroke, StrokeCap.Round)
                drawLine(s, pt(18f, 4f), pt(18f, 13f), stroke, StrokeCap.Round)
                drawOval(
                    color = s,
                    topLeft = pt(4.6f, 14.6f),
                    size = Size(4.4f * u, 3.8f * u),
                )
                drawOval(
                    color = s,
                    topLeft = pt(13.6f, 11.1f),
                    size = Size(4.4f * u, 3.8f * u),
                )
            }
        }
        Text(
            text = title,
            style = VeluneType.Subheading,
            color = VelunePalette.OnSurface,
            modifier = Modifier.padding(top = 16.dp),
        )
        Text(
            text = description,
            style = VeluneType.Caption,
            color = VelunePalette.TextSecondary,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}
