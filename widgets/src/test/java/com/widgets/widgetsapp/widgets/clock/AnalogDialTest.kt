package com.widgets.widgetsapp.widgets.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalogDialTest {
    @Test
    fun minimalIsDialZero() {
        val d = AnalogDial.MINIMAL
        assertEquals(ClockFace.TICKS, d.ticks)
        assertTrue(d.rings.isEmpty() && d.numerals.isEmpty())
        assertEquals(ClockFace.HOUR, d.hour)
        assertEquals(ClockFace.MINUTE, d.minute)
    }

    @Test
    fun classicMatchesPrototypeDialOne() {
        val d = AnalogDial.CLASSIC
        assertTrue(d.ticks.isEmpty())
        assertEquals(listOf(Ring(47.0, 0.8), Ring(44.5, 0.35)), d.rings)
        assertEquals(listOf("XII", "III", "VI", "IX"), d.numerals.map { it.text })
        assertEquals(listOf(0.0, 90.0, 180.0, 270.0), d.numerals.map { it.angleDeg })
        d.numerals.forEach {
            assertEquals(34.0, it.radius, 0.0)
            assertEquals(9.0, it.size, 0.0)
        }
        assertEquals(Hand(23.0, 3.4, 7.0), d.hour)
        assertEquals(Hand(37.0, 2.4, 7.0), d.minute)
    }

    @Test
    fun definitionsPickTheirDial() {
        assertEquals(AnalogDial.MINIMAL, AnalogDial.forDefinition(ClockAnalog.DEFINITION_ID))
        assertEquals(AnalogDial.CLASSIC, AnalogDial.forDefinition(ClockAnalog.CLASSIC_ID))
        assertEquals(AnalogDial.MINIMAL, AnalogDial.forDefinition("gone-0"))
    }
}
