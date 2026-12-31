package com.nikhil.desktop.player

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SleepTimerControllerTest {

    @Test
    fun formatSleepRemainingRoundsUpAndPadsSeconds() {
        assertEquals("0:00", formatSleepRemaining(null))
        assertEquals("0:01", formatSleepRemaining(1L))
        assertEquals("0:30", formatSleepRemaining(30_000L))
        assertEquals("15:00", formatSleepRemaining(15 * 60_000L))
        assertEquals("1:01", formatSleepRemaining(60_001L))
        assertEquals("0:00", formatSleepRemaining(-500L))
    }

    @Test
    fun timedPauseFiresAtExpiryAndReportsNotice() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val paused = CompletableDeferred<Unit>()
        val controller = SleepTimerController(scope, onPause = { paused.complete(Unit) }, tickMs = 5L)
        try {
            controller.startTimer(40L, "track-1")
            assertTrue(controller.state.value.isActive)
            assertNotNull(controller.remainingMs.value)
            withTimeout(3_000L) { paused.await() }
            assertFalse(controller.state.value.isActive)
            assertNull(controller.remainingMs.value)
            assertEquals("Sleep timer paused playback.", controller.notice.value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun cancelPreventsPauseAndClearsState() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        var pauseCount = 0
        val controller = SleepTimerController(scope, onPause = { pauseCount++ }, tickMs = 5L)
        try {
            controller.startTimer(60L)
            controller.cancel()
            assertFalse(controller.state.value.isActive)
            assertNull(controller.remainingMs.value)
            assertEquals("Sleep timer cancelled.", controller.notice.value)
            delay(200L)
            assertEquals(0, pauseCount)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun startingANewTimerReplacesTheOldOne() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        var pauseCount = 0
        val controller = SleepTimerController(scope, onPause = { pauseCount++ }, tickMs = 5L)
        try {
            controller.startTimer(30L)
            controller.startTimer(60_000L)
            delay(200L)
            assertEquals(0, pauseCount)
            assertTrue(controller.state.value.isActive)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun pauseAtEndIsConsumedOnceAndNeedsATrackId() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val controller = SleepTimerController(scope, onPause = {}, tickMs = 5L)
            controller.startPauseAtEnd("track-1")
            assertTrue(controller.state.value.pauseAtEnd)
            assertTrue(controller.consumePauseAtEnd())
            assertFalse(controller.state.value.isActive)
            assertFalse(controller.consumePauseAtEnd())

            // Without a playing track id the gate must not stop playback.
            controller.startPauseAtEnd(null)
            assertFalse(controller.consumePauseAtEnd())
        } finally {
            scope.cancel()
        }
    }
}
