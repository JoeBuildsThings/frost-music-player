package com.joebuildsthings.frost.ui.settings

import com.joebuildsthings.frost.data.LibraryBuilder
import com.joebuildsthings.frost.data.Playlist
import com.joebuildsthings.frost.data.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchIndexTest {

    private fun track(id: Long, title: String, artist: String, album: String, genre: String = "") =
        Track(id, title, artist, album, id, 1, 200_000L, "/music", genre = genre)

    private val love = track(1, "Another Love", "Tom Odell", "Long Way Down", "Pop")
    private val ife = track(2, "\u00CCf\u1EB9\u0301 \u1ECCm\u1ECD", "Unknown artist", "Unknown album")
    private val pt = track(3, "Alone, Pt. II", "Alan Walker / Ava Max", "Alone, Pt. II", "Dance")
    private val was = track(4, "As It Was", "Harry Styles", "Harry\u2019s House", "Pop")
    private val clover = track(5, "Clover", "Nobody", "Fields")
    private val tracks = listOf(love, ife, pt, was, clover)

    private val index = LibraryBuilder.build(tracks, emptySet(), 0, 0).let {
        SearchIndex(it.tracks, it.albums, it.artists, listOf(Playlist("p", "Love songs", emptyList())), it.genres)
    }

    private fun songs(query: String) = index.search(query).songs.map { it.id }

    @Test
    fun foldsCaseAccentsAndLettersWithoutMarks() {
        assertEquals("ife omo", fold("\u00CCf\u1EB9\u0301 \u1ECCm\u1ECD"))
        assertEquals("beyonce", fold("BEYONC\u00C9"))
        assertEquals("dan kasa", fold("\u0110an \u0198asa"))
        assertEquals("strasse", fold("Stra\u00DFe"))
        assertEquals("dont", fold("Don\u2019t"))
    }

    @Test
    fun plainLettersFindAccentedTitlesAndTheOtherWayRound() {
        assertEquals(listOf(2L), songs("ife"))
        assertEquals(listOf(2L), songs("\u1ECDm\u1ECD \u00ECf\u1EB9\u0301"))
        assertEquals(listOf(3L), songs("al\u00F3ne"))
    }

    @Test
    fun wordsMatchInAnyOrderAcrossTitleArtistAndAlbum() {
        assertEquals(listOf(1L), songs("odell love"))
        assertEquals(listOf(1L), songs("down tom another"))
        assertEquals(listOf(4L), songs("harrys was"))
        assertEquals(emptyList<Long>(), songs("odell harry"))
    }

    @Test
    fun punctuationInTheQueryDoesNotMatter() {
        assertEquals(listOf(3L), songs("alone pt ii"))
        assertEquals(listOf(3L), songs("alone, (pt.) ii!"))
    }

    @Test
    fun wholeWordsComeBeforeTheMiddleOfOthers() {
        assertEquals(listOf(1L, 5L), songs("love"))
        // A title that starts with the word beats an artist that does.
        assertEquals(3L, songs("al").first())
    }

    @Test
    fun findsEveryKindOfThing() {
        assertEquals(listOf("Love songs"), index.search("love").playlists.map { it.name })
        assertEquals(listOf("Dance"), index.search("dan").genres.map { it.name })
        assertEquals(listOf("Harry Styles"), index.search("harry").artists.map { it.name })
        assertEquals(1, index.search("harry").albums.size)
    }

    @Test
    fun nothingTypedFindsNothing() {
        assertEquals(0, index.search("").total)
        assertEquals(0, index.search("   ").total)
        assertEquals(0, index.search("'").total)
        assertEquals(0, index.search("\u2603").total)
    }

    @Test
    fun missingTagsAreOnlyFoundAsUnknown() {
        assertEquals(emptyList<Long>(), songs("album"))
        assertEquals(listOf(2L), songs("unknown"))
    }

    @Test
    fun twoLettersInsideANameFindNoGroups() {
        assertEquals(listOf("Alan Walker / Ava Max"), index.search("al").artists.map { it.name })
        assertEquals(emptyList<String>(), index.search("ow").albums.map { it.name })
        assertEquals(listOf("Tom Odell"), index.search("del").artists.map { it.name })
    }

    @Test
    fun hiddenSongsAreCountedOnlyWhenNothingElseIsFound() {
        val part = SearchIndex(listOf(love), emptyList(), emptyList(), emptyList(), emptyList(), hidden = listOf(clover, was))
        assertEquals(0, part.search("love").hidden)
        assertEquals(1, part.search("harry").hidden)
        assertEquals(0, part.search("harry").total)
    }

    private fun marked(text: String, query: String) = matchRanges(text, queryWords(query)).map { text.substring(it) }

    @Test
    fun marksWhatMatchedInTheTextAsShown() {
        assertEquals(listOf("\u00CCf\u1EB9\u0301"), marked("\u00CCf\u1EB9\u0301 \u1ECCm\u1ECD", "ife"))
        assertEquals(listOf("Alone", "II"), marked("Alone, Pt. II", "ii alone"))
        assertEquals(listOf("Don't"), marked("Don't Stop", "dont"))
        assertEquals(listOf("\u00DF"), marked("Stra\u00DFe", "ss"))
    }

    @Test
    fun marksTheStartOfAWordBeforeTheMiddleOfOne() {
        assertEquals(listOf(7..10), matchRanges("Clover Love", listOf("love")))
        assertEquals(listOf(1..4), matchRanges("Clover", listOf("love")))
        assertEquals(emptyList<IntRange>(), matchRanges("Atlantis", listOf("love")))
    }

    @Test
    fun overlappingWordsMarkOnePart() {
        assertEquals(listOf(0..4), matchRanges("Alone", listOf("alo", "alone")))
    }

    @Test
    fun staysQuickForAFullPhone() {
        val many = List(5000) { track(it + 10L, "\u00CCf\u1EB9\u0301 song number $it", "Artist ${it % 300}", "Album ${it % 700}") }
        val big = SearchIndex(many, emptyList(), emptyList(), emptyList(), emptyList())
        val start = System.nanoTime()
        assertEquals(1, big.search("number 4321").songs.size)
        assertTrue((System.nanoTime() - start) / 1_000_000 < 500)
    }
}
