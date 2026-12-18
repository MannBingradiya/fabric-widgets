package com.widgets.widgetsapp.spike.bake

import org.junit.Assert.assertEquals
import org.junit.Test

/** Expected `mix` results come from the prototype's JS `mix` run in Node. */
class ClothPresetsTest {
    @Test
    fun mixMatchesPrototype() {
        assertEquals("#9a8356", mixHex("#c8a96a", "#2e2b27", 0.3))
        assertEquals("#cdc7bb", mixHex("#bdb7aa", "#f1ede4", 0.3))
    }

    private fun mixHex(a: String, b: String, t: Double) =
        ColorMath.toHex(ColorMath.mix(ColorMath.parse(a), ColorMath.parse(b), t))

    @Test
    fun linenThreadBlendsAccentTowardInk() {
        assertEquals("#9a8356", ColorMath.toHex(ClothPresets.IVORY.threadColor(dark = false)))
    }

    @Test
    fun denimThreadIsTheAccent() {
        assertEquals("#d6b36a", ColorMath.toHex(ClothPresets.INDIGO.threadColor(dark = false)))
    }

    @Test
    fun weaveTilesFollowThePrototype() {
        assertEquals("wts_ivory", ClothPresets.IVORY.weaveTile)
        assertEquals("wts_char", ClothPresets.CHARCOAL.weaveTile)
        assertEquals("dts_raw", ClothPresets.INDIGO.weaveTile)
    }

    @Test
    fun alphaSetsOpacity() {
        assertEquals(0x80FFFFFF.toInt(), ColorMath.alpha(ColorMath.parse("#ffffff"), 0.5))
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseRejectsShortHex() {
        ColorMath.parse("#fff")
    }
}
