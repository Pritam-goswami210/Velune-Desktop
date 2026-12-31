package com.nikhil.desktop.github

import com.nikhil.desktop.storage.JsonFileStore
import com.nikhil.desktop.storage.VelunePaths
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import java.nio.file.Path

/**
 * Persistent cache for GitHub API responses.
 *
 * Stores the last successfully fetched repository metadata and releases
 * so they can be shown offline with a "last updated" timestamp.
 */
@Serializable
data class GitHubCacheData(
    val repository: GitHubRepository? = null,
    val repositoryFetchedAt: Long = 0L,
    val releases: List<GitHubRelease> = emptyList(),
    val releasesFetchedAt: Long = 0L,
)

/**
 * Cache backed by JsonFileStore. Keeps an in-memory StateFlow for UI
 * observation and writes to disk on every update.
 */
class GitHubCache(
    private val fileStore: JsonFileStore<GitHubCacheData>,
) {
    private val _data = MutableStateFlow(fileStore.load())
    val data: StateFlow<GitHubCacheData> = _data.asStateFlow()

    val cachedRepository: GitHubRepository? get() = _data.value.repository
    val cachedReleases: List<GitHubRelease> get() = _data.value.releases

    fun setRepository(repo: GitHubRepository) {
        val next = _data.value.copy(repository = repo, repositoryFetchedAt = System.currentTimeMillis())
        _data.value = next
        fileStore.save(next)
    }

    fun setReleases(releases: List<GitHubRelease>) {
        val next = _data.value.copy(releases = releases, releasesFetchedAt = System.currentTimeMillis())
        _data.value = next
        fileStore.save(next)
    }

    fun clear() {
        _data.value = GitHubCacheData()
        fileStore.save(GitHubCacheData())
    }

    companion object {
        fun open(dir: Path = VelunePaths.dataDir()): GitHubCache {
            val file = dir.resolve("github-cache.json")
            val store = JsonFileStore(file, GitHubCacheData.serializer(), { GitHubCacheData() })
            return GitHubCache(store)
        }
    }
}
