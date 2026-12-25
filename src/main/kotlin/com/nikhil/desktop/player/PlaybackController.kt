/*
 * Velune Desktop — playback engine.
 * PlaybackController: vlcj/LibVLC wrapper exposing play/pause/seek/volume/state plus
 * completion/error events so the app can advance the queue or retry an expired stream URL.
 *
 * Uses actual LibVLC media playback via vlcj 4.8.0. If LibVLC natives are not found, the
 * controller runs in degraded mode where playback reports PlaybackState.Error.
 *
 * Copyright (C) 2026 Velune Desktop port. Licensed under GPL-3.0.
 */

package com.nikhil.desktop.player

import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.music.ResolvedTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.factory.discovery.NativeDiscovery
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter

/** Playback state exposed to the UI. */
enum class PlaybackState {
    Idle,        // nothing loaded
    Loading,     // resolving stream / buffering
    Playing,     // audio playing
    Paused,      // paused by user
    Stopped,     // stopped or finished
    Error,       // playback error
}

/** One-shot playback signals consumed by the app layer. */
enum class PlaybackEvent { FINISHED, ERROR }

/** Internal signals fed into the pure state transition function. */
internal enum class PlayerSignal { PLAY_REQUESTED, PLAYING, PAUSED, NATIVE_STOPPED, FINISHED, ERROR, STOP_REQUESTED }

/** Pure state machine so transitions can be unit tested without LibVLC. */
internal fun nextPlaybackState(current: PlaybackState, signal: PlayerSignal): PlaybackState = when (signal) {
    PlayerSignal.PLAY_REQUESTED -> PlaybackState.Loading
    PlayerSignal.PLAYING -> PlaybackState.Playing
    PlayerSignal.PAUSED -> PlaybackState.Paused
    // LibVLC emits `stopped` asynchronously after the previous media is torn down; while a
    // new play() is Loading that stale event must not overwrite Loading.
    PlayerSignal.NATIVE_STOPPED -> if (current == PlaybackState.Loading) current else PlaybackState.Stopped
    PlayerSignal.FINISHED -> PlaybackState.Stopped
    PlayerSignal.ERROR -> PlaybackState.Error
    PlayerSignal.STOP_REQUESTED -> PlaybackState.Stopped
}

/**
 * Controller backed by vlcj / LibVLC.
 *
 * A single [MediaPlayerFactory] and [MediaPlayer] are created once for the application
 * lifecycle and reused across tracks. Old media is stopped before new media is loaded.
 */
class PlaybackController private constructor(
    private val libVlcAvailable: Boolean,
    private val factory: MediaPlayerFactory?,
    private val player: MediaPlayer?,
) {

    private val _state = MutableStateFlow(PlaybackState.Idle)
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val _currentTrack = MutableStateFlow<DesktopTrack?>(null)
    val currentTrack: StateFlow<DesktopTrack?> = _currentTrack.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _events = MutableSharedFlow<PlaybackEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<PlaybackEvent> = _events.asSharedFlow()

    private var _volume: Float = 0.7f
    val volume: Float
        get() = _volume

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var positionJob: Job? = null

    @Volatile
    private var released = false

    init {
        if (player != null) {
            setupEventListener(player)
        }
    }

    private fun applySignal(signal: PlayerSignal) {
        _state.update { nextPlaybackState(it, signal) }
    }

    private fun setupEventListener(player: MediaPlayer) {
        player.events().addMediaPlayerEventListener(object : MediaPlayerEventAdapter() {
            override fun playing(mediaPlayer: MediaPlayer) {
                if (released) return
                applySignal(PlayerSignal.PLAYING)
            }

            override fun paused(mediaPlayer: MediaPlayer) {
                if (released) return
                applySignal(PlayerSignal.PAUSED)
            }

            override fun stopped(mediaPlayer: MediaPlayer) {
                if (released) return
                val current = _state.value
                // LibVLC emits `stopped` asynchronously when the previous media is torn down;
                // ignore it while a new track is loading or if audio is already playing again.
                if (current == PlaybackState.Loading) return
                if (current == PlaybackState.Playing &&
                    runCatching { mediaPlayer.status().isPlaying() }.getOrDefault(false)
                ) return
                applySignal(PlayerSignal.NATIVE_STOPPED)
            }

            override fun finished(mediaPlayer: MediaPlayer) {
                if (released) return
                // A late `finished` from the previous media while the next track is loading.
                if (_state.value == PlaybackState.Loading) return
                applySignal(PlayerSignal.FINISHED)
                stopPositionPolling()
                _events.tryEmit(PlaybackEvent.FINISHED)
            }

            override fun error(mediaPlayer: MediaPlayer) {
                if (released) return
                applySignal(PlayerSignal.ERROR)
                stopPositionPolling()
                _events.tryEmit(PlaybackEvent.ERROR)
            }
        })
    }

    /**
     * Create a PlaybackController. Discovers native LibVLC via [NativeDiscovery],
     * creates a [MediaPlayerFactory] and [MediaPlayer]. If LibVLC natives are not
     * found, the controller is created in a degraded mode where all playback
     * operations report [PlaybackState.Error].
     */
    fun create(): PlaybackController {
        return try {
            val discovered = NativeDiscovery().discover()
            if (!discovered) {
                PlaybackController(libVlcAvailable = false, factory = null, player = null)
            } else {
                val vlcFactory = MediaPlayerFactory()
                val vlcPlayer = vlcFactory.mediaPlayers().newMediaPlayer()
                PlaybackController(libVlcAvailable = true, factory = vlcFactory, player = vlcPlayer)
            }
        } catch (e: Exception) {
            PlaybackController(libVlcAvailable = false, factory = null, player = null)
        }
    }

    /**
     * Marks [track] as the active track and transitions to [PlaybackState.Loading] while
     * its stream URL is being resolved. Stops any previous media so old audio never keeps
     * playing under a new track's loading state.
     */
    fun prepare(track: DesktopTrack) {
        if (released) return
        stopPositionPolling()
        _currentTrack.value = track
        _positionMs.value = 0
        _durationMs.value = track.durationMs.coerceAtLeast(0)
        _state.value = PlaybackState.Loading
        if (libVlcAvailable) runCatching { player?.controls()?.stop() }
    }

    /** Surfaces a resolution/playback failure as [PlaybackState.Error], keeping the track for retry. */
    fun reportError() {
        if (released) return
        stopPositionPolling()
        _state.value = PlaybackState.Error
    }

    /**
     * Load and play a [ResolvedTrack]. Transitions to [PlaybackState.Loading] while
     * the media is being prepared, then to [PlaybackState.Playing] when LibVLC
     * emits the playing event. The stream's User-Agent / Referer are passed to LibVLC
     * because YouTube rejects media requests whose headers do not match the client.
     */
    suspend fun play(resolved: ResolvedTrack) {
        if (released || !libVlcAvailable || player == null || factory == null) {
            _state.value = PlaybackState.Error
            _events.tryEmit(PlaybackEvent.ERROR)
            return
        }

        val p = player
        _currentTrack.value = resolved.track
        stopPositionPolling()
        try {
            p.controls().stop()
            applySignal(PlayerSignal.PLAY_REQUESTED)
            _positionMs.value = 0
            _durationMs.value = resolved.track.durationMs.coerceAtLeast(0)
            p.media().play(resolved.streamUrl, *mediaOptions(resolved))
            runCatching { p.audio().setVolume((_volume * 100).toInt()) }
            startPositionPolling()
        } catch (t: Throwable) {
            // Never let a native vlcj Error (e.g. "Invalid memory access") kill the app.
            applySignal(PlayerSignal.ERROR)
            stopPositionPolling()
            _events.tryEmit(PlaybackEvent.ERROR)
        }
    }

    private fun mediaOptions(resolved: ResolvedTrack): Array<String> = buildList {
        if (resolved.userAgent.isNotBlank()) add(":http-user-agent=${resolved.userAgent}")
        resolved.referer?.let { add(":http-referrer=$it") }
    }.toTypedArray()

    /** Toggle between playing and paused. */
    suspend fun playPause() {
        when (_state.value) {
            PlaybackState.Playing -> pause()
            PlaybackState.Paused -> resume()
            else -> { /* no-op */ }
        }
    }

    /** Start or resume playback. */
    suspend fun play() {
        if (released) return
        runCatching { player?.controls()?.play() }
    }

    /** Pause playback. */
    suspend fun pause() {
        if (released) return
        runCatching { player?.controls()?.pause() }
    }

    /** Resume playback (alias for play). */
    suspend fun resume() {
        if (released) return
        runCatching { player?.controls()?.play() }
    }

    /** Stop playback and clear state. */
    suspend fun stop() {
        stopPositionPolling()
        if (!released) runCatching { player?.controls()?.stop() }
        _currentTrack.value = null
        _positionMs.value = 0
        _durationMs.value = 0
        applySignal(PlayerSignal.STOP_REQUESTED)
    }

    /** Seek to the requested position in milliseconds (clamped to >= 0). */
    suspend fun seek(positionMs: Long) {
        if (released) return
        runCatching { player?.controls()?.setTime(positionMs.coerceAtLeast(0L)) }
    }

    /** Set volume as a 0.0–1.0 float, converted to LibVLC's 0–100 integer scale. */
    suspend fun setVolume(volume: Float) {
        _volume = volume.coerceIn(0f, 1f)
        if (released) return
        try {
            player?.audio()?.setVolume((_volume * 100).toInt())
        } catch (t: Throwable) {
            // vlcj can throw java.lang.Error ("Invalid memory access") when no media
            // has ever been loaded; never let a native error kill the app. Volume is
            // kept in _volume and reapplied on the next play().
        }
    }

    /** Release native resources. Safe to call more than once. */
    suspend fun release() {
        if (released) return
        released = true
        stopPositionPolling()
        runCatching { player?.controls()?.stop() }
        _state.value = PlaybackState.Stopped
        runCatching { player?.release() }
        runCatching { factory?.release() }
        scope.cancel()
    }

    private fun startPositionPolling() {
        stopPositionPolling()
        positionJob = scope.launch {
            while (isActive && !released) {
                try {
                    if (player != null && player.status().isPlaying()) {
                        _positionMs.value = player.status().time()
                        val length = player.status().length()
                        if (length > 0) _durationMs.value = length
                    }
                } catch (e: Exception) {
                    // Polling errors are non-fatal; continue polling.
                }
                delay(200)
            }
        }
    }

    private fun stopPositionPolling() {
        positionJob?.cancel()
        positionJob = null
    }

    companion object {
        fun createInstance(): PlaybackController {
            val controller = PlaybackController(libVlcAvailable = false, factory = null, player = null)
            return controller.create()
        }
    }
}

/** Adapter between a [DesktopTrack] + stream URL and [PlaybackController.play]. */
suspend fun PlaybackController.playTrack(track: DesktopTrack, streamUrl: String) {
    play(ResolvedTrack(track = track, streamUrl = streamUrl))
}
