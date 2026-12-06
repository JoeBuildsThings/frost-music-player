package com.joebuildsthings.frost.playback

import com.joebuildsthings.frost.data.LibraryBuilder
import com.joebuildsthings.frost.data.Playlist
import com.joebuildsthings.frost.data.SortMode
import com.joebuildsthings.frost.data.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryTreeTest {

    private fun track(id: Long, title: String, artist: String, album: String, albumId: Long, no: Int) =
        Track(id, title, artist, album, albumId, no, 200_000L, "/m")

    private val data = run {
        val raw = listOf(
            track(1, "Ye", "Burna Boy", "Outside", 10, 2),
            track(2, "Ballon", "Burna Boy", "Outside", 10, 1),
            track(3, "Peru", "Fireboy", "Playboy", 20, 1)
        )
        TreeData(
            LibraryBuilder.build(raw, emptySet(), 0, SortMode.TITLE),
            favorites = setOf(3L),
            recent = listOf(3L, 1L),
            playlists = listOf(Playlist("p1", "Gym", listOf(3L, 2L)))
        )
    }

    @Test
    fun rootHasFourTabs() {
        assertEquals(
            listOf("songs", "albums", "artists", "playlists"),
            LibraryTree.children(LibraryTree.ROOT, data)!!.map { it.id }
        )
    }

    @Test
    fun albumSongsKeepTrackOrderAndCarryTheirContainer() {
        val songs = LibraryTree.children("album/10", data)!!
        assertEquals(listOf("album/10|2", "album/10|1"), songs.map { it.id })
        assertTrue(songs.all { it.playable })
    }

    @Test
    fun playlistsListFavoritesRecentAndUserPlaylists() {
        val ids = LibraryTree.children(LibraryTree.PLAYLISTS, data)!!.map { it.id }
        assertEquals(listOf("favorites", "recent", "playlist/p1"), ids)
        assertEquals(listOf(3L, 2L), LibraryTree.tracksOf("playlist/p1", data)!!.map { it.id })
        assertEquals(listOf(3L, 1L), LibraryTree.tracksOf("recent", data)!!.map { it.id })
    }

    @Test
    fun parsesIds() {
        assertEquals(345L, LibraryTree.trackIdOf("album/12|345"))
        assertEquals(345L, LibraryTree.trackIdOf("345"))
        assertNull(LibraryTree.trackIdOf("albums"))
        assertEquals("artist/A|B", LibraryTree.containerOf("artist/A|B|7"))
        assertNull(LibraryTree.containerOf("7"))
    }

    @Test
    fun unknownContainersReturnNull() {
        assertNull(LibraryTree.children("nope", data))
    }

    @Test
    fun searchesTitlesArtistsAndAlbums() {
        assertEquals(listOf(3L), LibraryTree.search("fire", data).map { it.track?.id })
        assertEquals(2, LibraryTree.search("outside", data).size)
    }
}
