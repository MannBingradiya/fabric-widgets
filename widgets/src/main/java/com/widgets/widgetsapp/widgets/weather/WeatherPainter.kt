@file:Suppress("MagicNumber") // prototype container units, named in the KDoc

package com.widgets.widgetsapp.widgets.weather

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.widgets.widgetsapp.widgets.clock.ClockGeometry
import com.widgets.widgetsapp.widgets.render.PatchPixels
import kotlin.math.max
import kotlin.math.min

/** Colours of a weather face. */
data class WeatherInk(val ink: Int, val secondaryInk: Int, val accent: Int)

/**
 * Weather faces from prototype `R.wx` (#154), baked as one bitmap the size of the patch. Text sizes
 * use the prototype classes: `sm` min(12.5% h, 7.8% w), `md` min(17% h, 10.5% w) weight 500, the
 * large temperature min(44% h, 26% w) weight 600. Padding as the other faces
 * ([ClockGeometry.INSET_DP] at least, else 8% of the short side).
 */
object WeatherPainter {
    private const val RGB = 0xFFFFFF
    private const val GLOW_ALPHA = 71 // 28% of 255
    private const val LINE = 1.15f // prototype line-height

    /** At least this share of the height stays clear above and below the text. */
    private const val V_PAD = 0.12f

    /**
     * `wx-wx0`: the place (sm, secondary), the temperature and the condition (md) on the left; the
     * icon, min(46% h, 30% w), on the right. Stale data shows "updated" in place of the condition.
     * The text column shrinks to fit inside the padding ([room], [fit]).
     */
    fun now(
        patch: PatchPixels,
        sans: Typeface,
        view: WeatherView.Ready,
        ink: WeatherInk,
        density: Float
    ): Bitmap {
        val (bitmap, canvas) = WeatherText.blank(patch)
        val w = patch.width.toFloat()
        val h = patch.height.toFloat()
        glow(canvas, w, h, ink.accent)
        val pad = padding(w, h, density)
        val big = min(0.44f * h, 0.26f * w)
        val k = fit(h - 2 * room(pad, h), sm(w, h) * LINE + big + md(w, h) * LINE)
        val icon = min(0.46f * h, 0.30f * w)
        val textW = max(1f, w - 2 * pad - icon - 0.45f * patch.em)
        val conditionInk = if (view.updatedAt != null) ink.secondaryInk else ink.ink
        val temp = WeatherText.text(sans, big * k, ink.ink, 600).apply { letterSpacing = -0.02f }
        val lines = listOf(
            Line(WeatherText.text(sans, sm(w, h) * k, ink.secondaryInk, 400), view.place, LINE),
            Line(temp, view.temperature, 1f),
            Line(
                WeatherText.text(sans, md(w, h) * k, conditionInk, 500),
                view.updatedAt ?: view.condition,
                LINE
            )
        )
        var y = (h - lines.sumOf { it.height.toDouble() }.toFloat()) / 2f
        lines.forEach { line ->
            val value = WeatherText.ellipsize(line.text, line.paint, textW)
            WeatherText.baseline(canvas, value, pad, y, line.height, line.paint)
            y += line.height
        }
        WeatherIcons.draw(canvas, view.icon, w - pad - icon, (h - icon) / 2f, icon, density)
        return bitmap
    }

    /**
     * `wx-wx2`: three equal columns, each centred: the day (sm, bold, secondary), the icon
     * (min(36% h, 16% w)), the high (md) and the low (sm, secondary), 0.15 em apart. The column
     * shrinks to fit inside the padding ([room], [fit]).
     */
    fun forecast(
        patch: PatchPixels,
        sans: Typeface,
        view: WeatherView.Ready,
        ink: WeatherInk,
        density: Float
    ): Bitmap {
        val (bitmap, canvas) = WeatherText.blank(patch)
        val w = patch.width.toFloat()
        val h = patch.height.toFloat()
        glow(canvas, w, h, ink.accent)
        val pad = padding(w, h, density)
        val gap0 = 0.15f * patch.em
        val icon0 = min(0.36f * h, 0.16f * w)
        val k = fit(h - 2 * room(pad, h), (2 * sm(w, h) + md(w, h)) * LINE + icon0 + 3 * gap0)
        val icon = icon0 * k
        val gap = gap0 * k
        val day = centred(WeatherText.text(sans, sm(w, h) * k, ink.secondaryInk, 700))
        val high = centred(WeatherText.text(sans, md(w, h) * k, ink.ink, 500))
        val low = centred(WeatherText.text(sans, sm(w, h) * k, ink.secondaryInk, 400))
        val dayH = day.textSize * LINE
        val highH = high.textSize * LINE
        val lowH = low.textSize * LINE
        val top = (h - (dayH + icon + highH + lowH + 3 * gap)) / 2f
        val column = (w - 2 * pad) / max(1, view.days.size)
        view.days.forEachIndexed { i, d ->
            val cx = pad + column * (i + 0.5f)
            var y = top
            WeatherText.baseline(
                canvas,
                WeatherText.ellipsize(d.name, day, column),
                cx,
                y,
                dayH,
                day
            )
            y += dayH + gap
            WeatherIcons.draw(canvas, d.icon, cx - icon / 2f, y, icon, density)
            y += icon + gap
            WeatherText.baseline(canvas, d.high, cx, y, highH, high)
            y += highH + gap
            WeatherText.baseline(canvas, d.low, cx, y, lowH, low)
        }
        return bitmap
    }

    /** Space kept above and below: the face padding (clear of the stitch line), or [V_PAD] of h. */
    private fun room(pad: Float, h: Float) = max(pad, V_PAD * h)

    /** The scale (at most 1) that fits content [height] into [room]. */
    fun fit(room: Float, height: Float): Float = if (height <=
        0f
    ) {
        1f
    } else {
        min(1f, max(0f, room) / height)
    }

    private class Line(val paint: TextPaint, val text: String, lineHeight: Float) {
        val height = paint.textSize * lineHeight
    }

    private fun centred(paint: TextPaint) = paint.apply { textAlign = Paint.Align.CENTER }

    /** A message (no place, no data) centred in md, wrapped to the patch. */
    fun message(
        patch: PatchPixels,
        sans: Typeface,
        text: String,
        ink: WeatherInk,
        density: Float
    ): Bitmap {
        val (bitmap, canvas) = WeatherText.blank(patch)
        val w = patch.width.toFloat()
        val h = patch.height.toFloat()
        val pad = padding(w, h, density)
        val paint = WeatherText.text(sans, md(w, h), ink.ink, 500)
        val width = max(1, (w - 2 * pad).toInt())
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(3)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        canvas.save()
        canvas.translate(pad, (h - layout.height) / 2f)
        layout.draw(canvas)
        canvas.restore()
        return bitmap
    }

    private fun sm(w: Float, h: Float) = min(0.125f * h, 0.078f * w)

    private fun md(w: Float, h: Float) = min(0.17f * h, 0.105f * w)

    private fun padding(w: Float, h: Float, density: Float) =
        max(ClockGeometry.INSET_DP.toFloat() * density, 0.08f * min(w, h))

    /** `.fb`: radial-gradient(70% 70% at 88% 8%, accent 28%, transparent 70%). */
    private fun glow(canvas: Canvas, w: Float, h: Float, accent: Int) {
        val colour = (GLOW_ALPHA shl 24) or (accent and RGB)
        val gradient = RadialGradient(
            0f,
            0f,
            0.7f,
            intArrayOf(colour, colour and RGB),
            floatArrayOf(0f, 0.7f),
            Shader.TileMode.CLAMP
        ).apply {
            setLocalMatrix(
                Matrix().apply {
                    setScale(w, h)
                    postTranslate(0.88f * w, 0.08f * h)
                }
            )
        }
        canvas.drawRect(0f, 0f, w, h, Paint().apply { shader = gradient })
    }
}
