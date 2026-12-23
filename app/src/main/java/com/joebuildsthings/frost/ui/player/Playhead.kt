package com.joebuildsthings.frost.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.joebuildsthings.frost.FrostViewModel
import kotlinx.coroutines.delay

/** Where the playing song is. Read [position] while drawing, so only the drawing repeats. */
@Stable
internal class Playhead(private val vm: FrostViewModel, private val tagged: Long) {
    var position by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)
        private set

    val fraction: Float get() = fractionOf(position, duration)

    init {
        read()
    }

    fun read() {
        position = vm.positionMs().coerceAtLeast(0L)
        // The player only knows the length once it has opened the file; the library knows it before.
        duration = vm.durationMs().takeIf { it > 0L } ?: tagged
    }
}

/** Follows the player while the screen is showing. A new song gets a new playhead, so nothing of the last one lingers. */
@Composable
internal fun rememberPlayhead(vm: FrostViewModel, everyMs: Long = 250L): Playhead {
    val track = vm.current
    val head = remember(vm, vm.queueIndex, track?.id) { Playhead(vm, track?.durationMs ?: 0L) }
    val owner = LocalLifecycleOwner.current
    val playing = vm.isPlaying
    LaunchedEffect(head, owner, playing) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                head.read()
                delay(if (playing) everyMs else 900L)
            }
        }
    }
    return head
}

internal fun fractionOf(positionMs: Long, durationMs: Long): Float =
    if (durationMs <= 0L) 0f else (positionMs.toDouble() / durationMs).toFloat().coerceIn(0f, 1f)

internal fun positionAt(fraction: Float, durationMs: Long): Long =
    (fraction.coerceIn(0f, 1f).toDouble() * durationMs.coerceAtLeast(0L)).toLong()

/** A time the way a screen reader should say it: "2 minutes 5 seconds". */
internal fun spokenTime(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val parts = listOf(total / 3600L to "hour", total % 3600L / 60L to "minute", total % 60L to "second")
        .filter { it.first > 0L }
        .map { (n, unit) -> if (n == 1L) "1 $unit" else "$n ${unit}s" }
    return if (parts.isEmpty()) "0 seconds" else parts.joinToString(" ")
}
