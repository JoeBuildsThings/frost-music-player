package com.joebuildsthings.frost.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.LyricsState
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.lyrics.Lrc
import com.joebuildsthings.frost.lyrics.LyricLine
import com.joebuildsthings.frost.lyrics.LyricsOrigin
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** After the listener scrolls the lyrics by hand, follow the song again after this long. */
private const val BROWSE_HOLD_MS = 3_500L

/** How far the lines around the current one step back. Large bold text stays above 3:1 on every theme. */
internal const val QUIET_LINE = 0.6f

/**
 * Lyrics for the song playing. Timed lyrics follow the music with the current line bright and
 * the rest quieter; tapping a line plays from it.
 */
@Composable
fun LyricsPanel(vm: FrostViewModel, track: Track?, modifier: Modifier = Modifier) {
    LaunchedEffect(track?.id, vm.onlineLyrics) { vm.loadLyrics(track) }

    AnimatedContent(
        targetState = vm.lyrics,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
        label = "lyrics",
        modifier = modifier.fillMaxSize()
    ) { state ->
        when (state) {
            LyricsState.Idle -> LyricsNote("No lyrics yet", "Play a song and its lyrics show up here.")
            LyricsState.Loading -> LyricsLoading()
            is LyricsState.Ready -> {
                val lyrics = state.lyrics
                when {
                    lyrics.isSynced -> SyncedLyrics(vm, lyrics.synced, lyrics.origin)
                    lyrics.plain.isNotEmpty() -> PlainLyrics(lyrics.plain, lyrics.origin)
                    else -> LyricsNote("No words in this one", "This song is instrumental.")
                }
            }
            LyricsState.Missing ->
                LyricsNote("No lyrics found", "Nobody has added lyrics for this song yet.", "Search again") {
                    vm.loadLyrics(track, force = true)
                }
            LyricsState.Offline ->
                LyricsNote("Could not get the lyrics", "Check your connection.", "Try again") {
                    vm.loadLyrics(track, force = true)
                }
            LyricsState.Disabled ->
                LyricsNote("Online lyrics are off", "Frost can look up lyrics on the internet.", "Turn on") {
                    vm.updateOnlineLyrics(true)
                }
        }
    }
}

@Composable
private fun SyncedLyrics(vm: FrostViewModel, lines: List<LyricLine>, origin: LyricsOrigin) {
    val listState = rememberLazyListState()
    var active by remember(lines) { mutableIntStateOf(Lrc.activeIndex(lines, vm.positionMs())) }
    var browsing by remember { mutableStateOf(false) }
    val reduceMotion = animationsOff()
    val owner = LocalLifecycleOwner.current

    LaunchedEffect(lines, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                active = Lrc.activeIndex(lines, vm.positionMs())
                delay(if (vm.isPlaying) 80L else 400L)
            }
        }
    }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collectLatest {
            if (it is DragInteraction.Start) browsing = true
            if (it is DragInteraction.Stop || it is DragInteraction.Cancel) {
                delay(BROWSE_HOLD_MS)
                browsing = false
            }
        }
    }

    // Jump straight to the right line when the view opens, then glide from line to line.
    var placed by remember(lines) { mutableStateOf(false) }
    LaunchedEffect(lines, active, browsing) {
        if (browsing) return@LaunchedEffect
        val target = active.coerceAtLeast(0)
        if (placed && !reduceMotion) listState.animateScrollToItem(target) else listState.scrollToItem(target)
        placed = true
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = maxHeight * 0.3f, bottom = maxHeight * 0.6f),
            modifier = Modifier
                .fillMaxSize()
                .edgeFade()
        ) {
            itemsIndexed(lines) { index, line ->
                LyricRow(line.text, current = index == active) {
                    vm.seekTo(line.timeMs)
                    active = index
                    browsing = false
                }
            }
            item(key = "source") { LyricsSource(origin) }
        }
    }
}

@Composable
private fun LyricRow(text: String, current: Boolean, onClick: () -> Unit) {
    val strength by animateFloatAsState(if (current) 1f else QUIET_LINE, tween(220), label = "line")
    val pause = text.isBlank()
    Text(
        text = if (pause) "\u266A" else text,
        color = Ink,
        style = FrostType.lyric,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClickLabel = "Play from this line", onClick = onClick)
            .semantics {
                selected = current
                if (pause) contentDescription = "Music without words"
            }
            .padding(vertical = 8.dp)
            .graphicsLayer { alpha = strength }
    )
}

@Composable
private fun PlainLyrics(lines: List<String>, origin: LyricsOrigin) {
    LazyColumn(
        contentPadding = PaddingValues(vertical = 32.dp),
        modifier = Modifier
            .fillMaxSize()
            .edgeFade()
    ) {
        itemsIndexed(lines) { _, line ->
            if (line.isEmpty()) {
                Spacer(Modifier.height(20.dp))
            } else {
                Text(line, color = Ink, style = FrostType.section, modifier = Modifier.padding(vertical = 4.dp))
            }
        }
        item(key = "note") {
            Text(
                "These lyrics have no timing, so they do not follow the song.",
                color = InkMuted,
                style = FrostType.detail,
                modifier = Modifier.padding(top = 28.dp)
            )
        }
        item(key = "source") { LyricsSource(origin) }
    }
}

@Composable
private fun LyricsSource(origin: LyricsOrigin) {
    val text = if (origin == LyricsOrigin.FILE) "Lyrics from your music files" else "Lyrics from LRCLIB"
    Text(text, color = InkMuted, style = FrostType.detail, modifier = Modifier.padding(top = 12.dp))
}

/** Placeholder lines while lyrics load. */
@Composable
private fun LyricsLoading() {
    val bar = frostSweepBrush()
    val widths = listOf(0.82f, 0.64f, 0.9f, 0.5f, 0.74f, 0.58f)
    Column(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .semantics { contentDescription = "Loading lyrics" }
            .padding(top = 40.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        widths.forEachIndexed { i, w ->
            Box(
                Modifier
                    .fillMaxWidth(w)
                    .height(22.dp)
                    .graphicsLayer { alpha = 1f - i * 0.14f }
                    .clip(RoundedCornerShape(8.dp))
                    .background(bar)
            )
        }
    }
}

@Composable
private fun LyricsNote(title: String, body: String, action: String? = null, onAction: () -> Unit = {}) {
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            // When it all fits, leave drags alone so the player can still be pulled down.
            Modifier.verticalScroll(scroll, enabled = scroll.maxValue > 0),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                title,
                color = Ink,
                style = FrostType.sheet,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() }
            )
            Text(body, color = InkMuted, style = FrostType.body, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
            if (action != null) {
                Spacer(Modifier.height(16.dp))
                GhostButton(action, onAction)
            }
        }
    }
}

/** Fades the top and bottom edges so lines dissolve into the page instead of being cut. */
private fun Modifier.edgeFade(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            Brush.verticalGradient(
                0f to Color.Transparent,
                0.1f to Color.Black,
                0.86f to Color.Black,
                1f to Color.Transparent
            ),
            blendMode = BlendMode.DstIn
        )
    }
