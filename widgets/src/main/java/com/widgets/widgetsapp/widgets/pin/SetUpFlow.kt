package com.widgets.widgetsapp.widgets.pin

import android.content.Context
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import com.widgets.widgetsapp.widgets.shortcut.AppShortcutOptions
import com.widgets.widgetsapp.widgets.shortcut.AppShortcutSetup
import javax.inject.Inject
import timber.log.Timber

/** What `ConfigureActivity` shows next. */
sealed interface SetUpStep {
    /** Set-up is finished: return `RESULT_OK`. */
    data object Done : SetUpStep

    /** No pending placement: show the fabric quick-pick. */
    data object QuickPick : SetUpStep

    /**
     * An app shortcut needs its app. [choice] is the fabric picked just before (quick-pick path,
     * saved together with the app), or null for a widget that is already set up.
     */
    data class PickApp(val choice: FabricChoice?) : SetUpStep
}

/**
 * Pin flow steps 4 to 7 (01 §5) without the activity, so each path is unit-tested: claim the
 * pending placement, else the quick-pick; app shortcuts also get the app step ([AppShortcutSetup]).
 */
class SetUpFlow @Inject constructor(
    private val claimer: PinClaimer,
    private val apps: AppShortcutSetup
) {
    /** The first step for [appWidgetId]; [pickApp] is true when a tap asked for the app picker. */
    suspend fun start(context: Context, appWidgetId: Int, pickApp: Boolean): SetUpStep {
        val step = when {
            !claimer.claim(context, appWidgetId) -> SetUpStep.QuickPick
            apps.needsApp(context, appWidgetId, pickApp) -> SetUpStep.PickApp(null)
            else -> SetUpStep.Done
        }
        Timber.d("set-up id=%d starts at %s", appWidgetId, step.name())
        return step
    }

    /** The user picked a fabric: an app shortcut goes on to the app step, others are saved. */
    suspend fun fabricChosen(context: Context, appWidgetId: Int, choice: FabricChoice): SetUpStep {
        if (apps.isAppShortcut(context, appWidgetId)) {
            Timber.d("set-up id=%d: fabric chosen, app next", appWidgetId)
            return SetUpStep.PickApp(choice)
        }
        claimer.saveChoice(context, appWidgetId, choice)
        return SetUpStep.Done
    }

    /** The user picked the app (its name is not logged). */
    suspend fun appChosen(
        context: Context,
        appWidgetId: Int,
        step: SetUpStep.PickApp,
        app: AppShortcutOptions
    ): SetUpStep {
        if (step.choice != null) {
            claimer.saveChoice(context, appWidgetId, step.choice, app)
        } else {
            apps.saveApp(context, appWidgetId, app)
        }
        return SetUpStep.Done
    }

    private fun SetUpStep.name() = when (this) {
        SetUpStep.Done -> "done"
        SetUpStep.QuickPick -> "quick-pick"
        is SetUpStep.PickApp -> "app picker"
    }
}
