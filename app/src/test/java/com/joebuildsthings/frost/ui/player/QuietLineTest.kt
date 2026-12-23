package com.joebuildsthings.frost.ui.player

import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.joebuildsthings.frost.appearance.ThemeId
import com.joebuildsthings.frost.ui.QUIET_LINE
import com.joebuildsthings.frost.ui.theme.paletteFor
import org.junit.Assert.assertTrue
import org.junit.Test

class QuietLineTest {

    @Test
    fun quietLyricsStayReadableOnEveryTheme() {
        ThemeId.entries.forEach { id ->
            val p = paletteFor(id)
            (listOf(p.bgTop, p.bgBottom) + p.material.tones).forEach { surface ->
                val a = p.ink.copy(alpha = QUIET_LINE).compositeOver(surface).luminance() + 0.05
                val b = surface.luminance() + 0.05
                val ratio = maxOf(a, b) / minOf(a, b)
                assertTrue("$id $ratio", ratio >= 3.0)
            }
        }
    }
}
