package com.mplay.music.lyrics

data class LyricLine(val timeMs: Long?, val text: String)

object LrcParser {
    private val timestamp = Regex("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?]")

    fun parse(input: String, offsetMs: Long = 0L): List<LyricLine> {
        val output = mutableListOf<LyricLine>()
        input.lineSequence().forEach { raw ->
            val line = raw.trimEnd()
            val matches = timestamp.findAll(line).toList()
            if (matches.isEmpty()) {
                val cleaned = line.replace(Regex("\\[[a-zA-Z]+:.*?]"), "").trim()
                if (cleaned.isNotEmpty() && !cleaned.startsWith("[offset:", true) &&
                    !cleaned.startsWith("[ar:", true) && !cleaned.startsWith("[ti:", true)) {
                    output += LyricLine(null, cleaned)
                }
            } else {
                val text = line.substring(matches.last().range.last + 1).trim()
                matches.forEach { match ->
                    val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                    val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                    val rawFraction = match.groupValues[3]
                    val fraction = when (rawFraction.length) {
                        1 -> (rawFraction.toLongOrNull() ?: 0L) * 100L
                        2 -> (rawFraction.toLongOrNull() ?: 0L) * 10L
                        3 -> rawFraction.toLongOrNull() ?: 0L
                        else -> 0L
                    }
                    val time = (minutes * 60_000L + seconds * 1_000L + fraction + offsetMs).coerceAtLeast(0L)
                    output += LyricLine(time, text)
                }
            }
        }
        return output.sortedWith(compareBy<LyricLine> { it.timeMs == null }.thenBy { it.timeMs ?: Long.MAX_VALUE })
    }

    fun activeIndex(lines: List<LyricLine>, positionMs: Long): Int {
        var active = -1
        lines.forEachIndexed { index, line ->
            if (line.timeMs != null && line.timeMs <= positionMs) active = index
        }
        return active
    }
}
