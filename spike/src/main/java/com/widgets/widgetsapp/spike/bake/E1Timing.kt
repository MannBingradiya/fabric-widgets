package com.widgets.widgetsapp.spike.bake

import android.content.res.AssetManager
import android.graphics.Bitmap
import com.widgets.widgetsapp.core.fabric.color.Appearance
import com.widgets.widgetsapp.core.fabric.color.ColorRequest
import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import com.widgets.widgetsapp.core.fabric.engine.AssetTileSource
import com.widgets.widgetsapp.core.fabric.engine.FabricEngine
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import com.widgets.widgetsapp.core.fabric.engine.StitchStyle as EngineStitch
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.roundToInt
import kotlin.system.measureNanoTime
import timber.log.Timber

/**
 * v0.5 E1 device timing (debug only): bakes 4x2 widgets through the real `FabricEngine` with the
 * bundled E3 tiles (`AssetTileSource`), so every layer is drawn. Logs `E1 ` lines and saves PNGs
 * to `files/e1/`. Start with `am start -n <pkg>/.spike.S6BakeActivity --ez e1 true`.
 */
object E1Timing {
    private const val PATCH_W = 312
    private const val PATCH_H = 152
    private const val MARGIN = 12
    private const val NANOS_PER_MS = 1_000_000.0
    private const val PNG_QUALITY = 100

    suspend fun run(assets: AssetManager, dir: File, density: Float): List<String> {
        Timber.i("E1 timing start, density %.2f", density)
        val renderer = FabricRenderer(FabricEngine(AssetTileSource(assets)))
        dir.mkdirs()
        val w = ((PATCH_W + 2 * MARGIN) * density).roundToInt()
        val h = ((PATCH_H + 2 * MARGIN) * density).roundToInt()
        val lines = mutableListOf<String>()
        for (key in listOf("ivory", "char", "indigo")) {
            for (style in listOf(
                EngineStitch.RUNNING,
                EngineStitch.TOPSTITCH,
                EngineStitch.BLANKET
            )) {
                val request = ColorRequest(FabricPresets.byKey(key)!!, Appearance.LIGHT)
                val spec = FabricSpec(request, w, h, density, "e1-$key-$style", stitch = style)
                var bitmap: Bitmap? = null
                val cold = measureNanoTime { bitmap = renderer.bake(spec).bitmap } / NANOS_PER_MS
                val warm =
                    measureNanoTime { renderer.bake(spec.copy(instanceId = "e1-warm")) } /
                        NANOS_PER_MS
                val hit = measureNanoTime { renderer.bake(spec) } / NANOS_PER_MS
                val line = "%s %s %dx%d cold %.1f warm %.1f hit %.2f ms".format(
                    key,
                    style,
                    w,
                    h,
                    cold,
                    warm,
                    hit
                )
                Timber.i("E1 %s", line)
                lines += line
                bitmap?.let { save(it, File(dir, "${key}_${style.name.lowercase()}.png")) }
            }
        }
        Timber.i("E1 timing done: %d cells, cache %d bytes", lines.size, renderer.cachedBytes)
        return lines
    }

    private fun save(bitmap: Bitmap, file: File) {
        try {
            FileOutputStream(file).use {
                bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it)
            }
        } catch (e: IOException) {
            Timber.e(e, "E1 save failed: %s", file.name)
        }
    }
}
