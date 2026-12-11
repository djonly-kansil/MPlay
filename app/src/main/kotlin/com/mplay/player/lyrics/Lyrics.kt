package com.mplay.player.lyrics

data class LyricLine(
    val timeMs: Long,
    val text: String,
)

data class Lyrics(
    val kind: Kind,
    val lines: List<LyricLine>,
    val offsetMs: Long,
    val reason: Reason = Reason.OK,
) {
    enum class Kind { LRC, TXT, NONE }

    enum class Reason { OK, NO_FOLDER, NOT_FOUND, NO_ACCESS, UNREADABLE }

    fun activeIndex(positionMs: Long): Int {
        if (kind != Kind.LRC || lines.isEmpty()) return -1
        val t = positionMs - offsetMs
        var lo = 0
        var hi = lines.lastIndex
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].timeMs <= t) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }

    companion object {
        fun missing(reason: Reason) = Lyrics(Kind.NONE, emptyList(), 0L, reason)
    }
}
