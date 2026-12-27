package com.widgets.widgetsapp.widgets.clock

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.LruCache
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import timber.log.Timber

/** Bitmaps for `AnalogClock.setDial`, `setHourHand` and `setMinuteHand`. */
data class ClockBitmaps(val dial: Bitmap, val hour: Bitmap, val minute: Bitmap)

/**
 * Bakes an analog dial ([AnalogDial]) and its hands as [sizePx]-square bitmaps with the clock
 * centre in the middle: `AnalogClock` draws each drawable centred and rotates the hands around it.
 * Each bitmap carries [densityDpi], so its intrinsic size equals its pixel size on the launcher
 * side. Results are cached per size, dial and colours (a few small bitmaps; the colours change only
 * with the fabric). Numerals use the serif from [ClockFonts].
 */
object ClockBaker {
    private data class Key(
        val sizePx: Int,
        val densityDpi: Int,
        val ink: Int,
        val accent: Int,
        val dial: AnalogDial
    )

    private const val CACHE_ENTRIES = 8
    private const val OPAQUE = 0xFF
    private const val ALPHA_SHIFT = 24
    private const val RGB_MASK = 0xFFFFFF

    private val cache = LruCache<Key, ClockBitmaps>(CACHE_ENTRIES)

    /** [ink] and [accent] are `0xRRGGBB` (as in `ResolvedColors`). */
    @Suppress("LongParameterList") // Size, density, two colours, the dial and its font.
    fun bake(
        sizePx: Int,
        densityDpi: Int,
        ink: Int,
        accent: Int,
        dial: AnalogDial = AnalogDial.MINIMAL,
        serif: Typeface = Typeface.SERIF
    ): ClockBitmaps {
        require(sizePx > 0) { "clock size $sizePx" }
        val key = Key(sizePx, densityDpi, ink, accent, dial)
        cache.get(key)?.let { return it }
        val unit = sizePx * ClockFace.FILL.toFloat() / ClockFace.BOX.toFloat()
        val result = ClockBitmaps(
            dial = draw(key, unit) { face(it, dial, ink, serif) },
            hour = draw(key, unit) { hand(it, dial.hour, ink) },
            minute = draw(key, unit) {
                hand(it, dial.minute, ink)
                cap(it, accent)
            }
        )
        cache.put(key, result)
        Timber.d("clock bitmaps baked %dpx dial %s", sizePx, dial)
        return result
    }

    /** `0xAARRGGBB` from an `0xRRGGBB` colour and an opacity 0..1. */
    fun withOpacity(rgb: Int, opacity: Double): Int =
        ((opacity * OPAQUE).roundToInt() shl ALPHA_SHIFT) or (rgb and RGB_MASK)

    private fun face(canvas: Canvas, dial: AnalogDial, ink: Int, serif: Typeface) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.BUTT
        }
        dial.rings.forEach { r ->
            paint.color = withOpacity(ink, 1.0)
            paint.strokeWidth = r.width.toFloat()
            canvas.drawCircle(0f, 0f, r.radius.toFloat(), paint)
        }
        dial.ticks.forEach { t ->
            paint.color = withOpacity(ink, t.opacity)
            paint.strokeWidth = t.width.toFloat()
            canvas.save()
            canvas.rotate(t.angleDeg.toFloat())
            canvas.drawLine(0f, -t.outer.toFloat(), 0f, -t.inner.toFloat(), paint)
            canvas.restore()
        }
        numerals(canvas, dial.numerals, ink, serif)
    }

    /** Upright numerals, centred on their point like the prototype's SVG text. */
    private fun numerals(canvas: Canvas, numerals: List<Numeral>, ink: Int, serif: Typeface) {
        if (numerals.isEmpty()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withOpacity(ink, 1.0)
            typeface = serif
            textAlign = Paint.Align.CENTER
            fontVariationSettings = "'wght' ${AnalogDial.NUMERAL_WEIGHT}"
        }
        numerals.forEach { n ->
            val rad = Math.toRadians(n.angleDeg)
            paint.textSize = n.size.toFloat()
            val x = n.radius * sin(rad)
            val y = -n.radius * cos(rad) + n.size * AnalogDial.BASELINE_SHIFT
            canvas.drawText(n.text, x.toFloat(), y.toFloat(), paint)
        }
    }

    /** One hand pointing at 12; `AnalogClock` rotates it. */
    private fun hand(canvas: Canvas, hand: Hand, ink: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withOpacity(ink, 1.0) }
        val half = hand.width.toFloat() / 2
        val bar = RectF(-half, -hand.length.toFloat(), half, hand.tail.toFloat())
        canvas.drawRoundRect(bar, half, half, paint)
    }

    /** Accent centre cap, on the minute hand so it covers both hands. */
    private fun cap(canvas: Canvas, accent: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withOpacity(accent, 1.0) }
        canvas.drawCircle(0f, 0f, ClockFace.CENTER_CAP.toFloat(), paint)
    }

    private inline fun draw(key: Key, unit: Float, block: (Canvas) -> Unit): Bitmap {
        val bitmap = Bitmap.createBitmap(key.sizePx, key.sizePx, Bitmap.Config.ARGB_8888)
        bitmap.density = key.densityDpi
        val canvas = Canvas(bitmap)
        canvas.translate(key.sizePx / 2f, key.sizePx / 2f)
        canvas.scale(unit, unit)
        block(canvas)
        return bitmap
    }
}
