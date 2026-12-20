package com.widgets.widgetsapp.widgets.preview

import android.graphics.Color
import com.widgets.widgetsapp.core.fabric.engine.FabricEngine
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import com.widgets.widgetsapp.widgets.clock.ClockFace
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PreviewRendererTest {
    private val renderer = FabricRenderer(FabricEngine(), 8_000_000, Dispatchers.Unconfined)
    private val preview = PreviewRenderer(renderer, Dispatchers.Unconfined)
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
        val bitmap = preview.render(choice, frame, LocalTime.of(15, 0))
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
        val bitmap = preview.render(FabricChoice(appearance = "LIGHT"), frame, LocalTime.of(15, 0))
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
        val bitmap = PreviewRenderer(renderer).render(FabricChoice(), frame, LocalTime.NOON)
        assertEquals(360, bitmap.width)
    }

    @Test
    fun nightFollowsTheFrameForSystem() = runBlocking {
        val light = preview.render(FabricChoice(), frame, LocalTime.NOON)
        val dark = preview.render(FabricChoice(), frame.copy(night = true), LocalTime.NOON)
        assertNotEquals(light.getPixel(60, 180), dark.getPixel(60, 180))
    }
}
