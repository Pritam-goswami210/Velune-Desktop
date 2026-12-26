package com.nikhil.desktop.ui

import com.nikhil.desktop.music.MusicSearchResults
import com.nikhil.desktop.model.DesktopTrack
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

/** Loading -> success / empty / error transitions with cleanup guarantees for search. */
class LoadingLifecycleTest {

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
    fun loadingBecomesEmptyResultsWithoutStuckFlag() = withScope { scope ->
        val controller = SearchController(scope, { _ -> results() }, debounceMs = 10)
        controller.onQueryChange("zzzz")
        assertTrue(controller.state.value.isSearching)
        waitFor { !controller.state.value.isSearching }
        val state = controller.state.value
        assertNull(state.error)
        assertEquals("zzzz", state.submittedQuery)
        assertTrue(state.results!!.tracks.isEmpty())
    }

    @Test
    fun retryEntersLoadingAgainAndReplacesFailure() = withScope { scope ->
        val gate = CompletableDeferred<Unit>()
        var attempts = 0
        val controller = SearchController(
            scope,
            { q ->
                attempts++
                if (attempts == 1) throw IllegalStateException("offline")
                gate.await()
                results(q)
            },
            debounceMs = 10,
        )
        controller.onQueryChange("hukum")
        waitFor { controller.state.value.error != null }
        assertFalse(controller.state.value.isSearching)

        controller.retry()
        assertTrue(controller.state.value.isSearching, "retry must show loading immediately")
        assertNull(controller.state.value.error, "stale error must clear while retrying")
        gate.complete(Unit)
        waitFor { controller.state.value.results != null }
        assertFalse(controller.state.value.isSearching)
        assertNull(controller.state.value.error)
        assertEquals(2, attempts)
    }

    @Test
    fun navigatingAwayWhileLoadingClearsSearchState() = withScope { scope ->
        val controller = SearchController(
            scope,
            { q ->
                delay(90)
                results(q)
            },
            debounceMs = 10,
        )
        controller.onQueryChange("hukum")
        waitFor { controller.state.value.isSearching }
        controller.clear()
        runBlocking { delay(150) }
        val state = controller.state.value
        assertFalse(state.isSearching)
        assertNull(state.results)
        assertNull(state.submittedQuery)
        assertNull(state.error)
    }
}
