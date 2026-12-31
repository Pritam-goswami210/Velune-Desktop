# Velunu Desktop V2

Velunu Desktop V2 is a major improvement over the previous version, which had substantial UI and UX shortcomings. V2 delivers a complete visual and interaction redesign built on Compose Multiplatform for Windows, with a consistent design system, richer music discovery, deeper library organization, and more reliable playback.

## Interface and user experience

- **Redesigned Home and discovery** — a refreshed home feed with discovery cards and personalized content surfaces.
- **Improved Now Playing experience** — a dedicated, focused now-playing screen with clearer track information and playback controls.
- **Refined Library and Playlists** — reorganized library navigation with clearer separation between saved content and playlists.
- **Consistent dark charcoal and Volt lime design system** — a unified color palette, typography, and component styling across the entire application.
- **Improved responsive layouts** — layouts that adapt gracefully to different window sizes.
- **More consistent loading, empty, and error states** — predictable feedback throughout the app when content is loading, missing, or fails to load.
- **Better interaction feedback and navigation** — clearer visual responses to taps, hovers, and transitions between screens.

## Music discovery

- **Improved Search and filters** — a more capable search experience with refined result filtering.
- **Search pagination and load-more** — search results load incrementally with pagination and load-more support.
- **Explore refinement** — an improved explore/browse surface for discovering new music.
- **Album detail screens** — dedicated pages for browsing album tracks and metadata.
- **Artist detail screens** — dedicated pages for exploring artist discographies and related content.
- **Navigation between tracks, albums, and artists** — seamless cross-linking between related content throughout the app.

## Library and organisation

- **Saved tracks** — bookmark individual tracks to your library.
- **Saved albums** — save albums to your collection.
- **Followed artists** — follow artists to keep track of their releases.
- **Persistent playlists** — create and manage playlists that persist across sessions.
- **Queue integration** — a playback queue that integrates with the library and now-playing experience.
- **Improved collection management** — better tools for organizing and browsing your saved content.

## Playback and usability

- **Shuffle and repeat** — shuffle playback and repeat modes for flexible listening.
- **Lyrics integration** — display synchronized lyrics alongside playback.
- **Sleep timer** — automatically stop playback after a configurable duration.
- **Track actions and sharing** — context actions for individual tracks, including sharing support.
- **Improved failure handling and notifications** — clearer error messages and user-facing notifications when playback or network operations fail.

## Technical improvements

- Built on Compose Multiplatform 1.12.0 with Kotlin/JVM 21.
- Bundled Java runtime — the Windows installer includes the JRE, so no separate Java installation is required.
- VLC/LibVLC (vlcj 4.8.0) audio engine for media playback.
- Automated test suite passes with `gradlew.bat clean compileKotlin test`.
- Persistent local storage for library, playlists, and settings via JSON-backed stores.
- Refactored playback controller, queue manager, and sleep timer for improved reliability.
- Release-tagged source archives are automatically provided by GitHub for the `v2.0.0` tag.

## Known limitations

- **YouTube Music provider restrictions**: The app relies on YouTube Music as its music source. Anonymous-session authentication, rate-limiting, and PoToken (player token) restrictions may apply depending on session state and usage patterns. These restrictions are enforced by the provider and are not under the app's control.
- Not every user will experience these restrictions; behavior depends on individual session and network conditions.
- **No offline functionality is promised or implemented** — playback requires network access to the music provider.
- Previous development testing encountered YouTube Music authentication and PoToken limitations; honest error reporting is preserved in the app.

## Installation

Download the `Velune-2.0.0.exe` installer (recommended) or `Velune-2.0.0.msi` from the release assets below. The installer bundles the Java runtime — no separate Java installation is required.
