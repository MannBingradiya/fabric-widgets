package com.widgets.widgetsapp.spike.bake

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import timber.log.Timber

/**
 * Bakes the S1 dial ticks and hands as square bitmaps for `AnalogClock.setDial` / `setHourHand` etc.
 * Every bitmap is [sizePx] square with the clock centre in the middle, because `AnalogClock` draws each
 * drawable centred on its own centre and rotates the hands around it. [densityDpi] is stored on the
 * bitmap so its intrinsic size equals its pixel size on the launcher side.
 */
class ClockBaker(private val sizePx: Int, private val densityDpi: Int) {
    private val unit = sizePx * ClockFace.FILL.toFloat() / ClockFace.BOX.toFloat()

    fun dial(ink: Int): Bitmap {
        Timber.v("dial %dpx", sizePx)
        return draw { canvas ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.BUTT
            }
            ClockFace.ticks().forEach { t ->
                paint.color = ColorMath.alpha(ink, t.opacity)
                paint.strokeWidth = t.width.toFloat()
                canvas.save()
                canvas.rotate(t.angleDeg.toFloat())
                canvas.drawLine(0f, -t.outer.toFloat(), 0f, -t.inner.toFloat(), paint)
                canvas.restore()
            }
        }
    }

    /** One hand pointing at 12; `AnalogClock` rotates it. [centreDot] adds the accent cap (second hand). */
    fun hand(hand: Hand, color: Int, centreDot: Int? = null): Bitmap {
        Timber.v("hand len=%.1f %dpx", hand.length, sizePx)
        return draw { canvas ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
            val half = hand.width.toFloat() / 2
            val bar = RectF(-half, -hand.length.toFloat(), half, hand.tail.toFloat())
            canvas.drawRoundRect(bar, half, half, paint)
            centreDot?.let {
                paint.color = it
                canvas.drawCircle(0f, 0f, ClockFace.CENTER_DOT.toFloat(), paint)
            }
        }
    }

    private inline fun draw(block: (Canvas) -> Unit): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        bitmap.density = densityDpi
        val canvas = Canvas(bitmap)
        canvas.translate(sizePx / 2f, sizePx / 2f)
        canvas.scale(unit, unit)
        block(canvas)
        return bitmap
    }
}
