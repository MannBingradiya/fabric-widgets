package com.widgets.widgetsapp.core.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import timber.log.Timber

/** Hilt bindings for the app settings store (one DataStore per process). */
@Module
@InstallIn(SingletonComponent::class)
object SettingsModule {
    @Provides
    @Singleton
    fun settingsStore(@ApplicationContext context: Context): DataStore<Preferences> {
        Timber.i("open settings store %s", DataStoreSettingsRepository.FILE)
        return PreferenceDataStoreFactory.create {
            context.preferencesDataStoreFile(DataStoreSettingsRepository.FILE)
        }
    }

    @Provides
    @Singleton
    fun settingsRepository(store: DataStore<Preferences>): SettingsRepository =
        DataStoreSettingsRepository(store)
}
