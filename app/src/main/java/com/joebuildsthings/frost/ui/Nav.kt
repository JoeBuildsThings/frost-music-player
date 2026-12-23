package com.joebuildsthings.frost.ui

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.toMutableStateList

sealed interface DetailSource {
    data class Album(val id: Long) : DetailSource
    data class Artist(val name: String) : DetailSource
    data class Genre(val name: String) : DetailSource
    data class Folder(val path: String) : DetailSource
    data class Playlist(val id: String) : DetailSource
    data object Favorites : DetailSource
    data object Recent : DetailSource
    data object MostPlayed : DetailSource
    data object Added : DetailSource
}

/** What the Browse tab lists. */
enum class BrowseBy(val label: String) {
    ARTISTS("Artists"), FOLDERS("Folders"), GENRES("Genres")
}

sealed interface Overlay {
    data class Detail(val source: DetailSource) : Overlay
    data object Search : Overlay
    data object Settings : Overlay
    data object Equalizer : Overlay
    data object NowPlaying : Overlay
}

/** Opens a page from anywhere, so a song menu can jump to an artist without passing callbacks down. */
val LocalOpen = staticCompositionLocalOf<(Overlay) -> Unit> { {} }

/** Short text for a page, so the open pages survive turning the phone. */
internal fun keyOf(page: Overlay): String = when (page) {
    is Overlay.Detail -> when (val s = page.source) {
        is DetailSource.Album -> "album:${s.id}"
        is DetailSource.Artist -> "artist:${s.name}"
        is DetailSource.Genre -> "genre:${s.name}"
        is DetailSource.Folder -> "folder:${s.path}"
        is DetailSource.Playlist -> "playlist:${s.id}"
        DetailSource.Favorites -> "favorites"
        DetailSource.Recent -> "recent"
        DetailSource.MostPlayed -> "played"
        DetailSource.Added -> "added"
    }
    Overlay.Search -> "search"
    Overlay.Settings -> "settings"
    Overlay.Equalizer -> "equalizer"
    Overlay.NowPlaying -> "player"
}

internal fun pageOf(key: String): Overlay? {
    val value = key.substringAfter(':', "")
    return when (key.substringBefore(':')) {
        "album" -> value.toLongOrNull()?.let { Overlay.Detail(DetailSource.Album(it)) }
        "artist" -> Overlay.Detail(DetailSource.Artist(value))
        "genre" -> Overlay.Detail(DetailSource.Genre(value))
        "folder" -> Overlay.Detail(DetailSource.Folder(value))
        "playlist" -> Overlay.Detail(DetailSource.Playlist(value))
        "favorites" -> Overlay.Detail(DetailSource.Favorites)
        "recent" -> Overlay.Detail(DetailSource.Recent)
        "played" -> Overlay.Detail(DetailSource.MostPlayed)
        "added" -> Overlay.Detail(DetailSource.Added)
        "search" -> Overlay.Search
        "settings" -> Overlay.Settings
        "equalizer" -> Overlay.Equalizer
        "player" -> Overlay.NowPlaying
        else -> null
    }
}

internal val StackSaver: Saver<SnapshotStateList<Overlay>, Any> = listSaver(
    save = { stack -> stack.map(::keyOf) },
    restore = { keys -> keys.mapNotNull(::pageOf).toMutableStateList() }
)
