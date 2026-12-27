/*
 * Velune Desktop — music discovery backend.
 * Wraps genuine YouTube Music InnerTube discovery endpoints (radio/next, artist & album
 * search, new releases, home shelves, album browse) with a testable gateway seam.
 * Every method returns an empty list on failure so UI sections can stay honest and hidden
 * when no real data is available. No mock/fake catalogue is produced here.
 *
 * Copyright (C) 2026 Velune Desktop port. Licensed under GPL-3.0.
 */

package com.nikhil.desktop.music

import com.nikhil.desktop.discovery.FeedSource
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.model.toDesktopTrack
import com.nikhil.yt.innertube.YouTube
import com.nikhil.yt.innertube.models.AlbumItem
import com.nikhil.yt.innertube.models.ArtistItem
import com.nikhil.yt.innertube.models.PlaylistItem
import com.nikhil.yt.innertube.models.SongItem
import com.nikhil.yt.innertube.models.WatchEndpoint
import com.nikhil.yt.innertube.toHighResThumbnail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale

/** An artist card from YouTube Music search (id/thumbnail may be missing for radio artists). */
data class DiscoveryArtist(
    val id: String? = null,
    val name: String,
    val thumbnailUrl: String? = null,
)

/** An album card from YouTube Music (new releases, related albums, artist album search). */
data class DiscoveryAlbum(
    val browseId: String,
    val playlistId: String? = null,
    val title: String,
    val artistName: String? = null,
    val year: Int? = null,
    val thumbnailUrl: String? = null,
)

/** A titled row of real tracks (e.g. a YouTube Music home shelf). */
data class DiscoverySection(
    val title: String,
    val tracks: List<DesktopTrack>,
)

/** Album header + tracks from YouTube Music's album browse page. */
data class DiscoveryAlbumDetail(
    val album: DiscoveryAlbum,
    val artists: List<DiscoveryArtist> = emptyList(),
    val albumType: String? = null,
    val releaseDate: String? = null,
    val tracks: List<DesktopTrack> = emptyList(),
)

/** Artist header, top songs and provider shelves from YouTube Music's artist page. */
data class DiscoveryArtistDetail(
    val artist: DiscoveryArtist,
    val description: String? = null,
    val topSongs: List<DesktopTrack> = emptyList(),
    val albums: List<DiscoveryAlbum> = emptyList(),
    val singles: List<DiscoveryAlbum> = emptyList(),
    val relatedArtists: List<DiscoveryArtist> = emptyList(),
    val relatedTitle: String? = null,
) {
    val isEmpty: Boolean
        get() = topSongs.isEmpty() && albums.isEmpty() && singles.isEmpty() && relatedArtists.isEmpty()
}

/** Everything the Explore screen shows before opening an album. */
data class ExploreContent(
    val newReleaseAlbums: List<DiscoveryAlbum> = emptyList(),
    val homeSections: List<DiscoverySection> = emptyList(),
    /** Sources whose provider request failed while the other may have succeeded. */
    val failedSources: List<String> = emptyList(),
) {
    val isEmpty: Boolean get() = newReleaseAlbums.isEmpty() && homeSections.isEmpty()
    val allFailed: Boolean get() = failedSources.size >= 2
}

fun AlbumItem.toDiscoveryAlbum(): DiscoveryAlbum = DiscoveryAlbum(
    browseId = browseId,
    playlistId = playlistId,
    title = title,
    artistName = artists?.map { it.name }?.filter { it.isNotBlank() }?.joinToString(", ")
        ?.takeIf { it.isNotBlank() },
    year = year,
    thumbnailUrl = thumbnail.toHighResThumbnail(),
)

fun ArtistItem.toDiscoveryArtist(): DiscoveryArtist = DiscoveryArtist(
    id = id,
    name = title,
    thumbnailUrl = thumbnail?.toHighResThumbnail(),
)

/** Re-throws coroutine cancellation; provider failures become null so the UI can offer Retry. */
private suspend fun <T> providerOrNull(block: suspend () -> T?): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

private fun AlbumItem.withArtistFallback(name: String): DiscoveryAlbum =
    toDiscoveryAlbum().let { album ->
        if (album.artistName.isNullOrBlank()) album.copy(artistName = name) else album
    }

/** Thin, injectable boundary over the InnerTube discovery calls so logic is testable. */
interface DiscoveryGateway {
    suspend fun visitorData(): Result<String>
    suspend fun radioTracks(videoId: String): List<DesktopTrack>
    suspend fun searchTracks(query: String): List<DesktopTrack>
    suspend fun searchArtists(query: String): List<DiscoveryArtist>
    suspend fun searchAlbums(query: String): List<DiscoveryAlbum>
    suspend fun newReleaseAlbums(): List<DiscoveryAlbum>
    suspend fun homeSections(): List<DiscoverySection>
    suspend fun albumTracks(browseId: String): List<DesktopTrack>
    suspend fun albumDetail(browseId: String): DiscoveryAlbumDetail?
    suspend fun artistDetail(browseId: String): DiscoveryArtistDetail?
    suspend fun moodGenres(): List<String>

    object Default : DiscoveryGateway {
        override suspend fun visitorData(): Result<String> = YouTube.visitorData()

        /**
         * Radio / watch-next queue for [videoId] plus related songs when YouTube exposes
         * a related tab. Live probe (2026-12-24) showed `next()` returns ~50 mixed-artist
         * tracks for an anonymous session; the related endpoint is usually absent there.
         */
        override suspend fun radioTracks(videoId: String): List<DesktopTrack> = runCatching {
            val result = YouTube.next(WatchEndpoint(videoId = videoId)).getOrNull()
                ?: return@runCatching emptyList()
            val radio = result.items.map { it.toDesktopTrack() }
            val related = result.relatedEndpoint
                ?.let { endpoint -> YouTube.related(endpoint).getOrNull() }
                ?.songs
                ?.map { it.toDesktopTrack() }
                .orEmpty()
            (related + radio).distinctBy { it.id }
        }.getOrDefault(emptyList())

        override suspend fun searchTracks(query: String): List<DesktopTrack> = runCatching {
            YouTube.search(query, YouTube.SearchFilter.FILTER_SONG)
                .getOrNull()
                ?.items
                ?.filterIsInstance<SongItem>()
                ?.map { it.toDesktopTrack() }
                .orEmpty()
        }.getOrDefault(emptyList())

        override suspend fun searchArtists(query: String): List<DiscoveryArtist> = runCatching {
            YouTube.search(query, YouTube.SearchFilter.FILTER_ARTIST)
                .getOrNull()
                ?.items
                ?.filterIsInstance<ArtistItem>()
                ?.map { it.toDiscoveryArtist() }
                .orEmpty()
        }.getOrDefault(emptyList())

        override suspend fun searchAlbums(query: String): List<DiscoveryAlbum> = runCatching {
            YouTube.search(query, YouTube.SearchFilter.FILTER_ALBUM)
                .getOrNull()
                ?.items
                ?.filterIsInstance<AlbumItem>()
                ?.map { it.toDiscoveryAlbum() }
                .orEmpty()
        }.getOrDefault(emptyList())

        override suspend fun newReleaseAlbums(): List<DiscoveryAlbum> = runCatching {
            val direct = YouTube.newReleaseAlbums().getOrNull().orEmpty()
            val albums = direct.ifEmpty { YouTube.explore().getOrNull()?.newReleaseAlbums.orEmpty() }
            albums.map { it.toDiscoveryAlbum() }
        }.getOrDefault(emptyList())

        override suspend fun albumTracks(browseId: String): List<DesktopTrack> = runCatching {
            YouTube.album(browseId, withSongs = true)
                .getOrNull()
                ?.songs
                ?.map { it.toDesktopTrack() }
                .orEmpty()
        }.getOrDefault(emptyList())

        override suspend fun albumDetail(browseId: String): DiscoveryAlbumDetail? = providerOrNull {
            val page = YouTube.album(browseId, withSongs = true).getOrNull() ?: return@providerOrNull null
            val album = page.album.toDiscoveryAlbum()
            DiscoveryAlbumDetail(
                album = album,
                artists = page.album.artists.orEmpty()
                    .filter { it.name.isNotBlank() }
                    .map { DiscoveryArtist(id = it.id, name = it.name) },
                albumType = page.albumType?.trim()?.takeIf { it.isNotEmpty() },
                releaseDate = page.releaseDate?.trim()?.takeIf { it.isNotEmpty() },
                tracks = page.songs.map { it.toDesktopTrack() },
            )
        }

        override suspend fun artistDetail(browseId: String): DiscoveryArtistDetail? = providerOrNull {
            val page = YouTube.artist(browseId).getOrNull() ?: return@providerOrNull null
            val base = page.artist.toDiscoveryArtist()
            val artist = if (base.name.isBlank()) base.copy(name = "Artist") else base
            // Only map sections YouTube Music actually returned; missing shelves stay empty.
            val sections = page.sections
            val topSongs = sections
                .firstOrNull { it.title.contains("song", ignoreCase = true) }
                ?.items
                ?.filterIsInstance<SongItem>()
                ?.map { it.toDesktopTrack() }
                .orEmpty()
            fun albumsMatching(predicate: (String) -> Boolean): List<DiscoveryAlbum> =
                sections.filter { predicate(it.title) }
                    .flatMap { it.items.filterIsInstance<AlbumItem>() }
                    .map { it.withArtistFallback(artist.name) }
            val relatedSection = sections.firstOrNull { section ->
                val artists = section.items.filterIsInstance<ArtistItem>()
                artists.isNotEmpty() && artists.size == section.items.size
            }
            DiscoveryArtistDetail(
                artist = artist,
                description = page.description?.trim()?.takeIf { it.isNotEmpty() },
                topSongs = topSongs,
                albums = albumsMatching { it.contains("album", ignoreCase = true) },
                singles = albumsMatching {
                    it.contains("single", ignoreCase = true) || it.contains("EP", ignoreCase = true)
                },
                relatedArtists = relatedSection?.items
                    ?.filterIsInstance<ArtistItem>()
                    ?.map { it.toDiscoveryArtist() }
                    .orEmpty(),
                relatedTitle = relatedSection?.title?.trim()?.takeIf { it.isNotEmpty() },
            )
        }

        override suspend fun moodGenres(): List<String> = runCatching {
            YouTube.moodAndGenres().getOrNull().orEmpty().flatMap { it.items }.map { it.title }
        }.getOrDefault(emptyList())

        /**
         * YouTube Music home shelves. In the anonymous live session `home()` returned
         * playlist shelves rather than song shelves, so a shelf's first playlist is
         * browsed to obtain its real track list. Shelves that are empty are dropped.
         */
        override suspend fun homeSections(): List<DiscoverySection> = runCatching {
            val page = YouTube.home().getOrNull() ?: return@runCatching emptyList()
            coroutineScope {
                page.sections.take(3).map { section ->
                    async {
                        runCatching {
                            val songs = section.items
                                .filterIsInstance<SongItem>()
                                .map { it.toDesktopTrack() }
                            if (songs.isNotEmpty()) {
                                return@runCatching DiscoverySection(section.title, songs)
                            }
                            val playlist = section.items.filterIsInstance<PlaylistItem>().firstOrNull()
                                ?: return@runCatching null
                            val tracks = YouTube.playlist(playlist.id)
                                .getOrNull()
                                ?.songs
                                ?.map { it.toDesktopTrack() }
                                .orEmpty()
                            if (tracks.isEmpty()) null else DiscoverySection(section.title, tracks)
                        }.getOrNull()
                    }
                }.awaitAll().filterNotNull().filter { it.tracks.isNotEmpty() }
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * Repository for music discovery. Wraps [DiscoveryGateway] with session setup and
 * artist-preference filtering. All failures degrade to empty lists (never fake data).
 */
class DiscoveryRepository(
    private val gateway: DiscoveryGateway = DiscoveryGateway.Default,
    private val visitorData: () -> String? = { YouTube.visitorData },
    private val setVisitorData: (String) -> Unit = { YouTube.visitorData = it },
) : FeedSource {
    private val sessionMutex = Mutex()

    private suspend fun ensureSession() {
        if (visitorData() != null) return
        sessionMutex.withLock {
            if (visitorData() == null) {
                gateway.visitorData().getOrNull()?.takeIf { it.isNotBlank() }?.let(setVisitorData)
            }
        }
    }

    private suspend fun <T> safeList(block: suspend () -> List<T>): List<T> = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }

    /** Radio / watch-next tracks for [track], excluding the seed itself. */
    override suspend fun radioTracks(track: DesktopTrack): List<DesktopTrack> = safeList {
        ensureSession()
        gateway.radioTracks(track.id)
            .filter { it.id != track.id }
            .distinctBy { it.id }
            .take(40)
    }

    /**
     * Top songs by [artistName]: YouTube Music song search filtered to tracks performed
     * by the artist (falls back to the raw search when no track matches the name).
     */
    override suspend fun artistTopTracks(artistName: String): List<DesktopTrack> = safeList {
        ensureSession()
        val query = artistName.trim()
        if (query.isEmpty()) return@safeList emptyList()
        val results = gateway.searchTracks(query).distinctBy { it.id }
        val needle = query.lowercase(Locale.ROOT)
        val byArtist = results.filter { track ->
            track.artists.any { artist ->
                val name = artist.name.lowercase(Locale.ROOT)
                name.isNotBlank() && (name.contains(needle) || needle.contains(name))
            }
        }
        byArtist.ifEmpty { results }.take(10)
    }

    override suspend fun searchArtists(query: String): List<DiscoveryArtist> = safeList {
        ensureSession()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@safeList emptyList()
        gateway.searchArtists(trimmed)
            .filter { it.name.isNotBlank() }
            .distinctBy { it.name.lowercase(Locale.ROOT) }
            .take(8)
    }

    override suspend fun searchAlbums(query: String): List<DiscoveryAlbum> = safeList {
        ensureSession()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@safeList emptyList()
        gateway.searchAlbums(trimmed)
            .filter { it.title.isNotBlank() }
            .distinctBy { it.browseId }
            .take(10)
    }

    private suspend fun newReleaseAlbumsOrThrow(): List<DiscoveryAlbum> {
        ensureSession()
        return gateway.newReleaseAlbums()
            .filter { it.title.isNotBlank() && it.browseId.isNotBlank() }
            .distinctBy { it.browseId }
            .take(24)
    }

    override suspend fun newReleaseAlbums(): List<DiscoveryAlbum> = safeList { newReleaseAlbumsOrThrow() }

    private suspend fun homeSectionsOrThrow(): List<DiscoverySection> {
        ensureSession()
        return gateway.homeSections()
            .mapNotNull { section ->
                val tracks = section.tracks.distinctBy { it.id }
                if (tracks.isEmpty()) null else section.copy(tracks = tracks)
            }
            .take(4)
    }

    override suspend fun homeSections(): List<DiscoverySection> = safeList { homeSectionsOrThrow() }

    suspend fun albumTracks(browseId: String): List<DesktopTrack> = safeList {
        ensureSession()
        if (browseId.isBlank()) return@safeList emptyList()
        gateway.albumTracks(browseId).distinctBy { it.id }
    }

    /** Full album detail; null means the provider page could not be loaded (not an empty album). */
    suspend fun albumDetail(browseId: String): DiscoveryAlbumDetail? = try {
        ensureSession()
        if (browseId.isBlank()) null else gateway.albumDetail(browseId)?.let { detail ->
            detail.copy(
                artists = detail.artists
                    .filter { it.name.isNotBlank() }
                    .distinctBy { it.id ?: it.name.lowercase(Locale.ROOT) },
                albumType = detail.albumType?.trim()?.takeIf { it.isNotEmpty() },
                releaseDate = detail.releaseDate?.trim()?.takeIf { it.isNotEmpty() },
                tracks = detail.tracks.distinctBy { it.id },
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /** Full artist detail; null means the provider page could not be loaded. */
    suspend fun artistDetail(browseId: String): DiscoveryArtistDetail? = try {
        ensureSession()
        if (browseId.isBlank()) null else gateway.artistDetail(browseId)?.let { detail ->
            detail.copy(
                topSongs = detail.topSongs.distinctBy { it.id },
                albums = detail.albums
                    .filter { it.title.isNotBlank() && it.browseId.isNotBlank() }
                    .distinctBy { it.browseId },
                singles = detail.singles
                    .filter { it.title.isNotBlank() && it.browseId.isNotBlank() }
                    .distinctBy { it.browseId },
                relatedArtists = detail.relatedArtists
                    .filter { it.name.isNotBlank() && !it.id.isNullOrBlank() }
                    .distinctBy { it.id },
                relatedTitle = detail.relatedTitle?.trim()?.takeIf { it.isNotEmpty() },
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private suspend fun <T> capture(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun exploreContent(): ExploreContent = coroutineScope {
        val albums = async { capture { newReleaseAlbumsOrThrow() } }
        val sections = async { capture { homeSectionsOrThrow() } }
        val albumResult = albums.await()
        val sectionResult = sections.await()
        ExploreContent(
            newReleaseAlbums = albumResult.getOrDefault(emptyList()),
            homeSections = sectionResult.getOrDefault(emptyList()),
            failedSources = buildList {
                if (albumResult.isFailure) add("New releases")
                if (sectionResult.isFailure) add("Home picks")
            },
        )
    }

    /** Real YouTube Music mood/genre titles used as browse-category shortcuts on Search. */
    suspend fun browseCategories(): List<String> = safeList {
        ensureSession()
        gateway.moodGenres()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(12)
    }
}
