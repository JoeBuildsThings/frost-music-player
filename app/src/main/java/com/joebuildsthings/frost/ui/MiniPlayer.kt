package com.joebuildsthings.frost.ui

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.ui.player.rememberPlayhead
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import com.joebuildsthings.frost.ui.theme.barHazeStyle
import com.joebuildsthings.frost.ui.theme.glassEdge
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import kotlin.math.abs
import kotlin.math.sign

/** The playing song, floating over the library. Tap to open the player, swipe to change song. */
@Composable
fun MiniPlayer(vm: FrostViewModel, hazeState: HazeState, padNav: Boolean, onOpen: () -> Unit) {
    val track = vm.current ?: return
    val shape = RoundedCornerShape(16.dp)
    val head = rememberPlayhead(vm, everyMs = 500L)
    val played = Accent
    val rest = Ink.copy(alpha = 0.14f)
    val swipe = remember { mutableFloatStateOf(0f) }
    Row(
        (if (padNav) Modifier.navigationBarsPadding() else Modifier)
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .clip(shape)
            .hazeEffect(state = hazeState, style = barHazeStyle())
            .glassEdge(shape)
            .drawWithContent {
                drawContent()
                // Along the bottom edge, stopping short of the round corners.
                val start = 16.dp.toPx()
                val end = size.width - start
                val y = size.height - 1.5.dp.toPx()
                val thick = 2.dp.toPx()
                drawLine(rest, Offset(start, y), Offset(end, y), thick, StrokeCap.Round)
                val at = start + (end - start) * head.fraction
                if (at > start) drawLine(played, Offset(start, y), Offset(at, y), thick, StrokeCap.Round)
            }
            .swipeToSkip(vm, swipe::floatValue, { swipe.floatValue = it })
            .clickable(onClickLabel = "Open player", onClick = onOpen)
            .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .weight(1f)
                .clipToBounds()
        ) {
            Row(
                Modifier.graphicsLayer {
                    translationX = swipe.floatValue
                    alpha = 1f - (abs(swipe.floatValue) / size.width).coerceIn(0f, 1f)
                },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Art(track.albumId, 128, Modifier.size(44.dp))
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                ) {
                    Text(track.title, color = Ink, style = FrostType.row, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (track.artist.isNotBlank()) {
                        Text(track.artist, color = InkMuted, style = FrostType.detail, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        IconAction(
            if (vm.playWhenReady) FrostIcons.Pause else FrostIcons.Play,
            if (vm.playWhenReady) "Pause" else "Play",
            { vm.togglePlay() },
            iconSize = 32.dp
        )
        IconAction(FrostIcons.SkipNext, "Next song", { vm.next() }, iconSize = 30.dp)
    }
}

/** A short swipe is enough: the song slides out one side and the new one comes in from the other. */
@Composable
private fun Modifier.swipeToSkip(vm: FrostViewModel, offset: () -> Float, move: (Float) -> Unit): Modifier {
    val enough = with(LocalDensity.current) { 56.dp.toPx() }
    return draggable(
        state = rememberDraggableState { move(offset() + it) },
        orientation = Orientation.Horizontal,
        onDragStopped = {
            val from = offset()
            if (abs(from) > enough) {
                val side = sign(from)
                animate(from, side * enough * 3f, animationSpec = tween(90)) { v, _ -> move(v) }
                if (side < 0f) vm.next() else vm.previous()
                animate(side * enough * -2f, 0f, animationSpec = tween(180)) { v, _ -> move(v) }
            } else {
                animate(from, 0f, animationSpec = tween(160)) { v, _ -> move(v) }
            }
        }
    )
}
