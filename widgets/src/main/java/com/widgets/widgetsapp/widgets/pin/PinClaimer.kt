package com.widgets.widgetsapp.widgets.pin

import android.content.Context
import com.widgets.widgetsapp.core.data.config.ConfigJson
import com.widgets.widgetsapp.core.data.config.WidgetConfig
import com.widgets.widgetsapp.core.data.repo.WidgetRepository
import com.widgets.widgetsapp.widgets.clock.ClockAnalog
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import javax.inject.Inject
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
    private val refresher: WidgetRefresher
) {
    /** True when the widget has an instance (claimed now or before); false means quick-pick. */
    suspend fun claim(context: Context, appWidgetId: Int): Boolean {
        val row = repository.createFromPending(
            appWidgetId,
            ClockAnalog.PROVIDER_KEY,
            ClockAnalog.SIZE_CLASS
        )
        if (row != null) refresher.refresh(context, appWidgetId)
        Timber.i("pin claim id=%d: %s", appWidgetId, if (row != null) "ready" else "quick-pick")
        return row != null
    }

    /** Quick-pick path: the user chose a fabric in `ConfigureActivity`. */
    suspend fun saveChoice(context: Context, appWidgetId: Int, choice: FabricChoice) {
        repository.createFromChoice(
            appWidgetId,
            ClockAnalog.PROVIDER_KEY,
            ClockAnalog.SIZE_CLASS,
            ClockAnalog.DEFINITION_ID,
            choice.encode(),
            ConfigJson.default.encodeToString(
                WidgetConfig.serializer(),
                WidgetConfig(widgetId = ClockAnalog.DEFINITION_ID)
            )
        )
        refresher.refresh(context, appWidgetId)
        Timber.i("quick-pick saved id=%d preset=%s", appWidgetId, choice.preset)
    }
}
