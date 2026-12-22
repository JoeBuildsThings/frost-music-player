package com.joebuildsthings.frost.ui.queue

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.ui.Art
import com.joebuildsthings.frost.ui.EqBars
import com.joebuildsthings.frost.ui.FrostIcons
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import com.joebuildsthings.frost.ui.theme.PanelSurface
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val HandleWidth = 56.dp
private val EdgeZone = 88.dp

/** Pixels per second at the very edge, in dp. Crosses a screenful in about half a second. */
private const val EDGE_SCROLL_DP = 1400f

/** What the list asks of the player. Indexes are places in the queue as the player stores it. */
internal class QueueCalls(
    /** Brings the list up to date with the player, called before an index is worked out. */
    val refresh: () -> Unit,
    val onTap: (Int) -> Unit,
    val onMove: (from: Int, to: Int) -> Unit,
    val onRemove: (Int) -> Unit
)

/**
 * The queue itself. Touches on the handles are taken here, around the list and ahead of it, so neither the
 * list nor the sheet scrolls along, and a drag outlives the row it started on when that scrolls away.
 */
@Composable
internal fun QueueList(
    state: QueueListState,
    playing: Boolean,
    arrangeable: Boolean,
    calls: QueueCalls,
    modifier: Modifier = Modifier,
    bottomPad: PaddingValues = PaddingValues(bottom = 8.dp)
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val latest by rememberUpdatedState(calls)
    var settling by remember { mutableStateOf<Job?>(null) }
    /** Runs [act] with the current place of the row that has [key], if it is still queued. */
    fun withRow(key: Long, act: (Int) -> Unit) {
        latest.refresh()
        state.indexOf(key).takeIf { it >= 0 }?.let(act)
    }
    val remove = { key: Long ->
        withRow(key) {
            state.removeAt(it)
            latest.onRemove(it)
        }
    }
    val step = { key: Long, by: Int ->
        withRow(key) {
            if (it + by in state.entries.indices) {
                state.shift(it, it + by)
                latest.onMove(it, it + by)
            }
        }
    }

    val dragging = state.held != null
    LaunchedEffect(dragging) {
        if (!dragging) return@LaunchedEffect
        val zone = with(density) { EdgeZone.toPx() }
        val full = with(density) { EDGE_SCROLL_DP.dp.toPx() }
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val height = state.list.layoutInfo.viewportSize.height.toFloat()
            val speed = edgeSpeed(state.fingerY, height, zone) * full
            if (speed != 0f) state.list.dispatchRawDelta(speed * (now - last) / 1_000_000_000f)
            if (state.retarget()) haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            last = now
        }
    }

    Box(
        modifier
            .clipToBounds()
            .pointerInput(state, arrangeable, rtl) {
                if (!arrangeable) return@pointerInput
                dragByHandle(
                    onHandle = { x -> if (rtl) x <= HandleWidth.toPx() else x >= size.width - HandleWidth.toPx() },
                    onLift = { y ->
                        settling?.cancel()
                        state.lift(y).also { lifted ->
                            if (lifted) {
                                // Stops a fling that is still running under the finger.
                                scope.launch { state.list.scroll(MutatePriority.PreventUserInput) {} }
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }
                    },
                    onDrag = { y ->
                        if (state.follow(y)) haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                    },
                    onEnd = { dropped ->
                        if (dropped) {
                            latest.refresh()
                            state.release()?.let { latest.onMove(it.from, it.to) }
                        } else {
                            state.cancel()
                        }
                        settling = scope.launch {
                            // One frame lets a cancelled drag put the rows back before asking where this one goes.
                            withFrameNanos { }
                            state.restingTop()?.let { rest ->
                                animate(state.floatingTop, rest, animationSpec = tween(160)) { y, _ -> state.floatingTop = y }
                            }
                            state.land()
                        }
                    }
                )
            }
    ) {
        val held = state.held
        val entries = state.entries
        val at = { position: Int -> if (held == null) position else sourceIndex(position, held.from, held.to) }
        LazyColumn(Modifier.fillMaxSize(), state = state.list, contentPadding = bottomPad) {
            items(count = entries.size, key = { entries[at(it)].key }) { position ->
                val index = at(position)
                val entry = entries[index]
                Swipeable(
                    onRemove = { remove(entry.key) },
                    modifier = Modifier
                        .animateItem(
                            fadeInSpec = null,
                            placementSpec = spring(stiffness = Spring.StiffnessMedium, visibilityThreshold = IntOffset(1, 1)),
                            fadeOutSpec = null
                        )
                        .graphicsLayer { alpha = if (state.floating?.key == entry.key) 0f else 1f }
                ) {
                    QueueRow(
                        track = entry.track,
                        current = index == state.playingIndex,
                        playing = playing,
                        passed = arrangeable && index < state.playingIndex,
                        handle = arrangeable,
                        modifier = Modifier
                            .semantics {
                                customActions = rowActions(
                                    up = arrangeable && index > 0,
                                    down = arrangeable && index < entries.lastIndex,
                                    onStep = { step(entry.key, it) },
                                    onRemove = { remove(entry.key) }
                                )
                            }
                            .clickable(onClickLabel = if (index == state.playingIndex && playing) "Pause" else "Play") {
                                withRow(entry.key, latest.onTap)
                            }
                    )
                }
            }
        }

        state.floating?.let { entry ->
            val shape = RoundedCornerShape(16.dp)
            Box(
                Modifier
                    .offset { IntOffset(0, state.floatingTop.roundToInt()) }
                    .clearAndSetSemantics { }
            ) {
                Box(
                    Modifier
                        .matchParentSize()
                        .padding(horizontal = 8.dp)
                        .shadow(12.dp, shape)
                        .background(liftedSurface(PanelSurface, Ink), shape)
                )
                QueueRow(
                    track = entry.track,
                    current = entries.getOrNull(state.playingIndex)?.key == entry.key,
                    playing = playing,
                    passed = false,
                    handle = true,
                    modifier = Modifier
                )
            }
        }
    }
}

private fun rowActions(up: Boolean, down: Boolean, onStep: (Int) -> Unit, onRemove: () -> Unit) = buildList {
    if (up) add(CustomAccessibilityAction("Move up") { onStep(-1); true })
    if (down) add(CustomAccessibilityAction("Move down") { onStep(1); true })
    add(CustomAccessibilityAction("Remove") { onRemove(); true })
}

/** Follows one finger that comes down on a handle, from the first touch and before anything else sees it. */
private suspend fun PointerInputScope.dragByHandle(
    onHandle: (x: Float) -> Boolean,
    onLift: (y: Float) -> Boolean,
    onDrag: (y: Float) -> Unit,
    onEnd: (dropped: Boolean) -> Unit
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    if (!onHandle(down.position.x) || !onLift(down.position.y)) return@awaitEachGesture
    down.consume()
    var dropped = false
    try {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val finger = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!finger.pressed) {
                // The system reports a taken away gesture as a lift that is already consumed.
                dropped = !finger.isConsumed
                event.changes.forEach { it.consume() }
                break
            }
            event.changes.forEach { it.consume() }
            onDrag(finger.position.y)
        }
    } finally {
        onEnd(dropped)
    }
}

/** Share of the width a row has to travel before letting go removes it. */
private const val SWIPE_AWAY = 0.35f

/** Slides aside to remove a row. What waits underneath says so. */
@Composable
private fun Swipeable(onRemove: () -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    var shift by remember { mutableFloatStateOf(0f) }
    var width by remember { mutableIntStateOf(1) }
    val haptic = LocalHapticFeedback.current
    val drag = rememberDraggableState { delta ->
        val before = abs(shift) > width * SWIPE_AWAY
        shift += delta
        if (abs(shift) > width * SWIPE_AWAY != before) {
            haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        }
    }
    val flick = with(LocalDensity.current) { 900.dp.toPx() }
    Box(
        modifier
            .fillMaxWidth()
            .onSizeChanged { width = it.width }
            .draggable(
                state = drag,
                orientation = Orientation.Horizontal,
                onDragStopped = { speed ->
                    val far = abs(shift) > width * SWIPE_AWAY
                    val flicked = abs(speed) > flick && speed * shift > 0f && abs(shift) > width * 0.1f
                    if (far || flicked) {
                        animate(shift, if (shift < 0f) -width.toFloat() else width.toFloat(), speed, tween(160)) { x, _ -> shift = x }
                        onRemove()
                    } else {
                        animate(shift, 0f, animationSpec = tween(180)) { x, _ -> shift = x }
                    }
                }
            )
    ) {
        val moved by remember { derivedStateOf { shift != 0f } }
        if (moved) {
            val left by remember { derivedStateOf { shift > 0f } }
            val ready by remember { derivedStateOf { abs(shift) > width * SWIPE_AWAY } }
            Row(
                Modifier
                    .matchParentSize()
                    .background(Ink.copy(alpha = if (ready) 0.16f else 0.08f))
                    .padding(horizontal = 24.dp)
                    .clearAndSetSemantics { },
                horizontalArrangement = if (left) Arrangement.Absolute.Left else Arrangement.Absolute.Right,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = null, tint = Ink, modifier = Modifier.size(24.dp))
                Text("Remove", color = Ink, style = FrostType.button, modifier = Modifier.padding(start = 8.dp))
            }
        }
        Box(
            Modifier
                .graphicsLayer { translationX = shift }
                .background(if (moved) PanelSurface.copy(alpha = 1f) else Color.Transparent)
        ) { content() }
    }
}

@Composable
private fun QueueRow(
    track: Track,
    current: Boolean,
    playing: Boolean,
    passed: Boolean,
    handle: Boolean,
    modifier: Modifier
) {
    val panel = PanelSurface
    val accent = Accent
    val ink = Ink
    // The lifted row is the lightest or darkest the title ever sits on, so it sets the bar for both.
    val titleAccent = remember(panel, accent, ink) { readableOn(liftedSurface(panel, ink), accent, ink) }
    Row(
        modifier
            .fillMaxWidth()
            .semantics { if (current) stateDescription = if (playing) "Playing" else "Paused" }
            .padding(start = 20.dp, end = if (handle) 4.dp else 20.dp)
            .heightIn(min = 64.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(48.dp)) {
            Art(track.albumId, 128, Modifier.fillMaxSize())
            if (current) {
                Box(
                    Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x8C000000)),
                    contentAlignment = Alignment.Center
                ) { EqBars(playing) }
            }
        }
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                track.title,
                color = if (current) titleAccent else if (passed) InkMuted else Ink,
                style = if (current) FrostType.row.copy(fontWeight = FontWeight.Bold) else FrostType.row,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (track.artist.isNotEmpty()) {
                Text(
                    track.artist,
                    color = InkMuted,
                    style = FrostType.detail,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (handle) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(FrostIcons.DragHandle, contentDescription = null, tint = InkMuted, modifier = Modifier.size(24.dp))
            }
        }
    }
}
