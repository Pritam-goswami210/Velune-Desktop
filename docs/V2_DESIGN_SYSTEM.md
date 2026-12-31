# Velune Desktop — V2 Design System Foundation

Branch: `v2-design-system-foundation` (Stage 2). Built on V2 M1 (`f885d86`) without
redesigning screens, changing behaviour, audio/YouTube/queue logic, navigation, icons,
or dependencies. Dark-only.

Source of truth in code:

- `src/main/kotlin/com/nikhil/desktop/ui/theme/Palette.kt` — colors, spacing, radius, sizing, elevation
- `src/main/kotlin/com/nikhil/desktop/ui/theme/Type.kt` — type scale
- `src/main/kotlin/com/nikhil/desktop/ui/theme/DesktopTheme.kt` — Material 3 mapping
- `src/main/kotlin/com/nikhil/desktop/ui/components/` — shared components and shape aliases

Token contract is enforced by `src/test/kotlin/com/nikhil/desktop/ui/theme/DesignTokenTest.kt`.

## 1. Identity constraints

- Accent stays Volt `#C7F36B`; Spotify `#1ED760` is not used anywhere.
- Fonts stay bundled Manrope (UI) and JetBrains Mono (timestamps / Ctrl+K chip). No Spotify
  Mix/Circular, no new font files.
- Canvas is deep charcoal `#0C0F0D`, not Spotify `#121212`; surfaces step `#111512 → #171B18 →
  #1E241F → #2A302A` instead of Spotify's pure-black sidebar.
- Buttons are pills only where Velune already uses pills; not every control is forced to a
  pill. Uppercase + tracking is reserved for `VeluneType.ButtonLabel` and `VeluneType.Badge`,
  not applied globally.
- Accent is functional: primary actions, selected/current state, focus ring, playback
  indicators, sliders. Decorative accent fills are avoided.

## 2. Color tokens (`VelunePalette`)

| Token | Value | Role |
|---|---|---|
| `Background` | `#0C0F0D` | App canvas |
| `Surface` | `#111512` | Sidebar / player bar shell |
| `SurfaceMid` | `#171B18` | Cards, panels, secondary pills, search pill rest |
| `SurfaceElev` | `#1E241F` | Active nav, rows hover, search hover/focus, secondary pressed |
| `SurfaceRaised` | `#2A302A` | Hover / selected surface, secondary hover |
| `SurfaceAlt` | `#171B18` | Alias tier for alternate cards |
| `OnSurface` | `#F2F4EE` | Primary text |
| `TextSecondary` | `#A6ADA4` | Artists, metadata, secondary labels |
| `TextTertiary` | `#7D857B` | Muted labels, footnotes, timestamps |
| `Accent` | `#C7F36B` | Volt: primary actions, current/selected, focus |
| `AccentBorder` | `#C7F36B` | Accent outline variant |
| `AccentHover` **new** | `#D3FF71` | Hover lift on Volt surfaces (was duplicated literal `0xFFD3FF71`) |
| `AccentPressed` **new** | `#B4DF5C` | Pressed state on Volt surfaces |
| `OnAccent` | `#0C0F0D` | Ink on Volt |
| `Border` | `#2A302A` | Dividers, input hover border |
| `BorderSoft` | `#1E241F` | Softer internal borders / card outlines |
| `Negative` | `#FF7777` | Errors, destructive text |
| `Success` | `#A6DB82` | Confirmed actions |
| `Warning` | `#A6DB82` | Neutralized to Success tier (spec has no warning hue); currently unused |
| `Announcement` | `#9A9F96` | Neutralized to Secondary tier (no info hue); currently unused |
| `Scrim` **new** | `#D90C0F0D` (85%) | Overlay scrim behind transient panels (replaces inline `Color(0xFF0C0F0D).copy(alpha=0.85f)`) |
| `ShadowDialog` | `#80000000` | Elevated dialogs (50%) |
| `ShadowCard` | `#4D000000` | Artwork card shadows (30%; now used by `DiscoveryCards`) |

Contrast contract (verified in `DesignTokenTest`): `OnAccent` on `Accent`, `AccentHover`,
`AccentPressed` ≥ 4.5:1; `OnSurface` on `Background` and `SurfaceMid` ≥ 7:1;
`TextSecondary` on `SurfaceMid` ≥ 4.5:1.

## 3. Typography (`VeluneType`)

| Role | Size / weight | Use |
|---|---|---|
| `ScreenTitle` | 31sp Bold, -0.3 tracking | Page heading |
| `Heading` | 21sp Bold | Section heading |
| `Subheading` | 18sp Bold | Sub-section / empty-state title |
| `Body` / `BodyBold` | 14sp Medium / Bold | Body, nav, row titles |
| `TrackTitle` | 14sp Bold | Track/album/artist card titles |
| `ButtonLabel` | 13sp ExtraBold, 1.2 tracking | Pill label (uppercased by `PillButton`) |
| `NavActive` / `NavInactive` | 14sp Bold / 600 | Sidebar items |
| `Caption` / `CaptionBold` | 14sp Normal / 600 | Metadata, search input, settings |
| `SmallBold` / `Small` | 12sp 600 / Normal | Counts, subtitles, tooltips |
| `Tab` | 13sp 600 | Library tabs |
| `Badge` | 11sp 600, 2.2 tracking | Eyebrow/badge (uppercase in callers) |
| `Micro` | 11sp Normal | Footnotes, year chips |
| `Timestamp` | 11sp JetBrains Mono | Player times, row indexes, Ctrl+K chip |

No new type roles were added; existing hierarchy covers all V2 screens. `DesktopTheme`
maps `headlineSmall`, `titleLarge`, `bodyLarge`, `bodyMedium`, `labelLarge`, `labelMedium`,
`labelSmall` onto the same styles.

## 4. Spacing (`VeluneSpacing`)

Base 8: `xxs 2`, `xs 4`, `sm 8`, `md 12`, `lg 16`, `xl 20`, `xxl 24`, `xxxl 32` dp.
New shared-component code uses these tokens; existing screens still contain literal
paddings (see §12).

## 5. Radius (`VeluneRadius`)

| Token | Value | Use |
|---|---|---|
| `chip` | 4dp | Ctrl+K hint chip |
| `tooltip` | 6dp | IconButton tooltip |
| `card` | 8dp | `CardShape`, compact cards/inputs |
| `row` | 10dp | `RowShape`, `ArtworkShape`, track rows, nav items |
| `panel` | 12dp | `PanelShape`, panels |
| `bar` | 18dp | Now-playing bar inner container |
| `panelLarge` | 20dp | Large panels / empty-state tile |

Shape aliases stay in `components/PillButton.kt` (`PillShape`, `LargePillShape`,
`CircleShape50`, `ArtworkShape`, `CardShape`, `PanelShape`, `RowShape`) so existing screen
imports do not break. Pills remain `RoundedCornerShape(1000.dp)` / `500.dp`; circles use
`CircleShape`.

## 6. Elevation

- `VeluneElevation.card = 10.dp`, paired with `VelunePalette.ShadowCard` (`#4D000000`) on
  album/artist artwork in `DiscoveryCards`.
- `VelunePalette.ShadowDialog` reserved for elevated overlays.
- Rule: no heavy/glowing shadows on rows, buttons, cards, or chrome; elevation is for
  artwork/overlays only. No ambient decorative glows or glass.

## 7. Sizing and strokes (`VeluneSizing`)

| Token | Value | Use |
|---|---|---|
| `border` | 1dp | Default outline |
| `focusRing` | 2dp | Focus border, hover/focus artwork outline |
| `controlCompact` | 26dp | Compact pill min height |
| `control` | 36dp | Default pill min height |
| `iconButton` | 38dp | IconButton default size |
| `searchHeight` | 44dp | Search field height |
| `trackArtwork` | 42dp | Track row artwork |

## 8. Interaction rules

- **Hover:** surface lift (`SurfaceMid → SurfaceRaised` for secondary pills/icon buttons,
  `SurfaceMid → SurfaceElev` for rows/search, `Accent → AccentHover` for primary/play).
  Track/playlist rows also use the existing 1.03 scale where there are no inline action
  buttons (`scaleOnHover=false` for playlist reorder rows; M1 fix preserved).
- **Pressed:** `IconButton` dims icon/alpha and uses `SurfaceElev`; `PillButton` now shows
  `AccentPressed` (primary) or `SurfaceElev` (secondary). `PlayCircleButton` has no pressed
  token yet.
- **Focus:** visible 2dp Volt ring on every focusable custom control (`focusedRing`),
  `IconButton` circle ring, artwork 2dp outline, `SearchField` 2dp Volt border.
- **Disabled:** primary pills use Volt at 35% alpha with 35% ink; secondary pills now use
  `SurfaceMid` at 50% alpha with 50% `TextSecondary` ink (previously rendered as a faded
  Volt pill regardless of `primary`).
- **Tooltips:** `IconButton` 600ms delay, `SurfaceMid` + `BorderSoft` + `tooltip` radius.
- **Motion:** state swaps are instant; no new animated transitions, shimmer, or skeletons
  in Stage 2. Existing `HoverScale = 1.03f` remains the only hover motion.

## 9. Responsive rules (unchanged from M1)

- Sidebar: `Full ≥ 896dp`, `Rail ≥ 640dp`, `Hidden` below (`sidebarModeFor`).
- Content grid: `5` columns ≥ 1280dp, `4` ≥ 1024dp, `3` ≥ 896dp, `2` ≥ 640dp, `1` below
  (`columnsFor`). 20dp grid gaps (`ResponsiveGrid`).
- Search pill caps at 520dp, 360dp below 640dp. Now-playing bar never hides.
- Window default 1200×800, minimum 900×620 (`Main.kt`); narrower breakpoints stay as
  defensive layout rules.

## 10. Material 3 mapping (`DesktopTheme.kt`)

`darkColorScheme` now maps the remaining container/scrim roles to Volt surfaces so
Material components (menus, dialogs, text fields) cannot fall back to default purple
M3 tones: `surfaceContainerLowest..Highest`, `surfaceTint`, `primaryContainer`,
`secondaryContainer`, `tertiary`, `inverseSurface`, `inverseOnSurface`, `scrim`.

## 11. Shared components touched in Stage 2

| Component | Change |
|---|---|
| `PillButton` | Tokenized shapes/sizing/focus ring; added pressed state; `AccentHover` token replaces literal; fixed disabled secondary styling; explicit `OnSurface` label on secondary pills |
| `IconButton` | Tokenized tooltip radius/padding/border and default size; behaviour unchanged |
| `SearchField` | Height/radius/border tokens; focus border raised from 1dp to 2dp to match the focus rule |
| `TrackRow` | `RowShape`, border/spacing/sizing tokens; behaviour unchanged |
| `DiscoveryCards` (`AlbumCard`, `ArtistCard`, `PlayCircleButton`) | `ShadowCard` + `VeluneElevation.card`, `AccentHover`, focus-ring width, spacing tokens |
| `NowPlayingBar` | Inner bar radius uses `VeluneRadius.bar`; layout unchanged |
| `VeluneDesktopApp` | Overlay scrim uses `VelunePalette.Scrim`; layout/logic unchanged |

Not changed: `Artwork.kt`, `ArtworkLoader.kt`, `HoverEffect.kt`, `Icons.kt`,
`AnimatedLogoPlaceholder.kt`, `AppSidebar.kt` (outside tooltip/radius adoption),
`ResponsiveGrid.kt`, all screens' layout/behaviour.

## 12. Adoption status and Stage 3 candidates

Implemented now: tokens, shared component adoption above, Material mapping, token tests,
mapping docs.

Left for a later stage (deliberately not touched to avoid screen redesigns):
- Screen-level literal radii (`10/12/20.dp`) in `HomeScreen`, `LibraryScreen`,
  `ExploreScreen`, `PlaylistsScreen`, `QueueScreen`, `NowPlayingScreen`, `StatsScreen`,
  `SettingsScreen` still mirror tokens but are not yet replaced.
- Screen-level literal paddings and type overrides.
- `PlayCircleButton` pressed state, `NowPlayingBar` transport hover/pressed state audit.
- Empty-state glyph tile radius (20dp) and other screen-specific shapes.
- Web preview `styles.css` is a mirror, not generated from Kotlin; keep in sync manually if
  tokens change.

## 13. Verification

- `gradlew.bat compileKotlin test`: BUILD SUCCESSFUL; 22 suites, 153 tests
  (149 M1 tests + 4 new token contract tests), 0 failures / 0 errors / 0 skipped.
- Runtime verification on the built app (isolated `VELUNE_DATA_DIR=build/test-data`,
  maximized 1920×1080):
  - `docs/screenshots/v2-design-system-search-focus.png` — SearchField 2dp Volt focus ring
  - `docs/screenshots/v2-design-system-row-hover.png` — TrackRow hover surface
  - `docs/screenshots/v2-design-system-pill-pressed.png` — primary PillButton pressed
  - Manually smoke-checked Home, playback start/now-playing bar, Now Playing open/close,
    Playlists open, sidebar nav/focus; no regressions observed.
  - M1 coverage remains in `docs/V2_FUNCTIONAL_AUDIT.md`.
