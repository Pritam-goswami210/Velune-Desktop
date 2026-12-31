package com.nikhil.desktop.github

import com.nikhil.desktop.BuildInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Service for fetching GitHub releases and selecting the latest stable release.
 */
class GitHubReleaseService(
    private val api: GitHubApiClient,
    private val cache: GitHubCache,
    private val scope: CoroutineScope,
    private val owner: String = BuildInfo.githubOwner,
    private val repo: String = BuildInfo.githubRepo,
) {
    private val _state = MutableStateFlow<ReleaseState>(ReleaseState.Idle)
    val state: StateFlow<ReleaseState> = _state.asStateFlow()

    val currentReleases: List<GitHubRelease>
        get() = when (val s = _state.value) {
            is ReleaseState.Loaded -> s.releases
            is ReleaseState.Cached -> s.releases
            else -> emptyList()
        }

    val lastFetchError: String?
        get() = when (val s = _state.value) {
            is ReleaseState.Error -> s.reason
            is ReleaseState.Cached -> s.reason
            else -> null
        }

    val lastFetchedAt: Long?
        get() = when (val s = _state.value) {
            is ReleaseState.Loaded -> s.fetchedAt
            is ReleaseState.Cached -> s.fetchedAt
            else -> null
        }

    sealed class ReleaseState {
        object Idle : ReleaseState()
        object Loading : ReleaseState()
        data class Loaded(val releases: List<GitHubRelease>, val fetchedAt: Long) : ReleaseState()
        /** Served from cache when offline or fetch failed but cache exists. */
        data class Cached(
            val releases: List<GitHubRelease>,
            val fetchedAt: Long,
            val reason: String,
        ) : ReleaseState()
        data class Error(val reason: String) : ReleaseState()
    }

    /** Fetch all releases from GitHub. Falls back to cache. */
    suspend fun fetchReleases(): ReleaseState {
        _state.value = ReleaseState.Loading
        val result = api.getReleases(owner, repo)
        return if (result.isSuccess) {
            val releases = result.getOrThrow()
            val loaded = ReleaseState.Loaded(releases, System.currentTimeMillis())
            _state.value = loaded
            cache.setReleases(releases)
            loaded
        } else {
            val reason = friendlyGitHubError(result.exceptionOrNull(), "No releases found for this repository.")
            val cached = cache.cachedReleases
            val state = if (cached.isNotEmpty()) {
                ReleaseState.Cached(cached, cache.data.value.releasesFetchedAt, reason)
            } else {
                ReleaseState.Error(reason)
            }
            _state.value = state
            state
        }
    }

    /** The latest stable (non-prerelease, non-draft) release. */
    val latestStableRelease: GitHubRelease?
        get() = currentReleases
            .filterNot { it.draft || it.prerelease }
            .maxWithOrNull(releaseVersionComparator())

    /** The latest release overall (including prereleases, excluding drafts). */
    val latestRelease: GitHubRelease?
        get() = currentReleases
            .filterNot { it.draft }
            .maxWithOrNull(releaseVersionComparator())

    /** All stable releases sorted newest first. */
    val stableReleases: List<GitHubRelease>
        get() = currentReleases
            .filterNot { it.draft || it.prerelease }
            .sortedWith(releaseVersionComparator().reversed())

    /** All releases (including prereleases, excluding drafts) sorted newest first. */
    val allReleases: List<GitHubRelease>
        get() = currentReleases
            .filterNot { it.draft }
            .sortedWith(releaseVersionComparator().reversed())

    private fun releaseVersionComparator(): Comparator<GitHubRelease> = Comparator { a, b ->
        GitHubVersion.compare(parseVersionOrZero(a.tagName), parseVersionOrZero(b.tagName))
    }

    private fun parseVersionOrZero(tag: String): GitHubVersion.ParsedVersion =
        GitHubVersion.parse(tag) ?: GitHubVersion.ParsedVersion(0, 0, 0)

    fun refresh() {
        scope.launch {
            try {
                fetchReleases()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                /* state already set to Error */
            }
        }
    }

    /** Open a release on GitHub in the system browser. Returns null on success, error message on failure. */
    fun openRelease(release: GitHubRelease): String? {
        val url = release.htmlUrl?.takeIf { isSafeBrowserUrl(it) }
            ?: "https://github.com/$owner/$repo/releases/tag/${encodePathSegment(release.tagName)}"
        return openUrlInBrowser(url)
    }
}
