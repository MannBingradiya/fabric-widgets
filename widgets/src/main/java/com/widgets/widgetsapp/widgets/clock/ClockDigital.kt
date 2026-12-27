package com.widgets.widgetsapp.widgets.clock

/**
 * The digital clock provider (03 §3): 2x2, provider key `ClockDigitalProvider`. It shows
 * `clock-dg0` (Ocean) and `clock-dg1` (Serif); each widget's stored definition id picks the face
 * ([DigitalFace]). A widget added from the system picker is [DEFINITION_ID].
 */
object ClockDigital {
    const val DEFINITION_ID = "clock-dg0"
    const val SERIF_ID = "clock-dg1"

    /** The definitions this provider shows, default first. */
    val DEFINITION_IDS = listOf(DEFINITION_ID, SERIF_ID)

    const val PROVIDER_KEY = "ClockDigitalProvider"
    const val SIZE_CLASS = "2x2"
}
