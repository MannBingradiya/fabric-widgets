package com.widgets.widgetsapp.widgets.fabric

import com.widgets.widgetsapp.core.fabric.color.Appearance
import com.widgets.widgetsapp.core.fabric.engine.StitchStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class FabricChoiceTest {
    @Test
    fun encodeAndDecodeRoundTrip() {
        val choice =
            FabricChoice(preset = "indigo", appearance = "DARK", shade = -10, stitch = "BLANKET")
        assertEquals(choice, FabricChoice.decode(choice.encode()))
    }

    @Test
    fun unreadableOrEmptyJsonGivesTheDefault() {
        assertEquals(FabricChoice(), FabricChoice.decode(null))
        assertEquals(FabricChoice(), FabricChoice.decode(""))
        assertEquals(FabricChoice(), FabricChoice.decode("{not json"))
        assertEquals(FabricChoice(), FabricChoice.decode("[1,2]"))
        assertEquals("oat", FabricChoice.decode("""{"preset":"oat","extra":1}""").preset)
    }

    @Test
    fun specUsesTheChoiceAndFallsBackForUnknownValues() {
        val spec = FabricChoice(
            preset = "char",
            appearance = "LIGHT",
            stitch = "TOPSTITCH",
            zoom = 1.5f
        )
            .toSpec(300, 200, 2f, "7", night = true)
        assertEquals("char", spec.colors.preset.key)
        assertEquals(Appearance.LIGHT, spec.colors.appearance)
        assertEquals(StitchStyle.TOPSTITCH, spec.stitch)
        assertEquals(1.5f, spec.zoom)
        assertEquals("7", spec.instanceId)
        assertEquals(300, spec.widthPx)

        val odd = FabricChoice(preset = "nope", stitch = "ZIGZAG").toSpec(10, 10, 1f, "x", false)
        assertEquals(FabricChoice.DEFAULT_PRESET, odd.colors.preset.key)
        assertEquals(StitchStyle.RUNNING, odd.stitch)
        assertEquals(
            Appearance.DARK,
            FabricChoice(appearance = "DARK").toSpec(1, 1, 1f, "x", false).colors.appearance
        )
    }

    @Test
    fun systemAppearanceFollowsTheNightMode() {
        val system = FabricChoice()
        assertEquals(Appearance.DARK, system.toSpec(1, 1, 1f, "x", night = true).colors.appearance)
        assertEquals(
            Appearance.LIGHT,
            system.toSpec(1, 1, 1f, "x", night = false).colors.appearance
        )
    }
}
