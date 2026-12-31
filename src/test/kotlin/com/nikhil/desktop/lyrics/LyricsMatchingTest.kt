package com.nikhil.desktop.lyrics

import com.nikhil.desktop.model.DesktopTrack
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class LyricsMatchingTest {

    private fun requested() = DesktopTrack(
        id = "yt-1",
        title = "One Sun One Moon",
        artists = listOf(DesktopTrack.DesktopArtist(id = "a1", name = "Artist One")),
        album = DesktopTrack.DesktopAlbum(id = "al1", title = "Album X"),
        durationMs = 245_000L,
    )

    private fun item(
        trackName: String = "One Sun One Moon",
        artistName: String = "Artist One",
        albumName: String? = "Album X",
        duration: Double = 245.0,
        plain: String? = "plain",
        synced: String? = null,
    ) = LrclibTrackItem(
        id = 1L,
        trackName = trackName,
        artistName = artistName,
        albumName = albumName,
        duration = duration,
        plainLyrics = plain,
        syncedLyrics = synced,
    )

    @Test
    fun picksAccurateSyncedCandidateOverFirstUnrelatedResult() {
        val wrongTitle = item(trackName = "Some Other Song", synced = "[00:01.00] wrong")
        val wrongArtistWrongDuration = item(artistName = "Cover Band", albumName = null, duration = 180.0)
        val accuratePlain = item(plain = "plain accurate")
        val accurateSynced = item(duration = 245.4, plain = "synced accurate", synced = "[00:01.00] synced accurate")

        val chosen = selectLrclibCandidate(requested(), listOf(wrongTitle, wrongArtistWrongDuration, accuratePlain, accurateSynced))
        assertNotNull(chosen)
        assertEquals("synced accurate", chosen.plainLyrics)
    }

    @Test
    fun rejectsSyncedCandidateWithWrongTitle() {
        val syncedButWrongTitle = item(trackName = "One Sun", synced = "[00:01.00] wrong")
        assertNull(selectLrclibCandidate(requested(), listOf(syncedButWrongTitle)))
    }

    @Test
    fun rejectsCandidateWithWrongArtistAlbumAndDuration() {
        val candidate = item(artistName = "Different Artist", albumName = "Other Album", duration = 260.0, synced = "[00:01.00] x")
        assertNull(selectLrclibCandidate(requested(), listOf(candidate)))
    }

    @Test
    fun rejectsCandidateWithOnlyTitleMatchAndNoSupportingMetadata() {
        val candidate = item(artistName = "Different Artist", albumName = null, duration = 0.0)
        assertNull(selectLrclibCandidate(requested(), listOf(candidate)))
    }

    @Test
    fun rejectsImplausibleDurationEvenWhenArtistMatches() {
        val candidate = item(artistName = "Artist One", albumName = null, duration = 300.0, synced = "[00:01.00] live version")
        assertNull(selectLrclibCandidate(requested(), listOf(candidate)))
    }

    @Test
    fun exactAlbumBeatsWrongAlbumForSameTitleArtistAndDuration() {
        val wrongAlbum = item(albumName = "Other Album", plain = "other album", synced = "[00:01.00] other")
        val exactAlbum = item(albumName = "Album X", plain = "exact album")
        val chosen = selectLrclibCandidate(requested(), listOf(wrongAlbum, exactAlbum))
        assertNotNull(chosen)
        assertEquals("exact album", chosen.plainLyrics)
    }

    @Test
    fun accuratePlainBeatsLooseDurationOnlySyncedCandidate() {
        // Same title and artist, but the synced candidate's album and duration are off by 10s:
        // the accurate plain candidate must win rather than blindly preferring synced.
        val looseSynced = item(albumName = "Other Album", duration = 255.0, plain = "loose", synced = "[00:01.00] loose")
        val accuratePlain = item(albumName = "Album X", duration = 245.0, plain = "accurate")
        val chosen = selectLrclibCandidate(requested(), listOf(looseSynced, accuratePlain))
        assertNotNull(chosen)
        assertEquals("accurate", chosen.plainLyrics)
    }

    @Test
    fun multilingualCandidateLyricsArePreservedVerbatim() {
        val fixture = """
            One sun, one moon
            ஒரே சூரியன், ஒரே நிலா
            ఒకే సూర్యుడు, ఒకే చంద్రుడు
            [Chorus] One sun, one moon — again
        """.trimIndent()
        val candidate = item(plain = fixture)
        val chosen = selectLrclibCandidate(requested(), listOf(candidate))
        assertNotNull(chosen)
        assertEquals(fixture, chosen.plainLyrics)
    }

    @Test
    fun languageTagInTitlePrefersMatchingScriptOverMislabeledEntry() {
        // Mirrors the real LRCLIB results for "Hukum - Hindi": the entry whose album matches
        // carries Tamil lyrics, while the Devanagari Hindi entry has a junk album (",").
        val hindiTrack = DesktopTrack(
            id = "ajkz2LdSM48",
            title = "Hukum - Hindi (From \"Rajini The Jailer\")",
            artists = listOf(
                DesktopTrack.DesktopArtist(id = "a1", name = "Anirudh Ravichander"),
                DesktopTrack.DesktopArtist(id = "a2", name = "Ritesh G Rao"),
            ),
            album = DesktopTrack.DesktopAlbum(id = "al1", title = "Hukum - Hindi (From \"Rajini The Jailer\")"),
            durationMs = 208_000L,
        )
        val mislabeledTamil = LrclibTrackItem(
            id = 35669255L,
            trackName = hindiTrack.title,
            artistName = "Anirudh Ravichander",
            albumName = hindiTrack.album?.title,
            duration = 208.0,
            plainLyrics = "ஹே, இங்க நான் தான் king'uh\nநான் வச்சதுதான் rules'uh",
            syncedLyrics = "[00:01.00] ஹே, இங்க நான் தான் king'uh",
        )
        val realHindi = LrclibTrackItem(
            id = 40519950L,
            trackName = hindiTrack.title,
            artistName = "Anirudh Ravichander",
            albumName = ",",
            duration = 208.0,
            plainLyrics = "Aye, यहाँ का मैं हूँ king और मेरे चलते हैं rules",
            syncedLyrics = "[00:01.00] Aye, यहाँ का मैं हूँ king और मेरे चलते हैं rules",
        )
        val chosen = selectLrclibCandidate(hindiTrack, listOf(mislabeledTamil, realHindi))
        assertNotNull(chosen)
        assertEquals(40519950L, chosen.id)
    }

    @Test
    fun repositoryReturnsSelectedMultilingualMatchUnchanged() = runBlocking {
        val fixture = "English line\nதமிழ் வரி\nతెలుగు పంక్తి"
        val provider = object : LyricsProvider {
            override val name = "LrclibFake"
            override suspend fun fetch(track: DesktopTrack): LyricsResult? {
                // Simulate provider selection producing an untouched multilingual result.
                val chosen = selectLrclibCandidate(
                    track,
                    listOf(
                        item(trackName = "Wrong", synced = "[00:01.00] wrong language"),
                        item(plain = fixture, synced = "[00:01.00] English line\n[00:02.00] தமிழ் வரி\n[00:03.00] తెలుగు పంక్తి"),
                    ),
                ) ?: return null
                return LyricsResult(source = "LRCLIB", plain = chosen.plainLyrics!!, synced = chosen.syncedLyrics)
            }
        }
        val repo = LyricsRepository(ytProvider = provider, lrclibProvider = object : LyricsProvider {
            override val name = "unused"
            override suspend fun fetch(track: DesktopTrack): LyricsResult? = null
        })
        val result = repo.lyricsFor(requested())
        assertNotNull(result)
        assertEquals(fixture, result.plain)
        assertEquals(
            "[00:01.00] English line\n[00:02.00] தமிழ் வரி\n[00:03.00] తెలుగు పంక్తి",
            result.synced,
        )
        val parsed = parseLrc(result.synced!!)
        assertEquals(listOf("English line", "தமிழ் வரி", "తెలుగు పంక్తి"), parsed.map { it.text })
    }
}
