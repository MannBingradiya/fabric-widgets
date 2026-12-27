package com.widgets.widgetsapp.widgets.preview

import android.graphics.Color
import com.widgets.widgetsapp.core.fabric.engine.FabricEngine
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import com.widgets.widgetsapp.widgets.battery.BatteryDots
import com.widgets.widgetsapp.widgets.battery.BatteryRing
import com.widgets.widgetsapp.widgets.calendar.CalendarOval
import com.widgets.widgetsapp.widgets.calendar.CalendarVertical
import com.widgets.widgetsapp.widgets.clock.ClockAnalog
import com.widgets.widgetsapp.widgets.clock.ClockDigital
import com.widgets.widgetsapp.widgets.clock.ClockFace
import com.widgets.widgetsapp.widgets.clock.ClockOval
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import com.widgets.widgetsapp.widgets.shortcut.AppShortcut
import com.widgets.widgetsapp.widgets.shortcut.AppShortcutOptions
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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
class PreviewRendererTest {
    private val renderer = FabricRenderer(FabricEngine(), 8_000_000, Dispatchers.Unconfined)
    private val app = RuntimeEnvironment.getApplication()
    private val preview = PreviewRenderer(renderer, app, Dispatchers.Unconfined)
    private val frame = PreviewFrame(sizeDp = 180f, density = 2f, densityDpi = 320, night = false)

    @Test
    fun handAnglesFollowTheTime() {
        assertEquals(0f to 0f, PreviewRenderer.handAngles(LocalTime.of(12, 0)))
        assertEquals(90f to 0f, PreviewRenderer.handAngles(LocalTime.of(15, 0)))
        assertEquals(105f to 180f, PreviewRenderer.handAngles(LocalTime.of(3, 30)))
        assertEquals(0.1f, PreviewRenderer.handAngles(LocalTime.of(0, 0, 1)).second, 1e-4f)
    }

    @Test
    fun previewIsTheWidgetSquareWithTheClockOnTheCloth() = runBlocking {
        val choice = FabricChoice(appearance = "LIGHT")
        val bitmap = preview.render(AN0, choice, frame, LocalTime.of(15, 0))
        assertEquals(360, bitmap.width)
        assertEquals(360, bitmap.height)
        val spec = choice.toSpec(360, 360, 2f, PreviewRenderer.PREVIEW_ID, false)
        val baked = renderer.bake(spec)
        // The accent cap sits on the centre; the cached cloth is not drawn on.
        assertEquals(baked.colors.accent, bitmap.getPixel(180, 180) and 0xFFFFFF)
        assertNotEquals(bitmap.getPixel(180, 180), baked.bitmap.getPixel(180, 180))
    }

    @Test
    fun handsAreTurnedToTheTime() = runBlocking {
        val bitmap = preview.render(
            AN0,
            FabricChoice(appearance = "LIGHT"),
            frame,
            LocalTime.of(15, 0)
        )
        val clockPx = 2 * (180 - 2 * 12 - 2 * 12) // clock side: patch minus 12 dp inset, at 2x
        val unit = clockPx * ClockFace.FILL / ClockFace.BOX
        val ink = renderer.bake(
            FabricChoice(appearance = "LIGHT").toSpec(360, 360, 2f, "preview", false)
        )
            .colors.ink
        // 15:00: hour hand at 3 o'clock (right), minute hand at 12 (up).
        val right = bitmap.getPixel((180 + 15 * unit).toInt(), 180)
        val up = bitmap.getPixel(180, (180 - 30 * unit).toInt())
        assertEquals(ink, right and 0xFFFFFF)
        assertEquals(ink, up and 0xFFFFFF)
        assertEquals(255, Color.alpha(right))
    }

    @Test
    fun injectedConstructorRendersOnTheDefaultDispatcher() = runBlocking {
        val bitmap = PreviewRenderer(
            renderer,
            app
        ).render(AN0, FabricChoice(), frame, LocalTime.NOON)
        assertEquals(360, bitmap.width)
    }

    @Test
    fun nightFollowsTheFrameForSystem() = runBlocking {
        val light = preview.render(AN0, FabricChoice(), frame, LocalTime.NOON)
        val dark = preview.render(AN0, FabricChoice(), frame.copy(night = true), LocalTime.NOON)
        assertNotEquals(light.getPixel(60, 180), dark.getPixel(60, 180))
    }

    @Test
    fun classicDefinitionDrawsItsRingOnThePreview() = runBlocking {
        val choice = FabricChoice(appearance = "LIGHT")
        val minimal = preview.render(AN0, choice, frame, LocalTime.NOON)
        val classic = preview.render(ClockAnalog.CLASSIC_ID, choice, frame, LocalTime.NOON)
        assertEquals(minimal.width, classic.width)
        var differ = 0
        for (x in 0 until minimal.width step 4) {
            for (y in 0 until minimal.height step 4) {
                if (minimal.getPixel(x, y) != classic.getPixel(x, y)) differ++
            }
        }
        assertTrue("dials should differ", differ > 0)
    }

    @Test
    fun digitalDefinitionsDrawTextAndOceanItsWave() = runBlocking {
        val choice = FabricChoice(appearance = "LIGHT")
        val cloth = renderer.bake(
            choice.toSpec(360, 360, 2f, PreviewRenderer.PREVIEW_ID, night = false)
        ).bitmap
        val ocean = preview.render(ClockDigital.DEFINITION_ID, choice, frame, LocalTime.of(10, 8))
        val serif = preview.render(ClockDigital.SERIF_ID, choice, frame, LocalTime.of(10, 8))
        fun changed(b: android.graphics.Bitmap, rows: IntRange) = rows.sumOf { y ->
            (0 until b.width step 3).count { x -> b.getPixel(x, y) != cloth.getPixel(x, y) }
        }
        val middle = 140..220
        val bottom = 300..330
        assertTrue("ocean text", changed(ocean, middle) > 0)
        assertTrue("serif text", changed(serif, middle) > 0)
        assertTrue("ocean wave", changed(ocean, bottom) > 0)
        assertEquals("no wave on serif", 0, changed(serif, bottom))
    }

    @Test
    fun ovalPreviewIsAPillWithText() = runBlocking {
        val oval = preview.render(
            ClockOval.DEFINITION_ID,
            FabricChoice(appearance = "LIGHT"),
            frame,
            LocalTime.of(9, 41)
        )
        assertEquals(360, oval.width)
        assertEquals(180, oval.height)
        // Pill ends: the corners are outside the patch.
        assertEquals(0, android.graphics.Color.alpha(oval.getPixel(20, 20)))
        // Text on the middle row: several colour changes across it.
        val row = (0 until oval.width).map { oval.getPixel(it, oval.height / 2) }
        assertTrue(row.zipWithNext().count { (a, b) -> a != b } > 20)
    }

    @Test
    fun frameFollowsTheCellRatio() {
        assertEquals(360 to 360, PreviewRenderer.frameSize(360, "2x2"))
        assertEquals(360 to 180, PreviewRenderer.frameSize(360, "2x1"))
        assertEquals(240 to 360, PreviewRenderer.frameSize(360, "2x3"))
        assertEquals(360 to 360, PreviewRenderer.frameSize(360, null))
        assertEquals(360 to 360, PreviewRenderer.frameSize(360, "oval"))
    }

    @Test
    fun calendarPreviewsUseTheirShapeAndDrawText() = runBlocking {
        val choice = FabricChoice(appearance = "LIGHT")
        val vertical = preview.render(CalendarVertical.DEFINITION_ID, choice, frame, LocalTime.NOON)
        val oval = preview.render(CalendarOval.DEFINITION_ID, choice, frame, LocalTime.NOON)
        assertEquals(240 to 360, vertical.width to vertical.height)
        assertEquals(360 to 180, oval.width to oval.height)
        assertEquals(0, android.graphics.Color.alpha(oval.getPixel(20, 20)))
        listOf(vertical, oval).forEach { b ->
            val row = (0 until b.width).map { b.getPixel(it, b.height / 2) }
            assertTrue(row.zipWithNext().count { (x, y) -> x != y } > 10)
        }
    }

    @Test
    fun batteryPreviewsUseTheirCellRatio() = runBlocking {
        val choice = FabricChoice(appearance = "LIGHT")
        val ring = preview.render(BatteryRing.DEFINITION_ID, choice, frame, LocalTime.NOON)
        val dots = preview.render(BatteryDots.DEFINITION_ID, choice, frame, LocalTime.NOON)
        assertEquals(360 to 360, ring.width to ring.height)
        assertEquals(360 to 90, dots.width to dots.height)
        val row = (0 until ring.width).map { ring.getPixel(it, ring.height / 2) }
        assertTrue(row.zipWithNext().count { (x, y) -> x != y } > 10)
    }

    @Test
    fun shortcutPreviewIsSquareWithAPlaceholderOrTheApp() = runBlocking {
        val choice = FabricChoice(appearance = "LIGHT")
        val empty = preview.render(AppShortcut.DEFINITION_ID, choice, frame, LocalTime.NOON)
        assertEquals(360 to 360, empty.width to empty.height)
        val gone = AppShortcutOptions("com.example.gone", "com.example.gone.Main")
        val missing = preview.render(AppShortcut.DEFINITION_ID, choice, frame, LocalTime.NOON, gone)
        assertEquals(360 to 360, missing.width to missing.height)
    }

    private companion object {
        const val AN0 = ClockAnalog.DEFINITION_ID
    }
}
