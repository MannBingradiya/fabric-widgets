package com.widgets.widgetsapp.widgets.preview

import android.content.Intent
import android.os.BatteryManager
import com.widgets.widgetsapp.core.fabric.color.ColorMath
import com.widgets.widgetsapp.core.fabric.color.ContrastRole
import com.widgets.widgetsapp.core.fabric.engine.AssetTileSource
import com.widgets.widgetsapp.core.fabric.engine.FabricEngine
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import com.widgets.widgetsapp.core.fabric.engine.GoldenImage
import com.widgets.widgetsapp.core.fabric.engine.PatchShape
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import com.widgets.widgetsapp.widgets.provider.WidgetProviders
import com.widgets.widgetsapp.widgets.registry.WidgetDefinitionRegistry
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * T1 golden tests (#142): every shipped definition's preview (the widget's cloth bake and face
 * painters) in Linen (Ivory) and Denim (Indigo), Light and Dark, at a 120 dp preview (240 px on
 * the long side) in each provider's cell ratio. Inputs are fixed: 10:09 on [DATE], the battery at
 * 64% on battery, the app shortcut as its placeholder, the weather faces with the sample weather.
 * References are our own renders in src/test/resources/golden/: a regression check. Re-record on purpose with
 * `gradlew :widgets:testDebugUnitTest -Pgolden.record`; on failure expected, actual and diff images
 * go to build/reports/golden/. `TextClock` faces on the device are not covered: Robolectric does
 * not render them, so these lock in the preview painters that match them.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetGoldenTest {
    private val app = RuntimeEnvironment.getApplication()
    private val engine = FabricEngine(AssetTileSource(app.assets))
    private val renderer = FabricRenderer(engine, CACHE_BYTES, Dispatchers.Unconfined)
    private val preview = PreviewRenderer(renderer, app, Dispatchers.Unconfined) { DATE }
    private val frame = PreviewFrame(SIZE_DP, DENSITY, DENSITY_DPI, night = false)
    private val record = System.getProperty(RECORD_PROPERTY) == "true"
    private val ids = WidgetDefinitionRegistry.load(app.assets).all().map { it.id }

    private data class Case(val id: String, val preset: String, val appearance: String) {
        val file = "${id}_${preset}_${appearance.lowercase()}.png"
        val choice = FabricChoice(preset = preset, appearance = appearance)
    }

    private val cases = ids.flatMap { id ->
        LOOKS.map { (preset, appearance) -> Case(id, preset, appearance) }
    }

    @Before
    fun fixBattery() {
        @Suppress("DEPRECATION") // the only way to set the sticky battery state in Robolectric
        app.sendStickyBroadcast(
            Intent(Intent.ACTION_BATTERY_CHANGED)
                .putExtra(BatteryManager.EXTRA_LEVEL, BATTERY_LEVEL)
                .putExtra(BatteryManager.EXTRA_SCALE, 100)
                .putExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_DISCHARGING)
        )
    }

    @Test
    fun everyShippedDefinitionIsCovered() {
        assertEquals(12, ids.size)
        assertEquals(48, cases.size)
        assertEquals(cases.size, cases.map { it.file }.toSet().size)
    }

    @Test
    fun facesMatchGoldenReferences() = runBlocking {
        val failures = cases.mapNotNull { case ->
            val actual = preview.render(case.id, case.choice, frame, TIME)
            val file = File(GOLDEN_DIR, case.file)
            val expected = GoldenImage.read(file)
            when {
                record -> null.also { GoldenImage.write(actual, file) }
                expected == null -> "${case.file}: no reference; record with -P$RECORD_PROPERTY"
                else -> compare(case, expected, actual)
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun faceInkKeepsContrastOnBakedPixels() = runBlocking {
        val failures = cases.flatMap { case ->
            val provider = checkNotNull(WidgetProviders.forDefinition(case.id))
            val side = (SIZE_DP * DENSITY).toInt()
            val (w, h) = PreviewRenderer.frameSize(side, provider.sizeClass)
            val spec = case.choice.toSpec(
                w,
                h,
                DENSITY,
                PreviewRenderer.PREVIEW_ID,
                night = false,
                provider.shape
            )
            val baked = renderer.bake(spec)
            val behind = engine.textBackground(baked.bitmap, spec)
            listOf(
                ContrastRole.PRIMARY_TEXT to baked.colors.ink,
                ContrastRole.SECONDARY_TEXT to baked.colors.secondaryInk,
                ContrastRole.ACCENT_GRAPHIC to baked.colors.accent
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
    fun ovalProvidersUseThePill() {
        val shapes = ids.associateWith { WidgetProviders.forDefinition(it)?.shape }
        assertEquals(PatchShape.PILL, shapes["clock-ov0"])
        assertEquals(PatchShape.PILL, shapes["cal-cal5"])
    }

    private fun compare(
        case: Case,
        expected: android.graphics.Bitmap,
        actual: android.graphics.Bitmap
    ): String? {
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

    private companion object {
        const val RECORD_PROPERTY = "golden.record"
        const val SIZE_DP = 120f
        const val DENSITY = 2f
        const val DENSITY_DPI = 320
        const val CACHE_BYTES = 16_000_000
        const val BATTERY_LEVEL = 64
        val TIME: LocalTime = LocalTime.of(10, 9)
        val DATE: LocalDate = LocalDate.EPOCH // any fixed day; a constant keeps dates out of files
        val LOOKS = listOf(
            "ivory" to "LIGHT",
            "ivory" to "DARK",
            "indigo" to "LIGHT",
            "indigo" to "DARK"
        )
        val GOLDEN_DIR = File("src/test/resources/golden")
        val REPORT_DIR = File("build/reports/golden")
    }
}
