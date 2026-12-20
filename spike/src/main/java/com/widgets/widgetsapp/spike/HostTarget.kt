package com.widgets.widgetsapp.spike

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.widgets.widgetsapp.spike.pin.S4PinWidget
import com.widgets.widgetsapp.spike.pin.S4PinWidgetReceiver
import timber.log.Timber

/** Which spike widget [S2HostActivity] binds: `--es widget s1|s2|s4` (default s2). */
enum class HostTarget(
    val receiver: Class<out GlanceAppWidgetReceiver>,
    val widget: () -> GlanceAppWidget
) {
    S2(S2BakeWidgetReceiver::class.java, ::S2BakeWidget),
    S1(S1ClockWidgetReceiver::class.java, ::S1ClockWidget),
    S4(S4PinWidgetReceiver::class.java, ::S4PinWidget)
    ;

    companion object {
        fun from(name: String?): HostTarget {
            val target = entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
            if (target == null && name != null) Timber.w("HostTarget: unknown '%s', using S2", name)
            Timber.d("HostTarget %s", target ?: S2)
            return target ?: S2
        }
    }
}
