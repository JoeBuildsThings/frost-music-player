package com.joebuildsthings.frost.ui.pages

import com.joebuildsthings.frost.data.Track

/** What Home has to offer. An empty list means its section is left out. */
internal class HomeLists(
    val recent: List<Track>,
    val most: List<Track>,
    val added: List<Track>
)

/** The big cover and the four small ones beside it. Fewer than that would leave holes. */
internal const val MOST_SHOWN = 5

/**
 * [playing] is left out of the recent songs, since the shelf above them already shows it. Songs that
 * are gone from the [library] or hidden from it are skipped.
 */
internal fun homeLists(library: List<Track>, recent: List<Long>, plays: Map<Long, Int>, playing: Long?): HomeLists {
    val byId = library.associateBy { it.id }
    val most = library.filter { (plays[it.id] ?: 0) > 0 }.sortedByDescending { plays[it.id] ?: 0 }.take(50)
    return HomeLists(
        recent = recent.distinct().filter { it != playing }.mapNotNull { byId[it] },
        most = if (most.size < MOST_SHOWN) emptyList() else most,
        added = library.sortedByDescending { it.addedAt }.take(100)
    )
}

/** One song from each album, the fullest albums first, for a shelf nobody has filled by listening yet. */
internal fun firstCovers(library: List<Track>): List<Track> =
    library.filter { it.albumId > 0L }
        .groupBy { it.albumId }.values
        .sortedByDescending { it.size }
        .map { it.first() }
        .take(12)
