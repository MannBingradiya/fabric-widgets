package com.widgets.widgetsapp.widgets.battery

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import com.widgets.widgetsapp.widgets.provider.FabricWidgetReceiver
import com.widgets.widgetsapp.widgets.ui.BatteryDotsWidget
import com.widgets.widgetsapp.widgets.ui.BatteryRingWidget

/** Base for the battery receivers: the periodic redraw runs while one battery widget exists. */
abstract class BatteryReceiver : FabricWidgetReceiver() {
    override fun onEnabled(context: Context) {
        BatteryWork.schedule(context)
        super.onEnabled(context)
    }

    override fun onDisabled(context: Context) {
        BatteryWork.cancelIfUnused(context)
        super.onDisabled(context)
    }
}

/** Receiver for `bat-bat0` ([BatteryRing]). */
class BatteryRingProvider : BatteryReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BatteryRingWidget()
}

/** Receiver for `bat-bat1` ([BatteryDots]). */
class BatteryDotsProvider : BatteryReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BatteryDotsWidget()
}
