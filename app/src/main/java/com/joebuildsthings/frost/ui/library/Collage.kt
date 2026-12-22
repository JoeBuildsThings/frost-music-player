package com.joebuildsthings.frost.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.ui.Art
import com.joebuildsthings.frost.ui.IconBlock

/** Four whole covers in a square, one cover, or [empty] when none of the songs has one. See [collageOf]. */
@Composable
internal fun Collage(covers: List<Long>, empty: ImageVector, side: Dp = 48.dp, corner: Dp = 8.dp) {
    val px = if (side > 64.dp) 720 else 128
    when (covers.size) {
        0 -> IconBlock(empty, Modifier.size(side))
        4 -> Column(
            Modifier
                .size(side)
                .clip(RoundedCornerShape(corner))
        ) {
            covers.chunked(2).forEach { pair ->
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    pair.forEach { Art(it, px, Modifier.weight(1f).fillMaxHeight(), 0.dp) }
                }
            }
        }
        else -> Art(covers.first(), px, Modifier.size(side), corner)
    }
}
