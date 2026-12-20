package com.widgets.widgetsapp.core.data.config

import javax.inject.Inject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import timber.log.Timber

/**
 * Upgrades a stored config to [WidgetConfig.CURRENT_CONFIG_VERSION] at read time
 * (DATABASE_DESIGN §3.4), then clamps fabric ranges (§3.4 validator). Unknown keys are ignored.
 */
class ConfigMigrator @Inject constructor(private val json: Json) {
    fun upgrade(raw: String, storedVersion: Int): WidgetConfig {
        var obj = json.parseToJsonElement(raw).jsonObject
        var version = storedVersion
        while (version < WidgetConfig.CURRENT_CONFIG_VERSION) {
            obj = migrateStep(obj, version)
            version++
        }
        if (storedVersion > WidgetConfig.CURRENT_CONFIG_VERSION) {
            Timber.w(
                IllegalStateException(
                    "config v$storedVersion is newer than v${WidgetConfig.CURRENT_CONFIG_VERSION}"
                ),
                "config from a newer app version; unknown keys ignored"
            )
        }
        val config = json.decodeFromJsonElement(WidgetConfig.serializer(), obj)
        Timber.d("config upgraded from v%d", storedVersion)
        return config.copy(
            schemaVersion = WidgetConfig.CURRENT_CONFIG_VERSION,
            fabric = FabricRanges.clamp(config.fabric)
        )
    }

    private fun migrateStep(obj: JsonObject, fromVersion: Int): JsonObject {
        Timber.d("config migrate step from v%d", fromVersion)
        // 1 -> 2: add a step here when the config schema changes.
        val error = IllegalStateException("No config migration from v$fromVersion")
        Timber.e(error, "config migration missing")
        throw error
    }
}

/**
 * Valid ranges for the numeric fabric fields (01 §6, DATABASE_DESIGN §3.4). The key names are a
 * **[Proposal]** until the typed fabric spec lands in `core-fabric` (E1).
 */
object FabricRanges {
    val RANGES: Map<String, ClosedFloatingPointRange<Double>> = mapOf(
        "textureIntensity" to 0.0..1.0,
        "weaveScale" to 0.4..1.4,
        "zoom" to 0.5..2.4
    )

    fun clamp(fabric: JsonObject): JsonObject {
        val clamped = fabric.mapValues { (key, value) ->
            val range = RANGES[key]
            val number = (value as? JsonPrimitive)?.takeUnless { it.isString }?.doubleOrNull
            if (range == null || number == null || number in range) {
                value
            } else {
                val fixed = number.coerceIn(range)
                Timber.w(
                    IllegalArgumentException("$key=$number outside $range"),
                    "config value clamped to %s",
                    fixed
                )
                JsonPrimitive(fixed)
            }
        }
        return JsonObject(clamped)
    }
}
