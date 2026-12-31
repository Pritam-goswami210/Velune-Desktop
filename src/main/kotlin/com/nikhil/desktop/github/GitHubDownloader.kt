package com.nikhil.desktop.github

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.security.MessageDigest

/** Asset names that may contain published SHA-256 checksums. */
val CHECKSUM_ASSET_NAMES: List<String> = listOf("SHA256SUMS.txt", "SHA256SUMS", "sha256sums.txt")

/**
 * Picks the Windows installer from a release without assuming that the first asset
 * is the right one. Only assets with an allowlisted HTTPS GitHub download URL qualify.
 */
fun selectWindowsInstaller(release: GitHubRelease): GitHubReleaseAsset? {
    val candidates = release.assets.filter { asset ->
        asset.browserDownloadUrl?.let(::isAllowedGitHubDownloadUrl) == true &&
            safeAssetFileName(asset.name) != null
    }
    val exe = candidates.filter { it.name.endsWith(".exe", ignoreCase = true) }
    return exe.firstOrNull { it.name.contains("setup", ignoreCase = true) }
        ?: exe.firstOrNull()
        ?: candidates.firstOrNull { it.name.endsWith(".msi", ignoreCase = true) }
}

/** Locates a published checksum file asset for a release, if present. */
fun findChecksumAsset(release: GitHubRelease): GitHubReleaseAsset? =
    release.assets.firstOrNull { asset ->
        asset.name in CHECKSUM_ASSET_NAMES &&
            asset.browserDownloadUrl?.let(::isAllowedGitHubDownloadUrl) == true
    }

/** Returns a plain safe file name or null when the asset name could escape the download directory. */
fun safeAssetFileName(name: String): String? {
    val trimmed = name.trim()
    if (trimmed.isEmpty() || trimmed.length > 128) return null
    if (trimmed.contains("..") || trimmed.any { it == '/' || it == '\\' || it.code < 0x20 }) return null
    if (!Regex("[A-Za-z0-9][A-Za-z0-9._ +()-]*").matches(trimmed)) return null
    return trimmed
}

/** Parses `sha256sum` style output into a file-name to lowercase-hex map. */
fun parseChecksums(text: String): Map<String, String> {
    val result = mutableMapOf<String, String>()
    for (line in text.lineSequence()) {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
        val parts = trimmed.split(Regex("\\s+"), limit = 2)
        if (parts.size != 2) continue
        val hash = parts[0].lowercase()
        if (!Regex("[0-9a-f]{64}").matches(hash)) continue
        val name = parts[1].trim().removePrefix("*").trim()
        if (name.isNotEmpty()) result[name] = hash
    }
    return result
}

internal fun sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

/**
 * Downloads a release asset to [downloadDir] with bounded size, validated HTTPS
 * URLs/redirects, a temporary `.part` file and optional SHA-256 verification
 * against a checksum asset published in the same release.
 *
 * The downloaded file is never executed or installed automatically.
 */
class GitHubDownloader(
    private val downloadDir: Path,
    private val maxBytes: Long = MAX_INSTALLER_BYTES,
    private val fetch: suspend (url: String, maxBytes: Long, onBytes: (ByteArray, Int) -> Unit) -> Long = ::fetchGitHubFile,
) {
    suspend fun download(
        asset: GitHubReleaseAsset,
        checksumAsset: GitHubReleaseAsset?,
        onProgress: (DownloadState) -> Unit = {},
    ): DownloadState {
        val url = asset.browserDownloadUrl
        if (url == null || !isAllowedGitHubDownloadUrl(url)) {
            return DownloadState.Failed("This asset does not have a trusted GitHub download URL.")
        }
        val fileName = safeAssetFileName(asset.name)
            ?: return DownloadState.Failed("This asset name is not safe to save.")
        if ((asset.size ?: 0L) > maxBytes) {
            return DownloadState.Failed("This download is larger than the safety limit.")
        }

        var expectedHash: String? = null
        var checksumPublished = false
        if (checksumAsset?.browserDownloadUrl?.let(::isAllowedGitHubDownloadUrl) == true) {
            checksumPublished = true
            expectedHash = try {
                parseChecksums(fetchSmallText(checksumAsset.browserDownloadUrl))[fileName]
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }

        val temp = try {
            Files.createDirectories(downloadDir)
            Files.createTempFile(downloadDir, "velune-download-", ".part")
        } catch (e: Exception) {
            return DownloadState.Failed("Couldn't create a temporary download file.")
        }

        val digest = MessageDigest.getInstance("SHA-256")
        var completed = false
        try {
            onProgress(DownloadState.Downloading(0f, asset.size))
            Files.newOutputStream(temp, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING).use { out ->
                var downloaded = 0L
                var lastReportAt = 0L
                fetch(url, maxBytes) { buffer, count ->
                    out.write(buffer, 0, count)
                    digest.update(buffer, 0, count)
                    downloaded += count
                    val now = System.nanoTime()
                    if (now - lastReportAt >= 80_000_000L) {
                        lastReportAt = now
                        val total = asset.size?.takeIf { it > 0L }
                        val progress = if (total != null) {
                            (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        } else {
                            -1f
                        }
                        onProgress(DownloadState.Downloading(progress, total))
                    }
                }
                val finalTotal = asset.size?.takeIf { it > 0L }
                val finalProgress = if (finalTotal != null) 1f else -1f
                onProgress(DownloadState.Downloading(finalProgress, finalTotal))
            }

            val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
            val checksum: ChecksumResult = when {
                expectedHash != null && expectedHash == actualHash -> ChecksumResult.Verified
                expectedHash != null -> {
                    Files.deleteIfExists(temp)
                    return DownloadState.Failed("Checksum mismatch. The download was discarded.")
                }
                checksumPublished -> ChecksumResult.Unavailable
                else -> ChecksumResult.Unavailable
            }

            val destination = uniqueDestination(downloadDir, fileName)
                ?: run {
                    Files.deleteIfExists(temp)
                    return DownloadState.Failed("Couldn't choose a safe destination file.")
                }
            try {
                Files.move(temp, destination, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: Exception) {
                Files.move(temp, destination, StandardCopyOption.REPLACE_EXISTING)
            }
            completed = true
            return DownloadState.Completed(destination.toString(), checksum)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val reason = friendlyGitHubError(e, "Download failed: the file was not found on GitHub.")
            return DownloadState.Failed(reason)
        } finally {
            if (!completed) runCatching { Files.deleteIfExists(temp) }
        }
    }

    private suspend fun fetchSmallText(url: String): String {
        val out = ByteArrayOutputStream()
        fetch(url, 64 * 1024L) { buffer, count -> out.write(buffer, 0, count) }
        return out.toString(StandardCharsets.UTF_8.name())
    }

    private fun uniqueDestination(dir: Path, fileName: String): Path? {
        val root = dir.toAbsolutePath().normalize()
        var candidate = root.resolve(fileName).normalize()
        if (candidate.parent != root) return null
        if (!Files.exists(candidate)) return candidate
        val dot = fileName.lastIndexOf('.')
        val base = if (dot > 0) fileName.substring(0, dot) else fileName
        val ext = if (dot > 0) fileName.substring(dot) else ""
        for (i in 1..999) {
            candidate = root.resolve("$base ($i)$ext").normalize()
            if (candidate.parent == root && !Files.exists(candidate)) return candidate
        }
        return null
    }

    companion object {
        const val MAX_INSTALLER_BYTES: Long = 500L * 1024 * 1024
        const val MAX_REDIRECTS = 5

        /** Downloads go to `%APPDATA%/Velune/updates`, never into the app install directory. */
        fun open(): GitHubDownloader =
            GitHubDownloader(com.nikhil.desktop.storage.VelunePaths.dataDir().resolve("updates"))
    }
}

/**
 * Streams an allowlisted HTTPS GitHub asset. Redirects are followed manually up to
 * [GitHubDownloader.MAX_REDIRECTS] and every hop must stay on an allowed HTTPS host.
 * Reads at most [maxBytes] and checks coroutine cancellation between chunks.
 */
internal suspend fun fetchGitHubFile(
    url: String,
    maxBytes: Long,
    onBytes: (ByteArray, Int) -> Unit,
): Long = withContext(Dispatchers.IO) {
    fetchGitHubFileBlocking(url, maxBytes, onBytes)
}

private suspend fun fetchGitHubFileBlocking(
    url: String,
    maxBytes: Long,
    onBytes: (ByteArray, Int) -> Unit,
): Long {
    var currentUri = URI(url)
    var redirects = 0
    while (true) {
        currentCoroutineContext().ensureActive()
        if (!isAllowedGitHubDownloadUrl(currentUri.toString())) {
            throw GitHubException("Blocked a download from an untrusted address.")
        }
        val connection = currentUri.toURL().openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("User-Agent", "VeluneDesktop/${com.nikhil.desktop.BuildInfo.version}")
            connection.setRequestProperty("Accept", "application/octet-stream")

            val code = connection.responseCode
            if (code in 300..399) {
                if (++redirects > GitHubDownloader.MAX_REDIRECTS) {
                    throw GitHubException("Too many redirects while downloading.")
                }
                val location = connection.getHeaderField("Location")
                    ?: throw GitHubException("GitHub returned a redirect without a destination.")
                val next = currentUri.resolve(location.trim())
                if (!isAllowedGitHubDownloadUrl(next.toString())) {
                    throw GitHubException("Blocked a redirect to an untrusted address.")
                }
                currentUri = next
                continue
            }
            if (code !in 200..299) {
                throw GitHubHttpException(code, "Download failed (HTTP $code).")
            }
            val declared = connection.contentLengthLong
            if (declared > maxBytes) throw GitHubException("Download is larger than the safety limit.")

            val input = connection.inputStream
            try {
                val buffer = ByteArray(32 * 1024)
                var total = 0L
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) return total
                    total += read
                    if (total > maxBytes) throw GitHubException("Download is larger than the safety limit.")
                    onBytes(buffer, read)
                }
            } finally {
                runCatching { input.close() }
            }
        } finally {
            connection.disconnect()
        }
    }
}
