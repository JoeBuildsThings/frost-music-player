package com.joebuildsthings.frost.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joebuildsthings.frost.appearance.ThemeId
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.GlassEdgeFade
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import com.joebuildsthings.frost.ui.theme.Material
import com.joebuildsthings.frost.ui.theme.materialBackground
import com.joebuildsthings.frost.ui.theme.paletteFor

/** One theme in the picker: a small piece of its surface with its own text colour on it. */
@Composable
fun ThemeSwatch(theme: ThemeId, selected: Boolean, onClick: () -> Unit) {
    val p = paletteFor(theme)
    val shape = RoundedCornerShape(16.dp)
    val surface = if (p.material == Material.NONE) {
        Modifier
            .background(Brush.verticalGradient(listOf(p.bgTop, p.bgBottom)))
            .drawBehind {
                drawCircle(p.blobBlue.copy(alpha = 0.7f), size.width * 0.45f, Offset(size.width * 0.2f, size.height * 0.2f))
                drawCircle(p.blobPeach.copy(alpha = 0.6f), size.width * 0.4f, Offset(size.width * 0.9f, size.height * 0.85f))
            }
    } else {
        Modifier.materialBackground(p.material, p.bgTop)
    }
    Column(
        Modifier
            .width(72.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(64.dp)
                .clip(shape)
                .then(surface)
                .border(if (selected) 2.dp else 1.dp, if (selected) Accent else GlassEdgeFade, shape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(p.glassFlat)
                    .size(width = 36.dp, height = 28.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Aa", color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            theme.label,
            color = if (selected) Ink else InkMuted,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}
