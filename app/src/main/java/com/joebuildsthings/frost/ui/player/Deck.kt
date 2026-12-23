package com.joebuildsthings.frost.ui.player

import kotlin.math.abs

/**
 * The queue as a row of covers to swipe through. [pages] holds a queue index per page, in the
 * order the songs will play. When the queue repeats, an extra page at each end shows the song
 * that comes round again. Pages are told apart by place and never by song, since a queue may
 * hold the same song twice. [ids] is here so that two queues with different songs never match.
 */
internal data class Deck(val pages: List<Int>, val ids: List<Long>, private val wraps: Boolean) {

    /** The page that properly belongs to a song, not its copy at an end. */
    fun pageOf(index: Int): Int {
        if (!wraps) return pages.indexOf(index)
        val at = pages.subList(1, pages.lastIndex).indexOf(index)
        return if (at < 0) -1 else at + 1
    }
}

/** The queue as it is stored, for when it plays in that order. */
internal fun deckOf(ids: List<Long>, repeats: Boolean): Deck = when {
    ids.isEmpty() -> Deck(emptyList(), ids, false)
    repeats && ids.size > 1 -> Deck(listOf(ids.lastIndex) + ids.indices + 0, ids, true)
    else -> Deck(ids.indices.toList(), ids, false)
}

/** A shuffled queue: the playing song with the ones that really come [before] and [after] it, -1 for none. */
internal fun shuffledDeck(ids: List<Long>, before: Int, current: Int, after: Int): Deck =
    Deck(listOf(before, current, after).filter { it in ids.indices }, ids, false)

internal sealed interface Step {
    data object Stay : Step

    /** The player moved, so the covers go after it. */
    data class Follow(val page: Int, val glide: Boolean) : Step

    /** The listener moved the covers, so the player goes after them. */
    data class Play(val page: Int) : Step
}

/** Further apart than this, sliding past every cover in between is noise. */
private const val GLIDE_PAGES = 2

/**
 * What to do once the covers have come to rest on [shown]. [agreed] is the page where covers and
 * player last matched: resting there again means nobody swiped, so any difference came from the
 * player. Anywhere else, the listener chose it.
 */
internal fun nextStep(deck: Deck, shown: Int, agreed: Int, current: Int): Step {
    val home = deck.pageOf(current)
    if (home < 0) return Step.Stay
    if (deck.pages.getOrNull(shown) == current) {
        return if (shown == home) Step.Stay else Step.Follow(home, glide = false)
    }
    if (shown != agreed) return Step.Play(shown)
    val near = deck.pages.indices
        .filter { deck.pages[it] == current && abs(it - shown) <= GLIDE_PAGES }
        .minByOrNull { abs(it - shown) * 2 - if (it > shown) 1 else 0 }
    return if (near != null) Step.Follow(near, glide = true) else Step.Follow(home, glide = false)
}
