package com.mplay.player.lyrics

object LrcParser {
    private val stamp = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val offsetLine = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)
    private val wordStamp = Regex("""<\d{1,3}:\d{2}(?:[.:]\d{1,3})?>""")

    fun parse(raw: String): Lyrics {
        var offset = 0L
        val found = ArrayList<LyricLine>(64)
        for (rawLine in raw.split('\n')) {
            val line = rawLine.trim('\r', ' ', '\t')
            val off = offsetLine.matchEntire(line)
            if (off != null) {
                offset = off.groupValues[1].toLongOrNull() ?: 0L
                continue
            }
            val times = stamp.findAll(line).toList()
            if (times.isEmpty()) continue
            val text = wordStamp.replace(stamp.replace(line, ""), "").trim()
            for (match in times) {
                found += LyricLine(toMs(match), text)
            }
        }
        if (found.isEmpty()) return plain(raw)
        found.sortBy { it.timeMs }
        return Lyrics(Lyrics.Kind.LRC, found, offset)
    }

    fun plain(raw: String): Lyrics {
        val lines = raw.split('\n').map { LyricLine(-1L, it.trimEnd('\r')) }
        return Lyrics(Lyrics.Kind.TXT, lines, 0L)
    }

    private fun toMs(match: MatchResult): Long {
        val min = match.groupValues[1].toLongOrNull() ?: 0L
        val sec = match.groupValues[2].toLongOrNull() ?: 0L
        val frac = match.groupValues[3]
        val ms = when (frac.length) {
            0 -> 0L
            1 -> frac.toLong() * 100
            2 -> frac.toLong() * 10
            else -> frac.take(3).toLong()
        }
        return min * 60_000L + sec * 1_000L + ms
    }
}
