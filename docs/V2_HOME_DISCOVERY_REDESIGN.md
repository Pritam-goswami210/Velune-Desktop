# Velune Desktop — V2 Home & Discovery Redesign (Phase 4)

Branch: `v2-now-playing-redesign` (continues Phase 3; no push, no history rewrite).
Scope: Home & Discovery only. Velune identity (charcoal surfaces, Volt `#C7F36B`, Manrope /
JetBrains Mono, existing logo, tokens and shared components) is unchanged. No new dependencies,
no global skeleton/shimmer, no fake tracks or recommendations.

Screenshots in `docs/screenshots/`:

- `v2-home-returning-user.png` — returning user at 1920×1080
- `v2-home-fresh-user.png` — fresh user at 1920×1080 (real YouTube Music shelves)
- `v2-home-discovery.png` — discovery shelves + artist/album grids while scrolled
- `v2-home-compact.png` — returning user at ~900×620 (rail sidebar, compact layout)
- `v2-home-card-hover.png` — card hover scale + play disc
- `v2-home-track-actions.png` — shared three-dot track actions menu on a Home row
- `v2-home-action-notice.png` — action notice banner
- `v2-home-fresh-loading-error.png` — loading / honest playback error states

## 1. Original problems found by inspection

- Returning header was a static "Your collection / Listen again." block with no personal
  context; fresh and returning states used different information hierarchy.
- Track shelves had `44dp` side padding and a hard-coded fade, so the first card did not align
  with the section heading and arrow buttons were always shown even when nothing could scroll.
- Track cards on Home had **no action menu** — Play next, Add to queue, playlist, Save/Remove,
  View album, Play artist and Share were only reachable from Now Playing or search.
- Saved music used window-based `columnsFor(windowWidth)`, ignoring the 260dp sidebar, so
  grids were mis-proportioned between 900–1200dp.
- Hover scaling was an instant `graphicsLayer` snap with no pressed state or easing; the
  `dimmed = true` shelf cards rendered at 0.8 alpha even at rest.
- `New releases` was only shown for fresh users; returning users never saw it.
- Action notices were plain clickable text and were only rendered in the returning header, so
  actions taken deeper in the feed had no visible feedback (and fresh Home had none at all).
- Error/loading/empty states were functional but visually inconsistent with the Stage 2 tokens.

## 2. Design decisions

- **Returning header**: time-of-day greeting (`homeGreeting`) + "Welcome back…" line, primary
  `Play recent` / `Play saved` pill, real counts, and horizontally scrollable shortcuts.
- **Fresh header**: "Welcome to Velune / Your music, one search away." hero, `Search YouTube
  Music` / `Explore new releases` entry points, a bounded-width "Start here" panel and real
  YouTube Music discovery shelves.
- **Section order (returning)** only when data exists: Listen again → Recently played → Saved
  music → Made for you → More like what you listen to → Artists you may like → Albums you might
  enjoy → Discover something new → New releases.
- **Grids**: `homeGridColumns(availableWidth)` uses the real Home content width (window minus
  sidebar minus 48dp padding): 1/2/3/4/5/6/7 columns at <380/<560/<760/<1020/<1280/<1560/else.
  Saved music, Albums you might enjoy and New releases use the shared `ResponsiveGrid`; track
  shelves use fixed 156dp-wide cards; artist rows use fixed 136dp circular cards.
- **Shelves**: first card aligns with the section heading; edge fades and round arrow buttons
  only appear when the shelf can actually scroll in that direction; arrow buttons have
  tooltips, hover/pressed/focus feedback and accessible labels.
- **Cards and rows**: whole card is clickable, 3% hover scale (`HoverScale`) and 1% row scale
  (`HoverScaleRow`) tween over 140ms with a slight press dip (`0.985`); the play/pause/loading
  disc animates in with alpha + scale and the current track keeps its Volt border. Artwork
  fallback remains the deterministic hue gradient from `TrackArtwork`.
- **Track actions**: every Home card and Recently-played row shows the existing
  `TrackActionsMenu` wired to real services (queue, playlists, saved tracks, share link,
  album/artist discovery). "Show lyrics" appears only for the track currently loaded in the
  player (the Lyrics overlay follows the loaded track), so no non-working item is shown.
- **Action feedback**: the shared `NoticeBanner` (extracted from Now Playing) floats at the
  top of Home in both fresh and returning states, so feedback stays visible while scrolled;
  it auto-dismisses after 5s (existing timer) and has a dismiss button.
- **States**: inline spinner row for loading, shared `FeedMessage` panel with Retry for feed
  errors/empties, and no shimmer/skeleton placeholders.

## 3. Modified / added files

- `src/main/kotlin/com/nikhil/desktop/ui/screens/HomeScreen.kt` — redesigned Home (returning
  and fresh), `HomeTrackActions`, `HomeTrackCard`, `TrackShelf`, `ShelfScroller`, `ShelfButton`,
  `SectionHeading`, `AlbumGrid`, `FeedMessage`, `LoadingRow`.
- `src/main/kotlin/com/nikhil/desktop/ui/layout/HomeLayout.kt` (new) — `homeGridColumns`,
  `homeGreeting`.
- `src/main/kotlin/com/nikhil/desktop/ui/components/HoverEffect.kt` — animated 140ms tween
  hover/press scale (`HoverScale`, `HoverScaleRow`).
- `src/main/kotlin/com/nikhil/desktop/ui/components/DiscoveryCards.kt` — animated hover scale
  on `AlbumCard` / `ArtistCard`, pressed overlay, `AccentPressed` state on `PlayCircleButton`.
- `src/main/kotlin/com/nikhil/desktop/ui/components/TrackRow.kt` — row hover scale applied as
  a graphics layer (no layout jump).
- `src/main/kotlin/com/nikhil/desktop/ui/components/NoticeBanner.kt` (new) — shared banner
  extracted from Now Playing.
- `src/main/kotlin/com/nikhil/desktop/ui/screens/NowPlayingScreen.kt` — uses shared
  `NoticeBanner` (no behaviour change).
- `src/main/kotlin/com/nikhil/desktop/ui/actions/TrackActionsMenu.kt` — optional
  `showLyricsAction` flag (defaults to true; Now Playing unchanged).
- `src/main/kotlin/com/nikhil/desktop/ui/VeluneDesktopApp.kt` — wires Home `HomeTrackActions`
  and lyrics/album/artist/share/save/queue/playlist callbacks to existing services.
- `src/main/kotlin/com/nikhil/desktop/ui/screens/ExploreScreen.kt` — adopts the updated
  `TrackShelf` (its removed `contentPadding` argument).
- `src/test/kotlin/com/nikhil/desktop/ui/layout/HomeLayoutTest.kt` (new) — grid column
  thresholds at 1920/1200/900, monotonic bounds, greeting day parts.

## 4. Components reused

`PillButton`, `TrackRow`, `TrackArtwork`, `AlbumCard`, `ArtistCard`, `TrackActionsMenu`,
`ResponsiveGrid`, `NoticeBanner` (extracted shared), `HoverEffect.hoverScale`, Stage 2 tokens
(`VelunePalette`, `VeluneSpacing`, `VeluneRadius`, `VeluneSizing`, `VeluneType`), `PlayGlyphCanvas`.
No new UI framework or dependency was added.

## 5. Functionality preserved and interactions added

Preserved: real history/play counts/saved library, real YouTube Music feed (`HomeFeed`),
fresh vs returning detection (`buildHomeContent`), play contexts (full recent/saved/feed
lists, not truncated shelves), play/pause/loading glyph sync, click-through from album cards
to the Explore album view, artist cards playing top songs, notice auto-dismiss, retry.

Added on Home:
- Play next, Add to queue, Add to playlist / New playlist… (existing dialog), Save / Remove
  from saved, View album, Play artist, Share track via `TrackActionsMenu` on cards and rows.
- Show lyrics for the loaded track.
- Greeting header, aligned shelves with conditional arrows, responsive content-width grids,
  hover/press animation, pressed states, and the floating action notice.

## 6. Responsive verification (runtime, isolated data dirs)

- **1920×1080**: returning Home with 7-column album grid and 156dp shelf cards; fresh Home
  with hero + discovery shelves + 7-column new-releases grid; no horizontal overflow.
- **1200×800**: 4-column grid width, 5.5 shelf cards visible with right arrow, full sidebar
  usable, bottom Now Playing bar fully visible.
- **900×620**: rail sidebar (72dp), 4-column grid width, shelf scrolls horizontally, Now
  Playing bar visible, content vertically scrollable.
- Bottom Now Playing bar remained visible and usable at every size; playback started from
  Home continued while navigating to Explore (album view) and back.

## 7. Automated test results

- Baseline before Phase 4 changes: `suites=23 tests=156 failures=0 errors=0 skipped=0`
  (`gradlew compileKotlin test`).
- After changes: `suites=24 tests=159 failures=0 errors=0 skipped=0` (3 new
  `HomeLayoutTest` tests). `compileKotlin` and `test` both BUILD SUCCESSFUL.
- Pre-existing warnings only (deprecated `URL` constructor in `MusicRepository`, redundant
  `toInt()` conversions in `NowPlayingBar`, `DesktopTrackCard`, `DiscoveryCards`).

## 8. Runtime verification results

Performed with the desktop app launched against isolated `VELUNE_DATA_DIR` directories
(`build/test-data` for returning, empty `build/test-data-fresh` for fresh), driven at
1920×1080, 1200×800 and 900×620.

Verified:
- Fresh-user Home renders the welcome hierarchy, search/explore entry points, real
  "Discover something new" shelf and "New releases" grid.
- Returning Home renders greeting header, Listen again, Recently played, Saved music,
  discover/personalized shelves, artist cards and album grid; scrolling reaches all sections.
- Playing "Shape of You" from Listen again: card and Recently-played row showed the current
  border and pause state, Now Playing bar appeared, playback progress advanced, and playback
  continued after opening an album in Explore (3:16/3:53) and returning Home.
- Hover on a Home card: subtle scale + animated play disc, no layout jump.
- Three-dot menu on a row/card listed Play next, Add to queue, Add to playlist, New
  playlist…, Save/Remove from saved, View album, Play artist, Share track (plus Show lyrics
  only on the current track). Add to queue showed the notice banner.
- Album card navigated to the Explore album view (Lego House, 5 tracks).
- Artist card (Andrea Bocelli) loaded top songs and attempted playback.
- Loading and honest error states rendered when playback was rejected by YouTube.

Environment caveat observed during runtime checks: after several launches, YouTube playback
returned "YouTube asked for sign-in / bot verification" for fresh/new streams while the
isolated fresh data dir had no PoToken session; the app surfaced the existing error bar and
reverted the play disc to play. Earlier playback from the returning data dir succeeded and
progressed normally, so this is an upstream session/auth limitation, not a Home regression.

## 9. Known limitations

- "Show lyrics" in the Home track menu is only offered for the currently loaded track, since
  the existing Lyrics overlay follows the player's loaded track; showing lyrics for an
  arbitrary list item would require changing playback/lyrics architecture.
- No global skeleton/shimmer loading placeholders by design (deferred to a later milestone);
  Home keeps the inline loading row.
- Reduced-motion preference is not wired into Compose animations (no existing platform hook in
  this app); hover/press tweens are short (140ms) and restrained.
- Explore still uses its older page layout; only the shared shelf component changed there.
