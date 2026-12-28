package com.widgets.widgetsapp.widgets.weather

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import com.widgets.widgetsapp.widgets.render.PatchPixels

/** Bitmap and text helpers for [WeatherPainter]. */
internal object WeatherText {
    private const val OPAQUE = -0x1000000

    fun lineHeight(paint: Paint, lineHeight: Float) = paint.textSize * lineHeight

    /** Draws [value] vertically centred in the line box [top]..[top]+[height]. */
    fun baseline(canvas: Canvas, value: String, x: Float, top: Float, height: Float, paint: Paint) {
        val m = paint.fontMetrics
        canvas.drawText(value, x, top + height / 2f - (m.ascent + m.descent) / 2f, paint)
    }

    fun ellipsize(value: String, paint: TextPaint, width: Float): String =
        TextUtils.ellipsize(value, paint, width, TextUtils.TruncateAt.END).toString()

    fun blank(patch: PatchPixels): Pair<Bitmap, Canvas> {
        val bitmap = Bitmap.createBitmap(patch.width, patch.height, Bitmap.Config.ARGB_8888)
        return bitmap to Canvas(bitmap).apply { density = Bitmap.DENSITY_NONE }
    }

    fun text(typeface: Typeface, size: Float, color: Int, weight: Int) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = size
            this.color = color or OPAQUE
            fontVariationSettings = "'wght' $weight"
        }
}
