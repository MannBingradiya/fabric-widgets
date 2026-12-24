package com.widgets.widgetsapp.core.fabric.engine

import com.widgets.widgetsapp.core.fabric.color.Appearance
import com.widgets.widgetsapp.core.fabric.color.ColorRequest
import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Bakes in bands (#110) must look like a bake on one thread, for every golden case. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FabricBandBakeTest {
    private val tiles = AssetTileSource(RuntimeEnvironment.getApplication().assets)
    private val single = FabricEngine(tiles, strips = 1)
    private val banded = FabricEngine(tiles)

    @Test
    fun bandedBakesMatchSingleThreadBakes() {
        val specs = FabricGoldenTest.CASES.map { it.spec() } + large(PatchShape.ROUNDED_RECT) +
            large(PatchShape.CIRCLE)
        val failures = specs.mapNotNull { spec ->
            val result = GoldenImage.compare(single.bake(spec), banded.bake(spec))
            "${spec.colors.preset.key} ${spec.stitch} ${spec.shape}: $result"
                .takeUnless { result.passes }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun largeBakeReportsBandsJoinAndWallTime() {
        val timed = banded.bakeTimed(large(PatchShape.ROUNDED_RECT))
        assertEquals(4, timed.bands)
        assertEquals(624, timed.bitmap.width)
        assertEquals(1068, timed.bitmap.height)
        assertEquals("join", timed.phases.last().name)
        assertEquals("bitmap", timed.phases.first().name)
        assertTrue(timed.totalMs > 0.0)
        assertEquals(1, single.bakeTimed(large(PatchShape.ROUNDED_RECT)).bands)
    }

    @Test
    fun prefetchDecodesOnlyTheSpecTilesInTheBackground() {
        val asked = java.util.concurrent.ConcurrentLinkedQueue<String>()
        val renderer = FabricRenderer(
            FabricEngine({ name ->
                asked += name
                null
            })
        )
        renderer.prefetch(large(PatchShape.ROUNDED_RECT))
        val until = System.nanoTime() + 5_000_000_000L
        while (asked.size < 3 && System.nanoTime() < until) Thread.sleep(10)
        assertEquals(setOf(TileNames.FOLD, TileNames.WARP, "denim-raw"), asked.toSet())
        assertEquals(3, asked.size)
    }

    @Test
    fun lowerBandThresholdStillMatchesOneThread() {
        val small = FabricGoldenTest.CASES.first().spec().copy(widthPx = 292, heightPx = 292)
        val all = FabricEngine(tiles, bandMinPixels = 60_000)
        val timed = all.bakeTimed(small)
        assertEquals(4, timed.bands)
        val result = GoldenImage.compare(single.bake(small), timed.bitmap)
        assertTrue(result.toString(), result.passes)
    }

    @Test(expected = IllegalArgumentException::class)
    fun stripsBelowOneAreRejected() {
        FabricEngine(tiles, strips = 0)
    }

    @Test
    fun sampledTextBackgroundStaysNearTheFullAverage() {
        FabricGoldenTest.CASES.map { it.spec() }.plus(large(PatchShape.ROUNDED_RECT)).forEach {
            val bitmap = banded.bake(it)
            val full = banded.textBackground(bitmap, it, 1)
            val sampled = banded.textBackground(bitmap, it)
            listOf(16, 8, 0).forEach { shift ->
                val diff = ((full shr shift) and 0xFF) - ((sampled shr shift) and 0xFF)
                assertTrue("${it.colors.preset.key}: channel off by $diff", diff in -1..1)
            }
        }
    }

    private fun large(shape: PatchShape) = FabricSpec(
        ColorRequest(FabricPresets.byKey("indigo")!!, Appearance.DARK),
        624,
        1068,
        2f,
        "band-test",
        StitchStyle.BLANKET,
        shape = shape
    )
}
