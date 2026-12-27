package com.widgets.widgetsapp.widgets.clock

import androidx.glance.appwidget.GlanceAppWidget
import com.widgets.widgetsapp.widgets.provider.FabricWidgetReceiver
import com.widgets.widgetsapp.widgets.ui.ClockAnalogWidget

/** Receiver for the analog 2x2 clocks ([ClockAnalog]). */
class ClockAnalogProvider : FabricWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ClockAnalogWidget()
}
