package com.widgets.widgetsapp.core.fabric.color

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorMathTest {
    @Test
    fun parseAndHexRoundTrip() {
        assertEquals(0xF1E9D8, ColorMath.parse("#f1e9d8"))
        assertEquals("#f1e9d8", ColorMath.toHex(0xF1E9D8))
        assertThrows(IllegalArgumentException::class.java) { ColorMath.parse("f1e9d8") }
    }

    @Test
    fun mixMatchesPrototype() {
        // Prototype: mix('#2e2b27', '#f1e9d8', .3) for Ivory Light secondary text.
        assertEquals("#69645c", ColorMath.toHex(ColorMath.mix(0x2E2B27, 0xF1E9D8, 0.3)))
        assertEquals(0xFFFFFF, ColorMath.mix(0x000000, 0xFFFFFF, 1.0))
    }

    @Test
    fun contrastExtremes() {
        assertEquals(21.0, ColorMath.contrast(0x000000, 0xFFFFFF), 1e-9)
        assertEquals(1.0, ColorMath.contrast(0x777777, 0x777777), 1e-9)
    }

    @Test
    fun oklchRoundTripsWithinOneStep() {
        listOf(0xF1E9D8, 0x2D4C78, 0xC4896A, 0x101A2B, 0x000000, 0xFFFFFF, 0x9CC08C).forEach { c ->
            val back = ColorMath.fromOklch(ColorMath.toOklch(c))
            listOf(ColorMath::red, ColorMath::green, ColorMath::blue).forEach { ch ->
                assertTrue(
                    "${ColorMath.toHex(c)} -> ${ColorMath.toHex(back)}",
                    abs(ch(c) - ch(back)) <= 1
                )
            }
        }
    }

    @Test
    fun withLightnessKeepsHue() {
        val indigo = 0x2D4C78
        val lighter = ColorMath.withLightness(indigo, 0.8)
        assertEquals(ColorMath.toOklch(indigo).h, ColorMath.toOklch(lighter).h, 0.05)
        assertEquals(0.8, ColorMath.toOklch(lighter).l, 0.01)
    }
}
