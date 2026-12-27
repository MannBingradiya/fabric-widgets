package com.widgets.widgetsapp.widgets.shortcut

import androidx.glance.appwidget.GlanceAppWidget
import com.widgets.widgetsapp.widgets.provider.FabricWidgetReceiver
import com.widgets.widgetsapp.widgets.ui.AppShortcutWidget

/** Receiver for `app_shortcut` ([AppShortcut]). */
class AppShortcutProvider : FabricWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AppShortcutWidget()
}
