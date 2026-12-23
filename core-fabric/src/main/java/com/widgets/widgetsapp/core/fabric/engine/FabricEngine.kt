package com.widgets.widgetsapp.core.fabric.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.widgets.widgetsapp.core.fabric.color.Appearance
import com.widgets.widgetsapp.core.fabric.color.ColorResolver
import com.widgets.widgetsapp.core.fabric.color.ResolvedColors
import kotlin.math.max
import timber.log.Timber

/**
 * The Fabric Engine (02): bakes one [FabricSpec] into an ARGB bitmap of exactly
 * [FabricSpec.widthPx] x [FabricSpec.heightPx], with the shadow margin, clipped to the shape.
 * Layer order is fixed (01 §6): shadow, base, soft light, soft shade, fold, warp, weave, thread
 * gaps, edge lines, stitches. Widget alpha (layer 10) is left to the host.
 * Thread-safe; call [bake] off the main thread (see [FabricRenderer]).
 */
class FabricEngine(tiles: TileSource = TileSource.NONE) {
    private val layers = ClothLayers(tiles)
    private val stitches = StitchPainter()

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
        val timer = PhaseTimer()
        val s = spec.normalized()
        val resolved = ColorResolver.resolve(s.colors)
        val patch = patchOf(s)
        val bitmap = Bitmap.createBitmap(s.widthPx, s.heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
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
        val result = TimedBake(bitmap, timer.phases, textured)
        Timber.d(
            "bake %s %s %dx%d @%.2f %s %s: %d texture layers, %.1f ms (%s)",
            s.colors.preset.key,
            s.colors.appearance,
            s.widthPx,
            s.heightPx,
            s.density,
            s.shape,
            s.stitch,
            textured,
            result.totalMs,
            result.phaseText()
        )
        return result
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
     * Falls back to the base colour when the area is empty.
     */
    fun textBackground(bitmap: Bitmap, spec: FabricSpec): Int {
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
        val px = IntArray(w * h)
        bitmap.getPixels(px, 0, w, x0, y0, w, h)
        var r = 0L
        var g = 0L
        var b = 0L
        px.forEach {
            r += Color.red(it)
            g += Color.green(it)
            b += Color.blue(it)
        }
        val n = px.size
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

    private companion object {
        const val HEM_INSET_DP = 6.0
        const val HEM_WIDTH_DP = 1.2f
        const val MIN_FALLBACK_OPACITY = 0.35f
        const val OPAQUE = 0xFF
        const val ALPHA_SHIFT = 24
        const val RGB_MASK = 0xFFFFFF
    }
}
