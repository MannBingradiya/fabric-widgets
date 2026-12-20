package com.widgets.widgetsapp.widgets.preview

import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import com.widgets.widgetsapp.core.fabric.color.Material
import com.widgets.widgetsapp.core.fabric.engine.StitchStyle
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SliceSelectionTest {
    @Test
    fun defaultIsIvoryLinenSystemRunning() {
        val s = SliceSelection()
        assertEquals(Material.LINEN, s.material)
        assertEquals("ivory", s.presetKey)
        assertEquals(FabricChoice(), s.toChoice())
    }

    @Test
    fun presetsAreAllOfTheMaterialIncludingPro() {
        val linen = SliceSelection().presets
        assertEquals(FabricPresets.forMaterial(Material.LINEN), linen)
        assertTrue(linen.any { !it.free })
        assertTrue(
            SliceSelection().withMaterial(Material.DENIM).presets.all {
                it.material ==
                    Material.DENIM
            }
        )
    }

    @Test
    fun changingMaterialPicksItsFirstPreset() {
        val s = SliceSelection().withMaterial(Material.DENIM)
        assertEquals(FabricPresets.forMaterial(Material.DENIM).first().key, s.presetKey)
        assertSame(s, s.withMaterial(Material.DENIM))
    }

    @Test
    fun presetOfOtherMaterialOrUnknownIsIgnored() {
        val s = SliceSelection()
        val denim = FabricPresets.forMaterial(Material.DENIM).first().key
        assertSame(s, s.withPreset(denim))
        assertSame(s, s.withPreset("nope"))
        val oat = s.withPreset("oat")
        assertEquals("oat", oat.presetKey)
    }

    @Test
    fun appearanceAndStitchGoIntoTheChoice() {
        val s = SliceSelection().withAppearance("DARK").withStitch(StitchStyle.BLANKET)
        assertEquals(FabricChoice(appearance = "DARK", stitch = "BLANKET"), s.toChoice())
        assertSame(s, s.withAppearance("PURPLE"))
        assertEquals(listOf("LIGHT", "DARK", "SYSTEM"), SliceSelection.APPEARANCES)
    }
}
