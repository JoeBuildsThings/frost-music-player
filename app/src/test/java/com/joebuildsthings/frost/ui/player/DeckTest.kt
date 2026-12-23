package com.joebuildsthings.frost.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class DeckTest {

    private val ids = listOf(10L, 11L, 12L, 13L)
    private val plain = deckOf(ids, repeats = false)
    private val round = deckOf(ids, repeats = true)

    @Test
    fun aPagePerSongInPlayingOrder() {
        assertEquals(listOf(0, 1, 2, 3), plain.pages)
        val shuffled = shuffledDeck(ids, before = 2, current = 0, after = 3)
        assertEquals(listOf(2, 0, 3), shuffled.pages)
        assertEquals(1, shuffled.pageOf(0))
        assertEquals(-1, shuffled.pageOf(9))
    }

    @Test
    fun aRepeatingQueueComesRoundAtBothEnds() {
        assertEquals(listOf(3, 0, 1, 2, 3, 0), round.pages)
        assertEquals(1, round.pageOf(0))
        assertEquals(4, round.pageOf(3))
        assertEquals(-1, round.pageOf(9))
        assertEquals(listOf(0), deckOf(listOf(10L), repeats = true).pages)
    }

    @Test
    fun aShuffledQueueShowsItsRealNeighbours() {
        val deck = shuffledDeck(ids, before = 3, current = 2, after = 0)
        assertEquals(listOf(3, 2, 0), deck.pages)
        assertEquals(1, deck.pageOf(2))
        assertEquals(listOf(0), shuffledDeck(listOf(10L), before = -1, current = 0, after = -1).pages)
    }

    @Test
    fun anEmptyQueueHasNothingToShow() {
        val deck = deckOf(emptyList(), repeats = true)
        assertEquals(emptyList<Int>(), deck.pages)
        assertEquals(-1, deck.pageOf(0))
        assertEquals(Step.Stay, nextStep(deck, shown = 0, agreed = 0, current = 0))
    }

    @Test
    fun otherSongsInTheSamePlacesAreAnotherDeck() {
        assertNotEquals(plain, deckOf(listOf(10L, 11L, 12L, 99L), repeats = false))
        assertEquals(plain, deckOf(ids.toList(), repeats = false))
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
        val deck = shuffledDeck(ids, before = 3, current = 2, after = 0)
        assertEquals(Step.Play(2), nextStep(deck, shown = 2, agreed = 1, current = 2))
        assertEquals(Step.Follow(1, glide = true), nextStep(deck, shown = 2, agreed = 2, current = 2))
    }
}
