package com.joebuildsthings.frost.ui.library

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.ui.BrowseBy
import com.joebuildsthings.frost.ui.FrostIcons
import com.joebuildsthings.frost.ui.FrostLoadingList
import com.joebuildsthings.frost.ui.IconAction
import com.joebuildsthings.frost.ui.LocalSelection
import com.joebuildsthings.frost.ui.Overlay
import com.joebuildsthings.frost.ui.countOf
import com.joebuildsthings.frost.ui.pages.AlbumsPage
import com.joebuildsthings.frost.ui.pages.BrowsePage
import com.joebuildsthings.frost.ui.pages.HomePage
import com.joebuildsthings.frost.ui.pages.PlaylistsPage
import com.joebuildsthings.frost.ui.pages.SongsPage
import com.joebuildsthings.frost.ui.pages.rememberShownSongs
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch

/** Where each tab is scrolled to. Lives above the pages, so nothing is lost while another page is open. */
@Stable
internal class TabStates(
    val home: LazyListState,
    val songs: LazyListState,
    val albums: LazyGridState,
    val artists: LazyListState,
    val browse: LazyListState,
    val playlists: LazyListState,
    private val browseBy: () -> BrowseBy
) {
    fun lifted(tab: Tab): Boolean = when (tab) {
        Tab.ALBUMS -> albums.canScrollBackward
        else -> list(tab).canScrollBackward
    }

    suspend fun toTop(tab: Tab) {
        // A long way up is cut short, so the ride home always takes the same moment.
        if (tab == Tab.ALBUMS) {
            if (albums.firstVisibleItemIndex > FAR) albums.scrollToItem(FAR)
            albums.animateScrollToItem(0)
        } else {
            val state = list(tab)
            if (state.firstVisibleItemIndex > FAR) state.scrollToItem(FAR)
            state.animateScrollToItem(0)
        }
    }

    suspend fun restart() {
        artists.scrollToItem(0)
        browse.scrollToItem(0)
    }

    private fun list(tab: Tab): LazyListState = when (tab) {
        Tab.HOME -> home
        Tab.BROWSE -> if (browseBy() == BrowseBy.ARTISTS) artists else browse
        Tab.PLAYLISTS -> playlists
        Tab.SONGS, Tab.ALBUMS -> songs
    }

    private companion object {
        const val FAR = 14
    }
}

@Composable
internal fun rememberTabStates(browseBy: () -> BrowseBy): TabStates {
    val home = rememberLazyListState()
    val songs = rememberLazyListState()
    val albums = rememberLazyGridState()
    val artists = rememberLazyListState()
    val browse = rememberLazyListState()
    val playlists = rememberLazyListState()
    return remember { TabStates(home, songs, albums, artists, browse, playlists, browseBy) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Shell(
    vm: FrostViewModel,
    tab: Tab,
    states: TabStates,
    topPad: Dp,
    bottomPad: Dp,
    onHeaderHeight: (Dp) -> Unit,
    onTab: (Tab) -> Unit,
    onOpen: (Overlay) -> Unit
) {
    val haze = rememberHazeState()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val browse: (BrowseBy) -> Unit = { by ->
        vm.updateBrowseBy(by)
        // The other list may have been left far down, where its switch cannot be seen.
        scope.launch { states.restart() }
    }
    val songs = rememberShownSongs(vm)
    val albums = vm.albums.let { all -> remember(all) { filed(all) { it.name } } }
    val artists = vm.artists.let { all -> remember(all) { filed(all) { it.name } } }
    val lifted by remember(tab) { derivedStateOf { vm.scanned && states.lifted(tab) } }

    Box(Modifier.fillMaxSize()) {
        // A cached library is read in well under a second, so there is no "Scanning" screen:
        // still placeholders hold the place and the songs fade in over them.
        Crossfade(vm.scanned, Modifier.hazeSource(haze), tween(220), label = "library") { ready ->
            if (!ready) {
                FrostLoadingList(topPad)
                return@Crossfade
            }
            val pull = rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = vm.refreshing,
                onRefresh = { vm.scan() },
                state = pull,
                indicator = {
                    PullToRefreshDefaults.Indicator(
                        state = pull,
                        isRefreshing = vm.refreshing,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = topPad)
                    )
                }
            ) {
                Crossfade(tab, animationSpec = tween(180), label = "tabs") { t ->
                    when (t) {
                        Tab.HOME -> HomePage(vm, states.home, bottomPad, topPad, onTab, browse, onOpen)
                        Tab.SONGS -> SongsPage(vm, songs, states.songs, bottomPad, topPad, onOpen)
                        Tab.ALBUMS -> AlbumsPage(vm, albums, states.albums, bottomPad, topPad, onOpen)
                        Tab.BROWSE -> BrowsePage(vm, artists, states.artists, states.browse, bottomPad, topPad, browse, onOpen)
                        Tab.PLAYLISTS -> PlaylistsPage(vm, states.playlists, bottomPad, topPad, onOpen)
                    }
                }
            }
        }
        val facts = if (vm.scanned) factsFor(vm, tab, songs.size) else HeaderFacts(tab.label)
        GlassBar(haze, lifted, Modifier.onSizeChanged { onHeaderHeight(with(density) { it.height.toDp() }) }) {
            Header(facts, onOpen)
        }
    }
}

/** [spoken] is [count] with its unit, for people who cannot see that it stands beside the title. */
private class HeaderFacts(val title: String, val count: String = "", val spoken: String = count)

/** An empty page says so itself, a zero beside its title would only add noise. */
private fun count(n: Int): String = if (n == 0) "" else "$n"

private fun some(n: Int, one: String): String = if (n == 0) "" else countOf(n, one)

private fun factsFor(vm: FrostViewModel, tab: Tab, shown: Int): HeaderFacts = when (tab) {
    Tab.HOME -> HeaderFacts(tab.label)
    Tab.SONGS -> {
        val all = vm.tracks.size
        when (vm.songFilter) {
            0 -> HeaderFacts(tab.label, count(all), countOf(all, "song"))
            else -> HeaderFacts(
                if (vm.songFilter == 1) "Played" else "Favorites",
                count(shown),
                "Showing $shown of ${countOf(all, "song")}"
            )
        }
    }
    Tab.ALBUMS -> HeaderFacts(tab.label, count(vm.albums.size), countOf(vm.albums.size, "album"))
    Tab.BROWSE -> HeaderFacts(
        tab.label,
        when (vm.browseBy) {
            BrowseBy.ARTISTS -> some(vm.artists.size, "artist")
            BrowseBy.FOLDERS -> some(vm.folders.size, "folder")
            BrowseBy.GENRES -> some(vm.genres.size, "genre")
        }
    )
    Tab.PLAYLISTS -> HeaderFacts(tab.label, count(vm.playlists.size), countOf(vm.playlists.size, "playlist"))
}

@Composable
private fun Header(facts: HeaderFacts, onOpen: (Overlay) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp)
            .heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(Modifier.weight(1f)) {
            Text(
                facts.title,
                color = Ink,
                style = FrostType.page,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 30.sp),
                modifier = Modifier
                    .alignByBaseline()
                    .semantics { heading() }
            )
            if (facts.count.isNotEmpty()) {
                Spacer(Modifier.width(10.dp))
                Text(
                    facts.count,
                    color = InkMuted,
                    style = FrostType.body,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .alignByBaseline()
                        .semantics { contentDescription = facts.spoken }
                )
            }
        }
        if (!LocalSelection.current.active) {
            IconAction(FrostIcons.Search, "Search", { onOpen(Overlay.Search) })
            IconAction(FrostIcons.Settings, "Settings", { onOpen(Overlay.Settings) })
        }
    }
}
