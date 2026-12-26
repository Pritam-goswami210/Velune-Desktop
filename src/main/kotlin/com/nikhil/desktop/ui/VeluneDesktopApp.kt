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
import com.nikhil.desktop.music.DiscoveryRepository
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
import com.nikhil.desktop.storage.VelunePaths
import com.nikhil.desktop.storage.VeluneStore
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.components.SaveToggleButton
import com.nikhil.desktop.ui.components.SearchField
import com.nikhil.desktop.ui.components.ShimmerHost
import com.nikhil.desktop.ui.components.SkeletonGrid
import com.nikhil.desktop.ui.components.SkeletonTrackCard
import com.nikhil.desktop.ui.layout.ResponsiveGrid
import com.nikhil.desktop.ui.layout.SidebarMode
import com.nikhil.desktop.ui.layout.contentGridColumns
import com.nikhil.desktop.ui.layout.sidebarModeFor
import com.nikhil.desktop.ui.navigation.AppSidebar
import com.nikhil.desktop.ui.navigation.DesktopDestination
import com.nikhil.desktop.ui.player.NowPlayingBar
import com.nikhil.desktop.ui.screens.DesktopTrackCard
import com.nikhil.desktop.ui.screens.EmptyState
import com.nikhil.desktop.ui.screens.ExploreScreen
import com.nikhil.desktop.ui.screens.HistoryScreen
import com.nikhil.desktop.ui.actions.TrackActionHandlers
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

/** Search-key for the content switcher (kept distinct from destination ids). */
private const val KeySearch = "search"

/** Content-switcher ordering used to derive slide direction. */
private val NavKeyOrder = listOf(
    "home", "explore", "library", "playlists", "history", "stats", "settings", "search",
)

/** Slide easing calibrated against the installed Spotify client's production CSS
 *  (xpui/resources): page/slide curve cubic-bezier(.3,0,0,1), 240ms editorial pace. */
private val ScreenSlideEasing = CubicBezierEasing(0.3f, 0f, 0f, 1f)

/**
 * Root scaffold — sidebar | (top bar with search + content) over a persistent now-playing bar.
 *
 * Backend integration: real search + stream resolution via MusicRepository, playback via
 * PlaybackController/PlaybackCoordinator, and persistent library/history/stats/settings
 * from VeluneStore/SettingsStore. No mock data is shown on any screen.
 */
@Composable
fun VeluneDesktopApp(searchFocusRequester: FocusRequester) {
    VeluneDesktopTheme {
        ShimmerHost {
        // — Services (created once, held in composition) —
        val repository = remember { MusicRepository() }
        val discoveryRepository = remember { DiscoveryRepository() }
        val queueManager = remember { QueueManager() }
        val store = remember { VeluneStore.open() }
        val settingsStore = remember { SettingsStore.open(apply = true) }
        val scope = rememberCoroutineScope()

        val controllerState = remember { mutableStateOf<PlaybackController?>(null) }
        val playbackError = remember { mutableStateOf<String?>(null) }

        // Sleep timer and lyrics controllers — composition-scoped, no raw threads.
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

        // — UI state —
        var selectedDestination by remember { mutableStateOf<DesktopDestination>(DesktopDestination.Home) }
        val searchController = remember(scope) {
            SearchController(scope = scope, search = { query -> repository.search(query) })
        }
        val searchState by searchController.state.collectAsState()
        var playbackState by remember { mutableStateOf(PlaybackState.Idle) }
        var controllerTrack by remember { mutableStateOf<DesktopTrack?>(null) }
        var currentPositionMs by remember { mutableStateOf(0L) }
        var currentDurationMs by remember { mutableStateOf(0L) }

        // — Overlay state for expanded player / queue / lyrics —
        var activeOverlay by remember { mutableStateOf<DesktopDestination?>(null) }

        // — Personalized Home feed: real taste profile from history + library —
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
        var exploreAlbumRequest by remember { mutableStateOf<DiscoveryAlbum?>(null) }
        var requestedPlaylistId by remember { mutableStateOf<String?>(null) }
        var discoveryNotice by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(discoveryNotice) {
            if (discoveryNotice != null) {
                delay(5000)
                discoveryNotice = null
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
            val searching = searchState.query.isNotBlank()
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
                    discoveryNotice = copyTrackLink(t).fold(
                        onSuccess = { url -> "Link copied to clipboard: $url" },
                        onFailure = { "Couldn't copy link to clipboard." },
                    )
                },
                onPlayNext = { t ->
                    queueManager.playNext(listOf(t))
                    discoveryNotice = "“${t.title}” will play next."
                },
                onAddToQueue = { t ->
                    queueManager.addTrack(t)
                    discoveryNotice = "Added “${t.title}” to the queue."
                },
                onAddToPlaylist = { playlistId, t ->
                    val name = libraryData.playlists.firstOrNull { it.id == playlistId }?.name ?: "playlist"
                    val added = store.addToPlaylist(playlistId, t)
                    discoveryNotice = if (added) "Added “${t.title}” to $name." else "“${t.title}” is already in $name."
                },
                onCreatePlaylistWithTrack = { name, t ->
                    runCatching { store.createPlaylist(name) }
                        .onSuccess { playlist ->
                            store.addToPlaylist(playlist.id, t)
                            discoveryNotice = "Created playlist “${playlist.name}” with “${t.title}”."
                        }
                        .onFailure { discoveryNotice = it.message ?: "Couldn't create playlist." }
                },
                onToggleSave = { t ->
                    val savedNow = store.toggleTrackSaved(t)
                    discoveryNotice = if (savedNow) "Saved “${t.title}”." else "Removed “${t.title}” from saved."
                },
                onViewAlbum = { track ->
                    val album = track.album
                    if (album == null) {
                        discoveryNotice = "This track has no album information."
                    } else {
                        exploreAlbumRequest = DiscoveryAlbum(
                            browseId = album.id,
                            title = album.title,
                            artistName = track.artists.firstOrNull()?.name,
                            thumbnailUrl = track.thumbnailUrl,
                        )
                        selectedDestination = DesktopDestination.Explore
                    }
                },
                onPlayArtist = { track ->
                    val name = track.artists.firstOrNull()?.name?.trim()
                    if (name.isNullOrEmpty()) {
                        discoveryNotice = "No artist information for this track."
                    } else {
                        scope.launch {
                            val tracks = discoveryRepository.artistTopTracks(name)
                            if (tracks.isNotEmpty()) {
                                discoveryNotice = null
                                coordinator.playTrack(tracks.first(), tracks)
                            } else {
                                discoveryNotice = "No songs found for $name."
                            }
                        }
                    }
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
                            // Leaving search via the sidebar clears the query and cancels requests.
                            searchController.clear()
                            discoveryNotice = null
                        },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        // — Top bar: search pill (Ctrl+K) + version badge (localhost .topbar) —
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
                                // Localhost .search-pill: min(520px, 100%) — 360px under 640dp
                                val pillMax = if (windowWidth < 640.dp) 360.dp else 520.dp
                                SearchField(
                                    value = searchState.query,
                                    onValueChange = searchController::onQueryChange,
                                    focusRequester = searchFocusRequester,
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .widthIn(max = pillMax),
                                    onSearchSubmitted = searchController::submitNow,
                                )
                                Text(
                                    text = "v1.0.0",
                                    style = VeluneType.Timestamp,
                                    color = VelunePalette.TextTertiary,
                                    modifier = Modifier.align(Alignment.CenterEnd),
                                )
                            }
                        }

                        // — Content area: directional slide between destinations —
                        Box(modifier = Modifier.weight(1f)) {
                            val contentKey: String = if (searching) KeySearch else selectedDestination.id
                            AnimatedContent(
                                targetState = contentKey,
                                transitionSpec = {
                                    val forward = NavKeyOrder.indexOf(targetState) >= NavKeyOrder.indexOf(initialState)
                                    if (forward) {
                                        (slideInHorizontally(tween(240, easing = ScreenSlideEasing)) { it / 8 } + fadeIn(tween(160))) togetherWith
                                            (slideOutHorizontally(tween(240, easing = ScreenSlideEasing)) { -it / 8 } + fadeOut(tween(120)))
                                    } else {
                                        (slideInHorizontally(tween(240, easing = ScreenSlideEasing)) { -it / 8 } + fadeIn(tween(160))) togetherWith
                                            (slideOutHorizontally(tween(240, easing = ScreenSlideEasing)) { it / 8 } + fadeOut(tween(120)))
                                    }
                                },
                                label = "screenSlide",
                            ) { key ->
                                when {
                                    key == KeySearch -> SearchResultsScreen(
                                        query = searchState.query,
                                        windowWidth = windowWidth,
                                        results = searchState.results.takeIf {
                                            searchState.submittedQuery == searchState.query.trim()
                                        },
                                        isSearching = searchState.isSearching,
                                        error = searchState.error,
                                        savedIds = savedIds,
                                        currentTrackId = activeTrackId,
                                        playbackState = playbackState,
                                        onPlayTrack = { track, context -> coordinator.playTrack(track, context) },
                                        onToggleSave = { track -> store.toggleTrackSaved(track) },
                                        onRetry = searchController::retry,
                                    )
                                    key == DesktopDestination.Home.id -> HomeScreen(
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
                                        onOpenAlbum = { album ->
                                            exploreAlbumRequest = album
                                            selectedDestination = DesktopDestination.Explore
                                        },
                                        onPlayArtist = { artist ->
                                            scope.launch {
                                                val tracks = discoveryRepository.artistTopTracks(artist.name)
                                                if (tracks.isNotEmpty()) {
                                                    discoveryNotice = null
                                                    coordinator.playTrack(tracks.first(), tracks)
                                                } else {
                                                    discoveryNotice = "No songs found for ${artist.name}."
                                                }
                                            }
                                        },
                                        onRetryFeed = { homeFeedController.retry(tasteProfile) },
                                        notice = discoveryNotice,
                                        onDismissNotice = { discoveryNotice = null },
                                    )
                                    key == DesktopDestination.Explore.id -> ExploreScreen(
                                        repository = discoveryRepository,
                                        windowWidth = windowWidth,
                                        currentTrackId = activeTrackId,
                                        playbackState = playbackState,
                                        savedIds = savedIds,
                                        onPlayTrack = { track, context -> coordinator.playTrack(track, context) },
                                        onToggleSave = { track -> store.toggleTrackSaved(track) },
                                        initialAlbum = exploreAlbumRequest,
                                        onConsumeInitialAlbum = { exploreAlbumRequest = null },
                                    )
                                    key == DesktopDestination.Library.id -> LibraryScreen(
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
                                    )
                                    key == DesktopDestination.Playlists.id -> PlaylistsScreen(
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
                                    key == DesktopDestination.History.id -> HistoryScreen(
                                        store = store,
                                        currentTrackId = activeTrackId,
                                        playbackState = playbackState,
                                        onPlayTrack = { track, context -> coordinator.playTrack(track, context) },
                                        onPlayList = { list -> list.firstOrNull()?.let { coordinator.playTrack(it, list) } },
                                    )
                                    key == DesktopDestination.Stats.id -> StatsScreen(store = store)
                                    key == DesktopDestination.Settings.id -> SettingsScreen(
                                        settings = settings,
                                        library = libraryData,
                                        dataDir = VelunePaths.dataDir().toString(),
                                        onUpdate = { updated -> settingsStore.update { updated } },
                                        onClearTokens = { settingsStore.clearPoTokens() },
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

                // — Now-playing pill appears only once a track is loaded/playing —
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

                // — Overlay layer: expanded player / queue / lyrics —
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
                                    val album = track.album
                                    if (album == null) {
                                        discoveryNotice = "This track has no album information."
                                    } else {
                                        exploreAlbumRequest = DiscoveryAlbum(
                                            browseId = album.id,
                                            title = album.title,
                                            artistName = track.artists.firstOrNull()?.name,
                                            thumbnailUrl = track.thumbnailUrl,
                                        )
                                        selectedDestination = DesktopDestination.Explore
                                        activeOverlay = null
                                    }
                                },
                                onPlayArtist = { track, onResult ->
                                    val name = track.artists.firstOrNull()?.name?.trim()
                                    if (name.isNullOrEmpty()) {
                                        onResult("No artist information for this track.")
                                    } else {
                                        scope.launch {
                                            val tracks = discoveryRepository.artistTopTracks(name)
                                            if (tracks.isNotEmpty()) {
                                                activeOverlay = null
                                                coordinator.playTrack(tracks.first(), tracks)
                                                onResult("Playing top songs by $name.")
                                            } else {
                                                onResult("No songs found for $name.")
                                            }
                                        }
                                    }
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

/** Live search results screen — debounced YouTube Music results, no mock data. */
@Composable
private fun SearchResultsScreen(
    query: String,
    windowWidth: Dp,
    results: MusicSearchResults?,
    isSearching: Boolean,
    error: String?,
    savedIds: Set<String>,
    currentTrackId: String?,
    playbackState: PlaybackState,
    onPlayTrack: (DesktopTrack, List<DesktopTrack>) -> Unit,
    onToggleSave: (DesktopTrack) -> Unit,
    onRetry: () -> Unit,
) {
    val trimmedQuery = query.trim()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 24.dp),
    ) {
        Text(
            text = if (trimmedQuery.isEmpty()) "Search" else "Results for \"$trimmedQuery\"",
            style = VeluneType.ScreenTitle,
            color = VelunePalette.OnSurface,
        )
        Text(
            text = when {
                error != null -> "YouTube Music search failed"
                results != null -> "${results.tracks.size} ${if (results.tracks.size == 1) "track" else "tracks"} from YouTube Music"
                else -> "Searching YouTube Music…"
            },
            style = VeluneType.Micro,
            color = VelunePalette.TextTertiary,
            modifier = Modifier.padding(top = VeluneSpacing.xs),
        )

        error?.let {
            Row(
                modifier = Modifier.padding(top = VeluneSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = it,
                    style = VeluneType.Caption,
                    color = VelunePalette.Negative,
                    modifier = Modifier.weight(1f, fill = false),
                )
                PillButton(text = "Retry", compact = true, primary = true, onClick = onRetry)
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when {
                isSearching -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    SkeletonGrid(
                        columns = contentGridColumns(windowWidth),
                        rows = 2,
                    ) { _ -> SkeletonTrackCard(actionBelow = true) }
                }
                error != null -> EmptyState(
                    title = "Search didn't complete",
                    description = "Check your connection and retry the search.",
                )
                results != null && results.tracks.isEmpty() -> EmptyState(
                    title = "Nothing found",
                    description = "No YouTube Music track matches \"$trimmedQuery\".",
                )
                results != null -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    ResponsiveGrid(
                        columns = contentGridColumns(windowWidth),
                        itemCount = results.tracks.size,
                    ) { index ->
                        val track = results.tracks[index]
                        val saved = track.id in savedIds
                        DesktopTrackCard(
                            track = track,
                            isCurrent = track.id == currentTrackId,
                            playbackState = playbackState,
                            onPlay = { onPlayTrack(track, results.tracks) },
                            actions = {
                                SaveToggleButton(
                                    isSaved = saved,
                                    onToggle = { onToggleSave(track) },
                                )
                            },
                        )
                    }
                }
                else -> Text(
                    text = "Keep typing to search YouTube Music.",
                    style = VeluneType.Body,
                    color = VelunePalette.TextSecondary,
                )
            }
        }
    }
}
