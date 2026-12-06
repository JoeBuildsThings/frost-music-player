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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.ui.theme.glassFlat

private const val ROWS = 9

/**
 * Shown while the library loads, instead of a "Scanning" card. Frosted placeholder rows
 * with a slow light sweep, so the app looks ready on launch and the real list fades in.
 */
@Composable
fun FrostLoadingList(topPad: Dp, modifier: Modifier = Modifier) {
    val bar = frostSweepBrush()

    Column(
        modifier
            .fillMaxSize()
            .padding(top = topPad + 8.dp, start = 16.dp, end = 16.dp)
            .semantics { contentDescription = "Loading your music" },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        repeat(ROWS) { i ->
            // Rows further down fade out, so the list dissolves rather than ends.
            Row(
                Modifier
                    .fillMaxWidth()
                    .entering(rememberEntrance())
                    .alpha(1f - i * 0.09f)
                    .glassFlat(RoundedCornerShape(18.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bar)
                )
                Spacer(Modifier.width(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth(if (i % 3 == 0) 0.62f else if (i % 3 == 1) 0.48f else 0.7f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(bar)
                    )
                    Box(
                        Modifier
                            .fillMaxWidth(if (i % 2 == 0) 0.34f else 0.42f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(bar)
                    )
                }
            }
        }
    }
}
