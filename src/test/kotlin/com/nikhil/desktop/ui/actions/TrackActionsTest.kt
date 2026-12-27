package com.nikhil.desktop.ui.actions

import com.nikhil.desktop.model.DesktopTrack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrackActionsTest {

    private fun track(id: String = "dQw4w9WgXcQ") = DesktopTrack(
        id = id,
        title = "Test Song",
        artists = listOf(DesktopTrack.DesktopArtist(id = "a1", name = "Artist")),
    )

    @Test
    fun shareTextIsAValidYouTubeMusicUrl() {
        assertEquals("https://music.youtube.com/watch?v=dQw4w9WgXcQ", trackShareText(track()))
    }

    @Test
    fun copyTrackLinkReturnsUrlOnSuccess() {
        var copied: String? = null
        val result = copyTrackLink(track()) { copied = it }
        assertTrue(result.isSuccess)
        assertEquals("https://music.youtube.com/watch?v=dQw4w9WgXcQ", result.getOrNull())
        assertEquals("https://music.youtube.com/watch?v=dQw4w9WgXcQ", copied)
    }

    @Test
    fun copyTrackLinkReportsFailureInsteadOfThrowing() {
        val result = copyTrackLink(track()) { throw IllegalStateException("clipboard busy") }
        assertTrue(result.isFailure)
        assertEquals("clipboard busy", result.exceptionOrNull()?.message)
    }

    @Test
    fun albumAndArtistTargetsUseProviderIdsOnly() {
        val withIds = track().copy(
            album = DesktopTrack.DesktopAlbum(id = "MPREb_1", title = "Album One"),
            thumbnailUrl = "https://thumb",
            artists = listOf(
                DesktopTrack.DesktopArtist(id = null, name = "No Id"),
                DesktopTrack.DesktopArtist(id = "UC_1", name = "Artist One"),
            ),
        )
        val album = albumDetailTarget(withIds)
        assertEquals("MPREb_1", album?.browseId)
        assertEquals("Album One", album?.title)
        assertEquals("No Id", album?.artistName)
        val artist = artistDetailTarget(withIds)
        assertEquals("UC_1", artist?.id)
        assertEquals("Artist One", artist?.name)

        assertNull(albumDetailTarget(track()))
        assertNull(
            artistDetailTarget(
                track().copy(artists = listOf(DesktopTrack.DesktopArtist(id = null, name = "No Id"))),
            ),
        )
        assertNull(albumDetailTarget(track().copy(album = DesktopTrack.DesktopAlbum("", "Untitled"))))
    }

    @Test
    fun playlistNameValidationMirrorsStoreRules() {
        assertEquals("Playlist name cannot be empty", playlistNameError(""))
        assertEquals("Playlist name cannot be empty", playlistNameError("   "))
        assertEquals("Playlist name is too long", playlistNameError("x".repeat(101)))
        assertNull(playlistNameError("Road trip"))
        assertNull(playlistNameError("x".repeat(100)))
    }
}
