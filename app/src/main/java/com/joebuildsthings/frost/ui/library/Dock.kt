package com.joebuildsthings.frost.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.ui.FrostIcons
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.InkMuted
import com.joebuildsthings.frost.ui.theme.LocalPalette
import com.joebuildsthings.frost.ui.theme.Material
import com.joebuildsthings.frost.ui.theme.barHazeStyle
import com.joebuildsthings.frost.ui.theme.glassEdge
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect

internal enum class Tab(val label: String) {
    SONGS("Songs"), ALBUMS("Albums"), ARTISTS("Artists"), BROWSE("Browse"), PLAYLISTS("Playlists")
}

private val Tab.icon: ImageVector
    get() = when (this) {
        Tab.SONGS -> FrostIcons.MusicNote
        Tab.ALBUMS -> FrostIcons.Album
        Tab.ARTISTS -> Icons.Rounded.Person
        Tab.BROWSE -> FrostIcons.Browse
        Tab.PLAYLISTS -> FrostIcons.QueueMusic
    }

/**
 * Lets the page sink into the background behind the floating bars. Without it half a row shows in
 * the gaps between them, and a dark cover under the glass would swallow the labels.
 */
@Composable
internal fun DockFade(height: Dp, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val base = if (p.material == Material.NONE) p.bgBottom else p.bgTop
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .background(
                Brush.verticalGradient(0f to base.copy(alpha = 0f), 0.4f to base.copy(alpha = 0.82f), 0.75f to base)
            )
    )
}

/** The widest label at normal text size. */
private const val LABEL_DP = 56f

@Composable
internal fun TabBar(selected: Tab, haze: HazeState, onSelect: (Tab) -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, bottom = 6.dp)
            .clip(shape)
            .hazeEffect(state = haze, style = barHazeStyle())
            .glassEdge(shape)
    ) {
        // Labels grow with the text size only as far as five of them fit side by side.
        val density = LocalDensity.current
        val fits = maxWidth.value / Tab.entries.size / LABEL_DP
        val scaled = Density(density.density, minOf(density.fontScale, fits))
        CompositionLocalProvider(LocalDensity provides scaled) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .selectableGroup()
            ) {
                Tab.entries.forEach { tab ->
                    val on = tab == selected
                    val tint = if (on) Accent else InkMuted
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .selectable(selected = on, role = Role.Tab) { onSelect(tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(tab.icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
                        Text(tab.label, color = tint, style = FrostType.tab, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}
