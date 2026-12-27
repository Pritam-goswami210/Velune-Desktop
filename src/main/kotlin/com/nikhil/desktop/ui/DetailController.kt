package com.nikhil.desktop.ui

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** UI state for a single provider detail page (album or artist). */
data class DetailUiState<T>(
    val key: String? = null,
    val data: T? = null,
    val loading: Boolean = false,
    val error: String? = null,
)

/**
 * Latest-wins detail loader: loading another key cancels the in-flight request, and a late
 * response from an older request never overwrites the newer page. Null means "provider
 * could not load this page" (distinct from a loaded page with no tracks/sections).
 */
class DetailController<T>(
    private val scope: CoroutineScope,
    private val fetcher: suspend (String) -> T?,
) {
    private val _state = MutableStateFlow(DetailUiState<T>())
    val state: StateFlow<DetailUiState<T>> = _state.asStateFlow()

    private var job: Job? = null
    private var generation = 0L

    fun load(key: String) {
        val requestGen = ++generation
        job?.cancel()
        _state.value = DetailUiState(key = key, loading = true)
        job = scope.launch {
            var loaded: T? = null
            var failure: String? = null
            try {
                loaded = fetcher(key)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = e.message ?: "Couldn't load from YouTube Music."
            }
            if (requestGen != generation) return@launch
            val value = loaded
            _state.value = when {
                failure != null -> DetailUiState(key = key, error = failure)
                value == null -> DetailUiState(key = key, error = "YouTube Music didn't return this page.")
                else -> DetailUiState(key = key, data = value)
            }
        }
    }

    fun retry() {
        val current = _state.value
        current.key?.takeIf { !current.loading }?.let(::load)
    }

    fun clear() {
        generation++
        job?.cancel()
        job = null
        _state.value = DetailUiState()
    }
}
