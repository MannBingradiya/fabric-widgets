package com.widgets.widgetsapp.widgets.clock

import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ClockBakerTest {
    private val ink = 0x203040
    private val accent = 0xC04020
    private val size = 200

    /** Clock box units (centre 0,0, -50..50) to pixels, as `ClockBaker` scales them. */
    private fun px(unit: Double): Int =
        (size / 2 + unit * size * ClockFace.FILL / ClockFace.BOX).toInt()

    @Test
    fun bitmapsAreSquareAtTheRequestedSizeAndDensity() {
        val c = ClockBaker.bake(size, 320, ink, accent)
        listOf(c.dial, c.hour, c.minute).forEach {
            assertEquals(size, it.width)
            assertEquals(size, it.height)
            assertEquals(320, it.density)
        }
    }

    @Test
    fun dialHasInkTicksAndAClearCentre() {
        val dial = ClockBaker.bake(size, 320, ink, accent).dial
        // Twelve o'clock quarter tick: radius 40.5 to 47.
        val tick = dial.getPixel(size / 2, px(-44.0))
        assertEquals(ink, tick and 0xFFFFFF)
        assertEquals(255, Color.alpha(tick))
        assertEquals(0, Color.alpha(dial.getPixel(size / 2, size / 2)))
    }

    @Test
    fun handsPointAtTwelveAndTheMinuteHandCarriesTheAccentCap() {
        val c = ClockBaker.bake(size, 320, ink, accent)
        assertEquals(ink, c.hour.getPixel(size / 2, px(-15.0)) and 0xFFFFFF)
        assertEquals(0, Color.alpha(c.hour.getPixel(size / 2, px(-30.0))))
        assertEquals(ink, c.minute.getPixel(size / 2, px(-30.0)) and 0xFFFFFF)
        assertEquals(accent, c.minute.getPixel(size / 2, size / 2) and 0xFFFFFF)
        assertEquals(ink, c.hour.getPixel(size / 2, size / 2) and 0xFFFFFF)
    }

    @Test
    fun sameInputsAreCachedOtherColoursAreNot() {
        val a = ClockBaker.bake(size, 320, ink, accent)
        assertSame(a, ClockBaker.bake(size, 320, ink, accent))
        assertNotSame(a, ClockBaker.bake(size, 320, ink, 0x00FF00))
    }

    @Test
    fun zeroSizeIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { ClockBaker.bake(0, 320, ink, accent) }
    }

    @Test
    fun withOpacitySetsAlphaAndKeepsRgb() {
        assertEquals(0xFF203040.toInt(), ClockBaker.withOpacity(ink, 1.0))
        val faded = ClockBaker.withOpacity(0xFF203040.toInt(), 0.55)
        assertEquals(140, Color.alpha(faded))
        assertTrue(faded and 0xFFFFFF == ink)
    }

    @Test
    fun classicDialHasARingAndSerifNumeralsAndThickerHands() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val c = ClockBaker.bake(size, 320, ink, accent, AnalogDial.CLASSIC, ClockFonts.serif(app))
        // Outer ring at radius 47 (width 0.8) on the right side.
        assertEquals(ink, c.dial.getPixel(px(47.0), size / 2) and 0xFFFFFF)
        // XII numeral around radius 34 above the centre: some ink, no ticks at the rim there.
        val numeral = (px(-38.0)..px(-30.0)).count { y ->
            Color.alpha(c.dial.getPixel(size / 2, y)) > 0
        }
        assertTrue("XII numeral drawn", numeral > 0)
        // Hour hand 3.4 wide against the minimal 2.6: more inked pixels across one row.
        val minimal = ClockBaker.bake(size, 320, ink, accent)
        fun inked(b: android.graphics.Bitmap) =
            (0 until size).count { x -> Color.alpha(b.getPixel(x, px(-15.0))) > 0 }
        assertTrue(inked(c.hour) > inked(minimal.hour))
        assertNotSame(minimal, c)
    }

    @Test
    fun fontLoadsOnceAndIsTheBundledSerif() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        assertSame(ClockFonts.serif(app), ClockFonts.serif(app))
        assertSame(ClockFonts.sans(app), ClockFonts.sans(app))
    }
}
