package com.widgets.widgetsapp.core.fabric.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StripPlanTest {
    @Test
    fun smallBakesAndOneStripStayInOneBand() {
        assertEquals(listOf(StripPlan.Band(0, 292)), StripPlan.bands(292, 292, 4))
        assertEquals(listOf(StripPlan.Band(0, 1068)), StripPlan.bands(624, 1068, 1))
    }

    @Test
    fun fourByTwoSplitsIntoFourAlignedBands() {
        assertEquals(
            listOf(
                StripPlan.Band(0, 80),
                StripPlan.Band(80, 80),
                StripPlan.Band(160, 80),
                StripPlan.Band(240, 52)
            ),
            StripPlan.bands(624, 292, 4)
        )
    }

    @Test
    fun bandsCoverTheHeightWithAlignedTops() {
        listOf(304 to 4, 528 to 4, 1068 to 4, 1068 to 3, 401 to 2).forEach { (h, n) ->
            val bands = StripPlan.bands(624, h, n)
            assertTrue("$h/$n: ${bands.size} bands", bands.size in 2..n)
            assertEquals(h, bands.sumOf { it.height })
            bands.zipWithNext { a, b -> assertEquals(a.top + a.height, b.top) }
            assertTrue(bands.all { it.top % StripPlan.ALIGN == 0 && it.height > 0 })
        }
    }

    @Test
    fun lowerThresholdSplitsTwoByTwo() {
        assertEquals(4, StripPlan.bands(292, 292, 4, 60_000).size)
        assertEquals(1, StripPlan.bands(146, 146, 4, 60_000).size)
    }

    @Test
    fun poolHasFourThreads() {
        assertEquals(4, BakePool.THREADS)
        assertEquals(BakePool.THREADS, FabricEngine.DEFAULT_STRIPS)
    }
}
