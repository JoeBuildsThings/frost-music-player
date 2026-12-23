package com.joebuildsthings.frost.playback

import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer

/** The player behind the session. It keeps queue edits honest while shuffle is on, see [PlayOrder]. */
@OptIn(UnstableApi::class)
internal class QueuePlayer(private val exo: ExoPlayer) : ForwardingPlayer(exo) {

    init {
        exo.setShuffleOrder(PlayOrder.shuffled(exo.mediaItemCount, exo.currentMediaItemIndex))
    }

    private val order: PlayOrder
        get() = exo.shuffleOrder as? PlayOrder ?: PlayOrder.of(exo.currentTimeline)

    /** Turning shuffle on puts every other song after the playing one. */
    override fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) {
        if (shuffleModeEnabled && !exo.shuffleModeEnabled) {
            exo.setShuffleOrder(PlayOrder.shuffled(exo.mediaItemCount, exo.currentMediaItemIndex))
        }
        super.setShuffleModeEnabled(shuffleModeEnabled)
    }

    override fun addMediaItems(index: Int, mediaItems: List<MediaItem>) {
        val at = index.coerceAtMost(exo.mediaItemCount)
        val hadQueue = exo.mediaItemCount > 0
        super.addMediaItems(at, mediaItems.map { it.withoutPlayNext() })
        // The index alone is not enough: after the last song, "next" and "last" are the same place.
        if (hadQueue && mediaItems.any { it.isPlayNext() }) {
            exo.setShuffleOrder(order.withNext(at until at + mediaItems.size, exo.currentMediaItemIndex))
        }
    }

    /** Gives the song at [from] the turn that [to] has. Without shuffle that is a plain move. */
    fun moveInPlayOrder(from: Int, to: Int) {
        val songs = 0 until exo.mediaItemCount
        if (from == to || from !in songs || to !in songs) return
        if (exo.shuffleModeEnabled) exo.setShuffleOrder(order.moved(from, to)) else exo.moveMediaItem(from, to)
    }

    /** Removes every song that is still to play. The playing song carries on. */
    fun clearUpNext() {
        val timeline = exo.currentTimeline
        if (timeline.isEmpty) return
        val repeat = navigationRepeat(exo.repeatMode)
        val shuffle = exo.shuffleModeEnabled
        val coming = upNext(exo.currentMediaItemIndex, timeline.windowCount) {
            timeline.getNextWindowIndex(it, repeat, shuffle)
        }.sortedDescending()
        // Whole runs at once, from the back so the indices ahead stay right.
        var i = 0
        while (i < coming.size) {
            val end = coming[i]
            var start = end
            while (i + 1 < coming.size && coming[i + 1] == start - 1) {
                start--
                i++
            }
            exo.removeMediaItems(start, end + 1)
            i++
        }
    }
}
