package com.widgets.widgetsapp.feature.common

import com.widgets.widgetsapp.core.data.library.SavedPreset
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import com.widgets.widgetsapp.widgets.registry.DefinitionTier
import com.widgets.widgetsapp.widgets.registry.WidgetDefinition
import com.widgets.widgetsapp.widgets.registry.WidgetDefinitionRegistry

/** Test catalogue entries. */
fun definition(
    id: String,
    name: String = id,
    category: String = "clock",
    tier: DefinitionTier = DefinitionTier.FREE,
    wave: String = "v0.9"
) = WidgetDefinition(
    id = id,
    name = name,
    category = category,
    family = "analog_clock",
    providerKey = "ClockAnalogProvider",
    supportedSizes = listOf("2x2"),
    materials = listOf("linen", "denim"),
    appearances = listOf("light", "dark"),
    configSchemaVersion = 1,
    dataSource = "system_time",
    updatePolicy = "system_driven",
    tier = tier,
    wave = wave
)

/** The bundled analog clock, as the app's registry has it. */
val CLOCK = definition("clock-an0", name = "Analog clock")

val SHORTCUT = definition("app_shortcut", name = "App Shortcut", category = "app")

val WEATHER = definition("wx-wx0", name = "Current Weather", category = "weather")
    .copy(dataSource = "weather", updatePolicy = "weather_worker")

fun registryOf(vararg definitions: WidgetDefinition) =
    WidgetDefinitionRegistry(definitions.toList())

fun preset(id: Long, name: String = "Look $id", choice: FabricChoice = FabricChoice()) =
    SavedPreset(id, name, "LINEN", choice.encode(), createdAt = id)
