package com.widgets.widgetsapp.logging

import timber.log.Timber

/**
 * Plants the Timber trees once at app start (docs/logging.md §1).
 * Debuggable builds log to logcat. Release builds plant nothing yet: the ReleaseTree and its
 * destination are deferred to before go-live (issue #46).
 */
object LogSetup {
    fun plant(debuggable: Boolean) {
        if (debuggable && Timber.forest().none { it is Timber.DebugTree }) {
            Timber.plant(Timber.DebugTree())
        }
        Timber.i("App start: debuggable=%s, trees=%d", debuggable, Timber.treeCount)
    }
}
