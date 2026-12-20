package com.widgets.widgetsapp.widgets.clock

/** `clock-an0` (03 §3): analog clock, 2x2, provider key `ClockAnalogProvider`. */
object ClockAnalog {
    const val DEFINITION_ID = "clock-an0"
    const val PROVIDER_KEY = "ClockAnalogProvider"
    const val SIZE_CLASS = "2x2"

    /** Set-up screen in `:app` (named, not imported: `:widgets` must not depend on `:app`). */
    const val CONFIGURE_ACTIVITY = "com.widgets.widgetsapp.pin.ConfigureActivity"
}
