package com.nikhil.desktop.music

import com.nikhil.yt.innertube.YouTube
import com.nikhil.yt.innertube.models.YouTubeClient
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

/** Opt-in diagnostic: checks which InnerTube clients currently return direct/ciphered audio URLs. */
class ClientProbeDiagTest {
    @Test
    fun probeClients() = runBlocking {
        if (System.getenv("VELUNE_LIVE") != "true") return@runBlocking
        YouTube.visitorData = YouTube.visitorData().getOrNull()
        val search = YouTube.search("never gonna give you up", YouTube.SearchFilter.FILTER_SONG).getOrNull()
        val song = search?.items?.firstOrNull() as? com.nikhil.yt.innertube.models.SongItem ?: return@runBlocking
        val sig = com.nikhil.yt.innertube.pages.NewPipeUtils.getSignatureTimestamp(song.id).getOrNull()
        val clients = listOf(
            YouTubeClient.MOBILE,
            YouTubeClient.ANDROID_MUSIC,
            YouTubeClient.ANDROID_VR_NO_AUTH,
            YouTubeClient.ANDROID_VR_1_61_48,
            YouTubeClient.ANDROID_VR_1_43_32,
            YouTubeClient.IOS,
            YouTubeClient.IOS_MUSIC,
            YouTubeClient.IPADOS,
            YouTubeClient.ANDROID_CREATOR,
            YouTubeClient.ANDROID_TESTSUITE,
            YouTubeClient.ANDROID_UNPLUGGED,
            YouTubeClient.VISIONOS,
            YouTubeClient.TVHTML5,
            YouTubeClient.TVHTML5_SIMPLY_EMBEDDED_PLAYER,
            YouTubeClient.WEB,
            YouTubeClient.WEB_CREATOR,
            YouTubeClient.WEB_REMIX,
            YouTubeClient.MWEB,
            YouTubeClient.WEB_EMBEDDED,
            YouTubeClient.WEB_SAFARI,
        )
        for (client in clients) {
            val ts = if (client.useSignatureTimestamp) sig else null
            val res = runCatching { YouTube.player(song.id, null, client, ts).getOrThrow() }
            res.onSuccess { pr ->
                val adaptive = pr.streamingData?.adaptiveFormats.orEmpty()
                val audio = adaptive.filter { it.isAudio }
                println(
                    "[probe] ${client.clientName}/${client.clientVersion} status=${pr.playabilityStatus.status} " +
                        "reason=${pr.playabilityStatus.reason?.take(60)} audio=${audio.size} " +
                        "direct=${audio.count { it.url != null }} cipher=${audio.count { it.signatureCipher != null || it.cipher != null }} " +
                        "expires=${pr.streamingData?.expiresInSeconds}",
                )
            }.onFailure { e ->
                println("[probe] ${client.clientName}/${client.clientVersion} FAILED ${e::class.simpleName}: ${e.message?.take(80)}")
            }
        }
        Unit
    }
}
