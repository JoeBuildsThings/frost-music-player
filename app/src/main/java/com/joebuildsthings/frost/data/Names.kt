package com.joebuildsthings.frost.data

const val UNKNOWN_ARTIST = "Unknown artist"
const val UNKNOWN_ALBUM = "Unknown album"
const val VARIOUS_ARTISTS = "Various artists"

/** A slash only separates when it stands alone, so AC/DC stays one name. */
private val artistSeparator = Regex("""(?<=\s|^)/(?=\s|$)|;""")

/** Names that differ only by case are the same artist or genre. */
internal fun nameKey(name: String): String = name.trim().lowercase()

/**
 * The artists a tag credits: "Metro Boomin / Roisee" gives both. Commas and ampersands never
 * split, because they are part of too many real names.
 */
fun artistNames(raw: String): List<String> =
    raw.split(artistSeparator).map { it.trim() }.filter { it.isNotEmpty() }.distinctBy(::nameKey)

/** What a file name says about a song. A null [artist] means the name only held a title. */
internal data class FileNameTags(val artist: String?, val title: String)

/**
 * Reads artist and title from names such as "Alex Warren \u2013 Eternity" or "01. Artist - Song",
 * for songs that carry no artist tag. Pure, unit tested.
 */
internal object FileName {
    private val separator = Regex("""\s+[\u2010-\u2015\u2212-]\s+""")

    /** "01 - ", "7. " or "03) ". A bare number needs its leading zero, or 50 Cent would lose his. */
    private val trackNumber = Regex("""^(?:(?:\d{1,2}|0\d{2})(?:\s*[.)]\s+|\s+[\u2010-\u2015\u2212-]\s+)|0\d{1,2}\s+)""")
    private val number = Regex("""\d{1,3}""")

    /** Null when the name says nothing beyond itself, for example "20260314_165205". */
    fun parse(name: String): FileNameTags? {
        val trimmed = name.trim()
        val rest = trimmed.replaceFirst(trackNumber, "").trim()
        if (rest.none { it.isLetter() }) return null
        val cut = separator.find(rest)
        if (cut == null || cut.range.first == 0) {
            return if (rest == trimmed) null else FileNameTags(null, rest)
        }
        val artist = rest.substring(0, cut.range.first).trim()
        var title = rest.substring(cut.range.last + 1).trim()
        // "Artist - Album - 03 - Song": what follows the track number is the title.
        val parts = title.split(separator)
        val numbered = parts.indexOfLast { number.matches(it) }
        if (numbered in 0 until parts.lastIndex) title = parts.drop(numbered + 1).joinToString(" - ")
        if (artist.none { it.isLetter() } || title.isEmpty()) return null
        return FileNameTags(artist, title)
    }
}

/** Fills in a missing artist from the title. A song that names its artist is never touched. */
internal fun Track.withFileNameTags(): Track {
    if (artist != UNKNOWN_ARTIST) return this
    val found = FileName.parse(title) ?: return this
    return copy(title = found.title, artist = found.artist ?: artist)
}
