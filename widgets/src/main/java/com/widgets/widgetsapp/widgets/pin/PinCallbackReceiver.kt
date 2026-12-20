package com.widgets.widgetsapp.widgets.pin

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.widgets.widgetsapp.widgets.di.WidgetEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Success callback of `requestPinAppWidget`: the system sends it after the launcher added the
 * widget, with its appWidgetId. Claims the pending placement (S4: the realme launcher never
 * starts `ConfigureActivity` for a pinned widget). A plain receiver, so `goAsync()` is allowed.
 */
class PinCallbackReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        val pending: PendingResult? = goAsync()
        scope.launch {
            try {
                handle(context.applicationContext, appWidgetId)
            } finally {
                pending?.finish()
            }
        }
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /** Returns true when the widget is ready (claimed now or before). */
        suspend fun handle(context: Context, appWidgetId: Int): Boolean {
            if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
                Timber.w(IllegalStateException("no appWidgetId"), "pin callback ignored")
                return false
            }
            Timber.i("pin callback id=%d", appWidgetId)
            return WidgetEntryPoint.get(context).pinClaimer().claim(context, appWidgetId)
        }
    }
}
