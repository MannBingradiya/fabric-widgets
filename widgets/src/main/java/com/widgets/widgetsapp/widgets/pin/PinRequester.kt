package com.widgets.widgetsapp.widgets.pin

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.widgets.widgetsapp.core.data.config.ConfigJson
import com.widgets.widgetsapp.core.data.config.WidgetConfig
import com.widgets.widgetsapp.core.data.db.PendingPlacementEntity
import com.widgets.widgetsapp.core.data.repo.TimeSource
import com.widgets.widgetsapp.core.data.repo.WidgetRepository
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import com.widgets.widgetsapp.widgets.provider.ProviderSpec
import com.widgets.widgetsapp.widgets.provider.WidgetProviders
import com.widgets.widgetsapp.widgets.shortcut.AppShortcutOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.serialization.json.JsonObject
import timber.log.Timber

/** Outcome of [PinRequester.request]. */
enum class PinResult {
    /** The launcher shows its add-widget prompt. */
    REQUESTED,

    /** The launcher cannot pin widgets: the user adds it from the widget picker instead. */
    UNSUPPORTED,

    /** The launcher refused the request. */
    REFUSED
}

/**
 * Pin flow steps 2 and 3 (01 §5): save the pending placement, then ask the launcher to add the
 * widget. The success callback ([PinCallbackReceiver]) claims the row (S4: some launchers never
 * start `ConfigureActivity` for a pinned widget).
 */
class PinRequester @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val repository: WidgetRepository,
    private val time: TimeSource
) {
    /** [app] is the chosen app of an `app_shortcut` (stored in the config, never logged). */
    suspend fun request(
        definitionId: String,
        choice: FabricChoice,
        app: AppShortcutOptions? = null
    ): PinResult {
        val target = WidgetProviders.forDefinition(definitionId)
        val manager = AppWidgetManager.getInstance(context)
        return when {
            target == null -> {
                Timber.w("pin refused: no provider for %s", definitionId)
                PinResult.REFUSED
            }
            !manager.isRequestPinAppWidgetSupported -> {
                Timber.w(UnsupportedOperationException("pinning"), "launcher cannot pin widgets")
                PinResult.UNSUPPORTED
            }
            else -> pin(manager, target, definitionId, choice, app)
        }
    }

    private suspend fun pin(
        manager: AppWidgetManager,
        target: ProviderSpec,
        definitionId: String,
        choice: FabricChoice,
        app: AppShortcutOptions?
    ): PinResult {
        val now = time.now()
        val id = repository.savePending(
            PendingPlacementEntity(
                providerKey = target.key,
                definitionId = definitionId,
                fabricJson = choice.encode(),
                configJson = ConfigJson.default.encodeToString(
                    WidgetConfig.serializer(),
                    WidgetConfig(
                        widgetId = definitionId,
                        options =
                        app?.toJson() ?: JsonObject(emptyMap())
                    )
                ),
                createdAt = now,
                expiresAt = now + PENDING_TTL_MS
            )
        )
        val callback = PendingIntent.getBroadcast(
            context,
            CALLBACK_REQUEST_CODE,
            Intent(context, PinCallbackReceiver::class.java),
            // Mutable: the system adds the new appWidgetId to this intent.
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        val accepted = manager.requestPinAppWidget(
            ComponentName(context, target.receiver),
            null,
            callback
        )
        Timber.i(
            "pin requested %s: pending id=%d accepted=%s choice %s %s %s",
            definitionId,
            id,
            accepted,
            choice.preset,
            choice.appearance,
            choice.stitch
        )
        return if (accepted) PinResult.REQUESTED else PinResult.REFUSED
    }

    companion object {
        /** 01 §5: a pending placement is valid for 2 minutes. */
        const val PENDING_TTL_MS = 120_000L
        private const val CALLBACK_REQUEST_CODE = 1
    }
}
