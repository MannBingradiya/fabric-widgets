package com.widgets.widgetsapp.widgets.registry

import kotlinx.serialization.Serializable

/** Whether a definition is free or needs Pro (03 §3 `tier`). */
@Serializable
enum class DefinitionTier { FREE, PRO }

/**
 * One bundled, immutable catalogue entry (03 §3). `id` is stable forever. The per-category accent
 * (`defaultAccent`) is left out until the accent table (03 §5) has its source.
 */
@Serializable
data class WidgetDefinition(
    val id: String,
    /** Placeholder name until the catalogue names are sourced (03 §3). */
    val name: String,
    val category: String,
    val family: String,
    val providerKey: String,
    val supportedSizes: List<String>,
    val materials: List<String>,
    val appearances: List<String>,
    val configSchemaVersion: Int,
    val dataSource: String,
    val capabilities: List<String> = emptyList(),
    val updatePolicy: String,
    val tier: DefinitionTier,
    val wave: String
)
