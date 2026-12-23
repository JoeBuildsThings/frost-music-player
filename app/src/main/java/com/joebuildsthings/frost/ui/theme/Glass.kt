package com.joebuildsthings.frost.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/** How much of its own colour the glass lays over what it blurs. */
internal const val GLASS_TINT = 0.24f

@Composable
fun barHazeStyle(): HazeStyle {
    val p = LocalPalette.current
    return remember(p) {
        val base = glassBase(p)
        HazeStyle(
            backgroundColor = base,
            tints = listOf(
                HazeTint(glassLimit(p), if (p.dark) BlendMode.Darken else BlendMode.Lighten),
                HazeTint(base.copy(alpha = GLASS_TINT))
            ),
            blurRadius = 28.dp,
            // The library would enlarge its grain with the small blur into visible squares, see frostGlass.
            noiseFactor = 0f,
            fallbackTint = HazeTint(base.copy(alpha = 1f))
        )
    }
}

/** Frost is cool ice rather than white, so it shows on a white page; material themes use their own surface. */
internal fun glassBase(p: FrostPalette): Color = when {
    p.material != Material.NONE -> p.bgTop
    p.dark -> Color(0xFF0E1726)
    else -> Color(0xFFE3EDF9)
}

/**
 * The darkest a light bar may get, or the brightest a dark one may get, per colour channel. A black
 * cover scrolling under light glass would swallow the grey labels on it; held to this limit its
 * colours still glow through and the text always reads (see GlassTest).
 */
internal fun glassLimit(p: FrostPalette): Color {
    val base = glassBase(p)
    val toward = if (p.dark) Color.White else Color.Black
    var limit = base
    for (step in 1..40) {
        val next = lerp(base, toward, step / 100f)
        val worst = lerp(next, base, GLASS_TINT)
        if (listOf(p.ink, p.inkMuted, p.accent).any { contrast(it, worst) < 4.6f }) break
        limit = next
    }
    return limit
}

private fun contrast(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

@Composable
fun Modifier.glassEdge(shape: Shape): Modifier {
    val p = LocalPalette.current
    val mid = p.edgeFade.copy(alpha = p.edgeFade.alpha * 0.4f)
    return this.border(1.dp, Brush.linearGradient(listOf(p.edgeStrong, mid, p.edgeFade)), shape)
}

@Composable
private fun sheenBrush(): Brush {
    val dark = LocalPalette.current.dark
    return Brush.linearGradient(
        0f to Color.White.copy(alpha = if (dark) 0.10f else 0.35f),
        0.45f to Color.White.copy(alpha = 0f),
        1f to Color.White.copy(alpha = if (dark) 0.04f else 0.14f)
    )
}

/** Whether glass blurs what moves behind it. Off, it shows the frost of the page, which costs nothing. */
val LocalLiveGlass = staticCompositionLocalOf { false }

/** Blur hides detail, so the picture it starts from can be small. A quarter of the width is a sixteenth of the work. */
private val BlurScale = HazeInputScale.Fixed(0.25f)

/** Glass for a bar with the page moving behind it. */
@Composable
fun Modifier.frostGlass(haze: HazeState, shape: Shape = RectangleShape, edge: Boolean = true): Modifier {
    val sheen = sheenBrush()
    val live = LocalLiveGlass.current
    val glass = if (live) {
        this.clip(shape).hazeEffect(haze, barHazeStyle()) { inputScale = BlurScale }
    } else {
        this.clip(shape).frostPane()
    }
    val lit = glass.drawBehind {
        drawRect(sheen)
        if (live) drawGrain()
    }
    return if (edge) lit.glassEdge(shape) else lit
}

/** A solid pane with the frost of the page in it, for sheets and dialogs, and for bars without live blur. */
@Composable
fun Modifier.frostPane(): Modifier {
    val p = LocalPalette.current
    val frost = LocalFrost.current ?: return this.background(p.surface.copy(alpha = 1f))
    val milk = glassBase(p).copy(alpha = GLASS_TINT)
    return this.drawBehind {
        drawFrost(frost)
        drawRect(milk)
        drawGrain()
    }
}

/** A quiet raised panel on the frost, for a control that needs a body. Never behind a list. */
@Composable
fun Modifier.glassPanel(shape: Shape): Modifier {
    val p = LocalPalette.current
    return this
        .clip(shape)
        .background(Brush.verticalGradient(listOf(p.glassTop, p.glassBottom)))
        .glassEdge(shape)
}
