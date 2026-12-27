package com.widgets.widgetsapp.widgets.shortcut

import android.content.Context
import com.widgets.widgetsapp.core.data.repo.TimeSource
import com.widgets.widgetsapp.core.data.repo.WidgetRepository
import com.widgets.widgetsapp.widgets.pin.WidgetRefresher
import com.widgets.widgetsapp.widgets.provider.ProviderLookup
import javax.inject.Inject
import timber.log.Timber

/**
 * The app step of set-up for `app_shortcut` widgets, used by `ConfigureActivity`. A widget that
 * is already set up gets the picker when the tap asked for it ([AppShortcut.EXTRA_PICK_APP]), when
 * it has no valid app, or when the launcher reconfigures it (created more than
 * [RECONFIGURE_AFTER_MS] ago: a fresh pin also starts set-up on some launchers).
 */
class AppShortcutSetup @Inject constructor(
    private val repository: WidgetRepository,
    private val refresher: WidgetRefresher,
    private val providers: ProviderLookup,
    private val time: TimeSource
) {
    fun isAppShortcut(context: Context, appWidgetId: Int): Boolean =
        providers.of(context, appWidgetId)?.key == AppShortcut.PROVIDER_KEY

    /** True when a set-up widget should show the app picker now. */
    suspend fun needsApp(context: Context, appWidgetId: Int, requested: Boolean): Boolean {
        if (!isAppShortcut(context, appWidgetId)) return false
        val row = repository.instance(appWidgetId)
        val chosen = AppShortcutOptions.fromConfig(row?.config?.configJson) != null
        val old = row != null && time.now() - row.instance.createdAt > RECONFIGURE_AFTER_MS
        Timber.d(
            "app step id=%d requested=%b chosen=%b reconfigure=%b",
            appWidgetId,
            requested,
            chosen,
            old
        )
        return row != null && (requested || !chosen || old)
    }

    /** Saves the chosen app for a set-up widget and redraws it; false without an instance row. */
    suspend fun saveApp(context: Context, appWidgetId: Int, app: AppShortcutOptions): Boolean {
        val row = repository.instance(appWidgetId)
        val fabric = row?.config?.fabricJson
        val saved = fabric != null && repository.saveConfig(appWidgetId, fabric, app.configJson())
        if (saved) refresher.refresh(context, appWidgetId)
        Timber.i("app chosen id=%d saved=%b", appWidgetId, saved)
        return saved
    }

    companion object {
        const val RECONFIGURE_AFTER_MS = 30_000L
    }
}
