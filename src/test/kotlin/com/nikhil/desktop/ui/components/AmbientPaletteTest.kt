package com.nikhil.desktop.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AmbientPaletteTest {

    private fun solid(width: Int, height: Int, r: Int, g: Int, b: Int, a: Int = 255): ByteArray {
        val out = ByteArray(width * height * 4)
        for (i in 0 until width * height) {
            out[i * 4] = r.toByte()
            out[i * 4 + 1] = g.toByte()
            out[i * 4 + 2] = b.toByte()
            out[i * 4 + 3] = a.toByte()
        }
        return out
    }

    @Test
    fun extractsDominantAndDistinctSecondaryColours() {
        val w = 8
        val h = 8
        val pixels = ByteArray(w * h * 4)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val p = (y * w + x) * 4
                if (y < 6) {
                    pixels[p] = 230.toByte(); pixels[p + 1] = 40.toByte(); pixels[p + 2] = 50.toByte()
                } else {
                    pixels[p] = 40.toByte(); pixels[p + 1] = 60.toByte(); pixels[p + 2] = 220.toByte()
                }
                pixels[p + 3] = 255.toByte()
            }
        }
        val result = analyzeArtworkPixels(pixels, w, h)
        assertNotNull(result)
        val palette = result.first
        assertFalse(palette.fallback)
        assertTrue(palette.primary.red > palette.primary.blue, "dominant colour should be the red majority")
        assertTrue(palette.secondary.blue > palette.secondary.red, "secondary should pick the distinct blue cluster")
    }

    @Test
    fun transparentOrInvalidInputReturnsNull() {
        assertNull(analyzeArtworkPixels(solid(4, 4, 200, 10, 10, a = 0), 4, 4))
        assertNull(analyzeArtworkPixels(ByteArray(8), 4, 4))
        assertNull(analyzeArtworkPixels(solid(4, 4, 200, 10, 10), 0, 4))
        assertNull(analyzeArtworkPixels(solid(4, 4, 200, 10, 10), 4, -1))
    }

    @Test
    fun achromaticAndVeryDarkArtworkReturnsNullRatherThanMud() {
        assertNull(analyzeArtworkPixels(solid(8, 8, 8, 9, 8), 8, 8))
        assertNull(analyzeArtworkPixels(solid(8, 8, 252, 253, 251), 8, 8))
        assertNull(analyzeArtworkPixels(solid(8, 8, 40, 40, 40), 8, 8))
    }

    @Test
    fun moodKeywordsAreLookupHintsNotClaims() {
        assertEquals(AmbientMood.Energetic, ambientMoodFor("Party Anthem", "Dance Hits", "DJ"))
        assertEquals(AmbientMood.Romantic, ambientMoodFor("My Only Love", "Romance", "Artist"))
        assertEquals(AmbientMood.Chill, ambientMoodFor("Chill Lofi Beat", null, null))
        assertEquals(AmbientMood.Emotional, ambientMoodFor("Goodbye Memories", null, null))
        assertEquals(AmbientMood.Neutral, ambientMoodFor("Track 01", "Album", "Artist"))
        assertEquals(AmbientMood.Neutral, ambientMoodFor(null, "", "  "))
    }

    @Test
    fun moodAdjustsColoursWhileKeepingArtworkAsFoundation() {
        val pixels = solid(12, 12, 120, 160, 200)
        val energetic = analyzeArtworkPixels(pixels, 12, 12, AmbientMood.Energetic)!!.first
        val emotional = analyzeArtworkPixels(pixels, 12, 12, AmbientMood.Emotional)!!.first
        val neutral = analyzeArtworkPixels(pixels, 12, 12, AmbientMood.Neutral)!!.first
        assertFalse(energetic.fallback)
        assertFalse(emotional.fallback)
        assertTrue(neutral.primary.blue > neutral.primary.red, "hue stays anchored to the artwork")
        assertTrue(energetic.primary.blue >= emotional.primary.blue, "energetic stays at least as vivid as emotional")
    }

    @Test
    fun fallbackPaletteIsDarkAndReadable() {
        val p = AmbientArtwork.Fallback.palette
        assertTrue(p.fallback)
        assertTrue(p.primary.red < 0.5f && p.primary.green < 0.5f && p.primary.blue < 0.5f)
        assertTrue(p.secondary.red < 0.5f && p.secondary.green < 0.5f && p.secondary.blue < 0.5f)
    }
}
