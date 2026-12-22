package com.joebuildsthings.frost.ui.player

import android.graphics.Bitmap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.ArtCache
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.ui.FrostIcons
import com.joebuildsthings.frost.ui.theme.AccentTint
import com.joebuildsthings.frost.ui.theme.GlassShadow
import com.joebuildsthings.frost.ui.theme.InkMuted
import com.joebuildsthings.frost.ui.theme.PanelSurface
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val GLIDE_MS = 320

/** How long the player gets to take up a swipe before the covers go back to what is playing. */
private const val ANSWER_MS = 600L

/** The queue seen by the pager, with the songs that go with it. */
private class Shown(val deck: Deck, val tracks: List<Track>)

/** The covers of the queue, side by side in playing order. Swiping to one plays it. */
@Composable
internal fun CoverPager(vm: FrostViewModel, maxCover: Dp, sideGap: Dp, modifier: Modifier = Modifier) {
    val queue = vm.queue
    val index = vm.queueIndex
    val order = playOrder(vm)
    val repeats = vm.repeatMode == Player.REPEAT_MODE_ALL
    // Only a deck of unknown neighbours is built around the current song.
    val latest = remember(queue, order, repeats, if (order == null) index else 0) {
        Shown(deckOf(queue.map { it.id }, order, index, repeats), queue)
    }
    var touched by remember { mutableStateOf(false) }
    // A queue that changes under the finger waits for it to lift, or the cover would be torn away.
    val held = remember { arrayOf(latest) }
    if (!touched) held[0] = latest
    val shown = held[0]
    val deck = shown.deck
    val home = deck.pageOf(index)
    if (home < 0 && !touched) return

    // A different queue gets a new pager that starts on the playing song, all in one frame.
    // Moving the old one would show a wrong cover on the way.
    key(deck) {
        val pager = remember { PagerState(currentPage = home.coerceAtLeast(0)) { deck.pages.size } }
        val current by rememberUpdatedState(index)

        LaunchedEffect(pager) {
            pager.interactionSource.interactions.collect {
                when (it) {
                    is DragInteraction.Start -> touched = true
                    is DragInteraction.Stop, is DragInteraction.Cancel -> touched = false
                }
            }
        }
        LaunchedEffect(pager) {
            keepInStep(pager, deck, { current }) { page -> playPage(vm, deck, page) }
        }

        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = sideGap),
            pageSpacing = sideGap + 8.dp,
            // Keeps the covers on both sides loaded before they are swiped to.
            beyondViewportPageCount = 1,
            modifier = modifier
                .fillMaxSize()
                .semantics { contentDescription = "Album cover" }
        ) { page ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Cover(
                    shown.tracks.getOrNull(deck.pages[page])?.albumId,
                    Modifier
                        .sizeIn(maxWidth = maxCover, maxHeight = maxCover)
                        .padding(vertical = 8.dp)
                        .aspectRatio(1f)
                )
            }
        }
    }
}

/**
 * The queue in the order it will play, or null when that is not known. The player keeps a
 * shuffled order of its own that the view model does not pass on yet.
 */
private fun playOrder(vm: FrostViewModel): List<Int>? = if (vm.shuffle) null else vm.queue.indices.toList()

/**
 * Plays the song on [page] without waking a paused player. The view model can only jump to a song
 * by starting it, so a paused queue is walked there, which also gets the order right in shuffle.
 */
private fun playPage(vm: FrostViewModel, deck: Deck, page: Int) {
    val index = deck.pages[page]
    if (index != UNKNOWN && vm.playWhenReady) {
        vm.jumpTo(index)
        return
    }
    val steps = page - deck.pageOf(vm.queueIndex)
    repeat(abs(steps)) {
        if (steps > 0) {
            vm.next()
        } else {
            // Further in, "previous" would only go back to the start of the same song.
            vm.seekTo(0L)
            vm.previous()
        }
    }
}

/**
 * Keeps covers and player on the same song, in both directions, for as long as the pager lives.
 * It only ever acts while the covers are at rest, so it never fights a finger.
 */
private suspend fun keepInStep(pager: PagerState, deck: Deck, current: () -> Int, play: (page: Int) -> Unit) {
    var agreed = pager.currentPage
    while (true) {
        pager.awaitRest()
        val shown = pager.currentPage
        val now = current()
        when (val step = nextStep(deck, shown, agreed, now)) {
            Step.Stay -> {
                agreed = shown
                if (pager.currentPageOffsetFraction != 0f) pager.scrollToPage(shown)
                snapshotFlow { pager.isScrollInProgress || pager.currentPage != shown || current() != now }.first { it }
            }
            is Step.Follow -> {
                agreed = step.page
                val arrived = pager.go(step) { current() != now }
                // The player moved on halfway: set off again from here, this is not a swipe.
                if (!arrived) agreed = pager.currentPage
            }
            is Step.Play -> {
                agreed = shown
                play(shown)
                withTimeoutOrNull(ANSWER_MS) { snapshotFlow { current() }.first { it != now } }
            }
        }
    }
}

/** False when [stale] became true on the way. A finger landing on the covers also ends it, as arrived. */
private suspend fun PagerState.go(step: Step.Follow, stale: () -> Boolean): Boolean = coroutineScope {
    val move = launch {
        if (step.glide) animateScrollToPage(step.page, animationSpec = tween(GLIDE_MS)) else scrollToPage(step.page)
    }
    var arrived = true
    val watch = launch {
        snapshotFlow { stale() }.first { it }
        arrived = false
        move.cancel()
    }
    move.join()
    watch.cancel()
    arrived
}

private suspend fun PagerState.awaitRest() {
    while (true) {
        snapshotFlow { isScrollInProgress }.first { !it }
        // Between the finger lifting and the covers settling there is a moment without any scroll.
        repeat(2) { withFrameNanos { } }
        if (!isScrollInProgress) return
    }
}

private const val COVER_PX = 720

/** Sizes other screens leave in the cache, sharpest first. */
private val CachedSizes = listOf(COVER_PX, 512, 360, 320, 128, 96)

/**
 * A whole cover, straight away: whatever size is at hand shows first and the sharp one takes its
 * place. A cover that is not square keeps its shape instead of losing its sides.
 */
@Composable
internal fun Cover(albumId: Long?, modifier: Modifier) {
    val context = LocalContext.current
    val id = albumId ?: 0L
    var art by remember(id) { mutableStateOf<Bitmap?>(CachedSizes.firstNotNullOfOrNull { ArtCache.peek(id, it) }) }
    var missing by remember(id) { mutableStateOf(id <= 0L) }
    LaunchedEffect(id) {
        if (id <= 0L) return@LaunchedEffect
        val sharp = withContext(Dispatchers.IO) { ArtCache.load(context, id, COVER_PX) }
        if (sharp != null) art = sharp else missing = art == null
    }
    val shape = RoundedCornerShape(20.dp)
    val shadow = GlassShadow
    Box(
        modifier
            .shadow(12.dp, shape, ambientColor = shadow, spotColor = shadow)
            .clip(shape)
            .background(PanelSurface.copy(alpha = 1f))
            .background(AccentTint),
        contentAlignment = Alignment.Center
    ) {
        val bitmap = art
        if (bitmap != null) {
            val nearlySquare = abs(bitmap.width - bitmap.height) * 33 <= maxOf(bitmap.width, bitmap.height)
            Image(
                bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                contentDescription = null,
                contentScale = if (nearlySquare) ContentScale.Crop else ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else if (missing) {
            Icon(
                FrostIcons.MusicNote,
                contentDescription = null,
                tint = InkMuted,
                modifier = Modifier
                    .fillMaxWidth(0.28f)
                    .aspectRatio(1f)
            )
        }
    }
}
