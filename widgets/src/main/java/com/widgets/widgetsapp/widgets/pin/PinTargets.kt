package com.widgets.widgetsapp.widgets.pin

import android.appwidget.AppWidgetProvider
import com.widgets.widgetsapp.widgets.clock.ClockAnalog
import com.widgets.widgetsapp.widgets.clock.ClockAnalogProvider

/** The launcher provider that shows a definition: its stored key and its receiver class. */
data class PinTarget(val providerKey: String, val receiver: Class<out AppWidgetProvider>)

/** Which provider each definition is pinned to (one provider per family and size, 01 §4). */
object PinTargets {
    fun forDefinition(definitionId: String): PinTarget? = when (definitionId) {
        in ClockAnalog.DEFINITION_IDS ->
            PinTarget(ClockAnalog.PROVIDER_KEY, ClockAnalogProvider::class.java)
        else -> null
    }
}
