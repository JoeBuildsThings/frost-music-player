package com.joebuildsthings.frost.ui.pages

import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.ui.library.Tab
import com.joebuildsthings.frost.ui.library.TabSaver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeListsTest {

    private fun song(id: Long, album: Long = id) =
        Track(id, "Song $id", "Artist", "Album", album, 1, 1000L, "/music", addedAt = id)

    private val library = (1L..8L).map { song(it) }

    private fun ids(tracks: List<Track>) = tracks.map { it.id }

    @Test
    fun recentKeepsItsOrderWithoutThePlayingSongOrSongsThatAreGone() {
        val lists = homeLists(library, listOf(3, 99, 5, 3, 1), emptyMap(), playing = 5)
        assertEquals(listOf(3L, 1L), ids(lists.recent))
    }

    @Test
    fun mostPlayedWaitsUntilItCanFillItsBlock() {
        val four = mapOf(1L to 2, 2L to 9, 3L to 1, 4L to 4, 99L to 50, 5L to 0)
        assertTrue(homeLists(library, emptyList(), four, null).most.isEmpty())
        assertEquals(listOf(2L, 4L, 6L, 1L, 3L), ids(homeLists(library, emptyList(), four + (6L to 3), null).most))
    }

    @Test
    fun addedIsNewestFirst() {
        assertEquals(listOf(8L, 7L, 6L), ids(homeLists(library, emptyList(), emptyMap(), null).added.take(3)))
    }

    @Test
    fun theFirstShelfShowsEachAlbumOnceAndTheFullestFirst() {
        val songs = listOf(song(1, 10), song(2, 20), song(3, 20), song(4, 0), song(5, 0))
        assertEquals(listOf(2L, 1L), ids(firstCovers(songs)))
        assertTrue(firstCovers(listOf(song(4, 0))).isEmpty())
    }

    @Test
    fun aTabThatNoLongerExistsLeadsHome() {
        assertEquals(Tab.HOME, TabSaver.restore("ARTISTS"))
        assertEquals(Tab.ALBUMS, TabSaver.restore("ALBUMS"))
    }
}
