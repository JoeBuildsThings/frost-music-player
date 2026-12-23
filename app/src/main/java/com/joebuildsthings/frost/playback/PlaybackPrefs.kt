package com.joebuildsthings.frost.playback

object PlaybackPrefs {
    const val FILE = "frost_prefs"
    const val KEEP_PLAYING = "keep_playing"

    /**
     * Off by default: with it off ExoPlayer owns audio focus, so calls, alarms, navigation and
     * other players pause or duck Frost the way users expect.
     */
    const val KEEP_PLAYING_DEFAULT = false
    const val EQ_ON = "eq_on"
    const val EQ_LEVELS = "eq_levels"
    const val EQ_INFO = "eq_info"
    const val BASS = "bass"
    const val DARK_MODE = "dark_mode"
    const val THEME = "theme"

    /** ExoPlayer trims long silences inside songs. Off by default, it changes how songs sound. */
    const val SKIP_SILENCE = "skip_silence"

    /** How much a phone can draw is its own business, so this one stays out of backups. */
    const val LIVE_GLASS = "live_glass"

    /** The last choice on the Browse tab. */
    const val BROWSE_BY = "browse_by"

    /** One of [GainMode]. Off by default so untagged libraries play exactly as before. */
    const val REPLAY_GAIN = "replay_gain"

    /** Fade length between songs in milliseconds, 0 for none. */
    const val FADE_MS = "fade_ms"

    /** Lyrics lookups on lrclib.net. On by default, the switch lives in Settings. */
    const val ONLINE_LYRICS = "online_lyrics"

    /** Settings a backup carries. Widget state and the equalizer band layout stay per device. */
    val BACKUP_KEYS = listOf(KEEP_PLAYING, EQ_ON, EQ_LEVELS, BASS, DARK_MODE, THEME, SKIP_SILENCE, REPLAY_GAIN, FADE_MS, ONLINE_LYRICS)
    const val W_TITLE = "widget_title"
    const val W_ARTIST = "widget_artist"
    const val W_ALBUM = "widget_album"
    const val W_ALBUM_ID = "widget_album_id"
    const val W_PLAYING = "widget_playing"
    const val W_SHUFFLE = "widget_shuffle"
    const val W_REPEAT = "widget_repeat"
}
