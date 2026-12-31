# Velune Desktop V2 — Implementation Plan

Date: 2026-12-25
Baseline: V1.0.0 (`main` @ `1ccdc30`, release `v1.0.0` untouched).
Working branch: `v2-functional-foundation` (no push to `main`, no force-push, no release).
Companion audit: [`V2_FUNCTIONAL_AUDIT.md`](V2_FUNCTIONAL_AUDIT.md).

Principles for every milestone:
- Preserve V1: no full rewrite, no audio-engine replacement, no removal of working features, no Kotlin/Compose upgrade without a demonstrated need, no file deletion, no branding/logo changes.
- Reuse the existing architecture: `MusicRepository` (InnerTube) → `PlaybackCoordinator` → `PlaybackController` (vlcj), `QueueManager`, `VeluneStore` (JSON persistence), `SleepTimerController`, `LyricsController`/`LyricsRepository`, `DiscoveryRepository`.
- No fabricated data or simulated success anywhere in the UI. If a backend cannot do it, the control is absent or honestly states its unavailability.
- Every milestone ends with tests (unit tests for logic, runtime verification for UI) and screenshots.

---

## Milestone 1 — Functional Integrity (this branch)

### Objective
Make every existing interactive control either genuinely work or be removed/honestly labelled, without changing the audio engine or V1 architecture.

### Existing problems (from the audit)
- Save label stale in expanded Now Playing (store not observed).
- Queue and Lyrics screens exist but are unreachable; Queue has no close action, disabled shuffle/repeat, no reorder, wrong "Up next" slice, a row "Next" action that duplicates tracks, and Clear queue does not stop audio.
- Lyrics backend calls a non-existent LRCLIB path (`/api/getTracks` → 404, duration in ms, artist used as album); no auto-scroll; line click does nothing; request fired during composition; no empty state when nothing plays.
- Sleep timer controller exists but no UI can start a timer; pause-at-end requires the active track id.
- Share copies silently with no success/failure feedback; menu share is a no-op.
- Three-dot menu has no trigger button; Play next replaces the queue; Add to playlist / New playlist / View album / View artist / Show lyrics are stubs; disabled Download item.
- Unicode placeholders ("↑", "↓", "← Back"); IconButton has no tooltip or pressed state.
- Expanded Now Playing seek rail click is a no-op; the screen is not scrollable on short windows.
- Stale Explore placeholder fallback, stale Settings "0.2.0" string.

### Affected files
- `ui/VeluneDesktopApp.kt` — overlay callbacks (`onOpenQueue`, `onOpenLyrics`, `onViewAlbum`, `onPlayArtist`), queue wiring (clear/remove current), lyrics seek, remove dead placeholder.
- `ui/screens/NowPlayingScreen.kt` — reactive save state, header/action wiring, sleep-timer dialog, share feedback, three-dot menu wiring, seeking progress rail, vertical scroll.
- `ui/screens/QueueScreen.kt` — close, working shuffle/repeat, reorder, fixed up-next list, remove duplicate "Next" pill, trash icon for clear.
- `ui/screens/LyricsScreen.kt` — side-effect request, auto-scroll, line-click seek, nothing-playing state.
- `ui/actions/TrackActionsMenu.kt` — trigger button, playlist submenu + real actions, remove Download, honest "Play artist".
- `ui/actions/Share.kt` (new) — testable clipboard helper with visible result.
- `ui/screens/PlaylistsScreen.kt`, `ui/screens/ExploreScreen.kt` — icon placeholders replaced.
- `ui/screens/SettingsScreen.kt` — version string.
- `ui/components/Icons.kt` — add moon, lyrics, trash, arrow-up, arrow-down icons in the house style.
- `ui/components/IconButton.kt` — tooltip + pressed state.
- `lyrics/Lyrics.kt` — correct LRCLIB `/api/search` query (title + artist), prefer synced when available.
- Tests: `player/SleepTimerControllerTest.kt`, `ui/actions/ShareTest.kt`, `ui/actions/TrackActionsTest.kt`, `lyrics/LyricsRepositoryTest.kt`, plus queue reorder/remove-current coverage where missing.

### Dependencies
- None new. `com.composables:icons-*-cmp:2.2.1` was checked as compatible (Maven Central, Compose Multiplatform) but is **not** added: the house Canvas set already covers the app, extending it keeps one stroke/size language and avoids a second icon library. KomoUI and Skeleton Shimmer remain deferred to Milestone 5.

### Technical approach
- (A) Save: observe `store.data` inside NowPlayingScreen; reuse `VeluneStore.toggleTrackSaved` (already deduplicates and persists).
- (B) Queue: in-app overlay callbacks; `QueueScreen` uses the existing `QueueManager.toggleShuffle/cycleRepeatMode/move`; up-next = indices after `currentIndex`; Clear queue = `coordinator.stop()` + `queue.clear()`; removing the current row plays the replacement or stops if empty.
- (C) Lyrics: switch provider to `https://lrclib.net/api/search?track_name=…&artist_name=…`, pick matching entry preferring synced; move request into `LaunchedEffect(trackId)`; seek on line click; auto-scroll with `BringIntoViewRequester`.
- (D) Sleep timer: Material 3 `AlertDialog` in expanded Now Playing with 15/30/45/60 min + "End of track" (needs a playing track) + Cancel; existing remaining/cancel row stays; pass `controllerTrack?.id`.
- (E) Share: `copyTrackLink(track, copy)` returns `Result<String>`; Now Playing shows a transient notice banner on success/failure.
- (F) Menu: add a real `IconButton` trigger (three dots) anchored to a `DropdownMenu`; items only for real actions; playlist submenu reads `store.data.playlists`, New playlist opens a name dialog that creates the playlist and adds the track, View album navigates to Explore album detail using the track's album id, "Play artist" uses `DiscoveryRepository.artistTopTracks`.
- (G) Icons: extend `Icons.kt`; replace Unicode placeholders; add tooltip + pressed state centrally in `IconButton`.
- (H) Explore: already backed by `DiscoveryRepository`; remove the stale placeholder fallback; verify loading/empty/error at runtime.

### Acceptance criteria
- Save/unsave toggles immediately, persists across restart, never duplicates, and Library reflects it.
- Queue opens from Now Playing, supports open/display/remove/reorder/play selected/advance, shuffle/repeat work, close works, empty state honest, clearing stops playback.
- Lyrics opens from Now Playing, fetches real LRCLIB lyrics (loading / available / empty / error), never fabricates, highlights timed lines, seeks on line click.
- Sleep timer can be started for a duration or end-of-track, shows remaining time, cancels, and pauses playback at expiry / track end; survives no state leaks after cancel.
- Share copies `https://music.youtube.com/watch?v=<id>` and shows visible success or failure.
- Every three-dot menu item performs a real action; Download is absent; no empty callbacks remain.
- No Unicode icon placeholders on modified screens; icon buttons have tooltip, a11y label, hover/pressed states.
- All existing tests still pass plus new tests for sleep timer, lyrics provider/controller, share helper and menu logic.

### Risks
- Compose `BringIntoViewRequester` / `TooltipArea` API differences in Compose 1.12 → verify at compile time, fall back to no auto-scroll / label-only tooltip if unavailable.
- LRCLIB search matching may return a cover/remix first → filter by artist match where possible.
- `TrackActionsMenu` has a second unused overload in `ui/actions/TrackActions.kt` (old signature) → do not touch it in M1 to respect "no file deletion"; verify no overload ambiguity.
- Album browse by `DesktopTrack.album.id` may be an `MPRE…` browse id that YouTube Music accepts (same path as Explore album cards) → verify at runtime; if it fails, show the album load error honestly.

---

## Milestone 2 — Design System

### Objective
Consolidate the existing dark "Volt" design language into reusable tokens and components so later screen work is consistent, accessible and fast.

### Existing problems
- Many one-off colors/spacings inside screens (`Color(0xFF0C0F0D)`, raw `.dp` literals, duplicate TransportButton/PlayPauseButton implementations between `NowPlayingBar` and `NowPlayingScreen`).
- Typography and spacing partially tokenised (`VeluneType`, `VelunePalette`, `VeluneSpacing`) but not enforced.
- No documented component states matrix (default/hover/pressed/focus/disabled).
- No reduced-motion or keyboard-focus conventions beyond ad-hoc focus rings.

### Affected files
`ui/theme/Palette.kt`, `Type.kt`, `DesktopTheme.kt`, `ui/components/*`, `ui/layout/*`, a new `docs/DESIGN_SYSTEM.md`.

### Dependencies
Milestone 1 (icon/states decisions).

### Technical approach
- Document tokens (color roles, type scale, spacing 4/8/12/16/24, radii, icon sizes 16/18/20, durations).
- Extract shared `TransportButton`, `PlayPauseButton`, `SectionHeader`, `EmptyState`, `NoticeBanner`, `DialogScaffold`.
- Replace duplicated glyph canvases with shared icon components; keep the Canvas icon set as the single source.
- Define contrast checks (WCAG AA on dark surfaces) and focus-visible ring everywhere.

### Acceptance criteria
- No raw hex colors outside `Palette.kt`; no ad-hoc transport glyph copies; every interactive component documents hover/pressed/focus/disabled states; contrast AA verified for text/icon pairs.

### Risks
- Visual regressions across screens → verify with screenshots at 3 window sizes.

---

## Milestone 3 — Now Playing Redesign

### Objective
A polished, responsive expanded Now Playing with the queue, lyrics and sleep timer as first-class surfaces rather than cramped buttons.

### Existing problems
- Expanded player is a single vertical column that clips on short windows (M1 only adds scrolling).
- Transport controls duplicate the bar; secondary actions (queue/lyrics/sleep) are small pills.
- No lyrics preview inline; no queue peek; no full-screen artwork mode.

### Affected files
`ui/screens/NowPlayingScreen.kt`, `ui/player/NowPlayingBar.kt`, `ui/screens/QueueScreen.kt`, `ui/screens/LyricsScreen.kt`, new subcomponents under `ui/screens/nowplaying/`.

### Dependencies
Milestone 2 components; M1 working feature wiring.

### Technical approach
- Two-column layout ≥ 1000dp (artwork/metadata left, tabs or panels for Queue/Lyrics right); single column with tab bar below.
- Reuse M1 logic (no behaviour change): queue panel embeds `QueueScreen` content, lyrics panel embeds `LyricsScreen` content, sleep timer becomes a compact anchored menu.
- Persistent "current queue position / shuffle / repeat" indicator.

### Acceptance criteria
- No clipping at 1200×800, 1440×900, 1024×640; keyboard navigation reaches every control; existing M1 functional tests unchanged; screenshots attached.

### Risks
- Layout churn can break overlay close/navigation → keep callbacks explicit and test overlay state transitions.

---

## Milestone 4 — Home / Search / Library Redesign

### Objective
Consistent, information-dense browsing surfaces with real data and clear actions.

### Existing problems
- Search results live inside `VeluneDesktopApp.kt` instead of their own screen.
- Track lists lack the three-dot menu; cards and rows have different action conventions.
- Library lacks Albums/Artists tabs because no UI can save/follow (store supports it).
- Home uses several bespoke card layouts.

### Affected files
`ui/VeluneDesktopApp.kt` (extract `SearchResultsScreen`), `ui/screens/HomeScreen.kt`, `LibraryScreen.kt`, `DesktopTrackCard.kt`, `ui/components/TrackRow.kt`, `ui/actions/TrackActionsMenu.kt`, `music/DiscoveryRepository.kt`.

### Dependencies
Milestone 2 (components), M1 menu.

### Technical approach
- Move `SearchResultsScreen` into `ui/screens/`.
- Put `TrackActionsMenu` on cards/rows consistently (real actions only).
- Wire Library Albums (save/unsave via `store.saveAlbum/removeAlbum`) and Artists (`followArtist/unfollowArtist`) only if a real "save album / follow artist" entry point exists (e.g. Explore album detail and artist play). Otherwise keep them out.
- Server-driven sections degrade to honest empty/error states.

### Acceptance criteria
- One card/row pattern across Home/Search/Library/Explore; album and artist actions round-trip through `VeluneStore`; no fake content; screenshots at 1200×800 and maximized.

### Risks
- InnerTube discovery endpoints can be rate-limited/anonymous-session dependent → keep retry + empty states; never block startup.

---

## Milestone 5 — Loading and Animation System

### Objective
Calm, meaningful motion and loading feedback using a shared system (evaluate Skeleton Shimmer library here, not in M1).

### Existing problems
- Ad-hoc `CircularProgressIndicator` + "Loading…" rows; no skeletons for album/track grids; no image fade-in; transitions limited to the sidebar slide.
- No reduced-motion handling.

### Affected files
`ui/components/` (new `Loading.kt`, `Motion.kt`), screens with async data (`HomeScreen`, `ExploreScreen`, `LyricsScreen`, `SearchResultsScreen`), `gradle/libs.versions.toml` / `build.gradle.kts` only if `compose-shimmer-skeleton` is adopted after a compatibility check.

### Dependencies
Milestones 2–4.

### Technical approach
- Define motion tokens (fast 120ms, standard 240ms `cubic-bezier(.3,0,0,1)`), apply to AnimatedContent/fade/scale.
- Shimmer skeletons for cards/rows during first load (library or a small house implementation — decide by size/compatibility), keeping text-only loading rows for short requests.
- Respect OS reduced-motion via `LocalMotionDurationScale` where available; no animation blocks input.

### Acceptance criteria
- Every async screen has loading (skeleton/indicator), empty and error states; no layout jumps > 8dp on load; animations never exceed 300ms except progress; screenshots/GIFs captured.

### Risks
- Adding shimmer dependency bloat or incompatibility → check artifact size/Compose 1.12 compatibility; fall back to a tiny Canvas shimmer.

---

## Milestone 6 — QA and Hardening

### Objective
Prove V2 is stable under real use and package it for review.

### Existing problems
- UI is Compose Desktop (not exposed in the Windows accessibility tree) → automation relies on screenshots + coordinate clicks.
- Test suite covers player/storage/search but little of UI state logic.
- No performance/resource-release checks documented.

### Affected files
`src/test/kotlin/**`, `docs/**`, `README.md`, (no release/publish changes unless explicitly requested).

### Dependencies
Milestones 1–5.

### Technical approach
- Unit/controller tests for every stateful controller and storage path; regression script for playback/queue/seek/volume/shuffle/repeat/search.
- Runtime checklist on a clean `VELUNE_DATA_DIR`: launch, search, play/pause, seek, volume, shuffle/repeat, save, queue ops, lyrics states (network on/off), sleep timer expiry, share, playlist creation, explore load/error, compact vs expanded player, resize 1024×640 / 1200×800 / maximized.
- Keyboard/focus/a11y audit (labels, tooltips, tab order, contrast) and screenshot review for overlap/clipping.
- Full `gradlew test` + clean `packageExe` build; document known limitations honestly in README.

### Acceptance criteria
- All tests green; zero unhandled exceptions in a 15-minute session; all checklist items pass or are documented as limitations; README and screenshots on the branch match the code.

### Risks
- Network-dependent InnerTube/LRCLIB endpoints flaky → tests must use injectable seams and report live tests separately.
- Branch contains no release artifacts; packaging verification stays local and does not publish.
