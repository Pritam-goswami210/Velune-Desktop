# Velune Desktop — V2 Search & Explore Refinement (Phase 7)

Branch: `v2-now-playing-redesign` (continues Phase 6 `f109bbb`; no push, no history rewrite).
Scope: Search & Explore only. Velune identity (charcoal surfaces, Volt `#C7F36B`, Manrope /
JetBrains Mono, existing logo, tokens and shared components) is unchanged. No new
dependencies, no fabricated results/categories/albums, no full Album & Artist detail
experience (deferred).

Screenshots in `docs/screenshots/` (1920×1080, isolated data dir `build/test-data-phase7`):

- `v2-phase7-search-initial.png` — initial Search state: persisted recent searches + real
  YouTube Music browse categories
- `v2-phase7-search-results.png` — live query: Top result, category filter pills with real
  counts, Songs rows, Artists/Albums/Playlists sections
- `v2-phase7-search-albums.png` — Albums filter with real album artwork, titles, artists
- `v2-phase7-explore.png` — Explore: New releases grid + YouTube Music pick shelves
- `v2-phase7-album-detail.png` — Album detail opened from a Search album card

## 1. Original problems found by inspection

- `MusicRepository.search` used a single unfiltered InnerTube call and returned only
  `List<DesktopTrack>`. Albums, artists and playlists from the real provider were parsed as
  songs or dropped, and there was no way to tell a failed category from an empty one.
- The inline `SearchResultsScreen` in `VeluneDesktopApp.kt` rendered one flat track list with
  no Top result, no category filters and no artwork beyond the row thumbnail.
- Blank query showed nothing at all: no initial Search state, no recent searches and no
  browse categories. `SearchField` had no clear affordance or Escape handling.
- Focused search on an empty query still showed whichever destination was selected.
- Explore album rows had only a play button and a bare icon: no Save, no three-dot actions,
  no lyrics hook, no action notice, and no real subtitle on the header. Grids ignored the
  sidebar width (`columnsFor(windowWidth)`).
- Explore errors and empties used a bare text block with no retry, and loading had no
  skeleton state matching the shared loading system.

## 2. Design decisions

- **Typed multi-category search**: `YouTubeGateway` exposes `search(query, SearchFilter)`
  and `playlistTracks(playlistId)`. `MusicRepository.search(query)` runs the provider's own
  filters in parallel — `FILTER_SONG`, `FILTER_ALBUM`, `FILTER_ARTIST`, and both
  `FILTER_FEATURED_PLAYLIST` + `FILTER_COMMUNITY_PLAYLIST` merged/deduped — and returns
  `MusicSearchResults(tracks, albums, artists, playlists, failedCategories)`. Only a total
  failure throws `StreamResolutionException`; partial failures are listed in
  `failedCategories` so an empty list is never shown as an honest "no results".
- **Provider-faithful types**: songs → `DesktopTrack`, albums → `DiscoveryAlbum`,
  artists → `DiscoveryArtist`, playlists → `MusicPlaylistResult` (real YouTube Music
  playlists, distinct from local Velune playlists). No category is invented.
- **Initial Search state**: a blank query with the search field active shows persisted
  recent searches plus real YouTube Music browse categories from
  `DiscoveryRepository.browseCategories()` (mood/genre titles via `YouTube.moodAndGenres()`,
  trimmed/deduped, max 12, empty on failure). Clicking a chip fills and submits the query.
  `AppSettings.recentSearches` persists up to 8 queries (case-insensitive dedupe, newest
  first) through the existing `SettingsStore`; a query is recorded once a finished result
  arrives.
- **Search results screen** (extracted to `ui/screens/SearchResultsScreen.kt`):
  - Prominent **Top result** card (first song, else first album, else first artist, else
    first playlist) with artwork, type badge, real metadata and a primary action.
  - **Filter pills** `All`, `Songs`, `Albums`, `Artists`, `Playlists` with real counts;
    per-category empty message and a Retry action when that category failed.
  - **Songs** use the shared `TrackRow` + `SaveToggleButton` + `TrackActionsMenu` wired to
    the shared `TrackActionHandlers` (Play next, Add to queue, Add/New playlist, Save, View
    album, Play artist, Share, Show lyrics for the loaded track).
  - **Albums** reuse `AlbumCard` and open the real Explore album detail; **Artists** reuse
    `ArtistCard` and play real top songs via `DiscoveryRepository.artistTopTracks`;
    **Playlists** load real tracks with `MusicRepository.playlistTracks` and play them, with
    honest notices when loading fails.
  - Loading uses the existing `SkeletonSectionHeader`/`SkeletonGrid`/`SkeletonTrackCard`/
    `SkeletonTrackList` components; errors show the provider message, Retry and an empty
    state; a query with no results shows "Nothing found" (never stale results, because the
    screen only receives results whose `submittedQuery` matches the trimmed query).
  - `SearchField` gained a clear (`×`) control and Escape-to-clear. Sidebar navigation and
    opening an album clear the query and cancel in-flight requests; the existing debounced
    latest-wins `SearchController` is unchanged.
- **Explore**: header with eyebrow, title, real dynamic summary (`exploreSummary`) and a
  Refresh button; album detail header shows real artist/year/track-count metadata, Play all
  plus per-row Save and `TrackActionsMenu`; home shelves reuse `TrackShelf` with actions and
  lyrics; grids use `contentGridColumns(windowWidth)` (sidebar-aware) through
  `ResponsiveGrid`; loading, error, empty and retry states use shared skeletons and panels.
  No fake recommendations or albums; full Album & Artist experience remains a future phase.

## 3. Modified / added files

- `src/main/kotlin/com/nikhil/desktop/music/MusicRepository.kt` — `YouTubeGateway.search(query,
  filter)` + `playlistTracks(id)`, `MusicPlaylistResult`, expanded `MusicSearchResults`
  (`albums`, `artists`, `playlists`, `failedCategories`, `isEmpty`), typed parallel
  multi-category `search`, dedupe/type filtering, `playlistTracks`, `safeProvider`.
- `src/main/kotlin/com/nikhil/desktop/music/DiscoveryRepository.kt` — `DiscoveryGateway.moodGenres`,
  `Default.moodGenres`, `browseCategories()`.
- `src/main/kotlin/com/nikhil/desktop/settings/SettingsStore.kt` — `recentSearches` on
  `AppSettings`, `normalizeRecentSearches`, `withRecentSearch`.
- `src/main/kotlin/com/nikhil/desktop/ui/components/SearchField.kt` — clear button,
  Escape-to-clear, `onClear`.
- `src/main/kotlin/com/nikhil/desktop/ui/screens/SearchModels.kt` (new) — `SearchCategory`,
  `TopSearchResult`, `topSearchResult`, `searchCategoryCount`, `isCategoryFailed`,
  `searchResultSummary`, `searchFailureNotice`.
- `src/main/kotlin/com/nikhil/desktop/ui/screens/SearchResultsScreen.kt` (new) — `SearchScreen`,
  initial view, results view, filter pills, Top result, playlist card, partial-failure
  banner, category messages, suggestion chips.
- `src/main/kotlin/com/nikhil/desktop/ui/screens/ExploreScreen.kt` — refined header,
  `exploreSummary`, actions/save/menu on album rows, shelves with actions/lyrics, notice
  banner, grid columns, skeleton/empty/error/retry states.
- `src/main/kotlin/com/nikhil/desktop/ui/VeluneDesktopApp.kt` — removed inline search screen;
  `searchActive`, recent-search persistence, browse-category loading, search actions
  (play artist/playlist, open album in Explore), Explore wiring (`actions`, `onShowLyrics`,
  `notice`, `onDismissNotice`).
- Tests: `MusicRepositoryTest.kt` (typed search, partial/total failure, duplicate dropping,
  `playlistTracks`), `DiscoveryRepositoryTest.kt` (`browseCategories` trim/dedupe/degrade),
  `SettingsStoreTest.kt` (recents dedupe/cap/persist), `PlaybackCoordinatorTest.kt` (new
  gateway methods), `SearchExploreUiTest.kt` (new: top result priority, category counts and
  failure mapping, summary strings, Explore summary).

## 4. Verified functionality & exact test results

Full build + test command:

```
$env:JAVA_HOME="C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"
.\gradlew.bat compileKotlin test --console=plain
```

Result: **BUILD SUCCESSFUL**, **28 suites / 184 tests / 0 failures / 0 errors / 0 skipped**
(Phase 6 was 27 suites / 174 tests). Pre-existing `URL` deprecation warnings only; no new
warnings from these files. Live provider probe tests (`LiveResolutionTest`,
`StreamDiagnosticTest`, `DiscoveryProbeTest`, `ClientProbeDiagTest`) were not changed.

Covered by unit tests:

- query handling: trim, blank query, recent-search normalisation/dedupe/cap/persistence;
- result-type mapping: typed lists, drop duplicates, drop wrong-type items;
- empty results vs failed categories (`failedCategories`, total failure message/cause);
- multiple searches / stale protection (existing `SearchControllerTest` unchanged);
- playback from search / queue / save / navigation regressions through existing
  `TrackActionsTest`, `PlaybackCoordinatorTest`, `QueueManagerTest`, `PlaybackStateTest`.

## 5. Runtime verification (basic smoke, isolated data dir)

Launched with `VELUNE_DATA_DIR=D:\velunu\desktop\build\test-data-phase7`:

- Opened search field on a clean profile: initial Search state appeared with real YouTube
  Music browse categories (`Chill`, `Commute`, `Energize`, …) and no recent searches.
- Typed `Arijit Singh`: results showed real counts (`20 songs · 20 albums · 9 artists ·
  40 playlists`), Top result song card with artwork, filter pills, and Songs rows with
  artwork, duration, save icon and play button.
- Clicked clear (`×`), clicked Albums filter: real album grid with artwork/artist; clicked
  an album card → navigated to Explore album detail ("The Arijit Singh Collection", 2023,
  15 tracks) with real track list, Play all, per-row save/menu.
- Back to Explore: New releases (24 albums) and 2 YouTube Music pick shelves rendered with
  real data.
- Clicked browse category `Chill`: query filled and submitted, real results shown.
- Clicked play on the first search row: track started playing (0:17 → 0:51) and queue
  context was the search result list; three-dot menu opened with Play next, Add to queue,
  Add/New playlist, Save, View album, Play artist, Share, Show lyrics.
- App process stopped and isolated test data dir removed after the check.

Not exercised at runtime: provider failure/offline paths (covered by unit tests), narrow
window resize, hover/timing polish (deliberately out of scope).

## 6. Limitations & upstream restrictions

- No artist detail or YouTube playlist detail screen exists in this phase: artist cards play
  real top songs; playlist cards load and play real playlist tracks with honest notices.
  Full Album & Artist Experience is deferred to a later phase.
- Search does not consume InnerTube continuation tokens; each category shows the first
  provider page, and playlists merge the featured + community filters (deduped).
- Provider failures (network, sign-in / bot-check, unavailable streams) surface as errors
  or notices; partial category failures show a banner with Retry instead of pretending the
  category is empty.
- Browse categories come from YouTube Music mood/genres; when that request fails the section
  is simply hidden (no invented categories).
- Recent searches are stored locally in `settings.json` (max 8) and are not synced.
- Runtime playback succeeded in this session; provider availability can still vary by
  network/IP (previous sessions saw bot-check/sign-in errors).

## 7. Deferred work

- Full Album & Artist Experience (artist page, album page outside Explore, playlist detail).
- Search pagination/continuation and additional provider filters.
- Recent-search removal/clear-all UI and cross-device sync.
