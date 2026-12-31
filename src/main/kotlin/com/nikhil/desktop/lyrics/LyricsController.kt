package com.nikhil.desktop.lyrics

import com.nikhil.desktop.model.DesktopTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Controller for desktop lyrics requests.
 * Owns the current request state and forwards results from the repository.
 * Every state carries the exact track identity; a monotonically increasing generation and the
 * identity check both guard against obsolete responses overwriting newer lyrics.
 */
class LyricsController(
    private val scope: CoroutineScope,
    private val repository: LyricsRepository,
) {
    private val _state: MutableStateFlow<LyricsUi> = MutableStateFlow(LyricsUi.Idle)
    val state: StateFlow<LyricsUi> = _state.asStateFlow()

    private var currentTrackKey: String? = null
    private var requestGeneration: Long = 0L
    private var requestJob: Job? = null
    private val noticeFlow = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = noticeFlow.asStateFlow()

    internal fun request(track: DesktopTrack): LyricsUi {
        val key = lyricsTrackKey(track)
        val existing = _state.value
        if (currentTrackKey == key) {
            // Recomposition/reopen for the same recording must not trigger another network request.
            if (existing is LyricsUi.Available && existing.trackKey == key) return existing
            if (existing is LyricsUi.Pending && existing.trackKey == key && requestJob?.isActive == true) return existing
        }
        currentTrackKey = key
        val generation = ++requestGeneration
        requestJob?.cancel()
        if (!scope.isActive) {
            noticeFlow.value = "lyrics scope is inactive"
            val error = LyricsUi.Error(key, "lyrics scope is inactive")
            _state.value = error
            return error
        }
        val pending = LyricsUi.Pending(key)
        _state.value = pending
        requestJob = scope.launch {
            val result = try {
                repository.lyricsFor(track)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (generation == requestGeneration && currentTrackKey == key) {
                    _state.value = LyricsUi.Error(key, e.message ?: "Couldn't load lyrics.")
                }
                return@launch
            }
            // Ignore responses for any superseded request or a track that is no longer current.
            if (generation != requestGeneration || currentTrackKey != key) return@launch
            _state.value = when {
                result != null && result.plain.isNotBlank() -> LyricsUi.Available(key, result)
                else -> LyricsUi.NotFound(key)
            }
        }
        return pending
    }

    /** Cancels any in-flight lyrics request (call from the owner's lifecycle on close). */
    fun cancel() {
        requestGeneration++
        requestJob?.cancel()
        requestJob = null
    }

    /** Cancels and returns to the empty state (e.g. when nothing is playing). */
    fun clear() {
        cancel()
        currentTrackKey = null
        _state.value = LyricsUi.Idle
    }

    fun latest(): LyricsUi = _state.value
    fun songTitle(): String? = currentTrackKey
    fun isReady(): Boolean = _state.value is LyricsUi.Available
}
