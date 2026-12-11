package com.mplay.music.lyrics

import com.mplay.music.domain.model.Lyrics
import com.mplay.music.domain.model.LyricsLine
import java.util.regex.Pattern

object LrcParser {

    private val TIME_TAG = Pattern.compile("\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?]")
    private val META_TAG = Pattern.compile("\\[(ti|ar|al|offset|by):([^]]*)]", Pattern.CASE_INSENSITIVE)

    fun parse(content: String): Lyrics {
        if (content.isBlank()) return Lyrics.EMPTY

        val lines = mutableListOf<LyricsLine>()
        var title: String? = null
        var artist: String? = null
        var offsetMs = 0L

        content.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty()) return@forEach

            // Metadata
            val metaMatcher = META_TAG.matcher(line)
            if (metaMatcher.find()) {
                when (metaMatcher.group(1)?.lowercase()) {
                    "ti" -> title = metaMatcher.group(2)?.trim()
                    "ar" -> artist = metaMatcher.group(2)?.trim()
                    "offset" -> {
                        offsetMs = metaMatcher.group(2)?.trim()?.toLongOrNull() ?: 0L
                    }
                }
                return@forEach
            }

            // Time tags + text
            val times = mutableListOf<Long>()
            val timeMatcher = TIME_TAG.matcher(line)
            var lastEnd = 0
            while (timeMatcher.find()) {
                val min = timeMatcher.group(1)?.toLongOrNull() ?: 0L
                val sec = timeMatcher.group(2)?.toLongOrNull() ?: 0L
                val msPart = timeMatcher.group(3)
                val ms = when {
                    msPart == null -> 0L
                    msPart.length == 1 -> msPart.toLong() * 100
                    msPart.length == 2 -> msPart.toLong() * 10
                    else -> msPart.take(3).toLong()
                }
                times.add(min * 60_000 + sec * 1_000 + ms)
                lastEnd = timeMatcher.end()
            }

            if (times.isEmpty()) {
                // Static line without timestamp
                lines.add(LyricsLine(0L, line))
                return@forEach
            }

            val text = line.substring(lastEnd).trim()
            if (text.isNotEmpty() || times.isNotEmpty()) {
                times.forEach { t ->
                    lines.add(LyricsLine(t, text))
                }
            }
        }

        lines.sortBy { it.timeMs }
        val isSync = lines.any { it.timeMs > 0 }

        return Lyrics(
            lines = lines,
            isSynchronized = isSync,
            title = title,
            artist = artist,
            offsetMs = offsetMs
        )
    }

    fun parseFromBytes(bytes: ByteArray): Lyrics {
        // Try UTF-8 first, fallback to system default
        val content = try {
            String(bytes, Charsets.UTF_8)
        } catch (e: Exception) {
            String(bytes)
        }
        return parse(content)
    }
}
