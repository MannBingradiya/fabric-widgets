package com.widgets.widgetsapp.core.network.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test

class RoundedLocationTest {
    @Test
    fun roundsToOneDecimalAndKeepsNoRawValue() {
        val l = RoundedLocation.of(18.9389, 72.8258)
        assertEquals("18.9,72.8", l.key)
        assertEquals(18.9, l.lat, 1e-9)
        assertFalse(l.toString().contains("18"))
        assertEquals("-34.6,-58.4", RoundedLocation.of(-34.6037, -58.3816).key)
    }

    @Test
    fun nearbyPointsShareAKey() {
        assertEquals(RoundedLocation.of(18.91, 72.82), RoundedLocation.of(18.94, 72.79))
        assertEquals(
            RoundedLocation.of(18.91, 72.82).hashCode(),
            RoundedLocation.of(18.94, 72.79).hashCode()
        )
        assertNotEquals(RoundedLocation.of(18.91, 72.82), RoundedLocation.of(19.0, 72.8))
        assertNotEquals(RoundedLocation.of(18.91, 72.82), "18.9,72.8")
    }

    @Test
    fun aStoredKeyReadsBack() {
        assertEquals(RoundedLocation.of(18.9, 72.8), RoundedLocation.parse("18.9,72.8"))
        assertEquals(null, RoundedLocation.parse(null))
        assertEquals(null, RoundedLocation.parse("18.9"))
        assertEquals(null, RoundedLocation.parse("a,b"))
        assertEquals(null, RoundedLocation.parse("95.0,1.0"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun outOfRangeIsRejected() {
        RoundedLocation.of(91.0, 0.0)
    }
}
