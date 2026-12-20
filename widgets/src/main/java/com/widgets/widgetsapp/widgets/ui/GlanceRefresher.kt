package com.widgets.widgetsapp.widgets.ui

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.widgets.widgetsapp.widgets.pin.WidgetRefresher
import timber.log.Timber

/** Redraws one `clock-an0` widget through Glance. */
object GlanceRefresher : WidgetRefresher {
    override suspend fun refresh(context: Context, appWidgetId: Int) {
        try {
            val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
            ClockAnalogWidget().update(context, glanceId)
        } catch (e: IllegalArgumentException) {
            Timber.w(e, "no widget %d to refresh", appWidgetId)
        }
    }
}
