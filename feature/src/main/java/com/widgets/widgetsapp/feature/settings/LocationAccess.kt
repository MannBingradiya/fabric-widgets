package com.widgets.widgetsapp.feature.settings

/**
 * Where the coarse location permission stands (04 §3 "Weather location", #152). Android only says
 * "show a rationale" after one denial, so [BLOCKED] (denied with "don't ask again", or denied twice)
 * is: not granted, asked before, and no rationale to show.
 */
enum class LocationAccess {
    GRANTED,

    /** Never asked, or asked and denied once: the rationale sheet, then the system dialog. */
    ASK,

    /** Only system settings can grant it now. */
    BLOCKED;

    companion object {
        fun of(granted: Boolean, asked: Boolean, showRationale: Boolean): LocationAccess = when {
            granted -> GRANTED
            asked && !showRationale -> BLOCKED
            else -> ASK
        }
    }
}
