# Velune Desktop - V2 Album & Artist Experience (Phase 8)

Branch: `v2-now-playing-redesign` (continues Phase 7 `a6de724`; no push, no history rewrite).
Scope: album detail & dedicated artist page backed by real YouTube Music / InnerTube data.
Velune V2 identity (charcoal surfaces, Volt `#C7F36B`, Manrope / JetBrains Mono, existing
tokens, radii, shared components) is unchanged. No new dependencies, no fabricated
metadata or biographies, no heavy shadows/blur/animation additions.

Screenshots in `docs/screenshots/` (live provider, 1200A-800 window, isolated data dir
`build/test-data-phase8`; older phase screenshots untouched):

- `v2-phase8-runtime-01.png` - Home landing (live YouTube Music shelves)
- `v2-phase8-runtime-02-explore.png` - Explore new releases grid
- `v2-phase8-runtime-03-album-detail.png` - Album detail opened from Explore: SINGLE badge,
  clickable artists, `Single - 2026 - 1 track`, Play all / Shuffle, track row with real
  duration and shared Save + actions
- `v2-phase8-runtime-04-artist-detail.png` - Artist page opened from an album's artist link:
  circular artwork, real description, PLAY / SHUFFLE, Popular songs (`TrackRow` + Save +
  actions)
- `v2-phase8-runtime-05-artist-albums.png` - Artist page scrolled: real Albums grid
  (10 provider albums with title/artist) and Singles & EPs shelf (10 provider items)
- `v2-phase8-runtime-06-album-from-artist.png` - Provider album opened from the artist's
  Albums grid, pushed on the detail stack: ALBUM, 4 clickable artists, `Album - 2020 - 8
  tracks`, real durations
- `v2-phase8-runtime-07-back-to-artist.png` - Back from the pushed album returned to the
  artist page
- `v2-phase8-runtime-08-artist-play.png` - Artist PLAY started top song #1: row highlighted
  as current, Now Playing bar updated; honest playback-failure notice shown (YouTube audio
  stream requires sign-in / PoToken)

## 1. Original problems found by inspection

- Album detail lived as a private `AlbumDetailView` inside `ExploreScreen.kt`, reachable only
  through Explore's `initialAlbum` request. Search, Home, Now Playing and track menus had to
  mutate an `exploreAlbumRequest` and switch to Explore.
- The album view had no Play all / Shuffle buttons, no album type, no release date and no
  clickable artists; track rows showed no provider album metadata.
- There was no artist screen at all. `ArtistCard` and Search's artist Top result called
  `artistTopTracks(artist.name)` and only started playback; no provider artist page was
  loaded.
- `YouTube.album` threw when optional header fields were missing; `YouTube.artist` threw on
  missing header fields and did not parse song duration; `AlbumPage` exposed neither album
  type nor release date.
- `DiscoveryGateway.Default` used `runCatching`, which would swallow coroutine cancellation.
- Detail loading had no dedicated cancellation / stale-response protection.

## 2. Design decisions

- **Provider-faithful detail models** (`DiscoveryRepository.kt`):
  - `DiscoveryAlbumDetail(album, artists, albumType, releaseDate, tracks)`.
  - `DiscoveryArtistDetail(artist, description, topSongs, albums, singles,
    relatedArtists, relatedTitle)` with `isEmpty`.
  - `DiscoveryGateway.albumDetail(browseId)` / `artistDetail(browseId)` return `null` when
    the provider page could not be loaded (distinct from a loaded page with no tracks or
    sections). The `Default` gateway rethrows `CancellationException` via `providerOrNull`.
  - `DiscoveryRepository.albumDetail` / `artistDetail` call `ensureSession()`, return `null`
    for blank IDs without touching the network, normalize/trim blank fields, dedupe by
    provider ID (tracks, album artists, albums/singles by `browseId`, related artists by
    ID), and rethrow cancellation. `albumTracks` is kept for compatibility.
  - Provider IDs are preserved end to end (`browseId`, `playlistId`, artist channel IDs);
    display names are never used as navigation keys.
  - Artist period mapping from real provider shelves: section title containing "song" ->
    `topSongs` (only `SongItem`s); "album" -> `albums`; "single"/"EP" -> `singles`; the first
    section whose items are all `ArtistItem`s -> `relatedArtists` with the provider's own
    title (`Fans might also like`). Missing shelves stay empty; nothing is invented.
- **InnerTube parsing** (`innertube/...`):
  - `AlbumPage` gains `albumType` / `releaseDate` (`getAlbumType`, `getReleaseDate` from the
    header subtitle parts) and song duration via `parseTime`.
  - `YouTube.album` tolerates missing optional metadata (null/blank album fields, nullable
    thumbnail, `songs.orEmpty()`), while still requiring browse contents.
  - `YouTube.artist` tolerates missing header fields and parses song duration via `parseTime`.
- **Latest-wins detail loading**: `ui/DetailController.kt` generic `DetailController<T>`
  with `DetailUiState(key, data, loading, error)`. `load(key)` increments a generation,
  cancels the in-flight job, and ignores any late result from an older generation;
  `null` becomes an honest error state with Retry; `clear()` cancels and resets on dispose.
- **Detail navigation stack**: `ui/navigation/DetailNavigation.kt` with
  `DetailTarget.Album(album)` / `DetailTarget.Artist(artist)` and pure rules: root open from
  Search/Home/Explore/track album link replaces the stack; artist links inside album detail
  and album/related artist cards inside artist detail push; Back pops; the sidebar clears the
  stack. `VeluneDesktopApp` switches content via a `ContentTarget` sealed type
  (`Search`, `Main(destination)`, `Detail(target)`) through the existing `AnimatedContent`.
- **Shared album screen** (`ui/screens/AlbumDetailScreen.kt`, extracted from Explore):
  large artwork, provider album-type badge (fallback `ALBUM`), title, clickable artist
  links (or plain artist name when no ID), honest metadata row from type / release date or
  year / real track count, Play all and Shuffle (via `shuffleAndPlay`), shared `TrackRow`,
  `SaveToggleButton`, `TrackActionsMenu`, `TrackActionHandlers`, `NoticeBanner`, skeleton
  loading, error and empty states with Retry, back button. `ExploreScreen.kt` now only
  renders the Explore grid/shelves and opens albums.
- **Artist screen** (`ui/screens/ArtistDetailScreen.kt`): circular `TrackArtwork`, ARTIST
  badge, name, real provider description when present, Play / Shuffle (enabled only when
  top songs exist), Popular songs with shared `TrackRow` + Save + actions, Albums grid with
  `AlbumCard` (opens album detail, pushes), Singles & EPs only when the provider returned
  them, related artists with provider title using `ArtistCard` (pushes another artist),
  loading skeleton, error / honest empty state with Retry, back button.
- **Entry points**:
  - Search and Home: `ArtistCard` and the artist Top result now open the artist page
    (`onPlayArtist` renamed `onOpenArtist`); `TrackActionsMenu` "Play artist" keeps its
    existing play-by-name behavior.
  - Search / Home / Explore `AlbumCard` opens album detail directly from the current
    destination instead of routing through Explore.
  - Now Playing overlay `onViewAlbum` opens album detail (closes the overlay and search).
  - Track actions "View album" pushes the album onto the current detail stack (no duplicate
    if it is already on top).
  - `DiscoveryCards.kt`: `ArtistCard` semantics updated to `Open artist <name>`; Search Top
    result artist action label is `Open artist`.
- **No fabricated content**: description, album type, release date, singles, related artists
  and song duration appear only when the provider supplies them. Artist top songs from
  InnerTube have no duration, so those rows show no duration instead of a guess.

## 3. Modified / added files

Modified:

- `innertube/src/main/kotlin/com/nikhil/yt/innertube/YouTube.kt` - tolerant `album`/`artist`
  parsing, album type/date, song duration.
- `innertube/src/main/kotlin/com/nikhil/yt/innertube/pages/AlbumPage.kt` - `albumType`,
  `releaseDate`, tolerant song mapping.
- `innertube/src/main/kotlin/com/nikhil/yt/innertube/pages/ArtistPage.kt` - song duration
  parsing.
- `src/main/kotlin/com/nikhil/desktop/music/DiscoveryRepository.kt` - album/artist detail
  models, gateway methods, cancellation-safe provider calls, normalizing repository methods.
- `src/main/kotlin/com/nikhil/desktop/ui/VeluneDesktopApp.kt` - `ContentTarget`, detail stack,
  open/push/back/clear navigation, album/artist screens, Search/Home/Explore/Now Playing/track
  action wiring.
- `src/main/kotlin/com/nikhil/desktop/ui/components/DiscoveryCards.kt` - artist card
  semantics/copy.
- `src/main/kotlin/com/nikhil/desktop/ui/screens/ExploreScreen.kt` - removed private album
  detail view; Explore delegates to shared album screen.
- `src/main/kotlin/com/nikhil/desktop/ui/screens/HomeScreen.kt` - `onOpenArtist`.
- `src/main/kotlin/com/nikhil/desktop/ui/screens/SearchResultsScreen.kt` - `onOpenArtist`,
  Top result action label.
- `src/test/kotlin/com/nikhil/desktop/music/DiscoveryRepositoryTest.kt` - FakeGateway updated,
  album/artist detail tests added.

Added:

- `src/main/kotlin/com/nikhil/desktop/ui/DetailController.kt`
- `src/main/kotlin/com/nikhil/desktop/ui/navigation/DetailNavigation.kt`
- `src/main/kotlin/com/nikhil/desktop/ui/screens/AlbumDetailScreen.kt`
- `src/main/kotlin/com/nikhil/desktop/ui/screens/ArtistDetailScreen.kt`
- `src/test/kotlin/com/nikhil/desktop/ui/DetailControllerTest.kt`
- `src/test/kotlin/com/nikhil/desktop/ui/DetailNavigationTest.kt`
- `src/test/kotlin/com/nikhil/desktop/ui/screens/AlbumArtistUiTest.kt`
- `docs/screenshots/v2-phase8-runtime-01.png` ... `08-artist-play.png`
- `docs/V2_ALBUM_ARTIST_EXPERIENCE.md`

## 4. Verified functionality & exact test results

Command: `gradlew.bat compileKotlin test --console=plain` (JDK 21) -> **BUILD SUCCESSFUL**,
**201 tests, 0 failures, 0 errors** across 31 suites.

New automated coverage:

- `DiscoveryRepositoryTest`: album detail preserves provider IDs/track-album relationships
  and dedupes; empty album vs unavailable (`null`) page and blank ID short-circuit;
  `CancellationException` propagates; artist detail maps top songs, albums, singles and
  related artists with IDs, trims/dedupes, empty artist vs unavailable page, blank ID, and
  cancellation propagation; gateway failure degrades to `null`/empty.
- `DetailControllerTest`: loading -> success, `null` and exceptions -> honest error,
  Retry recovery, switching key cancels in-flight request and ignores the late stale
  response, `clear()` resets state and cancels.
- `DetailNavigationTest`: root open replaces stack; album -> artist -> album push order and
  Back popping; track "View album" push without duplicating top album; related artist keeps
  provider ID.
- `AlbumArtistUiTest`: album type badge fallback, metadata tokens omit missing fields,
  empty-track album keeps header metadata, artist emptiness only when no songs/albums/
  singles/related exist.

Existing suites (SearchController/HomeFeedController/LoadingLifecycle/TrackActions/queue/
save/player/storage etc.) remain green, covering the playback/queue/save regressions those
shared paths depend on.

## 5. Runtime verification (basic smoke, isolated data dir)

Environment: `VELUNE_DATA_DIR=build/test-data-phase8`, launched with `gradlew.bat run`,
window driven with the existing local `velune2.ps1` user32 helper (clicks + mouse wheel)
and `agent-desktop screenshot`; screenshots inspected one at a time. No real `%APPDATA%`
data was used. Live YouTube Music network was available.

Verified live:

- **Explore -> Album detail**: opening `Jaan ke Shehra` showed provider type `SINGLE`, real
  metadata `Single - 2026 - 1 track`, clickable artist names, Play all / Shuffle, and a real
  track row with 5:08 duration, Save and actions.
- **Album -> Artist**: clicking `Indusonal` in the album header opened the dedicated Indu
  Sonali page with real provider artwork, real description, PLAY / SHUFFLE and Popular
  songs (5 real tracks).
- **Artist shelves**: scrolling showed real Albums (10 provider albums with titles and
  artist) and Singles & EPs (10 provider items).
- **Artist -> Album push and Back**: clicking `Dukh Be Bhayel Ba` pushed its album page
  (ALBUM, 4 clickable artists, `Album - 2020 - 8 tracks`, real 5:16/5:11/7:05/5:34
  durations); Back returned to the artist page; Back from the artist would return to the
  original album (pure stack logic test-covered).
- **Album Play all**: started track 1, highlighted the row as current and populated the
  Now Playing bar/queue; playback itself failed honestly with the YouTube sign-in / bot
  verification notice (environmental streaming limitation, not a UI failure).
- **Artist Play**: started top song #1, updated current row and Now Playing bar; audio
  resolution failed honestly with `No playable audio stream found ... (iOS: network error)`.

Not exercised live (honest gaps):

- Loading skeleton, provider-failure -> error -> Retry, empty album/artist pages and rapid
  key switching were not visually captured live (fast local network / would require
  cutting network or a failing endpoint); they are covered by controller tests and the
  shared UI states.
- Save toggle, track overflow actions, Shuffle, Search/Home/Now Playing entry points and
  sidebar stack clearing were not clicked through in the live window; their wiring is
  compile-tested and the underlying actions/navigation are unit-tested, except the
  Search/Home/Now Playing entry points which are only compile-verified live.
- Real audio playback could not be verified in this environment (YouTube streaming auth
  requirement, same as earlier phases).

## 6. Limitations & upstream restrictions

- YouTube Music's album header supplies only a year in `releaseDate` for the probed albums
  (e.g. `2023`); a full date is rendered only if the provider actually supplies one.
- Artist top songs returned by `YouTube.artist` carry no duration, so those rows omit the
  duration rather than fabricating one.
- Related artists appear only when YouTube Music returns an all-artist shelf (observed as
  `Fans might also like`); no biography or related section is synthesized.
- Some albums return no artist browse IDs in the header; those show plain artist names
  (non-clickable) instead of guessing an artist page.
- Provider pages depend on network availability and YouTube Music's sign-in/PoToken
  requirements for actual audio streaming.
- `AlbumDetailScreen`'s back label is a visual label; the clickable target is the back
  icon button (same as the previous Explore album view).

## 7. Deferred work

- Extract a shared back-button row if other detail screens need a clickable "Back" label.
- Artist page tabs (Videos, Live performances, Featured on) if the design calls for them
  later; only top songs, albums, singles & EPs and related artists are shown now.
- Live visual verification of provider-failure/empty states and Search/Home/Now Playing
  entry flows in a headed/manual pass.
