package com.nikhil.desktop.music

import com.nikhil.yt.innertube.YouTube
import com.nikhil.yt.innertube.models.YouTubeClient
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

/**
 * Opt-in live diagnostic for YouTube Music stream resolution (requires network).
 * Run: `$env:VELUNE_LIVE="true"` then `gradlew :desktop:test --tests "*StreamDiagnosticTest*"`.
 * Findings are reported to stdout; no tokens/cookies are printed.
 */
class StreamDiagnosticTest {

    @Test
    fun diagnose() = runBlocking {
        if (System.getenv("VELUNE_LIVE") != "true") {
            println("[diag] skipped: set VELUNE_LIVE=true to run live network diagnostics")
            return@runBlocking
        }
        val vd = YouTube.visitorData().getOrNull()
        println("[diag] visitorData fetched: ${vd != null} (len=${vd?.length ?: 0})")
        YouTube.visitorData = vd

        val search = YouTube.search("never gonna give you up", YouTube.SearchFilter.FILTER_SONG)
        println("[diag] search success=${search.isSuccess} err=${search.exceptionOrNull()?.message}")
        val song = search.getOrNull()?.items?.firstOrNull() as? com.nikhil.yt.innertube.models.SongItem
        println("[diag] first song: ${song?.id} ${song?.title}")
        val videoId = song?.id ?: run {
            println("[diag] no song -> abort")
            return@runBlocking
        }

        val clients = listOf(
            YouTubeClient.WEB_REMIX,
            YouTubeClient.IOS,
            YouTubeClient.ANDROID_MUSIC,
            YouTubeClient.MOBILE,
            YouTubeClient.TVHTML5_SIMPLY_EMBEDDED_PLAYER,
            YouTubeClient.WEB,
        )
        for (client in clients) {
            val res = runCatching { YouTube.player(videoId, null, client).getOrThrow() }
            res.onSuccess { pr ->
                val adaptive = pr.streamingData?.adaptiveFormats?.count { it.isAudio } ?: -1
                val formats = pr.streamingData?.formats?.count { it.isAudio } ?: -1
                val first = pr.streamingData?.adaptiveFormats?.firstOrNull { it.isAudio }
                println("[diag] client=${client.clientName} status=${pr.playabilityStatus.status} reason=${pr.playabilityStatus.reason} adaptiveAudio=$adaptive formatsAudio=$formats firstAudioUrl=${first?.url != null} cipher=${first?.signatureCipher != null || first?.cipher != null} mime=${first?.mimeType} bitrate=${first?.bitrate} expires=${pr.streamingData?.expiresInSeconds}")
            }.onFailure { e ->
                println("[diag] client=${client.clientName} FAILED: ${e::class.simpleName}: ${e.message}")
            }
        }
    }
}
