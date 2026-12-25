/*
 * Velune Desktop — personalized Home feed engine.
 * Pure, unit-testable recommendation logic built ONLY from real listening history,
 * saved music and genuine YouTube Music discovery data (radio/watch-next, artist
 * search, album search, home shelves). No random or fabricated content is generated.
 *
 * Copyright (C) 2026 Velune Desktop port. Licensed under GPL-3.0.
 */

package com.nikhil.desktop.discovery

import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.music.DiscoveryAlbum
import com.nikhil.desktop.music.DiscoveryArtist
import com.nikhil.desktop.music.DiscoverySection
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.util.Locale

/** One artist in the user's taste profile, with a combined weight from listening + saves. */
data class TasteArtist(val name: String, val weight: Int)

/**
 * What the user's listening says about their taste, derived from real history + saves.
 * [seedTracks] are distinct tracks from different artists used to ask YouTube Music
 * for radio/watch-next recommendations; [artists] spans multiple artists so picks are
 * never restricted to one artist.
 */
data class TasteProfile(
    val artists: List<TasteArtist> = emptyList(),
    val seedTracks: List<DesktopTrack> = emptyList(),
    val recentTracks: List<DesktopTrack> = emptyList(),
    val savedTracks: List<DesktopTrack> = emptyList(),
    val knownTrackIds: Set<String> = emptySet(),
    val knownArtistNames: Set<String> = emptySet(),
    val lastPlayedArtist: String? = null,
) {
    val isFresh: Boolean get() = recentTracks.isEmpty() && savedTracks.isEmpty()

    fun fingerprint(): String = buildString {
        append(if (isFresh) "fresh" else "returning")
        append('|')
        artists.forEach { append(it.name.lowercase(Locale.ROOT)).append(':').append(it.weight).append(',') }
        append('|')
        seedTracks.forEach { append(it.id).append(',') }
        append('|')
        knownTrackIds.sorted().forEach { append(it).append(',') }
    }
}

fun normaliseArtist(name: String): String = name.trim().lowercase(Locale.ROOT)

private fun primaryArtist(track: DesktopTrack): String? =
    track.artists.firstOrNull()?.name?.trim()?.takeIf { it.isNotEmpty() }

/**
 * Builds the taste profile from real data:
 * - recent: distinct history tracks, newest first
 * - playCounts: how many times each track id appears in history
 * - saved: saved tracks, newest first
 * - followedArtists: followed artist names (optional)
 */
fun buildTasteProfile(
    recent: List<DesktopTrack>,
    saved: List<DesktopTrack>,
    playCounts: Map<String, Int> = emptyMap(),
    followedArtists: List<String> = emptyList(),
    maxArtists: Int = 6,
): TasteProfile {
    val recentDistinct = recent.distinctBy { it.id }
    val savedDistinct = saved.distinctBy { it.id }
    val savedIds = savedDistinct.mapTo(mutableSetOf()) { it.id }
    val recentIds = recentDistinct.mapTo(mutableSetOf()) { it.id }

    val weights = linkedMapOf<String, Int>()
    val keyByNormalised = mutableMapOf<String, String>()

    fun addArtist(rawName: String, weight: Int) {
        val key = normaliseArtist(rawName)
        if (key.isEmpty()) return
        val display = keyByNormalised.getOrPut(key) { rawName.trim() }
        weights[display] = (weights[display] ?: 0) + weight
    }

    recentDistinct.forEachIndexed { index, track ->
        val plays = (playCounts[track.id] ?: 1).coerceAtLeast(1)
        val recencyBonus = if (index < 5) 1 else 0
        val savedBonus = if (track.id in savedIds) 2 else 0
        track.artists.take(2).forEach { addArtist(it.name, plays * 2 + recencyBonus + savedBonus) }
    }
    savedDistinct.forEach { track ->
        val weight = if (track.id in recentIds) 1 else 3
        track.artists.take(2).forEach { addArtist(it.name, weight) }
    }
    followedArtists.forEach { addArtist(it, 1) }

    val rankedArtists = weights.entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key.lowercase(Locale.ROOT) })
        .take(maxArtists)
        .map { TasteArtist(it.key, it.value) }

    // Seed tracks for radio/next: highest-played distinct tracks, spread across artists.
    val rankedForSeeds = recentDistinct.sortedWith(
        compareByDescending<DesktopTrack> { playCounts[it.id] ?: 1 }
            .thenBy { recentDistinct.indexOf(it) },
    )
    val seeds = mutableListOf<DesktopTrack>()
    val seedArtists = mutableSetOf<String>()
    for (track in rankedForSeeds) {
        val artistKey = primaryArtist(track)?.let(::normaliseArtist)
        if (artistKey != null && !seedArtists.add(artistKey)) continue
        seeds += track
        if (seeds.size >= 3) break
    }
    if (seeds.size < 3) {
        for (track in recentDistinct) {
            if (seeds.none { it.id == track.id }) seeds += track
            if (seeds.size >= 3) break
        }
    }

    val knownArtists = buildSet {
        recentDistinct.forEach { t -> t.artists.forEach { add(normaliseArtist(it.name)) } }
        savedDistinct.forEach { t -> t.artists.forEach { add(normaliseArtist(it.name)) } }
        followedArtists.forEach { add(normaliseArtist(it)) }
        remove("")
    }

    return TasteProfile(
        artists = rankedArtists,
        seedTracks = seeds,
        recentTracks = recentDistinct,
        savedTracks = savedDistinct,
        knownTrackIds = recentIds + savedIds,
        knownArtistNames = knownArtists,
        lastPlayedArtist = recentDistinct.firstOrNull()?.let(::primaryArtist),
    )
}

/**
 * Round-robin mix across candidate [pools]. Each round takes at most one accepted track
 * per pool, so recommendations stay varied across sources and artists. Tracks in
 * [excludeIds] are skipped, duplicate ids are dropped, and each artist is capped at
 * [maxPerArtist] (overridable per artist by [artistCaps]).
 */
fun mixTracks(
    pools: List<List<DesktopTrack>>,
    excludeIds: Set<String> = emptySet(),
    maxPerArtist: Int = 2,
    limit: Int = 12,
    artistCaps: Map<String, Int> = emptyMap(),
): List<DesktopTrack> {
    if (limit <= 0) return emptyList()
    val result = mutableListOf<DesktopTrack>()
    val seen = excludeIds.toMutableSet()
    val perArtist = mutableMapOf<String, Int>()
    val iterators = pools.filter { it.isNotEmpty() }.map { it.iterator() }
    var progressed = true
    while (result.size < limit && progressed) {
        progressed = false
        for (iterator in iterators) {
            if (result.size >= limit) break
            while (iterator.hasNext()) {
                val track = iterator.next()
                if (track.id in seen) continue
                val artistKey = primaryArtist(track)?.let(::normaliseArtist).orEmpty()
                val cap = artistCaps[artistKey] ?: maxPerArtist
                val used = perArtist[artistKey] ?: 0
                if (artistKey.isNotEmpty() && used >= cap) continue
                seen += track.id
                perArtist[artistKey] = used + 1
                result += track
                progressed = true
                break
            }
        }
    }
    return result
}

/** New artists to suggest, excluding artists already in the user's taste. Artwork preferred. */
fun pickArtistsYouMayLike(
    candidates: List<DiscoveryArtist>,
    knownArtistNames: Set<String>,
    limit: Int = 8,
): List<DiscoveryArtist> {
    val seen = mutableSetOf<String>()
    val result = mutableListOf<DiscoveryArtist>()
    val ordered = candidates.sortedByDescending { !it.thumbnailUrl.isNullOrBlank() }
    for (candidate in ordered) {
        val key = normaliseArtist(candidate.name)
        if (key.isEmpty() || key in knownArtistNames || !seen.add(key)) continue
        result += candidate
        if (result.size >= limit) break
    }
    return result
}

/** Albums not already in the user's collection, de-duplicated by browse id and capped per artist. */
fun pickAlbumsYouMayEnjoy(
    candidates: List<DiscoveryAlbum>,
    knownAlbumKeys: Set<String>,
    limit: Int = 10,
    maxPerArtist: Int = 3,
): List<DiscoveryAlbum> {
    val seen = mutableSetOf<String>()
    val perArtist = mutableMapOf<String, Int>()
    val result = mutableListOf<DiscoveryAlbum>()
    for (album in candidates) {
        if (album.browseId.isBlank() || album.title.isBlank()) continue
        if (normaliseArtist(album.title) in knownAlbumKeys) continue
        if (!seen.add(album.browseId)) continue
        val artistKey = album.artistName?.let(::normaliseArtist).orEmpty()
        if (artistKey.isNotEmpty()) {
            val used = perArtist[artistKey] ?: 0
            if (used >= maxPerArtist) continue
            perArtist[artistKey] = used + 1
        }
        result += album
        if (result.size >= limit) break
    }
    return result
}

/** Round-robin interleave of several candidate lists (keeps artists mixed across sources). */
fun <T> interleave(lists: List<List<T>>): List<T> {
    val result = mutableListOf<T>()
    val iterators = lists.filter { it.isNotEmpty() }.map { it.iterator() }
    var progressed = true
    while (progressed) {
        progressed = false
        for (iterator in iterators) {
            if (iterator.hasNext()) {
                result += iterator.next()
                progressed = true
            }
        }
    }
    return result
}

/** Real discovery data the Home feed builder needs (implemented by DiscoveryRepository). */
interface FeedSource {
    suspend fun radioTracks(track: DesktopTrack): List<DesktopTrack>
    suspend fun artistTopTracks(artistName: String): List<DesktopTrack>
    suspend fun searchArtists(query: String): List<DiscoveryArtist>
    suspend fun searchAlbums(query: String): List<DiscoveryAlbum>
    suspend fun homeSections(): List<DiscoverySection>
    suspend fun newReleaseAlbums(): List<DiscoveryAlbum>
}

/** Personalized Home sections. Everything is real data; empty sections are simply hidden. */
data class HomeFeed(
    val isLoading: Boolean = false,
    val madeForYou: List<DesktopTrack> = emptyList(),
    val moreLikeYou: List<DesktopTrack> = emptyList(),
    val discoverNew: List<DesktopTrack> = emptyList(),
    val artistsYouMayLike: List<DiscoveryArtist> = emptyList(),
    val albumsYouMayEnjoy: List<DiscoveryAlbum> = emptyList(),
    val newReleases: List<DiscoveryAlbum> = emptyList(),
    val error: String? = null,
) {
    val hasAnything: Boolean
        get() = madeForYou.isNotEmpty() ||
            moreLikeYou.isNotEmpty() ||
            discoverNew.isNotEmpty() ||
            artistsYouMayLike.isNotEmpty() ||
            albumsYouMayEnjoy.isNotEmpty() ||
            newReleases.isNotEmpty()

    val isEmpty: Boolean get() = !hasAnything && !isLoading && error == null
}

/**
 * Builds the personalized Home feed from real discovery endpoints.
 *
 * Fresh users: real YouTube Music home shelves (Discover something new) + new releases.
 * Returning users:
 *  - "Made for you": top songs across MULTIPLE top artists + radio pools, capped per
 *    artist and excluding known tracks.
 *  - "More like what you listen to": radio/watch-next of up to 3 recent seeds from
 *    different artists, with the most recent artist capped at 1 so picks are not limited
 *    to the artist currently playing.
 *  - "Discover something new": YouTube Music home shelf tracks not already recommended.
 *  - "Artists you may like": artist-search results for top artists + radio artists,
 *    excluding known artists.
 *  - "Albums you might enjoy": album-search results for top artists, excluding known albums.
 *
 * Any source failure degrades to an empty section; this function never invents data.
 */
suspend fun buildHomeFeed(
    profile: TasteProfile,
    source: FeedSource,
    fresh: Boolean = profile.isFresh,
): HomeFeed = coroutineScope {
    if (fresh) {
        val sections = async { runCatching { source.homeSections() }.getOrDefault(emptyList()) }
        val releases = async { runCatching { source.newReleaseAlbums() }.getOrDefault(emptyList()) }
        val discover = sections.await()
            .flatMap { it.tracks }
            .distinctBy { it.id }
            .take(12)
        return@coroutineScope HomeFeed(
            discoverNew = discover,
            newReleases = releases.await().distinctBy { it.browseId }.take(8),
        )
    }

    val topArtists = profile.artists.take(4).map { it.name }
    val seeds = profile.seedTracks.take(3)

    val radioBySeed = seeds.map { seed ->
        async { runCatching { source.radioTracks(seed) }.getOrDefault(emptyList()) }
    }
    val artistTracks = topArtists.map { name ->
        async { runCatching { source.artistTopTracks(name) }.getOrDefault(emptyList()) }
    }
    val artistSearches = topArtists.take(3).map { name ->
        async { runCatching { source.searchArtists(name) }.getOrDefault(emptyList()) }
    }
    val albumSearches = topArtists.take(3).map { name ->
        async { runCatching { source.searchAlbums(name) }.getOrDefault(emptyList()) }
    }
    val homeSectionsAsync = async { runCatching { source.homeSections() }.getOrDefault(emptyList()) }

    val radioPools = radioBySeed.awaitAll()
    val artistPools = artistTracks.awaitAll()
    val seedIds = seeds.map { it.id }.toSet()

    val moreLikeYou = mixTracks(
        pools = radioPools,
        excludeIds = profile.knownTrackIds + seedIds,
        maxPerArtist = 2,
        limit = 12,
        artistCaps = profile.lastPlayedArtist
            ?.let { mapOf(normaliseArtist(it) to 1) }
            .orEmpty(),
    )

    val madeForYou = mixTracks(
        pools = artistPools + radioPools,
        excludeIds = profile.knownTrackIds + moreLikeYou.map { it.id }.toSet() + seedIds,
        maxPerArtist = 2,
        limit = 14,
    )

    val usedIds = profile.knownTrackIds + madeForYou.map { it.id }.toSet() + moreLikeYou.map { it.id }.toSet()
    val discoverNew = homeSectionsAsync.await()
        .flatMap { it.tracks }
        .distinctBy { it.id }
        .filter { it.id !in usedIds }
        .take(12)

    val radioArtists = radioPools.flatten().flatMap { track ->
        track.artists.map { DiscoveryArtist(id = it.id, name = it.name) }
    }
    val searchedArtists = interleave(artistSearches.awaitAll())
    val artistCandidates = if (searchedArtists.any { !it.thumbnailUrl.isNullOrBlank() }) {
        searchedArtists
    } else {
        searchedArtists + radioArtists
    }
    val artistsYouMayLike = pickArtistsYouMayLike(
        candidates = artistCandidates,
        knownArtistNames = profile.knownArtistNames,
        limit = 8,
    )

    val knownAlbumKeys = (profile.recentTracks + profile.savedTracks)
        .mapNotNull { it.album?.title }
        .map(::normaliseArtist)
        .toSet()
    val albumsYouMayEnjoy = pickAlbumsYouMayEnjoy(
        candidates = interleave(albumSearches.awaitAll()),
        knownAlbumKeys = knownAlbumKeys,
        limit = 10,
    )

    HomeFeed(
        madeForYou = madeForYou,
        moreLikeYou = moreLikeYou,
        discoverNew = discoverNew,
        artistsYouMayLike = artistsYouMayLike,
        albumsYouMayEnjoy = albumsYouMayEnjoy,
    )
}
