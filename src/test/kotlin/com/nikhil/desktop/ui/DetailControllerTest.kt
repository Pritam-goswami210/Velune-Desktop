package com.nikhil.desktop.ui

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Loading -> success / empty / error transitions and stale-response cancellation for detail pages. */
class DetailControllerTest {

    private suspend fun waitFor(timeoutMs: Long = 3_000, condition: () -> Boolean) {
        val start = System.currentTimeMillis()
        while (!condition()) {
            if (System.currentTimeMillis() - start > timeoutMs) error("condition timed out")
            delay(10)
        }
    }

    private fun withScope(block: suspend (CoroutineScope) -> Unit) = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            block(scope)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun loadsAlbumDetailAndClearsLoading() = withScope { scope ->
        val controller = DetailController(scope) { key -> "detail-$key" }
        controller.load("MPREb_1")
        assertTrue(controller.state.value.loading)
        assertEquals("MPREb_1", controller.state.value.key)
        waitFor { !controller.state.value.loading }
        assertEquals("detail-MPREb_1", controller.state.value.data)
        assertNull(controller.state.value.error)
    }

    @Test
    fun nullProviderResultBecomesErrorAndRetryRecovers() = withScope { scope ->
        var attempts = 0
        val gate = CompletableDeferred<Unit>()
        val controller = DetailController(scope) { key ->
            attempts++
            if (attempts == 1) return@DetailController null
            gate.await()
            "loaded-$key"
        }
        controller.load("UC_1")
        waitFor { controller.state.value.error != null }
        assertFalse(controller.state.value.loading)
        assertNull(controller.state.value.data)
        assertTrue(controller.state.value.error!!.isNotBlank())

        controller.retry()
        assertTrue(controller.state.value.loading)
        assertNull(controller.state.value.error)
        gate.complete(Unit)
        waitFor { controller.state.value.data != null }
        assertEquals("loaded-UC_1", controller.state.value.data)
        assertEquals(2, attempts)
    }

    @Test
    fun providerExceptionBecomesError() = withScope { scope ->
        val controller = DetailController<String>(scope) { throw IllegalStateException("offline") }
        controller.load("album")
        waitFor { controller.state.value.error != null }
        assertEquals("offline", controller.state.value.error)
        assertFalse(controller.state.value.loading)
    }

    @Test
    fun switchingKeyCancelsInFlightRequestAndIgnoresStaleResponse() = withScope { scope ->
        val slow = CompletableDeferred<String>()
        val controller = DetailController(scope) { key ->
            if (key == "slow") slow.await() else "fast-$key"
        }
        controller.load("slow")
        waitFor { controller.state.value.loading }
        controller.load("fast")
        waitFor { controller.state.value.data == "fast-fast" }
        // Late completion of the first request must not overwrite the newer page.
        slow.complete("slow-result")
        runBlocking { delay(60) }
        val state = controller.state.value
        assertEquals("fast", state.key)
        assertEquals("fast-fast", state.data)
        assertNull(state.error)
        assertFalse(state.loading)
    }

    @Test
    fun clearResetsStateAndCancelsInFlightRequest() = withScope { scope ->
        val gate = CompletableDeferred<String>()
        val controller = DetailController(scope) { gate.await() }
        controller.load("pending")
        waitFor { controller.state.value.loading }
        controller.clear()
        gate.complete("late")
        runBlocking { delay(60) }
        val state = controller.state.value
        assertNull(state.key)
        assertNull(state.data)
        assertNull(state.error)
        assertFalse(state.loading)
    }
}
