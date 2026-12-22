package com.joebuildsthings.frost.ui

import com.joebuildsthings.frost.data.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectionTest {

    private fun track(id: Long, title: String = "Song $id") = Track(id, title, "Artist", "Album", 0L, 0, 1000L, "")
    private fun ids(list: List<Track>) = list.map { it.id }

    private val library = (1L..6L).map { track(it) }
    private val page = listOf(5L, 3L, 1L, 4L).map { track(it) }

    @Test
    fun pickedSongsComeInPageOrder() {
        assertEquals(listOf(5L, 1L, 4L), ids(pickedInOrder(setOf(1L, 4L, 5L), page, library)))
    }

    @Test
    fun songsGoneFromTheLibraryAreIgnored() {
        assertEquals(listOf(3L), ids(pickedInOrder(setOf(3L, 5L, 99L), page, library.filter { it.id != 5L })))
        assertEquals(emptyList<Long>(), ids(pickedInOrder(setOf(99L), page, library)))
    }

    @Test
    fun songsThePageNoLongerListsComeLast() {
        assertEquals(listOf(4L, 2L, 6L), ids(pickedInOrder(setOf(6L, 2L, 4L), page, library)))
        assertEquals(listOf(2L, 6L), ids(pickedInOrder(setOf(6L, 2L), emptyList(), library)))
    }

    @Test
    fun freshSongInfoWinsOverThePage() {
        val renamed = library.map { if (it.id == 3L) it.copy(title = "New") else it }
        assertEquals("New", pickedInOrder(setOf(3L), page, renamed).single().title)
    }

    @Test
    fun aLeavingPageDoesNotTakeTheNextOnesSongs() {
        val selection = Selection()
        val first = Any()
        val second = Any()
        selection.show(first, page)
        selection.show(second, library)
        selection.hide(first)
        assertEquals(library, selection.page)
        selection.hide(second)
        assertEquals(emptyList<Track>(), selection.page)
    }

    @Test
    fun clearingForgetsThePlaylistButKeepsThePage() {
        val selection = Selection()
        selection.show(this, page)
        selection.start(3L, "gym")
        selection.toggle(4L)
        assertEquals(setOf(3L, 4L), selection.ids)
        selection.clear()
        assertFalse(selection.active)
        assertEquals(null, selection.playlistId)
        selection.selectAll(selection.page)
        assertTrue(selection.active)
        assertEquals(4, selection.ids.size)
    }

    @Test
    fun severalArtistsLeadToTheirOwnPages() {
        val known = setOf("Sean Paul", "Keyshia Cole", "AC/DC")
        assertEquals(listOf("Sean Paul", "Keyshia Cole"), artistTargets("Sean Paul / Keyshia Cole", known))
        assertEquals(listOf("Sean Paul"), artistTargets("Sean Paul / Nobody", known))
        assertEquals(listOf("AC/DC"), artistTargets("AC/DC", known))
    }

    @Test
    fun aJointNameIsUsedWhileItHasItsOwnPage() {
        assertEquals(listOf("A / B"), artistTargets("A / B", setOf("A / B")))
        assertEquals(emptyList<String>(), artistTargets("Unknown artist", setOf("Unknown artist")))
        assertEquals(emptyList<String>(), artistTargets("", emptySet()))
    }

    @Test
    fun timeLeftRoundsUp() {
        assertEquals("15 minutes", timeLeftLabel(15 * 60_000L))
        assertEquals("15 minutes", timeLeftLabel(14 * 60_000L + 1L))
        assertEquals("1 minute", timeLeftLabel(60_000L))
        assertEquals("less than a minute", timeLeftLabel(59_000L))
        assertEquals("less than a minute", timeLeftLabel(-5L))
    }
}
