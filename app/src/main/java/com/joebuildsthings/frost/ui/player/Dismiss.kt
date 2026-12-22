package com.joebuildsthings.frost.ui.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Longer than the player takes to leave the screen. */
private const val GONE_MS = 450L

/** Lets go of the player once pulled this far down, or thrown faster than [fast] px a second. */
internal fun shouldClose(pulled: Float, velocity: Float, height: Float, fast: Float): Boolean =
    height > 0f && pulled > 0f && (velocity > fast || (pulled > height * 0.18f && velocity > -fast))

/**
 * The player on its way out. Leaving happens once: while the screen slides away its buttons can
 * still be touched, and a second "back" would close the page underneath as well.
 */
@Stable
internal class Leaving(private val scope: CoroutineScope) {
    var pulled by mutableFloatStateOf(0f)
        private set
    var height by mutableFloatStateOf(0f)
    var gone by mutableStateOf(false)
        private set
    private var settling: Job? = null

    fun once(leave: () -> Unit) {
        if (gone) return
        gone = true
        leave()
    }

    fun pull(by: Float) {
        settling?.cancel()
        if (!gone) pulled = (pulled + by).coerceAtLeast(0f)
    }

    fun settle(velocity: Float = 0f) {
        settling?.cancel()
        settling = scope.launch {
            animate(pulled, 0f, velocity, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)) { v, _ -> pulled = v }
        }
    }

    /** Opened again before it was gone: the same screen comes back and must work again. */
    fun comeBack() {
        gone = false
        settle()
    }
}

@Composable
internal fun rememberLeaving(): Leaving {
    val scope = rememberCoroutineScope()
    val leaving = remember { Leaving(scope) }
    LaunchedEffect(leaving.gone) {
        if (leaving.gone) {
            delay(GONE_MS)
            leaving.comeBack()
        }
    }
    return leaving
}

/** Pull down to put the player away. It follows the finger, then goes or springs back. */
@Composable
internal fun Modifier.pullToClose(leaving: Leaving, onClose: () -> Unit): Modifier {
    val fast = with(LocalDensity.current) { 900.dp.toPx() }
    val close by rememberUpdatedState(onClose)
    return this
        .onSizeChanged { leaving.height = it.height.toFloat() }
        .draggable(
            state = rememberDraggableState { leaving.pull(it) },
            orientation = Orientation.Vertical,
            onDragStopped = { velocity ->
                if (shouldClose(leaving.pulled, velocity, leaving.height, fast)) close() else leaving.settle(velocity)
            }
        )
        .graphicsLayer {
            translationY = leaving.pulled
            alpha = 1f - 0.7f * fractionOf(leaving.pulled.toLong(), leaving.height.toLong())
        }
}
