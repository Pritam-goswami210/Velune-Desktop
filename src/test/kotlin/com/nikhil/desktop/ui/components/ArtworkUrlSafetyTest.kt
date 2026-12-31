package com.nikhil.desktop.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ArtworkUrlSafetyTest {

    @Test
    fun artworkUrlsRestrictedToHttpsCdnHosts() {
        assertTrue(ArtworkLoader.isAllowedArtworkUrl("https://i.ytimg.com/vi/abc/hqdefault.jpg"))
        assertTrue(ArtworkLoader.isAllowedArtworkUrl("https://lh3.googleusercontent.com/abc=w60-h60-l90-rj"))
        for (bad in listOf(
            "http://i.ytimg.com/vi/abc/hqdefault.jpg",
            "https://127.0.0.1:8080/art", "https://localhost/x",
            "file:///C:/secret", "https://evil.example/x",
            "https://i.ytimg.com.evil.example/x", "https://user@i.ytimg.com/x",
        )) {
            assertFalse(ArtworkLoader.isAllowedArtworkUrl(bad), "must reject $bad")
            assertNull(ArtworkLoader.normalizeArtworkUrl(bad), "must reject $bad")
        }
        assertNull(ArtworkLoader.normalizeArtworkUrl(null, "../etc/passwd"))
        assertEquals(
            "https://i.ytimg.com/vi/abc123_-/hqdefault.jpg",
            ArtworkLoader.normalizeArtworkUrl(null, "abc123_-"),
        )
        assertEquals(
            "https://lh3.googleusercontent.com/abc=w544-h544-l90-rj",
            ArtworkLoader.normalizeArtworkUrl("https://lh3.googleusercontent.com/abc=w60-h60-l90-rj"),
        )
    }

    @Test
    fun oversizedImageDimensionsRejected() {
        // 1x1 PNG
        val small = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0, 0, 0, 13, 0x49, 0x48, 0x44, 0x52,
            0, 0, 0, 1, 0, 0, 0, 1, 8, 6, 0, 0, 0,
        )
        assertTrue(imageDimensionsWithinLimit(small))
        val huge = small.copyOf()
        huge[16] = 0x7F; huge[17] = (0xFF).toByte()
        huge[20] = 0x7F; huge[21] = (0xFF).toByte()
        assertFalse(imageDimensionsWithinLimit(huge))
    }
}
