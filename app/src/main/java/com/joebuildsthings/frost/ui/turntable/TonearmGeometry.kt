package com.joebuildsthings.frost.ui.turntable

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Where the tonearm points. Angles are degrees clockwise from straight down, the parked position.
 * Pure math so it can be unit tested on the JVM.
 */
object TonearmGeometry {

    fun stylusX(pivotX: Float, length: Float, degrees: Float): Float =
        pivotX - length * sin(Math.toRadians(degrees.toDouble())).toFloat()

    fun stylusY(pivotY: Float, length: Float, degrees: Float): Float =
        pivotY + length * cos(Math.toRadians(degrees.toDouble())).toFloat()

    /** Angle that puts the stylus [radius] away from the record centre (bisection, monotonic range). */
    fun angleFor(
        pivotX: Float,
        pivotY: Float,
        length: Float,
        centerX: Float,
        centerY: Float,
        radius: Float,
        maxDegrees: Float = 45f
    ): Float {
        var lo = 0f
        var hi = maxDegrees
        repeat(40) {
            val mid = (lo + hi) / 2f
            val d = hypot(
                stylusX(pivotX, length, mid) - centerX,
                stylusY(pivotY, length, mid) - centerY
            )
            if (d > radius) lo = mid else hi = mid
        }
        return (lo + hi) / 2f
    }

    /** Groove under the stylus for a playback fraction: outer edge at the start, inner at the end. */
    fun grooveRadius(outer: Float, inner: Float, fraction: Float): Float =
        outer - (outer - inner) * fraction.coerceIn(0f, 1f)
}
