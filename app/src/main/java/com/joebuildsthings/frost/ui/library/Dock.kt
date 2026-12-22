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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.Saver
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
import com.joebuildsthings.frost.ui.theme.frostGlass
import dev.chrisbanes.haze.HazeState

internal enum class Tab(val label: String) {
    HOME("Home"), SONGS("Songs"), ALBUMS("Albums"), BROWSE("Browse"), PLAYLISTS("Playlists")
}

private fun Tab.icon(on: Boolean): ImageVector = when (this) {
    Tab.HOME -> if (on) FrostIcons.HomeFilled else FrostIcons.Home
    Tab.SONGS -> FrostIcons.MusicNote
    Tab.ALBUMS -> if (on) FrostIcons.AlbumFilled else FrostIcons.Album
    Tab.BROWSE -> if (on) FrostIcons.BrowseFilled else FrostIcons.Browse
    Tab.PLAYLISTS -> if (on) FrostIcons.PlaylistFilled else FrostIcons.Playlist
}

/** Kept by name: a page an update has moved then falls back to Home. */
internal val TabSaver: Saver<Tab, String> = Saver({ it.name }, { name -> Tab.entries.firstOrNull { it.name == name } ?: Tab.HOME })

/** Quiets the page behind the floating bars, so half a row in the gap between them does not shout. */
@Composable
internal fun DockFade(height: Dp, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val base = if (p.material == Material.NONE) p.bgBottom else p.bgTop
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .background(
                Brush.verticalGradient(0f to base.copy(alpha = 0f), 1f to base.copy(alpha = 0.7f))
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
            .frostGlass(haze, shape)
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
                            // The press shape sits inside the bar, its corners following the bar's own.
                            .padding(horizontal = 2.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .selectable(selected = on, role = Role.Tab) { onSelect(tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(tab.icon(on), contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
                        Text(tab.label, color = tint, style = FrostType.tab, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}
