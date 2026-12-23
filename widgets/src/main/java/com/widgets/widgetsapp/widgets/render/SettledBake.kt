package com.widgets.widgetsapp.widgets.render

import kotlinx.coroutines.delay
import timber.log.Timber

/**
 * Waits for the widget size to settle before a bake (#102).
 *
 * The realme launcher sends a burst of size updates about 220 ms apart while a widget is dragged
 * or removed (one size each, up to 11). Each new size cancels the previous composition's
 * `LaunchedEffect`, so waiting [SETTLE_MS] before baking turns a burst into one bake, or none if
 * the widget is removed. A size that is already cached draws at once.
 */
object SettledBake {
    /** Longer than the gap between the launcher's size updates (about 220 ms). */
    const val SETTLE_MS = 500L

    /**
     * Runs [bake] after [settleMs] unless [cached] says the result is already there. Cancelling
     * the caller during the wait skips the bake.
     */
    suspend fun <T> run(cached: Boolean, settleMs: Long = SETTLE_MS, bake: suspend () -> T): T {
        if (!cached) {
            Timber.v("bake waits %d ms for the size to settle", settleMs)
            delay(settleMs)
        }
        return bake()
    }
}
