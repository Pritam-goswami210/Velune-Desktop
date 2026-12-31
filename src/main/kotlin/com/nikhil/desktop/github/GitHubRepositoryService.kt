package com.nikhil.desktop.github

import com.nikhil.desktop.BuildInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Service for fetching and caching repository metadata.
 *
 * Public repository reads require no authentication. Results are cached to disk
 * and served stale when offline.
 */
class GitHubRepositoryService(
    private val api: GitHubApiClient,
    private val cache: GitHubCache,
    private val scope: CoroutineScope,
    private val owner: String = BuildInfo.githubOwner,
    private val repo: String = BuildInfo.githubRepo,
) {
    private val _state = MutableStateFlow<RepoState>(RepoState.Idle)
    val state: StateFlow<RepoState> = _state.asStateFlow()

    /** Last fetch result (may be stale if offline). */
    val currentRepository: GitHubRepository?
        get() = when (val s = _state.value) {
            is RepoState.Loaded -> s.repository
            is RepoState.Cached -> s.repository
            else -> null
        }

    val lastFetchError: String?
        get() = when (val s = _state.value) {
            is RepoState.Error -> s.reason
            else -> null
        }

    val lastFetchedAt: Long?
        get() = when (val s = _state.value) {
            is RepoState.Loaded -> s.fetchedAt
            is RepoState.Cached -> s.fetchedAt
            else -> null
        }

    sealed class RepoState {
        object Idle : RepoState()
        object Loading : RepoState()
        data class Loaded(val repository: GitHubRepository, val fetchedAt: Long) : RepoState()
        /** Served from cache when offline or fetch failed but cache exists. */
        data class Cached(val repository: GitHubRepository, val fetchedAt: Long) : RepoState()
        data class Error(val reason: String) : RepoState()
    }

    /**
     * Fetch repository metadata from GitHub. Falls back to cache if available.
     * Updates the in-memory state and disk cache.
     */
    suspend fun fetchRepository(): RepoState {
        _state.value = RepoState.Loading
        val result = api.getRepository(owner, repo)
        return if (result.isSuccess) {
            val repoData = result.getOrThrow()
            if (!repoData.hasData) {
                val reason = "GitHub returned incomplete repository information."
                val cached = cache.cachedRepository
                if (cached != null) {
                    RepoState.Cached(cached, cache.data.value.repositoryFetchedAt).also { _state.value = it }
                } else {
                    RepoState.Error(reason).also { _state.value = it }
                }
            } else {
                val loaded = RepoState.Loaded(repoData, System.currentTimeMillis())
                _state.value = loaded
                cache.setRepository(repoData)
                loaded
            }
        } else {
            val cached = cache.cachedRepository
            if (cached != null) {
                val cachedState = RepoState.Cached(
                    cached,
                    cache.data.value.repositoryFetchedAt,
                )
                _state.value = cachedState
                cachedState
            } else {
                val reason = friendlyGitHubError(result.exceptionOrNull(), "Repository not found on GitHub.")
                _state.value = RepoState.Error(reason)
                RepoState.Error(reason)
            }
        }
    }

    /** Refresh asynchronously without blocking (fire-and-forget). */
    fun refresh() {
        scope.launch {
            try {
                fetchRepository()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                /* state already set to Error */
            }
        }
    }

    /** Open the repository page in the system browser. */
    fun openRepository(): String? {
        val url = currentRepository?.htmlUrl?.takeIf { isSafeBrowserUrl(it) }
            ?: "https://github.com/$owner/$repo"
        return openUrlInBrowser(url)
    }

    /** Open the source code (repository) page. */
    fun openSourceCode(): String? = openRepository()
}
