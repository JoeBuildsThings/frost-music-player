package com.joebuildsthings.frost.ui

import androidx.compose.runtime.staticCompositionLocalOf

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

sealed interface Overlay {
    data class Detail(val source: DetailSource) : Overlay
    data object Search : Overlay
    data object Settings : Overlay
    data object Equalizer : Overlay
    data object NowPlaying : Overlay
}

/** Opens a page from anywhere, so a song menu can jump to an artist without passing callbacks down. */
val LocalOpen = staticCompositionLocalOf<(Overlay) -> Unit> { {} }
