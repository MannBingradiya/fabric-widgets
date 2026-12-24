package com.widgets.widgetsapp.core.fabric.engine

import android.graphics.Bitmap
import android.graphics.Color
import com.widgets.widgetsapp.core.fabric.color.Appearance
import com.widgets.widgetsapp.core.fabric.color.ColorRequest
import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Checks the committed E3 tiles (CI has no Python imaging, so the shipped files are checked here):
 * every engine name resolves and decodes, size, mean 0.5 and amplitude (02 §7), seamless edges,
 * and a bake with real tiles. Writes preview PNGs to build/tile-preview/ for a visual check.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AssetTileSourceTest {
    private val source = AssetTileSource(RuntimeEnvironment.getApplication().assets)

    private val expected = mapOf(
        "linen.webp" to Triple(1024, 1024, 0.15),
        "linen-bright.webp" to Triple(1024, 1024, 0.17),
        "denim-raw.webp" to Triple(1024, 1024, 0.15),
        "denim-wash.webp" to Triple(1024, 1024, 0.12),
        "fold.webp" to Triple(1024, 1024, 0.16),
        "warp.webp" to Triple(1024, 512, 0.075)
    )

    @Test
    fun everyNameTheEngineAsksForHasAFile() {
        val names = FabricPresets.ALL.map(TileNames::weave) + TileNames.FOLD + TileNames.WARP
        names.forEach { name ->
            val file = AssetTileSource.fileFor(name)
            assertNotNull(name, file)
            assertTrue("$name -> $file", file in expected)
        }
        assertEquals("linen-bright.webp", AssetTileSource.fileFor("linen-ivory"))
        assertEquals("linen-bright.webp", AssetTileSource.fileFor("linen-pearl"))
        assertEquals("linen.webp", AssetTileSource.fileFor("linen-sage"))
        assertNull(AssetTileSource.fileFor("nope"))
        assertNull(source.tile("nope"))
    }

    @Test
    fun tilesHaveSizeMeanAmplitudeAndSeamlessEdges() {
        val byFile = mapOf(
            "linen.webp" to "linen-oat",
            "linen-bright.webp" to "linen-ivory",
            "denim-raw.webp" to "denim-raw",
            "denim-wash.webp" to "denim-wash",
            "fold.webp" to TileNames.FOLD,
            "warp.webp" to TileNames.WARP
        )
        byFile.forEach { (file, name) ->
            val (w, h, std) = expected.getValue(file)
            val tile = source.tile(name)
            assertNotNull(file, tile)
            tile!!
            assertEquals("$file width", w, tile.width)
            assertEquals("$file height", h, tile.height)
            val g = gray(tile)
            val mean = g.average()
            val sd = sqrt(g.sumOf { (it - mean) * (it - mean) } / g.size)
            assertEquals("$file mean", 0.5, mean, 0.01)
            assertEquals("$file amplitude", std, sd, 0.01)
            assertTrue("$file horizontal seam", seamRatio(g, w, h, horizontal = true) < 1.6)
            assertTrue("$file vertical seam", seamRatio(g, w, h, horizontal = false) < 1.6)
        }
    }

    @Test
    fun tilesAreDecodedOncePerFile() {
        assertSame(source.tile("linen-sage"), source.tile("linen-rose"))
        val missing = AssetTileSource(RuntimeEnvironment.getApplication().assets)
        assertNotNull(missing.tile("denim-raw"))
    }

    @Test
    fun concurrentAsksDecodeAFileOnce() {
        val assets = RuntimeEnvironment.getApplication().assets
        val opened = java.util.concurrent.atomic.AtomicInteger()
        val counting = AssetTileSource { path ->
            opened.incrementAndGet()
            Thread.sleep(50)
            assets.open(path)
        }
        val pool = java.util.concurrent.Executors.newFixedThreadPool(6)
        val results = (1..6).map { pool.submit<Bitmap?> { counting.tile(TileNames.FOLD) } }
            .map { it.get() }
        pool.shutdown()
        assertEquals(1, opened.get())
        assertTrue(results.all { it != null && it === results.first() })
    }

    @Test
    fun missingOrBrokenFilesReturnNullAndAreNotRetried() {
        val opened = mutableListOf<String>()
        val missing = AssetTileSource { path ->
            opened += path
            throw java.io.FileNotFoundException(path)
        }
        assertNull(missing.tile(TileNames.FOLD))
        assertNull(missing.tile(TileNames.FOLD))
        assertEquals(listOf("tiles/fold.webp"), opened)
        val broken = AssetTileSource { "not an image".byteInputStream() }
        assertNull(broken.tile("denim-wash"))
        assertNull(broken.tile("denim-wash"))
    }

    @Test
    fun bakeWithRealTilesDrawsEveryLayerAndWritesPreviews() {
        val engine = FabricEngine(source)
        val plain = FabricEngine()
        val dir = File("build/tile-preview").apply { mkdirs() }
        listOf("ivory", "sage", "char", "indigo", "washed").forEach { key ->
            Appearance.entries.forEach { appearance ->
                val spec = FabricSpec(
                    ColorRequest(FabricPresets.byKey(key)!!, appearance),
                    672,
                    352,
                    2f,
                    "preview-$key"
                )
                val b = engine.bake(spec)
                assertEquals(255, Color.alpha(b.getPixel(336, 176)))
                val differs = (40 until 632 step 9).count { x ->
                    b.getPixel(x, 120) !=
                        plain.bake(spec).getPixel(x, 120)
                }
                assertTrue("$key $appearance textured ($differs)", differs > 40)
                File(dir, "${key}_${appearance.name.lowercase()}.png").outputStream().use {
                    b.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
            }
        }
        assertNotEquals(0, dir.listFiles()?.size ?: 0)
    }

    private fun gray(b: Bitmap): DoubleArray {
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        return DoubleArray(px.size) { Color.red(px[it]) / 255.0 }
    }

    /** Mean step across the wrap edge divided by the mean step between neighbours inside. */
    private fun seamRatio(g: DoubleArray, w: Int, h: Int, horizontal: Boolean): Double {
        var edge = 0.0
        var inner = 0.0
        var n = 0L
        if (horizontal) {
            for (y in 0 until h) {
                edge += abs(g[y * w] - g[y * w + w - 1])
                for (x in 1 until w) inner += abs(g[y * w + x] - g[y * w + x - 1])
            }
            n = (w - 1).toLong()
            return (edge / h) / (inner / (h * n))
        }
        for (x in 0 until w) {
            edge += abs(g[x] - g[(h - 1) * w + x])
            for (y in 1 until h) inner += abs(g[y * w + x] - g[(y - 1) * w + x])
        }
        n = (h - 1).toLong()
        return (edge / w) / (inner / (w * n))
    }
}
