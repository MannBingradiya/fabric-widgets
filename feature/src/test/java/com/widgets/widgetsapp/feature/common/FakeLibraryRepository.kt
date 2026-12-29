package com.widgets.widgetsapp.feature.common

import com.widgets.widgetsapp.core.data.library.LibraryRepository
import com.widgets.widgetsapp.core.data.library.SavedPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** In-memory [LibraryRepository]; newest first, like the Room one. */
class FakeLibraryRepository : LibraryRepository {
    override val favouriteWidgets = MutableStateFlow<List<String>>(emptyList())
    override val presets = MutableStateFlow<List<SavedPreset>>(emptyList())

    override suspend fun setFavourite(definitionId: String, favourite: Boolean) {
        favouriteWidgets.update { ids ->
            when {
                !favourite -> ids - definitionId
                definitionId in ids -> ids
                else -> listOf(definitionId) + ids
            }
        }
    }

    override suspend fun preset(id: Long): SavedPreset? = presets.value.firstOrNull { it.id == id }

    override suspend fun deletePreset(id: Long) {
        presets.update { list -> list.filterNot { it.id == id } }
    }

    override suspend fun savePreset(name: String, material: String, fabricJson: String): Long {
        val id = (presets.value.maxOfOrNull { it.id } ?: 0L) + 1
        presets.update { listOf(SavedPreset(id, name, material, fabricJson, id)) + it }
        return id
    }
}
