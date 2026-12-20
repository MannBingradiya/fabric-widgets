package com.widgets.widgetsapp.spike.bake

import org.junit.Assert.assertEquals
import org.junit.Test

/** Expected values are read from the prototype's `R.an` (dial 0) and `HS[0]`. */
class ClockFaceTest {
    private val eps = 1e-9

    @Test
    fun dialZeroHasSeventySixTicks() {
        assertEquals(60 + 12 + 4, ClockFace.ticks().size)
    }

    @Test
    fun minuteTicksAreShortThinAndFaded() {
        val t = ClockFace.ticks()[1]
        assertEquals(6.0, t.angleDeg, eps)
        assertEquals(47.0, t.outer, eps)
        assertEquals(45.6, t.inner, eps)
        assertEquals(0.4, t.width, eps)
        assertEquals(0.55, t.opacity, eps)
    }

    @Test
    fun quarterTicksAreLongestAndWidest() {
        val quarters = ClockFace.ticks().takeLast(4)
        assertEquals(listOf(0.0, 90.0, 180.0, 270.0), quarters.map { it.angleDeg })
        quarters.forEach {
            assertEquals(40.5, it.inner, eps)
            assertEquals(1.8, it.width, eps)
        }
    }

    @Test
    fun hourTicksSitEveryThirtyDegrees() {
        val hours = ClockFace.ticks().subList(60, 72)
        assertEquals((0 until 12).map { it * 30.0 }, hours.map { it.angleDeg })
        hours.forEach { assertEquals(43.0, it.inner, eps) }
    }

    @Test
    fun handsMatchPrototype() {
        assertEquals(Hand(22.0, 2.6, 7.0), ClockFace.HOUR)
        assertEquals(Hand(36.0, 1.8, 7.0), ClockFace.MINUTE)
        assertEquals(Hand(41.0, 0.7, 9.0), ClockFace.SECOND)
    }
}
