package com.nikhil.desktop.discovery

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Loads the personalized Home feed in the background. Only the newest request wins
 * (generation counter); re-requests for the same taste fingerprint are skipped so a
 * screen re-entry does not re-download recommendations. [retry] forces a reload.
 */
class HomeFeedController(
    private val scope: CoroutineScope,
    private val source: FeedSource,
    private val debounceMs: Long = 300L,
) {
    private val _feed = MutableStateFlow(HomeFeed())
    val feed: StateFlow<HomeFeed> = _feed.asStateFlow()

    private var job: Job? = null
    private var generation = 0L
    private var lastKey: String? = null

    fun refresh(profile: TasteProfile, force: Boolean = false) {
        val key = profile.fingerprint()
        if (!force && key == lastKey && _feed.value.error == null && !_feed.value.isLoading) return
        lastKey = key
        val requestGen = ++generation
        job?.cancel()
        _feed.update { it.copy(isLoading = true, error = null) }
        job = scope.launch {
            try {
                if (debounceMs > 0) delay(debounceMs)
                val loaded = buildHomeFeed(profile, source, fresh = profile.isFresh)
                if (requestGen != generation) return@launch
                _feed.value = loaded
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (requestGen != generation) return@launch
                _feed.value = HomeFeed(error = e.message ?: "Could not load recommendations")
            }
        }
    }

    fun retry(profile: TasteProfile) = refresh(profile, force = true)
}
