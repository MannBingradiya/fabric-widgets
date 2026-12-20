package com.widgets.widgetsapp.spike.stale

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StalenessStatsTest {
    private val min = 60_000L

    private fun run(atMin: Long, saver: Boolean = false, charging: Boolean = false) =
        S7Event(S7Worker.KIND_RUN, atMin * min, saver, false, 10, charging, 0)

    @Test
    fun csvRoundTrips() {
        val e = S7Event("run", 123L, true, false, 40, true, 2)
        assertEquals(e, S7Event.parse(e.toCsv()))
    }

    @Test
    fun headerAndBrokenLinesAreSkipped() {
        assertNull(S7Event.parse(S7Event.HEADER))
        assertNull(S7Event.parse("run,abc,true,false,10,false,0"))
        assertNull(S7Event.parse("run,1"))
    }

    @Test
    fun gapsMedianMaxAndLateCount() {
        val events = listOf(run(0), run(15), run(30), run(80), run(95))
        val phase = StalenessStats.phases(events, 15.0).single()
        assertEquals(listOf(15.0, 15.0, 50.0, 15.0), phase.gapsMin)
        assertEquals(15.0, phase.medianGapMin, 0.0)
        assertEquals(50.0, phase.maxGapMin, 0.0)
        assertEquals(1, phase.lateGaps)
    }

    @Test
    fun gapsAcrossBatterySaverSwitchAreDropped() {
        val events = listOf(run(0), run(15), run(200, saver = true), run(260, saver = true))
        val (off, on) = StalenessStats.phases(events, 15.0)
        assertEquals(listOf(15.0), off.gapsMin)
        assertEquals(listOf(60.0), on.gapsMin)
        assertTrue(on.powerSave)
        assertEquals(1, on.lateGaps)
    }

    @Test
    fun startMarkersAreNotRuns() {
        val start = S7Event(S7Worker.KIND_START, 0, false, false, 10, false, 0)
        val phase = StalenessStats.phases(listOf(start, run(15, charging = true)), 15.0).single()
        assertEquals(1, phase.runs)
        assertEquals(1, phase.chargingRuns)
        assertTrue(phase.gapsMin.isEmpty())
    }

    @Test
    fun medianOfEvenAndEmptyLists() {
        assertEquals(2.5, StalenessStats.median(listOf(4.0, 1.0, 2.0, 3.0)), 0.0)
        assertEquals(0.0, StalenessStats.median(emptyList()), 0.0)
    }
}
