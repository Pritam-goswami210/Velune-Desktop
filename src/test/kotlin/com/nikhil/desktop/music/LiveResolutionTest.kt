package com.nikhil.desktop.music

import kotlinx.coroutines.runBlocking
import java.net.URI
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Opt-in live test for search + stream resolution through the real InnerTube gateway.
 * Run: set VELUNE_LIVE=true then `gradlew :desktop:test --tests "*LiveResolutionTest*"`.
 * Prints no URLs, tokens or cookies — only client names, host and status.
 */
class LiveResolutionTest {

    @Test
    fun searchThenResolveRealStream() = runBlocking {
        if (System.getenv("VELUNE_LIVE") != "true") {
            println("[live] skipped: set VELUNE_LIVE=true to run")
            return@runBlocking
        }
        val repository = MusicRepository()
        val results = repository.search("never gonna give you up")
        println("[live] search tracks=${results.tracks.size}")
        assertTrue(results.tracks.isNotEmpty(), "search returned no songs")
        val track = results.tracks.first()
        println("[live] track id=${track.id} durationMs=${track.durationMs} artists=${track.artists.size}")

        val resolved = repository.resolveStreamUrl(track)
        val host = runCatching { URI(resolved.streamUrl).host }.getOrNull()
        println(
            "[live] resolved client=${resolved.clientName} host=$host " +
                "scheme=${resolved.streamUrl.substringBefore("://").substringBefore(':')} " +
                "ua=${resolved.userAgent.take(32)} len=${resolved.contentLength} " +
                "origin=${resolved.origin} referer=${resolved.referer} " +
                "ttlMs=${resolved.expiresAtMs - System.currentTimeMillis()}",
        )
        assertTrue(resolved.streamUrl.startsWith("http"), "resolved URL is not http(s)")
        assertTrue((resolved.contentLength ?: 0L) > 0L, "resolved stream has no content length")

        val cached = repository.resolveStreamUrl(track)
        println("[live] cache hit=${cached.streamUrl == resolved.streamUrl}")
        assertTrue(cached.streamUrl == resolved.streamUrl, "second resolve should be served from cache")
        Unit
    }
}
