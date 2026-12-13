package com.joebuildsthings.frost.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.joebuildsthings.frost.appearance.ThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** WCAG 2.2 contrast, calculated, for every theme and every tone its texture paints with. */
class ThemeContrastTest {

    private fun ratio(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private fun surfaces(p: FrostPalette) = listOf(p.bgTop) + p.material.tones

    private val materialThemes = ThemeId.entries.filter { paletteFor(it).material != Material.NONE }

    @Test
    fun paletteMatchesLightOrDark() {
        ThemeId.entries.forEach { assertEquals(it.name, it.dark, paletteFor(it).dark) }
    }

    @Test
    fun bodyAndSecondaryTextPassAaOnEveryTheme() {
        ThemeId.entries.forEach { id ->
            val p = paletteFor(id)
            surfaces(p).forEach { s ->
                assertTrue("$id ink ${ratio(p.ink, s)}", ratio(p.ink, s) >= 4.5)
                assertTrue("$id muted ${ratio(p.inkMuted, s)}", ratio(p.inkMuted, s) >= 4.5)
            }
        }
    }

    @Test
    fun accentWorksAsTextOnEveryTheme() {
        ThemeId.entries.forEach { id ->
            val p = paletteFor(id)
            surfaces(p).forEach { s ->
                assertTrue("$id accent ${ratio(p.accent, s)}", ratio(p.accent, s) >= 4.5)
            }
        }
    }

    @Test
    fun materialAccentsCarryTextSizedIcons() {
        materialThemes.forEach { id ->
            val p = paletteFor(id)
            assertTrue("$id onAccent ${ratio(p.onAccent, p.accent)}", ratio(p.onAccent, p.accent) >= 4.5)
        }
    }

    @Test
    fun iconsOnTheAccentAreVisibleOnEveryTheme() {
        ThemeId.entries.forEach { id ->
            val p = paletteFor(id)
            assertTrue("$id onAccent ${ratio(p.onAccent, p.accent)}", ratio(p.onAccent, p.accent) >= 3.0)
        }
    }

    @Test
    fun themeKeysRoundTrip() {
        ThemeId.entries.forEach { assertEquals(it, ThemeId.fromKey(it.key)) }
        assertEquals(null, ThemeId.fromKey("neon"))
    }
}
