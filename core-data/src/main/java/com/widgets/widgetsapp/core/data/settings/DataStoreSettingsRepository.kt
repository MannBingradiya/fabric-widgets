package com.widgets.widgetsapp.core.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import timber.log.Timber

/** [SettingsRepository] on a Preferences DataStore. Unknown stored values fall back to defaults. */
class DataStoreSettingsRepository(private val store: DataStore<Preferences>) : SettingsRepository {
    override val settings: Flow<AppSettings> = store.data
        .catch { e ->
            if (e !is IOException) throw e
            Timber.w(e, "settings read failed: defaults used")
            emit(emptyPreferences())
        }
        .map(::read)

    override suspend fun setMaterial(material: ThemeMaterial) {
        Timber.d("settings material %s", material)
        write(MATERIAL, material.name)
    }

    override suspend fun setAppearance(appearance: AppearanceMode) {
        Timber.d("settings appearance %s", appearance)
        write(APPEARANCE, appearance.name)
    }

    override suspend fun setUnit(unit: TemperatureUnit) {
        Timber.d("settings unit %s", unit)
        write(UNIT, unit.name)
    }

    override suspend fun setDefaultCity(city: String) {
        val value = city.trim()
        // The city is user text: log only whether it is set.
        Timber.d("settings default city set=%b", value.isNotEmpty())
        write(CITY, value)
    }

    private suspend fun write(key: Preferences.Key<String>, value: String) {
        try {
            store.edit { it[key] = value }
        } catch (e: IOException) {
            Timber.e(e, "settings write failed for %s", key.name)
            throw e
        }
    }

    private fun read(p: Preferences) = AppSettings(
        material = enumOr(p[MATERIAL], ThemeMaterial.LINEN),
        appearance = enumOr(p[APPEARANCE], AppearanceMode.SYSTEM),
        unit = enumOr(p[UNIT], TemperatureUnit.CELSIUS),
        defaultCity = p[CITY].orEmpty()
    )

    private inline fun <reified E : Enum<E>> enumOr(stored: String?, default: E): E {
        if (stored == null) return default
        return enumValues<E>().firstOrNull { it.name == stored } ?: default.also {
            Timber.w("settings value %s unknown for %s: %s used", stored, E::class.simpleName, it)
        }
    }

    companion object {
        /** DataStore file name (`files/datastore/app_settings.preferences_pb`). */
        const val FILE = "app_settings"

        internal val MATERIAL = stringPreferencesKey("material")
        internal val APPEARANCE = stringPreferencesKey("appearance")
        internal val UNIT = stringPreferencesKey("temperature_unit")
        internal val CITY = stringPreferencesKey("default_city")
    }
}
