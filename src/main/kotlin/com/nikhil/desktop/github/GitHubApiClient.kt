package com.nikhil.desktop.github

import com.nikhil.desktop.BuildInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlin.time.Duration.Companion.seconds

/**
 * Minimal GitHub REST API client using java.net.HttpURLConnection (JDK built-in,
 * no extra dependencies).
 *
 * Security properties:
 * - HTTPS only against api.github.com, redirects are refused, response size is bounded,
 *   timeouts are enforced and coroutine cancellation propagates.
 * - Reads are unauthenticated (public repository); no token is ever read or stored.
 */
class GitHubApiClient(
    private val baseUrl: String = BuildInfo.githubApiUrl,
    private val timeoutSeconds: Int = 15,
    maxResponseBytes: Int = 2 * 1024 * 1024,
    private val fetcher: GitHubTextFetcher = UrlConnectionTextFetcher(timeoutSeconds, maxResponseBytes),
) : AutoCloseable {

    init {
        require(baseUrl.startsWith("https://api.github.com")) { "GitHub API base URL must be https://api.github.com" }
    }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** Fetch the repository metadata. */
    suspend fun getRepository(owner: String, repo: String): Result<GitHubRepository> = call {
        val text = get("/repos/${encodeSegment(owner)}/${encodeSegment(repo)}")
        json.decodeFromString(GitHubRepository.serializer(), text)
    }

    /** Fetch all releases (latest first by default from GitHub). */
    suspend fun getReleases(owner: String, repo: String): Result<List<GitHubRelease>> = call {
        val text = get("/repos/${encodeSegment(owner)}/${encodeSegment(repo)}/releases")
        json.decodeFromString(ListSerializer(GitHubRelease.serializer()), text)
    }

    /** Fetch a single release by tag. */
    suspend fun getReleaseByTag(owner: String, repo: String, tag: String): Result<GitHubRelease> = call {
        val text = get("/repos/${encodeSegment(owner)}/${encodeSegment(repo)}/releases/tags/${encodeSegment(tag)}")
        json.decodeFromString(GitHubRelease.serializer(), text)
    }

    private suspend fun get(path: String): String = try {
        withTimeout(timeoutSeconds.seconds) { fetcher.get(baseUrl + path) }
    } catch (e: TimeoutCancellationException) {
        throw GitHubException("GitHub request timed out after ${timeoutSeconds}s.", e)
    }

    private suspend fun <T> call(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override fun close() {
        // No persistent resources; HttpURLConnection is per-request.
    }

    private fun encodeSegment(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20")
}

/** Test seam: performs one HTTPS GET and returns the bounded response body. */
fun interface GitHubTextFetcher {
    suspend fun get(url: String): String
}

private class UrlConnectionTextFetcher(
    private val timeoutSeconds: Int,
    private val maxBytes: Int,
) : GitHubTextFetcher {
    override suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val uri = URI(url)
        if (uri.scheme != "https" || uri.host?.lowercase() != "api.github.com") {
            throw GitHubException("Refusing to call a non-GitHub API URL.")
        }
        val connection = uri.toURL().openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = timeoutSeconds * 1000
            connection.readTimeout = timeoutSeconds * 1000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("User-Agent", "VeluneDesktop/${BuildInfo.version} (+${BuildInfo.githubUrl})")
            connection.setRequestProperty("Accept", "application/vnd.github+json")

            val code = connection.responseCode
            if (code in 300..399) {
                throw GitHubHttpException(code, "GitHub returned an unexpected redirect.")
            }
            if (code !in 200..299) {
                val err = connection.errorStream?.let { readBounded(it, 2048) }.orEmpty()
                throw GitHubHttpException(code, errorMessage(code, err))
            }
            readBounded(connection.inputStream, maxBytes)
        } finally {
            connection.disconnect()
        }
    }

    private fun errorMessage(code: Int, errorBody: String): String {
        val apiMessage = Regex("\"message\"\\s*:\\s*\"([^\"]{0,200})\"")
            .find(errorBody)?.groupValues?.getOrNull(1)
            ?.replace(Regex("[\\r\\n]+"), " ")
            ?.trim()
        return buildString {
            append("GitHub API error (HTTP $code)")
            if (!apiMessage.isNullOrBlank()) append(": $apiMessage")
        }
    }
}

/** Read at most [maxBytes] from [input]; larger responses are rejected instead of buffered. */
internal fun readBounded(input: InputStream, maxBytes: Int): String {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    var total = 0
    input.use { stream ->
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) throw GitHubException("GitHub response exceeded the ${maxBytes / 1024} KB safety limit.")
            out.write(buffer, 0, read)
        }
    }
    return out.toString(StandardCharsets.UTF_8.name())
}

/** Thrown for GitHub API failures (network, parsing, timeouts). */
open class GitHubException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Thrown when GitHub answered with a non-2xx HTTP status. */
class GitHubHttpException(val status: Int, message: String) : GitHubException(message)

/** Extracts the HTTP status code from a failed GitHub request, if any. */
fun httpStatusOf(throwable: Throwable?): Int? {
    var current = throwable
    var depth = 0
    while (current != null && depth++ < 5) {
        if (current is GitHubHttpException) return current.status
        current = current.cause
    }
    return null
}

/** True when the failure looks like a connectivity/timeout problem rather than a server reply. */
fun isNetworkFailure(throwable: Throwable?): Boolean {
    var current = throwable
    var depth = 0
    while (current != null && depth++ < 8) {
        if (current is java.io.IOException) return true
        current = current.cause
    }
    return false
}

/** Human-friendly reason for a failed GitHub call; never includes raw response bodies or credentials. */
fun friendlyGitHubError(throwable: Throwable?, notFoundMessage: String): String {
    val status = httpStatusOf(throwable)
    return when {
        status == 404 -> notFoundMessage
        status == 403 || status == 429 -> "GitHub API rate limit reached. Try again later."
        status != null && status in 500..599 -> "GitHub is having trouble right now (HTTP $status). Try again later."
        status != null -> "GitHub error (HTTP $status)."
        isNetworkFailure(throwable) -> "Couldn't reach GitHub. Check your internet connection."
        else -> throwable?.message ?: "Couldn't reach GitHub."
    }
}
