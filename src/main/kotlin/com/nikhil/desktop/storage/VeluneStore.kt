package com.nikhil.desktop.storage

import com.nikhil.desktop.model.DesktopTrack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import java.nio.file.Path
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Serializable
data class SavedTrack(val trackId: String, val addedAt: Long)

@Serializable
data class SavedAlbum(
    val id: String,
    val title: String,
    val artistName: String? = null,
    val thumbnailUrl: String? = null,
    val addedAt: Long,
)

@Serializable
data class FollowedArtist(
    val id: String,
    val name: String,
    val thumbnailUrl: String? = null,
    val addedAt: Long,
)

@Serializable
data class Playlist(
    val id: String,
    val name: String,
    val trackIds: List<String> = emptyList(),
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class HistoryEntry(
    val entryId: Long,
    val trackId: String,
    val playedAt: Long,
    val playedMs: Long = 0,
    val completed: Boolean = false,
)

@Serializable
data class LibraryData(
    val tracks: Map<String, DesktopTrack> = emptyMap(),
    val savedTracks: List<SavedTrack> = emptyList(),
    val savedAlbums: List<SavedAlbum> = emptyList(),
    val followedArtists: List<FollowedArtist> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val nextId: Long = 1,
)

data class TrackStat(
    val track: DesktopTrack,
    val plays: Int,
    val listeningMs: Long,
    val lastPlayedAt: Long,
)

data class ArtistStat(
    val name: String,
    val plays: Int,
    val listeningMs: Long,
)

data class DayStat(
    val date: LocalDate,
    val plays: Int,
    val listeningMs: Long,
)

data class ListeningStats(
    val totalPlays: Int,
    val uniqueTracks: Int,
    val totalListeningMs: Long,
    val topTracks: List<TrackStat>,
    val topArtists: List<ArtistStat>,
    val last14Days: List<DayStat>,
)

/**
 * Persistent local library (saved songs/albums/artists, local playlists) plus
 * listening history and statistics. Backed by an atomic JSON file. All mutations are
 * serialized on one lock and persisted before the StateFlow is updated, so the UI
 * never observes state that failed to save.
 */
class VeluneStore private constructor(
    private val fileStore: JsonFileStore<LibraryData>,
    initial: LibraryData,
) {
    private val lock = Any()
    private val _data = MutableStateFlow(initial)
    val data: StateFlow<LibraryData> = _data.asStateFlow()

    val recoveryNote: String? get() = fileStore.lastRecoveryNote

    /** Appends newest-last; lookups can use `track(id)`. */
    fun track(id: String): DesktopTrack? = _data.value.tracks[id]

    fun isTrackSaved(trackId: String): Boolean = _data.value.savedTracks.any { it.trackId == trackId }

    fun saveTrack(track: DesktopTrack, now: Long = System.currentTimeMillis()): Boolean = mutate { data ->
        if (data.savedTracks.any { it.trackId == track.id }) return@mutate null
        data.copy(
            tracks = data.tracks + (track.id to track),
            savedTracks = data.savedTracks + SavedTrack(track.id, now),
        )
    } != null

    fun removeTrack(trackId: String): Boolean = mutate { data ->
        if (data.savedTracks.none { it.trackId == trackId }) return@mutate null
        data.copy(savedTracks = data.savedTracks.filterNot { it.trackId == trackId })
    } != null

    fun toggleTrackSaved(track: DesktopTrack, now: Long = System.currentTimeMillis()): Boolean {
        return if (isTrackSaved(track.id)) {
            removeTrack(track.id); false
        } else {
            saveTrack(track, now); true
        }
    }

    fun saveAlbum(track: DesktopTrack, now: Long = System.currentTimeMillis()): Boolean = mutate { data ->
        val album = track.album ?: throw IllegalArgumentException("Track has no album")
        if (data.savedAlbums.any { it.id == album.id }) return@mutate null
        data.copy(
            tracks = data.tracks + (track.id to track),
            savedAlbums = data.savedAlbums + SavedAlbum(
                id = album.id,
                title = album.title,
                artistName = track.artistDisplay.ifBlank { null },
                thumbnailUrl = track.thumbnailUrl,
                addedAt = now,
            ),
        )
    } != null

    fun isAlbumSaved(albumId: String): Boolean = _data.value.savedAlbums.any { it.id == albumId }

    fun saveAlbum(
        id: String,
        title: String,
        artistName: String? = null,
        thumbnailUrl: String? = null,
        now: Long = System.currentTimeMillis(),
    ): Boolean {
        val cleanId = id.trim()
        val cleanTitle = title.trim()
        if (cleanId.isEmpty() || cleanTitle.isEmpty()) return false
        return mutate { data ->
            if (data.savedAlbums.any { it.id == cleanId }) return@mutate null
            data.copy(
                savedAlbums = data.savedAlbums + SavedAlbum(
                    id = cleanId,
                    title = cleanTitle,
                    artistName = artistName?.trim()?.takeIf { it.isNotEmpty() },
                    thumbnailUrl = thumbnailUrl?.takeIf { it.isNotBlank() },
                    addedAt = now,
                ),
            )
        } != null
    }

    fun toggleAlbumSaved(
        id: String,
        title: String,
        artistName: String? = null,
        thumbnailUrl: String? = null,
        now: Long = System.currentTimeMillis(),
    ): Boolean {
        if (isAlbumSaved(id.trim())) {
            removeAlbum(id.trim()); return false
        }
        saveAlbum(id, title, artistName, thumbnailUrl, now); return true
    }

    fun removeAlbum(albumId: String): Boolean = mutate { data ->
        if (data.savedAlbums.none { it.id == albumId }) return@mutate null
        data.copy(savedAlbums = data.savedAlbums.filterNot { it.id == albumId })
    } != null

    fun isArtistFollowed(artistId: String): Boolean = _data.value.followedArtists.any { it.id == artistId }

    fun followArtist(artist: DesktopTrack.DesktopArtist, now: Long = System.currentTimeMillis()): Boolean {
        val id = artist.id ?: return false
        return followArtist(id, artist.name, artist.thumbnailUrl, now)
    }

    fun followArtist(
        id: String,
        name: String,
        thumbnailUrl: String? = null,
        now: Long = System.currentTimeMillis(),
    ): Boolean {
        val cleanId = id.trim()
        val cleanName = name.trim()
        if (cleanId.isEmpty() || cleanName.isEmpty()) return false
        return mutate { data ->
            if (data.followedArtists.any { it.id == cleanId }) return@mutate null
            data.copy(
                followedArtists = data.followedArtists + FollowedArtist(
                    id = cleanId,
                    name = cleanName,
                    thumbnailUrl = thumbnailUrl?.takeIf { it.isNotBlank() },
                    addedAt = now,
                ),
            )
        } != null
    }

    fun toggleArtistFollowed(
        id: String,
        name: String,
        thumbnailUrl: String? = null,
        now: Long = System.currentTimeMillis(),
    ): Boolean {
        if (isArtistFollowed(id.trim())) {
            unfollowArtist(id.trim()); return false
        }
        followArtist(id, name, thumbnailUrl, now); return true
    }

    fun unfollowArtist(artistId: String): Boolean = mutate { data ->
        if (data.followedArtists.none { it.id == artistId }) return@mutate null
        data.copy(followedArtists = data.followedArtists.filterNot { it.id == artistId })
    } != null

    fun createPlaylist(name: String, now: Long = System.currentTimeMillis()): Playlist = synchronized(lock) {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "Playlist name cannot be empty" }
        require(clean.length <= 100) { "Playlist name is too long" }
        val current = _data.value
        val playlist = Playlist(
            id = "pl-${current.nextId}",
            name = clean,
            createdAt = now,
            updatedAt = now,
        )
        commit(current.copy(playlists = current.playlists + playlist, nextId = current.nextId + 1))
        playlist
    }

    fun renamePlaylist(playlistId: String, name: String, now: Long = System.currentTimeMillis()): Boolean {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "Playlist name cannot be empty" }
        return mutate { data ->
            if (data.playlists.none { it.id == playlistId }) return@mutate null
            data.copy(playlists = data.playlists.map {
                if (it.id == playlistId) it.copy(name = clean, updatedAt = now) else it
            })
        } != null
    }

    fun deletePlaylist(playlistId: String): Boolean = mutate { data ->
        if (data.playlists.none { it.id == playlistId }) return@mutate null
        data.copy(playlists = data.playlists.filterNot { it.id == playlistId })
    } != null

    fun addToPlaylist(playlistId: String, track: DesktopTrack, now: Long = System.currentTimeMillis()): Boolean = mutate { data ->
        val playlist = data.playlists.firstOrNull { it.id == playlistId } ?: return@mutate null
        if (track.id in playlist.trackIds) return@mutate null
        data.copy(
            tracks = data.tracks + (track.id to track),
            playlists = data.playlists.map {
                if (it.id == playlistId && track.id !in it.trackIds) {
                    it.copy(trackIds = it.trackIds + track.id, updatedAt = now)
                } else it
            },
        )
    } != null

    fun addTracksToPlaylist(playlistId: String, tracks: List<DesktopTrack>, now: Long = System.currentTimeMillis()): Int {
        if (tracks.isEmpty()) return 0
        var added = 0
        mutate { data ->
            val playlist = data.playlists.firstOrNull { it.id == playlistId } ?: return@mutate null
            val newIds = tracks.map { it.id }.filter { it !in playlist.trackIds }.distinct()
            if (newIds.isEmpty()) return@mutate null
            added = newIds.size
            data.copy(
                tracks = data.tracks + tracks.associateBy { it.id },
                playlists = data.playlists.map {
                    if (it.id == playlistId) it.copy(trackIds = it.trackIds + newIds, updatedAt = now) else it
                },
            )
        }
        return added
    }

    fun removeFromPlaylist(playlistId: String, trackId: String, now: Long = System.currentTimeMillis()): Boolean = mutate { data ->
        val playlist = data.playlists.firstOrNull { it.id == playlistId } ?: return@mutate null
        if (trackId !in playlist.trackIds) return@mutate null
        data.copy(playlists = data.playlists.map {
            if (it.id == playlistId) it.copy(trackIds = it.trackIds - trackId, updatedAt = now) else it
        })
    } != null

    fun movePlaylistTrack(playlistId: String, fromIndex: Int, toIndex: Int, now: Long = System.currentTimeMillis()): Boolean = mutate { data ->
        val playlist = data.playlists.firstOrNull { it.id == playlistId } ?: return@mutate null
        if (fromIndex !in playlist.trackIds.indices || toIndex !in playlist.trackIds.indices || fromIndex == toIndex) {
            return@mutate null
        }
        val ids = playlist.trackIds.toMutableList()
        val moved = ids.removeAt(fromIndex)
        ids.add(toIndex, moved)
        data.copy(playlists = data.playlists.map {
            if (it.id == playlistId) it.copy(trackIds = ids, updatedAt = now) else it
        })
    } != null

    /**
     * Records the start of a play and returns the history entry id so the caller can
     * finalise played time / completion. Oldest entries beyond [MAX_HISTORY] are pruned.
     */
    fun recordPlayStart(track: DesktopTrack, now: Long = System.currentTimeMillis()): Long = synchronized(lock) {
        val current = _data.value
        val entryId = current.nextId
        val entry = HistoryEntry(entryId = entryId, trackId = track.id, playedAt = now)
        val history = (current.history + entry).let {
            if (it.size > MAX_HISTORY) it.drop(it.size - MAX_HISTORY) else it
        }
        commit(
            current.copy(
                tracks = current.tracks + (track.id to track),
                history = history,
                nextId = entryId + 1,
            ),
        )
        entryId
    }

    fun finishPlay(entryId: Long, playedMs: Long, completed: Boolean): Boolean = mutate { data ->
        if (data.history.none { it.entryId == entryId }) return@mutate null
        data.copy(history = data.history.map {
            if (it.entryId == entryId) {
                it.copy(playedMs = playedMs.coerceAtLeast(0), completed = completed)
            } else it
        })
    } != null

    fun removeHistoryEntry(entryId: Long): Boolean = mutate { data ->
        if (data.history.none { it.entryId == entryId }) return@mutate null
        data.copy(history = data.history.filterNot { it.entryId == entryId })
    } != null

    fun clearHistory(): Boolean = mutate { data ->
        if (data.history.isEmpty()) return@mutate null
        data.copy(history = emptyList())
    } != null

    /** History newest first, resolved against the track catalog. */
    fun recentHistory(limit: Int = 100): List<Pair<HistoryEntry, DesktopTrack>> {
        val data = _data.value
        return data.history.asReversed().asSequence()
            .mapNotNull { entry -> data.tracks[entry.trackId]?.let { entry to it } }
            .take(limit)
            .toList()
    }

    fun listeningStats(now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): ListeningStats {
        val data = _data.value
        val entries = data.history
        val tracksById = data.tracks

        val byTrack = entries.groupBy { it.trackId }
        val topTracks = byTrack.mapNotNull { (trackId, list) ->
            val track = tracksById[trackId] ?: return@mapNotNull null
            TrackStat(
                track = track,
                plays = list.size,
                listeningMs = list.sumOf { it.playedMs },
                lastPlayedAt = list.maxOf { it.playedAt },
            )
        }.sortedWith(compareByDescending<TrackStat> { it.plays }.thenByDescending { it.lastPlayedAt })

        val byArtist = mutableMapOf<String, Pair<Int, Long>>()
        for ((trackId, list) in byTrack) {
            val track = tracksById[trackId] ?: continue
            val names = track.artists.map { it.name }.ifEmpty { listOf("Unknown artist") }
            for (name in names.distinct()) {
                val prev = byArtist[name] ?: (0 to 0L)
                byArtist[name] = (prev.first + list.size) to (prev.second + list.sumOf { it.playedMs })
            }
        }
        val topArtists = byArtist.map { (name, v) -> ArtistStat(name, v.first, v.second) }
            .sortedWith(compareByDescending<ArtistStat> { it.plays }.thenByDescending { it.listeningMs })

        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val days = (13 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val dayEntries = entries.filter {
                Instant.ofEpochMilli(it.playedAt).atZone(zone).toLocalDate() == date
            }
            DayStat(date = date, plays = dayEntries.size, listeningMs = dayEntries.sumOf { it.playedMs })
        }

        return ListeningStats(
            totalPlays = entries.size,
            uniqueTracks = byTrack.size,
            totalListeningMs = entries.sumOf { it.playedMs },
            topTracks = topTracks,
            topArtists = topArtists,
            last14Days = days,
        )
    }

    /** Returns the old value when no change was necessary, or the new one. */
    private inline fun mutate(transform: (LibraryData) -> LibraryData?): LibraryData? = synchronized(lock) {
        val current = _data.value
        val next = transform(current) ?: return null
        if (next == current) return current
        commit(next)
        next
    }

    private fun commit(next: LibraryData) {
        fileStore.save(next)
        _data.value = next
    }

    companion object {
        const val MAX_HISTORY = 500

        fun open(file: Path = VelunePaths.libraryFile()): VeluneStore {
            val fileStore = JsonFileStore(file, LibraryData.serializer(), { LibraryData() })
            return VeluneStore(fileStore, fileStore.load())
        }
    }
}
