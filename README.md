<div align="center">

<img src="docs/icon.png" width="110" alt="Velune icon" />

# Velune Desktop

**A native, keyboard-friendly YouTube Music client for Windows — built with Kotlin and Compose Multiplatform.**

[![Release](https://img.shields.io/github/v/release/Pritam-goswami210/Velune-Desktop?style=for-the-badge&label=release&color=9BE564&labelColor=18181B)](https://github.com/Pritam-goswami210/Velune-Desktop/releases)
[![License](https://img.shields.io/github/license/Pritam-goswami210/Velune-Desktop?style=for-the-badge&color=9BE564&labelColor=18181B)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Windows%2010%20%7C%2011-9BE564?style=for-the-badge&labelColor=18181B)](#installation)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.3.10-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white&labelColor=18181B)](#technology-stack)
[![Compose](https://img.shields.io/badge/Compose%20Multiplatform-1.12.0-4285F4?style=for-the-badge&logo=jetbrains&logoColor=white&labelColor=18181B)](#technology-stack)

</div>

---

## Screenshots

| Home — "Listen again" and "Recently played" |
| --- |
| ![Home screen](docs/screenshots/home.png) |

| Search results with the now-playing bar | Expanded Now Playing |
| --- | --- |
| ![Search results and now-playing bar](docs/screenshots/now-playing-bar.png) | ![Expanded Now Playing](docs/screenshots/now-playing.png) |

---

## What is Velune Desktop?

Velune Desktop is the Windows companion of the [Velune](https://github.com/nikhilvishwakarma00/Velune) YouTube Music client. It runs as a standalone JVM desktop application — no browser, no Electron shell — using Compose Multiplatform for the interface and LibVLC (via vlcj) for audio playback.

It talks directly to YouTube Music through the shared `innertube` Kotlin module and keeps your library, playlists, history and settings locally as JSON under `%APPDATA%\Velune`.

---

## Features

| Area | What works today |
| --- | --- |
| **Search** | Live, debounced YouTube Music search (`Ctrl+K` focuses the search bar). Results are playable and can be saved to your library. |
| **Playback** | Audio streaming through vlcj / LibVLC 3.x. Stream URLs are resolved through the InnerTube clients. If LibVLC is missing, playback reports an error state instead of faking it. |
| **Now Playing bar** | Compact bar with artwork, title/artist, shuffle, previous, play/pause, next, repeat (off / all / one), seekable timeline and volume. |
| **Expanded Now Playing** | Large artwork, metadata, save/share, seek bar and transport controls. Opening it never restarts playback. |
| **Home** | Local listening history shelves ("Listen again", "Recently played", "Saved music") plus live YouTube Music shelves ("Made for you", "More like what you listen to", "Artists you may like", "Albums you might enjoy", "Discover something new"). |
| **Library** | Saved tracks with "Play all", remove, and an overview of saved playlists. |
| **Playlists** | Create, delete, play, reorder (move up/down) and remove tracks; fill a playlist from the current queue or saved songs. |
| **History** | Listening history with timestamps, "Play recent", remove entries and clear history. |
| **Stats** | Listening activity for the last 14 days with top tracks and top artists. |
| **Settings** | Optional InnerTube PoTokens (player, GVS, web-client toggle), save/clear tokens, and the on-disk storage folder. |
| **Track actions (expanded player)** | Save/remove, share track, play next and add to queue. |
| **Persistence** | Automatic JSON persistence (`library.json`, `settings.json`) with atomic writes and recovery from corrupt files. |
| **UI** | Dark, responsive layout (sidebar switches to a rail and then collapses as the window narrows), custom Canvas icon set, hover scale on track items, focus rings and accessibility descriptions. |

---

## Technology Stack

| Layer | Technology |
| --- | --- |
| Language | Kotlin 2.3.10 (JVM 21 toolchain) |
| UI | Compose Multiplatform 1.12.0 (Compose Foundation, Material 3, Desktop) |
| Audio engine | vlcj 4.8.0 → LibVLC (VLC 3.x) |
| YouTube Music API | Shared `:innertube` module (Ktor client, kotlinx.serialization, NewPipeExtractor on JitPack) |
| Lyrics | LRCLIB HTTP provider (`lyrics/` package — present, not yet wired to the UI) |
| Persistence | kotlinx.serialization JSON files in the app data directory |
| Build | Gradle 9.3.1 (wrapper included), Compose Desktop packaging (`jpackage` + WiX) |
| Tests | `kotlin("test")` — 134 tests across 18 suites |

---

## Architecture Overview

```
┌──────────────────────────────────────────────────────────────┐
│                      UI (Compose Desktop)                    │
│  VeluneDesktopApp · screens/* · player/NowPlayingBar          │
│  components/* (TrackRow, Icons, IconButton, HoverEffect…)     │
└───────────────▲───────────────────────────┬──────────────────┘
                │ StateFlow / Compose state │ user actions
┌───────────────┴───────────────────────────▼──────────────────┐
│                        Controllers                           │
│  PlaybackCoordinator · QueueManager · HomeFeedController      │
│  SearchController · LyricsController · SleepTimerController   │
└───────────────▲───────────────────────────┬──────────────────┘
                │                           │
┌───────────────┴───────────┐  ┌────────────▼─────────────────┐
│  PlaybackController       │  │  MusicRepository              │
│  (vlcj / LibVLC audio)    │  │  DiscoveryRepository          │
│                           │  │  (InnerTube search + feed)    │
└───────────────────────────┘  └────────────┬─────────────────┘
                                            │
                              ┌─────────────▼─────────────────┐
                              │  :innertube (shared module)   │
                              │  YouTube Music API models     │
                              └───────────────────────────────┘

Storage: VeluneStore (library, playlists, history, stats) + SettingsStore
         → atomic JSON files in %APPDATA%\Velune (overridable via VELUNE_DATA_DIR)
```

- **`PlaybackController`** is the only component that touches LibVLC. It exposes a `StateFlow<PlaybackState>` and a pure state-transition function that is unit tested without native libraries. If LibVLC natives are missing, it degrades to an honest error state instead of faking playback.
- **`PlaybackCoordinator`** resolves a stream for a track through `MusicRepository`, drives the controller, advances the queue on completion, records history and retries expired URLs.
- **`QueueManager`** owns the ordered queue, shuffle order, repeat mode and current index. Every screen reads from this single queue.
- **`VeluneStore` / `SettingsStore`** persist to JSON with atomic writes; recovery paths handle corrupt or unreadable files.

---

## Project Structure

```
Velune-Desktop/
├── build.gradle.kts            # app module: dependencies + Compose packaging config
├── settings.gradle.kts         # build root; includes :innertube
├── gradle.properties
├── gradlew / gradlew.bat       # Gradle 9.3.1 wrapper
├── gradle/
│   ├── libs.versions.toml      # shared version catalog
│   └── wrapper/
├── innertube/                  # shared YouTube Music InnerTube client module
│   └── src/main/kotlin/…
├── docs/
│   ├── icon.png
│   └── screenshots/
├── src/
│   ├── main/
│   │   ├── kotlin/com/nikhil/desktop/
│   │   │   ├── Main.kt                 # window, min size, Ctrl+K focus
│   │   │   ├── discovery/              # HomeFeed + controller
│   │   │   ├── lyrics/                 # LRCLIB provider + controller
│   │   │   ├── model/                  # DesktopTrack
│   │   │   ├── music/                  # MusicRepository, DiscoveryRepository
│   │   │   ├── player/                 # PlaybackController/Coordinator, Queue, Sleep timer
│   │   │   ├── settings/               # SettingsStore (PoTokens, volume)
│   │   │   ├── storage/                # JSON file store, VelunePaths, VeluneStore
│   │   │   └── ui/
│   │   │       ├── VeluneDesktopApp.kt # navigation, overlays, wiring
│   │   │       ├── actions/            # track action menus
│   │   │       ├── components/         # TrackRow, Icons, IconButton, Artwork, …
│   │   │       ├── layout/             # responsive grid
│   │   │       ├── navigation/         # sidebar + destinations
│   │   │       ├── player/             # NowPlayingBar
│   │   │       ├── screens/            # Home, Library, Playlists, History, Stats,
│   │   │       │                       # Settings, Now Playing, Queue, Lyrics
│   │   │       └── theme/              # palette + typography
│   │   └── resources/                  # Manrope + JetBrains Mono fonts, app icon
│   └── test/kotlin/…                   # 134 JVM unit tests
├── LICENSE                     # GPL-3.0
└── README.md
```

---

## Installation

### Download the Windows installer

1. Open the [Releases](https://github.com/Pritam-goswami210/Velune-Desktop/releases) page.
2. Download `Velune-1.0.0.exe`.
3. Run it. The installer lets you pick a destination folder (default: `%LOCALAPPDATA%\Velune`) and creates a Start-menu entry. No administrator rights are required.

### Requirements

- **Windows 10 or 11 (x64)**
- **[VLC media player 3.x](https://www.videolan.org/vlc/)** installed — the app uses the LibVLC native libraries discovered from the system. Without VLC the UI still opens and browses, but playback ends in an error state rather than failing silently.
- An internet connection and access to YouTube Music.

### Where your data lives

Settings, saved tracks, playlists, history and stats are stored in:

```
%APPDATA%\Velune\library.json
%APPDATA%\Velune\settings.json
```

For a portable or isolated run, override the data directory with the `VELUNE_DATA_DIR` environment variable (or the `-Dvelune.data.dir=…` system property).

---

## Build from Source

### Prerequisites

- **JDK 21** (e.g. Eclipse Adoptium Temurin 21)
- **Windows 10/11** for packaging; the app can be developed and tested on other desktop OSes supported by Compose Multiplatform
- No separate Gradle installation is needed — the wrapper is included
- To build the `.exe` installer, the Compose Gradle plugin downloads the WiX toolset automatically

### Development setup

```bash
git clone https://github.com/Pritam-goswami210/Velune-Desktop.git
cd Velune-Desktop

# Optional: point Gradle at JDK 21
set JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot
```

### Run the app

```bash
gradlew.bat run
```

The window opens at 1200×800. `Ctrl+K` focuses the search field.

### Run the tests

```bash
gradlew.bat test
```

### Build the Windows installer

```bash
gradlew.bat packageExe
```

The installer is written to `build\compose\binaries\main\exe\Velune-1.0.0.exe`.

### Build the app image (portable folder)

```bash
gradlew.bat createDistributable
```

The runnable image is written to `build\compose\binaries\main\app\Velune\` (`Velune.exe` + bundled runtime).

### Silent install / uninstall (for testing the installer)

```powershell
# Install quietly to a custom folder
.\release\Velune-1.0.0.exe /quiet INSTALLDIR=D:\temp\Velune

# Uninstall (product code as registered by Windows Installer)
msiexec /x "{PRODUCT-CODE}" /qn
```

---

## Known Limitations

These are honest, current limitations — not hidden behind mock behaviour:

- **Queue and Lyrics screens are not reachable yet.** `QueueScreen`, `LyricsScreen`, `SleepTimerController` and the LRCLIB lyrics provider exist in the codebase, but the "Open queue", "Sleep timer" and "Lyrics" buttons in the expanded player are not wired to them.
- **Some expanded-player menu entries are placeholders.** "Add to playlist" and "Download" are disabled; "New playlist", "View album", "View artist" and "Show lyrics" in the expanded player's menu do not act yet.
- **Downloads / offline mode** are not implemented. Streams are resolved on demand; the "Download" menu item is intentionally disabled.
- **Explore browsing** is a placeholder screen; Home discovery and search are live.
- **Playlists** can be filled from the Playlists screen using "Add queue" or "Add saved"; queue drag-reorder is not implemented (play-next, remove and clear exist in the queue logic but are not exposed in the UI yet).
- **Stream resolution** depends on YouTube Music's evolving InnerTube clients. Optional PoTokens can be configured in Settings for web clients; without them the app falls back to clients that return direct audio URLs, which may change over time.
- **Expanded Now Playing is not scrollable** and can clip its outer transport row on short windows; the default 1200×800 window and maximized windows show it fully.
- **Media keys / media-session integration** is not implemented.
- **Playback position** is not restored across restarts.
- The build targets **Windows** first; other desktop targets have not been packaged or tested.

---

## Roadmap

- [ ] Wire the expanded player's Queue and Lyrics buttons to the existing Queue and Lyrics screens
- [ ] Wire the sleep timer controls to the existing `SleepTimerController`
- [ ] Add-to-playlist picker and new-playlist creation in the track action menu
- [ ] Expose queue play-next / remove / clear actions in the UI
- [ ] Drag-to-reorder queue
- [ ] Auto-scroll synced lyrics
- [ ] Windows media-key and media-session integration
- [ ] Download/offline caching where permitted
- [ ] Explore browsing feed
- [ ] Remember playback position across restarts

---

## Contributing

Contributions are welcome.

1. Open an issue first for larger changes so the approach can be discussed.
2. Fork the repository and create a topic branch.
3. Keep changes focused; add or update unit tests for behaviour changes.
4. Run `gradlew.bat test` and make sure everything passes.
5. Open a pull request describing what changed and how it was verified.

Please follow the [Code of Conduct](https://github.com/nikhilvishwakarma00/Velune/blob/main/CODE_OF_CONDUCT.md) of the upstream Velune project.

---

## License

Velune Desktop is licensed under the **GNU General Public License v3.0** (`GPL-3.0`). See [LICENSE](LICENSE) for the full text.

This desktop port builds on the [Velune](https://github.com/nikhilvishwakarma00/Velune) Android project and its InnerTube/lyrics modules by Nikhil Vishwakarma and the Velune contributors. Velune itself credits and derives from InnerTune, Metrolist, ArchiveTune, SimpMusic, BetterLyrics and Kizzy.

Velune Desktop is an independent client and is not affiliated with, endorsed by, or sponsored by YouTube or Google. Please support artists through official platforms.

---

<div align="center">

**Velune Desktop v1.0.0** · Built with Kotlin and Compose Multiplatform

</div>
