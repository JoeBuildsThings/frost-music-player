package com.joebuildsthings.frost.lyrics

import androidx.annotation.OptIn
import androidx.media3.common.Metadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.id3.BinaryFrame
import androidx.media3.extractor.metadata.id3.InternalFrame
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset

/**
 * Reads lyrics out of the tags Media3 finds in a song. Media3 hands over ID3 lyrics frames as raw
 * bytes, and those bytes come from any file on the phone, so every offset is checked and every
 * size is capped. Pure, unit tested.
 */
@OptIn(UnstableApi::class)
internal object EmbeddedLyrics {
    /** Far beyond any real song. Longer text is cut, not refused. */
    const val MAX_BYTES = 512 * 1024
    private const val MAX_LINES = 5_000
    private const val MAX_TIME_MS = 24L * 60 * 60 * 1000
    private const val SYLT_HEADER = 6
    private const val SYLT_MILLISECONDS = 2

    private const val UTF16_BOM = 1
    private const val UTF16_BE = 2
    private const val UTF8 = 3

    private val lyricKeys = setOf("LYRICS", "UNSYNCEDLYRICS", "UNSYNCED LYRICS", "SYNCEDLYRICS", "SYNCED LYRICS")
    private val fileTag = Regex("""^\[(ar|al|ti|au|by|re|ve|la|id|tool|length|offset|#)\s*:.*]$""", RegexOption.IGNORE_CASE)

    /** Timed lyrics win over plain ones, whichever tag they sit in. */
    fun fromTags(entries: List<Metadata.Entry>): Lyrics? {
        val found = entries.mapNotNull { entry ->
            when (entry) {
                is BinaryFrame -> when (entry.id) {
                    "USLT", "ULT" -> plainFrame(entry.data)?.let(::fromText)
                    "SYLT", "SLT" -> timedFrame(entry.data).ifEmpty { null }?.let { Lyrics(it, emptyList(), false) }
                    else -> null
                }
                // Media3 reports the MP4 lyrics atom under the ID3 name.
                is TextInformationFrame -> when {
                    entry.id == "USLT" -> fromText(entry.values.joinToString("\n"))
                    entry.id == "TXXX" && isLyricsKey(entry.description) -> fromText(entry.values.joinToString("\n"))
                    else -> null
                }
                is VorbisComment -> if (isLyricsKey(entry.key)) fromText(entry.value) else null
                is InternalFrame -> if (isLyricsKey(entry.description)) fromText(entry.text) else null
                else -> null
            }
        }
        val best = found.firstOrNull { it.isSynced } ?: found.firstOrNull()
        return best?.copy(origin = LyricsOrigin.FILE)
    }

    private fun isLyricsKey(key: String?) = key != null && key.trim().uppercase() in lyricKeys

    /** Text may itself be LRC. Null when nothing readable is left. */
    fun fromText(raw: String): Lyrics? {
        val text = raw.take(MAX_BYTES).replace("\u0000", "").removePrefix("\uFEFF")
        val timed = Lrc.parse(text).filter { it.timeMs <= MAX_TIME_MS }.take(MAX_LINES)
        if (timed.any { it.text.isNotEmpty() }) {
            // Some taggers stamp every line with zero. Following the song would be a lie then.
            val plain = timed.size > 1 && timed.all { it.timeMs == timed.first().timeMs }
            return if (plain) Lyrics(emptyList(), timed.map { it.text }, false) else Lyrics(timed, emptyList(), false)
        }
        val lines = Lrc.plainLines(text.lineSequence().filterNot { fileTag.matches(it.trim()) }.joinToString("\n"))
        return if (lines.isEmpty()) null else Lyrics(emptyList(), lines.take(MAX_LINES), false)
    }

    /** USLT: encoding, three letters of language, a description, then the text. */
    fun plainFrame(data: ByteArray): String? {
        if (data.size <= 4) return null
        val encoding = data[0].toInt()
        val description = terminator(data, 4, encoding)
        val start = description + terminatorSize(encoding)
        if (start >= data.size) return null
        return decode(data, start, data.size, encoding)
    }

    /**
     * SYLT: a header, a description, then text and time stamp pairs. Karaoke files stamp every
     * syllable and mark a new line with a line break, those are joined back into lines.
     */
    fun timedFrame(data: ByteArray): List<LyricLine> {
        if (data.size <= SYLT_HEADER || data[4].toInt() != SYLT_MILLISECONDS) return emptyList()
        val encoding = data[0].toInt()
        val gap = terminatorSize(encoding)
        val limit = minOf(data.size, MAX_BYTES)
        val pieces = ArrayList<LyricLine>()
        var at = terminator(data, SYLT_HEADER, encoding) + gap
        while (at < limit) {
            val end = terminator(data, at, encoding)
            val stamp = end + gap
            if (stamp + 4 > data.size) break
            val time = ByteBuffer.wrap(data, stamp, 4).int.toLong() and 0xFFFFFFFFL
            if (time <= MAX_TIME_MS) pieces.add(LyricLine(time, decode(data, at, end, encoding)))
            at = stamp + 4
        }
        pieces.sortBy { it.timeMs }
        val bySyllable = pieces.any { '\n' in it.text || '\r' in it.text }
        return (if (bySyllable) joinSyllables(pieces) else pieces.map { it.copy(text = it.text.trim()) })
            .take(MAX_LINES)
            .let { lines -> if (lines.any { it.text.isNotEmpty() }) lines else emptyList() }
    }

    private fun joinSyllables(pieces: List<LyricLine>): List<LyricLine> {
        val out = ArrayList<LyricLine>()
        val line = StringBuilder()
        var start = 0L
        fun flush() {
            if (line.isNotBlank()) out.add(LyricLine(start, line.toString().trim()))
            line.setLength(0)
        }
        pieces.forEach { piece ->
            val text = piece.text.replace("\r\n", "\n").replace('\r', '\n')
            if (text.startsWith('\n')) flush()
            if (line.isEmpty()) start = piece.timeMs
            line.append(text.trim('\n').replace('\n', ' '))
            if (text.length > 1 && text.endsWith('\n')) flush()
        }
        flush()
        return out
    }

    private fun terminatorSize(encoding: Int) = if (encoding == UTF16_BOM || encoding == UTF16_BE) 2 else 1

    /** Where the zero that ends the text at [from] sits, or the end of the data without one. */
    private fun terminator(data: ByteArray, from: Int, encoding: Int): Int {
        val step = terminatorSize(encoding)
        var i = from
        while (i + step <= data.size) {
            if (data[i].toInt() == 0 && (step == 1 || data[i + 1].toInt() == 0)) return i
            i += step
        }
        return data.size
    }

    private fun decode(data: ByteArray, from: Int, to: Int, encoding: Int): String {
        val end = minOf(to, from + MAX_BYTES)
        if (from >= end) return ""
        val charset = when (encoding) {
            UTF16_BOM -> if (hasBom(data, from, end)) Charsets.UTF_16 else Charsets.UTF_16LE
            UTF16_BE -> Charsets.UTF_16BE
            UTF8 -> Charsets.UTF_8
            else -> Charsets.ISO_8859_1
        }
        return String(data, from, end - from, charset)
    }

    private fun hasBom(data: ByteArray, from: Int, end: Int): Boolean {
        if (end - from < 2) return false
        val mark = (data[from].toInt() and 0xFF shl 8) or (data[from + 1].toInt() and 0xFF)
        return mark == 0xFEFF || mark == 0xFFFE
    }

    /** Text files say nothing about their encoding: a byte order mark, then UTF-8, then Latin. */
    fun decodeFile(bytes: ByteArray): String {
        if (hasBom(bytes, 0, bytes.size)) return String(bytes, Charsets.UTF_16)
        return try {
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
        } catch (e: CharacterCodingException) {
            String(bytes, Charset.forName("windows-1252"))
        }
    }
}
