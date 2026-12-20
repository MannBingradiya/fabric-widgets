package com.widgets.widgetsapp.core.data.config

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Per-instance config stored in `widget_config.configJson` (DATABASE_DESIGN §3.4).
 *
 * [fabric] stays a JSON object here: the typed fabric spec belongs to `core-fabric` (02), and
 * `core-data` does not depend on `core-fabric` (F1 module graph). [options] are per-family and
 * validated by the family.
 */
@Serializable
data class WidgetConfig(
    val schemaVersion: Int = CURRENT_CONFIG_VERSION,
    val widgetId: String,
    val fabric: JsonObject = JsonObject(emptyMap()),
    val options: JsonObject = JsonObject(emptyMap())
) {
    companion object {
        const val CURRENT_CONFIG_VERSION = 1
    }
}

/** The one `Json` setup for stored configs: unknown keys ignored, bad values fall back to defaults. */
object ConfigJson {
    val default: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }
}
