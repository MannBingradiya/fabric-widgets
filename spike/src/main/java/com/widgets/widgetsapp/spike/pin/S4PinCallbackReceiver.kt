package com.widgets.widgetsapp.spike.pin

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidgetManager
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Success callback of `requestPinAppWidget`: the system sends it once the launcher has added the
 * widget, with its appWidgetId. Logs whether `ConfigureActivity` already configured that id (shows if
 * this launcher starts `ConfigureActivity` for pinned widgets). For S4 pins it then claims the pending
 * placement ([PinClaim]) and updates the widget.
 */
class S4PinCallbackReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        val target = intent.getStringExtra(EXTRA_TARGET)
        Timber.i(
            "pin callback target=%s appWidgetId=%d configuredBefore=%s",
            target,
            id,
            SpikePins.instances[id] ?: "no"
        )
        val claimed = when {
            id == AppWidgetManager.INVALID_APPWIDGET_ID -> {
                Timber.w(
                    IllegalStateException("no appWidgetId"),
                    "pin callback without appWidgetId"
                )
                null
            }
            target != TARGET_S4 -> null
            else -> PinClaim.onPinned(
                id,
                SpikePins.PROVIDER_KEY,
                SpikePins.instances,
                SpikePins.pending
            )
        }
        if (claimed == null) return
        val app = context.applicationContext
        val result = goAsync()
        SpikePins.scope.launch {
            try {
                S4PinWidget().update(app, GlanceAppWidgetManager(app).getGlanceIdBy(id))
                Timber.d("S4 widget %d updated after callback claim", id)
            } catch (e: IllegalArgumentException) {
                Timber.e(e, "S4 widget update failed for appWidgetId=%d", id)
            } finally {
                result.finish()
            }
        }
    }

    companion object {
        const val EXTRA_TARGET = "target"
        const val TARGET_S4 = "S4"
    }
}
