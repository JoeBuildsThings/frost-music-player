package com.joebuildsthings.frost.ui

import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.ui.library.collageOf
import com.joebuildsthings.frost.ui.library.filed
import com.joebuildsthings.frost.ui.library.lengthOf
import com.joebuildsthings.frost.ui.library.letterOf
import com.joebuildsthings.frost.ui.library.placeOf
import com.joebuildsthings.frost.ui.library.sharedNamePlaces
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class LibraryTextTest {

    private fun song(id: Long, album: Long = 0L, ms: Long = 60_000L) =
        Track(id, "Song $id", "Artist", "Album", album, 0, ms, "/music")

    @Test
    fun `letters look past accents and dots`() {
        assertEquals("E", letterOf("Ẹ̀mí mi"))
        assertEquals("S", letterOf("ṣé o ti gbọ́"))
        assertEquals("O", letterOf("Ọ̀nà"))
        assertEquals("U", letterOf("Ụwa"))
        assertEquals("N", letterOf("Ṅkem"))
        assertEquals("I", letterOf("Ị̀hụ̀nanya"))
        assertEquals("B", letterOf("Ɓauna"))
        assertEquals("A", letterOf(" angels"))
    }

    @Test
    fun `digits and signs share one label, other scripts keep theirs`() {
        assertEquals("#", letterOf("7 Years"))
        assertEquals("#", letterOf("(When You Gonna)"))
        assertEquals("#", letterOf(""))
        assertEquals("Ж", letterOf("жизнь"))
    }

    @Test
    fun `accented names are filed with their plain letter`() {
        val names = listOf("Omo", "One", "Zombie", "Ọ̀nà", "Ṣé")
        assertEquals(listOf("Omo", "Ọ̀nà", "One", "Ṣé", "Zombie"), filed(names) { it })
    }

    @Test
    fun `plain names are left exactly as they came`() {
        val names = listOf("Zombie", "Angels")
        assertSame(names, filed(names) { it })
    }

    @Test
    fun `places read as words`() {
        assertEquals("phone storage", placeOf("/storage/emulated/0/Telegram"))
        assertEquals("Music", placeOf("/storage/emulated/0/Music/Drake"))
        assertEquals("Download", placeOf("/storage/emulated/0/Android/media/Download/audio"))
        assertEquals("SD card", placeOf("/storage/1A2B-3C4D/Music"))
        assertEquals("Music on SD card", placeOf("/storage/1A2B-3C4D/Music/Drake"))
        assertEquals("phone storage", placeOf("/storage/emulated/0"))
    }

    @Test
    fun `only folders that share a name are explained`() {
        val places = sharedNamePlaces(
            listOf("/storage/emulated/0/audio", "/storage/emulated/0/Download/audio", "/storage/emulated/0/Music")
        )
        assertEquals(
            mapOf("/storage/emulated/0/audio" to "phone storage", "/storage/emulated/0/Download/audio" to "Download"),
            places
        )
    }

    @Test
    fun `a collage needs four different covers`() {
        assertEquals(emptyList<Long>(), collageOf(listOf(song(1), song(2))))
        assertEquals(listOf(5L), collageOf(listOf(song(1), song(2, 5), song(3, 5), song(4, 6), song(5, 7))))
        assertEquals(listOf(5L, 6L, 7L, 8L), collageOf((5L..9L).flatMap { listOf(song(it, it), song(it + 50, it)) }))
    }

    @Test
    fun `lengths are rounded to minutes`() {
        assertEquals("1 min", lengthOf(listOf(song(1, ms = 4_000L))))
        assertEquals("5 min", lengthOf(listOf(song(1, ms = 145_000L), song(2, ms = 156_000L))))
        assertEquals("1 hr", lengthOf(listOf(song(1, ms = 3_600_000L))))
        assertEquals("1 hr 5 min", lengthOf(listOf(song(1, ms = 3_900_000L))))
    }

    @Test
    fun `open pages survive being written down`() {
        val pages = listOf(
            Overlay.Detail(DetailSource.Album(12L)),
            Overlay.Detail(DetailSource.Artist("AC/DC: Live")),
            Overlay.Detail(DetailSource.Genre("Hip hop")),
            Overlay.Detail(DetailSource.Folder("/storage/emulated/0/a:b")),
            Overlay.Detail(DetailSource.Playlist("abc")),
            Overlay.Detail(DetailSource.Favorites),
            Overlay.Detail(DetailSource.Recent),
            Overlay.Detail(DetailSource.MostPlayed),
            Overlay.Detail(DetailSource.Added),
            Overlay.Search, Overlay.Settings, Overlay.Equalizer, Overlay.NowPlaying
        )
        assertEquals(pages, pages.map { pageOf(keyOf(it)) })
        assertEquals(null, pageOf("nonsense"))
    }
}
