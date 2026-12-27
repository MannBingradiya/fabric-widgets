package com.widgets.widgetsapp.widgets.pin

import android.content.Context
import com.widgets.widgetsapp.core.data.config.ConfigJson
import com.widgets.widgetsapp.core.data.config.WidgetConfig
import com.widgets.widgetsapp.core.data.repo.WidgetRepository
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import com.widgets.widgetsapp.widgets.provider.ProviderLookup
import com.widgets.widgetsapp.widgets.shortcut.AppShortcutOptions
import javax.inject.Inject
import kotlinx.serialization.json.JsonObject
import timber.log.Timber

/** Redraws one widget after its row changed (Glance in production, a fake in tests). */
fun interface WidgetRefresher {
    suspend fun refresh(context: Context, appWidgetId: Int)
}

/**
 * Pin flow steps 5 and 6 (01 §5) for both entry points: the pin success callback and
 * `ConfigureActivity`. [claim] is idempotent, so whichever runs second finds the instance made.
 */
class PinClaimer @Inject constructor(
    private val repository: WidgetRepository,
    private val refresher: WidgetRefresher,
    private val providers: ProviderLookup
) {
    /** True when the widget has an instance (claimed now or before); false means quick-pick. */
    suspend fun claim(context: Context, appWidgetId: Int): Boolean {
        val provider = providers.of(context, appWidgetId)
        if (provider == null) {
            Timber.w("pin claim id=%d: no provider known", appWidgetId)
            return false
        }
        val row = repository.createFromPending(appWidgetId, provider.key, provider.sizeClass)
        if (row != null) refresher.refresh(context, appWidgetId)
        Timber.i(
            "pin claim id=%d %s: %s",
            appWidgetId,
            provider.key,
            if (row != null) "ready" else "quick-pick"
        )
        return row != null
    }

    /** Quick-pick path: the user chose a fabric (and, for an app shortcut, an app). */
    suspend fun saveChoice(
        context: Context,
        appWidgetId: Int,
        choice: FabricChoice,
        app: AppShortcutOptions? = null
    ) {
        val provider = providers.of(context, appWidgetId)
        if (provider == null) {
            Timber.w("quick-pick id=%d: no provider known, nothing saved", appWidgetId)
            return
        }
        val definition = provider.defaultDefinition
        repository.createFromChoice(
            appWidgetId,
            provider.key,
            provider.sizeClass,
            definition,
            choice.encode(),
            ConfigJson.default.encodeToString(
                WidgetConfig.serializer(),
                WidgetConfig(
                    widgetId = definition,
                    options = app?.toJson() ?: JsonObject(emptyMap())
                )
            )
        )
        refresher.refresh(context, appWidgetId)
        Timber.i("quick-pick saved id=%d %s preset=%s", appWidgetId, definition, choice.preset)
    }
}
