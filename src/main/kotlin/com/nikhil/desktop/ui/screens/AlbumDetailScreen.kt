package com.nikhil.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.music.DiscoveryAlbum
import com.nikhil.desktop.music.DiscoveryAlbumDetail
import com.nikhil.desktop.music.DiscoveryArtist
import com.nikhil.desktop.music.DiscoveryRepository
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.ui.DetailController
import com.nikhil.desktop.ui.actions.TrackActionHandlers
import com.nikhil.desktop.ui.actions.TrackActionsMenu
import com.nikhil.desktop.ui.components.ArtworkShape
import com.nikhil.desktop.ui.components.BackIcon
import com.nikhil.desktop.ui.components.IconButton
import com.nikhil.desktop.ui.components.NoticeBanner
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.components.SaveToggleButton
import com.nikhil.desktop.ui.components.SkeletonTrackList
import com.nikhil.desktop.ui.components.TrackArtwork
import com.nikhil.desktop.ui.components.TrackRow
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneSpacing
import com.nikhil.desktop.ui.theme.VeluneType

/** Badge label for the album header: provider album type when supplied, otherwise ALBUM. */
internal fun albumTypeLabel(albumType: String?): String =
    albumType?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } ?: "ALBUM"

/** Honest album metadata tokens; missing provider fields are omitted, never guessed. */
internal fun albumMetaParts(
    albumType: String?,
    releaseDate: String?,
    year: Int?,
    trackCount: Int?,
): List<String> = buildList {
    albumType?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
    (releaseDate?.trim()?.takeIf { it.isNotEmpty() } ?: year?.toString())?.let(::add)
    if (trackCount != null && trackCount > 0) {
        add("$trackCount ${if (trackCount == 1) "track" else "tracks"}")
    }
}

/**
 * Album detail shared by every entry point (Explore, Search, Home, Now Playing, artist
 * albums). Loads provider metadata + tracks with latest-wins cancellation, shows the
 * shared track rows/actions and honest loading, empty and error states.
 */
@Composable
fun AlbumDetailScreen(
    album: DiscoveryAlbum,
    repository: DiscoveryRepository,
    currentTrackId: String?,
    playbackState: PlaybackState,
    actions: TrackActionHandlers,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onShuffle: (List<DesktopTrack>) -> Unit,
    onBack: () -> Unit,
    onOpenArtist: (DiscoveryArtist) -> Unit,
    onShowLyrics: () -> Unit,
    isAlbumSaved: Boolean = false,
    onToggleAlbumSave: (DiscoveryAlbum) -> Unit = {},
    notice: String? = null,
    onDismissNotice: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val controller = remember(scope) { DetailController(scope) { id -> repository.albumDetail(id) } }
    val state by controller.state.collectAsState()
    LaunchedEffect(album.browseId) { controller.load(album.browseId) }
    DisposableEffect(Unit) { onDispose { controller.clear() } }

    val detail: DiscoveryAlbumDetail? = state.data
    val shownAlbum = detail?.album ?: album
    val tracks = detail?.tracks.orEmpty()
    val artists = detail?.artists.orEmpty()
    val meta = albumMetaParts(
        albumType = detail?.albumType,
        releaseDate = detail?.releaseDate,
        year = shownAlbum.year,
        trackCount = detail?.let { it.tracks.size },
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                icon = { BackIcon(it) },
                label = "Back",
                onClick = onBack,
            )
            Text(
                text = "Back",
                style = VeluneType.Body,
                color = VelunePalette.TextSecondary,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
        if (notice != null) {
            NoticeBanner(
                text = notice,
                onDismiss = onDismissNotice,
                modifier = Modifier.fillMaxWidth().padding(top = VeluneSpacing.md),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrackArtwork(
                url = shownAlbum.thumbnailUrl ?: album.thumbnailUrl,
                shape = ArtworkShape,
                modifier = Modifier.size(168.dp),
            )
            Column(modifier = Modifier.weight(1f).padding(start = 22.dp)) {
                Text(
                    text = albumTypeLabel(detail?.albumType),
                    style = VeluneType.Badge,
                    color = VelunePalette.Accent,
                )
                Text(
                    text = shownAlbum.title.ifBlank { album.title },
                    style = VeluneType.ScreenTitle,
                    color = VelunePalette.OnSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
                val linkableArtists = artists.filter { !it.id.isNullOrBlank() }
                when {
                    linkableArtists.isNotEmpty() -> Row(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        linkableArtists.forEachIndexed { index, artist ->
                            if (index > 0) {
                                Text(
                                    text = " \u00B7 ",
                                    style = VeluneType.Caption,
                                    color = VelunePalette.TextSecondary,
                                )
                            }
                            ArtistLink(artist = artist, onClick = { onOpenArtist(artist) })
                        }
                        val unlinked = artists.filter { it.id.isNullOrBlank() }
                        if (unlinked.isNotEmpty()) {
                            Text(
                                text = " \u00B7 " + unlinked.joinToString(", ") { it.name },
                                style = VeluneType.Caption,
                                color = VelunePalette.TextSecondary,
                            )
                        }
                    }
                    !shownAlbum.artistName.isNullOrBlank() -> Text(
                        text = shownAlbum.artistName,
                        style = VeluneType.Caption,
                        color = VelunePalette.TextSecondary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta.joinToString(" \u00B7 "),
                        style = VeluneType.Caption,
                        color = VelunePalette.TextSecondary,
                        modifier = Modifier.padding(top = if (artists.isEmpty() && shownAlbum.artistName.isNullOrBlank()) 8.dp else 4.dp),
                    )
                }
                Row(
                    modifier = Modifier.padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PillButton(
                        text = "Play all",
                        primary = true,
                        enabled = tracks.isNotEmpty(),
                        onClick = { tracks.firstOrNull()?.let { onPlayTrack(it, tracks) } },
                    )
                    PillButton(
                        text = "Shuffle",
                        enabled = tracks.isNotEmpty(),
                        onClick = { onShuffle(tracks) },
                    )
                    PillButton(
                        text = if (isAlbumSaved) "Saved" else "Save album",
                        onClick = { onToggleAlbumSave(shownAlbum) },
                    )
                }
            }
        }

        when {
            state.loading && detail == null -> {
                SectionHeading(label = "Tracks", subtle = "YouTube Music")
                SkeletonTrackList(count = 7, showIndex = true, showTrailingPill = true)
            }
            state.error != null -> DetailMessage(
                title = "Album didn't load",
                description = state.error ?: "YouTube Music could not be reached.",
                actionLabel = "Retry",
                onAction = controller::retry,
            )
            tracks.isEmpty() -> DetailMessage(
                title = "No tracks in this album",
                description = "YouTube Music returned no playable tracks for this album. It may be empty or temporarily unreachable.",
                actionLabel = "Retry",
                onAction = controller::retry,
            )
            else -> {
                SectionHeading(label = "Tracks", subtle = "${tracks.size} on YouTube Music")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tracks.forEachIndexed { index, track ->
                        val isCurrent = track.id == currentTrackId
                        TrackRow(
                            track = track,
                            index = index,
                            isCurrent = isCurrent,
                            playbackState = playbackState,
                            onPlay = { onPlayTrack(track, tracks) },
                            trailing = {
                                SaveToggleButton(
                                    isSaved = track.id in actions.savedIds,
                                    onToggle = { actions.onToggleSave(track) },
                                )
                                TrackActionsMenu(
                                    track = track,
                                    actions = actions,
                                    isCurrent = isCurrent,
                                    onShowLyrics = onShowLyrics,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistLink(
    artist: DiscoveryArtist,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    Text(
        text = artist.name,
        style = VeluneType.Caption,
        color = if (hovered) VelunePalette.Accent else VelunePalette.OnSurface,
        modifier = Modifier
            .hoverable(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .semantics { contentDescription = "Open artist ${artist.name}" },
    )
}

/** Honest empty/error tile shared by album and artist detail pages. */
@Composable
internal fun DetailMessage(
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 300.dp)
            .padding(top = 24.dp)
            .background(VelunePalette.SurfaceMid, RoundedCornerShape(12.dp))
            .border(1.dp, VelunePalette.BorderSoft, RoundedCornerShape(12.dp))
            .padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EmptyState(title = title, description = description)
        if (actionLabel != null) {
            PillButton(text = actionLabel, primary = true, onClick = onAction)
        }
    }
}
