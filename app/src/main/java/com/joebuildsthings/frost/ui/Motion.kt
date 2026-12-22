package com.joebuildsthings.frost.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.ui.theme.LocalPalette
import kotlinx.coroutines.delay

/** Rows shown within this long of a list appearing slide in, later rows simply appear. */
private const val ENTRANCE_WINDOW_NS = 900_000_000L
private const val ENTRANCE_MAX_ROWS = 12
private const val ENTRANCE_STAGGER_MS = 38L

/**
 * Hands out an order to rows as they first appear on a fresh list, so the first screenful
 * settles in one after another. Rows that scroll in later, or come back after scrolling away,
 * show at once, so scrolling never feels slowed down.
 */
class EntranceClock {
    private val start = System.nanoTime()
    private var next = 0

    fun claim(): Int {
        if (System.nanoTime() - start > ENTRANCE_WINDOW_NS || next >= ENTRANCE_MAX_ROWS) return -1
        return next++
    }
}

val LocalEntrance = staticCompositionLocalOf<EntranceClock?> { null }

/** True for pages the open player hides, so nothing keeps moving where nobody can see it. */
val LocalCovered = staticCompositionLocalOf { false }

/** True when the system animator scale is 0, the accessibility "remove animations" setting. */
@Composable
fun animationsOff(): Boolean {
    val context = LocalContext.current
    return remember {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }
}

/**
 * Progress from 0 to 1 for a row's entrance, or null when the row should not animate. Read the
 * value inside [entering] so the animation runs without recomposing the row.
 */
@Composable
fun rememberEntrance(): Animatable<Float, AnimationVector1D>? {
    val clock = LocalEntrance.current ?: return null
    val off = animationsOff()
    val order = remember { if (off) -1 else clock.claim() }
    if (order < 0) return null
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(order * ENTRANCE_STAGGER_MS)
        progress.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
    }
    return progress
}

fun Modifier.entering(progress: Animatable<Float, AnimationVector1D>?): Modifier {
    if (progress == null) return this
    return graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * 22.dp.toPx()
    }
}

/** The slow light sweep across frosted placeholders, shared by every loading state. */
@Composable
fun frostSweepBrush(): Brush {
    val dark = LocalPalette.current.dark
    val transition = rememberInfiniteTransition(label = "frostSweep")
    val sweep by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "sweep"
    )
    val base = Color.White.copy(alpha = if (dark) 0.08f else 0.55f)
    val shine = Color.White.copy(alpha = if (dark) 0.22f else 0.95f)
    return Brush.linearGradient(
        colors = listOf(base, shine, base),
        start = Offset(sweep * 900f, 0f),
        end = Offset(sweep * 900f + 450f, 120f)
    )
}
