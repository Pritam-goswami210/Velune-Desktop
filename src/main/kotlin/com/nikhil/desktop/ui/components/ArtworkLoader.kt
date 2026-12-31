package com.nikhil.desktop.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.nikhil.desktop.storage.VelunePaths
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.security.MessageDigest

/**
 * Zero-dependency artwork loader for Compose Desktop: HttpURLConnection on Dispatchers.IO,
 * decode via Skiko/Compose, bounded LRU memory cache and an atomic on-disk cache under
 * `<dataDir>/artwork-cache`. Failures return null so the UI keeps its gradient fallback.
 */
class ArtworkLoader(
    private val cacheDir: Path,
    private val fetchBytes: (String) -> ByteArray? = ::fetchArtworkBytes,
    private val decode: (ByteArray) -> ImageBitmap? = ::decodeArtwork,
    private val maxMemoryEntries: Int = 160,
) {
    private val memory = object : LinkedHashMap<String, ImageBitmap>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean =
            size > maxMemoryEntries
    }
    private val inFlight = java.util.concurrent.ConcurrentHashMap<String, CompletableDeferred<ImageBitmap?>>()

    /** Loads [url] (or the YouTube video-id fallback) without blocking the caller. */
    suspend fun load(url: String?, videoId: String? = null): ImageBitmap? {
        val target = normalizeArtworkUrl(url, videoId) ?: return null
        synchronized(memory) { memory[target] }?.let { return it }

        val mine = CompletableDeferred<ImageBitmap?>()
        val existing = inFlight.putIfAbsent(target, mine)
        if (existing != null) return existing.await()

        return try {
            val image = withContext(Dispatchers.IO) {
                loadFromDisk(target) ?: downloadAndCache(target)
            }
            if (image != null) synchronized(memory) { memory[target] = image }
            mine.complete(image)
            image
        } catch (e: CancellationException) {
            mine.complete(null)
            throw e
        } catch (_: Throwable) {
            mine.complete(null)
            null
        } finally {
            inFlight.remove(target, mine)
        }
    }

    fun cacheFile(url: String): Path = cacheDir.resolve(sha1Hex(url) + ".img")

    fun clearMemory() = synchronized(memory) { memory.clear() }

    private fun loadFromDisk(target: String): ImageBitmap? {
        val file = cacheFile(target)
        if (!Files.isRegularFile(file)) return null
        val bytes = runCatching { Files.readAllBytes(file) }.getOrNull() ?: return null
        if (bytes.isEmpty()) return null
        val image = decodeSafely(bytes)
        if (image == null) runCatching { Files.deleteIfExists(file) }
        return image
    }

    private fun downloadAndCache(target: String): ImageBitmap? {
        val bytes = runCatching { fetchBytes(target) }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null
        val image = decodeSafely(bytes) ?: return null
        runCatching {
            Files.createDirectories(cacheDir)
            val dst = cacheFile(target)
            val tmp = dst.resolveSibling(dst.fileName.toString() + ".tmp")
            Files.write(
                tmp,
                bytes,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE,
            )
            runCatching { Files.move(tmp, dst, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE) }
                .getOrElse { Files.move(tmp, dst, StandardCopyOption.REPLACE_EXISTING) }
        }
        return image
    }

    private fun decodeSafely(bytes: ByteArray): ImageBitmap? = runCatching { decode(bytes) }.getOrNull()

    companion object {
        const val MAX_ARTWORK_BYTES = 8 * 1024 * 1024
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        /** Process-wide loader backed by the user's data directory. */
        val app: ArtworkLoader by lazy { ArtworkLoader(VelunePaths.dataDir().resolve("artwork-cache")) }

        /** Only HTTPS images from known YouTube/Google artwork CDNs are fetched. */
        internal fun isAllowedArtworkUrl(url: String): Boolean {
            val uri = try {
                URI(url.trim())
            } catch (_: Exception) {
                return false
            }
            if (uri.scheme != "https" || uri.userInfo != null) return false
            val host = uri.host?.lowercase() ?: return false
            return host == "ytimg.com" ||
                host.endsWith(".ytimg.com") ||
                host == "googleusercontent.com" ||
                host.endsWith(".googleusercontent.com") ||
                host.endsWith(".ggpht.com")
        }

        internal fun normalizeArtworkUrl(thumbnailUrl: String?, videoId: String? = null): String? {
            val fromThumb = thumbnailUrl?.trim()?.takeIf { isAllowedArtworkUrl(it) }
            val raw = fromThumb ?: videoId?.trim()
                ?.takeIf { Regex("[A-Za-z0-9_-]{1,64}").matches(it) }
                ?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
                ?: return null
            if (!isAllowedArtworkUrl(raw)) return null
            if (!raw.contains("googleusercontent.com") && !raw.contains("ggpht.com")) return raw
            val idx = raw.indexOf('=')
            if (idx <= 0) return raw
            val suffix = raw.substring(idx + 1)
            return if (Regex("^[swh]\\d+.*").matches(suffix)) {
                raw.substring(0, idx + 1) + "w544-h544-l90-rj"
            } else {
                raw
            }
        }
    }
}

/** Pixel limits guard against decompression bombs in downloaded artwork. */
private const val MAX_IMAGE_DIMENSION = 10_000
private const val MAX_IMAGE_PIXELS = 50_000_000L

internal fun imageDimensionsWithinLimit(bytes: ByteArray): Boolean {
    val dims = readImageDimensions(bytes) ?: return true
    val (w, h) = dims
    return w in 1..MAX_IMAGE_DIMENSION && h in 1..MAX_IMAGE_DIMENSION && w.toLong() * h.toLong() <= MAX_IMAGE_PIXELS
}

private fun readImageDimensions(bytes: ByteArray): Pair<Int, Int>? {
    fun u8(i: Int) = bytes[i].toInt() and 0xFF
    fun be16(i: Int) = (u8(i) shl 8) or u8(i + 1)
    fun be32(i: Int) = (u8(i) shl 24) or (u8(i + 1) shl 16) or (u8(i + 2) shl 8) or u8(i + 3)
    // PNG: signature + IHDR chunk
    if (bytes.size >= 24 && u8(0) == 0x89 && u8(1) == 0x50 && u8(2) == 0x4E && u8(3) == 0x47) {
        return be32(16) to be32(20)
    }
    // GIF
    if (bytes.size >= 10 && u8(0) == 'G'.code && u8(1) == 'I'.code && u8(2) == 'F'.code) {
        val w = u8(6) or (u8(7) shl 8)
        val h = u8(8) or (u8(9) shl 8)
        return w to h
    }
    // JPEG: find a Start Of Frame marker
    if (bytes.size >= 4 && u8(0) == 0xFF && u8(1) == 0xD8) {
        var i = 2
        while (i + 8 < bytes.size) {
            if (u8(i) != 0xFF) { i++; continue }
            val marker = u8(i + 1)
            if (marker == 0xD8 || marker == 0x01 || marker in 0xD0..0xD7) { i += 2; continue }
            if (marker == 0xD9 || marker == 0xDA) return null
            val length = be16(i + 2)
            if (length < 2) return null
            if (marker in 0xC0..0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC) {
                val h = be16(i + 5)
                val w = be16(i + 7)
                return w to h
            }
            i += 2 + length
        }
        return null
    }
    return null
}

private fun decodeArtwork(bytes: ByteArray): ImageBitmap {
    if (!imageDimensionsWithinLimit(bytes)) throw IllegalArgumentException("Image dimensions exceed the safety limit")
    return bytes.decodeToImageBitmap()
}

private fun fetchArtworkBytes(url: String): ByteArray? {
    var current = url
    var redirects = 0
    while (true) {
        if (!ArtworkLoader.isAllowedArtworkUrl(current)) return null
        val connection = URI(current).toURL().openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 5_000
            connection.readTimeout = 8_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("User-Agent", ArtworkLoader.USER_AGENT)
            connection.setRequestProperty("Accept", "image/avif,image/webp,image/*,*/*;q=0.8")
            val code = connection.responseCode
            if (code in 300..399) {
                if (++redirects > 3) return null
                val location = connection.getHeaderField("Location") ?: return null
                val next = URI(current).resolve(location.trim()).toString()
                if (!ArtworkLoader.isAllowedArtworkUrl(next)) return null
                current = next
                continue
            }
            if (code !in 200..299) return null
            if (connection.contentLengthLong > ArtworkLoader.MAX_ARTWORK_BYTES) return null
            val input = connection.inputStream
            try {
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) return out.toByteArray()
                    total += read
                    if (total > ArtworkLoader.MAX_ARTWORK_BYTES) return null
                    out.write(buffer, 0, read)
                }
            } finally {
                runCatching { input.close() }
            }
        } catch (_: Throwable) {
            return null
        } finally {
            runCatching { connection.disconnect() }
        }
    }
}

private fun sha1Hex(value: String): String =
    MessageDigest.getInstance("SHA-1").digest(value.toByteArray())
        .joinToString("") { "%02x".format(it) }

/** Lifecycle of one artwork box: shimmering skeleton -> image, or neutral fallback. */
enum class ArtworkPhase { Loading, Loaded, Failed }

internal fun initialArtworkPhase(url: String?, videoId: String?): ArtworkPhase =
    if (ArtworkLoader.normalizeArtworkUrl(url, videoId) == null) ArtworkPhase.Failed
    else ArtworkPhase.Loading

internal fun artworkPhaseAfterLoad(image: ImageBitmap?): ArtworkPhase =
    if (image != null) ArtworkPhase.Loaded else ArtworkPhase.Failed

/**
 * Artwork box: shows the shared shimmer skeleton while the real thumbnail is loading, the
 * decoded bitmap once ready, and a neutral charcoal fallback when no image is available.
 * All three states occupy the same bounds so content replacing the skeleton never jumps.
 */
@Composable
fun TrackArtwork(
    url: String?,
    shape: Shape = ArtworkShape,
    videoId: String? = null,
    modifier: Modifier = Modifier,
    loader: ArtworkLoader = ArtworkLoader.app,
) {
    var phase by remember(url, videoId) { mutableStateOf(initialArtworkPhase(url, videoId)) }
    var bitmap by remember(url, videoId) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url, videoId) {
        if (initialArtworkPhase(url, videoId) == ArtworkPhase.Failed) {
            phase = ArtworkPhase.Failed
            bitmap = null
            return@LaunchedEffect
        }
        phase = ArtworkPhase.Loading
        bitmap = null
        val loaded = loader.load(url, videoId)
        bitmap = loaded
        phase = artworkPhaseAfterLoad(loaded)
    }
    Box(modifier = modifier.clip(shape)) {
        when (phase) {
            ArtworkPhase.Loading -> SkeletonBox(
                modifier = Modifier.matchParentSize(),
                shape = shape,
            )
            ArtworkPhase.Failed -> Box(Modifier.matchParentSize().artworkFallback())
            ArtworkPhase.Loaded -> bitmap?.let { image ->
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } ?: Box(Modifier.matchParentSize().artworkFallback())
        }
    }
}
