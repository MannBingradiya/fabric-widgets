package com.widgets.widgetsapp.core.fabric.engine

import com.widgets.widgetsapp.core.fabric.color.Appearance
import com.widgets.widgetsapp.core.fabric.color.ColorRequest
import com.widgets.widgetsapp.core.fabric.color.ColorResolver
import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PatchGeometryTest {
    @Test
    fun roundedRectHasShadowMarginAndCappedRadius() {
        val p = PatchGeometry.patch(PatchShape.ROUNDED_RECT, 336.0, 176.0, 20.0, shadow = true)
        assertEquals(PatchRect(12.0, 12.0, 312.0, 152.0, 20.0, 20.0), p)
        val small = PatchGeometry.patch(PatchShape.ROUNDED_RECT, 40.0, 40.0, 20.0, shadow = false)
        assertEquals(20.0, small.topRadius, 0.0)
        assertEquals(0.0, small.left, 0.0)
    }

    @Test
    fun shadowMarginShrinksOnTinyPatches() {
        val p = PatchGeometry.patch(PatchShape.ROUNDED_RECT, 20.0, 20.0, 4.0, shadow = true)
        assertEquals(5.0, p.left, 0.0)
        assertEquals(10.0, p.width, 0.0)
    }

    @Test
    fun pillCircleAndArchRadii() {
        val pill = PatchGeometry.patch(PatchShape.PILL, 200.0, 80.0, 20.0, shadow = false)
        assertEquals(40.0, pill.topRadius, 0.0)
        val circle = PatchGeometry.patch(PatchShape.CIRCLE, 200.0, 80.0, 20.0, shadow = false)
        assertEquals(PatchRect(60.0, 0.0, 80.0, 80.0, 40.0, 40.0), circle)
        val arch = PatchGeometry.patch(PatchShape.ARCH, 150.0, 300.0, 20.0, shadow = false)
        assertEquals(75.0, arch.topRadius, 1e-9)
        assertEquals(24.0 * 150.0 / 1998.0, arch.bottomRadius, 1e-9)
    }

    @Test
    fun insetMovesEverySideAndNeverGoesNegative() {
        val p = PatchRect(10.0, 10.0, 100.0, 50.0, 20.0, 4.0).inset(6.0)
        assertEquals(PatchRect(16.0, 16.0, 88.0, 38.0, 14.0, 0.0), p)
        assertEquals(0.0, PatchRect(0.0, 0.0, 4.0, 4.0, 1.0, 1.0).inset(5.0).width, 0.0)
        assertEquals(126.0, PatchRect(10.0, 10.0, 116.0, 40.0, 0.0, 0.0).right, 0.0)
    }

    @Test
    fun instanceOffsetIsStableInRangeAndDiffers() {
        val a = PatchGeometry.instanceOffset("widget-42")
        assertEquals(a, PatchGeometry.instanceOffset("widget-42"))
        assertNotEquals(a, PatchGeometry.instanceOffset("widget-43"))
        (0 until 200).map { PatchGeometry.instanceOffset("id$it") }.forEach { (x, y) ->
            assertTrue(x in 0.0..420.0 && y in 0.0..420.0)
        }
        // FNV-1a 32-bit of "" is 0x811C9DC5 = 2166136261.
        assertEquals((2166136261L % 421).toDouble(), PatchGeometry.instanceOffset("").first, 0.0)
    }

    @Test
    fun specClampsRangesAndExcludesStitches() {
        val request = ColorRequest(FabricPresets.byKey("ivory")!!, Appearance.LIGHT)
        val spec =
            FabricSpec(
                request,
                100,
                100,
                2f,
                "a",
                weaveScale = 9f,
                zoom = 0f,
                textureIntensity = 2f
            )
        val n = spec.normalized()
        assertEquals(1.4f, n.weaveScale, 0f)
        assertEquals(0.5f, n.zoom, 0f)
        assertEquals(1f, n.textureIntensity, 0f)
        assertTrue(spec.drawsStitches)
        assertFalse(spec.copy(stitch = StitchStyle.NONE).drawsStitches)
        assertFalse(spec.copy(backgroundOpacity = 0.3f).drawsStitches)
    }

    @Test
    fun bakeKeyUsesResolvedColoursAndAllRenderInputs() {
        val request = ColorRequest(FabricPresets.byKey("ivory")!!, Appearance.LIGHT)
        val spec = FabricSpec(request, 100, 100, 2f, "a")
        val resolved = ColorResolver.resolve(request)
        assertEquals(spec.bakeKey(resolved), spec.copy(weaveScale = 0.7f).bakeKey(resolved))
        assertNotEquals(spec.bakeKey(resolved), spec.copy(instanceId = "b").bakeKey(resolved))
        assertNotEquals(spec.bakeKey(resolved), spec.copy(zoom = 2f).bakeKey(resolved))
        assertEquals("ivory", spec.bakeKey(resolved).presetKey)
    }

    @Test
    fun weaveTileNames() {
        assertEquals("linen-sage", TileNames.weave(FabricPresets.byKey("sage")!!))
        assertEquals("denim-wash", TileNames.weave(FabricPresets.byKey("ecru")!!))
        assertEquals("denim-raw", TileNames.weave(FabricPresets.byKey("indigo")!!))
    }
}
