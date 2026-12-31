package com.nikhil.desktop.lyrics

import com.nikhil.desktop.model.DesktopTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Thin provider interface so tests can substitute a fake without real network calls.
 */
interface LyricsProvider {
    val name: String
    suspend fun fetch(track: DesktopTrack): LyricsResult?
}

enum class LyricsStatus {
    Idle, Pending, Available, NotFound, Error
}

/**
 * Every non-idle state is bound to the exact track identity it was requested for, so the UI
 * can never render a response that belongs to a previous track.
 */
sealed class LyricsUi(
    val status: LyricsStatus,
    val source: String = "",
    open val trackKey: String? = null,
) {
    data object Idle : LyricsUi(LyricsStatus.Idle)
    data class Pending(override val trackKey: String) : LyricsUi(LyricsStatus.Pending, trackKey = trackKey)
    data class Available(override val trackKey: String, val result: LyricsResult) :
        LyricsUi(LyricsStatus.Available, result.source, trackKey)
    data class NotFound(override val trackKey: String) : LyricsUi(LyricsStatus.NotFound, trackKey = trackKey)
    data class Error(override val trackKey: String, val message: String) :
        LyricsUi(LyricsStatus.Error, "error", trackKey)
}

data class LyricsResult(
    val source: String,
    val plain: String,
    /** Synchronized (timed) lyrics in LRC format, or null when unavailable. */
    val synced: String? = null,
)

/** Lowercase, trim and collapse whitespace while preserving Unicode script and punctuation. */
internal fun normalizeLyricsText(value: String): String =
    value.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")

/**
 * Exact recording identity for lyrics requests and caching: provider video id plus normalized
 * title, artists, album and duration so two different recordings (or metadata variants) never
 * share a request or cache entry. Never title-only.
 */
fun lyricsTrackKey(track: DesktopTrack): String {
    val artists = track.artists.joinToString(",") { normalizeLyricsText(it.name) }
    val album = normalizeLyricsText(track.album?.title.orEmpty())
    val durationSec = if (track.durationMs > 0) track.durationMs / 1000 else -1
    return listOf(
        track.id.trim(),
        normalizeLyricsText(track.title),
        artists,
        album,
        durationSec.toString(),
    ).joinToString("|")
}

/**
 * LRCLIB public, no-auth lyrics endpoint.
 * Desktop-only: built with standard HttpURLConnection (no mobile-only libs).
 */
class LclrLibraryReferenceProvider private constructor(
    private val httpFetch: suspend (String) -> LrclibResponseRaw = LrclibHttpWorker::fetch
) : LyricsProvider {
    override val name: String = "LRCLIB"

    override suspend fun fetch(track: DesktopTrack): LyricsResult? {
        val response = httpFetch(lrclibSearchUrl(track))
        if (response.code == -1) throw LyricsNetworkException("Couldn't reach LRCLIB. Check your connection.")
        if (response.code != 200) return null
        val candidates = response.tracks.orEmpty()
        if (candidates.isEmpty()) return null
        // Keep the best metadata match instead of blindly taking the first synced result:
        // a wrong recording/version is worse than an honest "not found".
        val chosen = selectLrclibCandidate(track, candidates) ?: return null
        val plain = chosen.plainLyrics?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val synced = chosen.syncedLyrics?.trim()?.takeIf { it.isNotBlank() }
        return LyricsResult(source = name, plain = plain, synced = synced)
    }

    companion object {
        fun create(): LyricsProvider = LclrLibraryReferenceProvider()
    }
}

/** Raised when LRCLIB cannot be reached (as opposed to "no lyrics for this track"). */
class LyricsNetworkException(message: String) : Exception(message)

/** LRCLIB search URL: real `/api/search` endpoint, title + primary artist only. */
internal fun lrclibSearchUrl(track: DesktopTrack): String = buildString {
    append("https://lrclib.net/api/search?track_name=")
    append(URLEncoder.encode(track.title, StandardCharsets.UTF_8))
    append("&artist_name=")
    append(URLEncoder.encode(track.artists.firstOrNull()?.name ?: "", StandardCharsets.UTF_8))
}

private object LrclibHttpWorker {
    private const val MAX_RESPONSE_BYTES = 1024 * 1024

    suspend fun fetch(url: String): LrclibResponseRaw = withContext(Dispatchers.IO) {
        val uri = URI(url)
        if (uri.scheme != "https" || uri.host?.lowercase() != "lrclib.net") {
            return@withContext LrclibResponseRaw(-1, "", null)
        }
        val connection = uri.toURL().openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8000
            connection.readTimeout = 12000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("User-Agent", "Velune-Desktop/1.0 (lyrics; lrclib)")
            connection.setRequestProperty("Accept", "application/json")
            val code = connection.responseCode
            if (code in 200..299) {
                val body = readAtMost(connection.inputStream, MAX_RESPONSE_BYTES)
                if (body == null) LrclibResponseRaw(-1, "", null)
                else LrclibResponseRaw(code, body, parseTracks(body))
            } else {
                LrclibResponseRaw(code, "", null)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            LrclibResponseRaw(-1, "", null)
        } finally {
            runCatching { connection.disconnect() }
        }
    }

    /** Reads the body only while it stays under [maxBytes]; larger responses are rejected. */
    private fun readAtMost(input: java.io.InputStream, maxBytes: Int): String? {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        input.use { stream ->
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) return null
                out.write(buffer, 0, read)
            }
        }
        return out.toString(StandardCharsets.UTF_8.name())
    }

    private val JSON = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun parseTracks(body: String?): List<LrclibTrackItem>? {
        if (body.isNullOrBlank()) return null
        return try { JSON.decodeFromString<List<LrclibTrackItem>>(body) } catch (_: Exception) { null }
    }
}

@Serializable
internal data class LrclibTrackItem(
    val id: Long? = null,
    val trackName: String = "",
    val artistName: String = "",
    val albumName: String? = null,
    val duration: Double = 0.0,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null,
)

internal data class LrclibResponseRaw(
    val code: Int,
    val body: String,
    val tracks: List<LrclibTrackItem>?,
)

/**
 * Explicit candidate selection for LRCLIB search results. Requires an exact normalized title
 * match plus at least one supporting signal (artist, album or near-exact duration), rejects
 * implausible durations, scores remaining candidates and only prefers a synced candidate
 * within that accurate pool. Returns null when nothing reliably matches the recording.
 */
internal fun selectLrclibCandidate(
    track: DesktopTrack,
    candidates: List<LrclibTrackItem>,
): LrclibTrackItem? {
    val wantedTitle = normalizeLyricsText(track.title)
    if (wantedTitle.isEmpty()) return null
    val artistNames = track.artists.map { normalizeLyricsText(it.name) }.filter { it.isNotEmpty() }
    val wantedAlbum = normalizeLyricsText(track.album?.title.orEmpty())
    val wantedDurationSec = if (track.durationMs > 0) track.durationMs / 1000.0 else null
    val preferredScripts = languageScriptRegexesForTitle(track.title)

    var best: LrclibTrackItem? = null
    var bestScore = Int.MIN_VALUE
    for (candidate in candidates) {
        if (candidate.plainLyrics.isNullOrBlank()) continue
        if (normalizeLyricsText(candidate.trackName) != wantedTitle) continue

        val candidateArtist = normalizeLyricsText(candidate.artistName)
        val artistMatch = artistNames.any { name ->
            candidateArtist == name || textMatches(candidateArtist, name)
        }
        val candidateAlbum = normalizeLyricsText(candidate.albumName.orEmpty())
        val albumMatch = wantedAlbum.isNotEmpty() && candidateAlbum.isNotEmpty() &&
            (candidateAlbum == wantedAlbum || textMatches(candidateAlbum, wantedAlbum))
        val durationDiff = if (wantedDurationSec != null && candidate.duration > 0.0) {
            kotlin.math.abs(candidate.duration - wantedDurationSec)
        } else {
            null
        }
        // A wildly different duration is almost always another version/recording.
        if (durationDiff != null && durationDiff > 15.0) continue
        val durationStrong = durationDiff != null && durationDiff <= 2.0
        if (!artistMatch && !albumMatch && !durationStrong) continue

        var score = 100
        if (artistMatch) score += 40
        if (albumMatch) score += 15
        if (durationDiff != null) {
            score += when {
                durationDiff <= 1.0 -> 30
                durationDiff <= 2.0 -> 25
                durationDiff <= 5.0 -> 15
                else -> 5
            }
        }
        // Synced is a tie-breaker inside the accurate pool, never a reason to pick a bad match.
        if (!candidate.syncedLyrics.isNullOrBlank()) score += 3
        // LRCLIB sometimes files the wrong-language version under the right title. When the
        // title names a language, prefer an accurate candidate whose lyrics use that script.
        if (preferredScripts.isNotEmpty()) {
            val lyrics = candidate.plainLyrics.orEmpty() + "\n" + candidate.syncedLyrics.orEmpty()
            if (preferredScripts.any { it.containsMatchIn(lyrics) }) score += 25
        }
        if (score > bestScore) {
            bestScore = score
            best = candidate
        }
    }
    return best
}

private fun textMatches(a: String, b: String): Boolean =
    a.isNotEmpty() && b.isNotEmpty() && a != b &&
        ((a.length >= 3 && b.contains(a)) || (b.length >= 3 && a.contains(b)))

private val LANGUAGE_SCRIPT_HINTS = listOf(
    "hindi" to Regex("[\\u0900-\\u097F]"),
    "marathi" to Regex("[\\u0900-\\u097F]"),
    "tamil" to Regex("[\\u0B80-\\u0BFF]"),
    "telugu" to Regex("[\\u0C00-\\u0C7F]"),
    "kannada" to Regex("[\\u0C80-\\u0CFF]"),
    "malayalam" to Regex("[\\u0D00-\\u0D7F]"),
    "bengali" to Regex("[\\u0980-\\u09FF]"),
    "punjabi" to Regex("[\\u0A00-\\u0A7F]"),
    "gujarati" to Regex("[\\u0A80-\\u0AFF]"),
    "odia" to Regex("[\\u0B00-\\u0B7F]"),
    "oriya" to Regex("[\\u0B00-\\u0B7F]"),
)
private val TITLE_WORD = Regex("[a-z]+")

/** Script regexes for explicit language words in a track title (e.g. "Hukum - Hindi"). */
private fun languageScriptRegexesForTitle(title: String): List<Regex> {
    val words = TITLE_WORD.findAll(title.lowercase(Locale.ROOT)).map { it.value }.toSet()
    return LANGUAGE_SCRIPT_HINTS.filter { it.first in words }.map { it.second }.distinct()
}

/**
 * Combines a YouTube-official path (if the session exposes it) with LRCLIB as fallback.
 */
class LyricsRepository(
    private val ytProvider: LyricsProvider? = null,
    private val lrclibProvider: LyricsProvider = LclrLibraryReferenceProvider.create(),
) {
    private val cache = object : LinkedHashMap<String, LyricsResult>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, LyricsResult>?): Boolean = size > 64
    }

    suspend fun lyricsFor(track: DesktopTrack): LyricsResult? {
        val key = lyricsTrackKey(track)
        synchronized(cache) { cache[key] }?.let { return it }
        val candidates = listOfNotNull(ytProvider, lrclibProvider)
        for (provider in candidates) {
            // Providers do blocking HTTP (and suspend fakes use delay); never run them on the UI
            // dispatcher, and let cancellation drop obsolete requests before they touch the cache.
            val result = withContext(Dispatchers.IO) { provider.fetch(track) }
            currentCoroutineContext().ensureActive()
            if (result != null && result.plain.isNotBlank()) {
                synchronized(cache) { cache[key] = result }
                return result
            }
        }
        return null
    }

    fun clearCache() = synchronized(cache) { cache.clear() }
}
