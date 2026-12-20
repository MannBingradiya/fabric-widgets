package com.widgets.widgetsapp.core.fabric.engine

import com.widgets.widgetsapp.core.fabric.color.Appearance
import com.widgets.widgetsapp.core.fabric.color.ColorRequest
import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FabricRendererTest {
    private val ivory = ColorRequest(FabricPresets.byKey("ivory")!!, Appearance.LIGHT)
    private val spec = FabricSpec(ivory, 200, 120, 2f, "w1")

    private fun renderer(maxBytes: Int = FabricRenderer.defaultCacheBytes()) =
        FabricRenderer(FabricEngine(), maxBytes, Dispatchers.Unconfined)

    @Test
    fun secondBakeIsACacheHit() = runBlocking {
        val r = renderer()
        assertNull(r.cached(spec))
        val first = r.bake(spec)
        assertFalse(first.fromCache || first.fallback)
        assertTrue(first.millis >= 0.0)
        val second = r.bake(spec)
        assertTrue(second.fromCache)
        assertSame(first.bitmap, second.bitmap)
        assertSame(first.bitmap, r.placeholder(spec))
        assertTrue(r.cachedBytes > 0)
    }

    @Test
    fun differentInstanceIsADifferentEntry() = runBlocking {
        val r = renderer()
        val a = r.bake(spec).bitmap
        val b = r.bake(spec.copy(instanceId = "w2"))
        assertFalse(b.fromCache)
        assertNotSame(a, b.bitmap)
    }

    @Test
    fun failedBakeReturnsTheFallbackAndIsNotCached() = runBlocking {
        val r = renderer()
        val bad = spec.copy(widthPx = 0)
        val result = r.bake(bad)
        assertTrue(result.fallback)
        assertEquals(1, result.bitmap.width)
        assertNull(r.cached(bad))
        assertFalse(r.bake(bad).fromCache)
    }

    @Test
    fun placeholderBeforeBakeIsTheFallbackAndClearEmptiesTheCache() = runBlocking {
        val r = renderer()
        val placeholder = r.placeholder(spec)
        assertEquals(200, placeholder.width)
        r.bake(spec)
        r.clear()
        assertNull(r.cached(spec))
        assertEquals(0, r.cachedBytes)
    }

    @Test
    fun cacheEvictsByBytes() = runBlocking {
        val oneBitmap = 200 * 120 * 4
        val r = renderer(maxBytes = oneBitmap + 10)
        r.bake(spec)
        r.bake(spec.copy(instanceId = "w2"))
        assertNull(r.cached(spec))
        assertTrue(r.cachedBytes <= oneBitmap + 10)
    }

    @Test
    fun glyphCacheReusesAndEvicts() {
        val cache = GlyphCache(maxEntries = 2)
        var made = 0
        val make = {
            made++
            android.graphics.Bitmap.createBitmap(1, 1, android.graphics.Bitmap.Config.ARGB_8888)
        }
        val k1 = GlyphKey(GlyphKind.THREAD, 12f, 3.4f, true, 0, 2f)
        val first = cache.get(k1, make)
        assertSame(first, cache.get(k1, make))
        cache.get(k1.copy(length = 11f), make)
        cache.get(k1.copy(length = 10f), make)
        assertEquals(2, cache.size)
        assertEquals(3, made)
    }
}
