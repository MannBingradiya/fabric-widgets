package com.widgets.widgetsapp.core.fabric.color

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Build gate (01 §6, 02 §6): fails the build if the guard cannot reach 5.0 / 4.7 / 3.2 for any
 * preset × appearance. Also pins the audit (18 of 30 secondary-text cases under 4.5 unguarded).
 */
class ContrastGateTest {
    private val cases = FabricPresets.ALL.flatMap { p -> Appearance.entries.map { p to it } }

    @Test
    fun thirtyCases() = assertEquals(30, cases.size)

    @Test
    fun auditEighteenOfThirtySecondaryFailWithoutGuard() {
        val failing = cases.count { (p, a) ->
            val c = p.colors(a)
            ColorMath.contrast(ColorMath.mix(c.ink, c.base, 0.3), c.base) < 4.5
        }
        assertEquals(18, failing)
    }

    @Test
    fun guardReachesEveryMinimumForEveryPresetAndAppearance() {
        val misses = cases.flatMap { (p, a) ->
            val r = ColorResolver.resolve(ColorRequest(p, a))
            listOf(
                Triple(ContrastRole.PRIMARY_TEXT, r.ink, r.base),
                Triple(ContrastRole.SECONDARY_TEXT, r.secondaryInk, r.base),
                Triple(ContrastRole.ACCENT_GRAPHIC, r.accent, r.base)
            ).filter { (role, fg, bg) -> ColorMath.contrast(fg, bg) < role.minimum }
                .map { (role, fg, bg) ->
                    "${p.key} $a $role %.2f".format(ColorMath.contrast(fg, bg))
                }
        }
        assertTrue("guard misses: $misses", misses.isEmpty())
    }

    @Test
    fun guardAlsoHoldsAtFullShade() {
        val misses = cases.flatMap { (p, a) ->
            listOf(-ColorResolver.MAX_SHADE, ColorResolver.MAX_SHADE).flatMap { shade ->
                val r = ColorResolver.resolve(ColorRequest(p, a, shade))
                listOf(
                    ContrastRole.PRIMARY_TEXT to r.ink,
                    ContrastRole.SECONDARY_TEXT to r.secondaryInk,
                    ContrastRole.ACCENT_GRAPHIC to r.accent
                ).filter { (role, fg) -> ColorMath.contrast(fg, r.base) < role.minimum }
                    .map { (role, fg) ->
                        "${p.key} $a shade=$shade $role %.2f".format(ColorMath.contrast(fg, r.base))
                    }
            }
        }
        assertTrue("guard misses at full shade: $misses", misses.isEmpty())
    }
}
