package com.joebuildsthings.frost.ui.turntable

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class TonearmGeometryTest {

    // The layout used on a 364 px wide deck.
    private val pivotX = 360f
    private val pivotY = 24f
    private val length = 196f
    private val centerX = 4f + 112f + 124f
    private val centerY = 36f + 112f

    private fun distance(deg: Float) = hypot(
        TonearmGeometry.stylusX(pivotX, length, deg) - centerX,
        TonearmGeometry.stylusY(pivotY, length, deg) - centerY
    )

    @Test
    fun parkedArmIsOffTheRecord() {
        assertTrue(distance(0f) > 112f)
    }

    @Test
    fun stylusLandsOnTheRequestedGroove() {
        for (r in listOf(106f, 90f, 70f, 54f)) {
            val deg = TonearmGeometry.angleFor(pivotX, pivotY, length, centerX, centerY, r)
            assertEquals("radius $r", r, distance(deg), 0.5f)
        }
    }

    @Test
    fun armWalksInwardAsTheSongPlays() {
        val start = TonearmGeometry.angleFor(pivotX, pivotY, length, centerX, centerY, TonearmGeometry.grooveRadius(106f, 54f, 0f))
        val end = TonearmGeometry.angleFor(pivotX, pivotY, length, centerX, centerY, TonearmGeometry.grooveRadius(106f, 54f, 1f))
        assertTrue(end > start)
    }

    @Test
    fun grooveRadiusIsClamped() {
        assertEquals(106f, TonearmGeometry.grooveRadius(106f, 54f, -1f), 0f)
        assertEquals(54f, TonearmGeometry.grooveRadius(106f, 54f, 2f), 0f)
    }
}
