package com.widgets.widgetsapp.core.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * Runs on an in-memory store: the file-backed DataStore cannot rename its temp file on Windows
 * test machines while the file is open. The file store itself is AndroidX code.
 */
class DataStoreSettingsRepositoryTest {
    private val store = MemoryStore()
    private val repo = DataStoreSettingsRepository(store)

    @Test
    fun emptyStoreGivesDefaults(): Unit = runBlocking {
        assertEquals(AppSettings(), repo.settings.first())
    }

    @Test
    fun writesAreReadBack(): Unit = runBlocking {
        repo.setMaterial(ThemeMaterial.DENIM)
        repo.setAppearance(AppearanceMode.DARK)
        repo.setUnit(TemperatureUnit.FAHRENHEIT)
        repo.setDefaultCity("  Pune  ")
        assertEquals(
            AppSettings(
                ThemeMaterial.DENIM,
                AppearanceMode.DARK,
                TemperatureUnit.FAHRENHEIT,
                "Pune"
            ),
            repo.settings.first()
        )
        repo.setDefaultCity(" ")
        assertEquals("", repo.settings.first().defaultCity)
    }

    @Test
    fun unknownStoredValuesFallBackToDefaults(): Unit = runBlocking {
        store.edit {
            it[DataStoreSettingsRepository.MATERIAL] = "silk"
            it[DataStoreSettingsRepository.APPEARANCE] = "dim"
            it[DataStoreSettingsRepository.UNIT] = "kelvin"
        }
        assertEquals(AppSettings(), repo.settings.first())
    }

    @Test
    fun readFailureGivesDefaultsAndWriteFailureThrows(): Unit = runBlocking {
        val broken = DataStoreSettingsRepository(BrokenStore)
        assertEquals(AppSettings(), broken.settings.first())
        assertThrows(IOException::class.java) {
            runBlocking { broken.setUnit(TemperatureUnit.FAHRENHEIT) }
        }
    }

    private class MemoryStore : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = state

        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences
        ): Preferences = transform(state.value).also { state.value = it }
    }

    private object BrokenStore : DataStore<Preferences> {
        override val data: Flow<Preferences> = flow { throw IOException("disk") }

        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences
        ): Preferences = throw IOException("disk")
    }
}
