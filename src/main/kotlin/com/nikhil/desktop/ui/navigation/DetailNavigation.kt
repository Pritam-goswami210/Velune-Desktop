package com.nikhil.desktop.ui.navigation

import com.nikhil.desktop.music.DiscoveryAlbum
import com.nikhil.desktop.music.DiscoveryArtist

/** Provider-ID addressed detail pages stacked above the active main destination. */
sealed interface DetailTarget {
    data class Album(val album: DiscoveryAlbum) : DetailTarget
    data class Artist(val artist: DiscoveryArtist) : DetailTarget
}

/** Pure stack rules for album/artist detail navigation (root open, push, back, track album link). */
object DetailNavigation {
    fun open(target: DetailTarget): List<DetailTarget> = listOf(target)

    fun push(stack: List<DetailTarget>, target: DetailTarget): List<DetailTarget> = stack + target

    /** Album opened from a track action: push onto the current stack, avoiding a duplicate top. */
    fun openAlbum(stack: List<DetailTarget>, album: DiscoveryAlbum): List<DetailTarget> {
        val top = stack.lastOrNull()
        if (top is DetailTarget.Album && top.album.browseId == album.browseId) return stack
        return if (stack.isEmpty()) listOf(DetailTarget.Album(album)) else stack + DetailTarget.Album(album)
    }

    fun back(stack: List<DetailTarget>): List<DetailTarget> = stack.dropLast(1)
}
