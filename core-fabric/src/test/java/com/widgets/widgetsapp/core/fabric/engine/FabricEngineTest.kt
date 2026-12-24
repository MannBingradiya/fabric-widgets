package com.widgets.widgetsapp.core.fabric.engine

import android.graphics.Bitmap
import android.graphics.Color
import com.widgets.widgetsapp.core.fabric.color.Appearance
import com.widgets.widgetsapp.core.fabric.color.ColorMath
import com.widgets.widgetsapp.core.fabric.color.ColorRequest
import com.widgets.widgetsapp.core.fabric.color.ColorResolver
import com.widgets.widgetsapp.core.fabric.color.ContrastRole
import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Pixel checks on real bakes (Robolectric native graphics). Density 2, 4x2-sized patch. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FabricEngineTest {
    private val ivory = ColorRequest(FabricPresets.byKey("ivory")!!, Appearance.LIGHT)
    private val spec = FabricSpec(ivory, 672, 352, 2f, "w1", stitch = StitchStyle.NONE)

    private fun alpha(b: Bitmap, x: Int, y: Int) = Color.alpha(b.getPixel(x, y))

    private fun rgb(b: Bitmap, x: Int, y: Int) = b.getPixel(x, y) and 0xFFFFFF

    @Test
    fun bakeHasExactSizeOpaquePatchAndClearCorners() {
        val b = FabricEngine().bake(spec)
        assertEquals(672, b.width)
        assertEquals(352, b.height)
        assertEquals(255, alpha(b, 336, 176))
        assertTrue("corner outside the shape: faint shadow only", alpha(b, 26, 26) < 10)
        assertEquals("margin above the patch", 0, alpha(b, 336, 2))
        assertTrue("shadow below the patch", alpha(b, 336, 340) > 0)
    }

    @Test
    fun withoutTilesCentreIsCloseToTheBaseColour() {
        val b = FabricEngine().bake(spec)
        val base = ColorResolver.resolve(ivory).base
        val centre = rgb(b, 336, 176)
        assertTrue(
            "centre ${ColorMath.toHex(centre)} vs base ${ColorMath.toHex(base)}",
            ColorMath.contrast(centre, base) < 1.15
        )
    }

    @Test
    fun everyShapeClipsItsCorners() {
        PatchShape.entries.forEach { shape ->
            val b = FabricEngine().bake(spec.copy(shape = shape, shadow = false))
            assertEquals("$shape corner", 0, alpha(b, 1, 1))
            assertEquals("$shape centre", 255, alpha(b, 336, 176))
        }
        val circle = FabricEngine().bake(spec.copy(shape = PatchShape.CIRCLE, shadow = false))
        assertEquals("circle is square and centred", 0, alpha(circle, 100, 176))
    }

    @Test
    fun stitchesChangeTheEdgeAndEveryStyleBakes() {
        val plain = FabricEngine().bake(spec)
        listOf(StitchStyle.RUNNING, StitchStyle.TOPSTITCH, StitchStyle.BLANKET).forEach { style ->
            val b = FabricEngine().bake(spec.copy(stitch = style))
            val differs = (40 until 632).count { x ->
                b.getPixel(x, 24 + 2 * 9) !=
                    plain.getPixel(x, 24 + 2 * 9)
            }
            assertTrue("$style changed $differs pixels on the stitch line", differs > 40)
        }
    }

    @Test
    fun lowOpacityLeavesOutStitchesAndIsTranslucent() {
        val b = FabricEngine().bake(
            spec.copy(stitch = StitchStyle.RUNNING, backgroundOpacity = 0.3f, shadow = false)
        )
        val a = alpha(b, 336, 176)
        assertTrue("alpha $a", a in 60..140)
        val plain = FabricEngine().bake(spec.copy(backgroundOpacity = 0.3f, shadow = false))
        assertEquals(plain.getPixel(80, 18), b.getPixel(80, 18))
    }

    @Test
    fun tilesAreUsedWhenPresentAndOffsetPerInstance() {
        val tile = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply {
            for (x in 0 until 16) {
                for (y in 0 until 16) {
                    setPixel(
                        x,
                        y,
                        if ((x / 4 + y / 4) % 2 ==
                            0
                        ) {
                            Color.BLACK
                        } else {
                            Color.WHITE
                        }
                    )
                }
            }
        }
        val asked = java.util.Collections.synchronizedList(mutableListOf<String>())
        val engine = FabricEngine({ name ->
            asked += name
            tile
        })
        val a = engine.bake(spec)
        // Each band of a large bake (#110) asks for the tiles, so compare the names, not the count.
        assertEquals(setOf(TileNames.FOLD, TileNames.WARP, "linen-ivory"), asked.toSet())
        val plain = FabricEngine().bake(spec)
        assertNotEquals(plain.getPixel(336, 176), a.getPixel(336, 176))
        val other = engine.bake(spec.copy(instanceId = "w2"))
        val diff = (30 until 640 step 7).count { x -> a.getPixel(x, 176) != other.getPixel(x, 176) }
        assertTrue("instance offset moves the texture ($diff)", diff > 10)
    }

    @Test
    fun badSizeThrows() {
        assertThrows(IllegalArgumentException::class.java) {
            FabricEngine().bake(spec.copy(widthPx = 0))
        }
    }

    @Test
    fun fallbackIsNeverBlankEvenForBadSizes() {
        val b = FabricEngine().fallback(spec.copy(stitch = StitchStyle.RUNNING))
        assertEquals(255, alpha(b, 336, 176))
        assertEquals(ColorResolver.resolve(ivory).base, rgb(b, 336, 176))
        val hemY = (6 * 2) + 1
        assertNotEquals("hem line drawn", ColorResolver.resolve(ivory).base, rgb(b, 336, hemY))
        val tiny = FabricEngine().fallback(spec.copy(widthPx = 0, heightPx = -3, density = 0f))
        assertEquals(1, tiny.width)
        assertTrue(alpha(tiny, 0, 0) > 0)
        val ghost = FabricEngine().fallback(spec.copy(backgroundOpacity = 0f, shadow = false))
        assertTrue("still visible", alpha(ghost, 336, 176) > 0)
    }

    @Test
    fun inkStaysReadableOnTheBakedClothForEveryPreset() {
        FabricPresets.ALL.forEach { preset ->
            Appearance.entries.forEach { appearance ->
                val request = ColorRequest(preset, appearance)
                val b = FabricEngine().bake(spec.copy(colors = request))
                val behind = averageRgb(b, 200..470, 140..210)
                val ink = ColorResolver.resolve(request).ink
                val ratio = ColorMath.contrast(ink, behind)
                assertTrue(
                    "${preset.key} $appearance %.2f".format(ratio),
                    ratio >= ContrastRole.PRIMARY_TEXT.minimum * 0.9
                )
            }
        }
    }

    private fun averageRgb(b: Bitmap, xs: IntRange, ys: IntRange): Int {
        var r = 0L
        var g = 0L
        var bl = 0L
        var n = 0
        for (x in xs step 5) {
            for (y in ys step 5) {
                val p = b.getPixel(x, y)
                r += Color.red(p)
                g += Color.green(p)
                bl += Color.blue(p)
                n++
            }
        }
        return ColorMath.rgb((r / n).toInt(), (g / n).toInt(), (bl / n).toInt())
    }
}
