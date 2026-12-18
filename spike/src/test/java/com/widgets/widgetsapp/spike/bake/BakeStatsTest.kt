package com.widgets.widgetsapp.spike.bake

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BakeStatsTest {
    @Test
    fun emptyGivesNull() {
        assertNull(BakeStats.of(emptyList()))
    }

    @Test
    fun oddCountUsesMiddleValue() {
        val s = BakeStats.of(listOf(30.0, 10.0, 20.0))!!
        assertEquals(BakeStats(3, 10.0, 20.0, 30.0, 30.0), s)
    }

    @Test
    fun evenCountAveragesMiddleValues() {
        assertEquals(25.0, BakeStats.of(listOf(10.0, 20.0, 30.0, 40.0))!!.median, 1e-9)
    }

    @Test
    fun p95UsesNearestRank() {
        val samples = (1..20).map { it.toDouble() }
        assertEquals(19.0, BakeStats.of(samples)!!.p95, 1e-9)
    }

    @Test
    fun formatShowsAllFields() {
        assertEquals(
            "n=1 min=5.0 median=5.0 p95=5.0 max=5.0 ms",
            BakeStats.of(listOf(5.0))!!.format()
        )
    }
}
