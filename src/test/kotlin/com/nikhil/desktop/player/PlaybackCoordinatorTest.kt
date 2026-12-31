package com.nikhil.desktop.player

import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.music.MusicRepository
import com.nikhil.desktop.music.YouTubeGateway
import com.nikhil.yt.innertube.YouTube
import com.nikhil.yt.innertube.models.YouTubeClient
import com.nikhil.yt.innertube.models.response.PlayerResponse
import com.nikhil.yt.innertube.pages.SearchResult
import com.nikhil.yt.innertube.pages.NewPipeUtils
import com.nikhil.desktop.storage.VeluneStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Coordinator behaviour that is independent of LibVLC (no audio engine available):
 * queue updates, error surfacing and repeat-one replay decision.
 */
class PlaybackCoordinatorTest {

    private class NoopGateway : YouTubeGateway {
        override suspend fun search(query: String, filter: YouTube.SearchFilter): Result<SearchResult> =
            Result.failure(IllegalStateException("unused"))
        override suspend fun searchContinuation(continuation: String): Result<SearchResult> =
            Result.failure(IllegalStateException("unused"))
        override suspend fun playlistTracks(playlistId: String): Result<List<DesktopTrack>> =
            Result.failure(IllegalStateException("unused"))
        override suspend fun player(
            videoId: String,
            client: YouTubeClient,
            signatureTimestamp: Int?,
            poToken: String?,
        ): Result<PlayerResponse> = Result.failure(IllegalStateException("unused"))
        override fun signatureTimestamp(videoId: String): Int? = null
        override fun streamUrl(
            format: PlayerResponse.StreamingData.Format,
            videoId: String,
            client: YouTubeClient,
        ): Result<String> = Result.failure(IllegalStateException("unused"))
        override suspend fun visitorData(): Result<String> = Result.failure(IllegalStateException("unused"))
    }

    private fun track(id: String) = DesktopTrack(
        id = id,
        title = "Track $id",
        artists = listOf(DesktopTrack.DesktopArtist(id = "a", name = "Artist")),
    )

    private fun fixture(): Triple<PlaybackCoordinator, QueueManager, MutableList<String?>> {
        val dir = Files.createTempDirectory("velune-coord-test")
        val store = VeluneStore.open(dir.resolve("library.json"))
        val queue = QueueManager()
        val errors = mutableListOf<String?>()
        val previousVisitor = YouTube.visitorData
        YouTube.visitorData = "test-visitor"
        val coordinator = PlaybackCoordinator(
            repository = MusicRepository(gateway = NoopGateway()),
            queue = queue,
            store = store,
            controllerProvider = { null },
            scope = CoroutineScope(Dispatchers.Unconfined),
            onError = { errors += it },
        )
        return Triple(coordinator, queue, errors)
    }

    @Test
    fun playTrackSetsQueueContextAndReportsMissingEngine() {
        val (coordinator, queue, errors) = fixture()
        try {
            val a = track("a")
            val b = track("b")
            coordinator.playTrack(b, listOf(a, b))
            assertEquals(listOf("a", "b"), queue.queue.value.map { it.id })
            assertEquals("b", queue.currentTrack?.id)
            assertEquals(1, queue.currentIndex.value)
            assertEquals(listOf(null, "Playback failed: audio engine is not ready yet."), errors)
        } finally {
            YouTube.visitorData = "test-visitor"
        }
    }

    @Test
    fun playTrackWithoutContextUsesSingleTrackQueue() {
        val (coordinator, queue, errors) = fixture()
        try {
            coordinator.playTrack(track("solo"))
            assertEquals(listOf("solo"), queue.queue.value.map { it.id })
            assertEquals(0, queue.currentIndex.value)
            assertNotNull(errors.last())
        } finally {
            YouTube.visitorData = "test-visitor"
        }
    }

    @Test
    fun skipNextAdvancesQueueAndSkipPreviousReturns() {
        val (coordinator, queue, errors) = fixture()
        try {
            val a = track("a")
            val b = track("b")
            queue.setQueue(listOf(a, b), 0)
            coordinator.skipNext()
            assertEquals("b", queue.currentTrack?.id)
            assertEquals("Playback failed: audio engine is not ready yet.", errors.last())

            coordinator.skipPrevious()
            assertEquals("a", queue.currentTrack?.id)
        } finally {
            YouTube.visitorData = "test-visitor"
        }
    }

    @Test
    fun skipNextAtEndWithRepeatOffLeavesCurrentTrack() {
        val (coordinator, queue, errors) = fixture()
        try {
            val a = track("a")
            queue.setQueue(listOf(a), 0)
            coordinator.skipNext()
            assertEquals("a", queue.currentTrack?.id)
            // skipNext returned before playCurrent, so no new error was raised.
            assertEquals(emptyList(), errors)
        } finally {
            YouTube.visitorData = "test-visitor"
        }
    }

    @Test
    fun finishedWithRepeatOffAndNoNextStopsWithoutRestarting() {
        val (coordinator, queue, errors) = fixture()
        try {
            queue.setQueue(listOf(track("a")), 0)
            coordinator.onFinished()
            assertEquals("a", queue.currentTrack?.id)
            assertEquals(emptyList(), errors)
        } finally {
            YouTube.visitorData = "test-visitor"
        }
    }

    @Test
    fun finishedWithRepeatOneReplaysCurrentTrack() {
        val (coordinator, queue, errors) = fixture()
        try {
            queue.setQueue(listOf(track("a")), 0)
            queue.setRepeatMode(RepeatMode.ONE)
            coordinator.onFinished()
            assertEquals("a", queue.currentTrack?.id)
            assertEquals("Playback failed: audio engine is not ready yet.", errors.last())
        } finally {
            YouTube.visitorData = "test-visitor"
        }
    }

    @Test
    fun finishedWithNextTrackAdvances() {
        val (coordinator, queue, errors) = fixture()
        try {
            queue.setQueue(listOf(track("a"), track("b")), 0)
            coordinator.onFinished()
            assertEquals("b", queue.currentTrack?.id)
            assertEquals("Playback failed: audio engine is not ready yet.", errors.last())
        } finally {
            YouTube.visitorData = "test-visitor"
        }
    }

    @Test
    fun playbackErrorWithoutCurrentTrackIsIgnored() {
        val (coordinator, queue, errors) = fixture()
        try {
            coordinator.onPlaybackError()
            assertEquals(emptyList(), errors)
            assertNull(queue.currentTrack)
        } finally {
            YouTube.visitorData = "test-visitor"
        }
    }

    @Test
    fun togglePlayPauseWithoutEngineIsNoOp() {
        val (coordinator, queue, errors) = fixture()
        try {
            queue.setQueue(listOf(track("a")), 0)
            // Without an engine togglePlayPause returns early without touching state or errors.
            coordinator.togglePlayPause()
            assertEquals("a", queue.currentTrack?.id)
            assertEquals(emptyList(), errors)
        } finally {
            YouTube.visitorData = "test-visitor"
        }
    }
}
