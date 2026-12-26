# V2 Stage 6 — Library and Playlists Redesign

Branch: `v2-now-playing-redesign` (Phase 5 baseline `026aaaa`).

## Scope

Redesign the Library and Playlists screens to match the completed Home / Now Playing surfaces while keeping all real local data and operations. No branch switch, no push, no fake albums/artists, no fake Download action, no new loading state over synchronous `VeluneStore` data, no fake playlists/songs.

## Audit

| Feature | Current implementation | Problem found | Proposed change |
|---|---|---|---|
| Library header | Plain `Library` title and a right-aligned `Play all` button | No collection context, no live saved/playlist counts, no surface close to Home / Now Playing | Eyebrow + `ScreenTitle` + `"N saved songs · M playlists on this device"` subtitle; contextual `Play all` (Saved songs) / `Open Playlists` action |
| Library tabs | `Songs` / `Playlists` plain text tabs, no counts | Labels were inconsistent with "Saved songs" and hid real counts; dead Albums/Artists were already removed | Keep only `Saved songs` and `Playlists`; each pill shows its real count; selected tab is Volt-filled, unselected outlined |
| Saved songs list | `ResponsiveGrid` of `DesktopTrackCard` with a separate `Remove` pill | Card grid was dense, did not show album/duration consistently, and had no overflow menu or save-icon control | Shared full-width `TrackRow` with artwork, title, artist · album, duration, playback state, hover, save toggle icon (`SaveToggleButton`) and overflow `TrackActionsMenu` with real actions |
| Save affordance | Visible `Save` / `Saved` text pills in Search, Explore, Now Playing and Library rows | Text pill read as a primary action, was inconsistent with icon-only transport/row controls, and repeated the label in dense rows | Shared `SaveToggleButton`: bookmark outline when unsaved, filled Volt bookmark when saved, with tooltip/accessibility label; used in Search, Explore, Now Playing and Library rows. Dropdown menu items keep text labels because they are labels |
| Library Playlists tab | List of playlist names opening a bare list, no cards or collage | Collection looked like a menu, had no visual identity and disagreed with Playlists screen | Shared `PlaylistCard` collage grid on Library Playlists tab; opening a card navigates to the Playlists screen with that playlist selected |
| Library empty states | Basic title/description, no action to recover | Empty library offered no direct path to Playlists or saving songs | Shared `EmptyState` with clear next-step copy and a real `Create playlist` / `Open Playlists` action where relevant |
| Playlists collection | Vertical rows with `Open` / `Play` / `Delete` pills; top inline text field for new name | No collage/identity, no hover treatment, destructive delete had no confirmation, list did not scale or feel like a collection | Header (`YOUR COLLECTION` + `Playlists` + count) with `Create playlist` dialog; responsive `PlaylistCard` collage grid (`contentGridColumns`), selected Volt border, play overlay, hover, overflow menu with Rename/Delete |
| Playlist detail | Plain title, text metadata, `Play all` + add buttons, bare track rows | No artwork identity, update metadata missing, no Shuffle, no per-row overflow menu, no rename, long names could crowd controls | Inline selected detail panel with collage cover, eyebrow, title (2-line ellipsis), real `"N tracks · Updated ... · stored locally"` metadata, `Play` / `Shuffle`, add queue/saved, overflow Rename/Delete, consistent shared `TrackRow`s with reorder/remove/menu controls |
| Create / rename / delete | Inline create field + immediate delete button | Inconsistent with modal interactions, delete was irreversible without confirmation, no rename | Shared `PlaylistNameDialog` (name validation + inline error) and `ConfirmDialog` for delete with explicit playlist name; cancel keeps the playlist and confirm removes it |
| Playlist track operations | Reorder up/down and remove had no notices or failure feedback | Users could not tell whether an operation succeeded or failed; Swift-like row hover scaling could move controls under the cursor | Reorder/remove update synchronously through `VeluneStore`, show dismissible success/failure `NoticeBanner`, and disable row hover scale so controls stay hit-testable |
| Play / Shuffle / selected track | `Play all` only | No real Shuffle operation in playlist detail; playback state was not mirrored consistently | `Play` starts the playlist list; `Shuffle` enables queue shuffle, persists `shuffleEnabled`, sets queue with a random start index and calls `playCurrent()`; clicking a row plays it with the playlist as context |
| Add tracks | `Add queue (N)` / `Add saved (N)` with counts | Only bulk add via two buttons; no way to add a single track from menus into an existing/new playlist | Keep bulk add (with real counts) and wire shared `TrackActionsMenu` for single-track `Add to playlist` (existing playlists) and `New playlist…` with real success/duplicate/failure notices |
| Overflow menu actions | Home had local `HomeTrackActions`; other surfaces had partial or missing actions; Download appeared as an option | Duplicated action bundles drifted; unsupported actions such as Download created fake affordances | Shared `TrackActionHandlers` + `TrackActionsMenu` across Home, Library and Playlists; only implemented actions (Play next, Add to queue, Add to playlist, New playlist…, Save/Remove, View album, Play artist, Share, Show lyrics, Remove from playlist) |
| Loading states | Phase 5 global loading/skeleton system; newer surfaces might tempt fake shimmer | `VeluneStore` library/playlist data is synchronous local state, so skeleton/shimmer would be fabricated latency | No new skeleton/shimmer for Library/Playlists; existing `Skeleton.kt` and Phase 5 behaviors (artwork loading, clock, off-screen pause, reduced motion) are preserved and reused where real async loading exists |
| Playlists navigation from Library | Not supported; Library Playlists tab was a dead-end list | Library playlists did not link to the full Playlists experience | `requestedPlaylistId` wiring lets a Library card open Playlists with that playlist selected and scroll it into view (`BringIntoViewRequester`) |

## Redesign decisions

- **Real tabs only:** `Saved songs` and `Playlists` are the only tabs because nothing in the UI can save an album or follow an artist. No Albums or Artists tabs were added.
- **Shared card language:** `PlaylistCover` builds collage artwork from real track artwork (2×2 collage for multiple tracks, single artwork for one track, neutral numbered placeholder for empty playlists). `PlaylistCard` is reused by Library and Playlists.
- **Content-width grid:** `contentGridColumns(windowWidth)` matches Home/Now Playing density so 1920×1080 shows a comfortable row while 1200×800 and 900×620 reflow without horizontal scrolling.
- **Inline detail panel:** Selecting a card reveals the detail panel below the grid and scrolls it into view. Re-selecting the same card closes it. Deleting the selected playlist closes the panel.
- **Shared controls:** `TrackRow`, `IconButton`, `PillButton`, `NoticeBanner`, `ConfirmDialog`, `PlaylistNameDialog`, `SaveToggleButton`, `TrackActionsMenu`, `Skeleton` (existing) and theme tokens (`VelunePalette`, `VeluneType`, `VeluneRadius`) are reused. No new colors, fonts or dependencies.
- **Save wording:** Visible `Save` / `Saved` pills were replaced by the bookmark icon button in Search, Explore, Now Playing and Library rows. `TrackActionsMenu` items keep `Save` / `Remove from saved` text because they are menu labels, not pills.
- **Shuffle semantics:** Playlist Shuffle is a real operation: it turns shuffle on, persists the setting, builds the queue from playlist tracks starting at a random index, and plays the current track.

## Files

New:
- `src/main/kotlin/com/nikhil/desktop/ui/actions/TrackActionHandlers.kt`
- `src/main/kotlin/com/nikhil/desktop/ui/components/ConfirmDialog.kt`
- `src/main/kotlin/com/nikhil/desktop/ui/components/PlaylistCards.kt`
- `src/main/kotlin/com/nikhil/desktop/ui/components/SaveToggleButton.kt`
- `src/main/kotlin/com/nikhil/desktop/ui/screens/CollectionUi.kt`
- `src/test/kotlin/com/nikhil/desktop/ui/screens/CollectionUiTest.kt`

Modified:
- `src/main/kotlin/com/nikhil/desktop/ui/actions/TrackActionsMenu.kt` — shared `TrackActionHandlers` overload; lyrics only for the current track.
- `src/main/kotlin/com/nikhil/desktop/ui/screens/LibraryScreen.kt` — full redesign with real-count tabs, shared rows, save toggle, overflow menu, playlist cards and empty states.
- `src/main/kotlin/com/nikhil/desktop/ui/screens/PlaylistsScreen.kt` — full redesign with collage grid, detail panel, dialogs, add/remove/reorder, play/shuffle and notices.
- `src/main/kotlin/com/nikhil/desktop/ui/screens/HomeScreen.kt` — switched to shared `TrackActionHandlers`.
- `src/main/kotlin/com/nikhil/desktop/ui/screens/ExploreScreen.kt` — visible Save pill replaced by `SaveToggleButton`.
- `src/main/kotlin/com/nikhil/desktop/ui/screens/NowPlayingScreen.kt` — visible Save pill replaced by `SaveToggleButton`.
- `src/main/kotlin/com/nikhil/desktop/ui/VeluneDesktopApp.kt` — shared action bundle, Library/Playlists wiring, playlist navigation request, shuffle-and-play, Search save toggle.
- `src/test/kotlin/com/nikhil/desktop/storage/VeluneStoreTest.kt` — playlist rename/reorder/remove persisted across restart.

Docs screenshots added (no older files overwritten):
- `docs/screenshots/v2-phase6-library-songs.png`
- `docs/screenshots/v2-phase6-library-playlists.png`
- `docs/screenshots/v2-phase6-library-compact.png`
- `docs/screenshots/v2-phase6-playlists-grid.png`
- `docs/screenshots/v2-phase6-playlist-detail.png`
- `docs/screenshots/v2-phase6-playlists-compact.png`
- `docs/screenshots/v2-phase6-playlist-delete-confirm.png`
- `docs/screenshots/v2-phase6-track-menu.png`

## Loading integration

- Library and Playlists read synchronous local `VeluneStore` data, so they add no skeleton/shimmer delay or fake progress.
- Existing `Skeleton.kt` remains the single skeleton source for real async surfaces, and Phase 5's global shimmer, clock, off-screen animation pausing and reduced-motion handling were left intact.
- Real artwork loading in rows/cards still uses the existing `TrackArtwork` async path and gradient placeholder.

## Responsive verification

- **1920×1080 (maximized):** Library rows and Playlists grid/detail use the full content width; collage cards, 144dp detail cover, metadata, Play/Shuffle, add actions, row controls and notices all fit; no horizontal overflow (`v2-phase6-library-songs.png`, `v2-phase6-playlists-grid.png`, `v2-phase6-playlist-detail.png`).
- **1200×800:** windowed layout keeps the sidebar, full-width rows and grid/detail visible with no horizontal clipping; inspected during runtime.
- **900×620:** sidebar collapses to the icon rail; Library rows keep artwork, title/artist, duration, save icon, overflow and play controls visible; Playlists shows two cards in the grid and the detail panel via vertical scroll with no horizontal overflow (`v2-phase6-library-compact.png`, `v2-phase6-playlists-compact.png`).
- Long playlist names and long track titles are constrained with `maxLines` + `TextOverflow.Ellipsis`; metadata wraps to two lines.

## Automated verification

- `gradlew.bat compileKotlin test --console=plain`
- Result: **27 suites / 174 tests / 0 failures / 0 errors / 0 skipped**.
- Added `CollectionUiTest` covering tab counts, saved song ordering, playlist newest-first ordering, playlist track resolution/order, count/updated labels and responsive column helpers.
- Added `VeluneStoreTest.playlistRenameReorderAndRemoveSurviveRestart` verifying rename, reorder and removal persist across a reloaded store.

## Runtime verification

Run with isolated data directory `build/test-data-phase6` (copied from prior test data; real `%APPDATA%` untouched).

| Interaction | Result | Evidence |
|---|---|---|
| Library Saved songs rendering | Pass | 4 saved rows with real artwork, title, artist · album, duration, playback state, hover and overflow/save controls (`v2-phase6-library-songs.png`). |
| Saved song removal via overflow menu | Pass | `Remove from saved` removed the row, count changed 4 → 3, notice banner displayed, `library.json` updated. |
| Saved song removal via save icon | Pass | Bookmark icon click removed the row, count changed 3 → 2, `library.json` updated. |
| Library overflow menu | Pass | Opened with real actions only; no Download item; menu actions reflect current save/current-track state. |
| Library Playlists tab | Pass | Shared collage card rendered from real artwork; opening navigated to Playlists with the playlist selected and detail visible (`v2-phase6-library-playlists.png`). |
| Create playlist | Pass | `Create playlist` dialog created `Late Night Mix` (`pl-33`), persisted in `library.json`, selected detail shown. |
| Rename playlist | Pass | Detail overflow → `Rename…` dialog pre-filled name; changed to `Night Drive`, persisted in `library.json`, notice shown. |
| Delete confirmation | Pass | `Delete playlist?` dialog names the playlist; Cancel kept it; confirming removed it from `library.json` and closed the detail panel (`v2-phase6-playlist-delete-confirm.png`). |
| Add multiple tracks | Pass | `Add saved (2)` added both saved tracks to the selected playlist; metadata, collage and rows updated and persisted. |
| Add single track via menu | Pass | Row overflow → `Add to playlist` offered existing playlist; duplicate showed `"…" is already in …` notice with no duplicate added. |
| New playlist from track menu | Pass | Row overflow → `New playlist…` dialog created `Road Trip` with the selected track in one step; persisted and shown. |
| Reorder | Pass | Up-arrow click moved row 2 to position 1; `library.json` order changed and `Moved "…" up.` notice displayed. |
| Remove from playlist | Pass | Trash click removed the row, count/collage updated, notice shown and `library.json` updated. |
| Play playlist | Pass (queue/state) | `Play` set the first playlist track current, updated the Now Playing bar and highlighted the row. Actual audio playback failed in this environment (see Limitations). |
| Shuffle playlist | Pass (queue/state) | `Shuffle` enabled the active shuffle icon in the player bar, persisted `shuffleEnabled: true`, and started a random playlist track while updating the highlighted row. |
| Play selected track | Pass (queue/state) | Clicking a detail row set that track current in the Now Playing bar and playlist highlight. |
| Notices | Pass | Success, duplicate, rename, delete, reorder and remove notices displayed in the shared `NoticeBanner`. |
| Persistence across restart | Pass | After closing and restarting on the same data dir, both playlists, their track IDs and saved songs were restored; detail opened with real metadata (queue-derived `Add queue (0)` properly disabled after restart). |
| Navigation while playback continues | Pass | Moving from Playlists to Library kept the current track in the Now Playing bar with shuffle state and transport controls intact. |
| Full audio decoding | Not verified in this environment | Runtime attempts report YouTube sign-in/bot-check or unavailable audio stream for the test tracks; UI state, queue, highlight and controls were verified independently. |
| 1200×800 / 900×620 | Pass | Inspected runtime layout at both sizes; no horizontal overflow or clipped essential controls; compact view uses vertical scrolling for lower content. |

## Limitations

- Real audio playback could not be confirmed during this runtime pass because the environment's YouTube requests returned sign-in/bot-check or no playable audio stream for the test tracks. Playlist Play/Shuffle/selected-track behavior was verified through queue state, current-track highlight, Now Playing bar and persisted shuffle setting.
- Playlist `Add queue (N)` depends on the in-memory queue; after a restart it correctly shows 0 and disables until a queue exists. Queue contents are not persisted.
- At 900×620 the Playlists detail panel extends below the fold and requires vertical scrolling (no visible Compose desktop scrollbar); the header and card grid remain fully reachable without horizontal scrolling.
- Long-title safety relies on two-line ellipsis in the detail heading and single-line ellipsis in cards/rows; names longer than that were not exhaustively fuzzed in the UI, though the shared helpers validate blank/duplicate names.
- No Albums or Artists tabs: there is still no UI to save albums or follow artists, so those collections remain intentionally absent.
- Existing local data was preserved by using an isolated copy for runtime testing; no migration or data-format change was introduced.
