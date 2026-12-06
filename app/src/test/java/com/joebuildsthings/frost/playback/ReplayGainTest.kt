package com.joebuildsthings.frost.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReplayGainTest {

    @Test
    fun parsesCommonFormats() {
        assertEquals(-6.52f, ReplayGain.parseDb("-6.52 dB")!!, 0.001f)
        assertEquals(1.2f, ReplayGain.parseDb("+1.20dB")!!, 0.001f)
        assertEquals(-3.5f, ReplayGain.parseDb("-3,5 dB")!!, 0.001f)
        assertNull(ReplayGain.parseDb("loud"))
    }

    @Test
    fun picksTrackOrAlbumWithFallback() {
        val tags = mapOf("replaygain_track_gain" to "-4 dB", "REPLAYGAIN_ALBUM_GAIN" to "-7 dB")
        assertEquals(-4f, ReplayGain.pick(tags, GainMode.TRACK)!!, 0.001f)
        assertEquals(-7f, ReplayGain.pick(tags, GainMode.ALBUM)!!, 0.001f)
        assertEquals(-4f, ReplayGain.pick(mapOf("REPLAYGAIN_TRACK_GAIN" to "-4"), GainMode.ALBUM)!!, 0.001f)
        assertNull(ReplayGain.pick(tags, GainMode.OFF))
    }

    @Test
    fun readsOpusR128() {
        // -1280 / 256 = -5 dB relative to -23 LUFS, which is 0 dB at the ReplayGain level.
        assertEquals(0f, ReplayGain.pick(mapOf("R128_TRACK_GAIN" to "-1280"), GainMode.TRACK)!!, 0.001f)
    }

    @Test
    fun volumeNeverExceedsFull() {
        assertEquals(1f, ReplayGain.volumeFor(null), 0f)
        assertEquals(1f, ReplayGain.volumeFor(4f), 0f)
        assertEquals(0.5012f, ReplayGain.volumeFor(-6f), 0.001f)
    }

    @Test
    fun fadesInAndOut() {
        assertEquals(1f, fadeFactor(10_000, 200_000, 0, fadeIn = true, fadeOut = true), 0f)
        assertEquals(0.5f, fadeFactor(1_000, 200_000, 2_000, fadeIn = true, fadeOut = false), 0.001f)
        assertEquals(1f, fadeFactor(1_000, 200_000, 2_000, fadeIn = false, fadeOut = true), 0f)
        assertEquals(0.25f, fadeFactor(199_500, 200_000, 2_000, fadeIn = false, fadeOut = true), 0.001f)
    }
}
