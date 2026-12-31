package com.nikhil.desktop.github

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

class GitHubSecurityTest {

    @Test
    fun browserUrlAllowlistRejectsUnsafeSchemesAndCredentials() {
        assertTrue(isSafeBrowserUrl("https://github.com/Pritam-goswami210/Velune-Desktop"))
        assertTrue(isAllowedGitHubDownloadUrl("https://github.com/org/repo/releases/download/v2.1.0/Velune-2.1.0.exe"))
        assertTrue(isAllowedGitHubDownloadUrl("https://objects.githubusercontent.com/abc/file.exe"))
        for (bad in listOf(
            "http://github.com/a", "javascript:alert(1)", "file:///C:/Windows/system32",
            "data:text/html,x", "https://user:pass@github.com/a", "https://github.com:8443/a",
            "https://127.0.0.1/a", "not a url",
        )) {
            assertFalse(isSafeBrowserUrl(bad), "must reject $bad")
        }
        assertFalse(isAllowedGitHubDownloadUrl("https://evil.example/a"))
        assertFalse(isAllowedGitHubDownloadUrl("https://github.com.evil.example/a.exe"))
    }

    @Test
    fun apiMapsHttpStatusesAndNeverLeaksRawBody() {
        val errors = mapOf(
            403 to GitHubHttpException(403, "GitHub API error (HTTP 403): API rate limit exceeded"),
            404 to GitHubHttpException(404, "GitHub API error (HTTP 404)"),
            429 to GitHubHttpException(429, "GitHub API error (HTTP 429)"),
            502 to GitHubHttpException(502, "GitHub API error (HTTP 502)"),
        )
        assertEquals(403, httpStatusOf(errors[403]))
        assertEquals(429, httpStatusOf(RuntimeException("wrapper", errors[429])))
        assertNull(httpStatusOf(IllegalStateException("other")))
        assertEquals(
            "GitHub API rate limit reached. Try again later.",
            friendlyGitHubError(errors[403], "Not found"),
        )
        assertEquals("Not found", friendlyGitHubError(errors[404], "Not found"))
        assertEquals("GitHub is having trouble right now (HTTP 502). Try again later.", friendlyGitHubError(errors[502], "Not found"))
        assertEquals("Couldn't reach GitHub. Check your internet connection.", friendlyGitHubError(java.io.IOException("down"), "Not found"))
        assertFalse(friendlyGitHubError(errors[403], "Not found").contains("token"))
    }

    @Test
    fun boundedReadRejectsOversizedResponses() = runBlocking {
        val api = GitHubApiClient(fetcher = GitHubTextFetcher { throw GitHubException("GitHub response exceeded the 2048 KB safety limit.") })
        val result = api.getRepository("o", "r")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()!!.message!!.contains("safety limit"))
        try {
            readBounded(ByteArrayInputStream(ByteArray(64)), 16)
            fail("expected oversized body to be rejected")
        } catch (_: GitHubException) {
            // expected
        }
        assertEquals("hello", readBounded(ByteArrayInputStream("hello".toByteArray()), 16))
    }

    @Test
    fun apiDoesNotSwallowCoroutineCancellation() = runBlocking {
        val api = GitHubApiClient(fetcher = GitHubTextFetcher {
            yield()
            throw CancellationException("cancelled")
        })
        try {
            api.getRepository("o", "r")
            fail("expected CancellationException")
        } catch (_: CancellationException) {
            // expected
        }
    }

    @Test
    fun apiRejectsNonHttpsBaseUrl() {
        for (bad in listOf("http://api.github.com", "https://evil.example", "file:///tmp")) {
            try {
                GitHubApiClient(baseUrl = bad)
                fail("expected rejection for $bad")
            } catch (_: IllegalArgumentException) {
                // expected
            }
        }
    }

    @Test
    fun downloaderSelectsWindowsInstallerAndSafeNames() {
        val release = GitHubRelease(
            tagName = "v2.1.0",
            name = "Velunu 2.1.0",
            htmlUrl = "https://github.com/Pritam-goswami210/Velune-Desktop/releases/tag/v2.1.0",
            assets = listOf(
                GitHubReleaseAsset("SHA256SUMS.txt", browserDownloadUrl = "https://github.com/o/r/releases/download/v2.1.0/SHA256SUMS.txt"),
                GitHubReleaseAsset("source.zip", browserDownloadUrl = "https://github.com/o/r/releases/download/v2.1.0/source.zip"),
                GitHubReleaseAsset("Velune-2.1.0.exe", size = 100, browserDownloadUrl = "https://github.com/o/r/releases/download/v2.1.0/Velune-2.1.0.exe"),
            ),
        )
        assertEquals("Velune-2.1.0.exe", selectWindowsInstaller(release)?.name)
        assertEquals("SHA256SUMS.txt", findChecksumAsset(release)?.name)
        assertNull(safeAssetFileName("../evil.exe"))
        assertNull(safeAssetFileName("a/b.exe"))
        assertNull(safeAssetFileName("bad\u0000name.exe"))
        assertEquals("Velune-2.1.0.exe", safeAssetFileName("Velune-2.1.0.exe"))
    }

    @Test
    fun checksumParserAndVerificationWork() = runBlocking {
        val payload = "Velune installer bytes".toByteArray()
        val expected = sha256Hex(payload)
        val sums = "$expected  Velune-2.1.0.exe\n"
        assertEquals(expected, parseChecksums(sums)["Velune-2.1.0.exe"])
        val dir = Files.createTempDirectory("velune-download-test")
        val asset = GitHubReleaseAsset(
            name = "Velune-2.1.0.exe",
            browserDownloadUrl = "https://github.com/o/r/releases/download/v2.1.0/Velune-2.1.0.exe",
            size = payload.size.toLong(),
        )
        val checksumAsset = GitHubReleaseAsset(
            name = "SHA256SUMS.txt",
            size = sums.length.toLong(),
            browserDownloadUrl = "https://github.com/o/r/releases/download/v2.1.0/SHA256SUMS.txt",
        )
        val fetch: suspend (String, Long, (ByteArray, Int) -> Unit) -> Long = { url, _, onBytes ->
            when {
                url.endsWith("SHA256SUMS.txt") -> {
                    val bytes = sums.toByteArray()
                    onBytes(bytes, bytes.size); bytes.size.toLong()
                }
                else -> { onBytes(payload, payload.size); payload.size.toLong() }
            }
        }
        val downloader = GitHubDownloader(dir, fetch = fetch)
        val ok = downloader.download(asset, checksumAsset)
        assertTrue(ok is DownloadState.Completed && ok.checksum is ChecksumResult.Verified)
        assertTrue(Files.exists(java.nio.file.Path.of(ok.filePath)))
        assertEquals(1, Files.list(dir).use { it.count() }, "only the verified installer should remain")

        val badFetch: suspend (String, Long, (ByteArray, Int) -> Unit) -> Long = { url, _, onBytes ->
            when {
                url.endsWith("SHA256SUMS.txt") -> {
                    val bytes = sums.toByteArray()
                    onBytes(bytes, bytes.size); bytes.size.toLong()
                }
                else -> { val tampered = "tampered bytes".toByteArray(); onBytes(tampered, tampered.size); tampered.size.toLong() }
            }
        }
        val mismatch = GitHubDownloader(dir, fetch = badFetch).download(asset, checksumAsset)
        assertTrue(mismatch is DownloadState.Failed && mismatch.reason.contains("Checksum mismatch"))
        assertEquals(1, Files.list(dir).use { it.count() }, "only verified installer should remain")
    }

    @Test
    fun downloaderRefusesUnsafeUrlAndDiscoversCancellation() = runBlocking {
        val dir = Files.createTempDirectory("velune-download-unsafe")
        val downloader = GitHubDownloader(dir)
        val bad = GitHubReleaseAsset("Velune.exe", browserDownloadUrl = "http://evil.example/Velune.exe")
        val failed = downloader.download(bad, null)
        assertTrue(failed is DownloadState.Failed)

        val good = GitHubReleaseAsset("Velune.exe", browserDownloadUrl = "https://github.com/o/r/releases/download/v2.1.0/Velune.exe")
        val cancelledFetch: suspend (String, Long, (ByteArray, Int) -> Unit) -> Long = { _, _, _ ->
            throw CancellationException("cancelled")
        }
        try {
            GitHubDownloader(dir, fetch = cancelledFetch).download(good, null)
            fail("expected cancellation")
        } catch (_: CancellationException) {
            // expected
        }
    }
}
