@file:Suppress("MagicNumber") // prototype container units, named in the KDoc

package com.widgets.widgetsapp.widgets.calendar

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import com.widgets.widgetsapp.widgets.render.PatchPixels
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Date patterns shared by the widget layouts and the preview painters. */
object CalendarText {
    const val WEEKDAY_LONG = "EEEE"
    const val WEEKDAY_SHORT = "EEE"
    const val DAY = "d"
    const val MONTH = "MMMM"
    const val MONTH_YEAR = "MMMM yyyy"

    /** Weights (variable fonts) and letter spacing in em, as in the prototype. */
    const val BOLD = 700
    const val MEDIUM = 500
    const val REGULAR = 400
    const val VERTICAL_TRACKING = 0.14f
    const val OVAL_TRACKING = 0.08f

    fun format(date: LocalDate, pattern: String, locale: Locale = Locale.getDefault()): String =
        date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

/**
 * `cal-cal1` (prototype `R.cal` variant 1) in pixels: a centred column of the uppercase weekday
 * (min(12.5% of height, 7.8% of width)), the day (min(40% of width, 24% of height)) and the month
 * and year (min(17% of height, 10.5% of width)), 0.2 em apart.
 */
data class VerticalCalendarLayout(
    val patch: PatchPixels,
    val weekdayPx: Float,
    val dayPx: Float,
    val monthPx: Float,
    val gapPx: Int
) {
    companion object {
        fun of(spec: FabricSpec): VerticalCalendarLayout {
            val p = PatchPixels.of(spec)
            val w = p.width
            val h = p.height
            return VerticalCalendarLayout(
                patch = p,
                weekdayPx = min(0.125f * h, 0.078f * w),
                dayPx = min(0.40f * w, 0.24f * h),
                monthPx = min(0.17f * h, 0.105f * w),
                gapPx = (0.2f * p.em).roundToInt()
            )
        }
    }
}

/**
 * `cal-cal5` (prototype `R.cal` variant 5) in pixels: a centred row of the day
 * (min(52% of height, 24% of width)) and a column of the uppercase short weekday
 * (min(17% of height, 10.5% of width)) over the month (min(12.5% of height, 7.8% of width)),
 * 0.6 em apart.
 */
data class OvalCalendarLayout(
    val patch: PatchPixels,
    val dayPx: Float,
    val weekdayPx: Float,
    val monthPx: Float,
    val gapPx: Int
) {
    companion object {
        fun of(spec: FabricSpec): OvalCalendarLayout {
            val p = PatchPixels.of(spec)
            val w = p.width
            val h = p.height
            return OvalCalendarLayout(
                patch = p,
                dayPx = min(0.52f * h, 0.24f * w),
                weekdayPx = min(0.17f * h, 0.105f * w),
                monthPx = min(0.125f * h, 0.078f * w),
                gapPx = (0.6f * p.em).roundToInt()
            )
        }
    }
}

/** Colours of a calendar face. */
data class CalendarInk(val ink: Int, val secondaryInk: Int, val accent: Int)

/** Draws the calendar faces as the widgets lay them out, for the Detail and card previews. */
object CalendarPainter {
    fun drawVertical(
        canvas: Canvas,
        l: VerticalCalendarLayout,
        fonts: Pair<Typeface, Typeface>,
        date: LocalDate,
        ink: CalendarInk
    ) {
        val (serif, sans) = fonts
        val weekday = paint(sans, l.weekdayPx, ink.accent, CalendarText.BOLD).apply {
            letterSpacing = CalendarText.VERTICAL_TRACKING
        }
        val day = paint(serif, l.dayPx, ink.ink, CalendarText.BOLD)
        val month = paint(sans, l.monthPx, ink.secondaryInk, CalendarText.MEDIUM)
        val lines = listOf(
            weekday to upper(CalendarText.format(date, CalendarText.WEEKDAY_LONG)),
            day to CalendarText.format(date, CalendarText.DAY),
            month to CalendarText.format(date, CalendarText.MONTH_YEAR)
        )
        val heights = lines.map { (p, _) -> p.fontMetrics.let { it.descent - it.ascent } }
        var y = l.patch.top + (l.patch.height - heights.sum() - 2 * l.gapPx) / 2f
        val cx = l.patch.left + l.patch.width / 2f
        lines.forEachIndexed { i, (p, text) ->
            canvas.drawText(text, cx, y - p.fontMetrics.ascent, p)
            y += heights[i] + l.gapPx
        }
    }

    fun drawOval(
        canvas: Canvas,
        l: OvalCalendarLayout,
        fonts: Pair<Typeface, Typeface>,
        date: LocalDate,
        ink: CalendarInk
    ) {
        val (serif, sans) = fonts
        val day = paint(serif, l.dayPx, ink.ink, CalendarText.BOLD).apply {
            textAlign = Paint.Align.LEFT
        }
        val weekday = paint(sans, l.weekdayPx, ink.accent, CalendarText.BOLD).apply {
            letterSpacing = CalendarText.OVAL_TRACKING
        }
        val month = paint(sans, l.monthPx, ink.secondaryInk, CalendarText.REGULAR)
        val dayText = CalendarText.format(date, CalendarText.DAY)
        val weekdayText = upper(CalendarText.format(date, CalendarText.WEEKDAY_SHORT))
        val monthText = CalendarText.format(date, CalendarText.MONTH)
        val dayW = day.measureText(dayText)
        val colW = max(weekday.measureText(weekdayText), month.measureText(monthText))
        val x = l.patch.left + (l.patch.width - (dayW + l.gapPx + colW)) / 2f
        val cy = l.patch.top + l.patch.height / 2f
        val d = day.fontMetrics
        canvas.drawText(dayText, x, cy - (d.ascent + d.descent) / 2f, day)
        val wH = weekday.fontMetrics.let { it.descent - it.ascent }
        val mH = month.fontMetrics.let { it.descent - it.ascent }
        val top = cy - (wH + mH) / 2f
        val colX = x + dayW + l.gapPx + colW / 2f
        canvas.drawText(weekdayText, colX, top - weekday.fontMetrics.ascent, weekday)
        canvas.drawText(monthText, colX, top + wH - month.fontMetrics.ascent, month)
    }

    private fun upper(text: String) = text.uppercase(Locale.getDefault())

    private fun paint(typeface: Typeface, size: Float, color: Int, weight: Int) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = size
            this.color = color or OPAQUE
            textAlign = Paint.Align.CENTER
            fontVariationSettings = "'wght' $weight"
        }

    private const val OPAQUE = -0x1000000
}
