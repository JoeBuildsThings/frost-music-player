package com.joebuildsthings.frost.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.ui.theme.AccentTint

private const val ROWS = 9

/**
 * Stands in for the songs until they are read. The same measurements as the real rows and quite
 * still, so the list seems to fill in rather than replace something.
 */
@Composable
fun FrostLoadingList(topPad: Dp, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .clipToBounds()
            .padding(top = topPad + 56.dp)
            .clearAndSetSemantics { contentDescription = "Loading your music" }
    ) {
        repeat(ROWS) { i ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .alpha(1f - i * 0.1f)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Block(Modifier.size(48.dp))
                Spacer(Modifier.width(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Block(Modifier.fillMaxWidth(floatArrayOf(0.62f, 0.48f, 0.7f)[i % 3]).height(12.dp))
                    Block(Modifier.fillMaxWidth(if (i % 2 == 0) 0.34f else 0.42f).height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun Block(modifier: Modifier) {
    Box(modifier.background(AccentTint, RoundedCornerShape(6.dp)))
}
