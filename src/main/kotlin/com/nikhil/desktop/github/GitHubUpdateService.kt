package com.nikhil.desktop.github

import com.nikhil.desktop.BuildInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Application update checker.
 *
 * Compares the installed BuildInfo.version against the latest stable GitHub
 * release using semantic version comparison. Returns one of the
 * [UpdateState] states so the UI can render the appropriate message.
 *
 * No updates are downloaded or installed silently: the user always chooses.
 */
class GitHubUpdateService(
    private val releaseService: GitHubReleaseService,
    private val scope: CoroutineScope,
    private val currentVersion: String = BuildInfo.version,
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    sealed class UpdateState {
        object Idle : UpdateState()
        object Checking : UpdateState()
        data class UpToDate(val currentVersion: String, val latestVersion: String) : UpdateState()
        data class UpdateAvailable(
            val currentVersion: String,
            val latestVersion: String,
            val release: GitHubRelease,
        ) : UpdateState()
        data class Unavailable(val reason: String) : UpdateState()
    }

    /**
     * Check for updates against the live GitHub releases list. A failed fetch
     * (offline, rate limit, server error) is reported as [UpdateState.Unavailable]
     * rather than silently comparing against stale cached data.
     */
    suspend fun checkForUpdates(): UpdateState {
        _state.value = UpdateState.Checking
        return try {
            val fetchState = releaseService.fetchReleases()
            val result = when (fetchState) {
                is GitHubReleaseService.ReleaseState.Error ->
                    UpdateState.Unavailable(fetchState.reason)
                is GitHubReleaseService.ReleaseState.Cached ->
                    UpdateState.Unavailable(fetchState.reason)
                else -> compareWithLatestStable()
            }
            _state.value = result
            result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val reason = "Update check failed: ${e.message ?: e::class.simpleName}"
            _state.value = UpdateState.Unavailable(reason)
            UpdateState.Unavailable(reason)
        }
    }

    private fun compareWithLatestStable(): UpdateState {
        val latest = releaseService.latestStableRelease
            ?: return UpdateState.Unavailable("No stable releases found on GitHub.")
        val latestParsed = GitHubVersion.parse(latest.tagName)
            ?: return UpdateState.Unavailable("Unable to parse the latest release version.")
        val currentParsed = GitHubVersion.parse(currentVersion)
            ?: return UpdateState.Unavailable("Unable to parse the installed version.")
        return if (GitHubVersion.isGreaterThan(latestParsed, currentParsed)) {
            UpdateState.UpdateAvailable(currentVersion, latestParsed.toVersionString(), latest)
        } else {
            UpdateState.UpToDate(currentVersion, latestParsed.toVersionString())
        }
    }

    /** Refresh asynchronously (fire-and-forget). */
    fun refresh() {
        scope.launch {
            try {
                checkForUpdates()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                /* state already set */
            }
        }
    }

    /** The current result if already checked. */
    val currentResult: UpdateState
        get() = _state.value
}
