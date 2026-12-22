package com.joebuildsthings.frost.ui.queue

import androidx.media3.common.Player
import com.joebuildsthings.frost.FrostViewModel

/** Changes to the queue that can be taken back. Each returns what undoes it. */
internal class PlayerQueue(private val vm: FrostViewModel) {

    /** Tapping the playing song pauses it, since starting it over would lose the place. */
    fun tap(index: Int) {
        if (index == vm.queueIndex) vm.togglePlay() else vm.jumpTo(index)
    }

    /** Taking out the playing song carries on with the next one. */
    fun remove(index: Int): () -> Unit {
        val queue = vm.queue
        val track = queue.getOrNull(index) ?: return {}
        val current = index == vm.queueIndex
        val position = if (current) vm.positionMs() else 0L
        val wasPlaying = vm.playWhenReady
        // With nothing after it the player would stop yet still count as playing.
        val stops = current && index == queue.lastIndex && !vm.shuffle && vm.repeatMode != Player.REPEAT_MODE_ALL
        if (stops && wasPlaying) vm.togglePlay()
        vm.removeFromQueue(index)
        return {
            val end = vm.queue.size
            val back = index.coerceAtMost(end)
            vm.addToQueue(track)
            vm.moveInQueue(end, back)
            if (current) {
                vm.jumpTo(back)
                vm.seekTo(position)
                if (!wasPlaying) vm.togglePlay()
            }
        }
    }

    /**
     * Leaves only the playing song and, unless shuffle is on, the ones before it. In a shuffled queue the
     * songs still to come are spread all over the stored order, so there everything else goes.
     */
    fun clearUpNext(): () -> Unit {
        val queue = vm.queue
        val index = vm.queueIndex
        if (!vm.shuffle) {
            vm.clearUpNext()
            return { vm.addToQueue(queue.drop(index + 1)) }
        }
        vm.moveInQueue(index, 0)
        vm.clearUpNext()
        return {
            vm.addToQueue(queue.filterIndexed { i, _ -> i != index })
            vm.moveInQueue(0, index)
        }
    }

    /** Returns how many songs were saved. A playlist holds each song once. */
    fun saveAs(name: String): Int {
        val ids = vm.queue.map { it.id }.filter { it > 0L }.distinct()
        vm.addToPlaylist(vm.createPlaylist(name), ids)
        return ids.size
    }
}
