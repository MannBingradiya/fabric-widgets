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
import com.widgets.widgetsapp.widgets.R
import com.widgets.widgetsapp.widgets.calendar.CalendarVertical
import com.widgets.widgetsapp.widgets.calendar.VerticalCalendarLayout
import com.widgets.widgetsapp.widgets.di.WidgetEntryPoint
import com.widgets.widgetsapp.widgets.render.WidgetState
import timber.log.Timber

/**
 * `cal-cal1` (W3a): the baked cloth ([FabricCloth]) with system-driven `TextClock`s in a centred
 * column: the uppercase weekday (accent), the day (Fraunces) and the month and year (secondary
 * ink). The prototype's event line is left out (no calendar permission in v0.9). Colours are
 * guarded against the baked pixels.
 */
class CalendarVerticalWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val deps = WidgetEntryPoint.get(context)
        val state = WidgetState.of(
            appWidgetId,
            deps.repository().instance(appWidgetId),
            CalendarVertical.DEFINITION_ID
        )
        Timber.d("calendar provideGlance id=%d claimed=%s", appWidgetId, state.claimed)
        provideContent {
            FabricCloth(
                state,
                deps.renderer(),
                prepare = { c, spec, colors -> verticalFace(c, spec, colors) },
                face = { face, _ -> PatchViews(face) }
            )
        }
    }
}

private fun verticalFace(context: Context, spec: FabricSpec, colors: ResolvedColors): PatchFace {
    val l = VerticalCalendarLayout.of(spec)
    val px = TypedValue.COMPLEX_UNIT_PX
    Timber.d("calendar face %dx%dpx day %.0fpx", l.patch.width, l.patch.height, l.dayPx)
    val views = RemoteViews(context.packageName, R.layout.widget_cal_cal1).apply {
        setTextViewTextSize(R.id.cal_v_weekday, px, l.weekdayPx)
        setTextViewTextSize(R.id.cal_v_day, px, l.dayPx)
        setTextViewTextSize(R.id.cal_v_month, px, l.monthPx)
        setViewLayoutMargin(R.id.cal_v_day, RemoteViews.MARGIN_TOP, l.gapPx.toFloat(), px)
        setViewLayoutMargin(R.id.cal_v_month, RemoteViews.MARGIN_TOP, l.gapPx.toFloat(), px)
        setTextColor(R.id.cal_v_weekday, colors.accent or OPAQUE)
        setTextColor(R.id.cal_v_day, colors.ink or OPAQUE)
        setTextColor(R.id.cal_v_month, colors.secondaryInk or OPAQUE)
    }
    return PatchFace(l.patch, views)
}
