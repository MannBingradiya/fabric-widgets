package com.widgets.widgetsapp.widgets.clock

import androidx.glance.appwidget.GlanceAppWidget
import com.widgets.widgetsapp.widgets.provider.FabricWidgetReceiver
import com.widgets.widgetsapp.widgets.ui.ClockOvalWidget

/** Receiver for the oval 2x1 clock ([ClockOval]). */
class ClockOvalProvider : FabricWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ClockOvalWidget()
}
