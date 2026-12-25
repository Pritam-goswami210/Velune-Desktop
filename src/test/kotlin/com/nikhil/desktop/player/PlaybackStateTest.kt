package com.nikhil.desktop.player

import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackStateTest {

    @Test
    fun playRequestAlwaysMovesToLoading() {
        for (state in PlaybackState.entries) {
            assertEquals(PlaybackState.Loading, nextPlaybackState(state, PlayerSignal.PLAY_REQUESTED))
        }
    }

    @Test
    fun playingAndPausingTransitions() {
        assertEquals(PlaybackState.Playing, nextPlaybackState(PlaybackState.Loading, PlayerSignal.PLAYING))
        assertEquals(PlaybackState.Paused, nextPlaybackState(PlaybackState.Playing, PlayerSignal.PAUSED))
        assertEquals(PlaybackState.Playing, nextPlaybackState(PlaybackState.Paused, PlayerSignal.PLAYING))
    }

    @Test
    fun staleNativeStoppedDoesNotOverrideLoading() {
        assertEquals(PlaybackState.Loading, nextPlaybackState(PlaybackState.Loading, PlayerSignal.NATIVE_STOPPED))
        assertEquals(PlaybackState.Stopped, nextPlaybackState(PlaybackState.Playing, PlayerSignal.NATIVE_STOPPED))
        assertEquals(PlaybackState.Stopped, nextPlaybackState(PlaybackState.Paused, PlayerSignal.NATIVE_STOPPED))
    }

    @Test
    fun finishedStopsErrorMarksErrorStopRequestedStops() {
        assertEquals(PlaybackState.Stopped, nextPlaybackState(PlaybackState.Playing, PlayerSignal.FINISHED))
        assertEquals(PlaybackState.Error, nextPlaybackState(PlaybackState.Playing, PlayerSignal.ERROR))
        assertEquals(PlaybackState.Error, nextPlaybackState(PlaybackState.Loading, PlayerSignal.ERROR))
        assertEquals(PlaybackState.Stopped, nextPlaybackState(PlaybackState.Paused, PlayerSignal.STOP_REQUESTED))
        assertEquals(PlaybackState.Stopped, nextPlaybackState(PlaybackState.Error, PlayerSignal.STOP_REQUESTED))
    }
}
