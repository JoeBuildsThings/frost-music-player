package com.joebuildsthings.frost.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.source.ShuffleOrder
import kotlin.random.Random

/**
 * The order a shuffled queue plays in: [order] lists queue indices, first to last. Media3's own
 * order drops added songs at random places, often before the playing song where they are never
 * heard, and swaps songs around when one is moved. This one keeps every edit where it was made.
 */
@OptIn(UnstableApi::class)
internal class PlayOrder(private val order: IntArray = IntArray(0)) : ShuffleOrder {

    private val place = IntArray(order.size).also { p -> order.forEachIndexed { at, index -> p[index] = at } }

    fun toList(): List<Int> = order.toList()

    /** The song after [index], starting over at the end when the queue [wraps]. */
    fun next(index: Int, wraps: Boolean): Int =
        getNextIndex(index).let { if (it == C.INDEX_UNSET && wraps) getFirstIndex() else it }

    fun previous(index: Int, wraps: Boolean): Int =
        getPreviousIndex(index).let { if (it == C.INDEX_UNSET && wraps) getLastIndex() else it }

    override fun getLength(): Int = order.size
    override fun getFirstIndex(): Int = order.firstOrNull() ?: C.INDEX_UNSET
    override fun getLastIndex(): Int = order.lastOrNull() ?: C.INDEX_UNSET
    override fun getNextIndex(index: Int): Int = order.getOrElse(place[index] + 1) { C.INDEX_UNSET }
    override fun getPreviousIndex(index: Int): Int = order.getOrElse(place[index] - 1) { C.INDEX_UNSET }

    /** Songs added at the end of the queue play last, others play right after the song they follow. */
    override fun cloneAndInsert(insertionIndex: Int, insertionCount: Int): PlayOrder {
        if (order.isEmpty()) return shuffled(insertionCount)
        val at = when (insertionIndex) {
            order.size -> order.size
            0 -> place[0]
            else -> place[insertionIndex - 1] + 1
        }
        val kept = order.map { if (it >= insertionIndex) it + insertionCount else it }
        val added = insertionIndex until insertionIndex + insertionCount
        return of(kept.subList(0, at) + added + kept.subList(at, kept.size))
    }

    /** Every song keeps its turn, only its queue index changes. */
    override fun cloneAndMove(indexFrom: Int, indexToExclusive: Int, newIndexFrom: Int): PlayOrder {
        val size = indexToExclusive - indexFrom
        return of(
            order.map { index ->
                if (index in indexFrom until indexToExclusive) {
                    index - indexFrom + newIndexFrom
                } else {
                    val rank = if (index < indexFrom) index else index - size
                    if (rank < newIndexFrom) rank else rank + size
                }
            }
        )
    }

    override fun cloneAndRemove(indexFrom: Int, indexToExclusive: Int): PlayOrder =
        of(
            order.filter { it < indexFrom || it >= indexToExclusive }
                .map { if (it >= indexToExclusive) it - (indexToExclusive - indexFrom) else it }
        )

    /** A fresh queue starts at the chosen song, so every other song is still to come. */
    override fun cloneAndSet(insertionCount: Int, startIndex: Int): PlayOrder = shuffled(insertionCount, startIndex)

    override fun cloneAndClear(): PlayOrder = PlayOrder()

    /** Gives the song at queue index [from] the turn that [to] has now. */
    fun moved(from: Int, to: Int): PlayOrder {
        val list = order.toMutableList()
        list.removeAt(place[from])
        list.add(place[to], from)
        return of(list)
    }

    /** Lets the songs at [indices] play straight after the song at [current]. */
    fun withNext(indices: IntRange, current: Int): PlayOrder {
        if (current in indices) return this
        val rest = order.filter { it !in indices }
        val at = rest.indexOf(current) + 1
        return of(rest.subList(0, at) + indices + rest.subList(at, rest.size))
    }

    companion object {
        private fun of(order: List<Int>) = PlayOrder(order.toIntArray())

        /** A random order that begins with [first] when that is a real index. */
        fun shuffled(count: Int, first: Int = C.INDEX_UNSET, random: Random = Random.Default): PlayOrder {
            val order = IntArray(count) { it }
            order.shuffle(random)
            val at = order.indexOf(first)
            if (at > 0) {
                order[at] = order[0]
                order[0] = first
            }
            return PlayOrder(order)
        }

        /** The shuffled order a player reports, whether or not shuffle is on. */
        fun of(timeline: Timeline): PlayOrder {
            val order = IntArray(timeline.windowCount)
            var index = timeline.getFirstWindowIndex(true)
            for (at in order.indices) {
                order[at] = index
                index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, true)
            }
            return PlayOrder(order)
        }
    }
}

/**
 * Queue indices that play after [current], in order, at most [limit] of them. [next] steps from
 * one index to the one after it. A repeating queue stops when it is back at [current].
 */
internal fun upNext(current: Int, limit: Int, next: (Int) -> Int): List<Int> {
    val out = ArrayList<Int>()
    var index = next(current)
    while (index != C.INDEX_UNSET && index != current && out.size < limit) {
        out.add(index)
        index = next(index)
    }
    return out
}

/** Skipping leaves Repeat One, so for neighbours it counts as no repeat. Same rule as Media3. */
internal fun navigationRepeat(repeatMode: Int): Int =
    if (repeatMode == Player.REPEAT_MODE_ONE) Player.REPEAT_MODE_OFF else repeatMode
