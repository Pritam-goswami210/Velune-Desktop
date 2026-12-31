package com.nikhil.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.music.DiscoveryAlbum
import com.nikhil.desktop.music.DiscoveryArtist
import com.nikhil.desktop.music.MusicPlaylistResult
import com.nikhil.desktop.music.MusicSearchResults
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.ui.actions.TrackActionHandlers
import com.nikhil.desktop.ui.actions.TrackActionsMenu
import com.nikhil.desktop.ui.components.AlbumCard
import com.nikhil.desktop.ui.components.ArtistCard
import com.nikhil.desktop.ui.components.ArtworkShape
import com.nikhil.desktop.ui.components.NoticeBanner
import com.nikhil.desktop.ui.components.PanelShape
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.components.PillShape
import com.nikhil.desktop.ui.components.SaveToggleButton
import com.nikhil.desktop.ui.components.SkeletonGrid
import com.nikhil.desktop.ui.components.SkeletonSectionHeader
import com.nikhil.desktop.ui.components.SkeletonTrackCard
import com.nikhil.desktop.ui.components.SkeletonTrackList
import com.nikhil.desktop.ui.components.TrackArtwork
import com.nikhil.desktop.ui.components.TrackRow
import com.nikhil.desktop.ui.components.focusedRing
import com.nikhil.desktop.ui.layout.ResponsiveGrid
import com.nikhil.desktop.ui.layout.contentGridColumns
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneSizing
import com.nikhil.desktop.ui.theme.VeluneSpacing
import com.nikhil.desktop.ui.theme.VeluneType

/**
 * Search surface shared for the initial state (recent searches + real YouTube Music browse
 * categories) and live results grouped by provider type. Every card/action is backed by
 * real provider data and existing app services; unsupported detail screens are not faked.
 */
@Composable
fun SearchScreen(
    query: String,
    windowWidth: Dp,
    results: MusicSearchResults?,
    isSearching: Boolean,
    error: String?,
    recentSearches: List<String>,
    browseCategories: List<String>,
    actions: TrackActionHandlers,
    currentTrackId: String?,
    playbackState: PlaybackState,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onPlayPlaylist: (MusicPlaylistResult) -> Unit,
    onOpenAlbum: (DiscoveryAlbum) -> Unit,
    onOpenArtist: (DiscoveryArtist) -> Unit,
    onSearchSuggestion: (String) -> Unit,
    onRetry: () -> Unit,
    onShowLyrics: () -> Unit,
    notice: String?,
    onDismissNotice: () -> Unit,
    isLoadingMore: Boolean = false,
    loadMoreError: String? = null,
    onLoadMore: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val trimmedQuery = query.trim()
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 24.dp),
    ) {
        if (trimmedQuery.isEmpty()) {
            InitialSearchView(
                recentSearches = recentSearches,
                browseCategories = browseCategories,
                notice = notice,
                onDismissNotice = onDismissNotice,
                onSearchSuggestion = onSearchSuggestion,
            )
        } else {
            SearchResultsView(
                query = trimmedQuery,
                windowWidth = windowWidth,
                results = results,
                isSearching = isSearching,
                error = error,
                actions = actions,
                currentTrackId = currentTrackId,
                playbackState = playbackState,
                onPlayTrack = onPlayTrack,
                onPlayPlaylist = onPlayPlaylist,
                onOpenAlbum = onOpenAlbum,
                onOpenArtist = onOpenArtist,
                onRetry = onRetry,
                onShowLyrics = onShowLyrics,
                notice = notice,
                onDismissNotice = onDismissNotice,
                isLoadingMore = isLoadingMore,
                loadMoreError = loadMoreError,
                onLoadMore = onLoadMore,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InitialSearchView(
    recentSearches: List<String>,
    browseCategories: List<String>,
    notice: String?,
    onDismissNotice: () -> Unit,
    onSearchSuggestion: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Text(text = "SEARCH", style = VeluneType.Badge, color = VelunePalette.Accent)
        Text(
            text = "Search",
            style = VeluneType.ScreenTitle,
            color = VelunePalette.OnSurface,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            text = "Find songs, albums, artists and playlists on YouTube Music",
            style = VeluneType.Micro,
            color = VelunePalette.TextTertiary,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (notice != null) {
            Spacer(Modifier.height(VeluneSpacing.md))
            NoticeBanner(text = notice, onDismiss = onDismissNotice, modifier = Modifier.fillMaxWidth())
        }
        if (recentSearches.isNotEmpty()) {
            SectionHeading(label = "Recent searches", subtle = "Newest first")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                recentSearches.forEach { recent ->
                    SuggestionChip(text = recent, onClick = { onSearchSuggestion(recent) })
                }
            }
        }
        if (browseCategories.isNotEmpty()) {
            SectionHeading(label = "Browse categories", subtle = "From YouTube Music")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                browseCategories.forEach { category ->
                    SuggestionChip(text = category, onClick = { onSearchSuggestion(category) })
                }
            }
        }
        if (recentSearches.isEmpty() && browseCategories.isEmpty()) {
            EmptyState(
                title = "Start with a song, artist or album",
                description = "Type in the search bar above and press Enter. Use Ctrl+K from anywhere to focus it.",
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@Composable
private fun ColumnScope.SearchResultsView(
    query: String,
    windowWidth: Dp,
    results: MusicSearchResults?,
    isSearching: Boolean,
    error: String?,
    actions: TrackActionHandlers,
    currentTrackId: String?,
    playbackState: PlaybackState,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onPlayPlaylist: (MusicPlaylistResult) -> Unit,
    onOpenAlbum: (DiscoveryAlbum) -> Unit,
    onOpenArtist: (DiscoveryArtist) -> Unit,
    onRetry: () -> Unit,
    onShowLyrics: () -> Unit,
    notice: String?,
    onDismissNotice: () -> Unit,
    isLoadingMore: Boolean,
    loadMoreError: String?,
    onLoadMore: () -> Unit,
) {
    var category by remember(query) { mutableStateOf(SearchCategory.All) }

    Text(text = "SEARCH RESULTS", style = VeluneType.Badge, color = VelunePalette.Accent)
    Text(
        text = "Results for \u201C$query\u201D",
        style = VeluneType.ScreenTitle,
        color = VelunePalette.OnSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 4.dp),
    )
    Text(
        text = when {
            error != null -> "YouTube Music search failed"
            isSearching -> "Searching YouTube Music…"
            results != null -> searchResultSummary(results)
            else -> "Searching YouTube Music…"
        },
        style = VeluneType.Micro,
        color = VelunePalette.TextTertiary,
        modifier = Modifier.padding(top = 6.dp),
    )
    if (notice != null) {
        Spacer(Modifier.height(VeluneSpacing.md))
        NoticeBanner(text = notice, onDismiss = onDismissNotice, modifier = Modifier.fillMaxWidth())
    }

    if (results != null && results.failedCategories.isNotEmpty()) {
        Spacer(Modifier.height(VeluneSpacing.md))
        PartialFailureBanner(text = searchFailureNotice(results) ?: "", onRetry = onRetry)
    }

    if (results != null && !isSearching && error == null && !results.isEmpty) {
        Spacer(Modifier.height(VeluneSpacing.lg))
        SearchFilterRow(
            results = results,
            selected = category,
            onSelect = { category = it },
        )
    }

    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
    ) {
        when {
            isSearching -> {
                if (results != null && !results.isEmpty) {
                    // Keep prior results visible with a subtle busy indicator instead of
                    // blanking the screen mid-refine (never blank results while typing).
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(top = 18.dp),
                    ) {
                        Text(
                            text = "Searching…",
                            style = VeluneType.Micro,
                            color = VelunePalette.TextSecondary,
                            modifier = Modifier.padding(bottom = VeluneSpacing.md),
                        )
                        ResultsBody(
                            query = query,
                            windowWidth = windowWidth,
                            results = results,
                            category = category,
                            actions = actions,
                            currentTrackId = currentTrackId,
                            playbackState = playbackState,
                            onPlayTrack = onPlayTrack,
                            onPlayPlaylist = onPlayPlaylist,
                            onOpenAlbum = onOpenAlbum,
                            onOpenArtist = onOpenArtist,
                            onRetry = onRetry,
                            onShowLyrics = onShowLyrics,
                            isLoadingMore = isLoadingMore,
                            loadMoreError = loadMoreError,
                            onLoadMore = onLoadMore,
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(top = 18.dp),
                    ) {
                        SkeletonSectionHeader()
                        SkeletonGrid(
                            columns = contentGridColumns(windowWidth).coerceAtMost(4),
                            rows = 1,
                        ) { _ -> SkeletonTrackCard(actionBelow = true) }
                        Spacer(Modifier.height(12.dp))
                        SkeletonTrackList(count = 4, showIndex = false, showTrailingPill = true)
                    }
                }
            }
            error != null -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.padding(top = VeluneSpacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = error,
                        style = VeluneType.Caption,
                        color = VelunePalette.Negative,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    PillButton(text = "Retry", compact = true, primary = true, onClick = onRetry)
                }
                EmptyState(
                    title = "Search didn't complete",
                    description = "YouTube Music could not be reached. Check your connection and retry.",
                )
            }
            results != null && results.isEmpty -> EmptyState(
                title = "Nothing found",
                description = "YouTube Music returned no songs, albums, artists or playlists for \u201C$query\u201D.",
            )
            results != null -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 4.dp),
            ) {
                ResultsBody(
                    query = query,
                    windowWidth = windowWidth,
                    results = results,
                    category = category,
                    actions = actions,
                    currentTrackId = currentTrackId,
                    playbackState = playbackState,
                    onPlayTrack = onPlayTrack,
                    onPlayPlaylist = onPlayPlaylist,
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtist = onOpenArtist,
                    onRetry = onRetry,
                    onShowLyrics = onShowLyrics,
                    isLoadingMore = isLoadingMore,
                    loadMoreError = loadMoreError,
                    onLoadMore = onLoadMore,
                )
            }
        }
    }
}

@Composable
private fun ResultsBody(
    query: String,
    windowWidth: Dp,
    results: MusicSearchResults,
    category: SearchCategory,
    actions: TrackActionHandlers,
    currentTrackId: String?,
    playbackState: PlaybackState,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onPlayPlaylist: (MusicPlaylistResult) -> Unit,
    onOpenAlbum: (DiscoveryAlbum) -> Unit,
    onOpenArtist: (DiscoveryArtist) -> Unit,
    onRetry: () -> Unit,
    onShowLyrics: () -> Unit,
    isLoadingMore: Boolean,
    loadMoreError: String?,
    onLoadMore: () -> Unit,
) {
    val columns = contentGridColumns(windowWidth).coerceAtMost(6).coerceAtLeast(2)

    @Composable
    fun showSongs() {
        SectionHeading(label = "Songs", subtle = "${results.tracks.size} on YouTube Music")
        if (isCategoryFailed(results, SearchCategory.Songs)) {
            CategoryMessage("Couldn't load songs from YouTube Music.", onRetry)
        } else if (results.tracks.isEmpty()) {
            CategoryMessage("No songs for \u201C$query\u201D.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                results.tracks.forEach { track ->
                    val isCurrent = track.id == currentTrackId
                    TrackRow(
                        track = track,
                        isCurrent = isCurrent,
                        playbackState = playbackState,
                        onPlay = { onPlayTrack(track, results.tracks) },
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
            if (results.continuation != null) {
                if (loadMoreError != null) {
                    CategoryMessage("Couldn't load more songs: $loadMoreError", onLoadMore)
                } else {
                    Box(modifier = Modifier.padding(top = 4.dp)) {
                        PillButton(
                            text = if (isLoadingMore) "Loading more…" else "Load more songs",
                            compact = true,
                            enabled = !isLoadingMore,
                            onClick = onLoadMore,
                        )
                    }
                }
            }
        }
    }

    @Composable
    fun showArtists() {
        SectionHeading(label = "Artists", subtle = "${results.artists.size} on YouTube Music")
        if (isCategoryFailed(results, SearchCategory.Artists)) {
            CategoryMessage("Couldn't load artists from YouTube Music.", onRetry)
        } else if (results.artists.isEmpty()) {
            CategoryMessage("No artists for \u201C$query\u201D.")
        } else {
            ResponsiveGrid(columns = columns, itemCount = results.artists.size) { index ->
                val artist = results.artists[index]
                ArtistCard(artist = artist, onClick = { onOpenArtist(artist) })
            }
        }
    }

    @Composable
    fun showAlbums() {
        SectionHeading(label = "Albums", subtle = "${results.albums.size} on YouTube Music")
        if (isCategoryFailed(results, SearchCategory.Albums)) {
            CategoryMessage("Couldn't load albums from YouTube Music.", onRetry)
        } else if (results.albums.isEmpty()) {
            CategoryMessage("No albums for \u201C$query\u201D.")
        } else {
            ResponsiveGrid(columns = columns, itemCount = results.albums.size) { index ->
                val album = results.albums[index]
                AlbumCard(album = album, onClick = { onOpenAlbum(album) })
            }
        }
    }

    @Composable
    fun showPlaylists() {
        SectionHeading(label = "Playlists", subtle = "${results.playlists.size} on YouTube Music")
        if (isCategoryFailed(results, SearchCategory.Playlists)) {
            CategoryMessage("Couldn't load playlists from YouTube Music.", onRetry)
        } else if (results.playlists.isEmpty()) {
            CategoryMessage("No playlists for \u201C$query\u201D.")
        } else {
            ResponsiveGrid(columns = columns, itemCount = results.playlists.size) { index ->
                val playlist = results.playlists[index]
                PlaylistResultCard(playlist = playlist, onClick = { onPlayPlaylist(playlist) })
            }
        }
    }

    when (category) {
        SearchCategory.All -> {
            val top = topSearchResult(results)
            if (top != null) {
                SectionHeading(label = "Top result", subtle = "Best match")
                TopResultCard(
                    top = top,
                    isCurrent = when (top) {
                        is TopSearchResult.Song -> top.track.id == currentTrackId
                        else -> false
                    },
                    playbackState = playbackState,
                    onPlayTrack = onPlayTrack,
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtist = onOpenArtist,
                    onPlayPlaylist = onPlayPlaylist,
                    tracksContext = results.tracks,
                )
            }
            showSongs()
            showArtists()
            showAlbums()
            showPlaylists()
        }
        SearchCategory.Songs -> showSongs()
        SearchCategory.Artists -> showArtists()
        SearchCategory.Albums -> showAlbums()
        SearchCategory.Playlists -> showPlaylists()
    }
}

@Composable
private fun SearchFilterRow(
    results: MusicSearchResults,
    selected: SearchCategory,
    onSelect: (SearchCategory) -> Unit,
) {
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SearchCategory.entries.forEach { category ->
            val label = "${category.label} ${searchCategoryCount(results, category)}"
            val isSelected = category == selected
            val interactionSource = remember { MutableInteractionSource() }
            val hovered by interactionSource.collectIsHoveredAsState()
            var focused by remember { mutableStateOf(false) }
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
                    .border(
                        width = 1.dp,
                        color = when {
                            isSelected -> VelunePalette.Accent
                            hovered -> VelunePalette.Border
                            else -> VelunePalette.BorderSoft
                        },
                        shape = PillShape,
                    )
                    .then(focusedRing(focused))
                    .focusable(interactionSource = interactionSource)
                    .onFocusChanged { focused = it.isFocused }
                    .hoverable(interactionSource)
                    .clickable(interactionSource = interactionSource, indication = null) { onSelect(category) }
                    .padding(horizontal = 16.dp, vertical = 9.dp)
                    .semantics { contentDescription = "Filter by $label" },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = if (isSelected) VeluneType.Tab.copy(fontWeight = FontWeight.Bold) else VeluneType.Tab,
                    color = if (isSelected) VelunePalette.OnAccent else VelunePalette.TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun TopResultCard(
    top: TopSearchResult,
    isCurrent: Boolean,
    playbackState: PlaybackState,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onOpenAlbum: (DiscoveryAlbum) -> Unit,
    onOpenArtist: (DiscoveryArtist) -> Unit,
    onPlayPlaylist: (MusicPlaylistResult) -> Unit,
    tracksContext: List<DesktopTrack>,
) {
    val badge: String
    val title: String
    val subtitle: String
    val artworkUrl: String?
    val circular: Boolean
    val actionLabel: String
    val action: () -> Unit

    when (top) {
        is TopSearchResult.Song -> {
            val track = top.track
            badge = "SONG"
            title = track.title
            subtitle = track.artistDisplay.ifBlank { "Unknown artist" }
            artworkUrl = track.artworkUrl
            circular = false
            actionLabel = if (isCurrent && playbackState == PlaybackState.Playing) "Pause" else "Play"
            action = { onPlayTrack(track, tracksContext.ifEmpty { listOf(track) }) }
        }
        is TopSearchResult.Album -> {
            val album = top.album
            badge = "ALBUM"
            title = album.title
            subtitle = listOfNotNull(
                album.artistName?.takeIf { it.isNotBlank() },
                album.year?.toString(),
            ).joinToString(" · ").ifBlank { "Album" }
            artworkUrl = album.thumbnailUrl
            circular = false
            actionLabel = "Open album"
            action = { onOpenAlbum(album) }
        }
        is TopSearchResult.Artist -> {
            val artist = top.artist
            badge = "ARTIST"
            title = artist.name
            subtitle = "Artist"
            artworkUrl = artist.thumbnailUrl
            circular = true
            actionLabel = "Open artist"
            action = { onOpenArtist(artist) }
        }
        is TopSearchResult.Playlist -> {
            val playlist = top.playlist
            badge = "PLAYLIST"
            title = playlist.title
            subtitle = listOfNotNull(
                playlist.author?.takeIf { it.isNotBlank() },
                playlist.songCountText?.takeIf { it.isNotBlank() },
            ).joinToString(" · ").ifBlank { "Playlist" }
            artworkUrl = playlist.thumbnailUrl
            circular = false
            actionLabel = "Play playlist"
            action = { onPlayPlaylist(playlist) }
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .background(VelunePalette.SurfaceMid, PanelShape)
            .border(
                width = if (hovered || focused) VeluneSizing.focusRing else VeluneSizing.border,
                color = if (hovered || focused) VelunePalette.Accent else VelunePalette.BorderSoft,
                shape = PanelShape,
            )
            .then(focusedRing(focused, PanelShape))
            .focusable(interactionSource = interactionSource)
            .onFocusChanged { focused = it.isFocused }
            .hoverable(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, onClick = action)
            .padding(VeluneSpacing.lg)
            .semantics { contentDescription = "Top result: $title" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArtwork(
            url = artworkUrl,
            shape = if (circular) CircleShape else ArtworkShape,
            modifier = Modifier.size(116.dp),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = VeluneSpacing.lg),
        ) {
            Text(text = badge, style = VeluneType.Badge, color = VelunePalette.Accent)
            Text(
                text = title,
                style = VeluneType.Heading,
                color = VelunePalette.OnSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text(
                text = subtitle,
                style = VeluneType.Small,
                color = VelunePalette.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
            PillButton(
                text = actionLabel,
                primary = true,
                compact = true,
                onClick = action,
                modifier = Modifier.padding(top = 14.dp),
            )
        }
    }
}

@Composable
private fun PlaylistResultCard(
    playlist: MusicPlaylistResult,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }
    val subtitle = listOfNotNull(
        playlist.author?.takeIf { it.isNotBlank() },
        playlist.songCountText?.takeIf { it.isNotBlank() },
    ).joinToString(" · ").ifBlank { "Playlist" }

    Column(
        modifier = modifier
            .hoverable(interactionSource)
            .focusable(interactionSource = interactionSource)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .semantics { contentDescription = "Play playlist ${playlist.title}" },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(VelunePalette.SurfaceMid, ArtworkShape),
        ) {
            TrackArtwork(
                url = playlist.thumbnailUrl,
                shape = ArtworkShape,
                modifier = Modifier.matchParentSize(),
            )
            if (hovered || focused) {
                Box(Modifier.matchParentSize().border(VeluneSizing.focusRing, VelunePalette.Accent, ArtworkShape))
            }
        }
        Text(
            text = playlist.title,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PartialFailureBanner(text: String, onRetry: () -> Unit) {
    val shape = RoundedCornerShape(VeluneSpacing.sm)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(VelunePalette.SurfaceMid, shape)
            .border(VeluneSizing.border, VelunePalette.BorderSoft, shape)
            .padding(horizontal = VeluneSpacing.lg, vertical = VeluneSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VeluneSpacing.md),
    ) {
        Text(
            text = text,
            style = VeluneType.Small,
            color = VelunePalette.TextSecondary,
            modifier = Modifier.weight(1f),
        )
        PillButton(text = "Retry", compact = true, onClick = onRetry)
    }
}

@Composable
private fun CategoryMessage(text: String, onRetry: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = VeluneSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VeluneSpacing.md),
    ) {
        Text(
            text = text,
            style = VeluneType.Caption,
            color = VelunePalette.TextSecondary,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (onRetry != null) {
            PillButton(text = "Retry", compact = true, onClick = onRetry)
        }
    }
}

@Composable
private fun SuggestionChip(text: String, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .background(
                color = if (hovered) VelunePalette.SurfaceRaised else VelunePalette.SurfaceMid,
                shape = PillShape,
            )
            .border(
                width = 1.dp,
                color = if (hovered || focused) VelunePalette.Accent else VelunePalette.BorderSoft,
                shape = PillShape,
            )
            .then(focusedRing(focused))
            .focusable(interactionSource = interactionSource)
            .onFocusChanged { focused = it.isFocused }
            .hoverable(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .semantics { contentDescription = "Search for $text" },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = VeluneType.SmallBold, color = VelunePalette.OnSurface)
    }
}
