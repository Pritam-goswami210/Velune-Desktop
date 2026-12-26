# Velune Desktop V2 — Functional Audit (V1.0.0 baseline)

Audit date: 2026-12-25
Baseline: branch `v2-functional-foundation` created from `main` @ `1ccdc30` ("Velune Desktop v1.0.0").
Method: full read of `src/main/kotlin` (UI, player, lyrics, storage, music, discovery) and `src/test/kotlin`; baseline test run (`gradlew test --rerun-tasks`: 18 suites, 134 tests, 0 failures); live HTTP probe of the LRCLIB endpoint. Runtime behaviour marked *Unverified* has not yet been exercised in the running app at audit time.

Legend for interaction status:
- **Working** — control is wired to a real implementation and persists/acts as labelled.
- **Partially working** — control does something real but is incomplete, silent, or state goes stale.
- **Broken** — control exists but calling it does nothing, or the screen/feature is unreachable.
- **Not implemented** — capability does not exist in the codebase.
- **Unverified** — wired to real code but not yet exercised end-to-end in this audit.

---

## 1. App shell and navigation

| Control | Location | Status | Evidence |
|---|---|---|---|
| Sidebar destinations (Home, Explore, Library, Playlists, History, Stats, Settings) | `ui/navigation/AppSidebar.kt`; `ui/VeluneDesktopApp.kt:254-263` | Working | `onSelect` sets `selectedDestination`; all 7 are rendered in the `AnimatedContent` `when` (`VeluneDesktopApp.kt:318-415`). |
| Sidebar collapse to rail / hidden | `ui/layout/` + `VeluneDesktopApp.kt:241-242` | Working | `sidebarModeFor(windowWidth)` returns Full/Rail/Hidden (`AppSidebar.kt:63-67`). |
| Top-bar search input (debounced) | `VeluneDesktopApp.kt:283-291`, `ui/SearchController` | Working | `searchController::onQueryChange`, `submitNow`, `clear`; covered by `SearchControllerTest`. |
| Ctrl+K focuses search | `Main.kt:39-50` | Unverified | Key handler calls `searchFocusRequester.requestFocus()`; no automated UI check. |
| Version badge "v1.0.0" | `VeluneDesktopApp.kt:292-297` | Working (static) | Static text, not a control. |
| PlaceholderDestination fallback | `VeluneDesktopApp.kt:414, 492, 501-513` | Working (dead code) | All 7 sidebar destinations and all 3 overlay destinations have explicit branches; the fallback is unreachable. Its comment ("Explore isn't wired") is stale — Explore is wired. |

## 2. Search results (`VeluneDesktopApp.kt:517-627`)

| Control | Status | Evidence |
|---|---|---|
| Track card click → play / pause | Working | `onPlay = { onPlayTrack(track, results.tracks) }` → `coordinator.playTrack`. |
| Save / Saved pill | Working | `savedIds` derived from collected `libraryData.savedTracks` (`VeluneDesktopApp.kt:245-247`) → reactive; `store.toggleTrackSaved` persists before emitting. |
| Retry | Working | `searchController::retry`. |
| Loading / empty / error states | Working | Lines 569-624 render Searching…, error+Retry, "Nothing found", results, or prompt. |

## 3. Home (`ui/screens/HomeScreen.kt`)

| Control | Status | Evidence |
|---|---|---|
| Recent / saved / feed track cards | Working | Callbacks `onPlayTrack`, `onOpenAlbum`, `onPlayArtist` wired in `VeluneDesktopApp.kt:334-370`. |
| Artist card click → play artist top tracks | Working | `VeluneDesktopApp.kt:356-366` calls `discoveryRepository.artistTopTracks(name)` and plays the list or shows a notice. |
| Album card click → Explore album detail | Working | `onOpenAlbum` sets `exploreAlbumRequest` + navigates to Explore (`VeluneDesktopApp.kt:352-355`). |
| "Open Explore / Library / History" links | Working | `VeluneDesktopApp.kt:349-351`. |
| Retry feed / notice dismiss | Working | `homeFeedController.retry(tasteProfile)`; `discoveryNotice = null`. |

## 4. Explore (`ui/screens/ExploreScreen.kt`)

Explore is fully backed by `DiscoveryRepository` (YouTube Music new releases, home shelves, album browse); it is **not** a placeholder.

| Control | Status | Evidence |
|---|---|---|
| Refresh | Working | `exploreContent()` re-run via `refreshKey++` (lines 79-89, 144-149). |
| New-release album card → album detail | Working | `AlbumCard(onClick = { selectedAlbum = albumItem })` (lines 184-187). |
| Home shelf track → play shelf as queue | Working | `TrackShelf(onPlay = { onPlayTrack(track, section.tracks) })` (lines 195-201). |
| Album detail "Back" | Working | `PillButton(text = "← Back")` — functional but uses a Unicode arrow instead of an icon (lines 229). |
| Album detail "Play all" | Working | `tracks.firstOrNull()?.let { onPlayTrack(it, tracks) }` (lines 272-279). |
| Album track Save / Saved | Working | `savedIds` from collected library data; `onToggleSave` → `store.toggleTrackSaved` (lines 310-323). |
| Loading / empty / error + Retry | Working | Lines 158-204, 291-328. |
| Artist detail view | Not implemented | No artist screen exists; `DiscoveryRepository.searchArtists` is unused by UI. |

## 5. Library (`ui/screens/LibraryScreen.kt`)

| Control | Status | Evidence |
|---|---|---|
| Tabs Songs / Playlists | Working | `selectedTab` state, `LibraryTab` clickable (lines 70-104, 239-256). |
| Play all saved | Working | `onPlayList(savedSongs)` (lines 89-95). |
| Saved track card click | Working | `onPlayTrack(track, savedSongs)` (line 123). |
| Remove saved track | Working | `store.removeTrack(track.id)`; store persists before StateFlow update (`VeluneStore.kt:119-122, 360-363`). |
| Playlist row Play / Delete | Working | Lines 150-161. |
| Albums / Artists tabs | Not implemented | Deliberately removed in V1 because no UI can populate them (comment lines 68-69); `store.saveAlbum/followArtist` exist but are unused. |
| Empty states | Working | Lines 108-112, 137-141. |

## 6. Playlists (`ui/screens/PlaylistsScreen.kt`)

| Control | Status | Evidence |
|---|---|---|
| Name field + New playlist | Working | `store.createPlaylist` with empty/too-long validation errors shown (lines 92-122; `VeluneStore.kt:172-185`). |
| Open/Close, Play, Delete playlist | Working | Lines 148-174. |
| Play all, Add queue, Add saved, status message | Working | Lines 225-255 (`addTracksToPlaylist` deduplicates). |
| Track row play / Remove | Working | Lines 279-282. |
| Move track up / down | Working | `store.movePlaylistTrack` (lines 280-281; `VeluneStore.kt:242-253`). **UI uses "↑"/"↓" text glyphs** (lines 350-351) instead of icons, with no accessible label beyond the glyph. |
| Empty states | Working | Lines 124-135, 257-265. |

## 7. History (`ui/screens/HistoryScreen.kt`) and Stats

| Control | Status | Evidence |
|---|---|---|
| Play recent | Working | `onPlayList(entries.map { it.second }.distinctBy { it.id })` (lines 65-69). |
| Clear history | Working | `store.clearHistory()` (line 72). |
| Row play / Remove | Working | Lines 105-112, 144-153. |
| Grouping by day | Working | `historyBucket` (lines 119-127). |
| Stats screen | Working (read-only) | `StatsScreen(store)`; no interactive controls. |

## 8. Settings (`ui/screens/SettingsScreen.kt`)

| Control | Status | Evidence |
|---|---|---|
| PoToken fields (Player/GVS/fallback) | Working | Local state + `Save tokens` → `settingsStore.update`, applied via `SettingsStore.open(apply = true)`. |
| Web client PoTokens toggle | Working | Lines 88-98. |
| Save tokens / Clear tokens | Working | Lines 104-130, confirmation text. |
| About version string | Working (stale text) | Line 68 still says "Velune Desktop 0.2.0 · backend integration" after the app badge moved to v1.0.0. |

## 9. Now-playing bar (`ui/player/NowPlayingBar.kt`)

| Control | Status | Evidence |
|---|---|---|
| Appears only when a track is loaded | Working | `if (currentTrack == null) return`; shown when `controllerTrack != null` (`VeluneDesktopApp.kt:422`). |
| Artwork/metadata click → expand | Working | `onExpand = { activeOverlay = NowPlaying }` (`VeluneDesktopApp.kt:452`). |
| Play/Pause, Previous, Next | Working | `coordinator.togglePlayPause/skipNext/skipPrevious` (lines 441-443). |
| Shuffle / Repeat (persisted) | Working | Lines 430-438 write `settingsStore`. |
| Progress seek (click + drag) | Working | `pointerInput` `detectTapGestures` + `detectDragGestures` (lines 317-326) → `onSeek` → `controller.seek`. |
| Volume slider | Working | `settingsStore.update` + `controller.setVolume` (lines 445-448); hidden below 640dp. |
| Error strip dismiss | Working | Lines 101-122, 440. |
| Responsive hiding (meta < 1024dp, volume < 640dp) | Working | Lines 91-92, 179, 245. |

## 10. Expanded Now Playing (`ui/screens/NowPlayingScreen.kt`)

| Control | Status | Evidence |
|---|---|---|
| Close | Working | `onClose = { activeOverlay = null }` (`VeluneDesktopApp.kt:473`). |
| Save / Saved pill | **Partially working** | `isSaved = store.isTrackSaved(track.id)` (line 103) is read without collecting `store.data`, so the label/state does not recompose after a toggle. Persistence itself works. |
| Share button | **Partially working** | `shareTrack` copies `https://music.youtube.com/watch?v=<id>` but swallows clipboard exceptions and shows no success/failure feedback (lines 250-258, 376-384). |
| Three-dot menu (TrackActionsMenu) | **Broken** | `ui/actions/TrackActionsMenu.kt:43-53`: `expanded` starts `false` and nothing ever sets it `true`; there is no triggering button. Menu is unreachable. |
| ↳ Play next (menu) | **Broken** | `NowPlayingScreen.kt:263`: calls `coordinator.playTrack(t, listOf(t))` — replaces the queue and plays now instead of queueing next. |
| ↳ Add to queue (menu) | Working once menu opens | `queueManager.addTrack(t)` (line 264). |
| ↳ Add to playlist (menu) | **Broken** | Item disabled (`TrackActionsMenu.kt:68-75`); no playlist picker. |
| ↳ New playlist (menu) | **Broken** | Callback is an empty comment (`NowPlayingScreen.kt:265`). |
| ↳ Save / Remove from saved (menu) | Working once menu opens | `store.toggleTrackSaved(t)` (line 266); same stale-label issue as Save pill. |
| ↳ View album (menu) | **Broken** | Empty callback (`NowPlayingScreen.kt:267`). |
| ↳ View artist (menu) | **Broken** | Empty callback (`NowPlayingScreen.kt:268`). |
| ↳ Download (menu) | Not implemented | Disabled item (`TrackActionsMenu.kt:106-113`); no download backend. |
| ↳ Share track (menu) | **Broken** | Empty callback (`NowPlayingScreen.kt:262`). |
| ↳ Show lyrics (menu) | **Broken** | Empty callback (`NowPlayingScreen.kt:270`). |
| Progress rail seek | **Broken** | `ProgressRail` clickable body is empty (`NowPlayingScreen.kt:435-437`); the `onSeekFraction` callback is never invoked. |
| Shuffle / Previous / Play-Pause / Next / Repeat | Working | Lines 299-323 (shuffle/repeat changes are not persisted to settings here, unlike the bar). |
| Open queue button | **Broken** | Empty `onClick` (`NowPlayingScreen.kt:334-340`). |
| Sleep timer pill | **Broken** | Empty `onClick` (`NowPlayingScreen.kt:341-343`); no duration dialog exists anywhere. |
| Lyrics pill | **Broken** | Empty `onClick` (`NowPlayingScreen.kt:344-346`). |
| Sleep timer remaining + Cancel | **Partially working** | Displays and cancels `sleepTimer` (lines 350-371) but no UI can start a timer, so the row is normally never visible. |
| Sleep timer notice banner dismiss | Working | Lines 156-183 → `sleepTimer.clearNotice()`. |
| Scroll when window is short | Not implemented | Root `Column` has no `verticalScroll`; fixed 320dp artwork + metadata + controls clip in an 800px window. |

## 11. Sleep timer backend (`player/SleepTimerController.kt`)

| Capability | Status | Evidence |
|---|---|---|
| Timed pause with countdown | Working (logic) / Unverified (runtime) | `startTimer` launches expiry job + ticker (lines 64-87); called from nowhere in UI. |
| Stop after current track | Working (logic) / Unverified | `startPauseAtEnd` + `SleepTimerGate`; app FINISHED handler consumes it (`VeluneDesktopApp.kt:226-232`). Requires `activeTrackId != null` to trigger. |
| Cancel / replace active timer | Working (logic) | `cancel()` / `stopJobs()` (lines 99-126). |
| Auto-cancellation on app dispose | Working | Uses composition-owned `scope` (`VeluneDesktopApp.kt:126-131`). |
| Unit tests | Not implemented | No `SleepTimerControllerTest` exists. |

## 12. Queue screen and queue backend (`ui/screens/QueueScreen.kt`, `player/QueueManager.kt`)

| Control | Status | Evidence |
|---|---|---|
| Reachability from UI | **Broken** | `activeOverlay` is only ever assigned `NowPlaying` (`VeluneDesktopApp.kt:452`); `Queue` branch at 476-484 is unreachable. |
| Close / back from Queue | **Broken** | Screen has no close callback; header `CloseIcon` is labelled "Clear queue" (`QueueScreen.kt:94-99`). |
| Clear queue | Partially working | `onClearQueue = { queueManager.clear() }` (`VeluneDesktopApp.kt:483`); audio keeps playing from an empty queue. |
| Shuffle / Repeat controls | **Broken** | Disabled with empty callbacks (`QueueScreen.kt:100-115`, 190-205). |
| Row click → play track | Working once reachable | `onPlayTrack(track, queue)` → `coordinator.playTrack` (`QueueScreen.kt:148, 177`). |
| Remove row | Working once reachable | `queueManager.removeAt(index)`. Removing the current row leaves the engine playing the removed track while the index shifts — edge case not handled. |
| Reorder | Not implemented | `QueueManager.move(from, to)` exists and is tested (`QueueManager.kt:188-210`), no UI control. |
| "Next" pill on row | **Broken semantics** | Calls `queueManager.playNext(listOf(track))` — inserts a duplicate of a track already in the queue. |
| "Up next" section | **Broken semantics** | `queue.indices.filter { it != currentIndex }` (line 155) includes already-played tracks above the current one. |
| Empty state | Working | Lines 119-132. |
| Auto-advance on natural finish | Working | `coordinator.onFinished` → `queue.next(autoComplete = true)` → `playCurrent` (`PlaybackCoordinator.kt:142-156`); covered by `PlaybackCoordinatorTest`/`QueueManagerTest`. |
| QueueManager unit tests | Working | 15 tests in `QueueManagerTest.kt` pass. |

## 13. Lyrics screen and backend (`ui/screens/LyricsScreen.kt`, `lyrics/`)

| Control | Status | Evidence |
|---|---|---|
| Reachability from UI | **Broken** | `Lyrics` overlay branch (`VeluneDesktopApp.kt:485-491`) is never assigned; Now Playing pill is a no-op. |
| LRCLIB provider | **Broken** | `Lyrics.kt:57-69` calls `https://lrclib.net/api/getTracks?...` with `duration` in milliseconds and `album_name` set to the artist name. Live probe: `GET /api/getTracks` returns **404**; `/api/search?track_name=…&artist_name=…` returns 200 with real synced/plain lyrics. |
| Loading state | Working | `LyricsUi.Pending` → `LyricsLoading` (lines 129, 173-194). |
| Empty state ("No lyrics available") | Working | Idle/no result (lines 121-128, 197-207). |
| Error state | Partially working | `LyricsUi.Error` renders, but the controller only emits Error when the coroutine scope is inactive; network failure collapses to Idle ("not found"). |
| Plain lyrics + source | Working | Lines 210-228. |
| Synced lyrics + current-line highlight | Working (logic) | `parseLrc`, `currentLineIndexFor`, `TimedLyricsView` (lines 234-298). |
| Auto-scroll to current line | Not implemented | Dead `LaunchedEffect` at lines 75-87 does nothing ("scroll handled by UI" comment, no scroll). |
| Click lyric line to seek | **Broken** | `onLineClick = { }` (lines 290-292); `LyricsScreen` has no seek callback. |
| Reset on track change | Partially working | Calls `controller.cancel()` / `request()` during composition (lines 62-69) instead of a side effect. |
| No track playing | Not implemented | Idle with `trackId == null` renders an empty body (line 122). |
| Unit tests | Not implemented | No `LyricsController`/`LyricsRepository`/LRCLIB tests exist. |

## 14. Share

| Control | Status | Evidence |
|---|---|---|
| URL format | Working | `https://music.youtube.com/watch?v=<videoId>` (`NowPlayingScreen.kt:377`, `TrackActionsMenu.kt:143-144`). |
| Clipboard copy | Partially working | Copies via AWT clipboard, exceptions silently swallowed, no feedback (`NowPlayingScreen.kt:376-384`). |
| Menu share | **Broken** | Empty callback in `NowPlayingScreen.kt:262`. |
| Unit test | Not implemented | — |

## 15. Icons and shared components

| Item | Status | Evidence |
|---|---|---|
| House icon set (close, queue, share, search, play, pause, download, more, back, settings, plus, heart, save, shuffle, repeat, prev, next, album, artist, check) | Working | Canvas-based, `18dp` / `2px` stroke (`ui/components/Icons.kt`). |
| Missing icons for new/changed controls | Not implemented | No sleep-timer (moon/clock), lyrics (mic), trash/clear, arrow-up/down icons. |
| Unicode glyph placeholders | **Needs replacement** | `PlaylistsScreen.kt:350-351` ("↑"/"↓"); `ExploreScreen.kt:229` ("← Back"). |
| IconButton hover / focus ring / a11y label | Working | `ui/components/IconButton.kt:49-81` (`contentDescription = label`, focus ring, hover background). |
| IconButton tooltip / pressed state | Not implemented | No tooltip, no pressed feedback. |
| compose-icons library | Evaluated, not added | `com.composables:icons-lucide-cmp:2.2.1` exists on Maven Central (POM: "Compose Icons Lucide for Compose Multiplatform"), but the app already has a 20-glyph house set; extending it keeps one visual language and adds no dependency (see V2_PLAN M1 decision). |

## 16. Tests baseline

- `gradlew test --rerun-tasks` on `main` @ `1ccdc30`: BUILD SUCCESSFUL — **18 suites, 134 tests, 0 failures, 0 skipped**.
- Covered: `QueueManager`, `PlaybackCoordinator`, `PlaybackState`, `PlaybackUi`, `VolumeGuard`, `VeluneStore`, `SettingsStore`, `SearchController`, `HomeFeed`, `HomeFeedController`, `HomeContent`, `ArtworkLoader`, `MusicRepository`, `DiscoveryRepository`, discovery probes.
- Not covered at baseline: sleep timer, lyrics (controller/repository/LRCLIB parsing), share/clipboard, track-actions menu logic, playlist dialog validation.

## 17. Summary of defects to fix in Milestone 1

1. Now Playing Save state not reactive; menu save label same.
2. Queue / Lyrics overlays unreachable; no close/back on Queue; clear queue leaves audio playing; shuffle/repeat disabled; reorder missing; "Up next" lists played tracks; row "Next" duplicates.
3. LRCLIB endpoint 404 (wrong path/params/units); lyrics auto-scroll and line-click seek missing; empty state when nothing is playing; request fired during composition.
4. Sleep timer has no duration UI; pause-at-end needs the active track id; no tests.
5. Share has no visible feedback and silent failure; menu share no-op.
6. Three-dot menu has no trigger button; most items are stubs; "Play next" replaces the queue; Download shown disabled.
7. Unicode placeholders in Playlists and Explore; IconButton lacks tooltip/pressed state.
8. Expanded Now Playing seek rail is a no-op; screen not scrollable.
9. Explore is actually wired — stale placeholder comment/dead fallback should be cleaned up; Settings shows stale "0.2.0".
10. Stale V1 README claims about Explore/Queue/Lyrics need to reflect the V2 branch state after M1.
