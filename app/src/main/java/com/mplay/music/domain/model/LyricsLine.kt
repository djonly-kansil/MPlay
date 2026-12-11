package com.mplay.music.domain.model

data class LyricsLine(
    val timeMs: Long,
    val text: String
)

data class Lyrics(
    val lines: List<LyricsLine>,
    val isSynchronized: Boolean,
    val title: String? = null,
    val artist: String? = null,
    val offsetMs: Long = 0L
) {
    companion object {
        val EMPTY = Lyrics(emptyList(), false)
    }
}
