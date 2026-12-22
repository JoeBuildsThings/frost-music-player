package com.joebuildsthings.frost.ui

import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.ui.settings.GroupTitle
import com.joebuildsthings.frost.ui.settings.HitRow
import com.joebuildsthings.frost.ui.settings.PageFrame
import com.joebuildsthings.frost.ui.settings.SearchField
import com.joebuildsthings.frost.ui.settings.SearchIndex
import com.joebuildsthings.frost.ui.settings.SearchResults
import com.joebuildsthings.frost.ui.settings.SongHitRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Long enough to skip the middle of a word, short enough to feel like typing finds things. */
private const val TYPING_PAUSE_MS = 120L

/** Two of each keeps the first songs above the keyboard. */
private const val GROUP_LIMIT = 2
private const val BEFORE_TYPING = 12

@Composable
fun SearchScreen(vm: FrostViewModel, bottomPad: Dp, onBack: () -> Unit, onOpen: (Overlay) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var shownFor by rememberSaveable { mutableStateOf("") }
    var visited by rememberSaveable { mutableStateOf(false) }
    var opened by remember { mutableStateOf(emptySet<String>()) }
    var menuTrack by remember { mutableStateOf<Track?>(null) }
    val list = rememberLazyListState()
    val scrolled by remember { derivedStateOf { list.canScrollBackward } }
    val dragged by list.interactionSource.collectIsDraggedAsState()
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val selection = LocalSelection.current

    val index by produceState<SearchIndex?>(null, vm.tracks, vm.albums, vm.artists, vm.playlists, vm.excluded) {
        val (tracks, albums, artists) = Triple(vm.tracks, vm.albums, vm.artists)
        val (playlists, genres) = vm.playlists to vm.genres
        val away = vm.allFolders.filter { it.path in vm.excluded }
        value = withContext(Dispatchers.Default) {
            SearchIndex(tracks, albums, artists, playlists, genres, away.flatMap { it.tracks })
        }
    }
    val found by produceState<SearchResults?>(null, index, query.trim()) {
        val ready = index ?: return@produceState
        val asked = query.trim()
        if (asked.isEmpty()) {
            value = null
            return@produceState
        }
        if (value != null) delay(TYPING_PAUSE_MS)
        value = withContext(Dispatchers.Default) { ready.search(asked) }
    }
    // Cleared at once when the field is, without waiting for the search to notice.
    val results = found.takeIf { query.isNotBlank() }

    LaunchedEffect(Unit) {
        // Coming back from a result means reading, not typing.
        if (visited) return@LaunchedEffect
        visited = true
        focus.requestFocus()
        keyboard?.show()
    }
    // New results start at the top. Left alone, the list would hold on to the row it was showing
    // and hide any group that appeared above it.
    SideEffect {
        val now = if (query.isBlank()) "" else results?.query ?: return@SideEffect
        if (now != shownFor) {
            list.requestScrollToItem(0)
            shownFor = now
        }
    }
    LaunchedEffect(dragged) { if (dragged) keyboard?.hide() }

    val pick: (Track) -> Unit = {
        focusManager.clearFocus()
        if (selection.active) selection.toggle(it.id) else selection.start(it.id)
    }

    PageFrame(
        scrolled = scrolled,
        onBack = onBack,
        bar = {
            SearchField(query, focus, onChange = {
                query = it
                opened = emptySet()
            }, onDone = { keyboard?.hide() })
        }
    ) { topPad ->
        if (results != null) Announce(results)
        if (results != null && results.total == 0) {
            NothingFound(vm, results, Modifier.imePadding().padding(top = topPad), onClear = {
                query = ""
                focus.requestFocus()
            }, onSettings = { onOpen(Overlay.Settings) })
            return@PageFrame
        }
        // The library is still being read, which takes a blink.
        if (results == null && query.isNotBlank()) return@PageFrame
        val lately = remember(vm.recent, vm.tracks) { beforeTyping(vm) }
        SelectableSongs(results?.songs ?: lately.songs)
        if (results == null && lately.songs.isEmpty()) {
            EmptyNote(
                "No songs yet",
                "Add music to this phone, then scan again.",
                "Scan again",
                Modifier.imePadding()
            ) { vm.scan() }
            return@PageFrame
        }
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().imePadding(),
            contentPadding = PaddingValues(top = topPad, bottom = bottomPad)
        ) {
            if (results == null) {
                item(key = "lately") { SectionTitle(lately.title) }
                itemsIndexed(lately.songs, key = { _, t -> t.id }) { i, track ->
                    TrackRow(
                        track = track,
                        active = track.id == vm.current?.id,
                        playing = vm.playWhenReady,
                        favorite = track.id in vm.favorites,
                        selected = if (selection.active) track.id in selection.ids else null,
                        onLongClick = { pick(track) },
                        onClick = { if (selection.active) selection.toggle(track.id) else vm.play(lately.songs, i) },
                        onMore = { menuTrack = track }
                    )
                }
                return@LazyColumn
            }
            val free = !selection.active
            val words = results.words
            group("Artists", results.artists, opened, { opened = it }, { it.name }) {
                HitRow(it.name, countOf(it.tracks.size, "song"), words, free, { onOpen(Overlay.Detail(DetailSource.Artist(it.name))) }) {
                    Art(it.tracks.first().albumId, 128, Modifier.size(48.dp), name = it.name)
                }
            }
            group("Albums", results.albums, opened, { opened = it }, { it.id }) {
                HitRow(it.name, it.artist, words, free, { onOpen(Overlay.Detail(DetailSource.Album(it.id))) }) {
                    Art(it.id, 128, Modifier.size(48.dp), name = it.name)
                }
            }
            group("Playlists", results.playlists, opened, { opened = it }, { it.id }) {
                HitRow(it.name, countOf(it.trackIds.size, "song"), words, free, { onOpen(Overlay.Detail(DetailSource.Playlist(it.id))) }) {
                    IconBlock(FrostIcons.QueueMusic)
                }
            }
            group("Genres", results.genres, opened, { opened = it }, { it.name }) {
                HitRow(it.name, countOf(it.tracks.size, "song"), words, free, { onOpen(Overlay.Detail(DetailSource.Genre(it.name))) }) {
                    IconBlock(FrostIcons.MusicNote)
                }
            }
            if (results.songs.isNotEmpty()) {
                item(key = "h_Songs") { SectionTitle("Songs") }
                itemsIndexed(results.songs, key = { _, t -> t.id }) { i, track ->
                    SongHitRow(
                        track = track,
                        words = words,
                        active = track.id == vm.current?.id,
                        playing = vm.playWhenReady,
                        favorite = track.id in vm.favorites,
                        selected = if (selection.active) track.id in selection.ids else null,
                        onClick = {
                            if (selection.active) selection.toggle(track.id) else vm.play(results.songs, i)
                        },
                        onLongClick = { pick(track) },
                        onMore = { menuTrack = track }
                    )
                }
            }
        }
    }
    menuTrack?.let { TrackMenu(it, vm, onDismiss = { menuTrack = null }) }
}

/** The first few of a kind, all of them once asked for. */
private fun <T : Any> LazyListScope.group(
    title: String,
    hits: List<T>,
    opened: Set<String>,
    onOpened: (Set<String>) -> Unit,
    key: (T) -> Any,
    row: @Composable (T) -> Unit
) {
    if (hits.isEmpty()) return
    val open = title in opened
    item(key = "h_$title") {
        GroupTitle(title, hits.size, GROUP_LIMIT, open) { onOpened(if (open) opened - title else opened + title) }
    }
    items(if (open) hits else hits.take(GROUP_LIMIT), key = { "${title}_${key(it)}" }) { row(it) }
}

private class Lately(val title: String, val songs: List<Track>)

/** What someone most likely came back for, or the newest songs when nothing has played yet. */
private fun beforeTyping(vm: FrostViewModel): Lately {
    val ids = vm.recent.take(BEFORE_TYPING)
    val wanted = ids.toHashSet()
    val byId = vm.tracks.filter { it.id in wanted }.associateBy { it.id }
    val played = ids.mapNotNull { byId[it] }
    if (played.isNotEmpty()) return Lately("Recently played", played)
    return Lately("Recently added", vm.tracks.sortedByDescending { it.addedAt }.take(BEFORE_TYPING))
}

/** Tells a screen reader how the results changed while focus stays in the field. */
@Composable
private fun Announce(results: SearchResults) {
    Box(
        Modifier
            .size(1.dp)
            .semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = if (results.total == 0) "Nothing found" else countOf(results.total, "result")
            }
    )
}

@Composable
private fun NothingFound(
    vm: FrostViewModel,
    results: SearchResults,
    modifier: Modifier,
    onClear: () -> Unit,
    onSettings: () -> Unit
) {
    val query = results.query
    val asked = if (query.length > 60) query.take(60).trimEnd() + "\u2026" else query
    val hidden = results.hidden
    // Scrolls, because a keyboard in landscape leaves very little height.
    EmptyNote(
        title = "Nothing found for \u201C$asked\u201D",
        body = when {
            hidden > 0 -> "${countOf(hidden, "match is", "matches are")} in a hidden folder. You can show it again in Settings."
            vm.minSeconds > 0 -> "Check the spelling or try fewer words. Songs shorter than ${vm.minSeconds} seconds are left out."
            else -> "Check the spelling or try fewer words."
        },
        actionLabel = if (hidden > 0) "Open settings" else "Clear search",
        modifier = modifier.verticalScroll(rememberScrollState()).padding(top = 40.dp, bottom = 24.dp),
        icon = Icons.Rounded.Search,
        onAction = if (hidden > 0) onSettings else onClear
    )
}
