package com.joebuildsthings.frost.ui.queue

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.joebuildsthings.frost.data.Track

/** The row stored at [from] is held and would land at [to]. */
internal data class Held(val from: Int, val to: Int)

/**
 * The queue as the list shows it. Holds its own order while a row is dragged and hands the move over once,
 * on release. The player stays in charge: [sync] takes in whatever it reports, also in the middle of a drag.
 */
@Stable
internal class QueueListState(queue: List<Track>, playing: Int, val list: LazyListState) {
    private var lastKey = 0L

    var entries by mutableStateOf(reconcile(emptyList(), queue) { lastKey++ })
        private set
    var playingIndex by mutableIntStateOf(playing)
        private set
    var held by mutableStateOf<Held?>(null)
        private set

    /** The row drawn above the list instead of in it, from the moment it is lifted until it has settled. */
    var floating by mutableStateOf<QueueEntry?>(null)
        private set
    var floatingTop by mutableFloatStateOf(0f)
    var floatingHeight by mutableIntStateOf(0)
        private set

    /** Counts changes sent to the player, so the list can check later that they were taken. */
    var sent by mutableIntStateOf(0)
        private set

    private var grab = 0f
    var fingerY = 0f
        private set

    fun source(position: Int): Int = held?.let { sourceIndex(position, it.from, it.to) } ?: position

    fun sync(queue: List<Track>, playing: Int) {
        val same = entries.size == queue.size && queue.indices.all { entries[it].track == queue[it] }
        if (!same) {
            val before = held
            entries = reconcile(entries, queue) { lastKey++ }
            if (before != null) {
                val at = entries.indexOfFirst { it.key == floating?.key }
                if (at < 0) land() else held = Held(at, before.to.coerceIn(entries.indices))
            }
        }
        playingIndex = playing
    }

    // ---------- dragging ----------

    /** Picks up the row under [y]. False when there is none there. */
    fun lift(y: Float): Boolean {
        val slot = slots().firstOrNull { y >= it.top && y < it.bottom } ?: return false
        floating = entries.getOrNull(slot.index) ?: return false
        floatingTop = slot.top
        floatingHeight = (slot.bottom - slot.top).toInt()
        grab = y - slot.top
        fingerY = y
        held = Held(slot.index, slot.index)
        return true
    }

    /** Moves the held row along. True when it took a new place. */
    fun follow(y: Float): Boolean {
        fingerY = y
        val height = list.layoutInfo.viewportSize.height.toFloat()
        floatingTop = (y - grab).coerceIn(0f, (height - floatingHeight).coerceAtLeast(0f))
        return retarget()
    }

    /** Also called while the list scrolls under a finger that is not moving. */
    fun retarget(): Boolean {
        val now = held ?: return false
        val to = dropIndex(slots(), floatingTop + floatingHeight / 2f, now.to).coerceIn(entries.indices)
        if (to == now.to) return false
        // The list follows its first row by key, so swapping that row would scroll everything along with it.
        list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        held = now.copy(to = to)
        return true
    }

    /** Lets go. Returns the move to make, or null when the row went nowhere. */
    fun release(): Held? {
        val move = held?.takeIf { it.from != it.to }
        if (move != null) shift(move.from, move.to)
        held = null
        return move
    }

    fun cancel() {
        held = null
    }

    /** Where the held row comes to rest, or null when that is off screen. */
    fun restingTop(): Float? {
        val key = floating?.key ?: return null
        return slots().firstOrNull { entries.getOrNull(source(it.index))?.key == key }?.top
    }

    fun land() {
        held = null
        floating = null
    }

    // ---------- changes without dragging ----------

    fun shift(from: Int, to: Int) {
        if (from !in entries.indices || to !in entries.indices || from == to) return
        entries = entries.moved(from, to)
        playingIndex = when (playingIndex) {
            from -> to
            in (from + 1)..to -> playingIndex - 1
            in to until from -> playingIndex + 1
            else -> playingIndex
        }
        sent++
    }

    fun indexOf(key: Long): Int = entries.indexOfFirst { it.key == key }

    fun removeAt(index: Int) {
        if (index !in entries.indices) return
        entries = entries.filterIndexed { i, _ -> i != index }
        if (index < playingIndex) playingIndex--
        sent++
    }

    private fun slots(): List<RowSlot> {
        val info = list.layoutInfo
        return info.visibleItemsInfo.map {
            val top = (it.offset - info.viewportStartOffset).toFloat()
            RowSlot(it.index, top, top + it.size)
        }
    }
}
