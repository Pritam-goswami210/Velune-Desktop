package com.nikhil.desktop.github

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GitHubModelsTest {

    @Test
    fun repositoryVisibilityLabel() {
        assertEquals("Public", GitHubRepository(visibility = "public").visibilityLabel)
        assertEquals("Private", GitHubRepository(visibility = "private").visibilityLabel)
        assertEquals("Internal", GitHubRepository(visibility = "internal").visibilityLabel)
        assertEquals("Unknown", GitHubRepository(visibility = null).visibilityLabel)
        assertEquals("Unknown", GitHubRepository(visibility = "something-else").visibilityLabel)
    }

    @Test
    fun repositoryOwnerLogin() {
        assertEquals("unknown", GitHubRepository().ownerLogin)
        assertEquals("octocat", GitHubRepository(owner = GitHubOwner(login = "octocat")).ownerLogin)
    }

    @Test
    fun repositoryHasData() {
        assertFalse(GitHubRepository().hasData)
        assertTrue(GitHubRepository(htmlUrl = "https://github.com/x/y").hasData)
        assertTrue(GitHubRepository(fullName = "x/y").hasData)
    }

    @Test
    fun releaseDisplayName() {
        val release = GitHubRelease(tagName = "v1.0.0", name = "Release 1")
        assertEquals("Release 1", release.displayName)
        val release2 = GitHubRelease(tagName = "v1.0.0")
        assertEquals("v1.0.0", release2.displayName)
    }

    @Test
    fun releaseVersionStripsVPrefix() {
        val release = GitHubRelease(tagName = "v2.0.0")
        assertEquals("2.0.0", release.version)
        val release2 = GitHubRelease(tagName = "V2.0.0")
        assertEquals("2.0.0", release2.version)
    }

    @Test
    fun releaseDisplayBody() {
        val release = GitHubRelease(tagName = "v1.0.0", body = "# Notes")
        assertEquals("# Notes", release.displayBody)
        val release2 = GitHubRelease(tagName = "v1.0.0")
        assertEquals("_No release notes provided._", release2.displayBody)
    }

    @Test
    fun assetProperties() {
        val asset = GitHubReleaseAsset(
            name = "Velune-Setup-2.0.0.exe",
            size = 1024000,
            browserDownloadUrl = "https://github.com/x/y/releases/download/v2.0.0/Velune-Setup-2.0.0.exe",
            contentType = "application/octet-stream",
        )
        assertEquals("Velune-Setup-2.0.0.exe", asset.name)
        assertEquals(1024000L, asset.size)
        assertNotNull(asset.browserDownloadUrl)
    }

    @Test
    fun updateCheckResultTypes() {
        val upToDate = UpdateCheckResult.UpToDate("1.0.0", "1.0.0")
        assertEquals("1.0.0", upToDate.currentVersion)
        assertEquals("1.0.0", upToDate.latestVersion)

        val release = GitHubRelease(tagName = "v2.0.0")
        val update = UpdateCheckResult.UpdateAvailable("1.0.0", "2.0.0", release)
        assertEquals("1.0.0", update.currentVersion)
        assertEquals("2.0.0", update.latestVersion)
        assertEquals(release, update.release)

        val unavailable = UpdateCheckResult.Unavailable("No internet")
        assertEquals("No internet", unavailable.reason)
    }

    @Test
    fun downloadStateTypes() {
        assertTrue(DownloadState.Idle is DownloadState.Idle)
        val downloading = DownloadState.Downloading(0.5f, 1000L)
        assertEquals(0.5f, downloading.progress)
        assertEquals(1000L, downloading.totalBytes)
        val completed = DownloadState.Completed("/path/to/file.exe")
        assertEquals("/path/to/file.exe", completed.filePath)
        val failed = DownloadState.Failed("Network error")
        assertEquals("Network error", failed.reason)
        assertTrue(DownloadState.Cancelled is DownloadState.Cancelled)
    }

    @Test
    fun checksumResultTypes() {
        assertTrue(ChecksumResult.Verified is ChecksumResult.Verified)
        val failed = ChecksumResult.Failed("abc", "def")
        assertEquals("abc", failed.expected)
        assertEquals("def", failed.actual)
        assertTrue(ChecksumResult.Unavailable is ChecksumResult.Unavailable)
    }

    private fun assertFalse(condition: Boolean) {
        if (condition) throw AssertionError("Expected false")
    }
}
