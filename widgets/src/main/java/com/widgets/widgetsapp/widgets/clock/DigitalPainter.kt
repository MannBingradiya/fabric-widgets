package com.widgets.widgetsapp.widgets.clock

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Draws a digital face as the widget lays it out ([DigitalLayout]; `TextClock`s without font
 * padding, centred vertically, left-aligned), for the Detail and card previews.
 */
object DigitalPainter {
    /** The time text for [is24] (the phone's 12/24-hour setting). */
    fun timeText(time: LocalDateTime, is24: Boolean, locale: Locale = Locale.getDefault()): String =
        time.format(
            DateTimeFormatter.ofPattern(
                if (is24) DigitalFace.TIME_24 else DigitalFace.TIME_12,
                locale
            )
        )

    fun dateText(time: LocalDateTime, locale: Locale = Locale.getDefault()): String =
        time.format(DateTimeFormatter.ofPattern(DigitalFace.DATE, locale))

    /** Colours: [ink] for the time, [secondaryInk] for the date, [wave] (already baked) below. */
    @Suppress("LongParameterList")
    fun draw(
        canvas: Canvas,
        layout: DigitalLayout,
        typeface: Typeface,
        time: String,
        date: String,
        ink: Int,
        secondaryInk: Int,
        wave: Bitmap?
    ) {
        wave?.let {
            canvas.drawBitmap(
                it,
                layout.left.toFloat(),
                (layout.top + layout.height - it.height).toFloat(),
                null
            )
        }
        val timePaint = paint(typeface, layout.timePx, ink, "'wght' ${DigitalFace.WEIGHT}").apply {
            letterSpacing = DigitalFace.TIME_TRACKING
        }
        val datePaint = paint(typeface, layout.datePx, secondaryInk, null)
        val t = timePaint.fontMetrics
        val d = datePaint.fontMetrics
        val timeH = t.descent - t.ascent
        val total = timeH + (d.descent - d.ascent)
        val top = layout.top + (layout.height - total) / 2f
        val x = (layout.left + layout.paddingPx).toFloat()
        canvas.drawText(time, x, top - t.ascent, timePaint)
        canvas.drawText(date, x, top + timeH - d.ascent, datePaint)
    }

    private fun paint(typeface: Typeface, size: Float, color: Int, variation: String?) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = size
            this.color = color or OPAQUE
            variation?.let { fontVariationSettings = it }
        }

    private const val OPAQUE = -0x1000000
}
