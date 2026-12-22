package com.joebuildsthings.frost.playback

import androidx.media3.common.C
import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class PlayOrderTest {

    private val order = PlayOrder(intArrayOf(2, 0, 3, 1))

    /** Every order must hold each queue index once, or Media3 loses songs or crashes. */
    private fun check(expected: List<Int>, actual: PlayOrder) {
        assertEquals(expected, actual.toList())
        assertEquals(expected.indices.toList(), actual.toList().sorted())
    }

    @Test
    fun shufflingStartsWithTheChosenSong() {
        repeat(20) { seed ->
            val shuffled = PlayOrder.shuffled(10, 7, Random(seed))
            assertEquals(7, shuffled.getFirstIndex())
            assertEquals((0..9).toList(), shuffled.toList().sorted())
        }
        assertEquals(7, PlayOrder().cloneAndSet(10, 7).getFirstIndex())
        assertEquals(10, PlayOrder().cloneAndSet(10, C.INDEX_UNSET).getLength())
        assertEquals(C.INDEX_UNSET, PlayOrder().getFirstIndex())
    }

    @Test
    fun songsAddedAtTheEndPlayLast() = check(listOf(2, 0, 3, 1, 4, 5), order.cloneAndInsert(4, 2))

    @Test
    fun songsAddedInsidePlayAfterTheirNeighbour() {
        check(listOf(4, 0, 1, 2, 5, 3), order.cloneAndInsert(1, 2))
        check(listOf(3, 0, 1, 4, 2), order.cloneAndInsert(0, 1))
    }

    @Test
    fun playNextWorksFromTheLastQueueIndex() {
        // Song 3 is playing and is the last in the queue, so the new songs land at 4 and 5.
        check(listOf(2, 0, 3, 4, 5, 1), order.cloneAndInsert(4, 2).withNext(4..5, 3))
    }

    @Test
    fun removingKeepsTheRestInOrder() {
        check(listOf(1, 2, 0), order.cloneAndRemove(0, 1))
        check(listOf(0, 1), order.cloneAndRemove(1, 3))
    }

    @Test
    fun movingInTheQueueKeepsEverySongsTurn() {
        // The song at 0 goes to 2: songs 1 and 2 slide down.
        check(listOf(1, 2, 3, 0), order.cloneAndMove(0, 1, 2))
        check(listOf(3, 1, 0, 2), order.cloneAndMove(3, 4, 0))
    }

    @Test
    fun movingInThePlayOrderTakesTheOthersTurn() {
        check(listOf(1, 2, 0, 3), order.moved(1, 2))
        check(listOf(0, 3, 1, 2), order.moved(2, 1))
    }

    @Test
    fun walksRoundWhenRepeating() {
        assertEquals(2, order.next(1, wraps = true))
        assertEquals(C.INDEX_UNSET, order.next(1, wraps = false))
        assertEquals(1, order.previous(2, wraps = true))
        assertEquals(listOf(3, 1), upNext(0, 100) { order.next(it, false) })
        assertEquals(listOf(3, 1, 2), upNext(0, 100) { order.next(it, true) })
        assertEquals(listOf(3), upNext(0, 1) { order.next(it, true) })
        assertEquals(emptyList<Int>(), upNext(0, 9) { 0 })
    }

    @Test
    fun repeatOneDoesNotHoldSkipping() {
        assertEquals(Player.REPEAT_MODE_OFF, navigationRepeat(Player.REPEAT_MODE_ONE))
        assertEquals(Player.REPEAT_MODE_ALL, navigationRepeat(Player.REPEAT_MODE_ALL))
    }
}
