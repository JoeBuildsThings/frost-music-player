package com.joebuildsthings.frost.ui.settings

import com.joebuildsthings.frost.data.AlbumItem
import com.joebuildsthings.frost.data.ArtistItem
import com.joebuildsthings.frost.data.GenreItem
import com.joebuildsthings.frost.data.Playlist
import com.joebuildsthings.frost.data.Track
import java.text.Normalizer

/** Dropped rather than kept, so "dont" finds "Don't" however the file spells it. */
private const val APOSTROPHES = "'`\u00B4\u2018\u2019\u02BC\u02BB"

/** Letters that carry no separate accent mark, so taking marks off leaves them unchanged. */
private val PlainLetters = mapOf(
    '\u0253' to "b", '\u0257' to "d", '\u0199' to "k", '\u01B4' to "y", '\u014B' to "n",
    '\u025B' to "e", '\u0254' to "o", '\u00F8' to "o", '\u0142' to "l", '\u0111' to "d",
    '\u00F0' to "d", '\u00FE' to "th", '\u00DF' to "ss", '\u00E6' to "ae", '\u0153' to "oe",
    '\u0131' to "i", '\u03C2' to "\u03C3"
)

/** What a missing tag shows as. Only "unknown" finds these, or "al" would list every untagged song. */
private val Placeholders = setOf("Unknown artist", "Unknown album")

private fun foldName(name: String): String = if (name in Placeholders) "unknown" else fold(name)

private fun isMark(c: Char): Boolean = when (Character.getType(c).toByte()) {
    Character.NON_SPACING_MARK, Character.ENCLOSING_MARK, Character.FORMAT -> true
    else -> false
}

private fun decompose(text: String): String =
    if (text.all { it.code < 128 }) text else Normalizer.normalize(text, Normalizer.Form.NFD)

private fun StringBuilder.appendFolded(c: Char) {
    if (c in APOSTROPHES) return
    val low = c.lowercaseChar()
    when {
        c.code < 128 -> append(low)
        !isMark(c) -> append(PlainLetters[low] ?: low)
    }
}

/** Lower case without accents or apostrophes: what is compared, never what is shown. */
internal fun fold(text: String): String {
    val plain = decompose(text)
    return buildString(plain.length) { plain.forEach { appendFolded(it) } }
}

/** The folded words of a query. A query of symbols only is taken as it stands. */
internal fun queryWords(query: String): List<String> {
    val folded = fold(query)
    return folded.split { !it.isLetterOrDigit() }.ifEmpty { folded.split { it.isWhitespace() } }.distinct()
}

private inline fun String.split(isGap: (Char) -> Boolean): List<String> {
    val words = ArrayList<String>()
    var start = -1
    forEachIndexed { i, c ->
        if (isGap(c)) {
            if (start >= 0) words.add(substring(start, i))
            start = -1
        } else if (start < 0) {
            start = i
        }
    }
    if (start >= 0) words.add(substring(start))
    return words
}

/** Where [word] starts a word in folded [text], or else its first place inside one, or -1. */
private fun bestPlace(text: String, word: String): Int {
    val first = text.indexOf(word)
    var at = first
    while (at > 0 && text[at - 1].isLetterOrDigit()) at = text.indexOf(word, at + 1)
    return if (at >= 0) at else first
}

private fun startsWord(text: String, at: Int): Boolean = at == 0 || !text[at - 1].isLetterOrDigit()

/** The parts of [text], as it is shown, that [words] matched. In order and never overlapping. */
internal fun matchRanges(text: String, words: List<String>): List<IntRange> {
    val folded = StringBuilder(text.length)
    val from = ArrayList<Int>(text.length)
    text.forEachIndexed { i, c ->
        decompose(c.toString()).forEach { folded.appendFolded(it) }
        while (from.size < folded.length) from.add(i)
    }
    val plain = folded.toString()
    val hit = BooleanArray(text.length)
    words.forEach { word ->
        val at = bestPlace(plain, word)
        if (at < 0) return@forEach
        var end = from[at + word.length - 1]
        // Marks written after their letter belong to it, or the emphasis would split a glyph.
        while (end < text.lastIndex && isMark(text[end + 1])) end++
        for (i in from[at]..end) hit[i] = true
    }
    val ranges = ArrayList<IntRange>()
    var start = -1
    for (i in 0..text.length) {
        val on = i < text.length && hit[i]
        if (on && start < 0) start = i
        if (!on && start >= 0) {
            ranges.add(start until i)
            start = -1
        }
    }
    return ranges
}

internal class SearchResults(
    val query: String,
    val words: List<String>,
    val artists: List<ArtistItem>,
    val albums: List<AlbumItem>,
    val playlists: List<Playlist>,
    val genres: List<GenreItem>,
    val songs: List<Track>,
    /** Songs that match but sit in a hidden folder. Only counted when nothing else was found. */
    val hidden: Int = 0
) {
    val total: Int get() = artists.size + albums.size + playlists.size + genres.size + songs.size
}

/**
 * The library with its text already folded, so a key press only compares strings. Build it and
 * search it off the main thread.
 */
internal class SearchIndex(
    tracks: List<Track>,
    albums: List<AlbumItem>,
    artists: List<ArtistItem>,
    playlists: List<Playlist>,
    genres: List<GenreItem>,
    hidden: List<Track> = emptyList()
) {
    /** [fields] run from the most telling to the least: a title counts for more than an album. */
    private class Entry<T>(val item: T, val fields: List<String>)

    private val songs = tracks.map(::songEntry)
    private val hidden = hidden.map(::songEntry)
    private val albums = albums.map { Entry(it, listOf(foldName(it.name), foldName(it.artist))) }
    private val artists = artists.map { Entry(it, listOf(foldName(it.name))) }
    private val playlists = playlists.map { Entry(it, listOf(fold(it.name))) }
    private val genres = genres.map { Entry(it, listOf(fold(it.name))) }

    private fun songEntry(t: Track) = Entry(t, listOf(fold(t.title), foldName(t.artist), foldName(t.album)))

    /** Every word must be somewhere in the entry, in any order and in any field. */
    fun search(query: String): SearchResults {
        val words = queryWords(query)
        val found = SearchResults(
            query.trim(), words,
            find(artists, words, true), find(albums, words, true),
            find(playlists, words, true), find(genres, words, true),
            find(songs, words)
        )
        if (found.total > 0) return found
        return SearchResults(
            found.query, words, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
            find(hidden, words).size
        )
    }

    /** [strict] keeps a letter or two in the middle of a name from pushing the songs down. */
    private fun <T> find(entries: List<Entry<T>>, words: List<String>, strict: Boolean = false): List<T> {
        if (words.isEmpty()) return emptyList()
        return entries
            .mapNotNull { e -> score(e.fields, words, strict)?.let { it to e.item } }
            .sortedBy { it.first }
            .map { it.second }
    }

    /** Lower is better, null when a word is missing. */
    private fun score(fields: List<String>, words: List<String>, strict: Boolean): Int? {
        var sum = if (fields[0].startsWith(words[0])) 0 else 1
        for (word in words) {
            var best = Int.MAX_VALUE
            // Two letters are a whole word in Chinese or Japanese, which put no gaps between words.
            val short = strict && word.length < 3 && word.all { it.code < 128 }
            fields.forEachIndexed { rank, field ->
                val at = bestPlace(field, word)
                val starts = at >= 0 && startsWord(field, at)
                if (starts || (at >= 0 && !short)) best = minOf(best, rank * 2 + if (starts) 0 else 1)
            }
            if (best == Int.MAX_VALUE) return null
            sum += best
        }
        return sum
    }
}
