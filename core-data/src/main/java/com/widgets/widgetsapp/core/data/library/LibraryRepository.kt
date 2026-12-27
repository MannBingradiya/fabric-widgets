package com.widgets.widgetsapp.core.data.library

import kotlinx.coroutines.flow.Flow

/** A fabric preset the user saved (`user_preset`). [fabricJson] is a stored `FabricChoice`. */
data class SavedPreset(
    val id: Long,
    val name: String,
    val material: String,
    val fabricJson: String,
    val createdAt: Long
)

/**
 * The user's library (04 §2 Home and Favourites): favourite widget definitions (`favorite`, type
 * WIDGET) and saved presets (`user_preset`). Saving presets is Pro and comes with billing (M1).
 */
interface LibraryRepository {
    /** Favourite definition ids, newest first. */
    val favouriteWidgets: Flow<List<String>>

    /** Saved presets, newest first. */
    val presets: Flow<List<SavedPreset>>

    suspend fun setFavourite(definitionId: String, favourite: Boolean)

    suspend fun preset(id: Long): SavedPreset?

    suspend fun deletePreset(id: Long)
}
