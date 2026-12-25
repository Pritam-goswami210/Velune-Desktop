package com.nikhil.desktop.ui.components

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ArtworkLoaderTest {

    private fun tempDir() = Files.createTempDirectory("velune-artwork-test")

    private fun fakeDecode(): (ByteArray) -> ImageBitmap = { ImageBitmap(2, 2) }

    @Test
    fun loadsOnceThenServesFromMemory() = runBlocking {
        var fetches = 0
        val loader = ArtworkLoader(
            cacheDir = tempDir(),
            fetchBytes = { fetches++; byteArrayOf(1, 2, 3) },
            decode = fakeDecode(),
        )
        val url = "https://lh3.googleusercontent.com/abc=w60-h60-l90-rj"
        assertNotNull(loader.load(url))
        assertNotNull(loader.load(url))
        assertNotNull(loader.load(url))
        assertEquals(1, fetches, "repeated surfaces for the same track must not re-download")
    }

    @Test
    fun persistsToDiskAndSurvivesMemoryClear() = runBlocking {
        val dir = tempDir()
        var fetches = 0
        val loader = ArtworkLoader(
            cacheDir = dir,
            fetchBytes = { fetches++; byteArrayOf(9, 8, 7) },
            decode = fakeDecode(),
        )
        val url = "https://lh3.googleusercontent.com/disk-test"
        assertNotNull(loader.load(url))
        assertEquals(1, fetches)
        val cacheFile = loader.cacheFile(url)
        assertTrue(Files.isRegularFile(cacheFile), "decoded bytes should be cached on disk")

        loader.clearMemory()
        assertNotNull(loader.load(url))
        assertEquals(1, fetches, "disk cache should avoid a second network fetch")
        assertTrue(Files.size(cacheFile) == 3L)

        // A brand-new loader instance (simulating an app restart) must also read the disk cache.
        var newFetches = 0
        val fresh = ArtworkLoader(
            cacheDir = dir,
            fetchBytes = { newFetches++; byteArrayOf(9, 8, 7) },
            decode = fakeDecode(),
        )
        assertNotNull(fresh.load(url))
        assertEquals(0, newFetches, "a fresh loader should reuse the persisted disk cache")
    }

    @Test
    fun missingOrFailedArtworkReturnsNullForGradientFallback() = runBlocking {
        val dir = tempDir()
        val loader = ArtworkLoader(
            cacheDir = dir,
            fetchBytes = { throw java.io.IOException("offline") },
            decode = fakeDecode(),
        )
        assertNull(loader.load(null, null))
        assertNull(loader.load("   ", ""))
        assertNull(loader.load("file:///etc/passwd"))
        assertNull(loader.load("https://lh3.googleusercontent.com/broken"))
        assertNull(loader.load(null, "vid123"), "network failure should return null")
        assertTrue(Files.list(dir).use { it.count() } == 0L, "failed downloads must not create cache files")
    }

    @Test
    fun corruptCacheFileIsDiscardedAndRefetched() = runBlocking {
        val dir = tempDir()
        var fetches = 0
        val loader = ArtworkLoader(
            cacheDir = dir,
            fetchBytes = { fetches++; byteArrayOf(1, 2) },
            decode = { bytes -> if (bytes.size > 1) ImageBitmap(2, 2) else error("bad image") },
        )
        val url = "https://i.ytimg.com/vi/abc/hqdefault.jpg"
        assertNotNull(loader.load(url))
        assertEquals(1, fetches)
        // Corrupt the cache; the next load must drop it and fetch again.
        Files.write(loader.cacheFile(url), byteArrayOf(0))
        loader.clearMemory()
        assertNotNull(loader.load(url))
        assertEquals(2, fetches)
        assertTrue(Files.size(loader.cacheFile(url)) == 2L)
    }

    @Test
    fun differentUrlsAreCachedSeparately() = runBlocking {
        val dir = tempDir()
        val loader = ArtworkLoader(
            cacheDir = dir,
            fetchBytes = { byteArrayOf(1, 2) },
            decode = fakeDecode(),
        )
        assertNotNull(loader.load("https://lh3.googleusercontent.com/a=w60-h60"))
        assertNotNull(loader.load("https://lh3.googleusercontent.com/b=w60-h60"))
        assertNotEquals(
            loader.cacheFile("https://lh3.googleusercontent.com/a=w544-h544-l90-rj"),
            loader.cacheFile("https://lh3.googleusercontent.com/b=w544-h544-l90-rj"),
        )
    }

    @Test
    fun normalizeRequestsHighResGoogleArtworkOnly() {
        assertEquals(
            "https://lh3.googleusercontent.com/abc=w544-h544-l90-rj",
            ArtworkLoader.normalizeArtworkUrl("https://lh3.googleusercontent.com/abc=w60-h60-l90-rj"),
        )
        assertEquals(
            "https://lh3.googleusercontent.com/abc",
            ArtworkLoader.normalizeArtworkUrl("https://lh3.googleusercontent.com/abc"),
        )
        assertEquals(
            "https://i.ytimg.com/vi/xyz/hqdefault.jpg",
            ArtworkLoader.normalizeArtworkUrl("https://i.ytimg.com/vi/xyz/hqdefault.jpg"),
        )
        assertEquals(
            "https://i.ytimg.com/vi/vid123/hqdefault.jpg",
            ArtworkLoader.normalizeArtworkUrl(null, "vid123"),
        )
        assertNull(ArtworkLoader.normalizeArtworkUrl("javascript:alert(1)", null))
        assertNull(ArtworkLoader.normalizeArtworkUrl(null, null))
    }
}
