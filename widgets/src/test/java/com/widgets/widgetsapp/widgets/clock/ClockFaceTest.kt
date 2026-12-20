package com.widgets.widgetsapp.widgets.clock

import org.junit.Assert.assertEquals
import org.junit.Test

class ClockFaceTest {
    private val eps = 1e-9

    @Test
    fun dialZeroHasSeventySixTicks() {
        assertEquals(60 + 12 + 4, ClockFace.TICKS.size)
    }

    @Test
    fun minuteTicksAreShortThinAndFaded() {
        val t = ClockFace.TICKS[1]
        assertEquals(6.0, t.angleDeg, eps)
        assertEquals(47.0, t.outer, eps)
        assertEquals(45.6, t.inner, eps)
        assertEquals(0.4, t.width, eps)
        assertEquals(0.55, t.opacity, eps)
    }

    @Test
    fun hourAndQuarterTicks() {
        val hours = ClockFace.TICKS.subList(60, 72)
        assertEquals((0 until 12).map { it * 30.0 }, hours.map { it.angleDeg })
        hours.forEach { assertEquals(43.0, it.inner, eps) }
        val quarters = ClockFace.TICKS.takeLast(4)
        assertEquals(listOf(0.0, 90.0, 180.0, 270.0), quarters.map { it.angleDeg })
        quarters.forEach {
            assertEquals(40.5, it.inner, eps)
            assertEquals(1.8, it.width, eps)
        }
    }

    @Test
    fun handsMatchPrototypeDialZero() {
        assertEquals(Hand(22.0, 2.6, 7.0), ClockFace.HOUR)
        assertEquals(Hand(36.0, 1.8, 7.0), ClockFace.MINUTE)
    }
}
