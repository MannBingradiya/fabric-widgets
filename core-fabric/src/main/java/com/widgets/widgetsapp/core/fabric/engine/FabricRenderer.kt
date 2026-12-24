package com.widgets.widgetsapp.core.fabric.engine

import android.graphics.Bitmap
import android.util.LruCache
import com.widgets.widgetsapp.core.fabric.color.ColorResolver
import com.widgets.widgetsapp.core.fabric.color.ResolvedColors
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Result of [FabricRenderer.bake]. [fallback] is true when the bake failed and the placeholder is
 * shown. [colors] are the text colours to draw on [bitmap]: guarded against the baked pixels
 * behind the text (02 §6 step 1), or against the flat base for the fallback.
 */
data class BakeResult(
    val bitmap: Bitmap,
    val colors: ResolvedColors,
    val fromCache: Boolean,
    val fallback: Boolean,
    val millis: Double
)

/**
 * Bakes off the main thread with a bitmap LRU cache (02 §9). Keyed by [FabricSpec.bakeKey];
 * sized in bytes. The text colours for each bake are cached with it. A failed bake returns
 * [FabricEngine.fallback] (never blank) and is not cached, so the next request retries.
 *
 * At most [maxParallel] bakes run at once (#106): on the realme, 4 widgets baking together at
 * process start took 268–304 ms each, against 21–43 ms for one warm bake. A request that waited
 * for a slot checks the cache again, so the same spec is baked once.
 */
class FabricRenderer(
    private val engine: FabricEngine,
    maxBytes: Int = defaultCacheBytes(),
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    maxParallel: Int = DEFAULT_MAX_PARALLEL
) {
    private class Baked(val bitmap: Bitmap, val colors: ResolvedColors)

    init {
        require(maxParallel >= 1) { "maxParallel must be at least 1" }
    }

    private val slots = Semaphore(maxParallel)
    private val running = AtomicInteger()
    private val peak = AtomicInteger()

    /** Highest number of bakes that ran at the same time (for tests and logs). */
    val peakParallel: Int get() = peak.get()

    private val cache = object : LruCache<BakeKey, Baked>(maxBytes) {
        override fun sizeOf(key: BakeKey, value: Baked): Int = value.bitmap.allocationByteCount
    }

    /** Cached bitmap for [spec], or null. Cheap; safe on the main thread. */
    fun cached(spec: FabricSpec): Bitmap? = cache.get(keyOf(spec))?.bitmap

    /**
     * Starts decoding the texture tiles [spec] needs, without waiting (#120). Call it before a
     * wait such as the settle delay, so the bake finds its tiles ready. Safe on the main thread.
     */
    fun prefetch(spec: FabricSpec) = engine.prefetch(spec)

    /** What to show right now: the cached bake, else the fallback. */
    fun placeholder(spec: FabricSpec): Bitmap = cached(spec) ?: engine.fallback(spec)

    suspend fun bake(spec: FabricSpec): BakeResult {
        val key = keyOf(spec)
        hit(key)?.let { return it }
        val asked = System.nanoTime()
        return slots.withPermit {
            val waited = (System.nanoTime() - asked) / NANOS_PER_MS
            if (waited >= 1.0) Timber.v("bake waited %.1f ms for a slot", waited)
            hit(key) ?: bakeInSlot(spec, key)
        }
    }

    private fun hit(key: BakeKey): BakeResult? = cache.get(key)?.let {
        Timber.v("bake cache hit %s %dx%d", key.presetKey, key.widthPx, key.heightPx)
        BakeResult(it.bitmap, it.colors, fromCache = true, fallback = false, millis = 0.0)
    }

    private suspend fun bakeInSlot(spec: FabricSpec, key: BakeKey): BakeResult {
        val now = running.incrementAndGet()
        peak.accumulateAndGet(now, ::maxOf)
        try {
            return bakeOffMain(spec, key)
        } finally {
            running.decrementAndGet()
        }
    }

    private suspend fun bakeOffMain(spec: FabricSpec, key: BakeKey): BakeResult =
        withContext(dispatcher) {
            val start = System.nanoTime()
            val baked = try {
                bakeWithColors(spec).also { cache.put(key, it) }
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
                baked?.bitmap ?: engine.fallback(spec),
                baked?.colors ?: ColorResolver.resolve(spec.normalized().colors),
                fromCache = false,
                fallback = baked == null,
                millis = millis
            )
        }

    private fun bakeWithColors(spec: FabricSpec): Baked {
        val bitmap = engine.bake(spec)
        val guardStart = System.nanoTime()
        val request = spec.normalized().colors
        val colors = ColorResolver.forBackground(
            request,
            ColorResolver.resolve(request),
            engine.textBackground(bitmap, spec)
        )
        Timber.v(
            "colour guard on baked pixels %.1f ms",
            (System.nanoTime() - guardStart) / NANOS_PER_MS
        )
        return Baked(bitmap, colors)
    }

    /** Drops the cached bakes of one widget instance (widget removed). Returns how many. */
    fun evict(instanceId: String): Int {
        val keys = cache.snapshot().keys.filter { it.instanceId == instanceId }
        keys.forEach { cache.remove(it) }
        Timber.d("bake cache evicted %d entries for instance %s", keys.size, instanceId)
        return keys.size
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

        /** Two bakes at once: start-up and resize bursts stay near the single-bake time. */
        const val DEFAULT_MAX_PARALLEL = 2

        /** One eighth of the heap, as in the Android bitmap-caching guide. */
        fun defaultCacheBytes(): Int = (Runtime.getRuntime().maxMemory() / HEAP_SHARE).coerceAtMost(
            Int.MAX_VALUE.toLong()
        ).toInt()
    }
}
