package com.joebuildsthings.frost.lyrics

import androidx.compose.runtime.Immutable

@Immutable
data class LyricLine(val timeMs: Long, val text: String)

/** Where lyrics came from: the song's own file or one beside it, or the online database. */
enum class LyricsOrigin { FILE, ONLINE }

/**
 * What Frost found for a song. [synced] holds timed lines when the source had them, [plain]
 * holds untimed lines otherwise. An instrumental has neither.
 */
@Immutable
data class Lyrics(
    val synced: List<LyricLine>,
    val plain: List<String>,
    val instrumental: Boolean,
    val origin: LyricsOrigin = LyricsOrigin.ONLINE
) {
    val isSynced: Boolean get() = synced.isNotEmpty()
    val isEmpty: Boolean get() = synced.isEmpty() && plain.isEmpty() && !instrumental
}

/** Pure LRC handling, unit tested on the JVM. */
object Lrc {

    private val stamp = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val offsetTag = Regex("""\[offset:\s*([+]?\d+|\x2D\d+)\s*]""", RegexOption.IGNORE_CASE)
    private val wordStamp = Regex("""<\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?>""")
    private val metaTag = Regex("""^\[[a-zA-Z]+:.*]$""")

    /**
     * Parses LRC text. Lines may carry several time stamps, word level stamps are dropped and
     * an [offset:] tag shifts every line (positive values make lyrics appear earlier, as in the
     * LRC convention). Lines come back sorted by time. Empty timed lines are kept as blanks so
     * instrumental breaks show as a pause.
     */
    fun parse(text: String): List<LyricLine> {
        if (text.isBlank()) return emptyList()
        val offset = offsetTag.find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val out = ArrayList<LyricLine>()
        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty()) return@forEach
            val stamps = stamp.findAll(line).toList()
            if (stamps.isEmpty()) return@forEach
            // Stamps must lead the line. Anything else is a metadata tag such as [ar:Artist].
            if (stamps.first().range.first != 0) return@forEach
            var end = 0
            for (m in stamps) {
                if (m.range.first != end) break
                end = m.range.last + 1
            }
            val lyric = line.substring(end).replace(wordStamp, "").trim()
            for (m in stamps) {
                if (m.range.first >= end) break
                val ms = toMillis(m.groupValues[1], m.groupValues[2], m.groupValues[3]) - offset
                out.add(LyricLine(ms.coerceAtLeast(0L), lyric))
            }
        }
        if (out.isEmpty() && text.lineSequence().all { it.isBlank() || metaTag.matches(it.trim()) }) {
            return emptyList()
        }
        out.sortBy { it.timeMs }
        return out
    }

    private fun toMillis(min: String, sec: String, frac: String): Long {
        val fracMs = when (frac.length) {
            0 -> 0L
            1 -> frac.toLong() * 100L
            2 -> frac.toLong() * 10L
            else -> frac.take(3).toLong()
        }
        return min.toLong() * 60_000L + sec.toLong() * 1_000L + fracMs
    }

    /** Splits untimed lyrics into lines, keeping single blank lines as verse breaks. */
    fun plainLines(text: String): List<String> {
        val out = ArrayList<String>()
        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty() && (out.isEmpty() || out.last().isEmpty())) return@forEach
            out.add(line)
        }
        while (out.isNotEmpty() && out.last().isEmpty()) out.removeAt(out.lastIndex)
        return out
    }

    /**
     * Index of the line being sung at [positionMs], or -1 before the first line. [leadMs] shows
     * a line slightly early, which reads better than showing it the instant it starts.
     */
    fun activeIndex(lines: List<LyricLine>, positionMs: Long, leadMs: Long = 150L): Int {
        if (lines.isEmpty()) return -1
        val target = positionMs + leadMs
        var lo = 0
        var hi = lines.lastIndex
        var found = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].timeMs <= target) {
                found = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return found
    }
}

/** Cleans tags for a lyrics lookup. Pure, unit tested. */
object LyricsQuery {

    private val bracketNoise = Regex(
        """\s*[(\[][^)\]]*(official|video|audio|lyric|visuali[sz]er|remaster|explicit|clean|hq|hd|mp3|prod\.?)[^)\]]*[)\]]""",
        RegexOption.IGNORE_CASE
    )
    private val featuring = Regex("""\s*[(\[]?\s*\b(feat|ft|featuring)\b\.?\s+[^)\]]*[)\]]?""", RegexOption.IGNORE_CASE)
    private val artistSplit = Regex("""\s*(,|&|;|/|\bx\b|\b(feat|ft|featuring)\b\.?)\s*""", RegexOption.IGNORE_CASE)

    fun title(raw: String): String {
        val cleaned = raw.replace(bracketNoise, "").replace(featuring, "").trim()
        return cleaned.ifEmpty { raw.trim() }
    }

    /**
     * First credited artist. "Wizkid, Tems" and "Burna Boy feat. Ed Sheeran" both give the lead.
     * Lookups try the full artist first, so band names with "&" still match.
     */
    fun leadArtist(raw: String): String {
        val first = raw.split(artistSplit).firstOrNull { it.isNotBlank() }?.trim()
        return first ?: raw.trim()
    }

    fun isUnknownArtist(artist: String): Boolean {
        val a = artist.trim().lowercase()
        return a.isEmpty() || a == "unknown artist" || a == "<unknown>" || a == "unknown"
    }
}
