package com.joebuildsthings.frost.playback

import kotlin.math.pow

/** Volume levelling modes stored in [PlaybackPrefs.REPLAY_GAIN]. */
object GainMode {
    const val OFF = 0
    const val TRACK = 1
    const val ALBUM = 2
}

/**
 * ReplayGain maths, kept pure for unit tests. Tags arrive as key and value pairs from ID3 TXXX
 * frames, Vorbis comments (FLAC, Ogg, Opus) or MP4 freeform atoms.
 */
object ReplayGain {

    private val number = Regex("""[+\x2D]?\d+(?:[.,]\d+)?""")

    /** "+1.23 dB", "-6.5dB" and "-6,5 dB" all parse. */
    fun parseDb(raw: String?): Float? {
        if (raw.isNullOrBlank()) return null
        val m = number.find(raw) ?: return null
        return m.value.replace(',', '.').toFloatOrNull()?.takeIf { it in -60f..60f }
    }

    /**
     * Picks the gain in dB for [mode]. Album mode falls back to the track value and the other
     * way round. Opus R128 gains are Q7.8 numbers relative to -23 LUFS, so 5 dB is added to put
     * them on the ReplayGain reference level.
     */
    fun pick(tags: Map<String, String>, mode: Int): Float? {
        if (mode == GainMode.OFF) return null
        val upper = tags.mapKeys { it.key.uppercase().trim() }
        val track = parseDb(upper["REPLAYGAIN_TRACK_GAIN"]) ?: r128(upper["R128_TRACK_GAIN"])
        val album = parseDb(upper["REPLAYGAIN_ALBUM_GAIN"]) ?: r128(upper["R128_ALBUM_GAIN"])
        return if (mode == GainMode.ALBUM) album ?: track else track ?: album
    }

    private fun r128(raw: String?): Float? {
        val q = raw?.trim()?.toIntOrNull() ?: return null
        return q / 256f + 5f
    }

    /**
     * Player volume for a gain. The player can only turn audio down, so positive gains are
     * capped at full volume rather than clipping. [preampDb] lowers everything a little so loud
     * and quiet songs land closer together.
     */
    fun volumeFor(db: Float?, preampDb: Float = 0f): Float {
        if (db == null) return 1f
        return 10f.pow((db + preampDb) / 20f).coerceIn(0f, 1f)
    }
}

/**
 * Volume for fading out the end of one song and fading in the next. Returns 1 outside the fade
 * windows. Pure, unit tested.
 */
fun fadeFactor(
    positionMs: Long,
    durationMs: Long,
    fadeMs: Long,
    fadeIn: Boolean,
    fadeOut: Boolean
): Float {
    if (fadeMs <= 0L) return 1f
    var f = 1f
    if (fadeIn && positionMs in 0 until fadeMs) f = minOf(f, positionMs.toFloat() / fadeMs)
    if (fadeOut && durationMs > fadeMs) {
        val left = durationMs - positionMs
        if (left in 0 until fadeMs) f = minOf(f, left.toFloat() / fadeMs)
    }
    return f.coerceIn(0f, 1f)
}
