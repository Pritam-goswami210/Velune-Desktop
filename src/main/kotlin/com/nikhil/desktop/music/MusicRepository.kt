/*
 * Velune Desktop — music backend.
 * MusicRepository wraps InnerTube search + stream resolution for desktop.
 *
 * Root cause found by live diagnostics (2026-12-23): the previous implementation called
 * YouTube.player with WEB_REMIX only. Live client probes now show:
 * - WEB_REMIX / WEB: UNPLAYABLE "The page needs to be reloaded." without a valid PoToken
 *   (InnerTube auto-injects a synthetic cold-start token); when they do answer OK their
 *   audio formats are ciphered, so they are only tried with user-configured PoTokens.
 * - ANDROID (MOBILE): OK with 4 audio formats, but URL-less (ABR-only, only
 *   `serverAbrStreamingUrl`), so there is nothing to hand to VLC.
 * - VISIONOS: OK with 5 direct audio URLs and no token; currently the first working client.
 * - ANDROID_MUSIC / VR / iOS clients: login / bot / HTTP 400 failures.
 * Like the Android reference (YTPlayerUtils), this repository falls back across clients,
 * validates a candidate URL with a ranged GET, and caches it until shortly before expiry.
 *
 * Copyright (C) 2026 Velune Desktop port. Licensed under GPL-3.0.
 */

package com.nikhil.desktop.music

import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.model.toDesktopTrack
import com.nikhil.yt.innertube.PlaybackAuthState
import com.nikhil.yt.innertube.YouTube
import com.nikhil.yt.innertube.models.SongItem
import com.nikhil.yt.innertube.models.YouTubeClient
import com.nikhil.yt.innertube.models.YouTubeClient.Companion.ANDROID_CREATOR
import com.nikhil.yt.innertube.models.YouTubeClient.Companion.ANDROID_MUSIC
import com.nikhil.yt.innertube.models.YouTubeClient.Companion.ANDROID_TESTSUITE
import com.nikhil.yt.innertube.models.YouTubeClient.Companion.ANDROID_UNPLUGGED
import com.nikhil.yt.innertube.models.YouTubeClient.Companion.ANDROID_VR_1_43_32
import com.nikhil.yt.innertube.models.YouTubeClient.Companion.ANDROID_VR_1_61_48
import com.nikhil.yt.innertube.models.YouTubeClient.Companion.ANDROID_VR_NO_AUTH
import com.nikhil.yt.innertube.models.YouTubeClient.Companion.IOS
import com.nikhil.yt.innertube.models.YouTubeClient.Companion.IOS_MUSIC
import com.nikhil.yt.innertube.models.YouTubeClient.Companion.IPADOS
import com.nikhil.yt.innertube.models.YouTubeClient.Companion.MOBILE
import com.nikhil.yt.innertube.models.YouTubeClient.Companion.TVHTML5
import com.nikhil.yt.innertube.models.YouTubeClient.Companion.TVHTML5_SIMPLY_EMBEDDED_PLAYER
import com.nikhil.yt.innertube.models.YouTubeClient.Companion.VISIONOS
import com.nikhil.yt.innertube.models.YouTubeClient.Companion.WEB
import com.nikhil.yt.innertube.models.YouTubeClient.Companion.WEB_REMIX
import com.nikhil.yt.innertube.models.response.PlayerResponse
import com.nikhil.yt.innertube.pages.NewPipeUtils
import com.nikhil.yt.innertube.pages.SearchResult
import com.nikhil.yt.innertube.toHighResThumbnail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** A YouTube Music playlist returned by search (distinct from a local Velune playlist). */
data class MusicPlaylistResult(
    val id: String,
    val title: String,
    val author: String? = null,
    val songCountText: String? = null,
    val thumbnailUrl: String? = null,
)

/** Search results grouped by real result type; never mixes albums/artists into tracks. */
data class MusicSearchResults(
    val tracks: List<DesktopTrack> = emptyList(),
    val albums: List<DiscoveryAlbum> = emptyList(),
    val artists: List<DiscoveryArtist> = emptyList(),
    val playlists: List<MusicPlaylistResult> = emptyList(),
    val continuation: String? = null,
    /** Categories whose provider request failed while the rest succeeded. */
    val failedCategories: List<String> = emptyList(),
) {
    val isEmpty: Boolean
        get() = tracks.isEmpty() && albums.isEmpty() && artists.isEmpty() && playlists.isEmpty()
}

/** A resolved playable stream URL with metadata and the headers VLC needs to play it. */
data class ResolvedTrack(
    val track: DesktopTrack,
    val streamUrl: String,
    val contentLength: Long? = null,
    val expiresAtMs: Long = 0L,
    val clientName: String = "",
    val userAgent: String = "",
    val origin: String? = null,
    val referer: String? = null,
)

class StreamResolutionException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Probe describing the HTTP request used to validate a candidate stream URL. */
data class StreamProbe(
    val url: String,
    val userAgent: String,
    val origin: String? = null,
    val referer: String? = null,
)

/** Thin, injectable boundary over the InnerTube module so resolution logic is testable. */
interface YouTubeGateway {
    suspend fun search(query: String, filter: YouTube.SearchFilter): Result<SearchResult>
    suspend fun searchContinuation(continuation: String): Result<SearchResult>
    suspend fun playlistTracks(playlistId: String): Result<List<DesktopTrack>>
    suspend fun player(
        videoId: String,
        client: YouTubeClient,
        signatureTimestamp: Int?,
        poToken: String? = null,
    ): Result<PlayerResponse>

    fun signatureTimestamp(videoId: String): Int?
    fun streamUrl(
        format: PlayerResponse.StreamingData.Format,
        videoId: String,
        client: YouTubeClient,
    ): Result<String>

    suspend fun visitorData(): Result<String>

    object Default : YouTubeGateway {
        override suspend fun search(query: String, filter: YouTube.SearchFilter): Result<SearchResult> =
            YouTube.search(query, filter)

        override suspend fun searchContinuation(continuation: String): Result<SearchResult> =
            YouTube.searchContinuation(continuation)

        override suspend fun playlistTracks(playlistId: String): Result<List<DesktopTrack>> =
            YouTube.playlist(playlistId).map { page -> page.songs.map { it.toDesktopTrack() } }

        override suspend fun player(
            videoId: String,
            client: YouTubeClient,
            signatureTimestamp: Int?,
            poToken: String?,
        ): Result<PlayerResponse> = YouTube.player(videoId, null, client, signatureTimestamp, poToken)

        override fun signatureTimestamp(videoId: String): Int? =
            NewPipeUtils.getSignatureTimestamp(videoId).getOrNull()

        override fun streamUrl(
            format: PlayerResponse.StreamingData.Format,
            videoId: String,
            client: YouTubeClient,
        ): Result<String> = NewPipeUtils.getStreamUrl(format, videoId, client)

        override suspend fun visitorData(): Result<String> = YouTube.visitorData()
    }
}

/**
 * Repository for music search and playback URL resolution.
 *
 * Non-web clients are tried first, mirroring the Android fallback chain. URLs are cached
 * per video until just before `expiresInSeconds`; a failed playback should call
 * [resolveStreamUrl] with `forceRefresh = true`.
 */
class MusicRepository(
    private val gateway: YouTubeGateway = YouTubeGateway.Default,
    private val authState: () -> PlaybackAuthState = { YouTube.authState },
    private val clock: () -> Long = System::currentTimeMillis,
    private val probe: (StreamProbe) -> Boolean = ::probeStream,
) {
    private val cache = ConcurrentHashMap<String, ResolvedTrack>()
    private val blockedClientsUntil = ConcurrentHashMap<String, Long>()
    private val signatureTimestamps = ConcurrentHashMap<String, Int>()
    private val sessionMutex = Mutex()

    /**
     * Search YouTube Music by real result type (songs, albums, artists, playlists) using the
     * provider's own filters. A category whose filter fails is reported in [MusicSearchResults.failedCategories]
     * instead of being silently presented as empty; only a total failure throws.
     */
    suspend fun search(query: String): MusicSearchResults {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return MusicSearchResults()
        ensureSession()
        return coroutineScope {
            val songs = async { safeProvider { gateway.search(trimmed, YouTube.SearchFilter.FILTER_SONG) } }
            val albums = async { safeProvider { gateway.search(trimmed, YouTube.SearchFilter.FILTER_ALBUM) } }
            val artists = async { safeProvider { gateway.search(trimmed, YouTube.SearchFilter.FILTER_ARTIST) } }
            val playlists = async {
                val featured = safeProvider { gateway.search(trimmed, YouTube.SearchFilter.FILTER_FEATURED_PLAYLIST) }
                val community = safeProvider { gateway.search(trimmed, YouTube.SearchFilter.FILTER_COMMUNITY_PLAYLIST) }
                if (featured.isFailure && community.isFailure) {
                    featured
                } else {
                    Result.success(
                        SearchResult(
                            items = listOfNotNull(featured.getOrNull(), community.getOrNull()).flatMap { it.items },
                        ),
                    )
                }
            }
            val songResult = songs.await()
            val albumResult = albums.await()
            val artistResult = artists.await()
            val playlistResult = playlists.await()

            val failed = buildList {
                if (songResult.isFailure) add("Songs")
                if (albumResult.isFailure) add("Albums")
                if (artistResult.isFailure) add("Artists")
                if (playlistResult.isFailure) add("Playlists")
            }
            if (failed.size == 4) {
                val cause = listOf(songResult, albumResult, artistResult, playlistResult)
                    .firstNotNullOfOrNull { it.exceptionOrNull() }
                throw StreamResolutionException(
                    "YouTube Music search failed: ${cause?.message ?: cause?.let { it::class.simpleName } ?: "unknown error"}",
                    cause,
                )
            }

            val tracks = songResult.getOrNull()?.items.orEmpty()
                .filterIsInstance<SongItem>()
                .map { it.toDesktopTrack() }
                .filter { it.id.isNotBlank() && it.title.isNotBlank() }
                .distinctBy { it.id }
            val albumItems = albumResult.getOrNull()?.items.orEmpty()
                .filterIsInstance<com.nikhil.yt.innertube.models.AlbumItem>()
                .map { it.toDiscoveryAlbum() }
                .filter { it.browseId.isNotBlank() && it.title.isNotBlank() }
                .distinctBy { it.browseId }
            val artistItems = artistResult.getOrNull()?.items.orEmpty()
                .filterIsInstance<com.nikhil.yt.innertube.models.ArtistItem>()
                .map { it.toDiscoveryArtist() }
                .filter { it.name.isNotBlank() }
                .distinctBy { it.name.lowercase(Locale.ROOT) }
            val playlistItems = playlistResult.getOrNull()?.items.orEmpty()
                .filterIsInstance<com.nikhil.yt.innertube.models.PlaylistItem>()
                .map { item ->
                    MusicPlaylistResult(
                        id = item.id,
                        title = item.title,
                        author = item.author?.name?.takeIf { it.isNotBlank() },
                        songCountText = item.songCountText?.takeIf { it.isNotBlank() },
                        thumbnailUrl = item.thumbnail?.toHighResThumbnail(),
                    )
                }
                .filter { it.id.isNotBlank() && it.title.isNotBlank() }
                .distinctBy { it.id }

            MusicSearchResults(
                tracks = tracks,
                albums = albumItems,
                artists = artistItems,
                playlists = playlistItems,
                continuation = songResult.getOrNull()?.continuation,
                failedCategories = failed,
            )
        }
    }

    /**
     * Load the next page of songs for a previous search using the provider's continuation
     * token. Returns only the newly returned songs plus the next token (null when exhausted).
     */
    suspend fun searchContinuation(continuation: String): MusicSearchResults {
        val token = continuation.trim()
        if (token.isEmpty()) return MusicSearchResults()
        ensureSession()
        val result = safeProvider { gateway.searchContinuation(token) }.getOrElse {
            throw StreamResolutionException("Couldn't load more songs: ${it.message ?: it::class.simpleName}", it)
        }
        val tracks = result.items
            .filterIsInstance<SongItem>()
            .map { it.toDesktopTrack() }
            .filter { it.id.isNotBlank() && it.title.isNotBlank() }
            .distinctBy { it.id }
        return MusicSearchResults(
            tracks = tracks,
            continuation = result.continuation?.takeIf { it.isNotBlank() && tracks.isNotEmpty() },
        )
    }

    /** Load the real tracks of a YouTube Music playlist found in search. */
    suspend fun playlistTracks(playlistId: String): List<DesktopTrack> {
        val id = playlistId.trim()
        if (id.isEmpty()) throw StreamResolutionException("Invalid playlist id")
        ensureSession()
        val tracks = gateway.playlistTracks(id).getOrElse {
            throw StreamResolutionException("Couldn't load playlist: ${it.message ?: it::class.simpleName}", it)
        }
        return tracks.filter { it.id.isNotBlank() && it.title.isNotBlank() }.distinctBy { it.id }
    }

    private suspend fun <T> safeProvider(block: suspend () -> Result<T>): Result<T> = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Resolve a playable audio stream URL for [track].
     * Returns a cached URL while it is valid unless [forceRefresh] is true.
     */
    suspend fun resolveStreamUrl(track: DesktopTrack, forceRefresh: Boolean = false): ResolvedTrack {
        if (track.id.isBlank()) throw StreamResolutionException("Invalid track id")
        val now = clock()
        if (!forceRefresh) {
            cache[track.id]?.takeIf { it.expiresAtMs > now }?.let { return it.copy(track = track) }
        }
        ensureSession()
        val auth = authState()
        val webReady = isWebPlaybackReady(auth)
        val candidates = clientChain(webReady, auth.hasLoginCookie)

        var lastError: String? = null
        var botDetected = false
        for (client in candidates) {
            val key = client.clientName.uppercase(Locale.US)
            val blockedUntil = blockedClientsUntil[key]
            if (blockedUntil != null && blockedUntil > now) continue

            val signatureTimestamp = if (client.useSignatureTimestamp) {
                signatureTimestamps[track.id] ?: gateway.signatureTimestamp(track.id)?.also {
                    signatureTimestamps[track.id] = it
                }
            } else {
                null
            }

            val response = gateway.player(track.id, client, signatureTimestamp).getOrNull()
            if (response == null) {
                lastError = "${client.clientName}: network error"
                continue
            }
            val status = response.playabilityStatus.status
            if (status != "OK") {
                val reason = response.playabilityStatus.reason?.takeIf { it.isNotBlank() } ?: status
                lastError = "${client.clientName}: $status — $reason"
                if (isBotDetection(reason)) {
                    botDetected = true
                    blockedClientsUntil[key] = now + FAILED_CLIENT_BACKOFF_MS
                }
                continue
            }

            val formats = selectAudioFormats(response, track.durationMs)
            if (formats.isEmpty()) {
                lastError = "${client.clientName}: no audio formats in player response"
                continue
            }
            val expiresInSeconds = response.streamingData?.expiresInSeconds?.takeIf { it > 0 } ?: DEFAULT_EXPIRES_SECONDS

            for (format in formats.asSequence().take(MAX_FORMAT_ATTEMPTS)) {
                val rawUrl = gateway.streamUrl(format, track.id, client).getOrNull() ?: continue
                val streamUrl = patchClientVersion(rawUrl, client.clientVersion)
                val clientParam = queryParam(streamUrl, "c").orEmpty()
                val userAgent = resolveUserAgent(clientParam).ifEmpty { client.userAgent }
                val originReferer = resolveOriginReferer(clientParam)
                val streamProbe = StreamProbe(
                    url = streamUrl,
                    userAgent = userAgent,
                    origin = originReferer.first,
                    referer = originReferer.second,
                )
                if (!probe(streamProbe)) {
                    lastError = "${client.clientName}: stream URL rejected by YouTube"
                    continue
                }
                // Keep a safety margin so a cached URL is never handed out right before expiry.
                val ttlMs = ((expiresInSeconds.toLong() - 60L).coerceAtLeast(30L)) * 1000L
                val resolved = ResolvedTrack(
                    track = track,
                    streamUrl = streamUrl,
                    contentLength = format.contentLength,
                    expiresAtMs = now + ttlMs,
                    clientName = client.clientName,
                    userAgent = userAgent,
                    origin = originReferer.first,
                    referer = originReferer.second,
                )
                cache[track.id] = resolved
                return resolved
            }
            lastError = lastError ?: "${client.clientName}: no usable stream URL"
        }

        throw StreamResolutionException(
            if (botDetected) {
                "YouTube asked for sign-in / bot verification on every available client. " +
                    "Configure PoTokens in Settings or try again later."
            } else {
                "No playable audio stream found for \"${track.title}\" (${lastError ?: "all clients failed"})"
            },
        )
    }

    fun invalidateCache(videoId: String? = null) {
        if (videoId == null) cache.clear() else cache.remove(videoId)
    }

    fun cached(videoId: String): ResolvedTrack? = cache[videoId]

    private suspend fun ensureSession() {
        if (YouTube.visitorData != null) return
        sessionMutex.withLock {
            if (YouTube.visitorData == null) {
                val visitorData = gateway.visitorData().getOrNull()
                if (!visitorData.isNullOrBlank()) YouTube.visitorData = visitorData
            }
        }
    }

    private fun clientChain(webReady: Boolean, loggedIn: Boolean): List<YouTubeClient> {
        val list = buildList {
            if (webReady) add(WEB_REMIX)
            // VISIONOS currently returns direct audio URLs without a token; the rest mirrors
            // the Android fallback list (YTPlayerUtils.STREAM_FALLBACK_CLIENTS).
            add(VISIONOS)
            add(MOBILE)
            add(ANDROID_MUSIC)
            add(ANDROID_VR_NO_AUTH)
            add(IOS)
            add(IOS_MUSIC)
            add(ANDROID_VR_1_61_48)
            add(ANDROID_VR_1_43_32)
            add(ANDROID_CREATOR)
            add(ANDROID_TESTSUITE)
            add(ANDROID_UNPLUGGED)
            add(IPADOS)
            if (loggedIn) add(TVHTML5_SIMPLY_EMBEDDED_PLAYER)
            if (loggedIn) add(TVHTML5)
            if (webReady) {
                add(WEB)
                add(WEB_REMIX)
            }
        }.distinct()
        return list.filterNot { client ->
            val isWeb = client.clientName.uppercase(Locale.US) in WEB_CLIENT_NAMES
            (isWeb && !webReady) || (client.loginRequired && !loggedIn)
        }
    }

    internal fun selectAudioFormats(
        response: PlayerResponse,
        expectedDurationMs: Long = -1L,
    ): List<PlayerResponse.StreamingData.Format> {
        val streaming = response.streamingData ?: return emptyList()
        val audio = (streaming.adaptiveFormats + streaming.formats.orEmpty())
            .distinctBy { it.itag }
            .filter { it.isAudio && it.bitrate > 0 }
            .filter { it.url != null || it.signatureCipher != null || it.cipher != null }
            .filterNot { isLikelyPreview(it, expectedDurationMs) }

        // Direct URLs first, then highest bitrate, then codec preference, then sample rate.
        return audio.sortedWith(
            compareByDescending<PlayerResponse.StreamingData.Format> { it.url != null }
                .thenByDescending { it.bitrate }
                .thenByDescending { codecRank(extractCodec(it.mimeType)) }
                .thenByDescending { it.audioSampleRate ?: 0 },
        )
    }

    private fun extractCodec(mimeType: String): String? =
        Regex("codecs=\"([^\"]+)\"").find(mimeType)?.groupValues?.getOrNull(1)?.split(",")?.firstOrNull()?.trim()

    private fun codecRank(codec: String?): Int = when {
        codec.isNullOrBlank() -> 0
        codec.contains("opus", ignoreCase = true) -> 3
        codec.contains("mp4a", ignoreCase = true) -> 2
        else -> 1
    }

    private fun isLikelyPreview(format: PlayerResponse.StreamingData.Format, expectedDurationMs: Long): Boolean {
        val approx = format.approxDurationMs?.toLongOrNull() ?: return false
        if (expectedDurationMs < 90_000L) return false
        return approx in 1L..minOf(90_000L, (expectedDurationMs * 9L) / 10L)
    }

    private fun isWebPlaybackReady(auth: PlaybackAuthState): Boolean =
        auth.webClientPoTokenEnabled && !(auth.poTokenPlayer ?: auth.poToken).isNullOrBlank()

    companion object {
        const val FAILED_CLIENT_BACKOFF_MS = 10 * 60 * 1000L
        const val DEFAULT_EXPIRES_SECONDS = 6 * 60 * 60
        private const val MAX_FORMAT_ATTEMPTS = 6
        private val WEB_CLIENT_NAMES = setOf("WEB", "WEB_REMIX", "WEB_CREATOR", "MWEB", "WEB_EMBEDDED_PLAYER")

        internal fun isBotDetection(reason: String): Boolean {
            val lower = reason.lowercase(Locale.US)
            return "sign in" in lower ||
                "bot" in lower ||
                ("confirm" in lower && "not a" in lower) ||
                ("verify" in lower && "human" in lower)
        }

        internal fun resolveUserAgent(clientParam: String): String {
            val c = clientParam.trim()
            return when {
                c.equals("WEB_REMIX", true) || c.equals("WEB", true) || c.equals("WEB_CREATOR", true) ->
                    YouTubeClient.USER_AGENT_WEB
                c.equals("TVHTML5", true) || c.equals("TVHTML5_SIMPLY_EMBEDDED_PLAYER", true) || c.equals("TVHTML5_SIMPLY", true) ->
                    YouTubeClient.TVHTML5.userAgent
                c.equals("IOS_MUSIC", true) -> YouTubeClient.IOS_MUSIC.userAgent
                c.startsWith("IOS", true) -> YouTubeClient.IOS.userAgent
                c.startsWith("ANDROID_VR", true) -> YouTubeClient.ANDROID_VR_NO_AUTH.userAgent
                c.equals("ANDROID_MUSIC", true) -> YouTubeClient.ANDROID_MUSIC.userAgent
                c.equals("ANDROID_TESTSUITE", true) -> YouTubeClient.ANDROID_TESTSUITE.userAgent
                c.equals("ANDROID_UNPLUGGED", true) -> YouTubeClient.ANDROID_UNPLUGGED.userAgent
                c.startsWith("ANDROID_CREATOR", true) -> YouTubeClient.ANDROID_CREATOR.userAgent
                c.startsWith("ANDROID", true) -> YouTubeClient.MOBILE.userAgent
                c.startsWith("VISIONOS", true) -> YouTubeClient.VISIONOS.userAgent
                else -> ""
            }
        }

        internal fun resolveOriginReferer(clientParam: String): Pair<String?, String?> {
            val c = clientParam.trim()
            return when {
                c.equals("WEB_REMIX", true) || c.equals("WEB", true) || c.equals("WEB_CREATOR", true) ->
                    YouTubeClient.ORIGIN_YOUTUBE_MUSIC to YouTubeClient.REFERER_YOUTUBE_MUSIC
                c.equals("TVHTML5", true) || c.equals("TVHTML5_SIMPLY_EMBEDDED_PLAYER", true) || c.equals("TVHTML5_SIMPLY", true) ->
                    YouTubeClient.ORIGIN_YOUTUBE to YouTubeClient.REFERER_YOUTUBE_TV
                else -> null to null
            }
        }

        internal fun patchClientVersion(url: String, clientVersion: String): String {
            if (!url.contains("cver=")) return url
            return Regex("cver=[^&]+").replace(url, "cver=$clientVersion")
        }

        internal fun queryParam(url: String, name: String): String? = try {
            val query = URI(url).rawQuery ?: return null
            query.split("&").firstNotNullOfOrNull { part ->
                val idx = part.indexOf('=')
                if (idx > 0 && part.substring(0, idx) == name) part.substring(idx + 1) else null
            }
        } catch (_: Exception) {
            Regex("[?&]$name=([^&]+)").find(url)?.groupValues?.getOrNull(1)
        }

        /** Validates a candidate stream URL with a ranged GET; 403 or unexpected status fails. */
        fun probeStream(probe: StreamProbe): Boolean {
            var current = try { URI(probe.url) } catch (_: Exception) { return false }
            var redirects = 0
            while (true) {
                if (current.scheme != "https" || current.host.isNullOrBlank() || current.userInfo != null) return false
                var connection: HttpURLConnection? = null
                try {
                    connection = current.toURL().openConnection() as HttpURLConnection
                    connection.requestMethod = "GET"
                    connection.connectTimeout = 5_000
                    connection.readTimeout = 5_000
                    connection.instanceFollowRedirects = false
                    connection.setRequestProperty("Range", "bytes=0-0")
                    if (probe.userAgent.isNotBlank()) connection.setRequestProperty("User-Agent", probe.userAgent)
                    probe.origin?.let { connection.setRequestProperty("Origin", it) }
                    probe.referer?.let { connection.setRequestProperty("Referer", it) }
                    val code = connection.responseCode
                    if (code in 300..399) {
                        if (++redirects > 5) return false
                        val location = connection.getHeaderField("Location") ?: return false
                        val next = current.resolve(location.trim()) ?: return false
                        if (next.scheme != "https" || next.host.isNullOrBlank() || next.userInfo != null) return false
                        current = next
                        continue
                    }
                    return code in 200..299 || code == 416
                } catch (_: Exception) {
                    return false
                } finally {
                    connection?.disconnect()
                }
            }
        }
    }
}
