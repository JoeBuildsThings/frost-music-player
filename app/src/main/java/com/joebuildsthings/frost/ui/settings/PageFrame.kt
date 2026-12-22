package com.joebuildsthings.frost.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.ui.IconAction
import com.joebuildsthings.frost.ui.theme.BgTop
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import com.joebuildsthings.frost.ui.theme.barHazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/** The width past which settings would drift apart from their switches. */
internal val ReadingWidth = 640.dp

/**
 * A page with a bar that stays put. The bar is bare until content slides under it, then it turns
 * to glass. [content] gets the space the bar takes, and [width] keeps the bar over a narrow page.
 */
@Composable
internal fun PageFrame(
    scrolled: Boolean,
    onBack: () -> Unit,
    width: Dp = Dp.Unspecified,
    bar: @Composable RowScope.() -> Unit,
    content: @Composable (topPad: Dp) -> Unit
) {
    val haze = rememberHazeState()
    val top = BgTop
    // The page's own top colour, so the bar reads as part of the page and not a sheet laid on it.
    val style = barHazeStyle().copy(backgroundColor = top, tints = listOf(HazeTint(top.copy(alpha = 0.76f))))
    val glass by animateFloatAsState(if (scrolled) 1f else 0f, tween(160), label = "bar")
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // Known before the first frame rather than measured, so nothing jumps. Grows with large text.
    val barHeight = with(LocalDensity.current) { maxOf(64.dp, FrostType.page.lineHeight.toDp() + 12.dp) }
    val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .hazeSource(haze)
                .windowInsetsPadding(sides)
        ) { content(status + barHeight) }
        if (glass > 0f) {
            Box(Modifier.fillMaxWidth().height(status + barHeight).hazeEffect(haze, style) { alpha = glass }) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(InkMuted.copy(alpha = 0.16f * glass))
                )
            }
        }
        Row(
            Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(sides)
                .padding(top = status)
                .widthIn(max = width)
                .fillMaxWidth()
                .height(barHeight)
                .padding(start = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconAction(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
            bar()
        }
    }
}

@Composable
internal fun PageTitle(text: String) {
    Text(
        text,
        color = Ink,
        style = FrostType.page,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .padding(start = 8.dp, end = 20.dp)
            .semantics { heading() }
    )
}
