package com.nikhil.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.discovery.HomeFeedController
import com.nikhil.desktop.discovery.buildTasteProfile
import com.nikhil.desktop.music.DiscoveryAlbum
import com.nikhil.desktop.music.DiscoveryArtist
import com.nikhil.desktop.music.DiscoveryRepository
import com.nikhil.desktop.music.MusicPlaylistResult
import com.nikhil.desktop.music.MusicRepository
import com.nikhil.desktop.music.MusicSearchResults
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.player.PlaybackController
import com.nikhil.desktop.player.PlaybackCoordinator
import com.nikhil.desktop.player.PlaybackEvent
import com.nikhil.desktop.player.PlaybackState
import com.nikhil.desktop.player.QueueManager
import com.nikhil.desktop.player.SleepTimerController
import com.nikhil.desktop.settings.SettingsStore
import com.nikhil.desktop.settings.withRecentSearch
import com.nikhil.desktop.storage.VelunePaths
import com.nikhil.desktop.storage.VeluneStore
import com.nikhil.desktop.ui.components.SearchField
import com.nikhil.desktop.ui.components.ShimmerHost
import com.nikhil.desktop.ui.layout.SidebarMode
import com.nikhil.desktop.ui.layout.contentGridColumns
import com.nikhil.desktop.ui.layout.sidebarModeFor
import com.nikhil.desktop.ui.navigation.AppSidebar
import com.nikhil.desktop.ui.navigation.DesktopDestination
import com.nikhil.desktop.ui.navigation.DetailNavigation
import com.nikhil.desktop.ui.navigation.DetailTarget
import com.nikhil.desktop.ui.player.NowPlayingBar
import com.nikhil.desktop.ui.screens.AlbumDetailScreen
import com.nikhil.desktop.ui.screens.ArtistDetailScreen
import com.nikhil.desktop.ui.screens.EmptyState
import com.nikhil.desktop.ui.screens.ExploreScreen
import com.nikhil.desktop.ui.screens.HistoryScreen
import com.nikhil.desktop.ui.screens.SearchScreen
import com.nikhil.desktop.ui.actions.TrackActionHandlers
import com.nikhil.desktop.ui.actions.albumDetailTarget
import com.nikhil.desktop.ui.actions.artistDetailTarget
import com.nikhil.desktop.ui.actions.copyTrackLink
import com.nikhil.desktop.ui.screens.HomeScreen
import com.nikhil.desktop.ui.screens.LibraryScreen
import com.nikhil.desktop.ui.screens.LyricsScreen
import com.nikhil.desktop.ui.screens.NowPlayingScreen
import com.nikhil.desktop.ui.screens.PlaylistsScreen
import com.nikhil.desktop.ui.screens.QueueScreen
import com.nikhil.desktop.ui.screens.SettingsScreen
import com.nikhil.desktop.ui.screens.StatsScreen
import com.nikhil.desktop.ui.theme.VeluneDesktopTheme
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneSpacing
import com.nikhil.desktop.ui.theme.VeluneType
import com.nikhil.desktop.github.GitHubApiClient
import com.nikhil.desktop.github.GitHubCache
import com.nikhil.desktop.github.GitHubHubScreen
import com.nikhil.desktop.github.GitHubIssueService
import com.nikhil.desktop.github.GitHubReleaseService
import com.nikhil.desktop.github.GitHubRepositoryService
import com.nikhil.desktop.github.GitHubUpdateService
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Content-switcher ordering for main destinations, used to derive slide direction. */
private val NavKeyOrder = listOf(
    "home", "explore", "library", "playlists", "history", "stats", "settings",
)

/** Everything the content switcher can show: search overlay, main tab, or a detail page. */
private sealed interface ContentTarget {
    data object Search : ContentTarget
    data class Main(val destination: DesktopDestination) : ContentTarget
    data class Detail(val target: DetailTarget) : ContentTarget
}

private fun navRank(target: ContentTarget): Int = when (target) {
    is ContentTarget.Main -> NavKeyOrder.indexOf(target.destination.id).coerceAtLeast(0)
    ContentTarget.Search -> NavKeyOrder.size
    is ContentTarget.Detail -> NavKeyOrder.size + 1
}

/** Slide easing calibrated against the installed Spotify client's production CSS
 *  (xpui/resources): page/slide curve cubic-bezier(.3,0,0,1), 240ms editorial pace. */
private val ScreenSlideEasing = CubicBezierEasing(0.3f, 0f, 0f, 1f)

/**
 * Root scaffold â€” sidebar | (top bar with search + content) over a persistent now-playing bar.
 *
 * Backend integration: real search + stream resolution via MusicRepository, playback via
 * PlaybackController/PlaybackCoordinator, and persistent library/history/stats/settings
 * from VeluneStore/SettingsStore. No mock data is shown on any screen.
 */
@Composable
fun VeluneDesktopApp(searchFocusRequester: FocusRequester) {
    VeluneDesktopTheme {
        ShimmerHost {
        // â€” Services (created once, held in composition) â€”
        val repository = remember { MusicRepository() }
        val discoveryRepository = remember { DiscoveryRepository() }
        val queueManager = remember { QueueManager() }
        val store = remember { VeluneStore.open() }
        val settingsStore = remember { SettingsStore.open(apply = true) }
        val scope = rememberCoroutineScope()

        val controllerState = remember { mutableStateOf<PlaybackController?>(null) }
        val playbackError = remember { mutableStateOf<String?>(null) }

        // Sleep timer and lyrics controllers â€” composition-scoped, no raw threads.
        val sleepTimer = remember(scope) {
            SleepTimerController(
                scope = scope,
                onPause = { scope.launch { controllerState.value?.pause() } },
            )
        }
        val lyricsRepository = remember { com.nikhil.desktop.lyrics.LyricsRepository() }
        val lyricsController = remember(scope) {
            com.nikhil.desktop.lyrics.LyricsController(scope = scope, repository = lyricsRepository)
        }

        // GitHub integration services (public API, no authentication required).
        val githubApi = remember { GitHubApiClient() }
        val githubCache = remember { GitHubCache.open() }
        val githubRepoService = remember {
            GitHubRepositoryService(api = githubApi, cache = githubCache, scope = scope)
        }
        val githubReleaseService = remember {
            GitHubReleaseService(api = githubApi, cache = githubCache, scope = scope)
        }
        val githubUpdateService = remember {
            GitHubUpdateService(releaseService = githubReleaseService, scope = scope)
        }
        val githubIssueService = remember { GitHubIssueService() }

        // GitHub integration overlay state (reuses activeOverlay).
        val libraryData by store.data.collectAsState()
        val settings by settingsStore.settings.collectAsState()
        val queue by queueManager.queue.collectAsState()
        val repeatMode by queueManager.repeatMode.collectAsState()
        val shuffleEnabled by queueManager.shuffleEnabled.collectAsState()

        val coordinator = remember {
            PlaybackCoordinator(
                repository = repository,
                queue = queueManager,
                store = store,
                controllerProvider = { controllerState.value },
                scope = scope,
                onError = { playbackError.value = it },
            )
        }

        // Initialise PlaybackController on first composition.
        LaunchedEffect(Unit) {
            val pc = PlaybackController.createInstance()
            controllerState.value = pc
            pc.setVolume(settingsStore.settings.value.volume)
        }

        // Release native resources when the composition ends. The composition scope is already
        // cancelled during disposal, so release on an independent scope instead.
        DisposableEffect(Unit) {
            onDispose {
                controllerState.value?.let { pc ->
                    CoroutineScope(SupervisorJob() + Dispatchers.Default).launch { pc.release() }
                }
            }
        }

        // â€” UI state â€”
        var selectedDestination by remember { mutableStateOf<DesktopDestination>(DesktopDestination.Home) }
        val searchController = remember(scope) {
            SearchController(
                scope = scope,
                search = { query -> repository.search(query) },
                loadMore = { continuation -> repository.searchContinuation(continuation) },
            )
        }
        val searchState by searchController.state.collectAsState()
        var searchActive by remember { mutableStateOf(false) }
        var browseCategories by remember { mutableStateOf<List<String>>(emptyList()) }
        var playbackState by remember { mutableStateOf(PlaybackState.Idle) }
        var controllerTrack by remember { mutableStateOf<DesktopTrack?>(null) }
        var currentPositionMs by remember { mutableStateOf(0L) }
        var currentDurationMs by remember { mutableStateOf(0L) }

        // â€” Overlay state for expanded player / queue / lyrics â€”
        var activeOverlay by remember { mutableStateOf<DesktopDestination?>(null) }

        // â€” Personalized Home feed: real taste profile from history + library â€”
        val homeFeedController = remember(scope) {
            HomeFeedController(scope = scope, source = discoveryRepository)
        }
        val homeFeed by homeFeedController.feed.collectAsState()
        val playCounts = remember(libraryData.history) {
            libraryData.history.groupingBy { it.trackId }.eachCount()
        }
        val tasteProfile = remember(libraryData.history, libraryData.tracks, libraryData.savedTracks, libraryData.followedArtists) {
            val recentDistinct = store.recentHistory(40).map { it.second }.distinctBy { it.id }
            val savedTracks = libraryData.savedTracks.asReversed().mapNotNull { libraryData.tracks[it.trackId] }
            buildTasteProfile(
                recent = recentDistinct,
                saved = savedTracks,
                playCounts = playCounts,
                followedArtists = libraryData.followedArtists.map { it.name },
            )
        }
        LaunchedEffect(tasteProfile.fingerprint()) {
            homeFeedController.refresh(tasteProfile)
        }
        var detailStack by remember { mutableStateOf<List<DetailTarget>>(emptyList()) }
        var requestedPlaylistId by remember { mutableStateOf<String?>(null) }
        var discoveryNotice by remember { mutableStateOf<String?>(null) }
        /** Whether the current notice is an error/failure; errors persist until dismissed. */
        var discoveryNoticeIsError by remember { mutableStateOf(false) }

        /** Posts a discovery notice. Successes auto-dismiss after 5s; errors persist. */
        fun setNotice(text: String, isError: Boolean = false) {
            discoveryNotice = text
            discoveryNoticeIsError = isError
        }

        LaunchedEffect(discoveryNotice, discoveryNoticeIsError) {
            if (discoveryNotice != null && !discoveryNoticeIsError) {
                delay(5000)
                if (discoveryNotice != null) discoveryNotice = null
            }
        }
        LaunchedEffect(searchState.submittedQuery, searchState.results, searchState.isSearching) {
            val submitted = searchState.submittedQuery ?: return@LaunchedEffect
            if (searchState.results == null || searchState.isSearching) return@LaunchedEffect
            settingsStore.update { it.copy(recentSearches = withRecentSearch(it.recentSearches, submitted)) }
        }
        LaunchedEffect(searchActive) {
            if (searchActive && browseCategories.isEmpty()) {
                browseCategories = discoveryRepository.browseCategories()
            }
        }

        fun closeSearch() {
            searchActive = false
            searchController.clear()
        }
        fun openDetailRoot(target: DetailTarget) {
            closeSearch()
            discoveryNotice = null
            detailStack = DetailNavigation.open(target)
        }
        val openAlbum: (DiscoveryAlbum) -> Unit = { album ->
            openDetailRoot(DetailTarget.Album(album))
        }
        val openArtist: (DiscoveryArtist) -> Unit = { artist ->
            if (artist.id.isNullOrBlank()) {
                setNotice("Artist page isn't available for ${artist.name}.", true)
            } else {
                openDetailRoot(DetailTarget.Artist(artist))
            }
        }
        val pushDetail: (DetailTarget) -> Unit = { target ->
            discoveryNotice = null
            detailStack = DetailNavigation.push(detailStack, target)
        }
        val openArtistFromDetail: (DiscoveryArtist) -> Unit = { artist ->
            if (artist.id.isNullOrBlank()) {
                setNotice("Artist page isn't available for ${artist.name}.", true)
            } else {
                pushDetail(DetailTarget.Artist(artist))
            }
        }
        val openAlbumFromTrack: (DiscoveryAlbum) -> Unit = { album ->
            closeSearch()
            discoveryNotice = null
            detailStack = DetailNavigation.openAlbum(detailStack, album)
        }
        val goBack: () -> Unit = {
            discoveryNotice = null
            detailStack = DetailNavigation.back(detailStack)
        }

        /**
         * Results to display while searching. While a new search is in flight, the last
         * submitted results stay visible so the user is never left staring at skeletons
         * mid-refine (never blank results while typing). Once the new search completes its
         * results replace them; on a blank query there are no results to show.
         */
        fun searchResultsForDisplay(): MusicSearchResults? {
            if (searchState.isSearching && searchState.results != null) {
                return searchState.results
            }
            return searchState.results.takeIf {
                searchState.submittedQuery == searchState.query.trim()
            }
        }

        fun showArtistTarget(target: DiscoveryArtist) {
            activeOverlay = null
            // From a detail stack push (Back returns to that page); from search or a main screen open fresh.
            if (detailStack.isNotEmpty() && !searchActive && searchState.query.isBlank()) {
                pushDetail(DetailTarget.Artist(target))
            } else {
                openDetailRoot(DetailTarget.Artist(target))
            }
        }
        val viewArtistFromTrack: (DesktopTrack, (String) -> Unit) -> Unit = { track, onResult ->
            val direct = artistDetailTarget(track)
            if (direct != null) {
                showArtistTarget(direct)
            } else {
                val name = track.artists.firstOrNull()?.name?.trim()
                if (name.isNullOrEmpty()) {
                    onResult("No artist information for this track.")
                } else {
                    scope.launch {
                        val match = discoveryRepository.searchArtists(name)
                            .firstOrNull { !it.id.isNullOrBlank() }
                        if (match != null) {
                            showArtistTarget(match)
                        } else {
                            onResult("No artist page found for $name.")
                        }
                    }
                }
            }
        }
        val toggleAlbumSaved: (DiscoveryAlbum) -> Unit = { album ->
            val savedNow = store.toggleAlbumSaved(
                id = album.browseId,
                title = album.title,
                artistName = album.artistName,
                thumbnailUrl = album.thumbnailUrl,
            )
            discoveryNotice = if (savedNow) {
                "Saved album “${album.title}”."
            } else {
                "Removed album “${album.title}” from saved."
            }
        }
        val toggleArtistFollowed: (DiscoveryArtist) -> Unit = { artist ->
            val id = artist.id
            if (id.isNullOrBlank()) {
                setNotice("Following isn't available for ${artist.name}.", true)
            } else {
                val following = store.toggleArtistFollowed(id, artist.name, artist.thumbnailUrl)
                discoveryNotice = if (following) "Following ${artist.name}." else "Unfollowed ${artist.name}."
            }
        }

        // Single source of truth for "what is playing": the controller's track + state.
        val pc = controllerState.value
        LaunchedEffect(pc) {
            if (pc == null) return@LaunchedEffect
            launch { pc.state.collect { playbackState = it } }
            launch { pc.currentTrack.collect { controllerTrack = it } }
            launch { pc.positionMs.collect { currentPositionMs = it } }
            launch { pc.durationMs.collect { currentDurationMs = it } }
            launch {
                pc.events.collect { event ->
                    when (event) {
                        PlaybackEvent.FINISHED -> {
                            // Sleep timer: if pause-at-end is active for this track, pause instead of advancing.
                            if (sleepTimer.consumePauseAtEnd()) {
                                scope.launch { pc.pause() }
                            } else {
                                coordinator.onFinished()
                            }
                        }
                        PlaybackEvent.ERROR -> coordinator.onPlaybackError()
                    }
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize().background(VelunePalette.Background)) {
            val windowWidth: Dp = maxWidth
            val sidebarMode = sidebarModeFor(windowWidth)
            val onVolumeChange: (Float) -> Unit = { vol ->
                settingsStore.update { it.copy(volume = vol) }
                scope.launch { controllerState.value?.setVolume(vol) }
            }
            val searching = searchState.query.isNotBlank() || searchActive
            val activeTrackId = controllerTrack?.id
            val savedIds = remember(libraryData.savedTracks) {
                libraryData.savedTracks.mapTo(mutableSetOf()) { it.trackId }
            }
            val recentEntries = remember(libraryData.history, libraryData.tracks, libraryData.nextId) {
                store.recentHistory(12)
            }
            val shuffleAndPlay: (List<DesktopTrack>) -> Unit = { list ->
                if (list.isNotEmpty()) {
                    queueManager.setShuffleEnabled(true)
                    settingsStore.update { it.copy(shuffleEnabled = true) }
                    queueManager.setQueue(list, list.indices.random())
                    coordinator.playCurrent()
                }
            }
            val trackActions = TrackActionHandlers(
                savedIds = savedIds,
                playlists = libraryData.playlists,
                onShare = { t ->
                    copyTrackLink(t).fold(
                        onSuccess = { url -> setNotice("Link copied to clipboard: $url") },
                        onFailure = { setNotice("Couldn't copy link to clipboard.", true) },
                    )
                },
                onPlayNext = { t ->
                    queueManager.playNext(listOf(t))
                    discoveryNotice = "â€œ${t.title}â€ will play next."
                },
                onAddToQueue = { t ->
                    queueManager.addTrack(t)
                    discoveryNotice = "Added â€œ${t.title}â€ to the queue."
                },
                onAddToPlaylist = { playlistId, t ->
                    val name = libraryData.playlists.firstOrNull { it.id == playlistId }?.name ?: "playlist"
                    val added = store.addToPlaylist(playlistId, t)
                    discoveryNotice = if (added) "Added â€œ${t.title}â€ to $name." else "â€œ${t.title}â€ is already in $name."
                },
                onCreatePlaylistWithTrack = { name, t ->
                    runCatching { store.createPlaylist(name) }
                        .onSuccess { playlist ->
                            store.addToPlaylist(playlist.id, t)
                            discoveryNotice = "Created playlist â€œ${playlist.name}â€ with â€œ${t.title}â€."
                        }
                        .onFailure { setNotice(it.message ?: "Couldn't create playlist.", true) }
                },
                onToggleSave = { t ->
                    val savedNow = store.toggleTrackSaved(t)
                    discoveryNotice = if (savedNow) "Saved â€œ${t.title}â€." else "Removed â€œ${t.title}â€ from saved."
                },
                onViewAlbum = { track ->
                    val target = albumDetailTarget(track)
                    if (target == null) {
                        setNotice("This track has no album information.", true)
                    } else {
                        openAlbumFromTrack(target)
                    }
                },
                onViewArtist = { track ->
                    viewArtistFromTrack(track) { message -> setNotice(message, true) }
                },
                onNotice = { discoveryNotice = it },
            )

            Column(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    AppSidebar(
                        mode = sidebarMode,
                        selected = selectedDestination,
                        onSelect = { destination ->
                            selectedDestination = destination
                            requestedPlaylistId = null
                            detailStack = emptyList()
                            // Leaving search via the sidebar clears the query and cancels requests.
                            searchActive = false
                            searchController.clear()
                            discoveryNotice = null
                        },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        // â€” Top bar: search pill (Ctrl+K) + version badge (localhost .topbar) â€”
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawBehind {
                                    drawLine(
                                        color = VelunePalette.BorderSoft,
                                        start = Offset(0f, size.height - 1.dp.toPx()),
                                        end = Offset(size.width, size.height - 1.dp.toPx()),
                                        strokeWidth = 1.dp.toPx(),
                                    )
                                }
                                .padding(start = 24.dp, top = 16.dp, end = 24.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.fillMaxWidth()) {
                                // Localhost .search-pill: min(520px, 100%) â€” 360px under 640dp
                                val pillMax = if (windowWidth < 640.dp) 360.dp else 520.dp
                                SearchField(
                                    value = searchState.query,
                                    onValueChange = {
                                        searchActive = true
                                        searchController.onQueryChange(it)
                                    },
                                    focusRequester = searchFocusRequester,
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .widthIn(max = pillMax),
                                    onFocused = { focused -> if (focused) searchActive = true },
                                    onSearchSubmitted = searchController::submitNow,
                                    onClear = {
                                        searchController.clear()
                                        searchActive = false
                                        discoveryNotice = null
                                    },
                                )
                                Text(
                                    text = "v1.0.0",
                                    style = VeluneType.Timestamp,
                                    color = VelunePalette.TextTertiary,
                                    modifier = Modifier.align(Alignment.CenterEnd),
                                )
                            }
                        }

                        // â€” Content area: directional slide between destinations â€”
                        Box(modifier = Modifier.weight(1f)) {
                            val contentTarget: ContentTarget = when {
                                searching -> ContentTarget.Search
                                detailStack.isNotEmpty() -> ContentTarget.Detail(detailStack.last())
                                else -> ContentTarget.Main(selectedDestination)
                            }
                            AnimatedContent(
                                targetState = contentTarget,
                                transitionSpec = {
                                    val forward = navRank(targetState) >= navRank(initialState)
                                    if (forward) {
                                        (slideInHorizontally(tween(240, easing = ScreenSlideEasing)) { it / 8 } + fadeIn(tween(160))) togetherWith
                                            (slideOutHorizontally(tween(240, easing = ScreenSlideEasing)) { -it / 8 } + fadeOut(tween(120)))
                                    } else {
                                        (slideInHorizontally(tween(240, easing = ScreenSlideEasing)) { -it / 8 } + fadeIn(tween(160))) togetherWith
                                            (slideOutHorizontally(tween(240, easing = ScreenSlideEasing)) { it / 8 } + fadeOut(tween(120)))
                                    }
                                },
                                label = "screenSlide",
                            ) { target ->
                                when (target) {
                                    ContentTarget.Search -> SearchScreen(
                                        query = searchState.query,
                                        windowWidth = windowWidth,
                                        isSearching = searchState.isSearching,
                                        error = searchState.error,
                                        recentSearches = settings.recentSearches,
                                        browseCategories = browseCategories,
                                        actions = trackActions,
                                        currentTrackId = activeTrackId,
                                        playbackState = playbackState,
                                        onPlayTrack = { track, context -> coordinator.playTrack(track, context) },
                                        onPlayPlaylist = { playlist ->
                                            discoveryNotice = "Loading playlist \u201C${playlist.title}\u201Dâ€¦"
                                            scope.launch {
                                                val tracks = runCatching { repository.playlistTracks(playlist.id) }
                                                    .getOrNull().orEmpty()
                                                if (tracks.isNotEmpty()) {
                                                    discoveryNotice = null
                                                    coordinator.playTrack(tracks.first(), tracks)
                                                } else {
                                                    setNotice("Couldn't load playlist \u201C${playlist.title}\u201D from YouTube Music.", true)
                                                }
                                            }
                                        },
                                        onOpenAlbum = openAlbum,
                                        onOpenArtist = openArtist,
                                        onSearchSuggestion = { suggestion ->
                                            searchController.onQueryChange(suggestion)
                                            searchController.submitNow()
                                        },
                                        onRetry = searchController::retry,
                                        onShowLyrics = { activeOverlay = DesktopDestination.Lyrics },
                                        notice = discoveryNotice,
                                        onDismissNotice = { discoveryNotice = null },
                                        isLoadingMore = searchState.isLoadingMore,
                                        loadMoreError = searchState.loadMoreError,
                                        onLoadMore = searchController::loadMore,
                                        results = searchResultsForDisplay(),
                                    )
                                    ContentTarget.Main(DesktopDestination.Home) -> HomeScreen(
                                        windowWidth = windowWidth,
                                        recent = remember(libraryData.history, libraryData.tracks, libraryData.nextId) {
                                            store.recentHistory(40).map { it.second }.distinctBy { it.id }
                                        },
                                        recentEntries = recentEntries,
                                        saved = remember(libraryData.savedTracks, libraryData.tracks) {
                                            libraryData.savedTracks.asReversed().mapNotNull { libraryData.tracks[it.trackId] }
                                        },
                                        playCounts = playCounts,
                                        feed = homeFeed,
                                        currentTrackId = activeTrackId,
                                        playbackState = playbackState,
                                        actions = trackActions,
                                        onShowLyrics = { activeOverlay = DesktopDestination.Lyrics },
                                        onPlayTrack = { track, context -> coordinator.playTrack(track, context) },
                                        onSearchFocus = { searchFocusRequester.requestFocus() },
                                        onOpenExplore = { selectedDestination = DesktopDestination.Explore },
                                        onOpenLibrary = { selectedDestination = DesktopDestination.Library },
                                        onOpenHistory = { selectedDestination = DesktopDestination.History },
                                        onOpenAlbum = openAlbum,
                                        onOpenArtist = openArtist,
                                        onRetryFeed = { homeFeedController.retry(tasteProfile) },
                                        notice = discoveryNotice,
                                        onDismissNotice = { discoveryNotice = null },
                                    )
                                    ContentTarget.Main(DesktopDestination.Explore) -> ExploreScreen(
                                        repository = discoveryRepository,
                                        windowWidth = windowWidth,
                                        currentTrackId = activeTrackId,
                                        playbackState = playbackState,
                                        actions = trackActions,
                                        onPlayTrack = { track, context -> coordinator.playTrack(track, context) },
                                        onOpenAlbum = openAlbum,
                                        onShowLyrics = { activeOverlay = DesktopDestination.Lyrics },
                                        notice = discoveryNotice,
                                        onDismissNotice = { discoveryNotice = null },
                                    )
                                    is ContentTarget.Detail -> when (val detail = target.target) {
                                        is DetailTarget.Album -> AlbumDetailScreen(
                                            album = detail.album,
                                            repository = discoveryRepository,
                                            currentTrackId = activeTrackId,
                                            playbackState = playbackState,
                                            actions = trackActions,
                                            onPlayTrack = { track, context -> coordinator.playTrack(track, context) },
                                            onShuffle = shuffleAndPlay,
                                            onBack = goBack,
                                            onOpenArtist = openArtistFromDetail,
                                            onShowLyrics = { activeOverlay = DesktopDestination.Lyrics },
                                            isAlbumSaved = libraryData.savedAlbums.any { it.id == detail.album.browseId },
                                            onToggleAlbumSave = toggleAlbumSaved,
                                            notice = discoveryNotice,
                                            onDismissNotice = { discoveryNotice = null },
                                        )
                                        is DetailTarget.Artist -> ArtistDetailScreen(
                                            artist = detail.artist,
                                            repository = discoveryRepository,
                                            windowWidth = windowWidth,
                                            currentTrackId = activeTrackId,
                                            playbackState = playbackState,
                                            actions = trackActions,
                                            onPlayTrack = { track, context -> coordinator.playTrack(track, context) },
                                            onShuffle = shuffleAndPlay,
                                            onBack = goBack,
                                            onOpenAlbum = { album -> pushDetail(DetailTarget.Album(album)) },
                                            onOpenArtist = openArtistFromDetail,
                                            onShowLyrics = { activeOverlay = DesktopDestination.Lyrics },
                                            isArtistFollowed = !detail.artist.id.isNullOrBlank() &&
                                                libraryData.followedArtists.any { it.id == detail.artist.id },
                                            onToggleArtistFollow = toggleArtistFollowed,
                                            notice = discoveryNotice,
                                            onDismissNotice = { discoveryNotice = null },
                                        )
                                    }
                                    ContentTarget.Main(DesktopDestination.Library) -> LibraryScreen(
                                        windowWidth = windowWidth,
                                        data = libraryData,
                                        store = store,
                                        actions = trackActions,
                                        currentTrackId = activeTrackId,
                                        playbackState = playbackState,
                                        onPlayTrack = { track, context -> coordinator.playTrack(track, context) },
                                        onPlayList = { list -> list.firstOrNull()?.let { coordinator.playTrack(it, list) } },
                                        onOpenPlaylists = { selectedDestination = DesktopDestination.Playlists },
                                        onOpenPlaylist = { id ->
                                            requestedPlaylistId = id
                                            selectedDestination = DesktopDestination.Playlists
                                        },
                                        onShowLyrics = { activeOverlay = DesktopDestination.Lyrics },
                                        notice = discoveryNotice,
                                        onDismissNotice = { discoveryNotice = null },
                                        onOpenAlbum = openAlbum,
                                        onOpenArtist = openArtist,
                                    )
                                    ContentTarget.Main(DesktopDestination.Playlists) -> PlaylistsScreen(
                                        windowWidth = windowWidth,
                                        store = store,
                                        queueTracks = queue,
                                        actions = trackActions,
                                        currentTrackId = activeTrackId,
                                        playbackState = playbackState,
                                        onPlayTrack = { track, context -> coordinator.playTrack(track, context) },
                                        onPlayList = { list -> list.firstOrNull()?.let { coordinator.playTrack(it, list) } },
                                        onShuffleList = shuffleAndPlay,
                                        onShowLyrics = { activeOverlay = DesktopDestination.Lyrics },
                                        notice = discoveryNotice,
                                        onDismissNotice = { discoveryNotice = null },
                                        initialPlaylistId = requestedPlaylistId,
                                        onConsumeInitialPlaylist = { requestedPlaylistId = null },
                                    )
                                    ContentTarget.Main(DesktopDestination.History) -> HistoryScreen(
                                        store = store,
                                        currentTrackId = activeTrackId,
                                        playbackState = playbackState,
                                        onPlayTrack = { track, context -> coordinator.playTrack(track, context) },
                                        onPlayList = { list -> list.firstOrNull()?.let { coordinator.playTrack(it, list) } },
                                    )
                                    ContentTarget.Main(DesktopDestination.Stats) -> StatsScreen(store = store)
                                    ContentTarget.Main(DesktopDestination.Settings) -> SettingsScreen(
                                        settings = settings,
                                        library = libraryData,
                                        dataDir = VelunePaths.dataDir().toString(),
                                        onUpdate = { updated -> settingsStore.update { updated } },
                                        onClearTokens = { settingsStore.clearPoTokens() },
                                        onOpenGitHubHub = { activeOverlay = DesktopDestination.GitHubHub },
                                    )
                                    else -> Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        EmptyState(
                                            title = "Nothing here",
                                            description = "Choose a destination from the sidebar.",
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // â€” Now-playing pill appears only once a track is loaded/playing â€”
                if (controllerTrack != null) {
                    NowPlayingBar(
                        currentTrack = controllerTrack,
                        playbackState = playbackState,
                        positionMs = currentPositionMs,
                        durationMs = currentDurationMs,
                        windowWidth = windowWidth,
                        shuffleEnabled = shuffleEnabled,
                        onToggleShuffle = {
                            queueManager.toggleShuffle()
                            settingsStore.update { it.copy(shuffleEnabled = queueManager.shuffleEnabled.value) }
                        },
                        repeatMode = repeatMode,
                        onCycleRepeat = {
                            queueManager.cycleRepeatMode()
                            settingsStore.update { it.copy(repeatMode = queueManager.repeatMode.value.name) }
                        },
                        errorMessage = playbackError.value,
                        onDismissError = { playbackError.value = null },
                        onTogglePlay = { coordinator.togglePlayPause() },
                        onSkipNext = { coordinator.skipNext() },
                        onSkipPrevious = { coordinator.skipPrevious() },
                        volume = settings.volume,
                        onVolumeChange = onVolumeChange,
                        onSeek = { posMs ->
                            scope.launch { controllerState.value?.seek(posMs) }
                        },
                        onExpand = { activeOverlay = DesktopDestination.NowPlaying },
                    )
                }

                // â€” Overlay layer: expanded player / queue / lyrics â€”
                activeOverlay?.let { overlay ->
                    Box(
                        modifier = Modifier.fillMaxSize().background(VelunePalette.Scrim),
                    ) {
                        when (overlay) {
                            DesktopDestination.NowPlaying -> NowPlayingScreen(
                                coordinator = coordinator,
                                queueManager = queueManager,
                                store = store,
                                controller = controllerState.value,
                                sleepTimer = sleepTimer,
                                currentTrack = controllerTrack,
                                playbackState = playbackState,
                                positionMs = currentPositionMs,
                                durationMs = currentDurationMs,
                                windowWidth = windowWidth,
                                onClose = { activeOverlay = null },
                                scope = scope,
                                onOpenQueue = { activeOverlay = DesktopDestination.Queue },
                                onOpenLyrics = { activeOverlay = DesktopDestination.Lyrics },
                                volume = settings.volume,
                                onVolumeChange = onVolumeChange,
                                onViewAlbum = { track ->
                                    val target = albumDetailTarget(track)
                                    if (target == null) {
                                        setNotice("This track has no album information.", true)
                                    } else {
                                        activeOverlay = null
                                        openAlbum(target)
                                    }
                                },
                                onViewArtist = { track, onResult ->
                                    viewArtistFromTrack(track, onResult)
                                },
                            )
                            DesktopDestination.Queue -> QueueScreen(
                                queueManager = queueManager,
                                currentTrackId = controllerTrack?.id,
                                playbackState = playbackState,
                                onPlayTrack = { track, context -> coordinator.playTrack(track, context) },
                                onRemoveFromQueue = { index ->
                                    val wasCurrent = queueManager.currentIndex.value == index
                                    val removed = queueManager.removeAt(index)
                                    if (removed && wasCurrent) {
                                        val next = queueManager.currentTrack
                                        if (next != null) {
                                            scope.launch {
                                                coordinator.playTrack(next, queueManager.queue.value)
                                            }
                                        } else {
                                            scope.launch { coordinator.stop() }
                                        }
                                    }
                                },
                                onClearQueue = {
                                    queueManager.clear()
                                    scope.launch { coordinator.stop() }
                                },
                                onToggleShuffle = {
                                    queueManager.toggleShuffle()
                                    settingsStore.update { it.copy(shuffleEnabled = queueManager.shuffleEnabled.value) }
                                },
                                onCycleRepeat = {
                                    queueManager.cycleRepeatMode()
                                    settingsStore.update { it.copy(repeatMode = queueManager.repeatMode.value.name) }
                                },
                                onClose = { activeOverlay = DesktopDestination.NowPlaying },
                            )
                            DesktopDestination.Lyrics -> LyricsScreen(
                                controller = lyricsController,
                                currentTrack = controllerTrack,
                                positionMs = currentPositionMs,
                                playbackState = playbackState,
                                onClose = { activeOverlay = DesktopDestination.NowPlaying },
                                onSeek = { ms -> scope.launch { controllerState.value?.seek(ms) } },
                            )
                            DesktopDestination.GitHubHub -> GitHubHubScreen(
                                repoService = githubRepoService,
                                releaseService = githubReleaseService,
                                updateService = githubUpdateService,
                                issueService = githubIssueService,
                                onClose = { activeOverlay = null },
                            )
                            else -> Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                EmptyState(
                                    title = "Nothing here",
                                    description = "Choose a destination from the sidebar.",
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

