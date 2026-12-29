package com.widgets.widgetsapp.core.data.library

import com.widgets.widgetsapp.core.data.db.FavoriteDao
import com.widgets.widgetsapp.core.data.db.FavoriteEntity
import com.widgets.widgetsapp.core.data.db.FavoriteType
import com.widgets.widgetsapp.core.data.db.PresetDao
import com.widgets.widgetsapp.core.data.db.UserPresetEntity
import com.widgets.widgetsapp.core.data.repo.TimeSource
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import timber.log.Timber

/** [LibraryRepository] on Room. Preset names are user text and are never logged. */
class RoomLibraryRepository @Inject constructor(
    private val favorites: FavoriteDao,
    private val presetDao: PresetDao,
    private val time: TimeSource
) : LibraryRepository {
    override val favouriteWidgets: Flow<List<String>> =
        favorites.observe(FavoriteType.WIDGET).map { rows -> rows.map { it.targetId } }

    override val presets: Flow<List<SavedPreset>> =
        presetDao.observeAll().map { rows -> rows.map { it.toModel() } }

    override suspend fun setFavourite(definitionId: String, favourite: Boolean) {
        if (favourite) {
            val row = FavoriteEntity(
                type = FavoriteType.WIDGET,
                targetId = definitionId,
                createdAt = time.now()
            )
            favorites.add(row)
        } else {
            favorites.remove(FavoriteType.WIDGET, definitionId)
        }
        Timber.d("favourite %s=%b", definitionId, favourite)
    }

    override suspend fun preset(id: Long): SavedPreset? = presetDao.byId(id)?.toModel().also {
        Timber.v("preset id=%d found=%b", id, it != null)
    }

    override suspend fun deletePreset(id: Long) {
        presetDao.delete(id)
        Timber.d("preset id=%d deleted", id)
    }

    override suspend fun savePreset(name: String, material: String, fabricJson: String): Long {
        val id = presetDao.insert(
            UserPresetEntity(
                name = name,
                material = material,
                fabricJson = fabricJson,
                createdAt = time.now()
            )
        )
        Timber.d("preset id=%d saved", id)
        return id
    }

    private fun UserPresetEntity.toModel() = SavedPreset(id, name, material, fabricJson, createdAt)
}
