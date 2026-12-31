package com.nikhil.desktop.storage

import com.nikhil.desktop.model.DesktopTrack
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VeluneStoreTest {

    private fun track(id: String, title: String = "Title $id", artist: String = "Artist $id", album: String? = null) =
        DesktopTrack(
            id = id,
            title = title,
            artists = listOf(DesktopTrack.DesktopArtist(id = "ar-$artist", name = artist)),
            durationMs = 200_000,
            thumbnailUrl = "https://thumb/$id",
            album = album?.let { DesktopTrack.DesktopAlbum(id = "al-$id", title = it) },
        )

    private fun tempFile(name: String = "library.json"): Path =
        Files.createTempDirectory("velune-store-test").resolve(name)

    @Test
    fun saveAndRemoveTracksPersistsAcrossReopen() {
        val file = tempFile()
        val store = VeluneStore.open(file)
        val t1 = track("v1", album = "Album One")
        val t2 = track("v2")

        assertTrue(store.saveTrack(t1, now = 100))
        assertTrue(store.isTrackSaved("v1"))
        assertFalse(store.saveTrack(t1, now = 200)) // duplicate ignored
        assertEquals(1, store.data.value.savedTracks.size)
        assertEquals(t1, store.track("v1"))

        // Reopen: data survives, serialization round-trips nested artists/album.
        val reopened = VeluneStore.open(file)
        assertEquals(listOf("v1"), reopened.data.value.savedTracks.map { it.trackId })
        assertEquals(100, reopened.data.value.savedTracks.first().addedAt)
        assertEquals(t1, reopened.track("v1"))
        assertEquals("Album One", reopened.track("v1")?.album?.title)

        // Toggle: saved -> removed; removed -> saved.
        assertFalse(reopened.toggleTrackSaved(t1, now = 300))
        assertFalse(reopened.isTrackSaved("v1"))
        assertTrue(reopened.toggleTrackSaved(t2, now = 400))
        assertTrue(reopened.isTrackSaved("v2"))
        assertFalse(reopened.removeTrack("missing"))
    }

    @Test
    fun albumAndArtistOperationsValidateInputs() {
        val store = VeluneStore.open(tempFile())
        val noAlbum = track("v1")
        assertFailsWith<IllegalArgumentException> { store.saveAlbum(noAlbum) }
        val withAlbum = track("v2", album = "Album")
        assertTrue(store.saveAlbum(withAlbum, now = 10))
        assertFalse(store.saveAlbum(withAlbum))
        assertEquals(1, store.data.value.savedAlbums.size)
        assertEquals("Album", store.data.value.savedAlbums.first().title)
        assertEquals(10, store.data.value.savedAlbums.first().addedAt)
        assertTrue(store.removeAlbum("al-v2"))
        assertFalse(store.removeAlbum("al-v2"))

        val artist = DesktopTrack.DesktopArtist(id = "ar-1", name = "Artist", thumbnailUrl = "t")
        assertFalse(store.followArtist(DesktopTrack.DesktopArtist(id = null, name = "Anonymous")))
        assertTrue(store.followArtist(artist, now = 20))
        assertFalse(store.followArtist(artist))
        assertEquals("ar-1", store.data.value.followedArtists.single().id)
        assertTrue(store.unfollowArtist("ar-1"))
        assertFalse(store.unfollowArtist("ar-1"))
    }

    @Test
    fun savedAlbumsAndFollowedArtistsToggleValidateAndPersistAcrossReopen() {
        val file = tempFile()
        val store = VeluneStore.open(file)
        assertFalse(store.saveAlbum(" ", "Album"))
        assertFalse(store.saveAlbum("MPREb_x", "  "))
        assertTrue(store.toggleAlbumSaved(" MPREb_1 ", " Album One ", " Artist A ", "https://cover", now = 5))
        assertTrue(store.isAlbumSaved("MPREb_1"))
        assertEquals(
            SavedAlbum("MPREb_1", "Album One", "Artist A", "https://cover", 5),
            store.data.value.savedAlbums.single(),
        )
        assertFalse(store.toggleAlbumSaved("MPREb_1", "Album One"))
        assertFalse(store.isAlbumSaved("MPREb_1"))
        assertTrue(store.toggleAlbumSaved("MPREb_2", "Album Two", null, null, now = 6))

        assertFalse(store.followArtist(" ", "Artist"))
        assertFalse(store.followArtist("UC_1", "  "))
        assertTrue(store.toggleArtistFollowed("UC_1", " Artist One ", "https://a", now = 7))
        assertTrue(store.isArtistFollowed("UC_1"))
        assertFalse(store.toggleArtistFollowed("UC_1", "Artist One"))
        assertTrue(store.toggleArtistFollowed("UC_2", "Artist Two", null, now = 8))

        val reopened = VeluneStore.open(file)
        assertEquals(listOf("MPREb_2"), reopened.data.value.savedAlbums.map { it.id })
        assertEquals(listOf("UC_2"), reopened.data.value.followedArtists.map { it.id })
        assertTrue(reopened.isAlbumSaved("MPREb_2"))
        assertTrue(reopened.isArtistFollowed("UC_2"))
    }

    @Test
    fun playlistLifecycleAndReordering() {
        val store = VeluneStore.open(tempFile())
        assertFailsWith<IllegalArgumentException> { store.createPlaylist("   ") }
        assertFailsWith<IllegalArgumentException> { store.createPlaylist("x".repeat(101)) }

        val first = store.createPlaylist("  Road trip  ", now = 1)
        val second = store.createPlaylist("Focus", now = 2)
        assertEquals("Road trip", first.name)
        assertEquals("pl-1", first.id)
        assertEquals("pl-2", second.id)
        assertEquals(2, store.data.value.playlists.size)

        val a = track("a")
        val b = track("b")
        val c = track("c")
        assertTrue(store.addToPlaylist(first.id, a, now = 3))
        assertFalse(store.addToPlaylist(first.id, a, now = 4)) // duplicate ignored
        assertFalse(store.addToPlaylist("missing", b))
        assertEquals(2, store.addTracksToPlaylist(first.id, listOf(a, b, c, b), now = 5))
        assertEquals(listOf("a", "b", "c"), store.data.value.playlists.first { it.id == first.id }.trackIds)
        assertEquals(0, store.addTracksToPlaylist(first.id, listOf(a)))
        assertEquals(0, store.addTracksToPlaylist("missing", listOf(a)))

        assertTrue(store.movePlaylistTrack(first.id, 0, 2, now = 6))
        assertEquals(listOf("b", "c", "a"), store.data.value.playlists.first { it.id == first.id }.trackIds)
        assertFalse(store.movePlaylistTrack(first.id, 0, 0))
        assertFalse(store.movePlaylistTrack(first.id, 0, 9))
        assertFalse(store.movePlaylistTrack("missing", 0, 1))

        assertTrue(store.renamePlaylist(first.id, "Renamed", now = 7))
        assertFalse(store.renamePlaylist("missing", "Nope"))
        assertFailsWith<IllegalArgumentException> { store.renamePlaylist(first.id, " ") }
        assertEquals("Renamed", store.data.value.playlists.first { it.id == first.id }.name)

        assertTrue(store.removeFromPlaylist(first.id, "b", now = 8))
        assertFalse(store.removeFromPlaylist(first.id, "b"))
        assertEquals(listOf("c", "a"), store.data.value.playlists.first { it.id == first.id }.trackIds)

        // Tracks added through playlists are kept in the persisted catalog.
        assertEquals(setOf("a", "b", "c"), store.data.value.tracks.keys)

        assertTrue(store.deletePlaylist(second.id))
        assertFalse(store.deletePlaylist(second.id))
        assertEquals(1, store.data.value.playlists.size)
        assertNull(store.track("missing"))
    }

    @Test
    fun playlistsSurviveRestartWithTrackCatalog() {
        val file = tempFile()
        val store = VeluneStore.open(file)
        val playlist = store.createPlaylist("Saved mix", now = 1)
        store.addTracksToPlaylist(playlist.id, listOf(track("a", album = "A"), track("b")), now = 2)

        val reopened = VeluneStore.open(file)
        val loaded = reopened.data.value.playlists.single()
        assertEquals("Saved mix", loaded.name)
        assertEquals(listOf("a", "b"), loaded.trackIds)
        assertEquals("Title a", reopened.data.value.tracks["a"]?.title)
        assertEquals("A", reopened.data.value.tracks["a"]?.album?.title)
    }

    @Test
    fun playlistRenameReorderAndRemoveSurviveRestart() {
        val file = tempFile()
        val store = VeluneStore.open(file)
        val playlist = store.createPlaylist("Commute", now = 1)
        store.addTracksToPlaylist(playlist.id, listOf(track("a"), track("b"), track("c")), now = 2)
        assertTrue(store.movePlaylistTrack(playlist.id, 2, 0, now = 3))
        assertTrue(store.renamePlaylist(playlist.id, "Evening commute", now = 4))
        assertTrue(store.removeFromPlaylist(playlist.id, "a", now = 5))

        val reopened = VeluneStore.open(file).data.value.playlists.single()
        assertEquals("Evening commute", reopened.name)
        assertEquals(listOf("c", "b"), reopened.trackIds)
        assertEquals(5, reopened.updatedAt)
    }

    @Test
    fun historyRecordsFinishesAndSurvivesReopen() {
        val file = tempFile()
        val store = VeluneStore.open(file)
        val a = track("a")
        val id1 = store.recordPlayStart(a, now = 1000)
        assertEquals(1, id1)
        assertTrue(store.finishPlay(id1, playedMs = 5000, completed = false))
        val id2 = store.recordPlayStart(a, now = 2000)
        val id3 = store.recordPlayStart(track("b"), now = 3000)
        assertTrue(store.finishPlay(id3, playedMs = -10, completed = true)) // clamped to 0
        assertFalse(store.finishPlay(999, 1, true))
        assertFalse(store.removeHistoryEntry(999))
        assertTrue(store.removeHistoryEntry(id2))

        val reopened = VeluneStore.open(file)
        assertEquals(2, reopened.data.value.history.size)
        val recent = reopened.recentHistory()
        assertEquals(listOf("b", "a"), recent.map { it.second.id })
        assertEquals(0, recent.first().first.playedMs)
        assertTrue(recent.first().first.completed)
        assertEquals(5000, recent.last().first.playedMs)

        assertTrue(reopened.clearHistory())
        assertFalse(reopened.clearHistory())
        assertTrue(reopened.recentHistory().isEmpty())
    }

    @Test
    fun historyIsCappedAtMaxEntries() {
        val store = VeluneStore.open(tempFile())
        val sample = track("t")
        var lastId = 0L
        repeat(VeluneStore.MAX_HISTORY + 25) { i ->
            lastId = store.recordPlayStart(sample, now = i.toLong())
        }
        assertEquals(VeluneStore.MAX_HISTORY, store.data.value.history.size)
        assertEquals(lastId, store.data.value.history.last().entryId)
        assertEquals(1L + 25L, store.data.value.history.first().entryId)
        assertTrue(store.data.value.nextId > lastId)
    }

    @Test
    fun listeningStatsAggregatesTracksArtistsAndDays() {
        val store = VeluneStore.open(tempFile())
        val zone = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 12, 23)
        fun at(date: LocalDate, hour: Int = 12): Long =
            date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

        val songA = DesktopTrack(
            id = "a",
            title = "Song A",
            artists = listOf(
                DesktopTrack.DesktopArtist("x", "Artist X"),
                DesktopTrack.DesktopArtist("y", "Artist Y"),
            ),
        )
        val songB = DesktopTrack(
            id = "b",
            title = "Song B",
            artists = listOf(DesktopTrack.DesktopArtist("x", "Artist X")),
        )
        val songC = DesktopTrack(id = "c", title = "Song C", artists = emptyList())

        // Two plays of A today, one of B yesterday, one of C 20 days ago.
        val a1 = store.recordPlayStart(songA, at(today, 9))
        store.finishPlay(a1, 60_000, true)
        val a2 = store.recordPlayStart(songA, at(today, 10))
        store.finishPlay(a2, 30_000, false)
        val b1 = store.recordPlayStart(songB, at(today.minusDays(1), 11))
        store.finishPlay(b1, 120_000, true)
        val c1 = store.recordPlayStart(songC, at(today.minusDays(20), 11))
        store.finishPlay(c1, 45_000, false)

        val stats = store.listeningStats(now = at(today, 23), zone = zone)
        assertEquals(4, stats.totalPlays)
        assertEquals(3, stats.uniqueTracks)
        assertEquals(255_000, stats.totalListeningMs)

        assertEquals(listOf("a", "b", "c"), stats.topTracks.map { it.track.id })
        assertEquals(2, stats.topTracks.first().plays)
        assertEquals(90_000, stats.topTracks.first().listeningMs)
        assertEquals(at(today, 10), stats.topTracks.first().lastPlayedAt)

        assertEquals("Artist X", stats.topArtists.first().name)
        assertEquals(3, stats.topArtists.first().plays)
        assertEquals(210_000, stats.topArtists.first().listeningMs)
        assertEquals("Artist Y", stats.topArtists[1].name)
        assertEquals(2, stats.topArtists[1].plays)
        assertEquals("Unknown artist", stats.topArtists.last().name)

        assertEquals(14, stats.last14Days.size)
        assertEquals(today, stats.last14Days.last().date)
        assertEquals(2, stats.last14Days.last().plays)
        assertEquals(90_000, stats.last14Days.last().listeningMs)
        assertEquals(1, stats.last14Days[12].plays)
        assertEquals(0, stats.last14Days.first().plays)
        assertEquals(0, stats.last14Days.sumOf { it.plays } - 3) // 20-day-old play excluded
    }

    @Test
    fun statsAreEmptyWithoutHistory() {
        val store = VeluneStore.open(tempFile())
        val stats = store.listeningStats()
        assertEquals(0, stats.totalPlays)
        assertEquals(0, stats.uniqueTracks)
        assertEquals(0, stats.totalListeningMs)
        assertTrue(stats.topTracks.isEmpty())
        assertTrue(stats.topArtists.isEmpty())
        assertEquals(14, stats.last14Days.size)
    }

    @Test
    fun corruptFileIsBackedUpAndDefaultsReturned() {
        val file = tempFile()
        Files.writeString(file, "{ not valid json !!")
        val store = VeluneStore.open(file)
        assertTrue(store.data.value.savedTracks.isEmpty())
        assertNotNull(store.recoveryNote)
        assertTrue(store.recoveryNote!!.contains("corrupt"))
        val backups = Files.list(file.parent).use { stream ->
            stream.filter { it.fileName.toString().startsWith("library.json.corrupt-") }.toList()
        }
        assertEquals(1, backups.size)
        assertEquals("{ not valid json !!", Files.readString(backups.single()))

        // Store remains usable after recovery.
        assertTrue(store.saveTrack(track("new"), now = 5))
        assertEquals(1, VeluneStore.open(file).data.value.savedTracks.size)
    }

    @Test
    fun blankFileFallsBackToDefaultsWithoutCorruptBackup() {
        val file = tempFile()
        Files.writeString(file, "   ")
        val store = VeluneStore.open(file)
        assertTrue(store.data.value.playlists.isEmpty())
        assertNull(store.recoveryNote)
        assertFalse(Files.exists(file.resolveSibling("${file.fileName}.tmp")))
    }

    @Test
    fun unknownJsonFieldsAreIgnoredForForwardCompatibility() {
        val file = tempFile()
        Files.writeString(
            file,
            """{"tracks":{},"savedTracks":[],"savedAlbums":[],"followedArtists":[],"playlists":[],"history":[],"nextId":1,"futureField":true}""",
        )
        val store = VeluneStore.open(file)
        assertEquals(1, store.data.value.nextId)
        assertTrue(store.data.value.savedTracks.isEmpty())
    }
}
