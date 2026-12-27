package com.widgets.widgetsapp.widgets.calendar

import androidx.glance.appwidget.GlanceAppWidget
import com.widgets.widgetsapp.widgets.provider.FabricWidgetReceiver
import com.widgets.widgetsapp.widgets.ui.CalendarVerticalWidget

/** Receiver for the vertical 2x3 calendar ([CalendarVertical]). */
class CalendarVerticalProvider : FabricWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CalendarVerticalWidget()
}
