package com.widgets.widgetsapp.widgets.calendar

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.widgets.widgetsapp.core.fabric.engine.PatchShape
import com.widgets.widgetsapp.widgets.clock.ClockFonts
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import com.widgets.widgetsapp.widgets.render.PatchPixels
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CalendarFacesTest {
    private val app = RuntimeEnvironment.getApplication()
    private val tall = FabricChoice().toSpec(400, 600, 2f, "t", night = false)
    private val pill =
        FabricChoice().toSpec(600, 300, 2f, "t", night = false, shape = PatchShape.PILL)
    private val fonts get() = ClockFonts.serif(app) to ClockFonts.sans(app)
    private val accent = Color.rgb(220, 40, 40)
    private val ink = CalendarInk(Color.BLACK, Color.GRAY, accent)
    private val date = LocalDate.of(2026, 3, 9)

    @Test
    fun patchPixelsSitInsideTheBakeWithItsEm() {
        val p = PatchPixels.of(tall)
        assertTrue(p.left > 0 && p.top > 0 && p.left + p.width < 400 && p.top + p.height < 600)
        assertEquals(0.16f * p.width, p.em, 0.01f)
    }

    @Test
    fun verticalLayoutFollowsThePrototypeUnits() {
        val l = VerticalCalendarLayout.of(tall)
        val w = l.patch.width
        val h = l.patch.height
        assertEquals(minOf(0.125f * h, 0.078f * w), l.weekdayPx, 0.01f)
        assertEquals(minOf(0.40f * w, 0.24f * h), l.dayPx, 0.01f)
        assertEquals(minOf(0.17f * h, 0.105f * w), l.monthPx, 0.01f)
        assertEquals(Math.round(0.2f * l.patch.em), l.gapPx)
    }

    @Test
    fun ovalLayoutFollowsThePrototypeUnits() {
        val l = OvalCalendarLayout.of(pill)
        val w = l.patch.width
        val h = l.patch.height
        assertEquals(minOf(0.52f * h, 0.24f * w), l.dayPx, 0.01f)
        assertEquals(minOf(0.17f * h, 0.105f * w), l.weekdayPx, 0.01f)
        assertEquals(minOf(0.125f * h, 0.078f * w), l.monthPx, 0.01f)
        assertEquals(Math.round(0.6f * l.patch.em), l.gapPx)
    }

    @Test
    fun datePatternsMatchThePrototype() {
        assertEquals("Monday", CalendarText.format(date, CalendarText.WEEKDAY_LONG, Locale.UK))
        assertEquals("Mon", CalendarText.format(date, CalendarText.WEEKDAY_SHORT, Locale.UK))
        assertEquals("9", CalendarText.format(date, CalendarText.DAY, Locale.UK))
        assertEquals("March 2026", CalendarText.format(date, CalendarText.MONTH_YEAR, Locale.UK))
        assertEquals("March", CalendarText.format(date, CalendarText.MONTH, Locale.UK))
    }

    @Test
    fun verticalPainterCentresAColumnWithAccentWeekdayOnTop() {
        val l = VerticalCalendarLayout.of(tall)
        val out = Bitmap.createBitmap(400, 600, Bitmap.Config.ARGB_8888)
        CalendarPainter.drawVertical(Canvas(out), l, fonts, date, ink)
        val rows = (0 until 600).filter { y -> (0 until 400).any { out.getPixel(it, y) != 0 } }
        val top = rows.first() - l.patch.top
        val bottom = l.patch.top + l.patch.height - 1 - rows.last()
        assertTrue("column centred: $top vs $bottom", abs(top - bottom) < 20)
        val firstRed = rows.first { y -> (0 until 400).any { isAccent(out.getPixel(it, y)) } }
        assertTrue("weekday is the top line", firstRed - rows.first() < 4)
    }

    @Test
    fun ovalPainterCentresARow() {
        val l = OvalCalendarLayout.of(pill)
        val out = Bitmap.createBitmap(600, 300, Bitmap.Config.ARGB_8888)
        CalendarPainter.drawOval(Canvas(out), l, fonts, date, ink)
        val cols = (0 until 600).filter { x -> (0 until 300).any { out.getPixel(x, it) != 0 } }
        val left = cols.first() - l.patch.left
        val right = l.patch.left + l.patch.width - 1 - cols.last()
        assertTrue("row centred: $left vs $right", abs(left - right) < 12)
        assertTrue((0 until 600).any { x -> (0 until 300).any { isAccent(out.getPixel(x, it)) } })
    }

    private fun isAccent(pixel: Int) = pixel and 0xFFFFFF == accent and 0xFFFFFF
}
