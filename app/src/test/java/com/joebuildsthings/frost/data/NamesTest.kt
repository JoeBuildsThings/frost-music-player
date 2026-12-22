package com.joebuildsthings.frost.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NamesTest {

    @Test
    fun splitsOnLoneSlashesAndSemicolons() {
        assertEquals(listOf("Sean Paul", "Keyshia Cole"), artistNames("Sean Paul / Keyshia Cole"))
        assertEquals(listOf("Metro Boomin", "A\$AP Rocky", "Roisee"), artistNames("Metro Boomin / A\$AP Rocky / Roisee"))
        assertEquals(listOf("Wizkid", "Tems"), artistNames("Wizkid; Tems"))
        assertEquals(listOf("Wizkid", "Tems"), artistNames("Wizkid;Tems"))
    }

    @Test
    fun keepsNamesThatContainPunctuation() {
        listOf("AC/DC", "Earth, Wind & Fire", "Simon & Garfunkel", "Tyler, The Creator").forEach {
            assertEquals(listOf(it), artistNames(it))
        }
    }

    @Test
    fun dropsBlanksAndRepeats() {
        assertEquals(listOf("Rema"), artistNames(" Rema / rema ;; REMA / "))
        assertEquals(listOf("A", "B"), artistNames("/ A / / B /"))
        assertEquals(emptyList<String>(), artistNames("  "))
    }

    @Test
    fun readsArtistAndTitleFromFileNames() {
        assertEquals(FileNameTags("Alex Warren", "Eternity"), FileName.parse("Alex Warren \u2013 Eternity"))
        assertEquals(FileNameTags("Ayo Maff", "Lazy Baby"), FileName.parse("Ayo Maff - Lazy Baby"))
        assertEquals(FileNameTags("Jay-Z", "Run This Town"), FileName.parse("Jay-Z - Run This Town"))
    }

    @Test
    fun stripsLeadingTrackNumbers() {
        assertEquals(FileNameTags(null, "Song"), FileName.parse("01 - Song"))
        assertEquals(FileNameTags("Artist", "Song"), FileName.parse("01. Artist - Song"))
        assertEquals(FileNameTags("Artist", "Song"), FileName.parse("01 Artist \u2014 Song"))
        assertEquals(FileNameTags("Artist", "Song"), FileName.parse("7) Artist - Song"))
        assertEquals(FileNameTags("50 Cent", "In Da Club"), FileName.parse("50 Cent - In Da Club"))
    }

    @Test
    fun copesWithSeveralSeparators() {
        assertEquals(FileNameTags("Artist", "Song - Live"), FileName.parse("Artist - Song - Live"))
        assertEquals(FileNameTags("Artist", "Song"), FileName.parse("Artist - Album - 03 - Song"))
        assertEquals(FileNameTags("Artist", "Song - 2"), FileName.parse("Artist - Song - 2"))
    }

    @Test
    fun leavesNamesThatSayNothing() {
        listOf("20260314_165205", "2026-03-14 - 165205", "Eternity", "- Eternity", "AUD-20260314-WA0001", "01 - ", "7 Years", "", "2026 - Note")
            .forEach { assertNull(it, FileName.parse(it)) }
    }

    @Test
    fun onlyFillsSongsWithoutAnArtist() {
        val song = Track(1, "Alex Warren \u2013 Eternity", UNKNOWN_ARTIST, "", 0, 0, 1L, "")
        assertEquals("Alex Warren", song.withFileNameTags().artist)
        assertEquals("Eternity", song.withFileNameTags().title)
        val tagged = song.copy(artist = "Someone")
        assertEquals(tagged, tagged.withFileNameTags())
        val numbered = song.copy(title = "01 - Song").withFileNameTags()
        assertEquals(UNKNOWN_ARTIST to "Song", numbered.artist to numbered.title)
    }
}
