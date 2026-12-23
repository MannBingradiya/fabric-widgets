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
 * `adb shell am start -n com.widgets.widgetsapp/.bench.BakeBenchActivity`.
 */
class BakeBenchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val engine = FabricEngine(AssetTileSource(assets))
        Thread {
            run(engine)
            runOnUiThread { finish() }
        }.start()
    }

    private fun run(engine: FabricEngine) {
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
                    "bench %s %s %dx%d: median %.1f ms (min %.1f, max %.1f); %s",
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
        Timber.i("bench done")
    }

    private companion object {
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
