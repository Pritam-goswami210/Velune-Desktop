# V2 Stage 3 — Now Playing Redesign

Branch: `v2-now-playing-redesign` (from `v2-design-system-foundation` @ `8fd9557`).

## What changed

- **Expanded Now Playing composition** (`ui/screens/NowPlayingScreen.kt`)
  - Header: `NOW PLAYING` eyebrow (`VeluneType.Badge`) + shared `IconButton` with `CloseIcon` (tooltip "Close now playing").
  - Wide stage (window ≥ `1000.dp`, `NowPlayingLayout.kt`): two columns — square artwork left, track identity / progress / transport / volume / supporting actions right, vertically centered inside a vertical scroll so short windows never clip.
  - Compact stage (< `1000.dp`): centered single column, same hierarchy, scrollable; main transport stays above the fold at the 900×620 minimum window.
  - Artwork: `ArtworkHero` uses `TrackArtwork` (real artwork, async load, gradient fallback) in a `VeluneRadius.panelLarge` square with `VeluneElevation.card` + hairline `BorderSoft`.
  - Track identity: `ScreenTitle` title (2 lines, ellipsis) → `Subheading` artist → `Caption` album → compact `PillButton` Save (primary when unsaved, outlined "Saved" when saved). Save state comes from the existing store and persists through `VeluneStore`.
  - Progress: custom `ProgressRail` (Volt fill, 4dp→6dp hover/drag growth, 10dp→14dp thumb dot, `AccentHover` while active) with mono timestamps in a `SpaceBetween` row; click or drag seeks through `PlaybackController.seek`. Disabled safely when `durationMs <= 0`.
  - Main transport: shuffle, previous, 64dp play/pause disc (hover/pressed color animation + focus ring + 600ms tooltip), next, repeat. Shuffle/repeat use the shared `IconButton(active = …)` so active state is Volt, inactive is secondary; repeat shows `RepeatIcon(one = …)`.
  - Volume: reused `VolumeControl` from `NowPlayingBar.kt` (`internal`, new `fillWidth` flag) wired to the same settings/controller callback as the compact bar.
  - Supporting actions: 44dp icon buttons (Lyrics, Queue, Sleep Timer with active state + dynamic label, Share/Copy link) plus the existing `TrackActionsMenu` (all former items kept: Play next, Add to queue, Add to playlist, New playlist…, Save/Remove, View album, Play artist, Share track, Show lyrics). `TrackActionsMenu` gained optional `iconSize`/`buttonSize` params for 20dp/44dp alignment.
  - Notice banner for share/queue/playlist/sleep results (dismissible, auto-clears) and an active sleep-timer status line with cancel.
  - Sleep timer dialog unchanged in behaviour (15/30/45/60 min, end-of-track, cancel) on the real `SleepTimerController`.
- **Compact bar consistency** (`ui/player/NowPlayingBar.kt`): play/pause gains `AccentHover`/`AccentPressed` and transport buttons gain a pressed surface/tint. Layout and behaviour untouched.
- **Overlay wiring** (`ui/VeluneDesktopApp.kt`): volume callback hoisted and passed to both bar and expanded screen.
- **Tokens**: uses Stage 2 tokens only (`VelunePalette`, `VeluneRadius`, `VeluneSizing`, `VeluneElevation`, `VeluneSpacing`, `VeluneType`). No new dependencies, no new fonts, no engine/queue/lyrics/share changes.

## Verification

| Feature | Result | Evidence |
|---|---|---|
| Play / Pause | Pass (runtime) | Disc toggles glyph and playback: paused state (play glyph, `np-07`), playing state after pause/resume (pause glyph, `np-08`, `np-30`). |
| Previous / Next | Pass (runtime) | Next moved One Name → God Mode Begins (`np-08`); previous/next moved through the queue with metadata, artwork, duration and progress updating (`np-09`, `np-11`). |
| Progress & Seek | Pass (runtime) | Click on the rail at ~50% jumped 0:02 → 1:17; dragging the rail to ~19% moved position to 0:30 while playback continued and the compact bar followed (`seek-02`, `seek-03`). |
| Volume | Pass (runtime) | Dragging the expanded volume slider moved the fill and changed volume (bar + expanded stay in sync; persisted in `settings.json`). |
| Shuffle | Pass (runtime) | Toggles Volt active state on the icon button (`np-11` on, `np-29` off). |
| Repeat | Pass (runtime) | Cycles OFF → ALL → ONE ("1" glyph, accent) → OFF; verified with zoomed crops of the transport row. |
| Save (persist) | Pass (runtime) | Pill flips Save (primary) ↔ Saved (outlined) (`np-31`); saved entry written to `library.json` `savedTracks` (`UhLrKVj2u2s`). |
| Lyrics | Pass (runtime) | Opens the existing Lyrics overlay; `one of wun` shows the existing "No lyrics available" empty state (`np-20`). |
| Queue | Pass (runtime) | Opens the existing Queue overlay showing Now playing / Up next (`np-19`). |
| Sleep Timer | Pass (runtime) | Dialog with real options (`np-16b`); active status line "Sleep timer · 14:59" with cancel X (`np-17`); cancel shows "Sleep timer cancelled." notice (`np-18`). |
| Share | Pass (runtime) | Clipboard = `https://music.youtube.com/watch?v=Yiyk0oL_L9M`; hover tooltip "Copy link" (`np-13-crop`); copied notice banner (`np-12`). |
| Three-dot menu | Pass (runtime) | Opens full menu (`np-14`, `np-24`); "Add to queue" shows notice and adds the track to the queue (`np-25`, visible in `np-19`). |
| Close | Pass (runtime) | X returns to the previous screen without interrupting playback. |

### Window sizes checked at runtime

- Wide: 1920×1080 maximized (`docs/screenshots/v2-now-playing-wide.png`).
- Normal: 1200×800 (`docs/screenshots/v2-now-playing-normal.png`).
- Compact: 900×620 (`docs/screenshots/v2-now-playing-compact.png`) — main transport visible; volume and supporting actions reachable by scrolling (verified).

### Automated

- `gradlew compileKotlin test`: 23 suites / 156 tests / 0 failures / 0 errors / 0 skipped (includes 3 new `NowPlayingLayoutTest` tests for breakpoint, artwork bounds and tight-height flag).

## Known limitations

- At the 900×620 minimum window the compact layout scrolls for volume and supporting actions; there is no visible scrollbar (Compose desktop default). Main transport and play/pause remain visible without scrolling.
- No global skeleton/shimmer loading states (reserved for Stage 5).
- Existing Stage 2 Material3 Slider thumb styling on the volume control is unchanged.
