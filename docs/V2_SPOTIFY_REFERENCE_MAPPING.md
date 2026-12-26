# Spotify Reference → Velunu V2 Mapping

## 1. Reference source and inspection status

- Supplied reference: `D:\Obsedian\spotify design.md.md` (276 lines). It is **not** in the
  repository; `docs/references/` does not exist in `D:\velunu\desktop`.
- The document references 13 Obsidian embeds (`Pasted image <timestamp>.png`); one
  timestamp (`20261225144356`) is embedded twice, so 12 unique images.
- All 12 unique PNGs exist in `D:\Obsedian\` (317 KB–1.13 MB) and were opened and visually
  inspected during Stage 2:
  `144356`, `144535`, `144631`, `144648`, `144724`, `144740`, `144933`, `144947`,
  `151831`, `151907`, `153830`, `153841` (all `Pasted image 20261225<time>.png`).
- These are screenshots of the Spotify desktop/web client (album page, search/home,
  old desktop artist page, full-screen lyrics + queue, etc.); static images only — no live
  hover/animation states were observable from them. Motion notes in the reference text
  were treated as reference claims, not runtime measurements.
- Reference document sections read: color, typography, spacing/radius, elevation/shadows,
  component patterns (buttons, cards, nav, inputs, menus), do's/don'ts, motion notes.

## 2. Mapping table

| Spotify reference (doc + embedded screenshots) | Velunu V2 decision | Reason |
|---|---|---|
| Near-black canvas `#121212`, sidebar `#000000`, card `#181818`, elevated `#1f1f1f` | Keep Volt charcoal ramp `#0C0F0D / #111512 / #171B18 / #1E241F / #2A302A` | Velune already ships a calibrated, contrast-checked dark charcoal identity; adopting Spotify's exact blacks would erase Velune and lose the soft sidebar separation. |
| Spotify green `#1ED760` as brand/action accent | Keep Volt `#C7F36B`; added `AccentHover #D3FF71` and `AccentPressed #B4DF5C` | Accent is Velune identity. Hover/pressed values formalize literals already present in PillButton/DiscoveryCards instead of importing Spotify green. |
| Secondary text `#b3b3b3`, muted gradients | Keep `OnSurface #F2F4EE`, `TextSecondary #A6ADA4`, `TextTertiary #7D857B` | Existing Volt tiers pass WCAG and match Manrope legibility on charcoal. |
| Full-pill buttons and circular icon controls | Keep pills for `PillButton` and circular `IconButton`/`PlayCircleButton`/transport controls; rows, cards, inputs keep 8–12dp radii | Spotify's pill/circle vocabulary already fits Velune's control layer; forcing pills or circular shapes onto cards, nav, tabs, or inputs would flatten hierarchy and diverge from the approved Volt shapes. |
| Pill primary (green fill, dark ink) + secondary (transparent/outlined or dark fill) | `PillButton(primary=true)` Volt fill with `OnAccent` ink; secondary `SurfaceMid` + `OnSurface`; compact 26dp vs 36dp variants | Matches existing Velune usage and keeps accent reserved for primary/selected. Added hover/pressed and corrected disabled secondary rendering. |
| Circular play button as primary affordance on cards/rows | Keep `PlayCircleButton` 34dp and row state glyph 30dp on Volt | Already in M1; Stage 2 only tokenized its hover color and shadow/radius references, no redesign. |
| Uppercase, wide-tracked, bold small labels (buttons/eyebrows) | Restrict to `VeluneType.ButtonLabel` (13sp ExtraBold, 1.2 tracking, uppercased only inside PillButton) and `VeluneType.Badge` (11sp, 2.2 tracking) | Avoid indiscriminate uppercase+tracking across all labels; body, nav, tabs, captions stay Manrope sentence case. |
| Spotify Mix / Circular proprietary typefaces | Keep bundled Manrope + JetBrains Mono; no new fonts | Brand/font constraints; fonts already match the localhost preview and ship offline. |
| Compact 8px-based spacing rhythm | Keep `VeluneSpacing` 2/4/8/12/16/20/24/32dp | Already aligned; adopted in touched shared components. |
| Card radius roughly 8dp, artwork ~8–10dp, search pill full round | Keep `VeluneRadius`: card 8, row/artwork 10, panel 12, bar 18, chips 4, tooltip 6, pills 1000 | Same visual family as reference while preserving Velune's existing shape tokens; no new arbitrary radii. |
| Heavy card/dialog shadows (Spotify often elevates cards strongly) | Restrained elevation: `VeluneElevation.card = 10dp` with `ShadowCard #4D000000` only on album/artist artwork; dialogs use `ShadowDialog #80000000`; no shadow on rows, pills, panels | Avoid heavy shadows everywhere and AI-slop glow; keeps dark UI flat and readable. |
| Dark hover surface lift (`#1f1f1f → #2a2a2a` style) | Hover = `SurfaceMid → SurfaceRaised` (pills, icon buttons) or `SurfaceElev` (rows/search); primary buttons `Accent → AccentHover` | Existing Volt tokens already encode this; formalized in components. |
| Green focus/selected outlines around cards or rows | Accent selection border on current row/nav; 2dp Volt focus ring (`VeluneSizing.focusRing`) on all focusable custom controls | Accessibility requires a clear focus indicator; 2dp makes SearchField consistent with buttons/rows. |
| Reference page/slide motion timings (0.1s hover, 0.15s micro, 0.2–0.3s transitions) | No motion overhaul in Stage 2; keep instant state swaps and existing `HoverScale 1.03f` for track rows without inline actions | Stage 2 explicitly excludes large animation changes; instant swaps were deliberate in M1 and avoid layout/click-target shifts. |
| Thin linear progress bars and timestamps in small muted text | Unchanged (existing `VeluneType.Timestamp` JetBrains Mono + PillShape bars) | Already implemented in M1; no redesign this stage. |
| Album header tinted from artwork, large display title, circular play row, view toggle pill, track table | Not implemented (screens out of scope) | Stage 2 is design-system foundation only; Home/Album/Now Playing/Search/Library/Artist/Queue/Lyrics layouts are not redesigned. |
| Old desktop sidebar with uppercase section labels (`MAIN`, `YOUR MUSIC`) | Sidebar keeps sentence-case nav labels (`VeluneType.NavActive/NavInactive`) and existing structure | Avoid global uppercase; Velune sidebar already has its own grouping; behaviour untouched. |
| Full-width bottom bar with three-zone layout (now playing / transport / utilities) | Kept M1 `NowPlayingBar`; only inner radius tokenized (`VeluneRadius.bar`) | Behaviour and layout verified in M1; no rewrite. |
| Full-screen lyrics with large bold lines, right-side queue panel, top action icons | Kept M1 Lyrics/Now Playing/Queue implementation (focused header, accent highlight, share/menu/sleep controls) | Functional and visually verified in M1; out of Stage 2 scope. |
| Dense dark menus with compact rows and dividers | Material 3 roles now fully mapped to Volt surfaces (`DesktopTheme.kt`) so DropdownMenu/AlertDialog cannot leak default purple M3 containers | Token consistency for Material widgets without rewriting the custom action menu. |
| Bright saturated green applied to large backgrounds/tints | Only small functional accent areas (primary buttons, current-row border, play glyph, sliders, focus) | Preserves dark immersion and contrasts with Spotify's heavier green hedging; matches Velune's accent-is-functional rule. |

## 3. Decisions not driven by the reference

- **Status colors:** `Warning` stays neutralized to `Success` tier and `Announcement` to
  secondary tier (documented in `Palette.kt`); the approved Volt spec has no warning/info
  hues and both tokens are currently unused. Do not introduce amber/blue without a real
  screen need.
- **Scrim token:** added `Scrim #D90C0F0D` to replace the inline 85% overlay literal.
- **Elevation token:** grouped card shadow level in `VeluneElevation` and pointed
  `DiscoveryCards` at `ShadowCard` instead of two hardcoded `Color.Black.copy(0.30f)` calls.
- **Disabled secondary pill bug:** fixed because `enabled=false` previously always used
  Volt alpha regardless of `primary`; now disabled secondary uses faded `SurfaceMid` with
  faded secondary ink.
- **Material 3 dark scheme completion:** added missing container/scrim/inverse/tertiary
  roles to prevent default M3 purple tone leaks in menus/dialogs/text fields.
- **Token contract tests:** `DesignTokenTest` guards Volt accent (not Spotify green),
  hover/pressed distinctness, WCAG contrast on interaction pairs, monotonic
  radius/spacing/sizing scales, and type hierarchy/font split.
- **Branch/preservation:** work is on `v2-design-system-foundation` only; `main`,
  V1 `v1.0.0`, and M1 commit `f885d86` were not modified or pushed.

## 4. Reference limitations

- Reference doc contains 13 embed references with one duplicate; no additional images or
  live Spotify build were available.
- No interactive states could be verified from the static reference embeds; interaction
  decisions come from the reference text and Velune's existing M1 implementation.
- The reference is not committed to the repository (`docs/references/` absent); this
  mapping records what was used instead of copying proprietary screenshots into the repo.
