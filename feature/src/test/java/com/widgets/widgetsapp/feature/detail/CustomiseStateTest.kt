package com.widgets.widgetsapp.feature.detail

import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import com.widgets.widgetsapp.core.fabric.color.Material
import com.widgets.widgetsapp.core.fabric.engine.StitchStyle
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomiseStateTest {
    private fun CustomiseState.steps(knob: FabricKnob, up: Boolean, n: Int) =
        (1..n).fold(this) { s, _ -> s.step(knob, up) }

    @Test
    fun defaultsGiveTheDefaultChoice() {
        val s = CustomiseState()
        assertTrue(s.isDefault)
        assertEquals(FabricChoice(), s.toChoice())
    }

    @Test
    fun stepsStopAtTheRangeEnds() {
        val ends = mapOf(
            FabricKnob.SHADE to (-30f to 30f),
            FabricKnob.TEXTURE to (0f to 1f),
            FabricKnob.WEAVE to (0.4f to 1.4f),
            FabricKnob.ZOOM to (0.5f to 2.4f)
        )
        ends.forEach { (knob, range) ->
            val top = CustomiseState().steps(knob, up = true, n = 50)
            assertEquals(knob.name, range.second, top.value(knob), 0f)
            assertFalse(knob.name, top.canStep(knob, up = true))
            assertTrue(knob.name, top.canStep(knob, up = false))
            val bottom = CustomiseState().steps(knob, up = false, n = 50)
            assertEquals(knob.name, range.first, bottom.value(knob), 0f)
            assertFalse(knob.name, bottom.canStep(knob, up = false))
        }
    }

    @Test
    fun stepsDoNotDrift() {
        val s = CustomiseState().steps(FabricKnob.ZOOM, up = true, n = 3)
        assertEquals(1.45f, s.value(FabricKnob.ZOOM), 0f)
        val back = s.steps(FabricKnob.ZOOM, up = false, n = 3)
        assertEquals(1f, back.value(FabricKnob.ZOOM), 0f)
        assertEquals(
            0.75f,
            CustomiseState().step(FabricKnob.WEAVE, up = true).value(FabricKnob.WEAVE),
            0f
        )
    }

    @Test
    fun choiceCarriesEveryValueAndResetKeepsTheLook() {
        val s = CustomiseState()
            .withMaterial(Material.DENIM)
            .withAppearance("DARK")
            .withStitch(StitchStyle.BLANKET)
            .steps(FabricKnob.SHADE, up = false, n = 2)
            .step(FabricKnob.TEXTURE, up = false)
            .step(FabricKnob.ZOOM, up = true)
        val choice = s.toChoice()
        assertEquals(FabricPresets.forMaterial(Material.DENIM).first().key, choice.preset)
        assertEquals("DARK", choice.appearance)
        assertEquals("BLANKET", choice.stitch)
        assertEquals(-10, choice.shade)
        assertEquals(0.85f, choice.textureIntensity, 0f)
        assertEquals(1.15f, choice.zoom, 0f)
        assertFalse(s.isDefault)
        val reset = s.resetKnobs()
        assertTrue(reset.isDefault)
        assertEquals(s.presetKey, reset.presetKey)
        assertEquals(StitchStyle.BLANKET, reset.stitch)
    }

    @Test
    fun invalidPicksAreIgnored() {
        val s = CustomiseState()
        assertSame(s, s.withMaterial(Material.LINEN))
        val denimKey = FabricPresets.forMaterial(Material.DENIM).first().key
        assertEquals(s.presetKey, s.withPreset(denimKey).presetKey)
        assertEquals(s.presetKey, s.withPreset("nope").presetKey)
        val linen = FabricPresets.forMaterial(Material.LINEN)[1].key
        assertEquals(linen, s.withPreset(linen).presetKey)
        assertEquals(FabricChoice.SYSTEM, s.withAppearance("DIM").appearance)
    }

    @Test
    fun knobTextFormats() {
        assertEquals("+10", knobText(FabricKnob.SHADE, 10f))
        assertEquals("-5", knobText(FabricKnob.SHADE, -5f))
        assertEquals("0", knobText(FabricKnob.SHADE, 0f))
        assertEquals("90%", knobText(FabricKnob.TEXTURE, 0.9f))
        assertEquals("1.15×", knobText(FabricKnob.ZOOM, 1.15f))
    }

    @Test
    fun fromChoiceRoundTripsAndClamps() {
        val picked = CustomiseState().withMaterial(Material.DENIM).withAppearance("LIGHT")
            .withStitch(StitchStyle.BLANKET).step(FabricKnob.ZOOM, up = true)
        assertEquals(picked, CustomiseState.from(picked.toChoice()))
        val odd = CustomiseState.from(
            FabricChoice(
                preset = "nope",
                appearance = "PURPLE",
                shade = 99,
                stitch = "ZIGZAG",
                zoom = 9f
            )
        )
        assertEquals(FabricChoice.DEFAULT_PRESET, odd.presetKey)
        assertEquals(FabricChoice.SYSTEM, odd.appearance)
        assertEquals(30f, odd.value(FabricKnob.SHADE), 0f)
        assertEquals(2.4f, odd.value(FabricKnob.ZOOM), 0f)
        assertEquals(StitchStyle.RUNNING, odd.stitch)
    }
}
