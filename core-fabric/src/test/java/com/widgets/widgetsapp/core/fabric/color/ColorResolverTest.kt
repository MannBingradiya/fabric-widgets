package com.widgets.widgetsapp.core.fabric.color

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorResolverTest {
    private val ivory = FabricPresets.byKey("ivory")!!
    private val indigo = FabricPresets.byKey("indigo")!!

    private fun resolve(
        preset: FabricPreset = ivory,
        appearance: Appearance = Appearance.LIGHT,
        shade: Int = 0,
        overrides: ColorOverrides = ColorOverrides(),
        categoryAccent: Int? = null
    ) = ColorResolver.resolve(ColorRequest(preset, appearance, shade, overrides, categoryAccent))

    @Test
    fun presetTableHas10LinenAnd5DenimWithFiveFree() {
        assertEquals(10, FabricPresets.forMaterial(Material.LINEN).size)
        assertEquals(5, FabricPresets.forMaterial(Material.DENIM).size)
        assertEquals(
            setOf("ivory", "oat", "char", "indigo", "midnight"),
            FabricPresets.ALL.filter {
                it.free
            }.map { it.key }.toSet()
        )
        assertNull(FabricPresets.byKey("nope"))
    }

    @Test
    fun shadeMixesBaseTowardWhiteOrBlackAndIsClamped() {
        assertEquals(ColorMath.mix(0xF1E9D8, 0xFFFFFF, 0.2), resolve(shade = 20).base)
        assertEquals(ColorMath.mix(0xF1E9D8, 0x000000, 0.3), resolve(shade = -80).base)
        assertEquals(0xF1E9D8, resolve().base)
    }

    @Test
    fun darkAppearanceUsesDarkColours() {
        val r = resolve(appearance = Appearance.DARK)
        assertEquals(0x4D4A43, r.base)
        assertEquals(0xEFE8D8, r.ink)
    }

    @Test
    fun secondaryDefaultsToInkBlendedTowardBase() {
        val r = resolve()
        assertEquals(ColorMath.mix(r.ink, r.base, 0.3), r.secondaryInk)
    }

    @Test
    fun userColoursAreKeptWithAHintWhenTheyFail() {
        val r = resolve(overrides = ColorOverrides(ink = 0xE0E0E0, accent = 0x101010))
        assertEquals(0xE0E0E0, r.ink)
        assertEquals(0x101010, r.accent)
        assertEquals(setOf(ContrastRole.PRIMARY_TEXT), r.hints)
    }

    @Test
    fun userSecondaryAndThreadOverridesWin() {
        val r = resolve(overrides = ColorOverrides(secondaryInk = 0x303030, thread = 0xAA0000))
        assertEquals(0x303030, r.secondaryInk)
        assertEquals(0xAA0000, r.thread)
        assertTrue(r.hints.isEmpty())
    }

    @Test
    fun threadIsAccentForDenimAndBlendedForLinen() {
        val d = resolve(preset = indigo)
        assertEquals(d.accent, d.thread)
        val l = resolve()
        assertEquals(ColorMath.mix(l.accent, l.ink, 0.3), l.thread)
    }

    @Test
    fun categoryAccentAppliesToLinenOnlyAndIsLiftedInDark() {
        val light = resolve(categoryAccent = 0x8A3A2A)
        assertEquals(0x8A3A2A, light.accent)
        val dark = resolve(appearance = Appearance.DARK, categoryAccent = 0x8A3A2A)
        val lifted = ColorMath.mix(0x8A3A2A, 0xFFFFFF, 0.25)
        assertNotNull(dark.accent)
        assertTrue(
            ColorMath.contrast(dark.accent, dark.base) >= ContrastRole.ACCENT_GRAPHIC.minimum
        )
        assertEquals(ColorMath.toOklch(lifted).h, ColorMath.toOklch(dark.accent).h, 0.15)
        assertEquals(
            resolve(preset = indigo).accent,
            resolve(preset = indigo, categoryAccent = 0x8A3A2A).accent
        )
    }

    @Test
    fun shadeIsClampedOnlyWhereTheGuardCouldNotReach() {
        val washed = FabricPresets.byKey("washed")!!
        val clamped = resolve(preset = washed, shade = -30)
        assertTrue("clamped: ${clamped.shade}", clamped.shade in -29..-20)
        assertEquals(-30, resolve(preset = ivory, shade = -30).shade)
        assertEquals(30, resolve(preset = indigo, shade = 30).shade)
        assertEquals(12, resolve(preset = washed, shade = 12).shade)
    }

    @Test
    fun clampedShadeIsTheFurthestSafeValue() {
        val cocoa = FabricPresets.byKey("cocoa")!!
        val r = resolve(preset = cocoa, appearance = Appearance.DARK, shade = 30)
        assertTrue(r.shade in 20..29)
        val oneFurther = r.shade + 1
        val base = ColorMath.mix(cocoa.dark.base, 0xFFFFFF, oneFurther / 100.0)
        val ok = ContrastGuard.canReach(cocoa.dark.ink, base, ContrastRole.PRIMARY_TEXT) &&
            ContrastGuard.canReach(
                ColorMath.mix(cocoa.dark.ink, base, 0.3),
                base,
                ContrastRole.SECONDARY_TEXT
            )
        assertTrue("shade ${r.shade + 1} should be unsafe", !ok)
    }

    @Test
    fun forBackgroundMovesDefaultsToMeetMinimumsOnTheBakedColour() {
        val request = ColorRequest(ivory, Appearance.LIGHT)
        val flat = ColorResolver.resolve(request)
        val darker = ColorMath.mix(flat.base, 0x000000, 0.12)
        val guarded = ColorResolver.forBackground(request, flat, darker)
        assertTrue(ColorMath.contrast(guarded.ink, darker) >= ContrastRole.PRIMARY_TEXT.minimum)
        assertTrue(
            ColorMath.contrast(guarded.secondaryInk, darker) >= ContrastRole.SECONDARY_TEXT.minimum
        )
        assertTrue(
            ColorMath.contrast(guarded.accent, darker) >= ContrastRole.ACCENT_GRAPHIC.minimum
        )
        assertEquals(flat.base, guarded.base)
        assertEquals(flat.thread, guarded.thread)
        assertTrue(guarded.hints.isEmpty())
    }

    @Test
    fun forBackgroundKeepsPassingColoursAndUserColours() {
        val request = ColorRequest(ivory, Appearance.LIGHT)
        val flat = ColorResolver.resolve(request)
        assertEquals(flat, ColorResolver.forBackground(request, flat, flat.base))

        val userAccent = 0xC9B48A
        val custom = ColorRequest(
            ivory,
            Appearance.LIGHT,
            overrides = ColorOverrides(accent = userAccent)
        )
        val resolved = ColorResolver.resolve(custom)
        val guarded = ColorResolver.forBackground(custom, resolved, 0x9A9080)
        assertEquals(userAccent, guarded.accent)
        assertTrue(ContrastRole.ACCENT_GRAPHIC in guarded.hints)
    }
}
