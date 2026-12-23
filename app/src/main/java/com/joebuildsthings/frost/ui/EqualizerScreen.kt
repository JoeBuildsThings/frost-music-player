package com.joebuildsthings.frost.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.ui.settings.BandSliders
import com.joebuildsthings.frost.ui.settings.EqPresets
import com.joebuildsthings.frost.ui.settings.PageFrame
import com.joebuildsthings.frost.ui.settings.PageTitle
import com.joebuildsthings.frost.ui.settings.SwitchRow
import com.joebuildsthings.frost.ui.settings.matchingPreset
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted

/** Below this a decibel is too thin to hit, so the page scrolls instead. */
private val MinBands = 210.dp
private val MaxBands = 460.dp

@Composable
fun EqualizerScreen(vm: FrostViewModel, bottomPad: Dp, onBack: () -> Unit) {
    val scroll = rememberScrollState()
    PageFrame(scrolled = scroll.value > 0, onBack = onBack, bar = { PageTitle("Equalizer") }) { topPad ->
        if (vm.eqFreqs.isEmpty() || vm.eqMax <= vm.eqMin) {
            EmptyNote("No equalizer", "This phone does not offer one to music apps.")
            return@PageFrame
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val room = (maxHeight - topPad - bottomPad).coerceAtLeast(0.dp)
            if (maxWidth > maxHeight && maxWidth >= 600.dp) {
                Row(Modifier.fillMaxSize().padding(top = topPad)) {
                    Column(Modifier.weight(0.42f).verticalScroll(scroll).padding(bottom = bottomPad)) {
                        MasterSwitch(vm)
                        Presets(vm)
                        BassBoost(vm)
                    }
                    Bands(vm, Modifier.weight(0.58f).height(room))
                }
            } else {
                // Bands take whatever height the rest leaves, inside sensible limits.
                Layout(
                    content = {
                        Column {
                            MasterSwitch(vm)
                            Presets(vm)
                        }
                        Bands(vm, Modifier)
                        BassBoost(vm)
                    },
                    modifier = Modifier.verticalScroll(scroll).padding(top = topPad, bottom = bottomPad)
                ) { (head, bands, foot), constraints ->
                    val loose = constraints.copy(minHeight = 0)
                    val top = head.measure(loose)
                    val bottom = foot.measure(loose)
                    val left = room.roundToPx() - top.height - bottom.height
                    val middle = bands.measure(
                        loose.copy(minWidth = loose.maxWidth).let {
                            val h = left.coerceIn(MinBands.roundToPx(), MaxBands.roundToPx())
                            it.copy(minHeight = h, maxHeight = h)
                        }
                    )
                    layout(constraints.maxWidth, top.height + middle.height + bottom.height) {
                        top.place(0, 0)
                        middle.place(0, top.height)
                        bottom.place(0, top.height + middle.height)
                    }
                }
            }
        }
    }
}

@Composable
private fun MasterSwitch(vm: FrostViewModel) {
    SwitchRow("Use equalizer", if (vm.eqOn) "" else "Your settings are kept", vm.eqOn) { vm.updateEqOn(it) }
}

@Composable
private fun Presets(vm: FrostViewModel) {
    val now = matchingPreset(vm.eqLevels, vm.eqMax) ?: -1
    BoxWithConstraints(Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp)) {
        // Large text on a small phone gets two rows of two instead of clipped names.
        val inRow = if (maxWidth / LocalDensity.current.fontScale < 230.dp) 2 else 4
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            EqPresets.chunked(inRow).forEach { some ->
                Segments(some, now, { vm.applyEqPreset(it) }, Modifier.dimmed(!vm.eqOn))
            }
        }
    }
}

@Composable
private fun Bands(vm: FrostViewModel, modifier: Modifier) {
    BandSliders(vm.eqFreqs, vm.eqLevels, vm.eqMin, vm.eqMax, vm.eqOn, modifier.dimmed(!vm.eqOn)) { band, level ->
        vm.updateEqBand(band, level)
        // Presets switch the equalizer on, and a slider that changes nothing would only puzzle.
        if (!vm.eqOn) vm.updateEqOn(true)
    }
}

private fun Modifier.dimmed(off: Boolean): Modifier = if (off) alpha(0.75f) else this

/** Not dimmed with the rest: the phone applies it whether the equalizer is on or off. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BassBoost(vm: FrostViewModel) {
    val percent = vm.bass.coerceIn(0, 1000) / 10
    val accent = Accent
    val groove = InkMuted.copy(alpha = 0.32f)
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)) {
        Row(Modifier.clearAndSetSemantics { }) {
            Text("Bass boost", color = Ink, style = FrostType.row, modifier = Modifier.weight(1f))
            Text(if (percent == 0) "Off" else "$percent%", color = InkMuted, style = FrostType.time)
        }
        if (!vm.eqOn) Text("Works with the equalizer off too", color = InkMuted, style = FrostType.detail)
        Slider(
            value = percent.toFloat(),
            onValueChange = { vm.updateBass(it.toInt() * 10) },
            valueRange = 0f..100f,
            thumb = { Box(Modifier.size(20.dp).background(accent, CircleShape)) },
            track = { state ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                        .drawBehind {
                            val part = state.value / 100f
                            val rtl = layoutDirection == LayoutDirection.Rtl
                            val end = Offset(size.width * if (rtl) 1f - part else part, center.y)
                            val start = Offset(if (rtl) size.width else 0f, center.y)
                            drawLine(groove, Offset(0f, center.y), Offset(size.width, center.y), 4.dp.toPx(), StrokeCap.Round)
                            if (part > 0f) drawLine(accent, start, end, 4.dp.toPx(), StrokeCap.Round)
                        }
                )
            },
            modifier = Modifier.semantics {
                contentDescription = "Bass boost"
                stateDescription = if (percent == 0) "Off" else "$percent percent"
            }
        )
    }
}
