package com.nikhil.desktop.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * GitHub repository metadata from GET /repos/{owner}/{repo}.
 *
 * All fields are optional-nullable so missing metadata from the API never
 * breaks parsing; callers check [hasData] before displaying values.
 */
@Serializable
data class GitHubRepository(
    @SerialName("full_name") val fullName: String? = null,
    @SerialName("description") val description: String? = null,
    @SerialName("owner") val owner: GitHubOwner? = null,
    @SerialName("private") val isPrivate: Boolean? = null,
    @SerialName("visibility") val visibility: String? = null,
    @SerialName("default_branch") val defaultBranch: String? = null,
    @SerialName("stargazers_count") val stars: Int? = null,
    @SerialName("forks_count") val forks: Int? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("html_url") val htmlUrl: String? = null,
    @SerialName("homepage") val homepage: String? = null,
) {
    val hasData: Boolean = fullName != null || htmlUrl != null

    val visibilityLabel: String
        get() = when (visibility) {
            "public" -> "Public"
            "private" -> "Private"
            "internal" -> "Internal"
            else -> "Unknown"
        }

    val ownerLogin: String
        get() = owner?.login ?: "unknown"
}

/** GitHub user/organization owner object. */
@Serializable
data class GitHubOwner(
    @SerialName("login") val login: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("html_url") val htmlUrl: String? = null,
)

/** A single GitHub release from GET /repos/{owner}/{repo}/releases. */
@Serializable
data class GitHubRelease(
    @SerialName("tag_name") val tagName: String,
    @SerialName("name") val name: String? = null,
    @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("body") val body: String? = null,
    @SerialName("draft") val draft: Boolean = false,
    @SerialName("prerelease") val prerelease: Boolean = false,
    @SerialName("html_url") val htmlUrl: String? = null,
    @SerialName("assets") val assets: List<GitHubReleaseAsset> = emptyList(),
) {
    /** Stripped version string without leading "v" prefix. */
    val version: String
        get() = tagName.removePrefix("v").removePrefix("V")

    val displayName: String
        get() = name?.takeIf { it.isNotBlank() } ?: tagName

    val displayBody: String
        get() = body?.takeIf { it.isNotBlank() } ?: "_No release notes provided._"
}

/** A release downloadable asset. */
@Serializable
data class GitHubReleaseAsset(
    @SerialName("name") val name: String,
    @SerialName("size") val size: Long? = null,
    @SerialName("browser_download_url") val browserDownloadUrl: String? = null,
    @SerialName("content_type") val contentType: String? = null,
)

/** Result of checking for updates. */
sealed class UpdateCheckResult {
    /** Up to date — no newer stable release. */
    data class UpToDate(val currentVersion: String, val latestVersion: String) : UpdateCheckResult()
    /** A newer stable release is available. */
    data class UpdateAvailable(
        val currentVersion: String,
        val latestVersion: String,
        val release: GitHubRelease,
    ) : UpdateCheckResult()
    /** Could not determine update status due to a transient error. */
    data class Unavailable(val reason: String) : UpdateCheckResult()
}

/** The state of an update download. */
sealed class DownloadState {
    object Idle : DownloadState()
    data class Downloading(val progress: Float, val totalBytes: Long?) : DownloadState()
    data class Completed(
        val filePath: String,
        val checksum: ChecksumResult = ChecksumResult.Unavailable,
    ) : DownloadState()
    data class Failed(val reason: String) : DownloadState()
    object Cancelled : DownloadState()
}

/** Checksum verification result. */
sealed class ChecksumResult {
    object Verified : ChecksumResult()
    data class Failed(val expected: String?, val actual: String?) : ChecksumResult()
    object Unavailable : ChecksumResult()
}
