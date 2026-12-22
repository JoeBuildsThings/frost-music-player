package com.joebuildsthings.frost.playback

import android.os.Bundle
import androidx.media3.session.SessionCommand

/** The contract between PlaybackService and its controllers (app UI, widgets). */
object FrostSession {
    const val ACTION_SET_SLEEP = "com.joebuildsthings.frost.SET_SLEEP"

    /** Minutes until playback pauses. 0 turns the timer off, [SLEEP_END_OF_TRACK] waits for the song to end. */
    const val ARG_MINUTES = "minutes"
    const val SLEEP_END_OF_TRACK = -1

    /** Shuffle aware queue edits that Player has no call for. See QueuePlayer. */
    const val ACTION_MOVE = "com.joebuildsthings.frost.MOVE"
    const val ACTION_CLEAR_UP_NEXT = "com.joebuildsthings.frost.CLEAR_UP_NEXT"
    const val ARG_FROM = "from"
    const val ARG_TO = "to"

    /** Session extras published by the service so every controller sees the same timer. */
    const val EXTRA_SLEEP_END_AT = "sleep_end_at"
    const val EXTRA_SLEEP_MINUTES = "sleep_minutes"

    /** Stored on each MediaItem's metadata so the service can find album art without the library. */
    const val EXTRA_ALBUM_ID = "album_id"

    /** Request extra on songs that should play straight after the current one. */
    const val EXTRA_PLAY_NEXT = "play_next"

    val SET_SLEEP = SessionCommand(ACTION_SET_SLEEP, Bundle.EMPTY)
    val MOVE = SessionCommand(ACTION_MOVE, Bundle.EMPTY)
    val CLEAR_UP_NEXT = SessionCommand(ACTION_CLEAR_UP_NEXT, Bundle.EMPTY)
}
