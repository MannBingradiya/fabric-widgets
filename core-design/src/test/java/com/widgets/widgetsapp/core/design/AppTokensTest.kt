package com.widgets.widgetsapp.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AppTokensTest {
    private val all = mapOf(
        "linen light" to AppTokenSets.LINEN_LIGHT,
        "linen dark" to AppTokenSets.LINEN_DARK,
        "denim light" to AppTokenSets.DENIM_LIGHT,
        "denim dark" to AppTokenSets.DENIM_DARK
    )

    @Test
    fun ofPicksTheSetForMaterialAndAppearance() {
        assertSame(AppTokenSets.LINEN_LIGHT, AppTokenSets.of(denim = false, dark = false))
        assertSame(AppTokenSets.LINEN_DARK, AppTokenSets.of(denim = false, dark = true))
        assertSame(AppTokenSets.DENIM_LIGHT, AppTokenSets.of(denim = true, dark = false))
        assertSame(AppTokenSets.DENIM_DARK, AppTokenSets.of(denim = true, dark = true))
    }

    @Test
    fun textMeetsContrastOnBackgroundAndSurface() {
        val failures = all.flatMap { (name, t) ->
            listOf(
                "ink on background" to contrast(t.ink, t.background),
                "ink on surface" to contrast(t.ink, t.surface),
                "muted on surface" to contrast(t.muted, t.surface),
                "on-accent on accent" to contrast(t.onAccent, t.accent)
            ).filter { (role, ratio) -> ratio < if (role.startsWith("muted")) 3.0 else 4.5 }
                .map { (role, ratio) -> "$name $role %.2f".format(ratio) }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun schemeUsesTheTokens() {
        val t = AppTokenSets.DENIM_DARK
        val scheme = colorSchemeOf(t, dark = true)
        assertEquals(t.accent, scheme.primary)
        assertEquals(t.background, scheme.background)
        assertEquals(t.ink, scheme.onSurface)
        assertEquals(t.muted, scheme.onSurfaceVariant)
    }

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance() + 0.05
        val lb = b.luminance() + 0.05
        return (maxOf(la, lb) / minOf(la, lb)).toDouble()
    }
}
