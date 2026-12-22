package com.joebuildsthings.frost.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class DeckTest {

    private val ids = listOf(10L, 11L, 12L, 13L)
    private val plain = deckOf(ids, listOf(0, 1, 2, 3), current = 1, repeats = false)
    private val round = deckOf(ids, listOf(0, 1, 2, 3), current = 1, repeats = true)

    @Test
    fun aPagePerSongInPlayingOrder() {
        assertEquals(listOf(0, 1, 2, 3), plain.pages)
        val shuffled = deckOf(ids, listOf(2, 0, 3, 1), current = 0, repeats = false)
        assertEquals(listOf(2, 0, 3, 1), shuffled.pages)
        assertEquals(1, shuffled.pageOf(0))
        assertEquals(-1, shuffled.pageOf(9))
    }

    @Test
    fun aRepeatingQueueComesRoundAtBothEnds() {
        assertEquals(listOf(3, 0, 1, 2, 3, 0), round.pages)
        assertEquals(1, round.pageOf(0))
        assertEquals(4, round.pageOf(3))
        assertEquals(-1, round.pageOf(9))
        assertEquals(listOf(0), deckOf(listOf(10L), listOf(0), 0, repeats = true).pages)
    }

    @Test
    fun anUnknownOrderOnlyHasNeighbours() {
        val deck = deckOf(ids, null, current = 2, repeats = false)
        assertEquals(listOf(UNKNOWN, 2, UNKNOWN), deck.pages)
        assertEquals(1, deck.pageOf(2))
        assertEquals(listOf(0), deckOf(listOf(10L), null, 0, repeats = false).pages)
    }

    @Test
    fun anEmptyQueueHasNothingToShow() {
        val deck = deckOf(emptyList(), emptyList(), current = 0, repeats = true)
        assertEquals(emptyList<Int>(), deck.pages)
        assertEquals(-1, deck.pageOf(0))
        assertEquals(Step.Stay, nextStep(deck, shown = 0, agreed = 0, current = 0))
    }

    @Test
    fun otherSongsInTheSamePlacesAreAnotherDeck() {
        assertNotEquals(plain, deckOf(listOf(10L, 11L, 12L, 99L), listOf(0, 1, 2, 3), 1, repeats = false))
        assertEquals(plain, deckOf(ids.toList(), listOf(0, 1, 2, 3), 3, repeats = false))
    }

    @Test
    fun aSwipePlaysWhatItLandedOn() {
        assertEquals(Step.Play(2), nextStep(plain, shown = 2, agreed = 1, current = 1))
        assertEquals(Step.Play(0), nextStep(plain, shown = 0, agreed = 1, current = 1))
    }

    @Test
    fun coversFollowThePlayerWithoutAnsweringBack() {
        assertEquals(Step.Follow(2, glide = true), nextStep(plain, shown = 1, agreed = 1, current = 2))
        assertEquals(Step.Follow(3, glide = false), nextStep(plain, shown = 0, agreed = 0, current = 3))
        assertEquals(Step.Stay, nextStep(plain, shown = 2, agreed = 1, current = 2))
    }

    @Test
    fun aSwipeGivenUpAfterTheSongChangedFollowsTheSong() {
        assertEquals(Step.Follow(2, glide = true), nextStep(plain, shown = 1, agreed = 1, current = 2))
    }

    @Test
    fun comingRoundGlidesOnAndThenSettlesOnTheRealPage() {
        assertEquals(Step.Follow(5, glide = true), nextStep(round, shown = 4, agreed = 4, current = 0))
        assertEquals(Step.Follow(1, glide = false), nextStep(round, shown = 5, agreed = 5, current = 0))
        assertEquals(Step.Play(5), nextStep(round, shown = 5, agreed = 4, current = 3))
        assertEquals(Step.Follow(0, glide = true), nextStep(round, shown = 1, agreed = 1, current = 3))
    }

    @Test
    fun aRefusedSwipeGoesBack() {
        val deck = deckOf(ids, null, current = 2, repeats = false)
        assertEquals(Step.Play(2), nextStep(deck, shown = 2, agreed = 1, current = 2))
        assertEquals(Step.Follow(1, glide = true), nextStep(deck, shown = 2, agreed = 2, current = 2))
    }
}
