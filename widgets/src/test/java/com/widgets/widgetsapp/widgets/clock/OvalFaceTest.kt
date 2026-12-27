package com.widgets.widgetsapp.widgets.clock

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.widgets.widgetsapp.core.fabric.engine.PatchShape
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import java.time.LocalDateTime
import java.util.Locale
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
class OvalFaceTest {
    private val app = RuntimeEnvironment.getApplication()
    private val spec =
        FabricChoice().toSpec(600, 300, 2f, "t", night = false, shape = PatchShape.PILL)

    @Test
    fun layoutFollowsThePrototypeUnits() {
        val l = OvalLayout.of(spec)
        assertEquals(PatchShape.PILL, spec.shape)
        assertTrue(l.left + l.width <= 600 && l.top + l.height <= 300)
        assertEquals(minOf(0.46f * l.height, 0.22f * l.width), l.timePx, 0.01f)
        assertEquals(minOf(0.125f * l.height, 0.078f * l.width), l.smallPx, 0.01f)
        assertEquals(Math.round(0.7f * 0.16f * l.height), l.gapPx)
    }

    @Test
    fun weekdayAndDateAreShort() {
        val at = LocalDateTime.of(2026, 3, 9, 7, 5)
        assertEquals("Mon", OvalLayout.weekday(at, Locale.UK))
        assertEquals("9 Mar", OvalLayout.dayMonth(at, Locale.UK))
    }

    @Test
    fun painterCentresTheRowWithAccentWeekday() {
        val l = OvalLayout.of(spec)
        val out = Bitmap.createBitmap(600, 300, Bitmap.Config.ARGB_8888)
        val accent = Color.rgb(220, 40, 40)
        OvalPainter.draw(
            Canvas(out),
            l,
            ClockFonts.sans(app),
            Triple("12:58", "Mon", "9 Mar"),
            Color.BLACK,
            accent,
            Color.GRAY
        )
        val inked = (0 until 600).filter { x -> (0 until 300).any { out.getPixel(x, it) != 0 } }
        val leftGap = inked.first() - l.left
        val rightGap = l.left + l.width - 1 - inked.last()
        assertTrue("row centred: $leftGap vs $rightGap", kotlin.math.abs(leftGap - rightGap) < 12)
        val red = (0 until 600).sumOf { x ->
            (0 until 300).count { y -> out.getPixel(x, y) and 0xFFFFFF == accent and 0xFFFFFF }
        }
        assertTrue("accent weekday drawn", red > 0)
    }
}
