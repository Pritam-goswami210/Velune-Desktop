package com.nikhil.desktop.music

import com.nikhil.desktop.model.toDesktopTrack
import com.nikhil.yt.innertube.YouTube
import com.nikhil.yt.innertube.models.AlbumItem
import com.nikhil.yt.innertube.models.ArtistItem
import com.nikhil.yt.innertube.models.SongItem
import com.nikhil.yt.innertube.models.WatchEndpoint
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

/**
 * Opt-in live probe for the InnerTube discovery endpoints used by recommendations,
 * Home and Explore. Does nothing unless VELUNE_LIVE=true. Prints counts and short
 * titles only (no URLs, tokens or cookies).
 */
class DiscoveryProbeTest {
    @Test
    fun probe() = runBlocking {
        if (System.getenv("VELUNE_LIVE") != "true") return@runBlocking
        val visitor = YouTube.visitorData().getOrNull()
        if (visitor != null) YouTube.visitorData = visitor
        println("[probe] visitor=${visitor != null}")

        val search = YouTube.search("Rick Astley", YouTube.SearchFilter.FILTER_SONG)
        println("[probe] search ok=${search.isSuccess} songs=${search.getOrNull()?.items?.count { it is SongItem }}")
        val seed = search.getOrNull()?.items?.filterIsInstance<SongItem>()?.firstOrNull()
        println("[probe] seed id=${seed?.id} title='${seed?.title}' thumb=${seed?.thumbnail?.take(80)}")

        val next = seed?.let { YouTube.next(WatchEndpoint(videoId = it.id)) }
        println("[probe] next ok=${next?.isSuccess} items=${next?.getOrNull()?.items?.size} relatedEndpoint=${next?.getOrNull()?.relatedEndpoint != null} err=${next?.exceptionOrNull()?.message}")
        next?.getOrNull()?.items?.take(3)?.forEach { println("[probe]   next item '${it.title}' by ${it.artists.joinToString { a -> a.name }} id=${it.id} thumb=${it.thumbnail.take(70)}") }
        val relatedEndpoint = next?.getOrNull()?.relatedEndpoint
        if (relatedEndpoint != null) {
            val related = YouTube.related(relatedEndpoint)
            println("[probe] related ok=${related.isSuccess} songs=${related.getOrNull()?.songs?.size} albums=${related.getOrNull()?.albums?.size} artists=${related.getOrNull()?.artists?.size} playlists=${related.getOrNull()?.playlists?.size} err=${related.exceptionOrNull()?.message}")
            related.getOrNull()?.songs?.take(2)?.forEach { println("[probe]   related song '${it.title}' by ${it.artists.joinToString { a -> a.name }}") }
            related.getOrNull()?.artists?.take(3)?.forEach { println("[probe]   related artist '${it.title}' id=${it.id} thumb=${it.thumbnail?.take(70)}") }
            related.getOrNull()?.albums?.take(2)?.forEach { println("[probe]   related album '${it.title}' browse=${it.browseId} artists=${it.artists?.joinToString { a -> a.name }}") }
        }

        val home = YouTube.home()
        println("[probe] home ok=${home.isSuccess} sections=${home.getOrNull()?.sections?.size} songs=${home.getOrNull()?.sections?.sumOf { s -> s.items.count { it is SongItem } }} err=${home.exceptionOrNull()?.message}")
        home.getOrNull()?.sections?.take(4)?.forEach { s ->
            println("[probe]   home section '${s.title}' items=${s.items.size} kinds=${s.items.map { it::class.simpleName }.distinct()}")
        }

        val releases = YouTube.newReleaseAlbums()
        println("[probe] releases ok=${releases.isSuccess} count=${releases.getOrNull()?.size} err=${releases.exceptionOrNull()?.message}")
        releases.getOrNull()?.take(2)?.forEach { println("[probe]   release '${it.title}' browse=${it.browseId} artists=${it.artists?.joinToString { a -> a.name }} year=${it.year} thumb=${it.thumbnail.take(70)}") }

        val explore = YouTube.explore()
        println("[probe] explore ok=${explore.isSuccess} albums=${explore.getOrNull()?.newReleaseAlbums?.size} moods=${explore.getOrNull()?.moodAndGenres?.size} err=${explore.exceptionOrNull()?.message}")

        val album = releases.getOrNull()?.firstOrNull()
        if (album != null) {
            val albumPage = YouTube.album(album.browseId, withSongs = true)
            val songs = albumPage.getOrNull()?.songs
            println("[probe] album ok=${albumPage.isSuccess} songs=${songs?.size} firstId=${songs?.firstOrNull()?.id} err=${albumPage.exceptionOrNull()?.message}")
        }

        val artists = YouTube.search("Anirudh Ravichander", YouTube.SearchFilter.FILTER_ARTIST)
        println("[probe] artistSearch ok=${artists.isSuccess} artists=${artists.getOrNull()?.items?.count { it is ArtistItem }} err=${artists.exceptionOrNull()?.message}")
        artists.getOrNull()?.items?.filterIsInstance<ArtistItem>()?.take(2)?.forEach { println("[probe]   artist '${it.title}' id=${it.id} thumb=${it.thumbnail?.take(70)}") }

        val albums = YouTube.search("Anirudh Ravichander", YouTube.SearchFilter.FILTER_ALBUM)
        println("[probe] albumSearch ok=${albums.isSuccess} albums=${albums.getOrNull()?.items?.count { it is AlbumItem }} err=${albums.exceptionOrNull()?.message}")
        albums.getOrNull()?.items?.filterIsInstance<AlbumItem>()?.take(2)?.forEach { println("[probe]   album '${it.title}' browse=${it.browseId} artists=${it.artists?.joinToString { a -> a.name }}") }

        // End-to-end live check of the recommendation engine (real gateway + real taste profile).
        val recent = search.getOrNull()?.items?.filterIsInstance<SongItem>()?.take(4)
            ?.map { it.toDesktopTrack() }.orEmpty()
        val profile = com.nikhil.desktop.discovery.buildTasteProfile(
            recent = recent,
            saved = emptyList(),
            playCounts = recent.associate { it.id to 3 },
        )
        val feed = com.nikhil.desktop.discovery.buildHomeFeed(
            profile = profile,
            source = com.nikhil.desktop.music.DiscoveryRepository(),
        )
        println("[probe] feed madeForYou=${feed.madeForYou.size} artists=${feed.madeForYou.map { it.artistDisplay }.distinct()}")
        println("[probe] feed moreLikeYou=${feed.moreLikeYou.size} artists=${feed.moreLikeYou.map { it.artistDisplay }.distinct()}")
        println("[probe] feed artistsYouMayLike=${feed.artistsYouMayLike.map { it.name }}")
        println("[probe] feed albumsYouMayEnjoy=${feed.albumsYouMayEnjoy.map { it.title + " / " + it.artistName }}")
        println("[probe] feed discoverNew=${feed.discoverNew.size}")
        val freshFeed = com.nikhil.desktop.discovery.buildHomeFeed(
            profile = com.nikhil.desktop.discovery.buildTasteProfile(emptyList(), emptyList()),
            source = com.nikhil.desktop.music.DiscoveryRepository(),
            fresh = true,
        )
        println("[probe] freshFeed discoverNew=${freshFeed.discoverNew.size} newReleases=${freshFeed.newReleases.size} titles=${freshFeed.newReleases.take(3).map { it.title }}")
        Unit
    }
}
