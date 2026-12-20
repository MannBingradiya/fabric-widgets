package com.widgets.widgetsapp.spike.pin

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Process-wide spike state for S4 (in memory on purpose; the real app uses Room). */
object SpikePins {
    const val PROVIDER_KEY = "spike-s4"

    val pending = PendingPlacements(clock = System::currentTimeMillis)

    /** appWidgetId to how it was configured, e.g. `claimed:ivory` or `quick-pick:indigo`. */
    val instances = ConcurrentHashMap<Int, String>()

    /** Outlives the configure activity, so the widget update finishes after `finish()`. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
