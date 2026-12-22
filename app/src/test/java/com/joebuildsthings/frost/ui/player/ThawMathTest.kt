package com.joebuildsthings.frost.ui.player

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.joebuildsthings.frost.appearance.ThemeId
import com.joebuildsthings.frost.ui.theme.paletteFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThawMathTest {

    private fun ratio(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private fun over(art: Color, milk: Color, veil: Float) = Color(
        ThawMath.mix(art.red, milk.red, veil),
        ThawMath.mix(art.green, milk.green, veil),
        ThawMath.mix(art.blue, milk.blue, veil)
    )

    @Test
    fun textOnFrostPassesAaOverAnyCoverInEveryTheme() {
        val covers = listOf(Color.Black, Color.White, Color.Red, Color.Green, Color.Blue, Color.Yellow)
        ThemeId.entries.forEach { id ->
            val p = paletteFor(id)
            covers.forEach { cover ->
                val frost = over(cover, milkFor(p), ThawMath.TEXT_VEIL)
                assertTrue("$id ink on $cover ${ratio(p.ink, frost)}", ratio(p.ink, frost) >= 4.5)
                assertTrue("$id muted on $cover ${ratio(p.inkMuted, frost)}", ratio(p.inkMuted, frost) >= 4.5)
                assertTrue("$id heart on $cover ${ratio(heartFor(p), frost)}", ratio(heartFor(p), frost) >= 3.0)
                assertTrue("$id accent on $cover ${ratio(p.accent, frost)}", ratio(p.accent, frost) >= 3.0)
            }
        }
    }

    @Test
    fun iconsOnGlassReadOverEveryMixOfLightAndDark() {
        for (d in 0..20) for (l in d..20) {
            val darkest = d / 20f
            val lightest = l / 20f
            val needs = ThawMath.needs(darkest, lightest)
            val onDark = ThawMath.contrast(ThawMath.mix(darkest, 1f, needs.darkInk), ThawMath.INK_GREY)
            val onLight = ThawMath.contrast(1f, ThawMath.mix(lightest, ThawMath.INK_GREY, needs.lightInk))
            assertTrue("dark ink over $darkest: $onDark", onDark >= 4.5f)
            assertTrue("light ink over $lightest: $onLight", onLight >= 4.5f)
        }
    }

    @Test
    fun olderPhonesReadWithEitherInkOverAnyCover() {
        assertTrue(ThawMath.contrast(ThawMath.mix(0f, 1f, ThawMath.FLAT_VEIL), ThawMath.INK_GREY) >= 4.5f)
        assertTrue(ThawMath.contrast(1f, ThawMath.mix(1f, ThawMath.INK_GREY, ThawMath.FLAT_VEIL)) >= 4.5f)
    }

    @Test
    fun aGroupTakesTheInkItsWorstMemberCanLiveWith() {
        val night = ThawMath.needs(0.1f, 0.15f)
        val snow = ThawMath.needs(0.9f, 0.95f)
        assertFalse(ThawMath.darkInkFor(listOf(night, night)))
        assertTrue(ThawMath.darkInkFor(listOf(snow, snow)))
        assertTrue(ThawMath.darkInkFor(emptyList()))
        val dark = ThawMath.darkInkFor(listOf(night, snow))
        assertEquals(maxOf(night.darkInk, snow.darkInk) <= maxOf(night.lightInk, snow.lightInk), dark)
    }

    @Test
    fun coverFillsTheWidthAndNeverLosesMoreThanItsMargins() {
        assertEquals(400f, ThawMath.coverSide(400f, 300f), 0.01f)
        assertEquals(480f, ThawMath.coverSide(400f, 2000f), 0.01f)
        assertEquals(0f, ThawMath.coverSide(0f, 500f), 0.01f)
    }

    @Test
    fun reflectionFoldsBackAtTheEdge() {
        assertEquals(30f, ThawMath.mirror(30f, 100f), 0.01f)
        assertEquals(90f, ThawMath.mirror(110f, 100f), 0.01f)
        assertEquals(10f, ThawMath.mirror(-10f, 100f), 0.01f)
        assertEquals(20f, ThawMath.mirror(220f, 100f), 0.01f)
        assertEquals(0f, ThawMath.mirror(5f, 0f), 0.01f)
    }

    @Test
    fun onlySeeksAndNewSongsGlide() {
        assertFalse(ThawMath.isJump(0.500f, 0.502f))
        assertTrue(ThawMath.isJump(0.9f, 0f))
    }
}
