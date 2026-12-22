package com.joebuildsthings.frost.ui.queue

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.joebuildsthings.frost.data.Track
import kotlin.math.abs

/** A song in the queue. The same song can be queued twice, so [key] and not the id tells rows apart. */
internal data class QueueEntry(val key: Long, val track: Track)

/** Where a row sits on screen, in pixels from the top of the list. */
internal class RowSlot(val index: Int, val top: Float, val bottom: Float)

/**
 * Carries row keys over from [old] to a [queue] the player reports. Untouched rows at both ends keep
 * their keys as they are, which settles nearly every change. Only what lies between is matched by song.
 */
internal fun reconcile(old: List<QueueEntry>, queue: List<Track>, newKey: () -> Long): List<QueueEntry> {
    val shared = minOf(old.size, queue.size)
    var head = 0
    while (head < shared && old[head].track.id == queue[head].id) head++
    var tail = 0
    while (tail < shared - head && old[old.size - 1 - tail].track.id == queue[queue.size - 1 - tail].id) tail++

    val spare = HashMap<Long, ArrayDeque<Long>>()
    for (i in head until old.size - tail) spare.getOrPut(old[i].track.id) { ArrayDeque() }.addLast(old[i].key)

    return List(queue.size) { i ->
        val key = when {
            i < head -> old[i].key
            i >= queue.size - tail -> old[i - queue.size + old.size].key
            else -> spare[queue[i].id]?.removeFirstOrNull() ?: newKey()
        }
        QueueEntry(key, queue[i])
    }
}

/**
 * Which stored row to show at [position] while the row at [from] is held over [to]. Working this out per
 * visible row means a drag never copies the list, however long the queue is.
 */
internal fun sourceIndex(position: Int, from: Int, to: Int): Int = when {
    position == to -> from
    position in from until to -> position + 1
    position in (to + 1)..from -> position - 1
    else -> position
}

internal fun <T> List<T>.moved(from: Int, to: Int): List<T> =
    if (from == to) this else toMutableList().apply { add(to, removeAt(from)) }

/** How far into a neighbour the middle of a held row has to reach before they swap, as a share of its height. */
private const val SWAP_DEPTH = 0.12f

/**
 * The position a held row should take when its middle is at [center]. The small depth asked for keeps two
 * rows from trading places over and over when a finger rests on their border.
 */
internal fun dropIndex(slots: List<RowSlot>, center: Float, current: Int): Int {
    if (slots.isEmpty()) return current
    var target = current
    for (slot in slots) {
        val depth = (slot.bottom - slot.top) * SWAP_DEPTH
        if (slot.index > current && center >= slot.top + depth) target = maxOf(target, slot.index)
        if (slot.index < current && center <= slot.bottom - depth) target = minOf(target, slot.index)
    }
    return target
}

/** Scroll speed from 1 (full speed down) to -1 (up) as a finger nears the edges of a list [height] tall. */
internal fun edgeSpeed(y: Float, height: Float, zone: Float): Float {
    val edge = minOf(zone, height / 3f)
    if (edge <= 0f) return 0f
    val into = when {
        y < edge -> (y - edge) / edge
        y > height - edge -> (y - (height - edge)) / edge
        else -> 0f
    }.coerceIn(-1f, 1f)
    return into * abs(into)
}

/** The colour of a row that is held, a shade off the sheet. */
internal fun liftedSurface(panel: Color, ink: Color): Color = ink.copy(alpha = 0.06f).compositeOver(panel.copy(alpha = 1f))

/** [accent] nudged towards [ink] until it reads as text on [surface], at 4.5 to 1. */
internal fun readableOn(surface: Color, accent: Color, ink: Color): Color {
    val back = surface.luminance()
    for (step in 0..10) {
        val color = lerp(accent, ink, step / 10f)
        val front = color.luminance()
        if ((maxOf(front, back) + 0.05f) / (minOf(front, back) + 0.05f) >= 4.5f) return color
    }
    return ink
}

/** "48 min", "3 hr 20 min". Past a day the minutes stop mattering. */
internal fun lengthLabel(ms: Long): String {
    val minutes = ((ms + 30_000L) / 60_000L).coerceAtLeast(1L)
    val hours = minutes / 60L
    val rest = minutes % 60L
    return when {
        hours == 0L -> "$rest min"
        rest == 0L || hours >= 24L -> "$hours hr"
        else -> "$hours hr $rest min"
    }
}

/**
 * What the queue lost between [before] and [now], a song queued twice counting twice. Songs that were
 * about to play, [next], come first and in that order.
 */
internal fun missingFrom(now: List<Track>, before: List<Track>, next: List<Track>): List<Track> {
    val gone = HashMap<Long, Int>()
    before.forEach { gone[it.id] = (gone[it.id] ?: 0) + 1 }
    now.forEach { gone[it.id] = (gone[it.id] ?: 0) - 1 }
    return (next + before).filter { track ->
        val left = gone[track.id] ?: 0
        if (left > 0) gone[track.id] = left - 1
        left > 0
    }
}
