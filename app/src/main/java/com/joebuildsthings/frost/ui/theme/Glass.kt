package com.joebuildsthings.frost.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint

// Surfaces are flat: a card colour from the ink ramp and a hairline. The old glass helpers keep
// their names so every screen picks up the new look without touching each call site.

@Composable
fun barHazeStyle(): HazeStyle {
    val p = LocalPalette.current
    return remember(p.dark) {
        HazeStyle(
            backgroundColor = p.bgTop,
            tints = listOf(HazeTint(p.bgTop.copy(alpha = 0.96f))),
            blurRadius = 16.dp,
            noiseFactor = 0f,
            fallbackTint = HazeTint(p.bgTop)
        )
    }
}

@Composable
fun panelHazeStyle(): HazeStyle = barHazeStyle()

@Composable
fun Modifier.glassEdge(shape: Shape): Modifier = this.border(1.dp, LocalPalette.current.edgeStrong, shape)

@Composable
fun Modifier.glass(shape: Shape = RoundedCornerShape(16.dp)): Modifier = this
    .clip(shape)
    .background(LocalPalette.current.glassFlat)
    .glassEdge(shape)

@Composable
fun Modifier.glassFlat(shape: Shape = RoundedCornerShape(16.dp)): Modifier = this
    .clip(shape)
    .background(LocalPalette.current.glassFlat)
    .glassEdge(shape)

/** Formerly drew colour blobs behind content. Now the plain page colour. */
@Suppress("UNUSED_PARAMETER")
@Composable
fun Modifier.dynamicGlow(colors: List<Color>?): Modifier = this.background(LocalPalette.current.bgTop)
