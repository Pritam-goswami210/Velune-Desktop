# Velune Desktop v2.1.0

**Release date:** 2026-12-31

This release updates the GitHub Hub experience and hardens every network-facing path in the desktop app. It is a recommended update for all v2.0.0 users.

## What's new

- **GitHub Hub loads automatically** when opened and shows clear error and offline-cache states instead of silent failures.
- **Verified in-app release downloads**: release assets are saved to your Velune data folder (`%APPDATA%\Velune\updates`), show progress, can be cancelled, and are checked against the published `SHA256SUMS.txt` before completion. Partial downloads are removed on failure or cancellation. The installer is never launched automatically.
- **Bug report and feature request forms** build a prefilled GitHub issue URL that you review and submit in your own browser. No logs, files or credentials are attached.
- **Safer release notes rendering** with bounded input, safe HTTPS links, and graceful handling of malformed Markdown.
- **Lyrics and artwork resilience**: bounded lyric responses, restricted artwork/image dimensions, and overflow-safe LRC timestamp handling.

## Security hardening

- HTTPS-only API calls to `api.github.com` with redirects disabled, bounded response bodies, enforced timeouts, and proper coroutine cancellation.
- HTTP status codes (including rate limits 403/429 and server errors) now map to clear messages; raw response bodies are no longer embedded in UI errors.
- Browser links, release downloads and artwork fetches are restricted to HTTPS and allowlisted hosts; unsafe schemes, credentials and local addresses are refused.
- Stream probing requires HTTPS with manually validated redirects; video IDs are passed as encoded query parameters.
- No GitHub token is ever requested, read or stored; GitHub Hub uses only the unauthenticated public API.

## Installation and verification

1. Download `Velune-2.1.0.exe` and `SHA256SUMS.txt` from this release.
2. Verify the installer hash:
   ```powershell
   Get-FileHash .\Velune-2.1.0.exe -Algorithm SHA256
   ```
   Expected SHA-256: `27c87e576fa75b13db794fc43da17587cf7e3790e61d5f0ada7cbd28f0b99633`
3. Run the installer. No administrator rights are required.

## Known limitations

- **The Windows installer is not code-signed.** Windows SmartScreen may display an "unknown publisher" warning. Verify the SHA-256 checksum above before proceeding.
- GitHub's unauthenticated API is rate-limited (60 requests/hour per IP); when limited, cached data is shown where available.
- Release downloads are verified only when the release publishes `SHA256SUMS.txt`; otherwise the UI states that no checksum was available.
- Playback requires VLC 3.x (LibVLC) installed on the system.
- The app does not auto-install updates; you run the downloaded installer yourself.

## Verification

- `gradlew.bat clean test`: 284 tests across 41 suites, 0 failures.
- `gradlew.bat packageReleaseExe`: produced `Velune-2.1.0.exe` (80,309,248 bytes).
- `gradlew.bat createReleaseDistributable`: launch smoke check passed on Windows.
