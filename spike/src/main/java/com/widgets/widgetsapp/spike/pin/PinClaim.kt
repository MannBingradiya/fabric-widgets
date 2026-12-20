package com.widgets.widgetsapp.spike.pin

import timber.log.Timber

/**
 * S4 fallback: some launchers (realme, Android 16) do not start `ConfigureActivity` for a widget added
 * with `requestPinAppWidget`, but the pin success callback still gets its appWidgetId. The callback
 * then claims the pending placement. Returns how the widget was configured, or null when it already
 * was (by `ConfigureActivity`) or no fresh pending row exists.
 */
object PinClaim {
    fun onPinned(
        appWidgetId: Int,
        providerKey: String,
        instances: MutableMap<Int, String>,
        pending: PendingPlacements
    ): String? {
        val existing = instances[appWidgetId]
        val row = if (existing == null) pending.claim(providerKey) else null
        val how = row?.let { "claimed-callback:${it.definitionId}" }
        when {
            existing != null -> Timber.d(
                "pin claim id=%d: already configured (%s)",
                appWidgetId,
                existing
            )
            how == null -> Timber.d("pin claim id=%d: no fresh pending row", appWidgetId)
            else -> {
                instances[appWidgetId] = how
                Timber.i("pin claim id=%d: %s (pending id=%d)", appWidgetId, how, row.id)
            }
        }
        return how
    }
}
