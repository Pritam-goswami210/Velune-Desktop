# Velune Desktop V2 — Global Loading System & Surface Cleanup (Phase 5)

Branch: `v2-now-playing-redesign` (built on Phase 4 `20e1868`; no push, no rewrite).
Scope: replace the remaining colourful/decorative artwork shells and spinner rows with
cohesive dark Velunu surfaces, and add one lightweight, reusable shimmer skeleton system wired
only into screens that genuinely load asynchronously. Phase 1–4 layouts (Expanded Now Playing,
Home, discovery shelves, queue, lyrics, overlays) are otherwise unchanged. No new dependencies,
no palette or font changes, no fabricated content.

Screenshots in `docs/screenshots/` (new files only; prior milestone screenshots untouched):

- `v2-phase5-home-loading.png` — fresh Home loading skeleton at 1920×1080
- `v2-phase5-home-loaded.png` — fresh Home loaded content replacing the skeleton
- `v2-phase5-home-returning.png` — returning Home at 1920×1080 (clean dark surfaces)
- `v2-phase5-search-loading.png` — Search loading skeleton during a new query
- `v2-phase5-search-artwork-loading.png` — Search results loaded while artwork still loads
  (neutral skeleton artwork, no rainbow gradient)
- `v2-phase5-explore-loading.png` — Explore initial loading skeleton
- `v2-phase5-explore-loaded.png` — Explore loaded; real album artwork supplies the colour
- `v2-phase5-album-detail.png` — album detail loaded
- `v2-phase5-library.png` — Library (store-backed, synchronous — no artificial skeleton)
- `v2-phase5-playlists.png` — Playlists (store-backed, synchronous)
- `v2-phase5-history.png` — History (store-backed, synchronous)
- `v2-phase5-stats.png` — Stats (store-backed, synchronous)
- `v2-phase5-home-1200x800.png` — Home at 1200×800
- `v2-phase5-home-900x620.png` — Home at 900×620

## 1. What was actually wrong before Phase 5

The app was already using the V2 dark tokens, so there were no leftover bright page shells.
The real visual noise came from two places:

1. **Colourful artwork fallback shells.** `ArtworkLoader.TrackArtwork` painted a deterministic
   HSL rainbow gradient (`Artwork.kt` `artworkBackground(hue)`, called with `artworkHue(id)` from
   almost every card, row, queue item, hero and the now-playing bar). While artwork downloaded —
   or forever when it failed — every card showed a saturated pink/cyan/orange block. This was
   the old web-preview gradient shell and it fought the charcoal surfaces and made loading look
   like finished, colourful content.
2. **Legacy loading indicators and surface drift.** Home and Explore rendered a single accent
   spinner row (`LoadingRow`) and Search/album detail rendered inline `CircularProgressIndicator`s
   inside otherwise empty layouts. Content then popped in at a different height/structure.
   The legacy `DesktopTrackCard` still carried a heavy 12dp black shadow from M2. Search and
   Explore grids used window-width `columnsFor(windowWidth)`, ignoring the 260dp sidebar, while
   Home had already moved to content-width `homeGridColumns`.

## 2. Audit table

| Existing element | Current appearance | Keep / Modify / Remove | Reason |
| --- | --- | --- | --- |
| `Artwork.kt` `artworkBackground(hue)` HSL fallback | Saturated hue-rotated gradient behind/without artwork on every card, row, queue, hero and player bar | **Remove** (replace with neutral `artworkFallback()`) | Main leftover colourful shell; competed with real album artwork and Volt; made loading look like finished content |
| `TrackArtwork` artwork loading state | Gradient shown while bitmap loads, gradient stays on failure | **Modify** | Shimmer skeleton while loading → real bitmap; neutral charcoal fallback only on failure/no URL; same bounds, no layout shift |
| `artworkHue` / `trackHue` helpers + `hue` arguments everywhere | Derived from id hash; passed through 7 call sites | **Remove** | No longer needed once fallback is neutral; reduces API surface |
| Home `LoadingRow("Finding music…")` / `LoadingRow("Loading music…")` | Accent spinner + text under header | **Replace** | New `PersonalizedSkeleton` / `FreshHomeSkeleton` mirror the section order (header, 156dp shelf cards, artist circles, album grid) |
| Explore `LoadingRow("Loading from YouTube Music…")` | Accent spinner + text | **Replace** | New `ExploreSkeleton` mirrors new-release album grid + shelf rows |
| Explore album-detail loading | Spinner row + extra spinner beside Play all | **Replace** | New `SkeletonTrackList` mirrors indexed rows with Save pill; removes duplicate spinner |
| Search loading | Centered accent spinner + "Searching…" | **Replace** | New `SkeletonTrackCard` grid with same content-width columns as results |
| Lyrics loading | Accent spinner + "Loading lyrics…" | **Replace** | New text-line skeleton; honest loading and no fake lyrics |
| `DesktopTrackCard` artwork shadow | 12dp hard black shadow | **Remove** | Restrained shadows only; active/focus ring still communicates state |
| `HomeTrackCard`, `AlbumCard`, `ArtistCard` artwork | Real artwork with subtle card shadow, Volt focus/active ring | **Keep** | Useful content cards from Phases 3–4; only their fallback gradient is removed |
| Search/Explore grids | `columnsFor(windowWidth)` (ignores sidebar) | **Modify** | `contentGridColumns(windowWidth)` matches Home's content-width grid and skeleton columns |
| `Discover`/`Explore`/`FeedMessage` empty & error panels | `SurfaceMid` panel + BorderSoft | **Keep** | Functional grouping for empty/error/retry; consistent dark treatment |
| Sidebar, top bar, track rows, queue rows, playlists, library, history, stats panels | Tokenised `SurfaceMid`/`SurfaceElev`/`SurfaceRaised` with soft borders | **Keep** | Already cohesive; verified in runtime screenshots |
| Persistent Now Playing bar and expanded Now Playing | SurfaceMid pill with restrained shadow, real artwork | **Keep** (artwork fallback modified via `TrackArtwork`) | Phase 3 layout preserved; only gradient fallback removed |
| Volt `#C7F36B` controls, active/selected rings, progress | Functional accent | **Keep** | Design-system rule: Volt is functional only |
| Error `#FF7777` / success `#A6DB82` text | Semantic colours in notices/settings/playback errors | **Keep** | Required semantic meaning |
| Real album/artist/track artwork (remote) | Natural colour from YouTube Music images | **Keep** | User content should remain the only rich colour source |
| Store-backed Library/Playlists/History/Stats data | Local `VeluneStore` flow, synchronous | **Keep synchronous (no skeleton)** | There is no async loading to hide; adding a skeleton would be fake latency |
| Dialogs/menus/banners/focus rings | Existing surfaces and Volt focus outline | **Keep** | Accessibility and interaction distinctions preserved |

## 3. New surface treatment

- Near-black canvas (`Background #0C0F0D`) with the existing token steps
  (`Surface #111512`, `SurfaceMid #171B18`, `SurfaceElev #1E241F`, `SurfaceRaised #2A302A`) unchanged.
- Removed decorative colour: no HSL/rainbow artwork shells anywhere. Real artwork is the only
  source of rich colour.
- Artwork fallback is now a restrained two-stop charcoal gradient
  (`SkeletonFallback #181D19` → `SkeletonFallbackDeep #121613`) with a very low-opacity sheen.
- Legacy heavy card shadow removed from `DesktopTrackCard`; Home/discovery cards keep their
  existing restrained elevation and Volt hover/focus/active rings.
- All screens continue to use Manrope / JetBrains Mono and the existing radius/spacing tokens.
- Grid consistency: Search and Explore now use `contentGridColumns(windowWidth)` in
  `ui/layout/HomeLayout.kt`, subtracting the visible sidebar (260dp full / 72dp rail / 0 hidden)
  and 48dp side padding before calling `homeGridColumns`. Skeletons use the same helper.

## 4. Reusable skeleton system

One new file: `src/main/kotlin/com/nikhil/desktop/ui/components/Skeleton.kt`
(plus new skeleton colour tokens in `ui/theme/Palette.kt` and `ArtworkLoader` phases).

Components:

- `ShimmerHost` — one app-level shimmer clock wrapped around the whole app content.
- `SkeletonBox` — charcoal base + single low-contrast horizontal highlight band, clipped to shape.
- `SkeletonText` / `SkeletonLine` — fixed-width or fractional-width text placeholders.
- `SkeletonSectionHeader` — section title + "see all" placeholder matching Home/Explore headings.
- `SkeletonTrackCard` — square artwork + title/artist lines; action-menu slot (Home) or action
  pill below text (`actionBelow = true`, Search `DesktopTrackCard`).
- `SkeletonAlbumCard`, `SkeletonArtistCard` — match `AlbumCard` (square + 2 lines) and
  `ArtistCard` (6dp-inset circle + 2 lines).
- `SkeletonTrackRow` — 42dp artwork row with optional index and trailing Save pill, matching
  `TrackRow`/album detail rows.
- `SkeletonListRow`, `SkeletonTrackList`, `SkeletonList` — list wrappers with the same 8dp gap.
- `SkeletonGrid` — weight-based equal columns with the same 20dp gaps as `ResponsiveGrid`.
- `SkeletonTrackShelf` / `SkeletonArtistShelf` — clipped fixed-width shelves matching Home's
  156dp track cards and 136dp artist cards (16dp gap).

`SkeletonSpec` keeps the shared dimensions in one place so unit tests pin them against the real
components (`VeluneSizing.trackArtwork`, 156/136dp shelf widths, 20dp grid gap, 16dp shelf gap).

## 5. Screens integrated

| Screen | Async source | Loading treatment | Success / Empty / Error |
| --- | --- | --- | --- |
| Home — returning | `HomeFeedController` (personalized feed) | `PersonalizedSkeleton`: 2× section+track shelf, artist shelf, album grid | Real sections; existing `FeedMessage` empty and error + Retry |
| Home — fresh | `HomeFeedController` (discovery shelves + new releases) | `FreshHomeSkeleton`: section+shelf, section+album grid | Real shelves/releases; existing honest empty + Retry |
| Search | `SearchController` debounced latest-wins | `SkeletonTrackCard(actionBelow = true)` grid at content-width columns | Results grid / `EmptyState` "Nothing found" / error + Retry |
| Explore | `DiscoveryRepository.exploreContent()` | `ExploreSkeleton`: new-release album grid + shelf rows | Real sections / `ExploreEmpty` empty / error + Retry |
| Explore → Album detail | `DiscoveryRepository.albumTracks()` | Header + `Tracks` heading + 7 indexed `SkeletonTrackRow`s with trailing pill | Real `TrackRow`s / empty / error + Retry |
| Lyrics overlay | `LyricsController` (LRCLIB) | 8 `SkeletonLine`s | Existing plain/timed lyrics / `LyricsEmpty` |
| Artwork | `ArtworkLoader` async decode/network | `SkeletonBox` inside `TrackArtwork` | Real bitmap / neutral `artworkFallback()` |
| Library, Playlists, History, Stats, Settings | Local `VeluneStore` / `SettingsStore` (synchronous) | **None added** | Immediate real data / existing empty states |

Lifecycle guarantees:

- **Search**: `SearchController` cancels superseded jobs by generation and only exposes results
  whose `submittedQuery` equals the trimmed current query; a new query shows the skeleton, never
  old results. `clear()` cancels debounce/in-flight work on navigation away. Retry immediately
  sets `isSearching = true` and clears the stale error.
- **Explore**: `LaunchedEffect` cancellation is rethrown (`CancellationException`) so a cancelled
  refresh/album fetch cannot write an error or clear the new request's loading flag. Album switch
  clears `albumTracks` before loading; stale response cannot land after effect cancellation.
- **Home**: `HomeFeedController` generation counter drops stale responses; `retry` forces a fresh
  load; error replaces loading, loading skeleton only appears when nothing is loaded yet.
- **No layout jump**: skeletons reuse real card/row widths, aspect ratios, gaps and headings;
  `TrackArtwork` keeps the same bounds across loading / loaded / fallback.
- **No artificial delay**: skeletons are only the UI of a real request; nothing sleeps to show
  shimmer.

## 6. Animation implementation and performance decisions

- **One clock for the app**: `ShimmerHost` owns a single `Animatable` loop
  (`SkeletonSpec.shimmerPeriodMs = 1300ms`, linear tween). `SkeletonBox` reads the shared progress
  via a `CompositionLocal` and draws in `drawBehind`; there are no per-item Compose transitions,
  no `graphicsLayer`, no blur, no large animated layers, no infinite animation on real content.
- **Subscriber gating**: each `SkeletonBox` subscribes to the host activity only while its bounds
  intersect the window (via `onGloballyPositioned` + `boundsInWindow`). When the last skeleton
  leaves composition or scrolls off-screen, the host `LaunchedEffect(active)` cancels the loop;
  idle/success screens have zero shimmer work.
- **Low contrast**: base `#1D221E`, highlight `#272D28` (contrast ratio ~1.1, asserted in tests),
  neutral charcoal only; no bright highlights, no rainbow, no glassmorphism.
- **Reduced motion**: when `VELUNE_REDUCED_MOTION=1` or JVM property `-Dvelune.reducedMotion=true`
  is set, `ShimmerHost` runs no animation and skeletons render as static charcoal placeholders.
- **Cheap drawing**: one horizontal gradient rect per visible placeholder per frame; the band
  position is pure math (`shimmerBandStart`), unit-tested.
- **Target hardware (i5-4570T / Intel HD 4600)**: no software blur, no extra windows/layers, no
  dependency change; only visible skeleton cells draw. Idle process footprint observed during
  runtime verification was ~373 MB working set / ~401 MB private (one `Get-Process` sample,
  includes Compose/Skia/JDK and cached artwork, not a benchmark). No wall-clock shimmer CPU
  improvement is claimed without a profiler.

## 7. Files changed / added

- `ui/components/Skeleton.kt` (new) — skeleton primitives, layouts and `ShimmerHost`.
- `ui/components/Artwork.kt` — HSL gradient shell replaced by neutral `artworkFallback()`.
- `ui/components/ArtworkLoader.kt` — `ArtworkPhase` (Loading/Loaded/Failed), skeleton → image/fallback.
- `ui/components/DiscoveryCards.kt`, `TrackRow.kt`, `ui/screens/QueueScreen.kt`,
  `ui/screens/NowPlayingScreen.kt`, `ui/player/NowPlayingBar.kt`, `HomeScreen.kt`,
  `ExploreScreen.kt`, `DesktopTrackCard.kt` — removed hue/fallback plumbing; removed legacy shadow.
- `ui/screens/HomeScreen.kt`, `ExploreScreen.kt`, `LyricsScreen.kt`, `ui/VeluneDesktopApp.kt` —
  skeleton integration, cancellation safety in Explore, search skeleton, `ShimmerHost`.
- `ui/layout/HomeLayout.kt` — `contentGridColumns(windowWidth)`.
- `ui/theme/Palette.kt` — neutral skeleton/fallback tokens.
- `src/test/kotlin/com/nikhil/desktop/ui/components/SkeletonTest.kt` (new) — skeleton dimensions,
  shimmer math, grid rows, neutral/low-contrast palette, content grid columns, artwork phases.
- `src/test/kotlin/com/nikhil/desktop/ui/LoadingLifecycleTest.kt` (new) — loading → empty results
  without stuck flag, retry enters loading and clears stale error, navigating away while loading
  clears state with no late results.
- `docs/V2_GLOBAL_LOADING_AND_SURFACE_CLEANUP.md` + `docs/screenshots/v2-phase5-*.png`.

## 8. Automated test results

Baseline before Phase 5 edits: `compileKotlin test` BUILD SUCCESSFUL, **24 suites / 159 tests /
0 failures / 0 errors / 0 skipped**.

After Phase 5 (`gradlew.bat compileKotlin test --console=plain`, counts parsed from
`build/test-results/test/TEST-*.xml`): **26 suites / 168 tests / 0 failures / 0 errors /
0 skipped** (9 new tests across the two new suites; no existing tests modified). Compilation and
packaging tasks succeeded; `:desktop:test` is not valid in this single-module build so root
`compileKotlin test` is used.

New tests cover:

- `SkeletonSpec` widths/gaps/row math match real cards and `VeluneSizing.trackArtwork`.
- Shimmer band travels from fully off-left to fully off-right and clamps outside 0..1.
- Skeleton base/highlight are neutral, not Volt, with low luminance contrast (≤1.25); artwork
  fallback contrast is restrained (≤1.35).
- `contentGridColumns` accounts for sidebar and padding at 900 / 1200 / 1920dp.
- `ArtworkPhase` starts Loading only for usable URLs, Fails for null/blank/unsafe URLs, and maps
  decoded/null results to Loaded/Failed.
- Search loading → empty results, retry loading cleanup and error replacement, navigation-away
  cancellation. (Existing `SearchControllerTest`/`HomeFeedControllerTest` continue to cover
  stale-response, debounce, Retry recovery and feed cancellation.)

## 9. Runtime verification results

Environment: isolated data dirs under `build/` (`build/test-data` returning, empty
`build/test-data-phase5-fresh` fresh), app run with `gradlew run`, window driven with the local
`velune2.ps1` user32 helper and `agent-desktop screenshot`; screenshots inspected one at a time.
No real `%APPDATA%\Velune` data was used.

Verified:

- **Fresh Home**: loading skeleton visible on first paint (fresh data dir; section + shelf +
  album grid), then real YouTube Music shelves/new releases replaced it in place; neutral
  artwork skeletons appeared while thumbnails downloaded.
- **Returning Home** at 1920×1080: existing greeting, Play recent, shelves, rows intact; no
  gradient shells.
- **Search**: typing a new query ("adele") showed the content-width skeleton grid; once loaded,
  real results replaced it. A second query ("shape of you") showed results with several neutral
  charcoal artwork skeletons while thumbnails were still loading (no rainbow blocks).
- **Explore**: navigating to Explore showed the album-grid + shelf skeleton, then 24 real new
  releases in the same content-width grid (7 columns at 1920×1080).
- **Album detail**: opened albums showed real header artwork/metadata and real track rows
  (1-track and 10-track albums). The loading skeleton was too brief to capture on this fast
  network, so `v2-phase5-album-detail.png` is the loaded state; the skeleton is compile- and
  test-covered through the shared components.
- **Library / Playlists / History / Stats**: rendered immediately from the local store with
  consistent dark panels, no spinner and no fake loading state.
- **Responsive**: Home at 1200×800 (full sidebar, grid adjusts) and 900×620 (rail sidebar,
  shelves clip horizontally with scroll affordance, text ellipsizes) — no overflow, clipping or
  broken controls observed. The 900×620 capture is cropped to the window.
- **Playback/player**: not started during this pass (no track playback was needed for surface
  checks); the persistent player bar and Now Playing code paths were only compiled and
  unit-tested. Streaming runtime still depends on YouTube Music auth as noted in earlier phases.

Not exercised live (honest gaps):

- Live network-failure → error → Retry flows were not induced (would require cutting network or
  pointing the app at a failing endpoint); they are covered by controller tests and unchanged
  UI error panels.
- Queue/Lyrics/Now Playing loading states were not re-screenshotted in this pass; Lyrics loading
  changed to skeleton lines and was compiled/tested only.
- No profiler trace of shimmer GPU/CPU cost on the Intel HD 4600 target was taken; the
  architecture decisions (single clock, draw-phase band, off-screen unsubscribe, no blur) are
  by construction lightweight, not a measured benchmark.

## 10. Known limitations

- `systemReducedMotion()` reads the environment/JVM property once per `ShimmerHost`; there is no
  in-app toggle or live OS reduced-motion observer.
- Off-screen gating uses window-bounds intersection updated on layout/scroll placement; it does
  not know about occlusion by other windows.
- Skeleton cards are approximations of final card heights (Search now matches the action pill
  row); tiny text-metric differences remain possible across fonts/scales.
- Skeleton loading is intentionally absent from store-backed screens; if those stores ever
  become asynchronous, they should adopt the same components.
- The app still uses its calibrated software/OpenGL path for older Intel GPUs; Phase 5 did not
  change rendering configuration or dependencies.

## 11. Skills used

- `@ponytail` (full) — smallest complete diff, no new dependencies, verification notes.
- `@anti-ai-slop` / `@component-reference-design` / `@ui-ux-pro-max` — restrained dark surface
  treatment and component geometry decisions (principles only; no scripts run).
- `@ponytail-audit` / `@ponytail-review` / `@compose-icons` / `@report` / `@opencode` — loaded in
  earlier phases of this session; not re-run for Phase 5 (no icon changes, no report filed).
