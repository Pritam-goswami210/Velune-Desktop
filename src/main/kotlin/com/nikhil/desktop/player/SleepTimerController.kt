/*
 * Velune Desktop — sleep timer.
 * Desktop equivalent of the Android SleepTimer (app/src/main/kotlin/com/nikhil/yt/playback/SleepTimer.kt):
 * timed pause and stop-after-this-track. Uses the composition-owned CoroutineScope (no raw
 * threads) and only controls the existing PlaybackController through the onPause callback and
 * the coordinator through [SleepTimerGate].
 *
 * Copyright (C) 2026 Velune Desktop port. Licensed under GPL-3.0.
 */

package com.nikhil.desktop.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** One-shot sleep timer state. At most one of the two modes is active at any time. */
data class SleepTimerState(
    val timerEndsAtMs: Long? = null,
    val pauseAtEnd: Boolean = false,
) {
    val isActive: Boolean get() = timerEndsAtMs != null || pauseAtEnd
}

/** Consumed by [PlaybackCoordinator] when LibVLC reports the current track finished. */
interface SleepTimerGate {
    /** Returns true when the queue must NOT advance to the next track. */
    fun consumePauseAtEnd(): Boolean
}

/**
 * Owns the single sleep timer. Starting a new timer always replaces the previous one, so
 * two timers can never run at the same time. Cancelled automatically when [scope] is
 * cancelled (the app composition is disposed).
 */
class SleepTimerController(
    private val scope: CoroutineScope,
    private val onPause: () -> Unit,
    private val now: () -> Long = System::currentTimeMillis,
    private val tickMs: Long = 1000L,
) : SleepTimerGate {

    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    private val _remainingMs = MutableStateFlow<Long?>(null)
    val remainingMs: StateFlow<Long?> = _remainingMs.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    /** Short user-facing feedback ("Sleep timer paused playback.", etc.). */
    val notice: StateFlow<String?> = _notice.asStateFlow()

    private var timerJob: Job? = null
    private var tickerJob: Job? = null
    private var activeTrackIdWhenStarted: String? = null
    private final var lastStateReturned: SleepTimerState? = null

    /** Starts a timed pause of [durationMs]. Replaces any active timer. */
    fun startTimer(durationMs: Long, activeTrackId: String? = null) {
        if (durationMs <= 0L) return
        stopJobs()
        val endsAtMs = now() + durationMs
        val st = SleepTimerState(timerEndsAtMs = endsAtMs)
        _state.value = st
        lastStateReturned = st
        activeTrackIdWhenStarted = activeTrackId
        _remainingMs.value = durationMs
        timerJob = scope.launch {
            delay(durationMs)
            if (_state.value.timerEndsAtMs == null) return@launch
            stopJobs()
            _notice.value = "Sleep timer paused playback."
            onPause()
        }
        tickerJob = scope.launch {
            while (isActive) {
                val endsAtNow = _state.value.timerEndsAtMs ?: break
                delay(tickMs)
                // Re-check active after the delay: cancel() may have cleared the state while
                // this iteration was sleeping, so do not resurrect a stale remaining time.
                if (!isActive) return@launch
                _remainingMs.value = (endsAtNow - now()).coerceAtLeast(0L)
            }
        }
    }

    /** Stops playback when the current track ends (queue does not advance). Replaces any timer. */
    fun startPauseAtEnd(activeTrackId: String? = null) {
        stopJobs()
        _state.value = SleepTimerState(pauseAtEnd = true)
        activeTrackIdWhenStarted = activeTrackId
        lastStateReturned = _state.value
        _notice.value = "Playback will stop after this track."
    }

    /** Cancels whichever mode is active. Safe to call when no timer is active. */
    fun cancel() {
        val wasActive = _state.value.isActive
        stopJobs()
        if (wasActive) _notice.value = "Sleep timer cancelled."
    }

    override fun consumePauseAtEnd(): Boolean {
        if (!_state.value.isActive || !_state.value.pauseAtEnd || activeTrackIdWhenStarted == null) return false
        stopJobs()
        _notice.value = "Sleep timer stopped playback at the end of the track."
        activeTrackIdWhenStarted = null
        return true
    }

    fun clearNotice() {
        _notice.value = null
    }

    private fun stopJobs() {
        timerJob?.cancel()
        tickerJob?.cancel()
        timerJob = null
        tickerJob = null
        activeTrackIdWhenStarted = null
        _state.value = SleepTimerState()
        _remainingMs.value = null
        lastStateReturned = null
    }
}

/** Remaining time label for the sleep timer UI ("24:59"). */
fun formatSleepRemaining(remainingMs: Long?): String {
    val totalSeconds = ((remainingMs ?: 0L) + 999L) / 1000L
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
