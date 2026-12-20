package com.widgets.widgetsapp.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Room database, schema v1 (DATABASE_DESIGN §3.3). The schema JSON is exported to
 * `core-data/schemas` and committed. Every later change bumps [version] with an explicit
 * migration; destructive fallback is never used.
 */
@Database(
    entities = [
        WidgetInstanceEntity::class,
        WidgetConfigEntity::class,
        PendingPlacementEntity::class,
        InstanceFileEntity::class,
        UserPresetEntity::class,
        FavoriteEntity::class,
        WeatherSnapshotEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class FabricDatabase : RoomDatabase() {
    abstract fun widgetDao(): WidgetDao
    abstract fun pendingDao(): PendingDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun presetDao(): PresetDao
    abstract fun weatherDao(): WeatherDao

    companion object {
        const val NAME = "fabric.db"
    }
}
