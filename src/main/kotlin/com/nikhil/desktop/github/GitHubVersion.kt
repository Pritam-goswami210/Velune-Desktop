package com.nikhil.desktop.github

/**
 * Semantic version comparison for update checking.
 *
 * Handles versions with or without a leading "v" prefix, and compares
 * major.minor.patch numerically rather than lexically.
 */
object GitHubVersion {

    /** Parses a version string into (major, minor, patch, preRelease). Returns null if unparseable. */
    data class ParsedVersion(
        val major: Int,
        val minor: Int,
        val patch: Int,
        val preRelease: String? = null,
    ) {
        fun toVersionString(): String = buildString {
            append("$major.$minor.$patch")
            preRelease?.let { append("-$it") }
        }
    }

    fun parse(version: String): ParsedVersion? {
        if (version.isBlank()) return null
        val v = version.trim().removePrefix("v").removePrefix("V")
        val parts = v.split("-", limit = 2)
        val core = parts[0]
        val preRelease = if (parts.size > 1) parts[1] else null
        val nums = core.split(".")
        if (nums.size < 3) return null
        return try {
            ParsedVersion(
                major = nums[0].toInt(),
                minor = nums[1].toInt(),
                patch = nums[2].toInt(),
                preRelease = preRelease,
            )
        } catch (_: NumberFormatException) {
            null
        }
    }

    /**
     * Compare two parsed versions. Returns negative if [a] < [b], zero if equal,
     * positive if [a] > [b]. Pre-release versions are considered less than
     * the corresponding release (e.g. 1.0.0-rc1 < 1.0.0).
     */
    fun compare(a: ParsedVersion, b: ParsedVersion): Int {
        val majorDiff = a.major - b.major
        if (majorDiff != 0) return majorDiff
        val minorDiff = a.minor - b.minor
        if (minorDiff != 0) return minorDiff
        val patchDiff = a.patch - b.patch
        if (patchDiff != 0) return patchDiff
        // Pre-release < release
        return when {
            a.preRelease == null && b.preRelease == null -> 0
            a.preRelease == null -> 1 // release > pre-release
            b.preRelease == null -> -1 // pre-release < release
            else -> a.preRelease.compareTo(b.preRelease, ignoreCase = true)
        }
    }

    /** Is [a] strictly greater than [b]? */
    fun isGreaterThan(a: ParsedVersion, b: ParsedVersion): Boolean = compare(a, b) > 0

    /** Is [a] strictly less than [b]? */
    fun isLessThan(a: ParsedVersion, b: ParsedVersion): Boolean = compare(a, b) < 0

    /** Convenience: compare two version strings. */
    fun compareStrings(a: String, b: String): Int? {
        val pa = parse(a) ?: return null
        val pb = parse(b) ?: return null
        return compare(pa, pb)
    }

    /** Is version [a] a newer release than [b]? (ignores pre-release comparison nuance) */
    fun isNewerThan(a: String, b: String): Boolean {
        val pa = parse(a) ?: return false
        val pb = parse(b) ?: return false
        return isGreaterThan(pa, pb)
    }
}
