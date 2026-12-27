package com.widgets.widgetsapp.widgets.registry

import android.content.res.AssetManager
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import timber.log.Timber

/**
 * The bundled widget catalogue (03 §4), read once from [ASSET]. The file ships with the app and a
 * test reads it, so a broken file fails the build's tests, not a user's phone.
 */
class WidgetDefinitionRegistry(definitions: List<WidgetDefinition>) {
    private val byId: Map<String, WidgetDefinition> = definitions.associateBy { it.id }
    private val ordered: List<WidgetDefinition> = definitions.toList()

    init {
        val duplicates = definitions.groupBy { it.id }.filterValues { it.size > 1 }.keys
        require(duplicates.isEmpty()) { "duplicate definition ids: $duplicates" }
        require(definitions.none { it.id.isBlank() }) { "blank definition id" }
    }

    fun get(id: String): WidgetDefinition? = byId[id]

    /** Every definition, in file order. */
    fun all(): List<WidgetDefinition> = ordered

    fun byCategory(category: String): List<WidgetDefinition> =
        ordered.filter { it.category == category }

    fun byWave(wave: String): List<WidgetDefinition> = ordered.filter { it.wave == wave }

    /** Categories in the order they first appear. */
    fun categories(): List<String> = ordered.map { it.category }.distinct()

    companion object {
        const val ASSET = "registry/definitions.json"

        private val json = Json { ignoreUnknownKeys = true }

        /** Parses the catalogue; a broken file throws, because it is bundled and tested. */
        fun parse(text: String): WidgetDefinitionRegistry {
            val definitions = try {
                json.decodeFromString<List<WidgetDefinition>>(text)
            } catch (e: SerializationException) {
                Timber.e(e, "registry unreadable")
                throw IllegalStateException("registry unreadable", e)
            }
            Timber.i("registry loaded: %d definitions", definitions.size)
            return WidgetDefinitionRegistry(definitions)
        }

        fun load(assets: AssetManager): WidgetDefinitionRegistry =
            parse(assets.open(ASSET).bufferedReader().use { it.readText() })
    }
}
