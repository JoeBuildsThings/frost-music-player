package com.joebuildsthings.frost.ui.queue

import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.Track

/**
 * The queue as people think of it: the songs in the order they play. Without shuffle that is the
 * stored queue, played songs included. With shuffle it is the playing song and what truly follows.
 * Every place here is a place in that list. Changes return what undoes them.
 */
internal class PlayerQueue(private val vm: FrostViewModel) {

    /** Stored places in playing order, or null when both are the same. */
    private fun order(): List<Int>? = if (vm.shuffle && vm.queue.isNotEmpty()) listOf(vm.queueIndex) + vm.playOrder else null

    private fun stored(at: Int): Int = order().let { if (it == null) at else it.getOrNull(at) ?: -1 }

    fun songs(): List<Track> = order()?.mapNotNull { vm.queue.getOrNull(it) } ?: vm.queue

    fun index(): Int = if (vm.shuffle) 0 else vm.queueIndex

    /** True when a very long shuffled queue goes on past the end of [songs]. */
    val cut: Boolean get() = vm.shuffle && vm.playOrder.size >= FrostViewModel.MAX_PLAY_ORDER

    /** Tapping the playing song pauses it, since starting it over would lose the place. */
    fun tap(at: Int) {
        val index = stored(at)
        if (index == vm.queueIndex) vm.togglePlay() else if (index >= 0) vm.jumpTo(index)
    }

    fun move(from: Int, to: Int) {
        if (!vm.shuffle) return vm.moveInQueue(from, to)
        // The list starts at the playing song, so nothing can be put ahead of it and it stays first.
        if (from > 0) vm.moveInQueue(stored(from), stored(to.coerceAtLeast(1)))
    }

    /** Taking out the playing song carries on with the next one. */
    fun remove(at: Int): () -> Unit {
        val index = stored(at)
        val track = vm.queue.getOrNull(index) ?: return {}
        val current = index == vm.queueIndex
        val position = if (current) vm.positionMs() else 0L
        val wasPlaying = vm.playWhenReady
        // With nothing after it the player would stop yet still count as playing.
        if (current && wasPlaying && vm.nextIndex < 0) vm.togglePlay()
        vm.removeFromQueue(index)
        return {
            val end = vm.queue.size
            vm.addToQueue(track)
            // Whichever song has its turn now moves one back.
            val turn = if (vm.shuffle) stored(at) else index
            if (turn in 0 until end) vm.moveInQueue(end, turn)
            if (current) {
                vm.jumpTo(if (vm.shuffle) end else index.coerceAtMost(end))
                vm.seekTo(position)
                if (!wasPlaying) vm.togglePlay()
            }
        }
    }

    /** Leaves the playing song and the ones already played. */
    fun clearUpNext(): () -> Unit {
        val before = vm.queue
        val next = vm.playOrder.mapNotNull { before.getOrNull(it) }
        vm.clearUpNext()
        return { vm.addToQueue(missingFrom(vm.queue, before, next)) }
    }

    /** Returns how many songs were saved. A playlist holds each song once. */
    fun saveAs(name: String): Int {
        val ids = vm.queue.map { it.id }.filter { it > 0L }.distinct()
        vm.addToPlaylist(vm.createPlaylist(name), ids)
        return ids.size
    }
}
