package com.widgets.widgetsapp.widgets.clock

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import com.widgets.widgetsapp.core.fabric.engine.PatchGeometry
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Where the oval clock (`clock-ov0`, prototype `R.ov`) text sits, in pixels: the patch inside the
 * bake, the time size (min(46% of height, 22% of width)), the small size of the weekday and date
 * column (min(12.5% of height, 7.8% of width)) and the gap between them (0.7 em of the widget's
 * base size, 16% of the short side). The row is centred on the patch.
 */
data class OvalLayout(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
    val timePx: Float,
    val smallPx: Float,
    val gapPx: Int
) {
    companion object {
        /** Weekday line (bold, accent). */
        const val WEEKDAY = "EEE"

        /** Day and month line (secondary ink). */
        const val DAY_MONTH = "d MMM"

        private const val TIME_OF_HEIGHT = 0.46f
        private const val TIME_OF_WIDTH = 0.22f
        private const val SMALL_OF_HEIGHT = 0.125f
        private const val SMALL_OF_WIDTH = 0.078f
        private const val GAP_EM = 0.7f
        private const val BASE_OF_SIDE = 0.16f

        fun of(spec: FabricSpec): OvalLayout {
            val d = spec.density
            val patch = PatchGeometry.patch(
                spec.shape,
                spec.widthPx / d.toDouble(),
                spec.heightPx / d.toDouble(),
                spec.cornerRadiusDp.toDouble(),
                spec.shadow
            )
            val w = max(1, (patch.width * d).roundToInt())
            val h = max(1, (patch.height * d).roundToInt())
            return OvalLayout(
                left = (patch.left * d).roundToInt(),
                top = (patch.top * d).roundToInt(),
                width = w,
                height = h,
                timePx = min(TIME_OF_HEIGHT * h, TIME_OF_WIDTH * w),
                smallPx = min(SMALL_OF_HEIGHT * h, SMALL_OF_WIDTH * w),
                gapPx = (GAP_EM * BASE_OF_SIDE * min(w, h)).roundToInt()
            )
        }

        fun weekday(time: LocalDateTime, locale: Locale = Locale.getDefault()): String =
            time.format(DateTimeFormatter.ofPattern(WEEKDAY, locale))

        fun dayMonth(time: LocalDateTime, locale: Locale = Locale.getDefault()): String =
            time.format(DateTimeFormatter.ofPattern(DAY_MONTH, locale))
    }
}

/** Draws the oval face as the widget lays it out, for the Detail and card previews. */
object OvalPainter {
    /** Colours: [ink] for the time, [accent] for the weekday, [secondaryInk] for the date. */
    @Suppress("LongParameterList")
    fun draw(
        canvas: Canvas,
        layout: OvalLayout,
        typeface: Typeface,
        lines: Triple<String, String, String>,
        ink: Int,
        accent: Int,
        secondaryInk: Int
    ) {
        val (time, weekday, date) = lines
        val timePaint = paint(typeface, layout.timePx, ink, DigitalFace.WEIGHT).apply {
            letterSpacing = DigitalFace.TIME_TRACKING
        }
        val dayPaint = paint(typeface, layout.smallPx, accent, BOLD).apply {
            textAlign = Paint.Align.CENTER
        }
        val datePaint = paint(typeface, layout.smallPx, secondaryInk, REGULAR).apply {
            textAlign = Paint.Align.CENTER
        }
        val timeW = timePaint.measureText(time)
        val colW = max(dayPaint.measureText(weekday), datePaint.measureText(date))
        val x = layout.left + (layout.width - (timeW + layout.gapPx + colW)) / 2f
        val cy = layout.top + layout.height / 2f
        val t = timePaint.fontMetrics
        canvas.drawText(time, x, cy - (t.ascent + t.descent) / 2f, timePaint)
        val s = dayPaint.fontMetrics
        val lineH = s.descent - s.ascent
        val colX = x + timeW + layout.gapPx + colW / 2f
        canvas.drawText(weekday, colX, cy - lineH - s.ascent, dayPaint)
        canvas.drawText(date, colX, cy - s.ascent, datePaint)
    }

    private fun paint(typeface: Typeface, size: Float, color: Int, weight: Int) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = size
            this.color = color or OPAQUE
            fontVariationSettings = "'wght' $weight"
        }

    private const val BOLD = 700
    private const val REGULAR = 400
    private const val OPAQUE = -0x1000000
}
