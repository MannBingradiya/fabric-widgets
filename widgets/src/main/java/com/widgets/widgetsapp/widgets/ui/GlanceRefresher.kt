package com.widgets.widgetsapp.widgets.ui

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.widgets.widgetsapp.widgets.pin.WidgetRefresher
import com.widgets.widgetsapp.widgets.provider.ProviderLookup
import com.widgets.widgetsapp.widgets.provider.SystemProviderLookup
import timber.log.Timber

/** Redraws one widget through its provider's Glance widget. */
class GlanceRefresher(private val providers: ProviderLookup) : WidgetRefresher {
    override suspend fun refresh(context: Context, appWidgetId: Int) {
        val provider = providers.of(context, appWidgetId)
        if (provider == null) {
            Timber.w("no provider for widget %d: not refreshed", appWidgetId)
            return
        }
        try {
            val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
            provider.widget().update(context, glanceId)
        } catch (e: IllegalArgumentException) {
            Timber.w(e, "no widget %d to refresh", appWidgetId)
        }
    }

    companion object {
        val SYSTEM = GlanceRefresher(SystemProviderLookup)
    }
}
