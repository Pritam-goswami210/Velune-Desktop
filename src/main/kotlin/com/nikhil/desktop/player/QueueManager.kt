/*
 * Velune Desktop — playback queue.
 * QueueManager maintains the ordered queue, current track, repeat and shuffle state.
 * Pure Kotlin, no Android dependencies; all mutations are lock-protected.
 * Copyright (C) 2026 Velune Desktop port. Licensed under GPL-3.0.
 */

package com.nikhil.desktop.player

import com.nikhil.desktop.model.DesktopTrack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.random.Random

enum class RepeatMode { OFF, ALL, ONE }

/**
 * A playback queue backed by a list of [DesktopTrack].
 *
 * - [next] with `autoComplete = true` honours [RepeatMode.ONE] by returning the current
 *   track; manual skips always advance. [RepeatMode.OFF] stops at the end (returns null),
 *   [RepeatMode.ALL] wraps around.
 * - Shuffle keeps a separate play order derived from the queue; toggling it restarts the
 *   shuffled order from the current track. The visible queue order is never scrambled.
 * - Every operation is bounds-checked: invalid indices are no-ops / return null/false.
 */
class QueueManager(private val random: Random = Random.Default) {

    private val lock = Any()

    private val _queue = MutableStateFlow(emptyList<DesktopTrack>())
    val queue: StateFlow<List<DesktopTrack>> = _queue.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatMode.OFF)
    val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    /** Indices into [_queue] in playback order. Identity list when shuffle is off. */
    private var order: List<Int> = emptyList()
    private var orderPos: Int = -1

    /** Tracks that have been the current track, in this session, newest first. Clears on setQueue. */
    private val _playedHistory = MutableStateFlow(emptyList<DesktopTrack>())
    val playedHistory: StateFlow<List<DesktopTrack>> = _playedHistory.asStateFlow()

    val currentTrack: DesktopTrack?
        get() = synchronized(lock) {
            val idx = _currentIndex.value
            _queue.value.getOrNull(idx)
        }

    fun setQueue(tracks: List<DesktopTrack>, startIndex: Int = 0) = synchronized(lock) {
        val copy = tracks.toList()
        _queue.value = copy
        _currentIndex.value = if (startIndex in copy.indices) startIndex else -1
        rebuildOrder()
    }

    fun addTrack(track: DesktopTrack, playNow: Boolean = false) = synchronized(lock) {
        addTracks(listOf(track), playNow)
    }

    fun addTracks(tracks: List<DesktopTrack>, playNow: Boolean = false) = synchronized(lock) {
        if (tracks.isEmpty()) return@synchronized
        val updated = _queue.value + tracks
        _queue.value = updated
        val oldSize = updated.size - tracks.size
        when {
            playNow -> _currentIndex.value = updated.lastIndex
            _currentIndex.value == -1 -> _currentIndex.value = oldSize
        }
        rebuildOrder()
    }

    /** Inserts [tracks] right after the current track (or at the start if idle). */
    fun playNext(tracks: List<DesktopTrack>) = synchronized(lock) {
        if (tracks.isEmpty()) return@synchronized
        val current = _currentIndex.value
        val insertAt = if (current in _queue.value.indices) current + 1 else 0
        val updated = _queue.value.toMutableList().apply { addAll(insertAt, tracks) }
        _queue.value = updated
        if (current == -1) _currentIndex.value = 0
        rebuildOrder()
    }

    /** The session's recently played tracks, newest first, for the queue panel. */
    fun playedHistoryList(): List<DesktopTrack> {
        val toReturn = _playedHistory.value.toList()
        return toReturn
    }

    /** Removes the entry at [index]; returns false for an invalid index. */
    fun removeAt(index: Int): Boolean = synchronized(lock) {
        val queue = _queue.value
        if (index !in queue.indices) return@synchronized false
        val current = _currentIndex.value
        val updated = queue.toMutableList().apply { removeAt(index) }
        _queue.value = updated
        _currentIndex.value = when {
            updated.isEmpty() -> -1
            index < current -> current - 1
            index == current -> current.coerceAtMost(updated.lastIndex)
            else -> current
        }
        rebuildOrder()
        true
    }

    fun clear() = synchronized(lock) {
        _queue.value = emptyList()
        _currentIndex.value = -1
        order = emptyList()
        orderPos = -1
        _playedHistory.value = emptyList()
    }

    /**
     * Advances to the next track. Returns null when the queue is exhausted with
     * repeat off (or empty). With [autoComplete] and [RepeatMode.ONE] the current track
     * is returned unchanged so the caller can replay it.
     */
    fun next(autoComplete: Boolean = false): DesktopTrack? = synchronized(lock) {
        val queue = _queue.value
        if (queue.isEmpty()) return@synchronized null
        val repeat = _repeatMode.value
        if (autoComplete && repeat == RepeatMode.ONE) return@synchronized currentTrack

        if (order.isEmpty()) rebuildOrder()
        if (orderPos >= 0) {
            val moved = order.getOrNull(orderPos)?.let { queue[it] }
            if (moved != null) {
                _playedHistory.value = _playedHistory.value.filterNot { it.id == moved.id }
                _playedHistory.value = listOf(moved) + _playedHistory.value
            }
        }
        if (orderPos + 1 < order.size) {
            orderPos++
            _currentIndex.value = order[orderPos]
            return@synchronized queue.getOrNull(_currentIndex.value)
        }
        if (repeat == RepeatMode.ALL) {
            orderPos = 0
            _currentIndex.value = order.firstOrNull() ?: -1
            return@synchronized queue.getOrNull(_currentIndex.value)
        }
        null
    }

    fun previous(): DesktopTrack? = synchronized(lock) {
        val queue = _queue.value
        if (queue.isEmpty()) return@synchronized null
        if (order.isEmpty()) rebuildOrder()
        if (orderPos > 0) {
            orderPos--
        } else if (_repeatMode.value == RepeatMode.ALL) {
            orderPos = order.lastIndex
        }
        _currentIndex.value = order.getOrNull(orderPos) ?: _currentIndex.value
        queue.getOrNull(_currentIndex.value)
    }

    /** Selects the track at [index] without reordering. */
    fun moveTo(index: Int) = synchronized(lock) {
        if (index in _queue.value.indices) {
            val moved = _currentIndex.value.takeIf { it in _queue.value.indices }
                ?.let { _queue.value[it] }
            if (moved != null) {
                _playedHistory.value = _playedHistory.value.filterNot { it.id == moved.id }
                _playedHistory.value = listOf(moved) + _playedHistory.value
            }
            _currentIndex.value = index
            val pos = order.indexOf(index)
            if (pos >= 0) {
                orderPos = pos
            } else {
                rebuildOrder()
            }
        }
    }

    /** Reorders the queue by moving the track at [fromIndex] to [toIndex]. */
    fun move(fromIndex: Int, toIndex: Int): Boolean = synchronized(lock) {
        val queue = _queue.value
        if (fromIndex !in queue.indices || toIndex !in queue.indices || fromIndex == toIndex) {
            return@synchronized false
        }
        val currentId = currentTrack?.id
        val updated = queue.toMutableList()
        val moved = updated.removeAt(fromIndex)
        updated.add(toIndex, moved)
        _queue.value = updated
        val current = _currentIndex.value
        _currentIndex.value = when {
            current == fromIndex -> toIndex
            fromIndex < current && toIndex >= current -> current - 1
            fromIndex > current && toIndex <= current -> current + 1
            else -> current
        }
        if (currentId != null && _currentIndex.value !in updated.indices) {
            _currentIndex.value = updated.indexOfFirst { it.id == currentId }
        }
        rebuildOrder()
        true
    }

    fun setRepeatMode(mode: RepeatMode) = synchronized(lock) {
        _repeatMode.value = mode
    }

    fun cycleRepeatMode(): RepeatMode = synchronized(lock) {
        val next = when (_repeatMode.value) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _repeatMode.value = next
        next
    }

    fun setShuffleEnabled(enabled: Boolean) = synchronized(lock) {
        if (_shuffleEnabled.value == enabled) return@synchronized
        _shuffleEnabled.value = enabled
        rebuildOrder()
    }

    fun toggleShuffle(): Boolean = synchronized(lock) {
        setShuffleEnabled(!_shuffleEnabled.value)
        _shuffleEnabled.value
    }

    /** Rebuilds the playback order from the current queue and current track. */
    private fun rebuildOrder() {
        val queue = _queue.value
        val current = _currentIndex.value
        if (queue.isEmpty()) {
            order = emptyList()
            orderPos = -1
            return
        }
        if (!_shuffleEnabled.value) {
            order = queue.indices.toList()
            orderPos = if (current in queue.indices) current else -1
            return
        }
        val indices = queue.indices.toList()
        if (current in indices) {
            val others = indices.filter { it != current }.shuffled(random)
            order = listOf(current) + others
            orderPos = 0
        } else {
            order = indices.shuffled(random)
            orderPos = -1
        }
    }
}
