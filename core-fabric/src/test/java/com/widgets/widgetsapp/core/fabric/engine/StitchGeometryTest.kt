package com.widgets.widgetsapp.core.fabric.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Expected values come from running the prototype's own JS (`rrAt`, `rnd`, `stitchSVG` loop) in Node. */
class StitchGeometryTest {
    private val eps = 1e-9

    @Test
    fun rndMatchesPrototype() {
        assertEquals(0.819311730145273, StitchGeometry.rnd(0.0), 1e-6)
        assertEquals(0.562381234842178, StitchGeometry.rnd(5.0), 1e-6)
        assertEquals(0.4919909139825904, StitchGeometry.rnd(91.0), 1e-6)
    }

    @Test
    fun rrAtWalksEveryEdgeAndCorner() {
        assertPoint(15.0, 0.0, StitchGeometry.rrAt(100.0, 50.0, 10.0, 5.0))
        assertPoint(
            94.79425538604202,
            1.2241743810962724,
            StitchGeometry.rrAt(100.0, 50.0, 10.0, 85.0)
        )
        assertPoint(100.0, 14.292036732051034, StitchGeometry.rrAt(100.0, 50.0, 10.0, 100.0))
        assertPoint(81.41592653589794, 50.0, StitchGeometry.rrAt(100.0, 50.0, 10.0, 150.0))
        assertPoint(0.0, 27.123889803846904, StitchGeometry.rrAt(100.0, 50.0, 10.0, 250.0))
    }

    @Test
    fun jsRoundRoundsHalvesUp() {
        assertEquals(13.0, StitchGeometry.jsRound(12.5), eps)
        assertEquals(12.0, StitchGeometry.jsRound(12.4), eps)
    }

    @Test
    fun runningStitchOn4x2MatchesPrototype() {
        val layout = StitchGeometry.layout(312.0, 152.0, 20.0, StitchStyle.RUNNING)
        val row = layout.rows.single()
        assertEquals(3.4, layout.params.thickness, eps)
        assertEquals(44, row.count)
        assertEquals(19.168141447412612, row.step, 1e-9)
        val first = row.segments.first()
        assertEquals(22.77369988203523, first.x0, 1e-9)
        assertEquals(33.824937703259145, first.x1, 1e-9)
        assertEquals(11.0, first.length, eps)
        val last = row.segments.last()
        assertEquals(-0.8932736269819804, last.angle, 1e-9)
        assertEquals(12.0, last.length, eps)
    }

    @Test
    fun topstitchOn4x2HasTwoRows() {
        val layout = StitchGeometry.layout(312.0, 152.0, 20.0, StitchStyle.TOPSTITCH)
        assertEquals(listOf(106, 103), layout.rows.map { it.count })
        assertEquals(listOf(7.0, 11.6), layout.rows.map { it.inset })
        assertEquals(8.4, layout.rows[1].topRadius, 1e-9)
        assertEquals(-0.4847444300997252, layout.rows[1].segments.last().angle, 1e-9)
        assertFalse(layout.params.twisted)
    }

    @Test
    fun blanketStitchTurnsInwardAndFlips() {
        val row = StitchGeometry.layout(312.0, 152.0, 20.0, StitchStyle.BLANKET).rows.single()
        assertEquals(57, row.count)
        val first = row.segments.first()
        assertEquals(21.529250100997302, first.x1, 1e-9)
        assertEquals(12.5, first.y1, 1e-9)
        assertTrue(first.flip)
        assertEquals(1.0093871807963626, row.segments.last().angle, 1e-9)
    }

    @Test
    fun smallTopstitchUsesSmallDimensions() {
        val layout = StitchGeometry.layout(72.0, 72.0, 20.0, StitchStyle.TOPSTITCH)
        assertEquals(1.7, layout.params.thickness, eps)
        assertEquals(listOf(37, 33), layout.rows.map { it.count })
        assertEquals(4.5, layout.rows[0].segments.first().length, eps)
    }

    @Test
    fun tooSmallRowIsSkipped() {
        assertTrue(StitchGeometry.layout(20.0, 20.0, 20.0, StitchStyle.RUNNING).rows.isEmpty())
    }

    private fun assertPoint(x: Double, y: Double, actual: Pair<Double, Double>) {
        assertEquals(x, actual.first, 1e-9)
        assertEquals(y, actual.second, 1e-9)
    }

    @Test
    fun outlineWithEqualRadiiIsRrAtAndArchWalksTheWholePerimeter() {
        listOf(5.0, 85.0, 150.0, 250.0).forEach { s ->
            assertEquals(
                StitchGeometry.rrAt(100.0, 50.0, 10.0, s),
                StitchGeometry.outlineAt(100.0, 50.0, 10.0, 10.0, s)
            )
        }
        val per = StitchGeometry.perimeter(100.0, 80.0, 40.0, 2.0)
        val end = StitchGeometry.outlineAt(100.0, 80.0, 40.0, 2.0, per - 1e-9)
        assertEquals(40.0, end.first, 1e-6)
        assertEquals(0.0, end.second, 1e-6)
        val bottomRight = StitchGeometry.outlineAt(
            100.0,
            80.0,
            40.0,
            2.0,
            20.0 + 20.0 * Math.PI + 38.0
        )
        assertEquals(100.0, bottomRight.first, 1e-6)
        assertEquals(78.0, bottomRight.second, 1e-6)
    }

    @Test
    fun archLayoutUsesBothRadiiAndNoneHasNoParams() {
        val row = StitchGeometry.layout(150.0, 150.0, 70.0, 2.0, StitchStyle.RUNNING).rows.single()
        assertEquals(62.0, row.topRadius, 1e-9)
        assertEquals(2.0, row.bottomRadius, 1e-9)
        assertThrows(IllegalArgumentException::class.java) {
            StitchGeometry.params(StitchStyle.NONE, 100.0, 100.0)
        }
    }
}
