package com.widgets.widgetsapp.widgets.shortcut

import com.widgets.widgetsapp.core.data.config.ConfigJson
import com.widgets.widgetsapp.core.data.config.WidgetConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import timber.log.Timber

/** The `app_shortcut` provider (01 §6, 03 §7): 1x1, provider key `AppShortcutProvider`. */
object AppShortcut {
    const val DEFINITION_ID = "app_shortcut"
    const val PROVIDER_KEY = "AppShortcutProvider"
    const val SIZE_CLASS = "1x1"

    /** `ConfigureActivity` extra: show the app picker for a widget that is already set up. */
    const val EXTRA_PICK_APP = "com.widgets.widgetsapp.extra.PICK_APP"
}

/**
 * The app an `app_shortcut` widget opens, kept in `WidgetConfig.options` (DATABASE_DESIGN §3.4).
 * Package and activity names are personal data: they are stored, never logged.
 */
@Serializable
data class AppShortcutOptions(val packageName: String = "", val activityName: String = "") {
    /** The options object stored in the config. */
    fun toJson(): JsonObject = ConfigJson.default.encodeToJsonElement(serializer(), this).jsonObject

    /** The config JSON a widget with this app stores. */
    fun configJson(): String = ConfigJson.default.encodeToString(
        WidgetConfig.serializer(),
        WidgetConfig(widgetId = AppShortcut.DEFINITION_ID, options = toJson())
    )

    companion object {
        private val PACKAGE = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")

        /** The validator: a missing, blank or malformed value means no app chosen (null). */
        fun from(options: JsonObject?): AppShortcutOptions? {
            val parsed = options?.let {
                runCatching {
                    ConfigJson.default.decodeFromJsonElement<AppShortcutOptions>(it)
                }.getOrNull()
            }
            return parsed?.takeIf {
                PACKAGE.matches(it.packageName) && it.activityName.isNotBlank()
            }
        }

        /** Reads the app from a stored config JSON; anything broken means no app chosen. */
        fun fromConfig(configJson: String?): AppShortcutOptions? {
            val config = configJson?.takeIf { it.isNotBlank() }?.let { json ->
                runCatching {
                    ConfigJson.default.decodeFromString(WidgetConfig.serializer(), json)
                }.onFailure { Timber.w("app shortcut config unreadable: no app") }.getOrNull()
            }
            return from(config?.options)
        }
    }
}
