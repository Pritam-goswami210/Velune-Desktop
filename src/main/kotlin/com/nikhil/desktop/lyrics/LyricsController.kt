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
 */
class LyricsController(
    private val scope: CoroutineScope,
    private val repository: LyricsRepository,
) {
    private val _state: MutableStateFlow<LyricsUi> = MutableStateFlow(LyricsUi.Idle)
    val state: StateFlow<LyricsUi> = _state.asStateFlow()

    private var currentTrackId: String? = null
    private var requestJob: Job? = null
    private val noticeFlow = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = noticeFlow.asStateFlow()

    internal fun request(track: DesktopTrack): LyricsUi {
        currentTrackId = track.id
        requestJob?.cancel()
        if (!scope.isActive) {
            noticeFlow.value = "lyrics scope is inactive"
            return LyricsUi.Error("lyrics scope is inactive")
        }
        _state.value = LyricsUi.Pending
        requestJob = scope.launch {
            val result = try {
                repository.lyricsFor(track)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Ignore failures for an outdated track (a newer request superseded this one).
                if (currentTrackId == track.id) {
                    _state.value = LyricsUi.Error(e.message ?: "Couldn't load lyrics.")
                }
                return@launch
            }
            // Ignore results for an outdated track (a newer request superseded this one).
            if (currentTrackId != track.id) return@launch
            if (result != null && result.plain.isNotBlank()) {
                _state.value = LyricsUi.Available(result)
            } else {
                _state.value = LyricsUi.Idle
            }
        }
        return LyricsUi.Pending
    }

    /** Cancels any in-flight lyrics request (call from the owner's lifecycle on close). */
    fun cancel() {
        requestJob?.cancel()
        requestJob = null
    }

    /** Cancels and returns to the empty state (e.g. when nothing is playing). */
    fun clear() {
        cancel()
        currentTrackId = null
        _state.value = LyricsUi.Idle
    }

    fun latest(): LyricsUi = _state.value
    fun songTitle(): String? = currentTrackId
    fun isReady(): Boolean = _state.value is LyricsUi.Available
}
