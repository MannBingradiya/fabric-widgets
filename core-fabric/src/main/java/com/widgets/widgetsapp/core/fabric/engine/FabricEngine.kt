package com.widgets.widgetsapp.core.fabric.engine

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.widgets.widgetsapp.core.fabric.color.Appearance
import com.widgets.widgetsapp.core.fabric.color.ColorResolver
import com.widgets.widgetsapp.core.fabric.color.ResolvedColors
import java.util.concurrent.ExecutionException
import kotlin.math.max
import timber.log.Timber

/**
 * The Fabric Engine (02): bakes one [FabricSpec] into an ARGB bitmap of exactly
 * [FabricSpec.widthPx] x [FabricSpec.heightPx], with the shadow margin, clipped to the shape.
 * Layer order is fixed (01 §6): shadow, base, soft light, soft shade, fold, warp, weave, thread
 * gaps, edge lines, stitches. Widget alpha (layer 10) is left to the host.
 * Thread-safe; call [bake] off the main thread (see [FabricRenderer]). Bakes larger than
 * [bandMinPixels] draw in up to [strips] horizontal bands on [BakePool] (#110).
 */
class FabricEngine(
    private val tiles: TileSource = TileSource.NONE,
    private val strips: Int = DEFAULT_STRIPS,
    private val bandMinPixels: Int = StripPlan.MIN_PIXELS
) {
    private val layers = ClothLayers(tiles)
    private val stitches = StitchPainter()

    init {
        require(strips >= 1) { "strips must be 1 or more, was $strips" }
    }

    /**
     * Decodes the tiles [spec] uses (fold, warp, its weave) on [BakePool] and returns at once
     * (#120). A bake that starts later finds them ready; [TileSource] must decode each tile once.
     */
    fun prefetch(spec: FabricSpec) {
        val names = listOf(TileNames.FOLD, TileNames.WARP, TileNames.weave(spec.colors.preset))
        Timber.v("prefetch tiles %s", names)
        names.forEach { name -> BakePool.executor.execute { tiles.tile(name) } }
    }

    /** Bakes [spec]. Throws [IllegalArgumentException] for a size or density of 0 or less. */
    fun bake(spec: FabricSpec): Bitmap = bakeTimed(spec).bitmap

    /**
     * [bake] with the time of each phase (#108), in layer order. The single bake log line lists
     * them; layer code itself never logs.
     */
    fun bakeTimed(spec: FabricSpec): TimedBake {
        require(spec.widthPx > 0 && spec.heightPx > 0 && spec.density > 0f) {
            "bad bake size ${spec.widthPx}x${spec.heightPx} @${spec.density}"
        }
        val start = System.nanoTime()
        val s = spec.normalized()
        val resolved = ColorResolver.resolve(s.colors)
        val patch = patchOf(s)
        val bands = StripPlan.bands(s.widthPx, s.heightPx, strips, bandMinPixels)
        val result = if (bands.size == 1) {
            val only = bakeBand(s, resolved, patch, bands.single())
            TimedBake(only.bitmap, only.phases, only.textured)
        } else {
            joined(s, resolved, patch, bands, start)
        }
        Timber.d(
            "bake %s %s %dx%d @%.2f %s %s: %d texture layers, %d bands, %.1f ms (%s)",
            s.colors.preset.key,
            s.colors.appearance,
            s.widthPx,
            s.heightPx,
            s.density,
            s.shape,
            s.stitch,
            result.textureLayers,
            result.bands,
            result.totalMs,
            result.phaseText()
        )
        return result
    }

    /** Bakes the bands in parallel (the first on this thread), then copies them into one bitmap. */
    private fun joined(
        s: FabricSpec,
        resolved: ResolvedColors,
        patch: PatchRect,
        bands: List<StripPlan.Band>,
        start: Long
    ): TimedBake {
        val others = bands.drop(1).map { band ->
            BakePool.executor.submit<BandBake> { bakeBand(s, resolved, patch, band) }
        }
        val first = bakeBand(s, resolved, patch, bands.first())
        val parts = listOf(first) + others.map { future ->
            try {
                future.get()
            } catch (e: ExecutionException) {
                throw e.cause ?: e
            }
        }
        val joinStart = System.nanoTime()
        val bitmap = Bitmap.createBitmap(s.widthPx, s.heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val copy = Paint().apply { blendMode = BlendMode.SRC }
        parts.zip(bands).forEach { (part, band) ->
            canvas.drawBitmap(part.bitmap, 0f, band.top.toFloat(), copy)
            part.bitmap.recycle()
        }
        val now = System.nanoTime()
        val slowest = first.phases.map { phase ->
            TimedBake.Phase(
                phase.name,
                parts.maxOf { p ->
                    p.phases.first { it.name == phase.name }.ms
                }
            )
        }
        return TimedBake(
            bitmap,
            slowest + TimedBake.Phase("join", (now - joinStart) / NANOS_PER_MS),
            first.textured,
            bands.size,
            (now - start) / NANOS_PER_MS
        )
    }

    private class BandBake(val bitmap: Bitmap, val phases: List<TimedBake.Phase>, val textured: Int)

    /** All layers for one band: the canvas is moved up by [band] top, so pixels match a full bake. */
    private fun bakeBand(
        s: FabricSpec,
        resolved: ResolvedColors,
        patch: PatchRect,
        band: StripPlan.Band
    ): BandBake {
        val timer = PhaseTimer()
        val bitmap = Bitmap.createBitmap(s.widthPx, band.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.translate(0f, -band.top.toFloat())
        canvas.scale(s.density, s.density)
        timer.mark("bitmap")
        if (s.shadow) layers.shadow(canvas, patch, s.density)
        timer.mark("shadow")
        canvas.save()
        canvas.clipPath(patch.toPath())
        val textured = cloth(canvas, s, resolved, patch, timer)
        layers.edges(canvas, patch)
        timer.mark("edges")
        if (s.drawsStitches) stitches.draw(canvas, patch, s.stitch, resolved.thread, s.density)
        canvas.restore()
        timer.mark("stitches")
        return BandBake(bitmap, timer.phases, textured)
    }

    /**
     * Never-blank placeholder (01 §6, 02 §9): solid base colour in the shape with a one-line hem
     * in the thread colour. Shown while a bake runs and when a bake fails. Does not throw.
     */
    fun fallback(spec: FabricSpec): Bitmap {
        val s = spec.normalized()
        val density = if (s.density > 0f) s.density else 1f
        val width = max(1, s.widthPx)
        val height = max(1, s.heightPx)
        val resolved = ColorResolver.resolve(s.colors)
        val patch = PatchGeometry.patch(
            s.shape,
            width / density.toDouble(),
            height / density.toDouble(),
            s.cornerRadiusDp.toDouble(),
            false
        )
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(density, density)
        canvas.clipPath(patch.toPath())
        layers.base(canvas, patch, resolved.base, max(s.backgroundOpacity, MIN_FALLBACK_OPACITY))
        val hem = patch.inset(HEM_INSET_DP)
        if (hem.width > 0 && hem.height > 0) {
            val paint = Paint(PAINT_FLAGS).apply {
                style = Paint.Style.STROKE
                strokeWidth = HEM_WIDTH_DP
                color = resolved.thread or (OPAQUE shl ALPHA_SHIFT)
            }
            canvas.drawPath(hem.toPath(), paint)
        }
        Timber.w("fallback %s %dx%d", s.colors.preset.key, width, height)
        return bitmap
    }

    /**
     * Average colour of [bitmap] (a bake of [spec]) where text sits: the patch inset by
     * [PatchGeometry.TEXT_INSET_DP]. Colour channels only; the host's widget alpha is not known.
     * Falls back to the base colour when the area is empty. Reads every [SAMPLE_STRIDE]th pixel in
     * each direction (#110): the first full reads of a process took 122–171 ms on the realme.
     */
    fun textBackground(bitmap: Bitmap, spec: FabricSpec): Int =
        textBackground(bitmap, spec, SAMPLE_STRIDE)

    internal fun textBackground(bitmap: Bitmap, spec: FabricSpec, stride: Int): Int {
        val s = spec.normalized()
        val d = s.density.toDouble()
        val area = patchOf(s).inset(PatchGeometry.TEXT_INSET_DP)
        val x0 = (area.left * d).toInt().coerceIn(0, bitmap.width)
        val y0 = (area.top * d).toInt().coerceIn(0, bitmap.height)
        val w = (area.width * d).toInt().coerceAtMost(bitmap.width - x0)
        val h = (area.height * d).toInt().coerceAtMost(bitmap.height - y0)
        if (w <= 0 || h <= 0) {
            Timber.w("no text area in %dx%d: base colour used", bitmap.width, bitmap.height)
            return ColorResolver.resolve(s.colors).base
        }
        val row = IntArray(w)
        var r = 0L
        var g = 0L
        var b = 0L
        var n = 0
        for (y in y0 until y0 + h step stride) {
            bitmap.getPixels(row, 0, w, x0, y, w, 1)
            for (x in 0 until w step stride) {
                val c = row[x]
                r += Color.red(c)
                g += Color.green(c)
                b += Color.blue(c)
                n++
            }
        }
        return Color.rgb((r / n).toInt(), (g / n).toInt(), (b / n).toInt()) and RGB_MASK
    }

    private fun patchOf(s: FabricSpec): PatchRect = PatchGeometry.patch(
        s.shape,
        s.widthPx / s.density.toDouble(),
        s.heightPx / s.density.toDouble(),
        s.cornerRadiusDp.toDouble(),
        s.shadow
    )

    /** Layers 1 to 7. Returns how many texture layers were drawn (0 when no tiles exist yet). */
    private fun cloth(
        canvas: Canvas,
        s: FabricSpec,
        resolved: ResolvedColors,
        patch: PatchRect,
        timer: PhaseTimer
    ): Int {
        layers.base(canvas, patch, resolved.base, s.backgroundOpacity)
        timer.mark("base")
        layers.softLight(canvas, patch)
        layers.softShade(canvas, patch)
        timer.mark("light")
        val offset = PatchGeometry.instanceOffset(s.instanceId)
        val scale = s.weaveScale * s.zoom
        val dark = s.colors.appearance == Appearance.DARK
        val intensity = s.textureIntensity * if (dark) FabricParams.DARK_TEXTURE_FACTOR else 1f
        var drawn = 0
        if (layers.fold(canvas, patch, offset)) drawn++
        timer.mark("fold")
        if (layers.warp(canvas, patch, scale, offset)) drawn++
        timer.mark("warp")
        val weave = ClothLayers.WeaveLayer(scale, intensity)
        if (layers.weave(canvas, patch, TileNames.weave(s.colors.preset), weave, offset)) drawn += 2
        timer.mark("weave")
        return drawn
    }

    companion object {
        /** Bands per large bake; matches [BakePool.THREADS]. */
        const val DEFAULT_STRIPS = 4

        /** Pixel step of the colour guard sample, in both directions. */
        const val SAMPLE_STRIDE = 4

        private const val NANOS_PER_MS = 1_000_000.0
        private const val HEM_INSET_DP = 6.0
        private const val HEM_WIDTH_DP = 1.2f
        private const val MIN_FALLBACK_OPACITY = 0.35f
        private const val OPAQUE = 0xFF
        private const val ALPHA_SHIFT = 24
        private const val RGB_MASK = 0xFFFFFF
    }
}
