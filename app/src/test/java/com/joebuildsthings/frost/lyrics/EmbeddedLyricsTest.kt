package com.joebuildsthings.frost.lyrics

import androidx.media3.extractor.metadata.id3.BinaryFrame
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class EmbeddedLyricsTest {

    private fun bytes(vararg parts: Any): ByteArray = parts.fold(ByteArray(0)) { all, part ->
        all + when (part) {
            is Int -> byteArrayOf(part.toByte())
            is ByteArray -> part
            else -> part.toString().toByteArray(Charsets.ISO_8859_1)
        }
    }

    private fun time(ms: Int) = byteArrayOf((ms shr 24).toByte(), (ms shr 16).toByte(), (ms shr 8).toByte(), ms.toByte())

    @Test
    fun readsPlainFramesInEveryEncoding() {
        val text = "\u1ecc\u0300rẹ́ m\u00ed"
        assertEquals("caf\u00e9", EmbeddedLyrics.plainFrame(bytes(0, "eng", 0, "caf\u00e9")))
        assertEquals(text, EmbeddedLyrics.plainFrame(bytes(3, "yor", "note", 0, text.toByteArray())))
        assertEquals(text, EmbeddedLyrics.plainFrame(bytes(2, "yor", 0, 0, text.toByteArray(Charsets.UTF_16BE))))
        val withMark = bytes(0xFF, 0xFE, text.toByteArray(Charsets.UTF_16LE))
        assertEquals(text, EmbeddedLyrics.plainFrame(bytes(1, "yor", 0xFF, 0xFE, 0, 0, withMark)))
    }

    @Test
    fun embeddedTextMayBeTimed() {
        val lyrics = EmbeddedLyrics.fromTags(listOf(VorbisComment("lyrics", "[ar:X]\n[00:01.50]One\n[00:03.00]Two")))!!
        assertEquals(listOf(LyricLine(1_500, "One"), LyricLine(3_000, "Two")), lyrics.synced)
        assertEquals(LyricsOrigin.FILE, lyrics.origin)
    }

    @Test
    fun timedLyricsWinOverPlainOnes() {
        val tags = listOf(VorbisComment("UNSYNCEDLYRICS", "One\nTwo"), VorbisComment("SYNCEDLYRICS", "[00:01.00]One"))
        assertTrue(EmbeddedLyrics.fromTags(tags)!!.isSynced)
    }

    @Test
    fun readsTheMp4LyricsAtom() {
        val tag = TextInformationFrame("USLT", null, listOf("One\r\rTwo"))
        assertEquals(listOf("One", "", "Two"), EmbeddedLyrics.fromTags(listOf(tag))!!.plain)
    }

    @Test
    fun readsTimedFramesLineByLine() {
        val frame = bytes(0, "eng", 2, 1, 0, "One", 0, time(1_000), "Two", 0, time(70_000))
        val lyrics = EmbeddedLyrics.fromTags(listOf(BinaryFrame("SYLT", frame)))!!
        assertEquals(listOf(LyricLine(1_000, "One"), LyricLine(70_000, "Two")), lyrics.synced)
    }

    @Test
    fun joinsSyllablesIntoLines() {
        val frame = bytes(0, "eng", 2, 1, 0, "Hel", 0, time(100), "lo you", 0, time(200), "\nBye", 0, time(900), " now", 0, time(950))
        assertEquals(listOf(LyricLine(100, "Hello you"), LyricLine(900, "Bye now")), EmbeddedLyrics.timedFrame(frame))
    }

    @Test
    fun ignoresTimesCountedInAudioFrames() {
        assertTrue(EmbeddedLyrics.timedFrame(bytes(0, "eng", 1, 1, 0, "One", 0, time(5))).isEmpty())
    }

    @Test
    fun linesAllStampedZeroAreNotTimed() {
        val lyrics = EmbeddedLyrics.fromText("[00:00.00]One\n[00:00.00]Two")!!
        assertEquals(listOf("One", "Two"), lyrics.plain)
        assertTrue(lyrics.synced.isEmpty())
    }

    @Test
    fun brokenDataNeverThrows() {
        assertNull(EmbeddedLyrics.fromTags(listOf(BinaryFrame("USLT", ByteArray(0)), BinaryFrame("SYLT", ByteArray(3)))))
        assertNull(EmbeddedLyrics.fromText("[ar:Someone]\n \n"))
        val random = Random(7)
        repeat(3_000) {
            val data = random.nextBytes(random.nextInt(0, 80))
            if (data.isNotEmpty()) data[0] = random.nextInt(0, 5).toByte()
            if (data.size > 4) data[4] = 2
            EmbeddedLyrics.fromTags(listOf(BinaryFrame("USLT", data), BinaryFrame("SYLT", data)))
        }
    }

    @Test
    fun hugeTextIsCut() {
        val lyrics = EmbeddedLyrics.fromText("la\n".repeat(2_000_000))!!
        assertTrue(lyrics.plain.size <= 5_000)
    }

    @Test
    fun guessesTheEncodingOfTextFiles() {
        assertEquals("\u1ecdm\u1ecd", EmbeddedLyrics.decodeFile("\u1ecdm\u1ecd".toByteArray()))
        assertEquals("caf\u00e9", EmbeddedLyrics.decodeFile("caf\u00e9".toByteArray(Charsets.ISO_8859_1)))
        assertEquals("caf\u00e9", EmbeddedLyrics.decodeFile(bytes(0xFF, 0xFE, "caf\u00e9".toByteArray(Charsets.UTF_16LE))))
    }

    @Test
    fun sidecarsShareTheFolderAndTheName() {
        assertEquals(listOf("/m/a.b.lrc", "/m/a.b.LRC"), FileLyrics.sidecarPaths("/m/a.b.mp3"))
        assertTrue(FileLyrics.sidecarPaths("/m.x/song").isEmpty())
        assertTrue(FileLyrics.sidecarPaths("song.mp3").isEmpty())
    }
}
