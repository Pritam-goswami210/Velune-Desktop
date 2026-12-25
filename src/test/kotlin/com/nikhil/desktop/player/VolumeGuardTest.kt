package com.nikhil.desktop.player

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Regression test for the volume-slider crash: dragging the slider before any media
 * was ever loaded made vlcj throw `java.lang.Error: Invalid memory access` from
 * libvlc_audio_set_volume. java.lang.Error bypasses ordinary Exception handling and
 * killed the app on the AWT event thread. PlaybackController.setVolume must swallow
 * native errors and still record the volume for later playback.
 */
class VolumeGuardTest {

    @Test
    fun setVolumeBeforeAnyMediaDoesNotThrow() {
        val controller = PlaybackController.createInstance()
        // No media has been loaded — this is the exact pre-fix crash scenario.
        runBlocking { controller.setVolume(0.5f) }
        assertEquals(0.5f, controller.volume)
        // Out-of-range input is coerced, not passed through to the native layer.
        runBlocking { controller.setVolume(1.5f) }
        assertEquals(1f, controller.volume)
    }
}
