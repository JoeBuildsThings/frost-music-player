package com.joebuildsthings.frost.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesTest {

    private fun text(raw: String) = plainNotes(raw).joinToString("\n") { it.text }

    @Test
    fun markdownBecomesPlainText() {
        val raw = "## New\r\n\r\n- **Bold** search\r\n* `Faster` start\r\n\r\n---\r\n\r\n\r\n**Full Changelog**: https://github.com/a/b/compare/1"
        assertEquals(
            listOf(
                NoteLine(NoteKind.HEADING, "New"),
                NoteLine(NoteKind.BULLET, "Bold search"),
                NoteLine(NoteKind.BULLET, "Faster start")
            ),
            plainNotes(raw)
        )
    }

    @Test
    fun linksKeepTheirWordsAndLoseTheirTarget() {
        assertEquals("See the guide.", text("See [the guide](https://evil.example/x)."))
        assertEquals("", text("![shot](https://evil.example/x.png)"))
    }

    @Test
    fun htmlAndHiddenCharactersAreRemoved() {
        assertEquals("Hello", text("<!-- hidden\nnote --><b>Hel</b>\u202E\u0007lo"))
        assertEquals("a < b and c > d", text("a < b and c > d"))
    }

    @Test
    fun lengthIsBounded() {
        assertTrue(text("word ".repeat(100_000)).length <= 4_001)
        assertTrue(text("x".repeat(100_000)).length <= 4_001)
    }
}
