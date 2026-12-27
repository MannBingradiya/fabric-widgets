@file:Suppress("MagicNumber") // prototype container units and SVG geometry, named in the KDoc

package com.widgets.widgetsapp.widgets.battery

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.widgets.widgetsapp.widgets.clock.ClockGeometry
import com.widgets.widgetsapp.widgets.render.PatchPixels
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Colours of a battery face. */
data class BatteryInk(val ink: Int, val secondaryInk: Int, val accent: Int)

/** The words a face shows, from string resources. */
data class BatteryLabels(val charging: String, val onBattery: String)

/**
 * Battery faces from prototype `R.bat`, baked as one bitmap the size of the patch, for the widget
 * and the previews.
 */
object BatteryPainter {
    private const val TRACK_ALPHA = 38 // 0.15 of 255
    private const val DOT_OFF_ALPHA = 41 // 0.16 of 255
    private const val DOTS = 10
    private const val RGB = 0xFFFFFF
    private const val OPAQUE = -0x1000000

    /** Degrees of the accent arc for [percent], clockwise from 12 o'clock. */
    fun sweep(percent: Int): Float = 360f * percent.coerceIn(0, 100) / 100f

    /** Lit dots out of ten (prototype: `round(percent / 10)`). */
    fun litDots(percent: Int): Int = (percent.coerceIn(0, 100) / 10f).roundToInt()

    fun percentText(state: BatteryState) = "${state.percent}%"

    /**
     * `bat-bat0`: a ring of min(60% of height, 60% of width), stroke 3.4/36 of it, radius 15/36;
     * the % in bold at min(19% of height, 13% of width) and, when charging, a bolt of
     * min(10% of height, 6.5% of width) below it.
     */
    fun ring(patch: PatchPixels, sans: Typeface, state: BatteryState, ink: BatteryInk): Bitmap {
        val (bitmap, canvas) = blank(patch)
        val w = patch.width
        val h = patch.height
        val ringD = min(0.6f * h, 0.6f * w)
        val stroke = ringD * 3.4f / 36f
        val r = ringD * 15f / 36f
        val cx = w / 2f
        val cy = h / 2f
        val oval = RectF(cx - r, cy - r, cx + r, cy + r)
        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            color = (TRACK_ALPHA shl 24) or (ink.ink and RGB)
        }
        canvas.drawOval(oval, track)
        val arc = Paint(track).apply {
            color = ink.accent or OPAQUE
            strokeCap = Paint.Cap.ROUND
        }
        if (state.percent > 0) canvas.drawArc(oval, -90f, sweep(state.percent), false, arc)
        val textSize = min(0.19f * h, 0.13f * w)
        val text = textPaint(sans, textSize, ink.ink, 700)
        val boltSize = if (state.charging) min(0.10f * h, 0.065f * w) else 0f
        val textH = textSize * 1.05f
        val top = cy - (textH + boltSize * 1.05f) / 2f
        val m = text.fontMetrics
        canvas.drawText(
            percentText(state),
            cx,
            top + textH / 2f - (m.ascent + m.descent) / 2f,
            text
        )
        if (state.charging) bolt(canvas, cx, top + textH, boltSize, ink.secondaryInk)
        return bitmap
    }

    /**
     * `bat-bat1`: the % (min(17% of height, 10.5% of width), weight 500) and the state
     * (min(12.5% of height, 7.8% of width), secondary ink) on one row, then ten dots of 1.15 em
     * 0.3 em apart, 0.4 em below. Padding as the digital clocks ([ClockGeometry.INSET_DP] at
     * least).
     */
    fun dots(
        patch: PatchPixels,
        sans: Typeface,
        state: BatteryState,
        ink: BatteryInk,
        labels: BatteryLabels,
        density: Float
    ): Bitmap {
        val (bitmap, canvas) = blank(patch)
        val w = patch.width
        val h = patch.height
        val em = patch.em
        val pad = max(ClockGeometry.INSET_DP.toFloat() * density, 0.08f * min(w, h))
        val percent = textPaint(sans, min(0.17f * h, 0.105f * w), ink.ink, 500).apply {
            textAlign = Paint.Align.LEFT
        }
        val status = textPaint(sans, min(0.125f * h, 0.078f * w), ink.secondaryInk, 400).apply {
            textAlign = Paint.Align.RIGHT
        }
        val gap = 0.3f * em
        val contentW = w - 2 * pad
        val dot = min(1.15f * em, (contentW - (DOTS - 1) * gap) / DOTS)
        val column = (contentW - (DOTS - 1) * gap) / DOTS
        val p = percent.fontMetrics
        val rowH = max(p.descent - p.ascent, status.fontMetrics.let { it.descent - it.ascent })
        val top = h / 2f - (rowH + 0.4f * em + dot) / 2f
        val baseline = top + rowH / 2f - (p.ascent + p.descent) / 2f
        canvas.drawText(percentText(state), pad, baseline, percent)
        val word = if (state.charging) labels.charging else labels.onBattery
        canvas.drawText(word, w - pad, baseline, status)
        val dotTop = top + rowH + 0.4f * em
        val on = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink.accent or OPAQUE }
        val off = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = (DOT_OFF_ALPHA shl 24) or (ink.ink and RGB)
        }
        val lit = litDots(state.percent)
        repeat(DOTS) { i ->
            val x = pad + i * (column + gap) + dot / 2f
            canvas.drawCircle(x, dotTop + dot / 2f, dot / 2f, if (i < lit) on else off)
        }
        return bitmap
    }

    private fun blank(patch: PatchPixels): Pair<Bitmap, Canvas> {
        val bitmap = Bitmap.createBitmap(patch.width, patch.height, Bitmap.Config.ARGB_8888)
        return bitmap to Canvas(bitmap).apply { density = Bitmap.DENSITY_NONE }
    }

    /** A lightning bolt [size] high, its top centre at ([cx], [top]). */
    private fun bolt(canvas: Canvas, cx: Float, top: Float, size: Float, color: Int) {
        val s = size
        val x0 = cx - 0.35f * s
        val path = Path().apply {
            moveTo(x0 + 0.45f * s, top)
            lineTo(x0 + 0.05f * s, top + 0.58f * s)
            lineTo(x0 + 0.33f * s, top + 0.58f * s)
            lineTo(x0 + 0.22f * s, top + s)
            lineTo(x0 + 0.68f * s, top + 0.38f * s)
            lineTo(x0 + 0.40f * s, top + 0.38f * s)
            close()
        }
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color or OPAQUE })
    }

    private fun textPaint(typeface: Typeface, size: Float, color: Int, weight: Int) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = size
            this.color = color or OPAQUE
            textAlign = Paint.Align.CENTER
            fontVariationSettings = "'wght' $weight"
        }
}
