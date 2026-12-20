package com.widgets.widgetsapp.core.fabric.engine

import android.graphics.Bitmap
import android.graphics.Color
import com.widgets.widgetsapp.core.fabric.color.Appearance
import com.widgets.widgetsapp.core.fabric.color.ColorMath
import com.widgets.widgetsapp.core.fabric.color.ColorRequest
import com.widgets.widgetsapp.core.fabric.color.ColorResolver
import com.widgets.widgetsapp.core.fabric.color.ContrastRole
import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * E4 golden tests (PLAN_02): 3 presets x 3 stitch styles in Light, plus the 3 presets in Dark
 * with running stitch, baked with the shipped tiles at 4x2 size (312x152 dp at density 2, the
 * S6 cell size). References are our own bakes in src/test/resources/golden/ (decision B): a
 * regression check, not a prototype match. Re-record on purpose with
 * `gradlew :core-fabric:testDebugUnitTest -Pgolden.record`; on failure expected, actual and
 * diff images go to build/reports/golden/.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FabricGoldenTest {
    private val engine = FabricEngine(AssetTileSource(RuntimeEnvironment.getApplication().assets))
    private val record = System.getProperty(RECORD_PROPERTY) == "true"

    @Test
    fun bakesMatchGoldenReferences() {
        val failures = CASES.mapNotNull { case ->
            val actual = engine.bake(case.spec())
            val file = File(GOLDEN_DIR, case.file)
            val expected = GoldenImage.read(file)
            when {
                record -> null.also { GoldenImage.write(actual, file) }
                expected == null -> "${case.file}: no reference; record with -P$RECORD_PROPERTY"
                else -> check(case, expected, actual)
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun inkKeepsContrastOnBakedPixels() {
        val failures = CASES.flatMap { case ->
            val spec = case.spec()
            val bitmap = engine.bake(spec)
            val behind = engine.textBackground(bitmap, spec)
            val flat = ColorResolver.resolve(spec.colors)
            val colors = ColorResolver.forBackground(spec.colors, flat, behind)
            listOf(
                ContrastRole.PRIMARY_TEXT to colors.ink,
                ContrastRole.SECONDARY_TEXT to colors.secondaryInk,
                ContrastRole.ACCENT_GRAPHIC to colors.accent
            ).mapNotNull { (role, color) ->
                val ratio = ColorMath.contrast(color, behind)
                "%s %s: %.2f on baked pixels (minimum %.1f)"
                    .format(case.file, role, ratio, role.minimum)
                    .takeIf { ratio < role.minimum }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun compareToleratesSmallDriftAndCatchesRealChanges() {
        val base = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(120, 110, 100))
        }
        val same = base.copy(Bitmap.Config.ARGB_8888, true)
        assertTrue(GoldenImage.compare(base, same).passes)

        same.setPixel(5, 5, Color.rgb(140, 110, 100))
        val one = GoldenImage.compare(base, same)
        assertTrue(one.toString(), one.passes)
        assertEquals(0.0001, one.changedShare, 1e-9)

        val shifted = base.copy(Bitmap.Config.ARGB_8888, true).apply {
            eraseColor(Color.rgb(126, 116, 106))
        }
        assertFalse(GoldenImage.compare(base, shifted).passes)

        val small = Bitmap.createBitmap(50, 100, Bitmap.Config.ARGB_8888)
        val sized = GoldenImage.compare(base, small)
        assertFalse(sized.passes)
        assertEquals("size differs", sized.toString())
        assertEquals(100, GoldenImage.diffImage(base, small).width)
    }

    private fun check(case: Case, expected: Bitmap, actual: Bitmap): String? {
        val result = GoldenImage.compare(expected, actual)
        if (result.passes) return null
        val stem = case.file.removeSuffix(".png")
        GoldenImage.write(expected, File(REPORT_DIR, "${stem}_expected.png"))
        GoldenImage.write(actual, File(REPORT_DIR, "${stem}_actual.png"))
        GoldenImage.write(
            GoldenImage.diffImage(expected, actual),
            File(REPORT_DIR, "${stem}_diff.png")
        )
        return "${case.file}: $result"
    }

    data class Case(val preset: String, val stitch: StitchStyle, val appearance: Appearance) {
        val file: String
            get() = buildString {
                append(preset).append('_').append(STYLE_NAMES.getValue(stitch))
                if (appearance == Appearance.DARK) append("_dark")
                append(".png")
            }

        fun spec(): FabricSpec = FabricSpec(
            colors = ColorRequest(FabricPresets.byKey(preset)!!, appearance),
            widthPx = WIDTH_PX,
            heightPx = HEIGHT_PX,
            density = DENSITY,
            instanceId = "golden-${file.removeSuffix(".png")}",
            stitch = stitch
        )
    }

    companion object {
        const val RECORD_PROPERTY = "golden.record"
        private val GOLDEN_DIR = File("src/test/resources/golden")
        private val REPORT_DIR = File("build/reports/golden")
        private const val DENSITY = 2f
        private const val WIDTH_PX = 624
        private const val HEIGHT_PX = 304

        // Names match spike/tools/s6_compare.py (<preset>_<style>.png) for the prototype check.
        private val STYLE_NAMES = mapOf(
            StitchStyle.RUNNING to "run",
            StitchStyle.TOPSTITCH to "top",
            StitchStyle.BLANKET to "blanket"
        )
        private val PRESETS = listOf("ivory", "char", "indigo")

        val CASES: List<Case> =
            PRESETS.flatMap { p -> STYLE_NAMES.keys.map { Case(p, it, Appearance.LIGHT) } } +
                PRESETS.map { Case(it, StitchStyle.RUNNING, Appearance.DARK) }
    }
}
