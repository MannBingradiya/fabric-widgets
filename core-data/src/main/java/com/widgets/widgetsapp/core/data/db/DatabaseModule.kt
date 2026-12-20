package com.widgets.widgetsapp.core.data.db

import android.content.Context
import androidx.room.Room
import com.widgets.widgetsapp.core.data.config.ConfigJson
import com.widgets.widgetsapp.core.data.repo.TimeSource
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import timber.log.Timber

/** Hilt bindings for the database (DATABASE_DESIGN §3.3). */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): FabricDatabase {
        Timber.i("open database %s", FabricDatabase.NAME)
        // Never a destructive fallback: every schema change ships an explicit migration.
        return Room.databaseBuilder(
            context,
            FabricDatabase::class.java,
            FabricDatabase.NAME
        ).build()
    }

    @Provides
    fun widgetDao(db: FabricDatabase): WidgetDao = db.widgetDao()

    @Provides
    fun pendingDao(db: FabricDatabase): PendingDao = db.pendingDao()

    @Provides
    fun favoriteDao(db: FabricDatabase): FavoriteDao = db.favoriteDao()

    @Provides
    fun presetDao(db: FabricDatabase): PresetDao = db.presetDao()

    @Provides
    fun weatherDao(db: FabricDatabase): WeatherDao = db.weatherDao()

    @Provides
    fun timeSource(): TimeSource = TimeSource.SYSTEM

    @Provides
    @Singleton
    fun json(): Json = ConfigJson.default
}
