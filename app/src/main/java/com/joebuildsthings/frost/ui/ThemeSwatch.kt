package com.joebuildsthings.frost.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.appearance.ThemeId
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import com.joebuildsthings.frost.ui.theme.Material
import com.joebuildsthings.frost.ui.theme.drawFrost
import com.joebuildsthings.frost.ui.theme.frostImage
import com.joebuildsthings.frost.ui.theme.materialBackground
import com.joebuildsthings.frost.ui.theme.paletteFor

/** Every theme at once: three to a row, or all six where there is room. */
@Composable
fun ThemePicker(selected: ThemeId, onSelect: (ThemeId) -> Unit) {
    BoxWithConstraints(Modifier.padding(horizontal = 20.dp)) {
        val inRow = if (maxWidth >= 520.dp) 6 else 3
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ThemeId.entries.chunked(inRow).forEach { some ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    some.forEach { id ->
                        ThemeSwatch(id, id == selected, Modifier.weight(1f)) { onSelect(id) }
                    }
                }
            }
        }
    }
}

/** A song list the size of a stamp, drawn in the theme's own surface and colours. */
@Composable
private fun ThemeSwatch(theme: ThemeId, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = paletteFor(theme)
    val shape = RoundedCornerShape(16.dp)
    val surface = if (p.material == Material.NONE) {
        val frost = remember(p) { frostImage(null, p) }
        Modifier.drawBehind { drawFrost(frost) }
    } else {
        Modifier.materialBackground(p.material, p.bgTop)
    }
    Column(
        modifier
            .clip(shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = "${theme.label} theme" },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(108.dp)
                .border(if (selected) 2.5.dp else 1.dp, if (selected) Accent else InkMuted.copy(alpha = 0.35f), shape)
                .padding(if (selected) 5.dp else 1.dp)
                .clip(RoundedCornerShape(if (selected) 11.dp else 15.dp))
                .then(surface)
        ) {
            Column(
                Modifier.fillMaxSize().padding(start = 10.dp, end = 10.dp, top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Line(p.ink, 0.5f, 5.dp)
                repeat(2) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(13.dp).clip(RoundedCornerShape(3.dp)).background(p.accentTint.copy(alpha = 0.45f)))
                        Column(
                            Modifier.padding(start = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Line(p.ink, 0.85f, 3.dp)
                            Line(p.inkMuted, 0.55f, 3.dp)
                        }
                    }
                }
            }
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.27f)
                    .background(p.surface)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Line(p.inkMuted, 0.5f, 3.dp)
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(11.dp).background(p.accent, CircleShape))
            }
        }
        Row(
            Modifier.padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Accent, modifier = Modifier.padding(end = 4.dp).size(16.dp))
            }
            Text(
                theme.label,
                color = if (selected) Ink else InkMuted,
                style = FrostType.detail,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun Line(color: Color, width: Float, height: Dp) {
    Box(Modifier.fillMaxWidth(width).height(height).background(color, CircleShape))
}
