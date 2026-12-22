package com.joebuildsthings.frost.ui.library

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import com.joebuildsthings.frost.ui.theme.PanelSurface
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/** Below this many screens of rows a thumb is only in the way. */
private const val LONG_LIST_SCREENS = 3f
private const val LINGER_MS = 1_400L
private val Grab = 48.dp

/** What the scroller needs to know of a list or grid. Positions are counted in rows, fractions included. */
internal class RowsView(val first: Float, val total: Int, val shown: Float) {
    private val room: Float get() = (total - shown).coerceAtLeast(0f)
    val isLong: Boolean get() = shown > 0f && total / shown >= LONG_LIST_SCREENS
    val progress: Float get() = if (room == 0f) 0f else (first / room).coerceIn(0f, 1f)
    fun rowAt(progress: Float): Float = progress * room
}

internal interface Rows {
    fun view(): RowsView
    val moving: Boolean
    fun jump(row: Float)
    /** The item that ends up beside the thumb. */
    fun itemAt(progress: Float): Int
}

private class ListRows(private val state: LazyListState) : Rows {
    override val moving get() = state.isScrollInProgress
    private fun rowHeight(): Float {
        val items = state.layoutInfo.visibleItemsInfo
        return if (items.isEmpty()) 0f else items.sumOf { it.size }.toFloat() / items.size
    }

    override fun view(): RowsView {
        val info = state.layoutInfo
        val height = rowHeight()
        if (height <= 0f) return RowsView(0f, 0, 0f)
        val room = info.viewportSize.height - info.beforeContentPadding - info.afterContentPadding
        return RowsView(
            state.firstVisibleItemIndex + state.firstVisibleItemScrollOffset / height,
            info.totalItemsCount,
            room / height
        )
    }

    override fun jump(row: Float) =
        state.requestScrollToItem(row.toInt(), ((row - row.toInt()) * rowHeight()).roundToInt())

    override fun itemAt(progress: Float): Int = (progress * (state.layoutInfo.totalItemsCount - 1)).roundToInt()
}

private class GridRows(private val state: LazyGridState) : Rows {
    override val moving get() = state.isScrollInProgress
    private val columns get() = state.layoutInfo.maxSpan.coerceAtLeast(1)
    private fun rowHeight(): Float {
        val info = state.layoutInfo
        return (info.visibleItemsInfo.firstOrNull()?.size?.height ?: return 0f).toFloat() + info.mainAxisItemSpacing
    }

    override fun view(): RowsView {
        val info = state.layoutInfo
        val height = rowHeight()
        if (height <= 0f) return RowsView(0f, 0, 0f)
        val room = info.viewportSize.height - info.beforeContentPadding - info.afterContentPadding
        return RowsView(
            state.firstVisibleItemIndex / columns + state.firstVisibleItemScrollOffset / height,
            (info.totalItemsCount + columns - 1) / columns,
            room / height
        )
    }

    override fun jump(row: Float) =
        state.requestScrollToItem(row.toInt() * columns, ((row - row.toInt()) * rowHeight()).roundToInt())

    override fun itemAt(progress: Float): Int = (progress * (state.layoutInfo.totalItemsCount - 1)).roundToInt()
}

@Composable
internal fun FastScroll(state: LazyListState, topPad: Dp, bottomPad: Dp, labelAt: ((Int) -> String?)?, content: @Composable BoxScope.() -> Unit) =
    FastScroll(remember(state) { ListRows(state) }, topPad, bottomPad, labelAt, content)

@Composable
internal fun FastScroll(state: LazyGridState, topPad: Dp, bottomPad: Dp, labelAt: ((Int) -> String?)?, content: @Composable BoxScope.() -> Unit) =
    FastScroll(remember(state) { GridRows(state) }, topPad, bottomPad, labelAt, content)

/**
 * Wraps a list with a thumb that shows while it moves. The finger is watched here, above the
 * list, and only a vertical drag that starts on the thumb is taken: a tap in the same spot still
 * reaches the row or its more button.
 */
@Composable
private fun FastScroll(
    rows: Rows,
    topPad: Dp,
    bottomPad: Dp,
    labelAt: ((Int) -> String?)?,
    content: @Composable BoxScope.() -> Unit
) {
    var dragging by remember { mutableStateOf(false) }
    var held by remember { mutableFloatStateOf(0f) }
    var shown by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val label by rememberUpdatedState(labelAt)
    val top by rememberUpdatedState(topPad)
    val bottom by rememberUpdatedState(bottomPad)
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val moving = rows.moving

    LaunchedEffect(moving, dragging) {
        if (moving || dragging) {
            shown = true
        } else {
            delay(LINGER_MS)
            shown = false
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(rows, ltr) {
                val grab = Grab.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (!shown) return@awaitEachGesture
                    val view = rows.view()
                    val run = size.height - top.toPx() - bottom.toPx() - grab
                    val fromEnd = if (ltr) size.width - down.position.x else down.position.x
                    val onThumb = down.position.y - top.toPx() - view.progress * run
                    if (!view.isLong || run <= 0f || fromEnd > grab || onThumb !in 0f..grab) return@awaitEachGesture

                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) break
                        val moved = change.position - down.position
                        if (!dragging) {
                            if (abs(moved.x) > viewConfiguration.touchSlop) break
                            if (abs(moved.y) <= viewConfiguration.touchSlop) continue
                            held = view.progress
                            dragging = true
                        }
                        change.consume()
                        val before = label?.invoke(rows.itemAt(held))
                        held = ((change.position.y - top.toPx() - onThumb) / run).coerceIn(0f, 1f)
                        if (label?.invoke(rows.itemAt(held)) != before) {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        }
                        rows.jump(rows.view().rowAt(held))
                    }
                    dragging = false
                }
            }
    ) {
        content()
        Thumb(rows, shown, dragging, { if (dragging) held else rows.view().progress }, topPad, bottomPad, labelAt)
    }
}

@Composable
private fun BoxScope.Thumb(
    rows: Rows,
    shown: Boolean,
    dragging: Boolean,
    progress: () -> Float,
    topPad: Dp,
    bottomPad: Dp,
    labelAt: ((Int) -> String?)?
) {
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(180), label = "thumb")
    val width by animateDpAsState(if (dragging) 8.dp else 4.dp, tween(140), label = "thumbWidth")
    Box(
        Modifier
            .fillMaxSize()
            .padding(top = topPad, bottom = bottomPad)
            .graphicsLayer { this.alpha = if (rows.view().isLong) alpha else 0f }
            .clearAndSetSemantics { }
    ) {
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offsetInTrack(progress)
                .size(Grab),
            contentAlignment = Alignment.CenterEnd
        ) {
            Box(
                Modifier
                    .padding(end = 4.dp)
                    .size(width, Grab)
                    .background(if (dragging) Accent else InkMuted, CircleShape)
            )
        }
        val text = if (dragging) labelAt?.invoke(rows.itemAt(progress())) else null
        if (text != null) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offsetInTrack(progress)
                    .padding(end = 64.dp)
                    .offset(y = (-6).dp)
                    .size(60.dp)
                    .shadow(6.dp, CircleShape)
                    .background(PanelSurface.copy(alpha = 1f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(text, color = Ink, style = FrostType.song, maxLines = 1)
            }
        }
    }
}

/** Places something along the track. Reads the position while placing, so moving it never recomposes. */
private fun Modifier.offsetInTrack(progress: () -> Float) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val run = (constraints.maxHeight - Grab.roundToPx()).coerceAtLeast(0)
    layout(placeable.width, constraints.maxHeight) { placeable.place(0, (run * progress()).roundToInt()) }
}
