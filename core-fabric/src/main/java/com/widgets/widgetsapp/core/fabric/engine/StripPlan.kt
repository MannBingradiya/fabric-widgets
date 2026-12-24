package com.widgets.widgetsapp.core.fabric.engine

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * How a bake is split into horizontal bands that draw in parallel (#110). Background processes on
 * the realme may only use four slow cores, and one bake on one thread used only one of them.
 * Every band draws all layers with a translated canvas, so its pixels match a single bake.
 */
internal object StripPlan {
    /** Bakes below this pixel count (2x2 at density 2 is about 85,000) stay on one thread. */
    const val MIN_PIXELS = 120_000

    /** Band tops are multiples of this, so ordered dithering lines up across bands. */
    const val ALIGN = 8

    /** One horizontal band of the bitmap, in px. */
    data class Band(val top: Int, val height: Int)

    /**
     * Splits [height] into at most [strips] bands; one band when [strips] <= 1 or the bake has fewer
     * than [minPixels] pixels.
     */
    fun bands(width: Int, height: Int, strips: Int, minPixels: Int = MIN_PIXELS): List<Band> {
        if (strips <= 1 || width.toLong() * height < minPixels) return listOf(Band(0, height))
        val raw = (height + strips - 1) / strips
        val step = (raw + ALIGN - 1) / ALIGN * ALIGN
        return (0 until height step step).map { top -> Band(top, minOf(step, height - top)) }
    }
}

/**
 * Shared threads for bake bands: four, the size of the realme's background CPU set. Shared by all
 * engines, so parallel bakes (at most two in [FabricRenderer]) cannot start more drawing threads.
 */
internal object BakePool {
    const val THREADS = 4

    private val count = AtomicInteger()

    val executor: ExecutorService by lazy {
        Executors.newFixedThreadPool(THREADS) { task ->
            Thread(task, "fabric-band-${count.incrementAndGet()}").apply { isDaemon = true }
        }
    }
}
