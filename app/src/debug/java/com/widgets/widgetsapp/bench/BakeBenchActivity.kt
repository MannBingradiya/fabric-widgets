package com.widgets.widgetsapp.bench

import android.app.Activity
import android.os.Bundle
import com.widgets.widgetsapp.core.fabric.color.Appearance
import com.widgets.widgetsapp.core.fabric.color.ColorRequest
import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import com.widgets.widgetsapp.core.fabric.engine.AssetTileSource
import com.widgets.widgetsapp.core.fabric.engine.FabricEngine
import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import com.widgets.widgetsapp.core.fabric.engine.StitchStyle
import java.util.Locale
import timber.log.Timber

/**
 * Debug-only bake benchmark (#108). Bakes fixed sizes one at a time, several runs each, and logs
 * the phase times; the first run of each size is a warm-up. Start with:
 * `adb shell am start -n com.widgets.widgetsapp/.bench.BakeBenchActivity`. Each size runs with one
 * band and with bands (#110). Add `--el delay_ms 3000` to close the activity first and measure
 * as a background process.
 */
class BakeBenchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tiles = AssetTileSource(assets)
        val engines = listOf(
            "1 band" to FabricEngine(tiles, strips = 1),
            "bands" to FabricEngine(tiles),
            // 2x2 split too (#120): compare with "bands" before lowering the threshold.
            "bands all" to FabricEngine(tiles, bandMinPixels = ALL_BANDS_MIN_PIXELS)
        )
        val delayMs = intent.getLongExtra(EXTRA_DELAY_MS, 0L)
        if (delayMs > 0) finish()
        Thread {
            // With a delay the activity closes first, so the bench runs as a background process.
            Thread.sleep(delayMs)
            engines.forEach { (mode, engine) -> run(mode, engine) }
            coldTiles()
            Timber.i("bench done")
            if (delayMs == 0L) runOnUiThread { finish() }
        }.start()
    }

    /**
     * First bake with tiles not decoded yet (#120): a fresh tile source per run, once with the
     * decode inside the bake and once with [FabricEngine.prefetch] and the settle wait first.
     */
    private fun coldTiles() {
        val density = resources.displayMetrics.density
        val spec = FabricSpec(
            ColorRequest(FabricPresets.byKey("indigo")!!, Appearance.DARK),
            292,
            292,
            density,
            "bench",
            StitchStyle.RUNNING
        )
        listOf(false, true).forEach { prefetch ->
            val totals = (0 until RUNS).map {
                val engine = FabricEngine(AssetTileSource(assets))
                if (prefetch) {
                    engine.prefetch(spec)
                    Thread.sleep(SETTLE_MS)
                }
                engine.bakeTimed(spec).totalMs
            }.sorted()
            Timber.i(
                "bench cold tiles 2x2 prefetch=%s: median %.1f ms (min %.1f, max %.1f)",
                prefetch,
                totals[totals.size / 2],
                totals.first(),
                totals.last()
            )
        }
    }

    private fun run(mode: String, engine: FabricEngine) {
        val density = resources.displayMetrics.density
        for ((label, w, h) in SIZES) {
            for (preset in PRESETS) {
                val spec = FabricSpec(
                    ColorRequest(FabricPresets.byKey(preset)!!, Appearance.DARK),
                    w,
                    h,
                    density,
                    "bench",
                    StitchStyle.RUNNING
                )
                val runs = (0 until RUNS).map { engine.bakeTimed(spec) }.drop(1)
                val names = runs.first().phases.map { it.name }
                val median = names.map { n ->
                    n to
                        runs.map { r -> r.phases.first { it.name == n }.ms }.sorted()[runs.size / 2]
                }
                val total = runs.map { it.totalMs }.sorted()
                Timber.i(
                    "bench %s %s %s %dx%d: median %.1f ms (min %.1f, max %.1f); %s",
                    mode,
                    label,
                    preset,
                    w,
                    h,
                    total[total.size / 2],
                    total.first(),
                    total.last(),
                    median.joinToString(", ") { (n, ms) ->
                        String.format(Locale.ROOT, "%s %.1f", n, ms)
                    }
                )
            }
        }
    }

    private companion object {
        /** Optional: wait this long after closing the activity, to measure in the background. */
        const val EXTRA_DELAY_MS = "delay_ms"
        const val ALL_BANDS_MIN_PIXELS = 60_000
        const val SETTLE_MS = 500L
        const val RUNS = 6
        val PRESETS = listOf("ivory", "indigo")
        val SIZES = listOf(
            Triple("2x2", 292, 292),
            Triple("4x2", 624, 292),
            Triple("3x3", 460, 528),
            Triple("4x5", 624, 1068)
        )
    }
}
