package com.nikhil.desktop.player

import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.music.MusicRepository
import com.nikhil.desktop.storage.VeluneStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Orchestrates stream resolution, queue advancement, playback history and one-shot
 * retry after a playback error (expired URL -> force-refresh resolution).
 *
 * All public methods are safe to call from the UI thread; asynchronous work runs in
 * [scope]. Only the most recent play request wins (generation counter).
 */
class PlaybackCoordinator(
    private val repository: MusicRepository,
    private val queue: QueueManager,
    private val store: VeluneStore,
    private val controllerProvider: () -> PlaybackController?,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
    private val onError: (String?) -> Unit = { _ -> },
    private val sleepTimerGate: SleepTimerGate? = null,
) {
    private var playJob: Job? = null
    private var generation = 0L
    private var historyEntryId: Long? = null
    private var historyStartedAt: Long = 0L
    private var retriedTrackId: String? = null

    /**
     * Starts playing [track] in the context of [context] (sets the queue to it).
     * Clicking the currently playing/paused track toggles pause/resume instead of restarting;
     * loading is ignored and an errored track is retried.
     */
    fun playTrack(track: DesktopTrack, context: List<DesktopTrack> = listOf(track)) {
        val controller = controllerProvider()
        when (
            playActionFor(
                trackId = track.id,
                queueCurrentId = queue.currentTrack?.id,
                controllerTrackId = controller?.currentTrack?.value?.id,
                state = controller?.state?.value ?: PlaybackState.Idle,
            )
        ) {
            PlayAction.TOGGLE -> {
                togglePlayPause()
                return
            }
            PlayAction.IGNORE -> return
            PlayAction.RESTART -> {
                playCurrent()
                return
            }
            PlayAction.START -> Unit
        }
        val list = if (context.any { it.id == track.id }) context else listOf(track)
        val index = list.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        queue.setQueue(list, index)
        playCurrent()
    }

    /** Plays the queue entry at [index] (playlist track row, history row, etc.). */
    fun playAt(index: Int) {
        queue.moveTo(index)
        playCurrent()
    }

    /** Plays the current queue entry (restarting it after stop/finish). */
    fun playCurrent() {
        val requestGen = ++generation
        playJob?.cancel()
        finalizeHistory(completed = false)
        onError(null)

        val track = queue.currentTrack ?: return
        val controller = controllerProvider()
        if (controller == null) {
            onError("Playback failed: audio engine is not ready yet.")
            return
        }
        controller.prepare(track)

        playJob = scope.launch {
            try {
                val resolved = withContext(Dispatchers.IO) { repository.resolveStreamUrl(track) }
                if (requestGen != generation) return@launch
                retriedTrackId = null
                controller.play(resolved)
                if (requestGen != generation) return@launch
                historyStartedAt = clock()
                historyEntryId = store.recordPlayStart(track, historyStartedAt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (requestGen != generation) return@launch
                controller.reportError()
                onError("Playback failed: ${e.message ?: "could not resolve stream"}")
            }
        }
    }

    fun togglePlayPause() {
        val controller = controllerProvider() ?: return
        val state = controller.state.value
        if ((state == PlaybackState.Idle || state == PlaybackState.Stopped || state == PlaybackState.Error) &&
            queue.currentTrack != null
        ) {
            playCurrent()
        } else {
            scope.launch { controller.playPause() }
        }
    }

    fun skipNext() {
        val before = queue.currentTrack
        val next = queue.next(autoComplete = false) ?: return
        if (before != null && before.id != next.id) {
            finalizeHistory(completed = false)
        }
        if (next.id != before?.id) {
            playCurrent()
        }
    }

    fun skipPrevious() {
        val before = queue.currentTrack
        queue.previous()?.let {
            if (before != null && before.id != it.id) {
                finalizeHistory(completed = false)
            }
        }
        playCurrent()
    }

    /** Called when LibVLC reports natural playback completion. */
    fun onFinished() {
        finalizeHistory(completed = true)
        val track = queue.currentTrack ?: return
        val endedForSleepTimer = sleepTimerGate?.consumePauseAtEnd() == true
        if (endedForSleepTimer) {
            onError(null)
            return
        }
        val next = queue.next(autoComplete = true)
        if (next != null) {
            playCurrent()
        } else {
            scope.launch { controllerProvider()?.stop() }
        }
    }

    /**
     * Called when LibVLC reports a playback error. First attempt: re-resolve the stream
     * URL with cache invalidation. If the retry also fails, stop and surface the error.
     */
    fun onPlaybackError() {
        val track = queue.currentTrack ?: return
        if (retriedTrackId == track.id) {
            finalizeHistory(completed = false)
            onError("Playback error for \"${track.title}\". The stream may be unavailable or expired.")
            return
        }
        retriedTrackId = track.id
        repository.invalidateCache(track.id)
        val requestGen = ++generation
        playJob?.cancel()
        val controller = controllerProvider() ?: return
        controller.prepare(track)
        playJob = scope.launch {
            try {
                val resolved = withContext(Dispatchers.IO) { repository.resolveStreamUrl(track, forceRefresh = true) }
                if (requestGen != generation) return@launch
                controller.play(resolved)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (requestGen != generation) return@launch
                controller.reportError()
                onError("Stream expired and could not be refreshed: ${e.message ?: "unknown error"}")
            }
        }
    }

    fun stop() {
        generation++
        playJob?.cancel()
        finalizeHistory(completed = false)
        val controller = controllerProvider() ?: return
        scope.launch { controller.stop() }
        retriedTrackId = null
    }

    private fun finalizeHistory(completed: Boolean) {
        val entryId = historyEntryId ?: return
        historyEntryId = null
        val playedMs = (clock() - historyStartedAt).coerceAtLeast(0L)
        runCatching { store.finishPlay(entryId, playedMs, completed) }
    }
}
