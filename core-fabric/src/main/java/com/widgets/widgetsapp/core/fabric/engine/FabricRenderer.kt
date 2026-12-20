package com.widgets.widgetsapp.core.fabric.engine

import android.graphics.Bitmap
import android.util.LruCache
import com.widgets.widgetsapp.core.fabric.color.ColorResolver
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

/** Result of [FabricRenderer.bake]. [fallback] is true when the bake failed and the placeholder is shown. */
data class BakeResult(
    val bitmap: Bitmap,
    val fromCache: Boolean,
    val fallback: Boolean,
    val millis: Double
)

/**
 * Bakes off the main thread with a bitmap LRU cache (02 §9). Keyed by [FabricSpec.bakeKey];
 * sized in bytes. A failed bake returns [FabricEngine.fallback] (never blank) and is not cached,
 * so the next request retries.
 */
class FabricRenderer(
    private val engine: FabricEngine,
    maxBytes: Int = defaultCacheBytes(),
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default
) {
    private val cache = object : LruCache<BakeKey, Bitmap>(maxBytes) {
        override fun sizeOf(key: BakeKey, value: Bitmap): Int = value.allocationByteCount
    }

    /** Cached bitmap for [spec], or null. Cheap; safe on the main thread. */
    fun cached(spec: FabricSpec): Bitmap? = cache.get(keyOf(spec))

    /** What to show right now: the cached bake, else the fallback. */
    fun placeholder(spec: FabricSpec): Bitmap = cached(spec) ?: engine.fallback(spec)

    suspend fun bake(spec: FabricSpec): BakeResult {
        val key = keyOf(spec)
        cache.get(key)?.let {
            Timber.v("bake cache hit %s %dx%d", key.presetKey, key.widthPx, key.heightPx)
            return BakeResult(it, fromCache = true, fallback = false, millis = 0.0)
        }
        return withContext(dispatcher) {
            val start = System.nanoTime()
            val bitmap = try {
                engine.bake(spec).also { cache.put(key, it) }
            } catch (e: IllegalArgumentException) {
                Timber.e(e, "bake failed for %s: fallback shown", key.presetKey)
                null
            } catch (e: OutOfMemoryError) {
                Timber.e(
                    e,
                    "bake out of memory for %s %dx%d: fallback shown",
                    key.presetKey,
                    key.widthPx,
                    key.heightPx
                )
                null
            }
            val millis = (System.nanoTime() - start) / NANOS_PER_MS
            BakeResult(
                bitmap ?: engine.fallback(spec),
                fromCache = false,
                fallback = bitmap == null,
                millis = millis
            )
        }
    }

    /** Drops every cached bake (for example after a tile or font change). */
    fun clear() {
        Timber.d("bake cache cleared: %d entries", cache.size())
        cache.evictAll()
    }

    val cachedBytes: Int get() = cache.size()

    private fun keyOf(spec: FabricSpec): BakeKey =
        spec.bakeKey(ColorResolver.resolve(spec.normalized().colors))

    companion object {
        private const val NANOS_PER_MS = 1_000_000.0
        private const val HEAP_SHARE = 8

        /** One eighth of the heap, as in the Android bitmap-caching guide. */
        fun defaultCacheBytes(): Int = (Runtime.getRuntime().maxMemory() / HEAP_SHARE).coerceAtMost(
            Int.MAX_VALUE.toLong()
        ).toInt()
    }
}
