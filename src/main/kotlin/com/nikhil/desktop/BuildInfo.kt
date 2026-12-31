package com.nikhil.desktop

/**
 * Build-time information for Velunu Desktop.
 *
 * The [version] must be kept in sync with `build.gradle.kts` (`version` and
 * `packageVersion`). There is no auto-generated BuildConfig in Compose Desktop,
 * so this is the single source of truth read by the update checker.
 */
object BuildInfo {
    /** Current application version, e.g. "2.0.0". */
    const val version = "2.1.0"

    /** Human-readable display version shown in the UI. */
    const val displayVersion = "v2.1.0"

    /** The official GitHub repository (owner/name). */
    const val githubOwner = "Pritam-goswami210"
    const val githubRepo = "Velune-Desktop"

    /** Full GitHub repository URL. */
    const val githubUrl = "https://github.com/Pritam-goswami210/Velune-Desktop"

    /** GitHub API base URL. */
    const val githubApiUrl = "https://api.github.com"
}
