package com.nikhil.desktop.music

import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.yt.innertube.PlaybackAuthState
import com.nikhil.yt.innertube.YouTube
import com.nikhil.yt.innertube.models.Album
import com.nikhil.yt.innertube.models.Artist
import com.nikhil.yt.innertube.models.PlaylistItem
import com.nikhil.yt.innertube.models.ResponseContext
import com.nikhil.yt.innertube.models.SongItem
import com.nikhil.yt.innertube.models.YouTubeClient
import com.nikhil.yt.innertube.models.response.PlayerResponse
import com.nikhil.yt.innertube.pages.SearchResult
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MusicRepositoryTest {

    private lateinit var gateway: FakeGateway
    private var previousVisitor: String? = null

    @BeforeTest
    fun setUp() {
        gateway = FakeGateway()
        previousVisitor = YouTube.visitorData
        YouTube.visitorData = "test-visitor"
    }

    @AfterTest
    fun tearDown() {
        YouTube.visitorData = previousVisitor
    }

    private fun track(id: String = "vid1", durationMs: Long = 200_000) = DesktopTrack(
        id = id,
        title = "Test Song",
        artists = listOf(DesktopTrack.DesktopArtist("ar1", "Artist")),
        durationMs = durationMs,
    )

    private fun repository(
        auth: PlaybackAuthState = PlaybackAuthState(),
        clock: () -> Long = { 1_000_000L },
        probe: (StreamProbe) -> Boolean = { true },
    ) = MusicRepository(
        gateway = gateway,
        authState = { auth },
        clock = clock,
        probe = probe,
    )

    // ---- search / mapping ----

    @Test
    fun searchMapsSongsAndSkipsOtherResultTypes() = runBlocking {
        val song = SongItem(
            id = "v1",
            title = "Song One",
            artists = listOf(Artist(id = "AR1", name = "Artist One"), Artist(id = null, name = "Guest")),
            album = Album(name = "Album One", id = "MPREb_1"),
            duration = 215,
            thumbnail = "https://thumb/v1",
            explicit = true,
            setVideoId = "set-1",
        )
        val playlist = PlaylistItem(
            id = "PL1",
            title = "Playlist",
            author = null,
            songCountText = "10 songs",
            thumbnail = null,
            playEndpoint = null,
            shuffleEndpoint = null,
            radioEndpoint = null,
        )
        val album = com.nikhil.yt.innertube.models.AlbumItem(
            browseId = "MPREb_1",
            playlistId = "OLAK5uy_1",
            title = "Album One",
            artists = listOf(Artist(id = "AR1", name = "Artist One")),
            year = 2024,
            thumbnail = "https://thumb/album",
        )
        val artist = com.nikhil.yt.innertube.models.ArtistItem(
            id = "UC1",
            title = "Artist One",
            thumbnail = "https://thumb/artist",
            shuffleEndpoint = null,
            radioEndpoint = null,
        )
        gateway.searchHandler = { filter ->
            when (filter) {
                YouTube.SearchFilter.FILTER_SONG ->
                    Result.success(SearchResult(items = listOf(song, playlist), continuation = "cont-1"))
                YouTube.SearchFilter.FILTER_ALBUM -> Result.success(SearchResult(items = listOf(album, song)))
                YouTube.SearchFilter.FILTER_ARTIST -> Result.success(SearchResult(items = listOf(artist, song)))
                YouTube.SearchFilter.FILTER_FEATURED_PLAYLIST -> Result.success(SearchResult(items = listOf(playlist)))
                YouTube.SearchFilter.FILTER_COMMUNITY_PLAYLIST -> Result.success(SearchResult(items = listOf(playlist)))
                else -> Result.success(SearchResult(items = emptyList()))
            }
        }

        val result = repository().search("  test query  ")

        assertEquals(5, gateway.searchCalls)
        assertEquals("test query", gateway.lastSearchQuery)
        assertEquals(result.tracks.size, 1)
        assertEquals("cont-1", result.continuation)
        assertEquals(listOf("MPREb_1"), result.albums.map { it.browseId })
        assertEquals("Artist One", result.albums.single().artistName)
        assertEquals(2024, result.albums.single().year)
        assertEquals(listOf("UC1"), result.artists.map { it.id })
        assertEquals(listOf("PL1"), result.playlists.map { it.id })
        assertEquals("10 songs", result.playlists.single().songCountText)
        assertTrue(result.failedCategories.isEmpty())
        val mapped = result.tracks.single()
        assertEquals("v1", mapped.id)
        assertEquals("Song One", mapped.title)
        assertEquals(listOf("Artist One", "Guest"), mapped.artists.map { it.name })
        assertEquals("AR1", mapped.artists.first().id)
        assertEquals("Album One", mapped.album?.title)
        assertEquals("MPREb_1", mapped.album?.id)
        assertEquals(215_000L, mapped.durationMs)
        assertEquals("https://thumb/v1", mapped.thumbnailUrl)
        assertTrue(mapped.explicit)
        assertEquals("set-1", mapped.setVideoId)
    }

    @Test
    fun blankSearchDoesNotHitTheNetwork() = runBlocking {
        val result = repository().search("   ")
        assertTrue(result.tracks.isEmpty())
        assertNull(result.continuation)
        assertEquals(0, gateway.searchCalls)
    }

    @Test
    fun searchFailureIsSurfacedAsStreamResolutionException() = runBlocking {
        gateway.search = Result.failure(IllegalStateException("boom"))
        val e = assertFailsWith<StreamResolutionException> { repository().search("x") }
        assertTrue(e.message!!.contains("search failed", ignoreCase = true))
        assertTrue(e.message!!.contains("boom"))
        // Coroutine stack-trace recovery may wrap the thrown exception, so inspect the chain.
        val root = generateSequence<Throwable>(e) { it.cause }.firstOrNull { it is IllegalStateException }
        assertEquals("boom", root?.message)
    }

    @Test
    fun searchWithoutDurationKeepsUnknownDuration() = runBlocking {
        val song = SongItem(id = "v1", title = "T", artists = emptyList(), duration = null, thumbnail = "t")
        gateway.search = Result.success(SearchResult(items = listOf(song)))
        val mapped = repository().search("q").tracks.single()
        assertEquals(-1L, mapped.durationMs)
    }

    @Test
    fun partialCategoryFailureIsReportedNotSilentlyEmpty() = runBlocking {
        gateway.searchHandler = { filter ->
            if (filter == YouTube.SearchFilter.FILTER_ALBUM) {
                Result.failure(IllegalStateException("albums down"))
            } else if (filter == YouTube.SearchFilter.FILTER_SONG) {
                Result.success(SearchResult(items = listOf(SongItem(id = "v1", title = "Song", artists = emptyList(), thumbnail = "t"))))
            } else {
                Result.success(SearchResult(items = emptyList()))
            }
        }
        val result = repository().search("q")
        assertEquals(listOf("v1"), result.tracks.map { it.id })
        assertEquals(listOf("Albums"), result.failedCategories)
    }

    @Test
    fun duplicateResultsAreDroppedPerCategory() = runBlocking {
        val song = SongItem(id = "v1", title = "Song", artists = emptyList(), thumbnail = "t")
        gateway.searchHandler = { filter ->
            if (filter == YouTube.SearchFilter.FILTER_SONG) {
                Result.success(SearchResult(items = listOf(song, song)))
            } else {
                Result.success(SearchResult(items = emptyList()))
            }
        }
        assertEquals(listOf("v1"), repository().search("q").tracks.map { it.id })
    }

    @Test
    fun searchContinuationMapsNextSongPageAndNextToken() = runBlocking {
        gateway.continuationHandler = { token ->
            assertEquals("cont-1", token)
            Result.success(
                SearchResult(
                    items = listOf(
                        SongItem(id = "v2", title = "Song Two", artists = emptyList(), thumbnail = "t"),
                        SongItem(id = "v2", title = "Duplicate", artists = emptyList(), thumbnail = "t"),
                        SongItem(id = "v3", title = "Song Three", artists = emptyList(), thumbnail = "t"),
                    ),
                    continuation = "cont-2",
                ),
            )
        }
        val result = repository().searchContinuation("  cont-1  ")
        assertEquals(listOf("v2", "v3"), result.tracks.map { it.id })
        assertEquals("cont-2", result.continuation)
    }

    @Test
    fun searchContinuationBlankSkipsNetworkAndFailureIsSurfaced() = runBlocking {
        assertTrue(repository().searchContinuation("   ").tracks.isEmpty())
        assertEquals(0, gateway.continuationCalls)
        gateway.continuationHandler = { Result.failure(IllegalStateException("unavailable")) }
        val e = assertFailsWith<StreamResolutionException> { repository().searchContinuation("cont-1") }
        assertTrue(e.message!!.contains("load more", ignoreCase = true))
    }

    @Test
    fun playlistTracksResolvesAndDedupesRealTracks() = runBlocking {
        gateway.playlistHandler = { id ->
            Result.success(
                listOf(
                    DesktopTrack(id = "$id-1", title = "One", artists = emptyList()),
                    DesktopTrack(id = "$id-1", title = "One", artists = emptyList()),
                    DesktopTrack(id = "$id-2", title = "Two", artists = emptyList()),
                ),
            )
        }
        assertEquals(listOf("PL1-1", "PL1-2"), repository().playlistTracks("PL1").map { it.id })
    }

    @Test
    fun playlistTracksFailureIsSurfaced() = runBlocking {
        gateway.playlistHandler = { Result.failure(IllegalStateException("unavailable")) }
        val e = assertFailsWith<StreamResolutionException> { repository().playlistTracks("PL1") }
        assertTrue(e.message!!.contains("playlist", ignoreCase = true))
    }

    // ---- stream resolution fallback chain ----

    @Test
    fun resolvesViaFirstPlayableFallbackClientWhenNoWebTokens() = runBlocking {
        gateway.playerHandler = { _, client, _, _ ->
            when (client.clientName) {
                "ANDROID" -> Result.success(response("UNPLAYABLE", "The page needs to be reloaded."))
                "ANDROID_MUSIC" -> Result.success(ok(listOf(format(140, 128_000)), expires = 3600))
                else -> Result.failure(IllegalStateException("unexpected client ${client.clientName}"))
            }
        }
        val probes = mutableListOf<StreamProbe>()
        val resolved = repository(probe = { probes += it; true }).resolveStreamUrl(track())

        assertEquals("ANDROID_MUSIC", resolved.clientName)
        assertEquals("https://media.test/140", resolved.streamUrl)
        assertEquals(YouTubeClient.ANDROID_MUSIC.userAgent, resolved.userAgent)
        assertNull(resolved.origin)
        assertNull(resolved.referer)
        assertEquals(1_000_000L + 3_540_000L, resolved.expiresAtMs)
        assertEquals(1000L, resolved.contentLength)
        assertEquals(listOf("VISIONOS", "ANDROID", "ANDROID_MUSIC"), gateway.playerCalls.map { it.second })
        assertEquals(1, gateway.signatureCalls) // signature timestamp cached across clients
        val probe = probes.single()
        assertEquals(resolved.streamUrl, probe.url)
        assertEquals(YouTubeClient.ANDROID_MUSIC.userAgent, probe.userAgent)
    }

    @Test
    fun webClientsAreNeverTriedWithoutConfiguredTokens() = runBlocking {
        gateway.playerHandler = { _, _, _, _ ->
            Result.success(response("UNPLAYABLE", "Video unavailable"))
        }
        val repo = repository(PlaybackAuthState())
        val e = assertFailsWith<StreamResolutionException> { repo.resolveStreamUrl(track()) }
        val tried = gateway.playerCalls.map { it.second }
        assertEquals(
            listOf(
                "VISIONOS", "ANDROID", "ANDROID_MUSIC", "ANDROID_VR", "IOS", "IOS_MUSIC",
                "ANDROID_VR", "ANDROID_VR", "ANDROID_CREATOR", "ANDROID_TESTSUITE",
                "ANDROID_UNPLUGGED", "IOS",
            ),
            tried,
        )
        assertFalse(tried.any { it.startsWith("WEB") })
        assertTrue(e.message!!.contains("No playable audio stream found"))
        assertTrue(e.message!!.contains("UNPLAYABLE"))
        assertTrue(e.message!!.contains("Video unavailable"))
    }

    @Test
    fun webRemixIsTriedFirstAndGetsWebHeadersWhenTokensConfigured() = runBlocking {
        gateway.playerHandler = { _, client, _, _ ->
            when (client.clientName) {
                "WEB_REMIX" -> Result.success(
                    ok(
                        listOf(
                            format(
                                251,
                                160_000,
                                mime = "audio/webm; codecs=\"opus\"",
                                url = "https://stream.test/audio?c=WEB_REMIX&cver=0.0.0&x=1",
                            ),
                        ),
                    ),
                )
                else -> Result.failure(IllegalStateException("should not try ${client.clientName}"))
            }
        }
        val probes = mutableListOf<StreamProbe>()
        val auth = PlaybackAuthState(poTokenPlayer = "player-token", webClientPoTokenEnabled = true)
        val resolved = repository(auth = auth, probe = { probes += it; true }).resolveStreamUrl(track())

        assertEquals("WEB_REMIX", resolved.clientName)
        assertEquals(listOf("WEB_REMIX"), gateway.playerCalls.map { it.second })
        assertEquals(YouTubeClient.USER_AGENT_WEB, resolved.userAgent)
        assertEquals(YouTubeClient.ORIGIN_YOUTUBE_MUSIC, resolved.origin)
        assertEquals(YouTubeClient.REFERER_YOUTUBE_MUSIC, resolved.referer)
        assertTrue(resolved.streamUrl.contains("cver=${YouTubeClient.WEB_REMIX.clientVersion}"))
        assertFalse(resolved.streamUrl.contains("cver=0.0.0"))
        assertTrue(resolved.streamUrl.contains("x=1"))
        val probe = probes.single()
        assertEquals(YouTubeClient.ORIGIN_YOUTUBE_MUSIC, probe.origin)
        assertEquals(YouTubeClient.REFERER_YOUTUBE_MUSIC, probe.referer)
    }

    @Test
    fun webEnabledButOnlyGvsTokenFallsBackToNonWebClients() = runBlocking {
        gateway.playerHandler = { _, client, _, _ ->
            when (client.clientName) {
                "ANDROID" -> Result.success(ok(listOf(format(140, 128_000))))
                else -> Result.success(response("UNPLAYABLE", "Video unavailable"))
            }
        }
        val auth = PlaybackAuthState(poTokenGvs = "gvs-token", webClientPoTokenEnabled = true)
        val resolved = repository(auth = auth).resolveStreamUrl(track())
        assertEquals("ANDROID", resolved.clientName)
        assertFalse(gateway.playerCalls.map { it.second }.any { it.startsWith("WEB") })
    }

    // ---- format selection ----

    @Test
    fun selectsAudioOnlySkipsPreviewsAndPrefersBitrateThenCodec() {
        val formats = listOf(
            format(137, 5_000_000, mime = "video/mp4; codecs=\"avc1\"", width = 1920),
            format(140, 128_000, mime = "audio/mp4; codecs=\"mp4a.40.2\"", approxDurationMs = "200000"),
            format(251, 128_000, mime = "audio/webm; codecs=\"opus\"", approxDurationMs = "200000"),
            format(139, 48_000, mime = "audio/mp4; codecs=\"mp4a.40.5\"", approxDurationMs = "200000"),
            format(999, 160_000, mime = "audio/mp4; codecs=\"mp4a.40.2\"", approxDurationMs = "30000"),
        )
        val repo = repository()
        val selected = repo.selectAudioFormats(ok(formats, expires = 100), expectedDurationMs = 200_000)
        assertEquals(listOf(251, 140, 139), selected.map { it.itag })
    }

    @Test
    fun previewFilterOnlyAppliesToLongExpectedTracks() {
        val formats = listOf(
            format(140, 128_000, approxDurationMs = "30000"),
            format(139, 48_000, approxDurationMs = "200000"),
        )
        val repo = repository()
        // Unknown/short expected duration: no preview filtering.
        assertEquals(listOf(140, 139), repo.selectAudioFormats(ok(formats), expectedDurationMs = -1).map { it.itag })
        assertEquals(listOf(140, 139), repo.selectAudioFormats(ok(formats), expectedDurationMs = 50_000).map { it.itag })
        // Long expected track: the 30s format is treated as a preview and skipped.
        assertEquals(listOf(139), repo.selectAudioFormats(ok(formats), expectedDurationMs = 200_000).map { it.itag })
    }

    @Test
    fun responseWithoutStreamingDataHasNoFormats() {
        val repo = repository()
        assertTrue(repo.selectAudioFormats(response("UNPLAYABLE", "nope")).isEmpty())
        assertTrue(repo.selectAudioFormats(ok(emptyList())).isEmpty())
    }

    @Test
    fun formatWithoutDirectOrCipherUrlIsIgnored() {
        val formats = listOf(
            format(140, 128_000, url = null),
            format(139, 64_000, url = null, cipher = "s=abc"),
        )
        val selected = repository().selectAudioFormats(ok(formats))
        assertEquals(listOf(139), selected.map { it.itag })
    }

    @Test
    fun cipheredFormatsUseGatewayStreamUrlAndPatchClientVersion() = runBlocking {
        val ciphered = format(140, 128_000, url = null, cipher = "c=abc")
        gateway.playerHandler = { _, client, _, _ ->
            if (client.clientName == "ANDROID") Result.success(ok(listOf(ciphered))) else Result.failure(IllegalStateException())
        }
        gateway.streamHandler = { _, _, _ ->
            Result.success("https://stream.test/ciphered?c=ANDROID&cver=old&pot=abc")
        }
        val resolved = repository().resolveStreamUrl(track())
        assertEquals(listOf(140 to "ANDROID"), gateway.streamCalls)
        assertEquals(
            "https://stream.test/ciphered?c=ANDROID&cver=${YouTubeClient.MOBILE.clientVersion}&pot=abc",
            resolved.streamUrl,
        )
        assertEquals(YouTubeClient.MOBILE.userAgent, resolved.userAgent)
    }

    @Test
    fun rejectedStreamUrlFallsBackToNextFormat() = runBlocking {
        val first = format(140, 128_000, url = "https://media.test/first")
        val second = format(139, 64_000, url = "https://media.test/second")
        gateway.playerHandler = { _, client, _, _ ->
            if (client.clientName == "ANDROID") Result.success(ok(listOf(first, second))) else Result.success(response("UNPLAYABLE", "x"))
        }
        val probes = mutableListOf<StreamProbe>()
        val resolved = repository(probe = { probes += it; it.url.endsWith("/second") }).resolveStreamUrl(track())
        assertEquals("https://media.test/second", resolved.streamUrl)
        assertEquals(listOf(first.url, second.url), probes.map { it.url })
    }

    @Test
    fun gatewayStreamUrlFailureFallsBackToNextFormat() = runBlocking {
        val first = format(140, 128_000, url = null, cipher = "c1")
        val second = format(139, 64_000, url = null, cipher = "c2")
        gateway.playerHandler = { _, client, _, _ ->
            if (client.clientName == "ANDROID") Result.success(ok(listOf(first, second))) else Result.success(response("UNPLAYABLE", "x"))
        }
        gateway.streamHandler = { format, _, _ ->
            if (format.itag == 140) Result.failure(IllegalStateException("decipher failed"))
            else Result.success("https://media.test/second?c=ANDROID")
        }
        val resolved = repository(probe = { it.url.contains("/second") }).resolveStreamUrl(track())
        assertEquals("https://media.test/second?c=ANDROID", resolved.streamUrl)
        assertEquals(listOf(140 to "ANDROID", 139 to "ANDROID"), gateway.streamCalls)
    }

    @Test
    fun noFormatReachingProbeContinuesToNextClient() = runBlocking {
        val only = format(140, 128_000, url = "https://media.test/only")
        gateway.playerHandler = { _, client, _, _ ->
            when (client.clientName) {
                "ANDROID" -> Result.success(ok(listOf(only)))
                "ANDROID_MUSIC" -> Result.success(ok(listOf(format(139, 64_000, url = "https://media.test/music"))))
                else -> Result.success(response("UNPLAYABLE", "x"))
            }
        }
        val resolved = repository(probe = { it.url.endsWith("/music") }).resolveStreamUrl(track())
        assertEquals("ANDROID_MUSIC", resolved.clientName)
        assertEquals("https://media.test/music", resolved.streamUrl)
    }

    // ---- caching ----

    @Test
    fun cachesUrlUntilExpiryAndSupportsForceRefreshAndInvalidation() = runBlocking {
        var now = 1_000_000L
        gateway.playerHandler = { _, _, _, _ ->
            Result.success(ok(listOf(format(140, 128_000, url = "https://media.test/${now}")), expires = 600))
        }
        val repo = repository(clock = { now })
        val first = repo.resolveStreamUrl(track())
        assertEquals(now + 540_000L, first.expiresAtMs) // expiresIn - 60s safety margin

        val cached = repo.resolveStreamUrl(track())
        assertEquals(first.streamUrl, cached.streamUrl)
        assertEquals(1, gateway.playerCalls.size)
        assertNotNull(repo.cached("vid1"))

        now += 539_000L
        repo.resolveStreamUrl(track())
        assertEquals(1, gateway.playerCalls.size)

        now += 2_000L // past expiry
        val refreshed = repo.resolveStreamUrl(track())
        assertEquals(2, gateway.playerCalls.size)
        assertTrue(refreshed.streamUrl.endsWith("/$now"))

        repo.resolveStreamUrl(track(), forceRefresh = true)
        assertEquals(3, gateway.playerCalls.size)

        repo.invalidateCache("vid1")
        assertNull(repo.cached("vid1"))
        repo.resolveStreamUrl(track())
        assertEquals(4, gateway.playerCalls.size)

        repo.invalidateCache()
        assertNull(repo.cached("vid1"))
        repo.resolveStreamUrl(track())
        assertEquals(5, gateway.playerCalls.size)
    }

    @Test
    fun cacheIsKeyedByVideoId() = runBlocking {
        var now = 1_000_000L
        gateway.playerHandler = { videoId, _, _, _ ->
            Result.success(ok(listOf(format(if (videoId == "a") 140 else 139, 128_000, url = "https://media.test/$videoId"))))
        }
        val repo = repository(clock = { now })
        val a = repo.resolveStreamUrl(track("a"))
        val b = repo.resolveStreamUrl(track("b"))
        assertEquals("https://media.test/a", a.streamUrl)
        assertEquals("https://media.test/b", b.streamUrl)
        assertEquals(2, gateway.playerCalls.size)
    }

    @Test
    fun minimumCacheTtlIsThirtySecondsForVeryShortExpiry() = runBlocking {
        val now = 5_000_000L
        gateway.playerHandler = { _, _, _, _ -> Result.success(ok(listOf(format(140, 128_000)), expires = 10)) }
        val resolved = repository(clock = { now }).resolveStreamUrl(track())
        assertEquals(now + 30_000L, resolved.expiresAtMs)
    }

    // ---- bot detection / backoff ----

    @Test
    fun botDetectionBlocksClientForBackoffWindow() = runBlocking {
        var now = 1_000_000L
        gateway.playerHandler = { _, client, _, _ ->
            when (client.clientName) {
                "ANDROID" -> Result.success(response("LOGIN_REQUIRED", "Sign in to confirm you're not a bot"))
                "ANDROID_MUSIC" -> Result.success(ok(listOf(format(140, 128_000))))
                else -> Result.success(response("UNPLAYABLE", "Video unavailable"))
            }
        }
        val repo = repository(clock = { now })
        assertEquals("ANDROID_MUSIC", repo.resolveStreamUrl(track()).clientName)
        assertEquals(listOf("VISIONOS", "ANDROID", "ANDROID_MUSIC"), gateway.playerCalls.map { it.second })

        repo.invalidateCache()
        now += 5 * 60_000L
        assertEquals("ANDROID_MUSIC", repo.resolveStreamUrl(track()).clientName)
        // Blocked ANDROID was skipped; VISIONOS and ANDROID_MUSIC were asked again.
        assertEquals(
            listOf("VISIONOS", "ANDROID", "ANDROID_MUSIC", "VISIONOS", "ANDROID_MUSIC"),
            gateway.playerCalls.map { it.second },
        )

        repo.invalidateCache()
        now += 6 * 60_000L // now > first attempt + 10 minutes
        assertEquals("ANDROID_MUSIC", repo.resolveStreamUrl(track()).clientName)
        assertEquals(
            listOf(
                "VISIONOS", "ANDROID", "ANDROID_MUSIC",
                "VISIONOS", "ANDROID_MUSIC",
                "VISIONOS", "ANDROID", "ANDROID_MUSIC",
            ),
            gateway.playerCalls.map { it.second },
        )
    }

    @Test
    fun allClientsBotBlockedGivesActionableError() = runBlocking {
        gateway.playerHandler = { _, _, _, _ ->
            Result.success(response("LOGIN_REQUIRED", "Sign in to confirm you're not a bot"))
        }
        val repo = repository()
        val e = assertFailsWith<StreamResolutionException> { repo.resolveStreamUrl(track()) }
        assertTrue(e.message!!.contains("Configure PoTokens"), e.message)
        // Shared client-name keys (ANDROID_VR variants, IOS/IPADOS) are skipped once blocked.
        assertEquals(9, gateway.playerCalls.size)
    }

    @Test
    fun networkErrorsFallThroughToNextClient() = runBlocking {
        gateway.playerHandler = { _, client, _, _ ->
            when (client.clientName) {
                "ANDROID" -> Result.failure(java.io.IOException("timeout"))
                "ANDROID_MUSIC" -> Result.success(ok(listOf(format(140, 128_000))))
                else -> Result.success(response("UNPLAYABLE", "x"))
            }
        }
        val resolved = repository().resolveStreamUrl(track())
        assertEquals("ANDROID_MUSIC", resolved.clientName)
    }

    @Test
    fun loggedInCookieEnablesTvFallbackClient() = runBlocking {
        gateway.playerHandler = { _, client, _, _ ->
            if (client.clientName == "TVHTML5_SIMPLY_EMBEDDED_PLAYER") Result.success(ok(listOf(format(140, 128_000))))
            else Result.success(response("UNPLAYABLE", "Video unavailable"))
        }
        val auth = PlaybackAuthState(cookie = "SAPISID=secret-cookie")
        val resolved = repository(auth = auth).resolveStreamUrl(track())
        assertEquals("TVHTML5_SIMPLY_EMBEDDED_PLAYER", resolved.clientName)
        assertEquals(YouTubeClient.TVHTML5_SIMPLY_EMBEDDED_PLAYER.userAgent, resolved.userAgent)
        assertTrue("TVHTML5_SIMPLY_EMBEDDED_PLAYER" in gateway.playerCalls.map { it.second })
    }

    // ---- validation / session ----

    @Test
    fun blankVideoIdIsRejectedBeforeNetwork() = runBlocking {
        val e = assertFailsWith<StreamResolutionException> { repository().resolveStreamUrl(track(id = " ")) }
        assertTrue(e.message!!.contains("Invalid track id"))
        assertTrue(gateway.playerCalls.isEmpty())
    }

    @Test
    fun visitorDataIsFetchedOnceWhenMissing() = runBlocking {
        YouTube.visitorData = null
        gateway.visitor = Result.success("fresh-visitor")
        gateway.playerHandler = { _, _, _, _ -> Result.success(ok(listOf(format(140, 128_000)))) }
        val repo = repository()
        repo.resolveStreamUrl(track())
        assertEquals("fresh-visitor", YouTube.visitorData)
        assertEquals(1, gateway.visitorCalls)
        repo.resolveStreamUrl(track("vid2")) // cached session, no second visitor fetch
        assertEquals(1, gateway.visitorCalls)
    }

    @Test
    fun failedVisitorDataFetchDoesNotAbortResolution() = runBlocking {
        YouTube.visitorData = null
        gateway.visitor = Result.failure(IllegalStateException("no visitor"))
        gateway.playerHandler = { _, _, _, _ -> Result.success(ok(listOf(format(140, 128_000)))) }
        val resolved = repository().resolveStreamUrl(track())
        assertEquals("https://media.test/140", resolved.streamUrl)
        assertNull(YouTube.visitorData)
        assertEquals(1, gateway.visitorCalls)
    }

    @Test
    fun playerRequestReceivesSignatureTimestampOnlyForClientsThatUseIt() = runBlocking {
        gateway.playerHandler = { _, client, _, _ ->
            if (client.clientName == "ANDROID") Result.success(ok(listOf(format(140, 128_000))))
            else Result.success(response("UNPLAYABLE", "x"))
        }
        repository().resolveStreamUrl(track())
        assertEquals("VISIONOS", gateway.playerArgs.first().clientName)
        assertNull(gateway.playerArgs.first().signatureTimestamp) // VISIONOS does not use it
        val androidCall = gateway.playerArgs.first { it.clientName == "ANDROID" }
        assertEquals(96800, androidCall.signatureTimestamp)
        assertEquals(1, gateway.signatureCalls)
    }

    @Test
    fun nonSignatureClientGetsNullSignatureTimestamp() = runBlocking {
        gateway.playerHandler = { _, client, _, _ ->
            if (client.clientName == "ANDROID_VR") Result.success(ok(listOf(format(140, 128_000))))
            else Result.success(response("UNPLAYABLE", "x"))
        }
        repository().resolveStreamUrl(track())
        val vrCall = gateway.playerArgs.first { it.clientName == "ANDROID_VR" }
        assertNull(vrCall.signatureTimestamp)
        // MOBILE (tried first) resolved the signature timestamp once; ANDROID_VR did not request one.
        assertEquals(1, gateway.signatureCalls)
    }

    // ---- pure helpers ----

    @Test
    fun helperParsingRules() {
        assertEquals(
            "https://x/stream?c=ANDROID&cver=2.0&x=1",
            MusicRepository.patchClientVersion("https://x/stream?c=ANDROID&cver=old&x=1", "2.0"),
        )
        assertEquals("https://x/stream?a=1", MusicRepository.patchClientVersion("https://x/stream?a=1", "2.0"))

        assertEquals(YouTubeClient.USER_AGENT_WEB, MusicRepository.resolveUserAgent("WEB_REMIX"))
        assertEquals(YouTubeClient.USER_AGENT_WEB, MusicRepository.resolveUserAgent("WEB"))
        assertEquals(YouTubeClient.ANDROID_MUSIC.userAgent, MusicRepository.resolveUserAgent("ANDROID_MUSIC"))
        assertEquals(YouTubeClient.ANDROID_VR_NO_AUTH.userAgent, MusicRepository.resolveUserAgent("ANDROID_VR"))
        assertEquals(YouTubeClient.MOBILE.userAgent, MusicRepository.resolveUserAgent("ANDROID"))
        assertEquals(YouTubeClient.IOS.userAgent, MusicRepository.resolveUserAgent("IOS"))
        assertEquals(YouTubeClient.IOS_MUSIC.userAgent, MusicRepository.resolveUserAgent("IOS_MUSIC"))
        assertEquals(YouTubeClient.TVHTML5.userAgent, MusicRepository.resolveUserAgent("TVHTML5"))
        assertEquals("", MusicRepository.resolveUserAgent("SOMETHING_ELSE"))
        assertEquals("", MusicRepository.resolveUserAgent(""))

        assertEquals(
            YouTubeClient.ORIGIN_YOUTUBE_MUSIC to YouTubeClient.REFERER_YOUTUBE_MUSIC,
            MusicRepository.resolveOriginReferer("WEB_REMIX"),
        )
        assertEquals(
            YouTubeClient.ORIGIN_YOUTUBE to YouTubeClient.REFERER_YOUTUBE_TV,
            MusicRepository.resolveOriginReferer("TVHTML5_SIMPLY_EMBEDDED_PLAYER"),
        )
        assertEquals(null to null, MusicRepository.resolveOriginReferer("ANDROID"))

        assertEquals("WEB_REMIX", MusicRepository.queryParam("https://x/y?a=1&c=WEB_REMIX&z=2", "c"))
        assertNull(MusicRepository.queryParam("https://x/y?a=1", "c"))
        assertEquals("ANDROID", MusicRepository.queryParam("not a url &c=ANDROID", "c")) // URI fallback

        assertTrue(MusicRepository.isBotDetection("Sign in to confirm you're not a bot"))
        assertTrue(MusicRepository.isBotDetection("LOGIN_REQUIRED please sign in"))
        assertTrue(MusicRepository.isBotDetection("Please verify you are human"))
        assertFalse(MusicRepository.isBotDetection("The page needs to be reloaded."))
        assertFalse(MusicRepository.isBotDetection("Video unavailable"))
    }

    @Test
    fun probeStreamRejectsNonHttpUrlsWithoutNetwork() {
        assertFalse(MusicRepository.probeStream(StreamProbe("file:///etc/passwd", "")))
        assertFalse(MusicRepository.probeStream(StreamProbe("ftp://example.test/a", "")))
    }

    // ---- fixtures ----

    private fun format(
        itag: Int,
        bitrate: Int,
        mime: String = "audio/mp4; codecs=\"mp4a.40.2\"",
        url: String? = "https://media.test/$itag",
        width: Int? = null,
        cipher: String? = null,
        approxDurationMs: String? = null,
        sampleRate: Int? = 44_100,
    ) = PlayerResponse.StreamingData.Format(
        itag = itag,
        url = url,
        mimeType = mime,
        bitrate = bitrate,
        width = width,
        height = if (width != null) 1080 else null,
        contentLength = 1000L,
        quality = "medium",
        fps = null,
        qualityLabel = null,
        averageBitrate = bitrate,
        audioQuality = "AUDIO_QUALITY_MEDIUM",
        approxDurationMs = approxDurationMs,
        audioSampleRate = sampleRate,
        audioChannels = 2,
        loudnessDb = null,
        lastModified = null,
        signatureCipher = cipher,
        cipher = null,
    )

    private fun response(status: String, reason: String? = null) = PlayerResponse(
        responseContext = ResponseContext(visitorData = null, serviceTrackingParams = null),
        playabilityStatus = PlayerResponse.PlayabilityStatus(status = status, reason = reason),
        playerConfig = null,
        streamingData = null,
        videoDetails = null,
        playbackTracking = null,
    )

    private fun ok(formats: List<PlayerResponse.StreamingData.Format>, expires: Int = 3600) = response("OK").copy(
        streamingData = PlayerResponse.StreamingData(
            formats = null,
            adaptiveFormats = formats,
            expiresInSeconds = expires,
        ),
    )

    private class FakeGateway : YouTubeGateway {
        var search: Result<SearchResult> = Result.failure(IllegalStateException("search not configured"))
        var searchHandler: ((YouTube.SearchFilter) -> Result<SearchResult>)? = null
        var searchCalls = 0
        var lastSearchQuery: String? = null
        var continuationHandler: (String) -> Result<SearchResult> = {
            Result.failure(IllegalStateException("continuation not configured"))
        }
        var continuationCalls = 0
        var playlistHandler: (String) -> Result<List<DesktopTrack>> = {
            Result.failure(IllegalStateException("playlist not configured"))
        }

        var visitor: Result<String> = Result.success("visitor")
        var visitorCalls = 0
        var signatureCalls = 0

        data class PlayerArgs(val videoId: String, val clientName: String, val signatureTimestamp: Int?, val poToken: String?)

        val playerCalls = mutableListOf<Pair<String, String>>()
        val playerArgs = mutableListOf<PlayerArgs>()
        val streamCalls = mutableListOf<Pair<Int, String>>()

        var playerHandler: (String, YouTubeClient, Int?, String?) -> Result<PlayerResponse> =
            { _, _, _, _ -> Result.failure(IllegalStateException("player not configured")) }
        var streamHandler: (PlayerResponse.StreamingData.Format, String, YouTubeClient) -> Result<String> =
            { f, _, _ -> f.url?.let { Result.success(it) } ?: Result.failure(IllegalStateException("no url")) }

        override suspend fun search(query: String, filter: YouTube.SearchFilter): Result<SearchResult> {
            searchCalls++
            lastSearchQuery = query
            return searchHandler?.invoke(filter) ?: search
        }

        override suspend fun searchContinuation(continuation: String): Result<SearchResult> {
            continuationCalls++
            return continuationHandler(continuation)
        }

        override suspend fun playlistTracks(playlistId: String): Result<List<DesktopTrack>> =
            playlistHandler(playlistId)

        override suspend fun player(
            videoId: String,
            client: YouTubeClient,
            signatureTimestamp: Int?,
            poToken: String?,
        ): Result<PlayerResponse> {
            playerCalls += videoId to client.clientName
            playerArgs += PlayerArgs(videoId, client.clientName, signatureTimestamp, poToken)
            return playerHandler(videoId, client, signatureTimestamp, poToken)
        }

        override fun signatureTimestamp(videoId: String): Int? {
            signatureCalls++
            return 96_800
        }

        override fun streamUrl(
            format: PlayerResponse.StreamingData.Format,
            videoId: String,
            client: YouTubeClient,
        ): Result<String> {
            streamCalls += format.itag to client.clientName
            return streamHandler(format, videoId, client)
        }

        override suspend fun visitorData(): Result<String> {
            visitorCalls++
            return visitor
        }
    }
}
