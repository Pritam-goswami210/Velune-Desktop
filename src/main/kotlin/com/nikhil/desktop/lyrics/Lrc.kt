package com.nikhil.desktop.lyrics

/** A single parsed LRC line with its effective offset in milliseconds. */
data class LrcLine(val offsetMs: Long, val text: String)

private val LRC_TIMESTAMP = Regex("""\[(?:(\d+):)?(\d+):(\d{1,2})(?:[.:](\d{1,3}))?]""")
private val LRC_OFFSET = Regex("""^\[offset:\s*([+-]?\d+)\s*]$""", RegexOption.IGNORE_CASE)

/**
 * Parses LRC-formatted lyrics into sorted (effectiveOffsetMs, text) pairs.
 * Supports [mm:ss], [mm:ss.x], [mm:ss.xx], [mm:ss.xxx], [hh:mm:ss.xx], multiple timestamps per
 * line and the global [offset:+/-ms] tag. Positive offset shifts timestamps later (+ms).
 * Text is preserved verbatim apart from outer whitespace, including mixed scripts/punctuation.
 * Blank timed lines are dropped so instrumental gaps never become "active" ghost lines.
 */
internal fun parseLrc(lrc: String): List<LrcLine> {
    var offsetMs = 0L
    val raw = mutableListOf<LrcLine>()
    for (rawLine in lrc.lineSequence()) {
        val line = rawLine.removePrefix("\uFEFF").trim()
        if (line.isEmpty()) continue
        LRC_OFFSET.matchEntire(line)?.let { match ->
            offsetMs = match.groupValues[1].toLongOrNull() ?: 0L
            continue
        }
        val stamps = mutableListOf<Long>()
        var rest = line
        while (true) {
            val match = LRC_TIMESTAMP.find(rest) ?: break
            if (match.range.first != 0) break
            stamps += timestampMs(match)
            rest = rest.substring(match.range.last + 1).trimStart()
        }
        if (stamps.isEmpty()) continue
        val text = rest.trim()
        if (text.isEmpty()) continue
        stamps.forEach { raw += LrcLine(it, text) }
    }
    return raw
        .map { line ->
            val shifted = try {
                Math.addExact(line.offsetMs, offsetMs)
            } catch (_: ArithmeticException) {
                if (offsetMs >= 0) Long.MAX_VALUE else Long.MIN_VALUE
            }
            LrcLine(shifted, line.text)
        }
        .sortedBy { it.offsetMs }
}

private fun timestampMs(match: MatchResult): Long {
    val hours = match.groupValues[1].toLongOrNull() ?: 0L
    val minutes = match.groupValues[2].toLongOrNull() ?: 0L
    val seconds = match.groupValues[3].toLongOrNull() ?: 0L
    val fraction = match.groupValues[4]
    val millis = if (fraction.isEmpty()) 0L else fraction.padEnd(3, '0').take(3).toLong()
    // Saturate instead of overflowing on absurd timestamps (e.g. 999999999999999999:00).
    return try {
        val totalSeconds = Math.addExact(
            Math.multiplyExact(Math.addExact(Math.multiplyExact(hours, 60L), minutes), 60L),
            seconds,
        )
        Math.addExact(Math.multiplyExact(totalSeconds, 1000L), millis)
    } catch (_: ArithmeticException) {
        Long.MAX_VALUE
    }
}

/**
 * Returns the index of the latest line whose timestamp is <= [positionMs] via binary search,
 * or -1 before the first timed line. With duplicate timestamps the later line wins.
 */
internal fun currentLineIndexFor(lines: List<LrcLine>, positionMs: Long): Int {
    var low = 0
    var high = lines.lastIndex
    var answer = -1
    while (low <= high) {
        val mid = (low + high) ushr 1
        if (lines[mid].offsetMs <= positionMs) {
            answer = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    return answer
}
