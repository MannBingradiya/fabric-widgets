package com.widgets.widgetsapp.widgets.provider

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.widgets.widgetsapp.widgets.lifecycle.WidgetLifecycleWorker

/**
 * Base receiver for every provider. Glance runs `goAsync()` itself, so an override must not call
 * it again: the database work for deletes and restores runs in [WidgetLifecycleWorker].
 */
abstract class FabricWidgetReceiver : GlanceAppWidgetReceiver() {
    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        WidgetLifecycleWorker.enqueueDeleted(context, appWidgetIds)
        super.onDeleted(context, appWidgetIds)
    }

    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) {
        WidgetLifecycleWorker.enqueueRestored(context, oldWidgetIds, newWidgetIds)
        super.onRestored(context, oldWidgetIds, newWidgetIds)
    }
}
