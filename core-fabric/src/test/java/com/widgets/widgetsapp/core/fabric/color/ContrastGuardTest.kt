package com.widgets.widgetsapp.core.fabric.color

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastGuardTest {
    @Test
    fun colourAboveMinimumIsUnchanged() {
        val r = ContrastGuard.ensure(0x2E2B27, 0xF1E9D8, ContrastRole.PRIMARY_TEXT)
        assertEquals(0x2E2B27, r.color)
        assertFalse(r.adjusted)
        assertTrue(r.reached)
    }

    @Test
    fun lowContrastIsMovedToTheMinimumKeepingHue() {
        val washedSecondary = ColorMath.mix(0x1D3350, 0x8BA6C1, 0.3)
        val r = ContrastGuard.ensure(washedSecondary, 0x8BA6C1, ContrastRole.SECONDARY_TEXT)
        assertTrue(r.adjusted && r.reached)
        assertTrue(r.ratio >= ContrastRole.SECONDARY_TEXT.minimum)
        assertTrue("small move, not black", r.ratio < 6.0)
        assertEquals(ColorMath.toOklch(washedSecondary).h, ColorMath.toOklch(r.color).h, 0.15)
    }

    @Test
    fun movesTowardTheNearerSide() {
        // Light accent on a light base: darkening is the smaller change.
        val r = ContrastGuard.ensure(0xC8A96A, 0xF1E9D8, ContrastRole.ACCENT_GRAPHIC)
        assertTrue(ColorMath.toOklch(r.color).l < ColorMath.toOklch(0xC8A96A).l)
        // Dark text on a dark base: lightening is the smaller change.
        val d = ContrastGuard.ensure(0x3A3A38, 0x2D2D2D, ContrastRole.PRIMARY_TEXT)
        assertTrue(ColorMath.toOklch(d.color).l > ColorMath.toOklch(0x3A3A38).l)
    }

    @Test
    fun unreachableMinimumReturnsTheBestExtreme() {
        // Mid grey: white gives 4.48, black 4.69; 5.0 cannot be reached.
        val r = ContrastGuard.ensure(0x777777, 0x777777, ContrastRole.PRIMARY_TEXT)
        assertFalse(r.reached)
        assertTrue(r.ratio > 4.6)
    }

    @Test
    fun dropsChromaWhenLightnessAloneFallsShort() {
        // #143: Ivory Dark ink on the vertical calendar's cloth. The tinted ink tops out at 4.97.
        val ink = 0xEFE8D8
        val cloth = 0x716F69
        val tintedTop = ColorMath.withLightness(ink, 1.0)
        assertTrue(ColorMath.contrast(tintedTop, cloth) < ContrastRole.PRIMARY_TEXT.minimum)
        val r = ContrastGuard.ensure(ink, cloth, ContrastRole.PRIMARY_TEXT)
        assertTrue(r.adjusted && r.reached)
        assertTrue(r.ratio >= ContrastRole.PRIMARY_TEXT.minimum)
        assertEquals(0.0, ColorMath.toOklch(r.color).c, 0.01)
        assertTrue(ContrastGuard.canReach(ink, cloth, ContrastRole.PRIMARY_TEXT))
    }

    @Test
    fun canReachMatchesTheExtremes() {
        assertTrue(ContrastGuard.canReach(0x777777, 0xF1E9D8, ContrastRole.PRIMARY_TEXT))
        assertFalse(ContrastGuard.canReach(0x777777, 0x777777, ContrastRole.PRIMARY_TEXT))
    }
}
