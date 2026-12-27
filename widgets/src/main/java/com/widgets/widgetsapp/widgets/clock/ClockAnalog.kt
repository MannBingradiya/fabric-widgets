package com.widgets.widgetsapp.widgets.clock

/**
 * The analog clock provider (03 §3): 2x2, provider key `ClockAnalogProvider`. It shows
 * `clock-an0` and `clock-an1`; each widget's stored definition id picks the dial ([AnalogDial]).
 * A widget added from the system picker is [DEFINITION_ID].
 */
object ClockAnalog {
    const val DEFINITION_ID = "clock-an0"
    const val CLASSIC_ID = "clock-an1"

    /** The definitions this provider shows, default first. */
    val DEFINITION_IDS = listOf(DEFINITION_ID, CLASSIC_ID)

    const val PROVIDER_KEY = "ClockAnalogProvider"
    const val SIZE_CLASS = "2x2"

    /** Set-up screen in `:app` (named, not imported: `:widgets` must not depend on `:app`). */
    const val CONFIGURE_ACTIVITY = "com.widgets.widgetsapp.pin.ConfigureActivity"
}
