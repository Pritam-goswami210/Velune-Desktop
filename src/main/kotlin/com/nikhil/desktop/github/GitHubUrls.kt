package com.nikhil.desktop.github

import java.awt.Desktop
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** True only for absolute HTTPS URLs with a host and no embedded credentials. */
fun isSafeBrowserUrl(url: String): Boolean = try {
    val uri = URI(url.trim())
    uri.scheme == "https" &&
        !uri.host.isNullOrBlank() &&
        !uri.host.equals("localhost", ignoreCase = true) &&
        uri.host != "127.0.0.1" &&
        uri.host != "::1" &&
        !uri.host.endsWith(".localhost", ignoreCase = true) &&
        uri.userInfo == null &&
        (uri.port == -1 || uri.port == 443)
} catch (_: Exception) {
    false
}

/** Strict allowlist for GitHub release downloads: HTTPS GitHub hosts only. */
fun isAllowedGitHubDownloadUrl(url: String): Boolean = try {
    val uri = URI(url.trim())
    val host = uri.host?.lowercase()
    uri.scheme == "https" &&
        uri.userInfo == null &&
        (uri.port == -1 || uri.port == 443) &&
        host != null &&
        (host == "github.com" || host.endsWith(".githubusercontent.com"))
} catch (_: Exception) {
    false
}

internal fun encodePathSegment(value: String): String =
    URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20")

/**
 * Open an HTTPS URL in the system default browser via AWT Desktop (no shell, no
 * command construction). Refuses unsafe schemes/hosts and reports failures as text.
 */
fun openUrlInBrowser(url: String): String? {
    if (!isSafeBrowserUrl(url)) return "Blocked an unsafe link (only HTTPS is allowed)."
    return try {
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            return "Couldn't open your browser on this system."
        }
        Desktop.getDesktop().browse(URI(url.trim()))
        null
    } catch (e: Exception) {
        "Couldn't open browser: ${e.message ?: e::class.simpleName}"
    }
}
