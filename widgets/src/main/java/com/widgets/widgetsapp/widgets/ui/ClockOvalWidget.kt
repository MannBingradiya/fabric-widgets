package com.widgets.widgetsapp.widgets.ui

import android.content.Context
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import com.widgets.widgetsapp.core.fabric.color.ResolvedColors
import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import com.widgets.widgetsapp.core.fabric.engine.PatchShape
import com.widgets.widgetsapp.widgets.R
import com.widgets.widgetsapp.widgets.calendar.CalendarOval
import com.widgets.widgetsapp.widgets.calendar.OvalCalendarLayout
import com.widgets.widgetsapp.widgets.clock.ClockOval
import com.widgets.widgetsapp.widgets.clock.OvalLayout
import com.widgets.widgetsapp.widgets.di.WidgetEntryPoint
import com.widgets.widgetsapp.widgets.render.PatchPixels
import com.widgets.widgetsapp.widgets.render.WidgetState
import timber.log.Timber

/**
 * The oval 2x1 provider's widget: the cloth baked as a pill ([FabricCloth]) with system-driven
 * `TextClock`s in one centred row. The stored definition picks the face:
 * - `clock-ov0` (W2c): the time (phone's 12/24-hour setting), then the weekday (accent) over the
 *   day and month (secondary ink).
 * - `cal-cal5` (W3a): the day (Fraunces), then the uppercase short weekday (accent) over the
 *   month (secondary ink).
 * Colours are guarded against the baked pixels.
 */
class ClockOvalWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val deps = WidgetEntryPoint.get(context)
        val state = WidgetState.of(
            appWidgetId,
            deps.repository().instance(appWidgetId),
            ClockOval.DEFINITION_ID
        )
        Timber.d(
            "oval provideGlance id=%d %s claimed=%s",
            appWidgetId,
            state.definitionId,
            state.claimed
        )
        provideContent {
            FabricCloth(
                state,
                deps.renderer(),
                prepare = { c, spec, colors -> ovalFace(c, state.definitionId, spec, colors) },
                face = { face, _ -> PatchViews(face) },
                shape = PatchShape.PILL
            )
        }
    }
}

private fun ovalFace(
    context: Context,
    definitionId: String,
    spec: FabricSpec,
    colors: ResolvedColors
): PatchFace = if (definitionId == CalendarOval.DEFINITION_ID) {
    calendarFace(context, spec, colors)
} else {
    clockFace(context, spec, colors)
}

private fun clockFace(context: Context, spec: FabricSpec, colors: ResolvedColors): PatchFace {
    val l = OvalLayout.of(spec)
    val px = TypedValue.COMPLEX_UNIT_PX
    Timber.d("oval face %dx%dpx time %.0fpx", l.width, l.height, l.timePx)
    val views = RemoteViews(context.packageName, R.layout.widget_clock_ov0).apply {
        setTextViewTextSize(R.id.clock_ov_time, px, l.timePx)
        setTextViewTextSize(R.id.clock_ov_weekday, px, l.smallPx)
        setTextViewTextSize(R.id.clock_ov_date, px, l.smallPx)
        setViewLayoutMargin(R.id.clock_ov_column, RemoteViews.MARGIN_START, l.gapPx.toFloat(), px)
        setTextColor(R.id.clock_ov_time, colors.ink or OPAQUE)
        setTextColor(R.id.clock_ov_weekday, colors.accent or OPAQUE)
        setTextColor(R.id.clock_ov_date, colors.secondaryInk or OPAQUE)
    }
    return PatchFace(PatchPixels(l.left, l.top, l.width, l.height, 0f), views)
}

private fun calendarFace(context: Context, spec: FabricSpec, colors: ResolvedColors): PatchFace {
    val l = OvalCalendarLayout.of(spec)
    val px = TypedValue.COMPLEX_UNIT_PX
    Timber.d("oval calendar face %dx%dpx day %.0fpx", l.patch.width, l.patch.height, l.dayPx)
    val views = RemoteViews(context.packageName, R.layout.widget_cal_cal5).apply {
        setTextViewTextSize(R.id.cal_o_day, px, l.dayPx)
        setTextViewTextSize(R.id.cal_o_weekday, px, l.weekdayPx)
        setTextViewTextSize(R.id.cal_o_month, px, l.monthPx)
        setViewLayoutMargin(R.id.cal_o_column, RemoteViews.MARGIN_START, l.gapPx.toFloat(), px)
        setTextColor(R.id.cal_o_day, colors.ink or OPAQUE)
        setTextColor(R.id.cal_o_weekday, colors.accent or OPAQUE)
        setTextColor(R.id.cal_o_month, colors.secondaryInk or OPAQUE)
    }
    return PatchFace(l.patch, views)
}
