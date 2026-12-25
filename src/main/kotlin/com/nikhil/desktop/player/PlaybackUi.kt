package com.nikhil.desktop.player

/** Icon a track surface or the now-playing bar should draw for the current playback state. */
enum class PlayGlyph { PLAY, PAUSE, LOADING }

/** What clicking a track surface should do given the current playback state. */
enum class PlayAction { TOGGLE, IGNORE, RESTART, START }

fun playGlyphFor(isCurrent: Boolean, state: PlaybackState): PlayGlyph =
    if (!isCurrent) PlayGlyph.PLAY else when (state) {
        PlaybackState.Playing -> PlayGlyph.PAUSE
        PlaybackState.Loading -> PlayGlyph.LOADING
        else -> PlayGlyph.PLAY
    }

fun barGlyphFor(state: PlaybackState): PlayGlyph = when (state) {
    PlaybackState.Playing -> PlayGlyph.PAUSE
    PlaybackState.Loading -> PlayGlyph.LOADING
    else -> PlayGlyph.PLAY
}

/**
 * Same-track click on a playing/paused track toggles; loading is ignored; error retries;
 * a different or stopped/idle track starts normally.
 */
fun playActionFor(
    trackId: String,
    queueCurrentId: String?,
    controllerTrackId: String?,
    state: PlaybackState,
): PlayAction {
    if (queueCurrentId != trackId) return PlayAction.START
    if (controllerTrackId != null && controllerTrackId != trackId) return PlayAction.START
    return when (state) {
        PlaybackState.Playing, PlaybackState.Paused -> PlayAction.TOGGLE
        PlaybackState.Loading -> PlayAction.IGNORE
        PlaybackState.Error -> PlayAction.RESTART
        PlaybackState.Idle, PlaybackState.Stopped -> PlayAction.START
    }
}
