package com.mplay.music

import com.mplay.music.lyrics.LrcParser
import org.junit.Assert.*
import org.junit.Test

class LrcParserTest {

    @Test
    fun parseBasicTimestamps() {
        val content = """
            [00:12.00]Line one
            [00:17.20]Line two
            [01:30.50]Line three
        """.trimIndent()
        val lyrics = LrcParser.parse(content)
        assertTrue(lyrics.isSynchronized)
        assertEquals(3, lyrics.lines.size)
        assertEquals(12000L, lyrics.lines[0].timeMs)
        assertEquals("Line one", lyrics.lines[0].text)
        assertEquals(17200L, lyrics.lines[1].timeMs)
        assertEquals(90500L, lyrics.lines[2].timeMs)
    }

    @Test
    fun parseMultipleTimestamps() {
        val content = """
            [00:12.00][00:15.00]Shared line
        """.trimIndent()
        val lyrics = LrcParser.parse(content)
        assertEquals(2, lyrics.lines.size)
        assertEquals(12000L, lyrics.lines[0].timeMs)
        assertEquals(15000L, lyrics.lines[1].timeMs)
        assertEquals("Shared line", lyrics.lines[0].text)
    }

    @Test
    fun parseOffset() {
        val content = """
            [offset:500]
            [00:10.00]Hello
        """.trimIndent()
        val lyrics = LrcParser.parse(content)
        assertEquals(500L, lyrics.offsetMs)
        assertEquals(10000L, lyrics.lines[0].timeMs)
    }

    @Test
    fun parseMetadata() {
        val content = """
            [ti:Song Title]
            [ar:Artist Name]
            [00:05.00]First
        """.trimIndent()
        val lyrics = LrcParser.parse(content)
        assertEquals("Song Title", lyrics.title)
        assertEquals("Artist Name", lyrics.artist)
    }

    @Test
    fun parseStaticLyrics() {
        val content = """
            Just some text
            Without any timestamps
        """.trimIndent()
        val lyrics = LrcParser.parse(content)
        assertFalse(lyrics.isSynchronized)
        assertEquals(2, lyrics.lines.size)
    }

    @Test
    fun parseEmpty() {
        val lyrics = LrcParser.parse("")
        assertTrue(lyrics.lines.isEmpty())
    }

    @Test
    fun parseUnicode() {
        val content = "[00:01.00]Halo dunia 世界 مرحبا"
        val lyrics = LrcParser.parse(content)
        assertEquals("Halo dunia 世界 مرحبا", lyrics.lines[0].text)
    }

    @Test
    fun parseImperfectFile() {
        val content = """
            [00:01]Short ms
            [99:99.999]Weird
            garbage line without tags
            [00:05.5]Another
        """.trimIndent()
        val lyrics = LrcParser.parse(content)
        // Should not crash
        assertTrue(lyrics.lines.isNotEmpty())
    }
}
