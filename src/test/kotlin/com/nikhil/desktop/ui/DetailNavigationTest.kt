package com.nikhil.desktop.ui

import com.nikhil.desktop.music.DiscoveryAlbum
import com.nikhil.desktop.music.DiscoveryArtist
import com.nikhil.desktop.ui.navigation.DetailNavigation
import com.nikhil.desktop.ui.navigation.DetailTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Pure album/artist detail stack rules: root open, push album/artist, track album link, back. */
class DetailNavigationTest {

    private val album = DiscoveryAlbum(browseId = "MPREb_1", title = "Album One")
    private val otherAlbum = DiscoveryAlbum(browseId = "MPREb_2", title = "Album Two")
    private val artist = DiscoveryArtist(id = "UC_1", name = "Artist One")
    private val related = DiscoveryArtist(id = "UC_2", name = "Artist Two")

    @Test
    fun rootOpenReplacesPreviousStack() {
        assertEquals(listOf(DetailTarget.Album(album)), DetailNavigation.open(DetailTarget.Album(album)))
        assertEquals(listOf(DetailTarget.Artist(artist)), DetailNavigation.open(DetailTarget.Artist(artist)))
    }

    @Test
    fun albumArtistAlbumPushAndBackPreserveOrderAndProviderIds() {
        var stack = DetailNavigation.open(DetailTarget.Album(album))
        stack = DetailNavigation.push(stack, DetailTarget.Artist(artist))
        stack = DetailNavigation.push(stack, DetailTarget.Album(otherAlbum))
        assertEquals(
            listOf("MPREb_1", "UC_1", "MPREb_2"),
            stack.map { target ->
                when (target) {
                    is DetailTarget.Album -> target.album.browseId
                    is DetailTarget.Artist -> target.artist.id
                }
            },
        )
        stack = DetailNavigation.back(stack)
        assertTrue(stack.last() is DetailTarget.Artist)
        assertEquals(artist.id, (stack.last() as DetailTarget.Artist).artist.id)
        stack = DetailNavigation.back(stack)
        assertEquals(album.browseId, (stack.single() as DetailTarget.Album).album.browseId)
        assertTrue(DetailNavigation.back(stack).isEmpty())
        assertTrue(DetailNavigation.back(emptyList()).isEmpty())
    }

    @Test
    fun trackAlbumActionPushesAndDoesNotDuplicateTopAlbum() {
        val fromHome = DetailNavigation.openAlbum(emptyList(), album)
        assertEquals(listOf(DetailTarget.Album(album)), fromHome)

        val fromArtist = DetailNavigation.openAlbum(listOf(DetailTarget.Artist(artist)), album)
        assertEquals(2, fromArtist.size)
        assertTrue(fromArtist.first() is DetailTarget.Artist)

        val duplicated = DetailNavigation.openAlbum(fromArtist, album)
        assertEquals(fromArtist, duplicated)

        val different = DetailNavigation.openAlbum(fromArtist, otherAlbum)
        assertEquals(3, different.size)
    }

    @Test
    fun relatedArtistKeepsProviderId() {
        val stack = DetailNavigation.push(
            DetailNavigation.open(DetailTarget.Artist(artist)),
            DetailTarget.Artist(related),
        )
        assertEquals("UC_1", (stack[0] as DetailTarget.Artist).artist.id)
        assertEquals("UC_2", (stack[1] as DetailTarget.Artist).artist.id)
    }
}
