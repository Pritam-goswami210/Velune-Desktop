package com.nikhil.desktop.ui

import com.nikhil.desktop.music.MusicSearchResults
import com.nikhil.desktop.model.DesktopTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SearchControllerTest {

    private fun results(vararg ids: String) = MusicSearchResults(
        tracks = ids.map {
            DesktopTrack(
                id = it,
                title = "Track $it",
                artists = listOf(DesktopTrack.DesktopArtist(id = "a", name = "Artist")),
            )
        },
    )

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
    fun typingTriggersOneDebouncedSearch() = withScope { scope ->
        var calls = 0
        val controller = SearchController(scope, { q -> calls++; results(q) }, debounceMs = 300)
        controller.onQueryChange("a")
        delay(20)
        controller.onQueryChange("at")
        delay(20)
        controller.onQueryChange("attention")
        waitFor { controller.state.value.results != null }
        assertEquals(1, calls)
        assertEquals("attention", controller.state.value.submittedQuery)
        assertEquals(listOf("attention"), controller.state.value.results!!.tracks.map { it.id })
        assertFalse(controller.state.value.isSearching)
    }

    @Test
    fun staleSlowResponseNeverOverwritesLatestQuery() = withScope { scope ->
        val queries = mutableListOf<String>()
        val search: suspend (String) -> MusicSearchResults = { q ->
            synchronized(queries) { queries += q }
            if (q == "attention") {
                withContext(NonCancellable) { delay(220) }
                results("attention-stale")
            } else {
                results("hukum-latest")
            }
        }
        val controller = SearchController(scope, search, debounceMs = 20)
        controller.onQueryChange("attention")
        // Wait until the older request has genuinely started before superseding it.
        waitFor { synchronized(queries) { queries.contains("attention") } }
        controller.onQueryChange("hukum")
        waitFor { controller.state.value.results != null }
        assertEquals("hukum", controller.state.value.submittedQuery)
        assertEquals(listOf("hukum-latest"), controller.state.value.results!!.tracks.map { it.id })

        delay(300) // the slow older response finishes here
        assertEquals("hukum", controller.state.value.submittedQuery)
        assertEquals(listOf("hukum-latest"), controller.state.value.results!!.tracks.map { it.id })
        assertFalse(controller.state.value.isSearching)
    }

    @Test
    fun enterRunsImmediatelyAndFlushesPendingDebounce() = withScope { scope ->
        var calls = 0
        val controller = SearchController(scope, { q -> calls++; results(q) }, debounceMs = 5_000)
        controller.onQueryChange("hukum")
        controller.submitNow()
        waitFor(timeoutMs = 1_000) { controller.state.value.results != null }
        assertEquals(1, calls)
        assertEquals("hukum", controller.state.value.submittedQuery)

        // Pressing Enter again on the already-completed query must not duplicate the request.
        controller.submitNow()
        delay(100)
        assertEquals(1, calls)
    }

    @Test
    fun clearReturnsToHomeAndCancelsPendingWork() = withScope { scope ->
        var calls = 0
        val controller = SearchController(scope, { q -> calls++; results(q) }, debounceMs = 80)
        controller.onQueryChange("attention")
        delay(20)
        controller.clear()
        delay(200)
        val state = controller.state.value
        assertEquals("", state.query)
        assertNull(state.results)
        assertNull(state.submittedQuery)
        assertNull(state.error)
        assertFalse(state.isSearching)
        assertEquals(0, calls)
    }

    @Test
    fun clearDuringInFlightRequestDropsLateResult() = withScope { scope ->
        val controller = SearchController(
            scope,
            { q ->
                withContext(NonCancellable) { delay(120) }
                results(q)
            },
            debounceMs = 10,
        )
        controller.onQueryChange("hukum")
        delay(40)
        assertTrue(controller.state.value.isSearching)
        controller.clear()
        delay(220)
        assertNull(controller.state.value.results)
        assertFalse(controller.state.value.isSearching)
    }

    @Test
    fun errorIsExposedAndRetryRecovers() = withScope { scope ->
        var attempts = 0
        val controller = SearchController(
            scope,
            { q ->
                attempts++
                if (attempts == 1) throw IllegalStateException("network down")
                results(q)
            },
            debounceMs = 20,
        )
        controller.onQueryChange("hukum")
        waitFor { controller.state.value.error != null }
        val failed = controller.state.value
        assertEquals("network down", failed.error)
        assertNull(failed.results)
        assertFalse(failed.isSearching)

        controller.retry()
        waitFor { controller.state.value.results != null }
        assertNull(controller.state.value.error)
        assertEquals("hukum", controller.state.value.submittedQuery)
        assertEquals(2, attempts)
    }

    @Test
    fun emptyQueryStaysOnHomeWithoutSearching() = withScope { scope ->
        var calls = 0
        val controller = SearchController(scope, { q -> calls++; results(q) }, debounceMs = 20)
        controller.onQueryChange("   ")
        controller.submitNow()
        delay(100)
        assertEquals(0, calls)
        assertNotNull(controller.state.value)
        assertEquals("   ", controller.state.value.query)
        assertFalse(controller.state.value.isSearching)
        assertNull(controller.state.value.results)
    }
}
