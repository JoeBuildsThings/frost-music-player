package com.joebuildsthings.frost.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcTest {

    @Test
    fun parsesTimedLinesInOrder() {
        val lines = Lrc.parse(
            """
            [ar:Burna Boy]
            [ti:Last Last]
            [00:12.50]I don't know
            [00:05.00]First line
            [01:02.3]Third
            """.trimIndent()
        )
        assertEquals(listOf(5_000L, 12_500L, 62_300L), lines.map { it.timeMs })
        assertEquals("First line", lines.first().text)
    }

    @Test
    fun expandsRepeatedStampsAndDropsWordStamps() {
        val lines = Lrc.parse("[00:10.00][00:40.00]<00:10.00>Hey <00:10.50>now")
        assertEquals(listOf(10_000L, 40_000L), lines.map { it.timeMs })
        assertTrue(lines.all { it.text == "Hey now" })
    }

    @Test
    fun appliesOffsetAndKeepsBlankBreaks() {
        val lines = Lrc.parse("[offset:+500]\n[00:02.00]\n[00:03.00]Go")
        assertEquals(listOf(1_500L, 2_500L), lines.map { it.timeMs })
        assertEquals("", lines.first().text)
    }

    @Test
    fun plainTextIsNotTimed() {
        assertTrue(Lrc.parse("Just words\nNo stamps").isEmpty())
    }

    @Test
    fun findsTheActiveLine() {
        val lines = listOf(LyricLine(1_000, "a"), LyricLine(5_000, "b"), LyricLine(9_000, "c"))
        assertEquals(-1, Lrc.activeIndex(lines, 0L))
        assertEquals(0, Lrc.activeIndex(lines, 1_000L))
        assertEquals(0, Lrc.activeIndex(lines, 4_000L))
        // Shown slightly early.
        assertEquals(1, Lrc.activeIndex(lines, 4_900L))
        assertEquals(2, Lrc.activeIndex(lines, 60_000L))
    }

    @Test
    fun plainLinesCollapseBlankRuns() {
        assertEquals(listOf("a", "", "b"), Lrc.plainLines("\n\na\n\n\n b \n\n"))
    }

    @Test
    fun cleansTitlesAndArtistsForLookup() {
        assertEquals("Essence", LyricsQuery.title("Essence (feat. Tems) [Official Video]"))
        assertEquals("Love Nwantiti", LyricsQuery.title("Love Nwantiti (Remastered 2021)"))
        assertEquals("Wizkid", LyricsQuery.leadArtist("Wizkid, Tems"))
        assertEquals("Burna Boy", LyricsQuery.leadArtist("Burna Boy feat. Ed Sheeran"))
        assertTrue(LyricsQuery.isUnknownArtist("Unknown artist"))
    }
}
