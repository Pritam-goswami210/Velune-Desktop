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

        internal fun normalizeArtworkUrl(thumbnailUrl: String?, videoId: String? = null): String? {
            val raw = thumbnailUrl?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                ?: videoId?.trim()?.takeIf { it.isNotEmpty() }
                    ?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
                ?: return null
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

private fun decodeArtwork(bytes: ByteArray): ImageBitmap = bytes.decodeToImageBitmap()

private fun fetchArtworkBytes(url: String): ByteArray? {
    val connection = URI(url).toURL().openConnection() as HttpURLConnection
    return try {
        connection.connectTimeout = 5_000
        connection.readTimeout = 8_000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", ArtworkLoader.USER_AGENT)
        connection.setRequestProperty("Accept", "image/avif,image/webp,image/*,*/*;q=0.8")
        if (connection.responseCode !in 200..299) return null
        if (connection.contentLengthLong > ArtworkLoader.MAX_ARTWORK_BYTES) return null
        connection.inputStream.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > ArtworkLoader.MAX_ARTWORK_BYTES) return null
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        }
    } catch (_: Throwable) {
        null
    } finally {
        runCatching { connection.disconnect() }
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
