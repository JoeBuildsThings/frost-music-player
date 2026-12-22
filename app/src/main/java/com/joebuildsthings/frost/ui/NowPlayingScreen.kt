package com.joebuildsthings.frost.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.ui.player.Cover
import com.joebuildsthings.frost.ui.player.CoverPager
import com.joebuildsthings.frost.ui.player.Leaving
import com.joebuildsthings.frost.ui.player.LyricBar
import com.joebuildsthings.frost.ui.player.NowPlayingTitle
import com.joebuildsthings.frost.ui.player.RunningNotes
import com.joebuildsthings.frost.ui.player.SeekBar
import com.joebuildsthings.frost.ui.player.SpeedSheet
import com.joebuildsthings.frost.ui.player.Transport
import com.joebuildsthings.frost.ui.player.pullToClose
import com.joebuildsthings.frost.ui.player.rememberPlayhead
import com.joebuildsthings.frost.ui.theme.LocalFrost
import com.joebuildsthings.frost.ui.theme.frostBackground

private enum class Popup { More, Queue, Sleep, Speed, Artists }

/** On a tablet the cover and controls stop growing here. */
private val MaxCover = 520.dp
private val MaxControls = 568.dp
private val MaxBody = 960.dp

/** The player: the whole cover, the song, and every control in reach of a thumb. */
@Composable
internal fun NowPlayingScreen(vm: FrostViewModel, leaving: Leaving, onBack: () -> Unit, onOpen: (Overlay) -> Unit) {
    val track = vm.current
    var lyricsOpen by rememberSaveable { mutableStateOf(false) }
    var popup by remember { mutableStateOf<Popup?>(null) }
    val close = { leaving.once(onBack) }
    val open: (Overlay) -> Unit = { page -> leaving.once { onOpen(page) } }

    val artists = remember(track?.artist, vm.artists) {
        artistTargets(track?.artist.orEmpty()) { vm.artistNamed(it)?.name }
    }

    val stage: @Composable (Modifier, Dp) -> Unit = { modifier, sideGap ->
        Stage(vm, lyricsOpen && track != null, sideGap, modifier)
    }
    val controls: @Composable ColumnScope.() -> Unit = {
        Controls(
            vm = vm,
            lyricsOpen = lyricsOpen,
            onLyrics = { lyricsOpen = !lyricsOpen },
            onPopup = { popup = it },
            onArtist = when (artists.size) {
                0 -> null
                1 -> ({ open(Overlay.Detail(DetailSource.Artist(artists.first()))) })
                else -> ({ popup = Popup.Artists })
            }
        )
    }
    val closeAction: @Composable () -> Unit = {
        IconAction(Icons.Rounded.KeyboardArrowDown, "Close player", close, iconSize = 32.dp)
    }
    val moreAction: @Composable () -> Unit = {
        IconAction(Icons.Rounded.MoreVert, "More options", { popup = Popup.More }, enabled = track != null)
    }

    Box(
        Modifier
            .fillMaxSize()
            .frostBackground(LocalFrost.current)
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .pullToClose(leaving, close)
                .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout)),
            contentAlignment = Alignment.Center
        ) {
            if (maxWidth > maxHeight * 1.1f) {
                Row(
                    Modifier
                        .widthIn(max = 1080.dp)
                        .fillMaxSize()
                        .padding(horizontal = 4.dp)
                ) {
                    closeAction()
                    stage(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        12.dp
                    )
                    Column(
                        Modifier
                            .weight(1.1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        RunningNotes(vm, { popup = Popup.Sleep }, { popup = Popup.Speed })
                        controls()
                    }
                    moreAction()
                }
            } else {
                // As wide as the phone allows, and no taller than it is wide: the room that is left
                // goes between the controls and not around the cover.
                val square = minOf(maxWidth, MaxCover + 32.dp) - 16.dp
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        closeAction()
                        RunningNotes(vm, { popup = Popup.Sleep }, { popup = Popup.Speed })
                        moreAction()
                    }
                    Column(
                        Modifier
                            .weight(1f)
                            .heightIn(max = MaxBody)
                            .widthIn(max = MaxControls),
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        stage(
                            Modifier
                                .weight(1f, fill = false)
                                .height(square)
                                .fillMaxWidth(),
                            16.dp
                        )
                        controls()
                    }
                }
            }
        }
    }

    when (popup) {
        Popup.More -> if (track != null) {
            CompositionLocalProvider(LocalOpen provides open) { TrackMenu(track, vm, { popup = null }, onSleep = { popup = Popup.Sleep }, onSpeed = { popup = Popup.Speed }) }
        }
        Popup.Queue -> QueueSheet(vm) { popup = null }
        Popup.Sleep -> SleepSheet(vm) { popup = null }
        Popup.Speed -> SpeedSheet(vm) { popup = null }
        Popup.Artists -> CompositionLocalProvider(LocalOpen provides open) { ArtistSheet(artists) { popup = null } }
        null -> Unit
    }
}

/** Where the cover is, or the lyrics in its place. The controls below never move between the two. */
@Composable
private fun Stage(vm: FrostViewModel, lyrics: Boolean, sideGap: Dp, modifier: Modifier) {
    Crossfade(lyrics, modifier, tween(220), label = "stage") { reading ->
        when {
            reading -> LyricsPanel(vm, vm.current, Modifier.padding(horizontal = sideGap))
            vm.current == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Cover(
                    null,
                    Modifier
                        .padding(horizontal = sideGap, vertical = 8.dp)
                        .sizeIn(maxWidth = MaxCover, maxHeight = MaxCover)
                        .aspectRatio(1f)
                )
            }
            else -> CoverPager(vm, MaxCover, sideGap)
        }
    }
}

/** The pieces under the cover. The column around them shares out the room between them. */
@Composable
private fun Controls(
    vm: FrostViewModel,
    lyricsOpen: Boolean,
    onLyrics: () -> Unit,
    onPopup: (Popup) -> Unit,
    onArtist: (() -> Unit)?
) {
    val track = vm.current
    val head = rememberPlayhead(vm)
    NowPlayingTitle(
        track,
        favorite = track != null && track.id in vm.favorites,
        onArtist = onArtist,
        onFavorite = { if (track != null) vm.toggleFavorite(track.id) }
    )
    // Tied to the song, so a finger still on the bar cannot carry over into the next one.
    key(head) {
        SeekBar(head, enabled = track != null, onSeek = { vm.seekTo(it) })
    }
    Transport(vm, playSize = 76.dp)
    LyricBar(vm, lyricsOpen && track != null, onLyrics, { onPopup(Popup.Queue) })
}
