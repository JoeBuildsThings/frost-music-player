package com.joebuildsthings.frost.ui.queue

import androidx.compose.ui.graphics.luminance
import com.joebuildsthings.frost.appearance.ThemeId
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.ui.theme.paletteFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueLogicTest {

    private var last = 0L
    private val newKey = { last++ }

    private fun track(id: Long) = Track(id, "Song $id", "Artist", "Album", 0L, 0, 1000L, "")
    private fun queue(vararg ids: Long) = ids.map { track(it) }
    private fun keys(list: List<QueueEntry>) = list.map { it.key }

    private fun row(index: Int, top: Float, height: Float = 100f) = RowSlot(index, top, top + height)
    private val rows = listOf(row(4, 0f), row(5, 100f), row(6, 200f), row(7, 300f))

    @Test
    fun theSameSongTwiceGetsTwoKeys() {
        val entries = reconcile(emptyList(), queue(1, 2, 1, 1), newKey)
        assertEquals(4, keys(entries).toSet().size)
    }

    @Test
    fun keysFollowRowsThroughAMove() {
        val before = reconcile(emptyList(), queue(1, 2, 3, 4, 5), newKey)
        val after = reconcile(before, queue(1, 4, 2, 3, 5), newKey)
        assertEquals(listOf(0L, 3L, 1L, 2L, 4L), keys(after))
    }

    @Test
    fun removingAndAddingLeavesOtherKeysAlone() {
        val before = reconcile(emptyList(), queue(1, 2, 3, 4), newKey)
        val removed = reconcile(before, queue(1, 3, 4), newKey)
        assertEquals(listOf(0L, 2L, 3L), keys(removed))
        val back = reconcile(removed, queue(1, 2, 3, 4), newKey)
        assertEquals(listOf(0L, 4L, 2L, 3L), keys(back))
    }

    @Test
    fun theDroppedTwinKeepsItsKeyWhenThePlayerAgrees() {
        val before = reconcile(emptyList(), queue(7, 2, 7), newKey)
        val dropped = before.moved(2, 0)
        assertEquals(listOf(2L, 0L, 1L), keys(dropped))
        assertEquals(keys(dropped), keys(reconcile(dropped, queue(7, 7, 2), newKey)))
    }

    @Test
    fun reconcileTakesEditedSongInfo() {
        val before = reconcile(emptyList(), queue(1), newKey)
        val after = reconcile(before, listOf(track(1).copy(title = "New")), newKey)
        assertEquals("New", after.single().track.title)
        assertEquals(before.single().key, after.single().key)
    }

    @Test
    fun aNewQueueSharesNoKeys() {
        val before = reconcile(emptyList(), queue(1, 2), newKey)
        val after = reconcile(before, queue(3, 4, 5), newKey)
        assertTrue(keys(after).none { it in keys(before) })
        assertEquals(emptyList<QueueEntry>(), reconcile(after, emptyList(), newKey))
    }

    @Test
    fun heldRowsShowTheOrderTheMoveWillGive() {
        val list = (0..7).toList()
        for (from in list) for (to in list) {
            assertEquals("$from to $to", list.moved(from, to), list.map { list[sourceIndex(it, from, to)] })
        }
    }

    @Test
    fun aHeldRowKeepsItsPlaceUntilItIsWellIntoTheNext() {
        assertEquals(5, dropIndex(rows, 150f, 5))
        assertEquals(5, dropIndex(rows, 205f, 5))
        assertEquals(6, dropIndex(rows, 215f, 5))
        assertEquals(5, dropIndex(rows, 95f, 5))
        assertEquals(4, dropIndex(rows, 85f, 5))
    }

    @Test
    fun aRestingFingerNeverSwapsBackAndForth() {
        for (y in 0..400) {
            val once = dropIndex(rows, y.toFloat(), 5)
            assertEquals("at $y", once, dropIndex(rows, y.toFloat(), once))
        }
    }

    @Test
    fun fastDragsSkipRowsAndStopAtTheLastOneShown() {
        assertEquals(7, dropIndex(rows, 390f, 4))
        assertEquals(7, dropIndex(rows, 900f, 4))
        assertEquals(4, dropIndex(rows, -50f, 7))
        assertEquals(3, dropIndex(emptyList(), 10f, 3))
    }

    @Test
    fun scrollingStartsNearTheEdgesOnly() {
        assertEquals(0f, edgeSpeed(300f, 600f, 100f), 0f)
        assertEquals(-1f, edgeSpeed(0f, 600f, 100f), 0f)
        assertEquals(1f, edgeSpeed(700f, 600f, 100f), 0f)
        assertEquals(-0.25f, edgeSpeed(50f, 600f, 100f), 0.001f)
        // On a short list the two zones must not meet.
        assertEquals(0f, edgeSpeed(75f, 150f, 100f), 0f)
        assertEquals(0f, edgeSpeed(10f, 0f, 100f), 0f)
    }

    @Test
    fun lengthsReadAsWords() {
        assertEquals("1 min", lengthLabel(0L))
        assertEquals("48 min", lengthLabel(48 * 60_000L))
        assertEquals("1 hr", lengthLabel(60 * 60_000L))
        assertEquals("3 hr 20 min", lengthLabel(200 * 60_000L))
        assertEquals("298 hr", lengthLabel((298 * 60 + 17) * 60_000L))
    }

    @Test
    fun thePlayingTitleReadsOnEveryTheme() {
        ThemeId.entries.map { paletteFor(it) }.forEach { p ->
            val rows = listOf(p.surface.copy(alpha = 1f), liftedSurface(p.surface, p.ink))
            val title = readableOn(rows[1], p.accent, p.ink).luminance()
            rows.map { it.luminance() }.forEach { back ->
                assertTrue((maxOf(title, back) + 0.05f) / (minOf(title, back) + 0.05f) >= 4.5f)
            }
        }
    }

    @Test
    fun addedMessageCountsOnlyNewSongs() {
        assertEquals("Added 1 song to Gym", addedLabel(1, 1, "Gym"))
        assertEquals("Added 2 songs to Gym, 1 already there", addedLabel(3, 2, "Gym"))
        assertEquals("Already in Gym", addedLabel(3, 0, "Gym"))
    }

    @Test
    fun undoBringsBackEveryLostSongInPlayingOrder() {
        fun songs(vararg ids: Int) = ids.map {
            Track(it.toLong(), "$it", "", "", 0L, 0, 0L, "")
        }
        // 1 is queued twice and one of them stayed, 5 and 4 were about to play in that order.
        val back = missingFrom(now = songs(1, 2), before = songs(1, 2, 1, 4, 5, 6), next = songs(5, 1, 4))
        assertEquals(listOf(5L, 1L, 4L, 6L), back.map { it.id })
        assertEquals(emptyList<Track>(), missingFrom(songs(1), songs(1), songs()))
    }
}
