package com.widgets.widgetsapp.widgets.clock

import com.widgets.widgetsapp.widgets.calendar.CalendarOval

/**
 * The oval provider (03 §3): 2x1, baked as a pill, provider key `ClockOvalProvider`. It shows
 * `clock-ov0` (also for widgets added from the system picker) and `cal-cal5`.
 */
object ClockOval {
    const val DEFINITION_ID = "clock-ov0"

    /** The definitions this provider shows, default first. */
    val DEFINITION_IDS = listOf(DEFINITION_ID, CalendarOval.DEFINITION_ID)

    const val PROVIDER_KEY = "ClockOvalProvider"
    const val SIZE_CLASS = "2x1"
}
