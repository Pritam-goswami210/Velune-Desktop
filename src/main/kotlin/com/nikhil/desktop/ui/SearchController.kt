package com.nikhil.desktop.ui

import com.nikhil.desktop.music.MusicSearchResults
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** UI state for live search. A blank query means "not searching" (Home is shown). */
data class SearchUiState(
    val query: String = "",
    val submittedQuery: String? = null,
    val results: MusicSearchResults? = null,
    val isSearching: Boolean = false,
    val error: String? = null,
    val isLoadingMore: Boolean = false,
    val loadMoreError: String? = null,
)

/** Debounced, latest-wins search: stale responses never overwrite newer queries. */
class SearchController(
    private val scope: CoroutineScope,
    private val search: suspend (String) -> MusicSearchResults,
    private val debounceMs: Long = 300L,
    private val loadMore: suspend (String) -> MusicSearchResults = { MusicSearchResults() },
) {
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private var searchJob: Job? = null
    private var loadMoreJob: Job? = null
    private var generation = 0L
    private var scheduledQuery: String? = null
    private var pendingDebounce = false

    fun onQueryChange(raw: String) {
        if (raw == _state.value.query) return
        _state.update { it.copy(query = raw, error = null) }
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            reset()
            return
        }
        if (trimmed == scheduledQuery) return
        schedule(trimmed, debounceMs)
    }

    /** Enter: runs immediately, flushing a pending debounce for the same query. */
    fun submitNow() {
        val trimmed = _state.value.query.trim()
        if (trimmed.isEmpty()) {
            reset()
            return
        }
        if (trimmed == scheduledQuery) {
            if (_state.value.isSearching && !pendingDebounce) return
            if (!_state.value.isSearching && _state.value.submittedQuery == trimmed && _state.value.error == null) return
        }
        schedule(trimmed, 0L)
    }

    fun retry() = submitNow()

    /** Appends the next provider page of songs; ignored when nothing more to load or a request is active. */
    fun loadMore() {
        val current = _state.value
        val continuation = current.results?.continuation?.takeIf { it.isNotBlank() } ?: return
        if (current.isSearching || current.isLoadingMore) return
        val requestGen = generation
        loadMoreJob?.cancel()
        _state.update { it.copy(isLoadingMore = true, loadMoreError = null) }
        loadMoreJob = scope.launch {
            try {
                val more = loadMore(continuation)
                if (requestGen != generation) return@launch
                _state.update { state ->
                    val base = state.results ?: return@update state
                    state.copy(
                        results = mergeSearchResults(base, more),
                        isLoadingMore = false,
                        loadMoreError = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (requestGen != generation) return@launch
                _state.update {
                    it.copy(isLoadingMore = false, loadMoreError = e.message ?: "Couldn't load more results")
                }
            }
        }
    }

    /** Clears the query and cancels any in-flight/debounced request. */
    fun clear() {
        scheduledQuery = null
        _state.value = SearchUiState()
        reset()
    }

    private fun reset() {
        generation++
        searchJob?.cancel()
        searchJob = null
        loadMoreJob?.cancel()
        loadMoreJob = null
        scheduledQuery = null
        pendingDebounce = false
        _state.update {
            if (it.query.isBlank()) it.copy(
                submittedQuery = null,
                results = null,
                isSearching = false,
                error = null,
                isLoadingMore = false,
                loadMoreError = null,
            ) else it.copy(isSearching = false, isLoadingMore = false, loadMoreError = null)
        }
    }

    private fun schedule(trimmed: String, delayMs: Long) {
        scheduledQuery = trimmed
        val requestGen = ++generation
        searchJob?.cancel()
        loadMoreJob?.cancel()
        loadMoreJob = null
        pendingDebounce = delayMs > 0
        _state.update { it.copy(isSearching = true, error = null, isLoadingMore = false, loadMoreError = null) }
        searchJob = scope.launch {
            if (delayMs > 0) delay(delayMs)
            if (requestGen != generation) return@launch
            pendingDebounce = false
            try {
                val result = search(trimmed)
                if (requestGen != generation) return@launch
                _state.update {
                    it.copy(
                        submittedQuery = trimmed,
                        results = result,
                        isSearching = false,
                        error = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (requestGen != generation) return@launch
                _state.update {
                    it.copy(
                        submittedQuery = null,
                        results = null,
                        isSearching = false,
                        error = e.message ?: "Search failed",
                    )
                }
            }
        }
    }
}

/** Appends a continuation page to existing results, dropping duplicates; never mutates inputs. */
internal fun mergeSearchResults(base: MusicSearchResults, more: MusicSearchResults): MusicSearchResults =
    base.copy(
        tracks = (base.tracks + more.tracks).distinctBy { it.id },
        albums = (base.albums + more.albums).distinctBy { it.browseId },
        artists = (base.artists + more.artists).distinctBy { it.id ?: it.name.lowercase() },
        playlists = (base.playlists + more.playlists).distinctBy { it.id },
        continuation = more.continuation,
    )
