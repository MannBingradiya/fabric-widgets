package com.widgets.widgetsapp.widgets.clock

import androidx.glance.appwidget.GlanceAppWidget
import com.widgets.widgetsapp.widgets.provider.FabricWidgetReceiver
import com.widgets.widgetsapp.widgets.ui.ClockDigitalWidget

/** Receiver for the digital 2x2 clocks ([ClockDigital]). */
class ClockDigitalProvider : FabricWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ClockDigitalWidget()
}
