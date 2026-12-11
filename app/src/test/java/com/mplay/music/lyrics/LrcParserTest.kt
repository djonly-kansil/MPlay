package com.mplay.music.lyrics
import org.junit.Assert.assertEquals
import org.junit.Test
class LrcParserTest {
    @Test fun parsesTimestampAndText() {
        val lines = LrcParser.parse("[00:12.50]First\n[00:16.20]Second")
        assertEquals(2, lines.size)
        assertEquals(12_500L, lines[0].timeMs)
        assertEquals("First", lines[0].text)
    }
    @Test fun parsesMultipleTimestamps() {
        val lines = LrcParser.parse("[00:01.00][00:02.00]Hello")
        assertEquals(2, lines.size)
        assertEquals(1_000L, lines[0].timeMs)
        assertEquals(2_000L, lines[1].timeMs)
    }
    @Test fun appliesOffset() {
        val lines = LrcParser.parse("[00:01.00]A\n[00:02.00]B", -1_500L)
        assertEquals(0L, lines[0].timeMs)
        assertEquals(500L, lines[1].timeMs)
    }
}
