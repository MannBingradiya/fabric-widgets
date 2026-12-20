package com.widgets.widgetsapp.spike.pin

import timber.log.Timber

/** Screens of the S8 sample: a list, and a detail opened from it. */
enum class S8Screen { LIST, DETAIL }

object S8Back {
    /**
     * Where back goes: detail closes to the list (app handles it with `BackHandler`); on the list the
     * app does not intercept, so the system plays the predictive back-to-home animation. Null means
     * "let the system handle it".
     */
    fun target(screen: S8Screen): S8Screen? {
        val next = when (screen) {
            S8Screen.DETAIL -> S8Screen.LIST
            S8Screen.LIST -> null
        }
        Timber.d("S8 back from %s -> %s", screen, next ?: "system")
        return next
    }

    /** `BackHandler(enabled = ...)`: intercept only when the app has somewhere to go back to. */
    fun intercepts(screen: S8Screen): Boolean = target(screen) != null
}
