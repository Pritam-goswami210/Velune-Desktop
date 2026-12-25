package com.nikhil.desktop.lyrics

import com.nikhil.desktop.model.DesktopTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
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
    Idle, Pending, Available, Error
}

sealed class LyricsUi(
    val status: LyricsStatus,
    val source: String = "",
) {
    data object Idle : LyricsUi(LyricsStatus.Idle)
    data object Pending : LyricsUi(LyricsStatus.Pending)
    data class Available(val result: LyricsResult) : LyricsUi(LyricsStatus.Available, result.source)
    data class Error(val message: String) : LyricsUi(LyricsStatus.Error, "error")
}

data class LyricsResult(
    val source: String,
    val plain: String,
    /** Synchronized (timed) lyrics in LRC format, or null when unavailable. */
    val synced: String? = null,
)

/**
 * LRCLIB public, no-auth lyrics endpoint.
 * Desktop-only: built with standard HttpURLConnection (no mobile-only libs).
 */
class LclrLibraryReferenceProvider private constructor(
    private val httpFetch: suspend (String) -> LrclibResponseRaw = LrclibHttpWorker::fetch
) : LyricsProvider {
    override val name: String = "LRCLIB"

    override suspend fun fetch(track: DesktopTrack): LyricsResult? {
        val query = buildString {
            append("https://lrclib.net/api/getTracks?track_name=")
            append(URLEncoder.encode(track.title, StandardCharsets.UTF_8))
            append("&artist_name=")
            append(URLEncoder.encode(track.artists.firstOrNull()?.name ?: "", StandardCharsets.UTF_8))
            if (track.durationMs > 0) {
                append("&duration=")
                append(track.durationMs)
            }
            append("&album_name=")
            append(URLEncoder.encode(track.artists.firstOrNull()?.name ?: "", StandardCharsets.UTF_8))
            append("&limit=10&page=1")
        }
        val response = httpFetch(query)
        if (response.code != 200) return null
        val tracks = response.tracks?.takeIf { it.isNotEmpty() } ?: return null
        val first = tracks.firstOrNull() ?: return null
        val plain = first.plainLyrics?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val synced = first.syncedLyrics?.trim()?.takeIf { it.isNotBlank() }
        return LyricsResult(source = name, plain = plain, synced = synced)
    }

    companion object {
        fun create(): LyricsProvider = LclrLibraryReferenceProvider()
    }
}

private object LrclibHttpWorker {
    suspend fun fetch(url: String): LrclibResponseRaw {
        return try {
            val connection = URI(url).toURL().openConnection() as HttpURLConnection
            connection.connectTimeout = 8000
            connection.readTimeout = 12000
            connection.setRequestProperty("User-Agent", "Velune-Desktop/1.0 (lyrics; lrclib)")
            val code = connection.responseCode
            if (code in 200..299) {
                val reader = InputStreamReader(connection.inputStream, StandardCharsets.UTF_8)
                val body = reader.use { it.readText() }
                LrclibResponseRaw(code, body, parseTracks(body))
            } else {
                LrclibResponseRaw(code, "", null)
            }
        } catch (e: Exception) {
            LrclibResponseRaw(-1, "", null)
        }
    }

    private val JSON = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun parseTracks(body: String?): List<LrclibTrackItem>? {
        if (body.isNullOrBlank()) return null
        return try { JSON.decodeFromString<List<LrclibTrackItem>>(body) } catch (_: Exception) { null }
    }
}

@Serializable
private data class LrclibTrackItem(
    val trackName: String = "",
    val artistName: String = "",
    val albumName: String? = null,
    val duration: Double = 0.0,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null,
)

private data class LrclibResponseRaw(
    val code: Int,
    val body: String,
    val tracks: List<LrclibTrackItem>?,
)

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
        synchronized(cache) { cache[track.id] }?.let { return it }
        val candidates = listOfNotNull(ytProvider, lrclibProvider)
        for (provider in candidates) {
            val result = provider.fetch(track)
            if (result != null && result.plain.isNotBlank()) {
                synchronized(cache) { cache[track.id] = result }
                return result
            }
        }
        return null
    }

    fun clearCache() = synchronized(cache) { cache.clear() }
}
