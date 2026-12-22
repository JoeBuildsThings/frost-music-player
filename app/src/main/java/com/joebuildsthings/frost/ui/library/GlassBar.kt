package com.joebuildsthings.frost.ui.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.ui.theme.InkMuted
import com.joebuildsthings.frost.ui.theme.barHazeStyle
import com.joebuildsthings.frost.ui.theme.FrostPalette
import com.joebuildsthings.frost.ui.theme.LocalPalette
import com.joebuildsthings.frost.ui.theme.Material
import com.joebuildsthings.frost.ui.theme.washOf
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/** The colour the page behind the bars takes from the playing cover, null for none. */
internal val LocalCoverColor = compositionLocalOf<Color?> { null }

/** The glass of [barHazeStyle] in the colour the background has up there, so the bar belongs to its page. */
@Composable
private fun topHazeStyle(): HazeStyle {
    val base by animateColorAsState(topColor(LocalPalette.current, LocalCoverColor.current), tween(380), label = "barColor")
    return barHazeStyle().copy(backgroundColor = base, tints = listOf(HazeTint(base.copy(alpha = 0.76f))))
}

private fun topColor(p: FrostPalette, cover: Color?): Color =
    if (cover == null || p.material != Material.NONE) p.bgTop else washOf(cover, p)

/** The top of a page. Nothing is drawn behind it until [lifted], when content has moved under it. */
@Composable
internal fun GlassBar(haze: HazeState, lifted: Boolean, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val glass by animateFloatAsState(if (lifted) 1f else 0f, tween(160), label = "bar")
    Box(modifier.fillMaxWidth()) {
        if (lifted || glass > 0f) {
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = glass }
                    .hazeEffect(state = haze, style = topHazeStyle())
            ) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(InkMuted.copy(alpha = 0.16f))
                )
            }
        }
        content()
    }
}
