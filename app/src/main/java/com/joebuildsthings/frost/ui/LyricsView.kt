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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.LyricsState
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.lyrics.LyricLine
import com.joebuildsthings.frost.lyrics.Lrc
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import kotlin.math.abs
import kotlinx.coroutines.delay

/** After the user scrolls the lyrics by hand, follow the song again after this long. */
private const val BROWSE_HOLD_MS = 3_500L

/**
 * Lyrics for the song playing. Timed lyrics follow the music: the line being sung is sharp
 * and bright, lines ahead sit softly blurred and lines already sung dim. Tapping a line plays
 * from it. Scrolling by hand clears the blur so the whole song can be read.
 */
@Composable
fun LyricsPanel(vm: FrostViewModel, track: Track?, modifier: Modifier = Modifier) {
    LaunchedEffect(track?.id, vm.onlineLyrics) { vm.loadLyrics(track) }

    AnimatedContent(
        targetState = vm.lyrics,
        transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(200)) },
        contentKey = { it::class },
        label = "lyrics",
        modifier = modifier.fillMaxSize()
    ) { state ->
        when (state) {
            LyricsState.Idle -> LyricsNote("Nothing playing", null, null)
            LyricsState.Loading -> LyricsLoading()
            is LyricsState.Ready -> {
                val lyrics = state.lyrics
                when {
                    lyrics.isSynced -> SyncedLyrics(vm, lyrics.synced)
                    lyrics.plain.isNotEmpty() -> PlainLyrics(lyrics.plain)
                    else -> LyricsNote("Instrumental", null, null)
                }
            }
            LyricsState.Missing -> LyricsNote("No lyrics found", "Search again") { vm.loadLyrics(track, force = true) }
            LyricsState.Offline -> LyricsNote("Lyrics unavailable offline", "Try again") { vm.loadLyrics(track, force = true) }
            LyricsState.Disabled -> LyricsNote("Online lyrics are off", "Turn on") { vm.updateOnlineLyrics(true) }
        }
    }
}

@Composable
private fun SyncedLyrics(vm: FrostViewModel, lines: List<LyricLine>) {
    val listState = rememberLazyListState()
    var position by remember { mutableLongStateOf(vm.positionMs()) }
    var lastDrag by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val reduceMotion = animationsOff()

    LaunchedEffect(lines) {
        while (true) {
            position = vm.positionMs()
            now = System.currentTimeMillis()
            delay(if (vm.isPlaying) 80L else 400L)
        }
    }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect {
            if (it is DragInteraction.Start || it is DragInteraction.Stop || it is DragInteraction.Cancel) {
                lastDrag = System.currentTimeMillis()
            }
        }
    }

    val active = Lrc.activeIndex(lines, position)
    val browsing = now - lastDrag < BROWSE_HOLD_MS

    // Jump straight to the right line when the view opens, then glide from line to line.
    var placed by remember { mutableIntStateOf(-2) }
    LaunchedEffect(active, browsing) {
        if (browsing) return@LaunchedEffect
        val target = active.coerceAtLeast(0)
        if (placed == -2 || reduceMotion) listState.scrollToItem(target) else listState.animateScrollToItem(target)
        placed = target
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val topPad = maxHeight * 0.28f
        val bottomPad = maxHeight * 0.62f
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = topPad, bottom = bottomPad),
            modifier = Modifier
                .fillMaxSize()
                .edgeFade()
        ) {
            itemsIndexed(lines, key = { i, l -> "${l.timeMs}_$i" }) { index, line ->
                LyricRow(
                    text = line.text,
                    distance = if (active < 0) index + 1 else index - active,
                    browsing = browsing,
                    reduceMotion = reduceMotion,
                    onClick = {
                        vm.seekTo(line.timeMs)
                        lastDrag = 0L
                    }
                )
            }
            item(key = "source") { LyricsSource() }
        }
    }
}

@Composable
private fun LyricRow(text: String, distance: Int, browsing: Boolean, reduceMotion: Boolean, onClick: () -> Unit) {
    val current = distance == 0
    val targetAlpha = when {
        browsing -> if (current) 1f else 0.72f
        current -> 1f
        distance < 0 -> 0.42f
        else -> (0.6f - 0.1f * (distance - 1)).coerceAtLeast(0.22f)
    }
    val targetBlur = if (browsing || current || reduceMotion) 0f else minOf(abs(distance), 4) * 1.4f
    val spec = tween<Float>(if (reduceMotion) 0 else 450)
    val alpha by animateFloatAsState(targetAlpha, spec, label = "lineAlpha")
    val blur by animateFloatAsState(targetBlur, spec, label = "lineBlur")
    val scale by animateFloatAsState(if (current) 1f else 0.94f, spec, label = "lineScale")

    Text(
        text = text.ifBlank { "• • •" },
        color = Ink,
        fontSize = 26.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClickLabel = "Play from this line", onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp)
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
            .blur(blur.dp, BlurredEdgeTreatment.Unbounded)
    )
}

@Composable
private fun PlainLyrics(lines: List<String>) {
    LazyColumn(
        contentPadding = PaddingValues(top = 24.dp, bottom = 120.dp),
        modifier = Modifier
            .fillMaxSize()
            .edgeFade()
    ) {
        item(key = "note") {
            Text(
                "Not synced",
                color = InkMuted,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 12.dp)
            )
        }
        itemsIndexed(lines) { _, line ->
            if (line.isEmpty()) {
                Spacer(Modifier.height(18.dp))
            } else {
                Text(
                    line,
                    color = Ink,
                    fontSize = 22.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .entering(rememberEntrance())
                        .padding(vertical = 4.dp)
                )
            }
        }
        item(key = "source") { LyricsSource() }
    }
}

@Composable
private fun LyricsSource() {
    Text(
        "Lyrics from LRCLIB",
        color = InkMuted,
        fontSize = 12.sp,
        modifier = Modifier.padding(top = 28.dp)
    )
}

/** Placeholder lines with the frost sweep while lyrics load. */
@Composable
private fun LyricsLoading() {
    val bar = frostSweepBrush()
    val widths = listOf(0.82f, 0.64f, 0.9f, 0.5f, 0.74f, 0.58f)
    Column(
        Modifier
            .fillMaxSize()
            .padding(top = 48.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        widths.forEachIndexed { i, w ->
            Box(
                Modifier
                    .entering(rememberEntrance())
                    .fillMaxWidth(w)
                    .height(22.dp)
                    .graphicsLayer { alpha = 1f - i * 0.12f }
                    .clip(RoundedCornerShape(11.dp))
                    .background(bar)
            )
        }
    }
}

@Composable
private fun LyricsNote(title: String, action: String?, onAction: (() -> Unit)?) {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            title,
            color = Ink,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() }
        )
        if (action != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            GhostButton(action, onAction)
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
