package com.widgets.widgetsapp.widgets.clock

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import java.time.LocalDateTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
class DigitalFaceTest {
    private val app = RuntimeEnvironment.getApplication()
    private val spec = FabricChoice().toSpec(400, 400, 2f, "t", night = false)

    @Test
    fun definitionsPickTheirFace() {
        assertEquals(DigitalFace.OCEAN, DigitalFace.forDefinition(ClockDigital.DEFINITION_ID))
        assertEquals(DigitalFace.SERIF, DigitalFace.forDefinition(ClockDigital.SERIF_ID))
        assertEquals(DigitalFace.OCEAN, DigitalFace.forDefinition("gone-0"))
        assertTrue(DigitalFace.OCEAN.wave && !DigitalFace.OCEAN.serif)
        assertTrue(!DigitalFace.SERIF.wave && DigitalFace.SERIF.serif)
        assertEquals(ClockFonts.sans(app), DigitalFace.OCEAN.typeface(app))
        assertEquals(ClockFonts.serif(app), DigitalFace.SERIF.typeface(app))
    }

    @Test
    fun layoutFollowsThePrototypeUnits() {
        val l = DigitalLayout.of(spec)
        assertTrue(l.left >= 0 && l.top >= 0)
        assertTrue(l.left + l.width <= 400 && l.top + l.height <= 400)
        // Square patch: the width terms are the smaller ones.
        assertEquals(0.23f * l.width, l.timePx, 0.01f)
        assertEquals(0.078f * l.width, l.datePx, 0.01f)
        assertEquals(Math.round(0.3f * l.height), l.waveHeightPx)
        // At least the 12 dp stitch clearance.
        assertTrue(l.paddingPx >= 24)
    }

    @Test
    fun wideWidgetSizesTextByHeight() {
        val wide = DigitalLayout.of(FabricChoice().toSpec(800, 300, 2f, "t", night = false))
        assertEquals(0.38f * wide.height, wide.timePx, 0.01f)
        assertEquals(0.125f * wide.height, wide.datePx, 0.01f)
    }

    @Test
    fun timeFollowsThePhoneSettingAndDateIsShort() {
        val at = LocalDateTime.of(2026, 3, 9, 7, 5)
        assertEquals("7:05", DigitalPainter.timeText(at, is24 = false, Locale.UK))
        assertEquals("07:05", DigitalPainter.timeText(at, is24 = true, Locale.UK))
        assertEquals("19:05", DigitalPainter.timeText(at.withHour(19), is24 = true, Locale.UK))
        assertEquals("7:05", DigitalPainter.timeText(at.withHour(19), is24 = false, Locale.UK))
        assertEquals("Mon, 9 Mar", DigitalPainter.dateText(at, Locale.UK))
    }

    @Test
    fun waveFillsTheBottomInTheAccentAtFortyPercent() {
        val accent = Color.rgb(200, 60, 40)
        val wave = WaveBaker.bake(200, 60, accent, 0f)
        assertEquals(200, wave.width)
        assertEquals(60, wave.height)
        val bottom = wave.getPixel(100, 58)
        assertEquals(102, Color.alpha(bottom))
        assertEquals(accent and 0xFFFFFF, bottom and 0xFFFFFF)
        // The crest at x=25 (y=10 of 20) leaves the top quarter clear there.
        assertEquals(0, Color.alpha(wave.getPixel(50, 5)))
        // Rounded bottom corners are clipped.
        val rounded = WaveBaker.bake(200, 60, accent, 30f)
        assertEquals(0, Color.alpha(rounded.getPixel(1, 59)))
    }

    @Test
    fun painterDrawsTimeDateAndWave() {
        val l = DigitalLayout.of(spec)
        val out = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        val wave = WaveBaker.bake(l.width, l.waveHeightPx, Color.BLUE, l.bottomRadiusPx)
        DigitalPainter.draw(
            Canvas(out),
            l,
            ClockFonts.sans(app),
            "12:58",
            "Mon, 9 Mar",
            Color.BLACK,
            Color.GRAY,
            wave
        )
        val textRow = (l.top + l.height / 2 - (l.timePx / 2).toInt())
        val inked = (l.left until l.left + l.width).count { out.getPixel(it, textRow) != 0 }
        assertTrue("time drawn", inked > 0)
        val left = (0 until l.left + l.paddingPx - 2).count { out.getPixel(it, textRow) != 0 }
        assertEquals("text starts at the padding", 0, left)
        assertNotEquals(0, Color.alpha(out.getPixel(l.left + l.width / 2, l.top + l.height - 2)))
        assertFalse(out.isRecycled)
    }
}
