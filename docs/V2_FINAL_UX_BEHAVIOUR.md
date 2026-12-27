# Velune Desktop — V2 Final Phase: Comprehensive UX Behaviour Audit

Branch: `v2-now-playing-redesign` (Phase 9 commit `b5ac381`; no push, no history rewrite).
This phase audits the finished V2 application against the `designing-user-experience` skill
standards, fixes verified issues, and validates the experience. No screens were rebuilt.

## 1. Verification before audit (all confirmed)

- Branch: `v2-now-playing-redesign`.
- Latest commit: `b5ac381` (Phase 9 — Remaining Features & Integration).
- Working tree: clean at audit start.
- No unexpected/uncommitted user changes.

## 2. Skills used

- **`designing-user-experience`** (installed at
  `C:\Users\Pritam\.config\opencode\skills\designing-user-experience\SKILL.md`) — **actually used.**
  Read the full `SKILL.md` plus `references/app-ui-numbers.md` and `references/flow-patterns.md`.
  Applied:
  - Iron Law: no component is done until its empty, loading, error, and partial states exist.
  - State matrix: empty-first-use vs empty-no-results vs loading-first vs loading-refresh vs partial vs error.
  - Latency limits: 100ms instant / 1s control / 10s attention.
  - Loading treatment: skeleton matching real layout for whole-screen 1–10s waits; module-only spinner for single-module waits; never blank results while typing; keep old data visible during refresh.
  - Notifications/toasts: success auto (4–6s), error persistent/manual.
  - Confirmation dialogs (NN/g eight rules) and undo preference.
  - Search & Filter flow pattern: debounce, never blank results while typing, show query in empty state, discard stale responses.
  - Navigation: back must work.
- Supporting files read: `app-ui-numbers.md`, `flow-patterns.md`.
- Reference read (not applied as a design system — Velune has its own): `D:\Obsedian\spotify design.md.md`
  (Velune uses Volt #C7F36B / charcoal / Manrope / JetBrains Mono per `V2_DESIGN_SYSTEM.md`; Spotify is
  layout/interaction reference only).

No other installed skill materially applied to this code-level audit.

## 3. Audit scope

Every screen and navigation route was inspected:
- Home, Search, Explore, Library (saved songs / albums / artists / playlists), Playlists, Album Detail,
  Artist Detail, Now Playing (bar + expanded), Queue, Lyrics, Sleep Timer, Settings, History, Stats.
- Shared components: TrackRow, TrackActionsMenu, TrackActionHandlers, SaveToggleButton, AlbumCard,
  ArtistCard, TrackShelf, TrackArtwork, Skeleton.kt, NoticeBanner, EmptyState, PillButton, IconButton,
  SearchField, HoverEffect.
- Playback: PlaybackCoordinator, PlaybackController, QueueManager, SleepTimerController, LyricsController.

## 4. Findings: issues found and fixed

Two genuine UX behaviour issues were verified against the code and fixed.

### Fixed 1 — Search blanked prior results while typing (UX skill: "never blank results while typing")

**Problem:** `SearchResultsView` rendered full-screen skeletons whenever `isSearching` was true, even when
previous results already existed. On every keystroke (300ms debounce) the screen blanked to skeletons,
violating the skill's "Never blank results while typing. Keep prior results dimmed with a subtle busy
indicator" and "Loading — refresh: keep old data visible. Never blank the screen."

**Fix:**
- `VeluneDesktopApp.searchResultsForDisplay()`: while a new search is in flight and prior results exist,
  the prior results are retained for display instead of being nulled by the query mismatch.
- `SearchResultsScreen.SearchResultsView`: when `isSearching` is true and results exist, the existing
  results are shown with a subtle "Searching…" indicator instead of blanking skeletons. Skeletons are
  still shown for the very first search (no prior results).

Files: `ui/VeluneDesktopApp.kt`, `ui/screens/SearchResultsScreen.kt`.

### Fixed 2 — discoveryNotice auto-cleared errors after 5s (UX skill: "errors persist until dismissed")

**Problem:** `discoveryNotice` was cleared by a blanket 5s timer regardless of whether it carried a success
or an error/failure, so error notices ("Couldn't load playlist…", "This track has no album information",
"No artist page found…", "Couldn't create playlist…") could disappear before the user read them. The skill
requires errors to persist until dismissed; only successes auto-dismiss.

**Fix:** Added `discoveryNoticeIsError` plus a `setNotice(text, isError)` helper. The auto-dismiss timer
now only clears non-error notices after 5s; error notices persist until the user dismisses the banner or
navigation clears it. Error-producing call sites (playlist load failure, album/artist lookup failure,
create-playlist failure, share failure, follow/artist-page unavailable) use `setNotice(…, true)`;
successes keep direct assignment (auto-dismiss).

File: `ui/VeluneDesktopApp.kt`.

## 5. Audit checklist results (UX skill Self-Review)

| Check | Result |
|---|---|
| Every data component has empty/loading/error/partial states | Pass — Home, Search, Explore, Library tabs, Album/Artist detail, Queue, Lyrics all covered |
| Loading never blanks visible content; no frame-only skeletons | Pass — fixed search blanking; Home keeps old data during refresh |
| Errors say what to do next + have a retry/control | Pass — inline Retry on search/Explore/detail errors |
| No error text exposes status codes/stack traces | Pass — user-facing copy only |
| Button labels name the action | Pass |
| Destructive actions confirmed (playlist delete) | Pass — ConfirmDialog with specific name + "Delete" |
| Focus rings + tooltips on icon buttons | Pass — IconButton/PillButton/TrackRow |
| Touch targets ≥ 44dp (transport) / 32dp (rows) | Pass |
| Back navigation works (detail stack, sidebar clears) | Pass — DetailNavigation pure stack rules |
| Latest-wins / cancellation for async detail & search | Pass — DetailController, SearchController, LyricsController, HomeFeedController |

## 6. Compilation and test results

Command: `gradlew.bat clean compileKotlin test --console=plain` (JDK 21)
Result: **BUILD SUCCESSFUL** (23s).

Tests: **210 tests, 31 suites, 0 failures, 0 errors, 0 skipped.** Same green suite as Phase 9; the two
fixes did not regress any existing suite.

## 7. Runtime verification

A GUI runtime smoke test (`gradlew.bat run`) could **not** be completed in this environment:

- The application compiles and is tested under **JDK 21** (class file version 65.0).
- `gradlew.bat run` resolves `java.exe` to **JDK 17** (class file max 61.0) from
  `C:\Users\Pritam\AppData\Local\Programs\Microsoft\jdk-17.0.10.7-hotspot\`, producing
  `UnsupportedClassVersionError`. Only JDK 17 and JRE 8 are installed; no JDK 21 is available.

This is an **environment/tooling limitation, not a code defect**. Verification is therefore the clean
JDK-21 compilation plus the full 210-test suite. Real audio playback was also not verified (YouTube Music
sign-in / PoToken / bot-verification restriction, consistent with earlier phases); playback failures
surface honestly through the error strip and notices.

## 8. Known limitations (unaffected by this phase)

- YouTube Music anonymous sessions may be rate-limited or require sign-in/PoToken for audio streaming.
- Artist top songs carry no duration; rows omit duration rather than fabricate one.
- Some albums return no artist browse IDs → plain (non-clickable) artist names.
- Release date is often year-only.
- No JDK 21 installed locally → GUI `run` smoke test not executable; verified via compile + tests only.
- Real audio output not heard (auth restriction).

## 9. Deferred (out of scope for this phase)

No screen rebuilds or new features were undertaken, per the final-phase mandate to validate rather than
rebuild. Remaining polish (animation timing, hover/scale fine-tuning, detailed keyboard/focus audits,
side-by-side UX comparison) remains outside scope.

## 10. Git

- Branch: `v2-now-playing-redesign` (existing; no new branch, no push, no history rewrite).
- Files changed in this phase:
  - `src/main/kotlin/com/nikhil/desktop/ui/VeluneDesktopApp.kt`
  - `src/main/kotlin/com/nikhil/desktop/ui/screens/SearchResultsScreen.kt`

## 11. Commit plan

`feat(desktop): V2 final UX behaviour audit and fixes`

Confirm commit hash and clean working tree after committing.
