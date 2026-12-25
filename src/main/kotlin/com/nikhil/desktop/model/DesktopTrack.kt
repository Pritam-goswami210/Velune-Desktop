/*
 * Velune Desktop — Milestone 2: real playback integration.
 * Desktop track model, replacing MockTrack. Mirrors MediaMetadata (app module) but with
 * zero Android dependencies so it can live in the pure-JVM desktop module.
 * Copyright (C) 2026 Velune Desktop port. Licensed under GPL-3.0.
 */

package com.nikhil.desktop.model

import com.nikhil.yt.innertube.toHighResThumbnail
import kotlinx.serialization.Serializable as KSerializable

/**
 * A playable track resolved from YouTube Music (InnerTube).
 * [id] is the YouTube videoId. [artists] may be empty for unknown artists.
 * [thumbnailUrl] is a resized artwork URL (544px) where available.
 */
@KSerializable
data class DesktopTrack(
    val id: String,
    val title: String,
    val artists: List<DesktopArtist>,
    val durationMs: Long = -1,
    val thumbnailUrl: String? = null,
    val album: DesktopAlbum? = null,
    val setVideoId: String? = null,
    val explicit: Boolean = false,
) {

    @KSerializable
    data class DesktopArtist(
        val id: String? = null,
        val name: String,
        val thumbnailUrl: String? = null,
    )

    @KSerializable
    data class DesktopAlbum(
        val id: String,
        val title: String,
    )

    val artistDisplay: String
        get() = artists.joinToString(", ") { it.name }

    /** Real artwork URL: stored thumbnail, or YouTube's own poster frame for older entries. */
    val artworkUrl: String?
        get() = thumbnailUrl?.takeIf { it.isNotBlank() }
            ?: id.takeIf { it.isNotBlank() }?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }

    override fun toString(): String = "DesktopTrack(id=$id, title=$title, artist=$artistDisplay)"
}

/**
 * Maps an InnerTube [SongItem] to a [DesktopTrack].
 */
fun com.nikhil.yt.innertube.models.SongItem.toDesktopTrack(): DesktopTrack {
    return DesktopTrack(
        id = id,
        title = title,
        artists = artists.map {
            DesktopTrack.DesktopArtist(id = it.id, name = it.name, thumbnailUrl = null)
        },
        durationMs = duration?.times(1000L) ?: -1L,
        thumbnailUrl = thumbnail.toHighResThumbnail(),
        album = album?.let {
            DesktopTrack.DesktopAlbum(id = it.id, title = it.name)
        },
        explicit = explicit,
        setVideoId = setVideoId,
    )
}
