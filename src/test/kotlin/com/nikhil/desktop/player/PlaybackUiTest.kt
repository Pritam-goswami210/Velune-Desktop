package com.nikhil.desktop.player

import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackUiTest {

    @Test
    fun currentPlayingTrackShowsPauseAndToggles() {
        assertEquals(PlayGlyph.PAUSE, playGlyphFor(isCurrent = true, state = PlaybackState.Playing))
        assertEquals(PlayGlyph.PAUSE, barGlyphFor(PlaybackState.Playing))
        assertEquals(
            PlayAction.TOGGLE,
            playActionFor("hukum", queueCurrentId = "hukum", controllerTrackId = "hukum", state = PlaybackState.Playing),
        )
    }

    @Test
    fun pausedTrackShowsPlayGlyphButClickResumes() {
        assertEquals(PlayGlyph.PLAY, playGlyphFor(isCurrent = true, state = PlaybackState.Paused))
        assertEquals(PlayGlyph.PLAY, barGlyphFor(PlaybackState.Paused))
        assertEquals(
            PlayAction.TOGGLE,
            playActionFor("hukum", queueCurrentId = "hukum", controllerTrackId = "hukum", state = PlaybackState.Paused),
        )
    }

    @Test
    fun loadingTrackShowsLoadingGlyphAndIgnoresClicks() {
        assertEquals(PlayGlyph.LOADING, playGlyphFor(isCurrent = true, state = PlaybackState.Loading))
        assertEquals(PlayGlyph.LOADING, barGlyphFor(PlaybackState.Loading))
        assertEquals(
            PlayAction.IGNORE,
            playActionFor("hukum", queueCurrentId = "hukum", controllerTrackId = "hukum", state = PlaybackState.Loading),
        )
    }

    @Test
    fun errorTrackShowsPlayAndClickRetries() {
        assertEquals(PlayGlyph.PLAY, playGlyphFor(isCurrent = true, state = PlaybackState.Error))
        assertEquals(PlayGlyph.PLAY, barGlyphFor(PlaybackState.Error))
        assertEquals(
            PlayAction.RESTART,
            playActionFor("hukum", queueCurrentId = "hukum", controllerTrackId = "hukum", state = PlaybackState.Error),
        )
        assertEquals(
            PlayAction.RESTART,
            playActionFor("hukum", queueCurrentId = "hukum", controllerTrackId = null, state = PlaybackState.Error),
        )
    }

    @Test
    fun stoppedAndIdleShowPlayAndRestart() {
        for (state in listOf(PlaybackState.Idle, PlaybackState.Stopped)) {
            assertEquals(PlayGlyph.PLAY, playGlyphFor(isCurrent = true, state = state))
            assertEquals(PlayGlyph.PLAY, barGlyphFor(state))
            assertEquals(
                PlayAction.START,
                playActionFor("hukum", queueCurrentId = "hukum", controllerTrackId = "hukum", state = state),
            )
        }
    }

    @Test
    fun otherTrackAlwaysShowsPlayAndStartsNormally() {
        for (state in PlaybackState.entries) {
            assertEquals(PlayGlyph.PLAY, playGlyphFor(isCurrent = false, state = state))
            assertEquals(
                PlayAction.START,
                playActionFor("other", queueCurrentId = "hukum", controllerTrackId = "hukum", state = state),
            )
        }
        // Queue current is the other track while the controller still points at the old one.
        assertEquals(
            PlayAction.START,
            playActionFor("other", queueCurrentId = "other", controllerTrackId = "hukum", state = PlaybackState.Playing),
        )
    }

    @Test
    fun finishTransitionStopsAndLateStoppedDuringLoadingIsIgnored() {
        assertEquals(PlaybackState.Stopped, nextPlaybackState(PlaybackState.Playing, PlayerSignal.FINISHED))
        assertEquals(
            PlaybackState.Loading,
            nextPlaybackState(PlaybackState.Loading, PlayerSignal.NATIVE_STOPPED),
        )
    }
}
